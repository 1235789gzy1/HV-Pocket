package com.hentaiverse.app.feature.bazaar.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.notification.HvNotificationManager
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.MailCheckWorker
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDetailPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailSummary
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMoogleMailViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class MailMonitorState(
    val unreadCount: Int = 0,
    val unreadMails: List<MoogleMailSummary> = emptyList(),
    val lastCheckedAtMillis: Long = 0L,
    val isChecking: Boolean = false,
    val popupMails: List<MoogleMailSummary> = emptyList(),
    val previewMailSummary: MoogleMailSummary? = null,
    val previewDetail: MoogleMailDetailPage? = null,
    val isLoadingPreview: Boolean = false,
    val isSendingQuickReply: Boolean = false,
    val quickReplyStatus: String? = null,
)

@Singleton
class MailMonitorManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val preferencesRepository: AppPreferencesRepository,
    private val notificationManager: HvNotificationManager,
    private val battleStateManager: BattleStateManager,
    private val pendingMailQueueManager: PendingMailQueueManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCheckingFlag = AtomicBoolean(false)
    private var foregroundLoopStarted = false

    private val prefsStore by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _state = MutableStateFlow(MailMonitorState())
    val state: StateFlow<MailMonitorState> = _state.asStateFlow()

    companion object {
        private const val PREFS_NAME = "hv_mail_monitor_prefs"
        private const val KEY_NOTIFIED_IDS = "notified_mail_ids"
        private const val KEY_LAST_CHECKED = "last_checked_at"
        private const val WORK_NAME = "hv_mail_periodic_check"
        private const val HOME_FALLBACK_THROTTLE_MS = 5_000L
        const val INBOX_URL = "${BazaarMoogleMailViewModel.MMAIL_BASE_URL}&filter=inbox"
    }

    init {
        val lastChecked = prefsStore.getLong(KEY_LAST_CHECKED, 0L)
        if (lastChecked > 0L) {
            _state.update { it.copy(lastCheckedAtMillis = lastChecked) }
        }
    }

    fun startMonitoring() {
        scope.launch {
            val prefs = preferencesRepository.prefs.first()
            if (prefs.daemonMailEnabled) {
                scheduleNextBackgroundCheck(prefs.daemonMailIntervalMin.toLong())
            }
        }
        if (foregroundLoopStarted) return
        foregroundLoopStarted = true
        scope.launch {
            while (isActive) {
                try {
                    val prefs = preferencesRepository.prefs.first()
                    if (prefs.daemonMailEnabled && httpClient.cookieJar.hasValidSession()) {
                        val elapsed = System.currentTimeMillis() - _state.value.lastCheckedAtMillis
                        val intervalMs = prefs.daemonMailIntervalMin.coerceIn(1, 180) * 60_000L
                        if (elapsed >= intervalMs) {
                            checkMailNow(force = false)
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Timber.w(t, "MailMonitorManager foreground loop error")
                }
                delay(60_000L)
            }
        }
    }

    fun scheduleNextBackgroundCheck(delayMinutes: Long = 30L) {
        val safeDelay = delayMinutes.coerceIn(1L, 180L)
        val request = OneTimeWorkRequestBuilder<MailCheckWorker>()
            .setInitialDelay(safeDelay, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelBackgroundCheck() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /**
     * 检查莫古力邮局收件箱是否有新未读邮件。
     * @param force 手动点击「立即检查」时为 true：若存在未读邮件也会重新弹出通知与弹窗。
     */
    suspend fun checkMailNow(force: Boolean = false): Boolean {
        if (!isCheckingFlag.compareAndSet(false, true)) return false
        _state.update { it.copy(isChecking = true) }
        val now = System.currentTimeMillis()
        return try {
            if (!httpClient.cookieJar.hasValidSession()) return false
            val res = httpClient.get(INBOX_URL)
            if (!res.isSuccess) return false
            val parsed = parser.parseMoogleMailList(res.body, fallbackFilter = "inbox")
            if (!parsed.isLoggedIn) return false

            prefsStore.edit().putLong(KEY_LAST_CHECKED, now).apply()
            val unread = parsed.messages.filter { it.isUnread }
            val currentUnreadKeys = unread.map(::mailUniqueKey).toSet()
            val prevNotified = prefsStore.getStringSet(KEY_NOTIFIED_IDS, emptySet()).orEmpty()
            val newlyArrived = unread.filter { mailUniqueKey(it) !in prevNotified }

            val prefs = preferencesRepository.prefs.first()
            if (unread.isEmpty()) {
                notificationManager.clearMailNotificationAndBadge()
                prefsStore.edit().putStringSet(KEY_NOTIFIED_IDS, emptySet()).apply()
                _state.update {
                    it.copy(
                        unreadCount = 0,
                        unreadMails = emptyList(),
                        lastCheckedAtMillis = now,
                        popupMails = emptyList(),
                    )
                }
            } else {
                // 保持已通知 ID 集合只保留仍在未读列表中的邮件，避免无限增长；
                // 仅当存在「从未通知过的新未读邮件」或用户主动点「立即检查」(force=true) 时才弹窗与响铃，
                // 主页重复刷新不会重复弹窗。
                val mergedNotified = (prevNotified intersect currentUnreadKeys) + currentUnreadKeys
                prefsStore.edit().putStringSet(KEY_NOTIFIED_IDS, mergedNotified).apply()

                val shouldAlert = newlyArrived.isNotEmpty() || force
                // 无论是否新到，只要存在未读邮件都确保通知栏带 setNumber 角标存在（已通知过则静默同步，不重复响铃）
                notificationManager.notifyNewMail(
                    unreadMails = unread,
                    totalUnreadCount = unread.size,
                    silent = !shouldAlert,
                )
                _state.update { cur ->
                    val nextPopup = if (shouldAlert && prefs.daemonMailInAppPopup) {
                        if (force) unread else newlyArrived
                    } else {
                        cur.popupMails.filter { pm -> unread.any { mailUniqueKey(it) == mailUniqueKey(pm) } }
                    }
                    cur.copy(
                        unreadCount = unread.size,
                        unreadMails = unread,
                        lastCheckedAtMillis = now,
                        popupMails = nextPopup,
                    )
                }
            }
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "MailMonitorManager.checkMailNow failed")
            false
        } finally {
            isCheckingFlag.set(false)
            _state.update { it.copy(isChecking = false) }
        }
    }

    /**
     * 主页刷新（含自动与手动刷新）时的兜底检查：
     * HV 访问一次收件箱后就会撤掉顶部 `ygm.png` 未读横幅，即使收件箱里仍有未读（Read=Never）邮件。
     * 因此主页刷新时静默扫一眼收件箱列表（只拉列表页，绝不访问 detailUrl 偷看）：
     * - 仅当出现「新的未读邮件」时才弹出提醒与响铃；
     * - 旧的未读邮件只同步未读数量、主页图标与桌面角标，不会刷新一次弹一次。
     */
    fun onHomeRefreshed(hasNavbarUnread: Boolean, forceCheckInbox: Boolean = false) {
        val now = System.currentTimeMillis()
        val cur = _state.value
        val shouldCheck = forceCheckInbox || hasNavbarUnread || (now - cur.lastCheckedAtMillis >= HOME_FALLBACK_THROTTLE_MS)
        if (shouldCheck) {
            scope.launch { checkMailNow(force = false) }
        }
    }

    private fun mailUniqueKey(mail: MoogleMailSummary): String =
        mail.mailId.takeIf { it.isNotBlank() } ?: "${mail.senderOrRecipient}|${mail.subject}|${mail.sentTime}"

    /** 当用户在莫古力邮局界面刷新收件箱时同步未读数与桌面角标。 */
    fun onInboxLoadedFromScreen(messages: List<MoogleMailSummary>) {
        val unread = messages.filter { it.isUnread }
        if (unread.isEmpty()) {
            notificationManager.clearMailNotificationAndBadge()
            prefsStore.edit().putStringSet(KEY_NOTIFIED_IDS, emptySet()).apply()
        } else {
            val keys = unread.map(::mailUniqueKey).toSet()
            val prev = prefsStore.getStringSet(KEY_NOTIFIED_IDS, emptySet()).orEmpty()
            prefsStore.edit().putStringSet(KEY_NOTIFIED_IDS, (prev intersect keys) + keys).apply()
            scope.launch {
                notificationManager.notifyNewMail(unreadMails = unread, totalUnreadCount = unread.size, silent = true)
            }
        }
        _state.update {
            it.copy(
                unreadCount = unread.size,
                unreadMails = unread,
                popupMails = it.popupMails.filter { pm -> unread.any { u -> mailUniqueKey(u) == mailUniqueKey(pm) } },
            )
        }
    }

    /** 关闭当前应用内新邮件弹窗（不标记已读，仅收起弹窗）。 */
    fun dismissPopup() {
        _state.update {
            it.copy(
                popupMails = emptyList(),
                previewMailSummary = null,
                previewDetail = null,
                isLoadingPreview = false,
                quickReplyStatus = null,
            )
        }
    }

    fun closePreviewInPopup() {
        _state.update {
            it.copy(
                previewMailSummary = null,
                previewDetail = null,
                isLoadingPreview = false,
                quickReplyStatus = null,
            )
        }
    }

    /** 在应用内弹窗中直接拉取并预览某封新邮件正文与附件。 */
    fun loadPreviewForPopup(mail: MoogleMailSummary) {
        if (mail.detailUrl.isBlank()) return
        scope.launch {
            _state.update {
                it.copy(
                    previewMailSummary = mail,
                    previewDetail = null,
                    isLoadingPreview = true,
                    quickReplyStatus = null,
                )
            }
            val res = httpClient.get(mail.detailUrl)
            if (!res.isSuccess) {
                _state.update {
                    it.copy(
                        isLoadingPreview = false,
                        quickReplyStatus = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val detail = parser.parseMoogleMailDetail(res.body)
            // 打开详情后服务端已将该邮件标为已读，本地同步扣减未读数与角标
            val remainingUnread = _state.value.unreadMails.filterNot { it.mailId == mail.mailId }
            if (remainingUnread.isEmpty()) {
                notificationManager.clearMailNotificationAndBadge()
            } else {
                notificationManager.updateLauncherBadge(remainingUnread.size)
            }
            _state.update {
                it.copy(
                    unreadCount = remainingUnread.size,
                    unreadMails = remainingUnread,
                    previewDetail = detail,
                    isLoadingPreview = false,
                )
            }
        }
    }

    /** 在应用内弹窗中直接快速回复当前预览的邮件（战斗中自动进入等待队列，战后发出）。 */
    fun sendQuickReply(detail: MoogleMailDetailPage, replyBody: String, onSuccess: () -> Unit = {}) {
        val replyUrl = detail.replyUrl ?: return
        val trimmed = replyBody.trim()
        if (trimmed.isEmpty() || _state.value.isSendingQuickReply) return
        if (battleStateManager.inBattle.value) {
            val toName = detail.from.trim()
            val baseSubj = detail.subject.ifBlank { "(no subject)" }
            val subject = if (baseSubj.startsWith("Re:", ignoreCase = true)) baseSubj else "Re: $baseSubj"
            if (toName.isNotBlank()) {
                pendingMailQueueManager.enqueue(to = toName, subject = subject, body = trimmed)
                _state.update { it.copy(quickReplyStatus = "QUEUED") }
                onSuccess()
            }
            return
        }
        scope.launch {
            _state.update { it.copy(isSendingQuickReply = true, quickReplyStatus = null) }
            try {
                val formRes = httpClient.get(replyUrl)
                if (!formRes.isSuccess) {
                    _state.update {
                        it.copy(
                            isSendingQuickReply = false,
                            quickReplyStatus = formRes.errorMessage ?: "HTTP ${formRes.statusCode}",
                        )
                    }
                    return@launch
                }
                val compose = parser.parseMoogleMailCompose(formRes.body)
                val toName = compose.toName.ifBlank { detail.from }
                val subject = compose.subject.ifBlank {
                    val base = detail.subject.ifBlank { "(no subject)" }
                    if (base.startsWith("Re:", ignoreCase = true)) base else "Re: $base"
                }
                val params = buildMap {
                    if (compose.mmToken.isNotBlank()) put("mmtoken", compose.mmToken)
                    put("action", "send")
                    put("action_value", "0")
                    put("select_item", "0")
                    put("select_count", "0")
                    put("select_pane", "0")
                    put("message_to_name", toName)
                    put("message_subject", subject)
                    put("message_body", trimmed)
                }
                val sendRes = httpClient.postForm("${BazaarMoogleMailViewModel.MMAIL_BASE_URL}&filter=new", params)
                if (!sendRes.isSuccess) {
                    _state.update {
                        it.copy(
                            isSendingQuickReply = false,
                            quickReplyStatus = sendRes.errorMessage ?: "HTTP ${sendRes.statusCode}",
                        )
                    }
                    return@launch
                }
                val after = parser.parseMoogleMailCompose(sendRes.body)
                val succeeded = after.currentAttachments.isEmpty() && after.toName.isBlank()
                _state.update {
                    it.copy(
                        isSendingQuickReply = false,
                        quickReplyStatus = after.serverMessage ?: if (succeeded) "OK" else "Failed",
                    )
                }
                if (succeeded) {
                    onSuccess()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Timber.w(t, "Quick reply failed")
                _state.update {
                    it.copy(isSendingQuickReply = false, quickReplyStatus = t.message ?: "Error")
                }
            }
        }
    }
}

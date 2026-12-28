package com.hv.pocket.feature.bazaar.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.notification.HvNotificationManager
import com.hv.pocket.feature.battle.data.BattleWorldSession
import com.hv.pocket.feature.battle.domain.BattleStateManager
import com.hv.pocket.feature.bazaar.data.MonsterLabCheckWorker
import com.hv.pocket.feature.bazaar.data.MonsterLabParser
import com.hv.pocket.feature.bazaar.data.MonsterLabRepository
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

data class MonsterLabMonitorState(
    val lastCheckedAtMillis: Long = 0L,
    val lastGiftAtMillis: Long = 0L,
    val lastGiftItemCount: Int = 0,
    val isChecking: Boolean = false,
)

/**
 * 怪物实验室后台收礼巡检管理器：
 * - 怪物实验室仅存在于主世界（永久区），实测需距上次收礼约 24 小时后刷新礼物；
 * - 默认每 8 小时（用户可自定义 4/8/12/24 小时）在后台静默访问主世界 `?s=Bazaar&ss=ml`；
 * - 收到新礼物时自动落盘到 [MonsterLabRepository] 统计与日志中，并推送系统通知。
 */
@Singleton
class MonsterLabMonitorManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HvHttpClient,
    private val parser: MonsterLabParser,
    private val monsterLabRepository: MonsterLabRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val notificationManager: HvNotificationManager,
    private val battleStateManager: BattleStateManager,
    private val battleWorldSession: BattleWorldSession,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCheckingFlag = AtomicBoolean(false)
    private var foregroundLoopStarted = false

    private val prefsStore by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _state = MutableStateFlow(MonsterLabMonitorState())
    val state: StateFlow<MonsterLabMonitorState> = _state.asStateFlow()

    companion object {
        private const val PREFS_NAME = "hv_monster_lab_monitor_prefs"
        private const val KEY_LAST_CHECKED = "last_checked_at"
        private const val WORK_NAME = "hv_monster_lab_periodic_check"
        const val MONSTER_LAB_URL = "https://hentaiverse.org/?s=Bazaar&ss=ml"
        const val GIFT_COOLDOWN_MS = 24L * 60L * 60L * 1000L
    }

    init {
        val lastChecked = prefsStore.getLong(KEY_LAST_CHECKED, 0L)
        if (lastChecked > 0L) {
            _state.update { it.copy(lastCheckedAtMillis = lastChecked) }
        }
        // 与 MonsterLabRepository 同步最近一次收礼时间（包含手动打开页面收礼）
        scope.launch {
            monsterLabRepository.data.collect { data ->
                val latestGiftTs = data.rewardLogs.maxOfOrNull { it.timestampMillis } ?: 0L
                val latestCheckTs = maxOf(
                    _state.value.lastCheckedAtMillis,
                    data.lastFetchedAtMillis,
                )
                _state.update { cur ->
                    cur.copy(
                        lastCheckedAtMillis = latestCheckTs,
                        lastGiftAtMillis = maxOf(cur.lastGiftAtMillis, latestGiftTs),
                    )
                }
            }
        }
    }

    fun startMonitoring() {
        scope.launch {
            val prefs = preferencesRepository.prefs.first()
            if (prefs.daemonMonsterLabEnabled) {
                scheduleNextBackgroundCheck(prefs.daemonMonsterLabIntervalHours.toLong())
            }
        }
        if (foregroundLoopStarted) return
        foregroundLoopStarted = true
        scope.launch {
            while (isActive) {
                try {
                    val prefs = preferencesRepository.prefs.first()
                    if (prefs.daemonMonsterLabEnabled && httpClient.cookieJar.hasValidSession()) {
                        val elapsed = System.currentTimeMillis() - _state.value.lastCheckedAtMillis
                        val intervalMs = prefs.daemonMonsterLabIntervalHours.coerceIn(1, 24) * 3_600_000L
                        if (elapsed >= intervalMs) {
                            checkMonsterLabNow(force = false)
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Timber.w(t, "MonsterLabMonitorManager foreground loop error")
                }
                delay(5 * 60_000L)
            }
        }
    }

    fun scheduleNextBackgroundCheck(delayHours: Long = 8L) {
        val safeHours = delayHours.coerceIn(1L, 24L)
        val request = OneTimeWorkRequestBuilder<MonsterLabCheckWorker>()
            .setInitialDelay(safeHours, TimeUnit.HOURS)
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
     * 检查主世界怪物实验室并自动收取/记录新礼物。
     * @param force 手动点击「立即检查」时为 true。
     * @return 本次新收到的礼物总件数。
     */
    suspend fun checkMonsterLabNow(force: Boolean = false): Int {
        if (!httpClient.cookieJar.hasValidSession()) return 0
        if (!force && battleStateManager.inBattle.value && battleWorldSession.isekai != true) {
            // 正在主世界战斗中，避免后台访问主世界页面干扰战斗
            return 0
        }
        if (!isCheckingFlag.compareAndSet(false, true)) return 0
        _state.update { it.copy(isChecking = true) }
        try {
            val res = httpClient.getPersistent(MONSTER_LAB_URL)
            if (!res.isSuccess) return 0
            val parsed = parser.parse(res.body)
            if (!parsed.isLoggedIn) return 0

            val now = System.currentTimeMillis()
            val prevHash = monsterLabRepository.data.first().lastPopupHash
            monsterLabRepository.applyParsedPage(parsed, nowMillis = now, markUnviewed = true)

            prefsStore.edit().putLong(KEY_LAST_CHECKED, now).apply()

            val isNewGiftPopup = parsed.giftBatches.isNotEmpty() &&
                parsed.popupHash != null &&
                parsed.popupHash != prevHash
            val newItemCount = if (isNewGiftPopup) {
                parsed.giftBatches.sumOf { it.items.values.sum() }
            } else {
                0
            }

            _state.update { cur ->
                cur.copy(
                    lastCheckedAtMillis = now,
                    lastGiftAtMillis = if (isNewGiftPopup) now else cur.lastGiftAtMillis,
                    lastGiftItemCount = if (isNewGiftPopup) newItemCount else cur.lastGiftItemCount,
                )
            }

            if (isNewGiftPopup && newItemCount > 0) {
                val detailLine = parsed.giftBatches.take(4).joinToString(" · ") { batch ->
                    val itemsStr = batch.items.entries.joinToString(", ") { (k, v) -> "${v}x $k" }
                    "${batch.monsterName}: $itemsStr"
                }
                notificationManager.notifyMonsterLabGifts(
                    monsterCount = parsed.giftBatches.size,
                    itemCount = newItemCount,
                    detailLine = detailLine,
                )
            }
            return newItemCount
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "MonsterLabMonitorManager check failed")
            return 0
        } finally {
            isCheckingFlag.set(false)
            _state.update { it.copy(isChecking = false) }
        }
    }
}

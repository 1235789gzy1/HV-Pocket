package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.MailAttachment
import com.hentaiverse.app.feature.bazaar.data.MoogleMailComposePage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDetailPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailEntity
import com.hentaiverse.app.feature.bazaar.data.MoogleMailListPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailRepository
import com.hentaiverse.app.feature.bazaar.data.MoogleMailSummary
import com.hentaiverse.app.feature.bazaar.domain.MailMonitorManager
import com.hentaiverse.app.feature.bazaar.domain.PendingMailQueueManager
import com.hentaiverse.app.feature.bazaar.domain.PendingOutgoingMail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class MailPreviewInfo(
    val attachments: List<MailAttachment> = emptyList(),
    val codAmount: Long = 0L,
    val hasActiveAttachments: Boolean = false,
)

data class BazaarMoogleMailUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isLoadingPreviews: Boolean = false,
    val selectedTabIndex: Int = 0, // 0=inbox, 1=new, 2=read, 3=sent
    val listPage: MoogleMailListPage = MoogleMailListPage(),
    val mailPreviews: Map<String, MailPreviewInfo> = emptyMap(),
    val composePage: MoogleMailComposePage = MoogleMailComposePage(),
    val openedMailUrl: String? = null,
    val openedMailId: String? = null,
    val detailPage: MoogleMailDetailPage? = null,
    val composeTo: String = "",
    val composeSubject: String = "",
    val composeBody: String = "",
    val composeCodInput: String = "",
    val autoAppendAttachments: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class BazaarMoogleMailViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val mailRepository: MoogleMailRepository,
    private val mailMonitorManager: MailMonitorManager,
    private val battleStateManager: BattleStateManager,
    private val pendingMailQueueManager: PendingMailQueueManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BazaarMoogleMailUiState(isLoading = true))
    val uiState: StateFlow<BazaarMoogleMailUiState> = _uiState.asStateFlow()

    val pendingOutgoingMails: StateFlow<List<PendingOutgoingMail>> = pendingMailQueueManager.queue

    private val previewCache = ConcurrentHashMap<String, MailPreviewInfo>()
    private var previewJob: Job? = null

    init {
        selectTab(0)
    }

    fun selectTab(index: Int) {
        val filter = TAB_FILTERS.getOrElse(index) { "inbox" }
        previewJob?.cancel()
        _uiState.update {
            it.copy(
                selectedTabIndex = index,
                openedMailUrl = null,
                openedMailId = null,
                detailPage = null,
                errorMessage = null,
            )
        }
        loadUrl("$MMAIL_BASE_URL&filter=$filter", isCompose = (filter == "new"), filter = filter)
    }

    fun refresh() {
        val st = _uiState.value
        val detailUrl = st.openedMailUrl
        if (!detailUrl.isNullOrBlank()) {
            openMail(detailUrl, st.openedMailId)
        } else {
            val filter = TAB_FILTERS.getOrElse(st.selectedTabIndex) { "inbox" }
            // Clear cached previews for current list so refreshed attachments are re-fetched
            st.listPage.messages.forEach { if (it.mailId.isNotBlank()) previewCache.remove(it.mailId) }
            loadUrl("$MMAIL_BASE_URL&filter=$filter", isCompose = (filter == "new"), filter = filter)
        }
    }

    fun loadPageUrl(url: String) {
        val filter = TAB_FILTERS.getOrElse(_uiState.value.selectedTabIndex) { "inbox" }
        loadUrl(url, isCompose = false, filter = filter, isFirstPage = false)
    }

    private fun seedPreviewCacheFromEntities(entities: List<MoogleMailEntity>) {
        entities.forEach { entity ->
            if (entity.hasDetail) {
                val attachments = mailRepository.decodeAttachments(entity.attachmentsJson)
                previewCache[entity.mailId] = MailPreviewInfo(
                    attachments = attachments,
                    codAmount = entity.codAmount,
                    hasActiveAttachments = attachments.any { !it.isRemovedHistory },
                )
            }
        }
    }

    private fun loadUrl(url: String, isCompose: Boolean, filter: String, isFirstPage: Boolean = true) {
        previewJob?.cancel()
        viewModelScope.launch {
            // 先立即从 Room 数据库加载该文件夹的持久化邮件（包含服务器已过期的历史记录），避免白屏
            if (!isCompose) {
                val cachedEntities = mailRepository.loadFolder(filter)
                if (cachedEntities.isNotEmpty()) {
                    seedPreviewCacheFromEntities(cachedEntities)
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            errorMessage = null,
                            listPage = MoogleMailListPage(
                                isLoggedIn = true,
                                activeFilter = filter,
                                messages = cachedEntities.map(mailRepository::toSummary),
                            ),
                            mailPreviews = previewCache.toMap(),
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                }
            } else {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }

            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            if (isCompose) {
                val parsed = parser.parseMoogleMailCompose(res.body)
                applyComposePage(parsed, overwriteFields = false, status = null)
            } else {
                val parsed = parser.parseMoogleMailList(res.body, fallbackFilter = filter)
                if (!parsed.isLoggedIn) {
                    _uiState.update { it.copy(isLoading = false, listPage = parsed) }
                    return@launch
                }
                val syncResult = mailRepository.syncServerList(
                    folder = filter,
                    serverMessages = parsed.messages,
                    isFirstPage = isFirstPage,
                )
                seedPreviewCacheFromEntities(syncResult.mergedEntities)
                val mergedMessages = syncResult.mergedEntities.map(mailRepository::toSummary)
                if (filter == "inbox" && isFirstPage) {
                    mailMonitorManager.onInboxLoadedFromScreen(parsed.messages)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        listPage = parsed.copy(messages = mergedMessages),
                        mailPreviews = previewCache.toMap(),
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
                loadListAttachmentPreviews(syncResult.mergedEntities, folder = filter)
            }
        }
    }

    /**
     * 仅对「已读且尚无本地正文/附件缓存」或「已读且仍有未领取附件」的服务器在线邮件拉取详情并写入 Room。
     * 注意：未读邮件（isUnread / readState == Never）绝不预拉取详情页，否则 HV 服务端会在访问 detailUrl 时自动标为已读！
     */
    private fun loadListAttachmentPreviews(entities: List<MoogleMailEntity>, folder: String) {
        val toFetch = entities.filter { entity ->
            entity.isOnServer &&
                !entity.isUnread &&
                !entity.readState.equals("never", ignoreCase = true) &&
                entity.mailId.isNotBlank() &&
                entity.detailUrl.isNotBlank() &&
                (!entity.hasDetail || entity.canTakeAttachments)
        }
        if (toFetch.isEmpty()) return

        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPreviews = true) }
            val semaphore = Semaphore(3)
            try {
                toFetch.map { entity ->
                    async {
                        semaphore.withPermit {
                            val res = httpClient.get(entity.detailUrl)
                            if (res.isSuccess) {
                                val detail = parser.parseMoogleMailDetail(res.body)
                                if (detail.isLoggedIn) {
                                    val savedDetail = mailRepository.saveMailDetail(
                                        mailId = entity.mailId,
                                        folder = folder,
                                        detailUrl = entity.detailUrl,
                                        detail = detail,
                                    )
                                    val info = MailPreviewInfo(
                                        attachments = savedDetail.attachments,
                                        codAmount = savedDetail.codAmount,
                                        hasActiveAttachments = savedDetail.attachments.any { !it.isRemovedHistory },
                                    )
                                    previewCache[entity.mailId] = info
                                    _uiState.update { it.copy(mailPreviews = previewCache.toMap()) }
                                }
                            }
                        }
                    }
                }.awaitAll()
            } finally {
                _uiState.update { it.copy(isLoadingPreviews = false) }
            }
        }
    }

    fun openMail(url: String, mailId: String? = null) {
        if (url.isBlank() && mailId.isNullOrBlank()) return
        val activeFolder = TAB_FILTERS.getOrElse(_uiState.value.selectedTabIndex) { "inbox" }
        viewModelScope.launch {
            val cached = mailId?.let { mailRepository.getMail(it) }
            val cachedDetail = cached?.takeIf { it.hasDetail }?.let { mailRepository.toDetailPage(it) }

            // 本地已有正文存档时秒开；若服务器已过期清理（!isOnServer）则直接离线展示，不发无意义请求
            if (cachedDetail != null && cached.isOnServer.not()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        openedMailUrl = url.ifBlank { cached.detailUrl },
                        openedMailId = mailId,
                        detailPage = cachedDetail,
                        errorMessage = null,
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoading = true,
                    openedMailUrl = url,
                    openedMailId = mailId,
                    detailPage = cachedDetail,
                    errorMessage = null,
                )
            }
            if (url.isBlank()) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (cachedDetail == null) (res.errorMessage ?: "HTTP ${res.statusCode}") else null,
                    )
                }
            } else {
                val detail = parser.parseMoogleMailDetail(res.body)
                val looksEmptyOrExpired = detail.subject.isBlank() && detail.body.isBlank() && detail.attachments.isEmpty()
                if (looksEmptyOrExpired && cachedDetail != null) {
                    // 服务器已过期移除，保留展示本地数据库中的完整存档
                    _uiState.update { it.copy(isLoading = false, detailPage = cachedDetail) }
                    return@launch
                }
                val finalDetail = if (!mailId.isNullOrBlank() && detail.isLoggedIn) {
                    val savedDetail = mailRepository.saveMailDetail(
                        mailId = mailId,
                        folder = activeFolder,
                        detailUrl = url,
                        detail = detail,
                        markAsReadIfInbox = (activeFolder == "inbox"),
                    )
                    previewCache[mailId] = MailPreviewInfo(
                        attachments = savedDetail.attachments,
                        codAmount = savedDetail.codAmount,
                        hasActiveAttachments = savedDetail.attachments.any { !it.isRemovedHistory },
                    )
                    savedDetail
                } else {
                    detail
                }
                _uiState.update { cur ->
                    val updatedListPage = if (activeFolder == "inbox" && !mailId.isNullOrBlank() && detail.isLoggedIn) {
                        val remaining = cur.listPage.messages.filterNot { it.mailId == mailId }
                        mailMonitorManager.onInboxLoadedFromScreen(remaining)
                        cur.listPage.copy(messages = remaining)
                    } else {
                        cur.listPage
                    }
                    cur.copy(
                        isLoading = false,
                        listPage = updatedListPage,
                        detailPage = finalDetail,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = finalDetail.serverMessage ?: cur.statusMessage,
                    )
                }
            }
        }
    }

    fun replyToCurrentMail() {
        val replyUrl = _uiState.value.detailPage?.replyUrl ?: return
        previewJob?.cancel()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedTabIndex = 1,
                    openedMailUrl = null,
                    openedMailId = null,
                    detailPage = null,
                    errorMessage = null,
                )
            }
            val res = httpClient.get(replyUrl)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseMoogleMailCompose(res.body)
                applyComposePage(parsed, overwriteFields = true, status = null)
            }
        }
    }

    fun closeMailDetail() {
        _uiState.update { it.copy(openedMailUrl = null, openedMailId = null, detailPage = null) }
    }

    fun takeAttachments() {
        val st = _uiState.value
        val url = st.openedMailUrl ?: return
        val detail = st.detailPage ?: return
        if (st.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val params = buildMap {
                if (detail.mmToken.isNotBlank()) put("mmtoken", detail.mmToken)
                put("action", "attach_remove")
                put("action_value", "0")
            }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val updated = parser.parseMoogleMailDetail(res.body)
                val activeFolder = TAB_FILTERS.getOrElse(st.selectedTabIndex) { "inbox" }
                val finalUpdated = st.openedMailId?.let { id ->
                    val saved = mailRepository.saveMailDetail(
                        mailId = id,
                        folder = activeFolder,
                        detailUrl = url,
                        detail = updated,
                    )
                    previewCache[id] = MailPreviewInfo(
                        attachments = saved.attachments,
                        codAmount = saved.codAmount,
                        hasActiveAttachments = saved.attachments.any { !it.isRemovedHistory },
                    )
                    saved
                } ?: updated
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        detailPage = finalUpdated,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = finalUpdated.serverMessage ?: "OK",
                    )
                }
            }
        }
    }

    fun returnOrRecallMail() {
        val st = _uiState.value
        val url = st.openedMailUrl ?: return
        val detail = st.detailPage ?: return
        if (st.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val params = buildMap {
                if (detail.mmToken.isNotBlank()) put("mmtoken", detail.mmToken)
                put("action", "return_message")
                put("action_value", "0")
            }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val mailId = st.openedMailId
                val isRecall = detail.canRecall && !detail.canReturn
                mailId?.let {
                    previewCache.remove(it)
                    mailRepository.markReturnedOrRecalled(it, isRecall = isRecall)
                }
                val updated = parser.parseMoogleMailDetail(res.body)
                val refreshedFolder = TAB_FILTERS.getOrElse(st.selectedTabIndex) { "inbox" }
                val refreshedEntities = if (refreshedFolder != "new") {
                    mailRepository.loadFolder(refreshedFolder)
                } else null
                _uiState.update { cur ->
                    cur.copy(
                        isSubmitting = false,
                        detailPage = updated,
                        listPage = if (refreshedEntities != null) {
                            cur.listPage.copy(messages = refreshedEntities.map { mailRepository.toSummary(it) })
                        } else cur.listPage,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = updated.serverMessage ?: "OK",
                    )
                }
            }
        }
    }

    fun setComposeTo(v: String) = _uiState.update { it.copy(composeTo = v) }
    fun setComposeSubject(v: String) = _uiState.update { it.copy(composeSubject = v) }
    fun setComposeBody(v: String) = _uiState.update { it.copy(composeBody = v) }
    fun setComposeCodInput(v: String) = _uiState.update {
        it.copy(composeCodInput = MoogleMailComposeHelper.sanitizeAmountInput(v))
    }
    fun applyCodUnitSuffix(unit: Char) = _uiState.update {
        it.copy(composeCodInput = MoogleMailComposeHelper.applyUnitSuffix(it.composeCodInput, unit))
    }
    fun setAutoAppendAttachments(enabled: Boolean) = _uiState.update {
        it.copy(autoAppendAttachments = enabled)
    }

    fun attachItem(itemId: String, count: Long) {
        if (itemId.isBlank() || count <= 0L) return
        submitComposeAction(
            action = "attach_add",
            extra = mapOf(
                "select_pane" to "item",
                "select_item" to itemId,
                "select_count" to count.toString(),
            ),
        )
    }

    fun attachEquip(equipId: String) {
        if (equipId.isBlank()) return
        submitComposeAction(
            action = "attach_add",
            extra = mapOf(
                "select_pane" to "equip",
                "select_item" to equipId,
                "select_count" to "1",
            ),
        )
    }

    fun attachCredits(amount: Long) {
        if (amount <= 0L) return
        submitComposeAction(
            action = "attach_add",
            extra = mapOf(
                "select_pane" to "credits",
                "select_item" to "0",
                "select_count" to amount.toString(),
            ),
        )
    }

    fun attachHath(amount: Long) {
        if (amount <= 0L) return
        submitComposeAction(
            action = "attach_add",
            extra = mapOf(
                "select_pane" to "hath",
                "select_item" to "0",
                "select_count" to amount.toString(),
            ),
        )
    }

    fun removeAttachment(index: Int) {
        submitComposeAction(
            action = "attach_remove",
            actionValue = index.coerceAtLeast(0).toString(),
        )
    }

    fun applyCod() {
        val amount = MoogleMailComposeHelper.parseAmount(_uiState.value.composeCodInput) ?: 0L
        submitComposeAction(
            action = "attach_cod",
            actionValue = amount.coerceAtLeast(0L).toString(),
        )
    }

    fun sendMail() {
        val st = _uiState.value
        if (st.isSubmitting || st.composeTo.isBlank() || st.composeSubject.isBlank()) return
        if (battleStateManager.inBattle.value) {
            val bodyToQueue = MoogleMailComposeHelper.buildBodyWithAttachments(
                rawBody = st.composeBody,
                attachments = st.composePage.currentAttachments,
                codAmount = st.composePage.currentCod,
                autoAppend = st.autoAppendAttachments,
            )
            pendingMailQueueManager.enqueue(
                to = st.composeTo.trim(),
                subject = st.composeSubject.trim(),
                body = bodyToQueue,
            )
            _uiState.update {
                it.copy(
                    composeTo = "",
                    composeSubject = "",
                    composeBody = "",
                    composeCodInput = "",
                    selectedTabIndex = 3, // 自动切到发件箱查看「排队中」记录
                    statusMessage = QUEUED_IN_BATTLE_MARKER,
                )
            }
            return
        }
        submitComposeAction(action = "send", clearAfterSuccess = true)
    }

    fun cancelPendingMail(id: String) = pendingMailQueueManager.cancel(id)

    fun retryPendingMail(id: String) = pendingMailQueueManager.retry(id)

    private fun submitComposeAction(
        action: String,
        actionValue: String = "0",
        extra: Map<String, String> = emptyMap(),
        clearAfterSuccess: Boolean = false,
    ) {
        val st = _uiState.value
        if (st.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val composeUrl = "$MMAIL_BASE_URL&filter=new"
            // 若草稿页尚未拉取完成导致 mmtoken 为空，先补拉一次再提交
            val effectiveToken = st.composePage.mmToken.ifBlank {
                val preRes = httpClient.get(composeUrl)
                if (preRes.isSuccess) parser.parseMoogleMailCompose(preRes.body).mmToken else ""
            }
            val sanitizedTo = sanitizeRecipientName(st.composeTo)
            val bodyToSubmit = if (action == "send") {
                MoogleMailComposeHelper.buildBodyWithAttachments(
                    rawBody = st.composeBody,
                    attachments = st.composePage.currentAttachments,
                    codAmount = st.composePage.currentCod,
                    autoAppend = st.autoAppendAttachments,
                )
            } else {
                st.composeBody
            }
            val params = buildMap {
                if (effectiveToken.isNotBlank()) put("mmtoken", effectiveToken)
                put("action", action)
                put("action_value", actionValue)
                put("select_item", extra["select_item"] ?: "0")
                put("select_count", extra["select_count"] ?: "0")
                put("select_pane", extra["select_pane"] ?: "0")
                put("message_to_name", sanitizedTo)
                put("message_subject", st.composeSubject.trim())
                put("message_body", bodyToSubmit)
            }
            val res = httpClient.postForm(composeUrl, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseMoogleMailCompose(res.body)
                if (clearAfterSuccess) {
                    val serverMsg = parsed.serverMessage
                    val isServerError = !serverMsg.isNullOrBlank() && (
                        serverMsg.contains("invalid", ignoreCase = true) ||
                            serverMsg.contains("missing", ignoreCase = true) ||
                            serverMsg.contains("error", ignoreCase = true) ||
                            serverMsg.contains("cannot", ignoreCase = true) ||
                            serverMsg.contains("not enough", ignoreCase = true) ||
                            serverMsg.contains("failed", ignoreCase = true)
                        )
                    val sendSucceeded = !isServerError && parsed.currentAttachments.isEmpty() && parsed.toName.isBlank()
                    if (sendSucceeded && st.composePage.currentAttachments.isNotEmpty()) {
                        mailRepository.recordSentMailEquipLinks(
                            recipient = sanitizedTo,
                            subject = st.composeSubject.trim(),
                            attachments = st.composePage.currentAttachments,
                        )
                    }
                    _uiState.update { cur ->
                        cur.copy(
                            isSubmitting = false,
                            composePage = parsed,
                            composeTo = if (sendSucceeded) "" else cur.composeTo,
                            composeSubject = if (sendSucceeded) "" else cur.composeSubject,
                            composeBody = if (sendSucceeded) "" else cur.composeBody,
                            composeCodInput = if (sendSucceeded) {
                                ""
                            } else if (parsed.currentCod > 0L) {
                                parsed.currentCod.toString()
                            } else {
                                cur.composeCodInput
                            },
                            errorMessage = null,
                            statusMessage = serverMsg ?: "OK",
                        )
                    }
                } else {
                    applyComposePage(parsed, overwriteFields = false, status = parsed.serverMessage)
                }
            }
        }
    }

    private fun applyComposePage(
        parsed: MoogleMailComposePage,
        overwriteFields: Boolean,
        status: String?,
    ) {
        _uiState.update {
            it.copy(
                isLoading = false,
                isSubmitting = false,
                composePage = parsed,
                composeTo = if (overwriteFields) parsed.toName else it.composeTo.ifBlank { parsed.toName },
                composeSubject = if (overwriteFields) parsed.subject else it.composeSubject.ifBlank { parsed.subject },
                composeBody = if (overwriteFields) parsed.body else it.composeBody.ifBlank { parsed.body },
                composeCodInput = if (parsed.currentCod > 0L) parsed.currentCod.toString() else "",
                statusMessage = status ?: it.statusMessage,
            )
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun sanitizeRecipientName(raw: String): String =
        raw.replace(Regex("""[\u200B-\u200D\uFEFF\r\n]"""), "")
            .replace('\u3000', ' ')
            .trim()

    companion object {
        const val MMAIL_BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=mm"
        const val QUEUED_IN_BATTLE_MARKER = "__QUEUED_IN_BATTLE__"
        val TAB_FILTERS = listOf("inbox", "new", "read", "sent")
    }
}

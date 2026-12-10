package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.MailAttachment
import com.hentaiverse.app.feature.bazaar.data.MoogleMailComposePage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDetailPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailListPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailSummary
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
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class BazaarMoogleMailViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BazaarMoogleMailUiState(isLoading = true))
    val uiState: StateFlow<BazaarMoogleMailUiState> = _uiState.asStateFlow()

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
        loadUrl(url, isCompose = false, filter = filter)
    }

    private fun loadUrl(url: String, isCompose: Boolean, filter: String) {
        previewJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        listPage = parsed,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
                loadListAttachmentPreviews(parsed.messages)
            }
        }
    }

    /**
     * Fetch each mail's detail page in the background (up to 3 concurrent requests, cached by mailId)
     * so Inbox / Read / Sent lists display parsed attachment chips (Items / Equip / Credits / Hath / CoD),
     * matching HV Utils' MoogleMail list behavior.
     */
    private fun loadListAttachmentPreviews(messages: List<MoogleMailSummary>) {
        val toFetch = messages.filter { msg ->
            msg.mailId.isNotBlank() &&
                msg.detailUrl.isNotBlank() &&
                !previewCache.containsKey(msg.mailId)
        }
        if (toFetch.isEmpty()) return

        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPreviews = true) }
            val semaphore = Semaphore(3)
            try {
                toFetch.map { msg ->
                    async {
                        semaphore.withPermit {
                            val res = httpClient.get(msg.detailUrl)
                            if (res.isSuccess) {
                                val detail = parser.parseMoogleMailDetail(res.body)
                                val info = MailPreviewInfo(
                                    attachments = detail.attachments,
                                    codAmount = detail.codAmount,
                                    hasActiveAttachments = detail.attachments.any { !it.isRemovedHistory },
                                )
                                previewCache[msg.mailId] = info
                                _uiState.update { it.copy(mailPreviews = previewCache.toMap()) }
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
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, openedMailUrl = url, openedMailId = mailId, errorMessage = null)
            }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val detail = parser.parseMoogleMailDetail(res.body)
                if (!mailId.isNullOrBlank()) {
                    previewCache[mailId] = MailPreviewInfo(
                        attachments = detail.attachments,
                        codAmount = detail.codAmount,
                        hasActiveAttachments = detail.attachments.any { !it.isRemovedHistory },
                    )
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        detailPage = detail,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = detail.serverMessage ?: it.statusMessage,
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
                st.openedMailId?.let { id ->
                    previewCache[id] = MailPreviewInfo(
                        attachments = updated.attachments,
                        codAmount = updated.codAmount,
                        hasActiveAttachments = updated.attachments.any { !it.isRemovedHistory },
                    )
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        detailPage = updated,
                        mailPreviews = previewCache.toMap(),
                        statusMessage = updated.serverMessage ?: "OK",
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
                st.openedMailId?.let { previewCache.remove(it) }
                val updated = parser.parseMoogleMailDetail(res.body)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        detailPage = updated,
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
    fun setComposeCodInput(v: String) = _uiState.update { it.copy(composeCodInput = v.filter(Char::isDigit)) }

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
        val amount = _uiState.value.composeCodInput.toLongOrNull() ?: 0L
        submitComposeAction(
            action = "attach_cod",
            actionValue = amount.coerceAtLeast(0L).toString(),
        )
    }

    fun sendMail() {
        val st = _uiState.value
        if (st.isSubmitting || st.composeTo.isBlank() || st.composeSubject.isBlank()) return
        submitComposeAction(action = "send", clearAfterSuccess = true)
    }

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
            val params = buildMap {
                if (st.composePage.mmToken.isNotBlank()) put("mmtoken", st.composePage.mmToken)
                put("action", action)
                put("action_value", actionValue)
                put("select_item", extra["select_item"] ?: "0")
                put("select_count", extra["select_count"] ?: "0")
                put("select_pane", extra["select_pane"] ?: "0")
                put("message_to_name", st.composeTo.trim())
                put("message_subject", st.composeSubject.trim())
                put("message_body", st.composeBody)
            }
            val res = httpClient.postForm(composeUrl, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseMoogleMailCompose(res.body)
                if (clearAfterSuccess) {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            composePage = parsed,
                            composeTo = parsed.toName,
                            composeSubject = parsed.subject,
                            composeBody = parsed.body,
                            composeCodInput = if (parsed.currentCod > 0L) parsed.currentCod.toString() else "",
                            statusMessage = parsed.serverMessage ?: "OK",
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

    companion object {
        const val MMAIL_BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=mm"
        val TAB_FILTERS = listOf("inbox", "new", "read", "sent")
    }
}

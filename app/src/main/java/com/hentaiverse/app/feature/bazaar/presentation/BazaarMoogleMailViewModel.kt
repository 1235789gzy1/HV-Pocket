package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.MoogleMailComposePage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDetailPage
import com.hentaiverse.app.feature.bazaar.data.MoogleMailListPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BazaarMoogleMailUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val selectedTabIndex: Int = 0, // 0=inbox, 1=new, 2=read, 3=sent
    val listPage: MoogleMailListPage = MoogleMailListPage(),
    val composePage: MoogleMailComposePage = MoogleMailComposePage(),
    val openedMailUrl: String? = null,
    val detailPage: MoogleMailDetailPage? = null,
    val composeTo: String = "",
    val composeSubject: String = "",
    val composeBody: String = "",
    val composeCredits: String = "",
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

    init {
        selectTab(0)
    }

    fun selectTab(index: Int) {
        val filter = TAB_FILTERS.getOrElse(index) { "inbox" }
        _uiState.update {
            it.copy(
                selectedTabIndex = index,
                openedMailUrl = null,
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
            openMail(detailUrl)
        } else {
            val filter = TAB_FILTERS.getOrElse(st.selectedTabIndex) { "inbox" }
            loadUrl("$MMAIL_BASE_URL&filter=$filter", isCompose = (filter == "new"), filter = filter)
        }
    }

    fun loadPageUrl(url: String) {
        val filter = TAB_FILTERS.getOrElse(_uiState.value.selectedTabIndex) { "inbox" }
        loadUrl(url, isCompose = false, filter = filter)
    }

    private fun loadUrl(url: String, isCompose: Boolean, filter: String) {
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
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        composePage = parsed,
                        composeTo = it.composeTo.ifBlank { parsed.toName },
                        composeSubject = it.composeSubject.ifBlank { parsed.subject },
                        composeBody = it.composeBody.ifBlank { parsed.body },
                    )
                }
            } else {
                val parsed = parser.parseMoogleMailList(res.body, fallbackFilter = filter)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        listPage = parsed,
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
            }
        }
    }

    fun openMail(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, openedMailUrl = url, errorMessage = null) }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val detail = parser.parseMoogleMailDetail(res.body)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        detailPage = detail,
                        statusMessage = detail.serverMessage ?: it.statusMessage,
                    )
                }
            }
        }
    }

    fun closeMailDetail() {
        _uiState.update { it.copy(openedMailUrl = null, detailPage = null) }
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
                put("action", detail.takeActionName)
                put("action_value", "0")
            }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val updated = parser.parseMoogleMailDetail(res.body)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        detailPage = updated,
                        statusMessage = updated.serverMessage ?: "OK",
                    )
                }
            }
        }
    }

    fun setComposeTo(v: String) = _uiState.update { it.copy(composeTo = v) }
    fun setComposeSubject(v: String) = _uiState.update { it.copy(composeSubject = v) }
    fun setComposeBody(v: String) = _uiState.update { it.copy(composeBody = v) }
    fun setComposeCredits(v: String) = _uiState.update { it.copy(composeCredits = v.filter(Char::isDigit)) }

    fun sendMail() {
        val st = _uiState.value
        if (st.isSubmitting || st.composeTo.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val composeUrl = "$MMAIL_BASE_URL&filter=new"
            var token = st.composePage.mmToken
            val creditsToAttach = st.composeCredits.toLongOrNull() ?: 0L

            if (creditsToAttach > 0L) {
                val attachParams = buildMap {
                    if (token.isNotBlank()) put("mmtoken", token)
                    put("action", "attach_add")
                    put("select_pane", "credits")
                    put("select_item", "0")
                    put("select_count", creditsToAttach.toString())
                    put("message_to_name", st.composeTo.trim())
                    put("message_subject", st.composeSubject.trim())
                    put("message_body", st.composeBody)
                }
                val attachRes = httpClient.postForm(composeUrl, attachParams)
                if (!attachRes.isSuccess) {
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = attachRes.errorMessage ?: "HTTP ${attachRes.statusCode}")
                    }
                    return@launch
                }
                val updatedCompose = parser.parseMoogleMailCompose(attachRes.body)
                if (updatedCompose.mmToken.isNotBlank()) token = updatedCompose.mmToken
            }

            val sendParams = buildMap {
                if (token.isNotBlank()) put("mmtoken", token)
                put("action", "send")
                put("action_value", "0")
                put("message_to_name", st.composeTo.trim())
                put("message_subject", st.composeSubject.trim())
                put("message_body", st.composeBody)
            }
            val sendRes = httpClient.postForm(composeUrl, sendParams)
            if (!sendRes.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = sendRes.errorMessage ?: "HTTP ${sendRes.statusCode}")
                }
            } else {
                val parsedCompose = parser.parseMoogleMailCompose(sendRes.body)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        composePage = parsedCompose,
                        composeTo = "",
                        composeSubject = "",
                        composeBody = "",
                        composeCredits = "",
                        statusMessage = parsedCompose.serverMessage ?: "OK",
                    )
                }
            }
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

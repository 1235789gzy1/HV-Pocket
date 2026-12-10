package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarLotteryPage
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.LotteryBetTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BazaarLotteryUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val currentUrl: String = "",
    val page: BazaarLotteryPage = BazaarLotteryPage(),
    val ticketInput: String = "1",
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class BazaarLotteryViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val betTracker: LotteryBetTracker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BazaarLotteryUiState(isLoading = true))
    val uiState: StateFlow<BazaarLotteryUiState> = _uiState.asStateFlow()

    private var loadedForWeapon: Boolean? = null

    fun loadIfNeeded(isWeapon: Boolean) {
        if (loadedForWeapon == isWeapon && _uiState.value.currentUrl.isNotBlank()) return
        loadedForWeapon = isWeapon
        loadUrl(baseUrl(isWeapon), isWeapon)
    }

    fun refresh(isWeapon: Boolean) {
        val url = _uiState.value.currentUrl.ifBlank { baseUrl(isWeapon) }
        loadUrl(url, isWeapon)
    }

    fun loadUrl(url: String, isWeapon: Boolean) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, currentUrl = url, errorMessage = null) }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseLottery(res.body, isWeapon = isWeapon)
                betTracker.recordBetIfHolding(parsed)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
                viewModelScope.launch { betTracker.checkPendingResults() }
            }
        }
    }

    fun setTicketInput(raw: String) {
        _uiState.update { it.copy(ticketInput = raw.filter(Char::isDigit).take(6)) }
    }

    fun buyTickets(isWeapon: Boolean, count: Int) {
        val st = _uiState.value
        if (st.isSubmitting || count <= 0) return
        val url = st.currentUrl.ifBlank { baseUrl(isWeapon) }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val params = buildMap {
                if (st.page.postToken.isNotBlank()) put("posttoken", st.page.postToken)
                put("ticket_count", count.toString())
                put("golden_tickets", "0")
                put("prize_optout", "0")
            }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseLottery(res.body, isWeapon = isWeapon)
                betTracker.recordBetIfHolding(parsed)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage ?: "OK",
                    )
                }
            }
        }
    }

    /** 消耗 1 张黄金彩票券（golden_tickets=1）。 */
    fun useGoldenTicket(isWeapon: Boolean) {
        val st = _uiState.value
        if (st.isSubmitting) return
        val url = st.currentUrl.ifBlank { baseUrl(isWeapon) }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val params = buildMap {
                if (st.page.postToken.isNotBlank()) put("posttoken", st.page.postToken)
                put("ticket_count", "0")
                put("golden_tickets", "1")
                put("prize_optout", "0")
            }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseLottery(res.body, isWeapon = isWeapon)
                betTracker.recordBetIfHolding(parsed)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage ?: "OK",
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun baseUrl(isWeapon: Boolean): String =
            if (isWeapon) "https://hentaiverse.org/?s=Bazaar&ss=lt"
            else "https://hentaiverse.org/?s=Bazaar&ss=la"
    }
}

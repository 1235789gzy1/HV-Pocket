package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.hv.ItemPriceSnapshot
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarItemShopPage
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BazaarItemShopUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val page: BazaarItemShopPage = BazaarItemShopPage(),
    val marketPrices: Map<String, Double> = emptyMap(),
    val activeFilter: String = "all",
    val searchQuery: String = "",
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class BazaarItemShopViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val itemPriceRepository: ItemPriceRepository,
) : ViewModel() {

    private val pageFlow = MutableStateFlow(BazaarItemShopPage())
    private val loadingFlow = MutableStateFlow(false)
    private val submittingFlow = MutableStateFlow(false)
    private val filterFlow = MutableStateFlow("all")
    private val searchFlow = MutableStateFlow("")
    private val errorFlow = MutableStateFlow<String?>(null)
    private val statusFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BazaarItemShopUiState> = combine(
        pageFlow,
        itemPriceRepository.snapshot,
        loadingFlow,
        submittingFlow,
        filterFlow,
        searchFlow,
        errorFlow,
        statusFlow,
    ) { values ->
        val page = values[0] as BazaarItemShopPage
        val priceSnap = values[1] as ItemPriceSnapshot
        BazaarItemShopUiState(
            isLoading = values[2] as Boolean,
            isSubmitting = values[3] as Boolean,
            page = page,
            marketPrices = priceSnap.prices,
            activeFilter = values[4] as String,
            searchQuery = values[5] as String,
            errorMessage = values[6] as String?,
            statusMessage = values[7] as String?,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BazaarItemShopUiState(isLoading = true),
    )

    init {
        loadFilter("all")
    }

    fun loadFilter(filter: String) {
        if (submittingFlow.value) return
        filterFlow.value = filter
        viewModelScope.launch {
            loadingFlow.value = true
            errorFlow.value = null
            try {
                val url = "$SHOP_BASE_URL&filter=$filter"
                val res = httpClient.get(url)
                if (!res.isSuccess) {
                    errorFlow.value = res.errorMessage ?: "HTTP ${res.statusCode}"
                } else {
                    val parsed = parser.parseItemShop(res.body)
                    pageFlow.value = parsed
                    if (!parsed.serverMessage.isNullOrBlank()) {
                        statusFlow.value = parsed.serverMessage
                    }
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    fun refresh() = loadFilter(filterFlow.value)

    fun setSearchQuery(q: String) {
        searchFlow.value = q
    }

    fun submitTransaction(mode: String, itemId: String, count: Long) {
        if (submittingFlow.value || itemId.isBlank() || count <= 0L) return
        val token = pageFlow.value.storeToken
        viewModelScope.launch {
            submittingFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            try {
                val url = "$SHOP_BASE_URL&filter=${filterFlow.value}"
                val params = buildMap {
                    if (token.isNotBlank()) put("storetoken", token)
                    put("select_mode", mode)
                    put("select_item", itemId)
                    put("select_count", count.toString())
                }
                val res = httpClient.postForm(url, params)
                if (!res.isSuccess) {
                    errorFlow.value = res.errorMessage ?: "HTTP ${res.statusCode}"
                } else {
                    val parsed = parser.parseItemShop(res.body)
                    pageFlow.value = parsed
                    statusFlow.value = parsed.serverMessage ?: "OK"
                }
            } finally {
                submittingFlow.value = false
            }
        }
    }

    fun clearStatus() {
        statusFlow.value = null
        errorFlow.value = null
    }

    companion object {
        const val SHOP_BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=is"
        val FILTER_CODES = listOf("all", "re", "in", "sc", "cr", "ma", "sp")
    }
}

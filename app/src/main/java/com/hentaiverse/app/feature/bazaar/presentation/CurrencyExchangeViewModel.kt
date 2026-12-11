package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.CurrencyExchangePage
import com.hentaiverse.app.feature.bazaar.data.CurrencyExchangeParser
import com.hentaiverse.app.feature.bazaar.data.ExchangeMarketType
import com.hentaiverse.app.feature.bazaar.data.MyExchangeOrder
import com.hentaiverse.app.feature.character.data.CharacterOverviewRepository
import com.hentaiverse.app.feature.character.data.GpUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class CurrencyExchangeUiState(
    val selectedMarket: ExchangeMarketType = ExchangeMarketType.HATH,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val hathPage: CurrencyExchangePage? = null,
    val gpPage: CurrencyExchangePage? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val currentPage: CurrencyExchangePage?
        get() = when (selectedMarket) {
            ExchangeMarketType.HATH -> hathPage
            ExchangeMarketType.GP -> gpPage
        }
}

@HiltViewModel
class CurrencyExchangeViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CurrencyExchangeParser,
    private val overviewRepository: CharacterOverviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CurrencyExchangeUiState())
    val uiState: StateFlow<CurrencyExchangeUiState> = _uiState.asStateFlow()

    fun ensureLoaded() {
        val state = _uiState.value
        if (state.currentPage == null && !state.isLoading) {
            refresh()
        }
    }

    fun selectMarket(market: ExchangeMarketType) {
        if (_uiState.value.selectedMarket == market) return
        _uiState.update { it.copy(selectedMarket = market, errorMessage = null, statusMessage = null) }
        if (_uiState.value.currentPage == null) {
            refresh()
        }
    }

    fun refresh() {
        val market = _uiState.value.selectedMarket
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val res = httpClient.get(market.url)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                    }
                    return@launch
                }
                val parsed = parser.parse(res.body, market)
                updateParsedPage(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load E-Hentai currency exchange")
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "加载失败") }
            }
        }
    }

    fun placeOrder(isBuy: Boolean, countText: String, priceText: String) {
        val state = _uiState.value
        val page = state.currentPage ?: return
        val form = if (isBuy) page.buyForm else page.sellForm
        if (form == null) {
            _uiState.update { it.copy(errorMessage = "当前页面未解析到下单表单，请刷新后重试") }
            return
        }
        val cleanCount = countText.replace(",", "").trim()
        val cleanPrice = priceText.replace(",", "").trim()
        if (cleanCount.toLongOrNull()?.let { it > 0L } != true ||
            cleanPrice.toLongOrNull()?.let { it > 0L } != true
        ) {
            _uiState.update { it.copy(errorMessage = "请输入有效的正整数数量与单价") }
            return
        }
        if (state.isSubmitting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            try {
                val payload = linkedMapOf<String, String>()
                payload.putAll(form.hiddenInputs)
                payload[form.countFieldName] = cleanCount
                payload[form.priceFieldName] = cleanPrice
                if (!form.submitName.isNullOrBlank()) {
                    payload[form.submitName] = form.submitValue.orEmpty()
                }
                val res = httpClient.postForm(form.actionUrl, payload)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                    }
                    return@launch
                }
                val parsed = parser.parse(res.body, state.selectedMarket)
                updateParsedPage(
                    parsed,
                    fallbackStatus = parsed.serverMessage ?: if (isBuy) "买单已提交" else "卖单已提交",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to submit currency exchange order")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = e.message ?: "下单失败") }
            }
        }
    }

    fun cancelOrder(order: MyExchangeOrder) {
        val state = _uiState.value
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            try {
                val res = when {
                    !order.cancelFormAction.isNullOrBlank() -> httpClient.postForm(order.cancelFormAction, order.cancelParams)
                    !order.cancelHref.isNullOrBlank() -> httpClient.get(order.cancelHref)
                    else -> {
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = "未找到撤单接口") }
                        return@launch
                    }
                }
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                    }
                    return@launch
                }
                val parsed = parser.parse(res.body, state.selectedMarket)
                updateParsedPage(parsed, fallbackStatus = parsed.serverMessage ?: "已撤单")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to cancel currency exchange order")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = e.message ?: "撤单失败") }
            }
        }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private suspend fun updateParsedPage(parsed: CurrencyExchangePage, fallbackStatus: String? = null) {
        val homeCurrencies = overviewRepository.state.value.currencies

        // 继承主页共享货币余额（若本页未返回则自动回退到主页缓存）
        val resolvedCredits = parsed.availableCredits.takeIf { it.isNotBlank() && it != "-" }
            ?: homeCurrencies.credits.takeIf { it.isNotBlank() && it != "-" }
            ?: "-"
        val resolvedCreditsNum = parsed.availableCreditsNumeric
            ?: resolvedCredits.replace(",", "").trim().toLongOrNull()

        val resolvedAsset = parsed.availableAsset.takeIf { it.isNotBlank() && it != "-" }
            ?: when (parsed.marketType) {
                ExchangeMarketType.HATH ->
                    homeCurrencies.hath.takeIf { it.isNotBlank() && it != "-" }?.let { "$it Hath" }
                ExchangeMarketType.GP ->
                    homeCurrencies.gp.takeIf { it.isNotBlank() && it != "-" }?.let { gpVal ->
                        val unitStr = if (homeCurrencies.gpUnit == GpUnit.KGP) "kGP" else "GP"
                        "$gpVal $unitStr"
                    }
            }
            ?: "-"
        val resolvedAssetNum = parsed.availableAssetNumeric ?: when (parsed.marketType) {
            ExchangeMarketType.HATH ->
                Regex("""\d[\d,]*""").find(resolvedAsset)?.value?.replace(",", "")?.toLongOrNull()
            ExchangeMarketType.GP -> {
                val n = Regex("""\d[\d,]*""").find(resolvedAsset)?.value?.replace(",", "")?.toLongOrNull()
                when {
                    n == null -> null
                    resolvedAsset.contains("kGP", ignoreCase = true) -> n
                    else -> n / 1000L
                }
            }
        }

        val enriched = parsed.copy(
            availableCredits = resolvedCredits,
            availableCreditsNumeric = resolvedCreditsNum,
            availableAsset = resolvedAsset,
            availableAssetNumeric = resolvedAssetNum,
        )

        // 若交易所返回了更新的余额，同步回写到主页共享货币缓存
        overviewRepository.updateCachedCurrencies(
            credits = parsed.availableCredits.takeIf { it != "-" },
            hath = if (parsed.marketType == ExchangeMarketType.HATH) {
                parsed.availableAsset.removeSuffix("Hath").trim().takeIf { it != "-" && it.isNotBlank() }
            } else null,
        )

        _uiState.update { cur ->
            cur.copy(
                isLoading = false,
                isSubmitting = false,
                hathPage = if (enriched.marketType == ExchangeMarketType.HATH) enriched else cur.hathPage,
                gpPage = if (enriched.marketType == ExchangeMarketType.GP) enriched else cur.gpPage,
                statusMessage = fallbackStatus ?: enriched.serverMessage,
            )
        }
    }
}

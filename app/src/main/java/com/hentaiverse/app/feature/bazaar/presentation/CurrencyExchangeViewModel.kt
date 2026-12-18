package com.hentaiverse.app.feature.bazaar.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.ui.localizedContext
import com.hentaiverse.app.feature.bazaar.data.CurrencyExchangePage
import com.hentaiverse.app.feature.bazaar.data.CurrencyExchangeParser
import com.hentaiverse.app.feature.bazaar.data.ExchangeMarketType
import com.hentaiverse.app.feature.bazaar.data.MyExchangeOrder
import com.hentaiverse.app.feature.character.data.CharacterOverviewRepository
import com.hentaiverse.app.feature.character.data.GpUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    @ApplicationContext private val context: Context,
    private val prefsRepo: AppPreferencesRepository,
    private val httpClient: HvHttpClient,
    private val parser: CurrencyExchangeParser,
    private val overviewRepository: CharacterOverviewRepository,
) : ViewModel() {

    private suspend fun lstr(resId: Int): String {
        val lang = runCatching { prefsRepo.prefs.first().language }.getOrDefault("system")
        return context.localizedContext(lang).getString(resId)
    }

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
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: lstr(R.string.exchange_err_load)) }
            }
        }
    }

    fun placeOrder(isBuy: Boolean, countText: String, priceText: String) {
        val state = _uiState.value
        val page = state.currentPage ?: return
        val form = if (isBuy) page.buyForm else page.sellForm
        if (form == null) {
            viewModelScope.launch {
                _uiState.update { it.copy(errorMessage = lstr(R.string.exchange_err_no_form)) }
            }
            return
        }
        val cleanCount = countText.replace(",", "").trim()
        val cleanPrice = priceText.replace(",", "").trim()
        if (cleanCount.toLongOrNull()?.let { it > 0L } != true ||
            cleanPrice.toLongOrNull()?.let { it > 0L } != true
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(errorMessage = lstr(R.string.exchange_err_invalid_input)) }
            }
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
                    fallbackStatus = parsed.serverMessage ?: lstr(if (isBuy) R.string.exchange_status_buy_ok else R.string.exchange_status_sell_ok),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to submit currency exchange order")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = e.message ?: lstr(R.string.exchange_err_place_failed)) }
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
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = lstr(R.string.exchange_err_no_cancel)) }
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
                updateParsedPage(parsed, fallbackStatus = parsed.serverMessage ?: lstr(R.string.exchange_status_cancelled))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to cancel currency exchange order")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = e.message ?: lstr(R.string.exchange_err_cancel_failed)) }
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

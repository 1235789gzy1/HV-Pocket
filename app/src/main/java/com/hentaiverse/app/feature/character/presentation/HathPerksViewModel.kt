package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterOverviewRepository
import com.hentaiverse.app.feature.character.data.CurrencyBalances
import com.hentaiverse.app.feature.character.data.HathPerkItem
import com.hentaiverse.app.feature.character.data.HathPerksPage
import com.hentaiverse.app.feature.character.data.HathPerksParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HathPerksUiState(
    val isLoading: Boolean = true,
    val isPurchasing: Boolean = false,
    val page: HathPerksPage? = null,
    val sharedCurrencies: CurrencyBalances = CurrencyBalances(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    /** 优先展示主页共享的 Hath 余额，若本页解析出更新数值则即时显示 */
    val effectiveHathDisplay: String
        get() = page?.availableHath?.takeIf { it.isNotBlank() && it != "-" }
            ?: sharedCurrencies.hath.takeIf { it.isNotBlank() && it != "-" }
            ?: "-"

    val effectiveHathNumeric: Long?
        get() = page?.availableHathNumeric
            ?: effectiveHathDisplay.replace(",", "").trim().toLongOrNull()
}

@HiltViewModel
class HathPerksViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: HathPerksParser,
    private val overviewRepository: CharacterOverviewRepository,
) : ViewModel() {

    private val internalState = MutableStateFlow(HathPerksUiState())

    val uiState: StateFlow<HathPerksUiState> = combine(
        internalState,
        overviewRepository.state,
    ) { local, overview ->
        local.copy(sharedCurrencies = overview.currencies)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HathPerksUiState(sharedCurrencies = overviewRepository.state.value.currencies),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            internalState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(HathPerksParser.HATH_PERKS_URL)
            if (!res.isSuccess) {
                internalState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val parsed = parser.parse(res.body)
            if (parsed.availableHath != "-") {
                overviewRepository.updateCachedCurrencies(hath = parsed.availableHath)
            }
            internalState.update {
                it.copy(
                    isLoading = false,
                    page = parsed,
                    statusMessage = parsed.serverMessage ?: it.statusMessage,
                )
            }
        }
    }

    fun purchasePerk(perk: HathPerkItem) {
        val form = perk.purchaseForm ?: return
        if (internalState.value.isPurchasing) return
        viewModelScope.launch {
            internalState.update { it.copy(isPurchasing = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(form.actionUrl, form.params)
            if (!res.isSuccess) {
                internalState.update {
                    it.copy(
                        isPurchasing = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val parsed = parser.parse(res.body)
            if (parsed.availableHath != "-") {
                overviewRepository.updateCachedCurrencies(hath = parsed.availableHath)
            }
            internalState.update {
                it.copy(
                    isPurchasing = false,
                    page = parsed,
                    statusMessage = parsed.serverMessage ?: "${perk.nameEn} Activated!",
                )
            }
        }
    }

    fun dismissStatus() {
        internalState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}

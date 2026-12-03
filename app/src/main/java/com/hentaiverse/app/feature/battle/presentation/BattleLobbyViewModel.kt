package com.hentaiverse.app.feature.battle.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.data.BattleEntryAction
import com.hentaiverse.app.feature.battle.data.BattleLobbyParser
import com.hentaiverse.app.feature.battle.data.GrindFestPage
import com.hentaiverse.app.feature.battle.data.ItemWorldPage
import com.hentaiverse.app.feature.battle.data.ParsedArenaPage
import com.hentaiverse.app.feature.battle.data.PreBattleCheckRepository
import com.hentaiverse.app.feature.battle.data.PreBattleCheckState
import com.hentaiverse.app.feature.battle.domain.BattleEntryResult
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class BattleLobbyUiState(
    val robPage: ParsedArenaPage? = null,
    val grindFestPage: GrindFestPage? = null,
    val itemWorldPage: ItemWorldPage? = null,
    val currentItemWorldUrl: String = BattleLobbyViewModel.ITEM_WORLD_URL,
    val isLoading: Boolean = false,
    val isEntering: Boolean = false,
    val errorMessage: String? = null,
    val fallbackMessage: BattleMessage? = null,
)

@HiltViewModel
class BattleLobbyViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BattleLobbyParser,
    private val battleStateManager: BattleStateManager,
    private val preBattleCheckRepository: PreBattleCheckRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BattleLobbyUiState())
    val uiState: StateFlow<BattleLobbyUiState> = _uiState.asStateFlow()
    val preBattleCheck: StateFlow<PreBattleCheckState> = preBattleCheckRepository.state

    fun loadPreBattleCheck(force: Boolean = false) {
        viewModelScope.launch {
            preBattleCheckRepository.load(force)
        }
    }

    fun quickRepairEquipped() {
        viewModelScope.launch {
            preBattleCheckRepository.quickRepairEquipped()
        }
    }

    fun loadRingOfBlood() {
        loadLobby(RING_OF_BLOOD_URL) { html, _ ->
            val parsed = parser.parseRingOfBlood(html)
            if (parsed.isInBattle) {
                battleStateManager.markInBattle()
            } else {
                _uiState.update {
                    it.copy(
                        robPage = parsed,
                        isLoading = false,
                        errorMessage = parsed.errorMessage,
                        fallbackMessage = if (!parsed.isLoggedIn) BattleMessage.LoginExpired else null,
                    )
                }
            }
        }
    }

    fun loadGrindFest() {
        loadLobby(GRINDFEST_URL) { html, finalUrl ->
            val parsed = parser.parseGrindFest(html, finalUrl)
            if (parsed.isInBattle) {
                battleStateManager.markInBattle()
            } else {
                _uiState.update {
                    it.copy(
                        grindFestPage = parsed,
                        isLoading = false,
                        errorMessage = parsed.errorMessage,
                        fallbackMessage = if (!parsed.isLoggedIn) BattleMessage.LoginExpired else null,
                    )
                }
            }
        }
    }

    fun loadItemWorld(url: String = _uiState.value.currentItemWorldUrl) {
        loadLobby(url) { html, finalUrl ->
            val parsed = parser.parseItemWorld(html, finalUrl)
            if (parsed.isInBattle) {
                battleStateManager.markInBattle()
            } else {
                _uiState.update {
                    it.copy(
                        itemWorldPage = parsed,
                        currentItemWorldUrl = url,
                        isLoading = false,
                        errorMessage = parsed.errorMessage,
                        fallbackMessage = if (!parsed.isLoggedIn) BattleMessage.LoginExpired else null,
                    )
                }
            }
        }
    }

    fun enterBattle(action: BattleEntryAction, onReload: () -> Unit) {
        if (_uiState.value.isEntering) return
        viewModelScope.launch {
            _uiState.update { it.copy(isEntering = true, errorMessage = null, fallbackMessage = null) }
            when (val result = battleStateManager.enterLobbyBattle(action)) {
                is BattleEntryResult.EnteredBattle -> {
                    _uiState.update { it.copy(isEntering = false) }
                }
                is BattleEntryResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isEntering = false,
                            errorMessage = result.serverMessage,
                            fallbackMessage = if (result.serverMessage == null) BattleMessage.LoadFailure else null,
                        )
                    }
                    onReload()
                }
            }
        }
    }

    private fun loadLobby(url: String, onParsed: (String, String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, fallbackMessage = null) }
            try {
                val res = httpClient.get(url)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isLoading = false, fallbackMessage = BattleMessage.requestFailure(res.statusCode))
                    }
                    return@launch
                }
                onParsed(res.body, res.finalUrl)
                if (_uiState.value.isLoading) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load battle lobby $url")
                _uiState.update {
                    it.copy(isLoading = false, fallbackMessage = BattleMessage.LoadFailure)
                }
            }
        }
    }

    companion object {
        const val RING_OF_BLOOD_URL = "https://hentaiverse.org/?s=Battle&ss=rb"
        const val GRINDFEST_URL = "https://hentaiverse.org/?s=Battle&ss=gr"
        const val ITEM_WORLD_URL = "https://hentaiverse.org/?s=Battle&ss=iw"
    }
}

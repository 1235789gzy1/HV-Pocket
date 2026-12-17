package com.hentaiverse.app.feature.battle.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.data.ArenaChallenge
import com.hentaiverse.app.feature.battle.data.ArenaParser
import com.hentaiverse.app.feature.battle.data.PreBattleCheckRepository
import com.hentaiverse.app.feature.battle.data.PreBattleCheckState
import com.hentaiverse.app.feature.battle.domain.BattleEntryResult
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.character.data.HvCustomFontHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class ArenaUiState(
    val challenges: List<ArenaChallenge> = emptyList(),
    val isLoading: Boolean = false,
    val isEntering: Boolean = false,
    val isLoggedIn: Boolean = true,
    val message: BattleMessage? = null,
    val serverError: String? = null,
    val needsCustomFont: Boolean = false,
    val isEnablingCustomFont: Boolean = false,
)

@HiltViewModel
class BattleArenaViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: ArenaParser,
    private val battleStateManager: BattleStateManager,
    private val preBattleCheckRepository: PreBattleCheckRepository,
    private val customFontHelper: HvCustomFontHelper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArenaUiState())
    val uiState: StateFlow<ArenaUiState> = _uiState.asStateFlow()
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

    init {
        fetchArena()
    }

    fun fetchArena() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = null, serverError = null) }
            try {
                val res = httpClient.get(ARENA_URL)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            message = BattleMessage.requestFailure(res.statusCode),
                        )
                    }
                    return@launch
                }
                val parsed = parser.parse(res.body, res.finalUrl)
                if (parsed.isInBattle) {
                    battleStateManager.markInBattle()
                    _uiState.update { it.copy(isLoading = false) }
                    return@launch
                }
                _uiState.value = ArenaUiState(
                    challenges = parsed.challenges,
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    serverError = parsed.errorMessage,
                    needsCustomFont = parsed.needsCustomFont,
                    message = when {
                        !parsed.isLoggedIn -> BattleMessage.LoginExpired
                        parsed.challenges.isEmpty() && !parsed.needsCustomFont -> BattleMessage.NoArenaChallenges
                        else -> null
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Arena load failed")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        message = BattleMessage.LoadFailure,
                    )
                }
            }
        }
    }

    fun enableCustomFontAndReload() {
        if (_uiState.value.isEnablingCustomFont) return
        viewModelScope.launch {
            _uiState.update { it.copy(isEnablingCustomFont = true, serverError = null) }
            customFontHelper.enableCustomFont()
                .onSuccess {
                    _uiState.update { it.copy(isEnablingCustomFont = false, needsCustomFont = false) }
                    fetchArena()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isEnablingCustomFont = false,
                            serverError = err.message ?: "开启自定义字体失败，请前往游戏设置手动勾选 Use Custom Font",
                        )
                    }
                }
        }
    }

    fun startChallenge(challenge: ArenaChallenge) {
        val action = challenge.entryAction ?: return
        if (_uiState.value.isEntering) return
        viewModelScope.launch {
            _uiState.update { it.copy(isEntering = true, serverError = null, message = null) }
            when (val result = battleStateManager.enterLobbyBattle(action)) {
                is BattleEntryResult.EnteredBattle -> {
                    _uiState.update { it.copy(isEntering = false) }
                }
                is BattleEntryResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isEntering = false,
                            serverError = result.serverMessage,
                            message = if (result.serverMessage == null) BattleMessage.LoadFailure else null,
                        )
                    }
                    fetchArena()
                }
            }
        }
    }

    companion object {
        const val ARENA_URL = "https://hentaiverse.org/?s=Battle&ss=ar"
    }
}

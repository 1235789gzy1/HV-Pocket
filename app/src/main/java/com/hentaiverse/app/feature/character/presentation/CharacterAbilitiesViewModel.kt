package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterAbilitiesPage
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CharacterAbilitiesUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val page: CharacterAbilitiesPage = CharacterAbilitiesPage(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class CharacterAbilitiesViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterAbilitiesUiState(isLoading = true))
    val uiState: StateFlow<CharacterAbilitiesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(ABILITIES_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseAbilities(res.body)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
            }
        }
    }

    fun upgradeAbility(abilityId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(ABILITIES_URL, mapOf("unlock_ability" to abilityId))
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseAbilities(res.body)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage,
                    )
                }
            }
        }
    }

    fun unlockSlot(slotId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(ABILITIES_URL, mapOf("unlock_slot" to slotId))
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseAbilities(res.body)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage,
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        const val ABILITIES_URL = "https://hentaiverse.org/?s=Character&ss=ab"
    }
}

package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.CharacterTrainingPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CharacterTrainingUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val page: CharacterTrainingPage = CharacterTrainingPage(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class CharacterTrainingViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterTrainingUiState(isLoading = true))
    val uiState: StateFlow<CharacterTrainingUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(TRAINING_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseTraining(res.body)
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

    fun startTraining(trainId: String) {
        if (_uiState.value.isSubmitting || trainId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(
                TRAINING_URL,
                mapOf("start_train" to trainId, "cancel_train" to "0"),
            )
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseTraining(res.body)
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

    fun cancelTraining(cancelId: String) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(
                TRAINING_URL,
                mapOf("start_train" to "0", "cancel_train" to cancelId.ifBlank { "1" }),
            )
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseTraining(res.body)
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
        const val TRAINING_URL = "https://hentaiverse.org/?s=Character&ss=tr"
    }
}

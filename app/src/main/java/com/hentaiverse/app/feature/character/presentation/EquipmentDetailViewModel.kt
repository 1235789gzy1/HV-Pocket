package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentDetailCache
import com.hentaiverse.app.feature.character.data.EquipmentParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

data class EquipmentDetailUiState(
    val equipId: Long = 0L,
    val equipKey: String = "",
    val detail: EquipmentDetail? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class EquipmentDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val httpClient: HvHttpClient,
    private val parser: EquipmentParser,
    private val detailCache: EquipmentDetailCache,
) : ViewModel() {

    private val equipId: Long = savedStateHandle.get<String>("eid")?.toLongOrNull() ?: 0L
    private val equipKey: String = savedStateHandle.get<String>("key").orEmpty().takeUnless { it == "_" }.orEmpty()

    private val _uiState = MutableStateFlow(
        EquipmentDetailUiState(
            equipId = equipId,
            equipKey = equipKey,
            detail = if (equipId > 0L) detailCache.get(equipId, equipKey) else null,
        ),
    )
    val uiState: StateFlow<EquipmentDetailUiState> = _uiState.asStateFlow()

    init {
        if (equipId > 0L && equipKey.isNotBlank()) {
            refresh()
        } else if (_uiState.value.detail == null) {
            _uiState.update { it.copy(errorMessage = "no_key") }
        }
    }

    fun refresh() {
        if (equipId <= 0L || equipKey.isBlank()) {
            if (_uiState.value.detail == null) {
                _uiState.update { it.copy(errorMessage = "no_key") }
            }
            return
        }
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val url = "https://hentaiverse.org/equip/$equipId/$equipKey"
                val resp = httpClient.get(url)
                if (!resp.isSuccess) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = "HTTP ${resp.statusCode}")
                    }
                    return@launch
                }
                val parsed = withContext(Dispatchers.Default) {
                    parser.parseEquipDetailPage(resp.body, equipId = equipId, equipKey = equipKey)
                }
                detailCache.put(parsed)
                _uiState.update {
                    it.copy(detail = parsed, isLoading = false, errorMessage = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load equipment detail $equipId/$equipKey")
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Error")
                }
            }
        }
    }
}

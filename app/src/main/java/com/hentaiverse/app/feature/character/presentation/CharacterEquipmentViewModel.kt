package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterEquipmentPage
import com.hentaiverse.app.feature.character.data.DynEquipData
import com.hentaiverse.app.feature.character.data.EquipSlotSelectionPage
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentDetailCache
import com.hentaiverse.app.feature.character.data.EquipmentParser
import com.hentaiverse.app.feature.character.data.EquipmentSlotItem
import com.hentaiverse.app.feature.character.data.EquippedGearCache
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CharacterEquipmentUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = true,
    val page: CharacterEquipmentPage? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    // Slot candidate picker modal
    val activeSlotPicker: EquipSlotSelectionPage? = null,
    val isLoadingSlotPicker: Boolean = false,
    // Equipment Detail Sheet
    val detailSheetOpen: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val activeDetail: EquipmentDetail? = null,
    val detailError: String? = null,
)

@HiltViewModel
class CharacterEquipmentViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: EquipmentParser,
    private val detailCache: EquipmentDetailCache,
    private val equippedGearCache: EquippedGearCache,
) : ViewModel() {

    fun cacheInlineDetail(detail: EquipmentDetail?) {
        if (detail != null) detailCache.put(detail)
    }

    private val _uiState = MutableStateFlow(CharacterEquipmentUiState())
    val uiState: StateFlow<CharacterEquipmentUiState> = _uiState.asStateFlow()

    private var hasLoadedOnce = false

    fun ensureLoaded() {
        if (!hasLoadedOnce && !_uiState.value.isLoading) {
            hasLoadedOnce = true
            refresh()
        }
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(EQUIP_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = parser.parseEquipmentPage(res.body, extraDyn)
            if (parsed.isLoggedIn) equippedGearCache.updateFromEquipmentPage(parsed)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    statusMessage = parsed.message ?: it.statusMessage,
                )
            }
        }
    }

    fun switchEquipmentSet(setNumber: Int) {
        if (_uiState.value.isLoading) return
        val currentPage = _uiState.value.page ?: return
        if (currentPage.activeSet == setNumber) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            val params = LinkedHashMap(currentPage.setFormHiddenInputs)
            params["equip_set"] = setNumber.toString()
            val res = httpClient.postForm(EQUIP_URL, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = parser.parseEquipmentPage(res.body, extraDyn)
            if (parsed.isLoggedIn) equippedGearCache.updateFromEquipmentPage(parsed)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    statusMessage = parsed.message ?: "SET $setNumber",
                )
            }
        }
    }

    fun openSlotPicker(slot: EquipmentSlotItem) {
        if (slot.isUnavailable) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSlotPicker = true, errorMessage = null) }
            val url = slot.clickUrl ?: "$EQUIP_URL&equip_slot=${slot.slotId}"
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoadingSlotPicker = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = parser.parseSlotSelectionPage(res.body, slot.slotId, extraDyn)
            if (!parsed.isLoggedIn) {
                _uiState.update { it.copy(isLoadingSlotPicker = false, isLoggedIn = false) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isLoadingSlotPicker = false,
                    activeSlotPicker = parsed,
                )
            }
        }
    }

    fun dismissSlotPicker() {
        _uiState.update { it.copy(activeSlotPicker = null) }
    }

    fun equipCandidate(equipId: Long) {
        val picker = _uiState.value.activeSlotPicker ?: return
        submitSlotAction(picker = picker, action = "equip", equipId = equipId)
    }

    fun unequipCurrentSlot() {
        val picker = _uiState.value.activeSlotPicker ?: return
        submitSlotAction(picker = picker, action = "unequip", equipId = null)
    }

    private fun submitSlotAction(
        picker: EquipSlotSelectionPage,
        action: String,
        equipId: Long?,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isLoadingSlotPicker = true, errorMessage = null) }
            val params = LinkedHashMap(picker.hiddenInputs)
            params["equip_slot"] = picker.slotId.toString()
            params["action"] = action
            if (equipId != null) {
                params["eqids[]"] = equipId.toString()
            }
            val res = httpClient.postForm(picker.formAction, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingSlotPicker = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = parser.parseEquipmentPage(res.body, extraDyn)
            if (parsed.isLoggedIn) equippedGearCache.updateFromEquipmentPage(parsed)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoadingSlotPicker = false,
                    activeSlotPicker = null,
                    isLoggedIn = parsed.isLoggedIn,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    statusMessage = parsed.message,
                )
            }
        }
    }

    /**
     * Open Equipment Detail Sheet.
     * Shows [inlineDetail] immediately if available, and fetches `/equip/<id>/<key>` when [equipKey] is present
     * to populate full details and owner/drop info.
     */
    fun openEquipmentDetail(
        equipId: Long?,
        equipKey: String?,
        inlineDetail: EquipmentDetail?,
    ) {
        if (inlineDetail == null && (equipId == null || equipKey.isNullOrBlank())) {
            _uiState.update {
                it.copy(
                    detailSheetOpen = true,
                    isLoadingDetail = false,
                    activeDetail = null,
                    detailError = "no_key",
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                detailSheetOpen = true,
                activeDetail = inlineDetail,
                detailError = null,
                isLoadingDetail = equipId != null && !equipKey.isNullOrBlank(),
            )
        }

        if (equipId != null && !equipKey.isNullOrBlank()) {
            viewModelScope.launch {
                val url = "$BASE_URL/equip/$equipId/$equipKey"
                val res = httpClient.get(url)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            detailError = if (it.activeDetail == null) (res.errorMessage ?: "HTTP ${res.statusCode}") else null,
                        )
                    }
                    return@launch
                }
                val detail = parser.parseEquipDetailPage(res.body, equipId = equipId, equipKey = equipKey)
                _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        activeDetail = detail,
                        detailError = null,
                    )
                }
            }
        }
    }

    fun dismissDetailSheet() {
        _uiState.update {
            it.copy(
                detailSheetOpen = false,
                isLoadingDetail = false,
                activeDetail = null,
                detailError = null,
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private suspend fun fetchDynEquipMap(html: String): Map<Long, DynEquipData> {
        val urls = parser.extractDynJsUrls(html)
        if (urls.isEmpty()) return emptyMap()
        val merged = linkedMapOf<Long, DynEquipData>()
        coroutineScope {
            urls.map { url ->
                async {
                    runCatching { httpClient.get(url) }.getOrNull()
                }
            }.awaitAll().forEach { jsRes ->
                if (jsRes != null && jsRes.isSuccess && jsRes.body.isNotBlank()) {
                    merged.putAll(parser.parseDynEquipMap(jsRes.body))
                }
            }
        }
        return merged
    }

    companion object {
        const val BASE_URL = "https://hentaiverse.org"
        const val EQUIP_URL = "https://hentaiverse.org/?s=Character&ss=eq"
    }
}

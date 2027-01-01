package com.hv.pocket.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.DynEquipData
import com.hv.pocket.feature.character.data.EquipSlotSelectionPage
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentDetailCache
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquipmentSlotItem
import com.hv.pocket.feature.character.data.EquippedAbilitiesCache
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.GearAbilityConsistencyReport
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilityProgress
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilitySwitchResult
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
    // Gear <-> Abilities consistency check & smart switch
    val abilityConsistencyReport: GearAbilityConsistencyReport? = null,
    val currentWorldIsIsekai: Boolean = false,
    val smartSwitchProgress: SmartAbilityProgress? = null,
    val smartSwitchResult: SmartAbilitySwitchResult? = null,
)

@HiltViewModel
class CharacterEquipmentViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: EquipmentParser,
    private val detailCache: EquipmentDetailCache,
    private val equippedGearCache: EquippedGearCache,
    private val equippedAbilitiesCache: EquippedAbilitiesCache,
    private val smartAbilitySwitchCoordinator: SmartAbilitySwitchCoordinator,
    private val overviewRepository: com.hv.pocket.feature.character.data.CharacterOverviewRepository,
) : ViewModel() {

    fun cacheInlineDetail(detail: EquipmentDetail?) {
        if (detail != null) detailCache.put(detail)
    }

    private val _uiState = MutableStateFlow(CharacterEquipmentUiState())
    val uiState: StateFlow<CharacterEquipmentUiState> = _uiState.asStateFlow()

    /** 角色概览快照（提供等级、主属性、魔法熟练度，供装备页法师伤害计算器与装备缩放使用）。 */
    val overviewPage: StateFlow<com.hv.pocket.feature.character.data.CharacterOverviewPage?> = overviewRepository.state
        .let { flow ->
            kotlinx.coroutines.flow.MutableStateFlow(flow.value.page).also { out ->
                viewModelScope.launch {
                    flow.collect { out.value = it.page }
                }
            }
        }

    /** 当前玩家等级（用于装备对比时对无等级装备默认按当前玩家等级缩放）。 */
    val playerLevel: StateFlow<Int?> = overviewRepository.state
        .let { flow ->
            kotlinx.coroutines.flow.MutableStateFlow(flow.value.page?.levelNumber).also { out ->
                viewModelScope.launch {
                    flow.collect { out.value = it.page?.levelNumber }
                }
            }
        }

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
            if (parsed.isLoggedIn) checkAbilityConsistencyAsync(parsed, forceFetch = true)
        }
    }

    /** 检查当前装备套装/武器流派与已槽位技能是否一致（优先复用缓存，无阻塞）。 */
    fun recheckAbilityConsistency(forceFetchAbilities: Boolean = false) {
        val currentPage = _uiState.value.page ?: return
        checkAbilityConsistencyAsync(currentPage, forceFetchAbilities)
    }

    private fun checkAbilityConsistencyAsync(
        eqPage: CharacterEquipmentPage,
        forceFetch: Boolean = false,
    ) {
        if (!eqPage.isLoggedIn || eqPage.slots.isEmpty()) return
        viewModelScope.launch {
            val isIsekai = smartAbilitySwitchCoordinator.currentIsIsekai()
            val abilitySlots = runCatching { equippedAbilitiesCache.getOrFetch(force = forceFetch) }.getOrNull()
                ?: return@launch
            val report = GearAbilityConsistencyChecker.check(eqPage.slots, abilitySlots)
            _uiState.update {
                it.copy(
                    abilityConsistencyReport = report,
                    currentWorldIsIsekai = isIsekai,
                )
            }
        }
    }

    /** 一键智能配置独立技能槽位（全程锁定当前世界，绝不消耗技能点）。 */
    fun runSmartAbilitySwitch() {
        val currentPage = _uiState.value.page ?: return
        if (_uiState.value.smartSwitchProgress != null) return
        viewModelScope.launch {
            val lockedIsIsekai = smartAbilitySwitchCoordinator.currentIsIsekai()
            val result = smartAbilitySwitchCoordinator.execute(
                equipmentPage = currentPage,
                lockedIsIsekai = lockedIsIsekai,
                onProgress = { prog ->
                    _uiState.update { it.copy(smartSwitchProgress = prog) }
                },
            )
            _uiState.update {
                it.copy(
                    smartSwitchProgress = null,
                    smartSwitchResult = result,
                    abilityConsistencyReport = result.updatedReport ?: it.abilityConsistencyReport,
                    currentWorldIsIsekai = lockedIsIsekai,
                )
            }
        }
    }

    fun dismissSmartSwitchResult() {
        _uiState.update { it.copy(smartSwitchResult = null) }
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
            // 三套装备切换后整套装备都会变：强制重同步一次，避免页面未给出槽位时缓存停留在旧套装
            if (parsed.slots.isEmpty()) equippedGearCache.syncFromServer(force = true)
            // 主页标题的警告（主手未装备等）来自角色概览页，切换套装后必须一起刷新，否则提示与实际装备脱节
            runCatching { overviewRepository.refreshCharacter() }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    // 切换套装属于常规操作：不再弹任何状态提示，失败时才走 errorMessage
                    statusMessage = null,
                )
            }
            if (parsed.isLoggedIn) checkAbilityConsistencyAsync(parsed, forceFetch = true)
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
            // 换装同样会改变「主手/副手是否为空」等状态，主页警告需要同步刷新
            runCatching { overviewRepository.refreshCharacter() }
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
            if (parsed.isLoggedIn) checkAbilityConsistencyAsync(parsed)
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

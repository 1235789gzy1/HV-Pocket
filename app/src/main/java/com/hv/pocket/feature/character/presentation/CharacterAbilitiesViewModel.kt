package com.hv.pocket.feature.character.presentation

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.AbilityCategoryTab
import com.hv.pocket.feature.character.data.CharacterAbilitiesPage
import com.hv.pocket.feature.character.data.CharacterSubPagesParser
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.CrossSetSyncMeta
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.CrossSetSyncResult
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilityProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class CharacterAbilitiesUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val currentUrl: String = CharacterAbilitiesViewModel.ABILITIES_URL,
    val page: CharacterAbilitiesPage = CharacterAbilitiesPage(),
    val spriteSheets: Map<String, ImageBitmap> = emptyMap(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    // 独立技能配置下的「一键同步通用技能到其他套装」
    val syncMeta: CrossSetSyncMeta? = null,
    val showSyncPrompt: Boolean = false,
    val syncPromptReasonName: String? = null,
    val syncProgress: SmartAbilityProgress? = null,
    val syncResult: CrossSetSyncResult? = null,
)

@HiltViewModel
class CharacterAbilitiesViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val spriteRepository: com.hv.pocket.feature.character.data.AbilitySpriteRepository,
    private val equippedAbilitiesCache: com.hv.pocket.feature.character.data.EquippedAbilitiesCache,
    private val smartAbilitySwitchCoordinator: SmartAbilitySwitchCoordinator,
) : ViewModel() {

    private val spriteCache = ConcurrentHashMap<String, ImageBitmap>()
    private val observedAbilityIds = ConcurrentHashMap<String, String>()
    private val _uiState = MutableStateFlow(CharacterAbilitiesUiState(isLoading = true))
    val uiState: StateFlow<CharacterAbilitiesUiState> = _uiState.asStateFlow()

    init {
        refresh()
        refreshSyncMetaAsync()
    }

    private fun refreshSyncMetaAsync() {
        viewModelScope.launch {
            val meta = runCatching { smartAbilitySwitchCoordinator.loadCrossSetSyncMeta() }.getOrNull()
            if (meta != null) {
                _uiState.update { it.copy(syncMeta = meta) }
            }
        }
    }

    /** 仅当在独立技能模式下「改动了非护甲/非武器精通的通用技能槽位」时触发轻量同步提醒（升级技能绝不触发）。 */
    private fun maybeTriggerSyncPrompt(changedAbilityNameEn: String?) {
        val meta = _uiState.value.syncMeta ?: return
        if (!meta.canSyncOtherSets) return
        if (!changedAbilityNameEn.isNullOrBlank() && smartAbilitySwitchCoordinator.isArmorOrWeaponAbility(changedAbilityNameEn)) {
            return
        }
        _uiState.update {
            it.copy(
                showSyncPrompt = true,
                syncPromptReasonName = changedAbilityNameEn?.takeIf { n -> n.isNotBlank() },
            )
        }
    }

    fun openSyncDialogManually() {
        if (_uiState.value.syncMeta?.canSyncOtherSets != true) return
        _uiState.update { it.copy(showSyncPrompt = true, syncPromptReasonName = null) }
    }

    fun dismissSyncPrompt() {
        _uiState.update { it.copy(showSyncPrompt = false, syncPromptReasonName = null) }
    }

    fun dismissSyncResult() {
        _uiState.update { it.copy(syncResult = null) }
    }

    fun executeSyncToOtherSets(
        targetSets: List<Int>,
        skipArmorAbilities: Boolean,
        skipWeaponAbilities: Boolean,
    ) {
        val st = _uiState.value
        val meta = st.syncMeta ?: return
        if (st.syncProgress != null || targetSets.isEmpty()) return
        val sourceSlots = st.page.slots
        if (sourceSlots.isEmpty()) return

        _uiState.update { it.copy(showSyncPrompt = false, syncPromptReasonName = null) }
        viewModelScope.launch {
            val result = smartAbilitySwitchCoordinator.syncGeneralAbilitiesToOtherSets(
                sourceSlots = sourceSlots,
                sourceSet = meta.activeSet,
                targetSets = targetSets,
                lockedIsIsekai = meta.isIsekai,
                skipArmorAbilities = skipArmorAbilities,
                skipWeaponAbilities = skipWeaponAbilities,
                onProgress = { prog ->
                    _uiState.update { it.copy(syncProgress = prog) }
                },
            )
            _uiState.update {
                it.copy(
                    syncProgress = null,
                    syncResult = result,
                )
            }
            refresh()
        }
    }

    fun refresh(url: String = _uiState.value.currentUrl) {
        if (_uiState.value.isSubmitting) return
        refreshSyncMetaAsync()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, currentUrl = url, errorMessage = null) }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseAbilities(res.body, url) }
                recordObservedAbilityIds(parsed)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        page = parsed,
                        spriteSheets = spriteCache.toMap(),
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
                loadMissingSpriteSheets(parsed)
            }
        }
    }

    fun selectCategory(tab: AbilityCategoryTab) {
        if (tab.url == _uiState.value.currentUrl && !_uiState.value.isLoading) return
        refresh(tab.url)
    }

    /** 升级技能（#form_unlockability -> unlock_ability） */
    fun upgradeAbility(abilityId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank()) return
        val prevPage = _uiState.value.page
        val prevAb = prevPage.abilities.firstOrNull { it.id == abilityId }
        val prevLevel = prevPage.playerLevel
        val reqLevel = prevAb?.nextLevelReq
        if (prevLevel != null && reqLevel != null && reqLevel > 0 && prevLevel < reqLevel) {
            _uiState.update {
                it.copy(statusMessage = "等级不足：需要 Lv.$reqLevel（当前 Lv.$prevLevel）")
            }
            return
        }
        submitPost(
            params = mapOf("unlock_ability" to abilityId),
            fallbackMessage = { parsed ->
                val nextAb = parsed.abilities.firstOrNull { it.id == abilityId }
                val tierUnchanged = prevAb != null && nextAb != null && nextAb.currentTier <= prevAb.currentTier
                if (tierUnchanged) {
                    val lvHint = reqLevel?.takeIf { it > 0 }?.let { "（需 Lv.$it）" }.orEmpty()
                    "技能升级未生效：请检查角色等级$lvHint 或技能点是否满足要求"
                } else {
                    null
                }
            },
        )
    }

    /** 重置单个技能（#form_resetability -> reset_ability） */
    fun resetAbility(abilityId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank()) return
        submitPost(mapOf("reset_ability" to abilityId))
    }

    /** 重置全部技能与精通点（#form_resetall -> reset_all=1） */
    fun resetAllAbilities() {
        if (_uiState.value.isSubmitting) return
        submitPost(mapOf("reset_all" to "1"))
    }

    /** 消耗精通点解锁技能槽位（#form_unlockslot -> unlock_slot） */
    fun unlockSlot(slotId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank()) return
        submitPost(mapOf("unlock_slot" to slotId))
    }

    /** 先解锁目标槽位，解锁成功后自动将指定技能填入该槽位。 */
    fun unlockAndEquipSlot(slotId: String, abilityId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank() || abilityId.isBlank()) return
        val url = _uiState.value.currentUrl
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val unlockRes = httpClient.postForm(url, mapOf("unlock_slot" to slotId))
            if (!unlockRes.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = unlockRes.errorMessage ?: "HTTP ${unlockRes.statusCode}")
                }
                return@launch
            }
            val afterUnlock = withContext(Dispatchers.Default) { parser.parseAbilities(unlockRes.body, url) }
            recordObservedAbilityIds(afterUnlock)
            val unlockedOk = afterUnlock.slots.firstOrNull { it.slotId == slotId }?.isLocked == false
            if (!unlockedOk) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = afterUnlock,
                        spriteSheets = spriteCache.toMap(),
                        statusMessage = afterUnlock.serverMessage,
                    )
                }
                loadMissingSpriteSheets(afterUnlock)
                return@launch
            }
            val equipRes = httpClient.postForm(
                url,
                mapOf("equip_slot" to slotId, "equip_ability" to abilityId),
            )
            if (!equipRes.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = afterUnlock,
                        spriteSheets = spriteCache.toMap(),
                        errorMessage = equipRes.errorMessage ?: "HTTP ${equipRes.statusCode}",
                    )
                }
                loadMissingSpriteSheets(afterUnlock)
                return@launch
            }
            val afterEquip = withContext(Dispatchers.Default) { parser.parseAbilities(equipRes.body, url) }
            recordObservedAbilityIds(afterEquip)
            val equippedName = afterEquip.slots.firstOrNull { it.slotId == slotId }?.name
                ?: afterEquip.abilities.firstOrNull { it.id == abilityId }?.name
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    page = afterEquip,
                    spriteSheets = spriteCache.toMap(),
                    statusMessage = afterEquip.serverMessage,
                )
            }
            loadMissingSpriteSheets(afterEquip)
            maybeTriggerSyncPrompt(equippedName)
        }
    }

    /** 装备技能到指定同色槽位（#form_equipslot -> equip_slot + equip_ability） */
    fun equipAbility(abilityId: String, slotId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank() || slotId.isBlank()) return
        val abilityName = _uiState.value.page.abilities.firstOrNull { it.id == abilityId }?.name
        submitPost(
            params = mapOf(
                "equip_slot" to slotId,
                "equip_ability" to abilityId,
            ),
            onSuccess = { parsed ->
                val resolved = parsed.slots.firstOrNull { it.slotId == slotId }?.name?.takeIf { it.isNotBlank() }
                    ?: abilityName
                maybeTriggerSyncPrompt(resolved)
            },
        )
    }

    /** 从指定槽位卸下技能（#form_equipslot -> equip_slot + equip_ability=0） */
    fun unequipSlot(slotId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank()) return
        val removedName = _uiState.value.page.slots.firstOrNull { it.slotId == slotId }?.name
        submitPost(
            params = mapOf(
                "equip_slot" to slotId,
                "equip_ability" to "0",
            ),
            onSuccess = { maybeTriggerSyncPrompt(removedName) },
        )
    }

    /**
     * 长按拖动调整同色技能槽位（支持插入式顺序重排）：
     * - 拖到空槽：先卸下源槽，再装备到目标槽；
     * - 拖到已装备槽：将源技能插入目标位置，区间内其余槽位顺延平移（而非仅两两互换）。
     */
    fun moveOrSwapSlot(
        source: com.hv.pocket.feature.character.data.AbilitySlotEntry,
        target: com.hv.pocket.feature.character.data.AbilitySlotEntry,
    ) {
        if (_uiState.value.isSubmitting) return
        if (source.isLocked || target.isLocked || source.isEmpty) return
        if (source.slotType != target.slotType || source.slotId == target.slotId) return

        val unlockedSameColor = _uiState.value.page.slots.filter {
            !it.isLocked && it.slotType == source.slotType
        }
        val srcIdx = unlockedSameColor.indexOfFirst { it.slotId == source.slotId }
        val dstIdx = unlockedSameColor.indexOfFirst { it.slotId == target.slotId }

        val steps = if (target.isEmpty || srcIdx < 0 || dstIdx < 0) {
            val sourceAbId = resolveAbilityId(source)
            if (sourceAbId.isNullOrBlank()) {
                _uiState.update { it.copy(statusMessage = "未识别到技能 ID，请先切换一次对应技能分类后再拖动") }
                return
            }
            listOf(
                mapOf("equip_slot" to source.slotId, "equip_ability" to "0"),
                mapOf("equip_slot" to target.slotId, "equip_ability" to sourceAbId),
            )
        } else {
            // 区间内所有涉及槽位做插入式平移：先校验涉及的已装备技能 ID 全部已知
            val rangeStart = minOf(srcIdx, dstIdx)
            val rangeEnd = maxOf(srcIdx, dstIdx)
            val affectedSlots = unlockedSameColor.subList(rangeStart, rangeEnd + 1)
            val abIdsBySlot = affectedSlots.associate { s ->
                s.slotId to if (s.isEmpty) null else resolveAbilityId(s)
            }
            if (affectedSlots.any { !it.isEmpty && abIdsBySlot[it.slotId].isNullOrBlank() }) {
                _uiState.update { it.copy(statusMessage = "区间内存在未识别 ID 的技能，请先切换一次对应技能分类后再拖动") }
                return
            }
            val desiredAbIds = affectedSlots.map { abIdsBySlot[it.slotId] }.toMutableList()
            val relSrc = srcIdx - rangeStart
            val relDst = dstIdx - rangeStart
            val moved = desiredAbIds.removeAt(relSrc)
            desiredAbIds.add(relDst, moved)

            buildList {
                // 先释放源槽，随后按从源侧向目标侧的顺序依次写入，保证每个技能写入新槽时旧槽不会冲突
                add(mapOf("equip_slot" to source.slotId, "equip_ability" to "0"))
                val writeOrder = if (relSrc > relDst) {
                    (relSrc downTo relDst).toList()
                } else {
                    (relSrc..relDst).toList()
                }
                for (i in writeOrder) {
                    val slotId = affectedSlots[i].slotId
                    val abId = desiredAbIds[i]
                    add(mapOf("equip_slot" to slotId, "equip_ability" to (abId ?: "0")))
                }
            }
        }

        val url = _uiState.value.currentUrl
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            var lastBody: String? = null
            for (params in steps) {
                val res = httpClient.postForm(url, params)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                    }
                    return@launch
                }
                lastBody = res.body
            }
            val body = lastBody ?: return@launch
            val parsed = withContext(Dispatchers.Default) { parser.parseAbilities(body, url) }
            recordObservedAbilityIds(parsed)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    page = parsed,
                    spriteSheets = spriteCache.toMap(),
                    statusMessage = parsed.serverMessage,
                )
            }
            loadMissingSpriteSheets(parsed)
        }
    }

    private fun resolveAbilityId(slot: com.hv.pocket.feature.character.data.AbilitySlotEntry): String? {
        val key = slot.name.trim().lowercase()
        return slot.equippedAbilityId.takeIf { it.isNotBlank() }
            ?: observedAbilityIds[key]
            ?: _uiState.value.page.abilities.firstOrNull { it.name.equals(slot.name, ignoreCase = true) }?.id?.takeIf { it.isNotBlank() }
            ?: com.hv.pocket.core.hv.i18n.AbilityDictZh.findAbilityId(slot.name)
    }

    private fun recordObservedAbilityIds(page: CharacterAbilitiesPage) {
        viewModelScope.launch { equippedAbilitiesCache.updateFromPage(page) }
        page.abilities.forEach { ab ->
            if (ab.name.isNotBlank() && ab.id.isNotBlank()) {
                observedAbilityIds[ab.name.trim().lowercase()] = ab.id
            }
        }
    }

    private fun submitPost(
        params: Map<String, String>,
        fallbackMessage: ((CharacterAbilitiesPage) -> String?)? = null,
        onSuccess: ((CharacterAbilitiesPage) -> Unit)? = null,
    ) {
        val url = _uiState.value.currentUrl
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseAbilities(res.body, url) }
                recordObservedAbilityIds(parsed)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        spriteSheets = spriteCache.toMap(),
                        statusMessage = parsed.serverMessage ?: fallbackMessage?.invoke(parsed),
                    )
                }
                loadMissingSpriteSheets(parsed)
                onSuccess?.invoke(parsed)
            }
        }
    }

    /** 并行拉取并缓存本页所需的 HV 技能雪碧图（复用代理与会话 Cookie）。 */
    private fun loadMissingSpriteSheets(page: CharacterAbilitiesPage) {
        val urls = buildSet {
            page.slots.forEach { if (it.iconSheetUrl.isNotBlank()) add(it.iconSheetUrl) }
            page.abilities.forEach { if (it.iconSheetUrl.isNotBlank()) add(it.iconSheetUrl) }
        }
        spriteCache.putAll(spriteRepository.cached(urls))
        _uiState.update { it.copy(spriteSheets = spriteCache.toMap()) }
        val missing = urls.filter { !spriteCache.containsKey(it) }
        if (missing.isEmpty()) return

        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                missing.map { url ->
                    async {
                        val bmp = spriteRepository.load(url) ?: return@async null
                        url to bmp
                    }
                }.awaitAll().filterNotNull()
            }
            if (loaded.isNotEmpty()) {
                loaded.forEach { (url, bmp) -> spriteCache[url] = bmp }
                _uiState.update { it.copy(spriteSheets = spriteCache.toMap()) }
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

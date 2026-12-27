package com.hv.pocket.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterOverviewRepository
import com.hv.pocket.feature.character.data.DynEquipData
import com.hv.pocket.feature.character.data.EquipSlotSelectionPage
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.AdvisorConfig
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.AdvisorOutput
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildRecommendation
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.CharacterBaseline
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.ContentScenario
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.EvaluationMode
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.LoadoutPlan
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.SlotCandidate
import com.hv.pocket.feature.character.domain.MageDamageCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class LoadoutAdvisorUiState(
    val isScanning: Boolean = false,
    val scanDone: Int = 0,
    val scanTotal: Int = 7,
    val isComputing: Boolean = false,
    val isApplying: Boolean = false,
    val applyDone: Int = 0,
    val applyTotal: Int = 0,
    val isLoggedIn: Boolean = true,
    val equipPage: CharacterEquipmentPage? = null,
    val recommendations: List<BuildRecommendation> = emptyList(),
    val config: AdvisorConfig = AdvisorConfig(),
    val output: AdvisorOutput? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class LoadoutAdvisorViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: EquipmentParser,
    private val equippedGearCache: EquippedGearCache,
    private val overviewRepository: CharacterOverviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoadoutAdvisorUiState())
    val uiState: StateFlow<LoadoutAdvisorUiState> = _uiState.asStateFlow()

    private var hasScannedOnce = false
    private var cachedCandidatesBySlot: Map<Int, List<SlotCandidate>> = emptyMap()
    private var cachedSlotPickers: Map<Int, EquipSlotSelectionPage> = emptyMap()
    private var cachedHvSlotIdByLogical: Map<Int, Int> = emptyMap()
    private var adviseJob: Job? = null

    fun ensureScanned() {
        if (!hasScannedOnce && !_uiState.value.isScanning) {
            hasScannedOnce = true
            scanAllSlots()
        }
    }

    fun scanAllSlots() {
        if (_uiState.value.isScanning || _uiState.value.isApplying) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanDone = 0,
                    scanTotal = 7,
                    errorMessage = null,
                    statusMessage = null,
                )
            }

            if (overviewRepository.state.value.page == null) {
                runCatching { overviewRepository.refreshCharacter() }
            }

            val eqRes = httpClient.get(EQUIP_URL)
            if (!eqRes.isSuccess) {
                _uiState.update {
                    it.copy(isScanning = false, errorMessage = eqRes.errorMessage ?: "HTTP ${eqRes.statusCode}")
                }
                return@launch
            }
            val eqDyn = fetchDynMap(eqRes.body)
            val eqPage = parser.parseEquipmentPage(eqRes.body, eqDyn)
            if (!eqPage.isLoggedIn) {
                _uiState.update { it.copy(isScanning = false, isLoggedIn = false) }
                return@launch
            }
            equippedGearCache.updateFromEquipmentPage(eqPage)

            val slotCount = eqPage.slots.size.coerceAtLeast(1)
            _uiState.update { it.copy(equipPage = eqPage, scanTotal = slotCount) }

            val candidatesBySlot = linkedMapOf<Int, List<SlotCandidate>>()
            val pickersBySlot = linkedMapOf<Int, EquipSlotSelectionPage>()
            val hvSlotIdByLogical = linkedMapOf<Int, Int>()
            var done = 0

            eqPage.slots.forEachIndexed { idx, slot ->
                val logicalSlot = toLogicalSlot(slot.slotId, slot.slotName, idx)
                hvSlotIdByLogical[logicalSlot] = slot.slotId
                val slotCandidates = mutableListOf<SlotCandidate>()
                if (!slot.isEmpty && !slot.isUnavailable && slot.equipId != null) {
                    slotCandidates += SlotCandidate(
                        slotId = logicalSlot,
                        slotName = slot.slotName,
                        equipId = slot.equipId,
                        equipKey = slot.equipKey,
                        name = slot.itemName,
                        quality = slot.quality,
                        detail = slot.inlineDetail,
                        isCurrentlyEquipped = true,
                        isUnavailable = slot.itemName.trimStart().startsWith("▲"),
                    )
                }

                if (!slot.isUnavailable) {
                    val url = slot.clickUrl ?: "$EQUIP_URL&equip_slot=${slot.slotId}"
                    val res = runCatching { httpClient.get(url) }.getOrNull()
                    if (res != null && res.isSuccess) {
                        val dyn = fetchDynMap(res.body)
                        val picker = parser.parseSlotSelectionPage(res.body, slot.slotId, dyn)
                        if (picker.isLoggedIn) {
                            pickersBySlot[logicalSlot] = picker
                            picker.candidates.forEach { cand ->
                                val isCur = slot.equipId != null && cand.equipId == slot.equipId
                                slotCandidates += SlotCandidate(
                                    slotId = logicalSlot,
                                    slotName = slot.slotName,
                                    equipId = cand.equipId,
                                    equipKey = cand.equipKey,
                                    name = cand.name,
                                    quality = cand.quality,
                                    detail = cand.inlineDetail,
                                    isCurrentlyEquipped = isCur || cand.isEquipped,
                                    isUnavailable = cand.name.trimStart().startsWith("▲"),
                                )
                            }
                        }
                    }
                }
                candidatesBySlot[logicalSlot] = slotCandidates.distinctBy { it.equipId }
                done++
                _uiState.update { it.copy(scanDone = done) }
            }

            cachedCandidatesBySlot = candidatesBySlot
            cachedSlotPickers = pickersBySlot
            cachedHvSlotIdByLogical = hvSlotIdByLogical

            val baseline = buildBaseline(eqPage, candidatesBySlot)
            val recs = withContext(Dispatchers.Default) {
                LoadoutAdvisorEngine.detectSuitableBuilds(candidatesBySlot, baseline.playerLevel)
            }
            val autoProfile = recs.firstOrNull { it.isCurrentWeaponMatch || it.hasAnyWeapon }?.profile
                ?: _uiState.value.config.profile

            val syncedConfig = _uiState.value.config.copy(
                profile = autoProfile,
                targetMonsterLevel = baseline.playerLevel.coerceIn(1, 500),
                baseline = baseline,
            )
            _uiState.update {
                it.copy(
                    isScanning = false,
                    isComputing = true,
                    recommendations = recs,
                    config = syncedConfig,
                )
            }
            runAdviseAsync(syncedConfig)
        }
    }

    private fun buildBaseline(
        eqPage: CharacterEquipmentPage,
        candidatesBySlot: Map<Int, List<SlotCandidate>>,
    ): CharacterBaseline {
        val ov = overviewRepository.state.value.page
        val lv = (ov?.levelNumber ?: 450).coerceIn(1, 500)
        val snap = MageDamageCalculator.extractSnapshot(eqPage, ov)

        val numRegex = Regex("""[-+]?\d+(?:,\d+)*(?:\.\d+)?""")
        fun pNum(raw: String?): Double =
            raw?.let { numRegex.find(it)?.value?.replace(",", "")?.toDoubleOrNull() } ?: 0.0

        // 反推当前已穿装备带来的 MACC 与法系熟练度，得到真实裸基线
        var curMacc = 0.0
        var curElemProf = 0.0
        var curDivProf = 0.0
        var curForbProf = 0.0
        candidatesBySlot.values.mapNotNull { list -> list.firstOrNull { it.isCurrentlyEquipped }?.detail }
            .forEach { det ->
                det.combatStats.forEach { st ->
                    val k = st.label.trim().lowercase()
                    if (k.contains("magic accuracy") || k == "macc") curMacc += pNum(st.value)
                }
                det.statGroups.forEach { grp ->
                    if (grp.title.contains("proficiency", ignoreCase = true)) {
                        grp.entries.forEach { st ->
                            val k = st.label.trim().lowercase()
                            when {
                                k.contains("elemental") -> curElemProf += pNum(st.value)
                                k.contains("divine") -> curDivProf += pNum(st.value)
                                k.contains("forbidden") -> curForbProf += pNum(st.value)
                            }
                        }
                    }
                }
            }

        return CharacterBaseline(
            playerLevel = lv,
            baseMagicAccuracy = (snap.magicAccuracy - curMacc).coerceAtLeast(80.0),
            baseElementalProf = (snap.elementalProf - curElemProf).coerceAtLeast(0.0),
            baseDivineProf = (snap.divineProf - curDivProf).coerceAtLeast(0.0),
            baseForbiddenProf = (snap.forbiddenProf - curForbProf).coerceAtLeast(0.0),
        )
    }

    private fun runAdviseAsync(config: AdvisorConfig) {
        if (cachedCandidatesBySlot.isEmpty()) return
        adviseJob?.cancel()
        adviseJob = viewModelScope.launch {
            _uiState.update { it.copy(isComputing = true) }
            val out = withContext(Dispatchers.Default) {
                LoadoutAdvisorEngine.advise(cachedCandidatesBySlot, config)
            }
            _uiState.update { it.copy(isComputing = false, output = out) }
        }
    }

    fun updateConfig(transform: (AdvisorConfig) -> AdvisorConfig) {
        val next = transform(_uiState.value.config)
        _uiState.update { it.copy(config = next) }
        runAdviseAsync(next)
    }

    fun setProfile(profile: BuildProfile) = updateConfig { it.copy(profile = profile) }
    fun setScenario(scenario: ContentScenario) = updateConfig { it.copy(scenario = scenario) }
    fun setEvalMode(mode: EvaluationMode) = updateConfig { it.copy(evalMode = mode) }
    fun setNitenSlowSpeedMode(enabled: Boolean) = updateConfig { it.copy(nitenSlowSpeedMode = enabled) }
    fun setExcludeUnavailable(enabled: Boolean) = updateConfig { it.copy(excludeUnavailable = enabled) }
    fun toggleLockedSlot(slotId: Int) = updateConfig { cfg ->
        val next = if (slotId in cfg.lockedSlots) cfg.lockedSlots - slotId else cfg.lockedSlots + slotId
        cfg.copy(lockedSlots = next)
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun applyPlan(plan: LoadoutPlan, isZh: Boolean) {
        if (_uiState.value.isApplying || _uiState.value.isScanning) return
        val curSlots = _uiState.value.equipPage?.slots.orEmpty()
            .mapIndexed { idx, s -> toLogicalSlot(s.slotId, s.slotName, idx) to s }
            .toMap()

        data class SlotStep(val logicalSlot: Int, val targetEquipId: Long?)
        val steps = mutableListOf<SlotStep>()

        val curOff = curSlots[2]?.equipId
        val targetOff = plan.slots[2]?.equipId
        if (targetOff == null && curOff != null) {
            steps += SlotStep(2, null)
        }
        val curMain = curSlots[1]?.equipId
        val targetMain = plan.slots[1]?.equipId
        if (targetMain != null && targetMain != curMain) {
            steps += SlotStep(1, targetMain)
        }
        if (targetOff != null && targetOff != curOff) {
            steps += SlotStep(2, targetOff)
        }
        for (logicalSlot in 3..7) {
            val curId = curSlots[logicalSlot]?.equipId
            val targetId = plan.slots[logicalSlot]?.equipId
            if (targetId != null && targetId != curId) {
                steps += SlotStep(logicalSlot, targetId)
            }
        }

        if (steps.isEmpty()) {
            _uiState.update {
                it.copy(statusMessage = if (isZh) "当前穿戴已与该方案完全一致" else "Current gear already matches this plan")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isApplying = true,
                    applyDone = 0,
                    applyTotal = steps.size,
                    errorMessage = null,
                    statusMessage = null,
                )
            }
            var applied = 0
            for (step in steps) {
                val hvSlotId = cachedHvSlotIdByLogical[step.logicalSlot] ?: defaultHvSlotId(step.logicalSlot)
                val picker = cachedSlotPickers[step.logicalSlot] ?: run {
                    val res = runCatching { httpClient.get("$EQUIP_URL&equip_slot=$hvSlotId") }.getOrNull()
                    res?.takeIf { it.isSuccess }?.let { parser.parseSlotSelectionPage(it.body, hvSlotId, emptyMap()) }
                }
                if (picker == null) continue
                val params = LinkedHashMap(picker.hiddenInputs)
                params["equip_slot"] = hvSlotId.toString()
                if (step.targetEquipId != null) {
                    params["action"] = "equip"
                    params["eqids[]"] = step.targetEquipId.toString()
                } else {
                    params["action"] = "unequip"
                }
                val res = httpClient.postForm(picker.formAction, params)
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(isApplying = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                    }
                    return@launch
                }
                applied++
                _uiState.update { it.copy(applyDone = applied) }
            }

            val refreshRes = runCatching { httpClient.get(EQUIP_URL) }.getOrNull()
            if (refreshRes != null && refreshRes.isSuccess) {
                val dyn = fetchDynMap(refreshRes.body)
                val parsed = parser.parseEquipmentPage(refreshRes.body, dyn)
                if (parsed.isLoggedIn) {
                    equippedGearCache.updateFromEquipmentPage(parsed)
                    val curByLogical = parsed.slots.mapIndexed { idx, s ->
                        toLogicalSlot(s.slotId, s.slotName, idx) to s.equipId
                    }.toMap()
                    cachedCandidatesBySlot = cachedCandidatesBySlot.mapValues { (logicalSid, list) ->
                        val activeId = curByLogical[logicalSid]
                        list.map { it.copy(isCurrentlyEquipped = activeId != null && it.equipId == activeId) }
                    }
                    val newBaseline = buildBaseline(parsed, cachedCandidatesBySlot)
                    val recs = withContext(Dispatchers.Default) {
                        LoadoutAdvisorEngine.detectSuitableBuilds(cachedCandidatesBySlot, newBaseline.playerLevel)
                    }
                    val updatedCfg = _uiState.value.config.copy(baseline = newBaseline)
                    val recomputed = withContext(Dispatchers.Default) {
                        LoadoutAdvisorEngine.advise(cachedCandidatesBySlot, updatedCfg)
                    }
                    _uiState.update {
                        it.copy(
                            equipPage = parsed,
                            recommendations = recs,
                            config = updatedCfg,
                            output = recomputed,
                        )
                    }
                }
            }
            runCatching { overviewRepository.refreshCharacter() }

            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = if (isZh) "已一键更换 $applied 件装备！" else "Applied $applied gear changes!",
                )
            }
        }
    }

    private suspend fun fetchDynMap(html: String): Map<Long, DynEquipData> = coroutineScope {
        val urls = parser.extractDynJsUrls(html)
        if (urls.isEmpty()) return@coroutineScope emptyMap()
        val combined = linkedMapOf<Long, DynEquipData>()
        urls.map { url ->
            async {
                runCatching { httpClient.get(url) }.getOrNull()
                    ?.takeIf { it.isSuccess }
                    ?.body
                    ?.let { parser.parseDynEquipMap(it) }
                    .orEmpty()
            }
        }.awaitAll().forEach { combined.putAll(it) }
        combined
    }

    companion object {
        private const val EQUIP_URL = "https://hentaiverse.org/?s=Character&ss=eq"

        internal fun toLogicalSlot(hvSlotId: Int, slotName: String, fallbackIndex: Int): Int = when (hvSlotId) {
            1 -> 1
            2 -> 2
            13 -> 3
            11 -> 4
            14 -> 5
            12 -> 6
            15 -> 7
            else -> {
                val n = slotName.lowercase()
                when {
                    n.contains("main") -> 1
                    n.contains("off") -> 2
                    n.contains("helm") || n.contains("head") -> 3
                    n.contains("body") -> 4
                    n.contains("hand") -> 5
                    n.contains("leg") -> 6
                    n.contains("feet") || n.contains("foot") -> 7
                    else -> (fallbackIndex + 1).coerceIn(1, 7)
                }
            }
        }

        internal fun defaultHvSlotId(logicalSlot: Int): Int = when (logicalSlot) {
            1 -> 1
            2 -> 2
            3 -> 13
            4 -> 11
            5 -> 14
            6 -> 12
            7 -> 15
            else -> logicalSlot
        }
    }
}

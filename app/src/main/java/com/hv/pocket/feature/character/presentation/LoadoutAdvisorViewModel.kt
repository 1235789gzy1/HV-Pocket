package com.hv.pocket.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterOverviewRepository
import com.hv.pocket.feature.character.data.DynEquipData
import com.hv.pocket.feature.character.data.EquipSlotSelectionPage
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquippedAbilitiesCache
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.GearAbilityConsistencyReport
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilityProgress
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilitySwitchResult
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
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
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
    val abilityConsistencyReport: GearAbilityConsistencyReport? = null,
    val currentWorldIsIsekai: Boolean = false,
    val smartSwitchProgress: SmartAbilityProgress? = null,
    val smartSwitchResult: SmartAbilitySwitchResult? = null,
    val justAppliedGear: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class LoadoutAdvisorViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: EquipmentParser,
    private val equippedGearCache: EquippedGearCache,
    private val equippedAbilitiesCache: EquippedAbilitiesCache,
    private val smartAbilitySwitchCoordinator: SmartAbilitySwitchCoordinator,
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

                // 副手槽位（logicalSlot == 2）在空主手、双手武器或法杖状态下会被 HV 页面标为 Unavailable，
                // 但直接请求 ?s=Character&ss=eq&equip_slot=2 仍可获取盾牌与副手武器候选，绝不能跳过！
                if (!slot.isUnavailable || logicalSlot == 2) {
                    val url = slot.clickUrl ?: "$EQUIP_URL&equip_slot=${slot.slotId}"
                    val res = runCatching { httpClient.get(url) }.getOrNull()
                    if (res != null && res.isSuccess) {
                        val dyn = fetchDynMap(res.body)
                        val picker = parser.parseSlotSelectionPage(res.body, slot.slotId, dyn)
                        if (picker.isLoggedIn) {
                            pickersBySlot[logicalSlot] = picker
                            picker.candidates.forEach { cand ->
                                // 严格以当前激活套装槽位实际穿戴的 equipId 判断是否「当前已穿戴」；
                                // 不能用 || cand.isEquipped（HV 候选列表里 🗡️ 标记包含其他套装 1/2/3 已穿戴的装备，
                                // 否则切到第 2 套装备时会把第 1 套的装备误认成第 2 套当前穿戴导致换装错乱）。
                                val isCur = slot.equipId != null && cand.equipId == slot.equipId
                                slotCandidates += SlotCandidate(
                                    slotId = logicalSlot,
                                    slotName = slot.slotName,
                                    equipId = cand.equipId,
                                    equipKey = cand.equipKey,
                                    name = cand.name,
                                    quality = cand.quality,
                                    detail = cand.inlineDetail,
                                    isCurrentlyEquipped = isCur,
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
            val autoScenario = if (baseline.isIsekai) ContentScenario.ISEKAI else _uiState.value.config.scenario

            val syncedConfig = _uiState.value.config.copy(
                profile = autoProfile,
                scenario = autoScenario,
                targetMonsterLevel = baseline.playerLevel.coerceIn(1, 500),
                baseline = baseline,
            )
            _uiState.update {
                it.copy(
                    isScanning = false,
                    isComputing = true,
                    recommendations = recs,
                    config = syncedConfig,
                    justAppliedGear = false,
                )
            }
            checkAbilityConsistencyAsync(eqPage)
            runAdviseAsync(syncedConfig)
        }
    }

    fun recheckAbilityConsistency(forceFetchAbilities: Boolean = false) {
        val currentPage = _uiState.value.equipPage ?: return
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
        val currentPage = _uiState.value.equipPage ?: return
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

    private fun buildBaseline(
        eqPage: CharacterEquipmentPage,
        candidatesBySlot: Map<Int, List<SlotCandidate>>,
    ): CharacterBaseline {
        val ov = overviewRepository.state.value.page
        val lv = (ov?.levelNumber ?: 450).coerceIn(1, 500)
        val snap = MageDamageCalculator.extractSnapshot(eqPage, ov)

        val numRegex = Regex("""[-+]?\d+(?:,\d+)*(?:\.\d+)?""")
        fun pNum(raw: String?): Double? =
            raw?.let { numRegex.find(it)?.value?.replace(",", "")?.toDoubleOrNull() }

        // 建立 #stats_scrollable 分组索引，完整读取角色实时全维度面板
        val secMap = linkedMapOf<String, LinkedHashMap<String, String>>()
        val flatMap = linkedMapOf<String, String>()
        eqPage.statSections.forEach { sec ->
            val sk = sec.title.trim().lowercase()
            val bucket = secMap.getOrPut(sk) { linkedMapOf() }
            sec.rows.forEach { (label, value) ->
                val rk = label.trim().lowercase()
                if (rk.isNotEmpty() && value.isNotBlank() && value != "-") {
                    if (!bucket.containsKey(rk)) bucket[rk] = value.trim()
                    if (!flatMap.containsKey(rk)) flatMap[rk] = value.trim()
                }
            }
        }
        ov?.combatStatGroups.orEmpty().forEach { grp ->
            val sk = grp.title.trim().lowercase()
            val bucket = secMap.getOrPut(sk) { linkedMapOf() }
            grp.entries.forEach { entry ->
                val rk = entry.label.trim().lowercase()
                if (rk.isNotEmpty() && entry.value.isNotBlank() && entry.value != "-") {
                    if (!bucket.containsKey(rk)) bucket[rk] = entry.value.trim()
                    if (!flatMap.containsKey(rk)) flatMap[rk] = entry.value.trim()
                }
            }
        }

        fun secLookup(secKey: String, vararg rowKeys: String): Double? {
            val matching = secMap.entries.filter { it.key == secKey || it.key.contains(secKey) }.map { it.value }
            for (sec in matching) {
                for (rk in rowKeys) {
                    sec[rk]?.let { pNum(it) }?.let { return it }
                }
                for (rk in rowKeys) {
                    sec.entries.firstOrNull { it.key.contains(rk) }?.value?.let { pNum(it) }?.let { return it }
                }
            }
            return null
        }

        fun flatLookup(vararg rowKeys: String): Double? {
            for (rk in rowKeys) {
                flatMap[rk]?.let { pNum(it) }?.let { return it }
            }
            for (rk in rowKeys) {
                flatMap.entries.firstOrNull { it.key.contains(rk) }?.value?.let { pNum(it) }?.let { return it }
            }
            return null
        }

        fun attrVal(key: String, label: String): Double =
            secLookup("effective primary stats", label, key)
                ?: ov?.attributes.orEmpty().firstOrNull { it.key.equals(key, true) || it.name.equals(label, true) }
                    ?.let { (it.base + it.redBonus + it.blueBonus).toDouble() }
                ?: flatLookup(label) ?: 200.0

        fun profVal(name: String): Double =
            secLookup("effective proficiency", name) ?: flatLookup("$name proficiency", name) ?: 0.0

        val liveStr = attrVal("str", "strength")
        val liveDex = attrVal("dex", "dexterity")
        val liveAgi = attrVal("agi", "agility")
        val liveEnd = attrVal("end", "endurance")
        val liveInt = attrVal("int", "intelligence")
        val liveWis = attrVal("wis", "wisdom")

        val liveAtkDmg = secLookup("mainhand attack", "crushing damage", "slashing damage", "piercing damage", "void damage", "damage") ?: 800.0
        val liveAtkAcc = secLookup("mainhand attack", "accuracy") ?: 250.0
        val liveAtkCrit = secLookup("mainhand attack", "crit multiplier") ?: 1.5
        val liveAtkSpd = secLookup("mainhand attack", "attack speed bonus", "attack speed") ?: 0.0

        val liveMagDmg = snap.magicDamageBase.takeIf { it > 0.0 }
            ?: secLookup("magic attack", "damage bonus", "magic damage") ?: 800.0
        val liveMagAcc = snap.magicAccuracy.takeIf { it > 0.0 }
            ?: secLookup("magic attack", "accuracy") ?: 250.0
        val liveMagCrit = snap.magicCritDamageMult
        val liveCastSpd = snap.castingSpeedPct
        val liveManaCostMod = secLookup("magic attack", "mana cost modifier") ?: 0.0
        val liveManaCon = (-liveManaCostMod).coerceAtLeast(0.0)
        val liveCounterRes = secLookup("magic attack", "counter-resist") ?: 0.0

        val liveHp = flatLookup("base health", "health") ?: 6000.0
        val liveMp = flatLookup("base mana", "mana") ?: 1200.0
        val liveSp = flatLookup("base spirit", "spirit") ?: 600.0
        val liveEvade = flatLookup("evade") ?: 150.0
        val liveBlock = flatLookup("block") ?: 0.0
        val liveParry = flatLookup("parry") ?: 60.0
        val liveResist = flatLookup("resist") ?: 150.0
        val livePhysMit = secLookup("damage mitigation", "physical") ?: flatLookup("physical mitigation", "physical") ?: 20.0
        val liveMagMit = secLookup("damage mitigation", "magical") ?: flatLookup("magical mitigation", "magical") ?: 20.0

        // 反推当前已穿 7 件装备的总属性增量，得到精确脱装裸基线（保留角色加点/训练/技能/称号）
        var eqStr = 0.0; var eqDex = 0.0; var eqAgi = 0.0; var eqEnd = 0.0; var eqInt = 0.0; var eqWis = 0.0
        var eqAtkDmg = 0.0; var eqAtkAcc = 0.0; var eqAtkCrit = 0.0; var eqAtkSpd = 0.0
        var eqMagDmg = 0.0; var eqMagAcc = 0.0; var eqMagCrit = 0.0; var eqCastSpd = 0.0; var eqManaCon = 0.0; var eqCr = 0.0
        var eqEvade = 0.0; var eqBlock = 0.0; var eqParry = 0.0; var eqResist = 0.0
        var eqElemProf = 0.0; var eqDivProf = 0.0; var eqForbProf = 0.0
        var eq1h = 0.0; var eq2h = 0.0; var eqDw = 0.0; var eqStaff = 0.0
        val eqEdb = linkedMapOf<MageElement, Double>()

        candidatesBySlot.values.mapNotNull { list -> list.firstOrNull { it.isCurrentlyEquipped } }
            .forEach { cand ->
                val v = LoadoutAdvisorEngine.extractEquipVector(cand.detail, cand.quality, lv, projectEndgame = false)
                eqStr += v.str; eqDex += v.dex; eqAgi += v.agi; eqEnd += v.end; eqInt += v.intel; eqWis += v.wis
                eqAtkDmg += v.attackDamage; eqAtkAcc += v.attackAccuracy; eqAtkCrit += v.attackCritDmgPct; eqAtkSpd += v.attackSpeedPct
                eqMagDmg += v.magicDamage; eqMagAcc += v.magicAccuracy; eqMagCrit += v.magicCritDmgPct
                eqCastSpd += v.castSpeedPct; eqManaCon += v.manaConservationPct; eqCr += v.counterResistPct
                eqEvade += v.evade; eqBlock += v.block; eqParry += v.parry; eqResist += v.resist
                eqElemProf += v.elementalProf; eqDivProf += v.divineProf; eqForbProf += v.forbiddenProf
                eq1h += v.oneHandProf; eq2h += v.twoHandProf; eqDw += v.dualWieldProf; eqStaff += v.staffProf
                v.edbByElement.forEach { (el, bonus) -> eqEdb[el] = (eqEdb[el] ?: 0.0) + bonus }
            }

        val nakedEdb = linkedMapOf<MageElement, Double>()
        snap.elementBonusPct.forEach { (el, total) ->
            nakedEdb[el] = (total - (eqEdb[el] ?: 0.0)).coerceAtLeast(0.0)
        }

        val isIsekai = eqPage.slots.any { it.clickUrl?.contains("/isekai", ignoreCase = true) == true }

        return CharacterBaseline(
            playerLevel = lv,
            isIsekai = isIsekai,
            baseStr = (liveStr - eqStr).coerceAtLeast(10.0),
            baseDex = (liveDex - eqDex).coerceAtLeast(10.0),
            baseAgi = (liveAgi - eqAgi).coerceAtLeast(10.0),
            baseEnd = (liveEnd - eqEnd).coerceAtLeast(10.0),
            baseInt = (liveInt - eqInt).coerceAtLeast(10.0),
            baseWis = (liveWis - eqWis).coerceAtLeast(10.0),
            baseAttackDamage = (liveAtkDmg - eqAtkDmg).coerceAtLeast(100.0),
            baseAttackAccuracy = (liveAtkAcc - eqAtkAcc).coerceAtLeast(50.0),
            baseAttackCritMult = (liveAtkCrit - eqAtkCrit / 100.0).coerceAtLeast(1.25),
            baseAttackSpeedPct = (liveAtkSpd - eqAtkSpd).coerceAtLeast(0.0),
            baseMagicDamage = (liveMagDmg - eqMagDmg).coerceAtLeast(100.0),
            baseMagicAccuracy = (liveMagAcc - eqMagAcc).coerceAtLeast(80.0),
            baseMagicCritMult = (liveMagCrit - eqMagCrit / 100.0).coerceAtLeast(1.25),
            baseCastSpeedPct = (liveCastSpd - eqCastSpd).coerceAtLeast(0.0),
            baseManaConservationPct = (liveManaCon - eqManaCon).coerceAtLeast(0.0),
            baseCounterResistPct = (liveCounterRes - eqCr).coerceAtLeast(0.0),
            baseElemBonusPct = nakedEdb,
            baseHp = (liveHp - eqEnd * 6.0).coerceAtLeast(500.0),
            baseMp = (liveMp - eqWis).coerceAtLeast(200.0),
            baseSp = liveSp.coerceAtLeast(200.0),
            baseEvade = (liveEvade - eqEvade).coerceAtLeast(20.0),
            baseBlock = (liveBlock - eqBlock).coerceAtLeast(0.0),
            baseParry = (liveParry - eqParry).coerceAtLeast(10.0),
            baseResist = (liveResist - eqResist).coerceAtLeast(20.0),
            basePhysMitPct = livePhysMit.coerceIn(0.0, 80.0),
            baseMagMitPct = liveMagMit.coerceIn(0.0, 80.0),
            base1hProf = (profVal("one-handed") - eq1h).coerceAtLeast(0.0),
            base2hProf = (profVal("two-handed") - eq2h).coerceAtLeast(0.0),
            baseDwProf = (profVal("dual wield") - eqDw).coerceAtLeast(0.0),
            baseStaffProf = (profVal("staff") - eqStaff).coerceAtLeast(0.0),
            baseElementalProf = (snap.elementalProf - eqElemProf).coerceAtLeast(0.0),
            baseDivineProf = (snap.divineProf - eqDivProf).coerceAtLeast(0.0),
            baseForbiddenProf = (snap.forbiddenProf - eqForbProf).coerceAtLeast(0.0),
            baseDeprecatingProf = snap.deprecatingProf.coerceAtLeast(0.0),
            baseSupportiveProf = snap.supportiveProf.coerceAtLeast(0.0),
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
    fun setTowerFloor(floor: Int) = updateConfig { it.copy(towerFloor = floor.coerceIn(0, 200)) }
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

    fun applyPlan(plan: LoadoutPlan, isZh: Boolean, targetSetNumber: Int? = null) {
        if (_uiState.value.isApplying || _uiState.value.isScanning) return
        val initialEquipPage = _uiState.value.equipPage ?: return
        val resolvedTargetSet = targetSetNumber ?: initialEquipPage.activeSet
        val needSwitchSet = resolvedTargetSet != initialEquipPage.activeSet

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isApplying = true,
                    applyDone = 0,
                    applyTotal = 7,
                    errorMessage = null,
                    statusMessage = null,
                )
            }

            // 1. 若用户选择了其他装备套装槽位（如在 SET 1 上把新流派放到 SET 2），先切换到目标套装
            val activeEquipPage = if (needSwitchSet) {
                val swParams = LinkedHashMap(initialEquipPage.setFormHiddenInputs)
                swParams["equip_set"] = resolvedTargetSet.toString()
                val swRes = httpClient.postForm(EQUIP_URL, swParams)
                if (!swRes.isSuccess) {
                    _uiState.update {
                        it.copy(isApplying = false, errorMessage = swRes.errorMessage ?: "HTTP ${swRes.statusCode}")
                    }
                    return@launch
                }
                val swDyn = fetchDynMap(swRes.body)
                val swParsed = parser.parseEquipmentPage(swRes.body, swDyn)
                if (!swParsed.isLoggedIn) {
                    _uiState.update { it.copy(isApplying = false, isLoggedIn = false) }
                    return@launch
                }
                equippedGearCache.updateFromEquipmentPage(swParsed)
                swParsed
            } else {
                initialEquipPage
            }

            val curSlots = activeEquipPage.slots
                .mapIndexed { idx, s -> toLogicalSlot(s.slotId, s.slotName, idx) to s }
                .toMap()

            data class SlotStep(val logicalSlot: Int, val targetEquipId: Long?)
            val steps = mutableListOf<SlotStep>()

            val curMain = curSlots[1]?.equipId
            val curOff = curSlots[2]?.equipId
            val targetMain = plan.slots[1]?.equipId
            val targetOff = plan.slots[2]?.equipId
            // 若目标主手当前正穿在副手（如双持主副手互换），必须先卸下副手释放该装备 ID，否则 HV 服务端会拒绝同套双槽穿戴同一件物品
            val needPreUnequipOff = (targetOff == null && curOff != null) ||
                (targetMain != null && targetMain == curOff)
            if (needPreUnequipOff) {
                steps += SlotStep(2, null)
            }
            if (targetMain != null && targetMain != curMain) {
                steps += SlotStep(1, targetMain)
            }
            if (targetOff != null && (targetOff != curOff || needPreUnequipOff)) {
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
                    it.copy(
                        isApplying = false,
                        equipPage = activeEquipPage,
                        statusMessage = if (isZh) {
                            "SET $resolvedTargetSet 当前穿戴已与该方案完全一致"
                        } else {
                            "SET $resolvedTargetSet already matches this plan"
                        },
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(applyDone = 0, applyTotal = steps.size) }

            var applied = 0
            for (step in steps) {
                val hvSlotId = cachedHvSlotIdByLogical[step.logicalSlot] ?: defaultHvSlotId(step.logicalSlot)
                // 切换套装后重新获取目标槽位表单，确保隐藏字段与目标套装完全一致
                val picker = if (!needSwitchSet) {
                    cachedSlotPickers[step.logicalSlot]
                } else {
                    null
                } ?: run {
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
                    val lockedIsIsekai = smartAbilitySwitchCoordinator.currentIsIsekai()
                    val abilitySlots = runCatching { equippedAbilitiesCache.getOrFetch(force = needSwitchSet) }.getOrNull()
                    val consistencyReport = abilitySlots?.let {
                        GearAbilityConsistencyChecker.check(parsed.slots, it)
                    }
                    _uiState.update {
                        it.copy(
                            equipPage = parsed,
                            recommendations = recs,
                            config = updatedCfg,
                            output = recomputed,
                            abilityConsistencyReport = consistencyReport ?: it.abilityConsistencyReport,
                            currentWorldIsIsekai = lockedIsIsekai,
                            justAppliedGear = true,
                        )
                    }
                }
            }
            runCatching { overviewRepository.refreshCharacter() }

            val mismatchCount = _uiState.value.abilityConsistencyReport?.mismatches?.size ?: 0
            val setTag = if (needSwitchSet) "SET $resolvedTargetSet " else ""
            _uiState.update {
                it.copy(
                    isApplying = false,
                    statusMessage = if (mismatchCount > 0) {
                        if (isZh) {
                            "已在 ${setTag}更换 $applied 件装备，检测到 $mismatchCount 项技能与新装备不匹配！"
                        } else {
                            "Applied $applied changes to ${setTag.trim()}, $mismatchCount abilities mismatch!"
                        }
                    } else {
                        if (isZh) "已在 ${setTag}一键更换 $applied 件装备！" else "Applied $applied gear changes to ${setTag.trim()}!"
                    },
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

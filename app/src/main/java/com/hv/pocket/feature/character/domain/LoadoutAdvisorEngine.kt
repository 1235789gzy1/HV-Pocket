package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.ArmorMaterial
import com.hv.pocket.feature.character.data.EquipCategoryType
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MonsterClass
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * HV Pocket 换装助手引擎（v3 · 2026 HV 0.91 透明规则驱动）。
 *
 * 设计原则：
 * 1. 不编造虚构的离线 DPS 数字；完全基于 HV 0.91 论坛共识 + 确定性机制约束 + [HvEquipmentRater] 透明打分。
 * 2. 先根据「当前主手武器 + 仓库最优武器」自动探测并高亮适合的流派（[detectSuitableBuilds]）。
 * 3. 四层求解管线：流派硬过滤 → 槽位规则/场景覆盖评分 → 套装级确定性约束（护甲≥3件激活 / 法师 PF 目标线 / MACC 校验 / 平衡件配额）→ 可解释人话标签。
 */
object LoadoutAdvisorEngine {

    enum class BuildProfile(
        val zhLabel: String,
        val enLabel: String,
        val isMage: Boolean,
        val element: MageElement? = null,
        val primaryArmorClass: EquipCategoryType,
        val targetPf: Double = 0.0,
    ) {
        LEVELING_1_310("开荒过渡 (1~310)", "Leveling (1-310)", false, null, EquipCategoryType.HEAVY),
        MELEE_1H_SHIELD("单手 + 盾物理", "1H + Shield", false, null, EquipCategoryType.HEAVY),
        MELEE_2H("双手物理 (2H)", "2H Melee", false, null, EquipCategoryType.HEAVY),
        MELEE_DUAL_WIELD("双持物理 (DW)", "Dual Wield", false, null, EquipCategoryType.HEAVY),
        MELEE_NITEN("物理二天 (Niten)", "Physical Niten", false, null, EquipCategoryType.HEAVY),
        MAGE_FIRE("火元素法", "Fire Mage", true, MageElement.FIRE, EquipCategoryType.CLOTH, 0.79),
        MAGE_COLD("冰元素法", "Cold Mage", true, MageElement.COLD, EquipCategoryType.CLOTH, 0.79),
        MAGE_ELEC("雷元素法", "Elec Mage", true, MageElement.ELEC, EquipCategoryType.CLOTH, 0.79),
        MAGE_WIND("风元素法", "Wind Mage", true, MageElement.WIND, EquipCategoryType.CLOTH, 0.79),
        MAGE_HOLY("神圣法 (Holy)", "Holy Mage", true, MageElement.HOLY, EquipCategoryType.CLOTH, 1.00),
        MAGE_DARK("黑暗法 (Dark)", "Dark Mage", true, MageElement.DARK, EquipCategoryType.CLOTH, 1.00),
        MAGE_1H("单手法师 (1H Mage)", "1H Mage", true, null, EquipCategoryType.CLOTH, 0.79),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    enum class ContentScenario(val zhLabel: String, val enLabel: String) {
        ARENA_DAILY("日常 / 竞技场", "Arena / Daily"),
        TOWER_IW("塔楼 / 高难 IW", "Tower / High IW"),
        ISEKAI("异世界赛季", "Isekai Season"),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    enum class EvaluationMode(val zhLabel: String, val enLabel: String) {
        CURRENT("现穿实战", "Current Practical"),
        ENDGAME_BASE("胚子潜力", "Endgame Base"),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    data class SlotCandidate(
        val slotId: Int, // 逻辑槽位 1=主手, 2=副手, 3=头, 4=身, 5=手, 6=腿, 7=脚
        val slotName: String,
        val equipId: Long,
        val equipKey: String? = null,
        val name: String,
        val quality: EquipmentQuality,
        val detail: EquipmentDetail? = null,
        val isCurrentlyEquipped: Boolean = false,
        val isUnavailable: Boolean = false,
    )

    /** 角色脱装后的法系确定性基线（仅用于 PF 与 MACC 达标校验，不编造假 DPS）。 */
    data class CharacterBaseline(
        val playerLevel: Int = 450,
        val baseMagicAccuracy: Double = 200.0,
        val baseElementalProf: Double = 0.0,
        val baseDivineProf: Double = 0.0,
        val baseForbiddenProf: Double = 0.0,
    )

    data class AdvisorConfig(
        val profile: BuildProfile = BuildProfile.LEVELING_1_310,
        val scenario: ContentScenario = ContentScenario.ARENA_DAILY,
        val evalMode: EvaluationMode = EvaluationMode.CURRENT,
        val excludeUnavailable: Boolean = true,
        val excludeLegacy: Boolean = true,
        val nitenSlowSpeedMode: Boolean = false,
        val lockedSlots: Set<Int> = emptySet(),
        val targetMonsterLevel: Int = 450,
        val monsterClass: MonsterClass = MonsterClass.ARTHROPOD,
        val towerFloor: Int = 0,
        val baseline: CharacterBaseline = CharacterBaseline(),
        val topK: Int = 3,
    )

    /** 流派自动探测结果：根据当前主手与仓库最优武器高亮推荐适合的流派。 */
    data class BuildRecommendation(
        val profile: BuildProfile,
        val isCurrentWeaponMatch: Boolean,
        val hasStrongWeapon: Boolean,
        val hasAnyWeapon: Boolean,
        val matchScore: Double,
        val bestWeaponName: String?,
        val bestWeaponGrade: String?,
        val badgeZh: String?,
        val badgeEn: String?,
    )

    data class SetSummary(
        val totalScore: Double,
        val avgSlotScore: Double,
        val grade: String,
        val dominantArmorClass: EquipCategoryType?,
        val dominantArmorCount: Int,
        val armorSetActive: Boolean,
        val armorBreakdownZh: String,
        val armorBreakdownEn: String,
        val balanceCount: Int,
        val proficiencyFactor: Double?,
        val targetPf: Double?,
        val pfPassed: Boolean?,
        val totalMacc: Double?,
        val requiredMacc: Double?,
        val maccPassed: Boolean?,
        val totalBurden: Double = 0.0,
        val totalInterference: Double = 0.0,
        val changedSlotCount: Int,
    )

    data class LoadoutPlan(
        val rank: Int,
        val slots: Map<Int, SlotCandidate?>,
        val slotReasonsZh: Map<Int, String>,
        val slotReasonsEn: Map<Int, String>,
        val summary: SetSummary,
        val scoreDeltaVsCurrent: Double,
        val highlightsZh: List<String>,
        val highlightsEn: List<String>,
        val warningsZh: List<String>,
        val warningsEn: List<String>,
    )

    data class AdvisorOutput(
        val currentSummary: SetSummary,
        val plans: List<LoadoutPlan>,
        val totalCandidatesScanned: Int,
        val combinationsEvaluated: Long,
        val elapsedMs: Long,
    )

    private data class AnalyzedCandidate(
        val candidate: SlotCandidate,
        val category: EquipCategoryType,
        val material: ArmorMaterial?,
        val baseLow: String,
        val prefix: String?,
        val suffix: String?,
        val raterScore: Double,
        val raterGrade: String,
        val avgRollPct: Double,
        val isLegacy: Boolean,
        val slotFitScore: Double,
        val hardRejected: Boolean,
        val isProficiencyPiece: Boolean,
        val schoolProfValue: Double,
        val maccValue: Double,
        val wisValue: Double,
        val magicDmgValue: Double,
        val matchingEdbValue: Double,
        val burdenValue: Double,
        val interferenceValue: Double,
        val manaConPct: Double,
        val isBalanceSuffix: Boolean,
        val reasonZh: String,
        val reasonEn: String,
    )

    private val ELEM_PREFIX_TO_ELEMENT = mapOf(
        "Fiery" to MageElement.FIRE,
        "Arctic" to MageElement.COLD,
        "Shocking" to MageElement.ELEC,
        "Tempestuous" to MageElement.WIND,
        "Hallowed" to MageElement.HOLY,
        "Demonic" to MageElement.DARK,
    )

    private val ELEM_SUFFIX_TO_ELEMENT = mapOf(
        "Surtr" to MageElement.FIRE,
        "Niflheim" to MageElement.COLD,
        "Mjolnir" to MageElement.ELEC,
        "Freyr" to MageElement.WIND,
        "Heimdall" to MageElement.HOLY,
        "Fenrir" to MageElement.DARK,
    )

    private val NUM_REGEX = Regex("""[-+]?\d+(?:,\d+)*(?:\.\d+)?""")

    private fun parseNum(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        return NUM_REGEX.find(raw)?.value?.replace(",", "")?.toDoubleOrNull() ?: 0.0
    }

    /**
     * 扫描当前主手与仓库全部主/副手候选，自动判断并排序最适合用户的流派。
     * - 当前主手匹配：最高优先高亮（`★ 当前主手`）
     * - 仓库存在高评分适配武器：高亮推荐（`🔥 仓库有神兵`）
     * - 仓库无任何可用武器：置后弱化
     */
    fun detectSuitableBuilds(
        candidatesBySlot: Map<Int, List<SlotCandidate>>,
        playerLevel: Int = 450,
    ): List<BuildRecommendation> {
        val mainList = candidatesBySlot[1].orEmpty().filter { !it.isUnavailable || it.isCurrentlyEquipped }
        val offList = candidatesBySlot[2].orEmpty().filter { !it.isUnavailable || it.isCurrentlyEquipped }
        val curMain = mainList.firstOrNull { it.isCurrentlyEquipped }
        val curOff = offList.firstOrNull { it.isCurrentlyEquipped }

        return BuildProfile.entries.map { profile ->
            val probeCfg = AdvisorConfig(
                profile = profile,
                evalMode = EvaluationMode.CURRENT,
                baseline = CharacterBaseline(playerLevel = playerLevel),
            )
            val analyzedMain = mainList
                .map { analyzeCandidate(it, 1, probeCfg) }
                .filter { !it.hardRejected && !it.isLegacy && isMainWeaponAllowedForProfile(it, profile) }
            val analyzedOff = offList
                .map { analyzeCandidate(it, 2, probeCfg) }
                .filter { !it.hardRejected && !it.isLegacy && isOffWeaponAllowedForProfile(it, profile) }

            val curMainA = curMain?.let { m -> analyzedMain.firstOrNull { it.candidate.equipId == m.equipId } }
            val curOffA = curOff?.let { o -> analyzedOff.firstOrNull { it.candidate.equipId == o.equipId } }

            // 判断当前武器是否匹配该流派
            val currentMatches = when (profile) {
                BuildProfile.MELEE_NITEN -> curMainA != null && curMainA.baseLow.contains("katana") &&
                    (curOffA == null || curOffA.baseLow.contains("wakizashi"))
                BuildProfile.MELEE_1H_SHIELD -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    (curOffA == null || curOffA.category == EquipCategoryType.SHIELD)
                BuildProfile.MELEE_DUAL_WIELD -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    curOffA != null && curOffA.category == EquipCategoryType.ONE_HANDED && !curMainA.baseLow.contains("katana")
                BuildProfile.MELEE_2H -> curMainA != null && curMainA.category == EquipCategoryType.TWO_HANDED &&
                    !curMainA.baseLow.contains("katana")
                BuildProfile.LEVELING_1_310 -> playerLevel <= 320 && curMainA != null &&
                    (curMainA.baseLow.contains("mace") || curMainA.category == EquipCategoryType.ONE_HANDED || curMainA.category == EquipCategoryType.TWO_HANDED)
                BuildProfile.MAGE_1H -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    (curMainA.suffix == "Battlecaster" || curMainA.suffix == "Focus" || curMainA.suffix == "Nimble") &&
                    (curOffA == null || curOffA.category == EquipCategoryType.SHIELD)
                else -> curMainA != null && curMainA.category == EquipCategoryType.STAFF
            }

            // 特殊检查：二天需要至少有一把太刀或胁差；单手盾需要单手武器；双持需要至少 2 把单手
            val bestMain = analyzedMain.maxByOrNull { it.slotFitScore }
            val hasRequiredPair = when (profile) {
                BuildProfile.MELEE_NITEN -> analyzedMain.any { it.baseLow.contains("katana") } &&
                    analyzedOff.any { it.baseLow.contains("wakizashi") }
                BuildProfile.MELEE_DUAL_WIELD -> analyzedMain.size >= 2 || (analyzedMain.isNotEmpty() && analyzedOff.isNotEmpty())
                BuildProfile.MELEE_1H_SHIELD -> analyzedMain.isNotEmpty() && analyzedOff.any { it.category == EquipCategoryType.SHIELD }
                BuildProfile.MAGE_1H -> analyzedMain.isNotEmpty() && analyzedOff.any { it.category == EquipCategoryType.SHIELD }
                else -> analyzedMain.isNotEmpty()
            }

            val hasStrong = hasRequiredPair && bestMain != null && bestMain.slotFitScore >= 72.0
            val levelingBoost = if (profile == BuildProfile.LEVELING_1_310 && playerLevel <= 310) 12.0 else 0.0
            val matchScore = (bestMain?.slotFitScore ?: 0.0) +
                (if (currentMatches) 35.0 else 0.0) +
                (if (hasRequiredPair) 15.0 else -25.0) +
                levelingBoost

            val (badgeZh, badgeEn) = when {
                currentMatches -> "★ 当前武器匹配" to "★ Current Weapon"
                hasStrong -> "🔥 仓库有好武器" to "🔥 Strong Weapon"
                profile == BuildProfile.LEVELING_1_310 && playerLevel <= 310 && bestMain != null ->
                    "🌱 适合当前等级" to "🌱 Fits Your Level"
                hasRequiredPair -> "✓ 可配" to "✓ Available"
                else -> null to null
            }

            BuildRecommendation(
                profile = profile,
                isCurrentWeaponMatch = currentMatches,
                hasStrongWeapon = hasStrong,
                hasAnyWeapon = hasRequiredPair,
                matchScore = round1(matchScore),
                bestWeaponName = bestMain?.candidate?.name,
                bestWeaponGrade = bestMain?.raterGrade,
                badgeZh = badgeZh,
                badgeEn = badgeEn,
            )
        }.sortedByDescending { it.matchScore }
    }

    /** 核心推荐入口：执行四层透明规则求解，返回 Top-K 套方案。 */
    fun advise(
        candidatesBySlot: Map<Int, List<SlotCandidate>>,
        config: AdvisorConfig,
    ): AdvisorOutput {
        val startNs = System.nanoTime()

        val analyzedBySlot = (1..7).associateWith { slot ->
            candidatesBySlot[slot].orEmpty()
                .distinctBy { it.equipId }
                .filter { c -> !config.excludeUnavailable || !c.isUnavailable || c.isCurrentlyEquipped }
                .map { analyzeCandidate(it, slot, config) }
        }
        val totalScanned = analyzedBySlot.values.sumOf { it.size }

        val currentArr = arrayOfNulls<AnalyzedCandidate>(8)
        val currentIds = LongArray(8) { -1L }
        for (slot in 1..7) {
            val cur = analyzedBySlot[slot].orEmpty().firstOrNull { it.candidate.isCurrentlyEquipped }
            currentArr[slot] = cur
            currentIds[slot] = cur?.candidate?.equipId ?: -1L
        }
        val currentSummary = evaluateSet(currentArr, config, currentIds)

        // 1. 构造合法主副手对（尊重槽位锁定）
        val weaponPairs = buildWeaponPairs(
            mainList = if (1 in config.lockedSlots) {
                listOfNotNull(currentArr[1])
            } else {
                analyzedBySlot[1].orEmpty().filter {
                    (!it.hardRejected && (!config.excludeLegacy || !it.isLegacy) && isMainWeaponAllowedForProfile(it, config.profile)) ||
                        it.candidate.isCurrentlyEquipped
                }.sortedByDescending { it.slotFitScore }.take(12)
            },
            offList = if (2 in config.lockedSlots) {
                listOfNotNull(currentArr[2])
            } else {
                analyzedBySlot[2].orEmpty().filter {
                    (!it.hardRejected && (!config.excludeLegacy || !it.isLegacy) && isOffWeaponAllowedForProfile(it, config.profile)) ||
                        it.candidate.isCurrentlyEquipped
                }.sortedByDescending { it.slotFitScore }.take(10)
            },
            offLocked = 2 in config.lockedSlots,
            lockedOff = currentArr[2],
            config = config,
        ).ifEmpty { listOf(currentArr[1] to currentArr[2]) }

        // 2. 构造 5 个防具槽位候选池（保留当前件 + 高分件 + 熟练度专家件 + 平衡件 + 3+2 材质专家件）
        val armorPools = Array<List<AnalyzedCandidate?>>(8) { listOf(null) }
        for (slot in 3..7) {
            if (slot in config.lockedSlots) {
                armorPools[slot] = listOf(currentArr[slot])
            } else {
                val raw = analyzedBySlot[slot].orEmpty().filter {
                    (!it.hardRejected && (!config.excludeLegacy || !it.isLegacy)) || it.candidate.isCurrentlyEquipped
                }
                armorPools[slot] = pruneArmorPool(raw, slot, config).ifEmpty { listOf(null) }
            }
        }

        // 3. 穷举或宽束搜索
        var comboCount = weaponPairs.size.toLong()
        for (slot in 3..7) {
            comboCount = (comboCount * armorPools[slot].size.toLong()).coerceAtMost(5_000_000L)
        }

        var evaluated = 0L
        val topBuffer = mutableListOf<Pair<Array<AnalyzedCandidate?>, SetSummary>>()

        if (comboCount <= EXHAUSTIVE_LIMIT) {
            val work = arrayOfNulls<AnalyzedCandidate>(8)
            for ((w1, w2) in weaponPairs) {
                work[1] = w1; work[2] = w2
                for (a3 in armorPools[3]) {
                    work[3] = a3
                    for (a4 in armorPools[4]) {
                        work[4] = a4
                        for (a5 in armorPools[5]) {
                            work[5] = a5
                            for (a6 in armorPools[6]) {
                                work[6] = a6
                                for (a7 in armorPools[7]) {
                                    work[7] = a7
                                    val sum = evaluateSet(work, config, currentIds)
                                    evaluated++
                                    if (topBuffer.size < 14 || sum.totalScore > topBuffer.last().second.totalScore) {
                                        topBuffer += work.copyOf() to sum
                                        topBuffer.sortByDescending { it.second.totalScore }
                                        if (topBuffer.size > 14) topBuffer.removeAt(topBuffer.lastIndex)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            var beam: List<Array<AnalyzedCandidate?>> = weaponPairs.map { (w1, w2) ->
                arrayOfNulls<AnalyzedCandidate>(8).apply { this[1] = w1; this[2] = w2 }
            }
            for (slot in 3..7) {
                val next = mutableListOf<Pair<Array<AnalyzedCandidate?>, Double>>()
                for (partial in beam) {
                    for (item in armorPools[slot]) {
                        val arr = partial.copyOf().apply { this[slot] = item }
                        val sc = evaluateSet(arr, config, currentIds).totalScore
                        evaluated++
                        next += arr to sc
                    }
                }
                beam = next.sortedByDescending { it.second }
                    .distinctBy { loadoutKey(it.first) }
                    .take(BEAM_WIDTH)
                    .map { it.first }
            }
            beam.take(14).forEach { arr ->
                topBuffer += arr to evaluateSet(arr, config, currentIds)
            }
            topBuffer.sortByDescending { it.second.totalScore }
        }

        val distinctTop = topBuffer
            .distinctBy { loadoutKey(it.first) }
            .take(config.topK.coerceAtLeast(1))

        val plans = distinctTop.mapIndexed { idx, (arr, summary) ->
            val slotsMap = (1..7).associateWith { s -> arr[s]?.candidate }
            val reasonsZh = (1..7).mapNotNull { s -> arr[s]?.let { s to it.reasonZh } }.toMap()
            val reasonsEn = (1..7).mapNotNull { s -> arr[s]?.let { s to it.reasonEn } }.toMap()
            val (hZh, hEn, wZh, wEn) = buildExplanations(summary, config)
            LoadoutPlan(
                rank = idx + 1,
                slots = slotsMap,
                slotReasonsZh = reasonsZh,
                slotReasonsEn = reasonsEn,
                summary = summary,
                scoreDeltaVsCurrent = round1(summary.totalScore - currentSummary.totalScore),
                highlightsZh = hZh,
                highlightsEn = hEn,
                warningsZh = wZh,
                warningsEn = wEn,
            )
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return AdvisorOutput(
            currentSummary = currentSummary,
            plans = plans,
            totalCandidatesScanned = totalScanned,
            combinationsEvaluated = evaluated,
            elapsedMs = elapsedMs,
        )
    }

    // ─── Layer 1 & 2：单件分析 + 流派硬过滤 + 场景覆盖评分 ─────────────────────

    private fun analyzeCandidate(
        c: SlotCandidate,
        slot: Int,
        config: AdvisorConfig,
    ): AnalyzedCandidate {
        val det = c.detail
        val cat = EquipCategoryType.detect(det?.category, c.name)
        val mat = ArmorMaterial.detect(c.name, cat)
        val rating = det?.let { HvEquipmentRater.rate(it) }
        val bd = rating?.breakdown
        val prefix = bd?.prefixLabel
        val suffix = bd?.suffixLabel
        val isLegacy = bd?.isLegacyCollectible == true
        val baseLow = c.name.lowercase(Locale.US)
        val avgRoll = rating?.weightedRollPercent ?: rating?.avgRollPercent ?: (c.quality.grade * 10.0)
        val raterScore = rating?.scorePercent?.div(10.0) ?: (c.quality.grade * 10.0)
        val raterGrade = rating?.grade ?: "-"

        // 读取法系与 0.91 确定性指标（熟练度、MACC、WIS、魔伤基础、匹配 EDB、负重、干涉、省蓝）
        var schoolProf = 0.0
        var macc = 0.0
        var wis = 0.0
        var magicDmg = 0.0
        var matchingEdb = 0.0
        var burden = 0.0
        var interference = 0.0
        var manaConPct = 0.0
        if (det != null) {
            burden = parseNum(det.burden)
            interference = parseNum(det.interference)
            val isUnassigned = EquipmentStatScaler.isUnassignedLevel(det)
            val lv = config.baseline.playerLevel.coerceIn(1, 500)
            fun scaleIfUnassigned(v: Double, label: String, grp: String?): Double =
                if (isUnassigned && EquipmentStatScaler.isLevelScalable(label, grp)) {
                    v * EquipmentStatScaler.scaleFactorForLevel(0, lv, EquipmentStatScaler.isDamageStat(label))
                } else v

            det.highlights.forEach { line ->
                val low = line.lowercase(Locale.US)
                if (low.contains("magic damage")) {
                    magicDmg += scaleIfUnassigned(parseNum(line), "Magic Damage", null)
                }
            }
            det.combatStats.forEach { st ->
                val k = st.label.trim().lowercase(Locale.US)
                when {
                    k.contains("magic accuracy") || k == "macc" ->
                        macc += scaleIfUnassigned(parseNum(st.value), st.label, null)
                    k.contains("magic damage") && !k.contains("crit") ->
                        magicDmg += scaleIfUnassigned(parseNum(st.value), st.label, null)
                    k.contains("mana conservation") ->
                        manaConPct += parseNum(st.value)
                }
            }
            val targetElemKey = when (config.profile.element) {
                MageElement.FIRE -> "fire"
                MageElement.COLD -> "cold"
                MageElement.ELEC -> "elec"
                MageElement.WIND -> "wind"
                MageElement.HOLY -> "holy"
                MageElement.DARK -> "dark"
                else -> null
            }
            det.statGroups.forEach { grp ->
                val gt = grp.title.trim().lowercase(Locale.US)
                if (gt.contains("proficiency")) {
                    grp.entries.forEach { st ->
                        val k = st.label.trim().lowercase(Locale.US)
                        val v = scaleIfUnassigned(parseNum(st.value), st.label, grp.title)
                        when (config.profile.element) {
                            MageElement.HOLY -> if (k.contains("divine")) schoolProf += v
                            MageElement.DARK -> if (k.contains("forbidden")) schoolProf += v
                            else -> if (k.contains("elemental")) schoolProf += v
                        }
                    }
                } else if (gt.contains("spell damage")) {
                    grp.entries.forEach { st ->
                        val k = st.label.trim().lowercase(Locale.US)
                        val v = scaleIfUnassigned(parseNum(st.value), st.label, grp.title)
                        if (targetElemKey == null || k.contains(targetElemKey)) {
                            matchingEdb += v
                        }
                    }
                } else if (gt.contains("primary") || gt.contains("attribute")) {
                    grp.entries.forEach { st ->
                        val k = st.label.trim().lowercase(Locale.US)
                        if (k == "wisdom" || k == "wis") {
                            wis += scaleIfUnassigned(parseNum(st.value), st.label, grp.title)
                        }
                    }
                }
            }
        }

        // 硬过滤（一票否决）
        var hardRejected = false
        val profile = config.profile
        val targetElem = profile.element
        if (profile.isMage) {
            if (slot in 3..7) {
                // 法系严禁穿重甲；纯法杖流派仅穿布甲（单手法师允许带秘法/战法师的轻甲）
                if (cat == EquipCategoryType.HEAVY) hardRejected = true
                if (cat == EquipCategoryType.LIGHT && !(profile == BuildProfile.MAGE_1H && (suffix == "Arcanist" || suffix == "Battlecaster"))) {
                    hardRejected = true
                }
            }
            if (targetElem != null) {
                if (cat == EquipCategoryType.STAFF) {
                    if (prefix == "Ethereal") hardRejected = true
                    val pElem = prefix?.let { ELEM_PREFIX_TO_ELEMENT[it] }
                    val sElem = suffix?.let { ELEM_SUFFIX_TO_ELEMENT[it] }
                    if (pElem != null && pElem != targetElem) hardRejected = true
                    if (sElem != null && sElem != targetElem) hardRejected = true
                } else if (slot in 3..7 && cat == EquipCategoryType.CLOTH) {
                    val sElem = suffix?.let { ELEM_SUFFIX_TO_ELEMENT[it] }
                    if (sElem != null && sElem != targetElem) hardRejected = true
                }
            }
        } else {
            // 物理流派（单手盾 / 双手 / 双持 / 二天 / 开荒）严禁穿布甲！
            if (slot in 3..7 && cat == EquipCategoryType.CLOTH) {
                hardRejected = true
            }
            if (profile != BuildProfile.LEVELING_1_310) {
                if (slot == 1 && (suffix == "Focus" || suffix == "Destruction" || suffix == "Battlecaster")) {
                    hardRejected = true
                }
                if (slot == 2 && cat == EquipCategoryType.ONE_HANDED && (suffix == "Focus" || suffix == "Destruction")) {
                    hardRejected = true
                }
                if (slot == 2 && cat == EquipCategoryType.ONE_HANDED && suffix == "Battlecaster" && profile != BuildProfile.MELEE_NITEN) {
                    hardRejected = true
                }
            }
        }

        // 流派 + 场景覆盖分
        var score = raterScore
        var reasonZh = "$raterGrade 级 (${raterScore.toInt()}分)"
        var reasonEn = "$raterGrade (${raterScore.toInt()})"

        // 1. 现穿实战 vs 胚子潜力调整
        if (config.evalMode == EvaluationMode.CURRENT && det != null) {
            val tier = EquipmentStatScaler.parseTierInfo(det)
            val playerLv = config.baseline.playerLevel.coerceIn(1, 500)
            val effectiveLv = when {
                tier.isSoulbound -> playerLv
                EquipmentStatScaler.isUnassignedLevel(det) -> playerLv
                tier.level != null -> tier.level
                else -> playerLv
            }
            // 低等级定级装在现穿实战中按与角色等级的差距折损
            val lvRatio = (effectiveLv.toDouble() / max(1, playerLv)).coerceIn(0.4, 1.05)
            score *= (0.72 + 0.28 * lvRatio)
            // 已强化阶位给予实战加分
            val forgeSteps = (tier.tierUp + tier.tierIw).coerceAtLeast(0)
            score += min(12.0, forgeSteps * 0.45)
        }

        // 2. 流派特化覆盖
        val isProfPiece = when (targetElem) {
            MageElement.HOLY -> suffix == "Heaven-sent"
            MageElement.DARK -> suffix == "Demon-fiend"
            else -> suffix == "Elementalist"
        } || schoolProf > 0.0

        when (profile) {
            BuildProfile.LEVELING_1_310 -> {
                // 1~310 开荒：大锤 + 3 动力(身/腿/鞋) + 2 影甲(头/手)，淡化词缀苛求
                score = score * 0.45 + c.quality.grade * 5.0 + avgRoll * 0.15
                if (slot == 1 && baseLow.contains("mace")) {
                    score += 22.0; reasonZh = "开荒大锤 (顺劈+眩晕)"; reasonEn = "Great Mace (Domino+Stun)"
                } else if (slot in listOf(4, 6, 7) && mat == ArmorMaterial.POWER) {
                    score += 18.0; reasonZh = "3动力核心减伤位"; reasonEn = "3-Power core mit slot"
                } else if (slot in listOf(3, 5) && mat == ArmorMaterial.SHADE) {
                    score += 18.0; reasonZh = "2影甲控负重补闪避"; reasonEn = "2-Shade low-burden slot"
                }
            }
            BuildProfile.MELEE_NITEN -> {
                if (slot == 1 && baseLow.contains("katana")) {
                    score += 16.0
                    if (suffix == "Slaughter") { score += 10.0; reasonZh = "二天主手太刀·杀戮"; reasonEn = "Niten Katana of Slaughter" }
                    if (config.nitenSlowSpeedMode && prefix in ELEM_PREFIX_TO_ELEMENT.keys) {
                        score += 8.0; reasonZh = "元素太刀 (压攻速流血)"; reasonEn = "Elem Katana (Slow Bleed)"
                    }
                } else if (slot == 2 && baseLow.contains("wakizashi")) {
                    score += 16.0
                    when (suffix) {
                        "Battlecaster" -> { score += 12.0; reasonZh = "战法胁差 (省蓝+易挂虚弱)"; reasonEn = "Battlecaster Wakizashi" }
                        "Slaughter" -> { score += 10.0; reasonZh = "杀戮胁差 (副手补伤)"; reasonEn = "Slaughter Wakizashi" }
                        "Nimble" -> { score += 9.0; reasonZh = "灵活胁差 (高招架生存)"; reasonEn = "Nimble Wakizashi" }
                    }
                } else if (slot in 3..7 && mat == ArmorMaterial.POWER) {
                    score += 14.0
                    if (suffix == "Balance") { score += 10.0; reasonZh = "二天动力·平衡 (优先)"; reasonEn = "Power of Balance (Priority)" }
                    else if (suffix == "Slaughter") { score += 6.0; reasonZh = "二天动力·杀戮"; reasonEn = "Power of Slaughter" }
                    if (prefix == "Mithril") score -= 6.0
                }
                if (config.nitenSlowSpeedMode && (prefix == "Agile" || suffix == "Swiftness")) {
                    score -= 15.0
                }
            }
            BuildProfile.MELEE_1H_SHIELD -> {
                if (slot == 1 && (baseLow.contains("rapier") || baseLow.contains("shortsword"))) score += 10.0
                if (slot == 2 && cat == EquipCategoryType.SHIELD && suffix == "Barrier") {
                    score += 12.0; reasonZh = "屏障盾 (单手盾首选)"; reasonEn = "Shield of Barrier"
                }
                if (slot in 3..7 && mat == ArmorMaterial.POWER && (suffix == "Slaughter" || suffix == "Balance")) score += 8.0
            }
            BuildProfile.MELEE_2H -> {
                if (slot == 1 && (baseLow.contains("estoc") || baseLow.contains("scythe") || baseLow.contains("longsword") || baseLow.contains("mace"))) {
                    score += 10.0
                }
                if (slot in 3..7 && mat == ArmorMaterial.POWER && (suffix == "Slaughter" || suffix == "Balance")) score += 8.0
            }
            BuildProfile.MELEE_DUAL_WIELD -> {
                if (slot == 1 && (baseLow.contains("club") || baseLow.contains("rapier") || baseLow.contains("shortsword"))) score += 10.0
                if (slot == 2 && (baseLow.contains("rapier") || baseLow.contains("wakizashi") || baseLow.contains("shortsword"))) score += 8.0
            }
            BuildProfile.MAGE_1H -> {
                if (slot == 1 && (suffix == "Battlecaster" || suffix == "Nimble" || suffix == "Focus")) {
                    score += 18.0; reasonZh = "单手法核心主手"; reasonEn = "1H Mage core weapon"
                }
                if (slot == 2 && cat == EquipCategoryType.SHIELD && (suffix == "Battlecaster" || suffix == "Barrier" || suffix == "Protection")) {
                    score += 14.0; reasonZh = "单手法优质盾牌"; reasonEn = "1H Mage core shield"
                }
                if (slot in 3..7 && suffix == "Arcanist") {
                    // 0.91 部位干涉系数：脚(×0.6)/腿(×1)远低于头(×4)/手(×2.4)，秘法轻甲混搭优先脚/腿
                    val slotBonus = if (slot == 7 || slot == 6) 13.0 else 9.0
                    score += slotBonus; reasonZh = "秘法 (-75%干涉/魔命+)"; reasonEn = "Arcanist (-75% Interf/MACC)"
                }
            }
            else -> {
                // 法杖系（火/冰/雷/风/圣/暗）
                if (slot == 1 && cat == EquipCategoryType.STAFF) {
                    val woodBonus = when (targetElem) {
                        MageElement.FIRE, MageElement.COLD -> when {
                            baseLow.contains("redwood") -> 14.0
                            baseLow.contains("oak") -> 8.0
                            else -> 0.0
                        }
                        MageElement.ELEC, MageElement.WIND -> when {
                            baseLow.contains("redwood") -> 13.0
                            baseLow.contains("willow") -> 12.0
                            else -> 0.0
                        }
                        MageElement.HOLY -> when {
                            baseLow.contains("oak") -> 14.0
                            baseLow.contains("katalox") -> 10.0
                            else -> 0.0
                        }
                        MageElement.DARK -> when {
                            baseLow.contains("willow") -> 14.0
                            baseLow.contains("katalox") -> 10.0
                            else -> 0.0
                        }
                        else -> 0.0
                    }
                    score += woodBonus
                    if (suffix == "Destruction") {
                        score += 10.0; reasonZh = "同系毕业向法杖·毁灭"; reasonEn = "Matching Staff of Destruction"
                    } else if (suffix == "Focus") {
                        score += 6.0; reasonZh = "专注法杖 (魔命/省蓝)"; reasonEn = "Staff of Focus"
                    } else if (suffix != null && ELEM_SUFFIX_TO_ELEMENT[suffix] == targetElem) {
                        score += 8.0; reasonZh = "同系元素法伤杖"; reasonEn = "Matching Elem Staff"
                    }
                } else if (slot in 3..7 && cat == EquipCategoryType.CLOTH) {
                    if (suffix != null && ELEM_SUFFIX_TO_ELEMENT[suffix] == targetElem) {
                        score += 12.0; reasonZh = "同系元素法伤装"; reasonEn = "Matching Elem Armor"
                    } else if (isProfPiece) {
                        reasonZh = "主修熟练度部件"; reasonEn = "Proficiency Piece"
                    }
                }
            }
        }

        // 3. 场景微调
        when (config.scenario) {
            ContentScenario.TOWER_IW -> {
                if (prefix == "Charged") { score += 8.0; reasonZh = "充能施速 (高难推荐)"; reasonEn = "Charged (High IW/Tower)" }
                if (mat == ArmorMaterial.REACTIVE && suffix == "Barrier") score += 10.0
                if (suffix == "Nimble" || suffix == "Protection" || suffix == "Warding") score += 5.0
            }
            ContentScenario.ISEKAI -> {
                if (suffix == "Focus") score += 8.0
                if (cat == EquipCategoryType.LIGHT && config.baseline.playerLevel <= 300) score += 4.0
            }
            ContentScenario.ARENA_DAILY -> {
                if (prefix == "Radiant" && profile.isMage) score += 5.0
                if (suffix == "Slaughter" && !profile.isMage) score += 4.0
            }
        }

        return AnalyzedCandidate(
            candidate = c,
            category = cat,
            material = mat,
            baseLow = baseLow,
            prefix = prefix,
            suffix = suffix,
            raterScore = raterScore,
            raterGrade = raterGrade,
            avgRollPct = avgRoll,
            isLegacy = isLegacy,
            slotFitScore = round1(score.coerceIn(0.0, 130.0)),
            hardRejected = hardRejected,
            isProficiencyPiece = isProfPiece,
            schoolProfValue = schoolProf,
            maccValue = macc,
            wisValue = wis,
            magicDmgValue = magicDmg,
            matchingEdbValue = matchingEdb,
            burdenValue = burden,
            interferenceValue = interference,
            manaConPct = manaConPct,
            isBalanceSuffix = suffix == "Balance",
            reasonZh = reasonZh,
            reasonEn = reasonEn,
        )
    }

    private fun isMainWeaponAllowedForProfile(a: AnalyzedCandidate, profile: BuildProfile): Boolean = when (profile) {
        BuildProfile.LEVELING_1_310 -> a.category == EquipCategoryType.TWO_HANDED || a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_1H_SHIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_2H -> a.category == EquipCategoryType.TWO_HANDED
        BuildProfile.MELEE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_NITEN -> a.baseLow.contains("katana")
        BuildProfile.MAGE_1H -> a.category == EquipCategoryType.ONE_HANDED
        else -> a.category == EquipCategoryType.STAFF
    }

    private fun isOffWeaponAllowedForProfile(a: AnalyzedCandidate, profile: BuildProfile): Boolean = when (profile) {
        BuildProfile.MELEE_1H_SHIELD -> a.category == EquipCategoryType.SHIELD
        BuildProfile.MELEE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_NITEN -> a.baseLow.contains("wakizashi")
        BuildProfile.MAGE_1H -> a.category == EquipCategoryType.SHIELD
        BuildProfile.LEVELING_1_310 -> a.category == EquipCategoryType.SHIELD
        else -> false
    }

    private fun buildWeaponPairs(
        mainList: List<AnalyzedCandidate>,
        offList: List<AnalyzedCandidate>,
        offLocked: Boolean,
        lockedOff: AnalyzedCandidate?,
        config: AdvisorConfig,
    ): List<Pair<AnalyzedCandidate?, AnalyzedCandidate?>> {
        val pairs = mutableListOf<Pair<AnalyzedCandidate?, AnalyzedCandidate?>>()
        if (mainList.isEmpty()) return pairs
        for (m in mainList) {
            val is2H = m.category == EquipCategoryType.TWO_HANDED || m.category == EquipCategoryType.STAFF
            if (is2H && config.profile != BuildProfile.MELEE_NITEN) {
                pairs += m to null
            } else if (offLocked) {
                val validOff = if (lockedOff != null && lockedOff.candidate.equipId != m.candidate.equipId) lockedOff else null
                pairs += m to validOff
            } else {
                val legalOffs = offList.filter { it.candidate.equipId != m.candidate.equipId }
                if (legalOffs.isEmpty()) {
                    pairs += m to null
                } else {
                    legalOffs.take(6).forEach { o -> pairs += m to o }
                }
            }
        }
        return pairs.distinctBy { (a, b) -> "${a?.candidate?.equipId ?: -1}:${b?.candidate?.equipId ?: -1}" }
    }

    private fun pruneArmorPool(
        items: List<AnalyzedCandidate>,
        slot: Int,
        config: AdvisorConfig,
    ): List<AnalyzedCandidate?> {
        if (items.size <= 10) return items
        val keep = LinkedHashMap<Long, AnalyzedCandidate>()
        items.firstOrNull { it.candidate.isCurrentlyEquipped }?.let { keep[it.candidate.equipId] = it }
        items.sortedByDescending { it.slotFitScore }.take(5).forEach { keep[it.candidate.equipId] = it }
        if (config.profile.isMage) {
            items.filter { it.isProficiencyPiece }.sortedByDescending { it.schoolProfValue }.take(2)
                .forEach { keep[it.candidate.equipId] = it }
            items.sortedByDescending { it.maccValue }.take(2).forEach { keep[it.candidate.equipId] = it }
        } else {
            items.filter { it.isBalanceSuffix }.sortedByDescending { it.slotFitScore }.take(2)
                .forEach { keep[it.candidate.equipId] = it }
            if (config.profile == BuildProfile.LEVELING_1_310) {
                val wantMat = if (slot in listOf(4, 6, 7)) ArmorMaterial.POWER else ArmorMaterial.SHADE
                items.filter { it.material == wantMat }.sortedByDescending { it.slotFitScore }.take(2)
                    .forEach { keep[it.candidate.equipId] = it }
            }
        }
        return keep.values.toList()
    }

    // ─── Layer 3：套装级确定性约束评估 ─────────────────────────────────────────

    private fun evaluateSet(
        arr: Array<AnalyzedCandidate?>,
        config: AdvisorConfig,
        currentIds: LongArray,
    ): SetSummary {
        var filledSlots = 0
        var weightedSum = 0.0
        var weightTotal = 0.0
        var clothCnt = 0; var lightCnt = 0; var heavyCnt = 0
        var powerCnt = 0; var shadeCnt = 0; var phaseCnt = 0; var cottonCnt = 0
        var balanceCount = 0
        var sumSchoolProf = 0.0
        var sumMacc = 0.0
        var sumWis = 0.0
        var sumMagicDmg = 0.0
        var sumMatchingEdb = 0.0
        var sumBurden = 0.0
        var sumInterference = 0.0
        var sumManaConPct = 0.0
        var arcanistLightCnt = 0
        var changedCount = 0

        // 槽位权重（主手最高，身/腿高于头/手/鞋，让熟练度件自然优先塞进低权重槽位）
        val slotWeights = doubleArrayOf(0.0, 2.2, 1.2, 0.9, 1.35, 0.85, 1.15, 0.85)

        for (slot in 1..7) {
            val item = arr[slot]
            val cid = item?.candidate?.equipId ?: -1L
            if (cid != currentIds[slot]) changedCount++
            if (item == null) continue
            filledSlots++
            val w = slotWeights[slot]
            weightedSum += item.slotFitScore * w
            weightTotal += w
            sumSchoolProf += item.schoolProfValue
            sumMacc += item.maccValue
            sumWis += item.wisValue
            sumMagicDmg += item.magicDmgValue
            sumMatchingEdb += item.matchingEdbValue
            sumBurden += item.burdenValue
            sumInterference += item.interferenceValue
            sumManaConPct += item.manaConPct
            if (slot in 3..7) {
                when (item.category) {
                    EquipCategoryType.CLOTH -> clothCnt++
                    EquipCategoryType.LIGHT -> {
                        lightCnt++
                        if (item.suffix == "Arcanist" || item.suffix == "Battlecaster") arcanistLightCnt++
                    }
                    EquipCategoryType.HEAVY -> heavyCnt++
                    else -> Unit
                }
                when (item.material) {
                    ArmorMaterial.POWER -> powerCnt++
                    ArmorMaterial.SHADE -> shadeCnt++
                    ArmorMaterial.PHASE -> phaseCnt++
                    ArmorMaterial.COTTON -> cottonCnt++
                    else -> Unit
                }
                if (item.isBalanceSuffix) balanceCount++
            }
        }

        val avgScore = if (weightTotal > 0.0) weightedSum / weightTotal else 0.0
        var setBonus = 0.0

        // 1. 护甲 ≥ 3 件同大类激活规则（物理只认重甲/轻甲，纯法系认布甲，1H 法允许 ≥3 秘法/战法轻甲混搭）
        val validDomCount = when {
            config.profile == BuildProfile.MAGE_1H -> maxOf(clothCnt, arcanistLightCnt)
            config.profile.isMage -> clothCnt
            else -> maxOf(heavyCnt, lightCnt)
        }
        val domClass = when {
            config.profile == BuildProfile.MAGE_1H -> when {
                clothCnt == 0 && arcanistLightCnt == 0 -> null
                clothCnt >= arcanistLightCnt -> EquipCategoryType.CLOTH
                else -> EquipCategoryType.LIGHT
            }
            config.profile.isMage -> if (clothCnt > 0) EquipCategoryType.CLOTH else null
            heavyCnt == 0 && lightCnt == 0 -> null
            heavyCnt >= lightCnt -> EquipCategoryType.HEAVY
            else -> EquipCategoryType.LIGHT
        }
        val wrongArmorCount = when {
            config.profile == BuildProfile.MAGE_1H -> heavyCnt + (lightCnt - arcanistLightCnt).coerceAtLeast(0)
            config.profile.isMage -> heavyCnt + lightCnt
            else -> clothCnt
        }
        val armorSetActive = validDomCount >= 3
        setBonus += when {
            validDomCount >= 5 -> 8.0
            validDomCount >= 3 -> 6.0
            else -> -18.0
        }
        if (wrongArmorCount > 0) {
            setBonus -= wrongArmorCount * 22.0
        }
        if (config.profile == BuildProfile.LEVELING_1_310 && powerCnt >= 3 && shadeCnt >= 2) {
            setBonus += 8.0 // 3 动力 + 2 影甲经典开荒组合加成
        }

        // 2. 法师确定性 PF 达标、MACC 校验、双乘区协同（基础魔伤 × 匹配EDB）与 0.91 干涉蓝耗惩罚
        var pf: Double? = null
        var targetPf: Double? = null
        var pfPassed: Boolean? = null
        var totalMacc: Double? = null
        var reqMacc: Double? = null
        var maccPassed: Boolean? = null

        if (config.profile.isMage) {
            val baseProf = when (config.profile.element) {
                MageElement.HOLY -> config.baseline.baseDivineProf
                MageElement.DARK -> config.baseline.baseForbiddenProf
                else -> config.baseline.baseElementalProf
            }
            val mlv = config.targetMonsterLevel.coerceIn(1, 9999)
            val rawPf = max(0.0, (baseProf + sumSchoolProf - mlv) / mlv.toDouble())
            val tgt = config.profile.targetPf
            pf = round2(rawPf)
            targetPf = tgt
            pfPassed = rawPf >= tgt - 0.01

            // PF 逼近目标线时给奖励，超过目标线即封顶不鼓励继续溢出
            val pfProgress = (min(rawPf, tgt) / max(0.1, tgt))
            setBonus += pfProgress * 12.0
            if (rawPf > tgt + 0.18 && sumSchoolProf > 0.0) {
                setBonus -= min(6.0, (rawPf - tgt - 0.18) * 10.0)
            }

            val maccVal = config.baseline.baseMagicAccuracy + sumMacc + sumWis * 0.04
            val monsterResist = mlv * config.monsterClass.resistMult
            val req = monsterResist * (1.0319 + config.towerFloor.coerceIn(0, 200) * 0.0004)
            totalMacc = round1(maccVal)
            reqMacc = round1(req)
            maccPassed = maccVal >= req
            if (maccVal >= req) {
                setBonus += 4.0
            } else {
                val gapRatio = ((req - maccVal) / max(1.0, req)).coerceIn(0.0, 1.0)
                setBonus -= gapRatio * 8.0
            }

            // 0.91 双乘区边际协同：基础魔法伤害 × (1 + 匹配EDB/100)
            if (sumMagicDmg > 0.0 && sumMatchingEdb > 0.0) {
                val baseFactor = (350.0 + sumMagicDmg) / 350.0
                val edbFactor = 1.0 + sumMatchingEdb / 100.0
                val dualGain = (kotlin.math.ln(baseFactor * edbFactor) * 2.2).coerceIn(0.0, 5.5)
                setBonus += dualGain
            }

            // 0.91 干涉机制：每点干涉使法术蓝耗 +0.5%，并与魔力消耗降低乘算
            if (sumInterference > 0.0) {
                val effManaMult = (1.0 + sumInterference * 0.005) * (1.0 - (sumManaConPct / 100.0).coerceIn(0.0, 0.70))
                if (effManaMult > 1.08) {
                    setBonus -= min(12.0, (effManaMult - 1.08) * 22.0)
                }
            }
        } else {
            if (config.profile == BuildProfile.MELEE_2H || config.profile == BuildProfile.MELEE_1H_SHIELD) {
                // 物理 2H/1H 动力甲混 1~2 件平衡补命中，超过 2 件收益递减
                if (balanceCount in 1..2) setBonus += 3.0
                else if (balanceCount >= 4) setBonus -= 4.0
            }
            // 0.91 负重机制：>40 削减近战攻速加成，50 回避-25%，100 回避-100%（压攻速流血模式除外）
            val speedSensitive = (config.profile == BuildProfile.MELEE_DUAL_WIELD) ||
                (config.profile == BuildProfile.MELEE_NITEN && !config.nitenSlowSpeedMode)
            if (speedSensitive && sumBurden > 50.0) {
                setBonus -= min(10.0, (sumBurden - 50.0) * 0.14)
            } else if (!config.nitenSlowSpeedMode && sumBurden > 95.0) {
                setBonus -= min(8.0, (sumBurden - 95.0) * 0.16)
            }
        }

        // 空槽位惩罚（单手/双持/二天/盾流派缺副手或防具）
        val expectedSlots = if (arr[1]?.category == EquipCategoryType.TWO_HANDED || arr[1]?.category == EquipCategoryType.STAFF) 6 else 7
        val missing = (expectedSlots - filledSlots).coerceAtLeast(0)
        setBonus -= missing * 12.0

        val finalScore = (avgScore + setBonus).coerceIn(0.0, 100.0)
        val grade = when {
            finalScore >= 90.0 -> "S+"
            finalScore >= 80.0 -> "S"
            finalScore >= 68.0 -> "A"
            finalScore >= 52.0 -> "B"
            finalScore >= 35.0 -> "C"
            else -> "D"
        }

        val (armorZh, armorEn) = buildArmorBreakdownText(clothCnt, lightCnt, heavyCnt, powerCnt, shadeCnt, phaseCnt, cottonCnt)

        return SetSummary(
            totalScore = round1(finalScore),
            avgSlotScore = round1(avgScore),
            grade = grade,
            dominantArmorClass = domClass,
            dominantArmorCount = validDomCount,
            armorSetActive = armorSetActive,
            armorBreakdownZh = armorZh,
            armorBreakdownEn = armorEn,
            balanceCount = balanceCount,
            proficiencyFactor = pf,
            targetPf = targetPf,
            pfPassed = pfPassed,
            totalMacc = totalMacc,
            requiredMacc = reqMacc,
            maccPassed = maccPassed,
            totalBurden = round1(sumBurden),
            totalInterference = round1(sumInterference),
            changedSlotCount = changedCount,
        )
    }

    private fun buildArmorBreakdownText(
        cloth: Int, light: Int, heavy: Int,
        power: Int, shade: Int, phase: Int, cotton: Int,
    ): Pair<String, String> {
        val zh = mutableListOf<String>()
        val en = mutableListOf<String>()
        if (power > 0 && shade > 0 && power + shade == heavy + light && cloth == 0) {
            return "${power} 动力 + ${shade} 影甲" to "$power Power + $shade Shade"
        }
        if (phase > 0 && cotton > 0 && phase + cotton == cloth && light == 0 && heavy == 0) {
            return "${phase} 相位 + ${cotton} 棉布" to "$phase Phase + $cotton Cotton"
        }
        if (heavy > 0) { zh += "${heavy} 重甲"; en += "$heavy Heavy" }
        if (light > 0) { zh += "${light} 轻甲"; en += "$light Light" }
        if (cloth > 0) { zh += "${cloth} 布甲"; en += "$cloth Cloth" }
        if (zh.isEmpty()) return "无护甲" to "No Armor"
        return zh.joinToString(" + ") to en.joinToString(" + ")
    }

    private fun buildExplanations(
        s: SetSummary,
        config: AdvisorConfig,
    ): Quad<List<String>, List<String>, List<String>, List<String>> {
        val hZh = mutableListOf<String>()
        val hEn = mutableListOf<String>()
        val wZh = mutableListOf<String>()
        val wEn = mutableListOf<String>()

        if (s.armorSetActive) {
            hZh += "${s.armorBreakdownZh} (激活套装)"
            hEn += "${s.armorBreakdownEn} (Set Active)"
        } else {
            wZh += "同系护甲不足 3 件 (${s.armorBreakdownZh})，未激活护甲套装技能"
            wEn += "Fewer than 3 matching armor pieces (${s.armorBreakdownEn}); armor bonus inactive"
        }

        if (s.proficiencyFactor != null && s.targetPf != null) {
            if (s.pfPassed == true) {
                hZh += "PF ${String.format(Locale.US, "%.2f", s.proficiencyFactor)} ✓"
                hEn += "PF ${String.format(Locale.US, "%.2f", s.proficiencyFactor)} ✓"
            } else {
                wZh += "熟练度因子 PF ${String.format(Locale.US, "%.2f", s.proficiencyFactor)}，低于建议目标 ${String.format(Locale.US, "%.2f", s.targetPf)}"
                wEn += "PF ${String.format(Locale.US, "%.2f", s.proficiencyFactor)} is below target ${String.format(Locale.US, "%.2f", s.targetPf)}"
            }
        }

        if (s.totalMacc != null && s.requiredMacc != null) {
            if (s.maccPassed == true) {
                hZh += "穿抗达标 ✓"
                hEn += "MACC Passed ✓"
            } else {
                val gap = (s.requiredMacc - s.totalMacc).toInt().coerceAtLeast(1)
                wZh += "穿抗差 $gap MACC（当前 ${s.totalMacc.toInt()} / 需 ${s.requiredMacc.toInt()}）"
                wEn += "Short $gap MACC (${s.totalMacc.toInt()} / ${s.requiredMacc.toInt()})"
            }
        }

        if (!config.profile.isMage && s.balanceCount > 0) {
            hZh += "含 ${s.balanceCount} 件平衡补命中"
            hEn += "${s.balanceCount} Balance piece(s)"
        }

        if (config.profile.isMage && s.totalInterference >= 20.0) {
            val manaInc = round1(s.totalInterference * 0.5)
            wZh += "总干涉 ${s.totalInterference}（法术基础蓝耗 +${manaInc}%），建议优先布甲或秘法/战法师/轻羽"
            wEn += "Total Interference ${s.totalInterference} (+${manaInc}% spell mana cost)"
        }
        if (!config.profile.isMage && !config.nitenSlowSpeedMode && s.totalBurden >= 100.0) {
            wZh += "总负重 ${s.totalBurden} ≥ 100（回避大幅归零且显著削减攻速加成）"
            wEn += "Total Burden ${s.totalBurden} ≥ 100 (heavy evade & attack speed penalty)"
        }

        if (s.changedSlotCount == 0) {
            hZh += "当前穿戴已是此方案"
            hEn += "Already equipped"
        }

        return Quad(hZh, hEn, wZh, wEn)
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun loadoutKey(arr: Array<AnalyzedCandidate?>): String = buildString {
        for (i in 1..7) {
            append(arr[i]?.candidate?.equipId ?: -1L)
            append(',')
        }
    }

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
    private fun round2(v: Double): Double = round(v * 100.0) / 100.0

    private const val EXHAUSTIVE_LIMIT = 50_000L
    private const val BEAM_WIDTH = 60
}

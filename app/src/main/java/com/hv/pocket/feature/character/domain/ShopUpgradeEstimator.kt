package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterOverviewPage
import com.hv.pocket.feature.character.data.EquipCategoryType
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.AdvisorConfig
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.CharacterBaseline
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.ContentScenario
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.EvaluationMode
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.SlotCandidate
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

/**
 * 商店 / 军械库「对当前玩家提升」近似估算引擎（仅作排序参考，不保证绝对准确）。
 *
 * 核心设计：
 * 1. 自动基于玩家当前已穿 7 件装备与实时 #stats_scrollable 面板反推脱装裸基线，自动识别当前流派；
 * 2. 对每件缓存装备执行「单槽位替换推演」（兼顾现穿实战与魂绑强化潜力，复用 [LoadoutAdvisorEngine] 的 0.91 三维度公式）；
 * 3. 引入 HV 魂绑 +100 级规则的渐进式穿戴门槛权重：
 *    - ≤ 玩家等级 / 未定级 / 已魂绑：零扣分（可直穿）
 *    - 高出 1..100 级（需魂绑跨级穿戴）：随超出等级平滑增重惩罚（-2 ~ -12 分），等级越高越难穿，除非属性真的极佳才能顶到前排
 *    - 超出 +100 级（当前即使魂绑也无法穿戴）：大幅降权（-18 ~ -60 分），仅极少数终局神胚仍可浮出提示留仓
 */
object ShopUpgradeEstimator {

    enum class LevelAccessTier {
        DIRECT,             // 可直穿 / 未定级 / 已魂绑
        SOULBOUND_REQUIRED, // 高出 1..100 级，需魂绑才可穿戴
        OVER_SOULBOUND_CAP, // 高出 >100 级，当前暂不可穿戴
    }

    data class PlayerUpgradeContext(
        val playerLevel: Int,
        val isIsekai: Boolean,
        val profile: BuildProfile,
        val scenario: ContentScenario,
        val baseline: CharacterBaseline,
        val equippedBySlot: Map<Int, SlotCandidate?>,
    )

    data class ShopUpgradeEstimate(
        /** 最终排序综合分（含等级门槛降权；不兼容流派为 -999.0）。 */
        val sortScore: Double,
        /** 剔除等级门槛前的原始综合提升分（正数=相对当前穿戴有提升）。 */
        val rawGainScore: Double,
        /** 三维度近似变化（输出 / 生存 / 循环）。 */
        val dpsDeltaPct: Double,
        val survivalDeltaPct: Double,
        val cycleDeltaPct: Double,
        val isCompatible: Boolean,
        val accessTier: LevelAccessTier,
        val levelExcess: Int,
        val levelPenalty: Double,
        val targetSlot: Int?,
        val badgeZh: String,
        val badgeEn: String,
    )

    private val NUM_REGEX = Regex("""[-+]?\d+(?:,\d+)*(?:\.\d+)?""")

    private fun parseNum(raw: String?): Double? =
        raw?.let { NUM_REGEX.find(it)?.value?.replace(",", "")?.toDoubleOrNull() }

    /** 从角色实时装备页与概览页构建一次估算上下文（同一批商店装备共享复用）。 */
    fun prepareContext(
        eqPage: CharacterEquipmentPage,
        overviewPage: CharacterOverviewPage?,
    ): PlayerUpgradeContext {
        val lv = (overviewPage?.levelNumber ?: 450).coerceIn(1, 500)
        val isIsekai = eqPage.slots.any { it.clickUrl?.contains("/isekai", ignoreCase = true) == true }
        val equippedMap = linkedMapOf<Int, SlotCandidate?>()
        eqPage.slots.forEachIndexed { idx, slot ->
            val logicalSlot = toLogicalSlot(slot.slotId, slot.slotName, idx)
            if (!slot.isEmpty && !slot.isUnavailable && slot.equipId != null) {
                equippedMap[logicalSlot] = SlotCandidate(
                    slotId = logicalSlot,
                    slotName = slot.slotName,
                    equipId = slot.equipId,
                    equipKey = slot.equipKey,
                    name = slot.itemName,
                    quality = slot.quality,
                    detail = slot.inlineDetail,
                    isCurrentlyEquipped = true,
                )
            } else {
                equippedMap[logicalSlot] = null
            }
        }

        val baseline = buildBaselineFromPages(eqPage, overviewPage, equippedMap, lv, isIsekai)
        val profile = detectCurrentProfile(equippedMap, lv)
        val scenario = if (isIsekai) ContentScenario.ISEKAI else ContentScenario.ARENA_DAILY

        return PlayerUpgradeContext(
            playerLevel = lv,
            isIsekai = isIsekai,
            profile = profile,
            scenario = scenario,
            baseline = baseline,
            equippedBySlot = equippedMap,
        )
    }

    /** 估算单件商店/军械库装备对当前玩家的提升与穿戴门槛。 */
    fun estimate(
        equipId: Long,
        name: String,
        quality: EquipmentQuality,
        detail: EquipmentDetail?,
        ctx: PlayerUpgradeContext,
    ): ShopUpgradeEstimate? {
        if (detail == null) return null
        val rater = HvEquipmentRater.rate(detail)
        if (rater?.breakdown?.isLegacyCollectible == true) {
            return incompatibleEstimate("旧版收藏", "Legacy")
        }

        val cat = EquipCategoryType.detect(detail.category, name)
        val targetSlots = resolveCandidateSlots(cat, name, ctx.profile)
        if (targetSlots.isEmpty()) {
            return incompatibleEstimate("流派不符", "Wrong Build")
        }

        // 流派元素 / 护甲大类硬过滤
        if (!isBuildCompatible(detail, name, cat, targetSlots.first(), ctx.profile, rater?.breakdown?.prefixLabel, rater?.breakdown?.suffixLabel)) {
            return incompatibleEstimate("流派不符", "Wrong Build")
        }

        // 等级门槛与魂绑 +100 级权重计算
        val tier = EquipmentStatScaler.parseTierInfo(detail)
        val isUnassigned = EquipmentStatScaler.isUnassignedLevel(detail)
        val itemLv = tier.level
        val levelExcess = when {
            tier.isSoulbound || isUnassigned || itemLv == null -> 0
            else -> (itemLv - ctx.playerLevel).coerceAtLeast(0)
        }
        val (accessTier, levelPenalty) = computeLevelAccessibility(levelExcess)

        // 若装备高于玩家等级但在可魂绑 +100 级范围内（或未定级），实战评估时按魂绑后在玩家当前等级的有效属性计算；
        // 若低于玩家等级的固定定级装，则在现穿模式保持不缩放、潜力模式投影到 Lv.500。
        val simDetail = if (accessTier == LevelAccessTier.SOULBOUND_REQUIRED) {
            detail.copy(levelOrTier = "Level Unassigned")
        } else {
            detail
        }

        val currentCfg = AdvisorConfig(
            profile = ctx.profile,
            scenario = ctx.scenario,
            evalMode = EvaluationMode.CURRENT,
            targetMonsterLevel = ctx.playerLevel.coerceIn(1, 500),
            baseline = ctx.baseline,
        )
        val endgameWeight = endgamePotentialWeight(quality, ctx.isIsekai)
        val endgameCfg = if (endgameWeight > 0.0) currentCfg.copy(evalMode = EvaluationMode.ENDGAME_BASE) else null

        var bestSlot: Int? = null
        var bestRawGain = Double.NEGATIVE_INFINITY
        var bestDpsPct = 0.0
        var bestSurvPct = 0.0
        var bestCycPct = 0.0

        for (slot in targetSlots) {
            val cand = SlotCandidate(
                slotId = slot,
                slotName = "Slot $slot",
                equipId = equipId,
                name = name,
                quality = quality,
                detail = simDetail,
                isCurrentlyEquipped = false,
            )
            val swapped = HashMap(ctx.equippedBySlot)
            swapped[slot] = cand
            if (slot == 1 && (cat == EquipCategoryType.TWO_HANDED || cat == EquipCategoryType.STAFF) &&
                ctx.profile != BuildProfile.MELEE_NITEN
            ) {
                swapped[2] = null
            }

            val (refCur, candCur) = LoadoutAdvisorEngine.evaluateSingleSwap(ctx.equippedBySlot, swapped, currentCfg)
            val curDelta = candCur.totalScore - refCur.totalScore
            val blendedGain = if (endgameCfg != null) {
                val (refEnd, candEnd) = LoadoutAdvisorEngine.evaluateSingleSwap(ctx.equippedBySlot, swapped, endgameCfg)
                val endDelta = candEnd.totalScore - refEnd.totalScore
                curDelta * (1.0 - endgameWeight) + endDelta * endgameWeight
            } else {
                curDelta
            }

            if (blendedGain > bestRawGain) {
                bestRawGain = blendedGain
                bestSlot = slot
                bestDpsPct = candCur.dpsDeltaPct
                bestSurvPct = candCur.survivalDeltaPct
                bestCycPct = candCur.cycleDeltaPct
            }
        }

        val finalSortScore = round1(bestRawGain - levelPenalty)
        val rawGainRounded = round1(bestRawGain)
        val sortSign = if (finalSortScore > 0.05) "+" else ""
        val rawSign = if (rawGainRounded > 0.05) "+" else ""
        val sortStr = "$sortSign${String.format(Locale.US, "%.1f", finalSortScore)}"
        val rawStr = "$rawSign${String.format(Locale.US, "%.1f", rawGainRounded)}"

        // 主数值固定显示实际参与排序的综合分（含等级门槛降权），确保列表从上到下严格单调有序；
        // 若触发了魂绑跨级或超+100级扣分，在括号内补充扣除前的原始提升分与门槛说明。
        val badgeZh = when (accessTier) {
            LevelAccessTier.DIRECT -> "预估 $sortStr"
            LevelAccessTier.SOULBOUND_REQUIRED -> "预估 $sortStr (原$rawStr · 魂绑+${levelExcess}级)"
            LevelAccessTier.OVER_SOULBOUND_CAP -> "预估 $sortStr (原$rawStr · 超+100级)"
        }
        val badgeEn = when (accessTier) {
            LevelAccessTier.DIRECT -> "Est $sortStr"
            LevelAccessTier.SOULBOUND_REQUIRED -> "Est $sortStr (raw $rawStr · SB +${levelExcess}Lv)"
            LevelAccessTier.OVER_SOULBOUND_CAP -> "Est $sortStr (raw $rawStr · >+100Lv)"
        }

        return ShopUpgradeEstimate(
            sortScore = finalSortScore,
            rawGainScore = rawGainRounded,
            dpsDeltaPct = bestDpsPct,
            survivalDeltaPct = bestSurvPct,
            cycleDeltaPct = bestCycPct,
            isCompatible = true,
            accessTier = accessTier,
            levelExcess = levelExcess,
            levelPenalty = round1(levelPenalty),
            targetSlot = bestSlot,
            badgeZh = badgeZh,
            badgeEn = badgeEn,
        )
    }

    /**
     * 终局满强潜力（Lv.500）权重：
     * - 主世界：仅传奇（可升无双）/ 无双具备长期投入强化的价值（35%），其余品质 100% 纯看现穿实战；
     * - 异世界：传奇 / 无双 35%，史诗（紫装）赛季期可适度培养给 15%，精良及以下 100% 纯看现穿实战。
     */
    internal fun endgamePotentialWeight(quality: EquipmentQuality, isIsekai: Boolean): Double = when (quality) {
        EquipmentQuality.PEERLESS, EquipmentQuality.LEGENDARY -> 0.35
        EquipmentQuality.MAGNIFICENT -> if (isIsekai) 0.15 else 0.0
        else -> 0.0
    }

    /**
     * HV 魂绑 +100 级平滑渐进式门槛权重（无断崖跳变）：
     * - levelExcess == 0: 0 惩罚（可直穿 / 未定级 / 已魂绑）
     * - 1..100 级（可魂绑跨级穿戴）: 11.0 × (excess/100)^1.35（+5级≈-0.2，+10级≈-0.5，+50级≈-4.3，+100级=-11.0）
     * - 101..120 级（差几级即可拉入 +100 魂绑范围）: 11.0 + 4.0 × ((excess-100)/20)^1.2（+105级≈-11.8，+110级≈-12.7，+120级=-15.0）
     * - >120 级（当前差距较大暂不可穿）: 15.0 + ((excess-120)/100).coerceAtMost(3.0) × 15.0（+150级=-19.5，+200级=-27.0，封顶 -60.0）
     */
    internal fun computeLevelAccessibility(levelExcess: Int): Pair<LevelAccessTier, Double> {
        return when {
            levelExcess <= 0 -> LevelAccessTier.DIRECT to 0.0
            levelExcess <= 100 -> {
                val ratio = levelExcess / 100.0
                val penalty = 11.0 * ratio.pow(1.35)
                LevelAccessTier.SOULBOUND_REQUIRED to penalty
            }
            levelExcess <= 120 -> {
                val nearRatio = (levelExcess - 100) / 20.0
                val penalty = 11.0 + 4.0 * nearRatio.pow(1.2)
                LevelAccessTier.OVER_SOULBOUND_CAP to penalty
            }
            else -> {
                val over = ((levelExcess - 120) / 100.0).coerceAtMost(3.0)
                val penalty = 15.0 + over * 15.0
                LevelAccessTier.OVER_SOULBOUND_CAP to penalty
            }
        }
    }

    private fun incompatibleEstimate(zh: String, en: String) = ShopUpgradeEstimate(
        sortScore = -999.0,
        rawGainScore = -999.0,
        dpsDeltaPct = 0.0,
        survivalDeltaPct = 0.0,
        cycleDeltaPct = 0.0,
        isCompatible = false,
        accessTier = LevelAccessTier.DIRECT,
        levelExcess = 0,
        levelPenalty = 0.0,
        targetSlot = null,
        badgeZh = zh,
        badgeEn = en,
    )

    private fun resolveCandidateSlots(
        cat: EquipCategoryType,
        name: String,
        profile: BuildProfile,
    ): List<Int> {
        val low = name.lowercase(Locale.US)
        return when (cat) {
            EquipCategoryType.STAFF -> if (profile.isMage && profile != BuildProfile.MAGE_1H && profile != BuildProfile.MAGE_DUAL_WIELD) listOf(1) else emptyList()
            EquipCategoryType.TWO_HANDED -> when {
                profile == BuildProfile.MELEE_NITEN -> if (low.contains("katana")) listOf(1) else emptyList()
                profile == BuildProfile.MELEE_2H || profile == BuildProfile.LEVELING_1_310 -> listOf(1)
                else -> emptyList()
            }
            EquipCategoryType.ONE_HANDED -> when (profile) {
                BuildProfile.MELEE_1H_SHIELD, BuildProfile.MAGE_1H, BuildProfile.LEVELING_1_310 -> listOf(1)
                BuildProfile.MELEE_DUAL_WIELD, BuildProfile.MAGE_DUAL_WIELD -> listOf(1, 2)
                BuildProfile.MELEE_NITEN -> if (low.contains("wakizashi")) listOf(2) else emptyList()
                else -> emptyList()
            }
            EquipCategoryType.SHIELD -> when (profile) {
                BuildProfile.MELEE_1H_SHIELD, BuildProfile.MAGE_1H, BuildProfile.LEVELING_1_310 -> listOf(2)
                else -> emptyList()
            }
            EquipCategoryType.CLOTH, EquipCategoryType.LIGHT, EquipCategoryType.HEAVY -> {
                val armorSlot = when {
                    low.contains("cap") || low.contains("helm") || low.contains("coif") -> 3
                    low.contains("robe") || low.contains("breastplate") || low.contains("cuirass") ||
                        low.contains("armor") || low.contains("tunic") -> 4
                    low.contains("glove") || low.contains("gauntlet") || low.contains("bracer") ||
                        low.contains("mitt") -> 5
                    low.contains("pant") || low.contains("legging") || low.contains("greave") ||
                        low.contains("trouser") -> 6
                    low.contains("shoe") || low.contains("boot") || low.contains("sabaton") ||
                        low.contains("slipper") -> 7
                    else -> null
                }
                if (armorSlot != null) listOf(armorSlot) else emptyList()
            }
            else -> emptyList()
        }
    }

    private fun isBuildCompatible(
        detail: EquipmentDetail,
        name: String,
        cat: EquipCategoryType,
        slot: Int,
        profile: BuildProfile,
        prefix: String?,
        suffix: String?,
    ): Boolean {
        val elemPrefix = mapOf(
            "Fiery" to MageElement.FIRE, "Arctic" to MageElement.COLD,
            "Shocking" to MageElement.ELEC, "Tempestuous" to MageElement.WIND,
            "Hallowed" to MageElement.HOLY, "Demonic" to MageElement.DARK,
        )
        val elemSuffix = mapOf(
            "Surtr" to MageElement.FIRE, "Niflheim" to MageElement.COLD,
            "Mjolnir" to MageElement.ELEC, "Freyr" to MageElement.WIND,
            "Heimdall" to MageElement.HOLY, "Fenrir" to MageElement.DARK,
        )
        if (profile.isMage) {
            if (slot in 3..7) {
                if (cat == EquipCategoryType.HEAVY) return false
                val allowArcanist = (profile == BuildProfile.MAGE_1H || profile == BuildProfile.MAGE_DUAL_WIELD) &&
                    (suffix == "Arcanist" || suffix == "Battlecaster")
                if (cat == EquipCategoryType.LIGHT && !allowArcanist) return false
            }
            val targetElem = profile.element
            if (targetElem != null) {
                if (cat == EquipCategoryType.STAFF) {
                    if (prefix == "Ethereal") return false
                    val pe = prefix?.let { elemPrefix[it] }
                    val se = suffix?.let { elemSuffix[it] }
                    if (pe != null && pe != targetElem) return false
                    if (se != null && se != targetElem) return false
                } else if (slot in 3..7 && cat == EquipCategoryType.CLOTH) {
                    val se = suffix?.let { elemSuffix[it] }
                    if (se != null && se != targetElem) return false
                }
            }
            return true
        } else {
            if (slot in 3..7 && cat == EquipCategoryType.CLOTH) return false
            if (profile != BuildProfile.LEVELING_1_310) {
                if (slot == 1 && (suffix == "Focus" || suffix == "Destruction" || suffix == "Battlecaster")) return false
                if (slot == 2 && cat == EquipCategoryType.ONE_HANDED && (suffix == "Focus" || suffix == "Destruction")) return false
                if (slot == 2 && cat == EquipCategoryType.ONE_HANDED && suffix == "Battlecaster" && profile != BuildProfile.MELEE_NITEN) return false
            }
            return true
        }
    }

    private fun detectCurrentProfile(
        equipped: Map<Int, SlotCandidate?>,
        playerLevel: Int,
    ): BuildProfile {
        val main = equipped[1]
        val off = equipped[2]
        if (main == null) {
            return if (playerLevel <= 310) BuildProfile.LEVELING_1_310 else BuildProfile.MELEE_2H
        }
        val mainCat = EquipCategoryType.detect(main.detail?.category, main.name)
        val offCat = off?.let { EquipCategoryType.detect(it.detail?.category, it.name) }
        val mainLow = main.name.lowercase(Locale.US)
        val offLow = off?.name?.lowercase(Locale.US).orEmpty()
        val mainRating = main.detail?.let { HvEquipmentRater.rate(it)?.breakdown }
        val mainPrefix = mainRating?.prefixLabel
        val mainSuffix = mainRating?.suffixLabel

        return when {
            mainCat == EquipCategoryType.STAFF -> when {
                mainPrefix == "Fiery" || mainSuffix == "Surtr" -> BuildProfile.MAGE_FIRE
                mainPrefix == "Arctic" || mainSuffix == "Niflheim" -> BuildProfile.MAGE_COLD
                mainPrefix == "Shocking" || mainSuffix == "Mjolnir" -> BuildProfile.MAGE_ELEC
                mainPrefix == "Tempestuous" || mainSuffix == "Freyr" -> BuildProfile.MAGE_WIND
                mainPrefix == "Hallowed" || mainSuffix == "Heimdall" -> BuildProfile.MAGE_HOLY
                mainPrefix == "Demonic" || mainSuffix == "Fenrir" -> BuildProfile.MAGE_DARK
                mainLow.contains("oak") -> BuildProfile.MAGE_HOLY
                mainLow.contains("willow") -> BuildProfile.MAGE_DARK
                else -> BuildProfile.MAGE_FIRE
            }
            mainLow.contains("katana") && (off == null || offLow.contains("wakizashi")) -> BuildProfile.MELEE_NITEN
            mainCat == EquipCategoryType.TWO_HANDED -> {
                if (playerLevel <= 310 && mainLow.contains("mace")) BuildProfile.LEVELING_1_310 else BuildProfile.MELEE_2H
            }
            mainCat == EquipCategoryType.ONE_HANDED && (mainSuffix == "Battlecaster" || mainSuffix == "Focus") -> {
                if (offCat == EquipCategoryType.ONE_HANDED) BuildProfile.MAGE_DUAL_WIELD else BuildProfile.MAGE_1H
            }
            mainCat == EquipCategoryType.ONE_HANDED && offCat == EquipCategoryType.ONE_HANDED -> BuildProfile.MELEE_DUAL_WIELD
            mainCat == EquipCategoryType.ONE_HANDED -> BuildProfile.MELEE_1H_SHIELD
            else -> if (playerLevel <= 310) BuildProfile.LEVELING_1_310 else BuildProfile.MELEE_2H
        }
    }

    private fun buildBaselineFromPages(
        eqPage: CharacterEquipmentPage,
        ov: CharacterOverviewPage?,
        equippedMap: Map<Int, SlotCandidate?>,
        lv: Int,
        isIsekai: Boolean,
    ): CharacterBaseline {
        val snap = MageDamageCalculator.extractSnapshot(eqPage, ov)
        val secMap = linkedMapOf<String, LinkedHashMap<String, String>>()
        val flatMap = linkedMapOf<String, String>()
        eqPage.statSections.forEach { sec ->
            val sk = sec.title.trim().lowercase(Locale.US)
            val bucket = secMap.getOrPut(sk) { linkedMapOf() }
            sec.rows.forEach { (label, value) ->
                val rk = label.trim().lowercase(Locale.US)
                if (rk.isNotEmpty() && value.isNotBlank() && value != "-") {
                    if (!bucket.containsKey(rk)) bucket[rk] = value.trim()
                    if (!flatMap.containsKey(rk)) flatMap[rk] = value.trim()
                }
            }
        }
        ov?.combatStatGroups.orEmpty().forEach { grp ->
            val sk = grp.title.trim().lowercase(Locale.US)
            val bucket = secMap.getOrPut(sk) { linkedMapOf() }
            grp.entries.forEach { entry ->
                val rk = entry.label.trim().lowercase(Locale.US)
                if (rk.isNotEmpty() && entry.value.isNotBlank() && entry.value != "-") {
                    if (!bucket.containsKey(rk)) bucket[rk] = entry.value.trim()
                    if (!flatMap.containsKey(rk)) flatMap[rk] = entry.value.trim()
                }
            }
        }

        fun secLookup(secKey: String, vararg rowKeys: String): Double? {
            val matching = secMap.entries.filter { it.key == secKey || it.key.contains(secKey) }.map { it.value }
            for (sec in matching) {
                for (rk in rowKeys) sec[rk]?.let { parseNum(it) }?.let { return it }
                for (rk in rowKeys) sec.entries.firstOrNull { it.key.contains(rk) }?.value?.let { parseNum(it) }?.let { return it }
            }
            return null
        }

        fun flatLookup(vararg rowKeys: String): Double? {
            for (rk in rowKeys) flatMap[rk]?.let { parseNum(it) }?.let { return it }
            for (rk in rowKeys) flatMap.entries.firstOrNull { it.key.contains(rk) }?.value?.let { parseNum(it) }?.let { return it }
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
        val liveMagDmg = snap.magicDamageBase.takeIf { it > 0.0 } ?: secLookup("magic attack", "damage bonus", "magic damage") ?: 800.0
        val liveMagAcc = snap.magicAccuracy.takeIf { it > 0.0 } ?: secLookup("magic attack", "accuracy") ?: 250.0
        val liveManaCostMod = secLookup("magic attack", "mana cost modifier") ?: 0.0
        val liveManaCon = (-liveManaCostMod).coerceAtLeast(0.0)
        val liveCounterRes = secLookup("magic attack", "counter-resist") ?: 0.0

        var eqStr = 0.0; var eqDex = 0.0; var eqAgi = 0.0; var eqEnd = 0.0; var eqInt = 0.0; var eqWis = 0.0
        var eqAtkDmg = 0.0; var eqAtkAcc = 0.0; var eqAtkCrit = 0.0; var eqAtkSpd = 0.0
        var eqMagDmg = 0.0; var eqMagAcc = 0.0; var eqMagCrit = 0.0; var eqCastSpd = 0.0; var eqManaCon = 0.0; var eqCr = 0.0
        var eqEvade = 0.0; var eqBlock = 0.0; var eqParry = 0.0; var eqResist = 0.0
        var eqElemProf = 0.0; var eqDivProf = 0.0; var eqForbProf = 0.0
        var eq1h = 0.0; var eq2h = 0.0; var eqDw = 0.0; var eqStaff = 0.0
        val eqEdb = linkedMapOf<MageElement, Double>()

        equippedMap.values.filterNotNull().forEach { cand ->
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
            baseMagicCritMult = (snap.magicCritDamageMult - eqMagCrit / 100.0).coerceAtLeast(1.25),
            baseCastSpeedPct = (snap.castingSpeedPct - eqCastSpd).coerceAtLeast(0.0),
            baseManaConservationPct = (liveManaCon - eqManaCon).coerceAtLeast(0.0),
            baseCounterResistPct = (liveCounterRes - eqCr).coerceAtLeast(0.0),
            baseElemBonusPct = nakedEdb,
            baseHp = ((flatLookup("base health", "health") ?: 6000.0) - eqEnd * 6.0).coerceAtLeast(500.0),
            baseMp = ((flatLookup("base mana", "mana") ?: 1200.0) - eqWis).coerceAtLeast(200.0),
            baseSp = (flatLookup("base spirit", "spirit") ?: 600.0).coerceAtLeast(200.0),
            baseEvade = ((flatLookup("evade") ?: 150.0) - eqEvade).coerceAtLeast(20.0),
            baseBlock = ((flatLookup("block") ?: 0.0) - eqBlock).coerceAtLeast(0.0),
            baseParry = ((flatLookup("parry") ?: 60.0) - eqParry).coerceAtLeast(10.0),
            baseResist = ((flatLookup("resist") ?: 150.0) - eqResist).coerceAtLeast(20.0),
            basePhysMitPct = (secLookup("damage mitigation", "physical") ?: 20.0).coerceIn(0.0, 80.0),
            baseMagMitPct = (secLookup("damage mitigation", "magical") ?: 20.0).coerceIn(0.0, 80.0),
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

    private fun toLogicalSlot(hvSlotId: Int, slotName: String, idx: Int): Int = when (hvSlotId) {
        1 -> 1
        2 -> 2
        13 -> 3
        11 -> 4
        14 -> 5
        12 -> 6
        15 -> 7
        else -> {
            val low = slotName.lowercase(Locale.US)
            when {
                low.contains("main") -> 1
                low.contains("off") -> 2
                low.contains("helm") || low.contains("head") -> 3
                low.contains("body") || low.contains("chest") -> 4
                low.contains("hand") -> 5
                low.contains("leg") -> 6
                low.contains("feet") || low.contains("foot") -> 7
                else -> (idx + 1).coerceIn(1, 7)
            }
        }
    }

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
}

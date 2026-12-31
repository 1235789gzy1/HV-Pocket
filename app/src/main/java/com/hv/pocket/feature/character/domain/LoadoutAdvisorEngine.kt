package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.ArmorMaterial
import com.hv.pocket.feature.character.data.EquipCategoryType
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MonsterClass
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * HV Pocket 换装助手引擎（v4 · HV 0.91 全维度校准推演引擎）。
 *
 * 完整纳入八大核心因子，并严格避免词缀与数值重复计分：
 * 1. 流派（13 大流派：开荒 / 1H盾 / 2H / 双持 / 二天 / 火冰雷风圣暗法 / 1H法 / 双持法）
 * 2. 装备属性（底材、材质 3 件套、武器特效 Proc、虚空无视物抗、秘法/战法师、熟练度部件）
 * 3. 装备数值（25+ 项真实面板属性：攻/魔伤、匹配 EDB 双乘区、攻/魔命中、暴伤、攻/施速、招架/格挡/回避/减伤/抵抗、主属性 PAB、负重/干涉/省蓝）
 * 4. 玩家等级（魂绑随级缩放 / 未定级按当前等级缩放 / 低等级固定定级装在现穿模式下不缩放）
 * 5. 玩家数值（从装备页实时面板反推脱装裸基线，按当前真实面板算边际收益，天然规避 Wiki 系数偏差）
 * 6. 装备部位（头/身/手/腿/脚 0.91 负重与干涉系数 + 熟练度槽位机会成本）
 * 7. 装备升级强化（Upgrade/IW 每级 +1% 基础 / +2% 伤害 / +1 护符点；现穿实战 vs 满强 Lv.500 胚子潜力双轴分离）
 * 8. 关卡来源（日常竞技场 / 压榨界 / 塔楼高难 IW / 浴血擂台 / 异世界赛季：不同怪等/抗性/回避与 输出·生存·循环 三维权重）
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
        MAGE_DUAL_WIELD("双持法师 (DW Mage)", "DW Mage", true, null, EquipCategoryType.CLOTH, 0.79),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    /** 关卡来源：定义目标怪等倍率、怪抗/回避难度与「输出 / 生存 / 循环」三维度权重。 */
    enum class ContentScenario(
        val zhLabel: String,
        val enLabel: String,
        val monsterLevelMult: Double,
        val resistMult: Double,
        val evadeMult: Double,
        val dpsWeight: Double,
        val survivalWeight: Double,
        val cycleWeight: Double,
    ) {
        ARENA_DAILY("日常 / 竞技场", "Arena / Daily", 1.00, 1.00, 1.00, 0.55, 0.25, 0.20),
        GRINDFEST("压榨界 (GF)", "Grindfest", 1.04, 1.00, 1.00, 0.60, 0.20, 0.20),
        TOWER_IW("塔楼 / 高难 IW", "Tower / High IW", 1.15, 1.25, 1.22, 0.40, 0.35, 0.25),
        RING_OF_BLOOD("浴血擂台 (RoB)", "Ring of Blood", 1.12, 1.20, 1.18, 0.42, 0.38, 0.20),
        ISEKAI("异世界赛季", "Isekai Season", 1.00, 1.05, 1.05, 0.45, 0.30, 0.25),
        ;

        fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
    }

    enum class EvaluationMode(val zhLabel: String, val enLabel: String) {
        CURRENT("现穿实战", "Current Practical"),
        ENDGAME_BASE("满强胚子 (Lv.500)", "Endgame Base (Lv.500)"),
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

    /** 角色脱装后的完整 0.91 真实裸基线（由实时装备页 #stats_scrollable 反推校准）。 */
    data class CharacterBaseline(
        val playerLevel: Int = 450,
        val isIsekai: Boolean = false,
        // 裸主属性（含加点/训练/称号，不含当前 7 件装备）
        val baseStr: Double = 200.0,
        val baseDex: Double = 200.0,
        val baseAgi: Double = 200.0,
        val baseEnd: Double = 200.0,
        val baseInt: Double = 200.0,
        val baseWis: Double = 200.0,
        // 裸物理/魔法面板基线
        val baseAttackDamage: Double = 800.0,
        val baseAttackAccuracy: Double = 200.0,
        val baseAttackCritMult: Double = 1.5,
        val baseAttackSpeedPct: Double = 0.0,
        val baseMagicDamage: Double = 800.0,
        val baseMagicAccuracy: Double = 200.0,
        val baseMagicCritMult: Double = 1.5,
        val baseCastSpeedPct: Double = 0.0,
        val baseManaConservationPct: Double = 0.0,
        val baseCounterResistPct: Double = 0.0,
        val baseElemBonusPct: Map<MageElement, Double> = emptyMap(),
        // 裸防御与资源
        val baseHp: Double = 6000.0,
        val baseMp: Double = 1200.0,
        val baseSp: Double = 600.0,
        val baseEvade: Double = 150.0,
        val baseBlock: Double = 0.0,
        val baseParry: Double = 60.0,
        val baseResist: Double = 150.0,
        val basePhysMitPct: Double = 20.0,
        val baseMagMitPct: Double = 20.0,
        // 裸熟练度
        val base1hProf: Double = 0.0,
        val base2hProf: Double = 0.0,
        val baseDwProf: Double = 0.0,
        val baseStaffProf: Double = 0.0,
        val baseElementalProf: Double = 0.0,
        val baseDivineProf: Double = 0.0,
        val baseForbiddenProf: Double = 0.0,
        val baseDeprecatingProf: Double = 0.0,
        val baseSupportiveProf: Double = 0.0,
    )

    /** 单件装备提取出的完整 0.91 有效属性向量（可用于构建裸基线与候选集累加）。 */
    data class EquipStatVector(
        val str: Double = 0.0,
        val dex: Double = 0.0,
        val agi: Double = 0.0,
        val end: Double = 0.0,
        val intel: Double = 0.0,
        val wis: Double = 0.0,
        val attackDamage: Double = 0.0,
        val attackAccuracy: Double = 0.0,
        val attackCritDmgPct: Double = 0.0,
        val attackSpeedPct: Double = 0.0,
        val magicDamage: Double = 0.0,
        val magicAccuracy: Double = 0.0,
        val magicCritDmgPct: Double = 0.0,
        val castSpeedPct: Double = 0.0,
        val manaConservationPct: Double = 0.0,
        val counterResistPct: Double = 0.0,
        val edbByElement: Map<MageElement, Double> = emptyMap(),
        val evade: Double = 0.0,
        val block: Double = 0.0,
        val parry: Double = 0.0,
        val resist: Double = 0.0,
        val physMitPct: Double = 0.0,
        val magMitPct: Double = 0.0,
        val burden: Double = 0.0,
        val interference: Double = 0.0,
        val elementalProf: Double = 0.0,
        val divineProf: Double = 0.0,
        val forbiddenProf: Double = 0.0,
        val deprecatingProf: Double = 0.0,
        val supportiveProf: Double = 0.0,
        val oneHandProf: Double = 0.0,
        val twoHandProf: Double = 0.0,
        val dualWieldProf: Double = 0.0,
        val staffProf: Double = 0.0,
        val hasBleedProc: Boolean = false,
        val hasStunProc: Boolean = false,
        val hasPenetrateProc: Boolean = false,
        val hasEtherTapProc: Boolean = false,
        val charmPoints: Int = 0,
        val forgeTotal: Int = 0,
        val isFixedLowLevel: Boolean = false,
        val fixedLevel: Int? = null,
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
        // 三维度量化分（以当前穿戴为基准对比，0..100+）
        val dpsIndex: Double = 0.0,
        val survivalIndex: Double = 0.0,
        val cycleIndex: Double = 0.0,
        val dpsDeltaPct: Double = 0.0,
        val survivalDeltaPct: Double = 0.0,
        val cycleDeltaPct: Double = 0.0,
        // 关键 0.91 推演指标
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
        val estimatedHitRatePct: Double? = null,
        val estimatedCritMult: Double? = null,
        val effectiveManaMult: Double? = null,
        val totalBurden: Double = 0.0,
        val totalInterference: Double = 0.0,
        val totalCharmPoints: Int = 0,
        val fixedLowLevelCount: Int = 0,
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
        val raterScore100: Double,
        val raterGrade: String,
        val weightedRollPct: Double,
        val isLegacy: Boolean,
        val stats: EquipStatVector,
        val slotFitScore: Double,
        val hardRejected: Boolean,
        val isProficiencyPiece: Boolean,
        val schoolProfValue: Double,
        val isBalanceSuffix: Boolean,
        val reasonZh: String,
        val reasonEn: String,
    )

    private data class RawEvalMetrics(
        val dpsRaw: Double,
        val survivalRaw: Double,
        val cycleRaw: Double,
        val avgRaterScore100: Double,
        val constraintDelta: Double,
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
        val estimatedHitRatePct: Double?,
        val estimatedCritMult: Double?,
        val effectiveManaMult: Double?,
        val totalBurden: Double,
        val totalInterference: Double,
        val totalCharmPoints: Int,
        val fixedLowLevelCount: Int,
        val changedSlotCount: Int,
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
     * 从 [EquipmentDetail] 解析完整的 25+ 项属性向量。
     * - [projectEndgame] = false（现穿实战）：魂绑用实值，未定级按 [playerLevel] 缩放，低级固定定级装不缩放。
     * - [projectEndgame] = true（满强胚子）：统一投影到 Lv.500 + 品质满强化，公平比较终局潜力。
     */
    fun extractEquipVector(
        det: EquipmentDetail?,
        quality: EquipmentQuality,
        playerLevel: Int,
        projectEndgame: Boolean,
    ): EquipStatVector {
        if (det == null) return EquipStatVector()
        val tier = EquipmentStatScaler.parseTierInfo(det)
        val isUnassigned = EquipmentStatScaler.isUnassignedLevel(det)
        val lv = playerLevel.coerceIn(1, 500)
        val qCfg = EquipmentStatScaler.qualityConfig(det)
        val maxForge = qCfg?.maxForgeCap ?: (tier.tierMax * 2)
        val curForge = if (tier.isSoulbound) (tier.tierUp + tier.tierIw).coerceAtLeast(0) else 0
        val effectiveForge = if (projectEndgame) maxForge else curForge

        // 0.91 护符点数：品质基础点数 + 升级/道具界每级 +1 护符点
        val qualityBaseCharms = when (quality) {
            EquipmentQuality.PEERLESS -> 30
            EquipmentQuality.LEGENDARY -> 25
            EquipmentQuality.MAGNIFICENT -> 20
            EquipmentQuality.EXQUISITE -> 15
            EquipmentQuality.SUPERIOR, EquipmentQuality.FINE -> 10
            else -> 5
        }
        val charmPoints = qualityBaseCharms + effectiveForge

        val isFixedLow = !projectEndgame && !tier.isSoulbound && !isUnassigned && tier.level != null && tier.level < lv - 10

        fun scaledVal(rawVal: Double, label: String, groupTitle: String?): Double {
            if (rawVal == 0.0) return 0.0
            val isDmg = EquipmentStatScaler.isDamageStat(label)
            val scalable = EquipmentStatScaler.isLevelScalable(label, groupTitle)
            var v = rawVal
            if (projectEndgame) {
                if (scalable) {
                    val srcLv = when {
                        isUnassigned -> 0
                        tier.isSoulbound -> lv
                        tier.level != null -> tier.level
                        else -> lv
                    }
                    if (srcLv < 500) {
                        v *= EquipmentStatScaler.scaleFactorForLevel(srcLv, 500, isDmg)
                    }
                }
                val extraForge = (maxForge - curForge).coerceAtLeast(0)
                if (extraForge > 0 && scalable) {
                    val perStep = if (isDmg) 0.02 else 0.01
                    val curMult = 1.0 + curForge * perStep
                    val targetMult = 1.0 + maxForge * perStep
                    v *= (targetMult / curMult)
                }
            } else if (isUnassigned && scalable) {
                v *= EquipmentStatScaler.scaleFactorForLevel(0, lv, isDmg)
            }
            return v
        }

        var str = 0.0; var dex = 0.0; var agi = 0.0; var end = 0.0; var intel = 0.0; var wis = 0.0
        var atkDmg = 0.0; var atkAcc = 0.0; var atkCrit = 0.0; var atkSpd = 0.0
        var magDmg = 0.0; var magAcc = 0.0; var magCrit = 0.0; var castSpd = 0.0
        var manaCon = 0.0; var counterRes = 0.0
        var evade = 0.0; var block = 0.0; var parry = 0.0; var resist = 0.0
        var physMit = 0.0; var magMit = 0.0
        var elemProf = 0.0; var divProf = 0.0; var forbProf = 0.0; var depProf = 0.0; var supProf = 0.0
        var prof1h = 0.0; var prof2h = 0.0; var profDw = 0.0; var profStaff = 0.0
        var hasBleed = false; var hasStun = false; var hasPen = false; var hasEther = false
        val edb = linkedMapOf<MageElement, Double>()

        fun addEdb(el: MageElement, v: Double) {
            edb[el] = (edb[el] ?: 0.0) + v
        }

        det.highlights.forEach { line ->
            val low = line.lowercase(Locale.US)
            val v = parseNum(line)
            when {
                low.contains("magic damage") -> magDmg += scaledVal(v, "Magic Damage", null)
                low.contains("attack damage") || (low.contains("damage") && !low.contains("spell") && !low.contains("crit") && !low.contains("mitigation")) ->
                    atkDmg += scaledVal(v, "Attack Damage", null)
                low.contains("bleed") -> hasBleed = true
                low.contains("stun") -> hasStun = true
                low.contains("penetrat") -> hasPen = true
                low.contains("ether tap") -> hasEther = true
            }
        }

        det.combatStats.forEach { st ->
            val k = st.label.trim().lowercase(Locale.US)
            val v = scaledVal(parseNum(st.value), st.label, null)
            when {
                k.contains("attack damage") || k == "crushing damage" || k == "slashing damage" ||
                    k == "piercing damage" || k == "void damage" -> atkDmg += v
                k.contains("magic damage") && !k.contains("crit") -> magDmg += v
                k.contains("attack accuracy") -> atkAcc += v
                k.contains("magic accuracy") || k == "macc" -> magAcc += v
                k.contains("attack crit damage") || k.contains("attack critical damage") -> atkCrit += v
                k.contains("magic crit damage") || k.contains("magic critical damage") -> magCrit += v
                k.contains("attack speed") -> atkSpd += v
                k.contains("cast") && k.contains("speed") -> castSpd += v
                k.contains("mana conservation") -> manaCon += v
                k.contains("counter-resist") -> counterRes += v
                k == "evade" || k.contains("evade") -> evade += v
                k == "block" || k.contains("block") -> block += v
                k == "parry" || k.contains("parry") -> parry += v
                k == "resist" -> resist += v
                k.contains("physical mitigation") -> physMit += v
                k.contains("magical mitigation") -> magMit += v
            }
        }

        det.statGroups.forEach { grp ->
            val gt = grp.title.trim().lowercase(Locale.US)
            when {
                gt.contains("primary") || gt.contains("attribute") -> grp.entries.forEach { st ->
                    val k = st.label.trim().lowercase(Locale.US)
                    val v = scaledVal(parseNum(st.value), st.label, grp.title)
                    when {
                        k.startsWith("str") -> str += v
                        k.startsWith("dex") -> dex += v
                        k.startsWith("agi") -> agi += v
                        k.startsWith("end") -> end += v
                        k.startsWith("int") -> intel += v
                        k.startsWith("wis") -> wis += v
                    }
                }
                gt.contains("spell damage") -> grp.entries.forEach { st ->
                    val k = st.label.trim().lowercase(Locale.US)
                    val v = scaledVal(parseNum(st.value), st.label, grp.title)
                    when {
                        k.contains("fire") -> addEdb(MageElement.FIRE, v)
                        k.contains("cold") -> addEdb(MageElement.COLD, v)
                        k.contains("elec") -> addEdb(MageElement.ELEC, v)
                        k.contains("wind") -> addEdb(MageElement.WIND, v)
                        k.contains("holy") -> addEdb(MageElement.HOLY, v)
                        k.contains("dark") -> addEdb(MageElement.DARK, v)
                    }
                }
                gt.contains("proficiency") -> grp.entries.forEach { st ->
                    val k = st.label.trim().lowercase(Locale.US)
                    val v = scaledVal(parseNum(st.value), st.label, grp.title)
                    when {
                        k.contains("elemental") -> elemProf += v
                        k.contains("divine") -> divProf += v
                        k.contains("forbidden") -> forbProf += v
                        k.contains("deprecat") -> depProf += v
                        k.contains("support") -> supProf += v
                        k.contains("one-hand") || k == "1h" -> prof1h += v
                        k.contains("two-hand") || k == "2h" -> prof2h += v
                        k.contains("dual") -> profDw += v
                        k.contains("staff") -> profStaff += v
                    }
                }
                gt.contains("proc") || gt.contains("effect") || gt.contains("status") -> grp.entries.forEach { st ->
                    val k = st.label.trim().lowercase(Locale.US)
                    if (k.contains("bleed")) hasBleed = true
                    if (k.contains("stun")) hasStun = true
                    if (k.contains("penetrat")) hasPen = true
                    if (k.contains("ether tap")) hasEther = true
                }
            }
        }

        // 兜底：部分武器底材天然自带特效（如大锤眩晕、太刀/斧流血、刺剑/西洋剑穿甲）
        val nameLow = det.name.lowercase(Locale.US)
        if (nameLow.contains("mace") || nameLow.contains("club")) hasStun = true
        if (nameLow.contains("katana") || nameLow.contains("wakizashi") || nameLow.contains("axe") || nameLow.contains("shortsword") || nameLow.contains("scythe")) hasBleed = true
        if (nameLow.contains("rapier") || nameLow.contains("estoc") || nameLow.contains("dagger")) hasPen = true

        return EquipStatVector(
            str = str, dex = dex, agi = agi, end = end, intel = intel, wis = wis,
            attackDamage = atkDmg, attackAccuracy = atkAcc, attackCritDmgPct = atkCrit, attackSpeedPct = atkSpd,
            magicDamage = magDmg, magicAccuracy = magAcc, magicCritDmgPct = magCrit, castSpeedPct = castSpd,
            manaConservationPct = manaCon, counterResistPct = counterRes, edbByElement = edb,
            evade = evade, block = block, parry = parry, resist = resist,
            physMitPct = physMit, magMitPct = magMit,
            burden = parseNum(det.burden), interference = parseNum(det.interference),
            elementalProf = elemProf, divineProf = divProf, forbiddenProf = forbProf,
            deprecatingProf = depProf, supportiveProf = supProf,
            oneHandProf = prof1h, twoHandProf = prof2h, dualWieldProf = profDw, staffProf = profStaff,
            hasBleedProc = hasBleed, hasStunProc = hasStun, hasPenetrateProc = hasPen, hasEtherTapProc = hasEther,
            charmPoints = charmPoints, forgeTotal = effectiveForge,
            isFixedLowLevel = isFixedLow, fixedLevel = tier.level,
        )
    }

    /**
     * 扫描当前主副手与仓库全部武器候选，自动判断并排序最适合用户的流派。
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

            val currentMatches = when (profile) {
                BuildProfile.MELEE_NITEN -> curMainA != null && curMainA.baseLow.contains("katana") &&
                    (curOffA == null || curOffA.baseLow.contains("wakizashi"))
                BuildProfile.MELEE_1H_SHIELD -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    (curOffA == null || curOffA.category == EquipCategoryType.SHIELD) &&
                    curMainA.suffix != "Battlecaster" && curMainA.suffix != "Focus"
                BuildProfile.MELEE_DUAL_WIELD -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    curOffA != null && curOffA.category == EquipCategoryType.ONE_HANDED &&
                    !curMainA.baseLow.contains("katana") &&
                    curMainA.suffix != "Battlecaster" && curMainA.suffix != "Focus"
                BuildProfile.MELEE_2H -> curMainA != null && curMainA.category == EquipCategoryType.TWO_HANDED &&
                    !curMainA.baseLow.contains("katana")
                BuildProfile.LEVELING_1_310 -> playerLevel <= 320 && curMainA != null &&
                    (curMainA.baseLow.contains("mace") || curMainA.category == EquipCategoryType.ONE_HANDED || curMainA.category == EquipCategoryType.TWO_HANDED)
                BuildProfile.MAGE_1H -> curMainA != null && curMainA.category == EquipCategoryType.ONE_HANDED &&
                    (curMainA.suffix == "Battlecaster" || curMainA.suffix == "Focus" || curMainA.suffix == "Nimble") &&
                    (curOffA == null || curOffA.category == EquipCategoryType.SHIELD)
                BuildProfile.MAGE_DUAL_WIELD -> curMainA != null && curOffA != null &&
                    curMainA.category == EquipCategoryType.ONE_HANDED && curOffA.category == EquipCategoryType.ONE_HANDED &&
                    (curMainA.suffix == "Battlecaster" || curMainA.suffix == "Focus")
                else -> curMainA != null && curMainA.category == EquipCategoryType.STAFF
            }

            val bestMain = analyzedMain.maxByOrNull { it.slotFitScore }
            val hasRequiredPair = when (profile) {
                BuildProfile.MELEE_NITEN -> analyzedMain.any { it.baseLow.contains("katana") } &&
                    analyzedOff.any { it.baseLow.contains("wakizashi") }
                BuildProfile.MELEE_DUAL_WIELD -> analyzedMain.size >= 2 || (analyzedMain.isNotEmpty() && analyzedOff.isNotEmpty())
                BuildProfile.MELEE_1H_SHIELD -> analyzedMain.isNotEmpty() && analyzedOff.any { it.category == EquipCategoryType.SHIELD }
                BuildProfile.MAGE_1H -> analyzedMain.isNotEmpty() && analyzedOff.any { it.category == EquipCategoryType.SHIELD }
                BuildProfile.MAGE_DUAL_WIELD -> analyzedMain.count { it.suffix == "Battlecaster" || it.suffix == "Focus" } >= 2 ||
                    (analyzedMain.any { it.suffix == "Battlecaster" || it.suffix == "Focus" } &&
                        analyzedOff.any { it.suffix == "Battlecaster" || it.suffix == "Focus" })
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

    /** 核心推荐入口：执行 0.91 全维度校准推演 + 防贪心组合搜索，返回 Top-K 套方案。 */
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

        // 先评估当前穿戴（用于展示相对当前穿戴的 输出/生存/循环 增减百分比）
        val currentRaw = evaluateRawMetrics(currentArr, config, currentIds)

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

        // 2. 构造 5 个防具多样性候选池（保留当前件 + 高输出 + 高生存 + 低负重/干涉 + 熟练度 + 平衡 + 套装材质专家）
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

        // 用候选池自身的首选组合作为「跨套装一致的归一化锚点」：
        // 避免在空白 SET 2（裸体基线 0 分）下所有方案的输出/生存全触及 100 分天花板而退化为只比负重/循环，
        // 从而确保在 SET 1 与空白 SET 2 上给出完全一致的推荐配装与排序！
        val poolAnchorArr = arrayOfNulls<AnalyzedCandidate>(8).apply {
            val firstPair = weaponPairs.firstOrNull()
            this[1] = firstPair?.first
            this[2] = firstPair?.second
            for (slot in 3..7) {
                this[slot] = armorPools[slot].firstOrNull()
            }
        }
        val poolAnchorHasGear = (1..7).any { poolAnchorArr[it] != null }
        val scoreRef = if (poolAnchorHasGear) evaluateRawMetrics(poolAnchorArr, config, currentIds) else currentRaw
        val currentSummary = buildSetSummary(currentRaw, scoreRef, currentRaw, config)

        // 3. 穷举或宽束全局搜索（避免贪心局部最优导致断 3 件套或跌破 PF/命中线）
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
                                    val sum = buildSetSummary(evaluateRawMetrics(work, config, currentIds), scoreRef, currentRaw, config)
                                    evaluated++
                                    if (topBuffer.size < 16 || sum.totalScore > topBuffer.last().second.totalScore) {
                                        topBuffer += work.copyOf() to sum
                                        topBuffer.sortByDescending { it.second.totalScore }
                                        if (topBuffer.size > 16) topBuffer.removeAt(topBuffer.lastIndex)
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
                        val sc = buildSetSummary(evaluateRawMetrics(arr, config, currentIds), scoreRef, currentRaw, config).totalScore
                        evaluated++
                        next += arr to sc
                    }
                }
                beam = next.sortedByDescending { it.second }
                    .distinctBy { loadoutKey(it.first) }
                    .take(BEAM_WIDTH)
                    .map { it.first }
            }
            beam.take(16).forEach { arr ->
                topBuffer += arr to buildSetSummary(evaluateRawMetrics(arr, config, currentIds), scoreRef, currentRaw, config)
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

    /**
     * 评估指定 7 槽位套装相对于参考套装的 0.91 三维度表现（供商店单件替换提升估算直接复用同一套公式）。
     */
    fun evaluateSingleSwap(
        referenceSlots: Map<Int, SlotCandidate?>,
        candidateSlots: Map<Int, SlotCandidate?>,
        config: AdvisorConfig,
    ): Pair<SetSummary, SetSummary> {
        val refArr = arrayOfNulls<AnalyzedCandidate>(8)
        val candArr = arrayOfNulls<AnalyzedCandidate>(8)
        val refIds = LongArray(8) { -1L }
        for (slot in 1..7) {
            val r = referenceSlots[slot]
            val c = candidateSlots[slot]
            refIds[slot] = r?.equipId ?: -1L
            refArr[slot] = r?.let { analyzeCandidate(it, slot, config) }
            candArr[slot] = c?.let { analyzeCandidate(it, slot, config) }
        }
        val refRaw = evaluateRawMetrics(refArr, config, refIds)
        val candRaw = evaluateRawMetrics(candArr, config, refIds)
        return buildSetSummary(refRaw, refRaw, refRaw, config) to buildSetSummary(candRaw, refRaw, refRaw, config)
    }

    // ─── Layer 1：单件解析、硬约束过滤与候选池初筛分 ─────────────────────────────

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
        val weightedRoll = rating?.weightedRollPercent ?: rating?.avgRollPercent ?: (c.quality.grade * 10.0)
        val raterScore100 = rating?.scorePercent?.div(10.0) ?: (c.quality.grade * 10.0)
        val raterGrade = rating?.grade ?: "-"
        val stats = extractEquipVector(
            det = det,
            quality = c.quality,
            playerLevel = config.baseline.playerLevel,
            projectEndgame = config.evalMode == EvaluationMode.ENDGAME_BASE,
        )

        val schoolProf = when (config.profile.element) {
            MageElement.HOLY -> stats.divineProf
            MageElement.DARK -> stats.forbiddenProf
            else -> stats.elementalProf
        }

        // 硬约束过滤（一票否决）
        var hardRejected = false
        val profile = config.profile
        val targetElem = profile.element
        if (profile.isMage) {
            if (slot in 3..7) {
                if (cat == EquipCategoryType.HEAVY) hardRejected = true
                val allowArcanistLight = (profile == BuildProfile.MAGE_1H || profile == BuildProfile.MAGE_DUAL_WIELD) &&
                    (suffix == "Arcanist" || suffix == "Battlecaster")
                if (cat == EquipCategoryType.LIGHT && !allowArcanistLight) {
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

        // 初筛分（仅用于候选池截断与可读理由，真正排序由 Layer 2 全套 0.91 三维推解决定）
        var preScore = raterScore100
        var reasonZh = "$raterGrade (${(raterScore100 * 10).toInt()}分)"
        var reasonEn = "$raterGrade (${(raterScore100 * 10).toInt()})"

        if (config.evalMode == EvaluationMode.CURRENT) {
            if (stats.isFixedLowLevel && stats.fixedLevel != null) {
                val ratio = (stats.fixedLevel.toDouble() / max(1, config.baseline.playerLevel)).coerceIn(0.35, 1.0)
                preScore *= (0.62 + 0.38 * ratio)
                reasonZh = "定级 Lv.${stats.fixedLevel} 未缩放 · $raterGrade"
                reasonEn = "Fixed Lv.${stats.fixedLevel} · $raterGrade"
            } else if (stats.forgeTotal > 0) {
                preScore += min(14.0, stats.forgeTotal * 0.45)
                reasonZh = "$raterGrade · 强化+${stats.forgeTotal} (${stats.charmPoints}CP)"
                reasonEn = "$raterGrade · Forged +${stats.forgeTotal} (${stats.charmPoints}CP)"
            }
        }

        val isProfPiece = when (targetElem) {
            MageElement.HOLY -> suffix == "Heaven-sent"
            MageElement.DARK -> suffix == "Demon-fiend"
            else -> suffix == "Elementalist"
        } || schoolProf > 0.0

        when (profile) {
            BuildProfile.LEVELING_1_310 -> {
                if (slot == 1 && baseLow.contains("mace")) {
                    preScore += 20.0; reasonZh = "开荒大锤 (顺劈+眩晕)"; reasonEn = "Great Mace (Domino+Stun)"
                } else if (slot in listOf(4, 6, 7) && mat == ArmorMaterial.POWER) {
                    preScore += 15.0; reasonZh = "3动力核心减伤位"; reasonEn = "3-Power core mit slot"
                } else if (slot in listOf(3, 5) && mat == ArmorMaterial.SHADE) {
                    preScore += 15.0; reasonZh = "2影甲控负重补闪避"; reasonEn = "2-Shade low-burden slot"
                }
            }
            BuildProfile.MELEE_NITEN -> {
                if (slot == 1 && baseLow.contains("katana")) {
                    preScore += 16.0
                    if (config.nitenSlowSpeedMode && prefix in ELEM_PREFIX_TO_ELEMENT.keys) {
                        preScore += 10.0; reasonZh = "元素太刀 (压攻速流血)"; reasonEn = "Elem Katana (Slow Bleed)"
                    } else if (suffix == "Slaughter") {
                        reasonZh = "二天太刀·杀戮"; reasonEn = "Niten Katana of Slaughter"
                    }
                } else if (slot == 2 && baseLow.contains("wakizashi")) {
                    preScore += 16.0
                    when (suffix) {
                        "Battlecaster" -> { preScore += 8.0; reasonZh = "战法胁差 (省蓝+虚弱)"; reasonEn = "Battlecaster Wakizashi" }
                        "Slaughter" -> { preScore += 7.0; reasonZh = "杀戮胁差 (副手补伤)"; reasonEn = "Slaughter Wakizashi" }
                        "Nimble" -> { preScore += 7.0; reasonZh = "灵活胁差 (1.5×招架)"; reasonEn = "Nimble Wakizashi (1.5× Parry)" }
                    }
                }
            }
            BuildProfile.MAGE_1H, BuildProfile.MAGE_DUAL_WIELD -> {
                if (slot in 1..2 && (suffix == "Battlecaster" || suffix == "Focus")) {
                    preScore += 18.0; reasonZh = "低干涉/魔命核心武器"; reasonEn = "Low-Interf/MACC Core"
                } else if (slot in 3..7 && suffix == "Arcanist") {
                    preScore += if (slot == 7 || slot == 6) 12.0 else 7.0
                    reasonZh = "秘法 (-75%干涉/魔命+)"; reasonEn = "Arcanist (-75% Interf)"
                }
            }
            else -> {
                if (profile.isMage && slot in 3..7 && isProfPiece) {
                    reasonZh = if (slot == 4 || slot == 6) "熟练度位 (身/腿机会成本偏高)" else "推荐熟练度位 (头/手/鞋)"
                    reasonEn = if (slot == 4 || slot == 6) "Prof Slot (High Body/Legs cost)" else "Ideal Prof Slot"
                }
            }
        }

        return AnalyzedCandidate(
            candidate = c,
            category = cat,
            material = mat,
            baseLow = baseLow,
            prefix = prefix,
            suffix = suffix,
            raterScore100 = raterScore100,
            raterGrade = raterGrade,
            weightedRollPct = weightedRoll,
            isLegacy = isLegacy,
            stats = stats,
            slotFitScore = round1(preScore.coerceIn(0.0, 140.0)),
            hardRejected = hardRejected,
            isProficiencyPiece = isProfPiece,
            schoolProfValue = schoolProf,
            isBalanceSuffix = suffix == "Balance",
            reasonZh = reasonZh,
            reasonEn = reasonEn,
        )
    }

    // ─── Layer 2：0.91 全套三维度校准推演（DPS / 生存 / 循环） ──────────────────

    /** 0.91 命中/回避线性对抗（相等 80%，≥3× 封顶 99%，≤1/3 最低 20%）。 */
    private fun hv091HitProb(acc: Double, evade: Double): Double {
        val a = max(1.0, acc)
        val e = max(1.0, evade)
        val ratio = a / e
        return when {
            ratio >= 3.0 -> 0.99
            ratio >= 1.0 -> 0.80 + (ratio - 1.0) / 2.0 * 0.19
            ratio <= (1.0 / 3.0) -> 0.20
            else -> 0.20 + (ratio - (1.0 / 3.0)) / (2.0 / 3.0) * 0.60
        }
    }

    /** 0.91 格挡/招架对抗命中（相等 25%，≥3× 封顶 75%，≤1/3 最低 1%）。 */
    private fun hv091DeflectProb(defStat: Double, enemyAcc: Double): Double {
        if (defStat <= 0.5) return 0.0
        val ratio = defStat / max(1.0, enemyAcc)
        return when {
            ratio >= 3.0 -> 0.75
            ratio >= 1.0 -> 0.25 + (ratio - 1.0) / 2.0 * 0.50
            ratio <= (1.0 / 3.0) -> 0.01
            else -> 0.01 + (ratio - (1.0 / 3.0)) / (2.0 / 3.0) * 0.24
        }
    }

    /** 0.91 暴击期望倍率：初始暴击按半命中（封顶 50%），叠暴按四分之一命中（封顶 25%，最多 9 层）。 */
    private fun hv091ExpectedCritMultiplier(acc: Double, targetDef: Double, critMult: Double): Double {
        val critBonus = (critMult - 1.0).coerceAtLeast(0.25)
        val initialCritChance = min(0.50, hv091HitProb(acc * 0.5, targetDef))
        val stackCritChance = min(0.25, hv091HitProb(acc * 0.25, targetDef))
        // 几何级数展开最多 9 层：1 + p + p^2 + ... + p^8
        var expectedStacks = 0.0
        var powP = 1.0
        for (k in 0 until 9) {
            expectedStacks += powP
            powP *= stackCritChance
        }
        return 1.0 + initialCritChance * expectedStacks * critBonus
    }

    /** 0.91 主属性对数基础伤害曲线（见文档 1.5：log(3330 + 2×main + sub, 1.0003)）。 */
    private fun logBaseDamageDelta(mainStat: Double, subStat: Double, baseMain: Double, baseSub: Double): Double {
        val curTerm = ln(max(100.0, 3330.0 + mainStat * 2.0 + subStat)) / ln(1.0003)
        val baseTerm = ln(max(100.0, 3330.0 + baseMain * 2.0 + baseSub)) / ln(1.0003)
        return curTerm - baseTerm
    }

    private fun evaluateRawMetrics(
        arr: Array<AnalyzedCandidate?>,
        config: AdvisorConfig,
        currentIds: LongArray,
    ): RawEvalMetrics {
        val b = config.baseline
        val sc = config.scenario
        val profile = config.profile
        val effectivePlayerLv = if (config.evalMode == EvaluationMode.ENDGAME_BASE) 500 else b.playerLevel.coerceIn(1, 500)
        val monsterLv = ((config.targetMonsterLevel.coerceIn(1, 500) * sc.monsterLevelMult) +
            if (sc == ContentScenario.TOWER_IW) config.towerFloor.coerceIn(0, 200) * 0.8 else 0.0).coerceAtLeast(10.0)

        // 汇总 7 槽位属性（含主副手系数差异与部位统计）
        var sumStr = 0.0; var sumDex = 0.0; var sumAgi = 0.0; var sumEnd = 0.0; var sumInt = 0.0; var sumWis = 0.0
        var sumAtkDmg = 0.0; var sumAtkAcc = 0.0; var sumAtkCrit = 0.0; var sumAtkSpd = 0.0
        var sumMagDmg = 0.0; var sumMagAcc = 0.0; var sumMagCrit = 0.0; var sumCastSpd = 0.0
        var sumManaCon = 0.0; var sumCounterRes = 0.0
        var sumEvade = 0.0; var sumBlock = 0.0; var sumParry = 0.0; var sumResist = 0.0
        var equipPhysMitFactor = 1.0; var equipMagMitFactor = 1.0
        var sumBurden = 0.0; var sumInterference = 0.0
        var sumElemProf = 0.0; var sumDivProf = 0.0; var sumForbProf = 0.0
        var sum1hProf = 0.0; var sum2hProf = 0.0; var sumDwProf = 0.0; var sumStaffProf = 0.0
        var sumCharmPts = 0
        var fixedLowCnt = 0
        var hasVoidMain = false
        var hasBleed = false; var hasStun = false; var hasPen = false; var hasEther = false
        val sumEdb = linkedMapOf<MageElement, Double>()

        var clothCnt = 0; var lightCnt = 0; var heavyCnt = 0
        var powerCnt = 0; var shadeCnt = 0; var phaseCnt = 0; var cottonCnt = 0
        var arcanistLightCnt = 0
        var balanceCount = 0
        var filledSlots = 0
        var raterSum = 0.0; var raterW = 0.0
        var changedCount = 0

        val slotWeights = doubleArrayOf(0.0, 2.2, 1.2, 0.9, 1.35, 0.85, 1.15, 0.85)

        for (slot in 1..7) {
            val item = arr[slot]
            val cid = item?.candidate?.equipId ?: -1L
            if (cid != currentIds[slot]) changedCount++
            if (item == null) continue
            filledSlots++
            val st = item.stats
            raterSum += item.raterScore100 * slotWeights[slot]
            raterW += slotWeights[slot]

            sumStr += st.str; sumDex += st.dex; sumAgi += st.agi
            sumEnd += st.end; sumInt += st.intel; sumWis += st.wis

            // 主副手非对称机制（见文档 2.2：副手非匕首/胁差有伤害惩罚，匕首/胁差副手招架 1.5×）
            val isOffWeapon = slot == 2 && item.category == EquipCategoryType.ONE_HANDED
            val isLightOffhand = isOffWeapon && (item.baseLow.contains("dagger") || item.baseLow.contains("wakizashi"))
            val offDmgMult = when {
                !isOffWeapon -> 1.0
                isLightOffhand -> 0.55
                else -> 0.55 * (1.0 - 0.2 * ((600.0 - (b.baseDwProf + st.dualWieldProf)).coerceAtLeast(0.0) / 600.0))
            }
            val offParryMult = if (isLightOffhand) 1.5 else 1.0

            sumAtkDmg += st.attackDamage * offDmgMult
            sumAtkAcc += st.attackAccuracy * (if (isOffWeapon) 0.75 else 1.0)
            sumAtkCrit += st.attackCritDmgPct
            sumAtkSpd += st.attackSpeedPct
            sumMagDmg += st.magicDamage
            sumMagAcc += st.magicAccuracy
            sumMagCrit += st.magicCritDmgPct
            sumCastSpd += st.castSpeedPct
            sumManaCon += st.manaConservationPct
            sumCounterRes += st.counterResistPct
            st.edbByElement.forEach { (el, v) -> sumEdb[el] = (sumEdb[el] ?: 0.0) + v }

            sumEvade += st.evade
            sumBlock += st.block
            sumParry += st.parry * offParryMult
            sumResist += st.resist
            if (st.physMitPct > 0.0) equipPhysMitFactor *= (1.0 - (st.physMitPct / 100.0).coerceIn(0.0, 0.90))
            if (st.magMitPct > 0.0) equipMagMitFactor *= (1.0 - (st.magMitPct / 100.0).coerceIn(0.0, 0.90))
            sumBurden += st.burden
            sumInterference += st.interference

            sumElemProf += st.elementalProf; sumDivProf += st.divineProf; sumForbProf += st.forbiddenProf
            sum1hProf += st.oneHandProf; sum2hProf += st.twoHandProf; sumDwProf += st.dualWieldProf; sumStaffProf += st.staffProf
            sumCharmPts += st.charmPoints
            if (st.isFixedLowLevel) fixedLowCnt++

            if (slot == 1 && item.prefix == "Ethereal") hasVoidMain = true
            if (st.hasBleedProc) hasBleed = true
            if (st.hasStunProc) hasStun = true
            if (st.hasPenetrateProc) hasPen = true
            if (st.hasEtherTapProc) hasEther = true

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

        val totalStr = b.baseStr + sumStr
        val totalDex = b.baseDex + sumDex
        val totalAgi = b.baseAgi + sumAgi
        val totalEnd = b.baseEnd + sumEnd
        val totalInt = b.baseInt + sumInt
        val totalWis = b.baseWis + sumWis

        // ── 1. 生存分（EHP：0.91 主属性 80% 减伤封顶 × 装备减伤 + 负重回避 + 三倍上限格挡招架 + HP）──
        val primaryPhysMit = min(0.80, 1.0 - 900.0 / (900.0 + totalEnd + totalAgi * 0.5))
        val primaryMagMit = min(0.80, 1.0 - 900.0 / (900.0 + totalEnd + totalWis * 0.5))
        val totalPhysMit = (1.0 - (1.0 - primaryPhysMit) * equipPhysMitFactor).coerceIn(0.0, 0.96)
        val totalMagMit = (1.0 - (1.0 - primaryMagMit) * equipMagMitFactor).coerceIn(0.0, 0.96)

        // 0.91 负重对回避惩罚：0 负重全额，50 负重 -25%，100 负重 -100%
        val burdenEvadeFactor = when {
            sumBurden <= 0.0 -> 1.0
            sumBurden <= 50.0 -> 1.0 - (sumBurden / 50.0) * 0.25
            sumBurden < 100.0 -> 0.75 - ((sumBurden - 50.0) / 50.0) * 0.75
            else -> 0.0
        }
        val effectiveEvade = max(0.0, (b.baseEvade + sumEvade + sumAgi * 0.4) * burdenEvadeFactor)
        val effectiveParry = max(0.0, b.baseParry + sumParry + sumDex * 0.4)
        val effectiveBlock = max(0.0, b.baseBlock + sumBlock)
        val effectiveResist = max(0.0, b.baseResist + sumResist + sumWis * 0.4)
        val enemyAcc = monsterLv * 1.45 * sc.evadeMult
        val enemyMacc = monsterLv * 1.55 * sc.resistMult

        val evadeAvoid = (1.0 - hv091HitProb(enemyAcc, max(1.0, effectiveEvade))).coerceIn(0.0, 0.80)
        val blockReduce = hv091DeflectProb(effectiveBlock, enemyAcc) * 0.60
        val parryReduce = hv091DeflectProb(effectiveParry, enemyAcc) * 0.55
        val spellResistAvoid = (1.0 - hv091HitProb(enemyMacc, max(1.0, effectiveResist))).coerceIn(0.0, 0.75)

        val estHp = max(500.0, b.baseHp + sumEnd * 6.0)
        val physTakenFactor = max(0.04, (1.0 - totalPhysMit) * (1.0 - evadeAvoid) * (1.0 - blockReduce) * (1.0 - parryReduce))
        val magTakenFactor = max(0.05, (1.0 - totalMagMit) * (1.0 - spellResistAvoid * 0.55))
        val physWeight = if (sc == ContentScenario.RING_OF_BLOOD || sc == ContentScenario.TOWER_IW) 0.55 else 0.65
        val blendedTaken = physTakenFactor * physWeight + magTakenFactor * (1.0 - physWeight)
        val survivalRaw = estHp / blendedTaken * (1.0 + sumCharmPts * 0.0018)

        // ── 2. 输出分（DPS）与循环分（Cycle）──
        var pf: Double? = null
        var targetPf: Double? = null
        var pfPassed: Boolean? = null
        var totalMacc: Double? = null
        var reqMacc: Double? = null
        var maccPassed: Boolean? = null
        var estHitPct: Double? = null
        var estCritMult: Double? = null
        var effManaMultOut: Double? = null

        val dpsRaw: Double
        val cycleRaw: Double

        if (profile.isMage) {
            // 解析目标元素（1H/DW 法按主副手/装备中最高的 EDB 元素决定）
            val activeElem = profile.element ?: sumEdb.maxByOrNull { it.value }?.key ?: MageElement.FIRE
            val baseSchoolProf = when (activeElem) {
                MageElement.HOLY -> b.baseDivineProf
                MageElement.DARK -> b.baseForbiddenProf
                else -> b.baseElementalProf
            }
            val equipSchoolProf = when (activeElem) {
                MageElement.HOLY -> sumDivProf
                MageElement.DARK -> sumForbProf
                else -> sumElemProf
            }
            // 0.91 有效熟练度封顶 2 × 玩家等级
            val effectiveProf = min(effectivePlayerLv * 2.0, baseSchoolProf + equipSchoolProf)
            val rawPf = ((effectiveProf - monsterLv) / monsterLv).coerceIn(0.0, 1.0)
            val tgtPf = profile.targetPf
            pf = round2(rawPf)
            targetPf = tgtPf
            pfPassed = rawPf >= tgtPf - 0.01

            // 0.91 反抵抗与减抗
            val counterResistTotal = (rawPf * 50.0 + b.baseCounterResistPct + sumCounterRes).coerceIn(0.0, 95.0)
            val elemMitReduction = rawPf.pow(1.5) * 50.0

            val maccTotal = max(10.0, b.baseMagicAccuracy + sumMagAcc + sumWis * 0.25)
            val monsterResist = monsterLv * config.monsterClass.resistMult * sc.resistMult
            val req = monsterResist * (1.0319 + config.towerFloor.coerceIn(0, 200) * 0.0004)
            totalMacc = round1(maccTotal)
            reqMacc = round1(req)
            maccPassed = maccTotal >= req

            val spellHit = hv091HitProb(maccTotal, monsterResist)
            val resistLoss = ((1.0 - spellHit) * (1.0 - counterResistTotal / 100.0)).coerceIn(0.0, 0.70)
            val magicCritMult = max(1.2, b.baseMagicCritMult + sumMagCrit / 100.0)
            val expMagicCrit = hv091ExpectedCritMultiplier(maccTotal, monsterResist, magicCritMult)

            estHitPct = round1((1.0 - resistLoss) * 100.0)
            estCritMult = round2(expMagicCrit)

            // 0.91 法系双乘区：魔法基础伤害 × (1 + 匹配 EDB/100)
            val intWisDelta = logBaseDamageDelta(totalInt, totalWis, b.baseInt, b.baseWis)
            val totalMagicBase = max(150.0, b.baseMagicDamage + intWisDelta + sumStaffProf * 0.5 + sumMagDmg)
            val totalMatchingEdb = (b.baseElemBonusPct[activeElem] ?: 0.0) + (sumEdb[activeElem] ?: 0.0)
            val totalCastSpeed = (b.baseCastSpeedPct + sumCastSpd + rawPf * 12.0).coerceIn(0.0, 120.0)
            val castSpeedRate = 1.0 + totalCastSpeed / 100.0

            // 减抗增益（敌人默认 38% 魔抗基线）
            val mitPassThrough = (1.0 - ((config.monsterClass.baseMagicMit - elemMitReduction).coerceAtLeast(-25.0)) / 100.0).coerceIn(0.4, 1.35)

            dpsRaw = totalMagicBase *
                (1.0 + totalMatchingEdb / 100.0) *
                expMagicCrit *
                (1.0 - resistLoss) *
                mitPassThrough *
                castSpeedRate.pow(0.75)

            // 0.91 干涉蓝耗公式：(1 + 0.005 × Interference) × (1 - Mana Conservation)
            val totalManaCon = ((b.baseManaConservationPct + sumManaCon) / 100.0).coerceIn(0.0, 0.75)
            val effManaMult = (1.0 + sumInterference * 0.005) * (1.0 - totalManaCon)
            effManaMultOut = round2(effManaMult)

            val estMp = max(400.0, b.baseMp + sumWis * 1.0)
            val pfRatio = (min(rawPf, tgtPf) / max(0.1, tgtPf)).coerceIn(0.0, 1.0)
            val etherBonus = if (hasEther) 1.04 else 1.0
            cycleRaw = (100.0 / max(0.45, effManaMult)) *
                (1.0 + totalCastSpeed / 160.0) *
                (0.75 + 0.25 * pfRatio) *
                (1.0 + ln(estMp / 1000.0 + 1.0) * 0.12) *
                etherBonus
        } else {
            // 物理路线 0.91 推演
            val monsterEvade = monsterLv * 1.50 * sc.evadeMult
            val accTotal = max(10.0, b.baseAttackAccuracy + sumAtkAcc + sumDex * 0.25)
            val hitProb = hv091HitProb(accTotal, monsterEvade)
            // 0.91 掷两次骰子：两次都中=100%，一次中=半伤害
            val expectedHitDamageFactor = hitProb * hitProb + 2.0 * hitProb * (1.0 - hitProb) * 0.5
            val atkCritMult = max(1.2, b.baseAttackCritMult + sumAtkCrit / 100.0)
            val expAtkCrit = hv091ExpectedCritMultiplier(accTotal, monsterEvade, atkCritMult)

            estHitPct = round1(hitProb * 100.0)
            estCritMult = round2(expAtkCrit)

            val strDexDelta = logBaseDamageDelta(totalStr, totalDex, b.baseStr, b.baseDex)
            val profMult = when (profile) {
                BuildProfile.MELEE_2H -> 1.0 + min(0.20, (b.base2hProf + sum2hProf) * 0.0004) // 0.91 2H Accuracy +20%
                else -> 1.0
            }
            val totalPhysBase = max(150.0, (b.baseAttackDamage + strDexDelta + sumAtkDmg) * profMult)

            // 0.91 攻速：AGI 在 2×Lv 封顶 +10%，负重 >40 削减攻速加成（100 约削减 49.4%，130 削减 100%）
            val agiSpeedBonus = (((totalAgi - effectivePlayerLv) / max(1.0, effectivePlayerLv.toDouble())) * 10.0).coerceIn(0.0, 10.0)
            val rawSpeedBonus = (b.baseAttackSpeedPct + sumAtkSpd + agiSpeedBonus).coerceAtLeast(0.0)
            val burdenSpeedRetain = when {
                sumBurden <= 40.0 -> 1.0
                sumBurden >= 130.0 -> 0.0
                else -> 1.0 - ((sumBurden - 40.0) / 90.0).pow(1.05)
            }
            val effectiveSpeedPct = rawSpeedBonus * burdenSpeedRetain

            val speedFactor = if (profile == BuildProfile.MELEE_NITEN && config.nitenSlowSpeedMode) {
                // 二天压攻速流血：越接近 20~25% 越佳，避免高攻速，且极看重流血
                val bleedBoost = if (hasBleed) 1.25 else 0.85
                val slowPenalty = if (effectiveSpeedPct > 25.4) 1.0 - min(0.25, (effectiveSpeedPct - 25.4) * 0.01) else 1.04
                bleedBoost * slowPenalty
            } else {
                val speedExp = when (profile) {
                    BuildProfile.MELEE_DUAL_WIELD, BuildProfile.MELEE_NITEN -> 0.90
                    BuildProfile.MELEE_2H -> 0.75
                    else -> 0.55
                }
                (1.0 + effectiveSpeedPct / 100.0).pow(speedExp)
            }

            // 虚空伤害（无视物抗）与核心特效（穿甲/流血/眩晕）
            val voidMult = when {
                hasVoidMain && sc == ContentScenario.RING_OF_BLOOD -> 1.15
                hasVoidMain -> 1.09
                else -> 1.0
            }
            val procMult = 1.0 +
                (if (hasBleed && (profile == BuildProfile.MELEE_NITEN || profile == BuildProfile.MELEE_DUAL_WIELD)) 0.07 else if (hasBleed) 0.03 else 0.0) +
                (if (hasStun && (profile == BuildProfile.LEVELING_1_310 || profile == BuildProfile.MELEE_2H)) 0.06 else if (hasStun) 0.02 else 0.0) +
                (if (hasPen) 0.04 else 0.0)

            dpsRaw = totalPhysBase * expectedHitDamageFactor * expAtkCrit * speedFactor * voidMult * procMult

            val estSp = max(200.0, b.baseSp + (sumStr + sumDex + sumAgi + sumEnd + sumInt + sumWis) * 0.2)
            val offBattlecasterBonus = if (profile == BuildProfile.MELEE_NITEN && arr[2]?.suffix == "Battlecaster") 1.08 else 1.0
            val speedFeel = if (config.nitenSlowSpeedMode) 1.0 else (1.0 + effectiveSpeedPct / 140.0)
            cycleRaw = 100.0 * speedFeel * (1.0 + ln(estSp / 400.0 + 1.0) * 0.12) * offBattlecasterBonus
        }

        // ── 3. 确定性套装与硬机制约束（不与数值重复叠算）──
        val validDomCount = when {
            profile == BuildProfile.MAGE_1H || profile == BuildProfile.MAGE_DUAL_WIELD -> maxOf(clothCnt, arcanistLightCnt)
            profile.isMage -> clothCnt
            else -> maxOf(heavyCnt, lightCnt)
        }
        val domClass = when {
            profile == BuildProfile.MAGE_1H || profile == BuildProfile.MAGE_DUAL_WIELD -> when {
                clothCnt == 0 && arcanistLightCnt == 0 -> null
                clothCnt >= arcanistLightCnt -> EquipCategoryType.CLOTH
                else -> EquipCategoryType.LIGHT
            }
            profile.isMage -> if (clothCnt > 0) EquipCategoryType.CLOTH else null
            heavyCnt == 0 && lightCnt == 0 -> null
            heavyCnt >= lightCnt -> EquipCategoryType.HEAVY
            else -> EquipCategoryType.LIGHT
        }
        val wrongArmorCount = when {
            profile == BuildProfile.MAGE_1H || profile == BuildProfile.MAGE_DUAL_WIELD -> heavyCnt + (lightCnt - arcanistLightCnt).coerceAtLeast(0)
            profile.isMage -> heavyCnt + lightCnt
            else -> clothCnt
        }
        val armorSetActive = validDomCount >= 3
        var constraintDelta = when {
            validDomCount >= 5 -> 6.0
            validDomCount >= 3 -> 4.5
            else -> -16.0
        }
        if (wrongArmorCount > 0) constraintDelta -= wrongArmorCount * 22.0
        if (profile == BuildProfile.LEVELING_1_310 && powerCnt >= 3 && shadeCnt >= 2) {
            constraintDelta += 6.0
        }
        if (profile.isMage && pf != null && targetPf != null) {
            if (pfPassed == true) constraintDelta += 3.5
            else constraintDelta -= ((targetPf - pf) / max(0.1, targetPf)).coerceIn(0.0, 1.0) * 9.0
        }
        if (profile.isMage && maccPassed == false && totalMacc != null && reqMacc != null) {
            constraintDelta -= ((reqMacc - totalMacc) / max(1.0, reqMacc)).coerceIn(0.0, 1.0) * 6.0
        }

        val expectedSlots = if (arr[1]?.category == EquipCategoryType.TWO_HANDED || arr[1]?.category == EquipCategoryType.STAFF) 6 else 7
        val missing = (expectedSlots - filledSlots).coerceAtLeast(0)
        constraintDelta -= missing * 12.0

        val avgRater100 = if (raterW > 0.0) raterSum / raterW else 0.0
        val (armorZh, armorEn) = buildArmorBreakdownText(clothCnt, lightCnt, heavyCnt, powerCnt, shadeCnt, phaseCnt, cottonCnt)

        return RawEvalMetrics(
            dpsRaw = dpsRaw,
            survivalRaw = survivalRaw,
            cycleRaw = cycleRaw,
            avgRaterScore100 = avgRater100,
            constraintDelta = constraintDelta,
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
            estimatedHitRatePct = estHitPct,
            estimatedCritMult = estCritMult,
            effectiveManaMult = effManaMultOut,
            totalBurden = round1(sumBurden),
            totalInterference = round1(sumInterference),
            totalCharmPoints = sumCharmPts,
            fixedLowLevelCount = fixedLowCnt,
            changedSlotCount = changedCount,
        )
    }

    /**
     * 将三维真实推演结果归一化为可解释的综合分：
     * - `scoreRef`：跨套装一致的候选池锚点（防止空白套装裸体基线导致输出/生存全触及 100 分天花板）；
     * - `deltaRef`：玩家当前实际穿戴（用于展示 `+X.X%` 相对提升百分比）。
     */
    private fun buildSetSummary(
        m: RawEvalMetrics,
        scoreRef: RawEvalMetrics,
        deltaRef: RawEvalMetrics,
        config: AdvisorConfig,
    ): SetSummary {
        val sc = config.scenario
        val dpsRatio = (m.dpsRaw / max(1.0, scoreRef.dpsRaw)).coerceIn(0.2, 4.0)
        val survRatio = (m.survivalRaw / max(1.0, scoreRef.survivalRaw)).coerceIn(0.2, 4.0)
        val cycRatio = (m.cycleRaw / max(1.0, scoreRef.cycleRaw)).coerceIn(0.2, 4.0)

        val dpsDeltaRatio = (m.dpsRaw / max(1.0, deltaRef.dpsRaw)).coerceIn(0.2, 4.0)
        val survDeltaRatio = (m.survivalRaw / max(1.0, deltaRef.survivalRaw)).coerceIn(0.2, 4.0)
        val cycDeltaRatio = (m.cycleRaw / max(1.0, deltaRef.cycleRaw)).coerceIn(0.2, 4.0)

        val dpsDeltaPct = round1((dpsDeltaRatio - 1.0) * 100.0)
        val survDeltaPct = round1((survDeltaRatio - 1.0) * 100.0)
        val cycDeltaPct = round1((cycDeltaRatio - 1.0) * 100.0)

        // 对数边际缩放：当前穿戴对应 70.0 基准点，+25% 提升约 +9.5 分，-25% 下降约 -12 分
        val dpsIdx = (70.0 + ln(dpsRatio) * 42.0).coerceIn(10.0, 100.0)
        val survIdx = (70.0 + ln(survRatio) * 34.0).coerceIn(10.0, 100.0)
        val cycIdx = (70.0 + ln(cycRatio) * 36.0).coerceIn(10.0, 100.0)

        val simComposite = dpsIdx * sc.dpsWeight + survIdx * sc.survivalWeight + cycIdx * sc.cycleWeight

        // 现穿实战：78% 真实三维面板推演 + 22% 胚子底材锚定（避免重复加分）；
        // 满强胚子：55% Lv.500 满强三维推演 + 45% 千分制胚子评分（突出终局养成价值）。
        val simWeight = if (config.evalMode == EvaluationMode.CURRENT) 0.78 else 0.55
        val blended = simComposite * simWeight + m.avgRaterScore100 * (1.0 - simWeight) + m.constraintDelta
        val finalScore = blended.coerceIn(0.0, 100.0)

        val grade = when {
            finalScore >= 88.0 -> "S+"
            finalScore >= 78.0 -> "S"
            finalScore >= 66.0 -> "A"
            finalScore >= 52.0 -> "B"
            finalScore >= 36.0 -> "C"
            else -> "D"
        }

        return SetSummary(
            totalScore = round1(finalScore),
            avgSlotScore = round1(m.avgRaterScore100),
            grade = grade,
            dpsIndex = round1(dpsIdx),
            survivalIndex = round1(survIdx),
            cycleIndex = round1(cycIdx),
            dpsDeltaPct = dpsDeltaPct,
            survivalDeltaPct = survDeltaPct,
            cycleDeltaPct = cycDeltaPct,
            dominantArmorClass = m.dominantArmorClass,
            dominantArmorCount = m.dominantArmorCount,
            armorSetActive = m.armorSetActive,
            armorBreakdownZh = m.armorBreakdownZh,
            armorBreakdownEn = m.armorBreakdownEn,
            balanceCount = m.balanceCount,
            proficiencyFactor = m.proficiencyFactor,
            targetPf = m.targetPf,
            pfPassed = m.pfPassed,
            totalMacc = m.totalMacc,
            requiredMacc = m.requiredMacc,
            maccPassed = m.maccPassed,
            estimatedHitRatePct = m.estimatedHitRatePct,
            estimatedCritMult = m.estimatedCritMult,
            effectiveManaMult = m.effectiveManaMult,
            totalBurden = m.totalBurden,
            totalInterference = m.totalInterference,
            totalCharmPoints = m.totalCharmPoints,
            fixedLowLevelCount = m.fixedLowLevelCount,
            changedSlotCount = m.changedSlotCount,
        )
    }

    private fun isMainWeaponAllowedForProfile(a: AnalyzedCandidate, profile: BuildProfile): Boolean = when (profile) {
        BuildProfile.LEVELING_1_310 -> a.category == EquipCategoryType.TWO_HANDED || a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_1H_SHIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_2H -> a.category == EquipCategoryType.TWO_HANDED
        BuildProfile.MELEE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_NITEN -> a.baseLow.contains("katana")
        BuildProfile.MAGE_1H -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MAGE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
        else -> a.category == EquipCategoryType.STAFF
    }

    private fun isOffWeaponAllowedForProfile(a: AnalyzedCandidate, profile: BuildProfile): Boolean = when (profile) {
        BuildProfile.MELEE_1H_SHIELD -> a.category == EquipCategoryType.SHIELD
        BuildProfile.MELEE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
        BuildProfile.MELEE_NITEN -> a.baseLow.contains("wakizashi")
        BuildProfile.MAGE_1H -> a.category == EquipCategoryType.SHIELD
        BuildProfile.MAGE_DUAL_WIELD -> a.category == EquipCategoryType.ONE_HANDED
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
        if (items.size <= 11) return items
        val keep = LinkedHashMap<Long, AnalyzedCandidate>()
        items.firstOrNull { it.candidate.isCurrentlyEquipped }?.let { keep[it.candidate.equipId] = it }
        items.sortedByDescending { it.slotFitScore }.take(4).forEach { keep[it.candidate.equipId] = it }
        if (config.profile.isMage) {
            items.filter { it.isProficiencyPiece }.sortedByDescending { it.schoolProfValue }.take(2)
                .forEach { keep[it.candidate.equipId] = it }
            items.sortedByDescending { it.stats.magicAccuracy }.take(2).forEach { keep[it.candidate.equipId] = it }
            items.sortedByDescending { it.stats.magicDamage + (it.stats.edbByElement.values.maxOrNull() ?: 0.0) * 5.0 }
                .take(2).forEach { keep[it.candidate.equipId] = it }
            items.sortedByDescending { it.stats.castSpeedPct }.take(1).forEach { keep[it.candidate.equipId] = it }
        } else {
            items.filter { it.isBalanceSuffix }.sortedByDescending { it.slotFitScore }.take(2)
                .forEach { keep[it.candidate.equipId] = it }
            items.sortedByDescending { it.stats.attackDamage + it.stats.attackAccuracy * 2.0 }.take(2)
                .forEach { keep[it.candidate.equipId] = it }
            items.sortedBy { it.stats.burden }.take(2).forEach { keep[it.candidate.equipId] = it }
            if (config.profile == BuildProfile.LEVELING_1_310) {
                val wantMat = if (slot in listOf(4, 6, 7)) ArmorMaterial.POWER else ArmorMaterial.SHADE
                items.filter { it.material == wantMat }.sortedByDescending { it.slotFitScore }.take(2)
                    .forEach { keep[it.candidate.equipId] = it }
            }
        }
        return keep.values.toList()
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

        if (s.estimatedHitRatePct != null && s.estimatedCritMult != null) {
            hZh += "命中 ${s.estimatedHitRatePct}% · 期望暴伤 ${s.estimatedCritMult}×"
            hEn += "Hit ${s.estimatedHitRatePct}% · Exp Crit ${s.estimatedCritMult}×"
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

        if (config.profile.isMage && s.effectiveManaMult != null) {
            if (s.effectiveManaMult > 1.10) {
                val extra = round1((s.effectiveManaMult - 1.0) * 100.0)
                wZh += "总干涉 ${s.totalInterference}（有效蓝耗 +${extra}%），建议布甲或秘法/战法师/轻羽"
                wEn += "Total Interference ${s.totalInterference} (Effective Mana +${extra}%)"
            } else if (s.effectiveManaMult < 0.92) {
                val saved = round1((1.0 - s.effectiveManaMult) * 100.0)
                hZh += "蓝耗节省 -${saved}%"
                hEn += "Mana Cost -${saved}%"
            }
        }

        if (!config.profile.isMage && !config.nitenSlowSpeedMode && s.totalBurden >= 100.0) {
            wZh += "总负重 ${s.totalBurden} ≥ 100（回避清零且大幅削减攻速加成）"
            wEn += "Total Burden ${s.totalBurden} ≥ 100 (0% evade & heavy speed cut)"
        } else if (!config.profile.isMage && !config.nitenSlowSpeedMode && s.totalBurden >= 50.0) {
            wZh += "总负重 ${s.totalBurden}（回避与近战攻速加成受削减，降负重优先换腿/身）"
            wEn += "Total Burden ${s.totalBurden} (evade/speed reduced; swap Legs/Body first)"
        }

        if (config.evalMode == EvaluationMode.CURRENT && s.fixedLowLevelCount > 0) {
            wZh += "含 ${s.fixedLowLevelCount} 件低等级定级装（未魂绑不随等级缩放）"
            wEn += "Includes ${s.fixedLowLevelCount} fixed low-level item(s) (unscaled until Soulbound)"
        }

        if (s.totalCharmPoints > 0) {
            hZh += "总护符容量 ${s.totalCharmPoints} CP"
            hEn += "${s.totalCharmPoints} Charm Pts"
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
    private const val BEAM_WIDTH = 64
}

package com.hv.pocket.feature.character.data

import java.util.Locale
import kotlin.math.round

/**
 * Display modes for equipment stats in the Equipment Detail Sheet,
 * ported from `Percentage Ranges.user.js` + Lv.500 scaling projection.
 */
enum class EquipStatDisplayMode {
    RAW,
    PERCENTAGE,
    MAX_POTENCY,
    LEVEL_500,
}

enum class StatHighlightTone {
    NEUTRAL,
    GOOD,
    MID,
    LOW,
}

data class QualityRollConfig(
    val minBase: Int,
    val maxBase: Int,
    val maxForgeCap: Int,
)

data class EquipTierInfo(
    val isSoulbound: Boolean,
    val tierUp: Int = 0,
    val tierIw: Int = 0,
    val tierMax: Int = 0,
    val level: Int? = null,
)

data class ScaledStatDisplay(
    val primaryText: String,
    val deltaText: String? = null,
    val suffixText: String = "",
    val trailingNote: String? = null,
    val tone: StatHighlightTone = StatHighlightTone.NEUTRAL,
)

data class ScaledHighlightDisplay(
    val primaryText: String,
    val deltaText: String? = null,
    val suffixText: String = "",
    val trailingNote: String? = null,
    val tone: StatHighlightTone = StatHighlightTone.NEUTRAL,
)

/** 装备综合评分的 6 维度透明拆解（千分制 0–1000，源自 HV_Default_rating_strategy + 06_equipment_stat_usefulness）。 */
data class EquipRatingBreakdown(
    val ruleKey: String,
    val baseScore: Double,
    val prefixScore: Double,
    val suffixScore: Double,
    val qualityScore: Double,
    val rollScore: Double,
    val phaseScore: Double,
    val synergyScore: Double,
    val prefixLabel: String?,
    val prefixTier: com.hv.pocket.feature.character.domain.HvEquipmentRater.AffixTier?,
    val suffixLabel: String?,
    val suffixTier: com.hv.pocket.feature.character.domain.HvEquipmentRater.AffixTier?,
    val synergyHits: List<String>,
    val isLegacyCollectible: Boolean = false,
    val weightedRollPercent: Double? = null,
    val coreStatHighlights: List<String> = emptyList(),
    val slotWeightNoteZh: String? = null,
    val slotWeightNoteEn: String? = null,
    val upgradeNoteZh: String? = null,
    val upgradeNoteEn: String? = null,
)

/** 装备综合评分（HV 2026：底材 + 前后缀 + 品质 + 分项加权 Roll + 协同，0..100 -> S+/S/A/B/C/D）。 */
data class EquipExcellenceRating(
    val scorePercent: Double,
    val grade: String,
    val evaluatedStats: Int,
    val tone: StatHighlightTone,
    val avgRollPercent: Double? = null,
    val weightedRollPercent: Double? = null,
    val breakdown: EquipRatingBreakdown? = null,
)

/**
 * Pure calculation engine for:
 * - Quality Base Roll Percentage (`PERCENTAGE`) & Average Roll %
 * - Max Forge / Max Potency projection (`MAX_POTENCY`)
 * - Estimated Level 500 stat scaling for Tradeable gear (`LEVEL_500`)
 */
object EquipmentStatScaler {

    private val QUALITY_CONFIGS: Map<EquipmentQuality, QualityRollConfig> = mapOf(
        EquipmentQuality.PEERLESS to QualityRollConfig(minBase = 200, maxBase = 200, maxForgeCap = 60),
        EquipmentQuality.LEGENDARY to QualityRollConfig(minBase = 170, maxBase = 200, maxForgeCap = 50),
        EquipmentQuality.MAGNIFICENT to QualityRollConfig(minBase = 150, maxBase = 180, maxForgeCap = 40),
        EquipmentQuality.EXQUISITE to QualityRollConfig(minBase = 120, maxBase = 160, maxForgeCap = 20),
        EquipmentQuality.SUPERIOR to QualityRollConfig(minBase = 90, maxBase = 130, maxForgeCap = 20),
        EquipmentQuality.AVERAGE to QualityRollConfig(minBase = 60, maxBase = 100, maxForgeCap = 20),
        EquipmentQuality.FAIR to QualityRollConfig(minBase = 30, maxBase = 70, maxForgeCap = 20),
        EquipmentQuality.CRUDE to QualityRollConfig(minBase = 0, maxBase = 40, maxForgeCap = 20),
    )

    private val CHARM_EXCLUSIVE_BONUS = setOf(
        "hp bonus",
        "mp bonus",
        "counter-parry",
    )

    private val REGEX_TIER = Regex("""Tier\s+(\d+)\s*/\s*(\d+)\s*/\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val REGEX_LEVEL = Regex("""Level\s+(\d+)""", RegexOption.IGNORE_CASE)
    private val REGEX_BASE = Regex("""Base:\s*([+-]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    private val REGEX_DAMAGE = Regex(
        """^(?:Magic|Attack|Void|Crushing|Piercing|Slashing)\s+Damage$""",
        RegexOption.IGNORE_CASE,
    )
    private val REGEX_STAT_VALUE = Regex("""^([+-]?)(\d+(?:\.\d+)?)(.*)$""")
    private val REGEX_HIGHLIGHT_DAMAGE = Regex(
        """^([+-]?)(\d+(?:\.\d+)?)\s+((?:Magic|Attack|Void|Crushing|Piercing|Slashing)\s+Damage)(?:\s*\((Base:\s*[+-]?\d+(?:\.\d+)?)\))?$""",
        RegexOption.IGNORE_CASE,
    )

    private val LEVEL_SCALABLE_GROUP_KEYWORDS = listOf(
        "spell damage",
        "primary attribute",
        "mitigation",
        "resist",
        "proficiency",
        "defense",
    )

    private val LEVEL_SCALABLE_LABELS = setOf(
        "strength", "dexterity", "agility", "endurance", "intelligence", "wisdom",
        "attack accuracy", "magic accuracy", "attack crit chance", "magic crit chance",
        "evade chance", "block chance", "parry chance", "resist chance",
        "physical mitigation", "magical mitigation",
        "crushing", "slashing", "piercing", "fire", "cold", "elec", "wind", "holy", "dark", "soul", "void",
        "elemental", "divine", "forbidden", "deprecating", "supportive",
        "one-handed", "two-handed", "dual wield", "staff", "cloth armor", "light armor", "heavy armor",
    )

    fun qualityConfig(detail: EquipmentDetail): QualityRollConfig? {
        val resolvedQuality = if (detail.quality != EquipmentQuality.UNKNOWN) {
            detail.quality
        } else {
            EquipmentQuality.fromName(detail.name)
        }
        return QUALITY_CONFIGS[resolvedQuality]
    }

    fun parseTierInfo(detail: EquipmentDetail): EquipTierInfo {
        val tierMatch = REGEX_TIER.find(detail.levelOrTier)
        if (tierMatch != null) {
            return EquipTierInfo(
                isSoulbound = true,
                tierUp = tierMatch.groupValues[1].toIntOrNull() ?: 0,
                tierIw = tierMatch.groupValues[2].toIntOrNull() ?: 0,
                tierMax = tierMatch.groupValues[3].toIntOrNull() ?: 0,
            )
        }
        val levelMatch = REGEX_LEVEL.find(detail.levelOrTier)
        if (levelMatch != null) {
            return EquipTierInfo(
                isSoulbound = false,
                level = levelMatch.groupValues[1].toIntOrNull(),
            )
        }
        return EquipTierInfo(
            isSoulbound = detail.tradeStatus.equals("Soulbound", ignoreCase = true) ||
                detail.levelOrTier.contains("soulbound", ignoreCase = true),
        )
    }

    fun parseBaseRoll(baseRollText: String?): Double? {
        if (baseRollText.isNullOrBlank()) return null
        return REGEX_BASE.find(baseRollText)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    fun isDamageStat(label: String): Boolean = REGEX_DAMAGE.matches(label.trim())

    fun isCharmExclusiveBonus(label: String): Boolean = label.trim().lowercase(Locale.US) in CHARM_EXCLUSIVE_BONUS

    fun isLevelScalable(label: String, groupTitle: String? = null): Boolean {
        if (isCharmExclusiveBonus(label)) return false
        if (isDamageStat(label)) return true
        val groupLower = groupTitle?.lowercase(Locale.US).orEmpty()
        if (LEVEL_SCALABLE_GROUP_KEYWORDS.any { groupLower.contains(it) }) return true
        val labelLower = label.trim().lowercase(Locale.US)
        if (labelLower in LEVEL_SCALABLE_LABELS) return true
        return labelLower.contains("mitigation") ||
            labelLower.contains("accuracy") ||
            labelLower.contains("evade") ||
            labelLower.contains("block") ||
            labelLower.contains("parry") ||
            labelLower.contains("resist") ||
            labelLower.contains("spell damage")
    }

    fun computeStatPercent(base: Double, config: QualityRollConfig): Double {
        val span = (config.maxBase - config.minBase).takeIf { it > 0 } ?: 30
        val raw = ((base - (config.maxBase - span)) / span.toDouble()) * 100.0
        return roundTo(raw, 1)
    }

    fun percentTone(percent: Double, highThreshold: Double = 70.0, lowThreshold: Double = 30.0): StatHighlightTone =
        when {
            percent >= highThreshold -> StatHighlightTone.GOOD
            percent <= lowThreshold -> StatHighlightTone.LOW
            else -> StatHighlightTone.MID
        }

    fun averageRollTone(avgPercent: Double): StatHighlightTone =
        when {
            avgPercent >= 60.0 -> StatHighlightTone.GOOD
            avgPercent < 40.0 -> StatHighlightTone.LOW
            else -> StatHighlightTone.MID
        }

    fun forgeBounds(detail: EquipmentDetail): Pair<Int, Int> {
        val tier = parseTierInfo(detail)
        val config = qualityConfig(detail)
        val forgeCur = if (tier.isSoulbound) tier.tierUp + tier.tierIw else 0
        val forgeMax = if (tier.isSoulbound) tier.tierMax * 2 else (config?.maxForgeCap ?: 0)
        return forgeCur to forgeMax
    }

    fun canMaxPotency(detail: EquipmentDetail): Boolean {
        val (cur, max) = forgeBounds(detail)
        return max > cur
    }

    fun canScaleToLevel500(detail: EquipmentDetail): Boolean {
        val tier = parseTierInfo(detail)
        return !tier.isSoulbound && tier.level != null && tier.level in 1..499
    }

    /**
     * Compute overall Average Roll % across all highlights and stat entries that carry `Base: N`.
     */
    fun computeAverageRollPercent(detail: EquipmentDetail): Double? {
        val config = qualityConfig(detail) ?: return null
        var total = 0.0
        var count = 0

        detail.highlights.forEach { line ->
            val base = parseBaseRoll(line) ?: return@forEach
            total += computeStatPercent(base, config)
            count++
        }
        detail.combatStats.forEach { entry ->
            val base = parseBaseRoll(entry.baseRoll) ?: return@forEach
            total += computeStatPercent(base, config)
            count++
        }
        detail.statGroups.forEach { group ->
            group.entries.forEach { entry ->
                val base = parseBaseRoll(entry.baseRoll) ?: return@forEach
                total += computeStatPercent(base, config)
                count++
            }
        }

        if (count == 0) return null
        return roundTo(total / count, 1)
    }

    /**
     * Compute comprehensive HV 2026 equipment rating (`S+ / S / A / B / C / D` or Legacy collectible)
     * combining base material, prefix/suffix grades, quality, average Base Roll %, and affix synergies.
     */
    fun computeExcellenceRating(detail: EquipmentDetail): EquipExcellenceRating? =
        com.hv.pocket.feature.character.domain.HvEquipmentRater.rate(detail)

    /**
     * Format a single [EquipStatEntry] for the requested [mode].
     */
    fun formatStat(
        entry: EquipStatEntry,
        detail: EquipmentDetail,
        mode: EquipStatDisplayMode,
        groupTitle: String? = null,
    ): ScaledStatDisplay {
        val config = qualityConfig(detail)
        val base = parseBaseRoll(entry.baseRoll)

        when (mode) {
            EquipStatDisplayMode.RAW -> {
                return ScaledStatDisplay(
                    primaryText = entry.value,
                    trailingNote = entry.baseRoll?.takeIf { it.isNotBlank() }?.let { "($it)" },
                )
            }

            EquipStatDisplayMode.PERCENTAGE -> {
                if (base != null && config != null) {
                    val pct = computeStatPercent(base, config)
                    return ScaledStatDisplay(
                        primaryText = "${formatTrimmed(pct, 1)}%",
                        trailingNote = entry.value.takeIf { it.isNotBlank() },
                        tone = percentTone(pct),
                    )
                }
                return ScaledStatDisplay(primaryText = entry.value)
            }

            EquipStatDisplayMode.MAX_POTENCY -> {
                val (forgeCur, forgeMax) = forgeBounds(detail)
                if (forgeMax > forgeCur && !isCharmExclusiveBonus(entry.label)) {
                    val parsed = REGEX_STAT_VALUE.matchEntire(entry.value.trim())
                    if (parsed != null) {
                        val sign = parsed.groupValues[1]
                        val numStr = parsed.groupValues[2]
                        val suffix = parsed.groupValues[3]
                        val curVal = numStr.toDoubleOrNull()
                        if (curVal != null) {
                            val rate = if (isDamageStat(entry.label)) 0.02 else 0.01
                            val maxVal = curVal * (1.0 + forgeMax * rate) / (1.0 + forgeCur * rate)
                            val gain = roundTo(maxVal - curVal, 2)
                            return ScaledStatDisplay(
                                primaryText = "$sign$numStr",
                                deltaText = "+${formatTrimmed(gain, 2)}",
                                suffixText = suffix,
                                tone = StatHighlightTone.GOOD,
                            )
                        }
                    }
                }
                return ScaledStatDisplay(primaryText = entry.value)
            }

            EquipStatDisplayMode.LEVEL_500 -> {
                val tier = parseTierInfo(detail)
                val level = tier.level
                if (!tier.isSoulbound && level != null && level in 1..499 && isLevelScalable(entry.label, groupTitle)) {
                    val parsed = REGEX_STAT_VALUE.matchEntire(entry.value.trim())
                    if (parsed != null) {
                        val sign = parsed.groupValues[1]
                        val numStr = parsed.groupValues[2]
                        val suffix = parsed.groupValues[3]
                        val curVal = numStr.toDoubleOrNull()
                        if (curVal != null) {
                            val factor = level500Factor(level = level, isDamage = isDamageStat(entry.label))
                            val projected = curVal * factor
                            val decimals = numStr.substringAfter('.', "").length.coerceIn(0, 2)
                            return ScaledStatDisplay(
                                primaryText = "$sign$numStr$suffix",
                                deltaText = " → $sign${formatFixed(projected, decimals)}$suffix",
                                tone = StatHighlightTone.GOOD,
                            )
                        }
                    }
                }
                return ScaledStatDisplay(primaryText = entry.value)
            }
        }
    }

    /**
     * Format a highlight line (e.g. `"+1977 Crushing Damage (Base: 188)"`) for [mode].
     */
    fun formatHighlight(
        line: String,
        detail: EquipmentDetail,
        mode: EquipStatDisplayMode,
    ): ScaledHighlightDisplay {
        if (mode == EquipStatDisplayMode.RAW) {
            return ScaledHighlightDisplay(primaryText = line)
        }
        val match = REGEX_HIGHLIGHT_DAMAGE.matchEntire(line.trim())
        if (match == null) {
            // Non-damage highlight with optional (Base: N)
            if (mode == EquipStatDisplayMode.PERCENTAGE) {
                val config = qualityConfig(detail)
                val base = parseBaseRoll(line)
                if (config != null && base != null) {
                    val pct = computeStatPercent(base, config)
                    return ScaledHighlightDisplay(
                        primaryText = line.replace(Regex("""\s*\(Base:\s*[+-]?\d+(?:\.\d+)?\)""", RegexOption.IGNORE_CASE), "").trim(),
                        deltaText = "  ${formatTrimmed(pct, 1)}%",
                        tone = percentTone(pct),
                    )
                }
            }
            return ScaledHighlightDisplay(primaryText = line)
        }

        val sign = match.groupValues[1]
        val numStr = match.groupValues[2]
        val damageType = match.groupValues[3]
        val baseRollText = match.groupValues[4].takeIf { it.isNotBlank() }
        val curVal = numStr.toDoubleOrNull() ?: return ScaledHighlightDisplay(primaryText = line)

        return when (mode) {
            EquipStatDisplayMode.RAW -> ScaledHighlightDisplay(primaryText = line)

            EquipStatDisplayMode.PERCENTAGE -> {
                val config = qualityConfig(detail)
                val base = parseBaseRoll(baseRollText)
                if (config != null && base != null) {
                    val pct = computeStatPercent(base, config)
                    ScaledHighlightDisplay(
                        primaryText = "${formatTrimmed(pct, 1)}% $damageType",
                        trailingNote = "($sign$numStr)",
                        tone = percentTone(pct),
                    )
                } else {
                    ScaledHighlightDisplay(primaryText = "$sign$numStr $damageType")
                }
            }

            EquipStatDisplayMode.MAX_POTENCY -> {
                val (forgeCur, forgeMax) = forgeBounds(detail)
                if (forgeMax > forgeCur) {
                    val rate = 0.02
                    val maxVal = curVal * (1.0 + forgeMax * rate) / (1.0 + forgeCur * rate)
                    val gain = roundTo(maxVal - curVal, 2)
                    ScaledHighlightDisplay(
                        primaryText = "$sign$numStr",
                        deltaText = "+${formatTrimmed(gain, 2)}",
                        suffixText = " $damageType",
                        tone = StatHighlightTone.GOOD,
                    )
                } else {
                    ScaledHighlightDisplay(primaryText = "$sign$numStr $damageType")
                }
            }

            EquipStatDisplayMode.LEVEL_500 -> {
                val tier = parseTierInfo(detail)
                val level = tier.level
                if (!tier.isSoulbound && level != null && level in 1..499) {
                    val factor = level500Factor(level = level, isDamage = true)
                    val projected = curVal * factor
                    val decimals = numStr.substringAfter('.', "").length.coerceIn(0, 2)
                    ScaledHighlightDisplay(
                        primaryText = "$sign$numStr",
                        deltaText = " → $sign${formatFixed(projected, decimals)}",
                        suffixText = " $damageType",
                        tone = StatHighlightTone.GOOD,
                    )
                } else {
                    ScaledHighlightDisplay(primaryText = "$sign$numStr $damageType")
                }
            }
        }
    }

    /**
     * Format tier label for Soulbound items in `MAX_POTENCY` mode (e.g. `Tier 10+15 / 15+10 / 25`).
     */
    fun formatLevelOrTier(
        detail: EquipmentDetail,
        mode: EquipStatDisplayMode,
        language: String = "en",
    ): String {
        val isZh = language.startsWith("zh", ignoreCase = true)
        if (mode == EquipStatDisplayMode.MAX_POTENCY) {
            val tier = parseTierInfo(detail)
            if (tier.isSoulbound && tier.tierMax > 0 && (tier.tierMax > tier.tierUp || tier.tierMax > tier.tierIw)) {
                val upStr = if (tier.tierMax > tier.tierUp) "${tier.tierUp}+${tier.tierMax - tier.tierUp}" else "${tier.tierMax}"
                val iwStr = if (tier.tierMax > tier.tierIw) "${tier.tierIw}+${tier.tierMax - tier.tierIw}" else "${tier.tierMax}"
                return "Tier $upStr / $iwStr / ${tier.tierMax}"
            }
        }
        val base = if (isZh && detail.levelOrTier.contains("unassigned", ignoreCase = true)) {
            detail.levelOrTier.replace(Regex("""Level\s+Unassigned""", RegexOption.IGNORE_CASE), "等级未确定")
                .replace(Regex("""Unassigned""", RegexOption.IGNORE_CASE), "未确定")
        } else {
            detail.levelOrTier
        }
        if (mode == EquipStatDisplayMode.LEVEL_500 && canScaleToLevel500(detail)) {
            return "$base → Lv.500"
        }
        return base
    }

    fun level500Factor(level: Int, isDamage: Boolean): Double =
        scaleFactorForLevel(fromLevel = level, toLevel = 500, isDamage = isDamage)

    fun scaleFactorForLevel(fromLevel: Int, toLevel: Int, isDamage: Boolean): Double =
        if (isDamage) {
            (1.0 + toLevel / 100.0) / (1.0 + fromLevel / 100.0)
        } else {
            (1.0 + toLevel / 500.0) / (1.0 + fromLevel / 500.0)
        }

    /** 判断装备是否为「等级未确定（Level Unassigned）」且非灵魂绑定，可按当前玩家等级缩放。 */
    fun isUnassignedLevel(detail: EquipmentDetail): Boolean {
        val tier = parseTierInfo(detail)
        if (tier.isSoulbound) return false
        return detail.levelOrTier.contains("unassigned", ignoreCase = true) || tier.level == null
    }

    private val PHYSICAL_WEAPON_DAMAGE_LABELS = setOf(
        "crushing damage",
        "slashing damage",
        "piercing damage",
        "void damage",
        "attack damage",
    )

    data class EquipCompareStatRow(
        val label: String,
        val groupTitle: String,
        val currentText: String,
        val candidateText: String,
        val deltaText: String,
        val tone: StatHighlightTone,
        val currentSubLabel: String? = null,
        val candidateSubLabel: String? = null,
    )

    data class EquipComparisonResult(
        val rows: List<EquipCompareStatRow>,
        val currentScaledToLevel: Int?,
        val candidateScaledToLevel: Int?,
    )

    private data class ParsedComparableStat(
        val key: String,
        val label: String,
        val groupTitle: String,
        val value: Double,
        val suffix: String,
        val decimals: Int,
        val signPrefix: String,
    )

    private fun extractComparableStats(
        detail: EquipmentDetail,
        scaleToLevel: Int?,
    ): List<ParsedComparableStat> {
        val out = mutableListOf<ParsedComparableStat>()
        val seenKeys = mutableSetOf<String>()

        fun addStat(label: String, groupTitle: String, rawValue: String) {
            val trimmed = rawValue.trim()
            val m = REGEX_STAT_VALUE.matchEntire(trimmed) ?: return
            val sign = m.groupValues[1]
            val numStr = m.groupValues[2]
            val suffix = m.groupValues[3]
            val baseVal = numStr.toDoubleOrNull() ?: return
            val signedVal = if (sign == "-") -baseVal else baseVal
            val decimals = numStr.substringAfter('.', "").length.coerceIn(0, 2)
            val scaledVal = if (scaleToLevel != null && scaleToLevel > 0 && isLevelScalable(label, groupTitle)) {
                signedVal * scaleFactorForLevel(fromLevel = 0, toLevel = scaleToLevel, isDamage = isDamageStat(label))
            } else {
                signedVal
            }
            val labelLower = label.trim().lowercase(Locale.US)
            // 不同武器（如棍=打击、斧=斩击、匕首=刺击）的物理基础攻击伤害归入同一对比槽，避免被拆成一红一绿两行
            val normKey = if (groupTitle == "Core" && labelLower in PHYSICAL_WEAPON_DAMAGE_LABELS) {
                "core::physical_weapon_damage"
            } else {
                "${groupTitle.lowercase(Locale.US)}::$labelLower"
            }
            if (seenKeys.add(normKey)) {
                out += ParsedComparableStat(
                    key = normKey,
                    label = label.trim(),
                    groupTitle = groupTitle,
                    value = scaledVal,
                    suffix = suffix,
                    decimals = decimals,
                    signPrefix = if (sign == "+") "+" else "",
                )
            }
        }

        // 1. 高亮伤害行（如 "123.4 Magic Damage (Base: 190)"）
        detail.highlights.forEach { line ->
            val m = REGEX_HIGHLIGHT_DAMAGE.matchEntire(line.trim()) ?: return@forEach
            val sign = m.groupValues[1]
            val numStr = m.groupValues[2]
            val damageType = m.groupValues[3].trim()
            addStat(label = damageType, groupTitle = "Core", rawValue = "$sign$numStr")
        }

        // 2. 战斗基础属性
        detail.combatStats.forEach { entry ->
            addStat(label = entry.label, groupTitle = "Combat", rawValue = entry.value)
        }

        // 3. 分组词条属性
        detail.statGroups.forEach { group ->
            group.entries.forEach { entry ->
                addStat(label = entry.label, groupTitle = group.title, rawValue = entry.value)
            }
        }
        return out
    }

    /**
     * 对比「当前穿戴」与「待选装备」全部数值属性，并计算逐项差值。
     * 当 [scaleUnassigned] 为 true 且某件装备为无等级（Level Unassigned）时，自动按 [playerLevel] 缩放其可随等级成长的属性。
     */
    fun compareEquipments(
        current: EquipmentDetail,
        candidate: EquipmentDetail,
        playerLevel: Int?,
        scaleUnassigned: Boolean = true,
    ): EquipComparisonResult {
        val validLevel = playerLevel?.takeIf { it > 0 }
        val curScale = if (scaleUnassigned && validLevel != null && isUnassignedLevel(current)) validLevel else null
        val candScale = if (scaleUnassigned && validLevel != null && isUnassignedLevel(candidate)) validLevel else null

        val curStats = extractComparableStats(current, curScale)
        val candStats = extractComparableStats(candidate, candScale)
        val curMap = curStats.associateBy { it.key }
        val candMap = candStats.associateBy { it.key }

        val orderedKeys = LinkedHashSet<String>()
        curStats.forEach { orderedKeys += it.key }
        candStats.forEach { orderedKeys += it.key }

        val lowerIsBetter = setOf("burden", "interference", "mana cost", "casting penalty")

        fun fmtVal(stat: ParsedComparableStat): String {
            val formatted = formatFixed(stat.value, stat.decimals)
            val prefix = if (stat.value > 0 && stat.signPrefix == "+") "+" else ""
            return "$prefix$formatted${stat.suffix}"
        }

        val rows = orderedKeys.mapNotNull { key ->
            val a = curMap[key]
            val b = candMap[key]
            val ref = b ?: a ?: return@mapNotNull null
            val inverted = lowerIsBetter.any { ref.label.lowercase(Locale.US).contains(it) }
            val decimals = maxOf(a?.decimals ?: 0, b?.decimals ?: 0)
            val suffix = b?.suffix ?: a?.suffix.orEmpty()

            val aVal = a?.value ?: 0.0
            val bVal = b?.value ?: 0.0
            val diff = roundTo(bVal - aVal, decimals)

            val tone = when {
                kotlin.math.abs(diff) < 0.005 -> StatHighlightTone.NEUTRAL
                inverted -> if (diff < 0) StatHighlightTone.GOOD else StatHighlightTone.LOW
                else -> if (diff > 0) StatHighlightTone.GOOD else StatHighlightTone.LOW
            }
            val deltaText = when {
                a == null -> "+${formatFixed(bVal, decimals)}$suffix"
                b == null -> "-${formatFixed(aVal, decimals)}$suffix"
                kotlin.math.abs(diff) < 0.005 -> "0"
                diff > 0 -> "+${formatFixed(diff, decimals)}$suffix"
                else -> "${formatFixed(diff, decimals)}$suffix"
            }

            val differentPhysType = key == "core::physical_weapon_damage" &&
                a != null && b != null && !a.label.equals(b.label, ignoreCase = true)

            EquipCompareStatRow(
                label = if (differentPhysType) "Attack Damage" else ref.label,
                groupTitle = ref.groupTitle,
                currentText = a?.let { fmtVal(it) } ?: "—",
                candidateText = b?.let { fmtVal(it) } ?: "—",
                deltaText = deltaText,
                tone = tone,
                currentSubLabel = if (differentPhysType) a?.label else null,
                candidateSubLabel = if (differentPhysType) b?.label else null,
            )
        }

        return EquipComparisonResult(
            rows = rows,
            currentScaledToLevel = curScale,
            candidateScaledToLevel = candScale,
        )
    }

    private fun roundTo(value: Double, decimals: Int): Double {
        val factor = when (decimals) {
            0 -> 1.0
            1 -> 10.0
            2 -> 100.0
            else -> 100.0
        }
        return round(value * factor) / factor
    }

    private fun formatTrimmed(value: Double, maxDecimals: Int): String {
        val formatted = String.format(Locale.US, "%.${maxDecimals}f", value)
        return if (formatted.contains('.')) {
            formatted.trimEnd('0').trimEnd('.')
        } else {
            formatted
        }
    }

    private fun formatFixed(value: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)
}

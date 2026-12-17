package com.hentaiverse.app.feature.character.data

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

/** 装备优秀度综合评分（基于全部 Base Roll 百分比均值与等级划分）。 */
data class EquipExcellenceRating(
    val scorePercent: Double,
    val grade: String,
    val evaluatedStats: Int,
    val tone: StatHighlightTone,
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
            isSoulbound = detail.tradeStatus.equals("Soulbound", ignoreCase = true),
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
     * Compute overall Excellence Rating (`SSS / SS / S / A / B / C / D`) from Base Roll percentiles.
     */
    fun computeExcellenceRating(detail: EquipmentDetail): EquipExcellenceRating? {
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
        val avg = roundTo(total / count, 1)
        val grade = when {
            avg >= 90.0 -> "SSS"
            avg >= 80.0 -> "SS"
            avg >= 70.0 -> "S"
            avg >= 55.0 -> "A"
            avg >= 40.0 -> "B"
            avg >= 25.0 -> "C"
            else -> "D"
        }
        return EquipExcellenceRating(
            scorePercent = avg,
            grade = grade,
            evaluatedStats = count,
            tone = averageRollTone(avg),
        )
    }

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
        if (isDamage) {
            (1.0 + 500.0 / 100.0) / (1.0 + level / 100.0)
        } else {
            (1.0 + 500.0 / 500.0) / (1.0 + level / 500.0)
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

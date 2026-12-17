package com.hentaiverse.app.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.AffixColorCategory
import com.hentaiverse.app.core.hv.i18n.EquipAffixDisplayMode
import com.hentaiverse.app.core.hv.i18n.EquipmentTextTranslator
import com.hentaiverse.app.feature.character.data.EquipExcellenceRating
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.feature.character.data.EquipmentStatScaler
import com.hentaiverse.app.feature.character.data.StatHighlightTone
import java.util.Locale

val LocalEquipAffixDisplayMode = staticCompositionLocalOf { EquipAffixDisplayMode.NAME_AND_EFFECT }

private val LEVEL_REGEX = Regex("""Level\s+(\d+)""", RegexOption.IGNORE_CASE)
private val TIER_REGEX = Regex("""Tier\s+(\d+)\s*/\s*(\d+)\s*/\s*(\d+)""", RegexOption.IGNORE_CASE)

/** 从 `levelOrTier` 提取紧凑等级/阶位徽章文案（如 `Lv.500` 或 `T25/25`）。 */
fun formatCompactEquipLevel(levelOrTier: String?, tradeStatus: String? = null, isZh: Boolean = true): String? {
    val raw = levelOrTier?.trim().orEmpty()
    if (raw.isEmpty()) return null
    if (raw.contains("unassigned", ignoreCase = true)) {
        return if (isZh) "等级未定" else "Unassigned"
    }
    LEVEL_REGEX.find(raw)?.let { m ->
        return "Lv.${m.groupValues[1]}"
    }
    TIER_REGEX.find(raw)?.let { m ->
        val sb = tradeStatus?.contains("soulbound", ignoreCase = true) == true
        val prefix = if (sb) (if (isZh) "魂绑 " else "SB ") else ""
        return "${prefix}T${m.groupValues[1]}/${m.groupValues[3]}"
    }
    return raw
}

private val ONE_HAND_REGEX = Regex("""\b(?:Dagger|Shortsword|Wakizashi|Axe|Club|Rapier)\b""", RegexOption.IGNORE_CASE)
private val TWO_HAND_REGEX = Regex("""\b(?:Longsword|Scythe|Katana|Mace|Estoc|Battleaxe|Greatsword|Halberd)\b""", RegexOption.IGNORE_CASE)
private val STAFF_REGEX = Regex("""\bStaff\b""", RegexOption.IGNORE_CASE)
private val SHIELD_REGEX = Regex("""\b(?:Buckler|Kite Shield|Tower Shield|Force Shield|Shield)\b""", RegexOption.IGNORE_CASE)
private val CLOTH_REGEX = Regex("""\b(?:Cotton|Gossamer|Phase|Silk)\b""", RegexOption.IGNORE_CASE)
private val LIGHT_REGEX = Regex("""\b(?:Leather|Kevlar|Shade|Dragonhide)\b""", RegexOption.IGNORE_CASE)
private val HEAVY_REGEX = Regex("""\b(?:Plate|Power|Chainmail)\b""", RegexOption.IGNORE_CASE)

/** 从 `detail.category` 或装备英文原名提取紧凑装备类型标签（单手/双手/法杖/盾牌/布甲/轻甲/重甲）。 */
fun formatCompactEquipCategory(
    category: String?,
    rawName: String,
    isZh: Boolean = true,
): String? {
    val cat = category?.trim().orEmpty()
    if (cat.isNotEmpty()) {
        return when {
            cat.contains("One-handed", ignoreCase = true) || cat.contains("1H", ignoreCase = true) ->
                if (isZh) "单手" else "1H"
            cat.contains("Two-handed", ignoreCase = true) || cat.contains("2H", ignoreCase = true) ->
                if (isZh) "双手" else "2H"
            cat.contains("Staff", ignoreCase = true) ->
                if (isZh) "法杖" else "Staff"
            cat.contains("Shield", ignoreCase = true) ->
                if (isZh) "盾牌" else "Shield"
            cat.contains("Cloth", ignoreCase = true) ->
                if (isZh) "布甲" else "Cloth"
            cat.contains("Light", ignoreCase = true) ->
                if (isZh) "轻甲" else "Light"
            cat.contains("Heavy", ignoreCase = true) ->
                if (isZh) "重甲" else "Heavy"
            else -> null
        }
    }
    val name = rawName.trim()
    if (name.isEmpty()) return null
    return when {
        STAFF_REGEX.containsMatchIn(name) -> if (isZh) "法杖" else "Staff"
        SHIELD_REGEX.containsMatchIn(name) -> if (isZh) "盾牌" else "Shield"
        TWO_HAND_REGEX.containsMatchIn(name) -> if (isZh) "双手" else "2H"
        ONE_HAND_REGEX.containsMatchIn(name) -> if (isZh) "单手" else "1H"
        CLOTH_REGEX.containsMatchIn(name) -> if (isZh) "布甲" else "Cloth"
        LIGHT_REGEX.containsMatchIn(name) -> if (isZh) "轻甲" else "Light"
        HEAVY_REGEX.containsMatchIn(name) -> if (isZh) "重甲" else "Heavy"
        else -> null
    }
}

/** 词缀语义配色（深/浅色主题自适应，与品质徽章互不干扰）。 */
@Composable
fun affixColorFor(category: AffixColorCategory): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (category) {
        AffixColorCategory.NEUTRAL -> MaterialTheme.colorScheme.onSurface
        AffixColorCategory.FIRE -> if (isDark) Color(0xFFFF7043) else Color(0xFFD84315)
        AffixColorCategory.COLD -> if (isDark) Color(0xFF4FC3F7) else Color(0xFF0277BD)
        AffixColorCategory.ELEC -> if (isDark) Color(0xFFFFD54F) else Color(0xFFE65100)
        AffixColorCategory.WIND -> if (isDark) Color(0xFF4DB6AC) else Color(0xFF00796B)
        AffixColorCategory.HOLY -> if (isDark) Color(0xFFFFE082) else Color(0xFFB28704)
        AffixColorCategory.DARK -> if (isDark) Color(0xFFB39DDB) else Color(0xFF5E35B1)
        AffixColorCategory.VOID_ARCANE -> if (isDark) Color(0xFFF06292) else Color(0xFFC2185B)
        AffixColorCategory.OFFENSE_PHYSICAL -> if (isDark) Color(0xFFEF5350) else Color(0xFFC62828)
        AffixColorCategory.DEFENSE_SHIELD -> if (isDark) Color(0xFF80CBC4) else Color(0xFF00695C)
        AffixColorCategory.CASTER_MAGIC -> if (isDark) Color(0xFF7986CB) else Color(0xFF283593)
        AffixColorCategory.LEECH_UTILITY -> if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)
    }
}

/**
 * 统一的装备名称组件：
 *  - 顶部徽章行：品质彩色徽章 + 等级/阶位徽章 + 优秀度评分徽章（如 `传奇 Lv.500 B(41.2%)`）
 *  - 主标题行：前缀词缀分色 + 基础材质/装备类型（标准正文色）+ 后缀词缀分色
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquipmentStyledName(
    rawName: String,
    quality: EquipmentQuality,
    language: String,
    levelOrTier: String? = null,
    tradeStatus: String? = null,
    detail: EquipmentDetail? = null,
    excellenceRating: EquipExcellenceRating? = null,
    nameStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = 2,
    showEnglishSubtitle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isZh = HvDictionary.isZh(language)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val affixDisplayMode = LocalEquipAffixDisplayMode.current
    val parts = remember(rawName, quality, language, affixDisplayMode) {
        EquipmentTextTranslator.parseStyledParts(rawName, quality, language, affixDisplayMode)
    }
    val resolvedLevelOrTier = levelOrTier ?: detail?.levelOrTier
    val resolvedTradeStatus = tradeStatus ?: detail?.tradeStatus
    val levelBadge = remember(resolvedLevelOrTier, resolvedTradeStatus, isZh) {
        formatCompactEquipLevel(resolvedLevelOrTier, resolvedTradeStatus, isZh)
    }
    val resolvedRating = remember(excellenceRating, detail) {
        excellenceRating ?: detail?.let { EquipmentStatScaler.computeExcellenceRating(it) }
    }
    val ratingBadgeText = remember(resolvedRating) {
        resolvedRating?.let { "${it.grade}(${String.format(Locale.US, "%.1f%%", it.scorePercent)})" }
    }
    val categoryBadge = remember(detail?.category, rawName, isZh) {
        formatCompactEquipCategory(detail?.category, rawName, isZh)
    }
    val ratingBadgeColor = when (resolvedRating?.tone) {
        StatHighlightTone.GOOD -> if (isDark) Color(0xFF66BB6A) else Color(0xFF2E7D32)
        StatHighlightTone.MID -> if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        StatHighlightTone.LOW -> if (isDark) Color(0xFFEF5350) else Color(0xFFC62828)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val prefixColor = affixColorFor(parts.prefixCategory)
    val suffixColor = affixColorFor(parts.suffixCategory)
    val coreColor = MaterialTheme.colorScheme.onSurface

    val annotatedName = remember(parts, prefixColor, suffixColor, coreColor) {
        buildAnnotatedString {
            if (parts.prefixText.isNotEmpty()) {
                withStyle(SpanStyle(color = prefixColor, fontWeight = FontWeight.SemiBold)) {
                    append(parts.prefixText)
                }
                append(" ")
            }
            withStyle(SpanStyle(color = coreColor, fontWeight = FontWeight.SemiBold)) {
                append(parts.coreText)
            }
            if (parts.suffixText.isNotEmpty()) {
                append(" ")
                withStyle(SpanStyle(color = suffixColor, fontWeight = FontWeight.SemiBold)) {
                    append(parts.suffixText)
                }
            }
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (parts.qualityLabel.isNotEmpty() || levelBadge != null || ratingBadgeText != null || categoryBadge != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (parts.qualityLabel.isNotEmpty() && parts.quality != EquipmentQuality.UNKNOWN) {
                        val qColor = parts.quality.color
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = qColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, qColor.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = parts.qualityLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = qColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (levelBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = levelBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (ratingBadgeText != null) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = ratingBadgeColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, ratingBadgeColor.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = ratingBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = ratingBadgeColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                if (categoryBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = categoryBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = annotatedName,
            style = nameStyle,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )

        if (showEnglishSubtitle && isZh && rawName.isNotBlank()) {
            Text(
                text = rawName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

package com.hentaiverse.app.feature.battle.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.rotation.rotateViewportWithDevice
import com.hentaiverse.app.core.ui.theme.HvColors
import com.hentaiverse.app.feature.battle.data.BattleDamage
import com.hentaiverse.app.feature.battle.data.BattleDamageKind
import com.hentaiverse.app.feature.battle.data.BattleHit
import com.hentaiverse.app.feature.battle.data.BattleLogEntry
import com.hentaiverse.app.feature.battle.data.BattleLogStyler
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattleLootKind
import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import com.hentaiverse.app.feature.battle.data.BattleOutcome
import com.hentaiverse.app.feature.battle.data.BattleSettlement
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

// 深色主题语义配色（用于收益正负、伤害承受/减免/抵抗区分）
private val SettlementGreenBg = Color(0xFF1B5E20).copy(alpha = 0.28f)
private val SettlementGreenText = Color(0xFF69F0AE)
private val SettlementRedBg = Color(0xFFB71C1C).copy(alpha = 0.28f)
private val SettlementRedText = Color(0xFFFF8A80)
private val SettlementPurpleBg = Color(0xFF4A148C).copy(alpha = 0.34f)
private val SettlementPurpleText = Color(0xFFCE93D8)
private val SettlementCyanText = Color(0xFF80DEEA)
private val SettlementAmberText = Color(0xFFFFD54F)

private data class SettlementItemBalanceRow(
    val rawName: String,
    val kind: BattleLootKind,
    val dropped: Long,
    val consumed: Long,
    val unitPrice: Double,
) {
    val net: Long get() = dropped - consumed
    val netValue: Double get() = net * unitPrice
}

/**
 * 判断一条结算条目是否真的像物品名。
 *
 * 战斗日志里含 "dropped [..]" / "gains the effect .." / "was hit for .." 之类的句子
 * 会被掉落/使用解析当成候选，这里把这类句子过滤掉，避免物品表出现英文长句。
 */
private fun looksLikeItemName(name: String): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.length > 40) return false
    if (trimmed.contains("[") || trimmed.contains("]")) return false
    val lower = trimmed.lowercase(Locale.ROOT)
    val sentenceMarkers = listOf(
        " dropped", " drops", " gains the", " has been", " partially ",
        " was hit", " hits for", " resists", " dodges", " parries",
        " you ", " your ", " the effect", " is now", " for ",
    )
    return sentenceMarkers.none { lower.contains(it) }
}

private enum class UsedSkillCategory {
    WEAPON_SKILL,
    SUPPORT_MAGIC,    OFFENSE_MAGIC,
    DEBUFF_MAGIC,
    MISC,
}

private val ORDERED_DAMAGE_TYPES = listOf(
    "fire", "cold", "wind", "elec", "holy", "dark",
    "crushing", "slashing", "piercing", "void",
)

private val ORDERED_HIT_OUTCOMES = listOf(
    BattleHit.Glance,
    BattleHit.Hit,
    BattleHit.Crit,
    BattleHit.Miss,
    BattleHit.Evade,
    BattleHit.Parry,
    BattleHit.Resist,
    BattleHit.Block,
    BattleHit.PartialParry,
    BattleHit.PartialResist,
    BattleHit.PartialBlock,
)

private val SUPPORT_SPELLS = setOf(
    "cure", "regen", "full-cure", "full cure", "protection", "haste",
    "shadow veil", "spark of life", "spirit shield", "heartseeker",
    "arcane focus", "absorb", "channeling",
)

private val DEBUFF_SPELLS = setOf(
    "drain", "weaken", "imperil", "blind", "silence", "magically net",
    "magnet", "mag.net", "mag. net", "slow", "sleep", "confuse", "immobilize",
)

private val OFFENSE_SPELLS = setOf(
    "fiery blast", "inferno", "flames of loki",
    "freeze", "blizzard", "fimbulvetr",
    "gale", "downburst", "njord's gale", "storm of njord", "storms of njord",
    "shockblast", "chain lightning", "chained lightning", "wrath of thor",
    "smite", "banishment", "paradise lost",
    "corruption", "disintegrate", "ragnarok",
    "orbital friendship cannon",
)

private fun classifyUsedSkill(rawName: String): UsedSkillCategory {
    val lower = rawName.trim().lowercase(Locale.ROOT)
    return when {
        lower in SUPPORT_SPELLS -> UsedSkillCategory.SUPPORT_MAGIC
        lower in DEBUFF_SPELLS -> UsedSkillCategory.DEBUFF_MAGIC
        lower in OFFENSE_SPELLS -> UsedSkillCategory.OFFENSE_MAGIC
        lower == "scan" || lower == "flee" ||
            lower.contains("cloak of the fallen") || lower.contains("riddle") -> UsedSkillCategory.MISC
        else -> UsedSkillCategory.WEAPON_SKILL
    }
}

/**
 * 独立全屏战斗结算界面：
 * 按「顶部总览 → 收益与收支明细 → 伤害与攻击结果矩阵 → 已使用分类 → 可选战斗日志」结构分区，
 * 采用深色主题语义配色（绿=正向收益/减免、红=消耗/承伤、紫=抵抗、装备品质沿用全局品质色）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BattleSettlementDialog(
    stats: BattleSettlement,
    itemPrices: Map<String, Double> = emptyMap(),
    onConfirm: () -> Unit,
    onDelete: (() -> Unit)? = null,
    forShareCapture: Boolean = false,
    captureModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.getDefault()
    val language = locale.language
    val numbers = remember(locale) {
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 3 }
    }
    var showLog by rememberSaveable { mutableStateOf(false) }

    // 装备掉落（按品质从高到低排序）
    val equipmentDrops = remember(stats.loot) {
        stats.loot.entries
            .filter { it.key.kind == BattleLootKind.Equipment }
            .sortedByDescending { EquipmentQuality.fromName(it.key.name).grade }
    }

    // 合并非装备掉落与战斗消耗品（排除战斗内免费宝石）生成「掉落 / 消耗 / 结余 / 单价 / 收益」明细表
    val itemBalanceRows = remember(stats.loot, stats.items, itemPrices) {
        val lowerPrices = itemPrices.entries.associate { (k, v) -> k.lowercase(Locale.ROOT) to v }
        val byLower = linkedMapOf<String, SettlementItemBalanceRow>()
        stats.loot.entries
            .filter { it.key.kind != BattleLootKind.Equipment }
            .filter { looksLikeItemName(it.key.name) }
            .forEach { (lootItem, count) ->
                val key = lootItem.name.lowercase(Locale.ROOT)
                val price = itemPrices[lootItem.name] ?: lowerPrices[key] ?: 0.0
                val prev = byLower[key]
                byLower[key] = SettlementItemBalanceRow(
                    rawName = prev?.rawName ?: lootItem.name,
                    kind = lootItem.kind,
                    dropped = (prev?.dropped ?: 0L) + count,
                    consumed = prev?.consumed ?: 0L,
                    unitPrice = if (price > 0.0) price else (prev?.unitPrice ?: 0.0),
                )
            }
        stats.items.forEach { (itemName, count) ->
            if (itemName.endsWith(" Gem", ignoreCase = true)) return@forEach
            if (!looksLikeItemName(itemName)) return@forEach
            val key = itemName.lowercase(Locale.ROOT)
            val price = itemPrices[itemName] ?: lowerPrices[key] ?: 0.0
            val prev = byLower[key]
            byLower[key] = SettlementItemBalanceRow(
                rawName = prev?.rawName ?: itemName,
                kind = prev?.kind ?: BattleLootKind.Consumable,
                dropped = prev?.dropped ?: 0L,
                consumed = (prev?.consumed ?: 0L) + count.toLong(),
                unitPrice = if (price > 0.0) price else (prev?.unitPrice ?: 0.0),
            )
        }
        byLower.values.sortedWith(
            compareBy<SettlementItemBalanceRow> { it.kind.ordinal }
                .thenByDescending { it.netValue }
                .thenBy { it.rawName },
        )
    }

    // 最终结算自动分解装备得到的材料收益明细（与战斗内掉落隔开展示）
    val salvageRows = remember(stats.salvageLoot, itemPrices) {
        val lowerPrices = itemPrices.entries.associate { (k, v) -> k.lowercase(Locale.ROOT) to v }
        val byLower = linkedMapOf<String, SettlementItemBalanceRow>()
        stats.salvageLoot.entries
            .filter { looksLikeItemName(it.key.name) }
            .forEach { (lootItem, count) ->
                val key = lootItem.name.lowercase(Locale.ROOT)
                val price = itemPrices[lootItem.name] ?: lowerPrices[key] ?: 0.0
                val prev = byLower[key]
                byLower[key] = SettlementItemBalanceRow(
                    rawName = prev?.rawName ?: lootItem.name,
                    kind = lootItem.kind,
                    dropped = (prev?.dropped ?: 0L) + count,
                    consumed = 0L,
                    unitPrice = if (price > 0.0) price else (prev?.unitPrice ?: 0.0),
                )
            }
        byLower.values.sortedWith(
            compareByDescending<SettlementItemBalanceRow> { it.netValue }
                .thenBy { it.rawName },
        )
    }

    val battleCredits = (stats.credits - stats.salvageCredits).coerceAtLeast(0L)
    val totalBattleItemNetValue = remember(itemBalanceRows) { itemBalanceRows.sumOf { it.netValue } }
    val totalSalvageItemValue = remember(salvageRows) { salvageRows.sumOf { it.netValue } }
    val battleDropSubtotal = battleCredits.toDouble() + totalBattleItemNetValue
    val salvageSubtotal = stats.salvageCredits.toDouble() + totalSalvageItemValue
    val hasSalvageSection = salvageRows.isNotEmpty() || stats.salvageCredits > 0L
    val finalNetProfit = battleDropSubtotal + salvageSubtotal

    // 伤害与攻击结果汇总
    val dealtPhys = stats.dealt[BattleDamageKind.Physical]
    val dealtMag = stats.dealt[BattleDamageKind.Magical]
    val dealtOther = stats.dealt[BattleDamageKind.Unclassified]
    val takenPhys = stats.taken[BattleDamageKind.Physical]
    val takenMag = stats.taken[BattleDamageKind.Magical]
    val takenOther = stats.taken[BattleDamageKind.Unclassified]

    val totalDealtPhys = dealtPhys?.total ?: 0L
    val totalDealtMag = dealtMag?.total ?: 0L
    val totalDealtAll = stats.dealt.values.sumOf { it.total }
    val totalTakenAll = stats.taken.values.sumOf { it.total }

    val outcomeAccent = when (stats.outcome) {
        BattleOutcome.Victory -> SettlementGreenText
        BattleOutcome.Defeat -> SettlementRedText
        BattleOutcome.Fled -> SettlementAmberText
        BattleOutcome.Unknown -> MaterialTheme.colorScheme.primary
    }
    val outcomeBg = when (stats.outcome) {
        BattleOutcome.Victory -> SettlementGreenBg
        BattleOutcome.Defeat -> SettlementRedBg
        BattleOutcome.Fled -> SettlementAmberText.copy(alpha = 0.22f)
        BattleOutcome.Unknown -> MaterialTheme.colorScheme.primaryContainer
    }

    if (!forShareCapture) {
        BackHandler(enabled = true) {
            onConfirm()
        }
    }

    // ── 1. 顶部战斗概览卡片（供屏幕显示与双列分享截图共用） ──────────────────
    val overviewSection: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stats.battleName?.let { translateBattleName(it, language) }
                            ?: stringResource(stats.outcome.label()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    stats.round?.let { r ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.settlement_round_values, r.current, r.total),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OverviewMetricChip(stringResource(R.string.settlement_turns), numbers.format(stats.turns))
                    OverviewMetricChip(stringResource(R.string.settlement_actions), numbers.format(stats.actions))
                    stats.elapsedMillis?.let { millis ->
                        val secs = millis / 1000
                        OverviewMetricChip(
                            stringResource(R.string.settlement_elapsed),
                            stringResource(R.string.settlement_elapsed_value, secs / 60, secs % 60),
                        )
                        if (millis > 0 && stats.turns > 0) {
                            OverviewMetricChip(
                                stringResource(R.string.settlement_speed),
                                String.format(locale, "%.2f/s", stats.turns * 1000.0 / millis),
                            )
                        }
                    }
                    stats.peakSpeed?.takeIf { it > 0.0 }?.let { peak ->
                        OverviewMetricChip(
                            stringResource(R.string.settlement_peak_speed),
                            String.format(locale, "%.2f/s", peak),
                            accent = SettlementCyanText,
                        )
                    }
                    if (stats.riddles > 0) {
                        OverviewMetricChip(
                            stringResource(R.string.settlement_riddle),
                            numbers.format(stats.riddles),
                            accent = SettlementAmberText,
                        )
                    }
                    if (stats.sparks > 0) {
                        OverviewMetricChip(
                            stringResource(R.string.settlement_spark),
                            numbers.format(stats.sparks),
                            accent = SettlementCyanText,
                        )
                    }
                }
            }
        }
    }

                // ── 2. 收益板块（经验 / 熟练度 / 信用点 / 装备 / 物品收支表） ──
                val rewardsSection: @Composable () -> Unit = {
                    SectionCard(
                        title = stringResource(R.string.settlement_rewards),
                        accent = SettlementAmberText,
                    ) {
                        // 经验
                        KeyValueBannerRow(
                            label = stringResource(R.string.battle_summary_exp),
                            value = numbers.format(stats.exp),
                            valueColor = SettlementCyanText,
                        )
                        // 熟练度
                        if (stats.proficiency.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Text(
                                text = stringResource(R.string.settlement_proficiency),
                                style = MaterialTheme.typography.labelMedium,
                                color = SettlementPurpleText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            stats.proficiency.forEach { (name, amount) ->
                                KeyValueBannerRow(
                                    label = proficiencyLabel(name),
                                    value = "+${numbers.format(amount)}",
                                    valueColor = SettlementPurpleText,
                                )
                            }
                        }
                        // 信用点（若有自动分解/出售 Credits，与战斗 Credits 分开展示）
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        if (stats.salvageCredits > 0L) {
                            KeyValueBannerRow(
                                label = stringResource(R.string.settlement_battle_credits),
                                value = HvDictionary.formatCredits(battleCredits),
                                valueColor = SettlementAmberText,
                            )
                        } else {
                            KeyValueBannerRow(
                                label = stringResource(R.string.battle_summary_credits),
                                value = HvDictionary.formatCredits(stats.credits),
                                valueColor = SettlementAmberText,
                            )
                        }

                        // 装备掉落（沿用全应用品质配色）
                        if (equipmentDrops.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Text(
                                text = "${stringResource(R.string.character_tab_equipment)} (${equipmentDrops.sumOf { it.value }})",
                                style = MaterialTheme.typography.labelMedium,
                                color = SettlementAmberText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                equipmentDrops.forEach { (lootItem, count) ->
                                    val quality = EquipmentQuality.fromName(lootItem.name)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = quality.color.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                EquipmentStyledName(
                                                    rawName = lootItem.name,
                                                    quality = quality,
                                                    language = language,
                                                    nameStyle = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                )
                                            }
                                            if (count > 1L) {
                                                Text(
                                                    text = "×$count",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = quality.color,
                                                    modifier = Modifier.padding(start = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 战斗掉落与消耗明细表（名称 | 掉落 | 消耗 | 结余 | 单价 | 收益）
                        if (itemBalanceRows.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            if (hasSalvageSection) {
                                Text(
                                    text = stringResource(R.string.settlement_battle_drops_header),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SettlementCyanText,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                TableCell(stringResource(R.string.settlement_col_name), 2.1f, TextAlign.Start, bold = true)
                                TableCell(stringResource(R.string.settlement_col_drop), 0.7f, TextAlign.End, bold = true)
                                TableCell(stringResource(R.string.settlement_col_used), 0.7f, TextAlign.End, bold = true)
                                TableCell(stringResource(R.string.settlement_col_net), 0.75f, TextAlign.End, bold = true)
                                TableCell(stringResource(R.string.settlement_col_price), 0.85f, TextAlign.End, bold = true)
                                TableCell(stringResource(R.string.settlement_col_value), 1.0f, TextAlign.End, bold = true)
                            }
                            Spacer(Modifier.height(2.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                itemBalanceRows.forEach { row ->
                                    val rowBg = when {
                                        row.net > 0L -> SettlementGreenBg
                                        row.net < 0L -> SettlementRedBg
                                        else -> Color.Transparent
                                    }
                                    val netColor = when {
                                        row.net > 0L -> SettlementGreenText
                                        row.net < 0L -> SettlementRedText
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(rowBg)
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TableCell(
                                            BattleNameTranslator.displayLoot(row.rawName, language),
                                            weight = 2.1f,
                                            align = TextAlign.Start,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        TableCell(
                                            if (row.dropped > 0L) numbers.format(row.dropped) else "0",
                                            weight = 0.7f,
                                            align = TextAlign.End,
                                        )
                                        TableCell(
                                            if (row.consumed > 0L) numbers.format(row.consumed) else "0",
                                            weight = 0.7f,
                                            align = TextAlign.End,
                                        )
                                        TableCell(
                                            text = if (row.net > 0L) "+${numbers.format(row.net)}" else numbers.format(row.net),
                                            weight = 0.75f,
                                            align = TextAlign.End,
                                            color = netColor,
                                            bold = row.net != 0L,
                                        )
                                        TableCell(
                                            text = if (row.unitPrice > 0.0) formatCompactCredits(row.unitPrice) else "—",
                                            weight = 0.85f,
                                            align = TextAlign.End,
                                        )
                                        TableCell(
                                            text = if (row.unitPrice > 0.0) formatSignedCredits(row.netValue) else "—",
                                            weight = 1.0f,
                                            align = TextAlign.End,
                                            color = if (row.unitPrice > 0.0) netColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            bold = row.unitPrice > 0.0 && row.net != 0L,
                                        )
                                    }
                                }
                            }
                            if (hasSalvageSection) {
                                Spacer(Modifier.height(4.dp))
                                KeyValueBannerRow(
                                    label = stringResource(R.string.settlement_subtotal_battle),
                                    value = "${formatSignedCredits(battleDropSubtotal)} C",
                                    valueColor = if (battleDropSubtotal >= 0.0) SettlementGreenText else SettlementRedText,
                                )
                            }
                        }

                        // 装备自动分解 / 出售收益（与战斗掉落隔开独立统计）
                        if (hasSalvageSection) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Text(
                                text = stringResource(R.string.settlement_salvage_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = SettlementAmberText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (stats.salvageCredits > 0L) {
                                KeyValueBannerRow(
                                    label = stringResource(R.string.settlement_salvage_credits),
                                    value = HvDictionary.formatCredits(stats.salvageCredits),
                                    valueColor = SettlementAmberText,
                                )
                                if (salvageRows.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                            if (salvageRows.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    TableCell(stringResource(R.string.settlement_col_name), 2.4f, TextAlign.Start, bold = true)
                                    TableCell(stringResource(R.string.settlement_col_drop), 0.8f, TextAlign.End, bold = true)
                                    TableCell(stringResource(R.string.settlement_col_price), 0.9f, TextAlign.End, bold = true)
                                    TableCell(stringResource(R.string.settlement_col_value), 1.1f, TextAlign.End, bold = true)
                                }
                                Spacer(Modifier.height(2.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    salvageRows.forEach { row ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(SettlementGreenBg)
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            TableCell(
                                                BattleNameTranslator.displayLoot(row.rawName, language),
                                                weight = 2.4f,
                                                align = TextAlign.Start,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            TableCell(
                                                "+${numbers.format(row.dropped)}",
                                                weight = 0.8f,
                                                align = TextAlign.End,
                                                color = SettlementGreenText,
                                                bold = true,
                                            )
                                            TableCell(
                                                text = if (row.unitPrice > 0.0) formatCompactCredits(row.unitPrice) else "—",
                                                weight = 0.9f,
                                                align = TextAlign.End,
                                            )
                                            TableCell(
                                                text = if (row.unitPrice > 0.0) formatSignedCredits(row.netValue) else "—",
                                                weight = 1.1f,
                                                align = TextAlign.End,
                                                color = if (row.unitPrice > 0.0) SettlementGreenText else MaterialTheme.colorScheme.onSurfaceVariant,
                                                bold = row.unitPrice > 0.0,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            KeyValueBannerRow(
                                label = stringResource(R.string.settlement_subtotal_salvage),
                                value = "${formatSignedCredits(salvageSubtotal)} C",
                                valueColor = SettlementAmberText,
                            )
                        }

                        // 最终收益汇总栏
                        if (totalBattleItemNetValue != 0.0 || totalSalvageItemValue != 0.0 || stats.credits > 0L) {
                            Spacer(Modifier.height(6.dp))
                            val profitPositive = finalNetProfit >= 0.0
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (profitPositive) SettlementGreenBg else SettlementRedBg,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settlement_final_profit),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (profitPositive) SettlementGreenText else SettlementRedText,
                                    )
                                    Text(
                                        text = "${formatSignedCredits(finalNetProfit)} C",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (profitPositive) SettlementGreenText else SettlementRedText,
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 3. 造成的伤害 / 受到的伤害矩阵 ──────────────────────────
                val damageSection: @Composable () -> Unit = {
                    SectionCard(
                        title = "${stringResource(R.string.settlement_damage_dealt)} / ${stringResource(R.string.settlement_damage_taken)}",
                        accent = SettlementRedText,
                    ) {
                        // 表头
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            TableCell(stringResource(R.string.settlement_col_type), 1.15f, TextAlign.Start, bold = true)
                            TableCell(stringResource(R.string.settlement_col_dealt_phys), 1.0f, TextAlign.End, bold = true)
                            TableCell(stringResource(R.string.settlement_col_dealt_mag), 1.0f, TextAlign.End, bold = true)
                            TableCell(stringResource(R.string.settlement_col_dealt_total), 1.05f, TextAlign.End, bold = true)
                            TableCell(stringResource(R.string.settlement_col_taken_total), 1.0f, TextAlign.End, bold = true)
                        }
                        Spacer(Modifier.height(2.dp))

                        val activeDamageTypes = ORDERED_DAMAGE_TYPES.filter { t ->
                            (dealtPhys?.byType?.get(t) ?: 0L) > 0L ||
                                (dealtMag?.byType?.get(t) ?: 0L) > 0L ||
                                (dealtOther?.byType?.get(t) ?: 0L) > 0L ||
                                (takenPhys?.byType?.get(t) ?: 0L) > 0L ||
                                (takenMag?.byType?.get(t) ?: 0L) > 0L ||
                                (takenOther?.byType?.get(t) ?: 0L) > 0L
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            activeDamageTypes.forEach { dmgType ->
                                val dPhys = dealtPhys?.byType?.get(dmgType) ?: 0L
                                val dMag = dealtMag?.byType?.get(dmgType) ?: 0L
                                val dTot = dPhys + dMag + (dealtOther?.byType?.get(dmgType) ?: 0L)
                                val tTot = (takenPhys?.byType?.get(dmgType) ?: 0L) +
                                    (takenMag?.byType?.get(dmgType) ?: 0L) +
                                    (takenOther?.byType?.get(dmgType) ?: 0L)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TableCell(damageTypeLabel(dmgType), 1.15f, TextAlign.Start, color = MaterialTheme.colorScheme.onSurface)
                                    TableCell(if (dPhys > 0L) numbers.format(dPhys) else "", 1.0f, TextAlign.End)
                                    TableCell(if (dMag > 0L) numbers.format(dMag) else "", 1.0f, TextAlign.End)
                                    TableCell(if (dTot > 0L) numbers.format(dTot) else "", 1.05f, TextAlign.End, color = SettlementCyanText, bold = dTot > 0L)
                                    TableCell(
                                        text = if (tTot > 0L) numbers.format(tTot) else "",
                                        weight = 1.0f,
                                        align = TextAlign.End,
                                        color = if (tTot > 0L) SettlementRedText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        bold = tTot > 0L,
                                    )
                                }
                            }
                            // 额外伤害
                            val extraPhys = dealtPhys?.extra ?: 0L
                            val extraMag = dealtMag?.extra ?: 0L
                            val extraDealt = stats.dealt.values.sumOf { it.extra }
                            val extraTaken = stats.taken.values.sumOf { it.extra }
                            if (extraDealt > 0L || extraTaken > 0L) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    TableCell(stringResource(R.string.settlement_extra_damage), 1.15f, TextAlign.Start, color = MaterialTheme.colorScheme.onSurface)
                                    TableCell(if (extraPhys > 0L) numbers.format(extraPhys) else "", 1.0f, TextAlign.End)
                                    TableCell(if (extraMag > 0L) numbers.format(extraMag) else "", 1.0f, TextAlign.End)
                                    TableCell(if (extraDealt > 0L) numbers.format(extraDealt) else "", 1.05f, TextAlign.End, color = SettlementCyanText)
                                    TableCell(if (extraTaken > 0L) numbers.format(extraTaken) else "", 1.0f, TextAlign.End, color = SettlementRedText)
                                }
                            }
                            // 总伤害汇总行
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                TableCell(stringResource(R.string.settlement_total), 1.15f, TextAlign.Start, color = MaterialTheme.colorScheme.onSurface, bold = true)
                                TableCell(if (totalDealtPhys > 0L) numbers.format(totalDealtPhys) else "0", 1.0f, TextAlign.End, bold = true)
                                TableCell(if (totalDealtMag > 0L) numbers.format(totalDealtMag) else "0", 1.0f, TextAlign.End, bold = true)
                                TableCell(numbers.format(totalDealtAll), 1.05f, TextAlign.End, color = SettlementCyanText, bold = true)
                                TableCell(numbers.format(totalTakenAll), 1.0f, TextAlign.End, color = SettlementRedText, bold = true)
                            }
                        }

                        if (stats.spiritShield > 0L) {
                            Spacer(Modifier.height(4.dp))
                            KeyValueBannerRow(
                                label = stringResource(R.string.settlement_spirit_absorbed),
                                value = numbers.format(stats.spiritShield),
                                valueColor = SettlementPurpleText,
                            )
                        }

                        // 攻击结果明细（擦伤/命中/暴击/闪避/招架/抵抗/格挡）
                        val activeOutcomes = ORDERED_HIT_OUTCOMES.filter { h ->
                            stats.dealt.values.sumOf { it.outcomes[h] ?: 0 } > 0 ||
                                stats.taken.values.sumOf { it.outcomes[h] ?: 0 } > 0
                        }
                        if (activeOutcomes.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                activeOutcomes.forEach { hit ->
                                    val dPhys = dealtPhys?.outcomes?.get(hit) ?: 0
                                    val dMag = dealtMag?.outcomes?.get(hit) ?: 0
                                    val dTot = stats.dealt.values.sumOf { it.outcomes[hit] ?: 0 }
                                    val tTot = stats.taken.values.sumOf { it.outcomes[hit] ?: 0 }

                                    val takenBg = when {
                                        tTot <= 0 -> Color.Transparent
                                        hit == BattleHit.Glance || hit == BattleHit.Hit || hit == BattleHit.Crit -> SettlementRedBg
                                        hit == BattleHit.Resist || hit == BattleHit.PartialResist -> SettlementPurpleBg
                                        else -> SettlementGreenBg
                                    }
                                    val takenColor = when {
                                        tTot <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                        hit == BattleHit.Glance || hit == BattleHit.Hit || hit == BattleHit.Crit -> SettlementRedText
                                        hit == BattleHit.Resist || hit == BattleHit.PartialResist -> SettlementPurpleText
                                        else -> SettlementGreenText
                                    }
                                    val dealtResistBg = if (dMag > 0 && (hit == BattleHit.Resist || hit == BattleHit.PartialResist)) {
                                        SettlementPurpleBg
                                    } else {
                                        Color.Transparent
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TableCell(stringResource(hit.label()), 1.15f, TextAlign.Start, color = MaterialTheme.colorScheme.onSurface)
                                        TableCell(if (dPhys > 0) numbers.format(dPhys) else "", 1.0f, TextAlign.End)
                                        Box(
                                            modifier = Modifier
                                                .weight(1.0f)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(dealtResistBg)
                                                .padding(horizontal = 2.dp),
                                            contentAlignment = Alignment.CenterEnd,
                                        ) {
                                            Text(
                                                text = if (dMag > 0) numbers.format(dMag) else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dealtResistBg != Color.Transparent) SettlementPurpleText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        TableCell(if (dTot > 0) numbers.format(dTot) else "", 1.05f, TextAlign.End)
                                        Box(
                                            modifier = Modifier
                                                .weight(1.0f)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(takenBg)
                                                .padding(horizontal = 3.dp, vertical = 1.dp),
                                            contentAlignment = Alignment.CenterEnd,
                                        ) {
                                            Text(
                                                text = if (tTot > 0) numbers.format(tTot) else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (tTot > 0) FontWeight.SemiBold else FontWeight.Normal,
                                                color = takenColor,
                                            )
                                        }
                                    }
                                }
                                val totalDealtOutcomes = stats.dealt.values.sumOf { it.outcomes.values.sum() }
                                val totalTakenOutcomes = stats.taken.values.sumOf { it.outcomes.values.sum() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                ) {
                                    TableCell(stringResource(R.string.settlement_hit_total), 1.15f, TextAlign.Start, bold = true, color = MaterialTheme.colorScheme.onSurface)
                                    TableCell(numbers.format(dealtPhys?.outcomes?.values?.sum() ?: 0), 1.0f, TextAlign.End, bold = true)
                                    TableCell(numbers.format(dealtMag?.outcomes?.values?.sum() ?: 0), 1.0f, TextAlign.End, bold = true)
                                    TableCell(numbers.format(totalDealtOutcomes), 1.05f, TextAlign.End, bold = true)
                                    TableCell(numbers.format(totalTakenOutcomes), 1.0f, TextAlign.End, bold = true)
                                }
                            }
                        }

                        // 暴击叠加层数 + 减益抵抗
                        if (stats.critStacks.isNotEmpty() || stats.debuffResists.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (stats.critStacks.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                stringResource(R.string.settlement_crit_stack),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SettlementAmberText,
                                            )
                                            stats.critStacks.toSortedMap().forEach { (stack, cnt) ->
                                                KeyValueBannerRow("${stack}x", numbers.format(cnt), MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                                if (stats.debuffResists.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                stringResource(R.string.settlement_debuff_resist),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SettlementPurpleText,
                                            )
                                            stats.debuffResists.toSortedMap().forEach { (tier, cnt) ->
                                                val label = if (tier == 1) "1–2" else tier.toString()
                                                KeyValueBannerRow(label, numbers.format(cnt), MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 4. 已使用（行动 / 物品 / 技能 / 辅助法术 / 伤害法术 / 减益法术 / 杂项） ──
                val hasUsed = stats.basicActions.isNotEmpty() || stats.items.isNotEmpty() || stats.skills.isNotEmpty()
                val usedSection: @Composable () -> Unit = {
                    val groupedSkills = remember(stats.skills) {
                        stats.skills.entries.groupBy { classifyUsedSkill(it.key) }
                    }
                    SectionCard(
                        title = stringResource(R.string.settlement_used_section),
                        accent = SettlementCyanText,
                    ) {
                        if (stats.basicActions.isNotEmpty()) {
                            val parts = stats.basicActions.entries.map { (k, v) ->
                                    "${stringResource(basicActionLabel(k))}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_actions), parts.joinToString("，"), SettlementAmberText)
                            }
                            if (stats.items.isNotEmpty()) {
                                val text = stats.items.entries.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displayItem(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_items), text, SettlementGreenText)
                            }
                            groupedSkills[UsedSkillCategory.WEAPON_SKILL]?.takeIf { it.isNotEmpty() }?.let { list ->
                                val text = list.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displaySkill(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_skills), text, SettlementRedText)
                            }
                            groupedSkills[UsedSkillCategory.SUPPORT_MAGIC]?.takeIf { it.isNotEmpty() }?.let { list ->
                                val text = list.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displaySkill(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_support), text, SettlementCyanText)
                            }
                            groupedSkills[UsedSkillCategory.OFFENSE_MAGIC]?.takeIf { it.isNotEmpty() }?.let { list ->
                                val text = list.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displaySkill(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_offense), text, SettlementAmberText)
                            }
                            groupedSkills[UsedSkillCategory.DEBUFF_MAGIC]?.takeIf { it.isNotEmpty() }?.let { list ->
                                val text = list.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displaySkill(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_debuff), text, SettlementPurpleText)
                            }
                            groupedSkills[UsedSkillCategory.MISC]?.takeIf { it.isNotEmpty() }?.let { list ->
                                val text = list.joinToString("，") { (k, v) ->
                                    "${BattleNameTranslator.displaySkill(k, language)}: ${numbers.format(v)}"
                                }
                                UsedCategoryRow(stringResource(R.string.settlement_used_misc), text, MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

    // 分享截图模式：直接按横屏两列布局离屏渲染原版战后结算界面，100% 一致
    if (forShareCapture) {
        Surface(
            modifier = captureModifier,
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.battle_summary_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = outcomeBg,
                        ) {
                            Text(
                                text = stringResource(stats.outcome.label()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = outcomeAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = "HentaiverseAPP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                overviewSection()
                // 自适应平衡左右两列高度：奖励/掉落条目较少时把「已使用」放到右列，避免左长右空
                val rewardsWeight = equipmentDrops.size + itemBalanceRows.size + stats.proficiency.size
                val putUsedOnRight = rewardsWeight <= 10
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        damageSection()
                        if (hasUsed && !putUsedOnRight) usedSection()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rewardsSection()
                        if (hasUsed && putUsedOnRight) usedSection()
                    }
                }
            }
        }
        return
    }

    // 直接作为全屏覆盖层绘制在主窗口内（避免 Android Dialog 独立窗口导致底栏按钮被系统栏挤出屏幕）
    // 横握时通过 rotateViewportWithDevice 旋转为宽屏视口，并采用经典双列布局（左：伤害+已使用 / 右：收益与掉落）
    val isLandscape = LocalIsLandscape.current
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f)
            .rotateViewportWithDevice(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            TopAppBar(
                expandedHeight = 48.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.battle_summary_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = outcomeBg,
                        ) {
                            Text(
                                text = stringResource(stats.outcome.label()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = outcomeAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                },
                actions = {
                    val shareTitle = stringResource(R.string.battle_history_share_image)
                    val exportTitle = stringResource(R.string.battle_history_export_log)
                    IconButton(
                        onClick = {
                            BattleReportShareHelper.shareSettlementImage(
                                context = context,
                                stats = stats,
                                itemPrices = itemPrices,
                                colorScheme = colorScheme,
                                typography = typography,
                                chooserTitle = shareTitle,
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = shareTitle, modifier = Modifier.size(20.dp))
                    }
                    if (stats.lines.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                BattleReportShareHelper.shareRawLog(
                                    context = context,
                                    stats = stats,
                                    chooserTitle = exportTitle,
                                )
                            },
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = exportTitle, modifier = Modifier.size(20.dp))
                        }
                        TextButton(onClick = { showLog = !showLog }) {
                            Text(
                                stringResource(
                                    if (showLog) R.string.settlement_hide_log else R.string.settlement_show_log,
                                ),
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { overviewSection() }

                if (isLandscape) {
                    item(key = "settlement_two_columns") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                damageSection()
                                if (hasUsed) usedSection()
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rewardsSection()
                            }
                        }
                    }
                } else {
                    item { rewardsSection() }
                    item { damageSection() }
                    if (hasUsed) {
                        item { usedSection() }
                    }
                }

                // ── 5. 可选完整战斗日志 ─────────────────────────────────────
                if (stats.lines.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.battle_summary_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                } else if (showLog) {
                    val settlementMonsterNames = BattleLogStyler.extractMonsterNames(
                        stats.lines.map { BattleLogEntry(it.text) },
                    )
                    item {
                        Text(
                            text = stringResource(R.string.battle_log_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(stats.lines) { line ->
                        val isDark = MaterialTheme.colorScheme.background.red < 0.5f
                        val display = BattleLogTranslator.displayText(line.text, language, settlementMonsterNames)
                        val annotated = BattleLogStyler.buildAnnotatedLog(
                            raw = line.text,
                            displayText = display,
                            isDark = isDark,
                            knownMonsterNames = settlementMonsterNames,
                        )
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 1.dp),
                        )
                    }
                }
            }

            HorizontalDivider()
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.common_ok),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun translateBattleName(raw: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return raw
    val trimmed = raw.trim()
    return when {
        trimmed.equals("random encounter", ignoreCase = true) -> "随机遭遇战"
        trimmed.equals("the arena", ignoreCase = true) || trimmed.equals("arena", ignoreCase = true) -> "竞技场"
        trimmed.equals("ring of blood", ignoreCase = true) -> "浴血擂台"
        trimmed.equals("grindfest", ignoreCase = true) -> "压榨界"
        trimmed.equals("the tower", ignoreCase = true) || trimmed.equals("tower", ignoreCase = true) -> "塔楼"
        trimmed.equals("item world", ignoreCase = true) -> "道具界"
        else -> BattleLogTranslator.displayText(trimmed, language)
    }
}

@Composable
private fun SectionCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun OverviewMetricChip(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun KeyValueBannerRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TableCell(
    text: String,
    weight: Float,
    align: TextAlign,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    bold: Boolean = false,
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        textAlign = align,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun UsedCategoryRow(
    category: String,
    detail: String,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = accent.copy(alpha = 0.16f),
            modifier = Modifier.width(68.dp),
        ) {
            Text(
                text = category,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                maxLines = 1,
            )
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatCompactCredits(value: Double): String {
    val abs = kotlin.math.abs(value)
    return when {
        abs >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", value / 1_000_000.0)
        abs >= 10_000.0 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        abs >= 100.0 -> NumberFormat.getIntegerInstance(Locale.US).format(value.roundToLong())
        else -> String.format(Locale.US, "%.1f", value)
    }
}

private fun formatSignedCredits(value: Double): String {
    val formatted = formatCompactCredits(kotlin.math.abs(value))
    return when {
        value > 0.0 -> "+$formatted"
        value < 0.0 -> "-$formatted"
        else -> "0"
    }
}

private fun BattleOutcome.label() = when (this) {
    BattleOutcome.Victory -> R.string.settlement_victory
    BattleOutcome.Defeat -> R.string.settlement_defeat
    BattleOutcome.Fled -> R.string.settlement_fled
    BattleOutcome.Unknown -> R.string.settlement_unknown_outcome
}

private fun BattleHit.label() = when (this) {
    BattleHit.Glance -> R.string.settlement_glance
    BattleHit.Hit -> R.string.settlement_hit
    BattleHit.Crit -> R.string.settlement_crit
    BattleHit.Miss -> R.string.settlement_miss
    BattleHit.Evade -> R.string.stat_evade
    BattleHit.Parry -> R.string.stat_parry
    BattleHit.Resist -> R.string.stat_resist
    BattleHit.Block -> R.string.stat_block
    BattleHit.PartialParry -> R.string.settlement_partial_parry
    BattleHit.PartialResist -> R.string.settlement_partial_resist
    BattleHit.PartialBlock -> R.string.settlement_partial_block
}

private fun basicActionLabel(key: String) = when (key) {
    "attack" -> R.string.battle_action_attack
    "spirit" -> R.string.battle_action_spirit
    "defend" -> R.string.battle_action_defend
    "focus" -> R.string.battle_action_focus
    else -> R.string.settlement_counter
}

@Composable
private fun damageTypeLabel(type: String): String = when (type) {
    "fire" -> stringResource(R.string.stat_fire)
    "cold" -> stringResource(R.string.stat_cold)
    "wind" -> stringResource(R.string.stat_wind)
    "elec" -> stringResource(R.string.stat_elec)
    "holy" -> stringResource(R.string.stat_holy)
    "dark" -> stringResource(R.string.stat_dark)
    "crushing" -> stringResource(R.string.stat_crushing)
    "slashing" -> stringResource(R.string.stat_slashing)
    "piercing" -> stringResource(R.string.settlement_piercing)
    "void" -> stringResource(R.string.settlement_void)
    else -> type
}

@Composable
private fun proficiencyLabel(name: String): String = when (name) {
    "one-handed weapon" -> stringResource(R.string.armory_type_onehanded)
    "two-handed weapon" -> stringResource(R.string.armory_type_twohanded)
    "dual wielding", "dual-wielding" -> stringResource(R.string.proficiency_dual_wield)
    "staff" -> stringResource(R.string.proficiency_staff)
    "cloth armor" -> stringResource(R.string.armory_type_cloth)
    "light armor" -> stringResource(R.string.armory_type_light)
    "heavy armor" -> stringResource(R.string.armory_type_heavy)
    "elemental magic" -> stringResource(R.string.proficiency_elemental)
    "divine magic" -> stringResource(R.string.stat_holy)
    "forbidden magic" -> stringResource(R.string.proficiency_forbidden)
    "supportive magic" -> stringResource(R.string.proficiency_supportive)
    "deprecating magic" -> stringResource(R.string.proficiency_deprecating)
    else -> name
}

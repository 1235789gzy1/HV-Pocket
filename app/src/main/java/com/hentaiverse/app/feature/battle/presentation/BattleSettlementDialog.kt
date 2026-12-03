package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleDamage
import com.hentaiverse.app.feature.battle.data.BattleDamageKind
import com.hentaiverse.app.feature.battle.data.BattleHit
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattleLootKind
import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import com.hentaiverse.app.feature.battle.data.BattleOutcome
import com.hentaiverse.app.feature.battle.data.BattleSettlement
import java.text.NumberFormat

@Composable
internal fun BattleSettlementDialog(
    stats: BattleSettlement,
    itemPrices: Map<String, Double> = emptyMap(),
    onConfirm: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0]
    val numbers = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 3 }
    val estimatedLootValue = stats.loot.entries.sumOf { (lootItem, count) ->
        (itemPrices[lootItem.name]?.takeIf { it > 0.0 } ?: 0.0) * count
    }
    var showLog by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.battle_summary_title)) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = (configuration.screenHeightDp * 0.60f).dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Text(stringResource(stats.outcome.label()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    stats.battleName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    stats.round?.let { SettlementRow(stringResource(R.string.settlement_round), stringResource(R.string.settlement_round_values, it.current, it.total)) }
                    SettlementRow(stringResource(R.string.settlement_actions), numbers.format(stats.actions))
                    SettlementRow(stringResource(R.string.settlement_turns), numbers.format(stats.turns))
                    stats.elapsedMillis?.let { millis ->
                        val seconds = millis / 1000
                        SettlementRow(stringResource(R.string.settlement_elapsed), stringResource(R.string.settlement_elapsed_value, seconds / 60, seconds % 60))
                        if (millis > 0 && stats.turns > 0) {
                            SettlementRow(stringResource(R.string.settlement_speed), numbers.format(stats.turns * 1000.0 / millis))
                        }
                    }
                    if (stats.riddles > 0) SettlementRow(stringResource(R.string.settlement_riddle), numbers.format(stats.riddles))
                    if (stats.sparks > 0) SettlementRow(stringResource(R.string.settlement_spark), numbers.format(stats.sparks))
                }
                item {
                    SettlementHeading(stringResource(R.string.settlement_damage_dealt))
                    DamageBreakdown(stats.dealt, numbers)
                    SettlementHeading(stringResource(R.string.settlement_damage_taken))
                    DamageBreakdown(stats.taken, numbers)
                    if (stats.spiritShield > 0) SettlementRow(stringResource(R.string.settlement_spirit_absorbed), numbers.format(stats.spiritShield))
                    if (stats.critStacks.isNotEmpty()) {
                        SettlementRow(stringResource(R.string.settlement_crit_stack), stats.critStacks.toSortedMap().entries.joinToString(" · ") { "${it.key}×: ${numbers.format(it.value)}" })
                    }
                    if (stats.debuffResists.isNotEmpty()) {
                        SettlementRow(stringResource(R.string.settlement_debuff_resist), stats.debuffResists.toSortedMap().entries.joinToString(" · ") { "${if (it.key == 1) "1–2" else it.key}: ${numbers.format(it.value)}" })
                    }
                }
                if (stats.basicActions.isNotEmpty()) item {
                    SettlementHeading(stringResource(R.string.settlement_actions_used))
                    stats.basicActions.forEach { (key, count) ->
                        SettlementRow(stringResource(basicActionLabel(key)), numbers.format(count))
                    }
                }
                if (stats.skills.isNotEmpty()) item {
                    SettlementHeading(stringResource(R.string.battle_action_skill))
                    stats.skills.forEach { (name, count) -> SettlementRow(BattleNameTranslator.displaySkill(name, locale.language), numbers.format(count)) }
                }
                if (stats.items.isNotEmpty()) item {
                    SettlementHeading(stringResource(R.string.battle_action_items))
                    stats.items.forEach { (name, count) -> SettlementRow(BattleNameTranslator.displayItem(name, locale.language), numbers.format(count)) }
                }
                item {
                    SettlementHeading(stringResource(R.string.settlement_rewards))
                    SettlementRow(stringResource(R.string.battle_summary_exp), numbers.format(stats.exp))
                    SettlementRow(stringResource(R.string.battle_summary_credits), HvDictionary.formatCredits(stats.credits))
                    if (estimatedLootValue > 0.0) {
                        SettlementRow(
                            stringResource(R.string.dict_settlement_loot_value),
                            HvDictionary.formatCredits(estimatedLootValue),
                        )
                        SettlementRow(
                            stringResource(R.string.dict_settlement_total_gain),
                            HvDictionary.formatCredits(stats.credits.toDouble() + estimatedLootValue),
                        )
                    }
                }
                if (stats.proficiency.isNotEmpty()) item {
                    SettlementHeading(stringResource(R.string.settlement_proficiency))
                    stats.proficiency.forEach { (name, amount) -> SettlementRow(proficiencyLabel(name), numbers.format(amount)) }
                }
                stats.loot.entries.groupBy { it.key.kind }.toSortedMap().forEach { (kind, entries) ->
                    item { SettlementHeading(stringResource(kind.label())) }
                    items(entries) { (item, count) ->
                        val unitPrice = itemPrices[item.name]?.takeIf { it > 0.0 }
                        val valueText = if (unitPrice != null) {
                            stringResource(
                                R.string.dict_loot_count_value,
                                numbers.format(count),
                                HvDictionary.formatCredits(unitPrice * count),
                            )
                        } else {
                            numbers.format(count)
                        }
                        SettlementRow(
                            BattleNameTranslator.displayLoot(item.name, locale.language),
                            valueText,
                        )
                    }
                }
                if (stats.lines.isEmpty()) item { Text(stringResource(R.string.battle_summary_empty), style = MaterialTheme.typography.bodySmall) }
                if (showLog) {
                    items(stats.lines) { line ->
                        Text(
                            BattleLogTranslator.displayText(line.text, locale.language),
                            modifier = Modifier.padding(vertical = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_ok)) } },
        dismissButton = if (stats.lines.isEmpty()) null else ({
            TextButton(onClick = { showLog = !showLog }) {
                Text(stringResource(if (showLog) R.string.settlement_hide_log else R.string.settlement_show_log))
            }
        }),
    )
}

@Composable
private fun SettlementRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(value, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SettlementHeading(text: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        HorizontalDivider()
        Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun DamageBreakdown(groups: Map<BattleDamageKind, BattleDamage>, numbers: NumberFormat) {
    SettlementRow(stringResource(R.string.settlement_total), numbers.format(groups.values.sumOf { it.total }))
    groups.toSortedMap().forEach { (kind, tally) ->
        SettlementRow(stringResource(kind.label()), numbers.format(tally.total))
        tally.byType.toSortedMap().forEach { (type, amount) -> SettlementRow(damageTypeLabel(type), numbers.format(amount)) }
        if (tally.extra > 0) SettlementRow(stringResource(R.string.settlement_extra_damage), numbers.format(tally.extra))
        if (tally.outcomes.isNotEmpty()) {
            tally.outcomes.toSortedMap().forEach { (result, count) -> SettlementRow(stringResource(result.label()), numbers.format(count)) }
        }
    }
}

private fun BattleOutcome.label() = when (this) {
    BattleOutcome.Victory -> R.string.settlement_victory
    BattleOutcome.Defeat -> R.string.settlement_defeat
    BattleOutcome.Fled -> R.string.settlement_fled
    BattleOutcome.Unknown -> R.string.settlement_unknown_outcome
}

private fun BattleDamageKind.label() = when (this) {
    BattleDamageKind.Physical -> R.string.stat_physical
    BattleDamageKind.Magical -> R.string.stat_magical
    BattleDamageKind.Unclassified -> R.string.settlement_unclassified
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

private fun BattleLootKind.label() = when (this) {
    BattleLootKind.Equipment -> R.string.character_tab_equipment
    BattleLootKind.Material -> R.string.market_cat_materials
    BattleLootKind.Consumable -> R.string.market_cat_consumables
    BattleLootKind.Token -> R.string.inventory_cat_tokens
    BattleLootKind.Food -> R.string.settlement_food
    BattleLootKind.Figurine -> R.string.market_cat_figures
    BattleLootKind.Artifact -> R.string.market_cat_artifacts
    BattleLootKind.Trophy -> R.string.market_cat_trophies
    BattleLootKind.Crystal -> R.string.itemshop_crystals
    BattleLootKind.Other -> R.string.settlement_other_loot
}

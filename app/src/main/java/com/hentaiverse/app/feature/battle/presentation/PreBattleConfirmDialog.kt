package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.PreBattleCheckState
import com.hentaiverse.app.feature.battle.data.PreBattleEquipDurability
import com.hentaiverse.app.feature.battle.data.PreBattleItemSlot
import com.hentaiverse.app.feature.battle.data.QuickRepairOutcome
import com.hentaiverse.app.feature.character.data.InventoryCategory
import java.text.NumberFormat
import java.util.Locale

/**
 * Unified pre-battle confirmation dialog used by Arena, Ring of Blood, GrindFest, and Item World.
 * Displays target stage summary, live equipment durability (with 1-tap Quick Repair),
 * and equipped battle item slots + stock.
 */
@Composable
internal fun PreBattleConfirmDialog(
    title: String,
    details: String,
    isEntering: Boolean,
    checkState: PreBattleCheckState,
    onRequestLoad: (force: Boolean) -> Unit,
    onQuickRepair: () -> Unit,
    onNavigateToRepair: (() -> Unit)? = null,
    onNavigateToInventory: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onRequestLoad(false)
    }

    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val numberFormat = NumberFormat.getIntegerInstance(Locale.US)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.battle_enter_confirm_title, title),
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = { onRequestLoad(true) },
                    enabled = !checkState.isLoading && !checkState.isRepairing,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.common_refresh),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.battle_enter_confirm_body, title, details),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when {
                    checkState.isLoading && !checkState.hasLoaded -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.pre_battle_loading),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    checkState.error && !checkState.hasLoaded -> {
                        Text(
                            text = stringResource(R.string.pre_battle_load_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    else -> {
                        // ── Warnings ──
                        if (checkState.lowDurabilityCount > 0) {
                            PreBattleWarningBanner(
                                message = stringResource(R.string.pre_battle_low_durability_warn, checkState.lowDurabilityCount),
                                actionLabel = onNavigateToRepair?.let { stringResource(R.string.pre_battle_goto_repair) },
                                onAction = onNavigateToRepair,
                            )
                        }
                        if (checkState.battleItems.isNotEmpty() && checkState.equippedItemCount == 0) {
                            PreBattleWarningBanner(
                                message = stringResource(R.string.pre_battle_no_items_warn),
                                actionLabel = onNavigateToInventory?.let { stringResource(R.string.pre_battle_goto_inventory) },
                                onAction = onNavigateToInventory,
                            )
                        } else if (checkState.outOfStockEquippedCount > 0) {
                            PreBattleWarningBanner(
                                message = stringResource(R.string.pre_battle_out_of_stock_warn, checkState.outOfStockEquippedCount),
                                actionLabel = onNavigateToInventory?.let { stringResource(R.string.pre_battle_goto_inventory) },
                                onAction = onNavigateToInventory,
                            )
                        }

                        // ── Section 1: Equipment Durability ──
                        if (checkState.equipment.isNotEmpty()) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.pre_battle_equip_section, checkState.activeSet),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (checkState.needsRepairCount > 0 || checkState.lowDurabilityCount > 0 || checkState.isRepairing) {
                                    FilledTonalButton(
                                        onClick = onQuickRepair,
                                        enabled = !checkState.isRepairing && !checkState.isLoading && !isEntering,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 30.dp),
                                    ) {
                                        if (checkState.isRepairing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(13.dp),
                                                strokeWidth = 1.8.dp,
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = stringResource(R.string.pre_battle_repairing),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Build,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.pre_battle_quick_repair),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                } else if (checkState.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                                }
                            }
                            val repairBaseText = when (checkState.repairOutcome) {
                                QuickRepairOutcome.DONE -> stringResource(R.string.pre_battle_repair_done)
                                QuickRepairOutcome.NONE_NEEDED -> stringResource(R.string.pre_battle_repair_none)
                                QuickRepairOutcome.FAILED -> stringResource(R.string.pre_battle_repair_failed)
                                null -> ""
                            }
                            val repairFeedback = listOfNotNull(
                                repairBaseText.takeIf { it.isNotBlank() },
                                checkState.repairMessage?.takeIf { it.isNotBlank() },
                            ).joinToString(" — ")
                            if (repairFeedback.isNotBlank()) {
                                val (bgColor, fgColor) = when (checkState.repairOutcome) {
                                    QuickRepairOutcome.FAILED ->
                                        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                                    QuickRepairOutcome.DONE ->
                                        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                    else ->
                                        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = bgColor,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = repairFeedback,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fgColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                checkState.equipment.forEach { slot ->
                                    PreBattleEquipRow(slot = slot, language = language)
                                }
                            }
                        }

                        // ── Section 2: Equipped Battle Items ──
                        if (checkState.battleItems.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = stringResource(
                                    R.string.pre_battle_items_section,
                                    checkState.equippedItemCount,
                                    checkState.battleItems.size,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.pre_battle_items_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val equippedSlots = checkState.battleItems.filter { !it.isEmpty }
                            if (equippedSlots.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    equippedSlots.forEach { slot ->
                                        PreBattleItemRow(
                                            slot = slot,
                                            language = language,
                                            numberFormat = numberFormat,
                                        )
                                    }
                                }
                            }
                            if (checkState.emptySlotCount > 0) {
                                Text(
                                    text = stringResource(R.string.pre_battle_empty_slots, checkState.emptySlotCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !isEntering) {
                Text(stringResource(R.string.battle_enter_confirm_cta))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun PreBattleWarningBanner(
    message: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PreBattleEquipRow(
    slot: PreBattleEquipDurability,
    language: String,
) {
    val slotLabel = localizedEquipSlot(slot.slotName, language)
    val itemDisplay = when {
        slot.isUnavailable -> stringResource(R.string.pre_battle_slot_unavailable)
        slot.isEmpty -> stringResource(R.string.pre_battle_slot_empty)
        else -> HvDictionary.equipment(slot.itemName, language)
    }
    val minPct = listOfNotNull(slot.conditionPercent, slot.energyPercent).minOrNull()
    val durColor = when {
        slot.isUnavailable || slot.isEmpty -> MaterialTheme.colorScheme.onSurfaceVariant
        minPct == null -> MaterialTheme.colorScheme.onSurfaceVariant
        minPct < PreBattleCheckState.CRITICAL_DURABILITY_THRESHOLD -> Color(0xFFD32F2F)
        minPct < PreBattleCheckState.LOW_DURABILITY_THRESHOLD -> Color(0xFFE65100)
        else -> Color(0xFF2E7D32)
    }
    val durText = when {
        slot.isUnavailable || slot.isEmpty -> "—"
        slot.conditionText != null && slot.energyText != null -> "${slot.conditionText} / ${slot.energyText}"
        slot.conditionText != null -> slot.conditionText
        slot.energyText != null -> slot.energyText
        else -> "—"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = slotLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = itemDisplay,
            style = MaterialTheme.typography.bodySmall,
            color = if (slot.isUnavailable || slot.isEmpty) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = durText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = durColor,
        )
    }
}

@Composable
private fun PreBattleItemRow(
    slot: PreBattleItemSlot,
    language: String,
    numberFormat: NumberFormat,
) {
    val categoryLabel = when (slot.category) {
        InventoryCategory.RESTORATIVES -> stringResource(R.string.pre_battle_cat_restorative)
        InventoryCategory.INFUSIONS -> stringResource(R.string.pre_battle_cat_infusion)
        InventoryCategory.SCROLLS -> stringResource(R.string.pre_battle_cat_scroll)
        else -> stringResource(R.string.pre_battle_cat_other)
    }
    val qtyColor = when {
        slot.stockQuantity <= 0L -> Color(0xFFD32F2F)
        slot.stockQuantity < 10L -> Color(0xFFE65100)
        else -> MaterialTheme.colorScheme.secondary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (slot.slotLabel.isNotBlank()) {
            Text(
                text = slot.slotLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        Text(
            text = HvDictionary.item(slot.itemName, language),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "×${numberFormat.format(slot.stockQuantity)}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = qtyColor,
        )
    }
}

private fun localizedEquipSlot(raw: String, language: String): String {
    if (!HvDictionary.isZh(language)) return raw
    return when (raw.trim().lowercase()) {
        "main hand" -> "主手"
        "off hand" -> "副手"
        "helmet" -> "头盔"
        "body" -> "身体"
        "hands" -> "手套"
        "legs" -> "腿部"
        "feet" -> "鞋子"
        else -> raw
    }
}

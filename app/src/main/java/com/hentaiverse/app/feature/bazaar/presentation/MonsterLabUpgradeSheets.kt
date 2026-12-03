package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.bazaar.data.MonsterBatchProgress
import com.hentaiverse.app.feature.bazaar.data.MonsterLabCatalog
import com.hentaiverse.app.feature.bazaar.data.MonsterSlotInfo
import com.hentaiverse.app.feature.bazaar.data.MonsterUpgradeCalculator
import com.hentaiverse.app.feature.bazaar.data.MonsterUpgradePreset
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonsterUpgradeAndRenameSheet(
    state: MonsterDetailUiState,
    draft: SingleUpgradeDraft,
    presets: List<MonsterUpgradePreset>,
    language: String,
    onUpdateDraft: ((SingleUpgradeDraft) -> SingleUpgradeDraft) -> Unit,
    onSavePreset: (name: String, crystalTargets: Map<String, Int>, chaosTargets: Map<String, Int>) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRetry: (Int) -> Unit,
    onRename: (Int, String) -> Unit,
    onApplyUpgrades: (Int, Map<String, Int>, Map<String, Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    // Disable accidental swipe-to-dismiss while scrolling inside the sheet; close via top-right X or Cancel.
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden },
    )
    val isZh = HvDictionary.isZh(language)
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val page = state.page
    var activeTab by remember { mutableIntStateOf(0) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val renameText = draft.renameText ?: page?.name.orEmpty()

    if (showSavePresetDialog && page != null) {
        val currentCrystalPlan = page.crystalStats.associate { stat ->
            stat.query to maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
        }
        val currentChaosPlan = page.chaosPerks.associate { perk ->
            perk.query to maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
        }
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { presetName ->
                onSavePreset(presetName, currentCrystalPlan, currentChaosPlan)
                showSavePresetDialog = false
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.isSubmitting) onDismiss() },
        sheetState = sheetState,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (page != null) {
                        stringResource(R.string.mlc_detail_title, page.slot, page.name.ifBlank { "Unnamed" }, page.powerLevel)
                    } else {
                        stringResource(R.string.mlc_upgrade_rename_btn)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = { if (!state.isSubmitting) onDismiss() },
                    enabled = !state.isSubmitting,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                }
            }

            when {
                state.isLoading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.common_loading))
                    }
                }

                page == null -> {
                    Text(
                        text = state.errorText ?: stringResource(R.string.mlc_error_load_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    state.slot?.let { slot ->
                        Button(onClick = { onRetry(slot) }) {
                            Text(stringResource(R.string.mlc_retry))
                        }
                    }
                }

                else -> {
                    if (state.isSubmitting) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    state.errorText?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.statusText?.let { msg ->
                        Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }

                    // Saved Presets Bar
                    UpgradePresetsBar(
                        presets = presets,
                        enabled = !state.isSubmitting,
                        onApplyPreset = { preset ->
                            onUpdateDraft { cur ->
                                val nextCrystal = cur.crystalTargets.toMutableMap()
                                preset.crystalTargets.forEach { (k, v) ->
                                    val serverLvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                                    nextCrystal[k] = maxOf(serverLvl, v)
                                }
                                val nextChaos = cur.chaosTargets.toMutableMap()
                                preset.chaosTargets.forEach { (k, v) ->
                                    val serverLvl = page.chaosPerks.firstOrNull { it.query == k }?.level ?: 0
                                    nextChaos[k] = maxOf(serverLvl, v)
                                }
                                cur.copy(crystalTargets = nextCrystal, chaosTargets = nextChaos)
                            }
                        },
                        onDeletePreset = onDeletePreset,
                        onRequestSave = { showSavePresetDialog = true },
                    )

                    // Activation warning & Rename section
                    if (page.needsActivation) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.mlc_activation_warn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateDraft { cur ->
                                            val nextCrystal = cur.crystalTargets.toMutableMap()
                                            MonsterUpgradeCalculator.activationPresetPaTargets().forEach { (k, v) ->
                                                val lvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                                                nextCrystal[k] = maxOf(lvl, v)
                                            }
                                            MonsterUpgradeCalculator.activationPresetErTargets().forEach { (k, v) ->
                                                val lvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                                                nextCrystal[k] = maxOf(lvl, v)
                                            }
                                            cur.copy(crystalTargets = nextCrystal)
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.mlc_quick_pl25_btn), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    if (page.canRename) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = renameText,
                                onValueChange = { txt -> onUpdateDraft { it.copy(renameText = txt) } },
                                label = { Text(stringResource(R.string.mlc_rename_section)) },
                                singleLine = true,
                                enabled = !state.isSubmitting,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { onRename(page.slot, renameText) },
                                enabled = !state.isSubmitting && renameText.isNotBlank() && renameText.trim() != page.name,
                            ) {
                                Text(stringResource(R.string.mlc_rename_btn))
                            }
                        }
                    }

                    // Upgrade Tabs: Crystal vs Chaos Token
                    TabRow(selectedTabIndex = activeTab) {
                        Tab(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            text = { Text(stringResource(R.string.mlc_tab_crystal)) },
                        )
                        Tab(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            text = { Text(stringResource(R.string.mlc_tab_chaos)) },
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (activeTab == 0) {
                            Text(
                                text = stringResource(R.string.mlc_primary_attrs_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            page.primaryStats.forEach { stat ->
                                val def = MonsterLabCatalog.crystalUpgradeByQuery[stat.query]
                                val target = maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
                                val cost = MonsterUpgradeCalculator.paCrystalCost(stat.level, target)
                                UpgradeStepperRow(
                                    title = if (isZh) (def?.nameZh ?: stat.query) else (def?.nameEn ?: stat.query),
                                    subtitle = buildString {
                                        append(if (isZh) def?.descZh.orEmpty() else def?.descEn.orEmpty())
                                        stat.stock?.let { append(" · Stock ${fmt.format(it)}") }
                                        if (cost > 0) append(" · -${fmt.format(cost)}")
                                    },
                                    current = stat.level,
                                    target = target,
                                    max = 25,
                                    enabled = !state.isSubmitting,
                                    onTargetChange = { next ->
                                        onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (stat.query to next)) }
                                    },
                                )
                            }

                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Text(
                                text = stringResource(R.string.mlc_elem_mit_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            page.elementalStats.forEach { stat ->
                                val def = MonsterLabCatalog.crystalUpgradeByQuery[stat.query]
                                val target = maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
                                val cost = MonsterUpgradeCalculator.erCrystalCost(stat.level, target)
                                UpgradeStepperRow(
                                    title = if (isZh) (def?.nameZh ?: stat.query) else (def?.nameEn ?: stat.query),
                                    subtitle = buildString {
                                        append(if (isZh) def?.descZh.orEmpty() else def?.descEn.orEmpty())
                                        stat.stock?.let { append(" · Stock ${fmt.format(it)}") }
                                        if (cost > 0) append(" · -${fmt.format(cost)}")
                                    },
                                    current = stat.level,
                                    target = target,
                                    max = 50,
                                    enabled = !state.isSubmitting,
                                    onTargetChange = { next ->
                                        onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (stat.query to next)) }
                                    },
                                )
                            }
                        } else {
                            page.chaosPerks.forEach { perk ->
                                val def = MonsterLabCatalog.chaosUpgradeByQuery[perk.query]
                                val target = maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
                                val cost = MonsterUpgradeCalculator.chaosTokenCost(perk.level, target)
                                UpgradeStepperRow(
                                    title = if (isZh) (def?.nameZh ?: perk.nameEn) else perk.nameEn,
                                    subtitle = buildString {
                                        append(if (isZh) (def?.descZh ?: perk.descriptionEn) else perk.descriptionEn)
                                        if (!perk.isUnlocked && perk.unlockHint != null) {
                                            append(" (")
                                            append(perk.unlockHint)
                                            append(")")
                                        }
                                        if (cost > 0) append(" · -${fmt.format(cost)} CT")
                                    },
                                    current = perk.level,
                                    target = target,
                                    max = perk.maxLevel,
                                    enabled = !state.isSubmitting && perk.isUnlocked,
                                    onTargetChange = { next ->
                                        onUpdateDraft { it.copy(chaosTargets = it.chaosTargets + (perk.query to next)) }
                                    },
                                )
                            }
                        }
                    }

                    // Bottom summary & Apply button
                    val resolvedCrystalTargets = page.crystalStats.associate { stat ->
                        stat.query to maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
                    }
                    val resolvedChaosTargets = page.chaosPerks.associate { perk ->
                        perk.query to maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
                    }
                    val totalCrystals = page.crystalStats.sumOf { stat ->
                        val t = resolvedCrystalTargets[stat.query] ?: stat.level
                        if (stat.isPrimary) MonsterUpgradeCalculator.paCrystalCost(stat.level, t)
                        else MonsterUpgradeCalculator.erCrystalCost(stat.level, t)
                    }
                    val totalChaos = page.chaosPerks.sumOf { perk ->
                        val t = resolvedChaosTargets[perk.query] ?: perk.level
                        MonsterUpgradeCalculator.chaosTokenCost(perk.level, t)
                    }
                    val predictedPl = MonsterUpgradeCalculator.computePl(
                        paLevels = page.primaryStats.associate { it.query to (resolvedCrystalTargets[it.query] ?: it.level) },
                        erLevels = page.elementalStats.associate { it.query to (resolvedCrystalTargets[it.query] ?: it.level) },
                    )
                    val hasChanges = totalCrystals > 0L || totalChaos > 0L

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mlc_predicted_pl, page.powerLevel, predictedPl),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.mlc_cost_crystals_tokens,
                                    fmt.format(totalCrystals),
                                    fmt.format(totalChaos),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = { onApplyUpgrades(page.slot, resolvedCrystalTargets, resolvedChaosTargets) },
                            enabled = !state.isSubmitting && hasChanges,
                        ) {
                            Text(stringResource(R.string.mlc_apply_upgrades_btn))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BatchMonsterTemplateSheet(
    monsters: List<MonsterSlotInfo>,
    draft: BatchTemplateDraft,
    presets: List<MonsterUpgradePreset>,
    progress: MonsterBatchProgress,
    language: String,
    onUpdateDraft: ((BatchTemplateDraft) -> BatchTemplateDraft) -> Unit,
    onSavePreset: (name: String, crystalTargets: Map<String, Int>, chaosTargets: Map<String, Int>, renameTemplate: String?) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRun: (
        slots: List<Int>,
        crystalTargets: Map<String, Int>,
        chaosTargets: Map<String, Int>,
        enableRename: Boolean,
        renameTemplate: String,
        startNumber: Int,
    ) -> Unit,
    onCancelRun: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Disable accidental swipe-to-dismiss while scrolling; close explicitly via X or Cancel button.
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden },
    )
    val isZh = HvDictionary.isZh(language)
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val activeMonsters = remember(monsters) { monsters.filter { !it.isEmpty }.sortedBy { it.slot } }

    LaunchedEffect(activeMonsters, draft.initializedSelection) {
        if (!draft.initializedSelection && activeMonsters.isNotEmpty()) {
            val defaultSelected = activeMonsters
                .filter { it.powerLevel < 25 || it.name.startsWith("Unnamed", ignoreCase = true) }
                .map { it.slot }
                .toSet()
            onUpdateDraft { it.copy(selectedSlots = defaultSelected, initializedSelection = true) }
        }
    }

    var showChaosSection by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val orderedSelected = activeMonsters.filter { it.slot in draft.selectedSlots }
    val startNum = draft.startNumberText.toIntOrNull() ?: 1

    if (showSavePresetDialog) {
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { presetName ->
                onSavePreset(
                    presetName,
                    draft.crystalTargets,
                    draft.chaosTargets,
                    if (draft.enableRename) draft.renameTemplate else null,
                )
                showSavePresetDialog = false
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!progress.isRunning) onDismiss() },
        sheetState = sheetState,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mlc_batch_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { if (!progress.isRunning) onDismiss() },
                    enabled = !progress.isRunning,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                }
            }

            // Progress or completion banner
            if (progress.isRunning) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.mlc_batch_running, progress.currentIndex, progress.totalCount, progress.currentStep),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (progress.totalCount > 0) progress.currentIndex.toFloat() / progress.totalCount else 0f
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(onClick = onCancelRun, modifier = Modifier.align(Alignment.End)) {
                            Text(stringResource(R.string.mlc_batch_stop_btn))
                        }
                    }
                }
            } else if (progress.summaryMessage != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        text = stringResource(
                            R.string.mlc_batch_done,
                            progress.succeededCount,
                            progress.skippedRenameCount,
                            progress.failedCount,
                        ),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Saved Presets Bar
            UpgradePresetsBar(
                presets = presets,
                enabled = !progress.isRunning,
                onApplyPreset = { preset ->
                    onUpdateDraft { cur ->
                        cur.copy(
                            crystalTargets = preset.crystalTargets,
                            chaosTargets = preset.chaosTargets,
                            renameTemplate = preset.renameTemplate ?: cur.renameTemplate,
                        )
                    }
                    if (preset.chaosTargets.values.any { it > 0 }) {
                        showChaosSection = true
                    }
                },
                onDeletePreset = onDeletePreset,
                onRequestSave = { showSavePresetDialog = true },
            )

            // 1. Target monster selection
            Text(
                text = stringResource(R.string.mlc_batch_select_targets, orderedSelected.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        val set = activeMonsters
                            .filter { it.powerLevel < 25 || it.name.startsWith("Unnamed", ignoreCase = true) }
                            .map { it.slot }
                            .toSet()
                        onUpdateDraft { it.copy(selectedSlots = set, initializedSelection = true) }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_select_unactivated), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { it.copy(selectedSlots = activeMonsters.map { m -> m.slot }.toSet(), initializedSelection = true) }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_select_all), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateDraft { it.copy(selectedSlots = emptySet(), initializedSelection = true) } },
                    label = { Text(stringResource(R.string.mlc_batch_clear), style = MaterialTheme.typography.labelSmall) },
                )
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    activeMonsters.forEach { mob ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = mob.slot in draft.selectedSlots,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { cur ->
                                        val next = if (checked) cur.selectedSlots + mob.slot else cur.selectedSlots - mob.slot
                                        cur.copy(selectedSlots = next, initializedSelection = true)
                                    }
                                },
                                enabled = !progress.isRunning,
                            )
                            Text(
                                text = "#${mob.slot} ${mob.name} (${mob.monsterClass} · PL ${mob.powerLevel})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 2. Sequential Rename Template
            HorizontalDivider()
            Text(
                text = stringResource(R.string.mlc_batch_rename_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.mlc_batch_enable_rename), style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = draft.enableRename,
                    onCheckedChange = { enabled -> onUpdateDraft { it.copy(enableRename = enabled) } },
                    enabled = !progress.isRunning,
                )
            }
            if (draft.enableRename) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft.renameTemplate,
                        onValueChange = { txt -> onUpdateDraft { it.copy(renameTemplate = txt) } },
                        label = { Text(stringResource(R.string.mlc_batch_template_label)) },
                        singleLine = true,
                        enabled = !progress.isRunning,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draft.startNumberText,
                        onValueChange = { txt ->
                            onUpdateDraft { it.copy(startNumberText = txt.filter { ch -> ch.isDigit() }.take(4)) }
                        },
                        label = { Text(stringResource(R.string.mlc_batch_start_num)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !progress.isRunning,
                        modifier = Modifier.width(84.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.mlc_batch_template_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (orderedSelected.isNotEmpty()) {
                    val previewNames = orderedSelected.take(3).mapIndexed { i, m ->
                        MonsterUpgradeCalculator.formatRenameTemplate(draft.renameTemplate, startNum + i, m.slot, m.monsterClass)
                    }.joinToString(", ")
                    Text(
                        text = stringResource(R.string.mlc_batch_preview, previewNames),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // 3. Crystal & Chaos Upgrade Targets
            HorizontalDivider()
            Text(
                text = stringResource(R.string.mlc_batch_upgrade_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            next.putAll(MonsterUpgradeCalculator.activationPresetPaTargets())
                            next.putAll(MonsterUpgradeCalculator.activationPresetErTargets())
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_preset_pl25), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            MonsterLabCatalog.primaryUpgrades.forEach { d ->
                                next[d.query] = ((next[d.query] ?: 0) + 1).coerceAtMost(d.maxLevel)
                            }
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_all_pa_plus), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            MonsterLabCatalog.elementalUpgrades.forEach { d ->
                                next[d.query] = ((next[d.query] ?: 0) + 1).coerceAtMost(d.maxLevel)
                            }
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_all_er_plus), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showChaosSection,
                    onClick = { showChaosSection = !showChaosSection },
                    label = { Text(stringResource(R.string.mlc_tab_chaos), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateDraft { it.copy(crystalTargets = emptyMap(), chaosTargets = emptyMap()) } },
                    label = { Text(stringResource(R.string.mlc_batch_preset_clear), style = MaterialTheme.typography.labelSmall) },
                )
            }

            // Primary & Elemental crystal targets
            MonsterLabCatalog.allCrystalUpgrades.forEach { def ->
                val target = draft.crystalTargets[def.query] ?: 0
                UpgradeStepperRow(
                    title = if (isZh) def.nameZh else def.nameEn,
                    subtitle = if (isZh) def.descZh else def.descEn,
                    current = 0,
                    target = target,
                    max = def.maxLevel,
                    enabled = !progress.isRunning,
                    onTargetChange = { next ->
                        onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (def.query to next)) }
                    },
                )
            }

            if (showChaosSection) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                MonsterLabCatalog.chaosUpgrades.forEach { def ->
                    val target = draft.chaosTargets[def.query] ?: 0
                    UpgradeStepperRow(
                        title = if (isZh) "${def.nameZh} (PL ${def.unlockPl}+)" else "${def.nameEn} (PL ${def.unlockPl}+)",
                        subtitle = if (isZh) def.descZh else def.descEn,
                        current = 0,
                        target = target,
                        max = def.maxLevel,
                        enabled = !progress.isRunning,
                        onTargetChange = { next ->
                            onUpdateDraft { it.copy(chaosTargets = it.chaosTargets + (def.query to next)) }
                        },
                    )
                }
            }

            val estCrystalsPerFresh = MonsterLabCatalog.primaryUpgrades.sumOf {
                MonsterUpgradeCalculator.paCrystalCost(0, draft.crystalTargets[it.query] ?: 0)
            } + MonsterLabCatalog.elementalUpgrades.sumOf {
                MonsterUpgradeCalculator.erCrystalCost(0, draft.crystalTargets[it.query] ?: 0)
            }
            val estChaosPerFresh = MonsterLabCatalog.chaosUpgrades.sumOf {
                MonsterUpgradeCalculator.chaosTokenCost(0, draft.chaosTargets[it.query] ?: 0)
            }
            val targetPl = MonsterUpgradeCalculator.computePl(
                paLevels = MonsterLabCatalog.primaryUpgrades.associate { it.query to (draft.crystalTargets[it.query] ?: 0) },
                erLevels = MonsterLabCatalog.elementalUpgrades.associate { it.query to (draft.crystalTargets[it.query] ?: 0) },
            )

            Text(
                text = stringResource(
                    R.string.mlc_batch_est_per_mob,
                    fmt.format(estCrystalsPerFresh),
                    fmt.format(estChaosPerFresh),
                    targetPl,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !progress.isRunning,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(
                    onClick = {
                        onRun(
                            orderedSelected.map { it.slot },
                            draft.crystalTargets,
                            draft.chaosTargets,
                            draft.enableRename,
                            draft.renameTemplate,
                            startNum,
                        )
                    },
                    enabled = !progress.isRunning && orderedSelected.isNotEmpty() &&
                        (draft.enableRename || estCrystalsPerFresh > 0L || estChaosPerFresh > 0L),
                    modifier = Modifier.weight(1.5f),
                ) {
                    Text(stringResource(R.string.mlc_batch_run_btn, orderedSelected.size))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpgradePresetsBar(
    presets: List<MonsterUpgradePreset>,
    enabled: Boolean,
    onApplyPreset: (MonsterUpgradePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRequestSave: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mlc_presets_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = onRequestSave,
                    enabled = enabled,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.mlc_save_preset_btn), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (presets.isEmpty()) {
                Text(
                    text = stringResource(R.string.mlc_preset_empty_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { preset ->
                        InputChip(
                            selected = false,
                            enabled = enabled,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeletePreset(preset.id) },
                                    enabled = enabled,
                                    modifier = Modifier.size(18.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mlc_save_preset_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.mlc_preset_name_label)) },
                placeholder = { Text(stringResource(R.string.mlc_preset_name_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.common_ok))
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
private fun UpgradeStepperRow(
    title: String,
    subtitle: String,
    current: Int,
    target: Int,
    max: Int,
    enabled: Boolean,
    onTargetChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = { if (target > current) onTargetChange(target - 1) },
            enabled = enabled && target > current,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        Text(
            text = if (target > current) "$current→$target" else "$target/$max",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (target > current) FontWeight.Bold else FontWeight.Normal,
            color = if (target > current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
            onClick = { if (target < max) onTargetChange(target + 1) },
            enabled = enabled && target < max,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

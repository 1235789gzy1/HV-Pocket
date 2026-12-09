package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.bazaar.data.SHRINE_EQUIPMENT_QUALITIES
import com.hentaiverse.app.feature.bazaar.data.ShrineOfferingEntry
import com.hentaiverse.app.feature.bazaar.data.ShrineSessionRecord
import com.hentaiverse.app.feature.bazaar.data.formatShrineDropRate
import com.hentaiverse.app.feature.bazaar.data.isArtifactOrNonEquipOffering
import com.hentaiverse.app.feature.bazaar.data.isShrineItemHidden
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─── The Shrine (ss=ss) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BazaarShrineScreen(navController: NavController) {
    val viewModel: BazaarShrineViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"

    var selectedOffering by remember { mutableStateOf<ShrineOfferingEntry?>(null) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showFilterRulesDialog by remember { mutableStateOf(false) }

    val history = state.historyState
    val hiddenCount = remember(state.page.offerings, history.hiddenItems, history.unhiddenItems) {
        state.page.offerings.count {
            isShrineItemHidden(it.name, history.hiddenItems, history.unhiddenItems)
        }
    }
    val visibleOfferings = remember(state.page.offerings, history.filterEnabled, history.hiddenItems, history.unhiddenItems) {
        if (!history.filterEnabled) {
            state.page.offerings
        } else {
            state.page.offerings.filterNot {
                isShrineItemHidden(it.name, history.hiddenItems, history.unhiddenItems)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_bazaar)) },
                actions = {
                    TextButton(onClick = { showStatsSheet = true }) {
                        Icon(
                            Icons.Default.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.shr_stats_btn))
                    }
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController, selectedIndex = 2)
            if (state.isLoading && !state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Batch Progress Banner with Cancel
                if (state.isSubmitting && state.batchTotal > 0) {
                    item(key = "batch_progress") {
                        val batchLabel = HvDictionary.item(state.batchItemName, language)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.shr_batch_progress,
                                            batchLabel,
                                            state.batchCurrent,
                                            state.batchTotal,
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.cancelBatch() }) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.shr_batch_cancel))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { state.batchCurrent.toFloat() / state.batchTotal.coerceAtLeast(1) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                state.errorMessage?.let { err ->
                    item(key = "error") {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    stringResource(R.string.sub_network_error, err),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { viewModel.refresh() }) {
                                    Text(stringResource(R.string.sub_retry))
                                }
                            }
                        }
                    }
                }

                // Reward Log Card (shows returned messages & translated equipment rewards)
                if (state.rewardLogs.isNotEmpty()) {
                    item(key = "rewards") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.sub_shrine_reward_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    TextButton(onClick = { viewModel.clearRewards() }) {
                                        Text(stringResource(R.string.sub_close))
                                    }
                                }
                                state.rewardLogs.take(8).forEach { log ->
                                    val translatedEq = log.equipmentName?.let { HvDictionary.equipment(it, language) }
                                    if (!translatedEq.isNullOrBlank()) {
                                        Text(
                                            translatedEq,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                    Text(
                                        log.rawMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }

                item(key = "shrine_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.shrine_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            state.page.welcomeText.ifBlank { stringResource(R.string.shrine_desc) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // Filter Controls Row
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = history.filterEnabled,
                                onClick = { viewModel.toggleFilter(!history.filterEnabled) },
                                label = {
                                    Text(
                                        stringResource(
                                            if (history.filterEnabled) R.string.shr_filter_on else R.string.shr_filter_off,
                                        ),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                            AssistChip(
                                onClick = { showFilterRulesDialog = true },
                                label = { Text(stringResource(R.string.shr_filter_rules_btn)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                            if (history.filterEnabled && hiddenCount > 0) {
                                SuggestionChip(
                                    onClick = { showFilterRulesDialog = true },
                                    label = { Text(stringResource(R.string.shr_filter_hidden_count, hiddenCount)) },
                                )
                            }
                        }
                    }
                }

                if (visibleOfferings.isEmpty() && !state.isLoading) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.sub_empty_list),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(visibleOfferings, key = { "${it.itemId}_${it.name}" }) { item ->
                        val translated = HvDictionary.item(item.name, language)
                        val isNonEquip = isArtifactOrNonEquipOffering(item.name, item.itemType)
                        val canDonate = !state.isSubmitting && item.ownedQuantity >= item.requiredQuantity.coerceAtLeast(1L)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canDonate) {
                                    selectedOffering = item
                                },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(translated, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    if (translated != item.name) {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            stringResource(if (isNonEquip) R.string.shr_tag_non_equip else R.string.shr_tag_equip),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isNonEquip) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            "· ${stringResource(R.string.sub_shrine_owned, item.ownedQuantity)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        if (item.requiredQuantity > 1L) {
                                            Text(
                                                "· ${stringResource(R.string.shr_required_per_offer, item.requiredQuantity)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { selectedOffering = item },
                                    enabled = canDonate,
                                ) {
                                    Text(stringResource(R.string.sub_shrine_donate_btn))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedOffering?.let { item ->
        ShrineDonateDialog(
            item = item,
            translatedName = HvDictionary.item(item.name, language),
            onDismiss = { selectedOffering = null },
            onConfirm = { times, rewardType, rewardSlot ->
                selectedOffering = null
                viewModel.donate(
                    itemId = item.itemId,
                    itemName = item.name,
                    times = times,
                    rewardType = rewardType,
                    rewardSlot = rewardSlot,
                )
            },
        )
    }

    if (showFilterRulesDialog) {
        ShrineFilterRulesDialog(
            offerings = state.page.offerings,
            hiddenItems = history.hiddenItems,
            unhiddenItems = history.unhiddenItems,
            language = language,
            onToggleItem = { name, hidden -> viewModel.setItemHidden(name, hidden) },
            onResetDefault = { viewModel.resetHiddenItemsToDefault() },
            onDismiss = { showFilterRulesDialog = false },
        )
    }

    if (showStatsSheet) {
        ShrineStatsSheet(
            sessions = history.sessions,
            forceNewSessionArmed = state.forceNewSessionNext,
            language = language,
            onStartNewSession = { viewModel.startNewSession() },
            onResetHistory = { viewModel.resetHistory() },
            onDeleteSession = { viewModel.deleteSession(it) },
            onDismiss = { showStatsSheet = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrineDonateDialog(
    item: ShrineOfferingEntry,
    translatedName: String,
    onDismiss: () -> Unit,
    onConfirm: (times: Int, rewardType: String, rewardSlot: String) -> Unit,
) {
    val maxTimes = (item.ownedQuantity / item.requiredQuantity.coerceAtLeast(1L))
        .coerceIn(1L, BazaarShrineViewModel.MAX_BATCH_COUNT.toLong())
        .toInt()
    val isNonEquip = isArtifactOrNonEquipOffering(item.name, item.itemType)
    var countText by remember(item) { mutableStateOf("1") }
    var selectedSlot by remember(item) { mutableStateOf("0") }
    var confirmStep by remember(item) { mutableStateOf(false) }

    val slotOptions = listOf(
        "0" to stringResource(R.string.sub_shrine_slot_random),
        "1" to stringResource(R.string.sub_shrine_slot_1h),
        "2" to stringResource(R.string.sub_shrine_slot_2h),
        "3" to stringResource(R.string.sub_shrine_slot_staff),
        "4" to stringResource(R.string.sub_shrine_slot_shield),
        "5" to stringResource(R.string.sub_shrine_slot_cloth),
        "6" to stringResource(R.string.sub_shrine_slot_light),
        "7" to stringResource(R.string.sub_shrine_slot_heavy),
    )

    val count = (countText.toIntOrNull() ?: 0).coerceIn(0, maxTimes)

    if (confirmStep) {
        AlertDialog(
            onDismissRequest = { confirmStep = false },
            title = { Text(stringResource(R.string.sub_shrine_dialog_title)) },
            text = { Text(stringResource(R.string.sub_shrine_confirm_offer, count, translatedName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isNonEquip) {
                            onConfirm(count, "", "")
                        } else {
                            val rewardType = if (selectedSlot == "0") "0" else "1"
                            onConfirm(count, rewardType, selectedSlot)
                        }
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStep = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(translatedName) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.description.isNotBlank()) {
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Clear Artifact vs Trophy info badge
                Surface(
                    color = if (isNonEquip) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (isNonEquip) R.string.shr_artifact_no_equip_hint else R.string.shr_trophy_equip_hint,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isNonEquip) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(10.dp),
                    )
                }

                OutlinedTextField(
                    value = countText,
                    onValueChange = { raw -> countText = raw.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.sub_shrine_qty_label, maxTimes.toLong())) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Quick batch count presets
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 10, 50).filter { it <= maxTimes }.forEach { preset ->
                        AssistChip(
                            onClick = { countText = preset.toString() },
                            label = { Text("×$preset") },
                        )
                    }
                    if (maxTimes > 1 && maxTimes !in listOf(10, 50)) {
                        AssistChip(
                            onClick = { countText = maxTimes.toString() },
                            label = { Text(stringResource(R.string.shr_batch_all, maxTimes)) },
                        )
                    }
                }

                // Equipment slot selector ONLY for Trophies / Peerless Voucher (NEVER for Artifacts)
                if (!isNonEquip) {
                    Text(
                        stringResource(R.string.sub_shrine_reward_slot_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    slotOptions.forEach { (slotVal, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSlot = slotVal }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedSlot == slotVal,
                                onClick = { selectedSlot = slotVal },
                            )
                            Text(
                                label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (count > 0) confirmStep = true },
                enabled = count > 0,
            ) {
                Text(stringResource(R.string.sub_shrine_donate_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sub_cancel))
            }
        },
    )
}

@Composable
private fun ShrineFilterRulesDialog(
    offerings: List<ShrineOfferingEntry>,
    hiddenItems: Set<String>,
    unhiddenItems: Set<String>,
    language: String,
    onToggleItem: (name: String, hidden: Boolean) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val distinctNames = remember(offerings) {
        offerings.map { it.name }.distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shr_filter_rules_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.shr_filter_rules_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                if (distinctNames.isEmpty()) {
                    Text(
                        stringResource(R.string.sub_empty_list),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(distinctNames, key = { it }) { name ->
                            val isHidden = isShrineItemHidden(name, hiddenItems, unhiddenItems)
                            val translated = HvDictionary.item(name, language)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleItem(name, !isHidden) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isHidden,
                                    onCheckedChange = { checked -> onToggleItem(name, checked) },
                                )
                                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                                    Text(translated, style = MaterialTheme.typography.bodyMedium)
                                    if (translated != name) {
                                        Text(
                                            name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sub_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onResetDefault) {
                Text(stringResource(R.string.shr_filter_reset_default))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ShrineStatsSheet(
    sessions: List<ShrineSessionRecord>,
    forceNewSessionArmed: Boolean,
    language: String,
    onStartNewSession: () -> Unit,
    onResetHistory: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showResetConfirm by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.shr_stats_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = onStartNewSession,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.shr_stats_new_batch), style = MaterialTheme.typography.labelMedium)
                    }
                    if (sessions.isNotEmpty()) {
                        TextButton(
                            onClick = { showResetConfirm = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (forceNewSessionArmed) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.shr_stats_new_batch_armed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (sessions.isEmpty()) {
                Text(
                    stringResource(R.string.shr_stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        ShrineSessionCard(
                            session = session,
                            formattedTime = dateFormat.format(Date(session.startedAtMillis)),
                            language = language,
                            onDelete = { onDeleteSession(session.id) },
                        )
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.shr_stats_reset_confirm_title)) },
            text = { Text(stringResource(R.string.shr_stats_reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetHistory()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrineSessionCard(
    session: ShrineSessionRecord,
    formattedTime: String,
    language: String,
    onDelete: () -> Unit,
) {
    val translatedItem = HvDictionary.item(session.itemName, language)
    val isZh = language.startsWith("zh", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            translatedItem,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                stringResource(R.string.shr_stats_offered_count, session.offeredCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.shr_stats_delete_session),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Equipment Quality Summary
            if (session.equipmentByQuality.isNotEmpty()) {
                Text(
                    stringResource(R.string.shr_stats_equip_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SHRINE_EQUIPMENT_QUALITIES.forEach { quality ->
                        val count = session.equipmentByQuality[quality] ?: return@forEach
                        if (count <= 0) return@forEach
                        val rate = formatShrineDropRate(count, session.offeredCount)
                        val label = formatQualityLabel(quality, isZh)
                        val isHighTier = quality == "Peerless" || quality == "Legendary"
                        Surface(
                            color = if (isHighTier) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = "$label $count · $rate",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                                color = if (isHighTier) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Material / Currency / Bonus Rewards
            if (session.rewards.isNotEmpty()) {
                Text(
                    stringResource(R.string.shr_stats_reward_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    session.rewards.entries
                        .sortedByDescending { it.value }
                        .forEach { (rewardKey, count) ->
                            val rate = formatShrineDropRate(count, session.offeredCount)
                            val rewardLabel = formatRewardLabel(rewardKey, language)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    rewardLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "$count · $rate",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                }
            }
        }
    }
}

private fun formatQualityLabel(quality: String, isZh: Boolean): String = when (quality) {
    "Peerless" -> if (isZh) "☯无双(P装)" else "☯ Peerless"
    "Legendary" -> if (isZh) "✪传奇(L装)" else "✪ Legendary"
    "Magnificent" -> if (isZh) "✧卓越" else "✧ Magnificent"
    "Exquisite" -> if (isZh) "✦精致" else "✦ Exquisite"
    "Superior" -> if (isZh) "★优秀" else "★ Superior"
    "Average" -> if (isZh) "普通" else "Average"
    "Fair" -> if (isZh) "尚可" else "Fair"
    "Crude" -> if (isZh) "粗糙" else "Crude"
    else -> quality
}

private fun formatRewardLabel(rewardKey: String, language: String): String {
    val isZh = language.startsWith("zh", ignoreCase = true)
    if (!isZh) return rewardKey
    return when (rewardKey) {
        "Primary Attributes Bonuses" -> "主属性加成 (+1)"
        "5000x Crystals" -> "5000× 水晶"
        "3000x Crystals" -> "3000× 水晶"
        "1000x Crystals" -> "1000× 水晶"
        "3x High-Grade Materials" -> "3× 高级材料"
        "2x High-Grade Materials" -> "2× 高级材料"
        "1x High-Grade Materials" -> "1× 高级材料"
        "High-Grade Materials" -> "高级材料"
        "Bindings" -> "魔石/绑定物"
        "Charm Pouch" -> "护符袋"
        "Charms" -> "护符"
        "2 Hath" -> "2 哈斯 (Hath)"
        "1 Hath" -> "1 哈斯 (Hath)"
        "3x Last Elixir" -> "3× 最终圣药"
        else -> HvDictionary.item(rewardKey, language)
    }
}

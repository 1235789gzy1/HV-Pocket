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
import com.hentaiverse.app.feature.bazaar.data.SHRINE_REWARD_ORDER
import com.hentaiverse.app.feature.bazaar.data.ShrineItemSummary
import com.hentaiverse.app.feature.bazaar.data.ShrineOfferingEntry
import com.hentaiverse.app.feature.bazaar.data.ShrineSessionRecord
import com.hentaiverse.app.feature.bazaar.data.aggregateShrineSummaries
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

    var selectedTab by remember { mutableIntStateOf(0) } // 0=献祭, 1=汇总统计, 2=分次记录
    var selectedOffering by remember { mutableStateOf<ShrineOfferingEntry?>(null) }
    var showFilterRulesDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val history = state.historyState
    val summaries = remember(history.sessions) { aggregateShrineSummaries(history.sessions) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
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
                    TextButton(onClick = { selectedTab = if (selectedTab == 1) 0 else 1 }) {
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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.shr_tab_offer)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.shr_tab_summary)) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(stringResource(R.string.shr_tab_sessions)) },
                )
            }
            if (state.isLoading && !state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            when (selectedTab) {
                1 -> ShrineSummaryTab(
                    summaries = summaries,
                    language = language,
                    onRequestReset = { showResetConfirm = true },
                )
                2 -> ShrineSessionsTab(
                    sessions = history.sessions,
                    forceNewSessionArmed = state.forceNewSessionNext,
                    dateFormat = dateFormat,
                    language = language,
                    onStartNewSession = { viewModel.startNewSession() },
                    onRequestReset = { showResetConfirm = true },
                    onDeleteSession = { viewModel.deleteSession(it) },
                )
                else -> LazyColumn(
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

                // Live latest-batch summary card (visible right after donating, matching HV Utils _ss.node.results)
                val latestSession = history.sessions.firstOrNull()
                if (latestSession != null && state.rewardLogs.isNotEmpty()) {
                    item(key = "latest_batch_summary") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${stringResource(R.string.shr_latest_batch_title)} · ${HvDictionary.item(latestSession.itemName, language)} (×${latestSession.offeredCount})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { selectedTab = 1 }) {
                                        Text(stringResource(R.string.shr_tab_summary))
                                    }
                                }
                                ShrineSessionStatsBody(
                                    offeredCount = latestSession.offeredCount,
                                    equipmentByQuality = latestSession.equipmentByQuality,
                                    rewards = latestSession.rewards,
                                    notableEquipments = latestSession.notableEquipments.take(5),
                                    language = language,
                                )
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
                                        HvDictionary.shrineRewardMessage(log.rawMessage, language),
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
                            stringResource(R.string.shrine_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.page.handedInCredits.isNotBlank() || state.page.maxPrimaryStatBonus.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (state.page.handedInCredits.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.shr_handed_in_progress, state.page.handedInCredits),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (state.page.maxPrimaryStatBonus.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.shr_artifact_stat_cap, state.page.maxPrimaryStatBonus),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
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
                                    com.hentaiverse.app.core.ui.components.HvItemLabel(item.name, translated, style = MaterialTheme.typography.bodyLarge)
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
    }

    selectedOffering?.let { item ->
        ShrineDonateDialog(
            item = item,
            translatedName = HvDictionary.item(item.name, language),
            language = language,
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

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.shr_stats_reset_confirm_title)) },
            text = { Text(stringResource(R.string.shr_stats_reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetHistory()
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
private fun ShrineDonateDialog(
    item: ShrineOfferingEntry,
    translatedName: String,
    language: String,
    onDismiss: () -> Unit,
    onConfirm: (times: Int, rewardType: String, rewardSlot: String) -> Unit,
) {
    val maxTimes = (item.ownedQuantity / item.requiredQuantity.coerceAtLeast(1L))
        .coerceIn(1L, BazaarShrineViewModel.MAX_BATCH_COUNT.toLong())
        .toInt()
    val isNonEquip = isArtifactOrNonEquipOffering(item.name, item.itemType)
    val isCollectible = item.itemType.equals("Collectable", ignoreCase = true) ||
        item.itemType.equals("Collectible", ignoreCase = true) ||
        item.name.contains("Figurine", ignoreCase = true)
    val localizedDesc = HvDictionary.itemDescription(item.name, language) ?: item.description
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
                if (localizedDesc.isNotBlank()) {
                    Text(
                        localizedDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Clear Artifact / Collectible / Trophy info badge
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
                            when {
                                isCollectible -> R.string.shr_collectible_hint
                                isNonEquip -> R.string.shr_artifact_no_equip_hint
                                else -> R.string.shr_trophy_equip_hint
                            },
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

@Composable
private fun ShrineSummaryTab(
    summaries: List<ShrineItemSummary>,
    language: String,
    onRequestReset: () -> Unit,
) {
    val totalOffered = remember(summaries) { summaries.sumOf { it.totalOffered } }
    val totalPeerless = remember(summaries) { summaries.sumOf { it.equipmentByQuality["Peerless"] ?: 0 } }
    val totalLegendary = remember(summaries) { summaries.sumOf { it.equipmentByQuality["Legendary"] ?: 0 } }
    val totalEquipOfferings = remember(summaries) {
        summaries.filter { it.equipmentByQuality.isNotEmpty() }.sumOf { it.totalOffered }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "summary_overview") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.shr_stats_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (summaries.isNotEmpty()) {
                            TextButton(
                                onClick = onRequestReset,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_total_offered),
                            value = totalOffered.toString(),
                            subValue = null,
                            modifier = Modifier.weight(1f),
                        )
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_peerless_total),
                            value = totalPeerless.toString(),
                            subValue = if (totalEquipOfferings > 0) formatShrineDropRate(totalPeerless, totalEquipOfferings) else null,
                            modifier = Modifier.weight(1f),
                        )
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_legendary_total),
                            value = totalLegendary.toString(),
                            subValue = if (totalEquipOfferings > 0) formatShrineDropRate(totalLegendary, totalEquipOfferings) else null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (summaries.isEmpty()) {
            item(key = "summary_empty") {
                Text(
                    stringResource(R.string.shr_stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            items(summaries, key = { it.itemName }) { summary ->
                ShrineSummaryTableCard(summary = summary, language = language)
            }
        }
    }
}

@Composable
private fun ShrineSummaryMetricBox(
    label: String,
    value: String,
    subValue: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subValue != null) {
                Text(subValue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * 对齐 HV Utils `_ss.log`：按献祭物品汇总的「奖励 / 数量 / 概率」统计表格卡片。
 */
@Composable
private fun ShrineSummaryTableCard(
    summary: ShrineItemSummary,
    language: String,
) {
    val translatedItem = HvDictionary.item(summary.itemName, language)
    val isZh = language.startsWith("zh", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    translatedItem,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.shr_summary_item_subtitle, summary.totalOffered, summary.sessionCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 表头：奖励 / 数量 / 概率
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.shr_summary_col_reward),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.8f),
                )
                Text(
                    stringResource(R.string.shr_summary_col_count),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.6f),
                )
                Text(
                    stringResource(R.string.shr_summary_col_rate),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.7f),
                )
            }
            HorizontalDivider()

            // 装备品质行（按 Peerless -> Crude 顺序）
            SHRINE_EQUIPMENT_QUALITIES.forEach { quality ->
                val count = summary.equipmentByQuality[quality] ?: return@forEach
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, summary.totalOffered)
                val isHighTier = quality == "Peerless" || quality == "Legendary"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatQualityLabel(quality, isZh),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                        color = if (isHighTier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1.8f),
                    )
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(0.6f),
                    )
                    Text(
                        rate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Medium,
                        color = if (isHighTier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            // 材料/货币/加成行（按 HV Utils 顺序）
            val orderedRewards = summary.rewards.entries.sortedWith(
                compareBy<Map.Entry<String, Int>> { entry ->
                    val idx = SHRINE_REWARD_ORDER.indexOf(entry.key)
                    if (idx >= 0) idx else Int.MAX_VALUE
                }.thenByDescending { it.value },
            )
            orderedRewards.forEach { (rewardKey, count) ->
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, summary.totalOffered)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatRewardLabel(rewardKey, language),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1.8f),
                    )
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(0.6f),
                    )
                    Text(
                        rate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            // 高价值装备名展示（Peerless / Legendary / Magnificent / Exquisite）
            if (summary.notableEquipments.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.shr_summary_notable_equips),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    summary.notableEquipments.take(12).forEach { eqName ->
                        Text(
                            "• ${HvDictionary.equipment(eqName, language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShrineSessionsTab(
    sessions: List<ShrineSessionRecord>,
    forceNewSessionArmed: Boolean,
    dateFormat: SimpleDateFormat,
    language: String,
    onStartNewSession: () -> Unit,
    onRequestReset: () -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "sessions_controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onStartNewSession,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.shr_stats_new_batch), style = MaterialTheme.typography.labelMedium)
                }
                if (sessions.isNotEmpty()) {
                    TextButton(
                        onClick = onRequestReset,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (forceNewSessionArmed) {
            item(key = "new_batch_armed") {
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
        }

        if (sessions.isEmpty()) {
            item(key = "sessions_empty") {
                Text(
                    stringResource(R.string.shr_stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrineSessionStatsBody(
    offeredCount: Int,
    equipmentByQuality: Map<String, Int>,
    rewards: Map<String, Int>,
    notableEquipments: List<String>,
    language: String,
) {
    val isZh = language.startsWith("zh", ignoreCase = true)

    // Equipment Quality Summary
    if (equipmentByQuality.isNotEmpty()) {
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
                val count = equipmentByQuality[quality] ?: return@forEach
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, offeredCount)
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

    // Notable Equipment Names
    if (notableEquipments.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            notableEquipments.forEach { eqName ->
                Text(
                    "• ${HvDictionary.equipment(eqName, language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    // Material / Currency / Bonus Rewards
    if (rewards.isNotEmpty()) {
        Text(
            stringResource(R.string.shr_stats_reward_section),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            rewards.entries
                .sortedByDescending { it.value }
                .forEach { (rewardKey, count) ->
                    val rate = formatShrineDropRate(count, offeredCount)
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

@Composable
private fun ShrineSessionCard(
    session: ShrineSessionRecord,
    formattedTime: String,
    language: String,
    onDelete: () -> Unit,
) {
    val translatedItem = HvDictionary.item(session.itemName, language)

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

            ShrineSessionStatsBody(
                offeredCount = session.offeredCount,
                equipmentByQuality = session.equipmentByQuality,
                rewards = session.rewards,
                notableEquipments = session.notableEquipments.take(10),
                language = language,
            )
        }
    }
}

private fun formatQualityLabel(quality: String, isZh: Boolean): String = when (quality) {
    "Peerless" -> if (isZh) "☯无双(P装)" else "☯ Peerless"
    "Legendary" -> if (isZh) "✪传奇(L装)" else "✪ Legendary"
    "Magnificent" -> if (isZh) "✧史诗" else "✧ Magnificent"
    "Exquisite" -> if (isZh) "✦精良" else "✦ Exquisite"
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

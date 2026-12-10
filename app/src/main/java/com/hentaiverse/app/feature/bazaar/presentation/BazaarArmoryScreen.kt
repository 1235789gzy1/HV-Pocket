package com.hentaiverse.app.feature.bazaar.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipFilterEmptyState
import com.hentaiverse.app.core.ui.components.EquipmentFilterSortBar
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.components.rememberFilteredEquipment
import com.hentaiverse.app.navigation.Screen
import com.hentaiverse.app.core.ui.theme.HvColors
import com.hentaiverse.app.feature.bazaar.data.ArmoryCharmEditState
import com.hentaiverse.app.feature.bazaar.data.ArmoryCharmSlot
import com.hentaiverse.app.feature.bazaar.data.ArmoryEquipRow
import com.hentaiverse.app.feature.bazaar.data.ArmoryFilter
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyPage
import com.hentaiverse.app.feature.bazaar.data.ArmoryOrganizeAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryScreenTab
import com.hentaiverse.app.feature.bazaar.data.ArmoryStatFusePage
import com.hentaiverse.app.feature.bazaar.data.StatFusionPlanner
import com.hentaiverse.app.feature.character.data.EquipFilterState
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.feature.character.presentation.EquipmentDetailSheet
import java.text.NumberFormat
import java.util.Locale

// ─── The Armory (`?s=Bazaar&ss=am`) ───────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BazaarArmoryScreen(navController: NavController) {
    val viewModel: BazaarArmoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsState()
    // Observe price updates so salvage estimates recompute automatically when prices change
    val priceSnapshot by viewModel.priceSnapshot.collectAsState()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val isZh = HvDictionary.isZh(language)

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    // 单件强化改造详情页/护符编辑/属性融合按返回键逐层退回
    BackHandler(enabled = state.charmEdit != null || state.statFusePage != null || state.modifyPage != null) {
        when {
            state.charmEdit != null -> viewModel.closeCharmSlot()
            state.statFusePage != null -> viewModel.closeStatFuse()
            else -> viewModel.closeModifyItem()
        }
    }

    val screenTabs = listOf(
        ArmoryScreenTab.ORGANIZE to stringResource(R.string.armory_organize),
        ArmoryScreenTab.MODIFY to stringResource(R.string.armory_modify),
        ArmoryScreenTab.REPAIR to stringResource(R.string.armory_repair),
        ArmoryScreenTab.SOULBIND to stringResource(R.string.armory_soulbind),
        ArmoryScreenTab.PURCHASE to stringResource(R.string.armory_purchase),
        ArmoryScreenTab.SELL to stringResource(R.string.armory_sell),
        ArmoryScreenTab.SALVAGE to stringResource(R.string.armory_salvage),
    )

    val allFilters = listOf(
        ArmoryFilter.EQUIPPED to stringResource(R.string.eqa_armory_type_equipped),
        ArmoryFilter.NEW to stringResource(R.string.armory_type_new),
        ArmoryFilter.WEAPON_1H to stringResource(R.string.armory_type_onehanded),
        ArmoryFilter.WEAPON_2H to stringResource(R.string.armory_type_twohanded),
        ArmoryFilter.WEAPON_STAFF to stringResource(R.string.armory_type_staffs),
        ArmoryFilter.SHIELD to stringResource(R.string.armory_type_shield),
        ArmoryFilter.ARMOR_CLOTH to stringResource(R.string.armory_type_cloth),
        ArmoryFilter.ARMOR_LIGHT to stringResource(R.string.armory_type_light),
        ArmoryFilter.ARMOR_HEAVY to stringResource(R.string.armory_type_heavy),
        ArmoryFilter.SALVAGED to stringResource(R.string.armory_type_salvaged),
    )

    val visibleFilters = remember(state.page?.availableFilters, state.selectedScreen) {
        val avail = state.page?.availableFilters.orEmpty()
        if (avail.isNotEmpty()) {
            allFilters.filter { it.first in avail }
        } else {
            allFilters.filter { (f, _) ->
                when (state.selectedScreen) {
                    ArmoryScreenTab.SALVAGE -> f != ArmoryFilter.SALVAGED && f != ArmoryFilter.EQUIPPED
                    ArmoryScreenTab.MODIFY -> f != ArmoryFilter.SALVAGED
                    else -> f != ArmoryFilter.EQUIPPED
                }
            }
        }
    }

    var pendingConfirmAction by remember { mutableStateOf<Pair<String, ArmoryOrganizeAction?>?>(null) }
    var equipFilterState by remember(state.selectedScreen) { mutableStateOf(EquipFilterState()) }
    LaunchedEffect(state.selectedFilter) {
        if (equipFilterState.selectedPrefixes.isNotEmpty() || equipFilterState.selectedSuffixes.isNotEmpty()) {
            equipFilterState = equipFilterState.copy(
                selectedPrefixes = emptySet(),
                selectedSuffixes = emptySet(),
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_bazaar)) },
                actions = {
                    IconButton(
                        onClick = { viewModel.refresh() },
                        enabled = !state.isLoading && !state.isLoadingModify,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.eqa_refresh),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController, selectedIndex = 4)

            HvSubTabRow(
                tabs = screenTabs.map { it.second },
                selectedIndex = screenTabs.indexOfFirst { it.first == state.selectedScreen }.coerceAtLeast(0),
                onTabSelected = { idx -> viewModel.selectScreen(screenTabs[idx].first) },
                scrollable = true,
            )

            if (state.modifyPage == null) {
                HvSubTabRow(
                    tabs = visibleFilters.map { it.second },
                    selectedIndex = visibleFilters.indexOfFirst { it.first == state.selectedFilter }.coerceAtLeast(0),
                    onTabSelected = { idx ->
                        visibleFilters.getOrNull(idx)?.let { viewModel.selectFilter(it.first) }
                    },
                    scrollable = true,
                )
            }

            if (state.isLoading || state.isLoadingModify || state.isLoadingCharmEdit || state.isLoadingStatFuse) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.eqa_login_expired),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                return@Scaffold
            }

            state.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_action_failed, err),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatusMessage() }) {
                            Text(stringResource(R.string.eqa_close))
                        }
                    }
                }
            }

            state.statusMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatusMessage() }) {
                            Text(stringResource(R.string.eqa_close))
                        }
                    }
                }
            }

            // Stat Fusion full-screen view (with Auto-Pairing Optimizer)
            val statFusePage = state.statFusePage
            val modifyPage = state.modifyPage
            if (statFusePage != null && modifyPage != null) {
                StatFuseScreenContent(
                    modifyPage = modifyPage,
                    fusePage = statFusePage,
                    plan = state.statFusePlan,
                    isComputingPlan = state.isComputingStatFusePlan,
                    includeProtected = state.statFuseIncludeProtected,
                    minimizePeerless = state.statFuseMinimizePeerless,
                    isSubmitting = state.isLoadingStatFuse,
                    language = language,
                    isZh = isZh,
                    onBack = { viewModel.closeStatFuse() },
                    onToggleIncludeProtected = { viewModel.setStatFuseIncludeProtected(it) },
                    onToggleMinimizePeerless = { viewModel.setStatFuseMinimizePeerless(it) },
                    onComputePlan = { viewModel.computeStatFusePlan() },
                    onSacrifice = { donorId, keepOpen -> viewModel.executeStatFuse(donorId, keepOpen) },
                )
                return@Scaffold
            }

            // Single-Item Modify view
            if (modifyPage != null) {
                ArmoryModifyDetailContent(
                    modifyPage = modifyPage,
                    estimatedUpgradeCost = viewModel.estimatedUpgradeCost(modifyPage),
                    language = language,
                    isZh = isZh,
                    onBack = { viewModel.closeModifyItem() },
                    onConfirmUpgrade = { viewModel.executeUpgrade() },
                    onConfirmRepair = { replaceCharms -> viewModel.executeModifyRepair(replaceCharms) },
                    onCharmSlotClick = { slot -> viewModel.openCharmSlot(slot) },
                    onOpenStatFuse = { viewModel.openStatFuse() },
                    onOpenItemWorld = {
                        navController.navigate(Screen.BattleItemWorld.route) {
                            popUpTo(Screen.CharacterStats.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onExecuteExtraAction = { viewModel.executeExtraModifyAction(it) },
                )
                return@Scaffold
            }

            val page = state.page
            if (page == null) {
                if (state.isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@Scaffold
            }

            // Header info bar (Capacity / Balance / Soul Fragment Stock)
            val soulFragmentStock = page.itemStock["Soul Fragment"]
            if (page.inventoryUsed != null || page.creditBalance != null || (page.screen == ArmoryScreenTab.SOULBIND && soulFragmentStock != null)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page.inventoryUsed != null && page.inventoryMax != null) {
                        Text(
                            text = stringResource(R.string.eqa_armory_inv_cap, page.inventoryUsed, page.inventoryMax),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (page.storageUsed != null && page.storageMax != null) {
                        Text(
                            text = stringResource(R.string.eqa_armory_store_cap, page.storageUsed, page.storageMax),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (page.screen == ArmoryScreenTab.SOULBIND && soulFragmentStock != null) {
                        Text(
                            text = stringResource(R.string.eqa_armory_soul_fragment_stock, formatNumber(soulFragmentStock)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    page.creditBalance?.let { bal ->
                        Text(
                            text = stringResource(R.string.eqa_armory_balance, formatNumber(bal)),
                            style = MaterialTheme.typography.labelMedium,
                            color = HvColors.GoldColor,
                        )
                    }
                }
            }

            val filteredResult = rememberFilteredEquipment(
                items = page.items,
                filterState = equipFilterState,
                language = language,
                nameSelector = { it.name },
                qualitySelector = { it.quality },
            )
            val displayedItems = filteredResult.items
            val displayedIds = remember(displayedItems) { displayedItems.map { it.equipId }.toSet() }

            // Quality / Prefix / Suffix filter & sort bar
            if (page.items.isNotEmpty()) {
                EquipmentFilterSortBar(
                    state = equipFilterState,
                    facets = filteredResult.facets,
                    matchedCount = displayedItems.size,
                    totalCount = filteredResult.totalCount,
                    onStateChange = { equipFilterState = it },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
            }

            // Batch selection toolbar (not shown on Modify list where tapping opens item)
            if (page.items.isNotEmpty() && page.screen != ArmoryScreenTab.MODIFY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.selectAllUnprotected(displayedIds) },
                        label = { Text(stringResource(R.string.eqa_armory_select_unprotected)) },
                    )
                    if (page.screen == ArmoryScreenTab.SELL || page.screen == ArmoryScreenTab.SALVAGE) {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.selectBetterToSell(displayedIds) },
                            label = { Text(stringResource(R.string.eqa_armory_select_better_sell)) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.selectBetterToSalvage(displayedIds) },
                            label = { Text(stringResource(R.string.eqa_armory_select_better_salvage)) },
                        )
                    }
                    if (state.selectedIds.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.clearSelection() },
                            label = { Text(stringResource(R.string.eqa_armory_clear_selection)) },
                        )
                    }
                }
            }

            // Options row for Salvage / Repair
            if (page.screen == ArmoryScreenTab.SALVAGE && page.hasSellSalvageOption) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setSellSalvageRemains(!state.sellSalvageRemains) }
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.sellSalvageRemains,
                        onCheckedChange = { viewModel.setSellSalvageRemains(it) },
                    )
                    Text(
                        text = stringResource(R.string.eqa_armory_sell_salvage_remains),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else if (page.screen == ArmoryScreenTab.REPAIR && page.hasReplaceCharmsOption) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setReplaceCharms(!state.replaceCharms) }
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.replaceCharms,
                        onCheckedChange = { viewModel.setReplaceCharms(it) },
                    )
                    Text(
                        text = stringResource(R.string.eqa_armory_replace_charms),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // Equipment List
            if (page.items.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.eqa_armory_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (displayedItems.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    EquipFilterEmptyState(onReset = { equipFilterState = equipFilterState.reset() })
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(displayedItems, key = { it.equipId }) { row ->
                        // Depend on priceSnapshot.updatedAtMillis so salvage value updates when prices change
                        val salvageVal = remember(row, priceSnapshot.updatedAtMillis, state.selectedScreen) {
                            viewModel.estimatedSalvageValue(row)
                        }
                        val sellVal = viewModel.sellPriceOf(row)
                        ArmoryEquipRowCard(
                            row = row,
                            screen = page.screen,
                            selected = row.equipId in state.selectedIds,
                            sellPrice = sellVal,
                            salvageValue = salvageVal,
                            language = language,
                            isZh = isZh,
                            onRowClick = {
                                if (page.screen == ArmoryScreenTab.MODIFY) {
                                    viewModel.openModifyItem(row.equipId)
                                } else {
                                    viewModel.toggleSelect(row.equipId)
                                }
                            },
                            onInfoClick = {
                                viewModel.cacheInlineDetail(row.inlineDetail)
                                navController.navigate(Screen.EquipmentDetail.createRoute(row.equipId, row.equipKey))
                            },
                        )
                    }
                }
            }

            // Bottom Action Bar when items are selected
            if (state.selectedIds.isNotEmpty() && page.screen != ArmoryScreenTab.MODIFY) {
                val selectedRows = page.items.filter { it.equipId in state.selectedIds }
                val totalCredits = selectedRows.sumOf { it.credits ?: 0L }
                val totalMats = linkedMapOf<String, Long>()
                selectedRows.forEach { r ->
                    r.materials.forEach { (m, c) -> totalMats[m] = (totalMats[m] ?: 0L) + c }
                }

                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.eqa_armory_selected_count, state.selectedIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (totalCredits > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_armory_total_credits, formatNumber(totalCredits)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HvColors.GoldColor,
                                )
                            }
                        }

                        if (totalMats.isNotEmpty()) {
                            val hasInsufficient = totalMats.any { (k, need) ->
                                val st = page.itemStock[k]
                                st != null && st < need
                            }
                            val stockTemplate = stringResource(R.string.eqa_modify_mat_stock, "__STOCK__")
                            val matSummary = totalMats.entries.joinToString(", ") { (k, v) ->
                                val stockStr = page.itemStock[k]?.let { s ->
                                    " (${stockTemplate.replace("__STOCK__", formatNumber(s))})"
                                }.orEmpty()
                                "${v}x ${HvDictionary.item(k, language)}$stockStr"
                            }
                            Text(
                                text = "${stringResource(R.string.eqa_armory_total_materials)} $matSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (page.screen == ArmoryScreenTab.ORGANIZE) {
                            val orgActions = listOf(
                                ArmoryOrganizeAction.PIN to stringResource(R.string.eqa_armory_organize_pin),
                                ArmoryOrganizeAction.UNPIN to stringResource(R.string.eqa_armory_organize_unpin),
                                ArmoryOrganizeAction.STORE to stringResource(R.string.eqa_armory_organize_store),
                                ArmoryOrganizeAction.UNSTORE to stringResource(R.string.eqa_armory_organize_unstore),
                                ArmoryOrganizeAction.PROTECT to stringResource(R.string.eqa_armory_organize_protect),
                                ArmoryOrganizeAction.LOCK to stringResource(R.string.eqa_armory_organize_lock),
                                ArmoryOrganizeAction.CLEAR_PROTECT_LOCK to stringResource(R.string.eqa_armory_organize_unlock),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                orgActions.forEach { (action, label) ->
                                    OutlinedButton(onClick = { pendingConfirmAction = label to action }) {
                                        Text(label)
                                    }
                                }
                            }
                        } else {
                            val actionLabel = when (page.screen) {
                                ArmoryScreenTab.SOULBIND -> stringResource(R.string.eqa_armory_submit_soulbind)
                                ArmoryScreenTab.REPAIR -> stringResource(R.string.eqa_armory_submit_repair)
                                ArmoryScreenTab.SELL -> stringResource(R.string.eqa_armory_submit_sell)
                                ArmoryScreenTab.SALVAGE -> stringResource(R.string.eqa_armory_submit_salvage)
                                ArmoryScreenTab.PURCHASE -> stringResource(R.string.eqa_armory_submit_purchase)
                                else -> page.submitLabel.ifBlank {
                                    screenTabs.firstOrNull { it.first == page.screen }?.second ?: page.screen.screenParam
                                }
                            }
                            Button(
                                onClick = { pendingConfirmAction = actionLabel to null },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(actionLabel)
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog for batch Armory actions
    pendingConfirmAction?.let { (actionLabel, organizeAction) ->
        val selectedRows = state.page?.items.orEmpty().filter { it.equipId in state.selectedIds }
        val highValueCount = selectedRows.count { it.quality.isHighValue }
        AlertDialog(
            onDismissRequest = { pendingConfirmAction = null },
            title = { Text(stringResource(R.string.eqa_armory_confirm_title, actionLabel)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.eqa_armory_confirm_body, actionLabel, state.selectedIds.size))
                    if (highValueCount > 0 && state.selectedScreen in setOf(ArmoryScreenTab.SELL, ArmoryScreenTab.SALVAGE)) {
                        Text(
                            text = stringResource(R.string.eqa_armory_confirm_high_value_warn, highValueCount),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmAction = null
                        viewModel.executeBatchAction(organizeAction)
                    },
                ) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmAction = null }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    // Charm Slot Editor dialog
    state.charmEdit?.let { edit ->
        CharmEditDialog(
            editState = edit,
            language = language,
            isSubmitting = state.isLoadingCharmEdit,
            onDismiss = { viewModel.closeCharmSlot() },
            onApply = { charmVal, pouchVal -> viewModel.submitCharmEdit(charmVal, pouchVal) },
        )
    }

    // Stat Fusion is rendered full-screen above when state.statFusePage != null

    // Shared Equipment Detail Sheet
    if (state.detailSheetOpen) {
        EquipmentDetailSheet(
            detail = state.activeDetail,
            isLoading = state.isLoadingDetail,
            errorMessage = state.detailError,
            language = language,
            onDismiss = { viewModel.dismissDetailSheet() },
        )
    }
}

@Composable
private fun ArmoryEquipRowCard(
    row: ArmoryEquipRow,
    screen: ArmoryScreenTab,
    selected: Boolean,
    sellPrice: Long?,
    salvageValue: Long,
    language: String,
    isZh: Boolean,
    onRowClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val translated = HvDictionary.equipment(row.name, language)
    val badges = buildString {
        if (row.isEquipped) append("🗡️")
        if (row.isPinned) append("📌")
        if (row.isStored) append("📦")
        if (row.isProtected) append("🛡️")
        if (row.isLocked) append("🔒")
    }
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        row.quality != EquipmentQuality.UNKNOWN -> row.quality.color.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() },
        colors = CardDefaults.cardColors(containerColor = bgColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (screen != ArmoryScreenTab.MODIFY) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onRowClick() },
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                if (badges.isNotEmpty()) {
                    Text(
                        text = badges,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                EquipmentStyledName(
                    rawName = row.name,
                    quality = row.quality,
                    language = language,
                    detail = row.inlineDetail,
                    nameStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    showEnglishSubtitle = isZh,
                )

                // Value / Price / Tier comparison row
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (screen) {
                        ArmoryScreenTab.SELL, ArmoryScreenTab.SALVAGE -> {
                            val salvageBetter = sellPrice != null && salvageValue > sellPrice
                            sellPrice?.let { sp ->
                                Text(
                                    text = stringResource(R.string.eqa_armory_sell_value, formatNumber(sp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!salvageBetter) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (!salvageBetter) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                            if (salvageValue > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_armory_salvage_value, formatNumber(salvageValue)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (salvageBetter) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (salvageBetter) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                        ArmoryScreenTab.PURCHASE -> {
                            row.credits?.let { price ->
                                val profitable = salvageValue > price
                                Text(
                                    text = stringResource(R.string.eqa_armory_purchase_price, formatNumber(price)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (salvageValue > 0L) {
                                    Text(
                                        text = stringResource(R.string.eqa_armory_salvage_value, formatNumber(salvageValue)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (profitable) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (profitable) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        else -> {
                            if (row.extraColumnText.isNotBlank()) {
                                Text(
                                    text = row.extraColumnText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Materials preview (for Repair / Salvage / Soulbind)
                if (row.materials.isNotEmpty()) {
                    val matStr = row.materials.entries.joinToString(", ") { (k, v) ->
                        "${v}x ${HvDictionary.item(k, language)}"
                    }
                    Text(
                        text = matStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onInfoClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.eqa_info),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ArmoryModifyDetailContent(
    modifyPage: ArmoryModifyPage,
    estimatedUpgradeCost: Long,
    language: String,
    isZh: Boolean,
    onBack: () -> Unit,
    onConfirmUpgrade: () -> Unit,
    onConfirmRepair: (replaceCharms: Boolean) -> Unit,
    onCharmSlotClick: (ArmoryCharmSlot) -> Unit,
    onOpenStatFuse: () -> Unit,
    onOpenItemWorld: () -> Unit,
    onExecuteExtraAction: (ArmoryModifyAction) -> Unit,
) {
    var showUpgradeConfirm by remember { mutableStateOf(false) }
    var showRepairConfirm by remember { mutableStateOf(false) }
    var repairReplaceCharms by remember { mutableStateOf(true) }
    var pendingExtraAction by remember { mutableStateOf<ArmoryModifyAction?>(null) }

    val translatedName = HvDictionary.equipment(modifyPage.name, language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Back bar + Styled Equipment Title (with Quality + Level/Tier + Excellence Rating)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.eqa_modify_back),
                )
            }
            EquipmentStyledName(
                rawName = modifyPage.name.ifBlank { stringResource(R.string.eqa_modify_title) },
                quality = modifyPage.quality,
                language = language,
                detail = modifyPage.detail,
                nameStyle = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                showEnglishSubtitle = isZh,
                modifier = Modifier.weight(1f),
            )
        }

        // Upgrade + Repair + Item World Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (modifyPage.upgradeTierText.isNotBlank()) {
                    val localizedTier = if (isZh) {
                        modifyPage.upgradeTierText.replace("Upgrade Tier:", "强化等级：", ignoreCase = true)
                    } else modifyPage.upgradeTierText
                    Text(
                        text = localizedTier,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (modifyPage.upgradeMatRows.isNotEmpty() || modifyPage.upgradeMaterials.isNotEmpty() || modifyPage.upgradeCredits > 0L) {
                    if (modifyPage.upgradeMatRows.isNotEmpty()) {
                        modifyPage.upgradeMatRows.forEach { matRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${matRow.required}x ${HvDictionary.item(matRow.name, language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (matRow.isInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (matRow.isInsufficient) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                matRow.stock?.let { st ->
                                    Text(
                                        text = stringResource(R.string.eqa_modify_mat_stock, formatNumber(st)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (matRow.isInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        modifyPage.upgradeMaterials.forEach { (mat, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(text = HvDictionary.item(mat, language), style = MaterialTheme.typography.bodySmall)
                                Text(text = "${count}x", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (modifyPage.upgradeCredits > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.currency_credits), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${formatNumber(modifyPage.upgradeCredits)} C",
                                style = MaterialTheme.typography.bodySmall,
                                color = HvColors.GoldColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (estimatedUpgradeCost > 0L) {
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.eqa_modify_upgrade_cost, formatNumber(estimatedUpgradeCost)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (!modifyPage.canUpgrade && modifyPage.upgradeDisabledReason.isNotBlank()) {
                    Text(
                        text = localizeModifyDisabledReason(modifyPage.upgradeDisabledReason, isZh),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = { showUpgradeConfirm = true },
                    enabled = modifyPage.canUpgrade,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (modifyPage.canUpgrade) stringResource(R.string.eqa_modify_upgrade_btn)
                        else if (modifyPage.upgradeMatRows.isEmpty() && modifyPage.upgradeMaterials.isEmpty()) {
                            stringResource(R.string.eqa_modify_fully_upgraded)
                        } else {
                            stringResource(R.string.eqa_modify_upgrade_btn)
                        },
                    )
                }

                if (modifyPage.canRepairOnModify) {
                    OutlinedButton(
                        onClick = { showRepairConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_modify_repair_btn))
                    }
                }

                modifyPage.itemWorldInfo?.let { iw ->
                    HorizontalDivider(thickness = 0.5.dp)
                    if (iw.iwLevel > 0) {
                        Text(
                            text = stringResource(
                                R.string.eqa_modify_itemworld_info,
                                iw.iwLevel,
                                iw.rounds,
                                iw.monsterLevel,
                                iw.reqWorldSeeds,
                                iw.hasWorldSeeds,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!iw.canEnter && iw.disabledReason.isNotBlank()) {
                        Text(
                            text = localizeModifyDisabledReason(iw.disabledReason, isZh),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenItemWorld,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_modify_itemworld_btn))
                    }
                }
            }
        }

        // Extra actions (Reforge / Forge / Enchant forms)
        if (modifyPage.extraActions.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_modify_actions),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    modifyPage.extraActions.forEach { action ->
                        OutlinedButton(
                            onClick = { pendingExtraAction = action },
                            enabled = action.enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(HvDictionary.equipTerm(action.label, language))
                        }
                    }
                }
            }
        }

        // Interactive Charm slots
        if (modifyPage.charmSlots.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_modify_charms),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (modifyPage.charmPoints.isNotBlank()) {
                            Text(
                                text = modifyPage.charmPoints,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    modifyPage.charmSlots.forEach { slot ->
                        val charmLabel = slot.charmName?.let { HvDictionary.equipTerm(it, language) }
                            ?: stringResource(R.string.eqa_empty_slot)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (slot.isPouchDamaged) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCharmSlotClick(slot) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${slot.slotNumber} $charmLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (slot.charmName != null) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (slot.charmName != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (slot.isPouchDamaged) {
                                        Text(
                                            text = stringResource(R.string.eqa_modify_pouch_damaged),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                val meta = listOfNotNull(
                                    slot.conditionText,
                                    slot.pouchName?.let { HvDictionary.item(it, language) },
                                ).joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (slot.isPouchDamaged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Base Stat Rolls + Stat Fusion entry
        if (modifyPage.baseRolls.isNotEmpty() || modifyPage.statFuseUrl != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_modify_base_rolls),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    HorizontalDivider()
                    modifyPage.baseRolls.forEach { (stat, roll) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = roll,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (modifyPage.statFuseUrl != null) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onOpenStatFuse,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.eqa_modify_stat_fuse_btn))
                        }
                    }
                }
            }
        }

        // Equipment stats summary
        modifyPage.detail?.let { detail ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detail.category.isNotBlank()) {
                            AssistChip(onClick = {}, label = { Text(HvDictionary.equipTerm(detail.category, language)) })
                        }
                        if (detail.tradeStatus.isNotBlank()) {
                            AssistChip(onClick = {}, label = { Text(HvDictionary.equipTerm(detail.tradeStatus, language)) })
                        }
                    }
                    detail.combatStats.forEach { stat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stat.value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    detail.statGroups.forEach { group ->
                        HorizontalDivider()
                        Text(
                            text = HvDictionary.equipTerm(group.title, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        group.entries.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = HvDictionary.equipTerm(entry.label, language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = entry.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUpgradeConfirm) {
        AlertDialog(
            onDismissRequest = { showUpgradeConfirm = false },
            title = { Text(stringResource(R.string.eqa_modify_confirm_upgrade)) },
            text = { Text(stringResource(R.string.eqa_modify_confirm_upgrade_body, translatedName)) },
            confirmButton = {
                Button(onClick = {
                    showUpgradeConfirm = false
                    onConfirmUpgrade()
                }) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpgradeConfirm = false }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    if (showRepairConfirm) {
        AlertDialog(
            onDismissRequest = { showRepairConfirm = false },
            title = { Text(stringResource(R.string.eqa_modify_repair_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(translatedName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { repairReplaceCharms = !repairReplaceCharms },
                    ) {
                        Checkbox(checked = repairReplaceCharms, onCheckedChange = { repairReplaceCharms = it })
                        Text(stringResource(R.string.eqa_armory_replace_charms), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showRepairConfirm = false
                    onConfirmRepair(repairReplaceCharms)
                }) { Text(stringResource(R.string.eqa_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRepairConfirm = false }) { Text(stringResource(R.string.eqa_cancel)) }
            },
        )
    }

    pendingExtraAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingExtraAction = null },
            title = { Text(stringResource(R.string.eqa_armory_confirm_title, HvDictionary.equipTerm(action.label, language))) },
            text = { Text(translatedName) },
            confirmButton = {
                Button(onClick = {
                    pendingExtraAction = null
                    onExecuteExtraAction(action)
                }) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExtraAction = null }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }
}

private fun localizeModifyDisabledReason(raw: String, isZh: Boolean): String {
    if (!isZh || raw.isBlank()) return raw
    return when {
        raw.contains("clear an additional floor in the Item World", ignoreCase = true) ->
            "需要先在道具界通关更多层数才能继续升级。"
        raw.contains("already at maximum", ignoreCase = true) ->
            "该装备已达最高强化等级。"
        raw.contains("insufficient", ignoreCase = true) || raw.contains("additional materials", ignoreCase = true) ->
            "升级或修理材料不足。"
        raw.contains("equipped", ignoreCase = true) && raw.contains("Item World", ignoreCase = true) ->
            "无法进入当前已装备物品的道具界。"
        else -> raw
    }
}

@Composable
private fun CharmEditDialog(
    editState: ArmoryCharmEditState,
    language: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onApply: (charmValue: String, pouchValue: String) -> Unit,
) {
    var selectedCharm by remember(editState) {
        mutableStateOf(editState.charms.firstOrNull { it.isSelected }?.value ?: "0")
    }
    var selectedPouch by remember(editState) {
        mutableStateOf(editState.pouches.firstOrNull { it.isSelected }?.value ?: "0")
    }
    val charmCp = editState.charms.firstOrNull { it.value == selectedCharm }?.cpCost ?: 0
    val pouchCp = if (selectedCharm == "0") 0 else (editState.pouches.firstOrNull { it.value == selectedPouch }?.cpCost ?: 0)
    val totalCp = editState.otherSlotsCp + charmCp + pouchCp
    val overCp = editState.maxCp > 0 && totalCp > editState.maxCp

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.eqa_modify_charm_edit_title, editState.slotNumber)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (editState.maxCp > 0) {
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_cp_usage, totalCp, editState.maxCp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overCp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }

                Text(
                    text = stringResource(R.string.eqa_modify_charm_select_charm),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                editState.charms.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !opt.isDisabled) { selectedCharm = opt.value }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedCharm == opt.value,
                            onClick = { if (!opt.isDisabled) selectedCharm = opt.value },
                            enabled = !opt.isDisabled,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = HvDictionary.equipTerm(opt.name, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (opt.isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                            )
                            if (opt.isDisabled && opt.disabledReason.isNotBlank()) {
                                Text(
                                    text = opt.disabledReason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                )
                            }
                        }
                        if (opt.cpCost > 0) {
                            Text("${opt.cpCost} CP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                if (editState.pouches.isNotEmpty() && selectedCharm != "0") {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_select_pouch),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    editState.pouches.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !opt.isDisabled) { selectedPouch = opt.value }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedPouch == opt.value,
                                onClick = { if (!opt.isDisabled) selectedPouch = opt.value },
                                enabled = !opt.isDisabled,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = HvDictionary.item(opt.name, language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (opt.isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                                )
                                if (opt.isDisabled && opt.disabledReason.isNotBlank()) {
                                    Text(
                                        text = opt.disabledReason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Text("${opt.cpCost} CP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedCharm, selectedPouch) },
                enabled = !isSubmitting && !overCp,
            ) {
                Text(stringResource(R.string.eqa_modify_charm_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_cancel)) }
        },
    )
}

@Composable
private fun StatFuseScreenContent(
    modifyPage: ArmoryModifyPage,
    fusePage: ArmoryStatFusePage,
    plan: StatFusionPlanner.OptimalFusionPlan?,
    isComputingPlan: Boolean,
    includeProtected: Boolean,
    minimizePeerless: Boolean,
    isSubmitting: Boolean,
    language: String,
    isZh: Boolean,
    onBack: () -> Unit,
    onToggleIncludeProtected: (Boolean) -> Unit,
    onToggleMinimizePeerless: (Boolean) -> Unit,
    onComputePlan: () -> Unit,
    onSacrifice: (Long, Boolean) -> Unit,
) {
    val targetBaseStats = remember(modifyPage.detail) {
        StatFusionPlanner.extractBaseStats(modifyPage.detail)
    }
    val donorBaseStatsMap = remember(fusePage.donors) {
        fusePage.donors.associate { it.equipId to StatFusionPlanner.extractBaseStats(it.inlineDetail) }
    }
    val donorPreviewMap = remember(targetBaseStats, donorBaseStatsMap) {
        if (targetBaseStats.isEmpty()) {
            emptyMap()
        } else {
            donorBaseStatsMap.mapValues { (_, attrs) ->
                if (attrs.isEmpty()) null else StatFusionPlanner.calcPreview(targetBaseStats, attrs)
            }
        }
    }

    var selectedDonor by remember(fusePage.targetEquipId, fusePage.donors) {
        mutableStateOf<ArmoryEquipRow?>(null)
    }
    var expandedStepIdx by remember(plan) { mutableStateOf<Int?>(null) }
    var pendingSacrifice by remember { mutableStateOf<Triple<Long, String, Boolean>?>(null) }

    val activePreview: Map<String, StatFusionPlanner.StatDelta>? = remember(selectedDonor, plan, targetBaseStats) {
        val sel = selectedDonor
        if (sel != null) {
            donorPreviewMap[sel.equipId]?.changes
        } else if (plan != null && plan.steps.isNotEmpty()) {
            targetBaseStats.mapValues { (k, before) ->
                val after = plan.finalAttrs[k] ?: before
                StatFusionPlanner.StatDelta(key = k, before = before, gain = (after - before).coerceAtLeast(0))
            }
        } else {
            null
        }
    }

    val maxedCount = targetBaseStats.values.count { it >= StatFusionPlanner.MAX_BASE_ROLL }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Back row
        item(key = "fuse_back") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.eqa_stat_fuse_back), style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    text = stringResource(R.string.eqa_modify_stat_fuse_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Target Equipment + Base Stat Rolls Card
        item(key = "fuse_target") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EquipmentStyledName(
                        rawName = modifyPage.name,
                        quality = modifyPage.quality,
                        language = language,
                        detail = modifyPage.detail,
                        nameStyle = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        showEnglishSubtitle = isZh,
                    )
                    if (targetBaseStats.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.eqa_stat_fuse_target_rolls, maxedCount, targetBaseStats.size),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val entries = targetBaseStats.entries.toList()
                        entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { (key, valInt) ->
                                    val delta = activePreview?.get(key)
                                    val statLabel = translateFusionStatKey(key, language)
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = statLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (delta != null && delta.gain > 0) {
                                            Text(
                                                text = "${delta.before}→${delta.after} (+${delta.gain})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = HvColors.GoldColor,
                                            )
                                        } else {
                                            Text(
                                                text = valInt.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (valInt >= StatFusionPlanner.MAX_BASE_ROLL) {
                                                    HvColors.RarityUncommon
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Auto-Pairing Optimizer Card
        item(key = "fuse_auto_plan") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_stat_fuse_auto_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.eqa_stat_fuse_auto_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = minimizePeerless,
                            onClick = { onToggleMinimizePeerless(!minimizePeerless) },
                            label = { Text(stringResource(R.string.eqa_stat_fuse_opt_min_peerless), style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = includeProtected,
                            onClick = { onToggleIncludeProtected(!includeProtected) },
                            label = { Text(stringResource(R.string.eqa_stat_fuse_opt_include_protected), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Button(
                        onClick = {
                            selectedDonor = null
                            onComputePlan()
                        },
                        enabled = !isComputingPlan && !isSubmitting && fusePage.donors.isNotEmpty() && targetBaseStats.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isComputingPlan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.eqa_stat_fuse_auto_computing))
                        } else {
                            Text(stringResource(R.string.eqa_stat_fuse_auto_run))
                        }
                    }

                    if (plan != null) {
                        HorizontalDivider()
                        if (plan.steps.isEmpty()) {
                            Text(
                                text = stringResource(R.string.eqa_stat_fuse_plan_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.eqa_stat_fuse_plan_summary,
                                        plan.steps.size,
                                        plan.totalGain,
                                        plan.peerlessUsed,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (plan.isMaxed) {
                                    Surface(
                                        color = HvColors.RarityUncommon.copy(alpha = 0.2f),
                                        shape = MaterialTheme.shapes.extraSmall,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.eqa_stat_fuse_plan_maxed),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = HvColors.RarityUncommon,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            if (plan.totalCredits > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_plan_credits, formatNumber(plan.totalCredits)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HvColors.GoldColor,
                                )
                            }

                            plan.steps.forEach { step ->
                                val donorRow = fusePage.donors.firstOrNull { it.equipId == step.donor.equipId }
                                val isExpanded = expandedStepIdx == step.stepIndex
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedStepIdx = if (isExpanded) null else step.stepIndex
                                        },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.eqa_stat_fuse_step_label, step.stepIndex),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (step.donor.isProtected) {
                                                    Text("🛡️", style = MaterialTheme.typography.labelSmall)
                                                }
                                                Text(
                                                    text = stringResource(R.string.eqa_stat_fuse_gain_badge, step.preview.totalGain),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = HvColors.GoldColor,
                                                )
                                            }
                                        }
                                        EquipmentStyledName(
                                            rawName = step.donor.name,
                                            quality = step.donor.quality,
                                            language = language,
                                            detail = donorRow?.inlineDetail,
                                            nameStyle = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            showEnglishSubtitle = isZh,
                                        )
                                        if (step.donor.creditsCost > 0L) {
                                            Text(
                                                text = "${formatNumber(step.donor.creditsCost)} C",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (isExpanded) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                            step.preview.changes.values.filter { it.gain > 0 }.forEach { delta ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = translateFusionStatKey(delta.key, language),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = "${delta.before} → ${delta.after} (+${delta.gain})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = HvColors.GoldColor,
                                                    )
                                                }
                                            }
                                        }
                                        if (step.stepIndex == 1) {
                                            if (step.donor.isProtected) {
                                                Text(
                                                    text = stringResource(R.string.eqa_stat_fuse_protected_blocked),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            } else {
                                                Button(
                                                    onClick = {
                                                        pendingSacrifice = Triple(step.donor.equipId, step.donor.name, true)
                                                    },
                                                    enabled = !isSubmitting,
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(stringResource(R.string.eqa_stat_fuse_execute_next))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Manual donor list header
        item(key = "fuse_donors_header") {
            Text(
                text = stringResource(R.string.eqa_stat_fuse_all_donors, fusePage.donors.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (fusePage.donors.isEmpty()) {
            item(key = "fuse_empty") {
                Text(
                    text = stringResource(R.string.eqa_modify_stat_fuse_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(fusePage.donors, key = { it.equipId }) { donor ->
                val isSelected = selectedDonor?.equipId == donor.equipId
                val preview = donorPreviewMap[donor.equipId]
                val isProtected = donor.isProtected || donor.isLocked || donor.isCheckboxDisabled
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isSubmitting) {
                            selectedDonor = if (isSelected) null else donor
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                EquipmentStyledName(
                                    rawName = donor.name,
                                    quality = donor.quality,
                                    language = language,
                                    detail = donor.inlineDetail,
                                    nameStyle = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    showEnglishSubtitle = isZh,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (preview != null) {
                                    Text(
                                        text = stringResource(R.string.eqa_stat_fuse_gain_badge, preview.totalGain),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = HvColors.GoldColor,
                                    )
                                }
                                donor.credits?.let { c ->
                                    Text(
                                        text = "${formatNumber(c)} C",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isProtected) {
                                    Text("🛡️", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isSelected) {
                            if (preview != null) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_preview_gain, preview.totalGain),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (isProtected) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_protected_blocked),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else {
                                Button(
                                    onClick = {
                                        pendingSacrifice = Triple(donor.equipId, donor.name, false)
                                    },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.eqa_stat_fuse_sacrifice_btn))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingSacrifice?.let { (donorId, donorName, keepOpen) ->
        AlertDialog(
            onDismissRequest = { pendingSacrifice = null },
            title = { Text(stringResource(R.string.eqa_modify_stat_fuse_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.eqa_modify_stat_fuse_confirm_body,
                        HvDictionary.equipment(donorName, language),
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSacrifice = null
                        onSacrifice(donorId, keepOpen)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.eqa_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingSacrifice = null }) { Text(stringResource(R.string.eqa_cancel)) }
            },
        )
    }
}

private fun translateFusionStatKey(key: String, language: String): String {
    if (key == "Physical Damage") {
        return if (HvDictionary.isZh(language)) "物理伤害" else "Physical Damage"
    }
    if (key.contains(": ")) {
        val group = key.substringBefore(": ")
        val stat = key.substringAfter(": ")
        return "${HvDictionary.equipTerm(group, language)} · ${HvDictionary.equipTerm(stat, language)}"
    }
    return HvDictionary.equipTerm(key, language)
}

private fun formatNumber(value: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(value)

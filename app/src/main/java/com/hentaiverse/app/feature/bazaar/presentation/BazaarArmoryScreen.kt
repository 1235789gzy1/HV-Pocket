package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.navigation.Screen
import com.hentaiverse.app.core.ui.theme.HvColors
import com.hentaiverse.app.feature.bazaar.data.ArmoryEquipRow
import com.hentaiverse.app.feature.bazaar.data.ArmoryFilter
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyPage
import com.hentaiverse.app.feature.bazaar.data.ArmoryOrganizeAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryScreenTab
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

            if (state.isLoading || state.isLoadingModify) {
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

            // Single-Item Modify view
            val modifyPage = state.modifyPage
            if (modifyPage != null) {
                ArmoryModifyDetailContent(
                    modifyPage = modifyPage,
                    estimatedUpgradeCost = viewModel.estimatedUpgradeCost(modifyPage),
                    language = language,
                    isZh = isZh,
                    onBack = { viewModel.closeModifyItem() },
                    onConfirmUpgrade = { viewModel.executeUpgrade() },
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

            // Header info bar (Capacity / Balance)
            if (page.inventoryUsed != null || page.creditBalance != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    page.creditBalance?.let { bal ->
                        Text(
                            text = stringResource(R.string.eqa_armory_balance, formatNumber(bal)),
                            style = MaterialTheme.typography.labelMedium,
                            color = HvColors.GoldColor,
                        )
                    }
                }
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
                        onClick = { viewModel.selectAllUnprotected() },
                        label = { Text(stringResource(R.string.eqa_armory_select_unprotected)) },
                    )
                    if (page.screen == ArmoryScreenTab.SELL || page.screen == ArmoryScreenTab.SALVAGE) {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.selectBetterToSell() },
                            label = { Text(stringResource(R.string.eqa_armory_select_better_sell)) },
                        )
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.selectBetterToSalvage() },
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
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(page.items, key = { it.equipId }) { row ->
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
                            val matSummary = totalMats.entries.joinToString(", ") { (k, v) ->
                                "${v}x ${HvDictionary.item(k, language)}"
                            }
                            Text(
                                text = "${stringResource(R.string.eqa_armory_total_materials)} $matSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            val actionLabel = page.submitLabel.ifBlank {
                                screenTabs.firstOrNull { it.first == page.screen }?.second ?: page.screen.screenParam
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
                    levelOrTier = row.inlineDetail?.levelOrTier,
                    tradeStatus = row.inlineDetail?.tradeStatus,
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
    onExecuteExtraAction: (ArmoryModifyAction) -> Unit,
) {
    var showUpgradeConfirm by remember { mutableStateOf(false) }
    var pendingExtraAction by remember { mutableStateOf<ArmoryModifyAction?>(null) }

    val translatedName = HvDictionary.equipment(modifyPage.name, language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Back bar + Item title
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.eqa_modify_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = translatedName.ifBlank { stringResource(R.string.eqa_modify_title) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (modifyPage.quality != EquipmentQuality.UNKNOWN) modifyPage.quality.color else MaterialTheme.colorScheme.onSurface,
                )
                if (isZh && translatedName != modifyPage.name && modifyPage.name.isNotBlank()) {
                    Text(
                        text = modifyPage.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Upgrade card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (modifyPage.upgradeTierText.isNotBlank()) {
                    Text(
                        text = modifyPage.upgradeTierText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (modifyPage.upgradeMaterials.isNotEmpty() || modifyPage.upgradeCredits > 0L) {
                    modifyPage.upgradeMaterials.forEach { (mat, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.item(mat, language),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "${count}x",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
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
                Button(
                    onClick = { showUpgradeConfirm = true },
                    enabled = modifyPage.canUpgrade,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        modifyPage.upgradeButtonText.ifBlank {
                            if (modifyPage.canUpgrade) stringResource(R.string.eqa_modify_upgrade_btn)
                            else stringResource(R.string.eqa_modify_fully_upgraded)
                        },
                    )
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

        // Charm slots
        if (modifyPage.charmSlots.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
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
                    HorizontalDivider()
                    modifyPage.charmSlots.forEach { slot ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "#${slot.slotNumber} ${slot.charmName ?: stringResource(R.string.eqa_empty_slot)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (slot.charmName != null) FontWeight.Medium else FontWeight.Normal,
                                color = if (slot.charmName != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val meta = listOfNotNull(slot.conditionText, slot.pouchName).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Base Stat Rolls
        if (modifyPage.baseRolls.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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

    pendingExtraAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingExtraAction = null },
            title = { Text(stringResource(R.string.eqa_armory_confirm_title, action.label)) },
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

private fun formatNumber(value: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(value)

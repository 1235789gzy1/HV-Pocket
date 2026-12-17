package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.ui.layout.rememberLandscapeHeaderCollapsible
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.BattleSlotEntry
import com.hentaiverse.app.feature.character.data.InventoryCategory
import com.hentaiverse.app.feature.character.data.InventoryItemEntry
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/** CHARACTER → 物品 (ss=it) — 实时物品栏 + 战斗快捷栏装备/卸下 + 市场参考估值 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CharacterInventoryScreen(navController: NavController) {
    val viewModel: CharacterInventoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val isLandscape = LocalIsLandscape.current
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    var activeSection by remember { mutableIntStateOf(0) } // 0 = Inventory, 1 = Battle Slots
    var slotToEquipItem by remember { mutableStateOf<BattleSlotEntry?>(null) }
    var itemToEquipSlot by remember { mutableStateOf<InventoryItemEntry?>(null) }

    val filteredItems = remember(state.items, state.searchQuery, state.selectedCategory, language) {
        val q = state.searchQuery.trim().lowercase()
        state.items.filter { item ->
            val catOk = state.selectedCategory == null || item.entry.category == state.selectedCategory
            val queryOk = q.isEmpty() ||
                item.entry.name.lowercase().contains(q) ||
                HvDictionary.item(item.entry.name, language).lowercase().contains(q)
            catOk && queryOk
        }
    }

    val groupedItems = remember(filteredItems) {
        filteredItems.groupBy { it.entry.category }
    }

    val presentCategories = remember(state.items) {
        InventoryCategory.entries.filter { cat -> state.items.any { it.entry.category == cat } }
    }

    val stockByItemId = remember(state.items) {
        state.items.associate { it.entry.itemId to it.entry.quantity }
    }
    val stockByName = remember(state.items) {
        state.items.associate { it.entry.name to it.entry.quantity }
    }
    val equippedSlotsByItemId = remember(state.battleSlots) {
        state.battleSlots
            .filter { it.isOccupied && it.itemId.isNotBlank() }
            .groupBy { it.itemId }
    }
    val groupedSlots = remember(state.battleSlots) {
        listOf(
            InventoryCategory.RESTORATIVES,
            InventoryCategory.SCROLLS,
            InventoryCategory.INFUSIONS,
        ).mapNotNull { cat ->
            val slots = state.battleSlots.filter { it.acceptedCategory == cat }
            if (slots.isEmpty()) null else cat to slots
        }
    }

    Scaffold { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.isLoggedIn) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_character)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                CharacterSubTabRow(navController, selectedLogicalIndex = 4)
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            // 统一滚动头部：标题栏、二级标签、库存总估值、库存/快捷栏切换均随列表自然滚出，最终顶部仅吸顶保留分类筛选
            val inventoryTopChrome: LazyListScope.() -> Unit = {
                item(key = "inv_top_chrome") {
                    Column(Modifier.fillMaxWidth()) {
                        TopAppBar(
                            expandedHeight = 44.dp,
                            title = { Text(stringResource(R.string.nav_character)) },
                            actions = {
                                IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                        )
                        CharacterSubTabRow(navController, selectedLogicalIndex = 4)

                        state.errorMessage?.let { err ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            ) {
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

                        state.statusMessage?.let { msg ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        msg,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { viewModel.clearStatusMessage() }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        val occupiedCount = remember(state.battleSlots) { state.battleSlots.count { it.isOccupied } }
                        val totalValueText = "${numberFmt.format(state.totalInventoryValue.roundToLong())} C"

                        if (isLandscape) {
                            // 横屏下对齐道具店样式：总估值 + 物品/快捷栏切换芯片 + 紧凑搜索框合并为一行
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column {
                                    Text(
                                        text = totalValueText,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = stringResource(R.string.sub_inv_total_value_sub, state.items.size, state.pricedItemCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                if (state.battleSlots.isNotEmpty()) {
                                    FilterChip(
                                        selected = activeSection == 0,
                                        onClick = { activeSection = 0 },
                                        label = { Text(stringResource(R.string.sub_inv_tab_items)) },
                                    )
                                    FilterChip(
                                        selected = activeSection == 1,
                                        onClick = { activeSection = 1 },
                                        label = { Text("${stringResource(R.string.sub_inv_tab_slots)} ($occupiedCount/${state.battleSlots.size})") },
                                    )
                                }
                                if (activeSection == 0) {
                                    OutlinedTextField(
                                        value = state.searchQuery,
                                        onValueChange = { viewModel.setSearchQuery(it) },
                                        modifier = Modifier.weight(1f),
                                        placeholder = { Text(stringResource(R.string.sub_search_items_hint), style = MaterialTheme.typography.bodySmall) },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                    Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        } else null,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        singleLine = true,
                                    )
                                }
                            }
                        } else {
                            // 竖屏下对齐道具店样式：估值 + 物品/快捷栏切换芯片一行，下方紧接搜索框
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${stringResource(R.string.sub_inv_total_value)}: $totalValueText",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.sub_inv_total_value_sub, state.items.size, state.pricedItemCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                if (state.battleSlots.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = activeSection == 0,
                                            onClick = { activeSection = 0 },
                                            label = { Text(stringResource(R.string.sub_inv_tab_items)) },
                                        )
                                        FilterChip(
                                            selected = activeSection == 1,
                                            onClick = { activeSection = 1 },
                                            label = { Text("${stringResource(R.string.sub_inv_tab_slots)} ($occupiedCount/${state.battleSlots.size})") },
                                        )
                                    }
                                }
                            }
                            if (activeSection == 0) {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = { viewModel.setSearchQuery(it) },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                                    placeholder = { Text(stringResource(R.string.sub_search_items_hint)) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = if (state.searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                Icon(Icons.Default.Clear, contentDescription = null)
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                )
                            }
                        }
                    }
                }
            }

            if (activeSection == 1) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    inventoryTopChrome()
                    item(key = "slot_hint") {
                        Text(
                            text = stringResource(R.string.sub_inv_slot_tap_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                    groupedSlots.forEach { (cat, slots) ->
                        val occupied = slots.count { it.isOccupied }
                        item(key = "slot_group_${cat.name}") {
                            Text(
                                text = stringResource(slotGroupLabelRes(cat), occupied, slots.size),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
                            )
                        }
                        adaptiveItems(slots, isLandscape = isLandscape, key = { "slot_${it.slotId}_${it.slotLabel}" }) { slot ->
                            val displayName = if (!slot.isOccupied) {
                                stringResource(R.string.sub_inv_slot_empty)
                            } else {
                                HvDictionary.item(slot.itemName, language)
                            }
                            val slotDesc = if (slot.isOccupied) {
                                HvDictionary.itemDescription(slot.itemName, language)
                            } else null
                            val stock = if (slot.isOccupied) {
                                stockByItemId[slot.itemId] ?: stockByName[slot.itemName] ?: 0L
                            } else null

                            ListItem(
                                modifier = Modifier.clickable(enabled = !state.isSubmitting && slot.slotId > 0) {
                                    slotToEquipItem = slot
                                },
                                leadingContent = {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (slot.isOccupied) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ) {
                                        Text(
                                            text = slot.slotLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (slot.isOccupied) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                },
                                headlineContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (slot.isOccupied) {
                                            com.hentaiverse.app.core.ui.components.HvItemLabel(slot.itemName, displayName, Modifier.weight(1f, fill = false))
                                        } else {
                                            Text(displayName, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                                        }
                                        if (stock != null) {
                                            Text(
                                                text = "x${numberFmt.format(stock)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (stock > 0L) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                            )
                                        }
                                    }
                                },
                                supportingContent = if (slot.isOccupied && (displayName != slot.itemName || slotDesc != null)) {
                                    {
                                        Column {
                                            if (displayName != slot.itemName) {
                                                Text(
                                                    slot.itemName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (slotDesc != null) {
                                                Text(
                                                    slotDesc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                } else null,
                                trailingContent = {
                                    if (slot.isOccupied && slot.slotId > 0) {
                                        IconButton(
                                            onClick = { viewModel.unequipSlot(slot.slotId) },
                                            enabled = !state.isSubmitting,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.sub_inv_unequip),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    } else if (slot.slotId > 0) {
                                        IconButton(
                                            onClick = { slotToEquipItem = slot },
                                            enabled = !state.isSubmitting,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = stringResource(R.string.sub_inv_equip),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    inventoryTopChrome()

                    // Category Chips（吸顶常驻显示）
                    stickyHeader(key = "inv_sticky_categories") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = state.selectedCategory == null,
                                    onClick = { viewModel.setSelectedCategory(null) },
                                    label = { Text(stringResource(R.string.sub_all)) },
                                )
                                presentCategories.forEach { cat ->
                                    FilterChip(
                                        selected = state.selectedCategory == cat,
                                        onClick = {
                                            viewModel.setSelectedCategory(if (state.selectedCategory == cat) null else cat)
                                        },
                                        label = { Text(stringResource(categoryLabelRes(cat))) },
                                    )
                                }
                            }
                        }
                    }

                    if (filteredItems.isEmpty() && !state.isLoading) {
                        item(key = "inv_empty") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.sub_empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        groupedItems.forEach { (category, catItems) ->
                            item(key = "header_${category.name}") {
                                Text(
                                    text = "${stringResource(categoryLabelRes(category))} (${catItems.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp),
                                )
                            }
                            adaptiveItems(catItems, isLandscape = isLandscape, key = { "${it.entry.itemId}_${it.entry.name}" }) { item ->
                                val translated = HvDictionary.item(item.entry.name, language)
                                val desc = HvDictionary.itemDescription(item.entry.name, language)
                                val equippedSlots = equippedSlotsByItemId[item.entry.itemId].orEmpty()
                                val canEquip = item.entry.isEquippable &&
                                    item.entry.itemId.isNotBlank() &&
                                    state.battleSlots.isNotEmpty()

                                ListItem(
                                    headlineContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            com.hentaiverse.app.core.ui.components.HvItemLabel(
                                                item.entry.name, translated,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (equippedSlots.isNotEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.sub_inv_equipped_slots_badge,
                                                            equippedSlots.joinToString(",") { it.slotLabel },
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    supportingContent = {
                                        Column {
                                            if (translated != item.entry.name) {
                                                Text(
                                                    item.entry.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (desc != null) {
                                                Text(
                                                    desc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (item.unitPrice != null) {
                                                Text(
                                                    "${stringResource(R.string.sub_inv_unit_price, numberFmt.format(item.unitPrice.roundToLong()))} · ${stringResource(R.string.sub_inv_row_total, numberFmt.format(item.totalValue.roundToLong()))}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                )
                                            }
                                        }
                                    },
                                    trailingContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                "x${numberFmt.format(item.entry.quantity)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                            if (canEquip) {
                                                FilledTonalButton(
                                                    onClick = { itemToEquipSlot = item.entry },
                                                    enabled = !state.isSubmitting,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.sub_inv_equip),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog 1: Pick a compatible battle slot for a chosen inventory item
    itemToEquipSlot?.let { targetItem ->
        val compatibleSlots = remember(state.battleSlots, targetItem.category) {
            state.battleSlots.filter { it.acceptedCategory == targetItem.category && it.slotId > 0 }
        }
        val hasEmptySlot = remember(compatibleSlots) { compatibleSlots.any { !it.isOccupied } }
        val itemTitle = HvDictionary.item(targetItem.name, language)

        AlertDialog(
            onDismissRequest = { itemToEquipSlot = null },
            title = { Text(stringResource(R.string.sub_inv_pick_slot_title, itemTitle)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    if (hasEmptySlot) {
                        item(key = "auto_equip") {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.equipItem(slotId = 0, itemId = targetItem.itemId)
                                    itemToEquipSlot = null
                                },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            ) {
                                Text(stringResource(R.string.sub_inv_auto_equip_empty))
                            }
                        }
                    }
                    items(compatibleSlots, key = { it.slotId }) { slot ->
                        val isSameItem = slot.isOccupied && slot.itemId == targetItem.itemId
                        val currentName = if (slot.isOccupied) {
                            HvDictionary.item(slot.itemName, language)
                        } else {
                            stringResource(R.string.sub_inv_slot_empty)
                        }
                        ListItem(
                            modifier = Modifier.clickable {
                                viewModel.equipItem(slotId = slot.slotId, itemId = targetItem.itemId)
                                itemToEquipSlot = null
                            },
                            leadingContent = {
                                Text(
                                    slot.slotLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            headlineContent = {
                                if (slot.isOccupied) {
                                    com.hentaiverse.app.core.ui.components.HvItemLabel(slot.itemName, currentName)
                                } else {
                                    Text(currentName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            trailingContent = {
                                when {
                                    isSameItem -> Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    slot.isOccupied -> Text(
                                        stringResource(R.string.sub_inv_replace),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    else -> Text(
                                        stringResource(R.string.sub_inv_equip),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { itemToEquipSlot = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    // Dialog 2: Pick a compatible inventory item for a chosen battle slot
    slotToEquipItem?.let { targetSlot ->
        val compatibleItems = remember(state.items, targetSlot.acceptedCategory) {
            state.items
                .map { it.entry }
                .filter { it.isEquippable && it.category == targetSlot.acceptedCategory && it.itemId.isNotBlank() }
        }

        AlertDialog(
            onDismissRequest = { slotToEquipItem = null },
            title = { Text(stringResource(R.string.sub_inv_pick_item_title, targetSlot.slotLabel)) },
            text = {
                if (compatibleItems.isEmpty()) {
                    Text(
                        stringResource(R.string.sub_inv_no_compatible_items),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(compatibleItems, key = { it.itemId }) { item ->
                            val translated = HvDictionary.item(item.name, language)
                            val isCurrent = targetSlot.isOccupied && targetSlot.itemId == item.itemId
                            ListItem(
                                modifier = Modifier.clickable {
                                    viewModel.equipItem(slotId = targetSlot.slotId, itemId = item.itemId)
                                    slotToEquipItem = null
                                },
                                headlineContent = { com.hentaiverse.app.core.ui.components.HvItemLabel(item.name, translated) },
                                supportingContent = if (translated != item.name) {
                                    {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else null,
                                trailingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            "x${numberFmt.format(item.quantity)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        if (isCurrent) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            dismissButton = if (targetSlot.isOccupied) {
                {
                    TextButton(
                        onClick = {
                            viewModel.unequipSlot(targetSlot.slotId)
                            slotToEquipItem = null
                        },
                    ) {
                        Text(
                            stringResource(R.string.sub_inv_unequip),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            } else null,
            confirmButton = {
                TextButton(onClick = { slotToEquipItem = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

private fun slotGroupLabelRes(category: InventoryCategory): Int = when (category) {
    InventoryCategory.SCROLLS -> R.string.sub_inv_slot_group_scrolls
    InventoryCategory.INFUSIONS -> R.string.sub_inv_slot_group_infusions
    else -> R.string.sub_inv_slot_group_restoratives
}

private fun categoryLabelRes(category: InventoryCategory): Int = when (category) {
    InventoryCategory.RESTORATIVES -> R.string.sub_inv_cat_restoratives
    InventoryCategory.INFUSIONS -> R.string.sub_inv_cat_infusions
    InventoryCategory.SCROLLS -> R.string.sub_inv_cat_scrolls
    InventoryCategory.CRYSTALS -> R.string.sub_inv_cat_crystals
    InventoryCategory.MATERIALS -> R.string.sub_inv_cat_materials
    InventoryCategory.TOKENS -> R.string.sub_inv_cat_tokens
    InventoryCategory.TROPHIES -> R.string.sub_inv_cat_trophies
    InventoryCategory.ARTIFACTS -> R.string.sub_inv_cat_artifacts
    InventoryCategory.FIGURINES -> R.string.sub_inv_cat_figurines
    InventoryCategory.MONSTER_ITEMS -> R.string.sub_inv_cat_monster
    InventoryCategory.OTHER -> R.string.sub_inv_cat_other
}

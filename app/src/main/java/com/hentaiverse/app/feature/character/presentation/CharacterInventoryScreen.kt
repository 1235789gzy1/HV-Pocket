package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.InventoryCategory
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/** CHARACTER → 物品 (ss=it) — 实时物品栏 + 市场参考估值 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterInventoryScreen(navController: NavController) {
    val viewModel: CharacterInventoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    var activeSection by remember { mutableIntStateOf(0) } // 0 = Inventory, 1 = Battle Slots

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

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_character)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            HvSubTabRow(characterSubTabs(), 4, { navToCharacter(navController, it) }, scrollable = true)
            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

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

            // Total Inventory Value Header Card
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            stringResource(R.string.sub_inv_total_value),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            stringResource(R.string.sub_inv_total_value_sub, state.items.size, state.pricedItemCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Text(
                        "${numberFmt.format(state.totalInventoryValue.roundToLong())} C",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Section Toggle: Inventory / Battle Slots
            if (state.battleSlots.isNotEmpty()) {
                HvSubTabRow(
                    tabs = listOf(
                        stringResource(R.string.sub_inv_tab_items),
                        stringResource(R.string.sub_inv_tab_slots),
                    ),
                    selectedIndex = activeSection,
                    onTabSelected = { activeSection = it },
                )
            }

            if (activeSection == 1) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    items(state.battleSlots, key = { it.slotLabel }) { slot ->
                        val displayName = if (slot.itemName.isBlank()) {
                            stringResource(R.string.sub_inv_slot_empty)
                        } else {
                            HvDictionary.item(slot.itemName, language)
                        }
                        val slotDesc = if (slot.itemName.isNotBlank()) {
                            HvDictionary.itemDescription(slot.itemName, language)
                        } else null
                        ListItem(
                            leadingContent = {
                                Text(
                                    slot.slotLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            headlineContent = { Text(displayName) },
                            supportingContent = if (slot.itemName.isNotBlank() && (displayName != slot.itemName || slotDesc != null)) {
                                {
                                    Column {
                                        if (displayName != slot.itemName) {
                                            Text(slot.itemName, style = MaterialTheme.typography.labelSmall)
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
                        )
                        HorizontalDivider()
                    }
                }
            } else {
                // Search Bar
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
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

                // Category Chips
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

                if (filteredItems.isEmpty() && !state.isLoading) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.sub_empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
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
                            items(catItems, key = { "${it.entry.itemId}_${it.entry.name}" }) { item ->
                                val translated = HvDictionary.item(item.entry.name, language)
                                val desc = HvDictionary.itemDescription(item.entry.name, language)
                                ListItem(
                                    headlineContent = { Text(translated) },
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
                                        Text(
                                            "x${numberFmt.format(item.entry.quantity)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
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

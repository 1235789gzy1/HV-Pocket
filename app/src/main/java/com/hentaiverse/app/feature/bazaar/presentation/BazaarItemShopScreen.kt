package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.bazaar.data.ShopItemEntry
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

// ─── Item Shop (ss=is) ────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BazaarItemShopScreen(navController: NavController) {
    val viewModel: BazaarItemShopViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    val categoryTabs = listOf(
        stringResource(R.string.itemshop_all),
        stringResource(R.string.itemshop_restoratives),
        stringResource(R.string.itemshop_infusions),
        stringResource(R.string.itemshop_scrolls),
        stringResource(R.string.itemshop_crystals),
        stringResource(R.string.itemshop_materials),
        stringResource(R.string.itemshop_special),
    )
    val selectedCategoryIdx = BazaarItemShopViewModel.FILTER_CODES.indexOf(state.activeFilter).coerceAtLeast(0)

    var paneTab by remember { mutableIntStateOf(0) } // 0 = Store (Buy), 1 = Inventory (Sell)
    var selectedItem by remember { mutableStateOf<ShopItemEntry?>(null) }

    val rawList = if (paneTab == 0) state.page.storeInventory else state.page.yourInventory
    val filteredList = remember(rawList, state.searchQuery, language) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) rawList else rawList.filter { item ->
            item.name.lowercase().contains(q) ||
                HvDictionary.item(item.name, language).lowercase().contains(q)
        }
    }

    val isLandscapeShop = LocalIsLandscape.current

    Scaffold { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_bazaar)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                BazaarSubTabRow(navController, selectedIndex = 1)
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            val ownedById = remember(state.page.yourInventory) {
                state.page.yourInventory.associate { it.itemId to it.quantity }
            }
            val ownedByName = remember(state.page.yourInventory) {
                state.page.yourInventory.associate { it.name.lowercase() to it.quantity }
            }

            // 统一单列表整体滚动：标题栏、余额、买卖切换与搜索框随列表自然滚出（消除嵌套折叠回弹），
            // 最终顶部仅吸顶保留分类筛选条。
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                item(key = "shop_top_chrome") {
                    Column(Modifier.fillMaxWidth()) {
                        TopAppBar(
                            expandedHeight = 44.dp,
                            title = { Text(stringResource(R.string.nav_bazaar)) },
                            actions = {
                                IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                        )
                        BazaarSubTabRow(navController, selectedIndex = 1)

                        state.errorMessage?.let { err ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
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
                                    Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        if (msg == "OK") stringResource(R.string.sub_action_success) else msg,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.clearStatus() }) {
                                        Text(stringResource(R.string.sub_close))
                                    }
                                }
                            }
                        }

                        if (isLandscapeShop) {
                            // 横屏下把余额、买卖切换与紧凑搜索框合并为一行，不再占一整行大块高度
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    stringResource(R.string.sub_credits_label, state.page.credits.ifBlank { "—" }),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                )
                                FilterChip(
                                    selected = paneTab == 0,
                                    onClick = { paneTab = 0 },
                                    label = { Text("${stringResource(R.string.sub_shop_buy_tab)} (${state.page.storeInventory.size})") },
                                )
                                FilterChip(
                                    selected = paneTab == 1,
                                    onClick = { paneTab = 1 },
                                    label = { Text("${stringResource(R.string.sub_shop_sell_tab)} (${state.page.yourInventory.size})") },
                                )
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
                        } else {
                            // 竖屏：余额与买卖切换 + 搜索框
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    stringResource(R.string.sub_credits_label, state.page.credits.ifBlank { "—" }),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = paneTab == 0,
                                        onClick = { paneTab = 0 },
                                        label = { Text("${stringResource(R.string.sub_shop_buy_tab)} (${state.page.storeInventory.size})") },
                                    )
                                    FilterChip(
                                        selected = paneTab == 1,
                                        onClick = { paneTab = 1 },
                                        label = { Text("${stringResource(R.string.sub_shop_sell_tab)} (${state.page.yourInventory.size})") },
                                    )
                                }
                            }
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

                // 分类筛选吸顶常驻
                stickyHeader(key = "shop_sticky_categories") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HvSubTabRow(
                            tabs = categoryTabs,
                            selectedIndex = selectedCategoryIdx,
                            onTabSelected = { idx ->
                                val code = BazaarItemShopViewModel.FILTER_CODES.getOrElse(idx) { "all" }
                                viewModel.loadFilter(code)
                            },
                            scrollable = true,
                        )
                    }
                }

                if (filteredList.isEmpty() && !state.isLoading) {
                    item(key = "shop_empty") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.sub_empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    adaptiveItems(filteredList, isLandscape = isLandscapeShop, key = { "${it.isStoreItem}_${it.itemId}_${it.name}" }) { item ->
                        val translated = HvDictionary.item(item.name, language)
                        val desc = HvDictionary.itemDescription(item.name, language)
                        val marketRef = state.marketPrices[item.name]?.takeIf { it > 0.0 }
                        val belowMarketSell = !item.isStoreItem && marketRef != null && item.price < marketRef
                        val ownedQty = if (!item.isStoreItem) {
                            item.quantity
                        } else {
                            ownedById[item.itemId] ?: ownedByName[item.name.lowercase()] ?: 0L
                        }
                        ListItem(
                            modifier = Modifier.clickable(enabled = !state.isSubmitting) { selectedItem = item },
                            headlineContent = { com.hentaiverse.app.core.ui.components.HvItemLabel(item.name, translated) },
                            supportingContent = {
                                Column {
                                    if (translated != item.name) {
                                        Text(item.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (desc != null) {
                                        Text(
                                            desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            if (item.isStoreItem) {
                                                stringResource(R.string.sub_shop_buy_price, numberFmt.format(item.price))
                                            } else {
                                                stringResource(R.string.sub_shop_sell_price, numberFmt.format(item.price))
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (marketRef != null) {
                                            Text(
                                                stringResource(R.string.sub_shop_market_ref, numberFmt.format(marketRef.roundToLong())),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (belowMarketSell) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                    }
                                }
                            },
                            trailingContent = {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${stringResource(R.string.market_col_stock)} ×${numberFmt.format(ownedQty)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (ownedQty > 0L) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (ownedQty > 0L) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        if (item.isStoreItem) stringResource(R.string.sub_shop_buy_action) else stringResource(R.string.sub_shop_sell_action),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        val ownedQty = if (!item.isStoreItem) {
            item.quantity
        } else {
            state.page.yourInventory.firstOrNull {
                it.itemId == item.itemId || it.name.equals(item.name, ignoreCase = true)
            }?.quantity ?: 0L
        }
        ShopTransactionDialog(
            item = item,
            ownedQty = ownedQty,
            translatedName = HvDictionary.item(item.name, language),
            description = HvDictionary.itemDescription(item.name, language),
            marketRef = state.marketPrices[item.name]?.takeIf { it > 0.0 },
            numberFmt = numberFmt,
            onDismiss = { selectedItem = null },
            onConfirm = { qty ->
                selectedItem = null
                viewModel.submitTransaction(mode = item.actionMode, itemId = item.itemId, count = qty)
            },
        )
    }
}

@Composable
private fun ShopTransactionDialog(
    item: ShopItemEntry,
    ownedQty: Long,
    translatedName: String,
    description: String?,
    marketRef: Double?,
    numberFmt: NumberFormat,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val maxQty = item.quantity.coerceAtLeast(1L)
    var qtyText by remember(item) { mutableStateOf("1") }
    var showConfirmStep by remember(item) { mutableStateOf(false) }

    val qty = (qtyText.toLongOrNull() ?: 0L).coerceIn(0L, maxQty)
    val totalCredits = qty * item.price

    if (showConfirmStep) {
        AlertDialog(
            onDismissRequest = { showConfirmStep = false },
            title = {
                Text(if (item.isStoreItem) stringResource(R.string.sub_shop_buy_action) else stringResource(R.string.sub_shop_sell_action))
            },
            text = {
                Text(
                    if (item.isStoreItem) {
                        stringResource(R.string.sub_shop_confirm_buy, qty, translatedName, numberFmt.format(totalCredits))
                    } else {
                        stringResource(R.string.sub_shop_confirm_sell, qty, translatedName, numberFmt.format(totalCredits))
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirm(qty) }) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStep = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.hentaiverse.app.core.ui.components.HvItemLabel(item.name, translatedName, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!description.isNullOrBlank()) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${stringResource(R.string.market_col_stock)}: ×${numberFmt.format(ownedQty)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    if (item.isStoreItem) {
                        stringResource(R.string.sub_shop_buy_price, numberFmt.format(item.price))
                    } else {
                        stringResource(R.string.sub_shop_sell_price, numberFmt.format(item.price))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (marketRef != null) {
                    Text(
                        stringResource(R.string.sub_shop_market_ref, numberFmt.format(marketRef.roundToLong())),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    if (!item.isStoreItem && item.price < marketRef) {
                        Text(
                            stringResource(R.string.sub_shop_below_market_warn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { raw -> qtyText = raw.filter(Char::isDigit).take(6) },
                    label = { Text(stringResource(R.string.sub_shop_qty_label, numberFmt.format(maxQty))) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1L, 10L, 100L).forEach { delta ->
                        OutlinedButton(
                            onClick = {
                                val next = (qty + delta).coerceAtMost(maxQty)
                                qtyText = next.toString()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text("+$delta", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        onClick = { qtyText = maxQty.toString() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.sub_shop_max), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    stringResource(R.string.sub_shop_total_cost, numberFmt.format(totalCredits)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (qty > 0L) showConfirmStep = true },
                enabled = qty > 0L,
            ) {
                Text(if (item.isStoreItem) stringResource(R.string.sub_shop_buy_action) else stringResource(R.string.sub_shop_sell_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sub_cancel))
            }
        },
    )
}

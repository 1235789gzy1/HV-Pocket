package com.hv.pocket.feature.bazaar.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.hv.pocket.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.ui.layout.rememberLandscapeHeaderCollapsible
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.ItemPriceRepository
import com.hv.pocket.core.hv.ItemPriceSnapshot
import com.hv.pocket.core.hv.PriceSource
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.feature.bazaar.data.MarketBalances
import com.hv.pocket.feature.bazaar.data.MarketBrowseItem
import com.hv.pocket.feature.bazaar.data.MarketCategory
import com.hv.pocket.feature.bazaar.data.MarketItemDetailPage
import com.hv.pocket.feature.bazaar.data.MarketLogPage
import com.hv.pocket.feature.bazaar.data.MarketOrderBookRow
import com.hv.pocket.feature.bazaar.data.MarketOrdersPage
import com.hv.pocket.feature.bazaar.data.MarketScreenTab
import com.hv.pocket.feature.bazaar.data.MarketUserOrder
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BazaarMarketScreen(navController: NavController) {
    val viewModel: BazaarMarketViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsState()
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showTransferDialog by remember { mutableStateOf(false) }
    var showRefPriceEditorDialog by remember { mutableStateOf(false) }
    var editingSingleItem by remember { mutableStateOf<MarketBrowseItem?>(null) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        val text = when (msg) {
            is MarketStatusMessage.Plain -> translateMarketServerMessage(msg.text, language)
            is MarketStatusMessage.Resource -> if (msg.args.isEmpty()) {
                context.getString(msg.resId)
            } else {
                context.getString(msg.resId, *msg.args.toTypedArray())
            }
        }
        snackbarHostState.showSnackbar(text)
        viewModel.clearStatusMessage()
    }

    val subTabs = listOf(
        stringResource(R.string.market_browse),
        stringResource(R.string.market_buy_orders),
        stringResource(R.string.market_sell_orders),
        stringResource(R.string.market_account_log),
        stringResource(R.string.market_trade_log),
    )

    val orderedMarketTabs = com.hv.pocket.core.data.preferences.LocalUiLayoutConfig.current
        .normalizedMarketTabs()
        .mapNotNull { key ->
            when (key) {
                "browse" -> MarketScreenTab.BROWSE
                "buy_orders" -> MarketScreenTab.MY_BUY_ORDERS
                "sell_orders" -> MarketScreenTab.MY_SELL_ORDERS
                "account_log" -> MarketScreenTab.ACCOUNT_LOG
                "trade_log" -> MarketScreenTab.TRADE_LOG
                else -> null
            }
        }
    val orderedSubTabs = orderedMarketTabs.map { tab -> subTabs[tab.ordinal] }
    val displayMarketTabIdx = orderedMarketTabs.indexOf(state.selectedTab).coerceAtLeast(0)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.isLoading || state.isSubmittingAction) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // 统一滚动头部：标题栏、余额、参考价与功能标签随列表自然滚出，最终顶部仅吸顶保留分类筛选栏
            val marketScrollHeader: LazyListScope.() -> Unit = {
                item(key = "market_scroll_chrome") {
                    Column(Modifier.fillMaxWidth()) {
                        TopAppBar(
                            expandedHeight = 44.dp,
                            title = { Text(stringResource(R.string.nav_bazaar)) },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                            actions = {
                                IconButton(
                                    onClick = { viewModel.refresh() },
                                    enabled = !state.isLoading && !state.isFetchingAllCategories,
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.mk_refresh))
                                }
                            },
                        )
                        BazaarSubTabRow(navController, selectedIndex = 3)
                        MarketBalanceCard(
                            balances = state.balances,
                            isBusy = state.isLoading || state.isSubmittingAction,
                            onTransferClick = { showTransferDialog = true },
                        )
                        ReferencePriceToolbarCard(
                            pricedCount = state.pricedItemCount,
                            hasCurrentItems = state.currentBrowseItems.isNotEmpty(),
                            isFetchingAll = state.isFetchingAllCategories,
                            fetchAllProgress = state.fetchAllProgress,
                            onSetBid = { viewModel.applyRefPricesFromCurrentCategory(PriceSource.BID) },
                            onSetAsk = { viewModel.applyRefPricesFromCurrentCategory(PriceSource.ASK) },
                            onFetchAll = { source -> viewModel.fetchAllCategoriesAndUpdateRefPrices(source) },
                            onOpenEditor = { showRefPriceEditorDialog = true },
                        )
                        HvSubTabRow(
                            tabs = orderedSubTabs,
                            selectedIndex = displayMarketTabIdx,
                            onTabSelected = { displayIdx ->
                                orderedMarketTabs.getOrNull(displayIdx)?.let { viewModel.selectTab(it) }
                            },
                            scrollable = true,
                        )
                    }
                }
                if (state.selectedTab.supportsCategoryFilter) {
                    stickyHeader(key = "market_sticky_categories") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MarketCategoryChipsRow(
                                categories = state.availableCategories,
                                selected = state.selectedCategory,
                                onSelect = { viewModel.selectCategory(it) },
                            )
                        }
                    }
                }
            }

            when (state.selectedTab) {
                MarketScreenTab.BROWSE -> {
                    MarketBrowseContent(
                        items = state.currentBrowseItems,
                        priceSnapshot = state.priceSnapshot,
                        searchQuery = state.searchQuery,
                        onlyInStock = state.onlyInStock,
                        isLoading = state.isLoading,
                        language = language,
                        onSearchChange = viewModel::updateSearchQuery,
                        onToggleOnlyInStock = viewModel::toggleOnlyInStock,
                        onItemClick = { item -> viewModel.openItemDetail(item.filterCode, item.itemId) },
                        onRefPriceClick = { item -> editingSingleItem = item },
                        scrollHeader = marketScrollHeader,
                    )
                }

                MarketScreenTab.MY_BUY_ORDERS, MarketScreenTab.MY_SELL_ORDERS -> {
                    MarketOrdersContent(
                        page = state.currentOrdersPage,
                        isLoading = state.isLoading,
                        language = language,
                        onOrderClick = { order ->
                            if (!order.itemId.isNullOrBlank()) {
                                viewModel.openItemDetail(order.filterCode, order.itemId)
                            }
                        },
                        onCancelOrder = { order -> viewModel.cancelOrderFromList(order) },
                        scrollHeader = marketScrollHeader,
                    )
                }

                MarketScreenTab.ACCOUNT_LOG, MarketScreenTab.TRADE_LOG -> {
                    MarketLogContent(
                        page = state.currentLogPage,
                        isLoading = state.isLoading,
                        language = language,
                        scrollHeader = marketScrollHeader,
                    )
                }
            }
        }
    }

    if (showTransferDialog && state.balances.transferForm != null) {
        MarketTransferDialog(
            balances = state.balances,
            isSubmitting = state.isSubmittingAction,
            onDismiss = { showTransferDialog = false },
            onDeposit = { amount ->
                showTransferDialog = false
                viewModel.transferCredits(isDeposit = true, amount = amount)
            },
            onWithdraw = { amount ->
                showTransferDialog = false
                viewModel.transferCredits(isDeposit = false, amount = amount)
            },
        )
    }

    editingSingleItem?.let { item ->
        SingleRefPriceDialog(
            item = item,
            currentRefPrice = state.priceSnapshot.prices[item.name]?.takeIf { it > 0.0 },
            language = language,
            onDismiss = { editingSingleItem = null },
            onSave = { newPrice ->
                editingSingleItem = null
                viewModel.setSingleRefPrice(item.name, newPrice)
            },
        )
    }

    if (showRefPriceEditorDialog) {
        ReferencePriceEditorDialog(
            snapshot = state.priceSnapshot,
            language = language,
            onDismiss = { showRefPriceEditorDialog = false },
            onSaveSingle = { name, price -> viewModel.setSingleRefPrice(name, price) },
            onSaveBulk = { text -> viewModel.saveBulkRefPrices(text, replaceAll = true) },
            onResetDefaults = { viewModel.resetRefPrices() },
        )
    }

    if (state.isDetailOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeItemDetail() },
            sheetState = sheetState,
        ) {
            MarketItemDetailSheetContent(
                detail = state.selectedItemDetail,
                detailRevision = state.detailRevision,
                marketBalance = state.balances.marketBalance,
                isLoading = state.isDetailLoading,
                isSubmitting = state.isSubmittingAction,
                language = language,
                onNavigateItem = { filter, itemId -> viewModel.openItemDetail(filter, itemId) },
                onSubmitOrder = { isBuy, batches, price -> viewModel.submitOrder(isBuy, batches, price) },
                onCancelOrder = { isBuy -> viewModel.cancelItemOrder(isBuy) },
                onClose = { viewModel.closeItemDetail() },
            )
        }
    }
}

// ─── Top Cards ────────────────────────────────────────────────────────────────

@Composable
private fun MarketBalanceCard(
    balances: MarketBalances,
    isBusy: Boolean,
    onTransferClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.market_account_balance),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${formatLong(balances.accountBalance)} C",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.market_balance),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${formatLong(balances.marketBalance)} C",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (balances.transferForm != null) {
                FilledTonalButton(
                    onClick = onTransferClick,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.mk_deposit_withdraw), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ReferencePriceToolbarCard(
    pricedCount: Int,
    hasCurrentItems: Boolean,
    isFetchingAll: Boolean,
    fetchAllProgress: Pair<Int, Int>?,
    onSetBid: () -> Unit,
    onSetAsk: () -> Unit,
    onFetchAll: (PriceSource) -> Unit,
    onOpenEditor: () -> Unit,
) {
    var fetchMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mk_ref_price_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (isFetchingAll && fetchAllProgress != null) {
                        stringResource(R.string.mk_ref_fetching_progress, fetchAllProgress.first, fetchAllProgress.second)
                    } else {
                        stringResource(R.string.mk_ref_price_count, pricedCount)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = onSetBid,
                        enabled = hasCurrentItems && !isFetchingAll,
                        label = { Text(stringResource(R.string.mk_ref_set_bid), style = MaterialTheme.typography.labelSmall) },
                    )
                }
                item {
                    AssistChip(
                        onClick = onSetAsk,
                        enabled = hasCurrentItems && !isFetchingAll,
                        label = { Text(stringResource(R.string.mk_ref_set_ask), style = MaterialTheme.typography.labelSmall) },
                    )
                }
                item {
                    Box {
                        AssistChip(
                            onClick = { fetchMenuExpanded = true },
                            enabled = !isFetchingAll,
                            leadingIcon = {
                                if (isFetchingAll) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            },
                            label = { Text(stringResource(R.string.mk_ref_fetch_all), style = MaterialTheme.typography.labelSmall) },
                        )
                        DropdownMenu(
                            expanded = fetchMenuExpanded,
                            onDismissRequest = { fetchMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mk_ref_fetch_all_bid)) },
                                onClick = {
                                    fetchMenuExpanded = false
                                    onFetchAll(PriceSource.BID)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mk_ref_fetch_all_ask)) },
                                onClick = {
                                    fetchMenuExpanded = false
                                    onFetchAll(PriceSource.ASK)
                                },
                            )
                        }
                    }
                }
                item {
                    AssistChip(
                        onClick = onOpenEditor,
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.mk_ref_edit_prices), style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketCategoryChipsRow(
    categories: List<MarketCategory>,
    selected: MarketCategory,
    onSelect: (MarketCategory) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(categories) { cat ->
            FilterChip(
                selected = cat == selected,
                onClick = { onSelect(cat) },
                label = { Text(categoryLabel(cat), style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

@Composable
private fun categoryLabel(category: MarketCategory): String = when (category) {
    MarketCategory.CONSUMABLES -> stringResource(R.string.market_cat_consumables)
    MarketCategory.MATERIALS -> stringResource(R.string.market_cat_materials)
    MarketCategory.TROPHIES -> stringResource(R.string.market_cat_trophies)
    MarketCategory.ARTIFACTS -> stringResource(R.string.market_cat_artifacts)
    MarketCategory.FIGURES -> stringResource(R.string.market_cat_figures)
    MarketCategory.MONSTER -> stringResource(R.string.market_cat_monster)
}

// ─── Browse Items Tab ─────────────────────────────────────────────────────────

@Composable
private fun MarketBrowseContent(
    items: List<MarketBrowseItem>,
    priceSnapshot: ItemPriceSnapshot,
    searchQuery: String,
    onlyInStock: Boolean,
    isLoading: Boolean,
    language: String,
    onSearchChange: (String) -> Unit,
    onToggleOnlyInStock: () -> Unit,
    onItemClick: (MarketBrowseItem) -> Unit,
    onRefPriceClick: (MarketBrowseItem) -> Unit,
    scrollHeader: LazyListScope.() -> Unit = {},
) {
    val filteredItems = remember(items, searchQuery, onlyInStock, language) {
        val q = searchQuery.trim().lowercase()
        items.filter { item ->
            if (onlyInStock && item.yourStock <= 0L) return@filter false
            if (q.isEmpty()) return@filter true
            val translated = HvDictionary.item(item.name, language).lowercase()
            val tierTag = HvDictionary.trophyTier(item.name)?.let { "t$it" }.orEmpty()
            item.name.lowercase().contains(q) || translated.contains(q) || (tierTag.isNotEmpty() && tierTag == q)
        }
    }

    val isLandscape = LocalIsLandscape.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        scrollHeader()

        item(key = "mk_browse_search_header") {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.mk_search_hint), style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        } else null,
                        textStyle = MaterialTheme.typography.bodySmall,
                    )
                    FilterChip(
                        selected = onlyInStock,
                        onClick = onToggleOnlyInStock,
                        label = { Text(stringResource(R.string.mk_only_in_stock), style = MaterialTheme.typography.labelSmall) },
                    )
                }

                // Column headers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.market_col_stock), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.market_col_bid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(stringResource(R.string.market_col_ask), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(stringResource(R.string.market_col_market), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(stringResource(R.string.mk_col_ref), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
                HorizontalDivider()
            }
        }

        if (filteredItems.isEmpty() && !isLoading) {
            item(key = "mk_browse_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.mk_empty_browse),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            adaptiveItems(filteredItems, isLandscape = isLandscape, key = { "${it.filterCode}_${it.itemId}" }) { item ->
                val refPrice = priceSnapshot.prices[item.name]?.takeIf { it > 0.0 }
                MarketBrowseRow(
                    item = item,
                    refPrice = refPrice,
                    language = language,
                    onClick = { onItemClick(item) },
                    onRefPriceClick = { onRefPriceClick(item) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun MarketBrowseRow(
    item: MarketBrowseItem,
    refPrice: Double?,
    language: String,
    onClick: () -> Unit,
    onRefPriceClick: () -> Unit,
) {
    val displayName = HvDictionary.item(item.name, language)
    val showSubtitle = displayName != item.name

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                com.hv.pocket.core.ui.components.HvItemLabel(item.name, displayName)
                if (showSubtitle) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (refPrice != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.clickable(onClick = onRefPriceClick),
            ) {
                Text(
                    text = refPrice?.let { "${formatPrice(it)} C" } ?: stringResource(R.string.mk_ref_unset),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (refPrice != null) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "×${formatLong(item.yourStock)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (item.yourStock > 0) FontWeight.Bold else FontWeight.Normal,
                color = if (item.yourStock > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (item.marketBid > 0) "${formatPrice(item.marketBid)} C" else "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
            Text(
                text = if (item.marketAsk > 0) "${formatPrice(item.marketAsk)} C" else "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
            Text(
                text = formatCompactLong(item.marketStock),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.weight(0.6f))
        }
    }
}

// ─── My Buy / Sell Orders Tab ─────────────────────────────────────────────────

@Composable
private fun MarketOrdersContent(
    page: MarketOrdersPage?,
    isLoading: Boolean,
    language: String,
    onOrderClick: (MarketUserOrder) -> Unit,
    onCancelOrder: (MarketUserOrder) -> Unit,
    scrollHeader: LazyListScope.() -> Unit = {},
) {
    val orders = page?.orders.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        scrollHeader()
        if (orders.isEmpty() && !isLoading) {
            item(key = "mk_orders_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = page?.emptyMessage?.let { translateMarketOrderMessage(it, language) }
                            ?: stringResource(R.string.mk_empty_orders),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(orders) { order ->
                val displayName = HvDictionary.itemWithTrophyTier(order.itemName, language)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clickable { onOrderClick(order) },
                ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (displayName != order.itemName) {
                                Text(order.itemName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (order.isOutbid) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.mk_order_outbid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    order.labeledCells.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            pair.forEach { (label, value) ->
                                val displayLabel = remember(label, language) {
                                    translateMarketLogHeader(label, language)
                                }
                                val displayValue = remember(label, value, language) {
                                    translateMarketLogCell(label, value, language)
                                }
                                Text(
                                    text = if (displayLabel.isNotBlank()) "$displayLabel: $displayValue" else displayValue,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (order.cancelForm != null) {
                            TextButton(
                                onClick = { onCancelOrder(order) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text(stringResource(R.string.mk_order_cancel))
                            }
                        } else if (!order.itemId.isNullOrBlank()) {
                            TextButton(onClick = { onOrderClick(order) }) {
                                Text(stringResource(R.string.mk_order_manage))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

// ─── Account Log / Trade Log Tab ──────────────────────────────────────────────

@Composable
private fun MarketLogContent(
    page: MarketLogPage?,
    isLoading: Boolean,
    language: String,
    scrollHeader: LazyListScope.() -> Unit = {},
) {
    val entries = page?.entries.orEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        scrollHeader()
        if (entries.isEmpty() && !isLoading) {
            item(key = "mk_logs_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = page?.emptyMessage?.let { translateMarketLogMessage(it, language) }
                            ?: stringResource(R.string.mk_empty_logs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(entries) { entry ->
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    entry.labeledColumns.forEach { (header, value) ->
                        if (value.isNotBlank()) {
                            val displayHeader = remember(header, language) {
                                translateMarketLogHeader(header, language)
                            }
                            val displayValue = remember(header, value, language) {
                                translateMarketLogCell(header, value, language)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                if (displayHeader.isNotBlank()) {
                                    Text(
                                        text = displayHeader,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = displayValue,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

private val MARKET_LOG_HEADERS_ZH = mapOf(
    "time" to "时间",
    "date" to "时间",
    "timestamp" to "时间",
    "amount" to "数额",
    "balance" to "余额",
    "info" to "详情",
    "details" to "详情",
    "description" to "详情",
    "event" to "事件",
    "type" to "类型",
    "seller" to "卖家",
    "buyer" to "买家",
    "item" to "物品",
    "count" to "数量",
    "qty" to "数量",
    "quantity" to "数量",
    "batches" to "组数",
    "batch size" to "每组数量",
    "batch price" to "每组价格",
    "price" to "单价",
    "unit price" to "单价",
    "total" to "总计",
    "total price" to "总价",
    "order" to "订单",
    "order count" to "挂单数量",
    "order qty" to "挂单数量",
    "order total" to "挂单总价",
    "your stock" to "你的库存",
    "your bid" to "你的买价",
    "your ask" to "你的卖价",
    "your price" to "你的报价",
    "bid price" to "买价",
    "ask price" to "卖价",
    "market bid" to "市场买价",
    "market ask" to "市场卖价",
    "market stock" to "市场库存",
    "stock" to "库存",
    "available" to "可用",
    "status" to "状态",
)

private val MARKET_LOG_PURCHASE_REGEX = Regex(
    """^(?:Purchased|Bought)\s+(?:(\d[\d,]*)\s*(?:x\s+)?)?(.+?)(?:\s+from\s+(.+?))?(?:\s+(?:for|at|@)\s+([\d,]+(?:\s*Credits?|\s*C)?))?\.?$""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_LOG_SOLD_REGEX = Regex(
    """^Sold\s+(?:(\d[\d,]*)\s*(?:x\s+)?)?(.+?)(?:\s+to\s+(.+?))?(?:\s+(?:for|at|@)\s+([\d,]+(?:\s*Credits?|\s*C)?))?\.?$""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_LOG_ORDER_ID_REGEX = Regex(
    """^Order\s+#?(\d+)\s*(?:[-–:]\s*)?(.*)$""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_LOG_BUY_ORDER_REGEX = Regex(
    """^(?:Placed\s+)?Buy\s+Order(?:\s+for)?\s+(?:(\d[\d,]*)\s*(?:x\s+)?)?(.+)$""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_LOG_SELL_ORDER_REGEX = Regex(
    """^(?:Placed\s+)?Sell\s+Order(?:\s+for)?\s+(?:(\d[\d,]*)\s*(?:x\s+)?)?(.+)$""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_LOG_REFUND_ORDER_REGEX = Regex(
    """^(Cancelled|Canceled|Refund(?:ed)?|Expired)\s+(?:(Buy|Sell)\s+)?Order(?:\s+#?(\d+))?(?:\s*[-–:]?\s*(.*))?$""",
    RegexOption.IGNORE_CASE,
)

private fun translateMarketLogHeader(header: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return header
    val key = header.trim().trimEnd(':').lowercase()
    return MARKET_LOG_HEADERS_ZH[key] ?: header
}

private fun translateMarketOrderMessage(message: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return message
    return when {
        message.contains("no buy orders", ignoreCase = true) -> "当前分类没有挂出的买单"
        message.contains("no sell orders", ignoreCase = true) -> "当前分类没有挂出的卖单"
        message.contains("no orders for", ignoreCase = true) ||
            message.contains("no active orders", ignoreCase = true) ||
            message.contains("no orders found", ignoreCase = true) -> "当前分类没有挂单"
        else -> translateMarketLogMessage(message, language)
    }
}

private val MARKET_INFO_AVAIL_SELL_REGEX = Regex(
    """You have ([\d,]+) available to sell\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_AVAIL_REGEX = Regex(
    """You have ([\d,]+) available\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_NONE_AVAIL_REGEX = Regex(
    """You have none available(?: to sell)?\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_BATCH_PER_BATCH_REGEX = Regex(
    """This item is traded in batches of ([\d,]+)\s*;\s*all prices are per batch\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_BATCH_ONLY_REGEX = Regex(
    """This item is traded in batches of ([\d,]+)\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_INDIVIDUAL_REGEX = Regex(
    """This item is traded (?:individually|in single units)(?:\s*;\s*all prices are per unit)?\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_MIN_PRICE_BOTH_REGEX = Regex(
    """Min(?:imum)? price is ([\d,]+)\s*C(?:redits?)? for market orders\s*,?\s*and ([\d,]+)\s*C(?:redits?)? for backorders\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_MAX_PRICE_BOTH_REGEX = Regex(
    """Max(?:imum)? price is ([\d,]+)\s*C(?:redits?)? for market orders\s*,?\s*and ([\d,]+)\s*C(?:redits?)? for backorders\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_MIN_PRICE_REGEX = Regex(
    """Min(?:imum)? price is ([\d,]+)\s*C(?:redits?)? for market orders\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_MAX_PRICE_REGEX = Regex(
    """Max(?:imum)? price is ([\d,]+)\s*C(?:redits?)? for market orders\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_AND_BACKORDER_REGEX = Regex(
    """,?\s*and ([\d,]+)\s*C(?:redits?)? for backorders\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_ALWAYS_BUY_REGEX = Regex(
    """Can always be bought(?: from (?:the )?item\s*shop)? for ([\d,]+)\s*C(?:redits?)?\.?""",
    RegexOption.IGNORE_CASE,
)
private val MARKET_INFO_ALWAYS_SELL_REGEX = Regex(
    """Can always be sold(?: to (?:the )?item\s*shop)? for ([\d,]+)\s*C(?:redits?)?\.?""",
    RegexOption.IGNORE_CASE,
)

internal fun translateMarketItemInfoText(infoText: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return infoText
    var result = infoText.trim()
    result = MARKET_INFO_AVAIL_SELL_REGEX.replace(result) { "当前可出售 ${it.groupValues[1]} 个。" }
    result = MARKET_INFO_AVAIL_REGEX.replace(result) { "当前可用 ${it.groupValues[1]} 个。" }
    result = MARKET_INFO_NONE_AVAIL_REGEX.replace(result, "当前无可用库存。")
    result = MARKET_INFO_BATCH_PER_BATCH_REGEX.replace(result) {
        "该物品以每组 ${it.groupValues[1]} 个交易，所有价格均为每组单价。"
    }
    result = MARKET_INFO_BATCH_ONLY_REGEX.replace(result) { "该物品以每组 ${it.groupValues[1]} 个交易。" }
    result = MARKET_INFO_INDIVIDUAL_REGEX.replace(result, "该物品按单个交易。")
    result = MARKET_INFO_MIN_PRICE_BOTH_REGEX.replace(result) {
        "市场挂单最低价为 ${it.groupValues[1]} C，求购单最低价为 ${it.groupValues[2]} C。"
    }
    result = MARKET_INFO_MAX_PRICE_BOTH_REGEX.replace(result) {
        "市场挂单最高价为 ${it.groupValues[1]} C，求购单最高价为 ${it.groupValues[2]} C。"
    }
    result = MARKET_INFO_MIN_PRICE_REGEX.replace(result) { "市场挂单最低价为 ${it.groupValues[1]} C。" }
    result = MARKET_INFO_MAX_PRICE_REGEX.replace(result) { "市场挂单最高价为 ${it.groupValues[1]} C。" }
    result = MARKET_INFO_AND_BACKORDER_REGEX.replace(result) { "求购单为 ${it.groupValues[1]} C。" }
    result = MARKET_INFO_ALWAYS_BUY_REGEX.replace(result) { "随时可以 ${it.groupValues[1]} C 直接购买。" }
    result = MARKET_INFO_ALWAYS_SELL_REGEX.replace(result) { "随时可以 ${it.groupValues[1]} C 直接出售。" }
    result = result.replace(Regex("""。\s+"""), "。")
    return HvDictionary.translateEmbeddedItems(result, language)
}

private fun translateMarketServerMessage(message: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return message
    val trimmed = message.trim()
    return when {
        trimmed.contains("buy order", ignoreCase = true) &&
            (trimmed.contains("placed", ignoreCase = true) || trimmed.contains("created", ignoreCase = true) || trimmed.contains("updated", ignoreCase = true)) ->
            "买单已提交"
        trimmed.contains("sell order", ignoreCase = true) &&
            (trimmed.contains("placed", ignoreCase = true) || trimmed.contains("created", ignoreCase = true) || trimmed.contains("updated", ignoreCase = true)) ->
            "卖单已提交"
        trimmed.contains("buy order", ignoreCase = true) &&
            (trimmed.contains("cancel", ignoreCase = true) || trimmed.contains("removed", ignoreCase = true)) ->
            "买单已取消"
        trimmed.contains("sell order", ignoreCase = true) &&
            (trimmed.contains("cancel", ignoreCase = true) || trimmed.contains("removed", ignoreCase = true)) ->
            "卖单已取消"
        trimmed.contains("insufficient", ignoreCase = true) && trimmed.contains("credit", ignoreCase = true) ->
            "市场账户余额不足"
        trimmed.contains("insufficient", ignoreCase = true) ->
            "库存或余额不足"
        else -> translateMarketLogCell("info", trimmed, language)
    }
}

private fun translateMarketLogMessage(message: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return message
    return when {
        message.contains("no recent market events", ignoreCase = true) -> "最近没有市场活动"
        message.contains("no recent trades", ignoreCase = true) ||
            message.contains("no trades found", ignoreCase = true) -> "最近无交易记录"
        else -> message
    }
}

internal fun translateMarketLogCell(header: String, value: String, language: String): String {
    if (!language.startsWith("zh", ignoreCase = true)) return value
    val trimmed = value.trim()
    val headerKey = header.trim().trimEnd(':').lowercase()

    // 物品列直接查词典
    if (headerKey == "item") {
        return HvDictionary.item(trimmed, language)
    }
    // 卖家/买家列处理系统商店
    if (headerKey == "seller" || headerKey == "buyer") {
        return if (trimmed.equals("Itemshop", ignoreCase = true)) "道具商店" else trimmed
    }

    // 账户记录常见固定条目
    when {
        trimmed.equals("Deposit from credit balance", ignoreCase = true) -> return "从个人账户存款至市场账户"
        trimmed.equals("Withdrawal to credit balance", ignoreCase = true) -> return "提款至个人账户"
        trimmed.equals("Itemshop", ignoreCase = true) -> return "道具商店"
        trimmed.equals("Deposit", ignoreCase = true) -> return "存款"
        trimmed.equals("Withdrawal", ignoreCase = true) -> return "提款"
        trimmed.equals("Refund", ignoreCase = true) -> return "退款"
    }

    // 购买条目：Purchased 10x Health Draught / Purchased Health Draught for 50,000 Credits
    MARKET_LOG_PURCHASE_REGEX.matchEntire(trimmed)?.let { m ->
        val qty = m.groupValues[1].takeIf { it.isNotBlank() }?.let { "${it}× " }.orEmpty()
        val rawItem = m.groupValues[2].trim().trim('[', ']').removeSuffix(".")
        val itemZh = HvDictionary.translateEmbeddedItems(HvDictionary.item(rawItem, language), language)
        val seller = m.groupValues[3].trim()
        val sellerPart = if (seller.isNotEmpty()) {
            "（卖家：${if (seller.equals("Itemshop", ignoreCase = true)) "道具商店" else seller}）"
        } else ""
        val price = m.groupValues[4].trim()
        val pricePart = if (price.isNotEmpty()) "（$price）" else ""
        return "购买 $qty$itemZh$sellerPart$pricePart"
    }

    // 出售条目：Sold 10x Health Draught / Sold Health Draught to xxx for 50,000 Credits
    MARKET_LOG_SOLD_REGEX.matchEntire(trimmed)?.let { m ->
        val qty = m.groupValues[1].takeIf { it.isNotBlank() }?.let { "${it}× " }.orEmpty()
        val rawItem = m.groupValues[2].trim().trim('[', ']').removeSuffix(".")
        val itemZh = HvDictionary.translateEmbeddedItems(HvDictionary.item(rawItem, language), language)
        val buyer = m.groupValues[3].trim()
        val buyerPart = if (buyer.isNotEmpty()) {
            "（买家：${if (buyer.equals("Itemshop", ignoreCase = true)) "道具商店" else buyer}）"
        } else ""
        val price = m.groupValues[4].trim()
        val pricePart = if (price.isNotEmpty()) "（$price）" else ""
        return "出售 $qty$itemZh$buyerPart$pricePart"
    }

    // 订单号条目：Order 12345 - ... / Order 12345 (Health Draught)
    MARKET_LOG_ORDER_ID_REGEX.matchEntire(trimmed)?.let { m ->
        val orderId = m.groupValues[1]
        val rest = m.groupValues[2].trim()
        return if (rest.isEmpty()) "订单 #$orderId"
        else "订单 #$orderId ${translateMarketLogCell("info", rest, language)}"
    }

    // 取消/退回/过期订单
    MARKET_LOG_REFUND_ORDER_REGEX.matchEntire(trimmed)?.let { m ->
        val verb = when (m.groupValues[1].lowercase()) {
            "cancelled", "canceled" -> "取消"
            "expired" -> "过期退回"
            else -> "退回"
        }
        val side = when (m.groupValues[2].lowercase()) {
            "buy" -> "买单"
            "sell" -> "卖单"
            else -> "订单"
        }
        val idPart = m.groupValues[3].takeIf { it.isNotBlank() }?.let { " #$it" }.orEmpty()
        val rest = m.groupValues[4].trim()
        val restZh = if (rest.isNotEmpty()) " ${HvDictionary.translateEmbeddedItems(HvDictionary.item(rest, language), language)}" else ""
        return "$verb$side$idPart$restZh"
    }

    // 投放买单 / 卖单
    MARKET_LOG_BUY_ORDER_REGEX.matchEntire(trimmed)?.let { m ->
        val qty = m.groupValues[1].takeIf { it.isNotBlank() }?.let { "${it}× " }.orEmpty()
        val rawItem = m.groupValues[2].trim().removeSuffix(".")
        val itemZh = HvDictionary.translateEmbeddedItems(HvDictionary.item(rawItem, language), language)
        return "投放买单 $qty$itemZh"
    }
    MARKET_LOG_SELL_ORDER_REGEX.matchEntire(trimmed)?.let { m ->
        val qty = m.groupValues[1].takeIf { it.isNotBlank() }?.let { "${it}× " }.orEmpty()
        val rawItem = m.groupValues[2].trim().removeSuffix(".")
        val itemZh = HvDictionary.translateEmbeddedItems(HvDictionary.item(rawItem, language), language)
        return "投放卖单 $qty$itemZh"
    }

    // 兜底：先精确查物品词典，再翻译句子中任意内嵌的物品名与市场通用术语
    val itemDirect = HvDictionary.item(trimmed, language)
    if (itemDirect != trimmed) return itemDirect

    val withItems = HvDictionary.translateEmbeddedItems(trimmed, language)
    return withItems
        .replace(Regex("""\bDeposit from credit balance\b""", RegexOption.IGNORE_CASE), "从个人账户存款至市场账户")
        .replace(Regex("""\bWithdrawal to credit balance\b""", RegexOption.IGNORE_CASE), "提款至个人账户")
        .replace(Regex("""\bMarket Fee\b""", RegexOption.IGNORE_CASE), "市场手续费")
        .replace(Regex("""\bBackorder\b""", RegexOption.IGNORE_CASE), "商店进货")
        .replace(Regex("""\bItemshop\b""", RegexOption.IGNORE_CASE), "道具商店")
        .replace(Regex("""\bBuy Order\b""", RegexOption.IGNORE_CASE), "买单")
        .replace(Regex("""\bSell Order\b""", RegexOption.IGNORE_CASE), "卖单")
        .replace(Regex("""\bOrder\b""", RegexOption.IGNORE_CASE), "订单")
        .replace(Regex("""\bPurchased\b|\bBought\b""", RegexOption.IGNORE_CASE), "购买")
        .replace(Regex("""\bSold\b""", RegexOption.IGNORE_CASE), "出售")
        .replace(Regex("""\bRefund(?:ed)?\b""", RegexOption.IGNORE_CASE), "退款")
        .replace(Regex("""\bCancelled\b|\bCanceled\b""", RegexOption.IGNORE_CASE), "已取消")
}

// ─── Item Order Book Bottom Sheet ─────────────────────────────────────────────

@Composable
private fun MarketItemDetailSheetContent(
    detail: MarketItemDetailPage?,
    detailRevision: Long,
    marketBalance: Long?,
    isLoading: Boolean,
    isSubmitting: Boolean,
    language: String,
    onNavigateItem: (String, String) -> Unit,
    onSubmitOrder: (isBuy: Boolean, batches: Long, batchPrice: Long) -> Unit,
    onCancelOrder: (isBuy: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    if (isLoading && detail == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.mk_orderbook_loading))
            }
        }
        return
    }
    if (detail == null) return

    val displayName = HvDictionary.itemWithTrophyTier(detail.itemName, language)
    var orderTab by remember(detail.itemId) { mutableIntStateOf(0) } // 0 = Buy, 1 = Sell
    var buyCountText by remember(detail.itemId, detailRevision) {
        mutableStateOf(detail.buyForm?.currentBatchCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var buyPriceText by remember(detail.itemId, detailRevision) {
        mutableStateOf(detail.buyForm?.currentBatchPrice?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var sellCountText by remember(detail.itemId, detailRevision) {
        mutableStateOf(detail.sellForm?.currentBatchCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var sellPriceText by remember(detail.itemId, detailRevision) {
        mutableStateOf(detail.sellForm?.currentBatchPrice?.takeIf { it > 0 }?.toString().orEmpty())
    }

    var pendingConfirmOrder by remember { mutableStateOf<Triple<Boolean, Long, Long>?>(null) }
    var pendingConfirmCancelIsBuy by remember { mutableStateOf<Boolean?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        // Header with prev / next
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = { detail.prevItemId?.let { onNavigateItem(detail.filterCode, it) } },
                enabled = detail.prevItemId != null && !isLoading,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (displayName != detail.itemName) {
                    Text(
                        text = detail.itemName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(
                onClick = { detail.nextItemId?.let { onNavigateItem(detail.filterCode, it) } },
                enabled = detail.nextItemId != null && !isLoading,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }

        Text(
            text = stringResource(R.string.mk_orderbook_stock, formatLong(detail.yourStock), detail.batchSize),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (detail.infoText.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = translateMarketItemInfoText(detail.infoText, language),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.mk_orderbook_open_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))

        // Order Book tables side by side or stacked compactly
        OrderBookSection(
            title = stringResource(R.string.mk_orderbook_sell_orders),
            emptyText = stringResource(R.string.mk_orderbook_no_sell),
            rows = detail.sellOrders.take(8),
            accentColor = MaterialTheme.colorScheme.tertiary,
            onRowTap = { row ->
                val p = row.autofillPrice ?: row.pricePerBatch.toLong()
                val b = row.autofillBatches ?: (row.quantity / detail.batchSize.coerceAtLeast(1)).coerceAtLeast(1)
                orderTab = 0
                buyPriceText = p.toString()
                buyCountText = b.toString()
            },
        )

        Spacer(Modifier.height(8.dp))

        OrderBookSection(
            title = stringResource(R.string.mk_orderbook_buy_orders),
            emptyText = stringResource(R.string.mk_orderbook_no_buy),
            rows = detail.buyOrders.take(8),
            accentColor = MaterialTheme.colorScheme.secondary,
            onRowTap = { row ->
                val p = row.autofillPrice ?: row.pricePerBatch.toLong()
                val maxSellBatches = (detail.yourStock / detail.batchSize.coerceAtLeast(1))
                val b = (row.autofillBatches ?: (row.quantity / detail.batchSize.coerceAtLeast(1)))
                    .coerceAtMost(maxSellBatches.coerceAtLeast(1))
                orderTab = 1
                sellPriceText = p.toString()
                sellCountText = b.toString()
            },
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))

        // Place Buy / Place Sell Form
        TabRow(selectedTabIndex = orderTab) {
            Tab(
                selected = orderTab == 0,
                onClick = { orderTab = 0 },
                text = { Text(stringResource(R.string.mk_orderbook_place_buy)) },
            )
            Tab(
                selected = orderTab == 1,
                onClick = { orderTab = 1 },
                text = { Text(stringResource(R.string.mk_orderbook_place_sell)) },
            )
        }
        Spacer(Modifier.height(10.dp))

        val isBuy = orderTab == 0
        val activeForm = if (isBuy) detail.buyForm else detail.sellForm
        val countText = if (isBuy) buyCountText else sellCountText
        val priceText = if (isBuy) buyPriceText else sellPriceText

        val thousandSep = remember { AmountThousandSeparatorTransformation() }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = countText,
                onValueChange = { v ->
                    val filtered = v.filter { it.isDigit() }
                    if (isBuy) buyCountText = filtered else sellCountText = filtered
                },
                label = { Text(stringResource(R.string.mk_orderbook_batches, detail.batchSize)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = thousandSep,
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = priceText,
                onValueChange = { v ->
                    val filtered = v.filter { it.isDigit() }
                    if (isBuy) buyPriceText = filtered else sellPriceText = filtered
                },
                label = { Text(stringResource(R.string.mk_orderbook_batch_price)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = thousandSep,
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        val batches = countText.toLongOrNull() ?: 0L
        val batchPrice = priceText.toLongOrNull() ?: 0L
        val estTotal = batches * batchPrice
        val unitPrice = if (detail.batchSize > 0) batchPrice.toDouble() / detail.batchSize else batchPrice.toDouble()

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.mk_orderbook_est_total,
                    formatLong(estTotal),
                    formatPrice(unitPrice),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (marketBalance != null) {
                val insufficient = isBuy && estTotal > marketBalance
                Text(
                    text = "${stringResource(R.string.market_balance)}: ${formatLong(marketBalance)} C",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (insufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activeForm != null && (activeForm.currentBatchCount > 0L || activeForm.cancelButton != null)) {
                OutlinedButton(
                    onClick = { pendingConfirmCancelIsBuy = isBuy },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.mk_orderbook_cancel_order))
                }
            }
            Button(
                onClick = {
                    if (batches > 0L && batchPrice > 0L) {
                        pendingConfirmOrder = Triple(isBuy, batches, batchPrice)
                    }
                },
                enabled = activeForm != null && !isSubmitting && batches > 0L && batchPrice > 0L,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (isBuy) R.string.mk_orderbook_submit_buy else R.string.mk_orderbook_submit_sell,
                    ),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(stringResource(R.string.mk_close))
        }
    }

    pendingConfirmOrder?.let { (confirmBuy, batches, batchPrice) ->
        val totalItems = batches * detail.batchSize
        val totalCost = batches * batchPrice
        AlertDialog(
            onDismissRequest = { pendingConfirmOrder = null },
            title = {
                Text(
                    stringResource(
                        if (confirmBuy) R.string.mk_orderbook_place_buy else R.string.mk_orderbook_place_sell,
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (confirmBuy) R.string.mk_orderbook_confirm_buy else R.string.mk_orderbook_confirm_sell,
                        batches,
                        formatLong(totalItems),
                        formatLong(batchPrice),
                        formatLong(totalCost),
                    ),
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingConfirmOrder = null
                    onSubmitOrder(confirmBuy, batches, batchPrice)
                }) {
                    Text(stringResource(R.string.mk_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmOrder = null }) {
                    Text(stringResource(R.string.mk_cancel))
                }
            },
        )
    }

    pendingConfirmCancelIsBuy?.let { cancelBuy ->
        AlertDialog(
            onDismissRequest = { pendingConfirmCancelIsBuy = null },
            title = { Text(stringResource(R.string.mk_orderbook_cancel_order)) },
            text = { Text(stringResource(R.string.mk_orderbook_confirm_cancel, displayName)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmCancelIsBuy = null
                        onCancelOrder(cancelBuy)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.mk_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmCancelIsBuy = null }) {
                    Text(stringResource(R.string.mk_cancel))
                }
            },
        )
    }
}

@Composable
private fun OrderBookSection(
    title: String,
    emptyText: String,
    rows: List<MarketOrderBookRow>,
    accentColor: androidx.compose.ui.graphics.Color,
    onRowTap: (MarketOrderBookRow) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = accentColor)
            Spacer(Modifier.height(4.dp))
            if (rows.isEmpty()) {
                Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.mk_orderbook_col_qty), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.mk_orderbook_col_price), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(stringResource(R.string.mk_orderbook_col_total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRowTap(row) }
                            .padding(vertical = 3.dp),
                    ) {
                        Text(formatLong(row.quantity), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(row.priceText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = accentColor, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(row.totalText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

// ─── Dialogs: Transfer, Single Price, Full Reference Price Manager ────────────

@Composable
private fun MarketTransferDialog(
    balances: MarketBalances,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onDeposit: (Long) -> Unit,
    onWithdraw: (Long) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L
    val thousandSep = remember { AmountThousandSeparatorTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mk_transfer_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(R.string.market_account_balance)}: ${formatLong(balances.accountBalance)} C",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "${stringResource(R.string.market_balance)}: ${formatLong(balances.marketBalance)} C",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.mk_transfer_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = thousandSep,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { amountText = balances.accountBalance.toString() },
                        label = { Text(stringResource(R.string.mk_transfer_max_account), style = MaterialTheme.typography.labelSmall) },
                    )
                    AssistChip(
                        onClick = { amountText = balances.marketBalance.toString() },
                        label = { Text(stringResource(R.string.mk_transfer_max_market), style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (amount > 0L) onWithdraw(amount) },
                    enabled = !isSubmitting && amount > 0L,
                ) {
                    Text(stringResource(R.string.mk_withdraw))
                }
                Button(
                    onClick = { if (amount > 0L) onDeposit(amount) },
                    enabled = !isSubmitting && amount > 0L,
                ) {
                    Text(stringResource(R.string.mk_deposit))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.mk_cancel))
            }
        },
    )
}

@Composable
private fun SingleRefPriceDialog(
    item: MarketBrowseItem,
    currentRefPrice: Double?,
    language: String,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit,
) {
    val displayName = HvDictionary.item(item.name, language)
    var priceText by remember(item.name) {
        mutableStateOf(currentRefPrice?.let { formatPrice(it) }.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mk_single_price_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (displayName != item.name) {
                    Text(item.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { v -> priceText = v.filter { it.isDigit() || it == '.' } },
                    label = { Text(stringResource(R.string.mk_single_price_label)) },
                    supportingText = { Text(stringResource(R.string.mk_single_price_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.marketBid > 0.0) {
                        AssistChip(
                            onClick = { priceText = formatPrice(item.marketBid) },
                            label = {
                                Text(
                                    stringResource(R.string.mk_single_price_use_bid, formatPrice(item.marketBid)),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                    if (item.marketAsk > 0.0) {
                        AssistChip(
                            onClick = { priceText = formatPrice(item.marketAsk) },
                            label = {
                                Text(
                                    stringResource(R.string.mk_single_price_use_ask, formatPrice(item.marketAsk)),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = priceText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                onSave(parsed)
            }) {
                Text(stringResource(R.string.mk_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.mk_cancel))
            }
        },
    )
}

@Composable
private fun ReferencePriceEditorDialog(
    snapshot: ItemPriceSnapshot,
    language: String,
    onDismiss: () -> Unit,
    onSaveSingle: (String, Double?) -> Unit,
    onSaveBulk: (String) -> String?,
    onResetDefaults: () -> Unit,
) {
    var editorTab by remember { mutableIntStateOf(0) } // 0 = List, 1 = Bulk Text
    var search by remember { mutableStateOf("") }
    var bulkText by remember(snapshot.updatedAtMillis) {
        mutableStateOf(
            snapshot.prices.entries.joinToString("\n") { (name, price) ->
                "$name @ ${formatPrice(price)}"
            },
        )
    }
    var bulkErrorLine by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var editingListItemName by remember { mutableStateOf<String?>(null) }

    val allKnownItems = remember(snapshot) {
        val set = linkedSetOf<String>()
        ItemPriceRepository.GROUPS.values.forEach { set.addAll(it) }
        set.addAll(snapshot.prices.keys)
        set.addAll(snapshot.marketQuotes.keys)
        set.toList()
    }

    val filteredListItems = remember(allKnownItems, search, language) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) allKnownItems
        else allKnownItems.filter { name ->
            val tierTag = HvDictionary.trophyTier(name)?.let { "t$it" }.orEmpty()
            name.lowercase().contains(q) || HvDictionary.item(name, language).lowercase().contains(q) || (tierTag.isNotEmpty() && tierTag == q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mk_editor_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TabRow(selectedTabIndex = editorTab) {
                    Tab(
                        selected = editorTab == 0,
                        onClick = { editorTab = 0 },
                        text = { Text(stringResource(R.string.mk_editor_tab_list)) },
                    )
                    Tab(
                        selected = editorTab == 1,
                        onClick = { editorTab = 1 },
                        text = { Text(stringResource(R.string.mk_editor_tab_bulk)) },
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (editorTab == 0) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(stringResource(R.string.mk_search_hint), style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(filteredListItems, key = { it }) { name ->
                            val displayName = HvDictionary.itemWithTrophyTier(name, language)
                            val price = snapshot.prices[name]?.takeIf { it > 0.0 }
                            val quote = snapshot.marketQuotes[name]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingListItemName = name }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    com.hv.pocket.core.ui.components.HvItemLabel(name, displayName, style = MaterialTheme.typography.bodySmall)
                                    if (quote != null && (quote.bid > 0 || quote.ask > 0)) {
                                        Text(
                                            text = "Bid ${formatPrice(quote.bid)} / Ask ${formatPrice(quote.ask)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = price?.let { "${formatPrice(it)} C" } ?: stringResource(R.string.mk_ref_unset),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (price != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.mk_editor_bulk_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = {
                            bulkText = it
                            bulkErrorLine = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                    bulkErrorLine?.let { errLine ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.mk_editor_bulk_error, errLine),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.mk_editor_reset))
                }
                if (editorTab == 1) {
                    Button(onClick = {
                        val err = onSaveBulk(bulkText)
                        if (err == null) {
                            onDismiss()
                        } else {
                            bulkErrorLine = err
                        }
                    }) {
                        Text(stringResource(R.string.mk_save))
                    }
                } else {
                    Button(onClick = onDismiss) {
                        Text(stringResource(R.string.mk_close))
                    }
                }
            }
        },
        dismissButton = if (editorTab == 1) {
            {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.mk_cancel))
                }
            }
        } else null,
    )

    editingListItemName?.let { itemName ->
        val quote = snapshot.marketQuotes[itemName]
        SingleRefPriceDialog(
            item = MarketBrowseItem(
                itemId = quote?.itemId.orEmpty(),
                name = itemName,
                filterCode = "",
                yourStock = quote?.yourStock ?: 0L,
                marketBid = quote?.bid ?: 0.0,
                marketAsk = quote?.ask ?: 0.0,
                marketStock = quote?.marketStock ?: 0L,
            ),
            currentRefPrice = snapshot.prices[itemName]?.takeIf { it > 0.0 },
            language = language,
            onDismiss = { editingListItemName = null },
            onSave = { newPrice ->
                editingListItemName = null
                onSaveSingle(itemName, newPrice)
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.mk_editor_reset)) },
            text = { Text(stringResource(R.string.mk_editor_reset_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetDefaults()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.mk_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.mk_cancel))
                }
            },
        )
    }
}

// ─── Formatting Helpers ───────────────────────────────────────────────────────

private fun formatLong(value: Long): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)

private fun formatCompactLong(value: Long): String = when {
    value >= 1_000_000L -> String.format(Locale.US, "%.2fM", value / 1_000_000.0)
    value >= 10_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> formatLong(value)
}

private fun formatPrice(value: Double): String {
    if (value == 0.0) return "0"
    val df = DecimalFormat("#,##0.##")
    return df.format(value)
}

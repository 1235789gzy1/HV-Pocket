package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.feature.bazaar.data.CurrencyExchangePage
import com.hentaiverse.app.feature.bazaar.data.ExchangeMarketType
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.feature.bazaar.data.ExchangeOrderBookRow
import com.hentaiverse.app.feature.bazaar.data.MyExchangeOrder
import java.text.NumberFormat
import java.util.Locale

private val ASK_COLOR = Color(0xFFD84315)
private val BID_COLOR = Color(0xFF2E7D32)

/**
 * E-Hentai 货币交易所（Hath ↔ Credits / GP (kGP) ↔ Credits 挂单交易）。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CurrencyExchangeScreen(
    navController: NavController,
    viewModel: CurrencyExchangeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val page = state.currentPage

    var orderSideIsBuy by remember(state.selectedMarket) { mutableStateOf(true) }
    var countInput by remember(state.selectedMarket) { mutableStateOf("") }
    var priceInput by remember(state.selectedMarket) { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    val isLandscape = LocalIsLandscape.current

    Scaffold(
        topBar = {
            if (!isLandscape) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.bazaar_tab_exchange)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    actions = {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.isLoading && !state.isSubmitting,
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!isLandscape) {
                BazaarSubTabRow(navController, selectedIndex = 7)
            }

            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // 两个交易对切换：Hath ↔ Credits | GP (kGP) ↔ Credits
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExchangeMarketType.entries.forEach { market ->
                    FilterChip(
                        selected = state.selectedMarket == market,
                        onClick = { viewModel.selectMarket(market) },
                        label = { Text(market.titleZh, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (isLandscape) {
                    IconButton(
                        onClick = { viewModel.refresh() },
                        enabled = !state.isLoading && !state.isSubmitting,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                }
            }

            state.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.dismissStatus() }) { Text(stringResource(R.string.eqa_close)) }
                    }
                }
            }

            state.statusMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.dismissStatus() }) { Text(stringResource(R.string.eqa_close)) }
                    }
                }
            }

            if (page == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.isLoading) {
                        CircularProgressIndicator()
                    } else {
                        OutlinedButton(onClick = { viewModel.refresh() }) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }
                return@Column
            }

            if (!page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.character_login_required),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                return@Column
            }

            val onPickOrderRow: (ExchangeOrderBookRow, Boolean) -> Unit = { row, pickedFromAsk ->
                val unitPrice = row.numericPrice
                if (unitPrice != null) {
                    priceInput = unitPrice.toString()
                    orderSideIsBuy = pickedFromAsk
                    val targetCount = if (pickedFromAsk) {
                        val maxAfford = page.availableCreditsNumeric?.let { avail ->
                            if (unitPrice > 0L) avail / unitPrice else 0L
                        }
                        when {
                            row.numericCount != null && maxAfford != null -> minOf(row.numericCount, maxAfford)
                            maxAfford != null -> maxAfford
                            else -> row.numericCount
                        }
                    } else {
                        val maxSell = page.availableAssetNumeric
                        when {
                            row.numericCount != null && maxSell != null -> minOf(row.numericCount, maxSell)
                            maxSell != null -> maxSell
                            else -> row.numericCount
                        }
                    }
                    countInput = targetCount?.takeIf { it > 0L }?.toString().orEmpty()
                }
            }

            if (isLandscape) {
                // 横屏双列货币交易所：左列账户资金 + 挂单下单 + 我的挂单，右列买卖盘口 + 最近成交
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExchangeBalanceCard(page = page)
                        ExchangePlaceOrderCard(
                            market = state.selectedMarket,
                            isBuy = orderSideIsBuy,
                            onSideChange = { orderSideIsBuy = it },
                            countInput = countInput,
                            onCountChange = { countInput = it },
                            priceInput = priceInput,
                            onPriceChange = { priceInput = it },
                            availableCredits = page.availableCreditsNumeric,
                            availableAsset = page.availableAssetNumeric,
                            canSubmit = !state.isSubmitting && (if (orderSideIsBuy) page.buyForm != null else page.sellForm != null),
                            onSubmit = { viewModel.placeOrder(orderSideIsBuy, countInput, priceInput) },
                        )
                        if (page.myOrders.isNotEmpty()) {
                            MyExchangeOrdersCard(
                                orders = page.myOrders,
                                unitLabel = state.selectedMarket.assetUnit,
                                isSubmitting = state.isSubmitting,
                                onCancel = { viewModel.cancelOrder(it) },
                            )
                        }
                    }
                    androidx.compose.material3.VerticalDivider()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExchangeOrderBookCard(
                            sellBook = page.sellOrderBook,
                            buyBook = page.buyOrderBook,
                            unitLabel = state.selectedMarket.assetUnit,
                            onPickOrder = onPickOrderRow,
                        )
                        if (page.recentTrades.isNotEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(stringResource(R.string.exchange_recent_trades), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    page.recentTrades.take(15).forEach { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(row.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.3f))
                                            Text("${row.count} ${state.selectedMarket.assetUnit}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                            Text(row.price, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 1. 账户资金与行情摘要
                    item(key = "balance_stats") {
                        ExchangeBalanceCard(page = page)
                    }

                    // 2. 挂单下单卡片（买单 / 卖单切换 + 点盘口自动填价与最大数量）
                    item(key = "order_form") {
                        ExchangePlaceOrderCard(
                            market = state.selectedMarket,
                            isBuy = orderSideIsBuy,
                            onSideChange = { orderSideIsBuy = it },
                            countInput = countInput,
                            onCountChange = { countInput = it },
                            priceInput = priceInput,
                            onPriceChange = { priceInput = it },
                            availableCredits = page.availableCreditsNumeric,
                            availableAsset = page.availableAssetNumeric,
                            canSubmit = !state.isSubmitting && (if (orderSideIsBuy) page.buyForm != null else page.sellForm != null),
                            onSubmit = { viewModel.placeOrder(orderSideIsBuy, countInput, priceInput) },
                        )
                    }

                    // 3. 我的当前挂单
                    if (page.myOrders.isNotEmpty()) {
                        item(key = "my_orders") {
                            MyExchangeOrdersCard(
                                orders = page.myOrders,
                                unitLabel = state.selectedMarket.assetUnit,
                                isSubmitting = state.isSubmitting,
                                onCancel = { viewModel.cancelOrder(it) },
                            )
                        }
                    }

                    // 4. 买卖盘口（点击任意档位自动填入单价与最大可成交数量）
                    item(key = "order_books") {
                        ExchangeOrderBookCard(
                            sellBook = page.sellOrderBook,
                            buyBook = page.buyOrderBook,
                            unitLabel = state.selectedMarket.assetUnit,
                            onPickOrder = onPickOrderRow,
                        )
                    }

                    // 5. 最近成交记录
                    if (page.recentTrades.isNotEmpty()) {
                        item(key = "recent_trades") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(stringResource(R.string.exchange_recent_trades), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    page.recentTrades.take(15).forEach { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(row.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.3f))
                                            Text("${row.count} ${state.selectedMarket.assetUnit}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                            Text(row.price, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExchangeBalanceCard(page: CurrencyExchangePage) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(stringResource(R.string.exchange_avail_credits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${page.availableCredits} C", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.exchange_avail_asset, page.marketType.assetUnit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(page.availableAsset, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (page.stats.isNotEmpty()) {
                HorizontalDivider()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    page.stats.forEach { (k, v) ->
                        Text(
                            text = "$k: $v",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExchangePlaceOrderCard(
    market: ExchangeMarketType,
    isBuy: Boolean,
    onSideChange: (Boolean) -> Unit,
    countInput: String,
    onCountChange: (String) -> Unit,
    priceInput: String,
    onPriceChange: (String) -> Unit,
    availableCredits: Long?,
    availableAsset: Long?,
    canSubmit: Boolean,
    onSubmit: () -> Unit,
) {
    val countNum = countInput.replace(",", "").trim().toLongOrNull() ?: 0L
    val priceNum = priceInput.replace(",", "").trim().toLongOrNull() ?: 0L
    val totalCredits = if (countNum > 0L && priceNum > 0L) countNum * priceNum else 0L
    val maxBuyCount = if (isBuy && priceNum > 0L && availableCredits != null) availableCredits / priceNum else null
    val isInsufficientFunds = when {
        isBuy && availableCredits != null && countNum > 0L && priceNum > 0L -> countNum > (availableCredits / priceNum)
        !isBuy && availableAsset != null && countNum > 0L -> countNum > availableAsset
        else -> false
    }
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isBuy,
                    onClick = { onSideChange(true) },
                    label = { Text(stringResource(R.string.exchange_side_buy, market.assetUnit), fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = !isBuy,
                    onClick = { onSideChange(false) },
                    label = { Text(stringResource(R.string.exchange_side_sell, market.assetUnit), fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = countInput,
                    onValueChange = { onCountChange(it.filter { ch -> ch.isDigit() }) },
                    label = { Text(stringResource(R.string.exchange_field_count, market.assetUnit)) },
                    isError = isInsufficientFunds,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { onPriceChange(it.filter { ch -> ch.isDigit() }) },
                    label = { Text(stringResource(R.string.exchange_field_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            // 最大可买 / 最大可卖快捷填入栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (totalCredits > 0L) {
                    Text(
                        text = stringResource(R.string.exchange_est_total, formatter.format(totalCredits)),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isInsufficientFunds) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (isBuy && maxBuyCount != null) {
                    TextButton(
                        onClick = { onCountChange(if (maxBuyCount > 0L) maxBuyCount.toString() else "") },
                        enabled = maxBuyCount > 0L,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.exchange_max_buy, formatter.format(maxBuyCount), market.assetUnit),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else if (!isBuy && availableAsset != null) {
                    TextButton(
                        onClick = { onCountChange(if (availableAsset > 0L) availableAsset.toString() else "") },
                        enabled = availableAsset > 0L,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.exchange_max_sell, formatter.format(availableAsset), market.assetUnit),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (isInsufficientFunds) {
                Text(
                    text = if (isBuy) {
                        stringResource(R.string.exchange_err_insufficient_credits, formatter.format(maxBuyCount ?: 0L), market.assetUnit)
                    } else {
                        stringResource(R.string.exchange_err_insufficient_asset, market.assetUnit, formatter.format(availableAsset ?: 0L))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = onSubmit,
                enabled = canSubmit && countNum > 0L && priceNum > 0L && !isInsufficientFunds,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuy) BID_COLOR else ASK_COLOR,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(if (isBuy) R.string.exchange_submit_buy else R.string.exchange_submit_sell, market.assetUnit),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun MyExchangeOrdersCard(
    orders: List<MyExchangeOrder>,
    unitLabel: String,
    isSubmitting: Boolean,
    onCancel: (MyExchangeOrder) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.exchange_my_orders, orders.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            orders.forEach { order ->
                val sideLabel = stringResource(if (order.isBuy) R.string.exchange_order_buy else R.string.exchange_order_sell)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$sideLabel · ${order.count} $unitLabel @ ${order.price} C",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (order.isBuy) BID_COLOR else ASK_COLOR,
                        )
                        if (order.total.isNotBlank()) {
                            Text(stringResource(R.string.exchange_order_total, order.total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = { onCancel(order) },
                        enabled = !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.exchange_order_cancel), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExchangeOrderBookCard(
    sellBook: List<ExchangeOrderBookRow>,
    buyBook: List<ExchangeOrderBookRow>,
    unitLabel: String,
    onPickOrder: (ExchangeOrderBookRow, Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.exchange_order_book_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 卖单簿（Ask）
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.exchange_ask_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ASK_COLOR)
                    if (sellBook.isEmpty()) {
                        Text(stringResource(R.string.exchange_ask_empty), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        sellBook.take(12).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = row.numericPrice != null) {
                                        onPickOrder(row, true)
                                    }
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(row.price, style = MaterialTheme.typography.bodySmall, color = ASK_COLOR, fontWeight = FontWeight.SemiBold)
                                Text("${row.count} $unitLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // 买单簿（Bid）
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.exchange_bid_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BID_COLOR)
                    if (buyBook.isEmpty()) {
                        Text(stringResource(R.string.exchange_bid_empty), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        buyBook.take(12).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = row.numericPrice != null) {
                                        onPickOrder(row, false)
                                    }
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(row.price, style = MaterialTheme.typography.bodySmall, color = BID_COLOR, fontWeight = FontWeight.SemiBold)
                                Text("${row.count} $unitLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

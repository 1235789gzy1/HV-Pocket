package com.hentaiverse.app.feature.bazaar.presentation

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.hv.ItemPriceSnapshot
import com.hentaiverse.app.core.hv.MarketQuote
import com.hentaiverse.app.core.hv.PriceSource
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.MarketBalances
import com.hentaiverse.app.feature.bazaar.data.MarketBrowseItem
import com.hentaiverse.app.feature.bazaar.data.MarketCategory
import com.hentaiverse.app.feature.bazaar.data.MarketItemDetailPage
import com.hentaiverse.app.feature.bazaar.data.MarketLogPage
import com.hentaiverse.app.feature.bazaar.data.MarketOrdersPage
import com.hentaiverse.app.feature.bazaar.data.MarketParser
import com.hentaiverse.app.feature.bazaar.data.MarketScreenTab
import com.hentaiverse.app.feature.bazaar.data.MarketUserOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MarketStatusMessage {
    data class Resource(@StringRes val resId: Int, val args: List<Any> = emptyList()) : MarketStatusMessage
    data class Plain(val text: String) : MarketStatusMessage
}

data class MarketUiState(
    val selectedTab: MarketScreenTab = MarketScreenTab.BROWSE,
    val selectedCategory: MarketCategory = MarketCategory.CONSUMABLES,
    val availableCategories: List<MarketCategory> = MarketCategory.entries,
    val balances: MarketBalances = MarketBalances(),
    val isLoading: Boolean = false,
    val isFetchingAllCategories: Boolean = false,
    val fetchAllProgress: Pair<Int, Int>? = null,
    val isSubmittingAction: Boolean = false,
    val browseCache: Map<String, List<MarketBrowseItem>> = emptyMap(),
    val buyOrdersCache: Map<String, MarketOrdersPage> = emptyMap(),
    val sellOrdersCache: Map<String, MarketOrdersPage> = emptyMap(),
    val accountLog: MarketLogPage? = null,
    val tradeLog: MarketLogPage? = null,
    val searchQuery: String = "",
    val onlyInStock: Boolean = false,
    val priceSnapshot: ItemPriceSnapshot = ItemPriceSnapshot(),
    val isDetailOpen: Boolean = false,
    val isDetailLoading: Boolean = false,
    val selectedItemDetail: MarketItemDetailPage? = null,
    val detailRevision: Long = 0L,
    val statusMessage: MarketStatusMessage? = null,
) {
    val currentBrowseItems: List<MarketBrowseItem>
        get() = browseCache[selectedCategory.filterCode].orEmpty()

    val currentOrdersPage: MarketOrdersPage?
        get() = when (selectedTab) {
            MarketScreenTab.MY_BUY_ORDERS -> buyOrdersCache[selectedCategory.filterCode]
            MarketScreenTab.MY_SELL_ORDERS -> sellOrdersCache[selectedCategory.filterCode]
            else -> null
        }

    val currentLogPage: MarketLogPage?
        get() = when (selectedTab) {
            MarketScreenTab.ACCOUNT_LOG -> accountLog
            MarketScreenTab.TRADE_LOG -> tradeLog
            else -> null
        }

    val pricedItemCount: Int
        get() = priceSnapshot.prices.values.count { it > 0.0 }
}

private data class MarketInternalState(
    val selectedTab: MarketScreenTab = MarketScreenTab.BROWSE,
    val selectedCategory: MarketCategory = MarketCategory.CONSUMABLES,
    val availableCategories: List<MarketCategory> = MarketCategory.entries,
    val balances: MarketBalances = MarketBalances(),
    val isLoading: Boolean = false,
    val isFetchingAllCategories: Boolean = false,
    val fetchAllProgress: Pair<Int, Int>? = null,
    val isSubmittingAction: Boolean = false,
    val browseCache: Map<String, List<MarketBrowseItem>> = emptyMap(),
    val buyOrdersCache: Map<String, MarketOrdersPage> = emptyMap(),
    val sellOrdersCache: Map<String, MarketOrdersPage> = emptyMap(),
    val accountLog: MarketLogPage? = null,
    val tradeLog: MarketLogPage? = null,
    val searchQuery: String = "",
    val onlyInStock: Boolean = false,
    val isDetailOpen: Boolean = false,
    val isDetailLoading: Boolean = false,
    val selectedItemDetail: MarketItemDetailPage? = null,
    val detailRevision: Long = 0L,
    val statusMessage: MarketStatusMessage? = null,
)

@HiltViewModel
class BazaarMarketViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: MarketParser,
    private val itemPriceRepository: ItemPriceRepository,
) : ViewModel() {

    private val internalState = MutableStateFlow(MarketInternalState())

    val uiState: StateFlow<MarketUiState> = combine(
        internalState,
        itemPriceRepository.snapshot,
    ) { state, snapshot ->
        MarketUiState(
            selectedTab = state.selectedTab,
            selectedCategory = state.selectedCategory,
            availableCategories = state.availableCategories,
            balances = state.balances,
            isLoading = state.isLoading,
            isFetchingAllCategories = state.isFetchingAllCategories,
            fetchAllProgress = state.fetchAllProgress,
            isSubmittingAction = state.isSubmittingAction,
            browseCache = state.browseCache,
            buyOrdersCache = state.buyOrdersCache,
            sellOrdersCache = state.sellOrdersCache,
            accountLog = state.accountLog,
            tradeLog = state.tradeLog,
            searchQuery = state.searchQuery,
            onlyInStock = state.onlyInStock,
            priceSnapshot = snapshot,
            isDetailOpen = state.isDetailOpen,
            isDetailLoading = state.isDetailLoading,
            selectedItemDetail = state.selectedItemDetail,
            detailRevision = state.detailRevision,
            statusMessage = state.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MarketUiState(priceSnapshot = itemPriceRepository.snapshot.value),
    )

    init {
        loadCurrentTab(forceRefresh = false)
    }

    fun selectTab(tab: MarketScreenTab) {
        if (internalState.value.selectedTab == tab) return
        internalState.update { it.copy(selectedTab = tab, statusMessage = null) }
        loadCurrentTab(forceRefresh = false)
    }

    fun selectCategory(category: MarketCategory) {
        if (internalState.value.selectedCategory == category) return
        internalState.update { it.copy(selectedCategory = category, statusMessage = null) }
        loadCurrentTab(forceRefresh = false)
    }

    fun updateSearchQuery(query: String) {
        internalState.update { it.copy(searchQuery = query) }
    }

    fun toggleOnlyInStock() {
        internalState.update { it.copy(onlyInStock = !it.onlyInStock) }
    }

    fun clearStatusMessage() {
        internalState.update { it.copy(statusMessage = null) }
    }

    fun refresh() {
        loadCurrentTab(forceRefresh = true)
    }

    fun loadCurrentTab(forceRefresh: Boolean) {
        val state = internalState.value
        val tab = state.selectedTab
        val filter = state.selectedCategory.filterCode

        if (!forceRefresh) {
            val hasCache = when (tab) {
                MarketScreenTab.BROWSE -> state.browseCache.containsKey(filter)
                MarketScreenTab.MY_BUY_ORDERS -> state.buyOrdersCache.containsKey(filter)
                MarketScreenTab.MY_SELL_ORDERS -> state.sellOrdersCache.containsKey(filter)
                MarketScreenTab.ACCOUNT_LOG -> state.accountLog != null
                MarketScreenTab.TRADE_LOG -> state.tradeLog != null
            }
            if (hasCache) return
        }

        viewModelScope.launch {
            internalState.update { it.copy(isLoading = true) }
            when (tab) {
                MarketScreenTab.BROWSE -> fetchBrowseCategory(filter)
                MarketScreenTab.MY_BUY_ORDERS -> fetchOrdersPage(isBuyOrders = true, filterCode = filter)
                MarketScreenTab.MY_SELL_ORDERS -> fetchOrdersPage(isBuyOrders = false, filterCode = filter)
                MarketScreenTab.ACCOUNT_LOG -> fetchLogPage(isTradeLog = false)
                MarketScreenTab.TRADE_LOG -> fetchLogPage(isTradeLog = true)
            }
            internalState.update { it.copy(isLoading = false) }
        }
    }

    private suspend fun fetchBrowseCategory(filterCode: String): List<MarketBrowseItem>? {
        val url = buildMarketUrl(MarketScreenTab.BROWSE, filterCode)
        val result = httpClient.get(url)
        if (!result.isSuccess) {
            setHttpError(result.statusCode, result.errorMessage)
            return null
        }
        val parsed = parser.parseBrowsePage(result.body, filterCode)
        if (!parsed.isLoggedIn) {
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_login_expired))
            }
            return null
        }

        val now = System.currentTimeMillis()
        if (parsed.items.isNotEmpty()) {
            val quotes = parsed.items.associate { item ->
                item.name to MarketQuote(
                    itemId = item.itemId,
                    bid = item.marketBid,
                    ask = item.marketAsk,
                    yourStock = item.yourStock,
                    marketStock = item.marketStock,
                    updatedAtMillis = now,
                )
            }
            itemPriceRepository.saveMarketQuotes(quotes)
        }

        internalState.update { cur ->
            val nextCats = parsed.availableCategories.ifEmpty { cur.availableCategories }
            val nextSelected = if (cur.selectedCategory in nextCats) cur.selectedCategory else nextCats.first()
            cur.copy(
                balances = parsed.balances,
                availableCategories = nextCats,
                selectedCategory = nextSelected,
                browseCache = cur.browseCache + (filterCode to parsed.items),
                statusMessage = parsed.statusMessage?.let { MarketStatusMessage.Plain(it) } ?: cur.statusMessage,
            )
        }
        return parsed.items
    }

    private suspend fun fetchOrdersPage(isBuyOrders: Boolean, filterCode: String) {
        val tab = if (isBuyOrders) MarketScreenTab.MY_BUY_ORDERS else MarketScreenTab.MY_SELL_ORDERS
        val url = buildMarketUrl(tab, filterCode)
        val result = httpClient.get(url)
        if (!result.isSuccess) {
            setHttpError(result.statusCode, result.errorMessage)
            return
        }
        val parsed = parser.parseOrdersPage(result.body, isBuyOrders = isBuyOrders, filterCode = filterCode)
        if (!parsed.isLoggedIn) {
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_login_expired))
            }
            return
        }
        internalState.update { cur ->
            val nextCats = parsed.availableCategories.ifEmpty { cur.availableCategories }
            val nextSelected = if (cur.selectedCategory in nextCats) cur.selectedCategory else nextCats.first()
            cur.copy(
                balances = parsed.balances,
                availableCategories = nextCats,
                selectedCategory = nextSelected,
                buyOrdersCache = if (isBuyOrders) cur.buyOrdersCache + (filterCode to parsed) else cur.buyOrdersCache,
                sellOrdersCache = if (!isBuyOrders) cur.sellOrdersCache + (filterCode to parsed) else cur.sellOrdersCache,
                statusMessage = parsed.statusMessage?.let { MarketStatusMessage.Plain(it) } ?: cur.statusMessage,
            )
        }
    }

    private suspend fun fetchLogPage(isTradeLog: Boolean) {
        val tab = if (isTradeLog) MarketScreenTab.TRADE_LOG else MarketScreenTab.ACCOUNT_LOG
        val url = buildMarketUrl(tab, null)
        val result = httpClient.get(url)
        if (!result.isSuccess) {
            setHttpError(result.statusCode, result.errorMessage)
            return
        }
        val parsed = parser.parseLogPage(result.body, isTradeLog = isTradeLog)
        if (!parsed.isLoggedIn) {
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_login_expired))
            }
            return
        }
        internalState.update { cur ->
            cur.copy(
                balances = parsed.balances,
                accountLog = if (!isTradeLog) parsed else cur.accountLog,
                tradeLog = if (isTradeLog) parsed else cur.tradeLog,
                statusMessage = parsed.statusMessage?.let { MarketStatusMessage.Plain(it) } ?: cur.statusMessage,
            )
        }
    }

    // ─── Reference Price Manager (HV Utils $price) ───────────────────────────────

    fun applyRefPricesFromCurrentCategory(source: PriceSource) {
        val currentItems = uiState.value.currentBrowseItems
        if (currentItems.isEmpty()) return
        viewModelScope.launch {
            val names = currentItems.map { it.name }
            itemPriceRepository.applyMarketQuotes(source, names)
            val msgRes = if (source == PriceSource.BID) R.string.mk_ref_updated_bid else R.string.mk_ref_updated_ask
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(msgRes, listOf(names.size)))
            }
        }
    }

    fun fetchAllCategoriesAndUpdateRefPrices(source: PriceSource) {
        if (internalState.value.isFetchingAllCategories) return
        viewModelScope.launch {
            val categories = internalState.value.availableCategories.ifEmpty { MarketCategory.entries }
            internalState.update {
                it.copy(
                    isFetchingAllCategories = true,
                    fetchAllProgress = 0 to categories.size,
                    statusMessage = null,
                )
            }
            val fetchedNames = linkedSetOf<String>()
            var aborted = false
            categories.forEachIndexed { idx, cat ->
                internalState.update { it.copy(fetchAllProgress = (idx + 1) to categories.size) }
                val items = fetchBrowseCategory(cat.filterCode)
                if (items == null) {
                    aborted = true
                } else {
                    items.forEach { fetchedNames.add(it.name) }
                }
                if (idx < categories.lastIndex && !aborted) {
                    delay(RATE_LIMIT_DELAY_MS)
                }
            }
            if (fetchedNames.isNotEmpty()) {
                itemPriceRepository.applyMarketQuotes(source, fetchedNames)
                internalState.update {
                    it.copy(
                        statusMessage = MarketStatusMessage.Resource(
                            R.string.mk_ref_all_updated,
                            listOf(fetchedNames.size),
                        ),
                    )
                }
            }
            internalState.update {
                it.copy(isFetchingAllCategories = false, fetchAllProgress = null)
            }
        }
    }

    fun setSingleRefPrice(itemName: String, price: Double?) {
        viewModelScope.launch {
            itemPriceRepository.setPrice(itemName, price)
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_single_price_saved, listOf(itemName)))
            }
        }
    }

    fun saveRefPricesMap(prices: Map<String, Double>, replace: Boolean = false) {
        viewModelScope.launch {
            itemPriceRepository.setPrices(prices, replace = replace)
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_editor_saved))
            }
        }
    }

    /**
     * Parses HV Utils `Name @ Price` text format and saves to [ItemPriceRepository].
     * Returns null on success, or the offending line text if validation fails.
     */
    fun saveBulkRefPrices(rawText: String, replaceAll: Boolean = true): String? {
        if (replaceAll && rawText.isBlank()) {
            resetRefPrices()
            return null
        }
        val parsed = linkedMapOf<String, Double>()
        rawText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val sep = line.lastIndexOf('@')
            if (sep <= 0) return line
            val name = line.substring(0, sep).trim()
            val priceStr = line.substring(sep + 1).trim().replace(",", "")
            val price = priceStr.toDoubleOrNull()
            if (name.isEmpty() || price == null || price < 0.0 || price.isNaN() || price.isInfinite()) {
                return line
            }
            parsed[name] = price
        }
        viewModelScope.launch {
            itemPriceRepository.setPrices(parsed, replace = replaceAll)
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_editor_saved))
            }
        }
        return null
    }

    fun resetRefPrices() {
        viewModelScope.launch {
            itemPriceRepository.resetPrices()
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_editor_reset_done))
            }
        }
    }

    // ─── Item Order Book & Trading ───────────────────────────────────────────────

    fun openItemDetail(filterCode: String, itemId: String) {
        viewModelScope.launch {
            internalState.update {
                it.copy(isDetailOpen = true, isDetailLoading = true)
            }
            val url = buildItemDetailUrl(filterCode, itemId)
            val result = httpClient.get(url)
            if (!result.isSuccess) {
                setHttpError(result.statusCode, result.errorMessage)
                internalState.update { it.copy(isDetailLoading = false) }
                return@launch
            }
            val detail = parser.parseItemDetailPage(
                html = result.body,
                fallbackItemId = itemId,
                fallbackFilterCode = filterCode,
            )
            if (!detail.isLoggedIn) {
                internalState.update {
                    it.copy(
                        isDetailLoading = false,
                        statusMessage = MarketStatusMessage.Resource(R.string.mk_login_expired),
                    )
                }
                return@launch
            }
            internalState.update {
                it.copy(
                    balances = detail.balances,
                    selectedItemDetail = detail,
                    detailRevision = it.detailRevision + 1L,
                    isDetailLoading = false,
                )
            }
        }
    }

    fun closeItemDetail() {
        internalState.update { it.copy(isDetailOpen = false, selectedItemDetail = null) }
    }

    fun submitOrder(isBuy: Boolean, batchCount: Long, batchPrice: Long) {
        val detail = internalState.value.selectedItemDetail ?: return
        val form = (if (isBuy) detail.buyForm else detail.sellForm) ?: return
        if (batchCount <= 0L || batchPrice <= 0L) {
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_orderbook_invalid))
            }
            return
        }

        viewModelScope.launch {
            internalState.update { it.copy(isSubmittingAction = true) }
            val currentUrl = buildItemDetailUrl(detail.filterCode, detail.itemId)
            val postUrl = resolveActionUrl(form.actionUrl, currentUrl)
            val params = linkedMapOf<String, String>()
            params.putAll(form.hiddenInputs)
            params[form.countFieldName] = batchCount.toString()
            params[form.priceFieldName] = batchPrice.toString()
            form.primarySubmitButton?.let { btn ->
                if (btn.name.isNotBlank()) params[btn.name] = btn.value
            }

            val result = httpClient.postForm(postUrl, params)
            if (!result.isSuccess) {
                setHttpError(result.statusCode, result.errorMessage)
                internalState.update { it.copy(isSubmittingAction = false) }
                return@launch
            }
            val updated = parser.parseItemDetailPage(
                html = result.body,
                fallbackItemId = detail.itemId,
                fallbackFilterCode = detail.filterCode,
            )
            internalState.update { cur ->
                cur.copy(
                    isSubmittingAction = false,
                    balances = updated.balances,
                    selectedItemDetail = updated,
                    detailRevision = cur.detailRevision + 1L,
                    buyOrdersCache = if (isBuy) cur.buyOrdersCache - detail.filterCode else cur.buyOrdersCache,
                    sellOrdersCache = if (!isBuy) cur.sellOrdersCache - detail.filterCode else cur.sellOrdersCache,
                    statusMessage = updated.statusMessage?.let { MarketStatusMessage.Plain(it) }
                        ?: MarketStatusMessage.Resource(R.string.mk_orderbook_submitted),
                )
            }
            // 保留旧列表避免清空闪烁，同时在后台静默刷新当前分类与对应挂单页
            launch {
                fetchBrowseCategory(detail.filterCode)
                if (internalState.value.selectedTab == MarketScreenTab.MY_BUY_ORDERS) {
                    fetchOrdersPage(isBuyOrders = true, filterCode = detail.filterCode)
                } else if (internalState.value.selectedTab == MarketScreenTab.MY_SELL_ORDERS) {
                    fetchOrdersPage(isBuyOrders = false, filterCode = detail.filterCode)
                }
            }
        }
    }

    fun cancelItemOrder(isBuy: Boolean) {
        val detail = internalState.value.selectedItemDetail ?: return
        val form = (if (isBuy) detail.buyForm else detail.sellForm) ?: return

        viewModelScope.launch {
            internalState.update { it.copy(isSubmittingAction = true) }
            val currentUrl = buildItemDetailUrl(detail.filterCode, detail.itemId)
            val postUrl = resolveActionUrl(form.actionUrl, currentUrl)
            val params = linkedMapOf<String, String>()
            params.putAll(form.hiddenInputs)
            params[form.countFieldName] = "0"
            params[form.priceFieldName] = "0"
            val btn = form.cancelButton ?: form.primarySubmitButton
            if (btn != null && btn.name.isNotBlank()) {
                params[btn.name] = btn.value
            }

            val result = httpClient.postForm(postUrl, params)
            if (!result.isSuccess) {
                setHttpError(result.statusCode, result.errorMessage)
                internalState.update { it.copy(isSubmittingAction = false) }
                return@launch
            }
            val updated = parser.parseItemDetailPage(
                html = result.body,
                fallbackItemId = detail.itemId,
                fallbackFilterCode = detail.filterCode,
            )
            internalState.update { cur ->
                cur.copy(
                    isSubmittingAction = false,
                    balances = updated.balances,
                    selectedItemDetail = updated,
                    detailRevision = cur.detailRevision + 1L,
                    buyOrdersCache = if (isBuy) cur.buyOrdersCache - detail.filterCode else cur.buyOrdersCache,
                    sellOrdersCache = if (!isBuy) cur.sellOrdersCache - detail.filterCode else cur.sellOrdersCache,
                    statusMessage = updated.statusMessage?.let { MarketStatusMessage.Plain(it) }
                        ?: MarketStatusMessage.Resource(R.string.mk_orderbook_cancelled),
                )
            }
            // 保留旧列表避免清空闪烁，同时在后台静默刷新当前分类与对应挂单页
            launch {
                fetchBrowseCategory(detail.filterCode)
                if (internalState.value.selectedTab == MarketScreenTab.MY_BUY_ORDERS) {
                    fetchOrdersPage(isBuyOrders = true, filterCode = detail.filterCode)
                } else if (internalState.value.selectedTab == MarketScreenTab.MY_SELL_ORDERS) {
                    fetchOrdersPage(isBuyOrders = false, filterCode = detail.filterCode)
                }
            }
        }
    }

    fun cancelOrderFromList(order: MarketUserOrder) {
        val cancelForm = order.cancelForm
        if (cancelForm == null) {
            val itemId = order.itemId
            if (!itemId.isNullOrBlank()) {
                openItemDetail(order.filterCode, itemId)
            }
            return
        }
        viewModelScope.launch {
            internalState.update { it.copy(isSubmittingAction = true) }
            val tab = if (order.isBuyOrder) MarketScreenTab.MY_BUY_ORDERS else MarketScreenTab.MY_SELL_ORDERS
            val currentUrl = buildMarketUrl(tab, order.filterCode)
            val postUrl = resolveActionUrl(cancelForm.actionUrl, currentUrl)
            val result = httpClient.postForm(postUrl, cancelForm.params)
            if (!result.isSuccess) {
                setHttpError(result.statusCode, result.errorMessage)
                internalState.update { it.copy(isSubmittingAction = false) }
                return@launch
            }
            val parsed = parser.parseOrdersPage(result.body, isBuyOrders = order.isBuyOrder, filterCode = order.filterCode)
            internalState.update { cur ->
                cur.copy(
                    isSubmittingAction = false,
                    balances = parsed.balances,
                    browseCache = cur.browseCache - order.filterCode,
                    buyOrdersCache = if (order.isBuyOrder) cur.buyOrdersCache + (order.filterCode to parsed) else cur.buyOrdersCache,
                    sellOrdersCache = if (!order.isBuyOrder) cur.sellOrdersCache + (order.filterCode to parsed) else cur.sellOrdersCache,
                    statusMessage = parsed.statusMessage?.let { MarketStatusMessage.Plain(it) }
                        ?: MarketStatusMessage.Resource(R.string.mk_orderbook_cancelled),
                )
            }
        }
    }

    // ─── Deposit / Withdraw Credits ──────────────────────────────────────────────

    fun transferCredits(isDeposit: Boolean, amount: Long) {
        val form = internalState.value.balances.transferForm ?: return
        if (amount <= 0L) {
            internalState.update {
                it.copy(statusMessage = MarketStatusMessage.Resource(R.string.mk_transfer_invalid))
            }
            return
        }
        viewModelScope.launch {
            internalState.update { it.copy(isSubmittingAction = true) }
            val state = internalState.value
            val currentUrl = buildMarketUrl(
                state.selectedTab,
                if (state.selectedTab.supportsCategoryFilter) state.selectedCategory.filterCode else null,
            )
            val postUrl = resolveActionUrl(form.actionUrl, currentUrl)
            val params = linkedMapOf<String, String>()
            params.putAll(form.hiddenInputs)
            params["account_amount"] = amount.toString()
            val btn = if (isDeposit) form.depositButton else form.withdrawButton
            if (btn.name.isNotBlank()) {
                params[btn.name] = btn.value
            }

            val result = httpClient.postForm(postUrl, params)
            if (!result.isSuccess) {
                setHttpError(result.statusCode, result.errorMessage)
                internalState.update { it.copy(isSubmittingAction = false) }
                return@launch
            }
            val parsed = parser.parseBrowsePage(result.body, state.selectedCategory.filterCode)
            internalState.update { cur ->
                cur.copy(
                    isSubmittingAction = false,
                    balances = parsed.balances,
                    accountLog = null, // invalidate account log so new transfer shows on next view
                    statusMessage = parsed.statusMessage?.let { MarketStatusMessage.Plain(it) }
                        ?: MarketStatusMessage.Resource(R.string.mk_transfer_done),
                )
            }
        }
    }

    private fun setHttpError(statusCode: Int, errorMessage: String?) {
        val msg = if (statusCode > 0) {
            MarketStatusMessage.Resource(R.string.mk_http_error, listOf(statusCode))
        } else {
            MarketStatusMessage.Resource(R.string.mk_network_error, listOf(errorMessage ?: "Unknown"))
        }
        internalState.update { it.copy(statusMessage = msg) }
    }

    private fun buildMarketUrl(tab: MarketScreenTab, filterCode: String?): String = buildString {
        append(BASE_URL)
        append("&screen=").append(tab.screenParam)
        if (tab.supportsCategoryFilter && !filterCode.isNullOrBlank()) {
            append("&filter=").append(filterCode)
        }
    }

    private fun buildItemDetailUrl(filterCode: String, itemId: String): String =
        "$BASE_URL&screen=browseitems&filter=$filterCode&itemid=$itemId"

    private fun resolveActionUrl(actionUrl: String, fallbackUrl: String): String {
        val trimmed = actionUrl.trim()
        return when {
            trimmed.isEmpty() -> fallbackUrl
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("?") -> "https://hentaiverse.org/$trimmed"
            trimmed.startsWith("/") -> "https://hentaiverse.org$trimmed"
            else -> "https://hentaiverse.org/$trimmed"
        }
    }

    companion object {
        const val BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=mk"
        const val RATE_LIMIT_DELAY_MS = 1_200L
    }
}

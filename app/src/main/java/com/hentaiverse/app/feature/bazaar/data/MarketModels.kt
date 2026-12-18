package com.hentaiverse.app.feature.bazaar.data

enum class MarketScreenTab(
    val screenParam: String,
    val supportsCategoryFilter: Boolean,
) {
    BROWSE("browseitems", true),
    MY_BUY_ORDERS("buyorders", true),
    MY_SELL_ORDERS("sellorders", true),
    ACCOUNT_LOG("marketlog", false),
    TRADE_LOG("tradelog", false),
}

enum class MarketCategory(val filterCode: String) {
    CONSUMABLES("co"),
    MATERIALS("ma"),
    TROPHIES("tr"),
    ARTIFACTS("ar"),
    FIGURES("fi"),
    MONSTER("mo"),
    ;

    companion object {
        fun fromFilterCode(code: String): MarketCategory? =
            entries.firstOrNull { it.filterCode.equals(code, ignoreCase = true) }
    }
}

data class MarketFormButton(
    val name: String,
    val value: String,
)

data class MarketTransferForm(
    val actionUrl: String = "",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val withdrawButton: MarketFormButton = MarketFormButton("account_withdraw", "Withdraw"),
    val depositButton: MarketFormButton = MarketFormButton("account_deposit", "Deposit"),
) {
    val marketToken: String? get() = hiddenInputs["marketoken"]
}

data class MarketBalances(
    val accountBalance: Long = 0L,
    val marketBalance: Long = 0L,
    val transferForm: MarketTransferForm? = null,
)

data class MarketBrowseItem(
    val itemId: String,
    /** Original English item name (always used as key for prices/orders). */
    val name: String,
    val filterCode: String,
    val yourStock: Long,
    val marketBid: Double,
    val marketAsk: Double,
    val marketStock: Long,
)

data class MarketBrowsePage(
    val isLoggedIn: Boolean,
    val balances: MarketBalances,
    val filterCode: String,
    val items: List<MarketBrowseItem>,
    val availableCategories: List<MarketCategory> = emptyList(),
    val statusMessage: String? = null,
)

data class MarketOrderBookRow(
    val quantityText: String,
    val quantity: Long,
    val pricePerBatch: Double,
    val priceText: String,
    val totalCredits: Long,
    val totalText: String,
    val autofillPrice: Long? = null,
    val autofillBatches: Long? = null,
)

data class MarketOrderForm(
    val actionUrl: String = "",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val countFieldName: String,
    val priceFieldName: String,
    val currentBatchCount: Long = 0L,
    val maxBatchCount: Long? = null,
    val currentBatchPrice: Long = 0L,
    val submitButtons: List<MarketFormButton> = emptyList(),
) {
    val marketToken: String? get() = hiddenInputs["marketoken"]

    val primarySubmitButton: MarketFormButton?
        get() = submitButtons.firstOrNull { btn ->
            !btn.name.contains("cancel", ignoreCase = true) &&
                !btn.value.contains("cancel", ignoreCase = true)
        } ?: submitButtons.firstOrNull()

    val cancelButton: MarketFormButton?
        get() = submitButtons.firstOrNull { btn ->
            btn.name.contains("cancel", ignoreCase = true) ||
                btn.value.contains("cancel", ignoreCase = true)
        }
}

data class MarketItemDetailPage(
    val isLoggedIn: Boolean,
    val balances: MarketBalances,
    val itemId: String,
    val filterCode: String,
    /** Original English item name. */
    val itemName: String,
    val yourStock: Long,
    val batchSize: Int,
    val infoText: String,
    val prevItemId: String? = null,
    val nextItemId: String? = null,
    val sellOrders: List<MarketOrderBookRow>,
    val buyOrders: List<MarketOrderBookRow>,
    val sellForm: MarketOrderForm?,
    val buyForm: MarketOrderForm?,
    val statusMessage: String? = null,
)

data class MarketCancelForm(
    val actionUrl: String = "",
    val params: Map<String, String> = emptyMap(),
)

data class MarketUserOrder(
    val itemId: String?,
    val filterCode: String,
    /** Original English item name. */
    val itemName: String,
    val isBuyOrder: Boolean,
    val labeledCells: List<Pair<String, String>>,
    val orderCount: String,
    val myPrice: String,
    val marketBid: String,
    val marketAsk: String,
    val isOutbid: Boolean,
    val cancelForm: MarketCancelForm? = null,
)

data class MarketOrdersPage(
    val isLoggedIn: Boolean,
    val balances: MarketBalances,
    val isBuyOrders: Boolean,
    val filterCode: String,
    val headers: List<String>,
    val orders: List<MarketUserOrder>,
    val availableCategories: List<MarketCategory> = emptyList(),
    val emptyMessage: String? = null,
    val statusMessage: String? = null,
)

data class MarketLogEntry(
    val columns: List<String>,
    val labeledColumns: List<Pair<String, String>>,
)

data class MarketLogPage(
    val isLoggedIn: Boolean,
    val balances: MarketBalances,
    val isTradeLog: Boolean,
    val headers: List<String>,
    val entries: List<MarketLogEntry>,
    val emptyMessage: String? = null,
    val statusMessage: String? = null,
)

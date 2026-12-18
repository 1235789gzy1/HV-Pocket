package com.hentaiverse.app.feature.bazaar.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses live HentaiVerse Market HTML (`?s=Bazaar&ss=mk&...`).
 *
 * Verified against live captures:
 * - `#market_xfer`: Account Balance, Market Balance, Deposit/Withdraw POST form (`marketoken`, `account_amount`)
 * - `#market_itemlist table`: Browse Items, My Buy Orders, My Sell Orders
 * - `#market_itempage`: Item Order Book (`#market_itemsell`, `#market_itembuy`, forms & order tables)
 * - `#market_right` tables: Account Log (`screen=marketlog`) & Trade Log (`screen=tradelog`)
 */
@Singleton
class MarketParser @Inject constructor() {

    private val itemIdRegex = Regex("""itemid=(\d+)""", RegexOption.IGNORE_CASE)
    private val filterRegex = Regex("""filter=([a-z]+)""", RegexOption.IGNORE_CASE)
    private val onclickAmountRegex = Regex("""value\s*=\s*(\d+)""")
    private val batchSizeRegex = Regex("""batches\s+of\s+(\d+)""", RegexOption.IGNORE_CASE)
    private val availableStockRegex = Regex("""You\s+have\s+([\d,]+)\s+available""", RegexOption.IGNORE_CASE)
    private val batchUnitRegex = Regex("""^x(\d+)$""", RegexOption.IGNORE_CASE)
    private val autofillRegex = Regex("""autofill_from_(?:sell|buy)_order\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""")

    fun parseBrowsePage(html: String, filterCode: String = "co"): MarketBrowsePage {
        val doc = Jsoup.parse(html, BASE_URL)
        val isLoggedIn = isLoggedIn(doc)
        val balances = parseBalances(doc)
        val statusMessage = parseStatusMessage(doc)
        val items = mutableListOf<MarketBrowseItem>()

        val table = doc.selectFirst("#market_itemlist table")
        if (table != null) {
            val rows = table.select("tr")
            if (rows.size >= 2) {
                val headers = rows.first()!!.select("th, td").map { it.text().trim() }
                val stockIdx = headerIndex(headers, "Your Stock", defaultIdx = 1)
                val bidIdx = headerIndex(headers, "Market Bid", defaultIdx = 2)
                val askIdx = headerIndex(headers, "Market Ask", defaultIdx = 3)
                val mktStockIdx = headerIndex(headers, "Market Stock", defaultIdx = 4)

                for (i in 1 until rows.size) {
                    val tr = rows[i]
                    val cells = tr.select("td")
                    if (cells.size < 5) continue

                    val name = cells[0].text().trim()
                    if (name.isBlank()) continue

                    val onclick = tr.attr("onclick")
                    val href = tr.selectFirst("a[href]")?.attr("href").orEmpty()
                    val itemId = extractItemId(onclick) ?: extractItemId(href) ?: continue
                    val rowFilter = extractFilter(onclick) ?: extractFilter(href) ?: filterCode

                    val yourStock = parseLong(cells.getOrNull(stockIdx)?.text())
                    val marketBid = parseCreditsDouble(cells.getOrNull(bidIdx)?.text())
                    val marketAsk = parseCreditsDouble(cells.getOrNull(askIdx)?.text())
                    val marketStock = parseLong(cells.getOrNull(mktStockIdx)?.text())

                    items.add(
                        MarketBrowseItem(
                            itemId = itemId,
                            name = name,
                            filterCode = rowFilter,
                            yourStock = yourStock,
                            marketBid = marketBid,
                            marketAsk = marketAsk,
                            marketStock = marketStock,
                        ),
                    )
                }
            }
        }

        return MarketBrowsePage(
            isLoggedIn = isLoggedIn,
            balances = balances,
            filterCode = filterCode,
            items = items,
            availableCategories = parseAvailableCategories(doc),
            statusMessage = statusMessage,
        )
    }

    fun parseItemDetailPage(
        html: String,
        fallbackItemId: String = "",
        fallbackFilterCode: String = "co",
    ): MarketItemDetailPage {
        val doc = Jsoup.parse(html, BASE_URL)
        val isLoggedIn = isLoggedIn(doc)
        val balances = parseBalances(doc)
        val statusMessage = parseStatusMessage(doc)

        val headerLinks = doc.select("#market_itemheader a[href]")
        var prevItemId: String? = null
        var nextItemId: String? = null
        var itemName = ""
        var resolvedItemId = fallbackItemId
        var resolvedFilter = fallbackFilterCode

        headerLinks.forEach { link ->
            val text = link.text().trim()
            val href = link.attr("href")
            val id = extractItemId(href)
            val filter = extractFilter(href)
            when (text) {
                "◀", "<", "<<" -> prevItemId = id
                "▶", ">", ">>" -> nextItemId = id
                else -> if (text.isNotBlank()) {
                    itemName = text
                    if (id != null) resolvedItemId = id
                    if (filter != null) resolvedFilter = filter
                }
            }
        }
        if (itemName.isBlank()) {
            itemName = doc.select("#market_itemheader div")
                .map { it.text().trim() }
                .firstOrNull { it.isNotBlank() && it != "◀" && it != "▶" }
                .orEmpty()
        }

        val infoText = doc.selectFirst("#market_iteminfo")?.text()?.trim().orEmpty()
        val batchSizeFromInfo = batchSizeRegex.find(infoText)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val batchSizeFromTable = doc.select("#market_itembody table.market_placeorder td")
            .firstNotNullOfOrNull { td -> batchUnitRegex.find(td.text().trim())?.groupValues?.getOrNull(1)?.toIntOrNull() }
        val batchSize = (batchSizeFromInfo ?: batchSizeFromTable ?: 1).coerceAtLeast(1)

        val stockFromField = doc.selectFirst("#sell_order_stock_field span")?.text()?.let { parseLong(it) }
        val stockFromInfo = availableStockRegex.find(infoText)?.groupValues?.getOrNull(1)?.let { parseLong(it) }
        val yourStock = stockFromField ?: stockFromInfo ?: 0L

        val sellSection = doc.selectFirst("#market_itemsell")
        val buySection = doc.selectFirst("#market_itembuy")

        val sellForm = sellSection?.selectFirst("form")?.let {
            parseOrderForm(it, defaultCountName = "sellorder_batchcount", defaultPriceName = "sellorder_batchprice")
        }
        val buyForm = buySection?.selectFirst("form")?.let {
            parseOrderForm(it, defaultCountName = "buyorder_batchcount", defaultPriceName = "buyorder_batchprice")
        }

        val sellOrders = sellSection?.selectFirst(".market_itemorders table")?.let { parseOrderBookTable(it) }.orEmpty()
        val buyOrders = buySection?.selectFirst(".market_itemorders table")?.let { parseOrderBookTable(it) }.orEmpty()

        return MarketItemDetailPage(
            isLoggedIn = isLoggedIn,
            balances = balances,
            itemId = resolvedItemId,
            filterCode = resolvedFilter,
            itemName = itemName,
            yourStock = yourStock,
            batchSize = batchSize,
            infoText = infoText,
            prevItemId = prevItemId,
            nextItemId = nextItemId,
            sellOrders = sellOrders,
            buyOrders = buyOrders,
            sellForm = sellForm,
            buyForm = buyForm,
            statusMessage = statusMessage,
        )
    }

    fun parseOrdersPage(
        html: String,
        isBuyOrders: Boolean,
        filterCode: String = "co",
    ): MarketOrdersPage {
        val doc = Jsoup.parse(html, BASE_URL)
        val isLoggedIn = isLoggedIn(doc)
        val balances = parseBalances(doc)
        val statusMessage = parseStatusMessage(doc)
        val listContainer = doc.selectFirst("#market_itemlist")
        val emptyMessage = listContainer?.selectFirst("p")?.text()?.trim()?.takeIf { it.isNotBlank() }

        val table = listContainer?.selectFirst("table")
        val headers = mutableListOf<String>()
        val orders = mutableListOf<MarketUserOrder>()

        if (table != null) {
            val rows = table.select("tr")
            if (rows.isNotEmpty()) {
                headers.addAll(rows.first()!!.select("th, td").map { it.text().trim() })
                val myPriceIdx = headers.indexOfFirst {
                    it.contains("Your", ignoreCase = true) &&
                        (it.contains("Bid", ignoreCase = true) || it.contains("Ask", ignoreCase = true) || it.contains("Price", ignoreCase = true))
                }.takeIf { it >= 0 } ?: 3
                val mktBidIdx = headerIndex(headers, "Market Bid", defaultIdx = 4)
                val mktAskIdx = headerIndex(headers, "Market Ask", defaultIdx = 5)
                val orderCountIdx = headers.indexOfFirst {
                    it.contains("Order", ignoreCase = true) || it.contains("Count", ignoreCase = true) || it.contains("Qty", ignoreCase = true)
                }.takeIf { it >= 0 } ?: 2

                for (i in 1 until rows.size) {
                    val tr = rows[i]
                    val cells = tr.select("td")
                    if (cells.isEmpty()) continue
                    val itemName = cells[0].text().trim()
                    if (itemName.isBlank()) continue

                    val onclick = tr.attr("onclick")
                    val href = tr.selectFirst("a[href]")?.attr("href").orEmpty()
                    val itemId = extractItemId(onclick) ?: extractItemId(href)
                    val rowFilter = extractFilter(onclick) ?: extractFilter(href) ?: filterCode

                    val labeled = cells.mapIndexedNotNull { idx, td ->
                        val text = td.text().trim()
                        val label = headers.getOrNull(idx).orEmpty()
                        if (idx == 0 || text.isBlank()) null else (label to text)
                    }

                    val myPriceText = cells.getOrNull(myPriceIdx)?.text()?.trim().orEmpty()
                    val mktBidText = cells.getOrNull(mktBidIdx)?.text()?.trim().orEmpty()
                    val mktAskText = cells.getOrNull(mktAskIdx)?.text()?.trim().orEmpty()
                    val orderCountText = cells.getOrNull(orderCountIdx)?.text()?.trim().orEmpty()

                    val compareText = if (isBuyOrders) mktBidText else mktAskText
                    val isOutbid = myPriceText.isNotBlank() && compareText.isNotBlank() && myPriceText != compareText

                    val cancelForm = tr.selectFirst("form")?.let { form ->
                        val params = linkedMapOf<String, String>()
                        form.select("input[name]").forEach { input ->
                            val type = input.attr("type").lowercase()
                            val name = input.attr("name")
                            if (name.isNotBlank() && (type == "hidden" || type == "submit")) {
                                params[name] = input.attr("value")
                            }
                        }
                        if (params.isNotEmpty()) {
                            MarketCancelForm(actionUrl = form.attr("action").trim(), params = params)
                        } else null
                    }

                    orders.add(
                        MarketUserOrder(
                            itemId = itemId,
                            filterCode = rowFilter,
                            itemName = itemName,
                            isBuyOrder = isBuyOrders,
                            labeledCells = labeled,
                            orderCount = orderCountText,
                            myPrice = myPriceText,
                            marketBid = mktBidText,
                            marketAsk = mktAskText,
                            isOutbid = isOutbid,
                            cancelForm = cancelForm,
                        ),
                    )
                }
            }
        }

        return MarketOrdersPage(
            isLoggedIn = isLoggedIn,
            balances = balances,
            isBuyOrders = isBuyOrders,
            filterCode = filterCode,
            headers = headers,
            orders = orders,
            availableCategories = parseAvailableCategories(doc),
            emptyMessage = emptyMessage,
            statusMessage = statusMessage,
        )
    }

    /** 从 `#filterbar` 实时解析当前世界（主世界 / 异世界）实际提供的市场分类，避免异世界展示不存在的分类。 */
    private fun parseAvailableCategories(doc: Document): List<MarketCategory> {
        val seen = LinkedHashSet<MarketCategory>()
        doc.select("#filterbar a[href]").forEach { a ->
            val code = extractFilter(a.attr("href")) ?: return@forEach
            MarketCategory.fromFilterCode(code)?.let { seen += it }
        }
        return seen.toList()
    }

    fun parseLogPage(html: String, isTradeLog: Boolean): MarketLogPage {
        val doc = Jsoup.parse(html, BASE_URL)
        val isLoggedIn = isLoggedIn(doc)
        val balances = parseBalances(doc)
        val statusMessage = parseStatusMessage(doc)

        val rightPane = doc.selectFirst("#market_right") ?: doc.body()
        val table = rightPane.selectFirst("#market_itemlist table")
            ?: rightPane.selectFirst("#market_log table")
            ?: rightPane.selectFirst("table")

        val emptyMessage = rightPane.selectFirst("#market_itemlist p, #market_log p, p")
            ?.text()?.trim()?.takeIf { it.isNotBlank() && table == null }

        val headers = mutableListOf<String>()
        val entries = mutableListOf<MarketLogEntry>()

        if (table != null) {
            val rows = table.select("tr")
            if (rows.isNotEmpty()) {
                val firstRow = rows.first()!!
                val hasTh = firstRow.select("th").isNotEmpty()
                val startIdx = if (hasTh) {
                    headers.addAll(firstRow.select("th, td").map { it.text().trim() })
                    1
                } else {
                    0
                }
                for (i in startIdx until rows.size) {
                    val cols = rows[i].select("td").map { it.text().trim() }
                    if (cols.isEmpty() || cols.all { it.isBlank() }) continue
                    val labeled = cols.mapIndexed { idx, value ->
                        val header = headers.getOrNull(idx).orEmpty()
                        header to value
                    }
                    entries.add(MarketLogEntry(columns = cols, labeledColumns = labeled))
                }
            }
        }

        return MarketLogPage(
            isLoggedIn = isLoggedIn,
            balances = balances,
            isTradeLog = isTradeLog,
            headers = headers,
            entries = entries,
            emptyMessage = emptyMessage,
            statusMessage = statusMessage,
        )
    }

    fun parseBalances(doc: Document): MarketBalances {
        val xfer = doc.selectFirst("#market_xfer") ?: return MarketBalances()
        val balanceDivs = xfer.select(".credit_balance")

        var accountBalance = 0L
        var marketBalance = 0L

        balanceDivs.forEachIndexed { idx, div ->
            val fullText = div.text()
            val onclickVal = onclickAmountRegex.find(div.attr("onclick"))?.groupValues?.getOrNull(1)?.toLongOrNull()
            val childAmount = div.children().lastOrNull()?.text()?.let { parseLong(it) }
            val value = onclickVal ?: childAmount ?: 0L

            when {
                fullText.contains("Account Balance", ignoreCase = true) -> accountBalance = value
                fullText.contains("Market Balance", ignoreCase = true) -> marketBalance = value
                idx == 0 -> accountBalance = value
                idx == 1 -> marketBalance = value
            }
        }

        val form = xfer.selectFirst("form")
        val transferForm = form?.let { f ->
            val hidden = linkedMapOf<String, String>()
            f.select("input[type=hidden][name]").forEach { input ->
                hidden[input.attr("name")] = input.attr("value")
            }
            val withdrawInput = f.selectFirst("input[name=account_withdraw]")
            val depositInput = f.selectFirst("input[name=account_deposit]")
            MarketTransferForm(
                actionUrl = f.attr("action").trim(),
                hiddenInputs = hidden,
                withdrawButton = MarketFormButton(
                    name = withdrawInput?.attr("name")?.takeIf { it.isNotBlank() } ?: "account_withdraw",
                    value = withdrawInput?.attr("value")?.takeIf { it.isNotBlank() } ?: "▲ Withdraw ▲",
                ),
                depositButton = MarketFormButton(
                    name = depositInput?.attr("name")?.takeIf { it.isNotBlank() } ?: "account_deposit",
                    value = depositInput?.attr("value")?.takeIf { it.isNotBlank() } ?: "▼   Deposit   ▼",
                ),
            )
        }

        return MarketBalances(
            accountBalance = accountBalance,
            marketBalance = marketBalance,
            transferForm = transferForm,
        )
    }

    private fun parseOrderForm(
        form: Element,
        defaultCountName: String,
        defaultPriceName: String,
    ): MarketOrderForm {
        val hidden = linkedMapOf<String, String>()
        form.select("input[type=hidden][name]").forEach { input ->
            hidden[input.attr("name")] = input.attr("value")
        }

        val countInput = form.selectFirst("input[name=$defaultCountName]")
            ?: form.selectFirst("input[name*=batchcount]")
        val priceInput = form.selectFirst("input[name=$defaultPriceName]")
            ?: form.selectFirst("input[name*=batchprice]")

        val submitButtons = form.select("input[type=submit]").mapNotNull { input ->
            val name = input.attr("name").trim()
            val value = input.attr("value").trim()
            if (name.isBlank() && value.isBlank()) null
            else MarketFormButton(name = name, value = value)
        }

        return MarketOrderForm(
            actionUrl = form.attr("action").trim(),
            hiddenInputs = hidden,
            countFieldName = countInput?.attr("name")?.takeIf { it.isNotBlank() } ?: defaultCountName,
            priceFieldName = priceInput?.attr("name")?.takeIf { it.isNotBlank() } ?: defaultPriceName,
            currentBatchCount = parseLong(countInput?.attr("value")),
            maxBatchCount = countInput?.attr("max")?.takeIf { it.isNotBlank() }?.let { parseLong(it) },
            currentBatchPrice = parseLong(priceInput?.attr("value")),
            submitButtons = submitButtons,
        )
    }

    private fun parseOrderBookTable(table: Element): List<MarketOrderBookRow> {
        val rows = table.select("tr")
        if (rows.size <= 1) return emptyList()
        val result = mutableListOf<MarketOrderBookRow>()
        for (i in 1 until rows.size) {
            val tr = rows[i]
            val cells = tr.select("td")
            if (cells.size < 3) continue

            val qtyText = cells[0].text().trim()
            val priceText = cells[1].text().trim()
            val totalText = cells[2].text().trim()

            val qty = parseLong(qtyText)
            val price = parseCreditsDouble(priceText)
            val total = parseLong(totalText)

            val autofillMatch = autofillRegex.find(tr.attr("onclick"))
            val autofillPrice = autofillMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
            val autofillBatches = autofillMatch?.groupValues?.getOrNull(3)?.toLongOrNull()

            result.add(
                MarketOrderBookRow(
                    quantityText = qtyText,
                    quantity = qty,
                    pricePerBatch = price,
                    priceText = priceText,
                    totalCredits = total,
                    totalText = totalText,
                    autofillPrice = autofillPrice,
                    autofillBatches = autofillBatches,
                ),
            )
        }
        return result
    }

    private fun parseStatusMessage(doc: Document): String? {
        val candidates = listOf(
            doc.selectFirst("#messagebox_inner"),
            doc.selectFirst("#market_message"),
            doc.selectFirst(".market_error"),
        )
        return candidates.firstNotNullOfOrNull { el ->
            el?.text()?.trim()?.takeIf { it.isNotBlank() }
        }
    }

    private fun isLoggedIn(doc: Document): Boolean =
        doc.getElementById("market_outer") != null || doc.getElementById("navbar") != null

    private fun headerIndex(headers: List<String>, target: String, defaultIdx: Int): Int =
        headers.indexOfFirst { it.equals(target, ignoreCase = true) }.takeIf { it >= 0 } ?: defaultIdx

    private fun extractItemId(raw: String): String? =
        itemIdRegex.find(raw)?.groupValues?.getOrNull(1)

    private fun extractFilter(raw: String): String? =
        filterRegex.find(raw)?.groupValues?.getOrNull(1)

    private fun parseLong(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.replace(",", "")
            .replace("C", "", ignoreCase = true)
            .trim()
        return cleaned.toLongOrNull() ?: cleaned.toDoubleOrNull()?.toLong() ?: 0L
    }

    private fun parseCreditsDouble(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        val cleaned = raw.replace(",", "")
            .replace("C", "", ignoreCase = true)
            .trim()
        if (cleaned == "-" || cleaned.equals("N/A", ignoreCase = true)) return 0.0
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    companion object {
        const val BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=mk"
    }
}

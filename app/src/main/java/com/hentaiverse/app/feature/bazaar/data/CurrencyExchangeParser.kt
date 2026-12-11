package com.hentaiverse.app.feature.bazaar.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

enum class ExchangeMarketType(
    val queryParam: String,
    val url: String,
    val assetUnit: String,
    val titleZh: String,
    val titleEn: String,
) {
    HATH(
        queryParam = "hath",
        url = "https://e-hentai.org/exchange.php?t=hath",
        assetUnit = "Hath",
        titleZh = "Hath ↔ Credits",
        titleEn = "Hath ↔ Credits",
    ),
    GP(
        queryParam = "gp",
        url = "https://e-hentai.org/exchange.php?t=gp",
        assetUnit = "kGP",
        titleZh = "GP (kGP) ↔ Credits",
        titleEn = "GP (kGP) ↔ Credits",
    ),
}

data class ExchangeOrderForm(
    val actionUrl: String,
    val hiddenInputs: Map<String, String>,
    val countFieldName: String,
    val priceFieldName: String,
    val submitName: String? = null,
    val submitValue: String? = null,
    val initialCount: String = "",
    val initialPrice: String = "",
)

data class ExchangeOrderBookRow(
    val price: String,
    val count: String,
    val total: String = "",
    val numericPrice: Long? = null,
    val numericCount: Long? = null,
)

data class MyExchangeOrder(
    val id: String,
    val isBuy: Boolean,
    val count: String,
    val price: String,
    val total: String,
    val cancelFormAction: String? = null,
    val cancelParams: Map<String, String> = emptyMap(),
    val cancelHref: String? = null,
)

data class ExchangeTradeRow(
    val time: String,
    val count: String,
    val price: String,
    val total: String = "",
    val counterparty: String = "",
)

data class CurrencyExchangePage(
    val isLoggedIn: Boolean = true,
    val marketType: ExchangeMarketType = ExchangeMarketType.HATH,
    val availableCredits: String = "-",
    val availableAsset: String = "-",
    val availableCreditsNumeric: Long? = null,
    val availableAssetNumeric: Long? = null,
    val stats: List<Pair<String, String>> = emptyList(),
    val buyForm: ExchangeOrderForm? = null,
    val sellForm: ExchangeOrderForm? = null,
    val myOrders: List<MyExchangeOrder> = emptyList(),
    val sellOrderBook: List<ExchangeOrderBookRow> = emptyList(),
    val buyOrderBook: List<ExchangeOrderBookRow> = emptyList(),
    val recentTrades: List<ExchangeTradeRow> = emptyList(),
    val serverMessage: String? = null,
)

/**
 * 解析 E-Hentai 货币交易所页面（`https://e-hentai.org/exchange.php?t=hath` 与 `?t=gp`）。
 *
 * 采用自适应表单与表格提取：直接保留服务端 `<form>` 的 action、全部 hidden inputs 与真实字段名
 * （`bid_count`/`bid_price`、`ask_count`/`ask_price` 以及撤单表单/链接），兼容 E-Hentai 实时 DOM。
 */
@Singleton
class CurrencyExchangeParser @Inject constructor() {

    fun parse(html: String, marketType: ExchangeMarketType): CurrencyExchangePage {
        if (html.isBlank()) return CurrencyExchangePage(isLoggedIn = false, marketType = marketType)
        val doc = Jsoup.parse(html, marketType.url)
        val bodyText = doc.text()
        if (
            bodyText.contains("You must be logged in", ignoreCase = true) ||
            doc.selectFirst("form[action*=login], input[name=UserName], input[name=PassWord]") != null
        ) {
            return CurrencyExchangePage(isLoggedIn = false, marketType = marketType)
        }

        val availableCredits = CREDITS_REGEX_LIST.firstNotNullOfOrNull { rx ->
            rx.find(bodyText)?.groupValues?.getOrNull(1)?.trim()
        } ?: "-"

        val availableAsset = when (marketType) {
            ExchangeMarketType.HATH -> HATH_REGEX_LIST.firstNotNullOfOrNull { rx ->
                rx.find(bodyText)?.groupValues?.getOrNull(1)?.trim()
            }?.let { "$it Hath" } ?: "-"
            ExchangeMarketType.GP -> GP_REGEX_LIST.firstNotNullOfOrNull { rx ->
                val m = rx.find(bodyText) ?: return@firstNotNullOfOrNull null
                val num = m.groupValues.getOrNull(1)?.trim().orEmpty()
                val unit = m.groupValues.getOrNull(2)?.trim().ifNullOrBlank("GP")
                if (num.isNotBlank()) "$num $unit" else null
            } ?: "-"
        }

        val buyForm = parseOrderForm(doc, marketType.url, isBuy = true)
        val sellForm = parseOrderForm(doc, marketType.url, isBuy = false)
        val stats = parseMarketStats(bodyText)
        val myOrders = parseMyOrders(doc, marketType.url)
        val (sellBook, buyBook, trades) = parseOrderBooksAndTrades(doc)
        val serverMessage = extractServerMessage(doc)

        val availableCreditsNumeric = NUMBER_REGEX.find(availableCredits)?.value?.replace(",", "")?.toLongOrNull()
        val availableAssetNumeric = when (marketType) {
            ExchangeMarketType.HATH ->
                NUMBER_REGEX.find(availableAsset)?.value?.replace(",", "")?.toLongOrNull()
            ExchangeMarketType.GP -> {
                val rawNum = NUMBER_REGEX.find(availableAsset)?.value?.replace(",", "")?.toLongOrNull()
                when {
                    rawNum == null -> null
                    availableAsset.contains("kGP", ignoreCase = true) -> rawNum
                    else -> rawNum / 1000L
                }
            }
        }

        return CurrencyExchangePage(
            isLoggedIn = true,
            marketType = marketType,
            availableCredits = availableCredits,
            availableAsset = availableAsset,
            availableCreditsNumeric = availableCreditsNumeric,
            availableAssetNumeric = availableAssetNumeric,
            stats = stats,
            buyForm = buyForm,
            sellForm = sellForm,
            myOrders = myOrders,
            sellOrderBook = sellBook,
            buyOrderBook = buyBook,
            recentTrades = trades,
            serverMessage = serverMessage,
        )
    }

    private fun parseOrderForm(doc: Document, baseUrl: String, isBuy: Boolean): ExchangeOrderForm? {
        val countKey = if (isBuy) "bid_count" else "ask_count"
        val priceKey = if (isBuy) "bid_price" else "ask_price"

        val exactForm = doc.select("form").firstOrNull { form ->
            form.selectFirst("input[name=$countKey], input[id=$countKey]") != null ||
                form.selectFirst("input[name=$priceKey], input[id=$priceKey]") != null
        } ?: doc.select("form").firstOrNull { form ->
            val txt = form.text().lowercase()
            if (isBuy) txt.contains("buy") || txt.contains("bid") else txt.contains("sell") || txt.contains("ask")
        } ?: return null

        val action = exactForm.absUrl("action").takeIf { it.isNotBlank() }
            ?: resolveEhUrl(exactForm.attr("action"), baseUrl)

        val hidden = linkedMapOf<String, String>()
        exactForm.select("input[type=hidden][name]").forEach { inp ->
            hidden[inp.attr("name")] = inp.attr("value")
        }

        val countInput = exactForm.selectFirst("input[name=$countKey], input[id=$countKey]")
            ?: exactForm.select("input[type=text][name], input[type=number][name]").firstOrNull {
                val n = it.attr("name").lowercase()
                n.contains("count") || n.contains("amount") || n.contains("qty")
            }
        val priceInput = exactForm.selectFirst("input[name=$priceKey], input[id=$priceKey]")
            ?: exactForm.select("input[type=text][name], input[type=number][name]").firstOrNull {
                val n = it.attr("name").lowercase()
                n.contains("price") || n.contains("rate") || n.contains("bid") || n.contains("ask")
            }

        val submit = exactForm.selectFirst("input[type=submit], button[type=submit], button:not([type=button])")
        val submitName = submit?.attr("name")?.takeIf { it.isNotBlank() }
        val submitValue = submit?.attr("value")?.takeIf { it.isNotBlank() } ?: submit?.text()?.trim()?.takeIf { it.isNotBlank() }

        return ExchangeOrderForm(
            actionUrl = action,
            hiddenInputs = hidden,
            countFieldName = countInput?.attr("name")?.takeIf { it.isNotBlank() } ?: countKey,
            priceFieldName = priceInput?.attr("name")?.takeIf { it.isNotBlank() } ?: priceKey,
            submitName = submitName,
            submitValue = submitValue,
            initialCount = countInput?.attr("value")?.trim().orEmpty(),
            initialPrice = priceInput?.attr("value")?.trim().orEmpty(),
        )
    }

    private fun parseMarketStats(text: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val patterns = listOf(
            "最新成交" to Regex("""Last(?:\s+Trade)?\s*:\s*([\d,]+(?:\s*C(?:redits)?)?)""", RegexOption.IGNORE_CASE),
            "24h 均价" to Regex("""(?:24h\s+)?Avg\.?(?:\s+Price)?\s*:\s*([\d,]+(?:\s*C(?:redits)?)?)""", RegexOption.IGNORE_CASE),
            "最高" to Regex("""High\s*:\s*([\d,]+(?:\s*C(?:redits)?)?)""", RegexOption.IGNORE_CASE),
            "最低" to Regex("""Low\s*:\s*([\d,]+(?:\s*C(?:redits)?)?)""", RegexOption.IGNORE_CASE),
            "成交量" to Regex("""Vol(?:ume)?\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
        )
        patterns.forEach { (label, rx) ->
            rx.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { v ->
                result += label to v
            }
        }
        return result
    }

    private fun parseMyOrders(doc: Document, baseUrl: String): List<MyExchangeOrder> {
        val orders = mutableListOf<MyExchangeOrder>()
        var autoIdx = 1

        // 1. 表格行里含撤单按钮/表单/链接的个人挂单
        doc.select("tr").forEach { tr ->
            val cancelForm = tr.selectFirst("form")
            val cancelLink = tr.select("a[href]").firstOrNull { a ->
                val href = a.attr("href").lowercase()
                val txt = a.text().lowercase()
                href.contains("cancel") || href.contains("del") || txt.contains("cancel") || txt.contains("delete")
            }
            val onclickCancel = tr.selectFirst("[onclick*=cancel], [onclick*=delete], [onclick*=del_]")
            if (cancelForm == null && cancelLink == null && onclickCancel == null) return@forEach

            // 排除下单表单本身
            if (cancelForm?.selectFirst("input[name=bid_count], input[name=ask_count]") != null) return@forEach

            val cells = tr.select("td").map { it.text().trim() }.filter { it.isNotBlank() }
            if (cells.isEmpty()) return@forEach

            val joined = cells.joinToString(" ").lowercase()
            val isBuy = joined.contains("buy") || joined.contains("bid")
            val nums = cells.mapNotNull { NUMBER_REGEX.find(it)?.value }
            val count = nums.getOrNull(0) ?: cells.getOrNull(0).orEmpty()
            val price = nums.getOrNull(1) ?: cells.getOrNull(1).orEmpty()
            val total = nums.getOrNull(2) ?: ""

            val params = linkedMapOf<String, String>()
            cancelForm?.select("input[name]")?.forEach { inp ->
                val type = inp.attr("type").lowercase()
                if (type == "hidden" || type == "submit") {
                    params[inp.attr("name")] = inp.attr("value")
                }
            }
            val formAction = cancelForm?.let { f ->
                f.absUrl("action").takeIf { it.isNotBlank() } ?: resolveEhUrl(f.attr("action"), baseUrl)
            }
            val href = cancelLink?.let { a ->
                a.absUrl("href").takeIf { it.isNotBlank() } ?: resolveEhUrl(a.attr("href"), baseUrl)
            }

            orders += MyExchangeOrder(
                id = params.values.firstOrNull { it.all(Char::isDigit) } ?: "order_${autoIdx++}",
                isBuy = isBuy,
                count = count,
                price = price,
                total = total,
                cancelFormAction = formAction,
                cancelParams = params,
                cancelHref = href,
            )
        }
        return orders
    }

    private fun parseOrderBooksAndTrades(
        doc: Document,
    ): Triple<List<ExchangeOrderBookRow>, List<ExchangeOrderBookRow>, List<ExchangeTradeRow>> {
        val sellBook = mutableListOf<ExchangeOrderBookRow>()
        val buyBook = mutableListOf<ExchangeOrderBookRow>()
        val trades = mutableListOf<ExchangeTradeRow>()

        doc.select("table").forEach { table ->
            // 跳过下单表单或个人撤单表单所在的表
            if (table.selectFirst("form, input[name=bid_count], input[name=ask_count]") != null) return@forEach

            val prevHeading = table.previousElementSibling()
                ?.takeUnless { it.tagName().equals("table", ignoreCase = true) }
                ?.text().orEmpty()
            val headerText = (
                table.select("th").joinToString(" ") { it.text() } + " " + prevHeading
                ).lowercase()

            val rows = table.select("tr").dropWhile { it.select("th").isNotEmpty() || it.select("td").isEmpty() }
            if (rows.isEmpty()) return@forEach

            when {
                headerText.contains("recent") || headerText.contains("trade log") ||
                    (headerText.contains("time") && headerText.contains("price")) -> {
                    rows.forEach { tr ->
                        val tds = tr.select("td").map { it.text().trim() }
                        if (tds.size >= 3) {
                            trades += ExchangeTradeRow(
                                time = tds[0],
                                count = tds[1],
                                price = tds[2],
                                total = tds.getOrNull(3).orEmpty(),
                                counterparty = tds.getOrNull(4).orEmpty(),
                            )
                        }
                    }
                }

                headerText.contains("ask") || headerText.contains("sell") -> {
                    parseBookRows(rows, sellBook)
                }

                headerText.contains("bid") || headerText.contains("buy") -> {
                    parseBookRows(rows, buyBook)
                }
            }
        }

        // 若页面未用明确 th 区分，按 E-Hentai 默认顺序（先 Ask 后 Bid）兜底识别 `.g` 表格
        if (sellBook.isEmpty() && buyBook.isEmpty()) {
            val candidateTables = doc.select("table.g, table.itg").filter { tbl ->
                tbl.selectFirst("input[name=bid_count], input[name=ask_count]") == null &&
                    tbl.select("tr").size >= 2
            }
            candidateTables.getOrNull(0)?.let { parseBookRows(it.select("tr").drop(1), sellBook) }
            candidateTables.getOrNull(1)?.let { parseBookRows(it.select("tr").drop(1), buyBook) }
        }

        return Triple(sellBook.take(25), buyBook.take(25), trades.take(30))
    }

    private fun parseBookRows(rows: List<Element>, target: MutableList<ExchangeOrderBookRow>) {
        rows.forEach { tr ->
            // 过滤掉 E-Hentai 盘口表格中独立成列的分隔符（如 <td>6 Hath</td><td>@</td><td>68,500 Credits</td>）
            val tds = tr.select("td")
                .map { it.text().trim() }
                .filter { cell ->
                    cell.isNotBlank() &&
                        cell != "@" &&
                        !cell.equals("at", ignoreCase = true) &&
                        cell != "-" &&
                        cell != ":"
                }
            if (tds.size < 2) return@forEach
            // 排除“No orders”提示行
            if (tds.any { it.contains("no ", ignoreCase = true) || it.contains("none", ignoreCase = true) }) return@forEach
            val first = tds[0]
            val second = tds[1]
            val third = tds.getOrNull(2).orEmpty()

            // 判断哪一列是单价（带 C / Credits 且不含 Hath / GP）
            val firstIsPrice = first.contains("credit", ignoreCase = true) ||
                (Regex("""\bC\b""", RegexOption.IGNORE_CASE).containsMatchIn(first) &&
                    !first.contains("hath", ignoreCase = true) && !first.contains("gp", ignoreCase = true))
            val secondIsPrice = second.contains("credit", ignoreCase = true) ||
                (Regex("""\bC\b""", RegexOption.IGNORE_CASE).containsMatchIn(second) &&
                    !second.contains("hath", ignoreCase = true) && !second.contains("gp", ignoreCase = true))

            val (rawCount, rawPrice) = when {
                firstIsPrice && !secondIsPrice -> second to first
                else -> first to second
            }

            val numericCount = NUMBER_REGEX.find(rawCount)?.value?.replace(",", "")?.toLongOrNull()
            val numericPrice = NUMBER_REGEX.find(rawPrice)?.value?.replace(",", "")?.toLongOrNull()
            val cleanCount = NUMBER_REGEX.find(rawCount)?.value ?: rawCount
            val cleanPrice = NUMBER_REGEX.find(rawPrice)?.value?.let { "$it C" } ?: rawPrice

            target += ExchangeOrderBookRow(
                price = cleanPrice,
                count = cleanCount,
                total = third,
                numericPrice = numericPrice,
                numericCount = numericCount,
            )
        }
    }

    private fun extractServerMessage(doc: Document): String? {
        val candidates = listOfNotNull(
            doc.selectFirst("p.br")?.text()?.trim(),
            doc.selectFirst(".d")?.text()?.trim()?.takeIf { it.length in 6..220 && (it.contains("order", ignoreCase = true) || it.contains("placed", ignoreCase = true) || it.contains("error", ignoreCase = true) || it.contains("insufficient", ignoreCase = true)) },
        )
        return candidates.firstOrNull { it.isNotBlank() }
    }

    private fun resolveEhUrl(raw: String, baseUrl: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return baseUrl
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "https://e-hentai.org$trimmed"
            trimmed.startsWith("?") -> "https://e-hentai.org/exchange.php$trimmed"
            else -> "https://e-hentai.org/$trimmed"
        }
    }

    private fun String?.ifNullOrBlank(default: String): String =
        if (this.isNullOrBlank()) default else this

    companion object {
        private val NUMBER_REGEX = Regex("""\d[\d,]*""")
        private val CREDITS_REGEX_LIST = listOf(
            Regex("""Available\s*:?\s*([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
            Regex("""Current Funds\s*:?\s*([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
            Regex("""You (?:currently )?have\s+([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
            Regex("""Credits\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
        )
        private val HATH_REGEX_LIST = listOf(
            Regex("""Available\s*:?\s*([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
            Regex("""Current Funds\s*:?\s*([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
            Regex("""You (?:currently )?have\s+([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
            Regex("""Hath\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
        )
        private val GP_REGEX_LIST = listOf(
            Regex("""Available\s*:?\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
            Regex("""Current Funds\s*:?\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
            Regex("""You (?:currently )?have\s+([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
            Regex("""GP\s*:\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
        )
    }
}

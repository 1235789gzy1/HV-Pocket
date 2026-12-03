package com.hentaiverse.app.feature.bazaar.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import javax.inject.Inject
import javax.inject.Singleton

// ─── Item Shop Models (ss=is) ─────────────────────────────────────────────────

data class ShopItemEntry(
    val itemId: String,
    val name: String,
    val quantity: Long,
    val price: Long,
    val isStoreItem: Boolean,
)

data class BazaarItemShopPage(
    val isLoggedIn: Boolean = true,
    val credits: String = "",
    val storeToken: String = "",
    val activeFilter: String = "all",
    val yourInventory: List<ShopItemEntry> = emptyList(),
    val storeInventory: List<ShopItemEntry> = emptyList(),
    val serverMessage: String? = null,
)

// ─── Shrine Models (ss=ss) ────────────────────────────────────────────────────

data class ShrineOfferingEntry(
    val itemId: String,
    val name: String,
    val ownedQuantity: Long,
    val requiredQuantity: Long,
    val description: String,
    val itemType: String,
)

data class BazaarShrinePage(
    val isLoggedIn: Boolean = true,
    val offerings: List<ShrineOfferingEntry> = emptyList(),
    val welcomeText: String = "",
    val rewardMessage: String? = null,
    val rewardEquipmentName: String? = null,
)

// ─── MoogleMail Models (ss=mm) ────────────────────────────────────────────────

data class MoogleMailSummary(
    val mailId: String,
    val detailUrl: String,
    val senderOrRecipient: String,
    val subject: String,
    val sentTime: String,
    val readState: String,
    val isUnread: Boolean,
)

data class MoogleMailListPage(
    val isLoggedIn: Boolean = true,
    val activeFilter: String = "inbox",
    val messages: List<MoogleMailSummary> = emptyList(),
    val emptyMessage: String? = null,
    val prevPageUrl: String? = null,
    val nextPageUrl: String? = null,
    val serverMessage: String? = null,
)

data class MoogleMailDetailPage(
    val isLoggedIn: Boolean = true,
    val mmToken: String = "",
    val from: String = "",
    val subject: String = "",
    val sentTime: String = "",
    val body: String = "",
    val attachments: List<String> = emptyList(),
    val canTakeAttachments: Boolean = false,
    val takeActionName: String = "take_attachments",
    val serverMessage: String? = null,
)

data class MoogleMailComposePage(
    val isLoggedIn: Boolean = true,
    val mmToken: String = "",
    val toName: String = "",
    val subject: String = "",
    val body: String = "",
    val serverMessage: String? = null,
)

// ─── Lottery Models (ss=lt / ss=la) ───────────────────────────────────────────

data class LotteryStatGroup(
    val title: String,
    val stats: List<Pair<String, String>>,
)

data class BazaarLotteryPage(
    val isLoggedIn: Boolean = true,
    val isWeapon: Boolean = true,
    val postToken: String = "",
    val headerTitle: String = "",
    val grandPrizeName: String = "",
    val grandPrizeMeta: List<String> = emptyList(),
    val grandPrizeStats: List<LotteryStatGroup> = emptyList(),
    val secondaryPrizes: List<Pair<String, String>> = emptyList(),
    val gpBalance: String = "",
    val ticketCost: Long = 1000L,
    val ticketCostFormatted: String = "1,000",
    val ticketsHeld: Long = 0L,
    val totalTicketsSold: Long = 0L,
    val totalTicketsSoldFormatted: String = "0",
    val goldenTicketStock: Int = 0,
    val drawTimerText: String = "",
    val prevLotteryUrl: String? = null,
    val nextLotteryUrl: String? = null,
    val todayLotteryUrl: String? = null,
    val serverMessage: String? = null,
)

// ─── Parser ───────────────────────────────────────────────────────────────────

@Singleton
class BazaarSubPagesParser @Inject constructor() {

    private val numberRegex = Regex("""[\d,]+""")
    private val itemShopOnclickRegex = Regex("""set_item\(\s*'([^']+)'\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""")
    private val shrineOnclickRegex = Regex("""set_shrine_item\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*'((?:\\'|[^'])*)'\s*\)""")
    private val shrineBoxRegex = Regex("""show_itemr_box\([^,]+,[^,]+,[^,]+,[^,]+,[^,]+,\s*'((?:\\'|[^'])*)'\s*,\s*'((?:\\'|[^'])*)'\s*,\s*'((?:\\'|[^'])*)'\s*\)""")
    private val locationHrefRegex = Regex("""(?:document\.)?location(?:\.href)?\s*=\s*'([^']+)'""")
    private val midRegex = Regex("""[?&]mid=(\d+)""")
    private val filterParamRegex = Regex("""[?&]filter=([a-zA-Z0-9_]+)""")

    // ─── Item Shop (?s=Bazaar&ss=is) ──────────────────────────────────────────

    fun parseItemShop(html: String): BazaarItemShopPage {
        if (html.isBlank()) return BazaarItemShopPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return BazaarItemShopPage(isLoggedIn = false)

        val credits = doc.selectFirst("#networth")?.text()
            ?.let { numberRegex.find(it)?.value }
            ?: ""
        val storeToken = doc.selectFirst("#shopform input[name=storetoken]")?.attr("value").orEmpty()
        val activeFilter = doc.selectFirst("#filterbar a:has(.cfbs)")?.attr("href")
            ?.let { filterParamRegex.find(it)?.groupValues?.getOrNull(1) }
            ?: "all"

        val yourInventory = parseShopPane(doc, "#item_pane", isStoreItem = false)
        val storeInventory = parseShopPane(doc, "#shop_pane", isStoreItem = true)

        return BazaarItemShopPage(
            isLoggedIn = true,
            credits = credits,
            storeToken = storeToken,
            activeFilter = activeFilter,
            yourInventory = yourInventory,
            storeInventory = storeInventory,
            serverMessage = extractServerMessage(doc),
        )
    }

    private fun parseShopPane(doc: Document, paneSelector: String, isStoreItem: Boolean): List<ShopItemEntry> {
        val list = mutableListOf<ShopItemEntry>()
        doc.select("$paneSelector table.itemlist tbody tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.isEmpty()) return@forEach
            val itemDiv = tds[0].selectFirst("div[id^=item_]") ?: tds[0]
            val name = itemDiv.text().trim()
            if (name.isBlank()) return@forEach
            val match = itemShopOnclickRegex.find(itemDiv.attr("onclick"))
            val itemId = match?.groupValues?.getOrNull(2)
                ?: itemDiv.id().removePrefix("item_")
            val qtyFromClick = match?.groupValues?.getOrNull(3)?.toLongOrNull()
            val price = match?.groupValues?.getOrNull(4)?.toLongOrNull() ?: 0L
            val qtyFromTd = tds.getOrNull(1)?.text()?.replace(",", "")?.trim()?.toLongOrNull()
            list += ShopItemEntry(
                itemId = itemId,
                name = name,
                quantity = qtyFromTd ?: qtyFromClick ?: 0L,
                price = price,
                isStoreItem = isStoreItem,
            )
        }
        return list
    }

    // ─── Shrine (?s=Bazaar&ss=ss) ─────────────────────────────────────────────

    fun parseShrine(html: String): BazaarShrinePage {
        if (html.isBlank()) return BazaarShrinePage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return BazaarShrinePage(isLoggedIn = false)

        val offerings = mutableListOf<ShrineOfferingEntry>()
        doc.select("#inv_item table.itemlist tbody tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size < 2) return@forEach
            val itemDiv = tds[0].selectFirst("div[id^=item_]") ?: tds[0]
            val name = itemDiv.text().trim()
            if (name.isBlank()) return@forEach
            val clickMatch = shrineOnclickRegex.find(itemDiv.attr("onclick"))
            val itemId = clickMatch?.groupValues?.getOrNull(1) ?: itemDiv.id().removePrefix("item_")
            val ownedQty = tds[1].text().replace(",", "").trim().toLongOrNull()
                ?: clickMatch?.groupValues?.getOrNull(2)?.toLongOrNull()
                ?: 0L
            val requiredQty = clickMatch?.groupValues?.getOrNull(3)?.toLongOrNull() ?: 1L
            val boxMatch = shrineBoxRegex.find(itemDiv.attr("onmouseover"))
            val desc = boxMatch?.groupValues?.getOrNull(2)?.let { Jsoup.parse(it).text() }.orEmpty()
            val itemType = boxMatch?.groupValues?.getOrNull(3)?.trim().orEmpty()
                .ifBlank { inferShrineType(name) }

            offerings += ShrineOfferingEntry(
                itemId = itemId,
                name = name,
                ownedQuantity = ownedQty,
                requiredQuantity = requiredQty,
                description = desc,
                itemType = itemType,
            )
        }

        val shrineInfoText = doc.selectFirst("#shrine_info")?.text()?.trim().orEmpty()
        val offerText = doc.selectFirst("#shrine_offertext")?.text()?.trim().orEmpty()
        val messageBox = extractServerMessage(doc)

        // Detect post-offering reward message (distinct from default welcome greeting)
        val isDefaultWelcome = shrineInfoText.contains("Select a trophy, artifact or collectible to continue", ignoreCase = true)
        val rewardMessage = when {
            !messageBox.isNullOrBlank() -> messageBox
            offerText.isNotBlank() -> offerText
            !isDefaultWelcome && shrineInfoText.isNotBlank() -> shrineInfoText
            else -> null
        }

        val rewardEqName = doc.selectFirst("#shrine_right .eqt, #shrine_eqname, #shrine_reward .fc4")
            ?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: rewardMessage?.let { extractRewardEquipmentName(it) }

        return BazaarShrinePage(
            isLoggedIn = true,
            offerings = offerings,
            welcomeText = shrineInfoText,
            rewardMessage = rewardMessage,
            rewardEquipmentName = rewardEqName,
        )
    }

    private fun inferShrineType(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("artifact") || lower.startsWith("bunny girl:") -> "Artifact"
            lower.endsWith("figurine") -> "Collectible"
            else -> "Trophy"
        }
    }

    private fun extractRewardEquipmentName(message: String): String? {
        val rx = Regex(
            """\b((?:Crude|Fair|Average|Superior|Exquisite|Magnificent|Legendary|Peerless)\s+[A-Za-z0-9'\- ]+?)(?:[.!\n]|$)""",
        )
        return rx.find(message)?.groupValues?.getOrNull(1)?.trim()
    }

    // ─── MoogleMail (?s=Bazaar&ss=mm) ─────────────────────────────────────────

    fun parseMoogleMailList(html: String, fallbackFilter: String = "inbox"): MoogleMailListPage {
        if (html.isBlank()) return MoogleMailListPage(activeFilter = fallbackFilter)
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return MoogleMailListPage(isLoggedIn = false, activeFilter = fallbackFilter)

        val activeFilter = doc.selectFirst("#filterbar a:has(.cfbs)")?.attr("href")
            ?.let { filterParamRegex.find(it)?.groupValues?.getOrNull(1) }
            ?: fallbackFilter

        val emptyMessage = doc.selectFirst("#mmail_nnm")?.text()?.trim()?.takeIf { it.isNotBlank() }

        val messages = mutableListOf<MoogleMailSummary>()
        doc.select("#mmail_list tbody tr").forEach { tr ->
            if (tr.select("th").isNotEmpty()) return@forEach
            if (tr.selectFirst("#mmail_nnm") != null) return@forEach
            val tds = tr.select("td")
            if (tds.size < 3) return@forEach
            val linkHref = tr.selectFirst("a[href]")?.attr("href")
                ?: locationHrefRegex.find(tr.attr("onclick"))?.groupValues?.getOrNull(1)
                ?: tds.firstNotNullOfOrNull { td -> locationHrefRegex.find(td.attr("onclick"))?.groupValues?.getOrNull(1) }
                ?: ""
            val mailId = midRegex.find(linkHref)?.groupValues?.getOrNull(1) ?: ""
            val sender = tds[0].text().trim()
            val subject = tds[1].text().trim()
            val sent = tds[2].text().trim()
            val read = tds.getOrNull(3)?.text()?.trim().orEmpty()
            val isUnread = read.equals("No", ignoreCase = true) ||
                read.equals("Unread", ignoreCase = true) ||
                tr.hasClass("unread")
            messages += MoogleMailSummary(
                mailId = mailId,
                detailUrl = normalizeHvUrl(linkHref),
                senderOrRecipient = sender,
                subject = subject,
                sentTime = sent,
                readState = read,
                isUnread = isUnread,
            )
        }

        val pagerLinks = doc.select("#mmail_pager a")
        val prevUrl = pagerLinks.firstOrNull { it.text().contains("Prev", ignoreCase = true) }
            ?.attr("href")?.let { normalizeHvUrl(it) }
        val nextUrl = pagerLinks.firstOrNull { it.text().contains("Next", ignoreCase = true) }
            ?.attr("href")?.let { normalizeHvUrl(it) }

        return MoogleMailListPage(
            isLoggedIn = true,
            activeFilter = activeFilter,
            messages = messages,
            emptyMessage = emptyMessage,
            prevPageUrl = prevUrl,
            nextPageUrl = nextUrl,
            serverMessage = extractServerMessage(doc),
        )
    }

    fun parseMoogleMailDetail(html: String): MoogleMailDetailPage {
        if (html.isBlank()) return MoogleMailDetailPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return MoogleMailDetailPage(isLoggedIn = false)

        val mmToken = doc.selectFirst("#mailform input[name=mmtoken]")?.attr("value").orEmpty()
        var from = ""
        var subject = ""
        var sentTime = ""
        doc.select("#mmail_left table tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size >= 2) {
                val label = tds[0].text().trim().lowercase()
                val value = tds[1].text().trim()
                when {
                    label.startsWith("from") || label.startsWith("to") -> from = value
                    label.startsWith("subject") -> subject = value
                    label.startsWith("sent") || label.startsWith("date") -> sentTime = value
                }
            }
        }

        val body = doc.selectFirst("#mmail_readbody, #mmail_left textarea, .mmail_body")
            ?.text()?.trim()
            ?: doc.select("#mmail_left > div").lastOrNull()?.text()?.trim().orEmpty()

        val attachments = doc.select("#mmail_attachlist tr, #mmail_right .mmail_att, #mmail_attachinfo li, #mmail_attachinfo table tr")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }

        val takeEl = doc.selectFirst("[onclick*=take_attach], [onclick*=mmail_take], img[src*=take_attach], img[src*=remove_attach]")
        val canTake = takeEl != null
        val takeAction = takeEl?.attr("onclick")?.let { oc ->
            Regex("""action['"]?\s*[:=]\s*['"]([a-zA-Z0-9_]+)['"]""").find(oc)?.groupValues?.getOrNull(1)
        } ?: "take_attachments"

        return MoogleMailDetailPage(
            isLoggedIn = true,
            mmToken = mmToken,
            from = from,
            subject = subject,
            sentTime = sentTime,
            body = body,
            attachments = attachments,
            canTakeAttachments = canTake,
            takeActionName = takeAction,
            serverMessage = extractServerMessage(doc),
        )
    }

    fun parseMoogleMailCompose(html: String): MoogleMailComposePage {
        if (html.isBlank()) return MoogleMailComposePage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return MoogleMailComposePage(isLoggedIn = false)

        return MoogleMailComposePage(
            isLoggedIn = true,
            mmToken = doc.selectFirst("#mailform input[name=mmtoken]")?.attr("value").orEmpty(),
            toName = doc.selectFirst("input[name=message_to_name]")?.attr("value").orEmpty(),
            subject = doc.selectFirst("input[name=message_subject]")?.attr("value").orEmpty(),
            body = doc.selectFirst("textarea[name=message_body]")?.text().orEmpty(),
            serverMessage = extractServerMessage(doc),
        )
    }

    // ─── Lottery (?s=Bazaar&ss=lt / ss=la) ────────────────────────────────────

    fun parseLottery(html: String, isWeapon: Boolean): BazaarLotteryPage {
        if (html.isBlank()) return BazaarLotteryPage(isWeapon = isWeapon)
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return BazaarLotteryPage(isLoggedIn = false, isWeapon = isWeapon)

        val postToken = doc.selectFirst("#lotteryform input[name=posttoken]")?.attr("value").orEmpty()
        val leftPane = doc.selectFirst("#leftpane")
        val rightPane = doc.selectFirst("#rightpane")

        val headerTitle = leftPane?.select("div")
            ?.firstOrNull { it.ownText().contains("Grand Prize", ignoreCase = true) }
            ?.ownText()?.trim()
            .orEmpty()
        val grandPrizeName = doc.selectFirst("#lottery_eqname")?.text()?.trim().orEmpty()

        val eqBox = doc.selectFirst("#lottery_eqstat .eq")
        val grandPrizeMeta = listOfNotNull(
            eqBox?.selectFirst(".eqt")?.text()?.replace('\u00A0', ' ')?.replace(Regex("\\s+"), " ")?.trim(),
            eqBox?.selectFirst(".eqr")?.text()?.replace('\u00A0', ' ')?.replace(Regex("\\s+"), " ")?.trim(),
            eqBox?.selectFirst(".eqc")?.text()?.replace('\u00A0', ' ')?.replace(Regex("\\s+"), " ")?.trim(),
        ).filter { it.isNotBlank() }

        val statGroups = mutableListOf<LotteryStatGroup>()
        val primaryStats = eqBox?.select(".ex > div")?.mapNotNull { row ->
            val divs = row.children()
            if (divs.size >= 2) {
                val statName = divs[0].text().trim()
                val statVal = divs.drop(1).joinToString("") { it.text().trim() }
                if (statName.isNotBlank()) statName to statVal else null
            } else null
        }.orEmpty()
        if (primaryStats.isNotEmpty()) {
            statGroups += LotteryStatGroup(title = "Base Stats", stats = primaryStats)
        }
        eqBox?.select(".ep")?.forEach { ep ->
            val children = ep.children()
            if (children.isEmpty()) return@forEach
            val groupTitle = children[0].text().trim()
            val stats = children.drop(1).mapNotNull { row ->
                val parts = row.children()
                if (parts.size >= 2) {
                    parts[0].text().trim() to parts.drop(1).joinToString("") { it.text().trim() }
                } else null
            }
            if (groupTitle.isNotBlank() && stats.isNotEmpty()) {
                statGroups += LotteryStatGroup(title = groupTitle, stats = stats)
            }
        }

        val secondaryPrizes = mutableListOf<Pair<String, String>>()
        val prizeRegex = Regex("""^(\d+(?:st|nd|rd|th)\s+Prize)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        leftPane?.select("div")?.forEach { div ->
            val own = div.ownText().trim()
            val m = prizeRegex.find(own)
            if (m != null) {
                secondaryPrizes += m.groupValues[1].trim() to m.groupValues[2].trim()
            }
        }

        val rightText = rightPane?.text().orEmpty()
        val gpBalance = Regex("""You currently have\s+([\d,]+)\s+GP""", RegexOption.IGNORE_CASE)
            .find(rightText)?.groupValues?.getOrNull(1).orEmpty()
        val ticketCostStr = Regex("""Each ticket costs\s+([\d,]+)\s+GP""", RegexOption.IGNORE_CASE)
            .find(rightText)?.groupValues?.getOrNull(1) ?: "1,000"
        val ticketCost = ticketCostStr.replace(",", "").toLongOrNull() ?: 1000L

        val heldMatch = Regex("""You hold\s+([\d,]+)\s+of\s+([\d,]+)\s+sold tickets""", RegexOption.IGNORE_CASE)
            .find(rightText)
        val ticketsHeld = heldMatch?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull() ?: 0L
        val totalSoldStr = heldMatch?.groupValues?.getOrNull(2) ?: "0"
        val totalSold = totalSoldStr.replace(",", "").toLongOrNull() ?: 0L

        val goldenStock = Regex("""Stock\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(rightText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val drawTimerText = rightPane?.select("p")
            ?.firstOrNull { it.text().contains("drawing", ignoreCase = true) && it.text().contains("in ", ignoreCase = true) }
            ?.text()?.trim()
            ?: Regex("""Today's drawing is in[^.]+(?:\.[^.]+)?""").find(rightText)?.value?.trim()
            ?: ""

        var prevUrl: String? = null
        var nextUrl: String? = null
        var todayUrl: String? = null
        doc.select("img[onclick]").forEach { img ->
            val src = img.attr("src")
            val url = locationHrefRegex.find(img.attr("onclick"))?.groupValues?.getOrNull(1)
                ?.let { normalizeHvUrl(it) } ?: return@forEach
            when {
                src.contains("lottery_prev") -> prevUrl = url
                src.contains("lottery_next") -> nextUrl = url
                src.contains("lottery_today") -> todayUrl = url
            }
        }

        return BazaarLotteryPage(
            isLoggedIn = true,
            isWeapon = isWeapon,
            postToken = postToken,
            headerTitle = headerTitle,
            grandPrizeName = grandPrizeName,
            grandPrizeMeta = grandPrizeMeta,
            grandPrizeStats = statGroups,
            secondaryPrizes = secondaryPrizes,
            gpBalance = gpBalance,
            ticketCost = ticketCost,
            ticketCostFormatted = ticketCostStr,
            ticketsHeld = ticketsHeld,
            totalTicketsSold = totalSold,
            totalTicketsSoldFormatted = totalSoldStr,
            goldenTicketStock = goldenStock,
            drawTimerText = drawTimerText,
            prevLotteryUrl = prevUrl,
            nextLotteryUrl = nextUrl,
            todayLotteryUrl = todayUrl,
            serverMessage = extractServerMessage(doc),
        )
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private fun isLoggedOut(doc: Document): Boolean {
        val text = doc.text()
        return text.contains("You must be logged in", ignoreCase = true) ||
            doc.selectFirst("input[name=UserName]") != null
    }

    private fun extractServerMessage(doc: Document): String? {
        return doc.selectFirst("#messagebox, .messagebox")?.text()?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun normalizeHvUrl(raw: String): String {
        val cleaned = raw.replace("&amp;", "&").trim()
        return when {
            cleaned.isBlank() -> ""
            cleaned.startsWith("http://") || cleaned.startsWith("https://") -> cleaned
            cleaned.startsWith("?") -> "https://hentaiverse.org/$cleaned"
            cleaned.startsWith("/") -> "https://hentaiverse.org$cleaned"
            else -> "https://hentaiverse.org/$cleaned"
        }
    }
}

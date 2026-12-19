package com.hentaiverse.app.feature.bazaar.data

import kotlinx.serialization.Serializable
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
    val actionMode: String = if (isStoreItem) "shop_pane" else "item_pane",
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
    val handedInCredits: String = "",
    val maxPrimaryStatBonus: String = "",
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
    val isArchivedLocally: Boolean = false,
    val isReturned: Boolean = false,
    val isRecalled: Boolean = false,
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

@Serializable
enum class MailAttachmentType {
    EQUIPMENT,
    ITEM,
    CREDITS,
    HATH,
}

@Serializable
data class MailAttachment(
    val type: MailAttachmentType,
    val name: String,
    val count: Long = 1L,
    val equipId: String? = null,
    val equipKey: String? = null,
    val equipUrl: String? = null,
    val removeIndex: Int? = null,
    val isRemovedHistory: Boolean = false,
) {
    fun resolvedEquipUrl(isIsekai: Boolean = false): String? {
        if (!equipUrl.isNullOrBlank()) return equipUrl
        val id = equipId?.takeIf { it.isNotBlank() } ?: return null
        val key = equipKey?.takeIf { it.isNotBlank() } ?: return null
        val base = if (isIsekai) "https://hentaiverse.org/isekai/equip" else "https://hentaiverse.org/equip"
        return "$base/$id/$key"
    }
}

data class MailAttachableItem(
    val itemId: String,
    val name: String,
    val quantity: Long,
)

data class MailAttachableEquip(
    val equipId: String,
    val name: String,
    val isProtected: Boolean = false,
)

data class MoogleMailDetailPage(
    val isLoggedIn: Boolean = true,
    val mmToken: String = "",
    val to: String = "",
    val from: String = "",
    val subject: String = "",
    val sentTime: String = "",
    val body: String = "",
    val attachments: List<MailAttachment> = emptyList(),
    val codAmount: Long = 0L,
    val canTakeAttachments: Boolean = false,
    val canRecall: Boolean = false,
    val canReturn: Boolean = false,
    val replyUrl: String? = null,
    val takeActionName: String = "attach_remove",
    val serverMessage: String? = null,
)

data class MoogleMailComposePage(
    val isLoggedIn: Boolean = true,
    val mmToken: String = "",
    val toName: String = "",
    val subject: String = "",
    val body: String = "",
    val currentAttachments: List<MailAttachment> = emptyList(),
    val currentCod: Long = 0L,
    val availableCredits: Long = 0L,
    val availableHath: Long = 0L,
    val attachableItems: List<MailAttachableItem> = emptyList(),
    val attachableEquips: List<MailAttachableEquip> = emptyList(),
    val serverMessage: String? = null,
)

// ─── Lottery Models (ss=lt / ss=la) ───────────────────────────────────────────

@Serializable
data class LotteryStatGroup(
    val title: String,
    val stats: List<Pair<String, String>>,
)

@Serializable
data class BazaarLotteryPage(
    val isLoggedIn: Boolean = true,
    val isWeapon: Boolean = true,
    val lotteryId: Int? = null,
    val postToken: String = "",
    val headerTitle: String = "",
    val grandPrizeName: String = "",
    val grandPrizeMeta: List<String> = emptyList(),
    val grandPrizeStats: List<LotteryStatGroup> = emptyList(),
    val secondaryPrizes: List<Pair<String, String>> = emptyList(),
    val equipWinner: String? = null,
    val coreWinner: String? = null,
    val secondaryWinners: Map<String, String> = emptyMap(),
    val gpBalance: String = "",
    val ticketCost: Long = 1000L,
    val ticketCostFormatted: String = "1,000",
    val ticketsHeld: Long = 0L,
    val totalTicketsSold: Long = 0L,
    val totalTicketsSoldFormatted: String = "0",
    val goldenTicketStock: Int = 0,
    val canBuyTickets: Boolean = false,
    val canUseGoldenTicket: Boolean = false,
    val goldenTicketUsed: Boolean = false,
    val drawTimerText: String = "",
    val prevLotteryUrl: String? = null,
    val nextLotteryUrl: String? = null,
    val todayLotteryUrl: String? = null,
    val serverMessage: String? = null,
) {
    /** True when this lottery period has already been drawn (has winners or is closed historical). */
    val isDrawn: Boolean
        get() = !equipWinner.isNullOrBlank() || !coreWinner.isNullOrBlank() || secondaryWinners.isNotEmpty()
}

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
            val actionMode = match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: if (isStoreItem) "shop_pane" else "item_pane"
            val itemId = match?.groupValues?.getOrNull(2)
                ?: itemDiv.id().removePrefix("item_")
            val qtyFromClick = match?.groupValues?.getOrNull(3)?.toLongOrNull()
            val price = match?.groupValues?.getOrNull(4)?.toLongOrNull() ?: 0L
            // 异世界/主世界道具店中部分商品不可购买（无 set_item 点击事件或买入价为 0），直接隐藏
            if (isStoreItem && (match == null || price <= 0L)) return@forEach
            val qtyFromTd = tds.getOrNull(1)?.text()?.replace(",", "")?.trim()?.toLongOrNull()
            list += ShopItemEntry(
                itemId = itemId,
                name = name,
                quantity = qtyFromTd ?: qtyFromClick ?: 0L,
                price = price,
                isStoreItem = isStoreItem,
                actionMode = actionMode,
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

        val shrineTrophyText = doc.selectFirst("#shrine_trophy")?.text().orEmpty()
        val handedInCredits = Regex("""handed in\s+([\d,]+)\s+credits""", RegexOption.IGNORE_CASE)
            .find(shrineTrophyText)?.groupValues?.getOrNull(1).orEmpty()
        val shrineArtifactText = doc.selectFirst("#shrine_artifact")?.text().orEmpty()
        val maxPrimaryStatBonus = Regex("""more than\s+\+?(\d+)\s+to any primary stat""", RegexOption.IGNORE_CASE)
            .find(shrineArtifactText)?.groupValues?.getOrNull(1).orEmpty()

        return BazaarShrinePage(
            isLoggedIn = true,
            offerings = offerings,
            welcomeText = shrineInfoText,
            handedInCredits = handedInCredits,
            maxPrimaryStatBonus = maxPrimaryStatBonus,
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
            // HV 服务端在邮件列表会按字节截断非 ASCII 用户名，产生末尾 UTF-8 替换字符 '\uFFFD'（），统一替换为省略号
            val sender = tds[0].text().trim().replace(Regex("""\uFFFD+$"""), "…")
            val subject = tds[1].text().trim().replace(Regex("""\uFFFD+$"""), "…")
            val sent = tds[2].text().trim()
            val read = tds.getOrNull(3)?.text()?.trim().orEmpty()
            val isUnread = read.equals("Never", ignoreCase = true) ||
                read.equals("No", ignoreCase = true) ||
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
        var to = ""
        var from = ""
        var subject = ""
        var sentTime = ""
        doc.select("#mmail_left table tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size >= 2) {
                val label = tds[0].text().trim().lowercase()
                val inputVal = tds[1].selectFirst("input")?.attr("value")?.trim().orEmpty()
                val value = inputVal.ifBlank { tds[1].text().trim() }
                when {
                    label.startsWith("to") -> to = value
                    label.startsWith("from") -> from = value
                    label.startsWith("subject") -> subject = value
                    label.startsWith("sent") || label.startsWith("date") -> sentTime = value
                }
            }
        }

        val body = doc.selectFirst("#mmail_left textarea, #mmail_readbody, .mmail_body")
            ?.text()?.trim()
            ?: doc.select("#mmail_left > div").lastOrNull()?.text()?.trim().orEmpty()

        val eqKeysById = extractDynjsEqKeys(html)
        var attachments = parseAttachListDivs(doc, eqKeysById)
        var codAmount = parseCodAmount(doc, html)

        // When attachments were already claimed/removed, HV appends "Removed attachment: ..." lines to the body
        if (attachments.isEmpty() && body.isNotBlank()) {
            val (historyAttachments, historyCod) = parseRemovedAttachmentsFromBody(body)
            attachments = historyAttachments
            if (codAmount == 0L && historyCod > 0L) codAmount = historyCod
        }

        val canTake = doc.selectFirst(
            "#mmail_attachremove img[src*=attach_takeall], [onclick*=take_attach], [onclick*=mmail_take], img[src*=take_attach]",
        ) != null
        val canRecall = doc.selectFirst("#mmail_showbuttons img[src*=recallmail]") != null
        val canReturn = doc.selectFirst("#mmail_showbuttons img[src*=returnmail]") != null
        val replyUrl = doc.selectFirst("#mmail_showbuttons img[src*=reply.png]")
            ?.attr("onclick")
            ?.let { locationHrefRegex.find(it)?.groupValues?.getOrNull(1) }
            ?.let { normalizeHvUrl(it) }

        return MoogleMailDetailPage(
            isLoggedIn = true,
            mmToken = mmToken,
            to = to,
            from = from,
            subject = subject,
            sentTime = sentTime,
            body = body,
            attachments = attachments,
            codAmount = codAmount,
            canTakeAttachments = canTake,
            canRecall = canRecall,
            canReturn = canReturn,
            replyUrl = replyUrl,
            takeActionName = "attach_remove",
            serverMessage = extractServerMessage(doc),
        )
    }

    fun parseMoogleMailCompose(html: String): MoogleMailComposePage {
        if (html.isBlank()) return MoogleMailComposePage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return MoogleMailComposePage(isLoggedIn = false)

        val eqKeysById = extractDynjsEqKeys(html)
        val currentAttachments = parseAttachListDivs(doc, eqKeysById)
        val currentCod = parseCodAmount(doc, html)

        val availableCredits = Regex("""Current Funds:\s*([\d,]+)\s*Credits""", RegexOption.IGNORE_CASE)
            .find(doc.selectFirst("#mmail_attachcredits")?.text().orEmpty())
            ?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull() ?: 0L
        val availableHath = Regex("""Current Funds:\s*([\d,]+)\s*Hath""", RegexOption.IGNORE_CASE)
            .find(doc.selectFirst("#mmail_attachhath")?.text().orEmpty())
            ?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull() ?: 0L

        val attachableItems = mutableListOf<MailAttachableItem>()
        doc.select("#mmail_attachitem table.itemlist tbody tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size < 2) return@forEach
            val itemDiv = tds[0].selectFirst("div[id^=item_]") ?: tds[0]
            val name = itemDiv.text().trim()
            val itemId = itemDiv.id().removePrefix("item_").takeIf { it.isNotBlank() && it != itemDiv.id() }
                ?: Regex("""set_mooglemail_item\((\d+)""").find(itemDiv.attr("onclick"))?.groupValues?.getOrNull(1)
                ?: ""
            val qty = tds[1].text().replace(",", "").trim().toLongOrNull() ?: 0L
            if (name.isNotBlank() && itemId.isNotBlank() && qty > 0L) {
                attachableItems += MailAttachableItem(itemId = itemId, name = name, quantity = qty)
            }
        }

        val attachableEquips = mutableListOf<MailAttachableEquip>()
        doc.select("#mmail_attachequip .equiplist .eqp > div").forEach { div ->
            val onclick = div.attr("onclick")
            val equipId = Regex("""set_mooglemail_item\((\d+)""").find(onclick)?.groupValues?.getOrNull(1)
                ?: Regex("""equips\.set\((\d+)""").find(div.attr("onmouseover"))?.groupValues?.getOrNull(1)
                ?: ""
            val rawText = div.text().trim()
            val isProtected = rawText.contains("🛡️") || onclick.contains("protected equipment", ignoreCase = true)
            val cleanName = rawText.removePrefix("🛡️").trim()
            if (cleanName.isNotBlank() && equipId.isNotBlank()) {
                attachableEquips += MailAttachableEquip(
                    equipId = equipId,
                    name = cleanName,
                    isProtected = isProtected,
                )
            }
        }

        return MoogleMailComposePage(
            isLoggedIn = true,
            mmToken = doc.selectFirst("#mailform input[name=mmtoken]")?.attr("value").orEmpty(),
            toName = doc.selectFirst("input[name=message_to_name]")?.attr("value").orEmpty(),
            subject = doc.selectFirst("input[name=message_subject]")?.attr("value").orEmpty(),
            body = doc.selectFirst("textarea[name=message_body]")?.text().orEmpty(),
            currentAttachments = currentAttachments,
            currentCod = currentCod,
            availableCredits = availableCredits,
            availableHath = availableHath,
            attachableItems = attachableItems,
            attachableEquips = attachableEquips,
            serverMessage = extractServerMessage(doc),
        )
    }

    private fun parseAttachListDivs(doc: Document, eqKeysById: Map<String, String>): List<MailAttachment> {
        val list = mutableListOf<MailAttachment>()
        doc.select("#mmail_attachlist > div").forEach { row ->
            val removeIdx = row.selectFirst("img[onclick*=remove_attachment]")
                ?.attr("onclick")
                ?.let { Regex("""remove_attachment\((\d+)\)""").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            val equipDiv = row.selectFirst("[onmouseover*=equips.set]")
            val text = row.selectFirst("div")?.text()?.trim().orEmpty().ifBlank { row.text().trim() }
            if (text.isBlank()) return@forEach

            if (equipDiv != null) {
                val eid = Regex("""equips\.set\((\d+)""").find(equipDiv.attr("onmouseover"))
                    ?.groupValues?.getOrNull(1)
                list += MailAttachment(
                    type = MailAttachmentType.EQUIPMENT,
                    name = equipDiv.text().trim().ifBlank { text },
                    count = 1L,
                    equipId = eid,
                    equipKey = eid?.let { eqKeysById[it] },
                    removeIndex = removeIdx,
                )
            } else {
                val m = Regex("""^([\d,]+)x?\s+(.+)$""").matchEntire(text)
                if (m != null) {
                    val count = m.groupValues[1].replace(",", "").toLongOrNull() ?: 1L
                    val name = m.groupValues[2].trim()
                    val type = when {
                        name.equals("Credits", ignoreCase = true) -> MailAttachmentType.CREDITS
                        name.equals("Hath", ignoreCase = true) -> MailAttachmentType.HATH
                        else -> MailAttachmentType.ITEM
                    }
                    list += MailAttachment(
                        type = type,
                        name = name,
                        count = count,
                        removeIndex = removeIdx,
                    )
                } else {
                    list += MailAttachment(
                        type = MailAttachmentType.ITEM,
                        name = text,
                        count = 1L,
                        removeIndex = removeIdx,
                    )
                }
            }
        }
        return list
    }

    private fun parseCodAmount(doc: Document, html: String): Long {
        val codText = doc.selectFirst("#mmail_currentcod")?.text().orEmpty()
        Regex("""Requested Payment on Delivery:\s*([\d,]+)\s*credits""", RegexOption.IGNORE_CASE)
            .find(codText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            ?.let { return it }
        Regex("""var\s+attach_cod\s*=\s*(\d+)""")
            .find(html)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?.let { return it }
        return 0L
    }

    /** Parse already-taken attachments from body lines ("Removed attachment: ..." & "CoD Paid: ..."). */
    private fun parseRemovedAttachmentsFromBody(body: String): Pair<List<MailAttachment>, Long> {
        val blocks = body.trim().split(Regex("""\r?\n\r?\n""")).asReversed()
        if (blocks.isEmpty()) return emptyList<MailAttachment>() to 0L

        val result = mutableListOf<MailAttachment>()
        var cod = 0L

        val lastLines = blocks[0].lines().map { it.trim() }.filter { it.isNotBlank() }
        val removedRx = Regex("""^Removed attachment:\s*(?:([\d,]+)x?\s+(.+)|(.+))$""")
        val allRemoved = lastLines.isNotEmpty() && lastLines.all { removedRx.matches(it) }
        if (allRemoved) {
            lastLines.forEach { line ->
                val m = removedRx.matchEntire(line) ?: return@forEach
                val eqOnly = m.groupValues[3].trim()
                if (eqOnly.isNotEmpty()) {
                    result += MailAttachment(
                        type = MailAttachmentType.EQUIPMENT,
                        name = eqOnly,
                        count = 1L,
                        isRemovedHistory = true,
                    )
                } else {
                    val count = m.groupValues[1].replace(",", "").toLongOrNull() ?: 1L
                    val name = m.groupValues[2].trim()
                    val type = when {
                        name.equals("Credits", ignoreCase = true) -> MailAttachmentType.CREDITS
                        name.equals("Hath", ignoreCase = true) -> MailAttachmentType.HATH
                        else -> MailAttachmentType.ITEM
                    }
                    result += MailAttachment(
                        type = type,
                        name = name,
                        count = count,
                        isRemovedHistory = true,
                    )
                }
            }
            if (blocks.size >= 2) {
                Regex("""CoD Paid:\s*([\d,]+)\s*Credits""", RegexOption.IGNORE_CASE)
                    .find(blocks[1])?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
                    ?.let { cod = it }
            }
            return result to cod
        }

        // Pre-0.85 fallback: "Attached item removed: ... (type=X id=Y, CoD was ZC)"
        val legacyRx = Regex("""^Attached item removed:\s*(?:([\d,]+)x?\s+(.+)|(.+))\s*\(type=([chie])\s+id=(\d+),\s*CoD was (\d+)C\)$""")
        lastLines.forEach { line ->
            val m = legacyRx.matchEntire(line) ?: return@forEach
            val t = m.groupValues[4]
            cod = m.groupValues[6].toLongOrNull() ?: cod
            if (t == "e") {
                result += MailAttachment(
                    type = MailAttachmentType.EQUIPMENT,
                    name = m.groupValues[3].trim(),
                    count = 1L,
                    equipId = m.groupValues[5],
                    isRemovedHistory = true,
                )
            } else {
                val count = m.groupValues[1].replace(",", "").toLongOrNull() ?: 1L
                val name = m.groupValues[2].trim()
                val type = when (t) {
                    "c" -> MailAttachmentType.CREDITS
                    "h" -> MailAttachmentType.HATH
                    else -> MailAttachmentType.ITEM
                }
                result += MailAttachment(
                    type = type,
                    name = name,
                    count = count,
                    isRemovedHistory = true,
                )
            }
        }
        return result to cod
    }

    private fun extractDynjsEqKeys(html: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        Regex(""""(\d+)"\s*:\s*\{[^{}]*"k"\s*:\s*"([a-f0-9]+)"""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .forEach { m ->
                map[m.groupValues[1]] = m.groupValues[2]
            }
        return map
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
        val grandPrizeMeta = buildList {
            eqBox?.children()?.forEach { child ->
                if (child.hasClass("ex") || child.hasClass("ep")) return@forEach
                val text = child.text().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
                if (text.isNotBlank()) add(text)
            }
        }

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
        val secondaryWinners = linkedMapOf<String, String>()
        var equipWinner: String? = null
        var coreWinner: String? = null
        val prizeRegex = Regex("""^(\d+(?:st|nd|rd|th)\s+Prize)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        val equipWinnerRegex = Regex("""^Equip\s+Winner\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        val coreWinnerRegex = Regex("""^Core\s+Winner\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        val plainWinnerRegex = Regex("""^Winner\s*:\s*(.+)$""", RegexOption.IGNORE_CASE)
        var lastPrizeRank: String? = null
        leftPane?.select("div")?.forEach { div ->
            val own = div.ownText().trim()
            if (own.isBlank()) return@forEach
            equipWinnerRegex.find(own)?.let { m ->
                equipWinner = m.groupValues[1].trim()
                lastPrizeRank = null
                return@forEach
            }
            coreWinnerRegex.find(own)?.let { m ->
                coreWinner = m.groupValues[1].trim()
                lastPrizeRank = null
                return@forEach
            }
            prizeRegex.find(own)?.let { m ->
                val rank = m.groupValues[1].trim()
                secondaryPrizes += rank to m.groupValues[2].trim()
                lastPrizeRank = rank
                return@forEach
            }
            plainWinnerRegex.find(own)?.let { m ->
                val rank = lastPrizeRank
                if (rank != null) {
                    secondaryWinners[rank] = m.groupValues[1].trim()
                }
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
        val canBuyTickets = doc.selectFirst("img[onclick*=submit_buy]") != null
        val canUseGoldenTicket = doc.selectFirst("img[onclick*=submit_glt]") != null
        val goldenTicketUsed = rightText.contains("already spent a Golden Lottery Ticket", ignoreCase = true)

        val drawTimerText = rightPane?.select("p")
            ?.firstOrNull { p ->
                val t = p.text()
                t.contains("Today's drawing", ignoreCase = true) ||
                    t.contains("ticket sale is closed", ignoreCase = true) ||
                    t.contains("lottery is closed", ignoreCase = true)
            }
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

        val lotteryIdRegex = Regex("""[?&]lottery=(\d+)""")
        val formAction = doc.selectFirst("#lotteryform")?.attr("action").orEmpty()
        val lotteryId = lotteryIdRegex.find(formAction)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: prevUrl?.let { lotteryIdRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull()?.plus(1) }

        return BazaarLotteryPage(
            isLoggedIn = true,
            isWeapon = isWeapon,
            lotteryId = lotteryId,
            postToken = postToken,
            headerTitle = headerTitle,
            grandPrizeName = grandPrizeName,
            grandPrizeMeta = grandPrizeMeta,
            grandPrizeStats = statGroups,
            secondaryPrizes = secondaryPrizes,
            equipWinner = equipWinner,
            coreWinner = coreWinner,
            secondaryWinners = secondaryWinners,
            gpBalance = gpBalance,
            ticketCost = ticketCost,
            ticketCostFormatted = ticketCostStr,
            ticketsHeld = ticketsHeld,
            totalTicketsSold = totalSold,
            totalTicketsSoldFormatted = totalSoldStr,
            goldenTicketStock = goldenStock,
            canBuyTickets = canBuyTickets,
            canUseGoldenTicket = canUseGoldenTicket,
            goldenTicketUsed = goldenTicketUsed,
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
        // 对齐 HV Utils get_message(doc)：优先逐段读取 #messagebox_inner > p 并以换行拼接，保留装备名与每条奖励行。
        val paragraphs = doc.select("#messagebox_inner > p")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        if (paragraphs.isNotEmpty()) return paragraphs.joinToString("\n")
        return doc.selectFirst("#messagebox_inner, #messagebox, .messagebox")
            ?.text()?.trim()?.takeIf { it.isNotBlank() }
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

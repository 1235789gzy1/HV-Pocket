package com.hv.pocket.feature.character.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parser for:
 * - `?s=Character&ss=eq` (equipped slots, sets, `#setform`, combat stats)
 * - `?s=Character&ss=eq&equip_slot=<n>` (candidate items, `#equipform`)
 * - `/equip/<id>/<key>` and inline `<div class="eq">` blocks from `dynjs_equip` / `dynjs_eqstore`
 */
@Singleton
class EquipmentParser @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Extract external `/dynjs/...` script URLs from an HV HTML page.
     * Live HV pages load `dynjs_equip` and `dynjs_eqstore` from external `<script src=".../dynjs/...">` tags.
     */
    fun extractDynJsUrls(
        html: String,
        baseUrl: String = DEFAULT_BASE_URL,
    ): List<String> {
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("script[src*=/dynjs/], script[src^=dynjs/]")
            .mapNotNull { el ->
                val resolved = el.absUrl("src").takeIf { it.isNotBlank() }
                    ?: el.attr("src").trim().takeIf { it.isNotBlank() }?.let { raw ->
                        when {
                            raw.startsWith("http://", ignoreCase = true) ||
                                raw.startsWith("https://", ignoreCase = true) -> raw
                            raw.startsWith("//") -> "https:$raw"
                            raw.startsWith("/") -> baseUrl.trimEnd('/') + raw
                            else -> baseUrl.trimEnd('/') + "/" + raw
                        }
                    }
                resolved
            }
            .distinct()
    }

    fun parseEquipmentPage(
        html: String,
        extraDynMap: Map<Long, DynEquipData> = emptyMap(),
    ): CharacterEquipmentPage {
        val doc = Jsoup.parse(html)
        if (isLoginPage(doc, html)) {
            return CharacterEquipmentPage(isLoggedIn = false)
        }

        val dynMap = parseDynEquipMap(html) + extraDynMap

        // Parse #setform hidden inputs
        val setFormInputs = linkedMapOf<String, String>()
        doc.selectFirst("#setform")?.select("input[name]")?.forEach { input ->
            setFormInputs[input.attr("name")] = input.attr("value")
        }

        // Parse Equipment Sets from #eqsl
        val sets = mutableListOf<EquipmentSetTab>()
        var activeSet = 1
        doc.select("#eqsl img").forEach { img ->
            val src = img.attr("src")
            val match = SET_IMG_REGEX.find(src)
            if (match != null) {
                val num = match.groupValues[1].toIntOrNull() ?: return@forEach
                val isOn = match.groupValues[2].equals("on", ignoreCase = true)
                sets += EquipmentSetTab(setNumber = num, isActive = isOn)
                if (isOn) activeSet = num
            }
        }
        if (sets.isEmpty()) {
            val fromForm = setFormInputs["equip_set"]?.toIntOrNull()
            if (fromForm != null) activeSet = fromForm
        }

        // Parse 7 slots from #eqsb .eqb
        val slots = mutableListOf<EquipmentSlotItem>()
        doc.select("#eqsb .eqb").forEachIndexed { idx, eqb ->
            val isUnavailable = eqb.hasClass("eqdisabled")
            val onclick = eqb.attr("onclick")
            val clickUrl = URL_IN_ONCLICK_REGEX.find(onclick)?.groupValues?.get(1)
            val slotId = clickUrl?.let { EQUIP_SLOT_PARAM_REGEX.find(it)?.groupValues?.get(1)?.toIntOrNull() }
                ?: DEFAULT_SLOT_IDS.getOrElse(idx) { idx + 1 }

            val slotName = eqb.selectFirst(".fc4 div, .fc4")?.text()?.trim()
                ?: DEFAULT_SLOT_NAMES.getOrElse(idx) { "Slot $slotId" }

            val itemDiv = eqb.children().getOrNull(1)
            val itemName = itemDiv?.text()?.trim().orEmpty()
            val isEmpty = itemDiv?.hasClass("eqempty") == true && !isUnavailable
            val hoverAttr = itemDiv?.attr("onmouseover").orEmpty()
            val equipId = EQUIPS_SET_REGEX.find(hoverAttr)?.groupValues?.get(1)?.toLongOrNull()

            val dyn = equipId?.let { dynMap[it] }
            val quality = when {
                isUnavailable || isEmpty -> EquipmentQuality.UNKNOWN
                dyn != null && dyn.qualityGrade > 0 -> EquipmentQuality.fromGrade(dyn.qualityGrade)
                else -> EquipmentQuality.fromName(itemName)
            }
            val inlineDetail = dyn?.detailHtml?.takeIf { it.isNotBlank() }?.let { detailHtml ->
                parseDetailFragment(
                    detailHtml = detailHtml,
                    equipId = equipId,
                    equipKey = dyn.key,
                    name = dyn.title.ifBlank { itemName },
                    quality = quality,
                )
            }

            slots += EquipmentSlotItem(
                slotId = slotId,
                slotName = slotName,
                itemName = itemName.ifBlank { "(empty)" },
                equipId = equipId,
                equipKey = dyn?.key,
                quality = quality,
                isUnavailable = isUnavailable,
                isEmpty = isEmpty,
                clickUrl = clickUrl,
                inlineDetail = inlineDetail,
            )
        }

        // Parse right-pane combat stats (#stats_scrollable)
        val statSections = mutableListOf<CharacterStatSection>()
        doc.selectFirst("#stats_scrollable")?.let { scrollable ->
            var currentTitle = ""
            scrollable.children().forEach { child ->
                if (child.hasClass("spc")) {
                    currentTitle = child.text().trim()
                } else if (child.tagName().equals("table", ignoreCase = true) && currentTitle.isNotBlank()) {
                    val rows = child.select("tr").mapNotNull { tr ->
                        val tds = tr.select("td")
                        if (tds.size >= 2) {
                            tds[1].text().trim() to tds[0].text().trim()
                        } else null
                    }
                    if (rows.isNotEmpty()) {
                        statSections += CharacterStatSection(title = currentTitle, rows = rows)
                    }
                }
            }
        }

        val message = doc.selectFirst("#messagebox_outer, #messagebox")?.text()?.trim()?.takeIf { it.isNotBlank() }

        return CharacterEquipmentPage(
            isLoggedIn = true,
            sets = sets,
            activeSet = activeSet,
            setFormHiddenInputs = setFormInputs,
            slots = slots,
            statSections = statSections,
            message = message,
        )
    }

    fun parseSlotSelectionPage(
        html: String,
        requestedSlotId: Int,
        extraDynMap: Map<Long, DynEquipData> = emptyMap(),
    ): EquipSlotSelectionPage {
        val doc = Jsoup.parse(html)
        if (isLoginPage(doc, html)) {
            return EquipSlotSelectionPage(isLoggedIn = false, slotId = requestedSlotId)
        }

        val dynMap = parseDynEquipMap(html) + extraDynMap
        val form = doc.selectFirst("#equipform")
        val formAction = form?.attr("action")?.takeIf { it.isNotBlank() }
            ?: "https://hentaiverse.org/?s=Character&ss=eq"
        val hiddenInputs = linkedMapOf<String, String>()
        form?.select("input[type=hidden][name]")?.forEach { input ->
            hiddenInputs[input.attr("name")] = input.attr("value")
        }
        val slotId = hiddenInputs["equip_slot"]?.toIntOrNull() ?: requestedSlotId

        val slotHeader = doc.selectFirst("#equipselect_left .eqb")
        val slotName = slotHeader?.selectFirst(".fc4 div, .fc4")?.text()?.trim().orEmpty()
        val currentItemName = slotHeader?.children()?.getOrNull(1)?.text()?.trim().orEmpty()
        val canUnequip = form?.selectFirst("button[value=unequip]:not([disabled])") != null

        val currentDetail = doc.selectFirst("#equipcompare .eq")?.let { eqEl ->
            parseEqElement(
                eqEl = eqEl,
                equipId = null,
                equipKey = null,
                name = currentItemName,
                quality = EquipmentQuality.fromName(currentItemName),
            )
        }

        val candidates = mutableListOf<CandidateEquipItem>()
        var currentGroup = ""
        doc.select("#equiplist tr").forEach { tr ->
            if (tr.hasClass("eqtplabel")) {
                currentGroup = tr.text().trim()
                return@forEach
            }
            if (tr.hasClass("eqselall") || tr.select("th").isNotEmpty()) return@forEach

            val equipId = extractEquipIdFromRow(tr) ?: return@forEach
            val labelEl = tr.selectFirst("label") ?: tr.selectFirst("td") ?: return@forEach
            val rawText = labelEl.text().trim()
            val flags = parseStatusIcons(rawText)
            val cleanName = stripStatusIcons(rawText)
            val dyn = dynMap[equipId]
            val finalName = dyn?.title?.takeIf { it.isNotBlank() } ?: cleanName
            val quality = if (dyn != null && dyn.qualityGrade > 0) {
                EquipmentQuality.fromGrade(dyn.qualityGrade)
            } else {
                EquipmentQuality.fromName(finalName)
            }
            val inlineDetail = dyn?.detailHtml?.takeIf { it.isNotBlank() }?.let { detailHtml ->
                parseDetailFragment(
                    detailHtml = detailHtml,
                    equipId = equipId,
                    equipKey = dyn.key,
                    name = finalName,
                    quality = quality,
                )
            }

            candidates += CandidateEquipItem(
                equipId = equipId,
                equipKey = dyn?.key,
                name = finalName,
                groupLabel = currentGroup,
                quality = quality,
                isEquipped = flags.equipped,
                isLocked = flags.locked,
                isProtected = flags.protected,
                isPinned = flags.pinned,
                isStored = flags.stored,
                inlineDetail = inlineDetail,
            )
        }

        return EquipSlotSelectionPage(
            isLoggedIn = true,
            slotId = slotId,
            slotName = slotName,
            currentItemName = currentItemName,
            currentDetail = currentDetail,
            formAction = formAction,
            hiddenInputs = hiddenInputs,
            canUnequip = canUnequip,
            candidates = candidates,
        )
    }

    /** Parse `/equip/<id>/<key>` full HTML page. */
    fun parseEquipDetailPage(
        html: String,
        equipId: Long? = null,
        equipKey: String? = null,
    ): EquipmentDetail {
        val doc = Jsoup.parse(html)
        val showEquip = doc.selectFirst(".showequip") ?: doc.body()
        // 仅在首个子块（装备标题栏）内查找标题与改造链接：
        // 当装备归属商店或其他玩家时，标题栏不是 <a>，若全树 selectFirst("a") 会误抓底部归属栏的玩家名链接！
        val headerEl = showEquip.children().firstOrNull()
        val titleLink = headerEl?.selectFirst("a")
        val name = titleLink?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: headerEl?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("#equip_extended")?.previousElementSibling()?.text()?.trim().orEmpty()

        val modifyUrl = titleLink?.attr("onclick")?.let { onclick ->
            MODIFY_URL_REGEX.find(onclick)?.groupValues?.get(1)
        } ?: titleLink?.attr("href")?.takeIf { it.contains("screen=modify") }

        val eqEl = showEquip.selectFirst(".eq")
        val parsed = if (eqEl != null) {
            parseEqElement(
                eqEl = eqEl,
                equipId = equipId,
                equipKey = equipKey,
                name = name,
                quality = EquipmentQuality.fromName(name),
            )
        } else {
            EquipmentDetail(
                equipId = equipId,
                equipKey = equipKey,
                name = name,
                quality = EquipmentQuality.fromName(name),
            )
        }

        val footerEl = showEquip.children().lastOrNull()
            ?.takeIf { it.selectFirst(".eq") == null && it != showEquip.children().firstOrNull() }
        val footerText = footerEl?.let { el ->
            val paragraphs = el.select("p").map { it.text().trim() }.filter { it.isNotBlank() }
            if (paragraphs.size > 1) paragraphs.joinToString("\n")
            else el.text().trim().takeIf { it.isNotBlank() }
        }

        return parsed.copy(
            ownerOrDropInfo = footerText,
            modifyUrl = modifyUrl,
        )
    }

    /** Parse an inline `<div class="eq">...</div>` HTML snippet (e.g., from `dynjs_equip[id].d`). */
    fun parseDetailFragment(
        detailHtml: String,
        equipId: Long? = null,
        equipKey: String? = null,
        name: String = "",
        quality: EquipmentQuality = EquipmentQuality.fromName(name),
    ): EquipmentDetail {
        val doc = Jsoup.parseBodyFragment(detailHtml)
        val eqEl = doc.selectFirst(".eq") ?: doc.body()
        return parseEqElement(eqEl, equipId, equipKey, name, quality)
    }

    fun parseEqElement(
        eqEl: Element,
        equipId: Long?,
        equipKey: String?,
        name: String,
        quality: EquipmentQuality,
    ): EquipmentDetail {
        // .eqt -> "Staff    Tier 25 / 25 / 25    Soulbound" or "Cloth Armor    Level 500    Tradeable"
        val eqtEl = eqEl.selectFirst(".eqt")
        val eqtText = eqtEl?.wholeText()?.replace('\u00A0', ' ')?.trim().orEmpty()
        val eqtParts = eqtText.split(MULTI_SPACE_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        val category = eqtParts.getOrNull(0).orEmpty()
        val levelOrTier = eqtParts.getOrNull(1).orEmpty()
        val tradeStatus = eqtParts.getOrNull(2)
            ?: eqtEl?.selectFirst("span")?.text()?.trim().orEmpty()

        // .eqr -> "Condition: 102%    Energy: 102%"
        val eqrSpans = eqEl.select(".eqr > span").map { it.text().trim() }.filter { it.isNotEmpty() }
        val condition = eqrSpans.firstOrNull { it.startsWith("Condition", ignoreCase = true) }
            ?: eqrSpans.getOrNull(0)
        val energy = eqrSpans.firstOrNull { it.startsWith("Energy", ignoreCase = true) }
            ?: eqrSpans.getOrNull(1)

        // .eqc -> "Burden: 5.1    Interference: None"
        val eqcText = eqEl.selectFirst(".eqc")?.wholeText()?.replace('\u00A0', ' ')?.trim().orEmpty()
        val eqcParts = eqcText.split(MULTI_SPACE_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        val burden = eqcParts.firstOrNull { it.contains("Burden", ignoreCase = true) }
        val interference = eqcParts.firstOrNull { it.contains("Interference", ignoreCase = true) }

        // Direct highlight divs (no class: e.g. Ether Tap, +1977 Crushing Damage, Wind Strike (50%))
        val highlights = mutableListOf<String>()
        val combatStats = mutableListOf<EquipStatEntry>()
        val statGroups = mutableListOf<EquipStatGroup>()

        eqEl.children().forEach { child ->
            when {
                child.hasClass("eqt") || child.hasClass("eqr") || child.hasClass("eqc") -> Unit
                child.hasClass("ex") -> {
                    child.children().forEach { statDiv ->
                        parseStatEntry(statDiv)?.let { combatStats += it }
                    }
                }
                child.hasClass("ep") -> {
                    val children = child.children()
                    if (children.isNotEmpty()) {
                        val groupTitle = children.first()?.text()?.trim().orEmpty()
                        val entries = children.drop(1).mapNotNull { parseStatEntry(it) }
                        if (groupTitle.isNotEmpty() || entries.isNotEmpty()) {
                            statGroups += EquipStatGroup(title = groupTitle, entries = entries)
                        }
                    }
                }
                else -> {
                    val text = child.text().replace('\u00A0', ' ').trim()
                    if (text.isNotEmpty()) {
                        val base = child.attr("title").takeIf { it.isNotBlank() }
                        highlights += if (base != null) "$text ($base)" else text
                    }
                }
            }
        }

        return EquipmentDetail(
            equipId = equipId,
            equipKey = equipKey,
            name = name,
            quality = quality,
            category = category,
            levelOrTier = levelOrTier,
            tradeStatus = tradeStatus,
            condition = condition,
            energy = energy,
            burden = burden,
            interference = interference,
            highlights = highlights,
            combatStats = combatStats,
            statGroups = statGroups,
        )
    }

    private fun parseStatEntry(div: Element): EquipStatEntry? {
        val baseRoll = div.attr("title").takeIf { it.isNotBlank() }
        val subDivs = div.children()
        if (subDivs.size >= 2) {
            val label = subDivs[0].text().trim()
            val value = subDivs.drop(1).joinToString("") { it.text().trim() }.trim()
            if (label.isNotEmpty() || value.isNotEmpty()) {
                return EquipStatEntry(label = label, value = value, baseRoll = baseRoll)
            }
        }
        val text = div.text().trim()
        if (text.isEmpty()) return null
        return EquipStatEntry(label = text, value = "", baseRoll = baseRoll)
    }

    /**
     * Extract inline `dynjs_equip` and `dynjs_eqstore` JS JSON maps from any HV page HTML.
     */
    fun parseDynEquipMap(html: String): Map<Long, DynEquipData> {
        val result = linkedMapOf<Long, DynEquipData>()
        for (varName in listOf("dynjs_equip", "dynjs_eqstore")) {
            val rawJson = extractJsJsonObject(html, varName) ?: continue
            val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: continue
            root.forEach { (idStr, elem) ->
                val id = idStr.toLongOrNull() ?: return@forEach
                val obj = elem as? JsonObject ?: return@forEach
                val title = (obj["t"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val key = (obj["k"] as? JsonPrimitive)?.contentOrNull
                val detailHtml = (obj["d"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val q = (obj["q"] as? JsonPrimitive)?.intOrNull ?: 0
                val s = (obj["s"] as? JsonPrimitive)?.let { it.booleanOrNull ?: (it.intOrNull == 1) } ?: false
                val note = (obj["n"] as? JsonPrimitive)?.contentOrNull
                result[id] = DynEquipData(
                    equipId = id,
                    title = title,
                    key = key,
                    detailHtml = detailHtml,
                    qualityGrade = q,
                    isSoulbound = s,
                    customNote = note,
                )
            }
        }
        return result
    }

    /**
     * Brace-balanced extraction of a JS object literal assigned to [varName],
     * e.g. `var dynjs_equip = { ... };` or `dynjs_eqstore = { ... };`.
     */
    fun extractJsJsonObject(html: String, varName: String): String? {
        val regex = Regex("""\b${Regex.escape(varName)}\s*=\s*\{""")
        val match = regex.find(html) ?: return null
        val startIdx = match.range.last // index of '{'
        var depth = 0
        var inString = false
        var escape = false
        var quoteChar = '"'
        for (i in startIdx until html.length) {
            val ch = html[i]
            if (inString) {
                if (escape) {
                    escape = false
                } else if (ch == '\\') {
                    escape = true
                } else if (ch == quoteChar) {
                    inString = false
                }
            } else {
                when (ch) {
                    '"', '\'' -> {
                        inString = true
                        quoteChar = ch
                    }
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    internal data class StatusFlags(
        val equipped: Boolean = false,
        val locked: Boolean = false,
        val protected: Boolean = false,
        val pinned: Boolean = false,
        val stored: Boolean = false,
    )

    internal fun parseStatusIcons(text: String): StatusFlags = StatusFlags(
        equipped = text.contains("🗡"),
        locked = text.contains("🔒"),
        protected = text.contains("🛡"),
        pinned = text.contains("📌"),
        stored = text.contains("📦"),
    )

    internal fun stripStatusIcons(text: String): String =
        text.replace(STATUS_ICON_REGEX, "").replace(MULTI_SPACE_REGEX, " ").trim()

    internal fun extractEquipIdFromRow(tr: Element): Long? {
        tr.selectFirst("input[name='eqids[]'], input[name=eqids[]]")?.attr("value")?.toLongOrNull()?.let { return it }
        tr.selectFirst("input[id^=e]")?.attr("id")?.removePrefix("e")?.toLongOrNull()?.let { return it }
        val hover = tr.attr("onmouseover")
        HOVER_EQUIP_REGEX.find(hover)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
        val click = tr.attr("onclick")
        SELECT_EQUIP_REGEX.find(click)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
        return null
    }

    private fun isLoginPage(doc: Document, html: String): Boolean {
        if (doc.selectFirst("form[action*=login], input[name=UserName], input[name=PassWord]") != null) {
            return true
        }
        return html.contains("You are not logged in", ignoreCase = true)
    }

    companion object {
        private const val DEFAULT_BASE_URL = "https://hentaiverse.org/"
        private val SET_IMG_REGEX = Regex("""set(\d+)_(on|off)\.png""", RegexOption.IGNORE_CASE)
        private val URL_IN_ONCLICK_REGEX = Regex("""document\.location\s*=\s*['"]([^'"]+)['"]""")
        private val EQUIP_SLOT_PARAM_REGEX = Regex("""equip_slot=(\d+)""")
        private val EQUIPS_SET_REGEX = Regex("""equips\.set\(\s*(\d+)""")
        private val HOVER_EQUIP_REGEX = Regex("""hover_equip\(\s*(\d+)""")
        private val SELECT_EQUIP_REGEX = Regex("""select_equip\(\s*(\d+)""")
        private val MODIFY_URL_REGEX = Regex("""window\.opener\.location\s*=\s*[`'"]([^`'"]+)[`'"]""")
        private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")
        private val STATUS_ICON_REGEX = Regex("""[📌🛡️🔒📦🗡️\uFE0F]""")

        private val DEFAULT_SLOT_IDS = listOf(1, 2, 13, 11, 14, 12, 15)
        private val DEFAULT_SLOT_NAMES = listOf("Main Hand", "Off Hand", "Helmet", "Body", "Hands", "Legs", "Feet")
    }
}

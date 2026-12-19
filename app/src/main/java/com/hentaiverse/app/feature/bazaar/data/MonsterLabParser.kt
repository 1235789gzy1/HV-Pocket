package com.hentaiverse.app.feature.bazaar.data

import org.jsoup.Jsoup
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class ParsedMonsterLabPage(
    val isLoggedIn: Boolean,
    val utcDate: String,
    val giftBatches: List<MonsterGiftBatch>,
    val popupHash: String?,
    val extraPopupMessages: List<String>,
    val monsters: List<MonsterSlotInfo>,
    val hasSlotList: Boolean,
    val feedCost: MonsterFeedCost?,
    val unlockSlotCost: Int?,
    val unlockSlotStock: Int?,
    val feedAllFieldName: String = "food_action",
    val unlockSlotFieldName: String = "unlock_slot",
    val canFeedAll: Boolean = false,
    val canDrugAll: Boolean = false,
    val canUnlockSlot: Boolean = false,
)

/**
 * Parses HTML from https://hentaiverse.org/?s=Bazaar&ss=ml.
 *
 * Selectors verified against HV Utils userscript:
 * - Gift popup: `#messagebox_outer` -> `#messagebox_inner > p`
 *   - `^(.+) brought you (?:a gift|some gifts)!$`
 *   - `^Received (\d+)x (.+)$`
 * - Monster list: `#slot_pane > div`
 *   - children[0]: slot index
 *   - children[1]: monster name
 *   - children[2]: PL / Level text (e.g. "Lvl 822" or "PL: 822")
 *   - children[3]: monster class
 *   - children[4]: hunger bar (`style="width: XXpx"` -> * 200 = 0..24000, max 120px)
 *   - children[5]: morale bar (`style="width: XXpx"` -> * 200 = 0..24000, max 120px)
 *   - Empty slot: `onclick` contains `&create=new`
 */
@Singleton
class MonsterLabParser @Inject constructor() {

    private val giftHeaderRegex = Regex("""^(.+?) brought you (?:a gift|some gifts)!$""")
    private val giftItemRegex = Regex("""^Received (\d+)x (.+)$""")
    private val widthPxRegex = Regex("""width\s*:\s*(\d+(?:\.\d+)?)\s*px""", RegexOption.IGNORE_CASE)
    private val numberRegex = Regex("""(\d+)""")
    private val slotParamRegex = Regex("""(?:[?&]|&amp;)slot=(\d+)(?![\w])""", RegexOption.IGNORE_CASE)
    private val slotLabelRegex = Regex("""^#?\s*(\d+)\.?$""")
    private val createSlotRegex = Regex("""(?:[?&]|&amp;)create=new\b""", RegexOption.IGNORE_CASE)
    private val locationUrlRegex = Regex("""(?:document\.location|location\.href)\s*=\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val selectClassRegex = Regex("""select_class\(\s*['"]?([^'")\s]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val selectPatkRegex = Regex("""(?:select_patk|create_monster)\(\s*['"]?([^'")\s]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val crystalUpgradeRegex = Regex("""do_crystal_upgrade\(\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val chaosUpgradeRegex = Regex("""do_chaos_upgrade\(\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val costInTooltipRegex = Regex("""Cost:\s*([\d,]+)""", RegexOption.IGNORE_CASE)
    private val stockInTooltipRegex = Regex("""Stock:\s*([\d,]+)""", RegexOption.IGNORE_CASE)
    private val unlockPlTooltipRegex = Regex("""powerlevel\s+(\d+)""", RegexOption.IGNORE_CASE)
    private val monsterImgSlugRegex = Regex("""/([^/]+)\.(?:png|jpg|jpeg|gif|webp)$""", RegexOption.IGNORE_CASE)

    companion object {
        /** HV 怪物实验室饥饿度/心情进度条满格宽度（hungerbar.png / moralebar.png 内槽 64..183px） */
        const val MAX_BAR_WIDTH_PX = 120f
        /** HV Utils 公式：每 1px 对应 200 点（120px * 200 = 24000 满值） */
        const val POINTS_PER_BAR_PX = 200
        const val MAX_STAT_POINTS = 24_000

        val DEFAULT_PATK_OPTIONS = listOf(
            MonsterCreatePatkOption(value = "prcg", label = "Piercing"),
            MonsterCreatePatkOption(value = "slsh", label = "Slashing"),
            MonsterCreatePatkOption(value = "crsh", label = "Crushing"),
        )

        val KNOWN_MATERIALS = listOf(
            "Low-Grade Cloth", "Mid-Grade Cloth", "High-Grade Cloth",
            "Low-Grade Leather", "Mid-Grade Leather", "High-Grade Leather",
            "Low-Grade Metals", "Mid-Grade Metals", "High-Grade Metals",
            "Low-Grade Wood", "Mid-Grade Wood", "High-Grade Wood",
            "Crystallized Phazon", "Shade Fragment", "Repurposed Actuator", "Defense Matrix Modulator",
            "Binding of Slaughter", "Binding of Balance", "Binding of Isaac", "Binding of Destruction",
            "Binding of Focus", "Binding of Friendship", "Binding of Protection", "Binding of Warding",
            "Binding of the Fleet", "Binding of the Barrier", "Binding of the Nimble", "Binding of Negation",
            "Binding of the Elementalist", "Binding of the Heaven-sent", "Binding of the Demon-fiend", "Binding of the Curse-weaver",
            "Binding of the Earth-walker", "Binding of Surtr", "Binding of Niflheim", "Binding of Mjolnir",
            "Binding of Freyr", "Binding of Heimdall", "Binding of Fenrir", "Binding of Dampening",
            "Binding of Stoneskin", "Binding of Deflection", "Binding of the Ox", "Binding of the Raccoon",
            "Binding of the Cheetah", "Binding of the Turtle", "Binding of the Fox", "Binding of the Owl",
            "World Seed",
        )
    }

    fun parse(html: String, nowMillis: Long = System.currentTimeMillis()): ParsedMonsterLabPage {
        val doc = Jsoup.parse(html, "https://hentaiverse.org/?s=Bazaar&ss=ml")
        val slotPane = doc.getElementById("slot_pane")
        val isLoggedIn = doc.getElementById("navbar") != null || slotPane != null

        val utcDate = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

        // 1. Parse #messagebox_inner > p for Monster Lab daily gift logs
        val popupParagraphs = doc.select("#messagebox_inner > p")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }

        val giftBatches = mutableListOf<MonsterGiftBatch>()
        val extraMessages = mutableListOf<String>()
        var currentMonster: String? = null
        var currentItems = linkedMapOf<String, Int>()

        fun flushBatch() {
            val mob = currentMonster
            if (mob != null && currentItems.isNotEmpty()) {
                giftBatches.add(MonsterGiftBatch(monsterName = mob, items = currentItems.toMap()))
            }
            currentMonster = null
            currentItems = linkedMapOf()
        }

        popupParagraphs.forEach { msg ->
            val headerMatch = giftHeaderRegex.find(msg)
            val itemMatch = giftItemRegex.find(msg)
            when {
                headerMatch != null -> {
                    flushBatch()
                    currentMonster = headerMatch.groupValues[1].trim()
                }
                itemMatch != null && currentMonster != null -> {
                    val count = itemMatch.groupValues[1].toIntOrNull() ?: 0
                    val itemName = itemMatch.groupValues[2].trim()
                    if (count > 0) {
                        currentItems[itemName] = (currentItems[itemName] ?: 0) + count
                    }
                }
                else -> extraMessages.add(msg)
            }
        }
        flushBatch()

        val popupHash = if (giftBatches.isNotEmpty()) {
            val rawPayload = "$utcDate|" + popupParagraphs.joinToString("\n")
            sha256(rawPayload)
        } else null

        // 对齐 HV Utils：列表只包含服务器已解锁并返回的槽位，不以行数当作上限。
        val monsters = slotPane?.children().orEmpty().filter { it.normalName() == "div" }.mapNotNull { row ->
            val children = row.children()
            val nameText = children.getOrNull(1)?.text().orEmpty()
            val links = sequenceOf(row.attr("onclick")) + row.select("[href], [onclick]").asSequence()
                .flatMap { sequenceOf(it.attr("href"), it.attr("onclick")) }
            val actions = links.filter(String::isNotBlank).toList()
            val isEmpty = actions.any(createSlotRegex::containsMatchIn) ||
                nameText.startsWith("Empty Slot", ignoreCase = true) && (children.size < 6 || children.getOrNull(2)?.text().isNullOrBlank())
            if (!isEmpty && children.size < 6) return@mapNotNull null

            val slotNum = actions.firstNotNullOfOrNull { action ->
                slotParamRegex.find(action)?.groupValues?.get(1)?.toIntOrNull()
            } ?: children.firstOrNull()?.text()?.let { label ->
                slotLabelRegex.matchEntire(label)?.groupValues?.get(1)?.toIntOrNull()
            }
            if (slotNum == null || slotNum <= 0) return@mapNotNull null

            if (isEmpty) {
                val createUrl = actions.firstNotNullOfOrNull { action ->
                    if (createSlotRegex.containsMatchIn(action)) extractUrlFromAction(action) else null
                }
                MonsterSlotInfo(
                    slot = slotNum,
                    name = "Empty Slot",
                    powerLevel = 0,
                    monsterClass = "—",
                    morale = 0,
                    moralePercent = 0,
                    hunger = 0,
                    hungerPercent = 0,
                    isEmpty = true,
                    createUrl = createUrl,
                )
            } else {
                val name = children.getOrNull(1)?.text()?.trim().orEmpty().ifBlank { "Slot $slotNum" }
                val plText = children.getOrNull(2)?.text()?.trim().orEmpty()
                val pl = numberRegex.find(plText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val monsterClass = children.getOrNull(3)?.text()?.trim().orEmpty().ifBlank { "—" }

                // 对齐 HV Utils：children[4] = 饥饿度(hunger)，children[5] = 心情(morale)
                val hungerPx = extractBarWidthPx(children.getOrNull(4))
                val moralePx = extractBarWidthPx(children.getOrNull(5))
                // 满值 120px = 24000 点（width * 200，与 HV DOM 及 HV Utils 一致）
                val hunger = (hungerPx * POINTS_PER_BAR_PX).toInt().coerceIn(0, MAX_STAT_POINTS)
                val morale = (moralePx * POINTS_PER_BAR_PX).toInt().coerceIn(0, MAX_STAT_POINTS)

                MonsterSlotInfo(
                    slot = slotNum,
                    name = name,
                    powerLevel = pl,
                    monsterClass = monsterClass,
                    morale = morale,
                    moralePercent = hungerOrMoraleToPct(moralePx),
                    hunger = hunger,
                    hungerPercent = hungerOrMoraleToPct(hungerPx),
                    isEmpty = false,
                )
            }
        }.sortedBy { it.isEmpty }.distinctBy { it.slot }.sortedBy { it.slot }

        // 有实际行但一条都没识别时，不用异常响应覆盖缓存。
        val hasSlotList = slotPane != null && (monsters.isNotEmpty() || slotPane.childrenSize() == 0)

        // 3. Parse #monster_actions texts (feed requirement & slot unlock info)
        val actionText = doc.select("#monster_actions").text()
        fun quantity(pattern: String): Int? = Regex(pattern, RegexOption.IGNORE_CASE)
            .find(actionText)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
        val cuisine = quantity("""([\d,]+)\s*x\s*Monster Cuisine\b""")
        val chow = quantity("""([\d,]+)\s*x\s*Monster Chow\b""")
        val happyPills = quantity("""([\d,]+)\s*x\s*Happy Pills?\b""") ?: 0
        val unlockCost = quantity("""Cost:\s*([\d,]+)\s+Chaos Tokens?""")
        val unlockStock = quantity("""Stock:\s*([\d,]+)""")

        val actionsHtml = doc.select("#monster_actions").outerHtml()
        val canFeedAll = actionsHtml.contains("do_feed_all('food')", ignoreCase = true) ||
            actionsHtml.contains("do_feed_all(\"food\")", ignoreCase = true)
        val canDrugAll = actionsHtml.contains("do_feed_all('drugs')", ignoreCase = true) ||
            actionsHtml.contains("do_feed_all(\"drugs\")", ignoreCase = true)
        val canUnlockSlot = doc.selectFirst("#monster_actions [onclick*=unlock]") != null ||
            (unlockCost != null && unlockStock != null && unlockStock >= unlockCost)

        val formInputs = doc.select("form input[name]").map { it.attr("name") }
        val feedAllFieldName = formInputs.firstOrNull {
            it.contains("food", ignoreCase = true) || it.contains("feed", ignoreCase = true)
        } ?: "food_action"
        val unlockSlotFieldName = formInputs.firstOrNull {
            it.contains("unlock", ignoreCase = true)
        } ?: "unlock_slot"

        return ParsedMonsterLabPage(
            isLoggedIn = isLoggedIn,
            utcDate = utcDate,
            giftBatches = giftBatches,
            popupHash = popupHash,
            extraPopupMessages = extraMessages,
            monsters = monsters,
            hasSlotList = hasSlotList,
            feedCost = if (cuisine != null || chow != null || happyPills > 0) {
                MonsterFeedCost(cuisine ?: 0, chow ?: 0, happyPills)
            } else null,
            unlockSlotCost = unlockCost,
            unlockSlotStock = unlockStock,
            feedAllFieldName = feedAllFieldName,
            unlockSlotFieldName = unlockSlotFieldName,
            canFeedAll = canFeedAll,
            canDrugAll = canDrugAll,
            canUnlockSlot = canUnlockSlot,
        )
    }

    /**
     * Parses HTML from https://hentaiverse.org/?s=Bazaar&ss=ml&create=new.
     *
     * Verified against live capture:
     * - `#monstercreate_left` contains `<img src="/y/monster/<slug>.png" onclick="select_class(<id>)">`
     * - `#monstercreate_right` -> `#monstercreate_info` contains instructions / notes
     * - `#create_form` has hidden inputs `selected_class` and `selected_patk` (no name input on initial creation;
     *   naming unlocks at PL 25, though any text input inside `#create_form` is detected dynamically)
     */
    fun parseCreatePage(html: String): ParsedMonsterCreatePage {
        val doc = Jsoup.parse(html, "https://hentaiverse.org/?s=Bazaar&ss=ml&create=new")
        val createForm = doc.getElementById("create_form")
            ?: doc.selectFirst("form:has(input[name=selected_class])")
        val isLoggedIn = doc.getElementById("navbar") != null ||
            doc.getElementById("monster_outer") != null ||
            createForm != null

        val formAction = createForm?.attr("action")?.trim().orEmpty()
        val hiddenFields = linkedMapOf<String, String>()
        createForm?.select("input[type=hidden]")?.forEach { input ->
            val fieldName = input.attr("name").trim()
            if (fieldName.isNotEmpty()) {
                hiddenFields[fieldName] = input.attr("value")
            }
        }

        val nameFieldName = createForm
            ?.selectFirst("input[type=text][name], input:not([type])[name]")
            ?.attr("name")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val classOptions = mutableListOf<MonsterCreateClassOption>()
        val seenClassIds = hashSetOf<String>()
        doc.select("#monstercreate_left img[onclick]").forEach { img ->
            val onclick = img.attr("onclick")
            val classId = selectClassRegex.find(onclick)?.groupValues?.get(1)?.trim()
                ?: return@forEach
            if (!seenClassIds.add(classId)) return@forEach

            val src = img.attr("src").trim().takeIf { it.isNotEmpty() }
            val slug = src?.let { monsterImgSlugRegex.find(it)?.groupValues?.get(1)?.lowercase() }
                ?: img.attr("alt").trim().lowercase().takeIf { it.isNotEmpty() }
                ?: "class_$classId"
            val displayName = slug.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase() else ch.toString()
            }
            classOptions.add(
                MonsterCreateClassOption(
                    id = classId,
                    key = slug,
                    name = displayName,
                    imagePath = src,
                ),
            )
        }

        if (classOptions.isEmpty()) {
            doc.select("select[name=selected_class] option").forEach { option ->
                val classId = option.attr("value").trim()
                val label = option.text().trim()
                if (classId.isNotEmpty() && seenClassIds.add(classId)) {
                    classOptions.add(
                        MonsterCreateClassOption(
                            id = classId,
                            key = label.lowercase().ifBlank { "class_$classId" },
                            name = label.ifBlank { classId },
                        ),
                    )
                }
            }
        }

        val parsedPatks = mutableListOf<MonsterCreatePatkOption>()
        val seenPatks = hashSetOf<String>()
        doc.select("select[name=selected_patk] option").forEach { option ->
            val value = option.attr("value").trim()
            val label = option.text().trim()
            if (value.isNotEmpty() && seenPatks.add(value.lowercase())) {
                parsedPatks.add(MonsterCreatePatkOption(value = value, label = label.ifBlank { value }))
            }
        }
        if (parsedPatks.isEmpty()) {
            doc.select("[onclick*=select_patk], [onclick*=create_monster]").forEach { el ->
                val value = selectPatkRegex.find(el.attr("onclick"))?.groupValues?.get(1)?.trim()
                    ?: return@forEach
                if (value.isNotEmpty() && seenPatks.add(value.lowercase())) {
                    val label = MonsterLabCatalog.patkMap[value.lowercase()]?.nameEn
                        ?: el.text().trim().ifBlank {
                            value.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
                        }
                    parsedPatks.add(MonsterCreatePatkOption(value = value, label = label))
                }
            }
        }
        val patkOptions = parsedPatks.ifEmpty { DEFAULT_PATK_OPTIONS }

        val infoNotes = doc.select("#monstercreate_info p, #monstercreate_info li")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }

        val costNote = infoNotes.firstOrNull { line ->
            line.contains("Cost", ignoreCase = true) ||
                line.contains("Requires", ignoreCase = true) ||
                line.contains("Chaos Token", ignoreCase = true) ||
                line.contains("Power Crystal", ignoreCase = true) ||
                line.contains("After selecting a class", ignoreCase = true)
        } ?: infoNotes.lastOrNull()

        val messageBoxText = doc.select("#messagebox_inner")
            .text()
            .trim()
            .takeIf { it.isNotBlank() }

        return ParsedMonsterCreatePage(
            isLoggedIn = isLoggedIn,
            formAction = formAction,
            hiddenFields = hiddenFields,
            classOptions = classOptions,
            patkOptions = patkOptions,
            nameFieldName = nameFieldName,
            infoNotes = infoNotes,
            costNote = costNote,
            messageBoxText = messageBoxText,
        )
    }

    /**
     * Parses a single monster detail & upgrade page (`?s=Bazaar&ss=ml&slot=<N>`).
     * Verified against live Slot 129 (Unnamed Humanoid, PL 0) & Slot 1 (PL 822).
     */
    fun parseMonsterDetailPage(html: String, slot: Int): MonsterDetailPage {
        val doc = Jsoup.parse(html, "https://hentaiverse.org/?s=Bazaar&ss=ml&slot=$slot")
        val isLoggedIn = doc.getElementById("navbar") != null ||
            doc.getElementById("monsterstats_top") != null ||
            doc.getElementById("chaosupg") != null
        if (!isLoggedIn) {
            return MonsterDetailPage(isLoggedIn = false, slot = slot)
        }

        // Top header bar `.msl` has children: [slot, name, "Lvl N", class, hungerBar, moraleBar]
        val mslChildren = doc.selectFirst(".msl")?.children().orEmpty()
        val name = mslChildren.getOrNull(1)?.text()?.trim().orEmpty()
        val plText = mslChildren.getOrNull(2)?.text()?.trim().orEmpty()
        val powerLevel = numberRegex.find(plText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val monsterClass = mslChildren.getOrNull(3)?.text()?.trim().orEmpty()
        val hungerBarEl = mslChildren.getOrNull(4)?.takeIf { it.selectFirst("[style*='width']") != null }
        val moraleBarEl = mslChildren.getOrNull(5)?.takeIf { it.selectFirst("[style*='width']") != null }
        val hungerPx = hungerBarEl?.let { extractBarWidthPx(it) }
        val moralePx = moraleBarEl?.let { extractBarWidthPx(it) }
        val hunger = hungerPx?.let { (it * POINTS_PER_BAR_PX).toInt().coerceIn(0, MAX_STAT_POINTS) }
        val hungerPercent = hungerPx?.let { hungerOrMoraleToPct(it) }
        val morale = moralePx?.let { (it * POINTS_PER_BAR_PX).toInt().coerceIn(0, MAX_STAT_POINTS) }
        val moralePercent = moralePx?.let { hungerOrMoraleToPct(it) }

        // Right-side other stats (`#monsterstats_right > .mst`): [0]=Wins, [1]=Kills, [2]=Gift Chance Modifier
        val otherStatRows = doc.select("#monsterstats_right > div.mst").ifEmpty {
            doc.select("#monsterstats_right > div").drop(1)
        }
        fun otherStatValue(index: Int): String? =
            otherStatRows.getOrNull(index)?.children()?.getOrNull(1)?.text()?.trim()?.takeIf { it.isNotBlank() }
        val wins = otherStatValue(0)?.replace(",", "")?.toIntOrNull()
        val kills = otherStatValue(1)?.replace(",", "")?.toIntOrNull()
        val giftChanceModifier = otherStatValue(2)

        val renameWarn = doc.getElementById("monsterstats_rename")?.text()?.trim()?.takeIf { it.isNotBlank() }
        val rendelHtml = doc.getElementById("monsterstats_rendel")?.outerHtml().orEmpty()
        val canRename = rendelHtml.contains("do_rename", ignoreCase = true) ||
            (renameWarn == null && powerLevel >= 25)
        val canDelete = rendelHtml.contains("do_delete", ignoreCase = true)

        // Crystal upgrades inside `#monsterstats_top .mcr table tr`
        val crystalStats = mutableListOf<MonsterCrystalStat>()
        doc.select("#monsterstats_top .mcr table tr").forEach { tr ->
            val img = tr.selectFirst("img[onclick*=do_crystal_upgrade]") ?: return@forEach
            val query = crystalUpgradeRegex.find(img.attr("onclick"))?.groupValues?.getOrNull(1) ?: return@forEach
            val tds = tr.select("td")
            val levelStr = tds.getOrNull(1)?.text()?.trim().orEmpty()
            val effStr = tds.getOrNull(2)?.text()?.trim().orEmpty()
            val level = Regex("""[+-]?(\d+)""").find(levelStr)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val eff = Regex("""-?\d+""").find(effStr)?.value?.toIntOrNull() ?: 0
            val tooltip = img.attr("onmouseover")
            val nextCost = costInTooltipRegex.find(tooltip)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            val stock = stockInTooltipRegex.find(tooltip)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            crystalStats += MonsterCrystalStat(
                query = query,
                isPrimary = query.startsWith("pa_"),
                level = level,
                effectiveValue = eff,
                nextCost = nextCost,
                stock = stock,
            )
        }

        // Chaos Token upgrades inside `#chaosupg tr`
        var chaosTokenStock: Long? = null
        val chaosPerks = mutableListOf<MonsterChaosPerk>()
        doc.select("#chaosupg tr").forEachIndexed { idx, tr ->
            val tds = tr.select("td")
            if (tds.size < 4) return@forEachIndexed
            val nameEn = tds[0].text().trim()
            val dotsCell = tds[1]
            val level = dotsCell.select("div.mcu1").size
            val totalDots = (level + dotsCell.select("div.mcu0").size).coerceAtLeast(20)
            val btnImg = tds[2].selectFirst("img")
            val onclick = btnImg?.attr("onclick").orEmpty()
            val tooltip = btnImg?.attr("onmouseover").orEmpty()
            val queryFromClick = chaosUpgradeRegex.find(onclick)?.groupValues?.getOrNull(1)
            val def = queryFromClick?.let { MonsterLabCatalog.chaosUpgradeByQuery[it] }
                ?: MonsterLabCatalog.chaosUpgradeByNameEn[nameEn.lowercase()]
                ?: MonsterLabCatalog.chaosUpgrades.getOrNull(idx)
            val query = queryFromClick ?: def?.query ?: return@forEachIndexed
            val isUnlocked = queryFromClick != null
            val nextCost = costInTooltipRegex.find(tooltip)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            val stock = stockInTooltipRegex.find(tooltip)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            if (stock != null && chaosTokenStock == null) chaosTokenStock = stock
            val unlockHint = if (!isUnlocked) {
                unlockPlTooltipRegex.find(tooltip)?.groupValues?.getOrNull(1)?.let { "PL $it" }
            } else null
            val descEn = tds[3].text().trim()

            chaosPerks += MonsterChaosPerk(
                query = query,
                nameEn = nameEn.ifBlank { def?.nameEn ?: query },
                level = level,
                maxLevel = totalDots,
                isUnlocked = isUnlocked,
                nextCost = nextCost,
                stock = stock,
                unlockHint = unlockHint,
                descriptionEn = descEn,
            )
        }

        val serverMessage = doc.select("#messagebox_inner").text().trim().takeIf { it.isNotBlank() }

        return MonsterDetailPage(
            isLoggedIn = true,
            slot = slot,
            name = name,
            powerLevel = powerLevel,
            monsterClass = monsterClass,
            morale = morale,
            moralePercent = moralePercent,
            hunger = hunger,
            hungerPercent = hungerPercent,
            wins = wins,
            kills = kills,
            giftChanceModifier = giftChanceModifier,
            needsActivation = renameWarn != null || (powerLevel < 25 && name.startsWith("Unnamed", ignoreCase = true)),
            activationMessage = renameWarn,
            canRename = canRename,
            canDelete = canDelete,
            crystalStats = crystalStats,
            chaosPerks = chaosPerks,
            chaosTokenStock = chaosTokenStock,
            serverMessage = serverMessage,
        )
    }

    private fun extractUrlFromAction(action: String): String? {
        val raw = locationUrlRegex.find(action)?.groupValues?.get(1)
            ?: action.trim().takeIf { it.startsWith("http", ignoreCase = true) || it.startsWith("?") || it.startsWith("/") }
            ?: return null
        val decoded = raw.replace("&amp;", "&").trim()
        return when {
            decoded.startsWith("http", ignoreCase = true) -> decoded
            decoded.startsWith("/") -> "https://hentaiverse.org$decoded"
            decoded.startsWith("?") -> "https://hentaiverse.org/$decoded"
            else -> null
        }
    }

    private fun extractBarWidthPx(container: org.jsoup.nodes.Element?): Float {
        if (container == null) return 0f
        val barEl = container.selectFirst("[style*='width']") ?: return 0f
        val style = barEl.attr("style")
        val px = widthPxRegex.find(style)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        if (px != null) return px.coerceIn(0f, MAX_BAR_WIDTH_PX)
        return 0f
    }

    private fun hungerOrMoraleToPct(px: Float): Int =
        ((px / MAX_BAR_WIDTH_PX) * 100f).roundToInt().coerceIn(0, 100)

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

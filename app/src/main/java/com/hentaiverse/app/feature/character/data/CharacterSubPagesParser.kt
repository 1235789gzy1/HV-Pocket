package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.hv.i18n.AbilityDictZh
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

// ─── Inventory Models (ss=it) ─────────────────────────────────────────────────

enum class InventoryCategory {
    RESTORATIVES,
    INFUSIONS,
    SCROLLS,
    CRYSTALS,
    MATERIALS,
    TOKENS,
    TROPHIES,
    ARTIFACTS,
    FIGURINES,
    MONSTER_ITEMS,
    OTHER,
}

data class InventoryItemEntry(
    val itemId: String,
    val name: String,
    val quantity: Long,
    val category: InventoryCategory,
    val isEquippable: Boolean = false,
)

data class BattleSlotEntry(
    val slotLabel: String,
    val slotId: Int,
    val itemId: String,
    val itemName: String,
) {
    val isOccupied: Boolean
        get() = itemName.isNotBlank() && itemId != "0"

    val acceptedCategory: InventoryCategory
        get() = when {
            slotId in 100..199 || slotLabel.startsWith("S", ignoreCase = true) -> InventoryCategory.SCROLLS
            slotId in 200..299 || slotLabel.startsWith("N", ignoreCase = true) -> InventoryCategory.INFUSIONS
            else -> InventoryCategory.RESTORATIVES
        }
}

data class CharacterInventoryPage(
    val isLoggedIn: Boolean = true,
    val items: List<InventoryItemEntry> = emptyList(),
    val battleSlots: List<BattleSlotEntry> = emptyList(),
    val serverMessage: String? = null,
)

// ─── Abilities Models (ss=ab) ─────────────────────────────────────────────────

enum class AbilitySlotType {
    MAJOR_RED,
    SUPPORTIVE_GREEN,
    SPECIAL_BLUE,
    SPECIAL_PURPLE,
}

data class AbilityCategoryTab(
    val slug: String = "",
    val nameEn: String,
    val url: String,
    val isSelected: Boolean = false,
)

data class AbilitySlotEntry(
    val slotId: String,
    val group: String,
    val name: String,
    val description: String,
    val effectText: String,
    val statusText: String,
    val isLocked: Boolean,
    val isEmpty: Boolean,
    val slotType: AbilitySlotType = AbilitySlotType.MAJOR_RED,
    val unlockCostMasteryPoints: Int? = null,
    val equippedAbilityId: String = "",
    val iconSheetUrl: String = "",
    val iconOffsetX: Int = 0,
    val canUpgrade: Boolean = false,
    val nextApCost: Int? = null,
    val nextLevelReq: Int? = null,
)

data class AbilityEntry(
    val id: String,
    val name: String,
    val description: String,
    val effectText: String,
    val statusText: String,
    val group: String,
    val canUpgrade: Boolean,
    val isMaxed: Boolean,
    val slotType: AbilitySlotType = AbilitySlotType.MAJOR_RED,
    val currentTier: Int = 0,
    val maxTier: Int = 0,
    val nextApCost: Int? = null,
    val nextLevelReq: Int? = null,
    val isSlotted: Boolean = false,
    val slottedInSlotId: String? = null,
    val canReset: Boolean = false,
    val resetCost: Int = 0,
    val iconSheetUrl: String = "",
    val iconOffsetX: Int = 0,
)

data class CharacterAbilitiesPage(
    val isLoggedIn: Boolean = true,
    val playerLevel: Int? = null,
    val abilityPoints: Int? = null,
    val masteryPoints: Int? = null,
    val categories: List<AbilityCategoryTab> = emptyList(),
    val activeCategoryEn: String = "General",
    val slots: List<AbilitySlotEntry> = emptyList(),
    val abilities: List<AbilityEntry> = emptyList(),
    val canResetAll: Boolean = false,
    val resetAllCost: Int = 0,
    val serverMessage: String? = null,
)

// ─── Training Models (ss=tr) ──────────────────────────────────────────────────

data class ActiveTrainingInfo(
    val name: String,
    val remainingText: String,
    val cancelId: String? = null,
    val progressPercent: Float = 0f,
    val totalSeconds: Long = 0L,
    val remainingSeconds: Long = 0L,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
)

data class TrainingEntry(
    val id: String?,
    val name: String,
    val effect: String,
    val cost: String,
    val duration: String,
    val currentLevel: Int,
    val maxLevel: Int,
    val isMaxed: Boolean,
    val canTrain: Boolean,
)

data class CharacterTrainingPage(
    val isLoggedIn: Boolean = true,
    val credits: String = "",
    val activeTraining: ActiveTrainingInfo? = null,
    val items: List<TrainingEntry> = emptyList(),
    val serverMessage: String? = null,
)

// ─── Settings Models (ss=se) ──────────────────────────────────────────────────

data class SettingsRadioOption(
    val value: String,
    val label: String,
    val extra: String = "",
    val description: String = "",
    val selected: Boolean = false,
)

data class SettingsSelectOption(
    val value: String,
    val label: String,
)

data class SettingsSelectSlot(
    val fieldName: String,
    val label: String,
    val selectedValue: String,
    val options: List<SettingsSelectOption>,
)

data class AutoSalvageRow(
    val equipName: String,
    val sellFieldName: String,
    val selectedSellValue: String,
    val sellOptions: List<SettingsSelectOption>,
    val salvageFieldName: String,
    val selectedSalvageValue: String,
    val salvageOptions: List<SettingsSelectOption>,
)

data class CharacterSettingsPage(
    val isLoggedIn: Boolean = true,
    val challengeLevels: List<SettingsRadioOption> = emptyList(),
    val displayTitles: List<SettingsRadioOption> = emptyList(),
    val useCustomFont: Boolean = false,
    val fontFace: String = "",
    val fontSize: String = "",
    val fontWeight: String = "",
    val fontStyle: String = "",
    val fontOffset: String = "",
    val eqsAbility: Boolean = false,
    val eqsItem: Boolean = false,
    val eqsSkillbar: Boolean = false,
    val vitalStyleOptions: List<SettingsRadioOption> = emptyList(),
    val trophyUpgradeOptions: List<SettingsRadioOption> = emptyList(),
    val quickbarSlots: List<SettingsSelectSlot> = emptyList(),
    val autocastSlots: List<SettingsSelectSlot> = emptyList(),
    val autocastUpkeep: String = "",
    val autoSalvageRows: List<AutoSalvageRow> = emptyList(),
    val rawFormDefaults: Map<String, String> = emptyMap(),
    val preservedExtraFieldCount: Int = 0,
    val serverMessage: String? = null,
)

// ─── Parser ───────────────────────────────────────────────────────────────────

@Singleton
class CharacterSubPagesParser @Inject constructor() {

    private val numberRegex = Regex("""[\d,]+""")
    private val commitSlotRegex = Regex("""commit_slot\((\d+)\)""")
    private val startTrainRegex = Regex("""start_training\((\d+)\)""")
    private val cancelTrainRegex = Regex("""cancel_training\((\d*)\)""")
    private val abilityPointsRegexes = listOf(
        Regex("""Ability Points?\s*[:\-]\s*(\d+)""", RegexOption.IGNORE_CASE),
        Regex("""(\d+)\s+Ability Points?\b""", RegexOption.IGNORE_CASE),
    )
    private val masteryPointsRegexes = listOf(
        Regex("""Mastery Points?\s*[:\-]\s*(\d+)""", RegexOption.IGNORE_CASE),
        Regex("""(\d+)\s+Mastery Points?\b""", RegexOption.IGNORE_CASE),
    )
    private val onclickNumRegex = Regex("""(?:unlock_ability|do_unlock_ability|equip_ability|do_equip_ability|select_ability|unlock_slot|do_unlock_slot|do_equip_slot)\s*\(\s*'?(\d+)'?""")

    private val trophiesSet: Set<String> = ItemPriceRepository.GROUPS["Trophies"]
        .orEmpty().map { it.lowercase() }.toSet()
    private val crystalsSet: Set<String> = ItemPriceRepository.GROUPS["Crystals"]
        .orEmpty().map { it.lowercase() }.toSet()
    private val materialsSet: Set<String> = ItemPriceRepository.GROUPS["Materials"]
        .orEmpty().map { it.lowercase() }.toSet()
    private val figurinesSet: Set<String> = ItemPriceRepository.GROUPS["Figures"]
        .orEmpty().map { it.lowercase() }.toSet()

    // ─── Inventory (?s=Character&ss=it) ───────────────────────────────────────

    fun parseInventory(html: String): CharacterInventoryPage {
        if (html.isBlank()) return CharacterInventoryPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return CharacterInventoryPage(isLoggedIn = false)

        val items = mutableListOf<InventoryItemEntry>()
        val rows = doc.select("#inv_item table.itemlist tbody tr").ifEmpty {
            doc.select("table.itemlist tbody tr")
        }
        rows.forEach { tr ->
            val tds = tr.select("td")
            if (tds.size < 2) return@forEach
            val nameEl = tds[0].selectFirst("div[id^=item_]") ?: tds[0]
            val name = nameEl.text().trim()
            if (name.isBlank()) return@forEach
            val onclick = nameEl.attr("onclick")
            val rawId = nameEl.id().removePrefix("item_").takeIf { it.isNotBlank() && it != nameEl.id() }
                ?: Regex("""set_item\((\d+)\)""").find(onclick)?.groupValues?.getOrNull(1)
                ?: ""
            val qty = tds[1].text().replace(",", "").trim().toLongOrNull() ?: 0L
            val category = categorizeItem(name, rawId)
            val idNum = rawId.toIntOrNull()
            val isEquippable = rawId.isNotBlank() && (
                onclick.contains("set_item", ignoreCase = true) ||
                    (idNum != null && (idNum in 11000..13999 || idNum in 19000..19999))
                )
            items += InventoryItemEntry(
                itemId = rawId,
                name = name,
                quantity = qty,
                category = category,
                isEquippable = isEquippable,
            )
        }

        val battleSlots = mutableListOf<BattleSlotEntry>()
        doc.select("#item_slots .sa").forEach { sa ->
            val slotLabel = sa.selectFirst(".fc4")?.text()?.trim().orEmpty()
            val slotClickDiv = sa.selectFirst("div[onclick*=commit_slot]")
            val slotId = slotClickDiv?.attr("onclick")
                ?.let { commitSlotRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                ?: 0
            val itemDiv = slotClickDiv?.selectFirst("div[id^=item_]")
            val itemId = itemDiv?.id()?.removePrefix("item_").orEmpty()
            val itemName = if (itemId == "0") "" else itemDiv?.text()?.trim().orEmpty()
            if (slotLabel.isNotBlank()) {
                battleSlots += BattleSlotEntry(
                    slotLabel = slotLabel,
                    slotId = slotId,
                    itemId = itemId,
                    itemName = itemName,
                )
            }
        }

        return CharacterInventoryPage(
            isLoggedIn = true,
            items = items,
            battleSlots = battleSlots,
            serverMessage = extractServerMessage(doc),
        )
    }

    fun categorizeItem(name: String, itemId: String = ""): InventoryCategory {
        val lower = name.trim().lowercase()
        val idNum = itemId.toIntOrNull() ?: 0
        return when {
            lower.startsWith("infusion of ") || idNum in 12000..12999 -> InventoryCategory.INFUSIONS
            lower.startsWith("scroll of ") || idNum in 13000..13999 -> InventoryCategory.SCROLLS
            lower.startsWith("crystal of ") || lower in crystalsSet -> InventoryCategory.CRYSTALS
            lower.endsWith("figurine") || lower in figurinesSet -> InventoryCategory.FIGURINES
            lower.contains("artifact") || lower.startsWith("bunny girl:") -> InventoryCategory.ARTIFACTS
            lower in trophiesSet -> InventoryCategory.TROPHIES
            lower.contains("token") || lower == "soul fragment" -> InventoryCategory.TOKENS
            lower in materialsSet ||
                lower.startsWith("binding of ") ||
                lower.endsWith(" core") ||
                lower.endsWith(" shard") ||
                lower.contains("-grade ") ||
                lower.startsWith("scrap ") -> InventoryCategory.MATERIALS
            lower.contains("draught") ||
                lower.contains("potion") ||
                lower.contains("elixir") ||
                lower == "energy drink" ||
                lower == "caffeinated candy" ||
                lower == "flower vase" ||
                lower == "bubble-gum" ||
                idNum in 11000..11999 ||
                idNum in 19000..19999 -> InventoryCategory.RESTORATIVES
            lower.contains("monster") ||
                lower.contains("chow") ||
                lower.contains("food") ||
                lower.contains("happy pills") ||
                lower.contains("toy") ||
                lower.contains("pony") -> InventoryCategory.MONSTER_ITEMS
            else -> InventoryCategory.OTHER
        }
    }

    // ─── Abilities (?s=Character&ss=ab) ───────────────────────────────────────

    private val masteryCostRegex = Regex("""(\d+)\s*Mastery\s+Points?""", RegexOption.IGNORE_CASE)
    private val levelReqRegex = Regex("""Requires\s+(?:<[^>]+>)*Level\s+(\d+)""", RegexOption.IGNORE_CASE)
    private val apCostRegex = Regex("""(?:Cost|AP)[:\s]*(\d+)\s*(?:AP|Ability\s+Points?)?""", RegexOption.IGNORE_CASE)
    private val locationUrlRegex = Regex("""(?:document\.location|window\.location|location\.href)\s*=\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val treeImgSlugRegex = Regex("""/t([ad])([a-z0-9]+)\.png""", RegexOption.IGNORE_CASE)
    private val resetAbilityRegex = Regex("""do_reset_ability\(\s*(\d+)\s*,\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE)
    private val resetAllRegex = Regex("""do_reset_all\(\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE)
    private val bgImageUrlRegex = Regex("""background-image\s*:\s*url\(\s*['"]?([^'")]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val bgPosXRegex = Regex("""background-position\s*:\s*(-?\d+)\s*px""", RegexOption.IGNORE_CASE)

    /** 解析 HV 技能雪碧图样式：`background-image:url(/y/t/3.png);background-position:-34px 2px`。 */
    private fun parseAbilitySpriteStyle(style: String): Pair<String, Int> {
        if (style.isBlank()) return "" to 0
        val rawUrl = bgImageUrlRegex.find(style)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (rawUrl.isBlank()) return "" to 0
        val fullUrl = when {
            rawUrl.startsWith("http://", ignoreCase = true) || rawUrl.startsWith("https://", ignoreCase = true) -> rawUrl
            rawUrl.startsWith("/") -> "https://hentaiverse.org$rawUrl"
            else -> "https://hentaiverse.org/$rawUrl"
        }
        val rawX = bgPosXRegex.find(style)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return fullUrl to kotlin.math.abs(rawX)
    }

    private fun detectSlotType(styleOrSrc: String, slotNum: Int): AbilitySlotType {
        val low = styleOrSrc.lowercase()
        return when {
            low.contains("/ru.png") || low.contains("/rl.png") -> AbilitySlotType.MAJOR_RED
            low.contains("/gu.png") || low.contains("/gl.png") -> AbilitySlotType.SUPPORTIVE_GREEN
            low.contains("/bu.png") || low.contains("/bl.png") -> AbilitySlotType.SPECIAL_BLUE
            low.contains("/pu.png") || low.contains("/pl.png") -> AbilitySlotType.SPECIAL_PURPLE
            slotNum in 110..119 || slotNum in 200..299 -> AbilitySlotType.SUPPORTIVE_GREEN
            slotNum in 120..129 || slotNum in 300..399 -> AbilitySlotType.SPECIAL_BLUE
            slotNum in 400..499 -> AbilitySlotType.SPECIAL_PURPLE
            else -> AbilitySlotType.MAJOR_RED
        }
    }

    fun parseAbilities(html: String, currentUrl: String = "https://hentaiverse.org/?s=Character&ss=ab"): CharacterAbilitiesPage {
        if (html.isBlank()) return CharacterAbilitiesPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return CharacterAbilitiesPage(isLoggedIn = false)

        val pageText = doc.selectFirst("#ability_outer")?.text() ?: doc.text()
        val abilityPoints = firstIntMatch(pageText, abilityPointsRegexes)
        val masteryPoints = firstIntMatch(pageText, masteryPointsRegexes)

        // Reset All button in #ability_top
        val resetAllEl = doc.selectFirst("img[src*=resetall], [onclick*=do_reset_all]")
        val resetAllMatch = resetAllEl?.attr("onclick")?.let { resetAllRegex.find(it) }
        val canResetAll = resetAllEl != null && resetAllMatch != null
        val resetAllCost = resetAllMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        // 1. Parse sidebar category tabs (#ability_treelist > div > img)
        val categories = mutableListOf<AbilityCategoryTab>()
        val slugToName = AbilityDictZh.orderedCategorySlugs.toMap()
        doc.select("#ability_treelist > div").forEachIndexed { idx, div ->
            val img = div.selectFirst("img")
            val src = img?.attr("src").orEmpty()
            val imgMatch = treeImgSlugRegex.find(src)
            val isActiveImg = imgMatch?.groupValues?.getOrNull(1)?.equals("a", ignoreCase = true) == true
            val slug = imgMatch?.groupValues?.getOrNull(2)?.lowercase()
                ?: AbilityDictZh.orderedCategorySlugs.getOrNull(idx)?.first.orEmpty()
            if (slug.isBlank()) return@forEachIndexed
            val nameEn = slugToName[slug] ?: slug
            val onclick = img?.attr("onclick").orEmpty().ifBlank { div.attr("onclick") }
            val rawUrl = locationUrlRegex.find(onclick)?.groupValues?.getOrNull(1)
                ?: div.selectFirst("a[href]")?.attr("href")
            val resolvedUrl = when {
                rawUrl.isNullOrBlank() -> if (slug == "general") {
                    "https://hentaiverse.org/?s=Character&ss=ab"
                } else {
                    "https://hentaiverse.org/?s=Character&ss=ab&tree=$slug"
                }
                rawUrl.startsWith("http", ignoreCase = true) -> rawUrl
                rawUrl.startsWith("?") -> "https://hentaiverse.org/$rawUrl"
                rawUrl.startsWith("/") -> "https://hentaiverse.org$rawUrl"
                else -> "https://hentaiverse.org/$rawUrl"
            }
            categories += AbilityCategoryTab(
                slug = slug,
                nameEn = nameEn,
                url = resolvedUrl,
                isSelected = isActiveImg,
            )
        }

        // 2. Parse top equipped ability slots (#ability_top .ability_slotbar)
        val slots = mutableListOf<AbilitySlotEntry>()
        val slotSelectors = "#ability_top .ability_slotbar [id^=slot_], .ability_slotbar [id^=slot_], .ability_slotbar [onclick*=slot]"
        doc.select(slotSelectors).forEach { el ->
            val rawId = el.id().removePrefix("slot_").takeIf { it.isNotBlank() && it != el.id() }
                ?: onclickNumRegex.find(el.attr("onclick"))?.groupValues?.getOrNull(1)
                ?: ""
            if (rawId.isBlank() || slots.any { it.slotId == rawId }) return@forEach
            val slotNum = rawId.toIntOrNull() ?: 0
            val parentStyle = el.parent()?.attr("style").orEmpty()
            val parentTitle = el.parent()?.attr("title").orEmpty()
            val onclick = el.attr("onclick")
            val onmouseover = el.attr("onmouseover")
            val isLocked = onclick.contains("unlock_slot", ignoreCase = true) ||
                parentStyle.contains("l.png", ignoreCase = true) ||
                parentTitle.contains("Unlock Cost", ignoreCase = true)
            val slotType = detectSlotType(parentStyle, slotNum)
            val parsedArgs = parseOverabilityArgs(onmouseover)
            val name = parsedArgs.getOrNull(1)?.trim().orEmpty()
            val equippedAbilityId = AbilityDictZh.findAbilityId(name).orEmpty()
            val desc = parsedArgs.getOrNull(2)?.trim().orEmpty()
            val effect = parsedArgs.getOrNull(3)?.let { Jsoup.parse(it).text().trim() }.orEmpty()
            val status = parsedArgs.getOrNull(4)?.trim().orEmpty()
            val unlockCost = if (isLocked) {
                masteryCostRegex.find("$parentTitle $onmouseover $status $desc")?.groupValues?.getOrNull(1)?.toIntOrNull()
            } else null
            val group = when (slotType) {
                AbilitySlotType.MAJOR_RED -> "Major"
                AbilitySlotType.SUPPORTIVE_GREEN -> "Supportive"
                AbilitySlotType.SPECIAL_BLUE -> "Blue"
                AbilitySlotType.SPECIAL_PURPLE -> "Purple"
            }
            val (slotIconUrl, slotIconOffsetX) = if (isLocked) "" to 0 else parseAbilitySpriteStyle(el.attr("style"))
            val isSlotMaxed = status.contains("At Maximum", ignoreCase = true) ||
                status.contains("Maxed", ignoreCase = true)
            // 顶部槽位 overability 的第 4 参数(effect)展示的是「当前已解锁等级」的要求，不能直接当下一级要求！
            // 优先查官方元表 AbilityDictZh.findMeta 的下一档 (curIdx + 1)，否则仅从 status 文本解析。
            val slotMeta = if (!isLocked && name.isNotBlank()) AbilityDictZh.findMeta(name) else null
            val curTierLvInEffect = levelReqRegex.find(effect)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val curTierIdx = if (slotMeta != null && curTierLvInEffect != null) {
                slotMeta.unlockLevels.indexOf(curTierLvInEffect)
            } else -1
            val nextTierIdx = if (curTierIdx >= 0) curTierIdx + 1 else -1
            val reachedMetaMax = slotMeta != null && nextTierIdx >= slotMeta.unlockLevels.size
            val slotNextLevelReq = when {
                isLocked || name.isBlank() || isSlotMaxed || reachedMetaMax -> null
                slotMeta != null && nextTierIdx in slotMeta.unlockLevels.indices -> slotMeta.unlockLevels[nextTierIdx]
                else -> levelReqRegex.find(status)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            val slotNextApCost = when {
                isLocked || name.isBlank() || isSlotMaxed || reachedMetaMax -> null
                slotMeta != null && nextTierIdx in slotMeta.apCosts.indices -> slotMeta.apCosts[nextTierIdx]
                else -> apCostRegex.find(status)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            val slotCanUpgrade = !isLocked && name.isNotBlank() && !isSlotMaxed && !reachedMetaMax &&
                equippedAbilityId.isNotBlank() &&
                (slotNextLevelReq != null || status.contains("Upgrade", ignoreCase = true) || status.contains("Unlock", ignoreCase = true))
            slots += AbilitySlotEntry(
                slotId = rawId,
                group = group,
                name = if (isLocked) "" else name,
                description = desc,
                effectText = effect,
                statusText = status,
                isLocked = isLocked,
                isEmpty = name.isBlank() && !isLocked,
                slotType = slotType,
                unlockCostMasteryPoints = unlockCost,
                equippedAbilityId = equippedAbilityId,
                iconSheetUrl = slotIconUrl,
                iconOffsetX = slotIconOffsetX,
                canUpgrade = slotCanUpgrade,
                nextApCost = slotNextApCost,
                nextLevelReq = slotNextLevelReq,
            )
        }

        val slottedByNameLower = slots
            .filter { !it.isLocked && !it.isEmpty && it.name.isNotBlank() }
            .associate { it.name.lowercase() to it.slotId }

        // 3. Parse abilities in #ability_treepane > div (and fallback for synthetic tests)
        val abilitiesByKey = linkedMapOf<String, AbilityEntry>()
        val treePaneDivs = doc.select("#ability_treepane > div")
        val nonSlotAbilityEls = if (treePaneDivs.isNotEmpty()) {
            treePaneDivs
        } else {
            doc.select("[onmouseover*=overability]")
                .filter { el -> el.parents().none { it.hasClass("ability_slotbar") || it.id() == "ability_top" } }
                .ifEmpty { doc.select("[onmouseover*=overability]") }
        }

        nonSlotAbilityEls.forEach { el ->
            val overEl = if (el.hasAttr("onmouseover") && el.attr("onmouseover").contains("overability")) {
                el
            } else {
                el.selectFirst("[onmouseover*=overability]") ?: el
            }
            val args = parseOverabilityArgs(overEl.attr("onmouseover"))
            val name = args.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                ?: el.children().firstOrNull()?.text()?.trim().orEmpty()
            if (name.isBlank()) return@forEach

            val meta = AbilityDictZh.findMeta(name)
            val desc = args.getOrNull(2)?.trim().orEmpty()
            val effectRaw = args.getOrNull(3).orEmpty()
            val effect = effectRaw.let { Jsoup.parse(it).text().trim() }
            val statusRaw = args.getOrNull(4).orEmpty()
            val status = statusRaw.let { Jsoup.parse(it).text().trim() }

            val slotBoxDiv = el.selectFirst(".ability_slotbox > div")
            val slotInnerEl = slotBoxDiv?.selectFirst("[id^=slot_]") ?: overEl
            val upgradeEl = el.selectFirst("[onclick*=do_unlock_ability], [onclick*=unlock_ability]")
            val resetImg = el.selectFirst("img[src*=reset_a], [onclick*=do_reset_ability]")
            val resetMatch = resetImg?.attr("onclick")?.let { resetAbilityRegex.find(it) }

            val slotInnerId = slotInnerEl.id().removePrefix("slot_").takeIf { it.all(Char::isDigit) && it.isNotBlank() }
            val upgradeId = upgradeEl?.attr("onclick")?.let { onclickNumRegex.find(it)?.groupValues?.getOrNull(1) }
            val resetId = resetMatch?.groupValues?.getOrNull(1)
            val equipClickId = slotInnerEl.attr("onclick").let { onclickNumRegex.find(it)?.groupValues?.getOrNull(1) }
            val argId = args.getOrNull(0)?.trim()?.takeIf { it.all(Char::isDigit) && it.isNotBlank() && it != "0" }
            val abilityId = upgradeId ?: equipClickId ?: resetId ?: slotInnerId ?: argId.orEmpty()

            val slotType = detectSlotType(slotBoxDiv?.attr("style").orEmpty(), abilityId.toIntOrNull() ?: 0)

            // Tier bar counting: f.png = filled, u.png = upgradeable, x.png = level-locked
            val isNotAcquired = effect.equals("Not Acquired", ignoreCase = true) ||
                status.equals("Not Acquired", ignoreCase = true)
            val filledBars = el.select("[style*=f.png]").size
            val totalBars = el.select("[style*=f.png], [style*=u.png], [style*=x.png]").size
            // 注意：HP/MP/SP Tank 与 Cloth MP 的下一级说明里含 "+10% Maximum Health/Magic/Spirit"，
            // 不能用宽泛的 contains("Maximum") 判定满级，必须匹配 "At Maximum" / "Maxed" 且排除 Not Acquired。
            val isMaxed = !isNotAcquired && (
                status.contains("At Maximum", ignoreCase = true) ||
                    el.text().contains("Maxed", ignoreCase = true) ||
                    (totalBars > 0 && filledBars == totalBars) ||
                    (meta != null && filledBars > 0 && filledBars >= meta.unlockLevels.size)
                )

            val inferredTier = when {
                isNotAcquired -> 0
                filledBars > 0 -> filledBars
                isMaxed && meta != null -> meta.unlockLevels.size
                meta != null -> {
                    val reqLv = levelReqRegex.find("$effectRaw $statusRaw")?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (reqLv != null) {
                        val idx = meta.unlockLevels.indexOf(reqLv)
                        if (idx >= 0) idx else 0
                    } else if (slottedByNameLower.containsKey(name.lowercase())) 1 else 0
                }
                else -> 0
            }
            val maxTier = meta?.unlockLevels?.size ?: totalBars.coerceAtLeast(inferredTier)
            val nextApCost = if (!isMaxed) {
                meta?.apCosts?.getOrNull(inferredTier)
                    ?: apCostRegex.find("${el.text()} $effect $status")?.groupValues?.getOrNull(1)?.toIntOrNull()
            } else null
            val nextLevelReq = if (!isMaxed) {
                meta?.unlockLevels?.getOrNull(inferredTier)
                    ?: levelReqRegex.find("$effectRaw $statusRaw")?.groupValues?.getOrNull(1)?.toIntOrNull()
            } else null

            val canUpgrade = !isMaxed && abilityId.isNotBlank() && (
                upgradeEl != null ||
                    el.selectFirst("[style*=u.png]") != null ||
                    status.contains("/") ||
                    status.contains("Unlock", ignoreCase = true) ||
                    status.contains("Requires", ignoreCase = true)
                )

            val group = meta?.categoryEn ?: inferAbilityGroup(el, abilityId.toIntOrNull() ?: 0)
            val slottedSlotId = slottedByNameLower[name.lowercase()]
            val key = name.lowercase()
            val abSpriteStyle = slotInnerEl.attr("style").takeIf { it.contains("background-image", ignoreCase = true) }
                ?: el.selectFirst("[style*=/y/t/]")?.attr("style").orEmpty()
            val (abIconUrl, abIconOffsetX) = parseAbilitySpriteStyle(abSpriteStyle)
            val existing = abilitiesByKey[key]
            if (existing == null || (!existing.canUpgrade && canUpgrade)) {
                abilitiesByKey[key] = AbilityEntry(
                    id = abilityId,
                    name = name,
                    description = desc,
                    effectText = if (effect.equals("Not Acquired", ignoreCase = true)) status else effect,
                    statusText = status,
                    group = group,
                    canUpgrade = canUpgrade,
                    isMaxed = isMaxed,
                    slotType = slotType,
                    currentTier = inferredTier,
                    maxTier = maxTier,
                    nextApCost = nextApCost,
                    nextLevelReq = nextLevelReq,
                    isSlotted = slottedSlotId != null,
                    slottedInSlotId = slottedSlotId,
                    canReset = resetImg != null && resetMatch != null,
                    resetCost = resetMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0,
                    iconSheetUrl = abIconUrl,
                    iconOffsetX = abIconOffsetX,
                )
            }
        }

        val activeCat = categories.firstOrNull { it.isSelected }?.nameEn
            ?: abilitiesByKey.values.firstOrNull()?.group
            ?: "General"
        val playerLevel = doc.selectFirst("#level_readout")?.text()
            ?.let { Regex("""Lv\.?\s*(\d+)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

        return CharacterAbilitiesPage(
            isLoggedIn = true,
            playerLevel = playerLevel,
            abilityPoints = abilityPoints,
            masteryPoints = masteryPoints,
            categories = categories,
            activeCategoryEn = activeCat,
            slots = slots,
            abilities = abilitiesByKey.values.toList(),
            canResetAll = canResetAll,
            resetAllCost = resetAllCost,
            serverMessage = extractServerMessage(doc),
        )
    }

    private fun slotGroupName(slotNum: Int): String = when (slotNum) {
        in 100..109 -> "Major"
        in 110..119 -> "Supportive"
        in 120..129 -> "Utility"
        else -> "Ability"
    }

    private fun inferAbilityGroup(el: Element, idNum: Int): String {
        val parentHeading = el.parents().firstOrNull { parent ->
            parent.selectFirst("> div > .fc2, > .fc2, > .fc4") != null
        }?.selectFirst("> div > .fc2, > .fc2, > .fc4")?.text()?.trim()
        if (!parentHeading.isNullOrBlank() && parentHeading.length <= 32) {
            return parentHeading
        }
        return when (idNum) {
            in 100..109 -> "Major"
            in 110..119 -> "Supportive"
            in 120..129 -> "Utility"
            else -> "General"
        }
    }

    internal fun parseOverabilityArgs(attr: String): List<String> {
        val start = attr.indexOf("overability(")
        if (start < 0) return emptyList()
        val body = attr.substring(start + "overability(".length)
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote = false
        var escape = false
        var depth = 0
        for (ch in body) {
            if (escape) {
                cur.append(ch)
                escape = false
                continue
            }
            if (inQuote) {
                when (ch) {
                    '\\' -> escape = true
                    '\'' -> inQuote = false
                    else -> cur.append(ch)
                }
            } else {
                when (ch) {
                    '\'' -> inQuote = true
                    '(' -> {
                        depth++
                        cur.append(ch)
                    }
                    ')' -> {
                        if (depth == 0) {
                            result += cur.toString().trim()
                            break
                        } else {
                            depth--
                            cur.append(ch)
                        }
                    }
                    ',' -> {
                        if (depth == 0) {
                            result += cur.toString().trim()
                            cur.clear()
                        } else {
                            cur.append(ch)
                        }
                    }
                    else -> cur.append(ch)
                }
            }
        }
        return result
    }

    // ─── Training (?s=Character&ss=tr) ────────────────────────────────────────

    fun parseTraining(html: String): CharacterTrainingPage {
        if (html.isBlank()) return CharacterTrainingPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return CharacterTrainingPage(isLoggedIn = false)

        val credits = doc.selectFirst("#networth")?.text()
            ?.let { numberRegex.find(it)?.value }
            ?: Regex("""Credits\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE)
                .find(doc.text())?.groupValues?.getOrNull(1)
            ?: ""

        val activeTraining = parseActiveTraining(doc)

        val items = mutableListOf<TrainingEntry>()
        doc.select("#train_table tbody tr").forEach { tr ->
            if (tr.select("th").isNotEmpty()) return@forEach
            val tds = tr.select("td")
            if (tds.size < 7) return@forEach
            val name = tds[0].text().trim()
            if (name.isBlank()) return@forEach
            val effect = tds[1].text().trim()
            val cost = tds[2].text().trim()
            val duration = tds[3].text().trim()
            val currentLevel = tds[4].text().replace(",", "").trim().toIntOrNull() ?: 0
            val maxLevel = tds[6].text().replace(",", "").trim().toIntOrNull() ?: 0
            val actionTd = tds.getOrNull(7)
            val trainImg = actionTd?.selectFirst("img[onclick*=start_training]")
            val trainId = trainImg?.attr("onclick")
                ?.let { startTrainRegex.find(it)?.groupValues?.getOrNull(1) }
            val isMaxed = (maxLevel > 0 && currentLevel >= maxLevel) || (cost == "-" && duration == "-")
            items += TrainingEntry(
                id = trainId,
                name = name,
                effect = effect,
                cost = cost,
                duration = duration,
                currentLevel = currentLevel,
                maxLevel = maxLevel,
                isMaxed = isMaxed,
                canTrain = trainId != null && !isMaxed && activeTraining == null,
            )
        }

        return CharacterTrainingPage(
            isLoggedIn = true,
            credits = credits,
            activeTraining = activeTraining,
            items = items,
            serverMessage = extractServerMessage(doc),
        )
    }

    private fun parseActiveTraining(doc: Document): ActiveTrainingInfo? {
        val cancelEl = doc.selectFirst("[onclick*=cancel_training]")
        val cancelId = cancelEl?.attr("onclick")
            ?.let { cancelTrainRegex.find(it)?.groupValues?.getOrNull(1) }
            ?.ifBlank { "1" }

        val progressBox = doc.selectFirst("#train_progress, #train_active, #progress_outer")
        val candidateText = progressBox?.text()?.trim()
            ?: doc.select("#train_outer > div, #train_outer > p")
                .firstOrNull { el ->
                    val t = el.text()
                    t.contains("currently training", ignoreCase = true) ||
                        t.contains("remaining", ignoreCase = true) ||
                        t.contains("in progress", ignoreCase = true)
                }?.text()?.trim()

        if (cancelEl == null && candidateText.isNullOrBlank()) return null

        val text = candidateText.orEmpty()
        val strongName = progressBox?.selectFirst("strong")?.text()?.trim()?.takeIf { it.isNotBlank() }
        val nameMatch = strongName
            ?: Regex("""(?:Currently training|Training)\s*:?\s*([A-Za-z][A-Za-z0-9 '\-]+?)(?:\.|\s*\(|\s*[-–]|\s*Time|\s*Progress|\s*$|!)""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.trim()

        val html = doc.html()
        val startTime = Regex("""var\s+start_time\s*=\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val endTime = Regex("""var\s+end_time\s*=\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val declaredTotal = Regex("""var\s+total_time\s*=\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)?.toLongOrNull()

        // `end_time - start_time` 恒等于 total_time（训练总时长），绝不能当成剩余时间 ——
        // 那会让「剩余」永远是总时长，排期与完成判定全部失真。
        val totalTime = declaredTotal
            ?: if (startTime != null && endTime != null) (endTime - startTime).coerceAtLeast(0L) else 0L

        // #train_progcnt 由服务器渲染，是唯一可信的「已进行百分比」。
        // start_time / end_time 位于服务器时间轴，本地无法直接相减得到剩余秒数。
        val pctFromDom = doc.selectFirst("#train_progcnt")?.text()?.trim()?.toFloatOrNull()
            ?.coerceIn(0f, 100f)
        val remainingSec: Long = if (totalTime > 0L && pctFromDom != null) {
            Math.round(totalTime.toDouble() * ((100.0 - pctFromDom.toDouble()) / 100.0)).coerceIn(0L, totalTime)
        } else {
            0L // 未知剩余时间时返回 0，禁止再退回「总时长」
        }

        val progressPct = pctFromDom ?: 0f

        val remainingMatch = Regex("""(\d+\s*(?:hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?:\s*(?:and|,)?\s*\d+\s*(?:minutes?|mins?|m|seconds?|secs?|s))*)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()

        return ActiveTrainingInfo(
            name = nameMatch?.takeIf { it.isNotBlank() } ?: "Training in Progress",
            remainingText = remainingMatch ?: text,
            cancelId = cancelId,
            progressPercent = progressPct,
            totalSeconds = totalTime,
            remainingSeconds = remainingSec,
            fetchedAtMillis = System.currentTimeMillis(),
        )
    }

    // ─── Settings (?s=Character&ss=se) ────────────────────────────────────────

    fun parseSettings(html: String): CharacterSettingsPage {
        if (html.isBlank()) return CharacterSettingsPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return CharacterSettingsPage(isLoggedIn = false)

        val form = doc.selectFirst("#settings_outer form") ?: doc.selectFirst("form[method=post]")

        // Capture all default form values so saving preserves quickbar/autocast fields
        val rawDefaults = linkedMapOf<String, String>()
        var extraFieldCount = 0
        form?.select("input, select, textarea")?.forEach { el ->
            val name = el.attr("name").trim()
            if (name.isBlank()) return@forEach
            when (el.tagName().lowercase()) {
                "select" -> {
                    val selectedOpt = el.selectFirst("option[selected]") ?: el.selectFirst("option")
                    rawDefaults[name] = selectedOpt?.attr("value").orEmpty()
                    if (name.all(Char::isDigit) || name.startsWith("ac_") || name.startsWith("as_")) {
                        extraFieldCount++
                    }
                }
                "textarea" -> rawDefaults[name] = el.text()
                "input" -> {
                    val type = el.attr("type").lowercase()
                    when (type) {
                        "radio" -> {
                            if (el.hasAttr("checked")) rawDefaults[name] = el.attr("value")
                        }
                        "checkbox" -> {
                            if (el.hasAttr("checked")) {
                                rawDefaults[name] = el.attr("value").ifBlank { "on" }
                            }
                        }
                        "submit", "button", "image", "reset" -> Unit
                        else -> rawDefaults[name] = el.attr("value")
                    }
                }
            }
        }

        // Challenge Level (#settings_challenge)
        val challengeLevels = mutableListOf<SettingsRadioOption>()
        var challengeIdx = 0
        doc.select("#settings_challenge tbody tr").forEach { tr ->
            if (tr.select("th").isNotEmpty()) return@forEach
            val tds = tr.select("td")
            if (tds.size < 3) return@forEach
            val radio = tr.selectFirst("input[type=radio][name=difflevel]")
            val value = radio?.attr("value")?.takeIf { it.isNotBlank() } ?: challengeIdx.toString()
            challengeLevels += SettingsRadioOption(
                value = value,
                label = tds[0].text().trim(),
                extra = tds[1].text().trim(),
                description = tds[2].text().trim(),
                selected = radio?.hasAttr("checked") == true,
            )
            challengeIdx++
        }

        // Display Title (#settings_title)
        val displayTitles = mutableListOf<SettingsRadioOption>()
        var titleIdx = 0
        doc.select("#settings_title tbody tr").forEach { tr ->
            if (tr.select("th").isNotEmpty()) return@forEach
            val tds = tr.select("td")
            if (tds.size < 2) return@forEach
            val radio = tr.selectFirst("input[type=radio][name=title_override]")
            val value = radio?.attr("value")?.takeIf { it.isNotBlank() } ?: titleIdx.toString()
            displayTitles += SettingsRadioOption(
                value = value,
                label = tds[0].text().trim(),
                description = tds[1].text().trim(),
                selected = radio?.hasAttr("checked") == true,
            )
            titleIdx++
        }

        // Font settings
        val useCustomFont = doc.selectFirst("input[name=fontlocal]")?.hasAttr("checked") == true
        val fontFace = doc.selectFirst("input[name=fontface]")?.attr("value").orEmpty()
        val fontSize = doc.selectFirst("input[name=fontsize]")?.attr("value").orEmpty()
        val fontWeight = doc.selectFirst("input[name=fontwght]")?.attr("value").orEmpty()
        val fontStyle = doc.selectFirst("input[name=fontstyle]")?.attr("value").orEmpty()
        val fontOffset = doc.selectFirst("input[name=fontoff]")?.attr("value").orEmpty()

        // Equipment Sets checkboxes
        val eqsAbility = doc.selectFirst("input[name=eqs_ability]")?.hasAttr("checked") == true
        val eqsItem = doc.selectFirst("input[name=eqs_item]")?.hasAttr("checked") == true
        val eqsSkillbar = doc.selectFirst("input[name=eqs_skillbar]")?.hasAttr("checked") == true

        // Vital Bar Style & Shrine Trophy Upgrades
        val vitalStyleOptions = parseSettingsBlockRadios(doc, "Vital Bar Style", "vitalstyle")
        val trophyUpgradeOptions = parseSettingsBlockRadios(doc, "Shrine Trophy Upgrades", "trophyupgrade")

        // Quickbar Slots (#settings_quickbar)
        val quickbarSlots = parseSettingsSelectSlots(doc.select("#settings_quickbar tr"))

        // Auto-Cast Slots (#settings_autocast) + Upkeep (#settings_upkeep)
        val autocastSlots = parseSettingsSelectSlots(doc.select("#settings_autocast tr"))
        val autocastUpkeep = doc.selectFirst("#settings_upkeep")?.text()?.trim().orEmpty()

        // Auto-Sell / Auto-Salvage (#settings_autosalvage)
        val autoSalvageRows = mutableListOf<AutoSalvageRow>()
        doc.select("#settings_autosalvage tr").forEach { tr ->
            val tds = tr.select("td")
            if (tds.size < 3) return@forEach
            val equipName = tds[0].text().trim()
            val sellSelect = tds[1].selectFirst("select") ?: return@forEach
            val salvageSelect = tds[2].selectFirst("select") ?: return@forEach
            val sellOpts = parseSelectOptions(sellSelect)
            val salvageOpts = parseSelectOptions(salvageSelect)
            val sellSelected = sellSelect.selectFirst("option[selected]")?.attr("value")
                ?: sellOpts.firstOrNull()?.value.orEmpty()
            val salvageSelected = salvageSelect.selectFirst("option[selected]")?.attr("value")
                ?: salvageOpts.firstOrNull()?.value.orEmpty()
            if (equipName.isNotBlank()) {
                autoSalvageRows += AutoSalvageRow(
                    equipName = equipName,
                    sellFieldName = sellSelect.attr("name").trim(),
                    selectedSellValue = sellSelected,
                    sellOptions = sellOpts,
                    salvageFieldName = salvageSelect.attr("name").trim(),
                    selectedSalvageValue = salvageSelected,
                    salvageOptions = salvageOpts,
                )
            }
        }

        return CharacterSettingsPage(
            isLoggedIn = true,
            challengeLevels = challengeLevels,
            displayTitles = displayTitles,
            useCustomFont = useCustomFont,
            fontFace = fontFace,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            fontOffset = fontOffset,
            eqsAbility = eqsAbility,
            eqsItem = eqsItem,
            eqsSkillbar = eqsSkillbar,
            vitalStyleOptions = vitalStyleOptions,
            trophyUpgradeOptions = trophyUpgradeOptions,
            quickbarSlots = quickbarSlots,
            autocastSlots = autocastSlots,
            autocastUpkeep = autocastUpkeep,
            autoSalvageRows = autoSalvageRows,
            rawFormDefaults = rawDefaults,
            preservedExtraFieldCount = extraFieldCount,
            serverMessage = extractServerMessage(doc),
        )
    }

    private fun parseSettingsSelectSlots(rows: List<Element>): List<SettingsSelectSlot> {
        val result = mutableListOf<SettingsSelectSlot>()
        rows.forEach { tr ->
            val tds = tr.select("td")
            if (tds.size < 2) return@forEach
            val label = tds[0].text().trim()
            val select = tds[1].selectFirst("select") ?: return@forEach
            val fieldName = select.attr("name").trim()
            if (fieldName.isBlank()) return@forEach
            val options = parseSelectOptions(select)
            val selectedVal = select.selectFirst("option[selected]")?.attr("value")
                ?: options.firstOrNull()?.value.orEmpty()
            result += SettingsSelectSlot(
                fieldName = fieldName,
                label = label.ifBlank { fieldName },
                selectedValue = selectedVal,
                options = options,
            )
        }
        return result
    }

    private fun parseSelectOptions(select: Element): List<SettingsSelectOption> {
        return select.select("option").map { opt ->
            SettingsSelectOption(
                value = opt.attr("value").trim(),
                label = opt.text().trim(),
            )
        }
    }

    private fun parseSettingsBlockRadios(
        doc: Document,
        blockHeading: String,
        inputName: String,
    ): List<SettingsRadioOption> {
        val block = doc.select(".settings_block").firstOrNull { b ->
            b.text().contains(blockHeading, ignoreCase = true)
        } ?: return emptyList()

        val result = mutableListOf<SettingsRadioOption>()
        var idx = 0
        block.select("label.lr").forEach { label ->
            val radio = label.selectFirst("input[type=radio][name=$inputName]")
                ?: label.selectFirst("input[type=radio]")
            val value = radio?.attr("value")?.takeIf { it.isNotBlank() } ?: idx.toString()
            val text = label.text().trim()
            if (text.isNotBlank()) {
                result += SettingsRadioOption(
                    value = value,
                    label = text,
                    selected = radio?.hasAttr("checked") == true,
                )
                idx++
            }
        }
        return result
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

    private fun firstIntMatch(text: String, regexes: List<Regex>): Int? {
        for (rx in regexes) {
            val found = rx.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (found != null) return found
        }
        return null
    }
}

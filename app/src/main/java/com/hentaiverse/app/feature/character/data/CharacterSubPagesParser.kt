package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.hv.ItemPriceRepository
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
)

data class BattleSlotEntry(
    val slotLabel: String,
    val slotId: Int,
    val itemId: String,
    val itemName: String,
)

data class CharacterInventoryPage(
    val isLoggedIn: Boolean = true,
    val items: List<InventoryItemEntry> = emptyList(),
    val battleSlots: List<BattleSlotEntry> = emptyList(),
)

// ─── Abilities Models (ss=ab) ─────────────────────────────────────────────────

data class AbilitySlotEntry(
    val slotId: String,
    val group: String,
    val name: String,
    val description: String,
    val effectText: String,
    val statusText: String,
    val isLocked: Boolean,
    val isEmpty: Boolean,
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
)

data class CharacterAbilitiesPage(
    val isLoggedIn: Boolean = true,
    val abilityPoints: Int? = null,
    val masteryPoints: Int? = null,
    val slots: List<AbilitySlotEntry> = emptyList(),
    val abilities: List<AbilityEntry> = emptyList(),
    val serverMessage: String? = null,
)

// ─── Training Models (ss=tr) ──────────────────────────────────────────────────

data class ActiveTrainingInfo(
    val name: String,
    val remainingText: String,
    val cancelId: String? = null,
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
            val rawId = nameEl.id().removePrefix("item_").takeIf { it.isNotBlank() && it != nameEl.id() }
                ?: Regex("""set_item\((\d+)\)""").find(nameEl.attr("onclick"))?.groupValues?.getOrNull(1)
                ?: ""
            val qty = tds[1].text().replace(",", "").trim().toLongOrNull() ?: 0L
            items += InventoryItemEntry(
                itemId = rawId,
                name = name,
                quantity = qty,
                category = categorizeItem(name, rawId),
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

    fun parseAbilities(html: String): CharacterAbilitiesPage {
        if (html.isBlank()) return CharacterAbilitiesPage()
        val doc = Jsoup.parse(html)
        if (isLoggedOut(doc)) return CharacterAbilitiesPage(isLoggedIn = false)

        val pageText = doc.selectFirst("#ability_outer")?.text() ?: doc.text()
        val abilityPoints = firstIntMatch(pageText, abilityPointsRegexes)
        val masteryPoints = firstIntMatch(pageText, masteryPointsRegexes)

        val slots = mutableListOf<AbilitySlotEntry>()
        doc.select(".ability_slotbar [id^=slot_], .ability_slotbar [onclick*=slot]").forEach { el ->
            val rawId = el.id().removePrefix("slot_").takeIf { it.isNotBlank() && it != el.id() }
                ?: onclickNumRegex.find(el.attr("onclick"))?.groupValues?.getOrNull(1)
                ?: ""
            if (rawId.isBlank() || slots.any { it.slotId == rawId }) return@forEach
            val onclick = el.attr("onclick")
            val isLocked = onclick.contains("unlock_slot", ignoreCase = true)
            val parsedArgs = parseOverabilityArgs(el.attr("onmouseover"))
            val name = parsedArgs.getOrNull(1).orEmpty()
            val desc = parsedArgs.getOrNull(2).orEmpty()
            val effect = parsedArgs.getOrNull(3)?.let { Jsoup.parse(it).text().trim() }.orEmpty()
            val status = parsedArgs.getOrNull(4).orEmpty()
            val group = slotGroupName(rawId.toIntOrNull() ?: 0)
            slots += AbilitySlotEntry(
                slotId = rawId,
                group = group,
                name = name,
                description = desc,
                effectText = effect,
                statusText = status,
                isLocked = isLocked,
                isEmpty = name.isBlank() && !isLocked,
            )
        }

        val abilitiesByKey = linkedMapOf<String, AbilityEntry>()
        val nonSlotAbilityEls = doc.select("[onmouseover*=overability]")
            .filter { el -> el.parents().none { it.hasClass("ability_slotbar") } }

        val candidateEls = if (nonSlotAbilityEls.isNotEmpty()) nonSlotAbilityEls else doc.select("[onmouseover*=overability]")
        candidateEls.forEach { el ->
            val args = parseOverabilityArgs(el.attr("onmouseover"))
            val name = args.getOrNull(1)?.trim().orEmpty()
            if (name.isBlank()) return@forEach
            val desc = args.getOrNull(2)?.trim().orEmpty()
            val effect = args.getOrNull(3)?.let { Jsoup.parse(it).text().trim() }.orEmpty()
            val status = args.getOrNull(4)?.trim().orEmpty()
            val onclick = el.attr("onclick")
            val argId = args.getOrNull(0)?.trim()?.takeIf { it.isNotBlank() && it != "0" }
            val clickId = onclickNumRegex.find(onclick)?.groupValues?.getOrNull(1)
            val elemId = el.id().removePrefix("ab_").removePrefix("ability_").removePrefix("slot_")
                .takeIf { it.all(Char::isDigit) && it.isNotBlank() }
            val abilityId = clickId ?: argId ?: elemId.orEmpty()
            val isMaxed = status.contains("Maximum", ignoreCase = true)
            val canUpgrade = !isMaxed && abilityId.isNotBlank() && (
                onclick.contains("unlock", ignoreCase = true) ||
                    onclick.contains("upgrade", ignoreCase = true) ||
                    status.contains("/") ||
                    status.contains("Unlock", ignoreCase = true)
                )
            val group = inferAbilityGroup(el, abilityId.toIntOrNull() ?: 0)
            val key = name.lowercase()
            val existing = abilitiesByKey[key]
            if (existing == null || (!existing.canUpgrade && canUpgrade)) {
                abilitiesByKey[key] = AbilityEntry(
                    id = abilityId,
                    name = name,
                    description = desc,
                    effectText = effect,
                    statusText = status,
                    group = group,
                    canUpgrade = canUpgrade,
                    isMaxed = isMaxed,
                )
            }
        }

        return CharacterAbilitiesPage(
            isLoggedIn = true,
            abilityPoints = abilityPoints,
            masteryPoints = masteryPoints,
            slots = slots,
            abilities = abilitiesByKey.values.toList(),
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
        val nameMatch = Regex("""(?:Currently training|Training)\s*:?\s*([A-Za-z][A-Za-z0-9 '\-]+?)(?:\s*\(|\s*[-–]|\s*Time|\s*$|!)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
        val remainingMatch = Regex("""(\d+\s*(?:hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?:\s*(?:and|,)?\s*\d+\s*(?:minutes?|mins?|m|seconds?|secs?|s))*)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()

        return ActiveTrainingInfo(
            name = nameMatch?.takeIf { it.isNotBlank() } ?: "Training in Progress",
            remainingText = remainingMatch ?: text,
            cancelId = cancelId,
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
            rawFormDefaults = rawDefaults,
            preservedExtraFieldCount = extraFieldCount,
            serverMessage = extractServerMessage(doc),
        )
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

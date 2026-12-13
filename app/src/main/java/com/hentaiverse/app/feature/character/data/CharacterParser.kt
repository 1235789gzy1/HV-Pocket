package com.hentaiverse.app.feature.character.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses https://hentaiverse.org/?s=Character&ss=ch.
 *
 * Verified against live DOM (`step_12.json`):
 * - #navbar: #stamina_readout, #level_readout, #world_readout
 * - #persona_form: select[name=persona_set] option
 * - #persona_used
 * - #attr_table tr: 6 attribute rows (str/dex/agi/end/int/wis)
 *   - td[0]: name
 *   - td[1] (#<key>_display): base
 *   - td[2]: redBonus (+50)
 *   - td[3]: blueBonus (+0)
 *   - td[4] (#<key>_dec): dec image
 *   - td[5] (#<key>_text): pending
 *   - td[6] (#<key>_inc): inc.png / inc_d.png
 *   - td[7] (#<key>_left): EXP cost
 * - #attr_outer form: hidden inputs for submitting attribute allocation
 * - #eqch_right: combat stat sections
 */
@Singleton
class CharacterParser @Inject constructor() {

    private val attrKeys = listOf("str", "dex", "agi", "end", "int", "wis")

    fun parse(html: String, baseUri: String = "https://hentaiverse.org/?s=Character&ss=ch"): CharacterOverviewPage {
        if (html.isBlank()) return CharacterOverviewPage(isLoggedIn = false)
        val doc = Jsoup.parse(html, baseUri)

        // Check if currently locked in battle (HV forces battle screen on any URL)
        val isInBattle = doc.selectFirst("#battle_top, #pane_vitals, #textlog") != null
        if (isInBattle) {
            return CharacterOverviewPage(isLoggedIn = true, isInBattle = true)
        }

        val isLoggedIn = doc.selectFirst("#navbar") != null && !doc.location().contains("login=1")
        if (!isLoggedIn) {
            return CharacterOverviewPage(isLoggedIn = false)
        }

        val stamina = doc.selectFirst("#stamina_readout")?.text()?.trim()
            ?.replace(Regex("""^Stamina:\s*""", RegexOption.IGNORE_CASE), "")
            ?.ifBlank { "—" } ?: "—"
        val staminaStatusText = doc.selectFirst("#stamina_readout img[title]")?.attr("title")?.trim().orEmpty()
        val staminaDrainWarning = doc.select("#stamina_readout [title]")
            .map { it.attr("title").trim() }
            .firstOrNull {
                it.contains("riddle accuracy", ignoreCase = true) ||
                    it.contains("increased stamina drain", ignoreCase = true)
            }.orEmpty()

        // Navbar warnings (#stamina_restore > div > div, plus any warning text/title in #stamina_readout / #navbar)
        val rawWarnings = linkedSetOf<String>()
        doc.select("#stamina_restore > div > div").forEach { div ->
            if (div.selectFirst("form#recoverform") == null) {
                val txt = div.text().trim()
                if (txt.isNotBlank()) rawWarnings.add(txt)
            }
        }
        doc.select("#stamina_readout [title]").forEach { el ->
            val t = el.attr("title").trim()
            if (t.isNotBlank() &&
                !t.startsWith("Stamina", ignoreCase = true) &&
                !t.contains("riddle accuracy", ignoreCase = true) &&
                !t.contains("increased stamina drain", ignoreCase = true)
            ) {
                rawWarnings.add(t)
            }
        }

        val hasUnreadMail = doc.selectFirst("img[src*=ygm.png], img[alt*=You Got Mail], [title*=You Got Mail]") != null ||
            rawWarnings.any { it.contains("You Got Mail", ignoreCase = true) || it.contains("unread mail", ignoreCase = true) }

        val rawLevelText = doc.selectFirst("#level_readout")?.text()?.trim()?.ifBlank { "—" } ?: "—"
        val levelMatch = Regex("""(?:^|\s)(Normal|Hard|Nightmare|Hell|Nintendo|IWBTH|PFUDOR)\s+Lv\.?\s*(\d+)$""", RegexOption.IGNORE_CASE)
            .find(rawLevelText)
            ?: Regex("""^(.+?)\s+Lv\.?\s*(\d+)$""", RegexOption.IGNORE_CASE).find(rawLevelText)
        val rawBeforeLevel = if (levelMatch != null && levelMatch.range.first > 0) {
            rawLevelText.substring(0, levelMatch.range.first).trim()
        } else ""
        if (rawBeforeLevel.isNotBlank()) {
            rawWarnings.add(rawBeforeLevel)
        }
        val difficultyName = levelMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val levelNumber = levelMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
            ?: Regex("""Lv\.?\s*(\d+)""", RegexOption.IGNORE_CASE).find(rawLevelText)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val levelOnlyText = levelNumber?.let { "Lv.$it" } ?: rawLevelText
        val levelText = if (difficultyName.isNotBlank() && levelNumber != null) "$difficultyName Lv.$levelNumber" else rawLevelText

        // Parse #level_details ("7,607,691,046,990 / 7,827,749,064,427" + "Next: 220,058,017,437")
        val levelDetailsText = doc.selectFirst("#level_details")?.text()?.trim().orEmpty()
        val expPairMatch = Regex("""([0-9,]+)\s*/\s*([0-9,]+)""").find(levelDetailsText)
        val totalExp = expPairMatch?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
        val nextLevelTotalExp = expPairMatch?.groupValues?.getOrNull(2)?.replace(",", "")?.toLongOrNull()
        val expToNextLevel = Regex("""Next:\s*([0-9,]+)""", RegexOption.IGNORE_CASE)
            .find(levelDetailsText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
            ?: if (totalExp != null && nextLevelTotalExp != null) (nextLevelTotalExp - totalExp).coerceAtLeast(0L) else null

        val worldName = doc.selectFirst("#world_readout")?.text()?.trim()?.ifBlank { "Persistent" } ?: "Persistent"
        val worldSeasonText = doc.select("#world_text p")
            .map { it.text().trim() }
            .firstOrNull { it.contains("Season", ignoreCase = true) }
            .orEmpty()

        // Personas
        val personaForm = doc.selectFirst("#persona_form")
        val personas = personaForm?.select("select[name=persona_set] option")?.map { opt ->
            PersonaOption(
                id = opt.attr("value"),
                name = opt.text().trim(),
                isSelected = opt.hasAttr("selected"),
            )
        }.orEmpty()
        val personaHidden = collectFormInputs(personaForm)
        val personaSlotsText = doc.selectFirst("#persona_used")?.text()?.trim().orEmpty()
        val canCreateClone = doc.selectFirst("#persona_new img[onclick*=do_persona_create_clone]") != null
        val canCreateBlank = doc.selectFirst("#persona_new img[onclick*=do_persona_create_blank]") != null

        // Primary Attributes
        val rows = doc.select("#attr_table tr")
        val attributes = mutableListOf<PrimaryAttributeItem>()
        var totalAllocCost = ""
        var usableExpText = ""
        var usableExp: Long? = null

        rows.forEachIndexed { idx, row ->
            val cells = row.select("td")
            if (cells.size >= 8 && idx < attrKeys.size) {
                val key = guessAttrKey(row, attrKeys[idx])
                val name = cells[0].text().trim()
                val base = cells[1].text().trim().replace(",", "").toIntOrNull() ?: 0
                val red = parseSignedInt(cells[2].text())
                val blue = parseSignedInt(cells[3].text())
                val decImg = cells[4].selectFirst("img")?.attr("src").orEmpty()
                val incImg = cells[6].selectFirst("img")?.attr("src").orEmpty()
                val cost = cells[7].text().trim()

                attributes += PrimaryAttributeItem(
                    key = key,
                    name = name,
                    base = base,
                    redBonus = red,
                    blueBonus = blue,
                    nextPointExpCost = cost,
                    canDecrement = !decImg.contains("_d."),
                    canIncrement = !incImg.contains("_d."),
                )
            } else if (cells.isNotEmpty()) {
                val rawRowText = row.text().trim()
                if (row.selectFirst("img[onclick], input[type=submit], img[src*=apply]") != null ||
                    rawRowText.any { it.isDigit() }
                ) {
                    totalAllocCost = rawRowText
                    val numMatch = Regex("""[\d,]+""").findAll(rawRowText).lastOrNull()?.value
                    if (!numMatch.isNullOrBlank()) {
                        usableExpText = numMatch
                        usableExp = numMatch.replace(",", "").toLongOrNull()
                    }
                }
            }
        }

        val attrForm = doc.selectFirst("#attr_outer form")
            ?: doc.select("form").firstOrNull { f ->
                f.select("input").any { inp ->
                    val n = (inp.attr("name") + " " + inp.id()).lowercase()
                    attrKeys.any { k -> n.contains(k) } || n.contains("attr") || n.contains("pa_")
                }
            }
        val attrHidden = collectAttrFormHiddenInputs(attrForm, html)
        val attrInputNames = resolveAttrInputNames(attrForm, html)
        val submitTotal = shouldSubmitTotalValue(attrForm, attributes, attrInputNames, html)

        val isekaiBonusText = doc.select("#eqch_left div")
            .firstOrNull { it.ownText().contains("Isekai bonus", ignoreCase = true) ||
                it.text().trim().startsWith("Isekai bonus", ignoreCase = true) }
            ?.text()?.trim().orEmpty()

        // Proficiencies (two tables in #eqch_left outside #attr_table)
        val profTables = doc.select("#eqch_left table").filter { it.id() != "attr_table" }
        val equipProf = parseTwoColTable(profTables.getOrNull(0))
        val magicProf = parseTwoColTable(profTables.getOrNull(1))

        // Combat Stats (#eqch_right or #stats_scrollable)
        val combatContainer = doc.selectFirst("#stats_scrollable") ?: doc.selectFirst("#eqch_stats, #eqch_right")
        val combatGroups = parseCombatStatGroups(combatContainer)

        return CharacterOverviewPage(
            isLoggedIn = true,
            isInBattle = false,
            stamina = stamina,
            staminaStatusText = staminaStatusText,
            staminaDrainWarning = staminaDrainWarning,
            navbarWarnings = rawWarnings.toList(),
            levelText = levelText,
            difficultyName = difficultyName,
            levelNumber = levelNumber,
            levelOnlyText = levelOnlyText,
            totalExp = totalExp,
            nextLevelTotalExp = nextLevelTotalExp,
            expToNextLevel = expToNextLevel,
            worldName = worldName,
            worldSeasonText = worldSeasonText,
            personas = personas,
            personaSlotsText = personaSlotsText,
            canCreatePersonaClone = canCreateClone,
            canCreatePersonaBlank = canCreateBlank,
            personaFormAction = resolveFormAction(personaForm, baseUri),
            personaHiddenInputs = personaHidden,
            attributes = attributes,
            usableExpText = usableExpText,
            usableExp = usableExp,
            totalAllocCostText = totalAllocCost,
            isekaiBonusText = isekaiBonusText,
            attrFormAction = resolveFormAction(attrForm, baseUri),
            attrHiddenInputs = attrHidden,
            attrInputNames = attrInputNames,
            attrSubmitTotalValue = submitTotal,
            equipmentProficiencies = equipProf,
            magicProficiencies = magicProf,
            combatStatGroups = combatGroups,
            hasUnreadMail = hasUnreadMail,
        )
    }

    private fun guessAttrKey(row: Element, fallback: String): String {
        val displayId = row.selectFirst("td[id$=_display]")?.id().orEmpty()
        return displayId.removeSuffix("_display").ifBlank { fallback }
    }

    private fun parseSignedInt(raw: String): Int {
        val cleaned = raw.trim().replace(",", "").replace("+", "")
        return cleaned.toIntOrNull() ?: 0
    }

    private fun collectFormInputs(form: Element?): Map<String, String> {
        if (form == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        form.select("input[name]").forEach { inp ->
            val name = inp.attr("name")
            if (name.isNotBlank()) {
                out[name] = inp.attr("value")
            }
        }
        return out
    }

    private fun resolveFormAction(form: Element?, fallbackUrl: String): String {
        val raw = form?.attr("action")?.trim().orEmpty()
        if (raw.isBlank()) return fallbackUrl
        return form?.absUrl("action")?.ifBlank { fallbackUrl } ?: fallbackUrl
    }

    /**
     * Resolves exact POST field names for str/dex/agi/end/int/wis by inspecting
     * form inputs and inline script assignments (`e("...")` / `getElementById("...")`),
     * falling back to standard HV names.
     */
    private fun resolveAttrInputNames(form: Element?, html: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val inputs = form?.select("input").orEmpty()
        val idToName = inputs.associate { inp ->
            inp.id() to inp.attr("name").ifBlank { inp.id() }
        }.filterKeys { it.isNotBlank() }
        val inputNames = inputs.mapNotNull { it.attr("name").ifBlank { null } }

        val attrScriptBlock = Regex("""function\s+do_attr_post\b[\s\S]*?\}""")
            .find(html)?.value ?: html

        attrKeys.forEach { key ->
            val fromInput = inputNames.firstOrNull { n ->
                val low = n.lowercase()
                low == key || low == "${key}_base" || low == "pa_$key" || low == "attr_$key" ||
                    low.startsWith("${key}_") || low.endsWith("_$key")
            }
            val fromScriptId = Regex("""(?:getElementById|\be)\(\s*['"]([^'"]*${key}[^'"]*)['"]\s*\)\.value""")
                .findAll(attrScriptBlock)
                .map { it.groupValues[1] }
                .firstOrNull { !it.endsWith("_display") && !it.endsWith("_text") && !it.endsWith("_left") }
            val fromScript = fromScriptId?.let { idToName[it] ?: it }

            result[key] = fromInput ?: fromScript ?: key
        }
        return result
    }

    /**
     * 收集 `#attr_outer form` 隐藏字段，并补充内联 `do_attr_post()` 脚本赋予的常量标识字段（如确认标志）。
     */
    private fun collectAttrFormHiddenInputs(form: Element?, html: String): Map<String, String> {
        val out = collectFormInputs(form).toMutableMap()
        if (form == null) return out
        val inputs = form.select("input")
        val idToName = inputs.associate { it.id() to it.attr("name").ifBlank { it.id() } }
            .filterKeys { it.isNotBlank() }
        val scriptBlock = Regex("""function\s+do_attr_post\b[\s\S]*?\}""").find(html)?.value ?: return out
        Regex("""(?:document\.getElementById|\be)\(\s*['"]([^'"]+)['"]\s*\)\.value\s*=\s*['"]([^'"]+)['"]""")
            .findAll(scriptBlock)
            .forEach { m ->
                val elemId = m.groupValues[1]
                val literalVal = m.groupValues[2]
                val isAttrField = attrKeys.any { elemId.contains(it, ignoreCase = true) }
                if (!isAttrField) {
                    val fieldName = idToName[elemId] ?: elemId
                    out[fieldName] = literalVal
                }
            }
        return out
    }

    private fun shouldSubmitTotalValue(
        form: Element?,
        attributes: List<PrimaryAttributeItem>,
        attrInputNames: Map<String, String>,
        html: String,
    ): Boolean {
        if (form != null && attributes.isNotEmpty()) {
            val matchesBase = attributes.any { attr ->
                if (attr.base <= 0) return@any false
                val inputName = attrInputNames[attr.key] ?: return@any false
                val initialVal = form.select("input[name=$inputName]").firstOrNull()?.attr("value")?.trim()
                initialVal == attr.base.toString()
            }
            if (matchesBase) return true
        }
        val scriptBlock = Regex("""function\s+do_attr_post\b[\s\S]*?\}""").find(html)?.value.orEmpty()
        return scriptBlock.contains("_display") || scriptBlock.contains("base_")
    }

    private fun parseTwoColTable(table: Element?): List<StatEntry> {
        if (table == null) return emptyList()
        return table.select("tr").mapNotNull { row ->
            val tds = row.select("td")
            if (tds.size < 2) return@mapNotNull null
            val k = tds[0].text().trim()
            val v = tds[1].text().trim()
            if (k.isBlank()) null else StatEntry(k, v)
        }
    }

    private fun parseCombatStatGroups(container: Element?): List<StatGroup> {
        if (container == null) return emptyList()
        val groups = mutableListOf<StatGroup>()
        val tables = container.select("table")
        tables.forEach { table ->
            val prevHeader = table.previousElementSibling()?.text()?.trim().orEmpty()
                .ifBlank { "Stats" }
            val entries = table.select("tr").mapNotNull { row ->
                val tds = row.select("td")
                if (tds.size < 2) return@mapNotNull null
                val valText = tds[0].text().trim()
                val labelText = tds[1].text().trim()
                if (labelText.isBlank()) null else StatEntry(label = labelText, value = valText)
            }
            if (entries.isNotEmpty()) {
                groups += StatGroup(title = prevHeader, entries = entries)
            }
        }
        return groups
    }
}

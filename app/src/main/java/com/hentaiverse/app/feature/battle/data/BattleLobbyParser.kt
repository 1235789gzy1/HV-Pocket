package com.hentaiverse.app.feature.battle.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析并构建 4 大战斗入口（竞技场 ss=ar、浴血擂台 ss=rb、压榨界 ss=gr、道具界 ss=iw）的真实入场请求。
 *
 * 提取目标页面中的 `<form>` 隐藏字段、`<img onclick>` / `<button>` 参数，以及内联 `<script>` 中的
 * `getElementById(...).value = ...` / `e(...).value = ...` 赋值逻辑，避免硬编码表单字段名。
 */
@Singleton
class BattleLobbyParser @Inject constructor() {

    fun parseRingOfBlood(html: String): ParsedArenaPage =
        parseArenaOrRoB(html, "https://hentaiverse.org/?s=Battle&ss=rb")

    fun parseGrindFest(html: String, baseUri: String = "https://hentaiverse.org/?s=Battle&ss=gr"): GrindFestPage {
        if (html.isBlank()) return GrindFestPage(isLoggedIn = false)
        val doc = Jsoup.parse(html, baseUri)
        if (isBattleDom(doc)) return GrindFestPage(isLoggedIn = true, isInBattle = true)
        if (!isLoggedInDom(doc)) return GrindFestPage(isLoggedIn = false)

        val container = doc.selectFirst("#grindfest") ?: doc.selectFirst("#mainpane") ?: doc.body()
        val infoLines = container?.text()
            ?.split(Regex("""\.\s+"""))
            ?.map { it.trim().trimEnd('.') + "." }
            ?.filter { it.length > 3 }
            .orEmpty()

        val trigger = container?.selectFirst(
            "img[onclick], img[src*=startgrindfest], input[type=submit], input[type=image], button"
        )
        val form = trigger?.closest("form")
            ?: doc.selectFirst("#initform")
            ?: container?.selectFirst("form:not(#recoverform):not(#persona_form)")
            ?: doc.select("form").firstOrNull {
                !it.id().equals("persona_form", ignoreCase = true) &&
                    !it.id().equals("recoverform", ignoreCase = true)
            }

        val imgSrc = trigger?.attr("src").orEmpty()
        val disabled = imgSrc.contains("_d.") || trigger?.hasAttr("disabled") == true
        val entryAction = if (!disabled) {
            extractEntryAction(trigger, form, doc, baseUri)
        } else null

        val err = extractErrorMessage(doc)
        return GrindFestPage(
            isLoggedIn = true,
            infoLines = infoLines,
            entryAction = entryAction,
            canStart = entryAction != null && !disabled,
            errorMessage = err,
        )
    }

    fun parseItemWorld(html: String, baseUri: String = "https://hentaiverse.org/?s=Battle&ss=iw"): ItemWorldPage {
        if (html.isBlank()) return ItemWorldPage(isLoggedIn = false)
        val doc = Jsoup.parse(html, baseUri)
        if (isBattleDom(doc)) return ItemWorldPage(isLoggedIn = true, isInBattle = true)
        if (!isLoggedInDom(doc)) return ItemWorldPage(isLoggedIn = false)

        val bodyText = doc.body()?.text().orEmpty()
        val availableSeeds = Regex("""Available World Seeds\s*:?\s*([\d,]+)""", RegexOption.IGNORE_CASE)
            .find(bodyText)?.groupValues?.getOrNull(1).orEmpty()

        // Filter links (?s=Battle&ss=iw&screen=itemworld&filter=...)
        val filters = doc.select("a[href*=filter=]")
            .mapNotNull { a ->
                val label = a.text().trim()
                val href = a.absUrl("href").ifBlank { a.attr("href") }
                if (label.isBlank() || href.isBlank()) return@mapNotNull null
                val selected = href == baseUri || a.hasClass("selected") || a.parent()?.hasClass("selected") == true
                ItemWorldFilter(label = label, url = href, isSelected = selected)
            }
            .distinctBy { it.url }

        // Locate confirm/enter form for Item World
        val confirmTrigger = doc.selectFirst(
            "#confirm_outer img[onclick], #confirm_outer input[type=submit], #confirm_outer input[type=image], " +
                "#equipaction img[onclick], img[src*=enteritemworld], input[type=submit], input[type=image]"
        )
        val confirmForm = confirmTrigger?.closest("form")
            ?: doc.selectFirst("#confirm_outer form, #equipaction form")
            ?: doc.select("form").firstOrNull { f ->
                f.select("input").any { inp ->
                    val n = (inp.attr("name") + " " + inp.id()).lowercase()
                    n.contains("equip") || n.contains("eid") || n.contains("itemworld") || n.contains("select")
                }
            }
        val baseAction = extractEntryAction(confirmTrigger, confirmForm, doc, baseUri)
        val equipParamName = resolveEquipFieldName(confirmForm, confirmTrigger, doc.html())

        val rows = doc.select("#equiplist tr[onmouseover*=hover_equip], #equiplist tr[onclick]")
        val items = rows.mapNotNull { row ->
            val attrs = row.attr("onmouseover") + " " + row.attr("onclick")
            val eid = Regex("""(?:hover_equip|equips\.set|select_equip|toggle_equip)\(\s*(\d+)""")
                .find(attrs)?.groupValues?.getOrNull(1)
                ?: row.selectFirst("input[name*=eq], input[type=radio], input[type=checkbox]")?.attr("value")?.ifBlank { null }
                ?: row.attr("data-eid").ifBlank { null }
                ?: return@mapNotNull null

            val tds = row.select("td")
            val name = row.selectFirst(".lc, .eqdp, td:first-child")?.text()?.trim()
                ?: tds.firstOrNull()?.text()?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null

            val upgradeText = tds.getOrNull(1)?.text()?.trim().orEmpty()
            val seedCost = Regex("""(\d[\d,]*)\s*(?:World )?Seeds?""", RegexOption.IGNORE_CASE)
                .find(row.text())?.groupValues?.getOrNull(1).orEmpty()

            val itemAction = baseAction?.let { act ->
                val merged = act.params.toMutableMap()
                merged[equipParamName] = eid
                act.copy(params = merged)
            } ?: BattleEntryAction(
                actionUrl = baseUri,
                isPost = true,
                params = mapOf(equipParamName to eid),
            )

            ItemWorldEquipItem(
                eid = eid,
                name = name,
                upgradeText = upgradeText,
                seedCost = seedCost,
                entryAction = itemAction,
            )
        }

        return ItemWorldPage(
            isLoggedIn = true,
            availableSeeds = availableSeeds,
            filters = filters,
            items = items,
            errorMessage = extractErrorMessage(doc),
        )
    }

    private fun resolveEquipFieldName(form: Element?, trigger: Element?, html: String): String {
        val inputs = form?.select("input").orEmpty()
        val candidate = inputs.firstOrNull { inp ->
            val n = inp.attr("name").lowercase()
            n.contains("select_equip") || n == "eid" || n == "eqid" || n.contains("equip")
        }?.attr("name")
        if (!candidate.isNullOrBlank()) return candidate

        val onclickText = trigger?.attr("onclick").orEmpty() + "\n" + html
        val idFromScript = Regex("""(?:getElementById|\be)\(\s*['"]([^'"]*(?:equip|eid)[^'"]*)['"]\s*\)\.value""")
            .find(onclickText)?.groupValues?.getOrNull(1)
        if (!idFromScript.isNullOrBlank()) {
            val matchedInputName = inputs.firstOrNull { it.id() == idFromScript }?.attr("name")
            if (!matchedInputName.isNullOrBlank()) return matchedInputName
            return idFromScript
        }
        return "select_equip"
    }

    companion object {

        fun isBattleDom(doc: Document): Boolean =
            doc.selectFirst("#battle_top, #pane_vitals, #textlog") != null

        fun isLoggedInDom(doc: Document): Boolean =
            doc.selectFirst("#navbar") != null && !doc.location().contains("login=1")

        fun extractErrorMessage(doc: Document): String? {
            val msg = doc.selectFirst("#messagebox, .messagebox, #riddlemaster, .error")
                ?.text()?.trim()?.ifBlank { null }
            if (msg != null) return msg
            val text = doc.body()?.text().orEmpty()
            val patterns = listOf(
                Regex("""You cannot start[^.]*\.""", RegexOption.IGNORE_CASE),
                Regex("""You do not have enough[^.]*\.""", RegexOption.IGNORE_CASE),
                Regex("""Insufficient[^.]*\.""", RegexOption.IGNORE_CASE),
            )
            return patterns.firstNotNullOfOrNull { it.find(text)?.value?.trim() }
        }

        fun parseArenaOrRoB(html: String, baseUri: String): ParsedArenaPage {
            if (html.isBlank()) return ParsedArenaPage(isLoggedIn = false)
            val doc = Jsoup.parse(html, baseUri)
            if (isBattleDom(doc)) return ParsedArenaPage(isLoggedIn = true, isInBattle = true)
            if (!isLoggedInDom(doc)) return ParsedArenaPage(isLoggedIn = false)

            val table = doc.select("#arena_list").firstOrNull()
                ?: doc.select("table").firstOrNull { t ->
                    t.select("th, td").any { c ->
                        val txt = c.text()
                        txt.contains("Min Level") || txt.contains("EXP Mod")
                    }
                }

            val challenges = table?.select("tr")?.mapNotNull { row ->
                val cells = row.select("td")
                if (cells.size < 6) return@mapNotNull null
                val name = cells[0].text().trim()
                if (name.isBlank()) return@mapNotNull null

                val triggerCell = cells.getOrNull(7) ?: row
                val trigger = triggerCell.selectFirst("img[onclick], input[type=submit], input[type=image], button, a[href]")
                    ?: row.selectFirst("img[onclick], input[type=submit], input[type=image], button")
                val imgSrc = trigger?.attr("src").orEmpty()
                val disabled = imgSrc.contains("_d.") || trigger?.hasAttr("disabled") == true
                val form = trigger?.closest("form")
                    ?: table.closest("form")
                    ?: doc.selectFirst("#initform")
                    ?: doc.select("#arena_outer form, #rob_outer form").firstOrNull {
                        !it.id().equals("recoverform", ignoreCase = true)
                    }
                    ?: doc.select("form").firstOrNull {
                        !it.id().equals("persona_form", ignoreCase = true) &&
                            !it.id().equals("recoverform", ignoreCase = true)
                    }

                val entryAction = if (!disabled && trigger != null) {
                    extractEntryAction(trigger, form, doc, baseUri)
                } else null

                ArenaChallenge(
                    name = name,
                    highestClear = cells.getOrNull(1)?.text()?.trim().orEmpty(),
                    minLevel = cells.getOrNull(2)?.text()?.trim().orEmpty(),
                    rounds = cells.getOrNull(3)?.text()?.trim()?.toIntOrNull() ?: 0,
                    expMod = cells.getOrNull(4)?.text()?.trim().orEmpty(),
                    entryCost = cells.getOrNull(5)?.text()?.trim().orEmpty(),
                    clearBonus = cells.getOrNull(6)?.text()?.trim().orEmpty(),
                    entryAction = entryAction,
                    isEnabled = !disabled && entryAction != null,
                )
            } ?: emptyList()

            val tokensMatch = Regex("""You have\s+([\d,]+)\s+tokens? of blood""", RegexOption.IGNORE_CASE)
                .find(doc.body()?.text().orEmpty())
            val tokens = tokensMatch?.groupValues?.getOrNull(1).orEmpty()

            return ParsedArenaPage(
                isLoggedIn = true,
                challenges = challenges,
                tokensOfBlood = tokens,
                errorMessage = extractErrorMessage(doc),
            )
        }

        /**
         * 从触发元素（img/button/input/a）及其所属或关联的 `<form>` / 内联 JS 中提取入场请求。
         */
        fun extractEntryAction(
            trigger: Element?,
            form: Element?,
            doc: Document,
            baseUri: String,
        ): BattleEntryAction? {
            if (trigger == null && form == null) return null

            // 1. Direct <a href> link
            if (trigger != null && trigger.tagName().equals("a", ignoreCase = true)) {
                val href = trigger.absUrl("href").ifBlank { trigger.attr("href") }
                if (href.isNotBlank() && !href.startsWith("javascript:", ignoreCase = true)) {
                    return BattleEntryAction(actionUrl = href, isPost = false)
                }
            }

            // 2. Collect onclick + referenced function body
            val onclick = trigger?.attr("onclick").orEmpty()
            val locationMatch = Regex("""(?:document|window)\.location(?:\.href)?\s*=\s*['"]([^'"]+)['"]""")
                .find(onclick)?.groupValues?.getOrNull(1)
            if (!locationMatch.isNullOrBlank()) {
                val resolved = resolveRelativeUrl(baseUri, locationMatch)
                return BattleEntryAction(actionUrl = resolved, isPost = false)
            }

            // Expand onclick function calls using inline <script>
            val scriptText = doc.select("script").joinToString("\n") { it.data() }
            val resolvedCode = expandOnclickCalls(onclick, scriptText)

            // 若脚本明确提交指定表单（如 e("initform").submit()），优先以该表单为准，避免误取顶部 #recoverform
            val submittedFormId = Regex("""(?:document\.getElementById|\be)\(\s*['"]([^'"]+)['"]\s*\)\.submit\s*\(""")
                .find(resolvedCode)?.groupValues?.getOrNull(1)
            val resolvedForm = submittedFormId?.let { doc.getElementById(it) } ?: form

            val params = linkedMapOf<String, String>()
            val idToName = linkedMapOf<String, String>()

            resolvedForm?.select("input[name], select[name]")?.forEach { el ->
                val name = el.attr("name")
                val id = el.id()
                if (id.isNotBlank() && name.isNotBlank()) idToName[id] = name
                if (name.isBlank()) return@forEach

                when {
                    el.tagName().equals("select", ignoreCase = true) -> {
                        val sel = el.selectFirst("option[selected]") ?: el.selectFirst("option")
                        params[name] = sel?.attr("value").orEmpty()
                    }
                    el.attr("type").equals("checkbox", ignoreCase = true) ||
                        el.attr("type").equals("radio", ignoreCase = true) -> {
                        if (el.hasAttr("checked")) params[name] = el.attr("value").ifBlank { "on" }
                    }
                    else -> {
                        params[name] = el.attr("value")
                    }
                }
            }

            if (trigger != null) {
                val tName = trigger.attr("name")
                if (tName.isNotBlank()) {
                    if (trigger.attr("type").equals("image", ignoreCase = true)) {
                        params["${tName}.x"] = "1"
                        params["${tName}.y"] = "1"
                    } else {
                        params[tName] = trigger.attr("value").ifBlank { "1" }
                    }
                }
            }

            // Parse assignments like e("startchallenge").value = "42" or document.getElementById('foo').value = 1
            Regex("""(?:document\.getElementById|\be)\(\s*['"]([^'"]+)['"]\s*\)\.value\s*=\s*['"]?([^'";)\s]+)['"]?""")
                .findAll(resolvedCode)
                .forEach { m ->
                    val elemId = m.groupValues[1]
                    val value = m.groupValues[2]
                    val fieldName = idToName[elemId] ?: elemId
                    params[fieldName] = value
                }

            val actionUrl = resolvedForm?.absUrl("action")?.ifBlank { baseUri }
                ?: resolvedForm?.attr("action")?.takeIf { it.isNotBlank() }?.let { resolveRelativeUrl(baseUri, it) }
                ?: baseUri
            val isPost = !(resolvedForm?.attr("method")?.equals("get", ignoreCase = true) ?: false)

            if (resolvedForm == null && params.isEmpty() && onclick.isBlank()) return null
            return BattleEntryAction(actionUrl = actionUrl, isPost = isPost, params = params)
        }

        private fun expandOnclickCalls(onclick: String, scriptText: String): String {
            if (onclick.isBlank()) return ""
            val sb = StringBuilder(onclick)
            val callMatch = Regex("""([A-Za-z_$][\w$]*)\(([^)]*)\)""").findAll(onclick)
            callMatch.forEach { m ->
                val fnName = m.groupValues[1]
                val argsRaw = m.groupValues[2]
                val fnPattern = Regex("""function\s+$fnName\s*\(([^)]*)\)\s*\{([\s\S]*?)\}""")
                val fnMatch = fnPattern.find(scriptText) ?: return@forEach
                val argNames = fnMatch.groupValues[1].split(",").map { it.trim() }.filter { it.isNotBlank() }
                val argVals = argsRaw.split(",").map { it.trim().trim('\'', '"') }
                var body = fnMatch.groupValues[2]
                argNames.forEachIndexed { idx, argName ->
                    val argVal = argVals.getOrNull(idx) ?: return@forEachIndexed
                    body = body.replace(Regex("""\b${Regex.escape(argName)}\b"""), "'$argVal'")
                }
                sb.append('\n').append(body)
            }
            return sb.toString()
        }

        private fun resolveRelativeUrl(baseUri: String, path: String): String {
            if (path.startsWith("http://") || path.startsWith("https://")) return path
            val origin = Regex("""^(https?://[^/]+)""").find(baseUri)?.groupValues?.getOrNull(1) ?: "https://hentaiverse.org"
            return when {
                path.startsWith("/") -> "$origin$path"
                path.startsWith("?") -> "$origin/$path"
                else -> "$origin/$path"
            }
        }
    }
}

package com.hentaiverse.app.feature.battle.data

import com.hentaiverse.app.feature.character.data.HvCustomFontHelper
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

        val container = doc.selectFirst("#grindfest") ?: doc.selectFirst("#tower") ?: doc.selectFirst("#mainpane") ?: doc.body()
        val infoLines = container?.text()
            ?.split(Regex("""\.\s+"""))
            ?.map { it.trim().trimEnd('.') + "." }
            ?.filter { it.length > 3 }
            .orEmpty()

        val trigger = container?.selectFirst(
            "img[onclick], img[src*=startgrindfest], img[src*=starttower], input[type=submit], input[type=image], button"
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
        // 塔楼状态信息可能位于 #grindfest / #tower 容器之外（如独立面板或 #mainpane 其他区域），
        // 直接从整页 body 文本提取，避免局部容器文本非空却不包含状态行导致漏解析。
        val bodyText = doc.body()?.text().orEmpty().ifBlank { container?.text().orEmpty() }
        val towerStatus = parseTowerStatus(bodyText)
        val needsCustomFont = towerStatus == null && HvCustomFontHelper.isBitmapFontDom(doc)
        return GrindFestPage(
            isLoggedIn = true,
            infoLines = infoLines,
            towerStatus = towerStatus,
            needsCustomFont = needsCustomFont,
            entryAction = entryAction,
            canStart = entryAction != null && !disabled && towerStatus?.isDailyLimitReached != true,
            errorMessage = err,
        )
    }

    private fun parseTowerStatus(rawText: String): TowerStatus? {
        if (rawText.isBlank()) return null
        // Jsoup 会把 HTML 中的 &nbsp; 解码为 \u00A0，而 JVM 默认 \s 不匹配 \u00A0，必须先归一化为空格
        val normalized = rawText
            .replace('\u00A0', ' ')
            .replace('\u2007', ' ')
            .replace('\u202F', ' ')
            .replace(Regex("""[\u200B-\u200D\uFEFF]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val ranking = TOWER_RANKING_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val floorMatch = TOWER_FLOOR_REGEX.find(normalized)
        val currentFloor = floorMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val rounds = floorMatch?.groupValues?.getOrNull(2)?.trim().orEmpty()
        val diffMatch = TOWER_DIFF_LEVEL_REGEX.find(normalized)
        val difficulty = diffMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val monsterLevel = diffMatch?.groupValues?.getOrNull(2)?.trim().orEmpty()
        val dailyAttempts = TOWER_DAILY_ATTEMPTS_REGEX.find(normalized)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""\s*\/\s*"""), " / ")?.trim().orEmpty()
        val dailyClears = TOWER_DAILY_CLEARS_REGEX.find(normalized)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""\s*\/\s*"""), " / ")?.trim().orEmpty()
        val status = TowerStatus(
            ranking = ranking,
            currentFloor = currentFloor,
            rounds = rounds,
            difficulty = difficulty,
            monsterLevel = monsterLevel,
            dailyAttempts = dailyAttempts,
            dailyClears = dailyClears,
        )
        return status.takeIf { it.hasAny }
    }

    fun parseItemWorld(html: String, baseUri: String = "https://hentaiverse.org/?s=Battle&ss=iw"): ItemWorldPage {
        if (html.isBlank()) return ItemWorldPage(isLoggedIn = false)
        val doc = Jsoup.parse(html, baseUri)
        if (isBattleDom(doc)) return ItemWorldPage(isLoggedIn = true, isInBattle = true)
        if (!isLoggedInDom(doc)) return ItemWorldPage(isLoggedIn = false)

        val bodyText = doc.body()?.text().orEmpty()
        val rawScripts = doc.select("script").joinToString("\n") { it.data() }
        val availableSeeds = Regex("""Available World Seeds\s*:?\s*([\d,]+)""", RegexOption.IGNORE_CASE)
            .find(bodyText)?.groupValues?.getOrNull(1)
            ?: Regex(""""has_worldseeds"\s*:\s*(\d+)""").find(rawScripts)?.groupValues?.getOrNull(1)
            ?: Regex(""""65001"\s*:\s*\{\s*"n"\s*:\s*"World Seed"\s*,\s*"c"\s*:\s*(\d+)""")
                .find(rawScripts)?.groupValues?.getOrNull(1)
            ?: ""

        // 从内联 eqitems JSON 中提取每件装备所需的 World Seeds 数量与关卡回合数
        val seedCostByEid = mutableMapOf<String, String>()
        Regex(""""(\d+)"\s*:\s*\{[^{}]*"m"\s*:\s*\{[^{}]*\}\s*,\s*"p"\s*:\s*\{([^}]*)\}""")
            .findAll(rawScripts)
            .forEach { m ->
                val itemEid = m.groupValues[1]
                val pBody = m.groupValues[2]
                val reqSeeds = Regex(""""req_worldseeds"\s*:\s*(\d+)""").find(pBody)?.groupValues?.getOrNull(1)
                val rounds = Regex(""""rounds"\s*:\s*(\d+)""").find(pBody)?.groupValues?.getOrNull(1)
                val parts = buildList {
                    if (!rounds.isNullOrBlank()) add("$rounds Rounds")
                    if (!reqSeeds.isNullOrBlank()) add("$reqSeeds World Seeds")
                }
                if (parts.isNotEmpty()) {
                    seedCostByEid[itemEid] = parts.joinToString(" · ")
                }
            }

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
                .find(row.text())?.groupValues?.getOrNull(1)
                ?: seedCostByEid[eid].orEmpty()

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
        // HV 道具界真实表单字段是 <input name="eqids[]" type="checkbox" value="<eid>">
        val candidate = inputs.firstOrNull { inp ->
            val n = inp.attr("name").lowercase()
            n == "eqids[]" || n.startsWith("eqid") || n.contains("select_equip") || n == "eid" || n.contains("equip")
        }?.attr("name")
        if (!candidate.isNullOrBlank()) return candidate

        val onclickText = trigger?.attr("onclick").orEmpty() + "\n" + html
        val idFromScript = Regex("""(?:getElementById|\be)\(\s*['"]([^'"]*(?:equip|eid|eqid)[^'"]*)['"]\s*\)\.value""")
            .find(onclickText)?.groupValues?.getOrNull(1)
        if (!idFromScript.isNullOrBlank()) {
            val matchedInputName = inputs.firstOrNull { it.id() == idFromScript }?.attr("name")
            if (!matchedInputName.isNullOrBlank()) return matchedInputName
            return idFromScript
        }
        return "eqids[]"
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

            var tableNotice: String? = null
            val challenges = table?.select("tr")?.mapNotNull { row ->
                val rawCells = row.select("td")
                if (rawCells.isEmpty()) return@mapNotNull null
                // 低等级或暂无可用关卡时，HV 会在 #arena_list 里输出整行合并单元格提示
                // 例如 <td colspan="8">There are no challenges available at your level. Check back later!</td>
                if (rawCells.size == 1) {
                    val notice = rawCells[0].text().trim()
                    if (notice.isNotBlank()) tableNotice = notice
                    return@mapNotNull null
                }
                if (rawCells.size < 4) return@mapNotNull null
                val logicalCols = expandRowCells(rawCells)
                if (logicalCols.size < 6) return@mapNotNull null

                val name = logicalCols.getOrNull(0)?.text()?.trim().orEmpty()
                if (name.isBlank() || name.equals("Challenge", ignoreCase = true)) return@mapNotNull null

                val triggerCell = logicalCols.getOrNull(7) ?: rawCells.lastOrNull() ?: row
                val trigger = triggerCell.selectFirst(
                    "img[onclick], input[type=submit], input[type=image], button, a[href], [onclick]"
                ) ?: row.selectFirst("img[onclick], input[type=submit], input[type=image], button")
                val anyImg = triggerCell.selectFirst("img")
                val imgSrc = (trigger ?: anyImg)?.attr("src").orEmpty()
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

                val entryCostText = logicalCols.getOrNull(5)?.text()?.trim().orEmpty()
                val clearBonusText = logicalCols.getOrNull(6)?.text()?.trim().orEmpty()

                ArenaChallenge(
                    name = name,
                    highestClear = logicalCols.getOrNull(1)?.text()?.trim().orEmpty(),
                    minLevel = logicalCols.getOrNull(2)?.text()?.trim().orEmpty(),
                    rounds = logicalCols.getOrNull(3)?.text()?.trim()?.toIntOrNull() ?: 0,
                    expMod = logicalCols.getOrNull(4)?.text()?.trim().orEmpty(),
                    entryCost = entryCostText,
                    clearBonus = clearBonusText,
                    entryAction = entryAction,
                    isEnabled = !disabled && entryAction != null,
                )
            } ?: emptyList()

            val tokensMatch = Regex("""You have\s+([\d,]+)\s+tokens? of blood""", RegexOption.IGNORE_CASE)
                .find(doc.body()?.text().orEmpty())
            val tokens = tokensMatch?.groupValues?.getOrNull(1).orEmpty()

            val resolvedNotice = extractErrorMessage(doc) ?: tableNotice

            val needsCustomFont = challenges.isEmpty() && HvCustomFontHelper.isBitmapFontDom(doc)

            return ParsedArenaPage(
                isLoggedIn = true,
                challenges = challenges,
                tokensOfBlood = tokens,
                errorMessage = resolvedNotice,
                needsCustomFont = needsCustomFont,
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

        /**
         * 将 `<td>` 列表按 `colspan` 展开为逻辑列位（跨列的后续占位为 null），
         * 避免冷却行 `<td colspan="2">Cooldown: ...</td>` 或锁定行错位/丢失触发列。
         */
        private fun expandRowCells(rawCells: List<Element>): List<Element?> {
            val cols = ArrayList<Element?>(rawCells.size + 2)
            for (cell in rawCells) {
                val span = cell.attr("colspan").trim().toIntOrNull()?.coerceIn(1, 12) ?: 1
                cols.add(cell)
                repeat(span - 1) { cols.add(null) }
            }
            return cols
        }

        private fun expandOnclickCalls(onclick: String, scriptText: String): String {
            if (onclick.isBlank()) return ""
            val sb = StringBuilder(onclick)
            val callMatch = Regex("""([A-Za-z_$][\w$]*)\(([^)]*)\)""").findAll(onclick)
            callMatch.forEach { m ->
                val fnName = m.groupValues[1]
                val argsRaw = m.groupValues[2]
                val (argNames, rawBody) = extractJsFunction(scriptText, fnName) ?: return@forEach
                val argVals = argsRaw.split(",").map { it.trim().trim('\'', '"') }
                var body = rawBody
                argNames.forEachIndexed { idx, argName ->
                    val argVal = argVals.getOrNull(idx) ?: return@forEachIndexed
                    body = body.replace(Regex("""\b${Regex.escape(argName)}\b"""), "'$argVal'")
                }
                sb.append('\n').append(body)
            }
            return sb.toString()
        }

        /** 按花括号配对深度提取完整 JS 函数体，避免内嵌 `if (...) { ... }` 截断后续 `.submit()`。 */
        private fun extractJsFunction(scriptText: String, fnName: String): Pair<List<String>, String>? {
            val header = Regex("""function\s+${Regex.escape(fnName)}\s*\(([^)]*)\)\s*\{""")
                .find(scriptText) ?: return null
            val argNames = header.groupValues[1].split(",").map { it.trim() }.filter { it.isNotBlank() }
            val bodyStart = header.range.last + 1
            var depth = 1
            var idx = bodyStart
            while (idx < scriptText.length && depth > 0) {
                when (scriptText[idx]) {
                    '{' -> depth++
                    '}' -> depth--
                }
                idx++
            }
            val bodyEnd = if (depth == 0) idx - 1 else scriptText.length
            return argNames to scriptText.substring(bodyStart, bodyEnd)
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

        private val TOWER_RANKING_REGEX = Regex(
            """(?:Your\s+)?Ranking\s*:?\s*(#?\d[\d,]*(?:st|nd|rd|th)?|Unranked|N/A|None|-)""",
            RegexOption.IGNORE_CASE,
        )
        private val TOWER_FLOOR_REGEX = Regex(
            """(?:Current\s+)?Floor\s*:?\s*(\d+)(?:\s*\(\s*(\d+)\s*Rounds?\s*\))?""",
            RegexOption.IGNORE_CASE,
        )
        private val TOWER_DIFF_LEVEL_REGEX = Regex(
            """([A-Za-z]+(?:\s+[A-Za-z]+)?)\s*,\s*Monster\s+Level\s*:?\s*(\d+)""",
            RegexOption.IGNORE_CASE,
        )
        private val TOWER_DAILY_ATTEMPTS_REGEX = Regex(
            """(?:Daily\s+)?Attempts\s*:?\s*(\d+\s*/\s*\d+)""",
            RegexOption.IGNORE_CASE,
        )
        private val TOWER_DAILY_CLEARS_REGEX = Regex(
            """(?:Daily\s+)?Clears\s*:?\s*(\d+\s*/\s*\d+)""",
            RegexOption.IGNORE_CASE,
        )
    }
}

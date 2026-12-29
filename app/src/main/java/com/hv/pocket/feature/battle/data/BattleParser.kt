package com.hv.pocket.feature.battle.data

import com.hv.pocket.core.hv.SkillTargetRegistry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析战斗页面 https://hentaiverse.org/（进入遭遇战后即战斗界面）。
 *
 * 实测结构：
 *  - #pane_vitals  玩家 HP/MP/SP（#vrhd/#vrm/#vrs）
 *  - #pane_action  6 个基础动作（ckey_attack 等）
 *  - #quickbar .btqs  快捷技能槽（空槽无 onclick）
 *  - [id^=ikey]  战斗物品
 *  - [id^=mkey]  敌人（commit_target(N)）
 *  - #textlog td  战斗日志（tlb=加粗，tl=普通）
 */
@Singleton
class BattleParser @Inject constructor() {

    fun parse(html: String, baseUri: String = "https://hentaiverse.org/"): BattlePage {
        val doc = Jsoup.parse(html, baseUri)
        return parseDocument(doc, html, baseUri)
    }

    /**
     * 战斗页高频路径专用：同一份 HTML 只做一次 Jsoup 解析，同时产出结算快照与页面模型。
     * 之前 `BattleSnapshot.fromHtml` 与 `parse` 各自 `Jsoup.parse` 一次，等于把整页解析了两遍。
     */
    internal fun parseWithSnapshot(
        html: String,
        baseUri: String = "https://hentaiverse.org/",
    ): Pair<BattleSnapshot, BattlePage> {
        val doc = Jsoup.parse(html, baseUri)
        return BattleSnapshot.fromDocument(doc) to parseDocument(doc, html, baseUri)
    }

    /**
     * 直接解析 HV `POST /json` 返回的增量 DOM 片段（对齐官方 `hvc.js` `process_action`），
     * 正常回合仅需 1 次网络往返即可更新全部战斗面板，省去多余的整页 `GET /`。
     *
     * 返回 null 表示需要回退整页 `GET /`（出现 `error` / `reload` / `pane_completion` / 小马验证 / 缺少核心面板）。
     */
    internal fun parseActionJsonResponse(
        jsonBody: String,
        previousPage: BattlePage,
        baseUri: String = "https://hentaiverse.org/",
    ): Pair<BattleSnapshot, BattlePage>? {
        val trimmed = jsonBody.trim()
        if (!trimmed.startsWith("{")) return null
        val root = runCatching { Json.parseToJsonElement(trimmed) }.getOrNull() as? JsonObject ?: return null

        fun nonBlankString(key: String): String? {
            val el = root[key] ?: return null
            if (el is JsonNull) return null
            return (el as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }

        // 错误、要求重载、轮次结束/胜负面板、或小马验证 -> 回退整页 GET
        if (root["error"] != null && root["error"] !is JsonNull) return null
        if (root["reload"] != null && root["reload"] !is JsonNull) return null
        if (nonBlankString("pane_completion") != null) return null
        if (trimmed.contains("riddlemaster", ignoreCase = true) || trimmed.contains("riddleform", ignoreCase = true)) {
            return null
        }

        val vitalsHtml = nonBlankString("pane_vitals")
        val monsterHtml = nonBlankString("pane_monster")
        if (vitalsHtml == null && monsterHtml == null) return null

        val effectsHtml = nonBlankString("pane_effects")
        val actionHtml = nonBlankString("pane_action")
        val quickbarHtml = nonBlankString("pane_quickbar")
        val skillsHtml = nonBlankString("table_skills")
        val magicHtml = nonBlankString("table_magic")
        val itemHtml = nonBlankString("pane_item")

        // 按 hvc.js 逻辑将本回合新增 textlog 倒序拼成 #textlog 表格（最新行在前）
        val textlogArray = root["textlog"] as? JsonArray
        val textlogRowsHtml = buildString {
            if (textlogArray != null && textlogArray.isNotEmpty()) {
                for (i in textlogArray.lastIndex downTo 0) {
                    val obj = textlogArray[i] as? JsonObject ?: continue
                    val t = (obj["t"] as? JsonPrimitive)?.contentOrNull ?: continue
                    val c = (obj["c"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    append("<tr><td class=\"tl").append(c).append("\">").append(t).append("</td></tr>")
                }
                append("<tr><td class=\"tls\"></td></tr>")
            }
        }

        val syntheticHtml = buildString(capacity = trimmed.length + 256) {
            append("<html><body>")
            if (vitalsHtml != null) append("<div id=\"pane_vitals\">").append(vitalsHtml).append("</div>")
            if (effectsHtml != null) append("<div id=\"pane_effects\">").append(effectsHtml).append("</div>")
            if (actionHtml != null) append("<div id=\"pane_action\">").append(actionHtml).append("</div>")
            if (quickbarHtml != null) {
                if (quickbarHtml.contains("id=\"quickbar\"", ignoreCase = true) ||
                    quickbarHtml.contains("id='quickbar'", ignoreCase = true)
                ) {
                    append("<div id=\"pane_quickbar\">").append(quickbarHtml).append("</div>")
                } else {
                    append("<div id=\"pane_quickbar\"><div id=\"quickbar\">").append(quickbarHtml).append("</div></div>")
                }
            }
            if (skillsHtml != null) append("<table id=\"table_skills\">").append(skillsHtml).append("</table>")
            if (magicHtml != null) append("<table id=\"table_magic\">").append(magicHtml).append("</table>")
            if (itemHtml != null) append("<div id=\"pane_item\">").append(itemHtml).append("</div>")
            if (monsterHtml != null) append("<div id=\"pane_monster\">").append(monsterHtml).append("</div>")
            if (textlogRowsHtml.isNotEmpty()) append("<table id=\"textlog\">").append(textlogRowsHtml).append("</table>")
            append("</body></html>")
        }

        val doc = Jsoup.parse(syntheticHtml, baseUri)
        val newLogEntries = if (textlogRowsHtml.isNotEmpty()) parseLog(doc) else emptyList()
        val mergedLog = (newLogEntries + previousPage.log).take(200)
        val playerEffects = if (effectsHtml != null) {
            parseEffectsFromImgs(doc.select("#pane_effects img"))
        } else {
            previousPage.playerEffects
        }
        val vitals = if (vitalsHtml != null) {
            parseVitals(
                doc = doc,
                playerEffects = playerEffects,
                logEntries = mergedLog,
                previousSpiritActive = previousPage.vitals.spiritStanceActive,
                fallbackExpPercent = previousPage.vitals.expPercent,
            )
        } else {
            previousPage.vitals.copy(
                spiritStanceActive = parseSpiritStanceActive(
                    doc = doc,
                    playerEffects = playerEffects,
                    logEntries = mergedLog,
                    fallbackActive = previousPage.vitals.spiritStanceActive,
                ),
            )
        }
        val cooldowns = BattleCooldowns.fromLog(doc)
        val quickSkills = if (quickbarHtml != null) {
            parseQuickSkills(doc, cooldowns)
        } else {
            previousPage.quickSkills
        }
        val actions = if (actionHtml != null) {
            parseActions(doc)
        } else {
            previousPage.actions
        }
        val items = if (itemHtml != null) {
            parseItems(doc)
        } else {
            previousPage.items
        }
        val spawnFromNewLog = parseSpawnedMonstersFromLog(newLogEntries)
        val enemies = if (monsterHtml != null) {
            val rawEnemies = parseEnemies(doc)
            val prevByTarget = previousPage.enemies.associateBy { it.targetIndex }
            rawEnemies.map { enemy ->
                val spawned = spawnFromNewLog[enemy.targetIndex]
                val prev = prevByTarget[enemy.targetIndex]?.takeIf {
                    it.name.equals(enemy.name, ignoreCase = true)
                }
                enemy.copy(
                    monsterId = spawned?.monsterId ?: prev?.monsterId,
                    maxHp = spawned?.maxHp ?: prev?.maxHp,
                )
            }
        } else {
            previousPage.enemies
        }
        val monsterRefMaxHp = if (spawnFromNewLog.isNotEmpty()) {
            computeMonsterRefMaxHp(enemies, spawnFromNewLog)
        } else {
            previousPage.monsterRefMaxHp ?: computeMonsterRefMaxHp(enemies, emptyMap())
        }
        val spells = if (magicHtml != null || skillsHtml != null) {
            parseSpells(doc, quickSkills)
        } else {
            previousPage.spells
        }
        val sparkTriggered = previousPage.sparkTriggered || detectSparkTriggered(doc, newLogEntries)

        val actionSnapshot = BattleSnapshot.fromActionResponse(trimmed)
        if (actionSnapshot.isFinal || actionSnapshot.nextRound || actionSnapshot.isRiddle) {
            return null
        }

        val updatedPage = previousPage.copy(
            isInBattle = true,
            vitals = vitals,
            playerEffects = playerEffects,
            sparkTriggered = sparkTriggered,
            actions = actions,
            quickSkills = quickSkills,
            items = items,
            enemies = enemies,
            monsterRefMaxHp = monsterRefMaxHp,
            spells = spells,
            log = mergedLog,
            riddle = null,
        )
        return actionSnapshot to updatedPage
    }

    /** 复用已解析的 [doc]，避免重复解析。 */
    fun parseDocument(
        doc: Document,
        html: String,
        baseUri: String = "https://hentaiverse.org/",
    ): BattlePage {
        val riddle = parseRiddle(doc, baseUri)
        // 战斗所属世界：以实际页面为准（异世界爬塔时也可能通过通知进入主世界遭遇战）。
        val isIsekaiWorld = baseUri.contains("/isekai", ignoreCase = true) ||
            doc.selectFirst("#world_readout")?.text()?.contains("Isekai", ignoreCase = true) == true ||
            doc.selectFirst("form[action*=/isekai]") != null
        val isInBattle = doc.selectFirst("#textlog") != null || doc.selectFirst("#pane_vitals") != null
        if (!isInBattle) return BattlePage(isInBattle = false, isIsekaiWorld = isIsekaiWorld, riddle = riddle)

        val quickSkills = parseQuickSkills(doc, BattleCooldowns.fromLog(doc))
        val playerEffects = parseEffectsFromImgs(doc.select("#pane_effects img"))
        val logEntries = parseLog(doc)
        val sparkTriggered = detectSparkTriggered(doc, logEntries)
        val spawnMap = parseSpawnedMonstersFromLog(logEntries)
        val enemies = parseEnemies(doc).map { enemy ->
            val spawned = spawnMap[enemy.targetIndex]
            if (spawned != null) {
                enemy.copy(monsterId = spawned.monsterId, maxHp = spawned.maxHp)
            } else {
                enemy
            }
        }
        val monsterRefMaxHp = computeMonsterRefMaxHp(enemies, spawnMap)
        return BattlePage(
            isInBattle = true,
            isIsekaiWorld = isIsekaiWorld,
            battleToken = parseBattleToken(html),
            vitals = parseVitals(doc, playerEffects, logEntries),
            playerEffects = playerEffects,
            sparkTriggered = sparkTriggered,
            actions = parseActions(doc),
            quickSkills = quickSkills,
            items = parseItems(doc),
            enemies = enemies,
            monsterRefMaxHp = monsterRefMaxHp,
            spells = parseSpells(doc, quickSkills),
            log = logEntries,
            riddle = riddle,
        )
    }

    /** 从内联脚本 `var battle_token = "..."` 解析战斗会话 token。 */
    private fun parseBattleToken(html: String): String =
        Regex("""var battle_token\s*=\s*"([^"]+)"""").find(html)?.groupValues?.get(1).orEmpty()

    private fun parseVitals(
        doc: Document,
        playerEffects: List<BattleEffect>,
        logEntries: List<BattleLogEntry>,
        previousSpiritActive: Boolean = false,
        fallbackExpPercent: Float? = null,
    ): BattleVitals {
        val (ocPercent, ocOrbs) = parseOvercharge(doc)
        // 斗气：`#vrc` / `#dvrc` 直接给出 0..250 的百分比数值，比条宽/点数更精确。
        val ocFromReadout = doc.selectFirst("#vrc, #dvrc")?.text()
            ?.filter { it.isDigit() }
            ?.toIntOrNull()
            ?.coerceIn(0, 250)
        // 兼容经典/现代两种血条样式（#vrhd/#dvrhd 与 #vrhb/#dvrhb/#vrh/#dvrh），并跳过空文本节点
        fun firstNonBlankText(vararg selectors: String): String =
            selectors.firstNotNullOfOrNull { sel ->
                doc.selectFirst(sel)?.text()?.trim()?.takeIf { it.isNotEmpty() }
            }.orEmpty()
        return BattleVitals(
            hp = firstNonBlankText("#vrhd", "#dvrhd", "#vrhb", "#dvrhb", "#vrh", "#dvrh"),
            mp = firstNonBlankText("#vrm", "#dvrm", "#vrmb", "#dvrmb"),
            sp = firstNonBlankText("#vrs", "#dvrs", "#vrsb", "#dvrsb"),
            hpPercent = parsePlayerBarPercent(doc, "#vbh", "img[src$=green.png]"),
            mpPercent = parsePlayerBarPercent(doc, "#vbm", "img[src$=bar_blue.png]"),
            spPercent = parsePlayerBarPercent(doc, "#vbs", "img[src$=bar_red.png]"),
            overchargePercent = ocFromReadout ?: ocPercent,
            overchargeOrbs = if (ocFromReadout != null) ocFromReadout / 25f else ocOrbs,
            spiritStanceActive = parseSpiritStanceActive(doc, playerEffects, logEntries, previousSpiritActive),
            expPercent = parseExpBarPercent(doc) ?: fallbackExpPercent,
        )
    }

    /** 解析战斗页底部 `#expbar` 经验条进度（外框 1238px，左右各 2px 边框，内槽满格 1234px）。 */
    private fun parseExpBarPercent(doc: Document): Float? {
        val expBar = doc.selectFirst("#expbar") ?: return null
        val style = expBar.attr("style")
        val px = Regex("""width\s*:\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(style)?.groupValues?.get(1)?.toFloatOrNull() ?: return null
        return (px / 1234f).coerceIn(0f, 1f)
    }

    /**
     * 灵动架势是否已开启（对齐 HV 官方图标及 jpx / Monsterbation 脚本判定）：
     * - `#ckey_spirit` 图标：`spirit_a.png` = 已开启（Active）；`spirit_s.png` = 可开启未开启；`spirit_n.png` = 未开启。
     * - 当局部 JSON 片段未携带 `#ckey_spirit` 时，回退检查状态栏效果、全量战斗日志与上一回合状态，
     *   避免日志超过 30 行后下一回合图标自动熄灭。
     */
    private fun parseSpiritStanceActive(
        doc: Document,
        playerEffects: List<BattleEffect>,
        logEntries: List<BattleLogEntry>,
        fallbackActive: Boolean = false,
    ): Boolean {
        val spiritEl = doc.selectFirst("#ckey_spirit")
        if (spiritEl != null) {
            val rawHtml = spiritEl.outerHtml()
            if (rawHtml.contains("spirit_a.png", ignoreCase = true)) return true
            if (rawHtml.contains("spirit_s.png", ignoreCase = true) ||
                rawHtml.contains("spirit_n.png", ignoreCase = true)
            ) {
                return false
            }
        }
        if (playerEffects.any { it.name.trim().equals("Spirit Stance", ignoreCase = true) }) return true
        // #textlog 最新一回合在前：扫描全量可见日志取最近一条切换记录
        for (entry in logEntries) {
            val raw = entry.raw.trim()
            if (raw.contains("Spirit Stance Engaged", ignoreCase = true)) return true
            if (raw.contains("Spirit Stance Disabled", ignoreCase = true)) return false
            if (raw.contains("Spirit Stance Exhausted", ignoreCase = true)) return false
        }
        return fallbackActive
    }

    /** 解析斗气值（bar_orange.png 进度条模式 或 #vcp 血条上方小黄点模式，满值 10 颗 / 250%）。 */
    private fun parseOvercharge(doc: Document): Pair<Int, Float> {
        val orangeBar = doc.selectFirst("img[src$=bar_orange.png]")
        if (orangeBar != null) {
            val px = Regex("""width\s*:\s*(\d+(?:\.\d+)?)""").find(orangeBar.attr("style"))
                ?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            val orbs = (px / 414f * 10f).coerceIn(0f, 10f)
            return ((orbs * 25f).toInt().coerceIn(0, 250)) to orbs
        }

        val vcp = doc.selectFirst("#vcp") ?: return 0 to 0f
        // Leaf dot <div> elements inside #vcp (skip outer wrapper divs that contain child divs)
        val leafDivs = vcp.select("div").filter { it !== vcp && it.select("div").size <= 1 }
        if (leafDivs.size > 1) {
            var orbs = 0f
            leafDivs.forEach { d ->
                orbs += if (d.hasClass("vcr")) 0.5f else 1f
            }
            orbs = orbs.coerceIn(0f, 10f)
            return ((orbs * 25f).toInt().coerceIn(0, 250)) to orbs
        }

        val widthDiv = vcp.selectFirst("div[style*=width]")
        if (widthDiv != null) {
            val px = Regex("""width\s*:\s*(\d+(?:\.\d+)?)""").find(widthDiv.attr("style"))
                ?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            val orbs = (px / 190f * 10f).coerceIn(0f, 10f)
            return ((orbs * 25f).toInt().coerceIn(0, 250)) to orbs
        }
        return 0 to 0f
    }

    /** 双条布局三条均为414px；标准布局生命496px、魔力和灵力207px。 */
    private fun parsePlayerBarPercent(doc: Document, id: String, altImgSelector: String): Int {
        val doubleId = "#d${id.removePrefix("#")}"
        val doubleBar = doc.selectFirst("$doubleId img")
        val standardBar = doc.selectFirst("$id img")
        val fallback = if (id == "#vbh") {
            doc.selectFirst("#pane_vitals img[src*=bar_dgreen], #pane_vitals img[src*=bar_green]")
        } else doc.selectFirst(altImgSelector)
        val img = doubleBar ?: standardBar ?: fallback ?: return 100
        val px = readBarWidthPx(img) ?: return 100
        val maxPx = when {
            doubleBar != null -> 414f
            id == "#vbh" -> 496f
            // 单条布局里蓝/红条的满值是 207px；只有明显超出时才按双条的 414 处理
            px > 207f -> 414f
            else -> 207f
        }
        return ((px / maxPx) * 100).toInt().coerceIn(0, 100)
    }

    /** 读取进度条像素宽度：内联 style → width 属性 → 最近一层带 px 宽度的父容器。 */
    private fun readBarWidthPx(img: org.jsoup.nodes.Element): Float? {
        val widthPattern = Regex("""width\s*:\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
        widthPattern.find(img.attr("style"))?.groupValues?.get(1)?.toFloatOrNull()?.let { return it }
        img.attr("width").toFloatOrNull()?.let { return it }
        var parent = img.parent()
        var hops = 0
        while (parent != null && hops < 2) {
            val px = widthPattern.find(parent.attr("style"))?.groupValues?.get(1)?.toFloatOrNull()
            if (px != null && px <= 600f) return px
            parent = parent.parent()
            hops++
        }
        return null
    }

    private fun parseActions(doc: Document): List<BattleAction> {
        return doc.select("#pane_action img[id^=ckey_]").mapNotNull { img ->
            val id = img.id()
            val onclick = img.attr("onclick")
            val key = Regex("""'(attack|skill|items|spirit|defend|focus)'""")
                .find(onclick)?.groupValues?.get(1) ?: return@mapNotNull null
            BattleAction(
                key = key,
                iconUrl = img.attr("src"),
            )
        }
    }

    private fun parseQuickSkills(doc: Document, cooldowns: BattleCooldowns): List<QuickSkill> {
        val knownIds = doc.select("#pane_magic .btsd, #pane_skill .btsd, #table_magic .btsd, #table_skill .btsd")
            .mapNotNull { spell ->
                val id = spell.id().toIntOrNull() ?: return@mapNotNull null
                val name = spellTooltip.find(spell.attr("onmouseover"))?.groupValues?.get(2)
                    ?: spell.selectFirst("div")?.text()?.trim()?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                name to id
            }.toMap()
        return doc.select("#quickbar .btqs").mapIndexedNotNull { slotIdx, el ->
            val onclick = el.attr("onclick")
            val onmouseover = el.attr("onmouseover")
            // 快捷栏可以放物品/卷轴/注射剂，它们的 tooltip 是 set_infopane_item(...)，
            // 归 parseItems 处理；若当技能解析会在快捷技能栏冒出 "105"、"6" 这类数字项，
            // 并且点击时会用错 mode（表现为物品按钮位置乱跳、使用失败）。
            if (onmouseover.contains("set_infopane_item", true) ||
                onmouseover.contains("set_infopane_powerup", true) ||
                onmouseover.contains("set_infopane_gem", true) ||
                el.selectFirst("[id^=ikey_]") != null
            ) return@mapIndexedNotNull null
            val modeAndIdMatch = quickSkillId.find(onclick)
            val fallbackId = if (modeAndIdMatch == null) {
                quickSkillFallbackId.find(onclick)?.groupValues?.get(1)?.toIntOrNull()
            } else null
            val activeId = modeAndIdMatch?.groupValues?.get(2)?.toIntOrNull() ?: fallbackId
            if (activeId != null && activeId in ITEM_SLOT_SKILL_IDS) return@mapIndexedNotNull null
            val actionMode = modeAndIdMatch?.groupValues?.get(1)?.lowercase()
                ?: if (onclick.contains("'skill'") || onclick.contains("\"skill\"")) "skill" else "magic"
            val tooltipName = spellTooltip.find(onmouseover)?.groupValues?.get(2)
            val name = tooltipName ?: activeId?.let { SKILL_NAMES[it] ?: it.toString() }
                ?: return@mapIndexedNotNull null // 没有技能信息的是空槽
            val skillId = activeId ?: knownIds[name] ?: SKILL_NAMES.entries.firstOrNull { it.value == name }?.key ?: 0
            val hotkeyImg = el.selectFirst("img.btqb")?.attr("src").orEmpty()
            val maxCooldown = if (tooltipName != null) {
                spellCooldown.find(onmouseover)?.groupValues?.get(1)?.toIntOrNull()
            } else null
            val cooldown = if (onclick.isBlank() && maxCooldown != null && tooltipName != null) {
                cooldowns.remaining(tooltipName, maxCooldown)
            } else null
            val parsedHotkey = Regex("""/y/ab/([a-z0-9]+)\.png""", RegexOption.IGNORE_CASE)
                .find(hotkeyImg)?.groupValues?.get(1)
                ?.takeIf { !it.equals("b", ignoreCase = true) }
                .orEmpty()
            // 释放目标以全局 SkillTargetRegistry 为准，页面 onclick / 法术分类只作为未收录技能的回退。
            // 这样逃跑(Flee)、自定义快捷栏技能都不会再被误判成「需要选怪」。
            val pageHint = onclick.contains("set_friendly_skill") ||
                SKILL_SCHOOL[skillId] == MagicSchool.CURATIVE ||
                SKILL_SCHOOL[skillId] == MagicSchool.SUPPORT
            val isFriendly = SkillTargetRegistry.isSelfCast(skillId, name, fallback = pageHint)
            QuickSkill(
                skillId = skillId,
                name = name,
                iconUrl = el.selectFirst("img.btqi")?.attr("src").orEmpty(),
                hotkey = parsedHotkey,
                isFriendly = isFriendly,
                isAvailable = activeId != null || (onclick.isNotBlank() && skillId > 0),
                cooldownTurns = cooldown,
                maxCooldownTurns = maxCooldown,
                actionMode = actionMode,
                slotIndex = slotIdx,
            )
        }
    }

    private val spellTooltip = Regex("""set_infopane_spell\(\s*(['"])([^'"]+)\1""")
    private val spellCooldown = Regex("""set_infopane_spell\([^)]*?,\s*(\d+)\s*\)""")
    private val quickSkillId = Regex("""['"](magic|skill)['"]\s*,\s*['"]?(\d+)['"]?""", RegexOption.IGNORE_CASE)
    private val quickSkillFallbackId = Regex("""set_(?:friendly|hostile)_skill\(\s*['"]?(\d+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val effectTooltipName = Regex("""set_infopane_effect\(\s*['"]([^'"]+)['"]""")
    private val effectTooltipDesc = Regex("""set_infopane_effect\(\s*['"][^'"]+['"]\s*,\s*'((?:\\'|[^'])*)'""")
    private val effectStacksRegex = Regex("""\(\s*x\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE)
    private val effectDurationOnly = Regex(""",\s*['"]?(\d+)['"]?\s*\)\s*;?\s*$""")
    private val effectDuration = Regex("""(?:\(x(\d+)\))?[^(]*,\s*(\d+)\s*\)""")
    /**
     * 火花真正救回玩家的日志（"You gain the effect Spark of Life." 只是开场常驻 buff，不算触发）。
     */
    private val sparkTriggerLogRegex = Regex(
        """(?:spark of life (?:restores|saves|brings|revives|triggers|pulls))|cloak of the fallen""",
        RegexOption.IGNORE_CASE,
    )
    private val itemId = Regex("""set_friendly_skill\(\s*['"]?(\d+)['"]?\s*\)""")

    /**
     * 快捷栏里可能放物品：普通槽 1..13（槽号）、卷轴 101..106、注射剂 201..206、宝石 999。
     * 这些不是技能，必须从快捷技能列表里剔除。
     */
    private val ITEM_SLOT_SKILL_IDS: Set<Int> = (1..13).toSet() + (101..106).toSet() + (201..206).toSet() + 999
    private val itemTooltip = Regex("""set_infopane_(?:item|powerup|gem)\(\s*(['"])([^'"]+)\1""")
    private val bitmapLetter = Regex("""c\d([a-z0-9])""", RegexOption.IGNORE_CASE)

    private fun parseItems(doc: Document): List<BattleItem> {
        return doc.select("[id^=ikey_]").mapNotNull { el ->
            val ikey = el.id()
            val onclick = el.attr("onclick")
            val activeSkillId = itemId.find(onclick)?.groupValues?.get(1)?.toIntOrNull()
            val name = itemTooltip.find(el.attr("onmouseover"))?.groupValues?.get(2)
                ?: el.selectFirst(".bti1")?.children()?.lastOrNull()?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: el.selectFirst(".fc2 div, .fcb div, div")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: el.text().trim().takeIf { it.isNotBlank() }
                ?: BattleNameTranslator.restoreBitmapItemName(
                    el.getAllElements().flatMap { it.classNames() }
                        .mapNotNull { bitmapLetter.matchEntire(it)?.groupValues?.get(1) }.joinToString(""),
                )
            if (name.isBlank()) return@mapNotNull null
            // 冷却中的槽位 HV 会保留 DOM 但去掉 set_friendly_skill / 变灰，
            // 因此可用性 = 有可提交的技能号 且 没有禁用样式线索。
            val slotDisabled = isItemSlotDisabled(el)
            BattleItem(
                ikey = ikey,
                name = name,
                skillId = activeSkillId ?: 0,
                isScroll = ikey.startsWith("ikey_s", ignoreCase = true),
                isInfusion = ikey.startsWith("ikey_n", ignoreCase = true),
                isAvailable = activeSkillId != null && !slotDisabled,
            )
        }.sortedBy { itemSlotOrder(it.ikey) }
    }

    /** 槽位是否呈现「不可用」外观（冷却中变灰 / 半透明 / disabled class）。 */
    private fun isItemSlotDisabled(el: org.jsoup.nodes.Element): Boolean {
        val styleChain = buildString {
            append(el.attr("style")).append(' ')
            el.parent()?.let { append(it.attr("style")).append(' ') }
        }
        val opacity = Regex("""opacity\s*:\s*(0?\.\d+|0)""", RegexOption.IGNORE_CASE).find(styleChain)
            ?.groupValues?.get(1)?.toFloatOrNull()
        if (opacity != null && opacity < 0.95f) return true
        val classChain = buildString {
            append(el.className()).append(' ')
            el.parent()?.let { append(it.className()) }
        }
        return Regex("""\b(disabled|todi|dim|inactive|unavailable)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(classChain)
    }

    /** 物品槽稳定排序：普通 1..N → 宝石 → 注入 N1..N6 → 卷轴 S1..S6，保证界面位置不随回合漂移。 */
    private fun itemSlotOrder(ikey: String): Int {
        val key = ikey.removePrefix("ikey_")
        val num = key.dropWhile { !it.isDigit() }.toIntOrNull() ?: 0
        return when {
            key.startsWith("p", ignoreCase = true) -> 900 + num
            key.startsWith("n", ignoreCase = true) -> 1000 + num
            key.startsWith("s", ignoreCase = true) -> 2000 + num
            else -> num
        }
    }

    private fun parseEnemies(doc: Document): List<BattleEnemy> {
        return doc.select("[id^=mkey_]").mapNotNull { el ->
            val onclick = el.attr("onclick")
            val targetIndex = Regex("""commit_target\((\d+)\)""").find(onclick)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@mapNotNull null
            val name = el.selectFirst(".btm3 .fc2 div, .btm3 div")?.text()?.trim().orEmpty()
            val hp = el.selectFirst(".btm2 .fc4 div, .btm2 div")?.text()?.trim().orEmpty()
            val effects = parseEffectsFromImgs(el.select(".btm6 img"))
            val bgColor = extractEliteBackgroundColor(el)
            val isElite = bgColor != null || name in KNOWN_ELITE_MONSTERS
            val hpStyle = el.selectFirst(".btm4 img[alt=health]")?.attr("style").orEmpty()
            val hpBarPx = parseBarWidthPx(hpStyle)
            BattleEnemy(
                name = name,
                hp = hp,
                targetIndex = targetIndex,
                effects = effects,
                // 凡是带有 commit_target(N) 的怪物在服务端仍处于存活可攻击状态；
                // 丝血怪（<0.83%）像素取整后可能得到 0%，这里下限钳位为 1%，避免规则引擎和 UI 误判为已死亡。
                hpPercent = ((hpBarPx * 100f / ENEMY_BAR_MAX_PX).toInt()).coerceIn(1, 100),
                hpBarPx = hpBarPx.coerceIn(0f, ENEMY_BAR_MAX_PX),
                mpPercent = parseBarPercent(el.selectFirst(".btm4 img[alt=magic]")?.attr("style").orEmpty()),
                spPercent = parseBarPercent(el.selectFirst(".btm4 img[alt=spirit]")?.attr("style").orEmpty()),
                isElite = isElite,
                eliteColorHex = bgColor,
            )
            // 按 commit_target 编号（A→B→C…）固定排序：HV 页面会随当前目标/死亡重排 DOM，
            // 直接沿用 DOM 顺序会让列表「乱跳」（刚打的怪跑到最前面）。
        }.sortedBy { it.targetIndex }
    }

    private fun extractEliteBackgroundColor(el: org.jsoup.nodes.Element): String? {
        val candidates = listOfNotNull(
            el.selectFirst(".btm2"),
            el.selectFirst(".btm1"),
            el,
            el.selectFirst(".btm3"),
        )
        for (node in candidates) {
            val style = node.attr("style")
            if (style.isBlank()) continue
            val bg = Regex("""background(?:-color)?\s*:\s*([^;]+)""", RegexOption.IGNORE_CASE)
                .find(style)?.groupValues?.get(1)?.trim() ?: continue
            if (bg.equals("none", ignoreCase = true) || bg.equals("transparent", ignoreCase = true)) continue
            val hex = Regex("""#[0-9a-fA-F]{6}\b""").find(bg)?.value
            if (hex != null) return hex
            val rgb = Regex("""rgb\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE).find(bg)
            if (rgb != null) {
                val r = rgb.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: continue
                val g = rgb.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: continue
                val b = rgb.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: continue
                return String.format("#%02X%02X%02X", r, g, b)
            }
            return "#FFA000"
        }
        return null
    }

    private data class SpawnedMonsterInfo(
        val targetIndex: Int,
        val monsterId: Int,
        val name: String,
        val maxHp: Int,
    )

    /**
     * 从战斗日志提取本轮怪物初始 MaxHP：
     * `Spawned Monster A: MID=208529 (Let Madvvv Eat More) LV=405 HP=155100`
     */
    private fun parseSpawnedMonstersFromLog(logEntries: List<BattleLogEntry>): Map<Int, SpawnedMonsterInfo> {
        if (logEntries.isEmpty()) return emptyMap()
        val result = linkedMapOf<Int, SpawnedMonsterInfo>()
        for (entry in logEntries) {
            val match = spawnedMonsterRegex.find(entry.raw) ?: continue
            val letter = match.groupValues[1].firstOrNull()?.uppercaseChar() ?: continue
            val targetIndex = (letter - 'A') + 1
            if (targetIndex <= 0 || targetIndex in result) continue
            val mid = match.groupValues[2].toIntOrNull() ?: continue
            val name = match.groupValues[3].trim()
            val maxHp = match.groupValues[4].toIntOrNull() ?: continue
            if (maxHp > 0) {
                result[targetIndex] = SpawnedMonsterInfo(targetIndex, mid, name, maxHp)
            }
        }
        return result
    }

    /**
     * 计算本轮血条缩放基准 MaxHP（对齐 MB：跳过精英/Boss，避免单个巨厚 Boss 把普通怪血条压成一条线；
     * 若本轮全为精英/Boss，则回退取全体最大 MaxHP）。
     */
    private fun computeMonsterRefMaxHp(
        enemies: List<BattleEnemy>,
        spawnMap: Map<Int, SpawnedMonsterInfo>,
    ): Int? {
        val eliteTargets = enemies.filter { it.isElite }.map { it.targetIndex }.toSet()
        val nonEliteMax = enemies.filterNot { it.isElite }.mapNotNull { it.maxHp }.maxOrNull()
            ?: spawnMap.values.filterNot { it.targetIndex in eliteTargets }.maxOfOrNull { it.maxHp }
        if (nonEliteMax != null && nonEliteMax > 0) return nonEliteMax
        return enemies.mapNotNull { it.maxHp }.maxOrNull()
            ?: spawnMap.values.maxOfOrNull { it.maxHp }
    }

    /** 从 "width:120px" 解析血条像素宽度（满值为 120px）。 */
    private fun parseBarWidthPx(style: String): Float =
        Regex("""width\s*:\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(style)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f

    /** 从 "width:120px" 解析血条百分比（满值为 120px）。 */
    private fun parseBarPercent(style: String): Int {
        val width = parseBarWidthPx(style)
        return ((width * 100f / ENEMY_BAR_MAX_PX).toInt()).coerceIn(0, 100)
    }

    /** 解析 Skillbook 法术（#pane_magic / #pane_skill 的 .btsd / .bts > div，提取第 3 参图标 ID）。 */
    private fun parseSpells(doc: Document, quickSkills: List<QuickSkill>): List<Spell> {
        val quickIconById = quickSkills.filter { it.skillId > 0 && it.iconUrl.isNotBlank() }
            .associate { it.skillId to it.iconUrl }
        val elements = doc.select(
            "#pane_magic .btsd, #pane_skill .btsd, #table_magic .btsd, #table_skill .btsd, #table_skills .btsd, " +
                "#pane_magic .bts > div, #pane_skill .bts > div, #table_magic .bts > div, #table_skill .bts > div, #table_skills .bts > div"
        )
        return elements.mapNotNull { el ->
            val skillId = el.id().toIntOrNull() ?: return@mapNotNull null
            val tooltip = el.attr("onmouseover")
            val name = spellTooltip.find(tooltip)?.groupValues?.get(2)
                ?: el.selectFirst("div")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: SKILL_NAMES[skillId] ?: return@mapNotNull null
            val iconUrl = el.selectFirst("img")?.attr("src")?.takeIf { it.isNotBlank() }
                ?: el.parent()?.selectFirst("img")?.attr("src")?.takeIf { it.isNotBlank() }
                ?: Regex("""url\(([^)]+)\)""").find(el.attr("style"))?.groupValues?.get(1)?.trim('"', '\'')
                ?: spellIcon.find(tooltip)?.groupValues?.get(1)?.let { "/y/a/$it.png" }
                ?: quickIconById[skillId]
                ?: ""
            val onclick = el.attr("onclick").trim()
            val modeAndIdMatch = quickSkillId.find(onclick)
            val isAvailable = onclick.isNotBlank() &&
                (modeAndIdMatch != null || quickSkillFallbackId.containsMatchIn(onclick))
            val actionMode = modeAndIdMatch?.groupValues?.get(1)?.lowercase()
                ?: if (onclick.contains("'skill'") || onclick.contains("\"skill\"")) "skill" else "magic"
            val school = SKILL_SCHOOL[skillId] ?: MagicSchool.OTHER
            // 同 QuickSkill：目标类型以全局注册表为准
            val isFriendly = SkillTargetRegistry.isSelfCast(
                skillId = skillId,
                name = name,
                fallback = onclick.contains("set_friendly_skill") ||
                    school == MagicSchool.CURATIVE ||
                    school == MagicSchool.SUPPORT,
            )
            Spell(
                skillId = skillId,
                name = name,
                iconUrl = iconUrl,
                school = school,
                isAvailable = isAvailable,
                isFriendly = isFriendly,
                actionMode = actionMode,
            )
        }.distinctBy { it.skillId }
    }

    /** set_infopane_spell(name, description, iconKey, mp, oc, cd) 的第 3 参数是图标文件名。 */
    private val spellIcon = Regex("""set_infopane_spell\(\s*'(?:\\'|[^'])*'\s*,\s*'(?:\\'|[^'])*'\s*,\s*'([\w-]+)'""")

    private companion object {
        /** 逃跑技能 ID（HV 快捷栏 qb: lock_action(this,1,'magic',1001)）。 */
        const val FLEE_SKILL_ID = 1001

        /** 敌人血条满宽（.btm4 .chbd img 的 width 满值）。 */
        const val ENEMY_BAR_MAX_PX = 120f

        /** 开局战斗日志刷怪记录：`Spawned Monster A: MID=208529 (Name) LV=405 HP=155100` */
        val spawnedMonsterRegex = Regex(
            """Spawned\s+Monster\s+([A-Z])\s*:\s*MID=(\d+)\s*\((.+?)\)\s+LV=\d+\s+HP=(\d+)""",
            RegexOption.IGNORE_CASE,
        )

        val KNOWN_ELITE_MONSTERS = setOf(
            "Manbearpig", "White Bunneh", "Mithra", "Dalek",
            "Konata", "Mikuru Asahina", "Ryouko Asakura", "Yuki Nagato",
            "Skuld", "Urd", "Verdandi", "Yggdrasil", "Real Life",
            "Flying Spaghetti Monster", "Invisible Pink Unicorn",
            "Drogon", "Rhaegal", "Viserion",
            "Angel Bunny", "Applejack", "Fluttershy", "Gummy",
            "Pinkie Pie", "Rarity", "Rainbow Dash", "Twilight Sparkle",
        )
    }

    private fun parseEffectsFromImgs(imgs: org.jsoup.select.Elements): List<BattleEffect> {
        return imgs.mapNotNull { img ->
            val hover = img.attr("onmouseover")
            val src = img.attr("src")
            val rawEffName = effectTooltipName.find(hover)?.groupValues?.get(1)?.trim()
                ?: img.attr("alt").trim().takeIf { it.isNotBlank() }
                ?: src.substringAfterLast('/').substringBefore('.').takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val stacks = effectStacksRegex.find(rawEffName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: effectStacksRegex.find(hover)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: effectStacksRegex.find(img.attr("alt"))?.groupValues?.getOrNull(1)?.toIntOrNull()
            val effName = rawEffName.replace(effectStacksRegex, "").trim().ifBlank { rawEffName }
            val duration = effectDurationOnly.find(hover.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: effectDuration.find(hover)?.groupValues?.getOrNull(2)?.toIntOrNull()
            val isAutocast = hover.contains("'autocast'", ignoreCase = true) ||
                hover.contains("\"autocast\"", ignoreCase = true)
            val description = effectTooltipDesc.find(hover)?.groupValues?.getOrNull(1)
                ?.replace("\\'", "'")?.trim().orEmpty()
            BattleEffect(
                name = effName,
                iconUrl = src,
                durationTurns = duration,
                stacks = stacks,
                isAutocast = isAutocast,
                description = description,
            )
        }
    }

    /**
     * 检测生命火花是否已被触发（爆火花）：
     * 1) 对齐 Monsterbation.user.js：生命条被替换为 `fallenshield.png`（陨落斗篷护盾）
     * 2) 玩家状态栏出现 Cloak of the Fallen
     * 3) 战斗日志出现火花真的「救回」的提示
     *
     * 注意：`Spark of Life` 本身是常驻 buff（战斗开场就会 "You gain the effect Spark of Life."），
     * 绝不能凭它存在就判定已触发，否则每场都会误暂停。
     */
    private fun detectSparkTriggered(doc: Document, logEntries: List<BattleLogEntry>): Boolean {
        val hasFallenShield = doc.selectFirst("img[src*=fallenshield]") != null
        if (hasFallenShield) {
            val hasDarkGreenBar = doc.selectFirst("img[src*=bar_dgreen]") != null
            if (!hasDarkGreenBar) return true
        }
        val effectHint = doc.select("#pane_effects img").any { img ->
            val raw = img.attr("onmouseover") + " " + img.attr("alt") + " " + img.attr("src")
            raw.contains("cloak of the fallen", ignoreCase = true) ||
                raw.contains("fallenshield", ignoreCase = true)
        }
        if (effectHint) return true
        return logEntries.take(12).any { sparkTriggerLogRegex.containsMatchIn(it.raw) }
    }

    private fun parseLog(doc: Document): List<BattleLogEntry> {
        return doc.select("#textlog td").mapNotNull { td ->
            val raw = td.text().trim()
            if (raw.isBlank()) return@mapNotNull null
            BattleLogEntry(raw = raw)
        }
    }

    /**
     * 解析小马验证（Riddlemaster）表单与多选选项：
     * - 验证图：`#riddleimage > img`
     * - 表单：`#riddleform`（提取 action、所有 hidden input 与 `#riddlesubmit` 提交字段）
     * - 选项：`#riddler1` 下的 checkbox（兼容 radio / for 属性 / 嵌套 label / 相邻 label）
     */
    private fun parseRiddle(doc: Document, baseUri: String): BattleRiddleData? {
        val form = doc.selectFirst("#riddleform") ?: doc.selectFirst("#riddlemaster form")
        val hasRiddle = form != null || doc.selectFirst("#riddlemaster, #riddleimage") != null
        if (!hasRiddle) return null

        val imgEl = doc.selectFirst("#riddleimage img")
        val rawSrc = imgEl?.attr("src").orEmpty().trim()
        val imageUrl = imgEl?.absUrl("src")?.takeIf { it.isNotBlank() }
            ?: rawSrc.takeIf { it.isNotBlank() }?.let(::fullIconUrl).orEmpty()

        val formAction = form?.absUrl("action")?.takeIf { it.isNotBlank() } ?: baseUri
        val hiddenInputs = linkedMapOf<String, String>()
        form?.select("input[type=hidden]")?.forEach { inp ->
            val name = inp.attr("name").trim()
            if (name.isNotBlank()) hiddenInputs[name] = inp.attr("value")
        }

        val submitBtn = doc.selectFirst("#riddlesubmit")
            ?: form?.selectFirst("button[type=submit], input[type=submit]")
        val submitName = submitBtn?.attr("name")?.trim()?.takeIf { it.isNotBlank() }
        val submitValue = submitBtn?.attr("value")

        val choiceSelector = "input[type=checkbox], input[type=radio]"
        val inputs = doc.select("#riddler1 $choiceSelector")
            .ifEmpty { form?.select(choiceSelector) ?: org.jsoup.select.Elements() }
            .ifEmpty { doc.select("#riddlemaster $choiceSelector") }

        val answerFieldName = inputs.firstOrNull()?.attr("name")?.trim()
            ?.takeIf { it.isNotBlank() } ?: "riddleanswer[]"

        val options = if (inputs.isNotEmpty()) {
            inputs.mapNotNull { inp ->
                val value = inp.attr("value").trim().ifBlank { "1" }
                val fieldName = inp.attr("name").trim().ifBlank { answerFieldName }
                val id = inp.id().trim()
                val labelText = (if (id.isNotBlank()) doc.selectFirst("label[for=$id]")?.text()?.trim() else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: inp.closest("label")?.text()?.trim()?.takeIf { it.isNotBlank() }
                    ?: inp.nextElementSibling()?.takeIf { it.tagName().equals("label", ignoreCase = true) }
                        ?.text()?.trim()?.takeIf { it.isNotBlank() }
                    ?: inp.parent()?.selectFirst("label")?.text()?.trim()?.takeIf { it.isNotBlank() }
                    ?: value
                BattleRiddleOption(
                    value = value,
                    label = labelText,
                    ponyNameEn = resolvePonyNameEn(labelText),
                    fieldName = fieldName,
                )
            }
        } else {
            doc.select("#riddler1 label").mapIndexedNotNull { idx, labelEl ->
                val text = labelEl.text().trim()
                if (text.isBlank()) return@mapIndexedNotNull null
                val value = ('A' + idx).toString()
                BattleRiddleOption(
                    value = value,
                    label = text,
                    ponyNameEn = resolvePonyNameEn(text),
                    fieldName = answerFieldName,
                )
            }
        }

        // 解析原版 30 秒倒计时：var end_time = 1795258970; var time_skew = 1795258940 - Math.floor(Date.now() / 1000);
        val htmlText = doc.html()
        val endTime = Regex("""var\s+end_time\s*=\s*(\d+)""").find(htmlText)?.groupValues?.get(1)?.toLongOrNull()
        val serverNow = Regex("""var\s+time_skew\s*=\s*(\d+)\s*-""").find(htmlText)?.groupValues?.get(1)?.toLongOrNull()
        val remainingSeconds = if (endTime != null && serverNow != null) {
            (endTime - serverNow).toInt().coerceIn(0, 300)
        } else null

        return BattleRiddleData(
            imageUrl = imageUrl,
            formAction = formAction,
            answerFieldName = answerFieldName,
            hiddenInputs = hiddenInputs,
            submitName = submitName,
            submitValue = submitValue,
            remainingSeconds = remainingSeconds,
            options = options,
        )
    }

    private fun resolvePonyNameEn(label: String): String {
        val known = listOf(
            "Twilight Sparkle",
            "Rarity",
            "Fluttershy",
            "Rainbow Dash",
            "Pinkie Pie",
            "Applejack",
        )
        return known.firstOrNull { label.contains(it, ignoreCase = true) } ?: label.trim()
    }
}

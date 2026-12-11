package com.hentaiverse.app.feature.battle.data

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
        val riddle = parseRiddle(doc, baseUri)
        val isInBattle = doc.selectFirst("#textlog") != null || doc.selectFirst("#pane_vitals") != null
        if (!isInBattle) return BattlePage(isInBattle = false, riddle = riddle)

        val quickSkills = parseQuickSkills(doc, BattleCooldowns.fromLog(doc))
        val playerEffects = parseEffectsFromImgs(doc.select("#pane_effects img"))
        val logEntries = parseLog(doc)
        val sparkTriggered = detectSparkTriggered(doc, logEntries)
        return BattlePage(
            isInBattle = true,
            battleToken = parseBattleToken(html),
            vitals = parseVitals(doc),
            playerEffects = playerEffects,
            sparkTriggered = sparkTriggered,
            actions = parseActions(doc),
            quickSkills = quickSkills,
            items = parseItems(doc),
            enemies = parseEnemies(doc),
            spells = parseSpells(doc, quickSkills),
            log = logEntries,
            riddle = riddle,
        )
    }

    /** 从内联脚本 `var battle_token = "..."` 解析战斗会话 token。 */
    private fun parseBattleToken(html: String): String =
        Regex("""var battle_token\s*=\s*"([^"]+)"""").find(html)?.groupValues?.get(1).orEmpty()

    private fun parseVitals(doc: Document): BattleVitals {
        val (ocPercent, ocOrbs) = parseOvercharge(doc)
        val spiritSrc = doc.selectFirst("#ckey_spirit")?.attr("src").orEmpty()
        val isSpiritActive = spiritSrc.contains("spirit_a", ignoreCase = true)
        return BattleVitals(
            hp = doc.selectFirst("#vrhd, #dvrhd")?.text()?.trim().orEmpty(),
            mp = doc.selectFirst("#vrm, #dvrm")?.text()?.trim().orEmpty(),
            sp = doc.selectFirst("#vrs, #dvrs")?.text()?.trim().orEmpty(),
            hpPercent = parsePlayerBarPercent(doc, "#vbh", "img[src$=green.png]"),
            mpPercent = parsePlayerBarPercent(doc, "#vbm", "img[src$=bar_blue.png]"),
            spPercent = parsePlayerBarPercent(doc, "#vbs", "img[src$=bar_red.png]"),
            overchargePercent = ocPercent,
            overchargeOrbs = ocOrbs,
            spiritStanceActive = isSpiritActive,
        )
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

    /** 玩家血条百分比：支持 #vbh/#vbm/#vbs（288px/207px）及双条模式（414px/496px）。 */
    private fun parsePlayerBarPercent(doc: Document, id: String, altImgSelector: String): Int {
        val img = doc.selectFirst("$id img") ?: doc.selectFirst(altImgSelector) ?: return 100
        val style = img.attr("style")
        val px = Regex("""width\s*:\s*(\d+(?:\.\d+)?)""").find(style)?.groupValues?.get(1)?.toFloatOrNull() ?: return 100
        val hasDoubleBars = doc.selectFirst("#dvrhd") != null
        val maxPx = when {
            hasDoubleBars -> 414f
            id == "#vbh" && px > 288f -> 496f
            else -> 288f
        }
        return ((px / maxPx) * 100).toInt().coerceIn(0, 100)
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
        return doc.select("#quickbar .btqs").mapNotNull { el ->
            val onclick = el.attr("onclick")
            val onmouseover = el.attr("onmouseover")
            val modeAndIdMatch = quickSkillId.find(onclick)
            val fallbackId = if (modeAndIdMatch == null) {
                quickSkillFallbackId.find(onclick)?.groupValues?.get(1)?.toIntOrNull()
            } else null
            val activeId = modeAndIdMatch?.groupValues?.get(2)?.toIntOrNull() ?: fallbackId
            val actionMode = modeAndIdMatch?.groupValues?.get(1)?.lowercase()
                ?: if (onclick.contains("'skill'") || onclick.contains("\"skill\"")) "skill" else "magic"
            val tooltipName = spellTooltip.find(onmouseover)?.groupValues?.get(2)
            val name = tooltipName ?: activeId?.let { SKILL_NAMES[it] ?: it.toString() }
                ?: return@mapNotNull null // 没有技能信息的是空槽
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
            val isFriendly = onclick.contains("set_friendly_skill") ||
                SKILL_SCHOOL[skillId] == MagicSchool.CURATIVE ||
                SKILL_SCHOOL[skillId] == MagicSchool.SUPPORT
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
            )
        }
    }

    private val spellTooltip = Regex("""set_infopane_spell\(\s*(['"])([^'"]+)\1""")
    private val spellCooldown = Regex("""set_infopane_spell\([^)]*?,\s*(\d+)\s*\)""")
    private val quickSkillId = Regex("""['"](magic|skill)['"]\s*,\s*['"]?(\d+)['"]?""", RegexOption.IGNORE_CASE)
    private val quickSkillFallbackId = Regex("""set_(?:friendly|hostile)_skill\(\s*['"]?(\d+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val effectTooltipName = Regex("""set_infopane_effect\(\s*['"]([^'"]+)['"]""")
    private val effectTooltipDesc = Regex("""set_infopane_effect\(\s*['"][^'"]+['"]\s*,\s*'((?:\\'|[^'])*)'""")
    private val effectDuration = Regex("""(?:\(x(\d+)\))?[^(]*,\s*(\d+)\s*\)""")
    private val sparkTriggerLogRegex = Regex("""Spark of Life.*(?:brink|restores|saves|revive|triggered)""", RegexOption.IGNORE_CASE)
    private val itemId = Regex("""set_friendly_skill\(\s*['"]?(\d+)['"]?\s*\)""")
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
            BattleItem(
                ikey = ikey,
                name = name,
                skillId = activeSkillId ?: 0,
                isScroll = ikey.startsWith("ikey_s"),
                isAvailable = activeSkillId != null,
            )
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
            BattleEnemy(
                name = name,
                hp = hp,
                targetIndex = targetIndex,
                effects = effects,
                hpPercent = parseBarPercent(el.selectFirst(".btm4 img[alt=health]")?.attr("style").orEmpty()),
                mpPercent = parseBarPercent(el.selectFirst(".btm4 img[alt=magic]")?.attr("style").orEmpty()),
                spPercent = parseBarPercent(el.selectFirst(".btm4 img[alt=spirit]")?.attr("style").orEmpty()),
                isElite = isElite,
                eliteColorHex = bgColor,
            )
        }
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

    /** 从 "width:120px" 解析血条百分比（满值为 120px）。 */
    private fun parseBarPercent(style: String): Int {
        val width = Regex("""width:\s*(\d+)px""").find(style)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return (width * 100 / 120).coerceIn(0, 100)
    }

    /** 解析 Skillbook 法术（#pane_magic / #pane_skill 的 .btsd / .bts > div，提取第 3 参图标 ID）。 */
    private fun parseSpells(doc: Document, quickSkills: List<QuickSkill>): List<Spell> {
        val quickIconById = quickSkills.filter { it.skillId > 0 && it.iconUrl.isNotBlank() }
            .associate { it.skillId to it.iconUrl }
        val elements = doc.select(
            "#pane_magic .btsd, #pane_skill .btsd, #table_magic .btsd, #table_skill .btsd, " +
                "#pane_magic .bts > div, #pane_skill .bts > div, #table_magic .bts > div, #table_skill .bts > div"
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
            val isFriendly = onclick.contains("set_friendly_skill") ||
                school == MagicSchool.CURATIVE ||
                school == MagicSchool.SUPPORT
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
            val effName = effectTooltipName.find(hover)?.groupValues?.get(1)?.trim()
                ?: img.attr("alt").trim().takeIf { it.isNotBlank() }
                ?: src.substringAfterLast('/').substringBefore('.').takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val durMatch = effectDuration.find(hover)
            val stacks = durMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            val duration = durMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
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
     * 1) 对齐 Monsterbation.user.js：无 `bar_dgreen.png` 且存在 `fallenshield.png`
     * 2) 战斗最新回合日志出现 Spark of Life 触发提示
     */
    private fun detectSparkTriggered(doc: Document, logEntries: List<BattleLogEntry>): Boolean {
        val hasFallenShield = doc.selectFirst("img[src$=fallenshield.png]") != null
        val hasDarkGreenBar = doc.selectFirst("img[src$=bar_dgreen.png]") != null
        if (hasFallenShield && !hasDarkGreenBar) return true
        // 检查最新一回合的日志（#textlog 为倒序，取前 8 行）
        return logEntries.take(8).any { sparkTriggerLogRegex.containsMatchIn(it.raw) }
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

package com.hentaiverse.app.feature.battle.data

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

internal enum class BattleOutcome { Victory, Defeat, Fled, Unknown }
internal enum class BattleDamageKind { Physical, Magical, Unclassified }
internal enum class BattleHit { Glance, Hit, Crit, Miss, Evade, Parry, Resist, Block, PartialParry, PartialResist, PartialBlock }
internal data class BattleRound(val current: Int, val total: Int)
internal data class BattleLogLine(val text: String, val lootColor: String? = null)
internal data class BattleTurn(val lines: List<BattleLogLine>)
internal data class BattleSnapshot(
    val turns: List<BattleTurn> = emptyList(),
    val round: BattleRound? = null,
    val outcome: BattleOutcome? = null,
    val isFinal: Boolean = false,
    val isRiddle: Boolean = false,
    val nextRound: Boolean = false,
    val isFullLog: Boolean = false,
) {
    companion object {
        private val roundPattern = Regex("""\bRound\s+(\d+)\s*/\s*(\d+)\b""", RegexOption.IGNORE_CASE)
        private val victory = Regex("""\bYou are victorious!?""", RegexOption.IGNORE_CASE)
        private val defeat = Regex("""\bYou have been defeated\b""", RegexOption.IGNORE_CASE)
        private val fled = Regex("""\bYou have (?:escaped|fled) from the battle\b""", RegexOption.IGNORE_CASE)
        private val logKeys = setOf("log", "textlog", "battlelog", "battle_log", "completion", "pane_completion", "btcp", "html")

        fun fromHtml(html: String): BattleSnapshot {
            if (html.isBlank()) return BattleSnapshot()
            return fromDocument(Jsoup.parse(html))
        }

        /** 复用已解析的 [doc]，与 [com.hentaiverse.app.feature.battle.data.BattleParser.parseWithSnapshot] 共享一次解析。 */
        fun fromDocument(doc: org.jsoup.nodes.Document): BattleSnapshot {
            val log = doc.selectFirst("#textlog")
            val groups = if (log != null) turnsFromRows(log) else emptyList()
            val completion = doc.selectFirst("#btcp")
            val finishButton = doc.selectFirst("img[src$=finishbattle.png]") != null
            val recentText = groups.lastOrNull()?.lines?.joinToString(" ") { it.text }.orEmpty() + " " + completion?.text().orEmpty()
            return fromEvidence(groups, log?.text().orEmpty(), finishButton, completion != null, recentText).copy(
                isRiddle = doc.selectFirst("#riddlemaster, #riddleform") != null,
                isFullLog = log != null,
            )
        }

        /** 动作响应可能在网页刷新前提供最后一击、奖励及结算片段。只读取已知日志/完成字段。 */
        fun fromActionResponse(body: String): BattleSnapshot {
            if (body.trimStart().startsWith('<')) return fromHtml(body)
            val root = runCatching { Json.parseToJsonElement(body) }.getOrNull() ?: return BattleSnapshot()
            val fragments = mutableListOf<String>()
            fun collect(value: JsonElement, accepted: Boolean = false) {
                when (value) {
                    is JsonObject -> {
                        // HV /json textlog items have shape {"t": "<text/html>", "c": "<css class suffix e.g. b>"}
                        val textField = value["t"]
                        if (accepted && textField is JsonPrimitive && textField.isString) {
                            textField.contentOrNull?.let(fragments::add)
                            return
                        }
                        value.forEach { (key, child) ->
                            val low = key.lowercase(Locale.ROOT)
                            if (child is JsonObject || child is JsonArray || (accepted && low != "c") || low in logKeys) {
                                collect(child, accepted || low in logKeys)
                            }
                        }
                    }
                    is JsonArray -> value.forEach { collect(it, accepted) }
                    is JsonPrimitive -> if (accepted && value.isString) value.contentOrNull?.let(fragments::add)
                }
            }
            collect(root)
            val full = fragments.firstOrNull { it.contains("textlog", ignoreCase = true) }?.let(::fromHtml)
            val docs = fragments.map(Jsoup::parse)
            val bodyWithRows = fragments.firstOrNull { it.contains("<td", ignoreCase = true) && !it.contains("textlog", ignoreCase = true) }
            val turns = full?.turns?.takeIf { it.isNotEmpty() } ?: bodyWithRows?.let {
                val wrapped = Jsoup.parse("<table id=\"textlog\">$it</table>")
                wrapped.selectFirst("#textlog")?.let(::turnsFromRows)
            }.orEmpty().ifEmpty {
                docs.map { it.text() }.filter { it.isNotBlank() }.map { BattleLogLine(it) }
                    .takeIf { it.isNotEmpty() }?.let { listOf(BattleTurn(it)) }.orEmpty()
            }
            val finish = docs.any { it.selectFirst("img[src$=finishbattle.png]") != null }
            return fromEvidence(turns, docs.joinToString(" ") { it.text() }, finish, docs.any { it.selectFirst("#btcp") != null })
                .copy(isRiddle = full?.isRiddle == true, isFullLog = full?.isFullLog == true)
        }

        private fun turnsFromRows(log: Element): List<BattleTurn> {
            val groups = mutableListOf<BattleTurn>()
            val lines = mutableListOf<BattleLogLine>()
            fun flush() {
                if (lines.isNotEmpty()) {
                    groups += BattleTurn(lines.toList())
                    lines.clear()
                }
            }
            log.select("td").filter { it.closest("table") === log }.forEach { cell ->
                if (cell.hasClass("tls") || cell.selectFirst("hr") != null) {
                    flush()
                } else {
                    val color = cell.selectFirst("span[style*=color]")?.attr("style")
                        ?.let { Regex("#[0-9a-fA-F]{6}").find(it)?.value?.drop(1)?.uppercase(Locale.ROOT) }
                    val text = cell.clone().apply { select("table").remove() }.text().trim()
                    if (text.isNotBlank()) lines += BattleLogLine(text, color)
                }
            }
            flush()
            // 网页把最新行动插在第一条 tls 之前，统计统一按行动发生顺序记录。
            return groups.asReversed()
        }

        private fun fromEvidence(
            turns: List<BattleTurn>, text: String, finish: Boolean, completion: Boolean, recentText: String = text,
        ): BattleSnapshot {
            val round = roundPattern.find(text)?.destructured?.let { (current, total) ->
                val c = current.toIntOrNull()
                val t = total.toIntOrNull()
                if (c != null && t != null) BattleRound(c, t) else null
            }
            val outcome = when {
                defeat.containsMatchIn(recentText) -> BattleOutcome.Defeat
                fled.containsMatchIn(recentText) -> BattleOutcome.Fled
                victory.containsMatchIn(recentText) || finish && victory.containsMatchIn(text) -> BattleOutcome.Victory
                else -> null
            }
            val final = finish || outcome == BattleOutcome.Defeat || outcome == BattleOutcome.Fled ||
                (outcome == BattleOutcome.Victory && round != null && round.current == round.total)
            return BattleSnapshot(turns, round, outcome, final, nextRound = completion && !final)
        }
    }
}

/** 只合并相邻窗口的重叠；相同行动在窗口内、不同回合以及中间隔了其他行动时仍独立统计。 */
internal class BattleLogLedger {
    private val records = mutableListOf<BattleTurn>()
    private var previous = emptyList<BattleTurn>()
    private var windowOffset = 0
    var round: BattleRound? = null
        private set

    val turns: List<BattleTurn> get() = records.toList()

    fun mergeAction(action: BattleSnapshot, page: BattleSnapshot? = null) {
        if (page == null) {
            if (action.turns.isNotEmpty()) {
                if (action.round != null) round = action.round
                // 动作响应的裸日志是新增行动；连续两次相同攻击仍是两笔事件。
                if (action.isFullLog) {
                    merge(action)
                } else {
                    records.addAll(action.turns)
                    if (previous.isNotEmpty()) {
                        previous = (previous + action.turns).takeLast(100)
                    }
                }
            }
            return
        }
        val start = records.size
        merge(page)
        if (action.isFullLog || action.turns.isEmpty()) {
            if (page.turns.isEmpty()) mergeAction(action)
            return
        }
        val observed = records.drop(start)
        if (observed.isEmpty() || !observed.correspondsTo(action.turns)) {
            records.addAll(action.turns)
        }
    }

    private fun List<BattleTurn>.correspondsTo(other: List<BattleTurn>): Boolean {
        val observed = flatMap { turn -> turn.lines.map(BattleLogLine::text) }
        val action = other.flatMap { turn -> turn.lines.map(BattleLogLine::text) }
        if (action.isEmpty()) return false
        val reversed = action.asReversed()
        return observed.windowed(action.size).any { it == action || it == reversed }
    }

    fun merge(snapshot: BattleSnapshot) {
        val next = snapshot.turns
        val newRound = snapshot.round
        val roundChanged = newRound != null && round != null && newRound.current != round?.current
        if (newRound != null) round = newRound
        if (roundChanged) previous = emptyList()
        if (next.isEmpty()) return
        if (previous.isEmpty()) {
            windowOffset = records.size
            records.addAll(next)
        } else if (previous == next) {
            return
        } else {
            var overlap = minOf(previous.size, next.size)
            while (overlap > 0 && !previous.takeLast(overlap).matches(next.take(overlap))) overlap--
            if (overlap > 0) {
                val start = windowOffset + previous.size - overlap
                for (i in 0 until overlap) records[start + i] = records[start + i].enriched(next[i])
                windowOffset = start
                records.addAll(next.drop(overlap))
            } else {
                windowOffset = records.size
                records.addAll(next)
            }
        }
        previous = next
    }

    private fun List<BattleTurn>.matches(other: List<BattleTurn>): Boolean =
        indices.all { idx -> this[idx].lines.map { it.text } == other[idx].lines.map { it.text } }

    private fun BattleTurn.enriched(other: BattleTurn): BattleTurn = BattleTurn(
        lines.zip(other.lines) { original, current -> if (current.lootColor != null) current else original },
    )
}

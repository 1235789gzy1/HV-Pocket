package com.hentaiverse.app.feature.battle.data

import java.util.Locale
import org.jsoup.nodes.Document

/**
 * 从网页的倒序日志或累计回合账本计算施放后已过去的行动回合，不使用现实时间。
 * 对齐 `Hentaiverse Monsterbation.user.js` 的 `ProcessLog` / `ShowCooldowns` 逻辑：
 *  - 0 回合消耗品（药水/饮剂/宝石/卷轴等）与灵动架势开关不推进冷却
 *  - 轮次头、初始化、结算奖励等非玩家行动块不推进冷却
 *  - 技能名按不区分大小写匹配
 */
internal class BattleCooldowns private constructor(private val elapsedBySkillLower: Map<String, Int>) {

    fun remaining(skill: String, totalTurns: Int): Int? = elapsedBySkillLower[skill.trim().lowercase(Locale.ROOT)]
        ?.let { elapsed -> (totalTurns - elapsed).takeIf { it > 0 } }

    companion object {
        private val castOrUse = Regex("""^You (?:cast|use) ([\w\s-]+)""")
        private val itemUse = Regex("""^You use\b""")
        private val zeroTurnItem = Regex("""\b(?:Gem|Draught|Potion|Elixir|Drink|Candy|Infusion|Scroll|Vase|Gum)\b""")
        private val spiritToggle = Regex("""^Spirit Stance (?:Engaged|Disabled)\.?$""", RegexOption.IGNORE_CASE)
        private val nonTurnSystemLine = Regex(
            """^(?:Initializing|Round \d+\s*/\s*\d+|You are victorious|You gain |You have been defeated|You have (?:escaped|fled)|Spawning |A .+ drops|Spirit Stance Exhausted|Arena Challenge|Grindfest|Item World|Tower)""",
            RegexOption.IGNORE_CASE,
        )

        private fun classifyTurn(lines: List<String>): Pair<String?, Boolean> {
            val isZeroTurn = lines.any { line ->
                (itemUse.containsMatchIn(line) && zeroTurnItem.containsMatchIn(line)) ||
                    spiritToggle.matches(line)
            }
            if (isZeroTurn) return null to false

            val usedSkill = lines.firstNotNullOfOrNull { line ->
                if (itemUse.containsMatchIn(line) && zeroTurnItem.containsMatchIn(line)) return@firstNotNullOfOrNull null
                castOrUse.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
            }
            if (usedSkill != null) return usedSkill to true

            // 纯系统/轮次过渡/奖励块不计作玩家行动回合，防止冷却跳减 2
            val isSystemOnly = lines.all { nonTurnSystemLine.containsMatchIn(it) }
            return null to !isSystemOnly
        }

        /** 从单次抓取的 `#textlog` 倒序表格计算冷却，兼容缺少末尾分隔行的首回合。 */
        fun fromLog(doc: Document): BattleCooldowns {
            val lastCast = mutableMapOf<String, Int>()
            var elapsed = 0
            val turnLines = mutableListOf<String>()

            fun flushTurn() {
                if (turnLines.isEmpty()) return
                val (usedSkill, advancesTurn) = classifyTurn(turnLines)
                if (usedSkill != null) {
                    lastCast.putIfAbsent(usedSkill.lowercase(Locale.ROOT), elapsed)
                }
                if (advancesTurn) {
                    elapsed++
                }
                turnLines.clear()
            }

            for (cell in doc.select("#textlog td")) {
                val text = cell.text().trim()
                if (cell.hasClass("tls") || cell.selectFirst("hr") != null) {
                    flushTurn()
                } else if (text.isNotBlank()) {
                    turnLines += text
                }
            }
            flushTurn()
            return BattleCooldowns(lastCast)
        }

        /** 从跨轮次累计的按时间顺序排列的 [BattleTurn] 列表计算冷却（与 Monsterbation timelog 一致）。 */
        fun fromTurns(turns: List<BattleTurn>): BattleCooldowns {
            if (turns.isEmpty()) return BattleCooldowns(emptyMap())
            val lastCast = mutableMapOf<String, Int>()
            var elapsed = 0
            // 倒序遍历（最新回合 -> 最早回合）
            for (turn in turns.asReversed()) {
                val lines = turn.lines.map { it.text.trim() }.filter { it.isNotBlank() }
                if (lines.isEmpty()) continue
                val (usedSkill, advancesTurn) = classifyTurn(lines)
                if (usedSkill != null) {
                    lastCast.putIfAbsent(usedSkill.lowercase(Locale.ROOT), elapsed)
                }
                if (advancesTurn) {
                    elapsed++
                }
            }
            return BattleCooldowns(lastCast)
        }
    }
}

package com.hv.pocket.feature.battle.data

import java.util.concurrent.atomic.AtomicLong

/**
 * 一次命中产生的跳字数据，参考 `HV打击效果和伤害数字.user.js`。
 */
data class BattleDamagePopup(
    val id: Long,
    val monsterName: String,
    val damage: Int,
    val isCrit: Boolean = false,
    val isResisted: Boolean = false,
    val resistPercent: Int? = null,
    val element: String? = null,
)

/**
 * 从当前回合的战斗日志原文解析对怪物造成的伤害跳字（兼容主世界与异世界）。
 */
object BattleHitEffectParser {

    private val idCounter = AtomicLong(1L)

    // 主世界：e.g. "Your Storms of Njord blasts Goblin for 12450 wind damage (25% resisted)"
    // 或 "You hit Goblin for 3400 crushing damage" / "You crit Goblin for 8900 slashing damage"
    private val PERSISTENT_REGEX = Regex(
        """^(?:.+?\s+(?:blasts|hits|crits?|strikes?|glances?)\s+)(.+?)\s+for\s+([\d,]+)\s+(?:points\s+of\s+)?([a-zA-Z]+)?.*?(?:\((\d+)%\s+resisted\))?\.?$""",
        RegexOption.IGNORE_CASE,
    )

    // 异世界 / 新版法术日志：注意 HV 原文在未抵抗时常有双空格，例如 "Adorable Scream  was hit for 98846 Cold damage"
    private val ISK_PASSIVE_REGEX = Regex(
        """^(.+?)\s+(?:resists,\s+and\s+)?(?:was\s+glanced|was\s+hit|was\s+crit)\s+for\s+([\d,]+)\s+(?:points\s+of\s+)?([a-zA-Z]+)?.*?(?:\((\d+)%\s+resisted\))?\.?$""",
        RegexOption.IGNORE_CASE,
    )

    // 近战/连击/反击：e.g. "You 2x-crit Goblin for 9876 slashing damage" / "Wind Strike hits Goblin, causing 1234 damage"
    private val ISK_MELEE_REGEX = Regex(
        """(?:You\s+(?:\d+x-crit|crit|hit|glance|counter)\s+|.+?\s+Strike\s+hits\s+)([^,]+?)(?:,\s*causing|\s+for)\s+([\d,]+)\s+(?:points\s+of\s+)?([a-zA-Z]+)?.*?damage""",
        RegexOption.IGNORE_CASE,
    )

    private val ELEMENTS = setOf("fire", "cold", "elec", "wind", "holy", "dark", "void")

    /**
     * 解析单回合（最新一回合）日志中的伤害记录。
     * 自动过滤玩家自身受击；支持通过 [includeSpikeShield] 控制是否显示刺盾反伤跳字，并按怪物名聚合多段伤害以便清晰展示。
     */
    fun parseTurnHits(
        turnLines: List<String>,
        isIsekai: Boolean = false,
        includeSpikeShield: Boolean = true,
    ): List<BattleDamagePopup> {
        if (turnLines.isEmpty()) return emptyList()

        data class Acc(
            val monsterName: String,
            var damage: Int = 0,
            var isCrit: Boolean = false,
            var isResisted: Boolean = false,
            var resistPercent: Int? = null,
            var element: String? = null,
        )

        val byMonster = linkedMapOf<String, Acc>()

        for (rawLine in turnLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (!includeSpikeShield && line.contains("shield hits", ignoreCase = true)) continue

            val match = if (isIsekai) {
                ISK_PASSIVE_REGEX.find(line) ?: ISK_MELEE_REGEX.find(line) ?: PERSISTENT_REGEX.find(line)
            } else {
                PERSISTENT_REGEX.find(line) ?: ISK_PASSIVE_REGEX.find(line) ?: ISK_MELEE_REGEX.find(line)
            } ?: continue

            val monsterName = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val damage = match.groupValues.getOrNull(2)?.replace(",", "")?.toIntOrNull() ?: continue
            if (monsterName.isBlank() || monsterName.equals("you", ignoreCase = true) || damage <= 0) continue

            val rawElem = match.groupValues.getOrNull(3)?.lowercase()?.takeIf { it in ELEMENTS }
            val resistPct = if (match.groupValues.size > 4) match.groupValues[4].toIntOrNull() else null
            val isCrit = line.contains("blasts", ignoreCase = true) || line.contains("crit", ignoreCase = true)
            val isResisted = resistPct != null ||
                line.contains("resists", ignoreCase = true) ||
                line.contains("resisted", ignoreCase = true) ||
                line.contains("glanced", ignoreCase = true) ||
                line.contains("partially", ignoreCase = true)

            val acc = byMonster.getOrPut(monsterName) { Acc(monsterName = monsterName) }
            acc.damage += damage
            acc.isCrit = acc.isCrit || isCrit
            acc.isResisted = acc.isResisted || isResisted
            if (resistPct != null) acc.resistPercent = resistPct
            if (acc.element == null && rawElem != null) acc.element = rawElem
        }

        return byMonster.values.map { acc ->
            BattleDamagePopup(
                id = idCounter.getAndIncrement(),
                monsterName = acc.monsterName,
                damage = acc.damage,
                isCrit = acc.isCrit,
                isResisted = acc.isResisted,
                resistPercent = acc.resistPercent,
                element = acc.element,
            )
        }
    }
}

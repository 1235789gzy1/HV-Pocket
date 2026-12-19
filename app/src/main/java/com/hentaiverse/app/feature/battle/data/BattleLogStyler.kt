package com.hentaiverse.app.feature.battle.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

enum class BattleLogCategory(val emoji: String) {
    PLAYER_CRIT("💥"),
    PLAYER_ATTACK("⚔️"),
    PLAYER_SPELL("✨"),
    HEAL_RESTORE("💚"),
    BUFF_OR_STANCE("🔮"),
    DEFENSE_MITIGATE("🔰"),
    ENEMY_ACTION("💢"),
    EFFECT_EXPIRED("⏳"),
    DEFEAT_OR_DEATH("💀"),
    VICTORY_OR_LOOT("🏆"),
    SYSTEM_OR_OTHER("📜"),
}

data class StyledBattleLog(
    val category: BattleLogCategory,
    val emoji: String,
    val accentColorLight: Color,
    val accentColorDark: Color,
    val isBold: Boolean = false,
)

/**
 * 基于原始英文日志语义，为每条日志分配动作 Emoji、主题色彩与词级富文本高亮（中英文均生效）。
 *
 * 注意：着色仅作用于最终展示层的 [AnnotatedString]，绝不修改 [BattleLogEntry.raw]，
 * 因此对规则引擎、命中/跳字解析、结算统计和冷却计算零影响。
 */
object BattleLogStyler {

    private val spawnedNameRegex = Regex(
        """Spawned\s+Monster\s+[A-Z0-9]+\s*:\s*MID=\d+\s*\((.+?)\)\s+LV=\d+""",
        RegexOption.IGNORE_CASE,
    )

    /** 从当前日志列表提取所有出现过的怪物名，供翻译防误译与怪物名高亮共用。 */
    fun extractMonsterNames(log: List<BattleLogEntry>): Set<String> {
        if (log.isEmpty()) return emptySet()
        val names = LinkedHashSet<String>()
        for (entry in log) {
            spawnedNameRegex.find(entry.raw)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.length >= 2 }
                ?.let { names += it }
        }
        return names
    }

    private val rainbowDark = listOf(
        Color(0xFFFF6E6E),
        Color(0xFFFFAB40),
        Color(0xFFFFEE58),
        Color(0xFF69F0AE),
        Color(0xFF40C4FF),
        Color(0xFF7C4DFF),
        Color(0xFFE040FB),
    )

    private val rainbowLight = listOf(
        Color(0xFFD32F2F),
        Color(0xFFE65100),
        Color(0xFFB28900),
        Color(0xFF2E7D32),
        Color(0xFF0277BD),
        Color(0xFF4527A0),
        Color(0xFFAD1457),
    )

    private enum class TokenKind {
        RAINBOW_PONY,
        SPIRIT_STANCE,
        DEBUFF_SPELL,
        BUFF_SPELL,
        ELEM_FIRE,
        ELEM_COLD,
        ELEM_ELEC,
        ELEM_WIND,
        ELEM_HOLY,
        ELEM_DARK,
        OTHER_OFFENSE_SKILL,
        ATTACK_ACTION,
        DEFENSE_ACTION,
    }

    private data class TokenRule(val regex: Regex, val kind: TokenKind)

    private fun wordRegex(terms: List<String>): Regex {
        val sorted = terms.sortedByDescending { it.length }
        val pattern = sorted.joinToString("|") { term ->
            val escaped = Regex.escape(term)
            if (term.all { it.code < 128 }) """(?<![A-Za-z0-9-])$escaped(?![A-Za-z0-9-])""" else escaped
        }
        return Regex(pattern, RegexOption.IGNORE_CASE)
    }

    private val tokenRules: List<TokenRule> = listOf(
        // 1. 友谊小马炮（最高优先级，专属彩虹样式）
        TokenRule(
            wordRegex(listOf("Orbital Friendship Cannon", "友谊小马炮")),
            TokenKind.RAINBOW_PONY,
        ),
        // 2. 灵动架势
        TokenRule(
            wordRegex(listOf("Spirit Stance Engaged", "Spirit Stance Exhausted", "Spirit Stance Disabled", "Spirit Stance", "灵动架势")),
            TokenKind.SPIRIT_STANCE,
        ),
        // 3. 攻击魔法（六大属性区分）
        TokenRule(
            wordRegex(listOf("Flames of Loki", "Fiery Blast", "Inferno", "Fiery Wave", "Burning Tail", "Fire", "邪神之火", "炎爆术", "地狱火", "火焰")),
            TokenKind.ELEM_FIRE,
        ),
        TokenRule(
            wordRegex(listOf("Fimbulvetr", "Blizzard", "Freeze", "Frost Wave", "Cold", "芬布尔之冬", "暴风雪", "冰冻", "冰冷")),
            TokenKind.ELEM_COLD,
        ),
        TokenRule(
            wordRegex(listOf("Chained Lightning", "Wrath of Thor", "Shockblast", "Lightning Wave", "Elec", "连锁闪电", "雷神之怒", "电能爆破", "闪电")),
            TokenKind.ELEM_ELEC,
        ),
        TokenRule(
            wordRegex(listOf("Storms of Njord", "Downburst", "Gale", "Storm Wave", "Wind", "尼奥尔德风暴", "下击暴流", "烈风", "疾风")),
            TokenKind.ELEM_WIND,
        ),
        TokenRule(
            wordRegex(listOf("Paradise Lost", "Banishment", "Smite", "Holy", "失乐园", "放逐", "惩戒", "神圣")),
            TokenKind.ELEM_HOLY,
        ),
        TokenRule(
            wordRegex(listOf("Ragnarok", "Disintegrate", "Corruption", "Dark", "Void", "诸神黄昏", "瓦解", "腐化", "黑暗", "虚空")),
            TokenKind.ELEM_DARK,
        ),
        // 4. 其他攻击技能（盾战 / 物理战技）
        TokenRule(
            wordRegex(
                listOf(
                    "Shield Bash", "Vital Strike", "FUS RO DAH", "Merciful Blow", "Concussive Strike",
                    "Frenzied Blows", "Shatter Strike", "Skyward Sword", "Rending Blow", "Great Cleave",
                    "Iris Strike", "Arcane Blow", "Backstab", "Spike Shield",
                    "盾击", "致命打击", "龙吼", "最后的慈悲", "震荡打击", "狂乱百裂斩", "粉碎打击",
                    "天空之剑", "撕裂打击", "大劈砍", "虹膜打击", "奥术打击", "背刺", "尖刺护盾", "刺盾",
                ),
            ),
            TokenKind.OTHER_OFFENSE_SKILL,
        ),
        // 5. 减益魔法 / Debuff
        TokenRule(
            wordRegex(
                listOf(
                    "Imperiled", "Imperil", "Weakened", "Weaken", "Slowed", "Slow", "Asleep", "Sleep",
                    "Confused", "Confuse", "Blinded", "Blind", "Silenced", "Silence", "Drained", "Drain",
                    "Magically Snared", "MagNet", "Immobilized", "Immobilize", "Stunned",
                    "Searing Skin", "Freezing Limbs", "Turbulent Air", "Deep Burns", "Breached Defense",
                    "Blunted Attack", "Burning Soul", "Ripened Soul", "Bleeding Wound", "Spreading Poison",
                    "Penetrated Armor",
                    "陷危", "虚弱", "缓慢", "沉眠", "混乱", "致盲", "盲目", "沉默", "枯竭", "魔磁网",
                    "固定", "眩晕", "焦灼皮肤", "冰封肢体", "空气湍流", "深层灼伤", "防御崩溃",
                    "攻击钝化", "焚烧的灵魂", "鲜美的灵魂", "流血伤口", "扩散之毒", "破甲",
                ),
            ),
            TokenKind.DEBUFF_SPELL,
        ),
        // 6. 增益魔法 / Buff
        TokenRule(
            wordRegex(
                listOf(
                    "Full-Cure", "Cure", "Regen", "Hastened", "Haste", "Protected", "Protection",
                    "Shadow Veil", "Spark of Life", "Cloak of the Fallen", "Heartseeker", "Arcane Focus",
                    "Channeling", "Overwhelming Strikes", "Absorbing Ward", "Absorb", "Spirit Shield",
                    "Regeneration", "Replenishment", "Refreshment", "Ether Tap",
                    "完全治疗术", "治疗术", "细胞活化", "急速", "加速", "守护", "影纱", "生命火花",
                    "陨落斗篷", "觅心者", "奥术集中", "引导", "压制打击", "吸收结界", "吸收",
                    "灵力盾", "生命饮剂", "魔力饮剂", "灵力饮剂", "魔力回流",
                ),
            ),
            TokenKind.BUFF_SPELL,
        ),
        // 7. 防御 / 格挡 / 招架 / 闪避 / 抵抗
        TokenRule(
            wordRegex(
                listOf(
                    "Defending", "partially block", "partially parry", "partially parries",
                    "block", "blocks", "parry", "parries", "evade", "evades", "dodges", "resist", "resists",
                    "部分格挡+招架", "部分格挡", "部分招架", "完全格挡", "完全招架", "完全闪避",
                    "防御", "格挡", "招架", "闪避", "抵抗",
                ),
            ),
            TokenKind.DEFENSE_ACTION,
        ),
        // 8. 攻击 / 暴击 / 反击
        TokenRule(
            wordRegex(
                listOf(
                    "3x-crit", "2x-crit", "crits", "crit", "counter", "hits", "hit", "glances", "glance",
                    "暴击", "反击", "击中", "擦伤",
                ),
            ),
            TokenKind.ATTACK_ACTION,
        ),
    )

    private fun spanStyleFor(kind: TokenKind, isDark: Boolean, alpha: Float): SpanStyle {
        fun pill(darkFg: Long, darkBg: Long, lightFg: Long, lightBg: Long, bold: Boolean = true): SpanStyle {
            val fg = Color(if (isDark) darkFg else lightFg).copy(alpha = alpha)
            val bg = Color(if (isDark) darkBg else lightBg).copy(alpha = (if (isDark) 0.24f else 0.16f) * alpha)
            return SpanStyle(color = fg, background = bg, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
        }
        return when (kind) {
            TokenKind.RAINBOW_PONY -> pill(0xFFFFFFFF, 0xFF7C4DFF, 0xFF4A148C, 0xFFE040FB, bold = true)
            TokenKind.SPIRIT_STANCE -> pill(0xFFFFD54F, 0xFFFFB300, 0xFF9E6B00, 0xFFFFCA28, bold = true)
            TokenKind.DEBUFF_SPELL -> pill(0xFFF48FB1, 0xFFC2185B, 0xFFAD1457, 0xFFE91E63, bold = true)
            TokenKind.BUFF_SPELL -> pill(0xFF4DB6AC, 0xFF00897B, 0xFF00695C, 0xFF26A69A, bold = true)
            TokenKind.ELEM_FIRE -> pill(0xFFFF8A65, 0xFFD84315, 0xFFBF360C, 0xFFFF5722, bold = true)
            TokenKind.ELEM_COLD -> pill(0xFF4FC3F7, 0xFF0277BD, 0xFF01579B, 0xFF03A9F4, bold = true)
            TokenKind.ELEM_ELEC -> pill(0xFFFFEE58, 0xFFF9A825, 0xFF9E7400, 0xFFFFCA28, bold = true)
            TokenKind.ELEM_WIND -> pill(0xFF69F0AE, 0xFF2E7D32, 0xFF1B5E20, 0xFF4CAF50, bold = true)
            TokenKind.ELEM_HOLY -> pill(0xFFFFE082, 0xFFFFB300, 0xFF8D6E00, 0xFFFFD54F, bold = true)
            TokenKind.ELEM_DARK -> pill(0xFFCE93D8, 0xFF6A1B9A, 0xFF6A1B9A, 0xFF9C27B0, bold = true)
            TokenKind.OTHER_OFFENSE_SKILL -> pill(0xFF80DEEA, 0xFF00838F, 0xFF006064, 0xFF00ACC1, bold = true)
            TokenKind.DEFENSE_ACTION -> pill(0xFF90CAF9, 0xFF1976D2, 0xFF1565C0, 0xFF42A5F5, bold = false)
            TokenKind.ATTACK_ACTION -> SpanStyle(
                color = Color(if (isDark) 0xFFFF8A80 else 0xFFC62828).copy(alpha = alpha),
                fontWeight = FontWeight.Bold,
            )
        }
    }

    /**
     * 为单条日志构造带语义词级着色的 [AnnotatedString]（中英文通用）。
     */
    fun buildAnnotatedLog(
        raw: String,
        displayText: String,
        isDark: Boolean,
        knownMonsterNames: Set<String> = emptySet(),
        textAlpha: Float = 1f,
    ): AnnotatedString {
        val styled = style(raw)
        val baseColor = (if (isDark) styled.accentColorDark else styled.accentColorLight).copy(alpha = textAlpha)
        if (displayText.isBlank()) return AnnotatedString("")

        // 升级整行金色高亮
        if (raw.contains("You have reached Level", ignoreCase = true)) {
            val goldFg = Color(if (isDark) 0xFFFFF176 else 0xFF8D6000).copy(alpha = textAlpha)
            val goldBg = Color(0xFFFFD54F).copy(alpha = (if (isDark) 0.24f else 0.22f) * textAlpha)
            return buildAnnotatedString {
                append(displayText)
                addStyle(SpanStyle(color = goldFg, background = goldBg, fontWeight = FontWeight.ExtraBold), 0, displayText.length)
            }
        }

        // 记录已占用区间，高优先级样式不被低优先级覆盖
        val occupied = BooleanArray(displayText.length)
        fun isFree(start: Int, end: Int): Boolean {
            for (i in start until end) if (occupied[i]) return false
            return true
        }
        fun mark(start: Int, end: Int) {
            for (i in start until end) occupied[i] = true
        }

        return buildAnnotatedString {
            append(displayText)
            addStyle(
                SpanStyle(
                    color = baseColor,
                    fontWeight = if (styled.isBold) FontWeight.SemiBold else FontWeight.Normal,
                ),
                0,
                displayText.length,
            )

            // 1. 先应用友谊小马炮（彩虹逐字渐变）
            val ponyRule = tokenRules.first()
            val rainbowPalette = if (isDark) rainbowDark else rainbowLight
            val rainbowBg = Color(if (isDark) 0xFF7C4DFF else 0xFFE040FB).copy(alpha = (if (isDark) 0.20f else 0.14f) * textAlpha)
            ponyRule.regex.findAll(displayText).forEach { m ->
                val start = m.range.first
                val end = m.range.last + 1
                if (isFree(start, end)) {
                    mark(start, end)
                    var colorIdx = 0
                    for (i in start until end) {
                        val ch = displayText[i]
                        val fg = rainbowPalette[colorIdx % rainbowPalette.size].copy(alpha = textAlpha)
                        addStyle(
                            SpanStyle(color = fg, background = rainbowBg, fontWeight = FontWeight.ExtraBold),
                            i,
                            i + 1,
                        )
                        if (!ch.isWhitespace()) colorIdx++
                    }
                }
            }

            // 2. 高亮已知怪物名（优先于普通关键词，避免怪物名含 "Fire"/"Health Potion" 等被拆色）
            if (knownMonsterNames.isNotEmpty()) {
                val mobStyle = SpanStyle(
                    color = Color(if (isDark) 0xFFFFCC80 else 0xFFB84A00).copy(alpha = textAlpha),
                    background = Color(if (isDark) 0xFFFF9800 else 0xFFFFA726).copy(alpha = (if (isDark) 0.16f else 0.12f) * textAlpha),
                    fontWeight = FontWeight.Bold,
                )
                val sortedMobs = knownMonsterNames.asSequence().filter { it.length >= 2 }.sortedByDescending { it.length }
                for (mob in sortedMobs) {
                    var idx = displayText.indexOf(mob)
                    while (idx >= 0) {
                        val end = idx + mob.length
                        if (isFree(idx, end)) {
                            mark(idx, end)
                            addStyle(mobStyle, idx, end)
                        }
                        idx = displayText.indexOf(mob, startIndex = end)
                    }
                }
            }

            // 3. 应用其余语义分类（灵动架势 / 六大属性攻击魔法 / 盾战物理技 / 减益 / 增益 / 防御 / 攻击）
            for (ruleIdx in 1 until tokenRules.size) {
                val rule = tokenRules[ruleIdx]
                val spanStyle = spanStyleFor(rule.kind, isDark, textAlpha)
                rule.regex.findAll(displayText).forEach { m ->
                    val start = m.range.first
                    val end = m.range.last + 1
                    if (isFree(start, end)) {
                        mark(start, end)
                        addStyle(spanStyle, start, end)
                    }
                }
            }
        }
    }

    fun style(raw: String): StyledBattleLog {
        val t = raw.trim()
        val category = classify(t)
        return when (category) {
            BattleLogCategory.VICTORY_OR_LOOT -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFFB26A00),
                accentColorDark = Color(0xFFFFD54F),
                isBold = true,
            )
            BattleLogCategory.DEFEAT_OR_DEATH -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF6A1B9A),
                accentColorDark = Color(0xFFCE93D8),
                isBold = true,
            )
            BattleLogCategory.PLAYER_CRIT -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFFD84315),
                accentColorDark = Color(0xFFFF8A65),
                isBold = true,
            )
            BattleLogCategory.PLAYER_SPELL -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF5E35B1),
                accentColorDark = Color(0xFFB39DDB),
            )
            BattleLogCategory.PLAYER_ATTACK -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF1565C0),
                accentColorDark = Color(0xFF64B5F6),
            )
            BattleLogCategory.HEAL_RESTORE -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF2E7D32),
                accentColorDark = Color(0xFF81C784),
            )
            BattleLogCategory.BUFF_OR_STANCE -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF00796B),
                accentColorDark = Color(0xFF4DB6AC),
            )
            BattleLogCategory.DEFENSE_MITIGATE -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF455A64),
                accentColorDark = Color(0xFFB0BEC5),
            )
            BattleLogCategory.ENEMY_ACTION -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFFC62828),
                accentColorDark = Color(0xFFEF9A9A),
            )
            BattleLogCategory.EFFECT_EXPIRED -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF795548),
                accentColorDark = Color(0xFFBCAAA4),
            )
            BattleLogCategory.SYSTEM_OR_OTHER -> StyledBattleLog(
                category = category,
                emoji = category.emoji,
                accentColorLight = Color(0xFF546E7A),
                accentColorDark = Color(0xFF90A4AE),
            )
        }
    }

    internal fun classify(raw: String): BattleLogCategory = when {
        raw.contains("You have reached Level", ignoreCase = true) ||
            raw.contains("victorious", ignoreCase = true) ||
            raw.contains("cleared", ignoreCase = true) ||
            raw.contains("You gain ", ignoreCase = true) ||
            raw.contains("drops [", ignoreCase = true) ||
            raw.contains("dropped [", ignoreCase = true) ||
            raw.contains("powerup", ignoreCase = true) ||
            raw.contains("power up", ignoreCase = true) ||
            raw.contains("Battle Clear Bonus", ignoreCase = true) ||
            raw.contains("You obtained", ignoreCase = true) -> BattleLogCategory.VICTORY_OR_LOOT

        raw.contains("has been defeated", ignoreCase = true) -> BattleLogCategory.DEFEAT_OR_DEATH

        raw.contains("healed for", ignoreCase = true) ||
            raw.startsWith("Recovered ", ignoreCase = true) ||
            raw.contains("restores", ignoreCase = true) ||
            raw.startsWith("You drain ", ignoreCase = true) -> BattleLogCategory.HEAL_RESTORE

        raw.startsWith("Spirit Stance", ignoreCase = true) ||
            raw.contains("gains the effect", ignoreCase = true) ||
            raw.contains("gain the effect", ignoreCase = true) ||
            raw.startsWith("Cooldown expired", ignoreCase = true) ||
            raw.startsWith("You use ", ignoreCase = true) -> BattleLogCategory.BUFF_OR_STANCE

        raw.startsWith("You evade", ignoreCase = true) ||
            raw.startsWith("You block", ignoreCase = true) ||
            raw.startsWith("You parry", ignoreCase = true) ||
            raw.startsWith("You partially ", ignoreCase = true) ||
            raw.contains("partially parry", ignoreCase = true) ||
            raw.contains("partially block", ignoreCase = true) ||
            raw.contains("dodges your", ignoreCase = true) ||
            raw.contains("evades your", ignoreCase = true) ||
            raw.contains("parries your", ignoreCase = true) ||
            raw.contains("blocks your", ignoreCase = true) ||
            raw.contains("resists your", ignoreCase = true) ||
            raw.contains("partially resists", ignoreCase = true) ||
            raw.contains("shrugs off", ignoreCase = true) ||
            raw.contains("misses the attack", ignoreCase = true) ||
            raw.contains("whiffs at a shadow", ignoreCase = true) ||
            raw.contains("direction of a shadow", ignoreCase = true) -> BattleLogCategory.DEFENSE_MITIGATE

        raw.contains("expired", ignoreCase = true) ||
            raw.contains("worn off", ignoreCase = true) ||
            raw.contains("dispelled", ignoreCase = true) -> BattleLogCategory.EFFECT_EXPIRED

        (raw.startsWith("You ") || raw.startsWith("Your ") || raw.contains(" was crit ", ignoreCase = true)) &&
            raw.contains("crit", ignoreCase = true) -> BattleLogCategory.PLAYER_CRIT

        raw.startsWith("You cast ", ignoreCase = true) ||
            (raw.startsWith("Your ") && !raw.startsWith("Your offhand") && !raw.startsWith("Your spike")) -> BattleLogCategory.PLAYER_SPELL

        raw.startsWith("You hit", ignoreCase = true) ||
            raw.startsWith("You glance", ignoreCase = true) ||
            raw.startsWith("You counter", ignoreCase = true) ||
            raw.contains(" was hit ", ignoreCase = true) ||
            raw.contains(" was glanced ", ignoreCase = true) ||
            raw.startsWith("Your offhand", ignoreCase = true) ||
            raw.startsWith("Your spike", ignoreCase = true) -> BattleLogCategory.PLAYER_ATTACK

        raw.contains("hits you", ignoreCase = true) ||
            raw.contains("crits you", ignoreCase = true) ||
            raw.contains("glances you", ignoreCase = true) ||
            raw.startsWith("You are hit", ignoreCase = true) ||
            raw.startsWith("You are crit", ignoreCase = true) ||
            raw.contains("casts ", ignoreCase = true) ||
            raw.contains("uses ", ignoreCase = true) -> BattleLogCategory.ENEMY_ACTION

        else -> BattleLogCategory.SYSTEM_OR_OTHER
    }
}

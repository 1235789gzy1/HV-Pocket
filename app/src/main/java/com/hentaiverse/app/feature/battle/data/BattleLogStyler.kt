package com.hentaiverse.app.feature.battle.data

import androidx.compose.ui.graphics.Color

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
 * 基于原始英文日志语义，为每条日志分配动作 Emoji 与主题色彩，便于快速扫读战斗过程。
 */
object BattleLogStyler {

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
        raw.contains("victorious", ignoreCase = true) ||
            raw.contains("cleared", ignoreCase = true) ||
            raw.contains("You gain ", ignoreCase = true) ||
            raw.contains("drops [", ignoreCase = true) ||
            raw.contains("powerup", ignoreCase = true) ||
            raw.contains("power up", ignoreCase = true) ||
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
            raw.contains("partially parry", ignoreCase = true) ||
            raw.contains("partially block", ignoreCase = true) ||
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

        (raw.startsWith("You ") || raw.startsWith("Your ")) &&
            raw.contains("crit", ignoreCase = true) -> BattleLogCategory.PLAYER_CRIT

        raw.startsWith("You cast ", ignoreCase = true) ||
            (raw.startsWith("Your ") && !raw.startsWith("Your offhand") && !raw.startsWith("Your spike")) -> BattleLogCategory.PLAYER_SPELL

        raw.startsWith("You hit", ignoreCase = true) ||
            raw.startsWith("You glance", ignoreCase = true) ||
            raw.startsWith("You counter", ignoreCase = true) ||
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

package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.hentaiverse.app.R
import java.util.Locale

// 关卡名称以参考汉化为准，仅匹配完整词条。
private val lobbyTerms = mapOf(
    "first blood" to R.string.battle_lobby_term_first_blood,
    "learning curves" to R.string.battle_lobby_term_learning_curves,
    "graduation" to R.string.battle_lobby_term_graduation,
    "road less traveled" to R.string.battle_lobby_term_road_less_traveled,
    "a rolling stone" to R.string.battle_lobby_term_a_rolling_stone,
    "fresh meat" to R.string.battle_lobby_term_fresh_meat,
    "dark skies" to R.string.battle_lobby_term_dark_skies,
    "growing storm" to R.string.battle_lobby_term_growing_storm,
    "power flux" to R.string.battle_lobby_term_power_flux,
    "killzone" to R.string.battle_lobby_term_killzone,
    "endgame" to R.string.battle_lobby_term_endgame,
    "longest journey" to R.string.battle_lobby_term_longest_journey,
    "dreamfall" to R.string.battle_lobby_term_dreamfall,
    "exile" to R.string.battle_lobby_term_exile,
    "sealed power" to R.string.battle_lobby_term_sealed_power,
    "new wings" to R.string.battle_lobby_term_new_wings,
    "to kill a god" to R.string.battle_lobby_term_to_kill_a_god,
    "eve of death" to R.string.battle_lobby_term_eve_of_death,
    "the trio and the tree" to R.string.battle_lobby_term_the_trio_and_the_tree,
    "end of days" to R.string.battle_lobby_term_end_of_days,
    "eternal darkness" to R.string.battle_lobby_term_eternal_darkness,
    "a dance with dragons" to R.string.battle_lobby_term_a_dance_with_dragons,
    "post-game content" to R.string.battle_lobby_term_post_game_content,
    "secret pony level" to R.string.battle_lobby_term_secret_pony_level,
    "triple trio and the tree" to R.string.battle_lobby_term_triple_trio_and_the_tree,
    "never" to R.string.battle_lobby_term_never,
    "cooldown" to R.string.battle_lobby_term_cooldown,
    "konata" to R.string.battle_lobby_term_konata,
    "mikuru asahina" to R.string.battle_lobby_term_mikuru_asahina,
    "ryouko asakura" to R.string.battle_lobby_term_ryouko_asakura,
    "yuki nagato" to R.string.battle_lobby_term_yuki_nagato,
    "real life" to R.string.battle_lobby_term_real_life,
    "invisible pink unicorn" to R.string.battle_lobby_term_invisible_pink_unicorn,
    "flying spaghetti monster" to R.string.battle_lobby_term_flying_spaghetti_monster,
    "normal" to R.string.battle_lobby_term_normal,
    "hard" to R.string.battle_lobby_term_hard,
    "nightmare" to R.string.battle_lobby_term_nightmare,
    "hell" to R.string.battle_lobby_term_hell,
    "nintendo" to R.string.battle_lobby_term_nintendo,
    "iwbth" to R.string.battle_lobby_term_iwbth,
    "pfudor" to R.string.battle_lobby_term_pfudor,
    "free" to R.string.battle_lobby_term_free,
)

private val bloodTokenCostRegex = Regex("""^([\d,]+)\s+tokens?(?:\s+of\s+blood)?$""", RegexOption.IGNORE_CASE)
private val cooldownWithDetailRegex = Regex("""^cooldown\s*(.*)$""", RegexOption.IGNORE_CASE)

internal fun battleLobbyTermRes(text: String): Int? = lobbyTerms[text.trim().lowercase(Locale.ROOT)]

@Composable
internal fun battleLobbyTerm(text: String): String {
    val trimmed = text.trim()
    battleLobbyTermRes(trimmed)?.let { return stringResource(it) }
    bloodTokenCostRegex.matchEntire(trimmed)?.let { match ->
        val count = match.groupValues[1].replace(",", "").toIntOrNull()
        if (count != null) {
            return pluralStringResource(R.plurals.battle_lobby_blood_token_cost, count, count)
        }
    }
    cooldownWithDetailRegex.matchEntire(trimmed)?.let { match ->
        val suffix = match.groupValues[1].trim()
        val label = stringResource(R.string.battle_lobby_term_cooldown)
        return if (suffix.isNotEmpty()) "$label $suffix" else label
    }
    return text
}

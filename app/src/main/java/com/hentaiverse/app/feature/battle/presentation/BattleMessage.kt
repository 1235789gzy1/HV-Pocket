package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hentaiverse.app.R

/** 只保存消息种类和参数，让已显示的提示也能随应用语言重绘。 */
sealed interface BattleMessage {
    data object Ended : BattleMessage
    data object LoginExpired : BattleMessage
    data object NoArenaChallenges : BattleMessage
    data object NetworkFailure : BattleMessage
    data object LoadFailure : BattleMessage
    data class HttpFailure(val statusCode: Int) : BattleMessage

    companion object {
        fun requestFailure(statusCode: Int): BattleMessage =
            if (statusCode > 0) HttpFailure(statusCode) else NetworkFailure
    }
}

@Composable
internal fun BattleMessage.localizedText(): String = when (this) {
    BattleMessage.Ended -> stringResource(R.string.battle_fetch_ended)
    BattleMessage.LoginExpired -> stringResource(R.string.battle_arena_login_expired)
    BattleMessage.NoArenaChallenges -> stringResource(R.string.battle_arena_no_challenges)
    BattleMessage.NetworkFailure -> stringResource(R.string.battle_fetch_network_error)
    BattleMessage.LoadFailure -> stringResource(R.string.battle_fetch_load_error)
    is BattleMessage.HttpFailure -> stringResource(R.string.battle_fetch_http_error, statusCode)
}

package com.hentaiverse.app.feature.news.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.feature.news.data.DawnRewardRecord
import com.hentaiverse.app.feature.news.data.NewsCheckStatus
import com.hentaiverse.app.feature.news.data.NewsMonitorState

val LocalDawnHomeSession = staticCompositionLocalOf { "preview" }

@Composable
fun DawnRewardCard(reward: DawnRewardRecord, onDismiss: (() -> Unit)? = null) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    if (onDismiss == null) {
        Card(Modifier.fillMaxWidth(), colors = colors) { DawnRewardDetails(reward, dismissible = false) }
    } else {
        Card(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), colors = colors) {
            DawnRewardDetails(reward, dismissible = true)
        }
    }
}

@Composable
private fun DawnRewardDetails(reward: DawnRewardRecord, dismissible: Boolean) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.dawn_banner_title, reward.utcDate), style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(
                R.string.dawn_reward_summary,
                reward.exp.ifBlank { "—" }, reward.credits.ifBlank { "—" },
                reward.gp.ifBlank { "—" }, reward.hath.ifBlank { "—" },
            ),
            style = MaterialTheme.typography.bodySmall,
        )
        if (dismissible) Text(stringResource(R.string.dawn_dismiss_hint), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun EncounterCheckControls(
    state: NewsMonitorState,
    dailyEncounterCount: Int = 0,
    onCheck: () -> Unit,
) {
    val label = when {
        state.isChecking -> stringResource(R.string.news_checking)
        dailyEncounterCount >= com.hentaiverse.app.core.data.preferences.AppPreferences.MAX_DAILY_ENCOUNTERS ->
            stringResource(R.string.encounter_daily_full, dailyEncounterCount)
        else -> stringResource(R.string.encounter_check_with_count, dailyEncounterCount)
    }
    OutlinedButton(onClick = onCheck, enabled = !state.isChecking, modifier = Modifier.fillMaxWidth()) {
        Text(label)
    }
    state.lastCheckStatus?.takeUnless { state.isChecking }?.let { status ->
        val message = when (status) {
            NewsCheckStatus.DAWN_AND_ENCOUNTER -> R.string.news_check_dawn_and_encounter
            NewsCheckStatus.DAWN -> R.string.news_check_dawn
            NewsCheckStatus.ENCOUNTER -> R.string.news_check_encounter
            NewsCheckStatus.NO_EVENTS -> R.string.news_check_no_events
            NewsCheckStatus.SIGN_IN_REQUIRED -> R.string.news_check_sign_in
            NewsCheckStatus.FAILED -> R.string.news_check_failed
        }
        Text(stringResource(message), style = MaterialTheme.typography.bodySmall)
    }
}

package com.hentaiverse.app.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hentaiverse.app.MainActivity
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.ui.localizedContext
import com.hentaiverse.app.feature.news.data.DawnRewardRecord
import com.hentaiverse.app.feature.news.data.EncounterRecord
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HvNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: AppPreferencesRepository,
) {
    companion object {
        const val CHANNEL_DAWN_REWARD = "hv_dawn_reward"
        const val CHANNEL_ENCOUNTER   = "hv_random_encounter"
        private const val NOTIF_ID_DAWN = 1001
        private const val NOTIF_ID_ENCOUNTER = 1002
    }

    fun createChannels(language: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val localized = context.localizedContext(language)
        val dawnChannel = NotificationChannel(
            CHANNEL_DAWN_REWARD,
            localized.getString(R.string.notif_channel_dawn_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.notif_channel_dawn_desc)
        }
        val encounterChannel = NotificationChannel(
            CHANNEL_ENCOUNTER,
            localized.getString(R.string.notif_channel_encounter_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.notif_channel_encounter_desc)
        }
        manager.createNotificationChannel(dawnChannel)
        manager.createNotificationChannel(encounterChannel)
    }

    suspend fun notifyDawnReward(reward: DawnRewardRecord) {
        if (!hasNotificationPermission()) return
        val localized = context.localizedContext(preferences.prefs.first().language)
        val title = localized.getString(R.string.notif_dawn_title)
        val body = localized.getString(
            R.string.dawn_reward_summary,
            reward.exp.ifBlank { "—" }, reward.credits.ifBlank { "—" },
            reward.gp.ifBlank { "—" }, reward.hath.ifBlank { "—" },
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DAWN_REWARD)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createMainIntent())
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_DAWN, notification)
    }

    suspend fun notifyRandomEncounter(encounter: EncounterRecord) {
        if (!hasNotificationPermission()) return
        val localized = context.localizedContext(preferences.prefs.first().language)
        val title = localized.getString(R.string.notif_encounter_title)
        val body = localized.getString(R.string.notif_encounter_body, encounter.encounterKey)
        val notification = NotificationCompat.Builder(context, CHANNEL_ENCOUNTER)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n${encounter.url}"))
            .setContentIntent(createMainIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_ENCOUNTER, notification)
    }

    private fun hasNotificationPermission(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) Timber.w("POST_NOTIFICATIONS permission not granted; skipping notification")
        return granted
    }

    private fun createMainIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

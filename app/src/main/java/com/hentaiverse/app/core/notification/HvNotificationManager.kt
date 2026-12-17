package com.hentaiverse.app.core.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hentaiverse.app.MainActivity
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.hv.i18n.TrainingDictZh
import com.hentaiverse.app.core.ui.localizedContext
import com.hentaiverse.app.feature.bazaar.data.LotteryBetTracker
import com.hentaiverse.app.feature.bazaar.data.LotteryOutcome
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
        const val CHANNEL_TRAINING    = "hv_training"
        const val CHANNEL_KEEP_ALIVE  = "hv_keep_alive"
        private const val NOTIF_ID_DAWN = 1001
        private const val NOTIF_ID_ENCOUNTER = 1002
        private const val NOTIF_ID_TRAINING_DONE = 1003
        private const val NOTIF_ID_TRAINING_PLAN = 1004
        const val NOTIF_ID_KEEP_ALIVE = 1005
        private const val NOTIF_ID_LOTTERY_WEAPON = 1006
        private const val NOTIF_ID_LOTTERY_ARMOR = 1007
        const val EXTRA_ENTER_ENCOUNTER = "com.hentaiverse.app.extra.ENTER_ENCOUNTER"
        private const val REQ_ENTER_ENCOUNTER = 1002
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
        val trainingChannel = NotificationChannel(
            CHANNEL_TRAINING,
            localized.getString(R.string.notif_channel_training_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.notif_channel_training_desc)
        }
        val keepAliveChannel = NotificationChannel(
            CHANNEL_KEEP_ALIVE,
            localized.getString(R.string.notif_channel_keep_alive_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = localized.getString(R.string.notif_channel_keep_alive_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(dawnChannel)
        manager.createNotificationChannel(encounterChannel)
        manager.createNotificationChannel(trainingChannel)
        manager.createNotificationChannel(keepAliveChannel)
    }

    fun buildKeepAliveNotification(
        language: String,
        statusText: String,
        stopIntent: PendingIntent,
    ): Notification {
        val localized = context.localizedContext(language)
        return NotificationCompat.Builder(context, CHANNEL_KEEP_ALIVE)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(localized.getString(R.string.notif_keep_alive_title))
            .setContentText(statusText)
            .setContentIntent(createMainIntent())
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, localized.getString(R.string.notif_keep_alive_stop), stopIntent)
            .build()
    }

    suspend fun notifyLotteryResult(
        isWeapon: Boolean,
        lotteryId: Int,
        outcome: LotteryOutcome,
        fallbackPrizeName: String,
    ) {
        if (!hasNotificationPermission()) return
        val lang = preferences.prefs.first().language
        val localized = context.localizedContext(lang)
        val body = LotteryBetTracker.formatOutcomeText(
            isWeapon = isWeapon,
            outcome = outcome,
            fallbackPrizeName = fallbackPrizeName,
            language = lang,
        )
        if (body.isBlank()) return
        val title = localized.getString(
            if (isWeapon) R.string.notif_lottery_weapon_title else R.string.notif_lottery_armor_title,
            lotteryId,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DAWN_REWARD)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createMainIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val notifId = if (isWeapon) NOTIF_ID_LOTTERY_WEAPON else NOTIF_ID_LOTTERY_ARMOR
        NotificationManagerCompat.from(context).notify(notifId, notification)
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
            .setContentIntent(createEnterEncounterIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_ENCOUNTER, notification)
    }

    suspend fun notifyTrainingCompleted(completedSkillEn: String, nextSkillEn: String? = null) {
        if (!hasNotificationPermission()) return
        val lang = preferences.prefs.first().language
        val localized = context.localizedContext(lang)
        val completedDisplay = TrainingDictZh.displayName(completedSkillEn, lang)
        val title = localized.getString(R.string.notif_training_done_title)
        val body = if (!nextSkillEn.isNullOrBlank()) {
            localized.getString(
                R.string.notif_training_done_next_body,
                completedDisplay,
                TrainingDictZh.displayName(nextSkillEn, lang),
            )
        } else {
            localized.getString(R.string.notif_training_done_body, completedDisplay)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_TRAINING)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createMainIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_TRAINING_DONE, notification)
    }

    suspend fun notifyTrainingPlanCompleted(completedSkillsEn: List<String>) {
        if (!hasNotificationPermission()) return
        val lang = preferences.prefs.first().language
        val localized = context.localizedContext(lang)
        val names = completedSkillsEn.joinToString("、") { TrainingDictZh.displayName(it, lang) }
        val title = localized.getString(R.string.notif_training_plan_done_title)
        val body = localized.getString(R.string.notif_training_plan_done_body, names)
        val notification = NotificationCompat.Builder(context, CHANNEL_TRAINING)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createMainIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_TRAINING_PLAN, notification)
    }

    suspend fun notifyTrainingPlanPaused(skillEn: String) {
        if (!hasNotificationPermission()) return
        val lang = preferences.prefs.first().language
        val localized = context.localizedContext(lang)
        val display = TrainingDictZh.displayName(skillEn, lang)
        val title = localized.getString(R.string.notif_training_plan_paused_title)
        val body = localized.getString(R.string.notif_training_plan_paused_body, display)
        val notification = NotificationCompat.Builder(context, CHANNEL_TRAINING)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createMainIntent())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_TRAINING_PLAN, notification)
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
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

    private fun createEnterEncounterIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ENTER_ENCOUNTER, true)
        }
        return PendingIntent.getActivity(
            context,
            REQ_ENTER_ENCOUNTER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

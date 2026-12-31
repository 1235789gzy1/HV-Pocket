package com.hv.pocket.core.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hv.pocket.MainActivity
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.i18n.TrainingDictZh
import com.hv.pocket.core.ui.localizedContext
import com.hv.pocket.feature.bazaar.data.LotteryBetTracker
import com.hv.pocket.feature.bazaar.data.LotteryOutcome
import com.hv.pocket.feature.bazaar.data.MoogleMailSummary
import com.hv.pocket.feature.news.data.DawnRewardRecord
import com.hv.pocket.feature.news.data.EncounterRecord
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
        const val CHANNEL_ENCOUNTER   = "hv_random_encounter_v2"
        const val CHANNEL_TRAINING    = "hv_training_v2"
        const val CHANNEL_MAIL        = "hv_moogle_mail_v1"
        const val CHANNEL_LOTTERY     = "hv_lottery_v1"
        const val CHANNEL_MONSTER_LAB = "hv_monster_lab_v1"
        const val CHANNEL_KEEP_ALIVE  = "hv_keep_alive"
        private const val NOTIF_ID_DAWN = 1001
        private const val NOTIF_ID_ENCOUNTER = 1002
        private const val NOTIF_ID_TRAINING_DONE = 1003
        private const val NOTIF_ID_TRAINING_PLAN = 1004
        const val NOTIF_ID_KEEP_ALIVE = 1005
        private const val NOTIF_ID_LOTTERY_WEAPON = 1006
        private const val NOTIF_ID_LOTTERY_ARMOR = 1007
        private const val NOTIF_ID_MAIL = 1008
        private const val NOTIF_ID_MONSTER_LAB = 1009
        const val EXTRA_ENTER_ENCOUNTER = "com.hv.pocket.extra.ENTER_ENCOUNTER"
        const val EXTRA_OPEN_MAIL = "com.hv.pocket.extra.OPEN_MAIL"
        const val EXTRA_OPEN_MAIL_ID = "com.hv.pocket.extra.OPEN_MAIL_ID"
        const val ACTION_OPEN_MAIL = "com.hv.pocket.action.OPEN_MAIL"
        const val EXTRA_NAVIGATE_ROUTE = "com.hv.pocket.extra.NAVIGATE_ROUTE"
        const val ACTION_OPEN_ROUTE = "com.hv.pocket.action.OPEN_ROUTE"
        private const val REQ_ENTER_ENCOUNTER = 1002
        private const val REQ_OPEN_TRAINING = 1003
        private const val REQ_OPEN_TRAINING_PLAN = 1004
        private const val REQ_OPEN_LOTTERY_WEAPON = 1006
        private const val REQ_OPEN_LOTTERY_ARMOR = 1007
        private const val REQ_OPEN_MAIL = 1008
        private const val REQ_OPEN_MONSTER_LAB = 1009
        private val ALERT_VIBRATION_PATTERN = longArrayOf(0L, 220L, 120L, 220L)
    }

    fun createChannels(language: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val localized = context.localizedContext(language)
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val soundAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val dawnChannel = NotificationChannel(
            CHANNEL_DAWN_REWARD,
            localized.getString(R.string.notif_channel_dawn_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.notif_channel_dawn_desc)
            setShowBadge(false)
        }
        val encounterChannel = NotificationChannel(
            CHANNEL_ENCOUNTER,
            localized.getString(R.string.notif_channel_encounter_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.notif_channel_encounter_desc)
            enableVibration(true)
            vibrationPattern = ALERT_VIBRATION_PATTERN
            setSound(defaultSound, soundAttrs)
            setShowBadge(false)
        }
        val mailChannel = NotificationChannel(
            CHANNEL_MAIL,
            localized.getString(R.string.notif_channel_mail_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.notif_channel_mail_desc)
            enableVibration(true)
            vibrationPattern = ALERT_VIBRATION_PATTERN
            setSound(defaultSound, soundAttrs)
            setShowBadge(true)
        }
        val trainingChannel = NotificationChannel(
            CHANNEL_TRAINING,
            localized.getString(R.string.notif_channel_training_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.notif_channel_training_desc)
            enableVibration(true)
            setSound(defaultSound, soundAttrs)
            setShowBadge(false)
        }
        val lotteryChannel = NotificationChannel(
            CHANNEL_LOTTERY,
            localized.getString(R.string.notif_channel_lottery_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.notif_channel_lottery_desc)
            enableVibration(true)
            setSound(defaultSound, soundAttrs)
            setShowBadge(false)
        }
        val monsterLabChannel = NotificationChannel(
            CHANNEL_MONSTER_LAB,
            localized.getString(R.string.notif_channel_monster_lab_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.notif_channel_monster_lab_desc)
            enableVibration(true)
            setSound(defaultSound, soundAttrs)
            setShowBadge(false)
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
        // 清理旧版本渠道，避免系统通知设置中出现重复的「遭遇战提醒」与「训练与训练计划提醒」条目
        runCatching { manager.deleteNotificationChannel("hv_random_encounter") }
        runCatching { manager.deleteNotificationChannel("hv_training") }

        manager.createNotificationChannel(dawnChannel)
        manager.createNotificationChannel(encounterChannel)
        manager.createNotificationChannel(mailChannel)
        manager.createNotificationChannel(trainingChannel)
        manager.createNotificationChannel(lotteryChannel)
        manager.createNotificationChannel(monsterLabChannel)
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
        val lotteryRoute = if (isWeapon) {
            com.hv.pocket.navigation.Screen.BazaarWeaponLottery.route
        } else {
            com.hv.pocket.navigation.Screen.BazaarArmorLottery.route
        }
        val lotteryReq = if (isWeapon) REQ_OPEN_LOTTERY_WEAPON else REQ_OPEN_LOTTERY_ARMOR
        val notification = NotificationCompat.Builder(context, CHANNEL_LOTTERY)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createOpenRouteIntent(lotteryRoute, lotteryReq))
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val notifId = if (isWeapon) NOTIF_ID_LOTTERY_WEAPON else NOTIF_ID_LOTTERY_ARMOR
        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    suspend fun notifyMonsterLabGifts(monsterCount: Int, itemCount: Int, detailLine: String = "") {
        if (!hasNotificationPermission() || itemCount <= 0) return
        val localized = context.localizedContext(preferences.prefs.first().language)
        val title = localized.getString(R.string.notif_monster_lab_gift_title)
        val summary = localized.getString(R.string.notif_monster_lab_gift_body, monsterCount, itemCount)
        val expanded = if (detailLine.isNotBlank()) "$summary\n$detailLine" else summary
        val notification = NotificationCompat.Builder(context, CHANNEL_MONSTER_LAB)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setContentIntent(
                createOpenRouteIntent(
                    com.hv.pocket.navigation.Screen.BazaarMonsterLab.route,
                    REQ_OPEN_MONSTER_LAB,
                ),
            )
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_MONSTER_LAB, notification)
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
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_ENCOUNTER, notification)
    }

    /**
     * 新邮件通知栏推送：
     * - 使用高优先级通知渠道（跟随系统设置触发提示音与振动）；
     * - 设置桌面角标数字（Android 8+ 标准 setNumber + 常见国产桌面角标兼容）；
     * - 点击直达莫古力邮局页面。
     */
    suspend fun notifyNewMail(
        unreadMails: List<MoogleMailSummary>,
        totalUnreadCount: Int,
        silent: Boolean = false,
    ) {
        val safeCount = totalUnreadCount.coerceAtLeast(unreadMails.size)
        updateLauncherBadge(safeCount)
        if (!hasNotificationPermission() || safeCount <= 0) return

        val lang = preferences.prefs.first().language
        val localized = context.localizedContext(lang)
        val first = unreadMails.firstOrNull()
        val title = localized.getString(R.string.notif_mail_title, safeCount)
        val singleLine = if (first != null) {
            val subj = first.subject.ifBlank { localized.getString(R.string.sub_mm_no_subject) }
            "${first.senderOrRecipient}: $subj"
        } else {
            localized.getString(R.string.notif_mail_body_generic, safeCount)
        }
        val bigText = if (unreadMails.size > 1) {
            unreadMails.take(5).joinToString("\n") { m ->
                val subj = m.subject.ifBlank { localized.getString(R.string.sub_mm_no_subject) }
                "• ${m.senderOrRecipient}: $subj"
            }
        } else {
            singleLine
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_MAIL)
            .setSmallIcon(R.drawable.ic_hv_favicon)
            .setContentTitle(title)
            .setContentText(singleLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(createOpenMailIntent(first?.mailId))
            .setNumber(safeCount)
            .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EMAIL)
            .setAutoCancel(true)
        if (silent) {
            builder.setSilent(true).setOnlyAlertOnce(true)
        } else {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
        val notification = builder.build()
        applyMiuiBadgeCount(notification, safeCount)
        NotificationManagerCompat.from(context).notify(NOTIF_ID_MAIL, notification)
    }

    private fun applyMiuiBadgeCount(notification: Notification, count: Int) {
        runCatching {
            val field = notification.javaClass.getDeclaredField("extraNotification")
            val extraNotification = field.get(notification) ?: return
            val method = extraNotification.javaClass.getDeclaredMethod("setMessageCount", Int::class.javaPrimitiveType)
            method.invoke(extraNotification, count)
        }
    }

    fun clearMailNotificationAndBadge() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_MAIL)
        }
        updateLauncherBadge(0)
    }

    /** 进入遭遇战或战斗结算后立即清除旧的遭遇战通知，避免残留过时提醒。 */
    fun clearEncounterNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_ENCOUNTER)
        }
    }

    /**
     * 更新桌面应用图标角标数字（除 Android 8+ 通知渠道原生 setNumber + MIUI extraNotification 外，
     * 兼容华为/荣耀/Vivo/OPPO/三星桌面角标接口）。
     */
    fun updateLauncherBadge(count: Int) {
        val safe = count.coerceAtLeast(0)
        // Huawei EMUI / HarmonyOS
        runCatching {
            val extra = Bundle().apply {
                putString("package", context.packageName)
                putString("class", MainActivity::class.java.name)
                putInt("badgenumber", safe)
            }
            context.contentResolver.call(
                Uri.parse("content://com.huawei.android.launcher.settings/badge/"),
                "change_badge",
                null,
                extra,
            )
        }
        // Honor MagicOS
        runCatching {
            val extra = Bundle().apply {
                putString("package", context.packageName)
                putString("class", MainActivity::class.java.name)
                putInt("badgenumber", safe)
            }
            context.contentResolver.call(
                Uri.parse("content://com.hihonor.android.launcher.settings/badge/"),
                "change_badge",
                null,
                extra,
            )
        }
        // Vivo OriginOS / FuntouchOS
        runCatching {
            val intent = Intent("launcher.action.CHANGE_APPLICATION_NOTIFICATION_NUM").apply {
                putExtra("packageName", context.packageName)
                putExtra("className", MainActivity::class.java.name)
                putExtra("notificationNum", safe)
            }
            context.sendBroadcast(intent)
        }
        // Samsung OneUI
        runCatching {
            val intent = Intent("android.intent.action.BADGE_COUNT_UPDATE").apply {
                putExtra("badge_count", safe)
                putExtra("badge_count_package_name", context.packageName)
                putExtra("badge_count_class_name", MainActivity::class.java.name)
            }
            context.sendBroadcast(intent)
        }
        // OPPO ColorOS
        runCatching {
            val extra = Bundle().apply {
                putInt("app_badge_count", safe)
            }
            context.contentResolver.call(
                Uri.parse("content://com.android.badge/badge"),
                "setAppBadgeCount",
                null,
                extra,
            )
        }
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
            .setContentIntent(
                createOpenRouteIntent(
                    com.hv.pocket.navigation.Screen.CharacterTraining.route,
                    REQ_OPEN_TRAINING,
                ),
            )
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
            .setContentIntent(
                createOpenRouteIntent(
                    com.hv.pocket.navigation.Screen.CharacterTraining.route,
                    REQ_OPEN_TRAINING_PLAN,
                ),
            )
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
            .setContentIntent(
                createOpenRouteIntent(
                    com.hv.pocket.navigation.Screen.CharacterTraining.route,
                    REQ_OPEN_TRAINING_PLAN,
                ),
            )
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

    private fun createOpenRouteIntent(route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_ROUTE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAVIGATE_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createOpenMailIntent(mailId: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_MAIL
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MAIL, true)
            if (!mailId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_MAIL_ID, mailId)
            }
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN_MAIL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

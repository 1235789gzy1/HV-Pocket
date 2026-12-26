package com.hv.pocket.core.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.i18n.TrainingDictZh
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.notification.HvNotificationManager
import com.hv.pocket.core.ui.localizedContext
import com.hv.pocket.feature.bazaar.data.LotteryBetTracker
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorManager
import com.hv.pocket.feature.character.domain.DaemonScheduleHelper
import com.hv.pocket.feature.character.domain.TrainingPlanManager
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * 后台保活前台服务（dataSync）：
 * - 以低优先级静默常驻通知保持进程在后台存活，防止国产 ROM / Doze 延迟推送；
 * - 持续监测：
 *   1. 每半小时随机遭遇战与每日新的一天奖励（按设定间隔轮询 e-hentai.org/news.php）；
 *   2. 角色训练完成提醒与训练计划自动续跑（每 5 分钟同步一次训练状态）；
 * - 兼容 Android 15 dataSync 6 小时超时回调（onTimeout），超时时无缝移交 WorkManager 兜底。
 */
@AndroidEntryPoint
class HvKeepAliveService : Service() {

    @Inject lateinit var preferencesRepository: AppPreferencesRepository
    @Inject lateinit var notificationManager: HvNotificationManager
    @Inject lateinit var newsMonitorManager: NewsMonitorManager
    @Inject lateinit var trainingPlanManager: TrainingPlanManager
    @Inject lateinit var lotteryBetTracker: LotteryBetTracker
    @Inject lateinit var lotteryAutoRefresher: com.hv.pocket.feature.bazaar.data.LotteryAutoRefresher
    @Inject lateinit var mailMonitorManager: MailMonitorManager
    @Inject lateinit var monsterLabMonitorManager: MonsterLabMonitorManager
    @Inject lateinit var httpClient: HvHttpClient

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var lastTrainingPollMs: Long = 0L
    private var trainingAnchorStartMs: Long = 0L
    private var lastWatchedFinishMs: Long = 0L
    private var lastLotteryCheckMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            monitorJob?.cancel()
            serviceScope.launch {
                try {
                    preferencesRepository.setKeepAliveEnabled(false)
                } finally {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
            return START_NOT_STICKY
        }

        val initialLang = runCatching {
            Locale.getDefault().language.ifBlank { "zh" }
        }.getOrDefault("zh")
        notificationManager.createChannels(initialLang)
        val initialStatus = localizedContext(initialLang).getString(R.string.notif_keep_alive_starting)
        val notif = notificationManager.buildKeepAliveNotification(
            language = initialLang,
            statusText = initialStatus,
            stopIntent = createStopPendingIntent(),
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    HvNotificationManager.NOTIF_ID_KEEP_ALIVE,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(HvNotificationManager.NOTIF_ID_KEEP_ALIVE, notif)
            }
        } catch (t: Throwable) {
            Timber.e(t, "Failed to enter foreground in HvKeepAliveService")
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitorLoop()
        return START_STICKY
    }

    private fun startMonitorLoop() {
        if (monitorJob?.isActive == true) return
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

        monitorJob = serviceScope.launch {
            while (isActive) {
                try {
                    val prefs = preferencesRepository.prefs.first()
                    if (!prefs.keepAliveEnabled) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@launch
                    }

                    val now = System.currentTimeMillis()
                    var activeTrainingEn: String? = null

                    if (httpClient.cookieJar.hasValidSession()) {
                        // 1. Encounter / Dawn Reward check (default 10m, user configurable)
                        val newsState = newsMonitorManager.state.value
                        if (newsState.autoCheckEnabled) {
                            val elapsed = now - newsState.lastCheckedAtMillis
                            val intervalMs = prefs.daemonEncounterIntervalMin.coerceIn(1, 180) * 60_000L
                            if (elapsed >= intervalMs) {
                                newsMonitorManager.checkNewsNow()
                            }
                        }

                        // 2. Training monitor: auto-calibrated 3 checkpoints when active, else unified fallback interval
                        if (prefs.daemonTrainingEnabled && !prefs.isekaiMode) {
                            val (watchedName, watchedFinishAt) = trainingPlanManager.watchedTrainingSnapshot()
                            if (watchedFinishAt != lastWatchedFinishMs) {
                                lastWatchedFinishMs = watchedFinishAt
                                trainingAnchorStartMs = now
                            }
                            activeTrainingEn = watchedName
                            val trainingDue = DaemonScheduleHelper.isTrainingCheckDue(
                                nowMillis = now,
                                lastPollAtMillis = lastTrainingPollMs,
                                watchedFinishAtMillis = watchedFinishAt,
                                anchorStartMillis = trainingAnchorStartMs,
                                intervalMinutes = prefs.daemonTrainingIntervalMin,
                            )
                            if (trainingDue) {
                                lastTrainingPollMs = now
                                activeTrainingEn = trainingPlanManager.checkAndAdvanceFromBackground()
                            }
                        }

                        // 3. Lottery monitor: UTC 00:00 & UTC 12:00 (user configurable UTC hours)
                        // 彩票仅在主世界开奖，即使当前处于异世界也要按时检查开奖并推送通知
                        if (prefs.daemonLotteryEnabled) {
                            val utcDue = DaemonScheduleHelper.isLotteryUtcCheckDue(
                                nowMillis = now,
                                lastCheckedAtMillis = lastLotteryCheckMs,
                                utcHoursCsv = prefs.daemonLotteryUtcHours,
                            )
                            val pendingResultDue = lotteryBetTracker.hasPendingDue(now)
                            if (utcDue || pendingResultDue) {
                                if (utcDue) lastLotteryCheckMs = now
                                lotteryBetTracker.checkPendingResults(now, force = utcDue)
                                if (utcDue) {
                                    runCatching { lotteryAutoRefresher.refreshIfDue(now) }
                                }
                            }
                        }

                        // 4. MoogleMail monitor (default 30m, user configurable)
                        if (prefs.daemonMailEnabled) {
                            val mailState = mailMonitorManager.state.value
                            val elapsed = now - mailState.lastCheckedAtMillis
                            val intervalMs = prefs.daemonMailIntervalMin.coerceIn(1, 180) * 60_000L
                            if (elapsed >= intervalMs) {
                                mailMonitorManager.checkMailNow(force = false)
                            }
                        }

                        // 5. Monster Lab gift monitor (Persistent only, default 8h, gifts refresh ~24h after last collection)
                        if (prefs.daemonMonsterLabEnabled) {
                            val mlState = monsterLabMonitorManager.state.value
                            val elapsed = now - mlState.lastCheckedAtMillis
                            val intervalMs = prefs.daemonMonsterLabIntervalHours.coerceIn(1, 24) * 3_600_000L
                            if (elapsed >= intervalMs) {
                                monsterLabMonitorManager.checkMonsterLabNow(force = false)
                            }
                        }
                    }

                    val localized = localizedContext(prefs.language)
                    val timeStr = timeFmt.format(Date(now))
                    val statusLine = if (!activeTrainingEn.isNullOrBlank()) {
                        localized.getString(
                            R.string.notif_keep_alive_status_training,
                            TrainingDictZh.displayName(activeTrainingEn, prefs.language),
                            timeStr,
                        )
                    } else {
                        localized.getString(R.string.notif_keep_alive_status_idle, timeStr)
                    }
                    updateNotification(prefs.language, statusLine)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Timber.w(t, "HvKeepAliveService tick error")
                }

                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun updateNotification(language: String, statusText: String) {
        val notif = notificationManager.buildKeepAliveNotification(
            language = language,
            statusText = statusText,
            stopIntent = createStopPendingIntent(),
        )
        runCatching {
            NotificationManagerCompat.from(this).notify(HvNotificationManager.NOTIF_ID_KEEP_ALIVE, notif)
        }
    }

    private fun createStopPendingIntent(): PendingIntent {
        val intent = Intent(this, HvKeepAliveService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this,
            REQ_STOP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Android 15 (API 35+) dataSync FGS 6-hour limit callback:
     * gracefully hand off to WorkManager and stop self to prevent ForegroundServiceDidNotStopInTimeException.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Timber.w("HvKeepAliveService reached system FGS timeout; handing off to WorkManager")
        newsMonitorManager.scheduleNextBackgroundCheck(delayMinutes = 10L)
        trainingPlanManager.scheduleCheckAfter(delaySeconds = 300L)
        mailMonitorManager.scheduleNextBackgroundCheck(delayMinutes = 30L)
        monsterLabMonitorManager.scheduleNextBackgroundCheck(delayHours = 8L)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.hv.pocket.action.KEEP_ALIVE_START"
        const val ACTION_STOP = "com.hv.pocket.action.KEEP_ALIVE_STOP"
        private const val REQ_STOP = 2005
        private const val TICK_INTERVAL_MS = 60_000L
        private const val TRAINING_POLL_INTERVAL_MS = 5 * 60_000L
    }
}

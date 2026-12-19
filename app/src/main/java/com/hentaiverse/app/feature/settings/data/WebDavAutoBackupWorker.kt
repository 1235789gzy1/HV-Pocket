package com.hentaiverse.app.feature.settings.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

enum class WebDavBackupIntervalUnit(val key: String) {
    MINUTE("minute"),
    HOUR("hour"),
    DAY("day"),
    WEEK("week"),
    MONTH("month"),
    QUARTER("quarter"),
    YEAR("year"),
    ;

    companion object {
        fun fromKey(raw: String?): WebDavBackupIntervalUnit =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: DAY
    }
}

object WebDavAutoBackupScheduler {
    private const val UNIQUE_WORK_NAME = "hv_webdav_auto_backup"

    /**
     * 按 **UTC 00:00** 为锚点计算下一次自动备份触发时刻（毫秒时间戳）。
     * - minute(N)：以当日 UTC 00:00 起每 N 分钟对齐；
     * - hour(N)：以当日 UTC 00:00 起每 N 小时对齐；
     * - day(N)：次日（或 +N 天）UTC 00:00；
     * - week(N)：下个周一 UTC 00:00（+ (N-1) 周）；
     * - month(N)：下 N 个月的 1 号 UTC 00:00；
     * - quarter(N)：下 N 个季度的首日（1/4/7/10 月 1 号）UTC 00:00；
     * - year(N)：下 N 年的 1 月 1 日 UTC 00:00。
     */
    fun computeNextUtcRunMillis(
        nowMillis: Long,
        intervalValue: Int,
        unit: WebDavBackupIntervalUnit,
    ): Long {
        val n = intervalValue.coerceIn(1, 9999).toLong()
        val nowUtc = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC)
        val todayUtc0 = nowUtc.toLocalDate().atStartOfDay(ZoneOffset.UTC)

        val nextUtc: ZonedDateTime = when (unit) {
            WebDavBackupIntervalUnit.MINUTE -> {
                val minsSinceMidnight = java.time.Duration.between(todayUtc0, nowUtc).toMinutes()
                val nextSlotMin = ((minsSinceMidnight / n) + 1L) * n
                todayUtc0.plusMinutes(nextSlotMin)
            }
            WebDavBackupIntervalUnit.HOUR -> {
                val hoursSinceMidnight = java.time.Duration.between(todayUtc0, nowUtc).toHours()
                val nextSlotHour = ((hoursSinceMidnight / n) + 1L) * n
                todayUtc0.plusHours(nextSlotHour)
            }
            WebDavBackupIntervalUnit.DAY -> {
                todayUtc0.plusDays(n)
            }
            WebDavBackupIntervalUnit.WEEK -> {
                val nextMonday = todayUtc0.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                nextMonday.plusWeeks(n - 1L)
            }
            WebDavBackupIntervalUnit.MONTH -> {
                val firstOfThisMonth = nowUtc.toLocalDate().withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC)
                firstOfThisMonth.plusMonths(n)
            }
            WebDavBackupIntervalUnit.QUARTER -> {
                val currentQuarterMonth = ((nowUtc.monthValue - 1) / 3) * 3 + 1
                val firstOfQuarter = nowUtc.toLocalDate()
                    .withMonth(currentQuarterMonth)
                    .withDayOfMonth(1)
                    .atStartOfDay(ZoneOffset.UTC)
                firstOfQuarter.plusMonths(n * 3L)
            }
            WebDavBackupIntervalUnit.YEAR -> {
                val firstOfYear = nowUtc.toLocalDate().withDayOfYear(1).atStartOfDay(ZoneOffset.UTC)
                firstOfYear.plusYears(n)
            }
        }
        return nextUtc.toInstant().toEpochMilli().coerceAtLeast(nowMillis + 60_000L)
    }

    fun scheduleNext(
        context: Context,
        intervalValue: Int,
        unitKey: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val unit = WebDavBackupIntervalUnit.fromKey(unitKey)
        val nextRunMillis = computeNextUtcRunMillis(nowMillis, intervalValue, unit)
        val delayMs = (nextRunMillis - nowMillis).coerceAtLeast(60_000L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<WebDavAutoBackupWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
        Timber.i("Scheduled WebDAV auto-backup in ${delayMs / 1000}s (UTC target: ${Instant.ofEpochMilli(nextRunMillis)})")
        return nextRunMillis
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        Timber.i("Cancelled WebDAV auto-backup")
    }
}

@HiltWorker
class WebDavAutoBackupWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val prefsRepo: AppPreferencesRepository,
    private val backupManager: AppBackupManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = prefsRepo.prefs.first()
        if (!prefs.webdavAutoBackupEnabled || prefs.webdavUrl.isBlank()) {
            Timber.d("WebDavAutoBackupWorker skipped: disabled or empty URL")
            return Result.success()
        }
        val options = backupManager.decodeExportOptions(prefs.backupExportOptionsJson)
        if (options.hasAnySelected) {
            val res = backupManager.uploadToWebDav(
                baseUrl = prefs.webdavUrl,
                user = prefs.webdavUser,
                pass = prefs.webdavPass,
                fileName = prefs.webdavFileName,
                options = options,
            )
            res.onSuccess {
                prefsRepo.setWebDavLastAutoBackupMillis(System.currentTimeMillis())
                Timber.i("WebDAV auto-backup succeeded: $it")
            }.onFailure { e ->
                Timber.w(e, "WebDAV auto-backup failed")
            }
        }
        // 无论本次成功或失败，都按 UTC 0 周期排期下一次
        WebDavAutoBackupScheduler.scheduleNext(
            context = appContext,
            intervalValue = prefs.webdavAutoBackupIntervalValue,
            unitKey = prefs.webdavAutoBackupIntervalUnit,
        )
        return Result.success()
    }
}

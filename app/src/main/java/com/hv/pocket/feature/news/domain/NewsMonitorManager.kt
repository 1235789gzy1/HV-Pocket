package com.hv.pocket.feature.news.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.notification.HvNotificationManager
import com.hv.pocket.feature.battle.data.BattleWorldSession
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.news.data.EhNewsParser
import com.hv.pocket.feature.news.data.EncounterRecord
import com.hv.pocket.feature.news.data.EncounterStatus
import com.hv.pocket.feature.news.data.NewsCheckStatus
import com.hv.pocket.feature.news.data.NewsCheckWorker
import com.hv.pocket.feature.news.data.NewsMonitorRepository
import com.hv.pocket.feature.news.data.NewsMonitorState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 若本地已缓存有效的随机遭遇战 key，在非强制模式下跳过 news.php 刷新，
 * 避免向 E-Hentai 重新请求覆盖掉手里尚未消耗的旧 key（打完本场后可立即拉取新 key 实现连打两场）。
 */
internal fun shouldSkipNewsRefresh(
    state: NewsMonitorState,
    force: Boolean = false,
): Boolean = !force && state.currentEncounter?.status == EncounterStatus.ACTIVE

sealed interface EncounterEnterResult {
    data class EnteredBattle(val finalUrl: String, val html: String) : EncounterEnterResult
    data object MarkedInvalid : EncounterEnterResult
}

/**
 * Coordinates periodic checks (default every 10 minutes) of https://e-hentai.org/news.php:
 * 1. Captures "Dawn of a New Day" reward banner after UTC 00:00 and sends a notification.
 * 2. Captures Random Encounter URLs (placeholder until live encounter DOM is confirmed),
 *    caches the URL until a new encounter URL appears, sends a notification, and allows
 *    entering the encounter from the Home screen.
 * 3. If accessing a cached encounter URL fails to enter battle, marks it [EncounterStatus.INVALIDATED]
 *    WITHOUT removing it, so the user can retry if it was a transient network error.
 */
@Singleton
class NewsMonitorManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HvHttpClient,
    private val parser: EhNewsParser,
    private val repository: NewsMonitorRepository,
    private val notificationManager: HvNotificationManager,
    private val equippedGearCache: EquippedGearCache,
    private val battleWorldSession: BattleWorldSession,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isCheckingFlow = MutableStateFlow(false)
    private val pendingPostEncounterRefresh = AtomicBoolean(false)
    private var foregroundLoopStarted = false

    val state: StateFlow<NewsMonitorState> = combine(
        repository.state,
        isCheckingFlow,
    ) { repoState, checking ->
        repoState.copy(isChecking = checking)
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = NewsMonitorState(),
    )

    companion object {
        const val NEWS_URL = "https://e-hentai.org/news.php"
        private const val WORK_NAME = "hv_news_periodic_check"
    }

    fun startMonitoring() {
        scheduleNextBackgroundCheck()
        if (foregroundLoopStarted) return
        foregroundLoopStarted = true
        scope.launch {
            while (isActive) {
                val current = repository.state.first()
                if (current.autoCheckEnabled && httpClient.cookieJar.hasValidSession()) {
                    val elapsed = System.currentTimeMillis() - current.lastCheckedAtMillis
                    val intervalMs = current.checkIntervalMinutes * 60_000L
                    if (elapsed >= intervalMs) {
                        checkNewsNow()
                    }
                }
                delay(60_000L) // check schedule every minute while process is alive
            }
        }
    }

    fun scheduleNextBackgroundCheck(delayMinutes: Long = 10L) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<NewsCheckWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    suspend fun checkNewsNow(force: Boolean = false, renotifyIfActive: Boolean = false): Boolean {
        val currentBefore = repository.state.first()
        if (shouldSkipNewsRefresh(currentBefore, force)) {
            Timber.d("Skipping news.php refresh: active encounter cached (${currentBefore.currentEncounter?.encounterKey})")
            return false
        }
        if (!isCheckingFlow.compareAndSet(expect = false, update = true)) return false
        val now = System.currentTimeMillis()
        return try {
            if (!httpClient.cookieJar.hasValidSession()) {
                repository.updateCheckMeta(now, NewsCheckStatus.SIGN_IN_REQUIRED)
                return false
            }
            val result = httpClient.get(NEWS_URL)
            if (!result.isSuccess) {
                repository.updateCheckMeta(now, if (result.statusCode == 401) NewsCheckStatus.SIGN_IN_REQUIRED else NewsCheckStatus.FAILED)
                return false
            }

            val parsed = parser.parse(result.body, now)
            if (!parsed.isLoggedIn || result.finalUrl.contains("/bounce_login.php", ignoreCase = true)) {
                repository.updateCheckMeta(now, NewsCheckStatus.SIGN_IN_REQUIRED)
                return false
            }
            val prevState = repository.state.first()

            // 1. Dawn of a New Day check (only notify once per UTC date)
            parsed.dawnReward?.let { dawn ->
                val alreadyCapturedToday = prevState.latestDawnReward?.utcDate == dawn.utcDate
                if (!alreadyCapturedToday) {
                    repository.saveDawnReward(dawn)
                    notificationManager.notifyDawnReward(dawn)
                    Timber.i("Captured Dawn of a New Day: ${dawn.rewardSummary}")
                }
            }

            // 2. Random Encounter check (keep cached until a NEW unique URL appears;
            // 若当前无有效缓存且用户手动/战后强制刷新时 news.php 仍挂着可用 key，也允许重新捕获)
            var notifiedEncounter = false
            if (!parsed.encounterUrl.isNullOrBlank() && !parsed.encounterKey.isNullOrBlank() &&
                (parsed.encounterKey != prevState.lastHandledEncounterKey || (force && prevState.currentEncounter == null))
            ) {
                val prevEncounter = prevState.currentEncounter
                val isNewEncounter = prevEncounter == null ||
                    prevEncounter.status != EncounterStatus.ACTIVE ||
                    (prevEncounter.url != parsed.encounterUrl && prevEncounter.encounterKey != parsed.encounterKey)

                if (isNewEncounter) {
                    val newRecord = EncounterRecord(
                        url = parsed.encounterUrl,
                        encounterKey = parsed.encounterKey,
                        discoveredAtMillis = now,
                        status = EncounterStatus.ACTIVE,
                    )
                    repository.saveEncounter(newRecord)
                    notificationManager.notifyRandomEncounter(newRecord)
                    notifiedEncounter = true
                    Timber.i("New Random Encounter captured: ${newRecord.url}")
                }
            }
            if (!notifiedEncounter && renotifyIfActive) {
                val activeCached = repository.state.first().currentEncounter
                    ?.takeIf { it.status == EncounterStatus.ACTIVE }
                if (activeCached != null) {
                    notificationManager.notifyRandomEncounter(activeCached)
                }
            }

            val hasActiveEncounter = repository.state.first().currentEncounter?.status == EncounterStatus.ACTIVE
            val status = when {
                parsed.dawnReward != null && hasActiveEncounter -> NewsCheckStatus.DAWN_AND_ENCOUNTER
                parsed.dawnReward != null -> NewsCheckStatus.DAWN
                hasActiveEncounter -> NewsCheckStatus.ENCOUNTER
                else -> NewsCheckStatus.NO_EVENTS
            }
            repository.updateCheckMeta(now, status)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "News check failed")
            repository.updateCheckMeta(now, NewsCheckStatus.FAILED)
            false
        } finally {
            isCheckingFlow.value = false
        }
    }

    /**
     * Attempts to enter the currently cached encounter URL via direct HTTP request.
     * If accessing it does NOT enter a battle (or hits a network error), marks it
     * [EncounterStatus.INVALIDATED] WITHOUT deleting the cached record.
     */
    suspend fun tryEnterCachedEncounter(): EncounterEnterResult {
        val encounter = repository.state.first().currentEncounter
            ?: return EncounterEnterResult.MarkedInvalid

        // 进入遭遇战前若本地尚未记录主手武器，先静默拉取一次装备页（遭遇战无战前准备界面）
        equippedGearCache.syncFromServer(force = false)

        val now = System.currentTimeMillis()
        // 遭遇战永远在主世界：异世界模式下也必须按主世界地址进入，否则会被改写成 /isekai/ 而失败。
        val result = httpClient.getPersistent(encounter.url)
        if (!result.isSuccess) {
            val reason = result.errorMessage ?: "HTTP ${result.statusCode}"
            repository.saveEncounter(
                encounter.copy(
                    status = EncounterStatus.INVALIDATED,
                    attemptCount = encounter.attemptCount + 1,
                    lastAttemptAtMillis = now,
                    lastReason = reason,
                )
            )
            return EncounterEnterResult.MarkedInvalid
        }

        return if (parser.isEnteredBattle(result.body, result.finalUrl)) {
            // 遭遇战固定发生在主世界：锁定本场战斗的世界，避免后续战斗请求被改写到异世界。
            battleWorldSession.enter(isekai = false)
            // 已从应用内或通知成功进入遭遇战：立即消除旧的遭遇战通知
            notificationManager.clearEncounterNotification()
            // 标记本场为遭遇战，战斗结束后立即自动拉取新的遭遇战 key（实现连打两场）
            pendingPostEncounterRefresh.set(true)
            EncounterEnterResult.EnteredBattle(result.finalUrl, result.body)
        } else {
            val reason = "battle_not_entered"
            repository.saveEncounter(
                encounter.copy(
                    status = EncounterStatus.INVALIDATED,
                    attemptCount = encounter.attemptCount + 1,
                    lastAttemptAtMillis = now,
                    lastReason = reason,
                )
            )
            EncounterEnterResult.MarkedInvalid
        }
    }

    fun updateDawnHomeState(utcDate: String, sessionId: String, dismiss: Boolean) {
        scope.launch { repository.updateDawnHomeState(utcDate, sessionId, dismiss) }
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        repository.setAutoCheckEnabled(enabled)
        if (enabled) scheduleNextBackgroundCheck(repository.state.first().checkIntervalMinutes.toLong())
    }

    suspend fun setCheckIntervalMinutes(minutes: Int) {
        val safe = minutes.coerceIn(1, 180)
        repository.setCheckIntervalMinutes(safe)
        if (repository.state.first().autoCheckEnabled) {
            scheduleNextBackgroundCheck(safe.toLong())
        }
    }

    /** 清除当前遭遇战提醒（点击进入后调用，无论成功失败）。 */
    suspend fun clearCurrentEncounter() {
        repository.clearEncounterManually()
    }

    /**
     * 遭遇战战斗结束时调用：若本场由缓存 key 进入，则立即强制刷新一次 news.php 获取新 key，
     * 使玩家在打完一场后可立刻连打下一场。
     */
    fun onBattleFinished() {
        // 遭遇战结算完成时兜底消除旧通知（若后续查到新遭遇战 key 会重新发新通知）
        notificationManager.clearEncounterNotification()
        if (pendingPostEncounterRefresh.compareAndSet(true, false)) {
            scope.launch {
                Timber.i("Encounter battle finished; immediately checking news.php for next encounter key")
                checkNewsNow(force = true)
            }
        }
    }
}

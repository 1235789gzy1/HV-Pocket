package com.hentaiverse.app.feature.news.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class NewsCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val newsMonitorManager: NewsMonitorManager,
    private val newsMonitorRepository: NewsMonitorRepository,
    private val cookieJar: SessionCookieJar,
    private val preferencesRepository: AppPreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val state = newsMonitorRepository.state.first()
        if (!state.autoCheckEnabled) {
            Timber.d("NewsCheckWorker skipped: auto-check disabled")
            return Result.success()
        }

        // 异世界模式下同样要检查：随机遭遇战虽然属于主世界，但玩家在异世界爬塔时
        // 收到通知、点进主世界遭遇战、打完后继续回异世界，是正常玩法。
        // 进入遭遇战时由 NewsMonitorManager 强制使用主世界地址。
        if (cookieJar.hasValidSession()) {
            newsMonitorManager.checkNewsNow()
        } else {
            Timber.d("NewsCheckWorker skipped: no valid EH session")
        }

        // Chain the next 10-minute background check
        newsMonitorManager.scheduleNextBackgroundCheck(state.checkIntervalMinutes.toLong().coerceAtLeast(10L))
        return Result.success()
    }
}

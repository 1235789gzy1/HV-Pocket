package com.hentaiverse.app.feature.news.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val state = newsMonitorRepository.state.first()
        if (!state.autoCheckEnabled) {
            Timber.d("NewsCheckWorker skipped: auto-check disabled")
            return Result.success()
        }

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

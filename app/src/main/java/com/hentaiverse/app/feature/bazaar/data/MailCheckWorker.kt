package com.hentaiverse.app.feature.bazaar.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.feature.bazaar.domain.MailMonitorManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class MailCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val preferencesRepository: AppPreferencesRepository,
    private val mailMonitorManager: MailMonitorManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.prefs.first()
        if (!prefs.daemonMailEnabled) {
            Timber.d("MailCheckWorker skipped: mail monitor disabled")
            return Result.success()
        }
        mailMonitorManager.checkMailNow(force = false)
        mailMonitorManager.scheduleNextBackgroundCheck(prefs.daemonMailIntervalMin.toLong())
        return Result.success()
    }
}

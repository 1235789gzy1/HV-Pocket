package com.hv.pocket.feature.bazaar.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class MonsterLabCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val preferencesRepository: AppPreferencesRepository,
    private val monsterLabMonitorManager: MonsterLabMonitorManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.prefs.first()
        if (!prefs.daemonMonsterLabEnabled) {
            Timber.d("MonsterLabCheckWorker skipped: monster lab monitor disabled")
            return Result.success()
        }
        monsterLabMonitorManager.checkMonsterLabNow(force = false)
        monsterLabMonitorManager.scheduleNextBackgroundCheck(prefs.daemonMonsterLabIntervalHours.toLong())
        return Result.success()
    }
}

package com.hentaiverse.app.feature.character.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.feature.character.domain.TrainingPlanManager
import com.hentaiverse.app.feature.character.presentation.CharacterTrainingViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber

@HiltWorker
class TrainingCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val cookieJar: SessionCookieJar,
    private val trainingPlanManager: TrainingPlanManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!cookieJar.hasValidSession()) {
            Timber.d("TrainingCheckWorker skipped: no valid session")
            return Result.success()
        }
        val res = httpClient.get(CharacterTrainingViewModel.TRAINING_URL)
        if (!res.isSuccess) {
            Timber.w("TrainingCheckWorker fetch failed: HTTP ${res.statusCode}")
            return Result.retry()
        }
        val parsed = parser.parseTraining(res.body)
        trainingPlanManager.syncAndAdvancePlan(parsed, notifyOnComplete = true)
        return Result.success()
    }
}

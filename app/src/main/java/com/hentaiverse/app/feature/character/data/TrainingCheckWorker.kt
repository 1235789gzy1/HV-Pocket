package com.hentaiverse.app.feature.character.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.feature.character.domain.TrainingPlanManager
import com.hentaiverse.app.feature.character.presentation.CharacterTrainingViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class TrainingCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val cookieJar: SessionCookieJar,
    private val trainingPlanManager: TrainingPlanManager,
    private val preferencesRepository: AppPreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // 异世界（赛季服）没有训练系统：请求只会回退成角色主页。
        // 不拦住的话完成闸门会一直重排检查，形成每分钟一次的无意义请求。
        if (preferencesRepository.prefs.first().isekaiMode) {
            Timber.d("TrainingCheckWorker skipped: isekai mode has no training")
            return Result.success()
        }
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

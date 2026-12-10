package com.hentaiverse.app.feature.character.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.notification.HvNotificationManager
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.CharacterTrainingPage
import com.hentaiverse.app.feature.character.data.TrainingCheckWorker
import com.hentaiverse.app.feature.character.data.TrainingPlanRepository
import com.hentaiverse.app.feature.character.presentation.CharacterTrainingViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrainingPlanManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val planRepository: TrainingPlanRepository,
    private val notificationManager: HvNotificationManager,
) {
    /**
     * 安排在当前训练结束约 5 秒后由后台 [TrainingCheckWorker] 自动拉取进度、发送完成通知并续跑训练计划。
     */
    fun scheduleCheckAfter(delaySeconds: Long) {
        val safeDelay = (delaySeconds + 5L).coerceAtLeast(10L)
        val req = OneTimeWorkRequestBuilder<TrainingCheckWorker>()
            .setInitialDelay(safeDelay, TimeUnit.SECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req,
        )
        Timber.d("Scheduled TrainingCheckWorker in ${safeDelay}s")
    }

    fun cancelScheduledCheck() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    /**
     * 后台主动拉取训练页面并推进训练计划/发送完成通知（供前台保活服务调用）。
     * 返回当前进行中的训练英文名（若空闲则返回 null）。
     */
    suspend fun checkAndAdvanceFromBackground(): String? {
        if (!httpClient.cookieJar.hasValidSession()) return null
        val cur = planRepository.state.value
        val shouldPoll = cur.lastWatchedActiveName != null || (cur.autoRunEnabled && cur.items.isNotEmpty())
        if (!shouldPoll) return null
        val res = httpClient.get(CharacterTrainingViewModel.TRAINING_URL)
        if (!res.isSuccess) return cur.lastWatchedActiveName
        val parsed = parser.parseTraining(res.body)
        val updated = syncAndAdvancePlan(parsed, notifyOnComplete = true)
        return updated.activeTraining?.name
    }

    /**
     * 同步最新训练页面状态：
     * 1. 若有正在进行的训练，记录其名称并排期结束通知；
     * 2. 自动清理计划中已达到目标等级的条目；
     * 3. 若当前空闲且计划已开启自动连续训练，则自动启动下一级训练并排期下一次检查；
     * 4. 根据是否完成单次训练 / 完成全部计划 / 暂停，发送对应系统通知。
     *
     * 返回可能因自动开启下一级而更新后的 [CharacterTrainingPage]。
     */
    suspend fun syncAndAdvancePlan(
        page: CharacterTrainingPage,
        notifyOnComplete: Boolean,
    ): CharacterTrainingPage {
        if (!page.isLoggedIn) return page

        val curPlan = planRepository.state.value
        val prevActiveName = curPlan.lastWatchedActiveName
        val levelsByName = page.items.associate { it.name.lowercase() to it }

        // 1. 清理已达目标等级或已满级的计划条目
        val completedPlanNames = mutableListOf<String>()
        val remainingPlans = curPlan.items.filter { plan ->
            val entry = levelsByName[plan.trainingName.lowercase()]
            val reached = entry != null && (entry.currentLevel >= plan.targetLevel || entry.isMaxed)
            if (reached) completedPlanNames += plan.trainingName
            !reached
        }
        if (completedPlanNames.isNotEmpty()) {
            planRepository.replaceState { it.copy(items = remainingPlans) }
        }

        // 2. 当前仍有训练在进行中 → 记录并安排结束提醒
        val active = page.activeTraining
        if (active != null) {
            if (prevActiveName != active.name) {
                planRepository.setLastWatchedActiveName(active.name)
            }
            if (active.remainingSeconds > 0L) {
                scheduleCheckAfter(active.remainingSeconds)
            }
            return page
        }

        // 3. 当前无进行中训练 → 先尝试按计划自动启动下一级
        val nextPlan = if (curPlan.autoRunEnabled) remainingPlans.firstOrNull() else null
        if (nextPlan != null) {
            val targetEntry = levelsByName[nextPlan.trainingName.lowercase()]
            val trainId = targetEntry?.id
            if (targetEntry != null && targetEntry.canTrain && !trainId.isNullOrBlank()) {
                val res = httpClient.postForm(
                    CharacterTrainingViewModel.TRAINING_URL,
                    mapOf("start_train" to trainId, "cancel_train" to "0"),
                )
                if (res.isSuccess) {
                    val nextPage = parser.parseTraining(res.body)
                    val newActive = nextPage.activeTraining
                    if (newActive != null) {
                        planRepository.setLastWatchedActiveName(newActive.name)
                        if (newActive.remainingSeconds > 0L) {
                            scheduleCheckAfter(newActive.remainingSeconds)
                        }
                        if (notifyOnComplete && prevActiveName != null) {
                            notificationManager.notifyTrainingCompleted(
                                completedSkillEn = prevActiveName,
                                nextSkillEn = newActive.name,
                            )
                        }
                        return nextPage
                    }
                }
            }
            // 无法继续（例如信用点不足）：暂停自动计划并通知用户
            planRepository.replaceState { it.copy(autoRunEnabled = false, lastWatchedActiveName = null) }
            cancelScheduledCheck()
            if (notifyOnComplete) {
                notificationManager.notifyTrainingPlanPaused(nextPlan.trainingName)
            }
            return page
        }

        // 4. 无后续计划项：清理监控状态并按需发送单次完成 / 计划全部完成通知
        planRepository.setLastWatchedActiveName(null)
        cancelScheduledCheck()
        if (notifyOnComplete) {
            if (completedPlanNames.isNotEmpty() && remainingPlans.isEmpty()) {
                notificationManager.notifyTrainingPlanCompleted(completedPlanNames)
            } else if (prevActiveName != null) {
                notificationManager.notifyTrainingCompleted(prevActiveName)
            }
        }
        return page
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "hv_training_check"
    }
}

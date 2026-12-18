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
        val safeDelay = (delaySeconds + COMPLETION_GRACE_SEC)
            .coerceIn(MIN_CHECK_DELAY_SEC, MAX_CHECK_DELAY_SEC)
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

    /** 读取当前正在监控的训练快照（名称与预计完成时间戳），供守护服务计算 3 次自动校准点。 */
    suspend fun watchedTrainingSnapshot(): Pair<String?, Long> {
        val snap = planRepository.snapshot()
        return snap.lastWatchedActiveName to snap.lastWatchedFinishAtMillis
    }

    /**
     * 后台主动拉取训练页面并推进训练计划/发送完成通知（供前台保活服务调用）。
     * 返回当前进行中的训练英文名（若空闲则返回 null）。
     */
    suspend fun checkAndAdvanceFromBackground(): String? {
        if (!httpClient.cookieJar.hasValidSession()) return null
        val cur = planRepository.snapshot()
        val shouldPoll = cur.lastWatchedActiveName != null || (cur.autoRunEnabled && cur.items.isNotEmpty())
        if (!shouldPoll) return null
        val res = httpClient.get(CharacterTrainingViewModel.TRAINING_URL)
        if (!res.isSuccess) return cur.lastWatchedActiveName
        val parsed = parser.parseTraining(res.body)
        // 会话失效 / 异常响应：不推进、不清理、不通知，保留监控锚点等下一次。
        if (!parsed.isLoggedIn) return cur.lastWatchedActiveName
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

        val curPlan = planRepository.snapshot()
        val prevActiveName = curPlan.lastWatchedActiveName
        val prevFinishAtMillis = curPlan.lastWatchedFinishAtMillis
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

        // 2. 当前仍有训练在进行中 → 记录真实预计结束时刻并按其排期
        val active = page.activeTraining
        if (active != null) {
            val finishAtMillis = active.fetchedAtMillis + active.remainingSeconds * 1000L
            if (prevActiveName != active.name || prevFinishAtMillis != finishAtMillis) {
                planRepository.markWatchedActive(active.name, finishAtMillis)
            }
            if (active.remainingSeconds > 0L) {
                scheduleCheckAfter(active.remainingSeconds)
            } else {
                // 页面没给出进度（拿不到真实剩余）：短周期复查，绝不据此判定完成
                scheduleCheckAfter(UNKNOWN_REMAINING_RECHECK_SEC)
            }
            return page
        }

        // 3. 页面看不到训练：只有「已到预计结束时刻」才算真的结束。
        //    否则视为不可信快照（半截响应 / 旧页面 / 并发竞态 / 会话页），
        //    既不通知也不清理监控状态，仅按锚点重新排期。
        val now = System.currentTimeMillis()
        if (!TrainingCompletionGate.isConfirmedFinished(prevActiveName, prevFinishAtMillis, now)) {
            val waitSec = if (prevFinishAtMillis > 0L) {
                ((prevFinishAtMillis - now) / 1000L).coerceAtLeast(1L)
            } else {
                UNKNOWN_REMAINING_RECHECK_SEC
            }
            scheduleCheckAfter(waitSec)
            return page
        }

        // 4. 已确认结束 → 先尝试按计划自动启动下一级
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
                        val newFinishAt = newActive.fetchedAtMillis + newActive.remainingSeconds * 1000L
                        planRepository.markWatchedActive(newActive.name, newFinishAt)
                        if (newActive.remainingSeconds > 0L) {
                            scheduleCheckAfter(newActive.remainingSeconds)
                        } else {
                            scheduleCheckAfter(UNKNOWN_REMAINING_RECHECK_SEC)
                        }
                        if (notifyOnComplete && prevActiveName != null) {
                            notificationManager.notifyTrainingCompleted(
                                completedSkillEn = prevActiveName,
                                nextSkillEn = newActive.name,
                            )
                        }
                        return nextPage
                    }
                    // POST 成功但响应页尚未体现新训练：短周期复查，绝不误发「计划暂停」
                    scheduleCheckAfter(AUTO_START_VERIFY_SEC)
                    return page
                } else {
                    // 网络失败 / 临时错误：不要误停自动计划，稍后重试
                    scheduleCheckAfter(AUTO_START_VERIFY_SEC)
                    return page
                }
            }
            // 确实无法继续（例如信用点不足）：暂停自动计划并通知用户
            planRepository.replaceState {
                it.copy(autoRunEnabled = false, lastWatchedActiveName = null, lastWatchedFinishAtMillis = 0L)
            }
            cancelScheduledCheck()
            if (notifyOnComplete) {
                notificationManager.notifyTrainingPlanPaused(nextPlan.trainingName)
            }
            return page
        }

        // 5. 无后续计划项：清理监控状态并按需发送单次完成 / 计划全部完成通知
        planRepository.replaceState {
            it.copy(lastWatchedActiveName = null, lastWatchedFinishAtMillis = 0L)
        }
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
        private const val COMPLETION_GRACE_SEC = 5L
        private const val MIN_CHECK_DELAY_SEC = 10L
        private const val MAX_CHECK_DELAY_SEC = 24L * 3600L

        /** 页面未给出可信剩余时间时的复查间隔。 */
        private const val UNKNOWN_REMAINING_RECHECK_SEC = 60L

        /** 自动续训 POST 成功但响应页尚未体现新训练时的复查间隔。 */
        private const val AUTO_START_VERIFY_SEC = 30L
    }
}

/**
 * 「训练是否真的结束」的唯一判决：
 * 必须存在被监控训练，且其预计结束时刻已到（容忍少量秒级误差）。
 * 无锚点（旧数据或页面未给出进度）时退回信任页面快照，保持原有可用性。
 */
internal object TrainingCompletionGate {
    const val GRACE_MS = 5_000L

    fun isConfirmedFinished(
        watchedName: String?,
        watchedFinishAtMillis: Long,
        nowMillis: Long,
    ): Boolean {
        if (watchedName.isNullOrBlank()) return false
        if (watchedFinishAtMillis <= 0L) return true
        return nowMillis + GRACE_MS >= watchedFinishAtMillis
    }
}

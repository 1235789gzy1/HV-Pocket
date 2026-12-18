package com.hentaiverse.app.feature.character.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * 守护程序调度算法辅助类：
 * 1. 训练自动校准：根据当前训练预计完成时刻，将剩余时长自动划分为 3 个校准抓取时机（1/3、2/3、完成时刻+5s），
 *    兼顾进度校准准确度与低频请求；无活动训练时退回统一配置的抓取间隔。
 * 2. 彩票 UTC 时刻解析与下次触发时刻计算（默认 UTC 00:00 与 UTC 12:00）。
 */
object DaemonScheduleHelper {

    private const val COMPLETION_GRACE_MS = 5_000L
    private const val MIN_CALIBRATION_SPAN_MS = 60_000L

    /**
     * 计算当前训练的 3 个自动校准时间戳（毫秒，升序）：
     * - 点 1：start + 1/3 * duration（若总时长较短则仅保留有意义的点）
     * - 点 2：start + 2/3 * duration
     * - 点 3：finishAtMillis + 5s（完成确认）
     */
    fun computeTrainingCalibrationPoints(
        nowMillis: Long,
        finishAtMillis: Long,
        anchorStartMillis: Long = nowMillis,
    ): List<Long> {
        if (finishAtMillis <= 0L) return emptyList()
        val finalPoint = finishAtMillis + COMPLETION_GRACE_MS
        if (finishAtMillis <= nowMillis) return listOf(finalPoint)
        val baseStart = minOf(anchorStartMillis, nowMillis)
        val totalSpan = (finishAtMillis - baseStart).coerceAtLeast(0L)
        if (totalSpan < MIN_CALIBRATION_SPAN_MS * 3) {
            return listOf(finalPoint)
        }
        val p1 = baseStart + totalSpan / 3L
        val p2 = baseStart + (totalSpan * 2L) / 3L
        return listOf(p1, p2, finalPoint)
            .filter { it >= nowMillis }
            .distinct()
            .sorted()
    }

    /**
     * 判断当前是否已到达训练下一次校准/抓取时机：
     * - 当 [intervalMinutes] > 0（固定间隔模式）：完全不走 3 次自动划分管线，严格按固定间隔轮询；
     * - 当 [intervalMinutes] == 0（自动模式）：仅在有活动训练倒计时（[watchedFinishAtMillis] > 0）时，
     *   自动划分 3 次校准时机（1/3、2/3、完成时刻+5s）触发抓取；无活动训练时不主动轮询。
     */
    fun isTrainingCheckDue(
        nowMillis: Long,
        lastPollAtMillis: Long,
        watchedFinishAtMillis: Long,
        anchorStartMillis: Long,
        intervalMinutes: Int,
    ): Boolean {
        // 固定间隔模式：不走自动 3 次划分管线
        if (intervalMinutes > 0) {
            val fixedMs = intervalMinutes.coerceIn(1, 180) * 60_000L
            return lastPollAtMillis <= 0L || (nowMillis - lastPollAtMillis) >= fixedMs
        }
        // 自动模式（intervalMinutes == 0）：根据活动训练倒计时自动划分 3 次校准时机
        if (watchedFinishAtMillis <= 0L) {
            return false
        }
        val finalPoint = watchedFinishAtMillis + COMPLETION_GRACE_MS
        if (nowMillis >= finalPoint) {
            return lastPollAtMillis < finalPoint || (nowMillis - lastPollAtMillis) >= 60_000L
        }
        val baseStart = if (anchorStartMillis in 1..watchedFinishAtMillis) anchorStartMillis else lastPollAtMillis
        val totalSpan = (watchedFinishAtMillis - baseStart).coerceAtLeast(0L)
        if (totalSpan < MIN_CALIBRATION_SPAN_MS * 3) {
            return false
        }
        val checkpoints = listOf(
            baseStart + totalSpan / 3L,
            baseStart + (totalSpan * 2L) / 3L,
        )
        return checkpoints.any { cp -> nowMillis >= cp && lastPollAtMillis < cp }
    }

    /**
     * 解析逗号分隔的 UTC 小时列表（如 "0,12"），非法项忽略，为空时默认返回 [0, 12]。
     */
    fun parseUtcHours(csv: String): List<Int> {
        val parsed = csv.split(",", "，", " ")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..23 }
            .distinct()
            .sorted()
        return parsed.ifEmpty { listOf(0, 12) }
    }

    /**
     * 计算下一次彩票 UTC 抓取时间戳（毫秒）。
     */
    fun nextLotteryUtcCheckMillis(nowMillis: Long, utcHoursCsv: String): Long {
        val hours = parseUtcHours(utcHoursCsv)
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply { timeInMillis = nowMillis }
        val todayCandidates = hours.map { h ->
            (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 10)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val upcomingToday = todayCandidates.firstOrNull { it > nowMillis }
        if (upcomingToday != null) return upcomingToday
        return (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hours.first())
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 10)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * 判断自 [lastCheckedAtMillis] 以来是否跨过了任意一个指定的 UTC 小时边界。
     */
    fun isLotteryUtcCheckDue(
        nowMillis: Long,
        lastCheckedAtMillis: Long,
        utcHoursCsv: String,
    ): Boolean {
        if (lastCheckedAtMillis <= 0L) return true
        val hours = parseUtcHours(utcHoursCsv)
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply { timeInMillis = nowMillis }
        // 检查今天与昨天所有触发点是否有落在 (lastCheckedAtMillis, nowMillis] 区间内的
        for (dayOffset in -1..0) {
            for (h in hours) {
                val trigger = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, h)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 10)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                if (trigger in (lastCheckedAtMillis + 1)..nowMillis) {
                    return true
                }
            }
        }
        return false
    }
}

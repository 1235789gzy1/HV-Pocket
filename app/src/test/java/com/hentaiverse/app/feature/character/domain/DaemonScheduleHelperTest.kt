package com.hentaiverse.app.feature.character.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DaemonScheduleHelperTest {

    @Test
    fun computeTrainingCalibrationPoints_splitsIntoThreeCheckpoints() {
        val start = 1_000_000L
        val finish = start + 3 * 3_600_000L // 3 hours
        val points = DaemonScheduleHelper.computeTrainingCalibrationPoints(
            nowMillis = start,
            finishAtMillis = finish,
            anchorStartMillis = start,
        )
        assertEquals(3, points.size)
        assertEquals(start + 3_600_000L, points[0])
        assertEquals(start + 2 * 3_600_000L, points[1])
        assertEquals(finish + 5_000L, points[2])
    }

    @Test
    fun isTrainingCheckDue_autoModeTriggersAtCalibrationPointsAndCompletion() {
        val start = 1_000_000L
        val finish = start + 30 * 60_000L // 30 minutes
        val cp1 = start + 10 * 60_000L
        val cp2 = start + 20 * 60_000L

        // Auto mode (0): before first checkpoint -> not due
        assertFalse(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = start + 5 * 60_000L,
                lastPollAtMillis = start,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
        // Auto mode (0): reached first checkpoint -> due
        assertTrue(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = cp1 + 1_000L,
                lastPollAtMillis = start,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
        // Auto mode (0): already polled after cp1, before cp2 -> not due
        assertFalse(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = cp1 + 5 * 60_000L,
                lastPollAtMillis = cp1 + 1_000L,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
        // Auto mode (0): reached cp2 -> due
        assertTrue(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = cp2 + 1_000L,
                lastPollAtMillis = cp1 + 1_000L,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
        // Auto mode (0): reached completion -> due
        assertTrue(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = finish + 6_000L,
                lastPollAtMillis = cp2 + 1_000L,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
        // Auto mode (0) with no active training -> does not poll
        assertFalse(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = start + 60 * 60_000L,
                lastPollAtMillis = start,
                watchedFinishAtMillis = 0L,
                anchorStartMillis = start,
                intervalMinutes = 0,
            ),
        )
    }

    @Test
    fun isTrainingCheckDue_fixedModeBypassesAutoCalibration() {
        val start = 1_000_000L
        val finish = start + 30 * 60_000L // cp1 would be at +10m, but fixed interval is 15m

        // At +11m (past auto cp1, before fixed 15m) -> NOT due in fixed mode
        assertFalse(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = start + 11 * 60_000L,
                lastPollAtMillis = start,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 15,
            ),
        )
        // At +15m -> due in fixed mode
        assertTrue(
            DaemonScheduleHelper.isTrainingCheckDue(
                nowMillis = start + 15 * 60_000L,
                lastPollAtMillis = start,
                watchedFinishAtMillis = finish,
                anchorStartMillis = start,
                intervalMinutes = 15,
            ),
        )
    }

    @Test
    fun parseUtcHours_defaultsTo0And12() {
        assertEquals(listOf(0, 12), DaemonScheduleHelper.parseUtcHours("0,12"))
        assertEquals(listOf(0, 12), DaemonScheduleHelper.parseUtcHours(""))
        assertEquals(listOf(0, 12), DaemonScheduleHelper.parseUtcHours("99,abc"))
        assertEquals(listOf(0), DaemonScheduleHelper.parseUtcHours("0"))
    }

    @Test
    fun isLotteryUtcCheckDue_detectsBoundaryCrossing() {
        val utc = TimeZone.getTimeZone("UTC")
        val beforeNoon = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 18, 11, 55, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val afterNoon = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 18, 12, 1, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val laterAfternoon = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 18, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertTrue(DaemonScheduleHelper.isLotteryUtcCheckDue(afterNoon, beforeNoon, "0,12"))
        assertFalse(DaemonScheduleHelper.isLotteryUtcCheckDue(laterAfternoon, afterNoon, "0,12"))
    }
}

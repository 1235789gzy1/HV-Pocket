package com.hentaiverse.app.feature.character.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 「训练真的结束了吗」的闸门：防止训练未结束时误推送完成。 */
class TrainingCompletionGateTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `no confirmation while tracked training is still running`() {
        assertFalse(
            TrainingCompletionGate.isConfirmedFinished(
                watchedName = "Ability Boost",
                watchedFinishAtMillis = now + 600_000L,
                nowMillis = now,
            ),
        )
    }

    @Test
    fun `confirmation after tracked finish has passed`() {
        assertTrue(
            TrainingCompletionGate.isConfirmedFinished(
                watchedName = "Ability Boost",
                watchedFinishAtMillis = now - 1_000L,
                nowMillis = now,
            ),
        )
    }

    @Test
    fun `confirmation tolerates small clock skew`() {
        assertTrue(
            TrainingCompletionGate.isConfirmedFinished(
                watchedName = "Ability Boost",
                watchedFinishAtMillis = now + 3_000L,
                nowMillis = now,
            ),
        )
    }

    @Test
    fun `no confirmation without tracked name`() {
        assertFalse(TrainingCompletionGate.isConfirmedFinished(null, now - 1L, now))
        assertFalse(TrainingCompletionGate.isConfirmedFinished("", now - 1L, now))
    }

    @Test
    fun `missing anchor falls back to trusting the page`() {
        // 旧数据 / 页面未给出进度：保持原有可通知能力，不制造漏报
        assertTrue(
            TrainingCompletionGate.isConfirmedFinished(
                watchedName = "Ability Boost",
                watchedFinishAtMillis = 0L,
                nowMillis = now,
            ),
        )
    }
}

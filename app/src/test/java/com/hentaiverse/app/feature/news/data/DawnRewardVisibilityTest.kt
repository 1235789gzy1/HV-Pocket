package com.hentaiverse.app.feature.news.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DawnRewardVisibilityTest {
    private val reward = DawnRewardRecord("2026-12-02", "0", "100", "20", "1", "", 0L)

    @Test
    fun `未查看奖励会在首次打开时显示`() {
        assertTrue(reward.shouldShowOnHome("first"))
    }

    @Test
    fun `查看后保留在当前会话但不在下次打开时显示`() {
        val seen = reward.copy(homeSeenInSession = "first")
        assertTrue(seen.shouldShowOnHome("first"))
        assertFalse(seen.shouldShowOnHome("second"))
    }

    @Test
    fun `点击关闭立即隐藏但不清除奖励详情`() {
        val dismissed = reward.copy(homeSeenInSession = "first", homeDismissed = true)
        assertFalse(dismissed.shouldShowOnHome("first"))
        assertFalse(dismissed.shouldShowOnHome("second"))
        assertTrue(dismissed.credits == "100")
    }
}

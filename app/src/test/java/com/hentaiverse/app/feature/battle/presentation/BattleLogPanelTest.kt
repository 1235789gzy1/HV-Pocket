package com.hentaiverse.app.feature.battle.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class BattleLogPanelTest {

    private val hidden = 100f
    private val full = 900f

    @Test
    fun resolveBattleLogHeightFraction_preservesArbitraryHeightInMiddle() {
        // 300px out of [100, 900] -> exact 0.25f preserved
        assertEquals(
            0.25f,
            resolveBattleLogHeightFraction(300f, hidden, full),
            0.0001f,
        )
        // 620px out of [100, 900] -> exact 0.65f preserved
        assertEquals(
            0.65f,
            resolveBattleLogHeightFraction(620f, hidden, full),
            0.0001f,
        )
    }

    @Test
    fun resolveBattleLogHeightFraction_snapsOnlyAtExtremeEdges() {
        // Near bottom (< 6%) snaps cleanly to 0f (collapsed)
        assertEquals(
            0f,
            resolveBattleLogHeightFraction(130f, hidden, full),
            0.0001f,
        )
        // Near top (> 94%) snaps cleanly to 1f (full)
        assertEquals(
            1f,
            resolveBattleLogHeightFraction(870f, hidden, full),
            0.0001f,
        )
    }

    @Test
    fun nextBattleLogTapFraction_cyclesCleanly() {
        assertEquals(BATTLE_LOG_DEFAULT_FRACTION, nextBattleLogTapFraction(0f), 0.0001f)
        assertEquals(1f, nextBattleLogTapFraction(0.32f), 0.0001f)
        assertEquals(0f, nextBattleLogTapFraction(0.95f), 0.0001f)
    }
}

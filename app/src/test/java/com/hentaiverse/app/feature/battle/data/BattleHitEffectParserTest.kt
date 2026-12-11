package com.hentaiverse.app.feature.battle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleHitEffectParserTest {

    @Test
    fun parseTurnHits_handlesDoubleSpacePassiveLinesAndResists() {
        val lines = listOf(
            "You cast Storms of Njord.",
            "Jerking Easy Hv Hard  was hit for 107325 Wind damage",
            "Handsome Pedo  was crit for 280429 Wind damage",
            "Adorable Scream resists, and was glanced for 20211 Wind damage",
            "Your spike shield hits Jerking Easy Hv Hard for 1173 points of cold damage.",
            "Jerking Easy Hv Hard crits you, causing 2170 points of Crushing damage.",
        )

        val hits = BattleHitEffectParser.parseTurnHits(lines, isIsekai = false)
        assertEquals(3, hits.size)

        val hit1 = hits.first { it.monsterName == "Jerking Easy Hv Hard" }
        assertEquals(107325, hit1.damage)
        assertFalse(hit1.isCrit)
        assertEquals("wind", hit1.element)

        val hit2 = hits.first { it.monsterName == "Handsome Pedo" }
        assertEquals(280429, hit2.damage)
        assertTrue(hit2.isCrit)
        assertEquals("wind", hit2.element)

        val hit3 = hits.first { it.monsterName == "Adorable Scream" }
        assertEquals(20211, hit3.damage)
        assertTrue(hit3.isResisted)
        assertEquals("wind", hit3.element)
    }

    @Test
    fun parseTurnHits_handlesPersistentBlastsAndCommaDamages() {
        val lines = listOf(
            "Your Storms of Njord blasts Goblin for 12,450 wind damage (25% resisted).",
            "You 2x-crit Orc for 9,876 slashing damage.",
        )

        val hits = BattleHitEffectParser.parseTurnHits(lines, isIsekai = false)
        assertEquals(2, hits.size)

        val goblin = hits.first { it.monsterName == "Goblin" }
        assertEquals(12450, goblin.damage)
        assertTrue(goblin.isCrit)
        assertTrue(goblin.isResisted)
        assertEquals(25, goblin.resistPercent)

        val orc = hits.first { it.monsterName == "Orc" }
        assertEquals(9876, orc.damage)
        assertTrue(orc.isCrit)
    }
}

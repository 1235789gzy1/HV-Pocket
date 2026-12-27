package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.EquipStatEntry
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HvEquipmentRaterTest {

    private fun detail(
        name: String,
        quality: EquipmentQuality,
        category: String = "",
        baseRoll: Int? = null,
    ): EquipmentDetail = EquipmentDetail(
        equipId = 1L,
        name = name,
        quality = quality,
        category = category,
        combatStats = if (baseRoll != null) {
            listOf(EquipStatEntry("Magic Accuracy", "+50", "Base: $baseRoll"))
        } else {
            emptyList()
        },
    )

    @Test
    fun peerlessArcticRedwoodOfDestructionHighRollMatchesPythonRater() {
        // 对照 hv_affix_rater.py: Staff:Redwood Staff, Peerless, Arctic, Destruction, roll=100
        // base 25 + prefix 15 + suffix 20 + quality 14 + roll 15 + phase 10 = 99.0 -> S+
        val r = HvEquipmentRater.rate(
            detail(
                name = "Peerless Arctic Redwood Staff of Destruction",
                quality = EquipmentQuality.PEERLESS,
                category = "Staff",
                baseRoll = 200,
            ),
        )
        assertNotNull(r)
        assertEquals("S+", r!!.grade)
        assertEquals(99.0, r.scorePercent, 0.2)
        assertEquals(100.0, r.avgRollPercent!!, 0.1)
    }

    @Test
    fun legendarySavagePowerBodyOfBalanceScoresS() {
        // Heavy Armor:Power (1.0), Legendary (0.88), Savage (excellent), Balance (excellent), Body, roll~90%
        // base 25 + prefix 15 + suffix 20 + quality 12.6 + roll 13.5 + phase 10 + synergy(+8) -> 100 -> S+
        val r = HvEquipmentRater.rate(
            detail(
                name = "Legendary Savage Power Armor of Balance",
                quality = EquipmentQuality.LEGENDARY,
                category = "Heavy Armor",
                baseRoll = 197, // (197-170)/30 = 90.0%
            ),
        )
        assertNotNull(r)
        assertEquals("S+", r!!.grade)
        assertTrue(r.breakdown!!.synergyHits.any { it.contains("Savage+Balance") })
    }

    @Test
    fun mismatchedElementalStaffGetsHeavySynergyPenalty() {
        // Shocking Redwood Staff of Fenrir -> Shocking+Fenrir -25 协同扣分
        val good = HvEquipmentRater.rate(
            detail("Legendary Arctic Redwood Staff of Niflheim", EquipmentQuality.LEGENDARY, "Staff", 190),
        )!!
        val bad = HvEquipmentRater.rate(
            detail("Legendary Shocking Ebony Staff of Fenrir", EquipmentQuality.LEGENDARY, "Staff", 190),
        )!!
        assertTrue(good.scorePercent > bad.scorePercent + 30.0)
        assertTrue(bad.breakdown!!.synergyScore < -20.0)
    }

    @Test
    fun highRollGarbageLowQualityGearNoLongerGetsMisleadingSSS() {
        // 以前纯 Roll 会给 100% Roll 的上等垃圾词缀发 SSS(100%)，现在必须诚实落到低档！
        val trash = HvEquipmentRater.rate(
            detail("Superior Cobalt Leather Boots of the Wind-waker", EquipmentQuality.SUPERIOR, "Light Armor", 130),
        )!!
        assertEquals(100.0, trash.avgRollPercent!!, 0.1)
        assertTrue("Expected low comprehensive grade, got ${trash.grade} (${trash.scorePercent})", trash.scorePercent < 60.0)
    }

    @Test
    fun detectsLegacyCollectiblePrefixes() {
        val legacy = HvEquipmentRater.rate(
            detail("Legendary Astral Phase Robe of Niflheim", EquipmentQuality.LEGENDARY, "Cloth Armor", 195),
        )!!
        assertTrue(legacy.breakdown!!.isLegacyCollectible)
        assertEquals("收藏", legacy.grade)
    }
}

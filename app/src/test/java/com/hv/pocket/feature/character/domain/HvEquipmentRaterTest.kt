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
    fun peerlessArcticRedwoodOfDestructionHighRollMatchesThousandScale() {
        // 千分制：Staff:Redwood Staff(220) + Arctic(140) + Destruction(180) + Peerless(140) + 100% Roll(230) + Arctic+Destruction(+80) = 990 -> S+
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
        assertEquals(990.0, r.scorePercent, 1.0)
        assertEquals(80.0, r.breakdown!!.synergyScore, 0.1)
        assertEquals(100.0, r.avgRollPercent!!, 0.1)
    }

    @Test
    fun legendarySavagePowerBodyOfBalanceDistinguishesFineRollDiff() {
        // 同词缀、不同 Roll 在千分制下不提前触顶，能清晰拉开分差
        val high = HvEquipmentRater.rate(
            detail(
                name = "Legendary Savage Power Armor of Balance",
                quality = EquipmentQuality.LEGENDARY,
                category = "Heavy Armor",
                baseRoll = 197, // 90%
            ),
        )!!
        val mid = HvEquipmentRater.rate(
            detail(
                name = "Legendary Savage Power Armor of Balance",
                quality = EquipmentQuality.LEGENDARY,
                category = "Heavy Armor",
                baseRoll = 191, // 70%
            ),
        )!!
        assertEquals("S+", high.grade)
        assertTrue(high.breakdown!!.synergyHits.any { it.contains("Savage+Balance") })
        assertTrue("Expected clear score gap (>40 pts), got ${high.scorePercent} vs ${mid.scorePercent}", high.scorePercent - mid.scorePercent >= 40.0)
    }

    @Test
    fun mismatchedElementalStaffGetsHeavySynergyPenalty() {
        // Shocking Redwood Staff of Fenrir -> Shocking+Fenrir -250 协同扣分
        val good = HvEquipmentRater.rate(
            detail("Legendary Arctic Redwood Staff of Niflheim", EquipmentQuality.LEGENDARY, "Staff", 190),
        )!!
        val bad = HvEquipmentRater.rate(
            detail("Legendary Shocking Ebony Staff of Fenrir", EquipmentQuality.LEGENDARY, "Staff", 190),
        )!!
        assertTrue(good.scorePercent > bad.scorePercent + 300.0)
        assertTrue(bad.breakdown!!.synergyScore <= -250.0)
    }

    @Test
    fun highRollGarbageLowQualityGearNoLongerGetsMisleadingSSS() {
        // 以前纯 Roll 会给 100% Roll 的上等垃圾词缀发 SSS，现在必须诚实落到低档
        val trash = HvEquipmentRater.rate(
            detail("Superior Cobalt Leather Boots of the Wind-waker", EquipmentQuality.SUPERIOR, "Light Armor", 130),
        )!!
        assertEquals(100.0, trash.avgRollPercent!!, 0.1)
        assertTrue("Expected low comprehensive grade, got ${trash.grade} (${trash.scorePercent})", trash.scorePercent < 550.0)
    }

    @Test
    fun detectsLegacyCollectiblePrefixes() {
        val legacy = HvEquipmentRater.rate(
            detail("Legendary Astral Phase Robe of Niflheim", EquipmentQuality.LEGENDARY, "Cloth Armor", 195),
        )!!
        assertTrue(legacy.breakdown!!.isLegacyCollectible)
        assertEquals("收藏", legacy.grade)
    }

    @Test
    fun arcanistShadePrefersFeetOverHeadPer091InterferenceSlotWeights() {
        val feet = HvEquipmentRater.rate(
            detail("Peerless Agile Shade Boots of the Arcanist", EquipmentQuality.PEERLESS, "Light Armor", 200),
        )!!
        val head = HvEquipmentRater.rate(
            detail("Peerless Agile Shade Helmet of the Arcanist", EquipmentQuality.PEERLESS, "Light Armor", 200),
        )!!
        assertTrue("Arcanist Feet (${feet.scorePercent}) should beat Head (${head.scorePercent})", feet.scorePercent > head.scorePercent + 15.0)
    }

    @Test
    fun proficiencyClothPrefersCapOverRobeOpportunityCost() {
        val cap = HvEquipmentRater.rate(
            detail("Peerless Radiant Phase Cap of the Elementalist", EquipmentQuality.PEERLESS, "Cloth Armor", 200),
        )!!
        val robe = HvEquipmentRater.rate(
            detail("Peerless Radiant Phase Robe of the Elementalist", EquipmentQuality.PEERLESS, "Cloth Armor", 200),
        )!!
        assertTrue("Proficiency Cap (${cap.scorePercent}) should beat Robe (${robe.scorePercent})", cap.scorePercent > robe.scorePercent)
    }

    @Test
    fun statFusedPeerlessPlusOutscoresBasePeerless() {
        val basePeerless = HvEquipmentRater.rate(
            detail("Peerless Arctic Redwood Staff of Destruction", EquipmentQuality.PEERLESS, "Staff", 200),
        )!!
        val fusedPlus = HvEquipmentRater.rate(
            detail("Peerless Arctic Redwood Staff of Destruction", EquipmentQuality.PEERLESS, "Staff", 220),
        )!!
        assertTrue("Stat-fused Peerless+ (${fusedPlus.scorePercent}) should outscore raw Peerless (${basePeerless.scorePercent})", fusedPlus.scorePercent > basePeerless.scorePercent)
    }
}

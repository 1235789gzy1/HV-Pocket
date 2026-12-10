package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.EquipStatEntry
import com.hentaiverse.app.feature.character.data.EquipStatGroup
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatFusionPlannerTest {

    @Test
    fun calcPreview_handlesBaseGainCapAndOverflowRedistribution() {
        val main = linkedMapOf(
            "A" to 200, // already maxed -> +2 overflows
            "B" to 199, // donor 190 <= 199 -> +1 hits 200 (no overflow)
            "C" to 180, // donor 195 > 180 -> +2 -> 182
            "D" to 170, // donor 160 <= 170 -> +1 -> 171
        )
        val donor = linkedMapOf(
            "A" to 205, // > 200 -> baseGain 2 -> overflows 2
            "B" to 190,
            "C" to 195,
            "D" to 160,
        )

        val preview = StatFusionPlanner.calcPreview(main, donor)
        // Before overflow: A=200 (+0, ovf=2), B=200 (+1), C=182 (+2), D=171 (+1)
        // Overflow 2 goes round-robin to lowest < 200: round 1 -> D (+1 -> 172), C (+1 -> 183)
        assertEquals(200, preview.newAttrs["A"])
        assertEquals(200, preview.newAttrs["B"])
        assertEquals(183, preview.newAttrs["C"])
        assertEquals(172, preview.newAttrs["D"])
        assertEquals(6, preview.totalGain)
    }

    @Test
    fun findOptimalPlan_padsWithLowDonorBeforeHighDonor() {
        val target = StatFusionPlanner.FusionCandidate(
            equipId = 1L,
            name = "Legendary Tempestuous Willow Staff of Destruction",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 184, "Magic Damage" to 184),
        )
        val donorHigh = StatFusionPlanner.FusionCandidate(
            equipId = 2L,
            name = "Peerless Arctic Willow Staff of the Owl",
            quality = EquipmentQuality.PEERLESS,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 195, "Magic Damage" to 195),
            creditsCost = 5_000_000L,
        )
        val donorLow = StatFusionPlanner.FusionCandidate(
            equipId = 3L,
            name = "Legendary Shocking Willow Staff of Focus",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 185, "Magic Damage" to 185),
            creditsCost = 4_500_000L,
        )

        val plan = StatFusionPlanner.findOptimalPlan(
            target = target,
            allDonors = listOf(donorHigh, donorLow),
        )

        // Low first (+4 -> 186,186), then High (+4 -> 188,188) = +8 total (vs High first = +6 total)
        assertEquals(2, plan.steps.size)
        assertEquals(3L, plan.steps[0].donor.equipId)
        assertEquals(2L, plan.steps[1].donor.equipId)
        assertEquals(8, plan.totalGain)
        assertEquals(188, plan.finalAttrs["Physical Damage"])
        assertEquals(188, plan.finalAttrs["Magic Damage"])
    }

    @Test
    fun findOptimalPlan_enforcesSameEquipmentTypeAndProtectedFilter() {
        val target = StatFusionPlanner.FusionCandidate(
            equipId = 10L,
            name = "Legendary Tempestuous Willow Staff of Destruction",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 180, "Magic Damage" to 180),
        )
        val wrongType = StatFusionPlanner.FusionCandidate(
            equipId = 11L,
            name = "Peerless Radiant Oak Staff of Destruction",
            quality = EquipmentQuality.PEERLESS,
            baseType = "oak staff",
            attrs = linkedMapOf("Physical Damage" to 200, "Magic Damage" to 200),
        )
        val protectedSameType = StatFusionPlanner.FusionCandidate(
            equipId = 12L,
            name = "Peerless Arctic Willow Staff of the Owl",
            quality = EquipmentQuality.PEERLESS,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 200, "Magic Damage" to 200),
            isProtected = true,
        )
        val normalSameType = StatFusionPlanner.FusionCandidate(
            equipId = 13L,
            name = "Legendary Shocking Willow Staff of Focus",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 190, "Magic Damage" to 190),
        )

        val safePlan = StatFusionPlanner.findOptimalPlan(
            target = target,
            allDonors = listOf(wrongType, protectedSameType, normalSameType),
            includeProtected = false,
        )
        assertEquals(1, safePlan.steps.size)
        assertEquals(13L, safePlan.steps[0].donor.equipId)
        assertEquals(1, safePlan.skippedIncompatibleCount)

        val fullPlan = StatFusionPlanner.findOptimalPlan(
            target = target,
            allDonors = listOf(wrongType, protectedSameType, normalSameType),
            includeProtected = true,
        )
        assertEquals(2, fullPlan.steps.size)
        assertTrue(fullPlan.steps.none { it.donor.equipId == 11L })
    }

    @Test
    fun findOptimalPlan_minimizesPeerlessWhenSameScoreAchievable() {
        val target = StatFusionPlanner.FusionCandidate(
            equipId = 20L,
            name = "Legendary Willow Staff",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 198, "Magic Damage" to 198),
        )
        val peerless = StatFusionPlanner.FusionCandidate(
            equipId = 21L,
            name = "Peerless Willow Staff",
            quality = EquipmentQuality.PEERLESS,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 200, "Magic Damage" to 200),
        )
        val legendary = StatFusionPlanner.FusionCandidate(
            equipId = 22L,
            name = "Legendary Willow Staff",
            quality = EquipmentQuality.LEGENDARY,
            baseType = "willow staff",
            attrs = linkedMapOf("Physical Damage" to 199, "Magic Damage" to 199),
        )

        val plan = StatFusionPlanner.findOptimalPlan(
            target = target,
            allDonors = listOf(peerless, legendary),
            minimizePeerless = true,
        )

        assertTrue(plan.isMaxed)
        assertEquals(1, plan.steps.size)
        assertEquals(22L, plan.steps[0].donor.equipId)
        assertEquals(0, plan.peerlessUsed)
    }

    @Test
    fun extractBaseStats_normalizesDamageAndQualifiedGroups() {
        val detail = EquipmentDetail(
            equipId = 318392104L,
            name = "Legendary Shocking Willow Staff of Focus",
            highlights = listOf(
                "Ether Tap: 38.7% chance (5 turns)",
                "+905 Crushing Damage (Base: 176)",
                "Elec Strike (50%)",
            ),
            combatStats = listOf(
                EquipStatEntry("Magic Damage", "+627.9", "Base: 170"),
                EquipStatEntry("Mana Conservation", "+28.96%", null),
            ),
            statGroups = listOf(
                EquipStatGroup(
                    title = "Spell Damage",
                    entries = listOf(EquipStatEntry("Elec", "+59.91", "Base: 174")),
                ),
                EquipStatGroup(
                    title = "Primary Attributes",
                    entries = listOf(EquipStatEntry("Wisdom", "+98.57", "Base: 186")),
                ),
            ),
        )

        val stats = StatFusionPlanner.extractBaseStats(detail)
        assertEquals(4, stats.size)
        assertEquals(176, stats["Physical Damage"])
        assertEquals(170, stats["Magic Damage"])
        assertEquals(174, stats["Spell Damage: Elec"])
        assertEquals(186, stats["Wisdom"])
        assertFalse(stats.containsKey("Mana Conservation"))
    }
}

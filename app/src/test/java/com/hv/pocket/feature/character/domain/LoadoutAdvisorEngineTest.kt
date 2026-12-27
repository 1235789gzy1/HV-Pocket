package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.EquipStatEntry
import com.hv.pocket.feature.character.data.EquipStatGroup
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.AdvisorConfig
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.CharacterBaseline
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.SlotCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadoutAdvisorEngineTest {

    private fun cand(
        slotId: Int,
        id: Long,
        name: String,
        category: String,
        quality: EquipmentQuality = EquipmentQuality.LEGENDARY,
        levelOrTier: String = "Tier 25 / 25 / 25",
        baseRoll: Int = 190,
        combatStats: List<Pair<String, String>> = emptyList(),
        groups: List<Pair<String, List<Pair<String, String>>>> = emptyList(),
        equipped: Boolean = false,
    ): SlotCandidate = SlotCandidate(
        slotId = slotId,
        slotName = "Slot $slotId",
        equipId = id,
        name = name,
        quality = quality,
        detail = EquipmentDetail(
            equipId = id,
            name = name,
            quality = quality,
            category = category,
            levelOrTier = levelOrTier,
            tradeStatus = if (levelOrTier.contains("Tier")) "Soulbound" else "Tradeable",
            combatStats = combatStats.map { EquipStatEntry(it.first, it.second, "Base: $baseRoll") },
            statGroups = groups.map { (title, list) ->
                EquipStatGroup(title, list.map { EquipStatEntry(it.first, it.second, "Base: $baseRoll") })
            },
        ),
        isCurrentlyEquipped = equipped,
    )

    @Test
    fun detectsSuitableBuildsFromCurrentAndInventoryWeapons() {
        val curClub = cand(1, 10L, "Exquisite Club of Slaughter", "One-Handed", EquipmentQuality.EXQUISITE, "Tier 0 / 0 / 15", 150, equipped = true)
        val coldStaff = cand(1, 11L, "Peerless Arctic Redwood Staff of Destruction", "Staff", EquipmentQuality.PEERLESS, "Tier 30 / 30 / 30", 200)
        val shield = cand(2, 20L, "Exquisite Tower Shield of the Barrier", "Shield", EquipmentQuality.EXQUISITE, "Tier 0 / 0 / 15", 150, equipped = true)

        val recs = LoadoutAdvisorEngine.detectSuitableBuilds(
            candidatesBySlot = mapOf(1 to listOf(curClub, coldStaff), 2 to listOf(shield)),
            playerLevel = 160,
        )
        val topProfiles = recs.take(3).map { it.profile }
        assertTrue("Expected 1H+Shield or Cold Mage near top, got $topProfiles", BuildProfile.MELEE_1H_SHIELD in topProfiles)
        assertTrue("Expected Cold Mage highlighted for Peerless Arctic Redwood Staff", recs.first { it.profile == BuildProfile.MAGE_COLD }.hasStrongWeapon)
    }

    @Test
    fun leveling1to310PrefersGreatMacePlus3PowerBodyLegsFeetAnd2ShadeHeadHands() {
        val mace = cand(1, 1L, "Exquisite Great Mace of Slaughter", "Two-Handed", EquipmentQuality.EXQUISITE, "Level 150", 145)
        val sword = cand(1, 2L, "Exquisite Longsword of Slaughter", "Two-Handed", EquipmentQuality.EXQUISITE, "Level 150", 145)

        val shadeHead = cand(3, 31L, "Exquisite Shade Helmet of the Fleet", "Light Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val powerHead = cand(3, 32L, "Exquisite Power Helmet of Protection", "Heavy Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val powerBody = cand(4, 41L, "Exquisite Power Armor of Protection", "Heavy Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val shadeBody = cand(4, 42L, "Exquisite Shade Breastplate of the Fleet", "Light Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val shadeHands = cand(5, 51L, "Exquisite Shade Gauntlets of the Fleet", "Light Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val powerHands = cand(5, 52L, "Exquisite Power Gauntlets of Protection", "Heavy Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val powerLegs = cand(6, 61L, "Exquisite Power Leggings of Protection", "Heavy Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)
        val powerFeet = cand(7, 71L, "Exquisite Power Boots of Protection", "Heavy Armor", EquipmentQuality.EXQUISITE, "Level 150", 140)

        val out = LoadoutAdvisorEngine.advise(
            candidatesBySlot = mapOf(
                1 to listOf(mace, sword),
                3 to listOf(shadeHead, powerHead),
                4 to listOf(powerBody, shadeBody),
                5 to listOf(shadeHands, powerHands),
                6 to listOf(powerLegs),
                7 to listOf(powerFeet),
            ),
            config = AdvisorConfig(
                profile = BuildProfile.LEVELING_1_310,
                baseline = CharacterBaseline(playerLevel = 150),
            ),
        )
        val best = out.plans.first()
        assertEquals(1L, best.slots[1]?.equipId)
        assertEquals(31L, best.slots[3]?.equipId) // Shade Head
        assertEquals(41L, best.slots[4]?.equipId) // Power Body
        assertEquals(51L, best.slots[5]?.equipId) // Shade Hands
        assertEquals(61L, best.slots[6]?.equipId) // Power Legs
        assertEquals(71L, best.slots[7]?.equipId) // Power Feet
        assertTrue(best.summary.armorSetActive)
    }

    @Test
    fun hardFiltersCrossElementAndEtherealStavesForColdMage() {
        val ethStaff = cand(1, 101L, "Peerless Ethereal Redwood Staff of Destruction", "Staff", EquipmentQuality.PEERLESS, baseRoll = 200)
        val fireStaff = cand(1, 102L, "Peerless Fiery Redwood Staff of Destruction", "Staff", EquipmentQuality.PEERLESS, baseRoll = 200)
        val coldStaff = cand(1, 103L, "Legendary Arctic Redwood Staff of Destruction", "Staff", EquipmentQuality.LEGENDARY, baseRoll = 185)

        val out = LoadoutAdvisorEngine.advise(
            candidatesBySlot = mapOf(1 to listOf(ethStaff, fireStaff, coldStaff)),
            config = AdvisorConfig(profile = BuildProfile.MAGE_COLD),
        )
        assertEquals(103L, out.plans.first().slots[1]?.equipId)
    }

    @Test
    fun physical1HShieldNeverEquipsClothArmorEvenWhenCottonHasHigherGenericRating() {
        val club = cand(1, 201L, "Exquisite Club of Slaughter", "One-Handed", EquipmentQuality.EXQUISITE, "Tier 0 / 0 / 15", 150, equipped = true)
        val shield = cand(2, 202L, "Exquisite Mithril Tower Shield of Protection", "Shield", EquipmentQuality.EXQUISITE, "Tier 0 / 0 / 15", 150, equipped = true)
        val cottonCap = cand(3, 203L, "Superior Cotton Cap of the Wind-waker", "Cloth Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 120)
        val leatherHelm = cand(3, 204L, "Superior Leather Helmet of Protection", "Light Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 110)
        val cottonRobe = cand(4, 205L, "Superior Cotton Robe of Protection", "Cloth Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 120)
        val leatherBody = cand(4, 206L, "Superior Leather Breastplate of Protection", "Light Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 110)
        val cottonShoes = cand(7, 207L, "Superior Cotton Shoes of the Wind-waker", "Cloth Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 120)
        val kevlarBoots = cand(7, 208L, "Superior Kevlar Boots of the Frost-born", "Light Armor", EquipmentQuality.SUPERIOR, "Level Unassigned", 115)

        val out = LoadoutAdvisorEngine.advise(
            candidatesBySlot = mapOf(
                1 to listOf(club),
                2 to listOf(shield),
                3 to listOf(cottonCap, leatherHelm),
                4 to listOf(cottonRobe, leatherBody),
                7 to listOf(cottonShoes, kevlarBoots),
            ),
            config = AdvisorConfig(profile = BuildProfile.MELEE_1H_SHIELD, baseline = CharacterBaseline(playerLevel = 160)),
        )
        val best = out.plans.first()
        assertEquals(204L, best.slots[3]?.equipId)
        assertEquals(206L, best.slots[4]?.equipId)
        assertEquals(208L, best.slots[7]?.equipId)
    }
}

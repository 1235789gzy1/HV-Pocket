package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.AbilitySlotEntry
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentSlotItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GearAbilityConsistencyCheckerTest {

    private fun slot(
        hvSlotId: Int,
        slotName: String,
        itemName: String,
        category: String = "",
        isEmpty: Boolean = false,
    ): EquipmentSlotItem = EquipmentSlotItem(
        slotId = hvSlotId,
        slotName = slotName,
        itemName = itemName,
        equipId = if (isEmpty) null else hvSlotId.toLong() * 100L,
        isEmpty = isEmpty,
        inlineDetail = if (category.isNotBlank()) EquipmentDetail(name = itemName, category = category) else null,
    )

    private fun ability(name: String, isEmpty: Boolean = false, isLocked: Boolean = false): AbilitySlotEntry =
        AbilitySlotEntry(
            slotId = "slot_$name",
            group = "Major",
            name = name,
            description = "",
            effectText = "",
            statusText = "",
            isLocked = isLocked,
            isEmpty = isEmpty,
        )

    @Test
    fun lightToHeavyArmorSwapFlagsLightArmorAbilities() {
        val gear = listOf(
            slot(1, "Main Hand", "Legendary Ethereal Shortsword of Slaughter", "One-handed"),
            slot(2, "Off-Hand", "Legendary Reinforced Force Shield of the Barrier", "Shield"),
            slot(13, "Helmet", "Legendary Power Helmet of Warding", "Heavy Armor"),
            slot(11, "Body", "Legendary Power Armor of Warding", "Heavy Armor"),
            slot(14, "Hands", "Legendary Power Gauntlets of Warding", "Heavy Armor"),
            slot(12, "Legs", "Legendary Kevlar Leggings of Protection", "Light Armor"),
            slot(15, "Feet", "Legendary Kevlar Boots of Protection", "Light Armor"),
        )
        val abilities = listOf(
            ability("1H Damage"),
            ability("Light Crit"),
            ability("Light Speed"),
            ability("HP Tank"),
        )

        val report = GearAbilityConsistencyChecker.check(gear, abilities)
        assertEquals(GearAbilityConsistencyChecker.ActiveArmorSet.HEAVY, report.activeArmorSet)
        assertEquals(GearAbilityConsistencyChecker.ActiveWeaponStyle.ONE_HANDED, report.activeWeaponStyle)
        assertEquals(2, report.mismatches.size)
        assertEquals(listOf("Light Crit", "Light Speed"), report.mismatches.map { it.abilityNameEn })
    }

    @Test
    fun matchingArmorAndWeaponProducesZeroWarnings() {
        val gear = listOf(
            slot(1, "Main Hand", "Peerless Arctic Redwood Staff of Destruction", "Staff"),
            slot(2, "Off-Hand", "", isEmpty = true),
            slot(13, "Helmet", "Legendary Radiant Phase Cap of Niflheim", "Cloth Armor"),
            slot(11, "Body", "Legendary Radiant Phase Robe of Niflheim", "Cloth Armor"),
            slot(14, "Hands", "Legendary Radiant Phase Gloves of Niflheim", "Cloth Armor"),
            slot(12, "Legs", "Legendary Radiant Phase Pants of Niflheim", "Cloth Armor"),
            slot(15, "Feet", "Legendary Radiant Phase Shoes of Niflheim", "Cloth Armor"),
        )
        val abilities = listOf(
            ability("Staff Spell Damage"),
            ability("Cloth Spellcrit"),
            ability("Cloth Castspeed"),
            ability("Cryomancy"),
        )

        val report = GearAbilityConsistencyChecker.check(gear, abilities)
        assertFalse(report.hasMismatches)
        assertEquals(GearAbilityConsistencyChecker.ActiveArmorSet.CLOTH, report.activeArmorSet)
        assertEquals(GearAbilityConsistencyChecker.ActiveWeaponStyle.STAFF, report.activeWeaponStyle)
    }

    @Test
    fun mixedArmorBelowThreePiecesFlagsArmorMastery() {
        val gear = listOf(
            slot(1, "Main Hand", "Legendary Ethereal Longsword of Slaughter", "Two-handed"),
            slot(2, "Off-Hand", "", isEmpty = true),
            slot(13, "Helmet", "Legendary Kevlar Helmet", "Light Armor"),
            slot(11, "Body", "Legendary Kevlar Breastplate", "Light Armor"),
            slot(14, "Hands", "Legendary Power Gauntlets", "Heavy Armor"),
            slot(12, "Legs", "Legendary Power Leggings", "Heavy Armor"),
            slot(15, "Feet", "Legendary Phase Shoes", "Cloth Armor"),
        )
        val abilities = listOf(
            ability("1H Damage"),
            ability("Light Crit"),
        )

        val report = GearAbilityConsistencyChecker.check(gear, abilities)
        assertTrue(report.hasMismatches)
        assertEquals(GearAbilityConsistencyChecker.ActiveArmorSet.MIXED_OR_NONE, report.activeArmorSet)
        assertEquals(GearAbilityConsistencyChecker.ActiveWeaponStyle.TWO_HANDED, report.activeWeaponStyle)
        assertEquals(2, report.mismatches.size)
    }

    @Test
    fun nitenIchiryuuDetectedForTwoHandedKatanaPlusWakizashi() {
        val gear = listOf(
            slot(1, "Main Hand", "Legendary Ethereal Katana of Slaughter", "Two-handed"),
            slot(2, "Off-Hand", "Legendary Ethereal Wakizashi of Balance", "One-handed"),
        )
        val abilities = listOf(
            ability("2H Damage"),
            ability("DW Accuracy"),
            ability("2H Parry"),
            ability("DW Crit"),
            ability("DW Damage"),
        )

        val report = GearAbilityConsistencyChecker.check(gear, abilities)
        assertEquals(GearAbilityConsistencyChecker.ActiveWeaponStyle.NITEN, report.activeWeaponStyle)
        assertEquals(listOf("DW Damage"), report.mismatches.map { it.abilityNameEn })
    }

    @Test
    fun emptyEquipmentSetProducesZeroWarnings() {
        val emptyGear = listOf(
            slot(1, "Main Hand", "", isEmpty = true),
            slot(2, "Off-Hand", "", isEmpty = true),
            slot(13, "Helmet", "", isEmpty = true),
            slot(11, "Body", "", isEmpty = true),
            slot(14, "Hands", "", isEmpty = true),
            slot(12, "Legs", "", isEmpty = true),
            slot(15, "Feet", "", isEmpty = true),
        )
        val abilities = listOf(
            ability("1H Damage"),
            ability("Light Crit"),
            ability("Light Speed"),
        )

        val report = GearAbilityConsistencyChecker.check(emptyGear, abilities)
        assertFalse(report.hasMismatches)
    }

    @Test
    fun equippedHeavyAnd1HWithNoMasteryAbilitiesFlagsMissingGroups() {
        val gear = listOf(
            slot(1, "Main Hand", "Legendary Ethereal Shortsword of Slaughter", "One-handed"),
            slot(2, "Off-Hand", "Legendary Reinforced Tower Shield of the Barrier", "Shield"),
            slot(13, "Helmet", "Legendary Power Helmet of Warding", "Heavy Armor"),
            slot(11, "Body", "Legendary Power Armor of Warding", "Heavy Armor"),
            slot(14, "Hands", "Legendary Power Gauntlets of Warding", "Heavy Armor"),
        )
        val abilities = listOf(
            ability("HP Tank"),
            ability("Better Regen"),
        )

        val report = GearAbilityConsistencyChecker.check(gear, abilities)
        assertTrue(report.hasMismatches)
        assertEquals(2, report.mismatches.size)
        assertTrue(report.mismatches.all { it.isMissing })
    }
}

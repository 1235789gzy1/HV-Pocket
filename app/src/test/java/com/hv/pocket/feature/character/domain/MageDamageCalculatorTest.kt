package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterStatSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MageDamageCalculatorTest {

    @Test
    fun extractSnapshot_readsMagicAttackAndSpellDamageSectionsWithoutCollision() {
        val equipPage = CharacterEquipmentPage(
            statSections = listOf(
                CharacterStatSection(
                    title = "Mainhand Attack",
                    rows = listOf(
                        "Crushing Damage" to "4629",
                        "Accuracy" to "584.8",
                        "Crit Multiplier" to "1.50x",
                        "Attack Speed Bonus" to "10.0%",
                    ),
                ),
                CharacterStatSection(
                    title = "Magic Attack",
                    rows = listOf(
                        "Damage Bonus" to "5158",
                        "Accuracy" to "1495",
                        "Crit Multiplier" to "2.19x",
                        "Mana Cost Modifier" to "-14.2%",
                        "Cast Speed Bonus" to "27.5%",
                    ),
                ),
                CharacterStatSection(
                    title = "Damage Mitigation",
                    rows = listOf(
                        "Physical" to "67.1%",
                        "Magical" to "70.6%",
                        "Fire" to "0.0%",
                        "Cold" to "0.0%",
                        "Elec" to "0.0%",
                        "Wind" to "0.0%",
                        "Holy" to "0.0%",
                        "Dark" to "0.0%",
                    ),
                ),
                CharacterStatSection(
                    title = "Spell Damage Bonus",
                    rows = listOf(
                        "Fire" to "0.0%",
                        "Cold" to "0.0%",
                        "Elec" to "38.6%",
                        "Wind" to "399.8%",
                        "Holy" to "0.0%",
                        "Dark" to "77.0%",
                    ),
                ),
                CharacterStatSection(
                    title = "Effective Primary Stats",
                    rows = listOf(
                        "Intelligence" to "1349",
                        "Wisdom" to "1371",
                    ),
                ),
                CharacterStatSection(
                    title = "Effective Proficiency",
                    rows = listOf(
                        "Elemental" to "849.1",
                        "Divine" to "459.3",
                        "Forbidden" to "590.7",
                        "Deprecating" to "778.5",
                        "Supportive" to "537.6",
                    ),
                ),
            ),
        )

        val snap = MageDamageCalculator.extractSnapshot(equipPage, null)
        assertEquals(1495.0, snap.magicAccuracy, 0.01)
        assertEquals(5158.0, snap.magicDamageBase, 0.01)
        assertEquals(2.19, snap.magicCritDamageMult, 0.01)
        assertEquals(27.5, snap.castingSpeedPct, 0.01)
        assertEquals(1349.0, snap.intelligence, 0.01)
        assertEquals(1371.0, snap.wisdom, 0.01)
        assertEquals(849.1, snap.elementalProf, 0.01)
        assertEquals(399.8, snap.elementBonusPct[MageDamageCalculator.MageElement.WIND] ?: 0.0, 0.01)
        assertEquals(77.0, snap.elementBonusPct[MageDamageCalculator.MageElement.DARK] ?: 0.0, 0.01)

        val result = MageDamageCalculator.calculate(
            snapshot = snap,
            input = MageDamageCalculator.CalcInput(
                monsterClass = MageDamageCalculator.MonsterClass.ARTHROPOD,
                monsterLevel = 456,
                element = MageDamageCalculator.MageElement.AUTO,
                ddTier = MageDamageCalculator.DdTier.DD5,
                towerFloor = 50,
            ),
            equipPage = equipPage,
        )
        assertEquals(MageDamageCalculator.MageElement.WIND, result.resolvedElement)
        assertEquals(1495.0, result.playerMacc, 0.01)
        assertTrue(result.maccPassed)
    }
}

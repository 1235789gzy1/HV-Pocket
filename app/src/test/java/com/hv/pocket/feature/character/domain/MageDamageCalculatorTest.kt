package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.domain.MageDamageCalculator.CalcInput
import com.hv.pocket.feature.character.domain.MageDamageCalculator.DdTier
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageStatSnapshot
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MonsterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MageDamageCalculatorTest {

    @Test
    fun calculatesPfMitReductionAndMaccPass() {
        val snap = MageStatSnapshot(
            playerLevel = 500,
            magicDamageBase = 8000.0,
            spellDamageBonusPct = 150.0,
            magicAccuracy = 1220.0,
            magicCritChancePct = 35.0,
            magicCritDamageMult = 1.8,
            elementalProf = 736.0, // (736 - 456) / 456 = 0.6140
            deprecatingProf = 650.0,
            supportiveProf = 480.0,
            elementBonusPct = mapOf(MageElement.COLD to 180.0),
        )
        val res = MageDamageCalculator.calculate(
            snapshot = snap,
            input = CalcInput(
                monsterClass = MonsterClass.ARTHROPOD,
                monsterLevel = 456,
                element = MageElement.AUTO,
                ddTier = DdTier.DD5,
                towerFloor = 50,
                imperiled = true,
                isCrit = false,
            ),
        )

        assertEquals(MageElement.COLD, res.resolvedElement)
        assertEquals(0.614, res.proficiencyFactor, 0.005)
        assertEquals(24.05, res.elemMitReductionPct, 0.2)
        assertEquals(1140.0, res.monsterResist, 0.5)
        assertTrue(res.maccPassed)
        assertTrue(res.t1.damage < res.t2.damage && res.t2.damage < res.t3.damage)
    }

    @Test
    fun reportsMaccShortfallAndCritBoost() {
        val snap = MageStatSnapshot(
            magicDamageBase = 5000.0,
            magicAccuracy = 600.0,
            magicCritDamageMult = 2.0,
            elementalProf = 500.0,
        )
        val normal = MageDamageCalculator.calculate(
            snap,
            CalcInput(monsterClass = MonsterClass.DRAGONKIN, monsterLevel = 450, element = MageElement.COLD, isCrit = false),
        )
        val crit = MageDamageCalculator.calculate(
            snap,
            CalcInput(monsterClass = MonsterClass.DRAGONKIN, monsterLevel = 450, element = MageElement.COLD, isCrit = true),
        )

        assertFalse(normal.maccPassed)
        assertTrue(normal.resistChancePct > 1.0)
        assertEquals(normal.t3.damage * 2, crit.t3.damage)
    }
}

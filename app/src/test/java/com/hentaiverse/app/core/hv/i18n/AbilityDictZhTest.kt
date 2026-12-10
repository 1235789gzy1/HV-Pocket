package com.hentaiverse.app.core.hv.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityDictZhTest {

    @Test
    fun translateText_translatesGeneralAndWeaponAbilityDescriptions() {
        val potDesc = AbilityDictZh.translateText(
            "Improves the overall potency of common health restoratives.",
            "zh",
        )
        assertTrue(potDesc.contains("生命回复药剂"))

        val weaponDesc = AbilityDictZh.translateText(
            "Increases your damage when using the One-Handed fighting style, scaling with your proficiency.",
            "zh",
        )
        assertTrue(weaponDesc.contains("单手"))
        assertTrue(weaponDesc.contains("熟练度"))
        assertFalse(weaponDesc.contains("Increases"))

        val profEffect = AbilityDictZh.translateText(
            "Proficiency-based Stat Modification: For every ten points of Two-Handed Proficiency, adds +1% Attack Base Damage",
            "zh",
        )
        assertTrue(profEffect.contains("基于熟练度的属性加成"))
        assertTrue(profEffect.contains("双手"))
        assertTrue(profEffect.contains("基础攻击伤害"))
    }

    @Test
    fun translateText_translatesMagicDebuffBuffAndElementalTexts() {
        val imperilDesc = AbilityDictZh.translateText(
            "Decreases the casttime and cooldown of Imperil. Higher levels also increase the number of targets affected per cast.",
            "zh",
        )
        assertTrue(imperilDesc.contains("陷危"))
        assertTrue(imperilDesc.contains("目标数"))

        val spikeDesc = AbilityDictZh.translateText(
            "Augments your Protection spell by adding fire elemental spikes. Additional levels increase your fire elemental resistance while the spell is active.",
            "zh",
        )
        assertTrue(spikeDesc.contains("守护"))
        assertTrue(spikeDesc.contains("火焰抗性"))

        val elemEffect = AbilityDictZh.translateText(
            "Spells Modified: Fiery Blast, Freeze, Shockblast, Gale. Changes cooldown to 3 turns",
            "zh",
        )
        assertTrue(elemEffect.contains("受影响法术"))
        assertTrue(elemEffect.contains("炎爆术(Ⅰ)"))
        assertTrue(elemEffect.contains("3 回合"))
    }

    @Test
    fun displayName_translatesCatalogAndNitenNames() {
        assertEquals("生命值增幅", AbilityDictZh.displayName("HP Tank", "zh"))
        assertEquals("二天一流伤害加成", AbilityDictZh.displayName("Niten Damage", "zh"))
        assertEquals("HP Tank", AbilityDictZh.displayName("HP Tank", "en"))
    }
}

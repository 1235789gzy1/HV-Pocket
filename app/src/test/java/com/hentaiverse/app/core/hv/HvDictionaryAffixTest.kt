package com.hentaiverse.app.core.hv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 条件判断引擎里会出现「孤立的前缀/后缀词」，必须也能翻译成中文。 */
class HvDictionaryAffixTest {

    @Test
    fun `single prefix word is translated`() {
        val zh = HvDictionary.equipment("Tempestuous", "zh")
        assertNotEquals("Tempestuous", zh)
        assertTrue(zh.isNotBlank())
    }

    @Test
    fun `suffix word is translated`() {
        val zh = HvDictionary.equipment("of Destruction", "zh")
        assertNotEquals("of Destruction", zh)
        assertTrue(zh.isNotBlank())
    }

    @Test
    fun `suffix with the article is translated`() {
        val zh = HvDictionary.equipment("of the Fleet", "zh")
        assertNotEquals("of the Fleet", zh)
        assertTrue(zh.isNotBlank())
    }

    @Test
    fun `already chinese affix stays untouched`() {
        assertEquals("疾风", HvDictionary.equipment("疾风", "zh"))
    }

    @Test
    fun `english output keeps raw word`() {
        assertEquals("Tempestuous", HvDictionary.equipment("Tempestuous", "en"))
    }

    @Test
    fun `full equipment name still composes through the name translator`() {
        val raw = "Legendary Tempestuous Redwood Staff of Destruction"
        val zh = HvDictionary.equipment(raw, "zh")
        assertNotEquals(raw, zh)
        assertTrue(zh.contains("疾风"))
    }

    @Test
    fun `affix helper returns null for unknown words`() {
        assertEquals(null, HvDictionary.equipmentAffix("Definitely Not A Prefix"))
    }

    @Test
    fun `composite damage mitigation term is translated`() {
        val zh = HvDictionary.equipTerm("Crushing Mitigation", "zh")
        assertNotEquals("Crushing Mitigation", zh)
        assertTrue(zh.isNotBlank())
    }

    @Test
    fun `composite element damage term is translated`() {
        val zh = HvDictionary.equipTerm("Void Damage", "zh")
        assertNotEquals("Void Damage", zh)
    }

    @Test
    fun `abbreviated base stat rolls are translated`() {
        listOf(
            "DW Accuracy", "DW Crit", "DW Damage",
            "Staff Damage", "Staff Accuracy", "Staff Spell Damage",
            "Cloth Castspeed", "Cloth MP", "Cloth Spellacc", "Cloth Spellcrit",
            "Light Acc", "Light Crit", "Light HP/MP", "Light Speed",
            "Heavy HP", "Heavy Crush", "Heavy Slsh", "Heavy Prcg",
        ).forEach { raw ->
            assertEquals("未翻译: $raw", true, HvDictionary.equipTerm(raw, "zh") != raw)
        }
    }

    @Test
    fun `already translated table entry stays exact`() {
        val zh = HvDictionary.equipTerm("Attack Damage", "zh")
        assertNotEquals("Attack Damage", zh)
        assertEquals(zh, HvDictionary.equipTerm("attack damage", "zh"))
    }

    @Test
    fun `unknown term falls back to raw text`() {
        assertEquals("Totally Unknown Term", HvDictionary.equipTerm("Totally Unknown Term", "zh"))
    }
}

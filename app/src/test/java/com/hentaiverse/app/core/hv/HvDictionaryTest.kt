package com.hentaiverse.app.core.hv

import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HvDictionaryTest {

    @Test
    fun `isZh matches Chinese locales only`() {
        assertTrue(HvDictionary.isZh("zh"))
        assertTrue(HvDictionary.isZh("zh-CN"))
        assertTrue(HvDictionary.isZh("ZH_TW"))
        assertFalse(HvDictionary.isZh("en"))
        assertFalse(HvDictionary.isZh("en-US"))
        assertFalse(HvDictionary.isZh("ja"))
    }

    @Test
    fun `item translates consumables crystals materials cores bindings shards trophies figurines tokens and food`() {
        assertEquals("生命饮剂", HvDictionary.item("Health Draught", "zh"))
        assertEquals("生命饮剂", HvDictionary.item("healthdraught", "zh"))
        assertEquals("火焰魔药", HvDictionary.item("Infusion of Flames", "zh"))
        assertEquals("加速卷轴", HvDictionary.item("Scroll of Swiftness", "zh"))
        assertEquals("力量水晶", HvDictionary.item("Crystal of Vigor", "zh"))
        assertEquals("高级布料", HvDictionary.item("High-Grade Cloth", "zh"))
        assertEquals("金属废料", HvDictionary.item("Scrap Metal", "zh"))
        assertEquals("无双武器核心", HvDictionary.item("Peerless Weapon Core", "zh"))
        assertEquals("传奇护甲核心", HvDictionary.item("Legendary Armor Core", "zh"))
        assertEquals("粘合剂·基础魔法伤害", HvDictionary.item("Binding of Destruction", "zh"))
        assertEquals("虚空碎片", HvDictionary.item("Voidseeker Shard", "zh"))
        assertEquals("人熊猪的尾巴", HvDictionary.item("ManBearPig Tail", "zh"))
        assertEquals("古遗物", HvDictionary.item("Precursor Artifact", "zh"))
        assertEquals("暮光闪闪公仔", HvDictionary.item("Twilight Sparkle Figurine", "zh"))
        assertEquals("鲜血令牌", HvDictionary.item("Token of Blood", "zh"))
        assertEquals("混沌令牌", HvDictionary.item("Chaos Token", "zh"))
        assertEquals("怪物料理", HvDictionary.item("Monster Cuisine", "zh"))
        assertEquals("黄金彩票券", HvDictionary.item("Golden Lottery Ticket", "zh"))
        assertEquals("大型轻羽护符", HvDictionary.item("Greater Featherweight Charm", "zh"))
        // Plural fallback
        assertEquals("生命药水", HvDictionary.item("Health Potions", "zh"))
    }

    @Test
    fun `every ItemPriceRepository group item has a Chinese translation`() {
        ItemPriceRepository.GROUPS.values.flatten().forEach { itemName ->
            val translated = HvDictionary.item(itemName, "zh")
            assertTrue("Missing translation for $itemName", translated != itemName)
        }
    }

    @Test
    fun `equipment translates full weapon shield and armor names into natural Chinese`() {
        assertEquals(
            "传奇 疾风 红木法杖 (毁灭)",
            HvDictionary.equipment("Legendary Tempestuous Redwood Staff of Destruction", "zh"),
        )
        assertEquals(
            "无双 虚空 西洋剑 (杀戮)",
            HvDictionary.equipment("Peerless Ethereal Rapier of Slaughter", "zh"),
        )
        assertEquals(
            "史诗 魔光 相位长袍 (元素使)",
            HvDictionary.equipment("Magnificent Radiant Phase Robe of the Elementalist", "zh"),
        )
        assertEquals(
            "精良 残暴 动力盔甲 (杀戮)",
            HvDictionary.equipment("Exquisite Savage Power Armor of Slaughter", "zh"),
        )
        assertEquals(
            "上等 加固 鸢盾 (屏障)",
            HvDictionary.equipment("Superior Reinforced Kite Shield of the Barrier", "zh"),
        )
        assertEquals(
            "无双 力场盾 (保护)",
            HvDictionary.equipment("Peerless Force Shield of Protection", "zh"),
        )
        assertEquals(
            "中等 棉布帽",
            HvDictionary.equipment("Average Cotton Cap", "zh"),
        )
        assertEquals(
            "传奇 反应手甲 (屏障)",
            HvDictionary.equipment("Legendary Reactive Gauntlets of the Barrier", "zh"),
        )
        assertEquals(
            "精良 迅敏 暗影靴子 (影武者)",
            HvDictionary.equipment("Exquisite Agile Shade Boots of Shadowdancer", "zh"),
        )
        assertEquals(
            "优质 铁木法杖 (海姆达尔)",
            HvDictionary.equipment("Fine Katalox Staff of Heimdall", "zh"),
        )
    }

    @Test
    fun `equipment preserves unknown tokens gracefully and does not corrupt non-equipment`() {
        assertEquals(
            "精良 MysteryMod 红木法杖 (毁灭)",
            HvDictionary.equipment("Exquisite MysteryMod Redwood Staff of Destruction", "zh"),
        )
        assertEquals(
            "传奇 红木法杖 of UnknownSuffix",
            HvDictionary.equipment("Legendary Redwood Staff of UnknownSuffix", "zh"),
        )
        assertEquals(
            "Completely Unknown String",
            HvDictionary.equipment("Completely Unknown String", "zh"),
        )
        // Cores and vouchers are items, not equipment
        assertFalse(HvDictionary.isEquipmentName("Peerless Weapon Core"))
        assertFalse(HvDictionary.isEquipmentName("Legendary Armor Core"))
        assertFalse(HvDictionary.isEquipmentName("Peerless Voucher"))
        assertFalse(HvDictionary.isEquipmentName("Health Draught"))
        assertTrue(HvDictionary.isEquipmentName("Peerless Ethereal Rapier of Slaughter"))
        assertTrue(HvDictionary.isEquipmentName("Average Cotton Cap"))
    }

    @Test
    fun `equipTerm and text translate known terms and fall back cleanly`() {
        assertEquals("攻击伤害", HvDictionary.equipTerm("Attack Damage", "zh"))
        assertEquals("灵魂绑定", HvDictionary.equipTerm("Soulbound", "zh"))
        assertEquals("单手武器", HvDictionary.equipTerm("One-Handed", "zh"))
        assertEquals("虚空升华", HvDictionary.equipTerm("Hollowforged", "zh"))
        assertEquals("Unknown Stat", HvDictionary.equipTerm("Unknown Stat", "zh"))

        assertEquals("交易市场", HvDictionary.text("The Market", "zh"))
        assertEquals("军械库", HvDictionary.text("The Armory", "zh"))
        assertEquals("账户余额", HvDictionary.text("Account Balance", "zh"))
        assertEquals("Unknown Heading", HvDictionary.text("Unknown Heading", "zh"))
    }

    @Test
    fun `English and non-Chinese languages pass through unchanged`() {
        assertEquals("Health Draught", HvDictionary.item("Health Draught", "en"))
        assertEquals(
            "Legendary Tempestuous Redwood Staff of Destruction",
            HvDictionary.equipment("Legendary Tempestuous Redwood Staff of Destruction", "en"),
        )
        assertEquals("Attack Damage", HvDictionary.equipTerm("Attack Damage", "en"))
        assertEquals("The Market", HvDictionary.text("The Market", "en"))
        assertEquals("Peerless Weapon Core", BattleNameTranslator.displayLoot("Peerless Weapon Core", "en"))
    }

    @Test
    fun `BattleNameTranslator delegates items and equipment loot to HvDictionary`() {
        assertEquals("无双武器核心", BattleNameTranslator.displayItem("Peerless Weapon Core", "zh"))
        assertEquals("无双武器核心", BattleNameTranslator.displayLoot("Peerless Weapon Core", "zh"))
        assertEquals("力量水晶", BattleNameTranslator.displayLoot("Crystal of Vigor", "zh"))
        assertEquals(
            "无双 虚空 西洋剑 (杀戮)",
            BattleNameTranslator.displayLoot("Peerless Ethereal Rapier of Slaughter", "zh"),
        )
        assertEquals("Unknown Drop", BattleNameTranslator.displayLoot("Unknown Drop", "zh"))
    }

    @Test
    fun `formatCredits formats with thousands separators`() {
        assertEquals("1,234,567", HvDictionary.formatCredits(1_234_567L))
        assertEquals("500,000", HvDictionary.formatCredits(500_000.0))
        assertEquals("1,250.5", HvDictionary.formatCredits(1_250.5))
    }
}

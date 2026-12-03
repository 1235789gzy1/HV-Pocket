package com.hentaiverse.app.feature.battle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleLogLocalizationTest {
    @Test
    fun `已经解析的同一条日志随语言改变显示文本`() {
        val original = "You cast Imperil."
        val page = BattleParser().parse("<table id='textlog'><tr><td>$original</td></tr></table>")
        val entry = page.log.single()

        assertEquals(original, entry.raw)
        assertEquals(original, BattleLogTranslator.displayText(entry.raw, "en"))
        assertEquals("你施放了 陷危", BattleLogTranslator.displayText(entry.raw, "zh"))
        assertEquals(original, BattleLogTranslator.displayText(entry.raw, "en"))
    }

    @Test
    fun `player attack crit offhand spell and drops translate cleanly only in zh`() {
        val cases = listOf(
            "You hit Slime for 1,240 crushing damage." to "你击中了 Slime，造成 1,240 点打击伤害",
            "You 2x-crit Goblin for 3,500 fire damage." to "你对 Goblin 发动 2x-crit，造成 3,500 点火焰伤害",
            "Your offhand attack hits Wolf for 420 slashing damage." to "你的副手攻击击中了 Wolf，造成 420 点斩击伤害",
            "Your Downburst crits Harpy for 9,800 wind damage." to "你的 下击暴流 暴击了 Harpy，造成 9,800 点疾风伤害",
            "Your spike shield hits Timepiece Phase Ii for 14 points of cold damage." to "你的刺盾反弹了 Timepiece Phase Ii，造成 14 点冰冷伤害",
            "Timepiece Phase Ii glances you, causing 237 points of slashing damage." to "Timepiece Phase Ii 擦伤了你，造成 237 点斩击伤害",
            "Myth Android uses Lumbering Blow, but misses the attack." to "Myth Android 使用了 Lumbering Blow，但没有命中",
            "Orc drops [Health Draught]." to "Orc 掉落了 [生命饮剂]",
            "You gain 15,000 EXP." to "你获得了 15,000 经验",
            "Spirit Stance Engaged" to "灵动架势已开启",
        )
        cases.forEach { (raw, expectedZh) ->
            assertEquals(raw, BattleLogTranslator.displayText(raw, "en"))
            assertEquals(expectedZh, BattleLogTranslator.displayText(raw, "zh"))
            assertFalse(BattleLogTranslator.displayText(raw, "zh").contains("damage", ignoreCase = true))
        }
    }

    @Test
    fun `styler classifies actions with expected emoji and category`() {
        assertEquals(BattleLogCategory.PLAYER_CRIT, BattleLogStyler.style("You crit Goblin for 2,000 crushing damage.").category)
        assertEquals(BattleLogCategory.PLAYER_ATTACK, BattleLogStyler.style("You hit Slime for 500 crushing damage.").category)
        assertEquals(BattleLogCategory.PLAYER_SPELL, BattleLogStyler.style("You cast Downburst.").category)
        assertEquals(BattleLogCategory.HEAL_RESTORE, BattleLogStyler.style("You are healed for 1,200 Health Points.").category)
        assertEquals(BattleLogCategory.VICTORY_OR_LOOT, BattleLogStyler.style("You gain 5,000 EXP.").category)
        assertEquals(BattleLogCategory.ENEMY_ACTION, BattleLogStyler.style("Wolf hits you for 300 crushing damage.").category)
        assertTrue(BattleLogStyler.style("Slime has been defeated.").category == BattleLogCategory.DEFEAT_OR_DEATH)
    }

    @Test
    fun `状态名称按应用语言显示且保留未知原文`() {
        assertEquals("Imperiled", BattleLogTranslator.displayEffectName("Imperiled", "en"))
        assertEquals("陷危", BattleLogTranslator.displayEffectName("Imperiled", "zh"))
        assertEquals("Not Imperiled", BattleLogTranslator.displayEffectName("Not Imperiled", "zh"))
    }
}

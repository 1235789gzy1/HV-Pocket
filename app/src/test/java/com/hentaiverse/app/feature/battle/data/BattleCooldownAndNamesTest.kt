package com.hentaiverse.app.feature.battle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleCooldownAndNamesTest {
    private val parser = BattleParser()

    @Test
    fun `网页灰色槽以有效行动计算冷却且不影响原始日志`() {
        val page = parser.parse(
            html(
                """
                <tr><td class=tl>Recovered 100 health.</td></tr>
                <tr><td class=tlb>You use Health Draught.</td></tr><tr><td class=tls></td></tr>
                <tr><td class=tl>Monster hits you for 30 Crushing damage.</td></tr>
                <tr><td class=tlb>You hit Monster for 200 Crushing damage.</td></tr><tr><td class=tls></td></tr>
                <tr><td class=tlb>You cast Ragnarok.</td></tr>
                <tr><td class=tlb>Spirit Stance Exhausted</td></tr><tr><td class=tls></td></tr>
                """.trimIndent(),
            ),
        )
        val (ragnarok, cure, unknown) = page.quickSkills
        assertEquals("Ragnarok", ragnarok.name)
        assertEquals(163, ragnarok.skillId)
        assertEquals(11, ragnarok.cooldownTurns)
        assertFalse(ragnarok.isAvailable)
        assertEquals("a", ragnarok.hotkey)
        assertEquals("Cure", cure.name)
        assertTrue(cure.isAvailable)
        assertTrue(cure.isFriendly)
        assertNull(cure.cooldownTurns)
        assertEquals("Future Spell", unknown.name)
        assertFalse(unknown.isAvailable)
        assertNull(unknown.cooldownTurns)
        assertEquals("You cast Ragnarok.", page.log.first { it.raw.startsWith("You cast") }.raw)
    }

    @Test
    fun `网页没有充分记录或已到零时不伪造冷却值`() {
        assertNull(parser.parse(html("")).quickSkills.first().cooldownTurns)
        val twelveTurns = "<tr><td class=tlb>Focusing.</td></tr><tr><td class=tls></td></tr>".repeat(12)
        val oldCast = "<tr><td class=tlb>You cast Ragnarok.</td></tr><tr><td class=tls></td></tr>"
        assertNull(parser.parse(html(twelveTurns + oldCast)).quickSkills.first().cooldownTurns)
    }

    @Test
    fun `首回合缺少末尾分隔符及onmouseover后接语句时仍能正确计算冷却`() {
        val logWithoutTrailingTls = """
            <tr><td class=tlb>You hit Monster for 200 Crushing damage.</td></tr><tr><td class=tls></td></tr>
            <tr><td class=tlb>You cast Ragnarok.</td></tr>
        """.trimIndent()
        val pageHtml = """
            <table id=textlog>$logWithoutTrailingTls</table>
            <div id=quickbar>
                <div class=btqs onmouseover="battle.set_infopane_spell('Ragnarok', 'desc', 'ragnarok', 50, 0, 12); return false;">
                    <img class=btqi src=/y/a/ragnarok.png><img class=btqb src=/y/ab/b.png>
                </div>
            </div>
        """.trimIndent()
        val ragnarok = parser.parse(pageHtml).quickSkills.single()
        assertEquals(12, ragnarok.maxCooldownTurns)
        assertEquals(11, ragnarok.cooldownTurns)
    }

    @Test
    fun `跨回合账本fromTurns在网页日志截断后仍保留长冷却倒数`() {
        val turns = listOf(
            BattleTurn(listOf(BattleLogLine("You use Regen."))),
            BattleTurn(listOf(BattleLogLine("You use Health Draught."))), // 0-turn consumable does not decrement CD
            BattleTurn(listOf(BattleLogLine("Spirit Stance Engaged"))), // 0-turn stance toggle does not decrement CD
            BattleTurn(listOf(BattleLogLine("Round 2 / 5"), BattleLogLine("Initializing Arena Challenge..."))), // system block
            BattleTurn(listOf(BattleLogLine("You hit Slime for 500 crushing damage."))),
            BattleTurn(listOf(BattleLogLine("You hit Slime for 600 crushing damage."))),
        )
        val cooldowns = BattleCooldowns.fromTurns(turns)
        // Only the 2 real attack turns count -> 12 - 2 = 10
        assertEquals(10, cooldowns.remaining("Regen", 12))
    }

    @Test
    fun `解析保留道具的英文名和操作标识而翻译仅在渲染时应用`() {
        val item = parser.parse(html("")).items.single()
        assertEquals("Health Draught", item.name)
        assertEquals("ikey_1", item.ikey)
        assertEquals(10, item.skillId)
        assertEquals("生命饮剂", BattleNameTranslator.displayItem(item.name, "zh"))
        assertEquals("Health Draught", BattleNameTranslator.displayItem(item.name, "en"))
        assertEquals("吸收卷轴", BattleNameTranslator.displayItem("Scroll of Absorption", "zh"))
        assertEquals("盾击", BattleNameTranslator.displaySkill("Shield Bash", "zh"))
        assertEquals("Shield Bash", BattleNameTranslator.displaySkill("Shield Bash", "en"))
        assertEquals("陷危", BattleNameTranslator.displaySkill("Imperil", "zh"))
        assertEquals("Future Imperil", BattleNameTranslator.displaySkill("Future Imperil", "zh"))
        assertEquals("Ragnarok", parser.parse(html("")).spells.single().name)
    }

    private fun html(log: String) = """
        <table id=textlog>$log</table>
        <div id=quickbar>
            <div class=btqs onmouseover="set_infopane_spell('Ragnarok', 'ragnarok', 'spell', 12)">
                <img class=btqi src=/y/a/ragnarok.png><img class=btqb src=/y/ab/a.png>
            </div>
            <div class=btqs onclick="set_friendly_skill('magic', 311)"
                onmouseover="set_infopane_spell('Cure', 'cure', 'spell', 3)"></div>
            <div class=btqs></div>
            <div class=btqs onmouseover="set_infopane_spell('Future Spell', 'future', 'spell', 10)"></div>
        </div>
        <div id=table_magic><div class=btsd id=163 onmouseover="set_infopane_spell('Ragnarok', 'ragnarok', 'spell', 12)"></div></div>
        <div id=ikey_1 onclick="set_friendly_skill('10')" onmouseover="set_infopane_item('Health Draught', 'draught')"></div>
    """.trimIndent()
}

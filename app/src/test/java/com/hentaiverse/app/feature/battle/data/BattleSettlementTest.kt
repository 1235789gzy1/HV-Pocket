package com.hentaiverse.app.feature.battle.data

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleSettlementTest {
    @Test
    fun `repeated text counts per action across polling windows and rounds`() {
        val a = turn("You hit the monster for 12 crushing damage.")
        val b = turn("You hit the monster for 9 crushing damage.")
        val ledger = BattleLogLedger()
        ledger.merge(BattleSnapshot(listOf(a, a), BattleRound(1, 3)))
        ledger.merge(BattleSnapshot(listOf(a, a), BattleRound(1, 3)))
        ledger.merge(BattleSnapshot(listOf(a, b, a), BattleRound(1, 3)))
        ledger.merge(BattleSnapshot(listOf(a), BattleRound(2, 3)))
        assertEquals(listOf(a, a, b, a, a), ledger.turns)
        assertEquals(57L, stats(ledger.turns).dealt.getValue(BattleDamageKind.Physical).total)
        assertEquals(BattleRound(2, 3), ledger.round)
    }

    @Test
    fun `action response preserves identical hits even when a page window is static`() {
        val a = turn("You hit the monster for 12 crushing damage.")
        val ledger = BattleLogLedger()
        ledger.merge(BattleSnapshot(listOf(a)))
        ledger.mergeAction(BattleSnapshot(listOf(a)), BattleSnapshot(listOf(a)))
        assertEquals(listOf(a, a), ledger.turns)
        ledger.mergeAction(BattleSnapshot(listOf(a)), BattleSnapshot(listOf(a, a)))
        assertEquals(listOf(a, a, a), ledger.turns)
    }

    @Test
    fun `physical and magical damage support direction and additional hits`() {
        val result = stats(listOf(
            turn("You 3x-crit monster for 2,000 crushing damage.", "You are hit for 10 slashing damage.",
                "You counter monster for 30 points of void damage.", "Your spike shield hits monster for 7 points of elec damage.",
                "Bleeding Wound hits monster for 8 damage.", "Spirit Shield absorbs 11 damage."),
            turn("Imp casts Fireball, which crits you for 90 fire damage.", "Imp was hit for 42 fire damage.",
                "Imp resists your spell.", "You cast Inferno."),
        ))
        assertEquals(2038L, result.dealt.getValue(BattleDamageKind.Physical).total)
        assertEquals(49L, result.dealt.getValue(BattleDamageKind.Magical).total)
        assertEquals(10L, result.taken.getValue(BattleDamageKind.Physical).total)
        assertEquals(90L, result.taken.getValue(BattleDamageKind.Magical).total)
        assertEquals(mapOf(3 to 1), result.critStacks)
        assertEquals(1, result.dealt.getValue(BattleDamageKind.Magical).outcomes[BattleHit.Resist])
        assertEquals(11L, result.spiritShield)
        assertEquals(mapOf("Inferno" to 1), result.skills)
        assertEquals(2, result.actions)
        assertEquals(2, result.turns)
    }

    @Test
    fun `rewards merge numeric credits proficiency drops and repeated item use`() {
        val html = """
            <table id="textlog"><tr><td>You use a Mana Potion.</td></tr>
            <tr><td class="tls"><hr></td></tr><tr><td>You use a Mana Potion.</td></tr>
            <tr><td>You gain 5,021 EXP and gain 1,000 Credits.</td></tr>
            <tr><td>You gain 0.025 points of elemental magic proficiency and 0.005 points of elemental magic proficiency.</td></tr>
            <tr><td>Dropped <span style="color:#A89000">[500 Credits]</span></td></tr>
            <tr><td>Dropped <span style="color:#BA05B4">[3x Crystal of Vigor]</span></td></tr>
            <tr><td>Dropped <span style="color:#254117">[Token of Blood]</span></td></tr>
            <tr><td>Dropped <span style="color:#FF0000">[Legendary Sword]</span></td></tr></table>
        """.trimIndent()
        val result = stats(BattleSnapshot.fromHtml(html).turns)
        assertEquals(5021L, result.exp)
        assertEquals(1500L, result.credits)
        assertEquals(BigDecimal("0.030"), result.proficiency["elemental magic"])
        assertEquals(mapOf("Mana Potion" to 2), result.items)
        assertEquals(0, result.turns)
        assertEquals(2, result.actions)
        assertEquals(3L, result.loot[BattleLoot("Crystal of Vigor", BattleLootKind.Crystal)])
        assertEquals(1L, result.loot[BattleLoot("Token of Blood", BattleLootKind.Token)])
        assertEquals(1L, result.loot[BattleLoot("Legendary Sword", BattleLootKind.Equipment)])
    }

    @Test
    fun `old victory cannot end an active battle but last action or finish control can`() {
        val old = """<table id="textlog"><tr><td>You hit monster for 99 fire damage.</td></tr>
            <tr><td class="tls"></td></tr><tr><td>Round 3 / 3</td></tr><tr><td>You are Victorious!</td></tr></table>"""
        assertFalse(BattleSnapshot.fromHtml(old).isFinal)
        val intermediate = """<table id="textlog"><tr><td>You are Victorious!</td></tr>
            <tr><td class="tls"></td></tr><tr><td>Round 2 / 3</td></tr></table><div id="btcp"></div>"""
        assertTrue(BattleSnapshot.fromHtml(intermediate).nextRound)
        assertFalse(BattleSnapshot.fromHtml(intermediate).isFinal)
        val final = BattleSnapshot.fromHtml(intermediate.replace("2 / 3", "3 / 3"))
        assertTrue(final.isFinal)
        assertEquals(BattleOutcome.Victory, final.outcome)
        assertTrue(BattleSnapshot.fromHtml("<div id=btcp><img src='/y/finishbattle.png'></div>").isFinal)
        assertFalse(BattleSnapshot.fromHtml("<form id=riddleform></form>").isFinal)
    }

    @Test
    fun `terminal AJAX log is retained before HTML navigation`() {
        val response = BattleSnapshot.fromActionResponse("""{"payload":{"log":"<tr><td>You have escaped from the battle.</td></tr>"},"irrelevant":"foobar"}""")
        assertTrue(response.isFinal)
        assertEquals(BattleOutcome.Fled, response.outcome)
        assertEquals("You have escaped from the battle.", response.turns.single().lines.single().text)
    }

    @Test
    fun `textlog JSON array ignores css class field c such as b`() {
        val json = """
            {
              "textlog": [
                {"t": "You cast Imperil.", "c": ""},
                {"t": "Timepiece Phase Ii gains the effect Imperiled.", "c": "b"}
              ]
            }
        """.trimIndent()
        val response = BattleSnapshot.fromActionResponse(json)
        val lines = response.turns.flatMap { it.lines }.map { it.text }
        assertEquals(listOf("You cast Imperil.", "Timepiece Phase Ii gains the effect Imperiled."), lines)
        assertFalse(lines.contains("b"))
    }

    @Test
    fun `counts auto-salvage materials, auto-salvage credits, auto-sell credits, and clear bonus`() {
        val result = stats(
            listOf(
                turn(
                    "A traveling salesmoogle salvages it into 3x [Scrap Metal], plus [8 Credits] for the remains",
                    "A traveling salesmoogle gives you 125 credits for it.",
                    "Battle Clear Bonus! [Average Chain Greaves of Warding]",
                ),
            ),
        )
        assertEquals(133L, result.credits)
        assertEquals(133L, result.salvageCredits)
        assertEquals(3L, result.salvageLoot.entries.firstOrNull { it.key.name == "Scrap Metal" }?.value)
        assertEquals(1L, result.loot.entries.firstOrNull { it.key.name == "Average Chain Greaves of Warding" }?.value)
    }

    private fun turn(vararg lines: String) = BattleTurn(lines.map { BattleLogLine(it) })
    private fun stats(turns: List<BattleTurn>) = BattleSettlementStats.compute(turns, BattleOutcome.Victory, null, 1500)
}

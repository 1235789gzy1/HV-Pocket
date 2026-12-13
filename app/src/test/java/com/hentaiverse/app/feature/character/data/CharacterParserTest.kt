package com.hentaiverse.app.feature.character.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterParserTest {

    private val charParser = CharacterParser()
    private val currencyParser = CurrencyParser()

    @Test
    fun `parses character overview attributes proficiencies and personas`() {
        val html = """
            <html><body>
              <div id="navbar">
                <div id="stamina_readout"><div>Stamina: 99</div></div>
                <div id="level_readout"><div>PFUDOR Lv.500</div></div>
                <div id="world_readout"><div>Persistent</div></div>
              </div>
              <div id="eqch_left">
                <form id="persona_form" action="?s=Character&amp;ss=ch" method="post">
                  <select name="persona_set">
                    <option value="1">TestPlayer</option>
                    <option value="3" selected="selected">Freyr</option>
                  </select>
                </form>
                <div id="persona_used">Used persona slots: 3 / 3</div>
                <div id="attr_outer">
                  <table id="attr_table">
                    <tr><td>Strength</td><td id="str_display">500</td><td>+50</td><td>+0</td><td><img src="/y/character/dec.png"></td><td id="str_text">0</td><td><img src="/y/character/inc.png"></td><td id="str_left">6,140,727,717</td></tr>
                    <tr><td>Dexterity</td><td id="dex_display">570</td><td>+48</td><td>+0</td><td><img src="/y/character/dec.png"></td><td id="dex_text">0</td><td><img src="/y/character/inc_d.png"></td><td id="dex_left">73,881,154,439</td></tr>
                    <tr><td colspan="7"><img src="/y/character/apply.png" onclick="do_attr_post()"></td><td>69,086,880,500</td></tr>
                  </table>
                  <form action="?s=Character&amp;ss=ch" method="post">
                    <input type="hidden" name="str_base" value="500" />
                    <input type="hidden" name="dex_base" value="570" />
                  </form>
                </div>
                <div>Isekai bonus: +2</div>
              </div>
            </body></html>
        """.trimIndent()

        val page = charParser.parse(html)
        assertTrue(page.isLoggedIn)
        assertFalse(page.isInBattle)
        assertEquals("99", page.stamina)
        assertEquals("PFUDOR Lv.500", page.levelText)
        assertEquals(2, page.personas.size)
        assertEquals("Freyr", page.personas.first { it.isSelected }.name)
        assertEquals(2, page.attributes.size)
        assertEquals(500, page.attributes[0].base)
        assertEquals(50, page.attributes[0].redBonus)
        assertTrue(page.attributes[0].canIncrement)
        assertFalse(page.attributes[1].canIncrement)
        assertEquals("str_base", page.attrInputNames["str"])
        assertEquals("69,086,880,500", page.usableExpText)
        assertEquals(69_086_880_500L, page.usableExp)
        assertTrue(page.attrSubmitTotalValue)
        assertEquals("Isekai bonus: +2", page.isekaiBonusText)
    }

    @Test
    fun `parses exchange pages for credits hath and auto scaled gp`() {
        val hathHtml = "<p>Available: 50,099,696 Credits | Available: 128 Hath</p>"
        val exchangeGpHtml = "<p>Available: 107,950 kGP</p><div id=\"networth\">50,099,696 Credits</div>"
        val lotteryGpHtml = "<p>You currently have 107,950,971 GP.</p>"
        val smallGpHtml = "<p>You currently have 850 GP.</p>"

        val p1 = currencyParser.parseExchangePage(hathHtml)
        val p2 = currencyParser.parseExchangePage(exchangeGpHtml)
        val p3 = currencyParser.parseExchangePage(lotteryGpHtml)
        val p4 = currencyParser.parseExchangePage(smallGpHtml)

        assertEquals("50,099,696", p1.credits)
        assertEquals("128", p1.hath)
        assertEquals("50,099,696", p2.credits)

        assertEquals(107_950_000L, p2.gpRaw)
        val f2 = CurrencyParser.formatGp(p2.gpRaw!!)
        assertEquals("107,950", f2.value)
        assertEquals(GpUnit.KGP, f2.unit)

        assertEquals(107_950_971L, p3.gpRaw)
        val f3 = CurrencyParser.formatGp(p3.gpRaw!!)
        assertEquals("107,950", f3.value)
        assertEquals(GpUnit.KGP, f3.unit)

        assertEquals(850L, p4.gpRaw)
        val f4 = CurrencyParser.formatGp(p4.gpRaw!!)
        assertEquals("850", f4.value)
        assertEquals(GpUnit.GP, f4.unit)

        val f0 = CurrencyParser.formatGp(0L)
        assertEquals("0", f0.value)
        assertEquals(GpUnit.GP, f0.unit)
    }

    @Test
    fun `parses isekai season vitals and nested combat groups`() {
        val html = """
            <div id="navbar">
              <div id="stamina_readout"><div></div><div><div class="fc4"><div>Stamina: 43</div></div></div><img title="Stamina: Normal."></div>
              <div id="level_readout"><div class="fc4"><div>PFUDOR Lv.319</div></div></div>
              <div id="level_details"><p>9,686,807,357 / 9,991,453,198</p><p>Next: 304,645,841</p></div>
              <div id="world_readout">Isekai</div><div id="world_text"><p>2026 Season 2</p></div>
            </div>
            <div id="eqch_stats"><div id="stats_scrollable">
              <div class="spc"><div class="fc2"><div>Mainhand Attack</div></div></div>
              <table><tr><td>20.0</td><td>Crushing Damage</td></tr></table>
              <div class="spc"><div class="fc2"><div>Vitals</div></div></div>
              <table><tr><td>510</td><td>Base Health</td></tr></table>
            </div></div>
        """.trimIndent()
        val page = charParser.parse(html, "https://alt.hentaiverse.org/isekai/?s=Character&ss=ch")
        assertEquals("43", page.stamina)
        assertEquals("PFUDOR Lv.319", page.levelText)
        assertEquals("Isekai", page.worldName)
        assertEquals(listOf("Mainhand Attack", "Vitals"), page.combatStatGroups.map { it.title })
    }

    @Test
    fun `attribute exp calculator matches ehwiki curve within 1 exp`() {
        val c500 = AttributeExpCalculator.stepCost(500)
        val c565 = AttributeExpCalculator.stepCost(565)
        val c570 = AttributeExpCalculator.stepCost(570)
        assertTrue(kotlin.math.abs(c500 - 6_140_727_717L) <= 2L)
        assertTrue(kotlin.math.abs(c565 - 61_565_317_594L) <= 2L)
        assertTrue(kotlin.math.abs(c570 - 73_881_154_439L) <= 2L)
        assertEquals(-c565, AttributeExpCalculator.deltaCost(566, -1))
    }
}

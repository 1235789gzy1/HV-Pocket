package com.hentaiverse.app.feature.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EhNewsParserTest {

    private val parser = EhNewsParser()

    @Test
    fun `parses Dawn of a New Day eventpane HTML accurately`() {
        val html = """
            <html><body>
              <div id="newsouter">
                <div id="newsinner">
                  <div id="eventpane" style="width:720px; height:80px;">
                    <p>It is the dawn of a new day!</p>
                    <p>Reflecting on your journey so far, you find that you are a little wiser.</p>
                    <p>You gain <strong>0</strong> EXP, <strong>18,200</strong> Credits, <strong>10,000</strong> GP and <strong>21</strong> Hath!</p>
                  </div>
                  <div id="nb"></div>
                </div>
              </div>
              <div class="dp"><a href="https://hentaiverse.org/">HentaiVerse</a></div>
            </body></html>
        """.trimIndent()

        val result = parser.parse(html, nowMillis = 1_795_740_900_000L)
        assertTrue(result.isLoggedIn)
        assertNotNull(result.dawnReward)
        assertEquals("0", result.dawnReward?.exp)
        assertEquals("18,200", result.dawnReward?.credits)
        assertEquals("10,000", result.dawnReward?.gp)
        assertEquals("21", result.dawnReward?.hath)
        assertNull(result.encounterUrl)
    }

    @Test
    fun `captures encounter key from eventpane onclick or href`() {
        val html = """
            <html><body>
              <div id="newsouter">
                <div id="newsinner">
                  <div id="eventpane">
                    <a href="#" onclick="window.open('https://hentaiverse.org/?s=Battle&amp;ss=ba&amp;encounter=abc123XYZ=')">Random Encounter!</a>
                  </div>
                </div>
              </div>
              <div class="dp"><a href="https://hentaiverse.org/">HentaiVerse</a></div>
            </body></html>
        """.trimIndent()

        val result = parser.parse(html)
        assertEquals("abc123XYZ=", result.encounterKey)
        assertEquals("https://hentaiverse.org/?s=Battle&ss=ba&encounter=abc123XYZ=", result.encounterUrl)
    }

    @Test
    fun `detects battle entry vs non-battle redirect`() {
        assertTrue(parser.isEnteredBattle("<div id='battle_top'></div>", "https://hentaiverse.org/?s=Battle&ss=ba&encounter=123"))
        assertFalse(parser.isEnteredBattle("<div>Character</div>", "https://hentaiverse.org/?s=Character&ss=ch"))
        assertFalse(parser.isEnteredBattle("", "https://hentaiverse.org/?login=1"))
    }
}

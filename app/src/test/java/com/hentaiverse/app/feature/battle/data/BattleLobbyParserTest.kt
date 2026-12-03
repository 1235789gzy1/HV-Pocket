package com.hentaiverse.app.feature.battle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleLobbyParserTest {

    private val arenaParser = ArenaParser()
    private val lobbyParser = BattleLobbyParser()

    @Test
    fun `parses grindfest form and onclick trigger`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <div id="grindfest">
                <p>Welcome to the Grindfest. Starting a Grindfest will consume 1 point of Stamina.</p>
                <img src="/y/grindfest/startgrindfest.png" onclick="e('start_gf').value='1'; e('gf_form').submit();">
                <form id="gf_form" action="?s=Battle&amp;ss=gr" method="post">
                  <input type="hidden" id="start_gf" name="start_grindfest" value="0" />
                  <input type="hidden" name="token" value="abc123" />
                </form>
              </div>
            </body></html>
        """.trimIndent()

        val page = lobbyParser.parseGrindFest(html)
        assertTrue(page.isLoggedIn)
        assertTrue(page.canStart)
        assertNotNull(page.entryAction)
        assertEquals("https://hentaiverse.org/?s=Battle&ss=gr", page.entryAction?.actionUrl)
        assertEquals("1", page.entryAction?.params?.get("start_grindfest"))
        assertEquals("abc123", page.entryAction?.params?.get("token"))
    }

    @Test
    fun `parses arena challenge list with enabled and disabled triggers`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <div id="arena_outer">
                <form id="arena_form" action="?s=Battle&amp;ss=ar" method="post">
                  <input type="hidden" id="arena_id" name="arena_id" value="0" />
                </form>
                <table id="arena_list">
                  <tr>
                    <td>First Blood</td><td>PFUDOR</td><td>Lv. 1</td><td>10</td><td>X1.0</td><td>Free</td><td>100 C</td>
                    <td><img src="/y/arena/startchallenge.png" onclick="start_arena(1)"></td>
                  </tr>
                  <tr>
                    <td>Endgame</td><td>Never</td><td>Lv. 100</td><td>35</td><td>X1.0</td><td>Cooldown</td><td>1,000 C</td>
                    <td><img src="/y/arena/startchallenge_d.png"></td>
                  </tr>
                </table>
              </div>
              <script>
                function start_arena(id) {
                  e("arena_id").value = id;
                  e("arena_form").submit();
                }
              </script>
            </body></html>
        """.trimIndent()

        val page = arenaParser.parse(html)
        assertTrue(page.isLoggedIn)
        assertEquals(2, page.challenges.size)
        assertTrue(page.challenges[0].canEnter)
        assertEquals("1", page.challenges[0].entryAction?.params?.get("arena_id"))
        assertFalse(page.challenges[1].canEnter)
    }

    @Test
    fun `parses ring of blood tokens and item world equipment`() {
        val robHtml = """
            <html><body>
              <div id="navbar"></div>
              <table id="arena_list">
                <tr>
                  <td>Konata</td><td>PFUDOR</td><td>Lv. 50</td><td>1</td><td>X1.0</td><td>1 Token</td><td>1,000 C</td>
                  <td><form action="?s=Battle&amp;ss=rb" method="post"><input type="hidden" name="rob_id" value="5" /><input type="submit" value="Go" /></form></td>
                </tr>
              </table>
              <div id="arena_tokens">You have 67 tokens of blood.</div>
            </body></html>
        """.trimIndent()
        val rob = lobbyParser.parseRingOfBlood(robHtml)
        assertEquals("67", rob.tokensOfBlood)
        assertEquals("5", rob.challenges.first().entryAction?.params?.get("rob_id"))

        val iwHtml = """
            <html><body>
              <div id="navbar"></div>
              <div>Available World Seeds: 718</div>
              <div id="equiplist">
                <table>
                  <tr onmouseover="hover_equip(98765, 1)">
                    <td class="lc">Peerless Arctic Wakizashi</td><td>0 / 15 / 30</td>
                  </tr>
                </table>
              </div>
              <div id="confirm_outer">
                <form action="?s=Battle&amp;ss=iw" method="post">
                  <input type="hidden" name="select_equip" value="" />
                  <img src="/y/shops/enteritemworld.png" onclick="submit()" />
                </form>
              </div>
            </body></html>
        """.trimIndent()
        val iw = lobbyParser.parseItemWorld(iwHtml)
        assertEquals("718", iw.availableSeeds)
        assertEquals(1, iw.items.size)
        assertEquals("98765", iw.items.first().entryAction?.params?.get("select_equip"))
    }
}

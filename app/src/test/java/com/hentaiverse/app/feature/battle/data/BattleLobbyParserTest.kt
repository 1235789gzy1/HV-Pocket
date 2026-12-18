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

    @Test
    fun `parses isekai tower status with nbsp and external stats container`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <div id="tower_stats">
                <p>Your&nbsp;Ranking:&nbsp;12th</p>
                <p>Current&nbsp;Floor:&nbsp;25 (15&nbsp;Rounds)</p>
                <p>Hell,&nbsp;Monster&nbsp;Level&nbsp;180</p>
                <p>Daily&nbsp;Attempts:&nbsp;1 / 3</p>
                <p>Daily&nbsp;Clears:&nbsp;0 / 1</p>
              </div>
              <div id="grindfest">
                <form id="initform" method="post" action="https://hentaiverse.org/isekai/?s=Battle&amp;ss=tw">
                  <input type="hidden" name="initid" value="1">
                  <img src="/y/battle/starttower.png" onclick="document.getElementById('initform').submit()">
                </form>
              </div>
            </body></html>
        """.trimIndent()

        val page = lobbyParser.parseGrindFest(html, "https://hentaiverse.org/isekai/?s=Battle&ss=tw")
        assertTrue(page.isLoggedIn)
        assertTrue(page.canStart)
        val status = page.towerStatus
        assertEquals("12th", status?.ranking)
        assertEquals("25", status?.currentFloor)
        assertEquals("15", status?.rounds)
        assertEquals("Hell", status?.difficulty)
        assertEquals("180", status?.monsterLevel)
        assertEquals("1 / 3", status?.dailyAttempts)
        assertEquals("0 / 1", status?.dailyClears)
    }

    @Test
    fun `parses arena cooldown colspan rows and extracts submit form inside if block`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <form id="initform" method="post" action="https://hentaiverse.org/?s=Battle&amp;ss=ar">
                <input type="hidden" id="initid" name="initid" value="">
                <input type="hidden" id="postoken" name="postoken" value="tok123">
              </form>
              <script>
                function init_battle(id, cost) {
                  if (cost > 0) { console.log(cost); }
                  document.getElementById('initid').value = id;
                  document.getElementById('initform').submit();
                }
              </script>
              <table id="arena_list">
                <tr>
                  <th>Challenge</th><th>Highest Clear</th><th>Min Level</th><th>Rounds</th><th>EXP Mod</th><th>Entry Cost</th><th>Clear Bonus</th><th></th>
                </tr>
                <tr>
                  <td>Killzone</td><td>Normal</td><td>Lv. 90</td><td>30</td><td>x1.0</td>
                  <td colspan="2">Cooldown: 4H 26M</td>
                  <td><img src="/y/arena/startchallenge_d.png"></td>
                </tr>
                <tr>
                  <td>Endgame</td><td>-</td><td>Lv. 100</td><td>35</td><td>x1.0</td>
                  <td colspan="3">Requires Lv. 100</td>
                </tr>
                <tr>
                  <td>First Blood</td><td>Normal</td><td>Lv. 1</td><td>2</td><td>x1.0</td><td>-</td><td>100 C</td>
                  <td><img src="/y/arena/startchallenge.png" onclick="init_battle(42, 0)"></td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val page = arenaParser.parse(html)
        assertTrue(page.isLoggedIn)
        assertEquals(3, page.challenges.size)

        val killzone = page.challenges[0]
        assertEquals("Killzone", killzone.name)
        assertEquals("Cooldown: 4H 26M", killzone.entryCost)
        assertEquals("", killzone.clearBonus)
        assertTrue(killzone.hasCooldown)
        assertFalse(killzone.canEnter)

        val endgame = page.challenges[1]
        assertEquals("Endgame", endgame.name)
        assertEquals("Requires Lv. 100", endgame.entryCost)
        assertFalse(endgame.canEnter)

        val firstBlood = page.challenges[2]
        assertEquals("First Blood", firstBlood.name)
        assertEquals("100 C", firstBlood.clearBonus)
        assertTrue(firstBlood.canEnter)
        assertEquals("42", firstBlood.entryAction?.params?.get("initid"))
        assertEquals("tok123", firstBlood.entryAction?.params?.get("postoken"))
    }

    @Test
    fun `treats single colspan notice row in rob or arena as empty list instead of fake challenge`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <table id="arena_list">
                <tr>
                  <th>Challenge</th><th>Highest Clear</th><th>Min Level</th><th>Rounds</th><th>EXP Mod</th><th>Entry Cost</th><th>Clear Bonus</th><th></th>
                </tr>
                <tr>
                  <td colspan="8">There are no challenges available at your level. Check back later!</td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val page = lobbyParser.parseRingOfBlood(html)
        assertTrue(page.isLoggedIn)
        assertTrue(page.challenges.isEmpty())
        assertTrue(page.errorMessage?.contains("no challenges available at your level", ignoreCase = true) == true)
    }

    @Test
    fun `flags needsCustomFont when arena uses bitmap sprite font engine`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <table id="arena_list">
                <tr>
                  <td><div class="f4b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><div class="f2b"><div></div></div></td>
                  <td><img src="/y/arena/startchallenge.png" onclick="init_battle(1,0)"></td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val page = arenaParser.parse(html)
        assertTrue(page.isLoggedIn)
        assertTrue(page.challenges.isEmpty())
        assertTrue(page.needsCustomFont)
    }

    @Test
    fun `parses item world eqids array field, postoken, and world seeds from real dom`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <form id="equipform" method="post">
                <input type="hidden" name="postoken" value="bmor07uatg92k424vj5">
                <div id="equiplist">
                  <table><tbody>
                    <tr onmouseover="hover_equip(317890125)" onclick="return select_equip(317890125,event,this)">
                      <td><label class="lc"><input name="eqids[]" type="checkbox" id="e317890125" value="317890125"><span></span> Legendary Shocking Dagger of Swiftness</label></td>
                      <td>0 / 6 / 25</td>
                    </tr>
                  </tbody></table>
                </div>
                <div id="equipaction">
                  <input id="equipsubmit" type="submit" value="Enter Item World" disabled="disabled">
                </div>
              </form>
              <script>
                const eqitems={"317890125":{"t":"Legendary Shocking Dagger of Swiftness","m":{"65001":3},"p":{"iwlvl":7,"rounds":11,"req_worldseeds":3,"has_worldseeds":74}}};
                const itemdata={"65001":{"n":"World Seed","c":74}};
              </script>
            </body></html>
        """.trimIndent()

        val page = lobbyParser.parseItemWorld(html)
        assertTrue(page.isLoggedIn)
        assertEquals("74", page.availableSeeds)
        assertEquals(1, page.items.size)
        val item = page.items[0]
        assertEquals("317890125", item.eid)
        assertEquals("11 Rounds · 3 World Seeds", item.seedCost)
        assertEquals("bmor07uatg92k424vj5", item.entryAction?.params?.get("postoken"))
        assertEquals("317890125", item.entryAction?.params?.get("eqids[]"))
        assertEquals(null, item.entryAction?.params?.get("select_equip"))
    }
}

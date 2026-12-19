package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonsterLabParserTest {

    private val parser = MonsterLabParser()

    @Test
    fun `全量识别跨越一百二十八的槽位且不凭空补槽`() {
        val rows = (1..128).joinToString("\n") { slot ->
            """<div class="msl" onclick="location.href='?s=Bazaar&amp;ss=ml&amp;slot=$slot'"><div>$slot</div><div>Monster $slot</div><div>Lvl 500</div><div>Beast</div><div></div><div></div></div>"""
        }
        val cached = parser.parse("""<div id="slot_pane">$rows</div>""")
        assertEquals((1..128).toList(), cached.monsters.map { it.slot })

        val refreshed = parser.parse("""
            <div id="slot_pane">
                $rows
                <div><span>Next unlock</span></div>
                <div class="msl"><div>#129</div><div><a href="?s=Bazaar&amp;ss=ml&amp;slot=129">Monster 129</a></div><div>Lvl 700</div><div>Beast</div><div></div><div></div></div>
                <div class="msl" onclick="location.href='?s=Bazaar&amp;ss=ml&amp;slot=129&amp;create=new'"><div>129</div><div>Empty Slot</div></div>
                <div class="msl" onclick="location.href='?s=Bazaar&amp;ss=ml&amp;create=new&amp;slot=130'"><div>—</div><div>Click To Create</div></div>
                <div class="msl"><div>#142.</div><div>Monster 142</div><div>Lvl 800</div><div>Undead</div><div></div><div></div></div>
            </div>
        """.trimIndent())

        assertTrue(refreshed.hasSlotList)
        assertEquals((1..130).toList() + 142, refreshed.monsters.map { it.slot })
        val monster129 = refreshed.monsters.first { it.slot == 129 }
        assertFalse(monster129.isEmpty)
        assertEquals("Monster 129", monster129.name)
        assertEquals(700, monster129.powerLevel)
        assertTrue(refreshed.monsters.first { it.slot == 130 }.isEmpty)
        assertEquals("Undead", refreshed.monsters.last().monsterClass)
    }

    @Test
    fun `区分空列表和缺少可识别列表的响应`() {
        val emptyList = parser.parse("""<div id="slot_pane"></div>""")
        val wrongPage = parser.parse("""<div id="navbar"></div>""")
        val malformed = parser.parse("""<div id="slot_pane"><div><p>Unsupported markup</p></div></div>""")

        assertTrue(emptyList.isLoggedIn)
        assertTrue(emptyList.hasSlotList)
        assertTrue(emptyList.monsters.isEmpty())
        assertTrue(wrongPage.isLoggedIn)
        assertFalse(wrongPage.hasSlotList)
        assertFalse(malformed.hasSlotList)
    }

    @Test
    fun `parses messagebox gift logs and monster morale and hunger accurately`() {
        val html = """
            <html><body>
              <div id="navbar"></div>
              <div id="messagebox_outer">
                <div id="messagebox_inner">
                  <p>TestPlayer brought you some gifts!</p>
                  <p>Received 2x High-Grade Cloth</p>
                  <p>Received 1x World Seed</p>
                  <p>Set002 brought you a gift!</p>
                  <p>Received 3x Shade Fragment</p>
                </div>
              </div>
              <div id="monster_outer">
                <div id="slot_pane">
                  <div onclick="location.href='?s=Bazaar&ss=ml&slot=1'">
                    <div>1</div>
                    <div>TestPlayer</div>
                    <div>Lvl 822</div>
                    <div>Humanoid</div>
                    <div><div><div style="width: 85px"></div></div></div>
                    <div><div><div style="width: 92px"></div></div></div>
                  </div>
                  <div onclick="location.href='?s=Bazaar&ss=ml&slot=2&create=new'">
                    <div>2</div>
                    <div>Empty Slot - Click To Create</div>
                  </div>
                </div>
                <div id="monster_actions">
                  <div><div><span>Requires: 2x Monster Cuisine, 254x Monster Chow</span></div></div>
                  <div>Cost: 165 Chaos Tokens Stock: 31</div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val parsed = parser.parse(html, nowMillis = 1_795_740_900_000L)
        assertTrue(parsed.isLoggedIn)
        assertNotNull(parsed.popupHash)
        assertEquals(2, parsed.giftBatches.size)
        assertEquals("TestPlayer", parsed.giftBatches[0].monsterName)
        assertEquals(2, parsed.giftBatches[0].items["High-Grade Cloth"])
        assertEquals(1, parsed.giftBatches[0].items["World Seed"])
        assertEquals("Set002", parsed.giftBatches[1].monsterName)
        assertEquals(3, parsed.giftBatches[1].items["Shade Fragment"])

        assertEquals(2, parsed.monsters.size)
        val m1 = parsed.monsters[0]
        assertFalse(m1.isEmpty)
        assertEquals(1, m1.slot)
        assertEquals("TestPlayer", m1.name)
        assertEquals(822, m1.powerLevel)
        assertEquals("Humanoid", m1.monsterClass)
        assertEquals(17_000, m1.hunger)
        assertEquals(71, m1.hungerPercent)
        assertEquals(18_400, m1.morale)
        assertEquals(77, m1.moralePercent)

        assertTrue(parsed.monsters[1].isEmpty)
        assertEquals("https://hentaiverse.org/?s=Bazaar&ss=ml&slot=2&create=new", parsed.monsters[1].createUrl)
        assertEquals(MonsterFeedCost(cuisine = 2, chow = 254), parsed.feedCost)
        assertEquals(165, parsed.unlockSlotCost)
        assertEquals(31, parsed.unlockSlotStock)
    }

    @Test
    fun `parses live empty slot 129 and happy pills cost from monster lab page`() {
        val html = """
            <div id="monster_outer">
              <div id="slot_pane">
                <div class="msl" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=ml&amp;create=new'">
                  <div><div class="fc4 far fcb"><div>129</div></div></div>
                  <div><div class="fc4 fal fcb"><div>Empty Slot - Click To Create</div></div></div>
                  <div></div>
                  <div></div>
                  <div class="msn"></div>
                  <div class="msn"></div>
                </div>
              </div>
              <div id="monster_actions">
                <div>
                  <div><img src="/y/monster/feedallmonsters.png" onclick="do_feed_all('food')"></div>
                  <div>Requires: <span style="white-space:nowrap">8x Monster Cuisine</span>, <span style="white-space:nowrap">1012x Monster Chow</span></div>
                </div>
                <div>
                  <div><img src="/y/monster/unlock_slot_d.png"></div>
                  <div>Cost: 165 Chaos TokensStock: 42</div>
                  <div><img src="/y/monster/createmonster.png" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=ml&amp;create=new'"></div>
                </div>
                <div>
                  <div><img src="/y/monster/drugallmonsters.png" onclick="do_feed_all('drugs')"></div>
                  <div>Requires: <span style="white-space:nowrap">20x Happy Pills</span></div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = parser.parse(html)
        assertTrue(parsed.hasSlotList)
        assertEquals(1, parsed.monsters.size)
        val slot129 = parsed.monsters[0]
        assertEquals(129, slot129.slot)
        assertTrue(slot129.isEmpty)
        assertEquals("https://hentaiverse.org/?s=Bazaar&ss=ml&create=new", slot129.createUrl)
        assertEquals(MonsterFeedCost(cuisine = 8, chow = 1012, happyPills = 20), parsed.feedCost)
        assertEquals(165, parsed.unlockSlotCost)
        assertEquals(42, parsed.unlockSlotStock)
    }

    @Test
    fun `parses live monster creation page from step_55 structure`() {
        val html = """
            <div id="monster_outer">
              <div id="monstercreate_left">
                <div><img src="/y/monster/arthropod.png" onclick="select_class(1)"></div>
                <div><img src="/y/monster/avion.png" onclick="select_class(2)"></div>
                <div><img src="/y/monster/beast.png" onclick="select_class(3)"></div>
                <div><img src="/y/monster/celestial.png" onclick="select_class(4)"></div>
                <div><img src="/y/monster/daimon.png" onclick="select_class(5)"></div>
                <div><img src="/y/monster/dragonkin.png" onclick="select_class(6)"></div>
                <div><img src="/y/monster/elemental.png" onclick="select_class(7)"></div>
                <div><img src="/y/monster/giant.png" onclick="select_class(8)"></div>
                <div><img src="/y/monster/humanoid.png" onclick="select_class(10)"></div>
                <div><img src="/y/monster/mechanoid.png" onclick="select_class(12)"></div>
                <div><img src="/y/monster/reptilian.png" onclick="select_class(13)"></div>
                <div><img src="/y/monster/sprite.png" onclick="select_class(14)"></div>
                <div><img src="/y/monster/undead.png" onclick="select_class(15)"></div>
              </div>
              <div id="monstercreate_right">
                <div id="monstercreate_info">
                  <p>You can use the Monster Lab to create monsters that will roam free in the HentaiVerse. The monsters you create will be mixed in with the normal battles in all forms of play.</p>
                  <p>The monsters you create will start out weak, but can be upgraded by infusing them with Power Crystals, and by unlocking special perks with Chaos Tokens.</p>
                  <p>To get started, select a monster class from the list to the left.</p>
                  <p>The class determines a number of factors:</p>
                  <ul>
                    <li>The starting primary stats</li>
                    <li>The starting damage resistances</li>
                    <li>Which melee attack types the monster can do</li>
                    <li>(Future) Upgrade paths and specializations</li>
                  </ul>
                  <p>After selecting a class, select the desired primary attack type of the monster to create it. You will then be able to feed it some crystals and name it to make it active in the game.</p>
                </div>
              </div>
            </div>
            <form id="create_form" action="" method="post">
              <input type="hidden" id="selected_class" name="selected_class" value="">
              <input type="hidden" id="selected_patk" name="selected_patk" value="">
            </form>
        """.trimIndent()

        val parsed = parser.parseCreatePage(html)
        assertTrue(parsed.isLoggedIn)
        assertTrue(parsed.canCreate)
        assertEquals("", parsed.formAction)
        assertNull(parsed.nameFieldName)
        assertEquals(mapOf("selected_class" to "", "selected_patk" to ""), parsed.hiddenFields)

        assertEquals(13, parsed.classOptions.size)
        assertEquals(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "10", "12", "13", "14", "15"),
            parsed.classOptions.map { it.id },
        )
        assertEquals("Arthropod", parsed.classOptions.first().name)
        assertEquals("arthropod", parsed.classOptions.first().key)
        assertEquals("/y/monster/arthropod.png", parsed.classOptions.first().imagePath)
        assertEquals("Humanoid", parsed.classOptions.first { it.id == "10" }.name)
        assertEquals("Undead", parsed.classOptions.last().name)

        assertEquals(listOf("prcg", "slsh", "crsh"), parsed.patkOptions.map { it.value })
        assertTrue(parsed.infoNotes.isNotEmpty())
        assertNotNull(parsed.costNote)
        assertTrue(parsed.costNote!!.contains("Power Crystals") || parsed.costNote!!.contains("Chaos Tokens"))
        assertNull(parsed.messageBoxText)
    }

    @Test
    fun `monster catalog maps exact per-class patks and calculates activation preset and rename templates`() {
        assertEquals(13, MonsterLabCatalog.classes.size)
        assertEquals(listOf("fire", "elec", "wind", "cold"), MonsterLabCatalog.allowedPatksFor("7").map { it.code })
        assertEquals(listOf("crsh"), MonsterLabCatalog.allowedPatksFor("8").map { it.code })
        assertEquals(listOf("prcg", "slsh", "crsh"), MonsterLabCatalog.allowedPatksFor("10").map { it.code })
        assertTrue(MonsterLabCatalog.classes.all { it.descZh.isNotBlank() && it.descEn.isNotBlank() })

        val presetPl = MonsterUpgradeCalculator.computePl(
            MonsterUpgradeCalculator.activationPresetPaTargets(),
            MonsterUpgradeCalculator.activationPresetErTargets(),
        )
        assertTrue("Activation preset PL ($presetPl) should be >= 25", presetPl >= 25)
        assertEquals(50L, MonsterUpgradeCalculator.paCrystalCost(0, 1))
        assertEquals(10L, MonsterUpgradeCalculator.erCrystalCost(0, 1))
        assertEquals(6L, MonsterUpgradeCalculator.chaosTokenCost(0, 3))

        assertEquals("Mob-001", MonsterUpgradeCalculator.formatRenameTemplate("Mob-{00n}", 1, 129, "Humanoid"))
        assertEquals("Hum_129_05", MonsterUpgradeCalculator.formatRenameTemplate("Hum_{slot}_{0n}", 5, 129, "Humanoid"))
        assertEquals("Test7", MonsterUpgradeCalculator.formatRenameTemplate("Test", 7, 10, "Elemental"))
    }

    @Test
    fun `parses live monster detail page with crystal upgrades chaos perks and pl25 activation warning`() {
        val html = """
            <div id="navbar"></div>
            <div class="msl">
              <div>129</div><div>Unnamed Humanoid</div><div>Lvl 0</div><div>Humanoid</div>
            </div>
            <div id="monsterstats_rename"><div class="fc2 fac fcr"><div>You still have to feed this monsters enough crystals to reach powerlevel 25 and give it a name to activate it.</div></div></div>
            <div id="monsterstats_top">
              <div id="monsterstats_rendel"><img src="/y/monster/delete.png" onclick="do_delete()"></div>
              <div class="mcr">
                <table><tbody>
                  <tr><td><img src="/y/monster/str_a.png" onmouseover="show_upgrade_text('Upgrade With: Crystal of Vigor Cost: 50 Stock: 278213')" onclick="do_crystal_upgrade('pa_str', event)"></td><td><div>+0</div></td><td><div>50</div></td></tr>
                  <tr><td><img src="/y/monster/fire_a.png" onmouseover="show_upgrade_text('Upgrade With: Crystal of Flames Cost: 10 Stock: 278199')" onclick="do_crystal_upgrade('er_fire', event)"></td><td><div>+2</div></td><td><div>2</div></td></tr>
                </tbody></table>
              </div>
            </div>
            <table id="chaosupg"><tbody>
              <tr>
                <td><div>Scavenging</div></td>
                <td><div class="mcu1"></div><div class="mcu0"></div><div class="mcu0"></div></td>
                <td><img onmouseover="show_upgrade_text('Upgrade Cost: 1 Chaos Token Stock: 42')" src="/y/character/inc.png" onclick="do_chaos_upgrade('affect', event)"></td>
                <td><div>Increases the gift factor by 2.5%</div></td>
              </tr>
              <tr>
                <td><div>Fortitude</div></td>
                <td><div class="mcu0"></div><div class="mcu0"></div></td>
                <td><img onmouseover="show_upgrade_text('Next upgrade available at powerlevel 5')" src="/y/character/inc_d.png"></td>
                <td><div>Increases monster health by 5%</div></td>
              </tr>
            </tbody></table>
        """.trimIndent()

        val detail = parser.parseMonsterDetailPage(html, slot = 129)
        assertTrue(detail.isLoggedIn)
        assertEquals(129, detail.slot)
        assertEquals("Unnamed Humanoid", detail.name)
        assertEquals(0, detail.powerLevel)
        assertEquals("Humanoid", detail.monsterClass)
        assertTrue(detail.needsActivation)
        assertTrue(detail.canDelete)
        assertFalse(detail.canRename)
        assertEquals(2, detail.crystalStats.size)
        assertEquals(0, detail.crystalStats[0].level)
        assertEquals(278213L, detail.crystalStats[0].stock)
        assertEquals(2, detail.crystalStats[1].level)
        assertEquals(2, detail.chaosPerks.size)
        assertTrue(detail.chaosPerks[0].isUnlocked)
        assertEquals(1, detail.chaosPerks[0].level)
        assertEquals(42L, detail.chaosTokenStock)
        assertFalse(detail.chaosPerks[1].isUnlocked)
        assertEquals("PL 5", detail.chaosPerks[1].unlockHint)
    }

    @Test
    fun `parses create page with explicit name field patk select and error message`() {
        val html = """
            <div id="navbar"></div>
            <div id="messagebox_inner"><p>Invalid attack type for selected class.</p></div>
            <form id="create_form" action="?s=Bazaar&amp;ss=ml&amp;create=new" method="post">
              <input type="hidden" name="token" value="abc123">
              <input type="hidden" id="selected_class" name="selected_class" value="">
              <input type="text" name="monster_name" value="">
              <select name="selected_class">
                <option value="10">Humanoid</option>
                <option value="15">Undead</option>
              </select>
              <select name="selected_patk">
                <option value="crushing">Crushing</option>
                <option value="slashing">Slashing</option>
              </select>
            </form>
        """.trimIndent()

        val parsed = parser.parseCreatePage(html)
        assertTrue(parsed.isLoggedIn)
        assertTrue(parsed.canCreate)
        assertEquals("?s=Bazaar&ss=ml&create=new", parsed.formAction)
        assertEquals("monster_name", parsed.nameFieldName)
        assertEquals("abc123", parsed.hiddenFields["token"])
        assertEquals(listOf("10", "15"), parsed.classOptions.map { it.id })
        assertEquals(listOf("crushing", "slashing"), parsed.patkOptions.map { it.value })
        assertEquals("Invalid attack type for selected class.", parsed.messageBoxText)
    }

    @Test
    fun `parses morale and hunger using 120px full bar and 24000 max scale`() {
        val html = """
            <div id="monster_outer">
              <div id="slot_pane">
                <div class="msl" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=ml&amp;slot=3'">
                  <div><div class="fc4 far fcb"><div>3</div></div></div>
                  <div><div class="fc4 fal fcb"><div>Ironclad Bulwark</div></div></div>
                  <div><div class="fc4 fal fcb"><div>Lvl 751</div></div></div>
                  <div><div class="fc4 far fcb"><div>Giant</div></div></div>
                  <div class="msn"><div><img src="bar_green.png" style="width:94px"></div></div>
                  <div class="msn"><div><img src="bar_green.png" style="width:115px"></div></div>
                </div>
                <div class="msl" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=ml&amp;slot=4'">
                  <div><div class="fc4 far fcb"><div>4</div></div></div>
                  <div><div class="fc4 fal fcb"><div>Maxed</div></div></div>
                  <div><div class="fc4 fal fcb"><div>Lvl 1000</div></div></div>
                  <div><div class="fc4 far fcb"><div>Daimon</div></div></div>
                  <div class="msn"><div><img src="bar_green.png" style="width:120px"></div></div>
                  <div class="msn"><div><img src="bar_green.png" style="width:120px"></div></div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = parser.parse(html)
        assertEquals(2, parsed.monsters.size)

        val m3 = parsed.monsters[0]
        assertEquals(18_800, m3.hunger)
        assertEquals(78, m3.hungerPercent)
        assertEquals(23_000, m3.morale)
        assertEquals(96, m3.moralePercent)

        val m4 = parsed.monsters[1]
        assertEquals(24_000, m4.hunger)
        assertEquals(100, m4.hungerPercent)
        assertEquals(24_000, m4.morale)
        assertEquals(100, m4.moralePercent)
    }

    @Test
    fun `parses monster detail page wins kills gift modifier and bars`() {
        val html = """
            <div id="monster_head">
              <div class="msl">
                <div><div class="fc4 far fcb"><div>1</div></div></div>
                <div><div class="fc4 fal fcb"><div>Ampera</div></div></div>
                <div><div class="fc4 fal fcb"><div>Lvl 1067</div></div></div>
                <div><div class="fc4 far fcb"><div>Daimon</div></div></div>
                <div class="msn"><div><img src="bar_green.png" style="width:87px"></div></div>
                <div class="msn"><div><img src="bar_green.png" style="width:91px"></div></div>
              </div>
            </div>
            <div id="monsterstats_top"></div>
            <div id="monsterstats_right">
              <div><div class="fc4 fac fcb"><div>Other Stats</div></div></div>
              <div class="mst"><div><div class="fc2 far fcb"><div>Battle Victories</div></div></div><div><div class="fc2 far fcb"><div>1,234</div></div></div></div>
              <div class="mst"><div><div class="fc2 far fcb"><div>Monster Kills</div></div></div><div><div class="fc2 far fcb"><div>56</div></div></div></div>
              <div class="mst"><div><div class="fc2 far fcb"><div>Gift Chance Modifier</div></div></div><div><div class="fc2 far fcb"><div>196%</div></div></div></div>
            </div>
        """.trimIndent()

        val detail = parser.parseMonsterDetailPage(html, slot = 1)
        assertTrue(detail.isLoggedIn)
        assertEquals(1, detail.slot)
        assertEquals("Ampera", detail.name)
        assertEquals(1067, detail.powerLevel)
        assertEquals("Daimon", detail.monsterClass)
        assertEquals(17_400, detail.hunger)
        assertEquals(73, detail.hungerPercent)
        assertEquals(18_200, detail.morale)
        assertEquals(76, detail.moralePercent)
        assertEquals(1234, detail.wins)
        assertEquals(56, detail.kills)
        assertEquals("196%", detail.giftChanceModifier)
    }
}

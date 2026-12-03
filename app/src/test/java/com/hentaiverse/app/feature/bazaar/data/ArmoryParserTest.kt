package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.EquipStatDisplayMode
import com.hentaiverse.app.feature.character.data.EquipStatEntry
import com.hentaiverse.app.feature.character.data.EquipStatGroup
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentParser
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.feature.character.data.EquipmentStatScaler
import com.hentaiverse.app.feature.character.data.StatHighlightTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ArmoryParserTest {

    private lateinit var equipmentParser: EquipmentParser
    private lateinit var armoryParser: ArmoryParser

    @Before
    fun setUp() {
        equipmentParser = EquipmentParser()
        armoryParser = ArmoryParser(equipmentParser)
    }

    @Test
    fun parseEquipmentPage_parsesSetsSlotsAndStats() {
        val html = """
            <div id="eqch_outer">
              <div id="eqch_left">
                <form id="setform" method="post">
                  <input type="hidden" id="equip_set" name="equip_set" value="1">
                </form>
                <div id="eqsl">
                  <div><img src="/y/equip/set1_on.png"></div>
                  <div><img src="/y/equip/set2_off.png" onclick="change_set(2)"></div>
                  <div><img src="/y/equip/set3_off.png" onclick="change_set(3)"></div>
                </div>
                <div id="eqsb">
                  <div class="eqb" onclick="document.location='https://hentaiverse.org/?s=Character&amp;ss=eq&amp;equip_slot=1'">
                    <div><div class="fc4 fac fcb"><div>Main Hand</div></div></div>
                    <div onmouseover="equips.set(296851812,'slot_pane',250,130)" onmouseout="equips.unset()">Legendary Tempestuous Redwood Staff of Destruction</div>
                  </div>
                  <div class="eqb eqdisabled">
                    <div><div class="fc4 fac fcg"><div>Off Hand</div></div></div>
                    <div class="eqempty">(unavailable with current mainhand)</div>
                  </div>
                  <div class="eqb" onclick="document.location='https://hentaiverse.org/?s=Character&amp;ss=eq&amp;equip_slot=13'">
                    <div><div class="fc4 fac fcb"><div>Helmet</div></div></div>
                    <div onmouseover="equips.set(290805331,'slot_pane',250,226)" onmouseout="equips.unset()">Legendary Radiant Phase Cap of Freyr</div>
                  </div>
                </div>
              </div>
              <div id="eqch_stats">
                <div id="stats_scrollable">
                  <div class="spc"><div class="fc2 fal fcb"><div>Vitals</div></div></div>
                  <table><tbody>
                    <tr><td>24558</td><td>Base Health</td></tr>
                    <tr><td>6150</td><td>Base Mana</td></tr>
                  </tbody></table>
                </div>
              </div>
            </div>
            <script>
              var dynjs_equip = {"296851812":{"t":"Legendary Tempestuous Redwood Staff of Destruction","k":"ec628be37d","q":7,"s":1,"d":"<div class=\"eq\"><div class=\"eqt\">Staff   Tier 25 / 25 / 25   <span>Soulbound</span></div></div>"}};
            </script>
        """.trimIndent()

        val page = equipmentParser.parseEquipmentPage(html)
        assertTrue(page.isLoggedIn)
        assertEquals(3, page.sets.size)
        assertEquals(1, page.activeSet)
        assertTrue(page.sets[0].isActive)
        assertFalse(page.sets[1].isActive)

        assertEquals(3, page.slots.size)
        val mainHand = page.slots[0]
        assertEquals(1, mainHand.slotId)
        assertEquals("Main Hand", mainHand.slotName)
        assertEquals(296851812L, mainHand.equipId)
        assertEquals("ec628be37d", mainHand.equipKey)
        assertEquals(EquipmentQuality.LEGENDARY, mainHand.quality)
        assertFalse(mainHand.isUnavailable)
        assertNotNull(mainHand.inlineDetail)
        assertEquals("Staff", mainHand.inlineDetail?.category)

        val offHand = page.slots[1]
        assertTrue(offHand.isUnavailable)
        assertNull(offHand.equipId)

        assertEquals(1, page.statSections.size)
        assertEquals("Vitals", page.statSections[0].title)
        assertEquals("Base Health" to "24558", page.statSections[0].rows[0])
    }

    @Test
    fun parseSlotSelectionPage_parsesCandidatesAndForm() {
        val html = """
            <form id="equipform" method="post" action="https://hentaiverse.org/?s=Character&amp;ss=eq">
              <input type="hidden" name="postoken" value="tok123">
              <div id="equipselect_outer">
                <div id="equipselect_left">
                  <div class="eqb">
                    <div><div class="fc4 fac fcb"><div>Main Hand</div></div></div>
                    <div>Legendary Tempestuous Redwood Staff of Destruction</div>
                  </div>
                  <div>
                    <input type="hidden" name="equip_slot" value="1">
                    <button type="submit" name="action" value="unequip">Unequip Current</button>
                    <button id="equipsubmit" type="submit" name="action" value="equip">Equip Selected</button>
                  </div>
                  <div id="equiplist">
                    <table><tbody>
                      <tr class="eqtplabel"><td>Wakizashi</td></tr>
                      <tr onmouseover="hover_equip(293672863)" onclick="return select_equip(293672863,event,this)">
                        <td><label class="lc"><input type="checkbox" name="eqids[]" value="293672863"><span></span> 🗡️🔒 Peerless Arctic Wakizashi of the Nimble</label></td>
                      </tr>
                      <tr onmouseover="hover_equip(314391536)" onclick="return select_equip(314391536,event,this)">
                        <td><label class="lc"><span></span>  Legendary Arctic Shortsword of Slaughter</label></td>
                      </tr>
                    </tbody></table>
                  </div>
                </div>
              </div>
            </form>
        """.trimIndent()

        val page = equipmentParser.parseSlotSelectionPage(html, requestedSlotId = 1)
        assertTrue(page.isLoggedIn)
        assertEquals(1, page.slotId)
        assertEquals("Main Hand", page.slotName)
        assertEquals("tok123", page.hiddenInputs["postoken"])
        assertTrue(page.canUnequip)
        assertEquals(2, page.candidates.size)

        val first = page.candidates[0]
        assertEquals(293672863L, first.equipId)
        assertEquals("Peerless Arctic Wakizashi of the Nimble", first.name)
        assertEquals(EquipmentQuality.PEERLESS, first.quality)
        assertTrue(first.isEquipped)
        assertTrue(first.isLocked)
        assertEquals("Wakizashi", first.groupLabel)
    }

    @Test
    fun parseEquipDetailPage_parsesFullEquipPopup() {
        val html = """
            <div class="showequip">
              <div><a href="#" onclick="window.opener.location=`https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=modify&amp;filter=weapon_staff&amp;eqids%5B%5D=296851812`">Legendary Tempestuous Redwood Staff of Destruction</a></div>
              <div><div class="eq"><div class="eqt">Staff &nbsp; &nbsp; Tier 25 / 25 / 25 &nbsp; &nbsp; <span>Soulbound</span></div><div class="eqr"><span>Condition: 102%</span> &nbsp; &nbsp; <span>Energy: 102%</span></div><div class="eqc">Burden: 5.1 &nbsp; &nbsp; Interference: None</div><div><span>Ether Tap</span>: <span>39.7% chance (5 turns)</span></div><div title="Base: 188">+<span>1977 Crushing Damage</span></div><div><span>Wind Strike (50%)</span></div><div class="ex"><div title="Base: 200"><div>Magic Damage</div><div>+<span>2481.4</span></div></div><div title="Base: 200"><div>Magic Crit Damage</div><div>+<span>0.38</span></div><div> x</div></div></div><div class="ep ep2"><div>Spell Damage</div><div title="Base: 200"><div>Fire</div><div>+<span>59.30</span></div></div><div title="Base: 191"><div>Wind</div><div>+<span>114.3</span></div></div></div><div class="ep ep2"><div>Primary Attributes</div><div title="Base: 193"><div>Intelligence</div><div>+<span>136.6</span></div></div></div></div></div>
              <div style="margin-top:5px"><p>Current Owner: <a href="https://forums.e-hentai.org/index.php?showuser=1000001">TestPlayer</a></p></div>
            </div>
        """.trimIndent()

        val detail = equipmentParser.parseEquipDetailPage(html, equipId = 296851812L, equipKey = "ec628be37d")
        assertEquals("Legendary Tempestuous Redwood Staff of Destruction", detail.name)
        assertEquals(EquipmentQuality.LEGENDARY, detail.quality)
        assertEquals("Staff", detail.category)
        assertEquals("Tier 25 / 25 / 25", detail.levelOrTier)
        assertEquals("Soulbound", detail.tradeStatus)
        assertEquals("Condition: 102%", detail.condition)
        assertEquals("Energy: 102%", detail.energy)
        assertEquals("Burden: 5.1", detail.burden)
        assertEquals("Interference: None", detail.interference)
        assertEquals(3, detail.highlights.size)
        assertEquals(2, detail.combatStats.size)
        assertEquals("Magic Damage", detail.combatStats[0].label)
        assertEquals("+2481.4", detail.combatStats[0].value)
        assertEquals("Base: 200", detail.combatStats[0].baseRoll)
        assertEquals("+0.38x", detail.combatStats[1].value)
        assertEquals(2, detail.statGroups.size)
        assertEquals("Spell Damage", detail.statGroups[0].title)
        assertEquals("Primary Attributes", detail.statGroups[1].title)
        assertEquals("Current Owner: TestPlayer", detail.ownerOrDropInfo)
        assertTrue(detail.modifyUrl!!.contains("screen=modify"))
    }

    @Test
    fun parseArmoryListPage_parsesOrganizeCapacitiesAndPurchaseRows() {
        val organizeHtml = """
            <div id="armory_outer">
              <div id="armory_left">
                <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=organize"><div class="armory_tab armory_cur">Organize</div></a>
              </div>
              <div id="armory_right">
                <div id="filterbar">
                  <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=organize&amp;filter=new"><div class="cfbs">New</div></a>
                  <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=organize&amp;filter=armor_cloth"><div class="cfb">Cloth</div></a>
                </div>
                <form id="equipform" method="post">
                  <input type="hidden" name="postoken" value="abc999">
                  <div id="equipblurb">
                    <table><tbody>
                      <tr><td>Inventory Capacity:</td><td>138</td><td>/</td><td>500</td></tr>
                      <tr><td>Storage Capacity:</td><td>8</td><td>/</td><td>500</td></tr>
                    </tbody></table>
                  </div>
                  <div id="equiplist"><table><tbody>
                    <tr class="eqtplabel"><td colspan="2">Cotton Armor</td></tr>
                    <tr onmouseover="hover_equip(319238816)" onclick="return select_equip(319238816,event,this)">
                      <td><label class="lc"><input type="checkbox" name="eqids[]" value="319238816"><span></span> Exquisite Cotton Robe of Protection</label></td>
                      <td>2,290 C</td>
                    </tr>
                    <tr onmouseover="hover_equip(273783998)" onclick="return select_equip(273783998,event,this)">
                      <td><label class="lc"><input type="checkbox" name="eqids[]" value="273783998"><span></span> 🗡️🔒 Peerless Ruby Cotton Shoes of the Elementalist</label></td>
                      <td>9 / 25 / 30</td>
                    </tr>
                  </tbody></table></div>
                  <input id="equipsubmit" type="submit" value="Update Organization">
                </form>
              </div>
            </div>
        """.trimIndent()

        val page = armoryParser.parseArmoryListPage(organizeHtml, ArmoryScreenTab.ORGANIZE, ArmoryFilter.NEW)
        assertTrue(page.isLoggedIn)
        assertEquals(ArmoryScreenTab.ORGANIZE, page.screen)
        assertEquals(ArmoryFilter.NEW, page.filter)
        assertEquals(listOf(ArmoryFilter.NEW, ArmoryFilter.ARMOR_CLOTH), page.availableFilters)
        assertEquals("abc999", page.hiddenInputs["postoken"])
        assertEquals(138, page.inventoryUsed)
        assertEquals(500, page.inventoryMax)
        assertEquals(8, page.storageUsed)
        assertEquals(2, page.items.size)

        val robe = page.items[0]
        assertEquals(319238816L, robe.equipId)
        assertEquals(EquipmentQuality.EXQUISITE, robe.quality)
        assertEquals(2290L, robe.credits)
        assertFalse(robe.isProtectedForBatch)

        val shoes = page.items[1]
        assertEquals(EquipmentQuality.PEERLESS, shoes.quality)
        assertTrue(shoes.isEquipped)
        assertTrue(shoes.isLocked)
        assertTrue(shoes.isProtectedForBatch)
    }

    @Test
    fun parseArmoryListPage_salvageAndSellValueComparison() {
        val salvageHtml = """
            <div id="armory_outer">
              <div id="armory_left">
                <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=salvage"><div class="armory_tab armory_cur">Salvage</div></a>
              </div>
              <div id="armory_right">
                <form id="equipform" method="post">
                  <input type="hidden" name="postoken" value="tok_salv">
                  <div id="equiplist"><table><tbody>
                    <tr onmouseover="hover_equip(1001)">
                      <td><label class="lc"><input type="checkbox" name="eqids[]" value="1001"><span></span> Exquisite Cotton Robe of Protection</label></td>
                      <td></td>
                    </tr>
                  </tbody></table></div>
                  <div id="equipaction">
                    <input type="checkbox" name="sell_salvage">
                    <input id="equipsubmit" type="submit" value="Salvage Equipment">
                  </div>
                </form>
              </div>
            </div>
            <script>
              var itemdata = {"60002":{"n":"Mid-Grade Cloth","c":42}};
              var eqitems = {"1001":{"c":50,"m":{"60002":2}}};
            </script>
        """.trimIndent()

        val page = armoryParser.parseArmoryListPage(salvageHtml, ArmoryScreenTab.SALVAGE, ArmoryFilter.ARMOR_CLOTH)
        assertTrue(page.hasSellSalvageOption)
        assertEquals(1, page.items.size)
        val item = page.items[0]
        assertEquals(50L, item.credits)
        assertEquals(mapOf("Mid-Grade Cloth" to 2L), item.materials)

        val prices = mapOf("Mid-Grade Cloth" to 1500.0)
        val estimatedValue = armoryParser.estimateSalvageValue(
            row = item,
            filter = ArmoryFilter.ARMOR_CLOTH,
            isPurchasePrice = false,
            priceLookup = { prices[it] },
        )
        // 2 * 1500 + 50 remains = 3050
        assertEquals(3050L, estimatedValue)

        // Also verify fallback estimation when eqitems.salvage is absent (e.g. on Sell tab)
        val sellRow = ArmoryEquipRow(
            equipId = 2002L,
            name = "Peerless Radiant Phase Cap of Freyr",
            groupLabel = "Cloth Armor",
            quality = EquipmentQuality.PEERLESS,
            credits = 10_000L,
        )
        val estMats = armoryParser.estimateSalvageMaterials(sellRow, ArmoryFilter.ARMOR_CLOTH)
        assertEquals(1L, estMats["High-Grade Cloth"])
        assertEquals(5L, estMats["Peerless Armor Core"])
        assertEquals(1L, estMats["Energy Cell"])
    }

    @Test
    fun parseModifyPage_parsesCharmsUpgradeAndBaseRolls() {
        val html = """
            <div id="equipmodify_outer">
              <div id="equipmodify_left">
                <div id="charmslots">
                  <div class="eqcharm" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=modify&amp;filter=equipped&amp;eqids[]=296851812&amp;charmslot=1'; return false">
                    <div><div class="fc4 fac fcb"><div>Charm Slot 1</div></div></div>
                    <table><tbody>
                      <tr><th colspan="2">Penetrator (Greater)</th></tr>
                      <tr><td>100%</td><td>Mithril Pouch</td></tr>
                    </tbody></table>
                  </div>
                  <div class="eqcharm" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=modify&amp;filter=equipped&amp;eqids[]=296851812&amp;charmslot=2'; return false">
                    <div><div class="fc4 fac fcb"><div>Charm Slot 2</div></div></div>
                    <div class="eqce">(empty)</div>
                  </div>
                </div>
                <p id="cpreadout">Charm Points: 74 / 85</p>
              </div>
              <div id="equipmodify_middle">
                <div id="equpgrade">
                  <form method="post">
                    <input type="hidden" name="postoken" value="up_tok">
                    <p>Upgrade Tier: 10 / 25 / 25</p>
                    <table id="upgrmats"><tbody>
                      <tr><td>2x</td><td>High-Grade Wood</td></tr>
                      <tr><td colspan="2">5,000 Credits</td></tr>
                    </tbody></table>
                    <button type="submit" name="upgrade" value="1">Upgrade Equipment</button>
                  </form>
                </div>
                <div id="eqbaserolls">
                  <p>Base Stat Rolls</p>
                  <table><tbody>
                    <tr><td>Attack Damage:</td><td>188</td></tr>
                    <tr><td>Magic Damage:</td><td>200</td></tr>
                  </tbody></table>
                  <button type="submit" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=statfuse&amp;upgrade_eqid=296851812'; return false">Fuse Equipment Stats</button>
                </div>
              </div>
              <div id="equipmodify_right">
                <div id="equipinfo">
                  <div class="showequip">
                    <div><a href="https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=modify&amp;filter=equipped&amp;eqids[]=296851812">Legendary Tempestuous Redwood Staff of Destruction</a></div>
                    <div id="eqstats"><div class="eq"><div class="eqt">Staff &nbsp; &nbsp; Tier 10 / 25 / 25 &nbsp; &nbsp; <span>Soulbound</span></div></div></div>
                  </div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val mod = armoryParser.parseModifyPage(html, equipId = 296851812L)
        assertTrue(mod.isLoggedIn)
        assertEquals("Legendary Tempestuous Redwood Staff of Destruction", mod.name)
        assertEquals(EquipmentQuality.LEGENDARY, mod.quality)
        assertEquals("Charm Points: 74 / 85", mod.charmPoints)
        assertEquals(2, mod.charmSlots.size)
        assertEquals("Penetrator (Greater)", mod.charmSlots[0].charmName)
        assertEquals("100%", mod.charmSlots[0].conditionText)
        assertEquals("Mithril Pouch", mod.charmSlots[0].pouchName)
        assertNull(mod.charmSlots[1].charmName)

        assertTrue(mod.canUpgrade)
        assertEquals("Upgrade Tier: 10 / 25 / 25", mod.upgradeTierText)
        assertEquals("Upgrade Equipment", mod.upgradeButtonText)
        assertEquals(mapOf("High-Grade Wood" to 2L), mod.upgradeMaterials)
        assertEquals(5000L, mod.upgradeCredits)
        assertEquals("up_tok", mod.upgradeHiddenInputs["postoken"])

        assertEquals(2, mod.baseRolls.size)
        assertEquals("Attack Damage" to "188", mod.baseRolls[0])
        assertEquals("Magic Damage" to "200", mod.baseRolls[1])
        assertTrue(mod.statFuseUrl!!.contains("screen=statfuse"))
        assertNotNull(mod.detail)
    }

    @Test
    fun extractDynJsUrls_resolvesRelativeAndAbsoluteScripts() {
        val html = """
            <html>
              <head>
                <script src="/z/hvx.js"></script>
                <script src="/dynjs/equip_12345.js?t=999"></script>
                <script src="https://hentaiverse.org/dynjs/eqstore_67890.js"></script>
                <script src="/dynjs/equip_12345.js?t=999"></script>
                <script src="dynjs/extra.js"></script>
              </head>
              <body></body>
            </html>
        """.trimIndent()

        val urls = equipmentParser.extractDynJsUrls(html)
        assertEquals(
            listOf(
                "https://hentaiverse.org/dynjs/equip_12345.js?t=999",
                "https://hentaiverse.org/dynjs/eqstore_67890.js",
                "https://hentaiverse.org/dynjs/extra.js",
            ),
            urls,
        )
    }

    @Test
    fun parseEquipmentPage_andArmory_mergeExtraDynMapFromExternalScript() {
        val pageHtml = """
            <div id="eqsb">
              <div class="eqb" onclick="document.location='https://hentaiverse.org/?s=Character&amp;ss=eq&amp;equip_slot=1'">
                <div><div class="fc4"><div>Main Hand</div></div></div>
                <div onmouseover="equips.set(296851812,'slot_pane',250,130)">Legendary Tempestuous Redwood Staff of Destruction</div>
              </div>
            </div>
        """.trimIndent()

        val externalDynJs = """
            var dynjs_equip = {"296851812":{"t":"Legendary Tempestuous Redwood Staff of Destruction","k":"ec628be37d","q":7,"s":1,"d":"<div class=\"eq\"><div class=\"eqt\">Staff   Tier 25 / 25 / 25   <span>Soulbound</span></div></div>"}};
        """.trimIndent()

        val extraDyn = equipmentParser.parseDynEquipMap(externalDynJs)
        val eqPage = equipmentParser.parseEquipmentPage(pageHtml, extraDynMap = extraDyn)
        assertEquals(1, eqPage.slots.size)
        assertEquals("ec628be37d", eqPage.slots[0].equipKey)
        assertNotNull(eqPage.slots[0].inlineDetail)
        assertEquals("Staff", eqPage.slots[0].inlineDetail?.category)

        val armoryHtml = """
            <div id="armory_outer">
              <div id="armory_right">
                <form id="equipform" method="post">
                  <div id="equiplist"><table><tbody>
                    <tr onmouseover="hover_equip(296851812)">
                      <td><label><input type="checkbox" name="eqids[]" value="296851812"> Legendary Tempestuous Redwood Staff of Destruction</label></td>
                    </tr>
                  </tbody></table></div>
                </form>
              </div>
            </div>
        """.trimIndent()

        val armoryPage = armoryParser.parseArmoryListPage(
            html = armoryHtml,
            requestedScreen = ArmoryScreenTab.ORGANIZE,
            requestedFilter = ArmoryFilter.WEAPON_STAFF,
            extraDynMap = extraDyn,
        )
        assertEquals(1, armoryPage.items.size)
        assertEquals("ec628be37d", armoryPage.items[0].equipKey)
        assertNotNull(armoryPage.items[0].inlineDetail)
    }

    @Test
    fun equipmentStatScaler_computesPercentageAverageAndMaxPotency() {
        val soulboundDetail = EquipmentDetail(
            equipId = 296851812L,
            equipKey = "ec628be37d",
            name = "Legendary Tempestuous Redwood Staff of Destruction",
            quality = EquipmentQuality.LEGENDARY,
            category = "Staff",
            levelOrTier = "Tier 10 / 15 / 25",
            tradeStatus = "Soulbound",
            highlights = listOf("+1977 Crushing Damage (Base: 188)"),
            combatStats = listOf(
                EquipStatEntry(label = "Magic Damage", value = "+1500.0", baseRoll = "Base: 200"),
                EquipStatEntry(label = "HP Bonus", value = "+200", baseRoll = "Base: 170"),
            ),
            statGroups = listOf(
                EquipStatGroup(
                    title = "Primary Attributes",
                    entries = listOf(
                        EquipStatEntry(label = "Intelligence", value = "+125.0", baseRoll = "Base: 185"),
                    ),
                ),
            ),
        )

        // Legendary range = [170, 200], span = 30
        // Base 188 -> 60.0%, Base 200 -> 100.0%, Base 170 -> 0.0%, Base 185 -> 50.0%
        // Avg = (60 + 100 + 0 + 50) / 4 = 52.5%
        val avg = EquipmentStatScaler.computeAverageRollPercent(soulboundDetail)
        assertEquals(52.5, avg!!, 0.01)
        assertEquals(StatHighlightTone.MID, EquipmentStatScaler.averageRollTone(avg))

        val pctMagic = EquipmentStatScaler.formatStat(
            entry = soulboundDetail.combatStats[0],
            detail = soulboundDetail,
            mode = EquipStatDisplayMode.PERCENTAGE,
        )
        assertEquals("100%", pctMagic.primaryText)
        assertEquals(StatHighlightTone.GOOD, pctMagic.tone)

        val pctHp = EquipmentStatScaler.formatStat(
            entry = soulboundDetail.combatStats[1],
            detail = soulboundDetail,
            mode = EquipStatDisplayMode.PERCENTAGE,
        )
        assertEquals("0%", pctHp.primaryText)
        assertEquals(StatHighlightTone.LOW, pctHp.tone)

        // Max Potency: forgeCur = 10 + 15 = 25, forgeMax = 25 * 2 = 50
        // Magic Damage (damage stat, rate = 0.02): 1500 * (1 + 50*0.02) / (1 + 25*0.02) = 1500 * 2.0 / 1.5 = 2000 -> gain +500
        assertTrue(EquipmentStatScaler.canMaxPotency(soulboundDetail))
        val maxMagic = EquipmentStatScaler.formatStat(
            entry = soulboundDetail.combatStats[0],
            detail = soulboundDetail,
            mode = EquipStatDisplayMode.MAX_POTENCY,
        )
        assertEquals("+1500.0", maxMagic.primaryText)
        assertEquals("+500", maxMagic.deltaText)

        // Intelligence (non-damage, rate = 0.01): 125 * (1 + 50*0.01) / (1 + 25*0.01) = 125 * 1.5 / 1.25 = 150 -> gain +25
        val maxInt = EquipmentStatScaler.formatStat(
            entry = soulboundDetail.statGroups[0].entries[0],
            detail = soulboundDetail,
            mode = EquipStatDisplayMode.MAX_POTENCY,
            groupTitle = "Primary Attributes",
        )
        assertEquals("+125.0", maxInt.primaryText)
        assertEquals("+25", maxInt.deltaText)

        // HP Bonus is charm-exclusive and must NOT be scaled in MAX_POTENCY mode
        val maxHp = EquipmentStatScaler.formatStat(
            entry = soulboundDetail.combatStats[1],
            detail = soulboundDetail,
            mode = EquipStatDisplayMode.MAX_POTENCY,
        )
        assertNull(maxHp.deltaText)
        assertEquals("+200", maxHp.primaryText)

        // Soulbound items cannot use Lv.500 scaling
        assertFalse(EquipmentStatScaler.canScaleToLevel500(soulboundDetail))
    }

    @Test
    fun equipmentStatScaler_computesPeerlessPercentAndLevel500Scaling() {
        val tradeableDetail = EquipmentDetail(
            name = "Peerless Arctic Wakizashi of Slaughter",
            quality = EquipmentQuality.PEERLESS,
            category = "One-handed Weapon",
            levelOrTier = "Level 250",
            tradeStatus = "Tradeable",
            combatStats = listOf(
                EquipStatEntry(label = "Attack Damage", value = "+700.0", baseRoll = "Base: 200"),
                EquipStatEntry(label = "Attack Accuracy", value = "+15.0%", baseRoll = "Base: 185"),
            ),
            statGroups = listOf(
                EquipStatGroup(
                    title = "Primary Attributes",
                    entries = listOf(
                        EquipStatEntry(label = "Strength", value = "+30.0", baseRoll = "Base: 200"),
                    ),
                ),
            ),
        )

        // Peerless range [200, 200] uses fallback span 30: Base 200 -> 100%, Base 185 -> 50%
        assertEquals(83.3, EquipmentStatScaler.computeAverageRollPercent(tradeableDetail)!!, 0.01)
        assertTrue(EquipmentStatScaler.canScaleToLevel500(tradeableDetail))

        // Attack Damage at Lv.250 -> Lv.500: factor = (1 + 5) / (1 + 2.5) = 6 / 3.5 -> 700 * 6 / 3.5 = 1200.0
        val lv500Dmg = EquipmentStatScaler.formatStat(
            entry = tradeableDetail.combatStats[0],
            detail = tradeableDetail,
            mode = EquipStatDisplayMode.LEVEL_500,
        )
        assertEquals("+700.0", lv500Dmg.primaryText)
        assertEquals(" → +1200.0", lv500Dmg.deltaText)

        // Strength at Lv.250 -> Lv.500: factor = (1 + 1) / (1 + 0.5) = 2 / 1.5 -> 30 * 2 / 1.5 = 40.0
        val lv500Str = EquipmentStatScaler.formatStat(
            entry = tradeableDetail.statGroups[0].entries[0],
            detail = tradeableDetail,
            mode = EquipStatDisplayMode.LEVEL_500,
            groupTitle = "Primary Attributes",
        )
        assertEquals("+30.0", lv500Str.primaryText)
        assertEquals(" → +40.0", lv500Str.deltaText)
    }
}

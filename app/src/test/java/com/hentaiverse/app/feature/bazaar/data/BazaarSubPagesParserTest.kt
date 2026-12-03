package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.InventoryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BazaarSubPagesParserTest {

    private val charParser = CharacterSubPagesParser()
    private val bazaarParser = BazaarSubPagesParser()

    // ─── Character Inventory (step_4.json) ────────────────────────────────────

    @Test
    fun `parses inventory items categories and battle slots from real ss=it HTML`() {
        val html = """
            <div id="item_outer">
              <div id="item_left">
                <div id="inv_item" class="cspp">
                  <table class="nosel itemlist"><tbody>
                    <tr><td><div id="item_11191" onclick="itemselector.set_item(11191);common.text_select(this)">Health Draught</div></td><td>34039</td></tr>
                    <tr><td><div id="item_12401" onclick="itemselector.set_item(12401);common.text_select(this)">Infusion of Storms</div></td><td>752</td></tr>
                    <tr><td><div id="item_13199" onclick="itemselector.set_item(13199);common.text_select(this)">Scroll of the Avatar</div></td><td>1,064</td></tr>
                    <tr><td><div id="item_60001" onclick="itemselector.set_item(60001)">Crystal of Vigor</div></td><td>278,210</td></tr>
                    <tr><td><div id="item_20001" onclick="itemselector.set_item(20001)">Precursor Artifact</div></td><td>107</td></tr>
                  </tbody></table>
                </div>
              </div>
              <div id="item_right">
                <div id="item_slots">
                  <div>
                    <div class="sa"><div><div class="fc4 far fcb"><div>1</div></div></div><div onclick="itemselector.commit_slot(1)"><div id="item_11191">Health Draught</div></div></div>
                    <div class="sa"><div><div class="fc4 far fcb"><div>S1</div></div></div><div onclick="itemselector.commit_slot(101)"><div id="item_13199">Scroll of the Avatar</div></div></div>
                    <div class="sa sd"><div><div class="fc4 far fcb"><div>S4</div></div></div><div onclick="itemselector.commit_slot(104)"><div id="item_0"></div></div></div>
                  </div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val page = charParser.parseInventory(html)
        assertTrue(page.isLoggedIn)
        assertEquals(5, page.items.size)
        assertEquals("11191", page.items[0].itemId)
        assertEquals("Health Draught", page.items[0].name)
        assertEquals(34039L, page.items[0].quantity)
        assertEquals(InventoryCategory.RESTORATIVES, page.items[0].category)
        assertEquals(InventoryCategory.INFUSIONS, page.items[1].category)
        assertEquals(InventoryCategory.SCROLLS, page.items[2].category)
        assertEquals(1064L, page.items[2].quantity)
        assertEquals(InventoryCategory.CRYSTALS, page.items[3].category)
        assertEquals(InventoryCategory.ARTIFACTS, page.items[4].category)

        assertEquals(3, page.battleSlots.size)
        assertEquals("1", page.battleSlots[0].slotLabel)
        assertEquals(1, page.battleSlots[0].slotId)
        assertEquals("Health Draught", page.battleSlots[0].itemName)
        assertEquals("S1", page.battleSlots[1].slotLabel)
        assertEquals(101, page.battleSlots[1].slotId)
        assertEquals("", page.battleSlots[2].itemName)
    }

    // ─── Character Abilities (step_12.json) ───────────────────────────────────

    @Test
    fun `parses ability slots points and upgradeable abilities from real ss=ab HTML`() {
        val html = """
            <div id="ability_outer">
              <div>Ability Points: 35 · Mastery Points: 1</div>
              <div id="ability_top">
                <div class="ability_slotbar">
                  <div>
                    <div id="slot_101" onclick="do_equip_slot(101)" onmouseover="overability(0, 'HP Tank','Increases your maximum HP. This adds 10% to your total HP per tier.','Requires &lt;strong&gt;Level 300&lt;/strong&gt; and &lt;strong&gt;5 Ability Points&lt;/strong&gt;&lt;div&gt;+100% Maximum Health&lt;/div&gt;','At Maximum')"></div>
                  </div>
                  <div>
                    <div id="slot_111" onclick="do_equip_slot(111)" onmouseover="overability(0, 'Better Health Pots','Improves the overall potency of common health restoratives.','Requires &lt;strong&gt;Level 400&lt;/strong&gt;','At Maximum')"></div>
                  </div>
                </div>
              </div>
              <div id="ability_bot">
                <div id="ab_201" onclick="do_unlock_ability(201)" onmouseover="overability(201, 'Ether Theft','Restores MP on hit.','Requires Level 200','Rank 2 / 5')"></div>
              </div>
            </div>
        """.trimIndent()

        val page = charParser.parseAbilities(html)
        assertTrue(page.isLoggedIn)
        assertEquals(35, page.abilityPoints)
        assertEquals(1, page.masteryPoints)
        assertEquals(2, page.slots.size)
        assertEquals("101", page.slots[0].slotId)
        assertEquals("Major", page.slots[0].group)
        assertEquals("HP Tank", page.slots[0].name)
        assertEquals("At Maximum", page.slots[0].statusText)
        assertEquals("Supportive", page.slots[1].group)

        assertEquals(1, page.abilities.size)
        assertEquals("201", page.abilities[0].id)
        assertEquals("Ether Theft", page.abilities[0].name)
        assertTrue(page.abilities[0].canUpgrade)
        assertFalse(page.abilities[0].isMaxed)
    }

    // ─── Character Training (step_14.json) ────────────────────────────────────

    @Test
    fun `parses training rows credits and train ids from real ss=tr HTML`() {
        val html = """
            <div id="train_outer">
              <table id="train_table"><tbody>
                <tr><th>Training</th><th>Effect</th><th>Credit Cost</th><th>Time</th><th colspan="3">Level</th></tr>
                <tr>
                  <td><div class="fc4 far fcb"><div>Adept Learner</div></div></td>
                  <td><div class="fc2 fal fcb"><div>+1% EXP Bonus</div></div></td>
                  <td><div class="fc4 fac fcb"><div>-</div></div></td>
                  <td><div class="fc4 fac fcb"><div>-</div></div></td>
                  <td><div class="fc4 far fcb"><div>300</div></div></td>
                  <td><div class="fc4 fac fcb"><div>/</div></div></td>
                  <td><div class="fc4 far fcb"><div>300</div></div></td>
                  <td><img src="/y/training/train_d.png"></td>
                </tr>
                <tr>
                  <td><div class="fc4 far fcb"><div>Assimilator</div></div></td>
                  <td><div class="fc2 fal fcb"><div>+10% Proficiency Experience</div></div></td>
                  <td><div class="fc4 fac fcb"><div>1,649,225</div></div></td>
                  <td><div class="fc4 fac fcb"><div>24 H</div></div></td>
                  <td><div class="fc4 far fcb"><div>12</div></div></td>
                  <td><div class="fc4 fac fcb"><div>/</div></div></td>
                  <td><div class="fc4 far fcb"><div>25</div></div></td>
                  <td><img src="/y/training/train.png" onclick="training.start_training(51)"></td>
                </tr>
                <tr>
                  <td><div class="fc4 far fcb"><div>Ability Boost</div></div></td>
                  <td><div class="fc2 fal fcb"><div>+1 Ability Point</div></div></td>
                  <td><div class="fc4 fac fcb"><div>61,026</div></div></td>
                  <td><div class="fc4 fac fcb"><div>2 H</div></div></td>
                  <td><div class="fc4 far fcb"><div>201</div></div></td>
                  <td><div class="fc4 fac fcb"><div>/</div></div></td>
                  <td><div class="fc4 far fcb"><div>500</div></div></td>
                  <td><img src="/y/training/train.png" onclick="training.start_training(80)"></td>
                </tr>
              </tbody></table>
            </div>
            <div id="networth">Credits: 50,487,496</div>
        """.trimIndent()

        val page = charParser.parseTraining(html)
        assertTrue(page.isLoggedIn)
        assertEquals("50,487,496", page.credits)
        assertNull(page.activeTraining)
        assertEquals(3, page.items.size)

        assertTrue(page.items[0].isMaxed)
        assertFalse(page.items[0].canTrain)
        assertNull(page.items[0].id)

        assertEquals("Assimilator", page.items[1].name)
        assertEquals("51", page.items[1].id)
        assertEquals("1,649,225", page.items[1].cost)
        assertEquals("24 H", page.items[1].duration)
        assertEquals(12, page.items[1].currentLevel)
        assertEquals(25, page.items[1].maxLevel)
        assertTrue(page.items[1].canTrain)

        assertEquals("80", page.items[2].id)
    }

    // ─── Character Settings (step_16.json) ────────────────────────────────────

    @Test
    fun `parses challenge levels titles checkboxes and preserves quickbar defaults from ss=se HTML`() {
        val html = """
            <div id="settings_outer"><form method="post">
              <div class="settings_block">
                <div>Challenge Level</div>
                <table id="settings_challenge"><tbody>
                  <tr><th>Challenge</th><th>EXP Mod</th></tr>
                  <tr><td>Normal</td><td>X1.0</td><td>Balanced Fun</td><td><label class="lr"><input type="radio" name="difflevel" value="1"><span></span></label></td></tr>
                  <tr><td>PFUDOR</td><td>X20.0</td><td>Smiles</td><td><label class="lr"><input type="radio" name="difflevel" value="7" checked="checked"><span></span></label></td></tr>
                </tbody></table>
              </div>
              <div class="settings_block">
                <div>Display Title</div>
                <table id="settings_title"><tbody>
                  <tr><th>Title</th><th>Effect</th></tr>
                  <tr><td>Level Default</td><td>See Below</td><td><label class="lr"><input type="radio" name="title_override" value="0" checked="checked"><span></span></label></td></tr>
                </tbody></table>
              </div>
              <div class="settings_block">
                <div>Equipment Sets</div>
                <p><label class="lc"><input type="checkbox" name="eqs_ability" value="1" checked="checked"> Use Separate Ability Set Assignments</label></p>
                <p><label class="lc"><input type="checkbox" name="eqs_item" value="1"> Use Separate Battle Item Assignments</label></p>
                <p><label class="lc"><input type="checkbox" name="eqs_skillbar" value="1"> Use Separate Skillbar Assignments</label></p>
              </div>
              <div class="settings_block">
                <div>Vital Bar Style</div>
                <p><label class="lr"><input type="radio" name="vitalstyle" value="0" checked="checked"> Standard</label></p>
                <p><label class="lr"><input type="radio" name="vitalstyle" value="1"> Utilitarian</label></p>
              </div>
              <div id="settings_quickbar">
                <select name="1"><option value="0">(Not Assigned)</option><option value="421" selected="selected">Absorb</option></select>
              </div>
            </form></div>
        """.trimIndent()

        val page = charParser.parseSettings(html)
        assertTrue(page.isLoggedIn)
        assertEquals(2, page.challengeLevels.size)
        assertEquals("7", page.challengeLevels.first { it.selected }.value)
        assertEquals("PFUDOR", page.challengeLevels.first { it.selected }.label)
        assertTrue(page.eqsAbility)
        assertFalse(page.eqsItem)
        assertEquals(2, page.vitalStyleOptions.size)
        assertEquals("0", page.vitalStyleOptions.first { it.selected }.value)
        assertEquals("421", page.rawFormDefaults["1"])
        assertEquals(1, page.preservedExtraFieldCount)
    }

    // ─── Bazaar Item Shop (step_20.json) ──────────────────────────────────────

    @Test
    fun `parses item shop store and inventory tables with token and prices from real ss=is HTML`() {
        val html = """
            <div id="filterbar">
              <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=is&amp;filter=all"><div class="cfbs">All</div></a>
              <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=is&amp;filter=re"><div class="cfb">Restoratives</div></a>
            </div>
            <div id="itshop_outer">
              <div id="item_pane" class="cspp">
                <table class="nosel itemlist"><tbody>
                  <tr><td><div id="item_11191" onclick="itemshop.set_item('item_pane',11191,34039,1);common.text_select(this)">Health Draught</div></td><td>34039</td></tr>
                  <tr><td><div id="item_11199" onclick="itemshop.set_item('item_pane',11199,1989,20);common.text_select(this)">Health Elixir</div></td><td>1989</td></tr>
                </tbody></table>
              </div>
              <div id="shop_pane" class="cspp">
                <table class="nosel itemlist"><tbody>
                  <tr><td><div id="item_11191" onclick="itemshop.set_item('shop_pane',11191,99999,23);common.text_select(this)">Health Draught</div></td></tr>
                  <tr><td><div id="item_11199" onclick="itemshop.set_item('shop_pane',11199,99999,450);common.text_select(this)">Health Elixir</div></td></tr>
                </tbody></table>
              </div>
            </div>
            <form id="shopform" action="" method="post">
              <input type="hidden" name="storetoken" value="tok_abc123">
            </form>
            <div id="networth">Credits: 50,487,496</div>
        """.trimIndent()

        val page = bazaarParser.parseItemShop(html)
        assertTrue(page.isLoggedIn)
        assertEquals("50,487,496", page.credits)
        assertEquals("tok_abc123", page.storeToken)
        assertEquals("all", page.activeFilter)

        assertEquals(2, page.yourInventory.size)
        assertEquals("11191", page.yourInventory[0].itemId)
        assertEquals(34039L, page.yourInventory[0].quantity)
        assertEquals(1L, page.yourInventory[0].price)
        assertFalse(page.yourInventory[0].isStoreItem)

        assertEquals(2, page.storeInventory.size)
        assertEquals(23L, page.storeInventory[0].price)
        assertEquals(450L, page.storeInventory[1].price)
        assertTrue(page.storeInventory[0].isStoreItem)
    }

    // ─── Bazaar Shrine (step_22.json) ─────────────────────────────────────────

    @Test
    fun `parses shrine offerings and reward equipment from real ss=ss HTML`() {
        val html = """
            <div id="shrine_outer">
              <div id="inv_item" class="cspp">
                <table class="nosel itemlist"><tbody>
                  <tr><td><div id="item_20001" onmouseover="common.show_itemr_box(10,-40,'inv_item',this,'right','Precursor Artifact','An advanced technological artifact.','Artifact')" onclick="snowflake.set_shrine_item(20001,107,1,'Precursor Artifact');common.text_select(this)">Precursor Artifact</div></td><td>107</td></tr>
                  <tr><td class="it"><div id="item_21221" onmouseover="common.show_itemr_box(10,-40,'inv_item',this,'right','Bunny Girl: Fluffy Ear Headband','Part of costume.','Artifact')" onclick="snowflake.set_shrine_item(21221,28,1,'Bunny Girl: Fluffy Ear Headband');common.text_select(this)">Bunny Girl: Fluffy Ear Headband</div></td><td>28</td></tr>
                </tbody></table>
              </div>
              <div id="shrine_right">
                <div id="shrine_info">Snowflake bestows upon you: Peerless Tempestuous Redwood Staff of Destruction!</div>
                <div id="shrine_offertext"></div>
              </div>
            </div>
        """.trimIndent()

        val page = bazaarParser.parseShrine(html)
        assertTrue(page.isLoggedIn)
        assertEquals(2, page.offerings.size)
        assertEquals("20001", page.offerings[0].itemId)
        assertEquals("Precursor Artifact", page.offerings[0].name)
        assertEquals(107L, page.offerings[0].ownedQuantity)
        assertEquals("Artifact", page.offerings[0].itemType)
        assertNotNull(page.rewardMessage)
        assertEquals("Peerless Tempestuous Redwood Staff of Destruction", page.rewardEquipmentName)
    }

    // ─── Bazaar MoogleMail (step_57.json & step_59.json) ──────────────────────

    @Test
    fun `parses mooglemail empty inbox message list and compose form from real ss=mm HTML`() {
        val emptyInboxHtml = """
            <div id="mmail_outer">
              <div id="filterbar">
                <a href="https://hentaiverse.org/?s=Bazaar&amp;ss=mm&amp;filter=inbox"><div class="cfbs">Inbox</div></a>
              </div>
              <table id="mmail_list"><tbody>
                <tr><th>From</th><th>Subject</th><th>Sent</th><th>Read</th></tr>
                <tr><td colspan="4" id="mmail_nnm"><div class="fc2 fac fcb"><div>No New Mail</div></div></td></tr>
              </tbody></table>
            </div>
        """.trimIndent()

        val emptyPage = bazaarParser.parseMoogleMailList(emptyInboxHtml)
        assertTrue(emptyPage.isLoggedIn)
        assertEquals("inbox", emptyPage.activeFilter)
        assertTrue(emptyPage.messages.isEmpty())
        assertEquals("No New Mail", emptyPage.emptyMessage)

        val composeHtml = """
            <form id="mailform" action="" method="post">
              <input type="hidden" name="mmtoken" value="mm_tok_99">
              <input type="text" name="message_to_name" value="Alice">
              <input type="text" name="message_subject" value="Hello">
              <textarea name="message_body">Test body</textarea>
            </form>
        """.trimIndent()

        val composePage = bazaarParser.parseMoogleMailCompose(composeHtml)
        assertTrue(composePage.isLoggedIn)
        assertEquals("mm_tok_99", composePage.mmToken)
        assertEquals("Alice", composePage.toName)
        assertEquals("Hello", composePage.subject)
        assertEquals("Test body", composePage.body)
    }

    // ─── Bazaar Lottery (step_61.json) ────────────────────────────────────────

    @Test
    fun `parses weapon lottery grand prize stats GP balance and timer from real ss=lt HTML`() {
        val html = """
            <form id="lotteryform" action="" method="post">
              <input type="hidden" name="posttoken" value="lot_tok_77">
              <input type="hidden" id="ticket_count" name="ticket_count" value="0">
            </form>
            <div id="leftpane">
              <div>Grand Prize for December 2nd:</div>
              <div id="lottery_eqname">Peerless Reinforced Kite Shield of the Turtle</div>
              <div id="lottery_eqstat"><div class="eq">
                <div class="eqt">Shield &nbsp; Tier 0 / 0 / 30 &nbsp; <span>Soulbound</span></div>
                <div class="eqr"><span>Condition: 100%</span> &nbsp; <span>Energy: N/A</span></div>
                <div class="eqc">Burden: 10.5 &nbsp; Interference: 10.5</div>
                <div class="ex">
                  <div><div>Physical Mitigation</div><div>+<span>3.96</span></div><div> %</div></div>
                  <div><div>Block</div><div>+<span>490.2</span></div></div>
                </div>
                <div class="ep ep3">
                  <div>Primary Attributes</div>
                  <div><div>Endurance</div><div>+<span>141.6</span></div></div>
                </div>
              </div></div>
              <div>
                <div>2nd Prize: 1 Golden Lottery Ticket</div>
                <div>3rd Prize: 1 Caffeinated Candy</div>
                <div>4th Prize: 4 Chaos Tokens</div>
                <div>5th Prize: 4 Chaos Tokens</div>
              </div>
            </div>
            <div id="rightpane">
              <div>You currently have 107,950,971 GP.</div>
              <div>Each ticket costs 1,000 GP.</div>
              <div>You hold 0 of 3,909 sold tickets.</div>
              <div>Stock: 0</div>
              <p>Today's drawing is in 19 hours and 56 minutes. Ticket sales will close up to ten minutes before this time.</p>
            </div>
            <div><img src="/y/shops/lottery_prev_a.png" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=lt&amp;lottery=4827'"></div>
        """.trimIndent()

        val page = bazaarParser.parseLottery(html, isWeapon = true)
        assertTrue(page.isLoggedIn)
        assertTrue(page.isWeapon)
        assertEquals("lot_tok_77", page.postToken)
        assertEquals("Peerless Reinforced Kite Shield of the Turtle", page.grandPrizeName)
        assertEquals(3, page.grandPrizeMeta.size)
        assertEquals(2, page.grandPrizeStats.size)
        assertEquals(4, page.secondaryPrizes.size)
        assertEquals("107,950,971", page.gpBalance)
        assertEquals(1000L, page.ticketCost)
        assertEquals(0L, page.ticketsHeld)
        assertEquals(3909L, page.totalTicketsSold)
        assertEquals(0, page.goldenTicketStock)
        assertTrue(page.drawTimerText.contains("19 hours and 56 minutes"))
        assertEquals("https://hentaiverse.org/?s=Bazaar&ss=lt&lottery=4827", page.prevLotteryUrl)
    }
}

package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BazaarMoogleMailParserTest {

    private val parser = BazaarSubPagesParser()

    @Test
    fun parseMoogleMailCompose_parsesAttachmentsFundsAndAttachables() {
        val html = """
            <html><body>
              <form id="mailform" method="post">
                <input type="hidden" name="mmtoken" value="tok123">
                <input type="text" name="message_to_name" value="BugLight">
                <input type="text" name="message_subject" value="Trade">
                <textarea name="message_body">hello</textarea>
              </form>
              <div id="mmail_right">
                <div id="mmail_attachinfo">
                  <div id="mmail_attachlist">
                    <div><div>1,000 Credits</div><div><img onclick="mooglemail.remove_attachment(1)"></div></div>
                    <div><div><div onmouseover="equips.set(317429347,'mmail_attachlist',340,250)">Legendary Onyx Shade Leggings of the Fleet</div></div><div><img onclick="mooglemail.remove_attachment(2)"></div></div>
                    <div><div><div id="item_11191">50x Health Draught</div></div><div><img onclick="mooglemail.remove_attachment(3)"></div></div>
                  </div>
                  <div id="mmail_currentcod">Requested Payment on Delivery: 25,000 credits</div>
                  <script>var dynjs_eqstore = {"317429347":{"t":"Legendary Onyx Shade Leggings of the Fleet","k":"1977d6a256"}};</script>
                </div>
                <div id="mmail_attachitem">
                  <table class="itemlist"><tbody>
                    <tr><td><div id="item_11195" onclick="mooglemail.set_mooglemail_item(11195,this)">Health Potion</div></td><td>12,394</td></tr>
                  </tbody></table>
                </div>
                <div id="mmail_attachequip">
                  <div class="equiplist">
                    <div class="eqp"><div onclick="mooglemail.set_mooglemail_item(316994681,this)">Legendary Charged Cotton Cap</div></div>
                    <div class="eqp"><div onclick="if(confirm('protected equipment')) mooglemail.set_mooglemail_item(316726168,this)">🛡️ Peerless Shocking Ebony Staff</div></div>
                  </div>
                </div>
                <div id="mmail_attachcredits">Current Funds: 1,393,259 Credits</div>
                <div id="mmail_attachhath">Current Funds: 284 Hath</div>
              </div>
            </body></html>
        """.trimIndent()

        val page = parser.parseMoogleMailCompose(html)

        assertEquals("tok123", page.mmToken)
        assertEquals("BugLight", page.toName)
        assertEquals("Trade", page.subject)
        assertEquals(1_393_259L, page.availableCredits)
        assertEquals(284L, page.availableHath)
        assertEquals(25_000L, page.currentCod)

        assertEquals(3, page.currentAttachments.size)
        assertEquals(MailAttachmentType.CREDITS, page.currentAttachments[0].type)
        assertEquals(1000L, page.currentAttachments[0].count)
        assertEquals(1, page.currentAttachments[0].removeIndex)

        assertEquals(MailAttachmentType.EQUIPMENT, page.currentAttachments[1].type)
        assertEquals("317429347", page.currentAttachments[1].equipId)
        assertEquals("1977d6a256", page.currentAttachments[1].equipKey)
        assertEquals(2, page.currentAttachments[1].removeIndex)

        assertEquals(MailAttachmentType.ITEM, page.currentAttachments[2].type)
        assertEquals(50L, page.currentAttachments[2].count)
        assertEquals("Health Draught", page.currentAttachments[2].name)

        assertEquals(1, page.attachableItems.size)
        assertEquals(12_394L, page.attachableItems[0].quantity)

        assertEquals(2, page.attachableEquips.size)
        assertFalse(page.attachableEquips[0].isProtected)
        assertTrue(page.attachableEquips[1].isProtected)
    }

    @Test
    fun parseMoogleMailDetail_parsesClaimedHistoryAndCoD() {
        val html = """
            <html><body>
              <form id="mailform" method="post">
                <input type="hidden" name="mmtoken" value="tok999">
                <div id="mmail_left">
                  <table><tbody>
                    <tr><td>To:</td><td><input type="text" value="PlayerA"></td></tr>
                    <tr><td>From:</td><td><input type="text" value="PlayerB"></td></tr>
                    <tr><td>Subject:</td><td><input type="text" value="Auction #215"></td></tr>
                  </tbody></table>
                  <textarea readonly="readonly">Thanks!

CoD Paid: 50,000 Credits

Removed attachment: 100x Health Potion
Removed attachment: 10 Hath
Removed attachment: Peerless Shocking Ebony Staff of Focus</textarea>
                </div>
              </form>
            </body></html>
        """.trimIndent()

        val detail = parser.parseMoogleMailDetail(html)

        assertEquals("PlayerA", detail.to)
        assertEquals("PlayerB", detail.from)
        assertEquals("Auction #215", detail.subject)
        assertEquals(50_000L, detail.codAmount)
        assertEquals(3, detail.attachments.size)
        assertTrue(detail.attachments.all { it.isRemovedHistory })

        assertEquals(MailAttachmentType.ITEM, detail.attachments[0].type)
        assertEquals(100L, detail.attachments[0].count)
        assertEquals("Health Potion", detail.attachments[0].name)

        assertEquals(MailAttachmentType.HATH, detail.attachments[1].type)
        assertEquals(10L, detail.attachments[1].count)

        assertEquals(MailAttachmentType.EQUIPMENT, detail.attachments[2].type)
        assertEquals("Peerless Shocking Ebony Staff of Focus", detail.attachments[2].name)
    }
}

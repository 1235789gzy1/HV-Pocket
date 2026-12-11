package com.hentaiverse.app.feature.character.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HathPerksParserTest {

    private val parser = HathPerksParser()

    @Test
    fun parsesBalanceObtainedAndPurchasablePerks() {
        val html = """
            <html><body>
            <p>You currently have 1,250 Hath.</p>
            <p class="br">Vigorous Vitality Activated!</p>
            <table>
                <tr><th>Name</th><th>Description</th><th>Status</th></tr>
                <tr>
                    <td>Ads-Be-Gone</td>
                    <td>Makes ads be gone. Free with a $20 donation.</td>
                    <td>Obtained</td>
                </tr>
                <tr>
                    <td>Vigorous Vitality</td>
                    <td>Increases your base health by 10%.</td>
                    <td>Obtained</td>
                </tr>
                <tr>
                    <td>Dæmon Duality I</td>
                    <td>Increases attack damage and magic damage by 10%.</td>
                    <td>
                        <form method="post" action="https://e-hentai.org/hathperks.php">
                            <input type="hidden" name="perk" value="hv_dd1" />
                            <input type="submit" name="buy" value="500 Hath" />
                        </form>
                    </td>
                </tr>
            </table>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html)
        assertTrue(page.isLoggedIn)
        assertEquals("1,250", page.availableHath)
        assertEquals(1250L, page.availableHathNumeric)
        assertEquals(3, page.perks.size)

        val ads = page.perks[0]
        assertEquals(HathPerkScope.GALLERY, ads.scope)
        assertTrue(ads.isObtained)
        assertEquals("Free with a \$20 donation.", ads.donationHintEn)
        assertEquals("广告不见了", HathPerksDictZh.translateName(ads.nameEn, "zh"))
        assertEquals("捐赠 \$20 免费解锁", HathPerksDictZh.translateDonationHint(ads.donationHintEn, "zh"))

        val dd1 = page.perks[2]
        assertEquals(HathPerkScope.HENTAIVERSE, dd1.scope)
        assertFalse(dd1.isObtained)
        assertEquals(500L, dd1.costHath)
        assertNotNull(dd1.purchaseForm)
        assertEquals("hv_dd1", dd1.purchaseForm!!.params["perk"])
        assertEquals("双重守护精灵 I", HathPerksDictZh.translateName(dd1.nameEn, "zh"))
        assertEquals("提升攻击伤害和魔法伤害各 10%。", HathPerksDictZh.translateDescription(dd1.nameEn, dd1.descriptionEn, "zh"))
        assertEquals("生机勃勃 已激活！", HathPerksDictZh.translateServerMessage(page.serverMessage!!, "zh"))
    }
}

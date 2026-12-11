package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyExchangeParserTest {

    private val parser = CurrencyExchangeParser()

    @Test
    fun parseHathExchange_extractsBalancesFormsOrderBookAndActiveOrders() {
        val html = """
            <html><body>
              <div>Available: 1,250,000 Credits</div>
              <div>Available: 42 Hath</div>
              <div>Last: 18,500 C · 24h Avg: 18,200 C · High: 19,000 C · Low: 17,800 C · Vol: 1,500</div>
              <form action="https://e-hentai.org/exchange.php?t=hath" method="post">
                <input type="hidden" name="token" value="abc123" />
                <input type="text" name="bid_count" value="" />
                <input type="text" name="bid_price" value="" />
                <input type="submit" name="bid" value="Place Buy Order" />
              </form>
              <form action="https://e-hentai.org/exchange.php?t=hath" method="post">
                <input type="hidden" name="token" value="def456" />
                <input type="text" name="ask_count" value="" />
                <input type="text" name="ask_price" value="" />
                <input type="submit" name="ask" value="Place Sell Order" />
              </form>
              <h3>Lowest Asks</h3>
              <table class="g">
                <tr><th>Count</th><th>Ask Price</th></tr>
                <tr><td>10</td><td>18,600 C</td></tr>
                <tr><td>25</td><td>18,800 C</td></tr>
              </table>
              <h3>Highest Bids</h3>
              <table class="g">
                <tr><th>Count</th><th>Bid Price</th></tr>
                <tr><td>15</td><td>18,400 C</td></tr>
              </table>
              <table>
                <tr>
                  <td>Buy</td><td>5</td><td>18,100 C</td>
                  <td><form action="/exchange.php?t=hath" method="post"><input type="hidden" name="cancel_order" value="9981" /><input type="submit" value="Cancel" /></form></td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html, ExchangeMarketType.HATH)
        assertTrue(page.isLoggedIn)
        assertEquals("1,250,000", page.availableCredits)
        assertEquals("42 Hath", page.availableAsset)
        assertNotNull(page.buyForm)
        assertEquals("abc123", page.buyForm!!.hiddenInputs["token"])
        assertEquals("bid_count", page.buyForm!!.countFieldName)
        assertEquals("bid_price", page.buyForm!!.priceFieldName)
        assertNotNull(page.sellForm)
        assertEquals("ask_count", page.sellForm!!.countFieldName)
        assertEquals(2, page.sellOrderBook.size)
        assertEquals(18600L, page.sellOrderBook.first().numericPrice)
        assertEquals(1, page.buyOrderBook.size)
        assertEquals(18400L, page.buyOrderBook.first().numericPrice)
        assertEquals(1, page.myOrders.size)
        assertEquals("9981", page.myOrders.first().cancelParams["cancel_order"])
    }

    @Test
    fun parsesThreeColumnOrderBookWithAtSeparator() {
        val html = """
            <html><body>
            <div>Available: 150,000 Credits | Available: 12 Hath</div>
            <h3>Ask Orders</h3>
            <table>
                <tr><th>Count</th><th></th><th>Price</th></tr>
                <tr><td>6 Hath</td><td>@</td><td>68,500 Credits</td></tr>
                <tr><td>20 Hath</td><td>@</td><td>69,000 C</td></tr>
            </table>
            <h3>Bid Orders</h3>
            <table>
                <tr><th>Count</th><th></th><th>Price</th></tr>
                <tr><td>15 Hath</td><td>@</td><td>67,000 Credits</td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html, ExchangeMarketType.HATH)
        assertEquals(150_000L, page.availableCreditsNumeric)
        assertEquals(12L, page.availableAssetNumeric)
        assertEquals(2, page.sellOrderBook.size)
        assertEquals("6", page.sellOrderBook[0].count)
        assertEquals(6L, page.sellOrderBook[0].numericCount)
        assertEquals("68,500 C", page.sellOrderBook[0].price)
        assertEquals(68_500L, page.sellOrderBook[0].numericPrice)
        assertEquals(1, page.buyOrderBook.size)
        assertEquals("15", page.buyOrderBook[0].count)
        assertEquals(15L, page.buyOrderBook[0].numericCount)
        assertEquals(67_000L, page.buyOrderBook[0].numericPrice)
    }
}

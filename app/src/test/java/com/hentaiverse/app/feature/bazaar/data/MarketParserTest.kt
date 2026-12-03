package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketParserTest {

    private val parser = MarketParser()

    @Test
    fun parseBrowsePage_extractsBalancesTransferFormAndItems() {
        val html = """
            <div id="market_outer">
                <div id="market_left">
                    <div id="market_xfer">
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=50487496">
                            <div><div class="fc2 fac fcb"><div>Account Balance</div></div></div>
                            <div>50,487,496 C</div>
                        </div>
                        <form method="post" action="">
                            <div><input name="account_withdraw" type="submit" value="▲ Withdraw ▲"></div>
                            <div><input type="hidden" name="marketoken" value="tok_abc123"><input id="account_amount" name="account_amount" type="text" value="0" size="9" maxlength="9"> C</div>
                            <div><input name="account_deposit" type="submit" value="▼   Deposit   ▼"></div>
                        </form>
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=5388043">
                            <div><div class="fc2 fac fcb"><div>Market Balance</div></div></div>
                            <div>5,388,043 C</div>
                        </div>
                    </div>
                </div>
                <div id="market_right">
                    <div id="market_itemlist">
                        <table>
                            <tbody>
                                <tr><th></th><th>Your Stock</th><th>Market Bid</th><th>Market Ask</th><th>Market Stock</th></tr>
                                <tr onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11191'">
                                    <td>Health Draught</td>
                                    <td>34039</td>
                                    <td>1.03 C</td>
                                    <td>1.04 C</td>
                                    <td>5284300</td>
                                </tr>
                                <tr onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11195'">
                                    <td>Health Potion</td>
                                    <td>15683</td>
                                    <td>3.3 C</td>
                                    <td>3.82 C</td>
                                    <td>1473600</td>
                                </tr>
                                <tr onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11199'">
                                    <td>Health Elixir</td>
                                    <td>1989</td>
                                    <td>57 C</td>
                                    <td>60 C</td>
                                    <td>151155</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        """.trimIndent()

        val page = parser.parseBrowsePage(html, filterCode = "co")
        assertTrue(page.isLoggedIn)
        assertEquals(50_487_496L, page.balances.accountBalance)
        assertEquals(5_388_043L, page.balances.marketBalance)
        assertNotNull(page.balances.transferForm)
        assertEquals("tok_abc123", page.balances.transferForm!!.marketToken)
        assertEquals("account_withdraw", page.balances.transferForm!!.withdrawButton.name)
        assertEquals("account_deposit", page.balances.transferForm!!.depositButton.name)

        assertEquals(3, page.items.size)
        val first = page.items[0]
        assertEquals("11191", first.itemId)
        assertEquals("Health Draught", first.name)
        assertEquals("co", first.filterCode)
        assertEquals(34_039L, first.yourStock)
        assertEquals(1.03, first.marketBid, 0.0001)
        assertEquals(1.04, first.marketAsk, 0.0001)
        assertEquals(5_284_300L, first.marketStock)

        val third = page.items[2]
        assertEquals("11199", third.itemId)
        assertEquals(57.0, third.marketBid, 0.0001)
        assertEquals(60.0, third.marketAsk, 0.0001)
    }

    @Test
    fun parseItemDetailPage_extractsOrderBookFormsAndBatchSize() {
        val html = """
            <div id="market_outer">
                <div id="market_left">
                    <div id="market_xfer">
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=50487496">
                            <div><div class="fc2 fac fcb"><div>Account Balance</div></div></div>
                            <div>50,487,496 C</div>
                        </div>
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=5388043">
                            <div><div class="fc2 fac fcb"><div>Market Balance</div></div></div>
                            <div>5,388,043 C</div>
                        </div>
                    </div>
                </div>
                <div id="market_right">
                    <div id="market_itempage">
                        <div id="market_itemheader">
                            <div><a href="https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=19131">◀</a></div>
                            <div><a href="https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11191">Health Draught</a></div>
                            <div><a href="https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11195">▶</a></div>
                        </div>
                        <div id="market_iteminfo">You have <span>34039</span> available to sell. This item is traded in batches of <span>100</span>; all prices are per batch. Min price is <span>10 C</span> for market orders. Can always be bought for <span>2,500 C</span>.</div>
                        <div id="market_itembody">
                            <div id="market_itemsell">
                                <div>
                                    <form method="post" action="">
                                        <input type="hidden" name="marketoken" value="sell_tok">
                                        <table class="market_placeorder">
                                            <tbody>
                                                <tr>
                                                    <td>Count: </td>
                                                    <td><input type="number" id="sellorder_batchcount" name="sellorder_batchcount" min="0" max="340" value="5"></td>
                                                    <td>x100</td>
                                                </tr>
                                                <tr>
                                                    <td>Price: </td>
                                                    <td><input type="text" id="sellorder_batchprice" name="sellorder_batchprice" value="105"></td>
                                                    <td>C</td>
                                                </tr>
                                                <tr>
                                                    <td colspan="3" id="sell_order_stock_field">Stock: <span>34039</span></td>
                                                </tr>
                                                <tr>
                                                    <td colspan="3"><input type="submit" name="sellorder_submit" value="Update Sell Order"><input type="submit" name="sellorder_cancel" value="Cancel Sell Order"></td>
                                                </tr>
                                            </tbody>
                                        </table>
                                    </form>
                                </div>
                                <div class="market_itemorders">
                                    <table>
                                        <tbody>
                                            <tr><th>Count</th><th>Price</th><th>Total</th></tr>
                                            <tr onclick="autofill_from_sell_order(104,104,673)">
                                                <td>673<span>00</span></td>
                                                <td>104 C</td>
                                                <td>69,992 C</td>
                                            </tr>
                                            <tr onclick="autofill_from_sell_order(106,106,1035)">
                                                <td>362<span>00</span></td>
                                                <td>106 C</td>
                                                <td>38,372 C</td>
                                            </tr>
                                        </tbody>
                                    </table>
                                </div>
                            </div>
                            <div id="market_itembuy">
                                <div>
                                    <form method="post" action="">
                                        <input type="hidden" name="marketoken" value="buy_tok">
                                        <table class="market_placeorder">
                                            <tbody>
                                                <tr>
                                                    <td>Count: </td>
                                                    <td><input type="number" id="buyorder_batchcount" name="buyorder_batchcount" min="0" max="99999999" value="0"></td>
                                                    <td>x100</td>
                                                </tr>
                                                <tr>
                                                    <td>Price: </td>
                                                    <td><input type="text" id="buyorder_batchprice" name="buyorder_batchprice" value="0"></td>
                                                    <td>C</td>
                                                </tr>
                                                <tr>
                                                    <td colspan="3"><input type="submit" name="buyorder_submit" value="Place Buy Order"></td>
                                                </tr>
                                            </tbody>
                                        </table>
                                    </form>
                                </div>
                                <div class="market_itemorders">
                                    <table>
                                        <tbody>
                                            <tr><th>Count</th><th>Price</th><th>Total</th></tr>
                                            <tr onclick="autofill_from_buy_order(103,103,200)">
                                                <td>200<span>00</span></td>
                                                <td>103 C</td>
                                                <td>20,600 C</td>
                                            </tr>
                                        </tbody>
                                    </table>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        """.trimIndent()

        val detail = parser.parseItemDetailPage(html, fallbackItemId = "11191", fallbackFilterCode = "co")
        assertTrue(detail.isLoggedIn)
        assertEquals("11191", detail.itemId)
        assertEquals("Health Draught", detail.itemName)
        assertEquals("19131", detail.prevItemId)
        assertEquals("11195", detail.nextItemId)
        assertEquals(34_039L, detail.yourStock)
        assertEquals(100, detail.batchSize)

        assertEquals(2, detail.sellOrders.size)
        assertEquals(67_300L, detail.sellOrders[0].quantity)
        assertEquals(104.0, detail.sellOrders[0].pricePerBatch, 0.0001)
        assertEquals(69_992L, detail.sellOrders[0].totalCredits)
        assertEquals(104L, detail.sellOrders[0].autofillPrice)
        assertEquals(673L, detail.sellOrders[0].autofillBatches)

        assertEquals(1, detail.buyOrders.size)
        assertEquals(20_000L, detail.buyOrders[0].quantity)
        assertEquals(103.0, detail.buyOrders[0].pricePerBatch, 0.0001)

        val sellForm = detail.sellForm
        assertNotNull(sellForm)
        assertEquals("sell_tok", sellForm!!.marketToken)
        assertEquals(5L, sellForm.currentBatchCount)
        assertEquals(105L, sellForm.currentBatchPrice)
        assertEquals("sellorder_submit", sellForm.primarySubmitButton?.name)
        assertEquals("sellorder_cancel", sellForm.cancelButton?.name)

        val buyForm = detail.buyForm
        assertNotNull(buyForm)
        assertEquals("buy_tok", buyForm!!.marketToken)
        assertEquals("buyorder_submit", buyForm.primarySubmitButton?.name)
        assertNull(buyForm.cancelButton)
    }

    @Test
    fun parseOrdersPage_handlesEmptyStateFromLiveCapture() {
        val html = """
            <div id="market_outer">
                <div id="market_left">
                    <div id="market_xfer">
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=50487496">
                            <div><div><div>Account Balance</div></div></div>
                            <div>50,487,496 C</div>
                        </div>
                        <div class="credit_balance" onclick="document.getElementById('account_amount').value=5388043">
                            <div><div><div>Market Balance</div></div></div>
                            <div>5,388,043 C</div>
                        </div>
                    </div>
                </div>
                <div id="market_right">
                    <div id="market_itemlist"><p>There are no orders for this type of item</p></div>
                </div>
            </div>
        """.trimIndent()

        val page = parser.parseOrdersPage(html, isBuyOrders = true, filterCode = "co")
        assertTrue(page.isLoggedIn)
        assertTrue(page.orders.isEmpty())
        assertEquals("There are no orders for this type of item", page.emptyMessage)
    }

    @Test
    fun parseOrdersPage_detectsOutbidAndCancelForm() {
        val html = """
            <div id="market_outer">
                <div id="market_right">
                    <div id="market_itemlist">
                        <table>
                            <tbody>
                                <tr><th></th><th>Your Stock</th><th>Order Count</th><th>Your Bid</th><th>Market Bid</th><th>Market Ask</th></tr>
                                <tr onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11191'">
                                    <td>Health Draught</td>
                                    <td>34039</td>
                                    <td>1000</td>
                                    <td>1.01 C</td>
                                    <td>1.03 C</td>
                                    <td>1.04 C</td>
                                </tr>
                                <tr onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=mk&amp;screen=browseitems&amp;filter=co&amp;itemid=11195'">
                                    <td>Health Potion</td>
                                    <td>15683</td>
                                    <td>500</td>
                                    <td>3.3 C</td>
                                    <td>3.3 C</td>
                                    <td>3.82 C</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        """.trimIndent()

        val page = parser.parseOrdersPage(html, isBuyOrders = true, filterCode = "co")
        assertEquals(2, page.orders.size)
        assertTrue(page.orders[0].isOutbid)
        assertEquals("11191", page.orders[0].itemId)
        assertFalse(page.orders[1].isOutbid)
        assertEquals("3.3 C", page.orders[1].myPrice)
    }

    @Test
    fun parseLogPage_extractsTableRows() {
        val html = """
            <div id="market_outer">
                <div id="market_right">
                    <div id="market_itemlist">
                        <table>
                            <tbody>
                                <tr><th>Date</th><th>Action</th><th>Amount</th></tr>
                                <tr><td>2026-12-01 12:00</td><td>Deposit</td><td>1,000,000 C</td></tr>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        """.trimIndent()

        val page = parser.parseLogPage(html, isTradeLog = false)
        assertTrue(page.isLoggedIn)
        assertEquals(listOf("Date", "Action", "Amount"), page.headers)
        assertEquals(1, page.entries.size)
        assertEquals("Deposit", page.entries[0].columns[1])
    }

    @Test
    fun parseBrowsePage_marksNotLoggedInWhenMarketOuterMissing() {
        val page = parser.parseBrowsePage("<html><body><p>Please log in</p></body></html>")
        assertFalse(page.isLoggedIn)
        assertTrue(page.items.isEmpty())
    }
}

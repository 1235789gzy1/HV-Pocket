package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class LotteryTrackerAndParserTest {

    @Test
    fun lotterySchedule_weaponAndArmorDrawsDifferBy12HoursUtc() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 20, 6, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis
        val weaponDraw = LotterySchedule.nextDrawEpochMs(isWeapon = true, nowMs = nowMs)
        val armorDraw = LotterySchedule.nextDrawEpochMs(isWeapon = false, nowMs = nowMs)

        // At 06:30 UTC: armor draws in 5h30m (12:00 UTC), weapon draws in 17h30m (next day 00:00 UTC)
        assertEquals("05:30:00", LotterySchedule.formatCountdown(armorDraw - nowMs))
        assertEquals("17:30:00", LotterySchedule.formatCountdown(weaponDraw - nowMs))
        assertEquals(12 * 3600 * 1000L, weaponDraw - armorDraw)
    }

    @Test
    fun parseLottery_extractsLotteryIdGoldenStateAndWinners() {
        val html = """
            <html><body>
            <form id="lotteryform" action="https://hentaiverse.org/?s=Bazaar&amp;ss=lt&amp;lottery=4817" method="post">
                <input type="hidden" name="posttoken" value="tok123">
            </form>
            <div id="leftpane">
                <div>Grand Prize for November 21st:</div>
                <div id="lottery_eqname">Peerless Mithril Kite Shield of the Barrier</div>
                <div>
                    <div>Equip Winner: Alice</div>
                    <div>Core Winner: Bob</div>
                    <div>2nd Prize: 2 Golden Lottery Tickets</div>
                    <div>Winner: Charlie</div>
                    <div>3rd Prize: 9 Caffeinated Candies</div>
                    <div>Winner: Dave</div>
                </div>
            </div>
            <div id="rightpane">
                <div>You currently have 500,000 GP.</div>
                <div>Each ticket costs 1,000 GP.</div>
                <div>You hold 10 of 80,199 sold tickets.</div>
                <div><img src="lottery_golden_d.png"></div>
                <div>Stock: 2</div>
                <p>Today's ticket sale is closed.</p>
            </div>
            </body></html>
        """.trimIndent()

        val page = BazaarSubPagesParser().parseLottery(html, isWeapon = true)
        assertEquals(4817, page.lotteryId)
        assertTrue(page.isDrawn)
        assertFalse(page.canBuyTickets)
        assertFalse(page.canUseGoldenTicket)
        assertEquals("Alice", page.equipWinner)
        assertEquals("Bob", page.coreWinner)
        assertEquals("Charlie", page.secondaryWinners["2nd Prize"])
        assertEquals("Dave", page.secondaryWinners["3rd Prize"])

        val grandEquip = evaluateLotteryOutcome(page, "Alice")
        assertTrue(grandEquip is LotteryOutcome.GrandPrizeEquip)
        assertTrue(
            LotteryBetTracker.formatOutcomeText(true, grandEquip, page.grandPrizeName, "zh")
                .contains("中头奖"),
        )

        val consolation = evaluateLotteryOutcome(page, "Charlie")
        assertTrue(consolation is LotteryOutcome.ConsolationPrize)
        val consolationText = LotteryBetTracker.formatOutcomeText(true, consolation, page.grandPrizeName, "zh")
        assertTrue(consolationText.contains("二等奖"))
        assertTrue(consolationText.contains("黄金彩票券"))

        val notWon = evaluateLotteryOutcome(page, "SomeoneElse")
        assertEquals(LotteryOutcome.NotWon, notWon)
        assertTrue(
            LotteryBetTracker.formatOutcomeText(true, notWon, page.grandPrizeName, "zh")
                .contains("未中奖"),
        )
    }
}

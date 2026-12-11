package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.feature.bazaar.presentation.translateMarketLogCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class HomeCacheStoreTest {

    @Test
    fun weaponLottery_skipsRefreshWithinSameUtcDay() {
        val fetched = Instant.parse("2026-12-10T01:30:00Z").toEpochMilli()
        val nowSameDay = Instant.parse("2026-12-10T23:59:00Z").toEpochMilli()
        val nowNextDay = Instant.parse("2026-12-11T00:01:00Z").toEpochMilli()

        assertFalse(HomeCacheStore.shouldRefreshLottery(fetched, nowSameDay, isWeapon = true))
        assertTrue(HomeCacheStore.shouldRefreshLottery(fetched, nowNextDay, isWeapon = true))
    }

    @Test
    fun armorLottery_refreshesAcrossUtcNoonBoundary() {
        val fetchedBeforeNoon = Instant.parse("2026-12-10T11:30:00Z").toEpochMilli()
        val nowBeforeNoon = Instant.parse("2026-12-10T11:59:00Z").toEpochMilli()
        val nowAfterNoon = Instant.parse("2026-12-10T12:01:00Z").toEpochMilli()
        val fetchedAfterNoon = Instant.parse("2026-12-10T12:05:00Z").toEpochMilli()
        val nowNextMorning = Instant.parse("2026-12-11T11:50:00Z").toEpochMilli()

        assertFalse(HomeCacheStore.shouldRefreshLottery(fetchedBeforeNoon, nowBeforeNoon, isWeapon = false))
        assertTrue(HomeCacheStore.shouldRefreshLottery(fetchedBeforeNoon, nowAfterNoon, isWeapon = false))
        assertFalse(HomeCacheStore.shouldRefreshLottery(fetchedAfterNoon, nowNextMorning, isWeapon = false))
    }

    @Test
    fun marketLogCell_translatesAccountAndTradeEntries() {
        assertEquals(
            "从个人账户存款至市场账户",
            translateMarketLogCell("Info", "Deposit from credit balance", "zh"),
        )
        assertEquals(
            "提款至个人账户",
            translateMarketLogCell("Info", "Withdrawal to credit balance", "zh"),
        )
        assertEquals(
            "道具商店",
            translateMarketLogCell("Seller", "Itemshop", "zh"),
        )
        assertTrue(
            translateMarketLogCell("Info", "Purchased 10x Health Draught", "zh").startsWith("购买 10×"),
        )
        assertTrue(
            translateMarketLogCell("Info", "Sold 5x Health Draught", "zh").startsWith("出售 5×"),
        )
        assertTrue(
            translateMarketLogCell("Info", "Order 12345 (Health Draught)", "zh").contains("生命饮剂"),
        )
        assertTrue(
            translateMarketLogCell("Info", "Purchased Crystal Pack for 50,000 Credits", "zh").contains("水晶包"),
        )
        assertTrue(
            translateMarketLogCell("Info", "Refunded 10x Soul Fragments", "zh").contains("灵魂碎片"),
        )
    }
}

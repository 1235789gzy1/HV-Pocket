package com.hentaiverse.app.feature.bazaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShrineHistoryTest {

    @Test
    fun `isArtifactOrNonEquipOffering distinguishes artifacts and coupons from trophies`() {
        assertTrue(isArtifactOrNonEquipOffering("Precursor Artifact"))
        assertTrue(isArtifactOrNonEquipOffering("Shrine Fortune"))
        assertTrue(isArtifactOrNonEquipOffering("Festival Coupon"))
        assertTrue(isArtifactOrNonEquipOffering("Platinum Coupon"))
        assertTrue(isArtifactOrNonEquipOffering("Stocking Stuffers"))
        assertTrue(isArtifactOrNonEquipOffering("Tenbora's Box"))
        assertTrue(isArtifactOrNonEquipOffering("Bunny Girl: Fluffy Ear Headband"))

        assertFalse(isArtifactOrNonEquipOffering("Noodly Appendage"))
        assertFalse(isArtifactOrNonEquipOffering("ManBearPig Tail"))
        assertFalse(isArtifactOrNonEquipOffering("Unicorn Horn"))
        assertFalse(isArtifactOrNonEquipOffering("Bunny-Girl Costume"))
        assertFalse(isArtifactOrNonEquipOffering("Peerless Voucher"))
    }

    @Test
    fun `figurines are hidden by default filter rules`() {
        val defaultState = ShrineHistoryState()
        assertTrue(defaultState.filterEnabled)
        assertTrue(isShrineItemHidden("Twilight Sparkle Figurine", defaultState.hiddenItems, defaultState.unhiddenItems))
        assertTrue(isShrineItemHidden("Applejack Figurine", defaultState.hiddenItems, defaultState.unhiddenItems))
        assertFalse(isShrineItemHidden("Precursor Artifact", defaultState.hiddenItems, defaultState.unhiddenItems))
        assertFalse(isShrineItemHidden("Noodly Appendage", defaultState.hiddenItems, defaultState.unhiddenItems))

        // Explicit unhide override works even when "Figurine" pattern is still present
        assertFalse(
            isShrineItemHidden(
                "Twilight Sparkle Figurine",
                hiddenItems = defaultState.hiddenItems,
                unhiddenItems = setOf("Twilight Sparkle Figurine"),
            ),
        )
    }

    @Test
    fun `parseShrineReward classifies equipment qualities and bonus rewards`() {
        val peerlessDrop = parseShrineReward(
            rawMessage = "Snowflake has blessed you with an item! Peerless Oak Staff of Destruction Received 1x Silk Charm Pouch! Hit Space Bar to offer another item like this.",
            equipmentName = "Peerless Oak Staff of Destruction",
        )
        assertEquals("Peerless", peerlessDrop.equipmentQuality)
        assertEquals(listOf("Charm Pouch"), peerlessDrop.rewards)
        assertFalse(peerlessDrop.isInventoryFullError)

        val voucherWithEquip = parseShrineReward(
            rawMessage = "Snowflake has blessed you with an item! Exquisite Axe of Slaughter Received 1x Peerless Voucher!",
            equipmentName = "Exquisite Axe of Slaughter",
        )
        assertEquals("Exquisite", voucherWithEquip.equipmentQuality)
        assertTrue(voucherWithEquip.rewards.contains("Peerless Voucher"))
    }

    @Test
    fun `parseShrineReward classifies artifact material currency and attribute rewards`() {
        val crystalDrop = parseShrineReward(
            "Snowflake has blessed you with some of her power! Received 5000x Crystal of Lightning",
        )
        assertNull(crystalDrop.equipmentQuality)
        assertEquals(listOf("5000x Crystals"), crystalDrop.rewards)

        val pabDrop = parseShrineReward(
            "Snowflake has blessed you with some of her power! Agility was increased by 1",
        )
        assertNull(pabDrop.equipmentQuality)
        assertEquals(listOf("Primary Attributes Bonuses"), pabDrop.rewards)

        val hathAndElixir = parseShrineReward(
            "Received 2 Hath Received 3x Last Elixir Received Energy Drink",
        )
        assertEquals(listOf("Energy Drink", "2 Hath", "3x Last Elixir"), hathAndElixir.rewards)

        val collectibleDrop = parseShrineReward(
            "Received 2x High-Grade Metals Received 1x Binding of the Turtle",
        )
        assertEquals(listOf("2x High-Grade Materials", "Bindings"), collectibleDrop.rewards)

        val fullError = parseShrineReward("Your equipment inventory is full")
        assertTrue(fullError.isInventoryFullError)
    }

    @Test
    fun `formatShrineDropRate computes exact percentages`() {
        assertEquals("1.0%", formatShrineDropRate(2, 200))
        assertEquals("9.0%", formatShrineDropRate(18, 200))
        assertEquals("0.0%", formatShrineDropRate(0, 200))
        assertEquals("0.0%", formatShrineDropRate(1, 0))
    }

    @Test
    fun `mergeOfferingIntoSessions merges same item within 10min and splits on different item or timeout`() {
        val t0 = 1_700_000_000_000L
        var sessions = emptyList<ShrineSessionRecord>()

        // 1) Offer Precursor Artifact at t0
        sessions = mergeOfferingIntoSessions(
            sessions = sessions,
            itemName = "Precursor Artifact",
            parsedReward = parseShrineReward("Received 2 Hath"),
            nowMillis = t0,
            newSessionId = "s1",
        )
        // 2) Offer Precursor Artifact again 5 minutes later -> merges into s1
        sessions = mergeOfferingIntoSessions(
            sessions = sessions,
            itemName = "Precursor Artifact",
            parsedReward = parseShrineReward("Received 5000x Crystal of Flames"),
            nowMillis = t0 + 5 * 60 * 1000L,
            newSessionId = "s2",
        )
        assertEquals(1, sessions.size)
        assertEquals(2, sessions[0].offeredCount)
        assertEquals(mapOf("2 Hath" to 1, "5000x Crystals" to 1), sessions[0].rewards)

        // 3) Switch to Noodly Appendage 2 minutes later -> starts new session s3
        sessions = mergeOfferingIntoSessions(
            sessions = sessions,
            itemName = "Noodly Appendage",
            parsedReward = parseShrineReward("Peerless Wakizashi of Slaughter", "Peerless Wakizashi of Slaughter"),
            nowMillis = t0 + 7 * 60 * 1000L,
            newSessionId = "s3",
        )
        assertEquals(2, sessions.size)
        assertEquals("Noodly Appendage", sessions[0].itemName)
        assertEquals(1, sessions[0].offeredCount)
        assertEquals(mapOf("Peerless" to 1), sessions[0].equipmentByQuality)
        assertEquals("Precursor Artifact", sessions[1].itemName)

        // 4) Offer Noodly Appendage 15 minutes later (>10min window) -> starts new session s4
        sessions = mergeOfferingIntoSessions(
            sessions = sessions,
            itemName = "Noodly Appendage",
            parsedReward = parseShrineReward("Legendary Buckler of Warding", "Legendary Buckler of Warding"),
            nowMillis = t0 + 22 * 60 * 1000L,
            newSessionId = "s4",
        )
        assertEquals(3, sessions.size)
        assertEquals("s4", sessions[0].id)
        assertEquals(1, sessions[0].offeredCount)
        assertEquals(mapOf("Legendary" to 1), sessions[0].equipmentByQuality)
    }
}

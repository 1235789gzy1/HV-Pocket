package com.hentaiverse.app.feature.bazaar.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MonsterLabPersistedDataTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `旧礼物摘要保留计数与日期`() {
        val data = json.decodeFromString<MonsterLabPersistedData>(
            """{
                "lastPopupUtcDate":"2026-12-02",
                "lastPopupSummaryText":"2 只怪物共赠送了 13 件礼物",
                "monsterGiftTotals":{"monster":13}
            }""",
        )

        assertEquals(MonsterGiftPopupSummary(2, 13), data.latestPopupSummary)
        assertEquals("2026-12-02", data.lastPopupUtcDate)
        assertEquals(mapOf("monster" to 13), data.monsterGiftTotals)
    }

    @Test
    fun `新礼物摘要只存储计数`() {
        val data = MonsterLabPersistedData(popupSummary = MonsterGiftPopupSummary(3, 15))
        val encoded = json.encodeToString(data)
        val decoded = json.decodeFromString<MonsterLabPersistedData>(encoded)

        assertFalse(encoded.contains("lastPopupSummaryText"))
        assertEquals(MonsterGiftPopupSummary(3, 15), decoded.latestPopupSummary)
    }
}

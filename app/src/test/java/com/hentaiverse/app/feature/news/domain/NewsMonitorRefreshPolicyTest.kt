package com.hentaiverse.app.feature.news.domain

import com.hentaiverse.app.feature.news.data.EncounterRecord
import com.hentaiverse.app.feature.news.data.EncounterStatus
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsMonitorRefreshPolicyTest {

    @Test
    fun shouldSkipNewsRefresh_skipsWhenActiveEncounterIsCached() {
        val activeState = NewsMonitorState(
            currentEncounter = EncounterRecord(
                url = "https://hentaiverse.org/?s=Battle&ss=ba&encounter=abc123",
                encounterKey = "abc123",
                discoveredAtMillis = 1000L,
                status = EncounterStatus.ACTIVE,
            ),
        )
        assertTrue(shouldSkipNewsRefresh(activeState, force = false))
    }

    @Test
    fun shouldSkipNewsRefresh_allowsWhenForcedOrNoActiveEncounter() {
        val activeState = NewsMonitorState(
            currentEncounter = EncounterRecord(
                url = "https://hentaiverse.org/?s=Battle&ss=ba&encounter=abc123",
                encounterKey = "abc123",
                discoveredAtMillis = 1000L,
                status = EncounterStatus.ACTIVE,
            ),
        )
        val emptyState = NewsMonitorState(currentEncounter = null)
        val invalidatedState = NewsMonitorState(
            currentEncounter = EncounterRecord(
                url = "https://hentaiverse.org/?s=Battle&ss=ba&encounter=old",
                encounterKey = "old",
                discoveredAtMillis = 1000L,
                status = EncounterStatus.INVALIDATED,
            ),
        )

        assertFalse(shouldSkipNewsRefresh(activeState, force = true))
        assertFalse(shouldSkipNewsRefresh(emptyState, force = false))
        assertFalse(shouldSkipNewsRefresh(invalidatedState, force = false))
    }
}

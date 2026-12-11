package com.hentaiverse.app.core.data.preferences

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLayoutConfigTest {

    @Test
    fun normalizeOrder_preservesValidCustomOrderAndAppendsMissingDefaults() {
        val defaults = listOf("a", "b", "c", "d")
        val saved = listOf("c", "unknown", "a", "c")
        val result = UiLayoutConfig.normalizeOrder(saved, defaults)
        assertEquals(listOf("c", "a", "b", "d"), result)
    }

    @Test
    fun config_roundTripsJsonWithHiddenModulesAndExpandedStatGroups() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = UiLayoutConfig(
            characterTabOrder = listOf(
                UiLayoutConfig.CHAR_EQUIPMENT,
                UiLayoutConfig.CHAR_STATS,
            ),
            homeModuleOrder = listOf(
                UiLayoutConfig.HOME_CURRENCIES,
                UiLayoutConfig.HOME_ATTRIBUTES,
            ),
            hiddenHomeModules = setOf(UiLayoutConfig.HOME_LOTTERIES),
            expandedStatGroups = setOf("Vitals", "Defense"),
        )
        val decoded = json.decodeFromString<UiLayoutConfig>(json.encodeToString(original))

        assertEquals(
            listOf(
                UiLayoutConfig.CHAR_EQUIPMENT,
                UiLayoutConfig.CHAR_STATS,
                UiLayoutConfig.CHAR_ABILITIES,
                UiLayoutConfig.CHAR_TRAINING,
                UiLayoutConfig.CHAR_INVENTORY,
                UiLayoutConfig.CHAR_HATH_PERKS,
                UiLayoutConfig.CHAR_SETTINGS,
            ),
            decoded.normalizedCharacterTabs(),
        )
        assertEquals(UiLayoutConfig.HOME_CURRENCIES, decoded.normalizedHomeModules().first())
        assertEquals(UiLayoutConfig.DEFAULT_HOME_MODULES.size, decoded.normalizedHomeModules().size)
        assertTrue(UiLayoutConfig.HOME_LOTTERIES in decoded.hiddenHomeModules)
        assertEquals(setOf("Vitals", "Defense"), decoded.expandedStatGroups)
    }
}

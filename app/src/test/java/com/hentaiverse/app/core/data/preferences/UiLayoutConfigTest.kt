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
    fun persistentWorld_keepsAllCharacterAndBazaarTabsAndLotteryModule() {
        val config = UiLayoutConfig().forWorld(isIsekai = false)

        assertEquals(UiLayoutConfig.DEFAULT_CHARACTER_TABS, config.normalizedCharacterTabs())
        assertEquals(UiLayoutConfig.DEFAULT_BAZAAR_TABS, config.normalizedBazaarTabs())
        assertEquals(UiLayoutConfig.DEFAULT_HOME_MODULES, config.availableHomeModules(isIsekai = false))
        assertTrue(UiLayoutConfig.HOME_LOTTERIES !in config.hiddenHomeModules)
    }

    @Test
    fun isekaiWorld_filtersOnlyConfirmedUnavailableTabs() {
        val config = UiLayoutConfig().forWorld(isIsekai = true)

        assertEquals(
            listOf(
                UiLayoutConfig.CHAR_STATS, UiLayoutConfig.CHAR_EQUIPMENT,
                UiLayoutConfig.CHAR_ABILITIES, UiLayoutConfig.CHAR_INVENTORY,
                UiLayoutConfig.CHAR_SETTINGS,
            ),
            config.normalizedCharacterTabs(),
        )
        assertEquals(
            listOf(
                UiLayoutConfig.BAZAAR_ITEM_SHOP, UiLayoutConfig.BAZAAR_SHRINE,
                UiLayoutConfig.BAZAAR_MARKET, UiLayoutConfig.BAZAAR_ARMORY,
                UiLayoutConfig.BAZAAR_MAIL,
            ),
            config.normalizedBazaarTabs(),
        )
        assertEquals(config.normalizedCharacterTabs(), UiLayoutConfig().availableCharacterTabs(true))
        assertEquals(config.normalizedBazaarTabs(), UiLayoutConfig().availableBazaarTabs(true))
        assertEquals(UiLayoutConfig.DEFAULT_BATTLE_TABS, config.normalizedBattleTabs())
    }

    @Test
    fun isekaiWorld_hidesLotteryAndRandomEncounterWithoutLosingOtherHomeVisibilitySettings() {
        val config = UiLayoutConfig(
            hiddenHomeModules = setOf(UiLayoutConfig.HOME_PROFICIENCIES),
        ).forWorld(isIsekai = true)

        // 异世界没有彩票，也没有随机遭遇战(Random Encounter 只存在于主世界)
        assertEquals(
            setOf(
                UiLayoutConfig.HOME_PROFICIENCIES,
                UiLayoutConfig.HOME_LOTTERIES,
                UiLayoutConfig.HOME_NEWS_ENCOUNTER,
            ),
            config.hiddenHomeModules,
        )
        assertEquals(
            UiLayoutConfig.DEFAULT_HOME_MODULES.filterNot {
                it == UiLayoutConfig.HOME_LOTTERIES || it == UiLayoutConfig.HOME_NEWS_ENCOUNTER
            },
            config.availableHomeModules(isIsekai = true),
        )
    }

    @Test
    fun forWorld_preservesSavedPersistentConfigurationAndCustomOrder() {
        val original = UiLayoutConfig(
            characterTabOrder = listOf(UiLayoutConfig.CHAR_HATH_PERKS, UiLayoutConfig.CHAR_EQUIPMENT),
            bazaarTabOrder = listOf(
                UiLayoutConfig.BAZAAR_LOTTERY, UiLayoutConfig.BAZAAR_MAIL,
                UiLayoutConfig.BAZAAR_MONSTER_LAB,
            ),
            homeModuleOrder = listOf(UiLayoutConfig.HOME_ATTRIBUTES, UiLayoutConfig.HOME_LOTTERIES),
            hiddenHomeModules = setOf(UiLayoutConfig.HOME_PERSONA),
            expandedStatGroups = setOf("Defense"),
        )
        val isekai = original.forWorld(isIsekai = true)

        assertEquals(original.characterTabOrder, isekai.characterTabOrder)
        assertEquals(original.bazaarTabOrder, isekai.bazaarTabOrder)
        assertEquals(original.homeModuleOrder, isekai.homeModuleOrder)
        assertEquals(original.expandedStatGroups, isekai.expandedStatGroups)
        assertEquals(UiLayoutConfig.CHAR_EQUIPMENT, isekai.normalizedCharacterTabs().first())
        assertEquals(UiLayoutConfig.BAZAAR_MAIL, isekai.normalizedBazaarTabs().first())
        assertEquals(setOf(UiLayoutConfig.HOME_PERSONA), original.hiddenHomeModules)
        assertTrue(!original.isIsekaiLayout)
        assertEquals(original, original.forWorld(isIsekai = false))
        assertEquals(
            original.normalizedCharacterTabs(),
            isekai.forWorld(isIsekai = false).normalizedCharacterTabs(),
        )
        assertEquals(
            original.normalizedBazaarTabs(),
            isekai.forWorld(isIsekai = false).normalizedBazaarTabs(),
        )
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

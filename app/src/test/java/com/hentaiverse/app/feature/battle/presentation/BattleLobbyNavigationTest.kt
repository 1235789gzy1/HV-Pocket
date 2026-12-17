package com.hentaiverse.app.feature.battle.presentation

import com.hentaiverse.app.R
import com.hentaiverse.app.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BattleLobbyNavigationTest {
    @Test
    fun 各大厅都能切换到其余三项且不会重复导航() {
        val expected = listOf(
            Screen.BattleArena,
            Screen.BattleTower,
            Screen.BattleRingOfBlood,
            Screen.BattleGrindFest,
            Screen.BattleItemWorld,
        )
        assertEquals(expected.size, Battlefield.entries.size)
        Battlefield.entries.forEachIndexed { currentIndex, battlefield ->
            expected.forEachIndexed { destinationIndex, destination ->
                assertEquals(if (currentIndex == destinationIndex) null else destination, battlefield.destinationAt(destinationIndex))
            }
            assertNull(battlefield.destinationAt(-1))
            assertNull(battlefield.destinationAt(expected.size))
        }
    }

    @Test
    fun 官方入口只指向固定大厅() {
        val sections = listOf("ar", "tw", "rb", "gr", "iw")
        assertEquals(sections.map { "https://hentaiverse.org/?s=Battle&ss=$it" }, Battlefield.entries.map { it.lobbyUrl })
    }

    @Test
    fun 已知术语匹配资源且未知关卡保留原文() {
        assertEquals(R.string.battle_lobby_term_first_blood, battleLobbyTermRes(" First Blood "))
        assertEquals(R.string.battle_lobby_term_triple_trio_and_the_tree, battleLobbyTermRes("Triple Trio and the Tree"))
        assertEquals(R.string.battle_lobby_term_konata, battleLobbyTermRes("KONATA"))
        assertEquals(R.string.battle_lobby_term_pfudor, battleLobbyTermRes("PFUDOR"))
        assertNull(battleLobbyTermRes("Unknown First Blood"))
    }
}

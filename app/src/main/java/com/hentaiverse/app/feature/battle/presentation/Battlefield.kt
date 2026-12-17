package com.hentaiverse.app.feature.battle.presentation

import com.hentaiverse.app.R
import com.hentaiverse.app.navigation.Screen

internal enum class Battlefield(val screen: Screen, val labelRes: Int, val section: String) {
    ARENA(Screen.BattleArena, R.string.battle_tab_arena, "ar"),
    TOWER(Screen.BattleTower, R.string.battle_tab_tower, "tw"),
    RING_OF_BLOOD(Screen.BattleRingOfBlood, R.string.battle_tab_rob, "rb"),
    GRINDFEST(Screen.BattleGrindFest, R.string.battle_tab_grindfest, "gr"),
    ITEM_WORLD(Screen.BattleItemWorld, R.string.battle_tab_itemworld, "iw");

    // 仅允许固定的大厅地址；不携带挑战、装备或开战参数。
    val lobbyUrl: String get() = "https://hentaiverse.org/?s=Battle&ss=$section"

    fun lobbyUrl(isIsekai: Boolean): String =
        if (isIsekai) "https://hentaiverse.org/isekai/?s=Battle&ss=$section"
        else "https://hentaiverse.org/?s=Battle&ss=$section"

    fun destinationAt(index: Int): Screen? = entries.getOrNull(index)
        ?.takeUnless { it == this }
        ?.screen
}

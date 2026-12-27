package com.hv.pocket.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsKabaddi
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Complete navigation structure mirroring HentaiVerse's URL scheme:
 *   https://hentaiverse.org/?s=<Section>&ss=<SubSection>
 *
 * Top-level game sections (web navbar):
 *   CHARACTER  → s=Character
 *   BAZAAR     → s=Bazaar
 *   BATTLE     → s=Battle
 *
 * App Bottom Navigation (4 tabs):
 *   Tab 1: 角色 (CHARACTER)
 *   Tab 2: 集市 (BAZAAR)
 *   Tab 3: 战斗 (BATTLE)
 *   Tab 4: 设置 (APP SETTINGS)
 *
 * World mode toggle: Persistent / Isekai (accessible from status bar)
 */
sealed class Screen(val route: String) {

    // ── Startup & Onboarding ──────────────────────────────────────────────────
    data object Start       : Screen("start")
    data object Onboarding  : Screen("onboarding")

    // ── Battle (强制锁定：战斗中其余页面一律不可访问) ──────────────────────────
    data object Battle      : Screen("battle")

    // ── Auth ─────────────────────────────────────────────────────────────────
    data object AuthGraph   : Screen("auth_graph")
    data object Login       : Screen("auth/login")
    data object LoginProxy  : Screen("auth/proxy")

    // ── Main App ─────────────────────────────────────────────────────────────
    data object MainGraph   : Screen("main_graph")

    // ══════════════════════════════════════════════════════════════════════════
    // TAB 1 — CHARACTER  (s=Character)
    // ══════════════════════════════════════════════════════════════════════════
    data object CharacterGraph      : Screen("character_graph")
    /** ss=ch — Primary attributes, proficiencies, combat stats */
    data object CharacterStats      : Screen("character/stats")
    /** ss=eq — Equipment slots (7 slots, SET 1/2 switch) */
    data object CharacterEquipment  : Screen("character/equipment")
    data object LoadoutAdvisor      : Screen("character/loadout_advisor")
    /** ss=ab — Abilities, ability bar, upgrade list */
    data object CharacterAbilities  : Screen("character/abilities")
    /** ss=tr — Training table (passive unlocks) */
    data object CharacterTraining   : Screen("character/training")
    /** ss=it — Item inventory (consumables, materials, tokens, etc.) */
    data object CharacterInventory  : Screen("character/inventory")
    /** E-Hentai Hath Perks (`https://e-hentai.org/hathperks.php`) */
    data object CharacterHathPerks  : Screen("character/hath_perks")
    /** ss=se — Game settings (challenge level, font, vital bar style…) */
    data object CharacterSettings   : Screen("character/settings")
    /** Standalone Equipment Detail page (supports external deep links /equip/{eid}/{key}) */
    data object EquipmentDetail     : Screen("equip_detail/{eid}/{key}") {
        fun createRoute(eid: Long, key: String?): String =
            "equip_detail/$eid/${key?.takeIf { it.isNotBlank() } ?: "_"}"
    }

    // ══════════════════════════════════════════════════════════════════════════
    // TAB 2 — BAZAAR  (s=Bazaar)
    // ══════════════════════════════════════════════════════════════════════════
    data object BazaarGraph         : Screen("bazaar_graph")
    /** ss=is — Item Shop (buy/sell consumables, materials) */
    data object BazaarItemShop      : Screen("bazaar/itemshop")
    /** ss=ss — The Shrine (artifact/trophy/figurine donation) */
    data object BazaarShrine        : Screen("bazaar/shrine")
    /** ss=mk — The Market (player-to-player order book) */
    data object BazaarMarket        : Screen("bazaar/market")
    /** ss=am — The Armory (organize/modify/repair/soulbind/purchase/sell/salvage) */
    data object BazaarArmory        : Screen("bazaar/armory")
    /** ss=ml — Monster Lab (140 slots, morale/hunger, daily reward popup) */
    data object BazaarMonsterLab    : Screen("bazaar/monsterlab")
    /** ss=mm — MoogleMail (inbox/compose/sent) */
    data object BazaarMoogleMail    : Screen("bazaar/mooglemail")
    /** ss=lt — Weapon Lottery */
    data object BazaarWeaponLottery : Screen("bazaar/weaponlottery")
    /** ss=la — Armor Lottery */
    data object BazaarArmorLottery  : Screen("bazaar/armorlottery")
    /** E-Hentai Currency Exchange (Hath <-> Credits & GP <-> Credits) */
    data object BazaarCurrencyExchange : Screen("bazaar/exchange")

    // ══════════════════════════════════════════════════════════════════════════
    // TAB 3 — BATTLE  (s=Battle)
    // ══════════════════════════════════════════════════════════════════════════
    data object BattleGraph         : Screen("battle_graph")
    /** ss=ar — The Arena (14 challenges, lobby only) */
    data object BattleArena         : Screen("battle/arena")
    /** ss=tw — The Tower (Isekai-only seasonal climb) */
    data object BattleTower         : Screen("battle/tower")
    /** ss=rb — Ring of Blood (8 boss encounters) */
    data object BattleRingOfBlood   : Screen("battle/ringofblood")
    /** ss=gr — GrindFest (up to 1000 rounds) */
    data object BattleGrindFest     : Screen("battle/grindfest")
    /** ss=iw — Item World (soulbound equipment leveling) */
    data object BattleItemWorld     : Screen("battle/itemworld")
    /** Local persisted Battle History & Analytics */
    data object BattleHistory       : Screen("battle/history")

    // ══════════════════════════════════════════════════════════════════════════
    // TAB 4 — APP SETTINGS
    // ══════════════════════════════════════════════════════════════════════════
    data object SettingsGraph        : Screen("settings_graph")
    data object SettingsHome         : Screen("settings/home")
    data object SettingsProxy        : Screen("settings/proxy")
    data object SettingsAppearance   : Screen("settings/appearance")
    data object SettingsUiLayout     : Screen("settings/ui_layout")
    data object SettingsBackup       : Screen("settings/backup")
    data object SettingsLanguage     : Screen("settings/language")
    data object SettingsAccount      : Screen("settings/account")
    data object SettingsDaemon       : Screen("settings/daemon")
    data object SettingsAbout        : Screen("settings/about")
    data object SettingsHelp         : Screen("settings/help")
    data object SettingsDebugMenu    : Screen("settings/debug")
    data object DebugBattleTest      : Screen("battle/debug_test")
    data object DebugRiddleTest      : Screen("battle/debug_riddle_test")
}

// ─── Bottom Navigation Items ──────────────────────────────────────────────────
data class BottomNavItem(
    val screen: Screen,
    val labelResId: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val bottomNavItems = listOf(
    BottomNavItem(
        screen = Screen.CharacterGraph,
        labelResId = com.hv.pocket.R.string.nav_character,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
    ),
    BottomNavItem(
        screen = Screen.BazaarGraph,
        labelResId = com.hv.pocket.R.string.nav_bazaar,
        selectedIcon = Icons.Filled.ShoppingBag,
        unselectedIcon = Icons.Outlined.ShoppingBag,
    ),
    BottomNavItem(
        screen = Screen.BattleGraph,
        labelResId = com.hv.pocket.R.string.nav_battle,
        selectedIcon = Icons.Filled.SportsKabaddi,
        unselectedIcon = Icons.Outlined.SportsKabaddi,
    ),
    BottomNavItem(
        screen = Screen.SettingsGraph,
        labelResId = com.hv.pocket.R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
)

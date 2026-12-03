package com.hentaiverse.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hentaiverse.app.feature.auth.presentation.LoginScreen
import com.hentaiverse.app.feature.battle.presentation.BattleArenaScreen
import com.hentaiverse.app.feature.battle.presentation.BattleScreen
import com.hentaiverse.app.feature.battle.presentation.BattleGrindFestScreen
import com.hentaiverse.app.feature.battle.presentation.BattleItemWorldScreen
import com.hentaiverse.app.feature.battle.presentation.BattleRingOfBloodScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarArmorLotteryScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarArmoryScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarItemShopScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMarketScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMonsterLabScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMoogleMailScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarShrineScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarWeaponLotteryScreen
import com.hentaiverse.app.feature.character.presentation.CharacterAbilitiesScreen
import com.hentaiverse.app.feature.character.presentation.CharacterEquipmentScreen
import com.hentaiverse.app.feature.character.presentation.CharacterInventoryScreen
import com.hentaiverse.app.feature.character.presentation.CharacterSettingsScreen
import com.hentaiverse.app.feature.character.presentation.CharacterStatsScreen
import com.hentaiverse.app.feature.character.presentation.CharacterTrainingScreen
import com.hentaiverse.app.feature.onboarding.presentation.OnboardingScreen
import com.hentaiverse.app.feature.onboarding.presentation.StartRouteScreen
import com.hentaiverse.app.feature.onboarding.presentation.StartTarget
import com.hentaiverse.app.feature.settings.presentation.AboutSettingsScreen
import com.hentaiverse.app.feature.settings.presentation.AccountSettingsScreen
import com.hentaiverse.app.feature.settings.presentation.DebugMenuScreen
import com.hentaiverse.app.feature.settings.presentation.ProxySettingsScreen
import com.hentaiverse.app.feature.settings.presentation.SettingsHomeScreen

private const val NAV_ANIM_DURATION = 280

private val HIDE_BOTTOM_BAR_ROUTES = setOf(
    Screen.Start.route,
    Screen.Onboarding.route,
    Screen.AuthGraph.route,
    Screen.Login.route,
    Screen.LoginProxy.route,
    Screen.Battle.route,
    Screen.DebugBattleTest.route,
)

@Composable
fun HentaiverseNavHost() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val mainViewModel: MainViewModel = hiltViewModel()
    val inBattle by mainViewModel.inBattle.collectAsStateWithLifecycle()

    // 启动时检测一次战斗状态（例如从遭遇战进入后重启 APP，仍处于战斗则强制进入）
    LaunchedEffect(Unit) {
        mainViewModel.refreshBattleState()
    }

    // 战斗中强制进入战斗页面，其余页面一律不可访问
    LaunchedEffect(inBattle) {
        if (inBattle && navController.currentDestination?.route != Screen.Battle.route) {
            navController.navigate(Screen.Battle.route) {
                popUpTo(Screen.Start.route) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val showBottomBar = !inBattle && (currentDestination?.hierarchy?.none { dest ->
        dest.route in HIDE_BOTTOM_BAR_ROUTES
    } ?: false)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                HentaiverseBottomBar(
                    items = bottomNavItems,
                    currentDestination = currentDestination,
                    onItemClick = { item ->
                        navController.navigate(item.screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Start.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                fadeIn(animationSpec = tween(NAV_ANIM_DURATION)) +
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(NAV_ANIM_DURATION),
                    )
            },
            exitTransition = {
                fadeOut(animationSpec = tween(NAV_ANIM_DURATION)) +
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(NAV_ANIM_DURATION),
                    )
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(NAV_ANIM_DURATION)) +
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(NAV_ANIM_DURATION),
                    )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(NAV_ANIM_DURATION)) +
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(NAV_ANIM_DURATION),
                    )
            },
        ) {
            // ── Startup Router ────────────────────────────────────────────────
            composable(Screen.Start.route) {
                StartRouteScreen(
                    onNavigate = { target ->
                        val dest = when (target) {
                            StartTarget.Onboarding -> Screen.Onboarding.route
                            StartTarget.Login      -> Screen.AuthGraph.route
                            StartTarget.Main       -> Screen.MainGraph.route
                        }
                        navController.navigate(dest) {
                            popUpTo(Screen.Start.route) { inclusive = true }
                        }
                    }
                )
            }

            // ── Battle (强制锁定) ──────────────────────────────────────────────
            composable(Screen.Battle.route) {
                BattleScreen(navController)
            }

            // ── Welcome / Onboarding ──────────────────────────────────────────
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(Screen.AuthGraph.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }

            // ── Auth ──────────────────────────────────────────────────────────
            navigation(startDestination = Screen.Login.route, route = Screen.AuthGraph.route) {
                composable(Screen.Login.route) {
                    LoginScreen(
                        onLoginSuccess = {
                            navController.navigate(Screen.MainGraph.route) {
                                popUpTo(Screen.AuthGraph.route) { inclusive = true }
                            }
                        },
                        onOpenProxySettings = {
                            navController.navigate(Screen.LoginProxy.route)
                        },
                    )
                }
                composable(Screen.LoginProxy.route) {
                    ProxySettingsScreen(navController)
                }
            }

            // ── Main ──────────────────────────────────────────────────────────
            navigation(startDestination = Screen.CharacterGraph.route, route = Screen.MainGraph.route) {

                // ── Tab 1: CHARACTER ─────────────────────────────────────────
                navigation(startDestination = Screen.CharacterStats.route, route = Screen.CharacterGraph.route) {
                    composable(Screen.CharacterStats.route)      { CharacterStatsScreen(navController) }
                    composable(Screen.CharacterEquipment.route)  { CharacterEquipmentScreen(navController) }
                    composable(Screen.CharacterAbilities.route)  { CharacterAbilitiesScreen(navController) }
                    composable(Screen.CharacterTraining.route)   { CharacterTrainingScreen(navController) }
                    composable(Screen.CharacterInventory.route)  { CharacterInventoryScreen(navController) }
                    composable(Screen.CharacterSettings.route)   { CharacterSettingsScreen(navController) }
                }

                // ── Tab 2: BAZAAR ────────────────────────────────────────────
                navigation(startDestination = Screen.BazaarMonsterLab.route, route = Screen.BazaarGraph.route) {
                    composable(Screen.BazaarMonsterLab.route)    { BazaarMonsterLabScreen(navController) }
                    composable(Screen.BazaarItemShop.route)      { BazaarItemShopScreen(navController) }
                    composable(Screen.BazaarShrine.route)        { BazaarShrineScreen(navController) }
                    composable(Screen.BazaarMarket.route)        { BazaarMarketScreen(navController) }
                    composable(Screen.BazaarArmory.route)        { BazaarArmoryScreen(navController) }
                    composable(Screen.BazaarMoogleMail.route)    { BazaarMoogleMailScreen(navController) }
                    composable(Screen.BazaarWeaponLottery.route) { BazaarWeaponLotteryScreen(navController) }
                    composable(Screen.BazaarArmorLottery.route)  { BazaarArmorLotteryScreen(navController) }
                }

                // ── Tab 3: BATTLE ────────────────────────────────────────────
                navigation(startDestination = Screen.BattleArena.route, route = Screen.BattleGraph.route) {
                    composable(Screen.BattleArena.route)       { BattleArenaScreen(navController) }
                    composable(Screen.BattleRingOfBlood.route) { BattleRingOfBloodScreen(navController) }
                    composable(Screen.BattleGrindFest.route)   { BattleGrindFestScreen(navController) }
                    composable(Screen.BattleItemWorld.route)   { BattleItemWorldScreen(navController) }
                }

                // ── Tab 4: SETTINGS ──────────────────────────────────────────
                navigation(startDestination = Screen.SettingsHome.route, route = Screen.SettingsGraph.route) {
                    composable(Screen.SettingsHome.route)       { SettingsHomeScreen(navController) }
                    composable(Screen.SettingsProxy.route)      { ProxySettingsScreen(navController) }
                    composable(Screen.SettingsAppearance.route) { SettingsHomeScreen(navController) }
                    composable(Screen.SettingsLanguage.route)   { SettingsHomeScreen(navController) }
                    composable(Screen.SettingsAccount.route)    { AccountSettingsScreen(navController) }
                    composable(Screen.SettingsAbout.route)      { AboutSettingsScreen(navController) }
                    composable(Screen.SettingsDebugMenu.route)  { DebugMenuScreen(navController) }
                    composable(Screen.DebugBattleTest.route)    { BattleScreen(navController, isDebugTest = true) }
                }
            }
        }
    }
}

@Composable
private fun HentaiverseBottomBar(
    items: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onItemClick: (BottomNavItem) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        items.forEach { item ->
            val selected = currentDestination?.hierarchy?.any { it.route == item.screen.route } ?: false
            NavigationBarItem(
                selected = selected,
                onClick = { onItemClick(item) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = stringResource(item.labelResId),
                    )
                },
                label = {
                    Text(
                        text = stringResource(item.labelResId),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
            )
        }
    }
}

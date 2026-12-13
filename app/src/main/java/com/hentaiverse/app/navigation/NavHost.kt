package com.hentaiverse.app.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hentaiverse.app.R
import kotlinx.coroutines.delay
import com.hentaiverse.app.feature.auth.presentation.LoginScreen
import com.hentaiverse.app.feature.battle.presentation.BattleArenaScreen
import com.hentaiverse.app.feature.battle.presentation.BattleScreen
import com.hentaiverse.app.feature.battle.presentation.BattleGrindFestScreen
import com.hentaiverse.app.feature.battle.presentation.BattleItemWorldScreen
import com.hentaiverse.app.feature.battle.presentation.BattleRingOfBloodScreen
import com.hentaiverse.app.feature.battle.presentation.DebugRiddleTestScreen
import com.hentaiverse.app.feature.battle.presentation.PreBattleConfirmDialog
import com.hentaiverse.app.feature.bazaar.presentation.BazaarArmorLotteryScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarArmoryScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarItemShopScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMarketScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMonsterLabScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMoogleMailScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarShrineScreen
import com.hentaiverse.app.feature.bazaar.presentation.BazaarWeaponLotteryScreen
import com.hentaiverse.app.feature.bazaar.presentation.CurrencyExchangeScreen
import com.hentaiverse.app.feature.character.presentation.CharacterAbilitiesScreen
import com.hentaiverse.app.feature.character.presentation.CharacterEquipmentScreen
import com.hentaiverse.app.feature.character.presentation.CharacterHathPerksScreen
import com.hentaiverse.app.feature.character.presentation.CharacterInventoryScreen
import com.hentaiverse.app.feature.character.presentation.CharacterSettingsScreen
import com.hentaiverse.app.feature.character.presentation.CharacterStatsScreen
import com.hentaiverse.app.feature.character.presentation.CharacterTrainingScreen
import com.hentaiverse.app.feature.character.presentation.EquipmentDetailScreen
import com.hentaiverse.app.feature.onboarding.presentation.OnboardingScreen
import com.hentaiverse.app.feature.onboarding.presentation.StartRouteScreen
import com.hentaiverse.app.feature.onboarding.presentation.StartTarget
import com.hentaiverse.app.core.data.preferences.LocalUiLayoutConfig
import com.hentaiverse.app.core.data.preferences.UiLayoutConfig
import com.hentaiverse.app.feature.settings.presentation.AboutSettingsScreen
import com.hentaiverse.app.feature.settings.presentation.AccountSettingsScreen
import com.hentaiverse.app.feature.settings.presentation.DebugMenuScreen
import com.hentaiverse.app.feature.settings.presentation.ProxySettingsScreen
import com.hentaiverse.app.feature.settings.presentation.SettingsHomeScreen
import com.hentaiverse.app.feature.settings.presentation.SettingsUiLayoutScreen
import com.hentaiverse.app.feature.settings.presentation.SettingsUiLayoutViewModel

private const val NAV_ANIM_DURATION = 280

private val HIDE_BOTTOM_BAR_ROUTES = setOf(
    Screen.Start.route,
    Screen.Onboarding.route,
    Screen.AuthGraph.route,
    Screen.Login.route,
    Screen.LoginProxy.route,
    Screen.Battle.route,
    Screen.DebugBattleTest.route,
    Screen.DebugRiddleTest.route,
    Screen.EquipmentDetail.route,
)

@Composable
fun HentaiverseNavHost(
    pendingEquipDeepLink: Pair<Long, String>? = null,
    onConsumeEquipDeepLink: () -> Unit = {},
    pendingEnterEncounter: Boolean = false,
    onConsumeEnterEncounter: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val mainViewModel: MainViewModel = hiltViewModel()
    val inBattle by mainViewModel.inBattle.collectAsStateWithLifecycle()

    // 启动时检测一次战斗状态（例如从遭遇战进入后重启 APP，仍处于战斗则强制进入）
    LaunchedEffect(Unit) {
        mainViewModel.refreshBattleState()
    }

    val notifPreBattleCheck by mainViewModel.preBattleCheck.collectAsStateWithLifecycle()
    val notifEnteringEncounter by mainViewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    var showNotifEncounterPreBattle by remember { mutableStateOf(false) }

    // 战斗中强制进入战斗页面，其余页面一律不可访问
    LaunchedEffect(inBattle) {
        if (inBattle && navController.currentDestination?.route != Screen.Battle.route) {
            showNotifEncounterPreBattle = false
            navController.navigate(Screen.Battle.route) {
                popUpTo(Screen.Start.route) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    // 点击遭遇战通知：等待路由离开 Start/Login/Onboarding 后弹出战前准备确认框
    LaunchedEffect(pendingEnterEncounter, currentDestination?.route, inBattle) {
        if (!pendingEnterEncounter) return@LaunchedEffect
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (curRoute == Screen.Start.route || curRoute == Screen.Login.route || curRoute == Screen.Onboarding.route) {
            return@LaunchedEffect
        }
        onConsumeEnterEncounter()
        if (inBattle || curRoute == Screen.Battle.route || curRoute == Screen.DebugBattleTest.route) {
            return@LaunchedEffect
        }
        showNotifEncounterPreBattle = true
    }

    if (showNotifEncounterPreBattle && !inBattle) {
        PreBattleConfirmDialog(
            title = stringResource(R.string.encounter_title),
            details = stringResource(R.string.encounter_prebattle_details),
            isEntering = notifEnteringEncounter,
            checkState = notifPreBattleCheck,
            onRequestLoad = { force -> mainViewModel.loadPreBattleCheck(force) },
            onQuickRepair = { mainViewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                showNotifEncounterPreBattle = false
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                showNotifEncounterPreBattle = false
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { showNotifEncounterPreBattle = false },
            onConfirm = {
                showNotifEncounterPreBattle = false
                mainViewModel.enterCachedEncounterFromNotification {
                    Toast.makeText(
                        context,
                        context.getString(R.string.encounter_enter_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }

    // 外部装备分享链接唤醒：等待路由离开 Start 后直接跳转独立装备详情页
    LaunchedEffect(pendingEquipDeepLink, currentDestination?.route, inBattle) {
        val link = pendingEquipDeepLink ?: return@LaunchedEffect
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (curRoute == Screen.Start.route || inBattle) return@LaunchedEffect
        navController.navigate(Screen.EquipmentDetail.createRoute(link.first, link.second)) {
            launchSingleTop = true
        }
        onConsumeEquipDeepLink()
    }

    val uiLayoutViewModel: SettingsUiLayoutViewModel = hiltViewModel()
    val savedUiLayoutConfig by uiLayoutViewModel.config.collectAsStateWithLifecycle()
    val isIsekai = com.hentaiverse.app.core.data.preferences.LocalIsIsekai.current
    val uiLayoutConfig = (if (savedUiLayoutConfig.isIsekaiLayout == isIsekai) {
        savedUiLayoutConfig
    } else {
        UiLayoutConfig()
    }).forWorld(isIsekai)
    val bazaarHomeRoute = if (isIsekai) Screen.BazaarItemShop.route else Screen.BazaarMonsterLab.route

    // 异世界的布局已经把这些入口整组移除（见 ISEKAI_UNAVAILABLE_*），正常情况下进不来。
    // 这里只兜底一种情况：切世界的瞬间正停在即将被移除的页面上（导航栈里的旧路由）。
    // 兜底时把该页面从返回栈里剔除，并跳回它所属的可用首页，避免残留空白页或按返回又回到空页。
    val unavailableCharacterRoutes = setOf(
        Screen.CharacterTraining.route,
        Screen.CharacterHathPerks.route,
    )
    val unavailableBazaarRoutes = setOf(
        Screen.BazaarMonsterLab.route,
        Screen.BazaarWeaponLottery.route,
        Screen.BazaarArmorLottery.route,
        Screen.BazaarCurrencyExchange.route,
    )
    LaunchedEffect(isIsekai, currentDestination?.route, inBattle) {
        if (!isIsekai || inBattle) return@LaunchedEffect
        val route = currentDestination?.route ?: return@LaunchedEffect
        val fallback = when {
            route in unavailableCharacterRoutes -> Screen.CharacterStats.route
            route in unavailableBazaarRoutes -> bazaarHomeRoute
            else -> return@LaunchedEffect
        }
        navController.navigate(fallback) {
            popUpTo(route) { inclusive = true }
            launchSingleTop = true
        }
    }

    val showBottomBar = !inBattle && (currentDestination?.hierarchy?.none { dest ->
        dest.route in HIDE_BOTTOM_BAR_ROUTES
    } ?: false)
    val currentRoute = currentDestination?.route

    CompositionLocalProvider(LocalUiLayoutConfig provides uiLayoutConfig) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                HentaiverseBottomBar(
                    items = bottomNavItems,
                    currentDestination = currentDestination,
                    onItemClick = { item ->
                        val targetRoute = when (item.screen) {
                            Screen.CharacterGraph -> Screen.CharacterStats.route
                            Screen.BazaarGraph -> when (uiLayoutConfig.normalizedBazaarTabs().firstOrNull()) {
                                UiLayoutConfig.BAZAAR_ITEM_SHOP -> Screen.BazaarItemShop.route
                                UiLayoutConfig.BAZAAR_SHRINE -> Screen.BazaarShrine.route
                                UiLayoutConfig.BAZAAR_MARKET -> Screen.BazaarMarket.route
                                UiLayoutConfig.BAZAAR_ARMORY -> Screen.BazaarArmory.route
                                UiLayoutConfig.BAZAAR_MAIL -> Screen.BazaarMoogleMail.route
                                UiLayoutConfig.BAZAAR_LOTTERY -> Screen.BazaarWeaponLottery.route
                                UiLayoutConfig.BAZAAR_EXCHANGE -> Screen.BazaarCurrencyExchange.route
                                else -> Screen.BazaarMonsterLab.route
                            }
                            Screen.BattleGraph -> when (uiLayoutConfig.normalizedBattleTabs().firstOrNull()) {
                                UiLayoutConfig.BATTLE_ROB -> Screen.BattleRingOfBlood.route
                                UiLayoutConfig.BATTLE_GRINDFEST -> Screen.BattleGrindFest.route
                                UiLayoutConfig.BATTLE_ITEM_WORLD -> Screen.BattleItemWorld.route
                                else -> Screen.BattleArena.route
                            }
                            Screen.SettingsGraph -> Screen.SettingsHome.route
                            else -> item.screen.route
                        }
                        if (currentRoute == targetRoute) return@HentaiverseBottomBar
                        navController.navigate(targetRoute) {
                            popUpTo(Screen.CharacterStats.route) {
                                inclusive = false
                            }
                            launchSingleTop = true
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
                    scaleOut(targetScale = 0.92f, animationSpec = tween(NAV_ANIM_DURATION)) +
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

            // ── Standalone Equipment Detail (支持内外部 Deep Link) ─────────────
            composable(
                route = Screen.EquipmentDetail.route,
                arguments = listOf(
                    navArgument("eid") { type = NavType.StringType },
                    navArgument("key") { type = NavType.StringType },
                ),
                deepLinks = listOf(
                    navDeepLink { uriPattern = "https://hentaiverse.org/equip/{eid}/{key}" },
                    navDeepLink { uriPattern = "https://alt.hentaiverse.org/equip/{eid}/{key}" },
                    navDeepLink { uriPattern = "https://hentaiverse.org/isekai/equip/{eid}/{key}" },
                    navDeepLink { uriPattern = "https://alt.hentaiverse.org/isekai/equip/{eid}/{key}" },
                ),
            ) {
                EquipmentDetailScreen(navController)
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
                    composable(Screen.CharacterStats.route) {
                        // 主页防误触：第一次返回弹提示，2 秒内再次返回交由系统执行预测性返回退出动画
                        val context = LocalContext.current
                        val exitPrompt = stringResource(R.string.common_press_back_again_exit)
                        var readyToExit by remember { mutableStateOf(false) }
                        LaunchedEffect(readyToExit) {
                            if (readyToExit) {
                                delay(2_000L)
                                readyToExit = false
                            }
                        }
                        BackHandler(enabled = !readyToExit) {
                            readyToExit = true
                            Toast.makeText(context, exitPrompt, Toast.LENGTH_SHORT).show()
                        }
                        CharacterStatsScreen(navController)
                    }
                    composable(Screen.CharacterEquipment.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        CharacterEquipmentScreen(navController)
                    }
                    composable(Screen.CharacterAbilities.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        CharacterAbilitiesScreen(navController)
                    }
                    composable(Screen.CharacterTraining.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        if (!isIsekai) CharacterTrainingScreen(navController)
                    }
                    composable(Screen.CharacterInventory.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        CharacterInventoryScreen(navController)
                    }
                    composable(Screen.CharacterHathPerks.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        if (!isIsekai) CharacterHathPerksScreen(navController)
                    }
                    composable(Screen.CharacterSettings.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        CharacterSettingsScreen(navController)
                    }
                }

                // ── Tab 2: BAZAAR ────────────────────────────────────────────
                navigation(startDestination = bazaarHomeRoute, route = Screen.BazaarGraph.route) {
                    composable(Screen.BazaarMonsterLab.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        if (!isIsekai) BazaarMonsterLabScreen(navController)
                    }
                    composable(Screen.BazaarItemShop.route) {
                        HierarchicalBackHandler(navController, if (isIsekai) Screen.CharacterStats.route else bazaarHomeRoute)
                        BazaarItemShopScreen(navController)
                    }
                    composable(Screen.BazaarShrine.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        BazaarShrineScreen(navController)
                    }
                    composable(Screen.BazaarMarket.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        BazaarMarketScreen(navController)
                    }
                    composable(Screen.BazaarArmory.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        BazaarArmoryScreen(navController)
                    }
                    composable(Screen.BazaarMoogleMail.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        BazaarMoogleMailScreen(navController)
                    }
                    composable(Screen.BazaarWeaponLottery.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        if (!isIsekai) BazaarWeaponLotteryScreen(navController)
                    }
                    composable(Screen.BazaarArmorLottery.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        if (!isIsekai) BazaarArmorLotteryScreen(navController)
                    }
                    composable(Screen.BazaarCurrencyExchange.route) {
                        HierarchicalBackHandler(navController, bazaarHomeRoute)
                        if (!isIsekai) CurrencyExchangeScreen(navController)
                    }
                }

                // ── Tab 3: BATTLE ────────────────────────────────────────────
                navigation(startDestination = Screen.BattleArena.route, route = Screen.BattleGraph.route) {
                    composable(Screen.BattleArena.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        BattleArenaScreen(navController)
                    }
                    composable(Screen.BattleRingOfBlood.route) {
                        HierarchicalBackHandler(navController, Screen.BattleArena.route)
                        BattleRingOfBloodScreen(navController)
                    }
                    composable(Screen.BattleGrindFest.route) {
                        HierarchicalBackHandler(navController, Screen.BattleArena.route)
                        BattleGrindFestScreen(navController)
                    }
                    composable(Screen.BattleItemWorld.route) {
                        HierarchicalBackHandler(navController, Screen.BattleArena.route)
                        BattleItemWorldScreen(navController)
                    }
                }

                // ── Tab 4: SETTINGS ──────────────────────────────────────────
                navigation(startDestination = Screen.SettingsHome.route, route = Screen.SettingsGraph.route) {
                    composable(Screen.SettingsHome.route) {
                        val prevRoute = navController.previousBackStackEntry?.destination?.route
                        if (prevRoute == Screen.Battle.route || prevRoute == Screen.DebugBattleTest.route) {
                            BackHandler { navController.popBackStack() }
                        } else {
                            HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        }
                        SettingsHomeScreen(navController)
                    }
                    composable(Screen.SettingsProxy.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        ProxySettingsScreen(navController)
                    }
                    composable(Screen.SettingsAppearance.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        SettingsHomeScreen(navController)
                    }
                    composable(Screen.SettingsUiLayout.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        SettingsUiLayoutScreen(navController)
                    }
                    composable(Screen.SettingsLanguage.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        SettingsHomeScreen(navController)
                    }
                    composable(Screen.SettingsAccount.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        AccountSettingsScreen(navController)
                    }
                    composable(Screen.SettingsAbout.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        AboutSettingsScreen(navController)
                    }
                    composable(Screen.SettingsDebugMenu.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        DebugMenuScreen(navController)
                    }
                    composable(Screen.DebugBattleTest.route)    { BattleScreen(navController, isDebugTest = true) }
                    composable(Screen.DebugRiddleTest.route)    { DebugRiddleTestScreen(navController) }
                }
            }
        }
    }
    }
}

/**
 * 置于各路由 composable 内部、页面组件之前：
 *  - 优先级高于 NavHost 默认 popBackStack()，确保严格按「子页 → 大类目首页 → 角色主页」返回；
 *  - 优先级低于页面内部自注册的 BackHandler（如军械库单件改造详情、邮局邮件正文），确保先退回页内列表。
 */
@Composable
private fun HierarchicalBackHandler(
    navController: androidx.navigation.NavController,
    parentRoute: String,
) {
    BackHandler {
        navController.navigate(parentRoute) {
            popUpTo(Screen.CharacterStats.route) { inclusive = false }
            launchSingleTop = true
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

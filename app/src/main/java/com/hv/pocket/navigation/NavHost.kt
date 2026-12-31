package com.hv.pocket.navigation

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.hv.pocket.BuildConfig
import com.hv.pocket.R
import kotlinx.coroutines.delay
import com.hv.pocket.feature.auth.presentation.LoginScreen
import com.hv.pocket.feature.battle.presentation.BattleArenaScreen
import com.hv.pocket.feature.battle.presentation.BattleScreen
import com.hv.pocket.feature.battle.presentation.BattleGrindFestScreen
import com.hv.pocket.feature.battle.presentation.BattleTowerScreen
import com.hv.pocket.feature.battle.presentation.BattleHistoryScreen
import com.hv.pocket.feature.battle.presentation.BattleItemWorldScreen
import com.hv.pocket.feature.battle.presentation.BattleRingOfBloodScreen
import com.hv.pocket.feature.battle.presentation.DebugRiddleTestScreen
import com.hv.pocket.feature.battle.presentation.PreBattleConfirmDialog
import com.hv.pocket.feature.bazaar.presentation.BazaarArmorLotteryScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarArmoryScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarItemShopScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarMarketScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarMonsterLabScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarMoogleMailScreen
import com.hv.pocket.feature.bazaar.presentation.NewMailPopupDialog
import com.hv.pocket.feature.bazaar.presentation.BazaarShrineScreen
import com.hv.pocket.feature.bazaar.presentation.BazaarWeaponLotteryScreen
import com.hv.pocket.feature.bazaar.presentation.CurrencyExchangeScreen
import com.hv.pocket.feature.character.presentation.CharacterAbilitiesScreen
import com.hv.pocket.feature.character.presentation.CharacterEquipmentScreen
import com.hv.pocket.feature.character.presentation.LoadoutAdvisorScreen
import com.hv.pocket.feature.character.presentation.CharacterHathPerksScreen
import com.hv.pocket.feature.character.presentation.CharacterInventoryScreen
import com.hv.pocket.feature.character.presentation.CharacterSettingsScreen
import com.hv.pocket.feature.character.presentation.CharacterStatsScreen
import com.hv.pocket.feature.character.presentation.CharacterTrainingScreen
import com.hv.pocket.feature.character.presentation.EquipmentDetailScreen
import com.hv.pocket.feature.onboarding.presentation.OnboardingScreen
import com.hv.pocket.feature.onboarding.presentation.StartRouteScreen
import com.hv.pocket.feature.onboarding.presentation.StartTarget
import com.hv.pocket.core.data.preferences.LocalUiLayoutConfig
import com.hv.pocket.core.data.preferences.UiLayoutConfig
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.core.ui.layout.LocalDisplayRotation
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.rotation.LocalUiRotationTarget
import com.hv.pocket.core.ui.rotation.RotatableGlyphText
import com.hv.pocket.core.ui.rotation.rotateViewportWithDevice
import com.hv.pocket.core.ui.rotation.rotateWithDevice
import com.hv.pocket.feature.settings.presentation.AboutSettingsScreen
import com.hv.pocket.feature.settings.presentation.HelpGuideSettingsScreen
import com.hv.pocket.feature.settings.presentation.AccountSettingsScreen
import com.hv.pocket.feature.settings.presentation.BackupSettingsScreen
import com.hv.pocket.feature.settings.presentation.DaemonSettingsScreen
import com.hv.pocket.feature.settings.presentation.DebugMenuScreen
import com.hv.pocket.feature.settings.presentation.ProxySettingsScreen
import com.hv.pocket.feature.settings.presentation.SettingsHomeScreen
import com.hv.pocket.feature.settings.presentation.SettingsUiLayoutScreen
import com.hv.pocket.feature.settings.presentation.SettingsUiLayoutViewModel

private const val NAV_ANIM_DURATION = 280
private const val TAB_FADE_DURATION = 140

/** 顶层底栏与同级子标签页路由集合：彼此切换时使用原地淡入淡出，保持标题栏与标签栏稳固不整屏横滑。 */
private val TAB_SWITCH_ROUTES = setOf(
    Screen.CharacterStats.route,
    Screen.CharacterEquipment.route,
    Screen.CharacterAbilities.route,
    Screen.CharacterTraining.route,
    Screen.CharacterInventory.route,
    Screen.CharacterHathPerks.route,
    Screen.CharacterSettings.route,
    Screen.BazaarMonsterLab.route,
    Screen.BazaarMarket.route,
    Screen.BazaarArmory.route,
    Screen.BazaarShrine.route,
    Screen.BazaarMoogleMail.route,
    Screen.BazaarItemShop.route,
    Screen.BazaarWeaponLottery.route,
    Screen.BazaarArmorLottery.route,
    Screen.BazaarCurrencyExchange.route,
    Screen.BattleArena.route,
    Screen.BattleTower.route,
    Screen.BattleRingOfBlood.route,
    Screen.BattleGrindFest.route,
    Screen.BattleItemWorld.route,
    Screen.SettingsHome.route,
)

private fun isTabSwitchTransition(fromRoute: String?, toRoute: String?): Boolean =
    fromRoute != null && toRoute != null && fromRoute in TAB_SWITCH_ROUTES && toRoute in TAB_SWITCH_ROUTES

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
    pendingOpenMailToken: Long = 0L,
    onConsumeOpenMail: () -> Unit = {},
    pendingNavigateRoute: Pair<String, Long>? = null,
    onConsumeNavigateRoute: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val mainViewModel: MainViewModel = hiltViewModel()
    val inBattle by mainViewModel.inBattle.collectAsStateWithLifecycle()
    val forceOpenBattleToken by mainViewModel.forceOpenBattleToken.collectAsStateWithLifecycle()
    val battleWorldIsIsekai by mainViewModel.battleWorldIsIsekai.collectAsStateWithLifecycle()
    val isInIsekaiBattle = inBattle && battleWorldIsIsekai == true

    // 启动时检测一次战斗状态（例如从遭遇战进入后重启 APP，仍处于战斗则强制进入）
    LaunchedEffect(Unit) {
        mainViewModel.refreshBattleState()
    }

    val notifPreBattleCheck by mainViewModel.preBattleCheck.collectAsStateWithLifecycle()
    val notifEnteringEncounter by mainViewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    val mailMonitorState by mainViewModel.mailMonitorState.collectAsStateWithLifecycle()
    val autoUpdateRelease by mainViewModel.autoUpdateRelease.collectAsStateWithLifecycle()
    var showNotifEncounterPreBattle by remember { mutableStateOf(false) }
    // 邮件直达优先权（高于战斗页面，方便测试战斗过程中收发邮件）
    var mailPriorityOverride by remember { mutableStateOf(pendingOpenMailToken > 0L) }

    val openMailWithPriority: () -> Unit = {
        mailPriorityOverride = true
        navController.navigate(Screen.BazaarMoogleMail.route) {
            launchSingleTop = true
        }
    }

    // 收到新的邮件跳转请求时，立刻锁定优先权（即使仍在 Start/Battle 路由），防止被战斗强制跳转抢占
    LaunchedEffect(pendingOpenMailToken) {
        if (pendingOpenMailToken > 0L) {
            mailPriorityOverride = true
        }
    }

    // 战斗结束后自动释放邮件覆盖标记
    LaunchedEffect(inBattle) {
        if (!inBattle) {
            mailPriorityOverride = false
        }
    }

    // 主动触发进入战斗（例如在「设置 → 守护监控」页点击进入遭遇战）时，强制退出设置页直达战斗界面
    LaunchedEffect(forceOpenBattleToken) {
        if (forceOpenBattleToken > 0L) {
            val curRoute = currentDestination?.route
            if (curRoute != Screen.Battle.route) {
                mainViewModel.recordBattleReturnRoute(curRoute)
                showNotifEncounterPreBattle = false
                mailPriorityOverride = false
                navController.navigate(Screen.Battle.route) {
                    popUpTo(navController.graph.id) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    // 战斗中默认强制进入战斗页面；允许在战斗中访问「应用设置」各页面，以及主动打开的「莫古力邮局」
    LaunchedEffect(inBattle, mailPriorityOverride, pendingOpenMailToken, currentDestination?.route) {
        val curRoute = currentDestination?.route
        val allowedDuringBattle = curRoute == Screen.Battle.route ||
            curRoute?.startsWith("settings/") == true ||
            (mailPriorityOverride && curRoute == Screen.BazaarMoogleMail.route)
        if (inBattle && !allowedDuringBattle && pendingOpenMailToken == 0L) {
            mainViewModel.recordBattleReturnRoute(curRoute)
            showNotifEncounterPreBattle = false
            navController.navigate(Screen.Battle.route) {
                popUpTo(navController.graph.id) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    // 长按图标快捷方式 / 新邮件通知直达莫古力邮局（优先级高于战斗页面）
    LaunchedEffect(pendingOpenMailToken, currentDestination?.route) {
        if (pendingOpenMailToken == 0L) return@LaunchedEffect
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (curRoute == Screen.Start.route || curRoute == Screen.Login.route || curRoute == Screen.Onboarding.route) {
            return@LaunchedEffect
        }
        mailPriorityOverride = true
        onConsumeOpenMail()
        if (curRoute != Screen.BazaarMoogleMail.route) {
            navController.navigate(Screen.BazaarMoogleMail.route) {
                launchSingleTop = true
            }
        }
    }

    // 各类功能通知（怪物实验室送礼 / 训练完成 / 彩票开奖等）点击直达对应页面
    LaunchedEffect(pendingNavigateRoute, currentDestination?.route, inBattle) {
        val req = pendingNavigateRoute ?: return@LaunchedEffect
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (curRoute == Screen.Start.route || curRoute == Screen.Login.route || curRoute == Screen.Onboarding.route) {
            return@LaunchedEffect
        }
        onConsumeNavigateRoute()
        if (!inBattle && curRoute != req.first) {
            navController.navigate(req.first) {
                launchSingleTop = true
            }
        }
    }

    // 启动进入主界面后静默自动检测更新（6 小时冷却，战斗中不打扰）
    LaunchedEffect(currentDestination?.route, inBattle) {
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (inBattle) return@LaunchedEffect
        if (curRoute == Screen.Start.route || curRoute == Screen.Login.route || curRoute == Screen.Onboarding.route) {
            return@LaunchedEffect
        }
        mainViewModel.maybeAutoCheckUpdate()
    }

    autoUpdateRelease?.takeIf { !inBattle }?.let { rel ->
        AlertDialog(
            onDismissRequest = { mainViewModel.dismissAutoUpdateDialog() },
            title = {
                Text(
                    text = stringResource(
                        R.string.about_update_available,
                        rel.tagName,
                        if (rel.isPrerelease) " (Beta)" else "",
                    ),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.about_update_dialog_current, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (rel.notes.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = rel.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                mainViewModel.dismissAutoUpdateDialog()
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.htmlUrl)))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.about_update_view_release), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!rel.apkDownloadUrl.isNullOrBlank()) {
                            Button(
                                onClick = {
                                    mainViewModel.dismissAutoUpdateDialog()
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.apkDownloadUrl)))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.about_update_download_apk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { mainViewModel.ignoreAutoUpdateRelease(rel.tagName) }) {
                    Text(stringResource(R.string.about_update_ignore_version))
                }
            },
            confirmButton = {
                TextButton(onClick = { mainViewModel.dismissAutoUpdateDialog() }) {
                    Text(stringResource(R.string.about_update_later))
                }
            },
        )
    }

    // 全局应用内新邮件弹窗（支持预览正文、快速回复、或直接进入邮局；优先级高于战斗）
    NewMailPopupDialog(
        state = mailMonitorState,
        onPreviewMail = { mainViewModel.loadMailPopupPreview(it) },
        onClosePreview = { mainViewModel.closeMailPopupPreview() },
        onSendQuickReply = { detail, body, onSuccess ->
            mainViewModel.sendMailQuickReply(detail, body, onSuccess)
        },
        onOpenMailScreen = openMailWithPriority,
        onDismiss = { mainViewModel.dismissMailPopup() },
    )

    // 点击遭遇战通知：等待路由离开 Start/Login/Onboarding 后弹出战前准备确认框。
    // 若当前在「异世界」战斗中，允许弹出确认框并直接切入主世界遭遇战（打完后再自动回到异世界战斗）。
    LaunchedEffect(pendingEnterEncounter, currentDestination?.route, inBattle, isInIsekaiBattle) {
        if (!pendingEnterEncounter) return@LaunchedEffect
        val curRoute = currentDestination?.route ?: return@LaunchedEffect
        if (curRoute == Screen.Start.route || curRoute == Screen.Login.route || curRoute == Screen.Onboarding.route) {
            return@LaunchedEffect
        }
        onConsumeEnterEncounter()
        if (curRoute == Screen.DebugBattleTest.route) {
            return@LaunchedEffect
        }
        if ((inBattle || curRoute == Screen.Battle.route) && !isInIsekaiBattle) {
            return@LaunchedEffect
        }
        showNotifEncounterPreBattle = true
    }

    if (showNotifEncounterPreBattle && (!inBattle || isInIsekaiBattle)) {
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
    val isIsekai = com.hv.pocket.core.data.preferences.LocalIsIsekai.current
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
    val nonWorldReloadRoutes = setOf(
        Screen.Start.route,
        Screen.Onboarding.route,
        Screen.Login.route,
        Screen.LoginProxy.route,
        Screen.Battle.route,
        Screen.DebugBattleTest.route,
        Screen.DebugRiddleTest.route,
        Screen.CharacterStats.route,
        Screen.SettingsHome.route,
    )
    var lastObservedWorld by remember { mutableStateOf(isIsekai) }
    LaunchedEffect(isIsekai, currentDestination?.route, inBattle) {
        val worldChanged = isIsekai != lastObservedWorld
        if (worldChanged) lastObservedWorld = isIsekai
        if (inBattle) return@LaunchedEffect
        val route = currentDestination?.route ?: return@LaunchedEffect
        val fallback = when {
            worldChanged && route !in nonWorldReloadRoutes && route in TAB_SWITCH_ROUTES -> Screen.CharacterStats.route
            isIsekai && route in unavailableCharacterRoutes -> Screen.CharacterStats.route
            isIsekai && route in unavailableBazaarRoutes -> bazaarHomeRoute
            !isIsekai && route == Screen.BattleTower.route -> Screen.BattleArena.route
            else -> return@LaunchedEffect
        }
        navController.navigate(fallback) {
            if (fallback == Screen.CharacterStats.route) {
                popUpTo(navController.graph.id) { inclusive = true }
            } else {
                popUpTo(Screen.CharacterStats.route) { inclusive = false }
            }
            launchSingleTop = true
        }
    }

    val showBottomBar = !inBattle && (currentDestination?.hierarchy?.none { dest ->
        dest.route in HIDE_BOTTOM_BAR_ROUTES
    } ?: false)
    val currentRoute = currentDestination?.route
    val isLandscape = LocalIsLandscape.current
    val uiRotationTarget = LocalUiRotationTarget.current
    val isSideways = kotlin.math.abs(uiRotationTarget) == 90
    val isNativeLandscape = isLandscape && !isSideways
    val displayRotation = LocalDisplayRotation.current
    val mainNavOnLeft = displayRotation == android.view.Surface.ROTATION_270
    val isBattleRoute = inBattle || currentRoute == Screen.Battle.route || currentRoute == Screen.DebugBattleTest.route
    val landscapeSubTabs = rememberLandscapeSubTabs(
        currentDestination = currentDestination,
        uiLayoutConfig = uiLayoutConfig,
    )
    val onSubTabClick: (LandscapeSubTab) -> Unit = { tab ->
        if (currentRoute != tab.route) {
            if (tab.route == Screen.CharacterStats.route) {
                navController.navigate(Screen.CharacterStats.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            } else if (!navController.popBackStack(tab.route, inclusive = false)) {
                navController.navigate(tab.route) {
                    popUpTo(tab.popUpToRoute) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    val onNavItemClick: (BottomNavItem) -> Unit = { item ->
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
                UiLayoutConfig.BATTLE_TOWER -> Screen.BattleTower.route
                UiLayoutConfig.BATTLE_ROB -> Screen.BattleRingOfBlood.route
                UiLayoutConfig.BATTLE_GRINDFEST -> Screen.BattleGrindFest.route
                UiLayoutConfig.BATTLE_ITEM_WORLD -> Screen.BattleItemWorld.route
                else -> Screen.BattleArena.route
            }
            Screen.SettingsGraph -> Screen.SettingsHome.route
            else -> item.screen.route
        }
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                if (targetRoute == Screen.CharacterStats.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                } else {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                }
                launchSingleTop = true
            }
        }
    }

    CompositionLocalProvider(LocalUiLayoutConfig provides uiLayoutConfig) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // 相机式旋转横握（±90°）时，二级标签卡固定在手机物理顶部，文字逐字原地旋转
            if (showBottomBar && isSideways && landscapeSubTabs.isNotEmpty()) {
                HentaiverseTopSubTabBar(
                    tabs = landscapeSubTabs,
                    onTabClick = onSubTabClick,
                )
            }
        },
        bottomBar = {
            // 竖屏与相机式旋转模式：4 个主页面按钮保持在底部；原生横屏模式改由两侧纤细侧栏承载
            if (showBottomBar && !isNativeLandscape) {
                HentaiverseBottomBar(
                    items = bottomNavItems,
                    currentDestination = currentDestination,
                    onItemClick = onNavItemClick,
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (isNativeLandscape) Modifier.displayCutoutPadding() else Modifier),
        ) {
            if (showBottomBar && isNativeLandscape) {
                if (mainNavOnLeft) {
                    HentaiverseNavigationRail(
                        items = bottomNavItems,
                        currentDestination = currentDestination,
                        onItemClick = onNavItemClick,
                    )
                    VerticalDivider()
                } else if (landscapeSubTabs.isNotEmpty()) {
                    HentaiverseSlimSubTabRail(
                        tabs = landscapeSubTabs,
                        indicatorOnEnd = true,
                        onTabClick = onSubTabClick,
                    )
                    VerticalDivider()
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .rotateViewportWithDevice(active = !isBattleRoute && !isNativeLandscape),
            ) {
        NavHost(
            navController = navController,
            startDestination = Screen.Start.route,
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                if (initialState.destination.route == Screen.Start.route ||
                    isTabSwitchTransition(initialState.destination.route, targetState.destination.route)
                ) {
                    fadeIn(animationSpec = tween(TAB_FADE_DURATION))
                } else {
                    fadeIn(animationSpec = tween(NAV_ANIM_DURATION)) +
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(NAV_ANIM_DURATION),
                        )
                }
            },
            exitTransition = {
                if (initialState.destination.route == Screen.Start.route ||
                    isTabSwitchTransition(initialState.destination.route, targetState.destination.route)
                ) {
                    fadeOut(animationSpec = tween(TAB_FADE_DURATION))
                } else {
                    fadeOut(animationSpec = tween(NAV_ANIM_DURATION)) +
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(NAV_ANIM_DURATION),
                        )
                }
            },
            popEnterTransition = {
                if (isTabSwitchTransition(initialState.destination.route, targetState.destination.route)) {
                    fadeIn(animationSpec = tween(TAB_FADE_DURATION))
                } else {
                    fadeIn(animationSpec = tween(NAV_ANIM_DURATION)) +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(NAV_ANIM_DURATION)) +
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(NAV_ANIM_DURATION),
                        )
                }
            },
            popExitTransition = {
                if (isTabSwitchTransition(initialState.destination.route, targetState.destination.route)) {
                    fadeOut(animationSpec = tween(TAB_FADE_DURATION))
                } else {
                    fadeOut(animationSpec = tween(NAV_ANIM_DURATION)) +
                        scaleOut(targetScale = 0.88f, animationSpec = tween(NAV_ANIM_DURATION)) +
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(NAV_ANIM_DURATION),
                        )
                }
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
                            launchSingleTop = true
                        }
                    }
                )
            }

            // ── Standalone Equipment Detail (外部 Deep Link 由 MainActivity pendingEquipDeepLink 统一路由) ─
            composable(
                route = Screen.EquipmentDetail.route,
                arguments = listOf(
                    navArgument("eid") { type = NavType.StringType },
                    navArgument("key") { type = NavType.StringType },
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
                val launchedFromDebug =
                    navController.previousBackStackEntry?.destination?.route == Screen.SettingsDebugMenu.route
                OnboardingScreen(
                    onFinished = {
                        if (launchedFromDebug) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Screen.AuthGraph.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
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
                        // 主页防误触：第一次返回弹提示，2 秒内再次返回退出应用（确保永远不会被残留旧栈弹回战斗入口）
                        val context = LocalContext.current
                        val exitPrompt = stringResource(R.string.common_press_back_again_exit)
                        var readyToExit by remember { mutableStateOf(false) }
                        val hasStaleUnderneath = navController.previousBackStackEntry != null
                        LaunchedEffect(readyToExit) {
                            if (readyToExit) {
                                delay(2_000L)
                                readyToExit = false
                            }
                        }
                        BackHandler(enabled = !readyToExit || hasStaleUnderneath) {
                            if (!readyToExit) {
                                readyToExit = true
                                Toast.makeText(context, exitPrompt, Toast.LENGTH_SHORT).show()
                            } else {
                                (context as? android.app.Activity)?.finish()
                            }
                        }
                        CharacterStatsScreen(navController)
                    }
                    composable(Screen.CharacterEquipment.route) {
                        HierarchicalBackHandler(navController, Screen.CharacterStats.route)
                        CharacterEquipmentScreen(navController)
                    }
                    composable(Screen.LoadoutAdvisor.route) {
                        LoadoutAdvisorScreen(navController)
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
                        if (inBattle && mailPriorityOverride) {
                            BackHandler {
                                mailPriorityOverride = false
                                navController.navigate(Screen.Battle.route) {
                                    popUpTo(navController.graph.id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            Column(Modifier.fillMaxSize()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            mailPriorityOverride = false
                                            navController.navigate(Screen.Battle.route) {
                                                popUpTo(navController.graph.id) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                ) {
                                    Text(
                                        text = stringResource(R.string.mail_return_to_battle_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                Box(Modifier.weight(1f)) {
                                    BazaarMoogleMailScreen(navController)
                                }
                            }
                        } else {
                            HierarchicalBackHandler(navController, bazaarHomeRoute)
                            BazaarMoogleMailScreen(navController)
                        }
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
                    composable(Screen.BattleTower.route) {
                        HierarchicalBackHandler(navController, Screen.BattleArena.route)
                        if (isIsekai) BattleTowerScreen(navController)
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
                    composable(Screen.BattleHistory.route) {
                        BattleHistoryScreen(navController)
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
                    composable(Screen.SettingsBackup.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        BackupSettingsScreen(navController)
                    }
                    composable(Screen.SettingsLanguage.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        SettingsHomeScreen(navController)
                    }
                    composable(Screen.SettingsAccount.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        AccountSettingsScreen(navController)
                    }
                    composable(Screen.SettingsDaemon.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        DaemonSettingsScreen(navController)
                    }
                    composable(Screen.SettingsAbout.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsHome.route)
                        AboutSettingsScreen(navController)
                    }
                    composable(Screen.SettingsHelp.route) {
                        HierarchicalBackHandler(navController, Screen.SettingsAbout.route)
                        HelpGuideSettingsScreen(navController)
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
            if (showBottomBar && isNativeLandscape) {
                if (mainNavOnLeft && landscapeSubTabs.isNotEmpty()) {
                    VerticalDivider()
                    HentaiverseSlimSubTabRail(
                        tabs = landscapeSubTabs,
                        indicatorOnEnd = false,
                        onTabClick = onSubTabClick,
                    )
                } else if (!mainNavOnLeft) {
                    VerticalDivider()
                    HentaiverseNavigationRail(
                        // 逆时针横屏（ROTATION_90）时，竖屏底栏左→右物理映射到右侧栏的下→上
                        items = bottomNavItems.asReversed(),
                        currentDestination = currentDestination,
                        onItemClick = onNavItemClick,
                    )
                }
            }
        }
    }
    }
}

/**
 * 置于各路由 composable 内部、页面组件之前：
 *  - 当返回栈上一项已经是 [parentRoute] 时不拦截返回手势，把控制权交还给 NavController 原生处理，
 *    确保 Android 14/15 预测性返回（Predictive Back）跟手缩放动画在所有子页面完整生效；
 *  - 仅在跨栏位跳转导致上一项不是 [parentRoute] 时才介入，保证严格按「子页 → 大类目首页 → 角色主页」返回。
 */
@Composable
private fun HierarchicalBackHandler(
    navController: androidx.navigation.NavController,
    parentRoute: String,
) {
    val prevRoute = navController.previousBackStackEntry?.destination?.route
    val needsOverride = prevRoute != parentRoute
    BackHandler(enabled = needsOverride) {
        navController.navigate(parentRoute) {
            if (parentRoute == Screen.CharacterStats.route) {
                popUpTo(navController.graph.id) { inclusive = true }
            } else {
                popUpTo(Screen.CharacterStats.route) { inclusive = false }
            }
            launchSingleTop = true
        }
    }
}

private data class LandscapeSubTab(
    val label: String,
    val route: String,
    val selected: Boolean,
    val popUpToRoute: String,
)

@Composable
private fun rememberLandscapeSubTabs(
    currentDestination: NavDestination?,
    uiLayoutConfig: UiLayoutConfig,
): List<LandscapeSubTab> {
    val route = currentDestination?.route ?: return emptyList()
    val inCharacter = currentDestination.hierarchy.any { it.route == Screen.CharacterGraph.route }
    val inBazaar = currentDestination.hierarchy.any { it.route == Screen.BazaarGraph.route }
    val inBattle = currentDestination.hierarchy.any { it.route == Screen.BattleGraph.route }
    return when {
        inCharacter -> {
            uiLayoutConfig.normalizedCharacterTabs().map { key ->
                val (labelRes, targetRoute) = when (key) {
                    UiLayoutConfig.CHAR_STATS -> R.string.character_tab_stats to Screen.CharacterStats.route
                    UiLayoutConfig.CHAR_EQUIPMENT -> R.string.character_tab_equipment to Screen.CharacterEquipment.route
                    UiLayoutConfig.CHAR_ABILITIES -> R.string.character_tab_abilities to Screen.CharacterAbilities.route
                    UiLayoutConfig.CHAR_TRAINING -> R.string.character_tab_training to Screen.CharacterTraining.route
                    UiLayoutConfig.CHAR_INVENTORY -> R.string.character_tab_inventory to Screen.CharacterInventory.route
                    UiLayoutConfig.CHAR_HATH_PERKS -> R.string.character_tab_hath_perks to Screen.CharacterHathPerks.route
                    UiLayoutConfig.CHAR_SETTINGS -> R.string.character_tab_settings to Screen.CharacterSettings.route
                    else -> R.string.character_tab_stats to Screen.CharacterStats.route
                }
                LandscapeSubTab(
                    label = stringResource(labelRes),
                    route = targetRoute,
                    selected = route == targetRoute,
                    popUpToRoute = Screen.CharacterStats.route,
                )
            }
        }
        inBazaar -> {
            val ordered = uiLayoutConfig.normalizedBazaarTabs()
            val firstRoute = bazaarRouteForKey(ordered.firstOrNull())
            ordered.map { key ->
                val labelRes = when (key) {
                    UiLayoutConfig.BAZAAR_MONSTER_LAB -> R.string.bazaar_tab_monsterlab
                    UiLayoutConfig.BAZAAR_ITEM_SHOP -> R.string.bazaar_tab_itemshop
                    UiLayoutConfig.BAZAAR_SHRINE -> R.string.bazaar_tab_shrine
                    UiLayoutConfig.BAZAAR_MARKET -> R.string.bazaar_tab_market
                    UiLayoutConfig.BAZAAR_ARMORY -> R.string.bazaar_tab_armory
                    UiLayoutConfig.BAZAAR_MAIL -> R.string.bazaar_tab_mail
                    UiLayoutConfig.BAZAAR_LOTTERY -> R.string.bazaar_tab_lottery
                    UiLayoutConfig.BAZAAR_EXCHANGE -> R.string.bazaar_tab_exchange
                    else -> R.string.bazaar_tab_monsterlab
                }
                val targetRoute = bazaarRouteForKey(key)
                val isSelected = route == targetRoute ||
                    (key == UiLayoutConfig.BAZAAR_LOTTERY &&
                        (route == Screen.BazaarWeaponLottery.route || route == Screen.BazaarArmorLottery.route))
                LandscapeSubTab(
                    label = stringResource(labelRes),
                    route = targetRoute,
                    selected = isSelected,
                    popUpToRoute = firstRoute,
                )
            }
        }
        inBattle -> {
            uiLayoutConfig.normalizedBattleTabs().map { key ->
                val field = when (key) {
                    UiLayoutConfig.BATTLE_TOWER -> com.hv.pocket.feature.battle.presentation.Battlefield.TOWER
                    UiLayoutConfig.BATTLE_ROB -> com.hv.pocket.feature.battle.presentation.Battlefield.RING_OF_BLOOD
                    UiLayoutConfig.BATTLE_GRINDFEST -> com.hv.pocket.feature.battle.presentation.Battlefield.GRINDFEST
                    UiLayoutConfig.BATTLE_ITEM_WORLD -> com.hv.pocket.feature.battle.presentation.Battlefield.ITEM_WORLD
                    else -> com.hv.pocket.feature.battle.presentation.Battlefield.ARENA
                }
                LandscapeSubTab(
                    label = stringResource(field.labelRes),
                    route = field.screen.route,
                    selected = route == field.screen.route,
                    popUpToRoute = Screen.CharacterStats.route,
                )
            }
        }
        else -> emptyList()
    }
}

private fun bazaarRouteForKey(key: String?): String = when (key) {
    UiLayoutConfig.BAZAAR_ITEM_SHOP -> Screen.BazaarItemShop.route
    UiLayoutConfig.BAZAAR_SHRINE -> Screen.BazaarShrine.route
    UiLayoutConfig.BAZAAR_MARKET -> Screen.BazaarMarket.route
    UiLayoutConfig.BAZAAR_ARMORY -> Screen.BazaarArmory.route
    UiLayoutConfig.BAZAAR_MAIL -> Screen.BazaarMoogleMail.route
    UiLayoutConfig.BAZAAR_LOTTERY -> Screen.BazaarWeaponLottery.route
    UiLayoutConfig.BAZAAR_EXCHANGE -> Screen.BazaarCurrencyExchange.route
    else -> Screen.BazaarMonsterLab.route
}

/**
 * 原生横屏模式下的二级标签侧栏（76dp 宽，纯平无胶囊按钮 + 内侧 3dp 选中指示条 + 横向精炼文字）。
 * 横向文字每个标签仅占 1 行高度，7~8 个子标签在横屏下可一屏完整展示、清爽不挤；
 * 挖孔避让已由外层 Row 统一处理，不再挤压本栏宽度。
 */
private fun formatLandscapeRailLabel(label: String): String = when (label) {
    "怪物实验室" -> "怪物\n实验室"
    "莫古力邮局" -> "莫古力\n邮局"
    else -> label
}

@Composable
private fun HentaiverseSlimSubTabRail(
    tabs: List<LandscapeSubTab>,
    indicatorOnEnd: Boolean,
    onTabClick: (LandscapeSubTab) -> Unit,
) {
    val distributeEvenly = tabs.size <= 5
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight().width(88.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (distributeEvenly) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(vertical = 8.dp),
            verticalArrangement = if (distributeEvenly) Arrangement.SpaceEvenly else Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { tab ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (distributeEvenly) {
                                Modifier.weight(1f)
                            } else {
                                Modifier.heightIn(min = 48.dp)
                            },
                        )
                        .clickable { onTabClick(tab) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!indicatorOnEnd) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(if (tab.selected) 26.dp else 0.dp),
                        ) {
                            if (tab.selected) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {}
                            }
                        }
                    }
                    Surface(
                        color = if (tab.selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            Color.Transparent
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 5.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = formatLandscapeRailLabel(tab.label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (tab.selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (tab.selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (indicatorOnEnd) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(if (tab.selected) 26.dp else 0.dp),
                        ) {
                            if (tab.selected) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 原生横屏模式下的 4 按钮主导航侧栏（60dp 宽，与竖屏底栏保持统一的图标 + 文字紧凑风格）。
 */
@Composable
private fun HentaiverseNavigationRail(
    items: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onItemClick: (BottomNavItem) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight().width(60.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items.forEach { item ->
                val selected = currentDestination?.hierarchy?.any { it.route == item.screen.route } ?: false
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onItemClick(item) },
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = stringResource(item.labelResId),
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = stringResource(item.labelResId),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 锁定竖屏横握时的物理顶部标签栏：直接复用与竖屏完全一致的 [HvSubTabRow]（无任何按钮/胶囊变形），
 * 仅由内部的 [RotatableGlyphText] 让文字逐字原地旋转 ±90°，做到视觉无损切换。
 */
@Composable
private fun HentaiverseTopSubTabBar(
    tabs: List<LandscapeSubTab>,
    onTabClick: (LandscapeSubTab) -> Unit,
) {
    val selectedIdx = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            HvSubTabRow(
                tabs = tabs.map { it.label },
                selectedIndex = selectedIdx,
                onTabSelected = { idx ->
                    tabs.getOrNull(idx)?.let(onTabClick)
                },
                scrollable = tabs.size > 4,
                contentWeighted = tabs.size <= 4,
                rotateLabels = true,
            )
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
                    // 图标 + 文字作为一个整体原地旋转（相机式自转），横握时保持正向可读
                    Column(
                        modifier = Modifier.rotateWithDevice(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = stringResource(item.labelResId),
                        )
                        Text(
                            text = stringResource(item.labelResId),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                },
                alwaysShowLabel = false,
            )
        }
    }
}

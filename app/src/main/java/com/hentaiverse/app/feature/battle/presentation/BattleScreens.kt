package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.AdaptiveTwoColumnContainer
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipFilterEmptyState
import com.hentaiverse.app.core.ui.components.EquipmentFilterSortBar
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.components.rememberFilteredEquipment
import com.hentaiverse.app.feature.battle.data.ArenaChallenge
import com.hentaiverse.app.feature.battle.data.BattleEntryAction
import com.hentaiverse.app.feature.battle.data.ItemWorldEquipItem
import com.hentaiverse.app.feature.character.data.EquipFilterState
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.navigation.Screen

@Composable
internal fun BattleSubTabRow(navController: NavController, selected: Battlefield) {
    // 横屏双列模式下，二级标签卡由 NavHost 侧边栏统一展示，不再占用顶部高度
    if (com.hentaiverse.app.core.ui.layout.LocalIsLandscape.current) return
    val orderedKeys = com.hentaiverse.app.core.data.preferences.LocalUiLayoutConfig.current.normalizedBattleTabs()
    val orderedFields = orderedKeys.map { key ->
        when (key) {
            com.hentaiverse.app.core.data.preferences.UiLayoutConfig.BATTLE_TOWER -> Battlefield.TOWER
            com.hentaiverse.app.core.data.preferences.UiLayoutConfig.BATTLE_ROB -> Battlefield.RING_OF_BLOOD
            com.hentaiverse.app.core.data.preferences.UiLayoutConfig.BATTLE_GRINDFEST -> Battlefield.GRINDFEST
            com.hentaiverse.app.core.data.preferences.UiLayoutConfig.BATTLE_ITEM_WORLD -> Battlefield.ITEM_WORLD
            else -> Battlefield.ARENA
        }
    }
    val tabs = orderedFields.map { stringResource(it.labelRes) }
    val displaySelected = orderedFields.indexOf(selected).coerceAtLeast(0)
    // 长标题多分配空间，缩短其余标签留白，保持所有战斗入口单行同屏。
    HvSubTabRow(tabs, displaySelected, contentWeighted = true, onTabSelected = { displayIndex ->
        val targetField = orderedFields.getOrNull(displayIndex) ?: return@HvSubTabRow
        if (targetField == selected) return@HvSubTabRow
        selected.destinationAt(targetField.ordinal)?.let { destination ->
            if (navController.currentDestination?.route != selected.screen.route) return@let
            if (!navController.popBackStack(destination.route, inclusive = false)) {
                navController.navigate(destination.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    })
}

@Composable
internal fun OfficialBattleLobbyButton(battlefield: Battlefield) {
    val uriHandler = LocalUriHandler.current
    val isIsekai = com.hentaiverse.app.core.data.preferences.LocalIsIsekai.current
    var confirmOpen by rememberSaveable { mutableStateOf(false) }
    var openFailed by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(battlefield.labelRes)

    OutlinedButton(onClick = { confirmOpen = true; openFailed = false }) {
        Text(stringResource(R.string.battle_lobby_open))
    }
    if (openFailed) {
        Text(stringResource(R.string.battle_lobby_open_failed), color = MaterialTheme.colorScheme.error)
    }
    if (confirmOpen) {
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text(stringResource(R.string.battle_lobby_confirm_title, title)) },
            text = { Text(stringResource(R.string.battle_lobby_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOpen = false
                    try {
                        uriHandler.openUri(battlefield.lobbyUrl(isIsekai))
                    } catch (_: IllegalArgumentException) {
                        openFailed = true
                    }
                }) { Text(stringResource(R.string.battle_lobby_confirm_open)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun LobbyErrorBanner(errorMessage: String?, fallbackMessage: BattleMessage?) {
    val raw = errorMessage ?: fallbackMessage?.localizedText() ?: return
    val text = if (raw.contains("no challenges available at your level", ignoreCase = true)) {
        stringResource(R.string.battle_rob_no_challenges_at_level)
    } else {
        raw
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Text(
            text = text,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

// ─── Ring of Blood (ss=rb) ───────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleRingOfBloodScreen(
    navController: NavController,
    viewModel: BattleLobbyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val robPage = uiState.robPage
    var pendingChallenge by remember { mutableStateOf<ArenaChallenge?>(null) }

    LaunchedEffect(Unit) { viewModel.loadRingOfBlood() }

    pendingChallenge?.let { ch ->
        PreBattleConfirmDialog(
            title = battleLobbyTerm(ch.name),
            details = "${ch.minLevel} · ${battleLobbyTerm(ch.entryCost)}",
            isEntering = uiState.isEntering,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                pendingChallenge = null
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                pendingChallenge = null
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { pendingChallenge = null },
            onConfirm = {
                val action = ch.entryAction
                pendingChallenge = null
                if (action != null) viewModel.enterBattle(action) { viewModel.loadRingOfBlood() }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_battle)) },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.BattleHistory.route) }) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.battle_history_title))
                    }
                    IconButton(
                        onClick = { viewModel.loadRingOfBlood() },
                        enabled = !uiState.isLoading && !uiState.isEntering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BattleSubTabRow(navController, Battlefield.RING_OF_BLOOD)
            when {
                uiState.isLoading && robPage == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                else -> {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LobbyErrorBanner(uiState.errorMessage, uiState.fallbackMessage)
                        if (robPage != null && robPage.tokensOfBlood.isNotBlank()) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                Text(
                                    text = stringResource(R.string.battle_rob_tokens_balance, robPage.tokensOfBlood),
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        AdaptiveTwoColumnContainer(
                            items = robPage?.challenges.orEmpty(),
                            horizontalSpacing = 10.dp,
                            verticalSpacing = 10.dp,
                        ) { ch ->
                            ArenaChallengeCard(
                                ch = ch,
                                isEntering = uiState.isEntering,
                                onStartClick = { pendingChallenge = ch },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        OfficialBattleLobbyButton(Battlefield.RING_OF_BLOOD)
                    }
                }
            }
        }
    }
}

// ─── GrindFest (ss=gr) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleGrindFestScreen(
    navController: NavController,
    viewModel: BattleLobbyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val grPage = uiState.grindFestPage
    var confirmAction by remember { mutableStateOf<BattleEntryAction?>(null) }

    LaunchedEffect(Unit) { viewModel.loadGrindFest() }

    confirmAction?.let { action ->
        PreBattleConfirmDialog(
            title = stringResource(Battlefield.GRINDFEST.labelRes),
            details = stringResource(R.string.grindfest_stamina_cost),
            isEntering = uiState.isEntering,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                confirmAction = null
                navController.navigate(Screen.BazaarArmory.route)
            },
            onNavigateToInventory = {
                confirmAction = null
                navController.navigate(Screen.CharacterInventory.route)
            },
            onDismiss = { confirmAction = null },
            onConfirm = {
                confirmAction = null
                viewModel.enterBattle(action) { viewModel.loadGrindFest() }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_battle)) },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.BattleHistory.route) }) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.battle_history_title))
                    }
                    IconButton(
                        onClick = { viewModel.loadGrindFest() },
                        enabled = !uiState.isLoading && !uiState.isEntering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BattleSubTabRow(navController, Battlefield.GRINDFEST)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LobbyErrorBanner(uiState.errorMessage, uiState.fallbackMessage)
                Text(
                    stringResource(Battlefield.GRINDFEST.labelRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.grindfest_desc), style = MaterialTheme.typography.bodyMedium)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.grindfest_max_rounds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.grindfest_stamina_cost),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.grindfest_credit_reward),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val action = grPage?.entryAction
                Button(
                    onClick = { if (action != null) confirmAction = action },
                    enabled = grPage?.canStart == true && action != null && !uiState.isEntering && !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (uiState.isEntering || uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (uiState.isEntering) stringResource(R.string.battle_entering)
                        else stringResource(R.string.battle_enter_grindfest),
                    )
                }
                OfficialBattleLobbyButton(Battlefield.GRINDFEST)
            }
        }
    }
}

// ─── The Tower (ss=tw, Isekai-only) ──────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleTowerScreen(
    navController: NavController,
    viewModel: BattleLobbyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val twPage = uiState.towerPage
    var confirmAction by remember { mutableStateOf<BattleEntryAction?>(null) }

    val screenTitle = stringResource(Battlefield.TOWER.labelRes)
    val staminaCostText = stringResource(R.string.tower_stamina_cost)

    LaunchedEffect(Unit) { viewModel.loadTower() }

    confirmAction?.let { action ->
        PreBattleConfirmDialog(
            title = screenTitle,
            details = staminaCostText,
            isEntering = uiState.isEntering,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                confirmAction = null
                navController.navigate(Screen.BazaarArmory.route)
            },
            onNavigateToInventory = {
                confirmAction = null
                navController.navigate(Screen.CharacterInventory.route)
            },
            onDismiss = { confirmAction = null },
            onConfirm = {
                confirmAction = null
                viewModel.enterBattle(action) { viewModel.loadTower() }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_battle)) },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.BattleHistory.route) }) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.battle_history_title))
                    }
                    IconButton(
                        onClick = { viewModel.loadTower() },
                        enabled = !uiState.isLoading && !uiState.isEntering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BattleSubTabRow(navController, Battlefield.TOWER)
            Box(Modifier.fillMaxSize()) {
                TowerSilhouetteBackground(modifier = Modifier.fillMaxSize())
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LobbyErrorBanner(uiState.errorMessage, uiState.fallbackMessage)
                    Text(
                        screenTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.tower_desc),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (twPage?.towerStatus?.hasAny == true) {
                        TowerStatusCard(status = twPage.towerStatus)
                    } else if (twPage?.needsCustomFont == true) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "未开启 HV 自定义字体，无法读取塔楼排名与层数",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "异世界与主世界的游戏设置相互独立。点击下方按钮将自动为您开启当前世界的「Use Custom Font」（不改动其他设置）并刷新。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Button(
                                    onClick = { viewModel.enableCustomFontAndReloadTower() },
                                    enabled = !uiState.isEnablingCustomFont,
                                ) {
                                    if (uiState.isEnablingCustomFont) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("正在开启并刷新…")
                                    } else {
                                        Text("一键开启自定义字体并刷新")
                                    }
                                }
                            }
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                        ),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.tower_rounds),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                staminaCostText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.tower_reward),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val action = twPage?.entryAction
                    val towerLimitReached = twPage?.towerStatus?.isDailyLimitReached == true
                    Button(
                        onClick = { if (action != null) confirmAction = action },
                        enabled = twPage?.canStart == true && !towerLimitReached && action != null && !uiState.isEntering && !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.isEntering || uiState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                uiState.isEntering -> stringResource(R.string.battle_entering)
                                twPage?.towerStatus?.isDailyAttemptsExhausted == true -> "今日挑战次数已满"
                                twPage?.towerStatus?.isDailyClearsExhausted == true -> "今日通关次数已满"
                                else -> stringResource(R.string.battle_enter_tower)
                            },
                        )
                    }
                    OfficialBattleLobbyButton(Battlefield.TOWER)
                }
            }
        }
    }
}

/**
 * 异世界塔楼实时状态卡：展示官网同款的排名、当前楼层与回合数、难度与怪物等级、今日挑战/通关次数。
 */
@Composable
private fun TowerStatusCard(status: com.hentaiverse.app.feature.battle.data.TowerStatus) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (status.currentFloor.isNotBlank() || status.ranking.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (status.currentFloor.isNotBlank()) {
                        Column {
                            Text(
                                text = stringResource(R.string.tower_floor_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            )
                            Text(
                                text = if (status.rounds.isNotBlank()) {
                                    stringResource(R.string.tower_floor_rounds_value, status.currentFloor, status.rounds)
                                } else {
                                    stringResource(R.string.tower_floor_value, status.currentFloor)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    if (status.ranking.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.tower_ranking_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            )
                            val rankText = if (status.ranking.equals("Unranked", ignoreCase = true)) {
                                stringResource(R.string.tower_unranked)
                            } else {
                                status.ranking
                            }
                            Text(
                                text = rankText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            if (status.difficulty.isNotBlank() || status.monsterLevel.isNotBlank()) {
                val diffLabel = status.difficulty.takeIf { it.isNotBlank() }?.let { battleLobbyTerm(it) }.orEmpty()
                val lvLabel = status.monsterLevel.takeIf { it.isNotBlank() }?.let { "Lv.$it" }.orEmpty()
                val combined = listOf(diffLabel, lvLabel).filter { it.isNotBlank() }.joinToString(" · ")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tower_monster_level_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Text(
                        text = combined,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (status.dailyAttempts.isNotBlank() || status.dailyClears.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (status.dailyAttempts.isNotBlank()) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.tower_daily_attempts_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = status.dailyAttempts,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    if (status.dailyClears.isNotBlank()) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.tower_daily_clears_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = status.dailyClears,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 异世界塔楼背景虚影：低透明度哥特尖塔剪影 + 微弱星辉光晕 + 拱窗微光，
 * 贴合异世界星空主题且不干扰前景文案可读性。
 */
@Composable
private fun TowerSilhouetteBackground(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.72f
        val towerW = minOf(w * 0.42f, h * 0.36f).coerceAtLeast(110f)
        val baseY = h
        val spireTipY = (h * 0.10f).coerceAtLeast(24f)

        // 背景星辉光晕
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.14f),
                    secondary.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = Offset(cx, spireTipY + (baseY - spireTipY) * 0.32f),
                radius = towerW * 1.45f,
            ),
            radius = towerW * 1.45f,
            center = Offset(cx, spireTipY + (baseY - spireTipY) * 0.32f),
        )

        val towerBrush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.16f),
                secondary.copy(alpha = 0.11f),
                primary.copy(alpha = 0.05f),
            ),
            startY = spireTipY,
            endY = baseY,
        )

        // 主塔尖顶
        val spirePath = Path().apply {
            moveTo(cx, spireTipY)
            lineTo(cx - towerW * 0.17f, spireTipY + (baseY - spireTipY) * 0.24f)
            lineTo(cx + towerW * 0.17f, spireTipY + (baseY - spireTipY) * 0.24f)
            close()
        }
        drawPath(spirePath, brush = towerBrush)

        // 上层塔身
        val upperTop = spireTipY + (baseY - spireTipY) * 0.23f
        val midTop = spireTipY + (baseY - spireTipY) * 0.46f
        val lowerTop = spireTipY + (baseY - spireTipY) * 0.68f

        drawRect(
            brush = towerBrush,
            topLeft = Offset(cx - towerW * 0.21f, upperTop),
            size = Size(towerW * 0.42f, midTop - upperTop),
        )

        // 中层塔身 + 两侧小尖塔
        drawRect(
            brush = towerBrush,
            topLeft = Offset(cx - towerW * 0.32f, midTop),
            size = Size(towerW * 0.64f, lowerTop - midTop),
        )
        listOf(-1f, 1f).forEach { dir ->
            val turretX = cx + dir * towerW * 0.36f
            val turretTip = midTop - (baseY - spireTipY) * 0.10f
            val turretPath = Path().apply {
                moveTo(turretX, turretTip)
                lineTo(turretX - towerW * 0.08f, midTop + 4f)
                lineTo(turretX + towerW * 0.08f, midTop + 4f)
                close()
            }
            drawPath(turretPath, brush = towerBrush)
            drawRect(
                brush = towerBrush,
                topLeft = Offset(turretX - towerW * 0.07f, midTop),
                size = Size(towerW * 0.14f, baseY - midTop),
            )
        }

        // 底层基座
        drawRect(
            brush = towerBrush,
            topLeft = Offset(cx - towerW * 0.46f, lowerTop),
            size = Size(towerW * 0.92f, baseY - lowerTop),
        )

        // 拱形微光窗
        val windowColor = primary.copy(alpha = 0.22f)
        val winW = towerW * 0.07f
        val winH = (baseY - spireTipY) * 0.055f
        listOf(
            Offset(cx - winW / 2f, upperTop + (midTop - upperTop) * 0.32f),
            Offset(cx - towerW * 0.16f - winW / 2f, midTop + (lowerTop - midTop) * 0.28f),
            Offset(cx + towerW * 0.16f - winW / 2f, midTop + (lowerTop - midTop) * 0.28f),
            Offset(cx - winW / 2f, midTop + (lowerTop - midTop) * 0.52f),
            Offset(cx - towerW * 0.22f - winW / 2f, lowerTop + (baseY - lowerTop) * 0.25f),
            Offset(cx + towerW * 0.22f - winW / 2f, lowerTop + (baseY - lowerTop) * 0.25f),
        ).forEach { pos ->
            drawRoundRect(
                color = windowColor,
                topLeft = pos,
                size = Size(winW, winH),
                cornerRadius = CornerRadius(winW / 2f, winW / 2f),
            )
        }

        // 塔尖周边微弱星点
        listOf(
            Triple(cx - towerW * 0.55f, spireTipY + 18f, 2.2f),
            Triple(cx + towerW * 0.45f, spireTipY + 34f, 1.8f),
            Triple(cx - towerW * 0.30f, spireTipY + 6f, 1.5f),
            Triple(cx + towerW * 0.28f, spireTipY + 14f, 2.0f),
            Triple(cx - towerW * 0.68f, midTop - 24f, 1.6f),
        ).forEach { (sx, sy, r) ->
            drawCircle(
                color = tertiary.copy(alpha = 0.26f),
                radius = r * density,
                center = Offset(sx, sy),
            )
        }
    }
}

// ─── Item World (ss=iw) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleItemWorldScreen(
    navController: NavController,
    viewModel: BattleLobbyViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val iwPage = uiState.itemWorldPage
    var pendingItem by remember { mutableStateOf<ItemWorldEquipItem?>(null) }

    LaunchedEffect(Unit) { viewModel.loadItemWorld() }

    pendingItem?.let { item ->
        PreBattleConfirmDialog(
            title = HvDictionary.equipment(item.name, language),
            details = listOf(item.upgradeText, item.seedCost).filter { it.isNotBlank() }.joinToString(" · "),
            isEntering = uiState.isEntering,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                pendingItem = null
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                pendingItem = null
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { pendingItem = null },
            onConfirm = {
                val action = item.entryAction
                pendingItem = null
                if (action != null) viewModel.enterBattle(action) { viewModel.loadItemWorld() }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_battle)) },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.BattleHistory.route) }) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.battle_history_title))
                    }
                    IconButton(
                        onClick = { viewModel.loadItemWorld() },
                        enabled = !uiState.isLoading && !uiState.isEntering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BattleSubTabRow(navController, Battlefield.ITEM_WORLD)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LobbyErrorBanner(uiState.errorMessage, uiState.fallbackMessage)

                // Official Item World intro card (collapsible to keep equipment list accessible)
                var introExpanded by remember { mutableStateOf(true) }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { introExpanded = !introExpanded },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.battle_itemworld_intro_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (introExpanded) {
                            Text(
                                text = stringResource(R.string.battle_itemworld_intro_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (iwPage != null && iwPage.availableSeeds.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(
                            text = stringResource(R.string.battle_itemworld_seeds, iwPage.availableSeeds),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }

                if (iwPage != null && iwPage.filters.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        iwPage.filters.forEach { filter ->
                            val filterLabel = when (filter.label.trim().lowercase()) {
                                "all" -> if (HvDictionary.isZh(language)) "全部" else filter.label
                                "equipped" -> if (HvDictionary.isZh(language)) "已装备" else filter.label
                                "new" -> if (HvDictionary.isZh(language)) "新获得" else filter.label
                                "one-handed", "1h" -> if (HvDictionary.isZh(language)) "单手武器" else filter.label
                                "two-handed", "2h" -> if (HvDictionary.isZh(language)) "双手武器" else filter.label
                                "staffs", "staff" -> if (HvDictionary.isZh(language)) "法杖" else filter.label
                                "shields", "shield" -> if (HvDictionary.isZh(language)) "盾牌" else filter.label
                                "cloth", "cloth armor" -> if (HvDictionary.isZh(language)) "布甲" else filter.label
                                "light", "light armor" -> if (HvDictionary.isZh(language)) "轻甲" else filter.label
                                "heavy", "heavy armor" -> if (HvDictionary.isZh(language)) "重甲" else filter.label
                                else -> HvDictionary.equipTerm(filter.label, language)
                            }
                            FilterChip(
                                selected = filter.isSelected,
                                onClick = { viewModel.loadItemWorld(filter.url) },
                                label = { Text(filterLabel) },
                            )
                        }
                    }
                }

                val iwItems = iwPage?.items.orEmpty()
                val activeIwFilterKey = iwPage?.filters?.firstOrNull { it.isSelected }?.url.orEmpty()
                var iwFilterState by remember { mutableStateOf(EquipFilterState()) }
                LaunchedEffect(activeIwFilterKey) {
                    if (iwFilterState.selectedPrefixes.isNotEmpty() || iwFilterState.selectedSuffixes.isNotEmpty()) {
                        iwFilterState = iwFilterState.copy(
                            selectedPrefixes = emptySet(),
                            selectedSuffixes = emptySet(),
                        )
                    }
                }
                val filteredIw = rememberFilteredEquipment(
                    items = iwItems,
                    filterState = iwFilterState,
                    language = language,
                    nameSelector = { it.name },
                    qualitySelector = { EquipmentQuality.fromName(it.name) },
                )

                if (iwItems.isNotEmpty()) {
                    EquipmentFilterSortBar(
                        state = iwFilterState,
                        facets = filteredIw.facets,
                        matchedCount = filteredIw.items.size,
                        totalCount = filteredIw.totalCount,
                        onStateChange = { iwFilterState = it },
                    )
                }

                when {
                    uiState.isLoading && iwPage == null -> {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    iwPage != null && iwItems.isEmpty() -> {
                        Card(Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.battle_itemworld_empty),
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    iwItems.isNotEmpty() && filteredIw.items.isEmpty() -> {
                        EquipFilterEmptyState(onReset = { iwFilterState = iwFilterState.reset() })
                    }
                    else -> {
                        AdaptiveTwoColumnContainer(
                            items = filteredIw.items,
                            horizontalSpacing = 10.dp,
                            verticalSpacing = 8.dp,
                        ) { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !uiState.isEntering && item.entryAction != null) {
                                    pendingItem = item
                                },
                                elevation = CardDefaults.cardElevation(1.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        EquipmentStyledName(
                                            rawName = item.name,
                                            quality = EquipmentQuality.fromName(item.name),
                                            language = language,
                                            nameStyle = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                        )
                                        val sub = listOf(item.upgradeText, item.seedCost).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (sub.isNotBlank()) {
                                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = { pendingItem = item },
                                        enabled = !uiState.isEntering && item.entryAction != null,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(stringResource(R.string.battle_enter_itemworld), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                OfficialBattleLobbyButton(Battlefield.ITEM_WORLD)
            }
        }
    }
}

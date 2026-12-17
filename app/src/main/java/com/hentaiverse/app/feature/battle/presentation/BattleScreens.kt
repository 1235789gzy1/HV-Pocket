package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                        uriHandler.openUri(battlefield.lobbyUrl)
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
    val text = errorMessage ?: fallbackMessage?.localizedText() ?: return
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
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.grindfest_max_rounds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.grindfest_stamina_cost), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.grindfest_credit_reward), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

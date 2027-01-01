package com.hv.pocket.feature.character.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.hv.pocket.feature.battle.presentation.PreBattleConfirmDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.AdaptiveTwoColumnContainer
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.ui.rotation.rotateDialogWithDevice
import com.hv.pocket.core.ui.rotation.rotateWithDevice
import com.hv.pocket.core.data.preferences.LocalUiLayoutConfig
import com.hv.pocket.core.data.preferences.UiLayoutConfig
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.LotteryDictZh
import com.hv.pocket.core.hv.i18n.SettingsDictZh
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.core.ui.theme.HvColors
import com.hv.pocket.feature.bazaar.data.BazaarLotteryPage
import com.hv.pocket.feature.character.data.AttributeExpCalculator
import com.hv.pocket.feature.character.data.CharacterOverviewPage
import com.hv.pocket.feature.character.data.CurrencyBalances
import com.hv.pocket.feature.character.data.GpUnit
import com.hv.pocket.feature.character.data.LevelProgressInfo
import com.hv.pocket.feature.character.data.PersonaOption
import com.hv.pocket.feature.character.data.PrimaryAttributeItem
import com.hv.pocket.feature.character.data.SettingsRadioOption
import com.hv.pocket.feature.character.data.StatEntry
import com.hv.pocket.feature.character.data.StatGroup
import java.text.NumberFormat
import com.hv.pocket.feature.news.data.EncounterRecord
import com.hv.pocket.feature.news.data.EncounterStatus
import com.hv.pocket.feature.news.data.NewsMonitorState
import com.hv.pocket.feature.news.presentation.DawnRewardCard
import com.hv.pocket.feature.news.presentation.EncounterCheckControls
import com.hv.pocket.feature.news.presentation.LocalDawnHomeSession
import com.hv.pocket.navigation.Screen
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSharedTopAppBar(
    navController: NavController,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    refreshEnabled: Boolean = true,
    sharedViewModel: CharacterStatsViewModel? = null,
    titleText: String? = null,
    extraActions: @Composable RowScope.() -> Unit = {},
) {
    val graphEntry = remember(navController, sharedViewModel) {
        if (sharedViewModel != null) null
        else runCatching { navController.getBackStackEntry(Screen.MainGraph.route) }.getOrNull()
            ?: runCatching { navController.getBackStackEntry(Screen.CharacterGraph.route) }.getOrNull()
    }
    val viewModel: CharacterStatsViewModel = sharedViewModel
        ?: if (graphEntry != null) hiltViewModel(graphEntry) else hiltViewModel()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val staminaDialog by viewModel.staminaDialog.collectAsStateWithLifecycle()
    val difficultyDialog by viewModel.difficultyDialog.collectAsStateWithLifecycle()
    val mailMonitorState by viewModel.mailMonitorState.collectAsStateWithLifecycle()
    val activeEquipmentSet by viewModel.activeEquipmentSet.collectAsStateWithLifecycle()
    val isIsekaiMode = com.hv.pocket.core.data.preferences.LocalIsIsekai.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val page = uiState.page ?: CharacterOverviewPage.PLACEHOLDER

    var showLevelDialog by remember { mutableStateOf(false) }
    var showWorldSwitchDialog by remember { mutableStateOf(false) }

    if (staminaDialog.isOpen) {
        StaminaRecoveryDialog(
            staminaText = page.stamina,
            staminaStatusText = page.staminaStatusText,
            staminaDrainWarning = page.staminaDrainWarning,
            language = language,
            dialogState = staminaDialog,
            onUseRestorative = { viewModel.useStaminaRestorative() },
            onDismiss = { viewModel.dismissStaminaDialog() },
        )
    }

    if (difficultyDialog.isOpen) {
        QuickDifficultyDialog(
            dialogState = difficultyDialog,
            personas = page.personas,
            language = language,
            onSelectSet = { setNum ->
                viewModel.switchEquipmentSetFromQuickDialog(setNum) {
                    onRefresh?.invoke()
                }
            },
            onSelectDifficulty = { viewModel.applyDifficulty(it) },
            onSelectPersona = { personaId ->
                viewModel.switchPersonaFromQuickDialog(personaId) {
                    onRefresh?.invoke()
                }
            },
            onDismiss = { viewModel.dismissDifficultyDialog() },
        )
    }

    if (showLevelDialog) {
        LevelProgressDialog(
            levelOnlyText = page.levelOnlyText,
            progress = page.computeLevelProgress(),
            onDismiss = { showLevelDialog = false },
        )
    }

    if (showWorldSwitchDialog) {
        WorldSwitchDialog(
            isCurrentlyIsekai = isIsekaiMode,
            seasonText = page.worldSeasonText,
            onConfirm = {
                showWorldSwitchDialog = false
                viewModel.switchWorld(!isIsekaiMode)
                if (navController.currentDestination?.route != Screen.CharacterStats.route) {
                    navController.navigate(Screen.CharacterStats.route) {
                        popUpTo(Screen.CharacterStats.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            },
            onDismiss = { showWorldSwitchDialog = false },
        )
    }

    TopAppBar(
        expandedHeight = 56.dp,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(titleText ?: stringResource(R.string.nav_character))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page.stamina.isNotBlank()) {
                        StatusChip(
                            label = "⚡ ${stringResource(R.string.status_stamina)}: ${page.stamina}",
                            containerColor = if (page.hasStaminaAbnormal) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (page.hasStaminaAbnormal) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            border = if (page.hasStaminaAbnormal) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                            } else null,
                            onClick = { viewModel.openStaminaDialog() },
                        )
                    }
                    if (page.difficultyName.isNotBlank()) {
                        val diffLabel = SettingsDictZh.challengeShortName(page.difficultyName, language)
                        val diffMult = SettingsDictZh.challengeMultiplier(page.difficultyName)
                        val setCircle = circledSetNumber(activeEquipmentSet)
                        val diffText = buildString {
                            append("⚔️ ")
                            append(diffLabel)
                            if (diffMult.isNotBlank()) {
                                append(" ")
                                append(diffMult)
                            }
                            append(" ")
                            append(setCircle)
                        }
                        StatusChip(
                            label = diffText,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = { viewModel.openDifficultyDialog() },
                        )
                    }
                    if (page.levelOnlyText.isNotBlank()) {
                        StatusChip(
                            label = page.levelOnlyText,
                            onClick = { showLevelDialog = true },
                        )
                    }
                    val worldLabel = if (isIsekaiMode) {
                        "✨ ${stringResource(R.string.world_isekai)}"
                    } else {
                        "🌍 ${stringResource(R.string.world_persistent)}"
                    }
                    StatusChip(
                        label = worldLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = { showWorldSwitchDialog = true },
                    )
                }
            }
        },
        actions = {
            extraActions()
            val unreadMailCount = mailMonitorState.unreadCount
            if (page.hasUnreadMail || unreadMailCount > 0) {
                IconButton(
                    onClick = {
                        navController.navigate(Screen.BazaarMoogleMail.route) {
                            popUpTo(Screen.CharacterStats.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                ) {
                    BadgedBox(
                        badge = {
                            Badge(containerColor = MaterialTheme.colorScheme.error) {
                                if (unreadMailCount > 0) {
                                    Text(unreadMailCount.toString())
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = SettingsDictZh.navbarWarning("You Got Mail", language),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (onRefresh != null) {
                IconButton(
                    onClick = onRefresh,
                    enabled = refreshEnabled,
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.common_refresh),
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

private fun circledSetNumber(setNumber: Int): String = when (setNumber) {
    1 -> "①"
    2 -> "②"
    3 -> "③"
    4 -> "④"
    5 -> "⑤"
    6 -> "⑥"
    7 -> "⑦"
    8 -> "⑧"
    9 -> "⑨"
    else -> "#$setNumber"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterStatsScreen(
    navController: NavController,
    viewModel: CharacterStatsViewModel = hiltViewModel(),
) {
    val dawnHomeSessionId = LocalDawnHomeSession.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mailMonitorState by viewModel.mailMonitorState.collectAsStateWithLifecycle()
    val encounterFeedback by viewModel.encounterFeedback.collectAsStateWithLifecycle()
    val isIsekaiMode = com.hv.pocket.core.data.preferences.LocalIsIsekai.current
    val staminaDialog by viewModel.staminaDialog.collectAsStateWithLifecycle()
    val difficultyDialog by viewModel.difficultyDialog.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"

    val statusText = uiState.statusMessageRes?.let { stringResource(it) }
    LaunchedEffect(statusText) {
        if (statusText != null) {
            try {
                snackbarHostState.showSnackbar(statusText)
            } finally {
                viewModel.dismissStatusMessage()
            }
        }
    }

    val uiLayout = LocalUiLayoutConfig.current
    val isLandscape = LocalIsLandscape.current
    val visibleHomeModules = remember(uiLayout.homeModuleOrder, uiLayout.hiddenHomeModules) {
        uiLayout.normalizedHomeModules().filterNot { it in uiLayout.hiddenHomeModules }
    }

    val isPlaceholder = uiState.page == null
    val page = uiState.page ?: CharacterOverviewPage.PLACEHOLDER
    val pendingDeltas = uiState.pendingDeltas
    val hasPendingChanges = remember(pendingDeltas) { pendingDeltas.values.any { it != 0 } }
    val expandedGroups = uiLayout.expandedStatGroups

    val onRefreshAll = remember(viewModel) { { viewModel.refreshAll() } }
    val onRefreshCurrencies = remember(viewModel) { { viewModel.fetchCurrencies() } }
    val onSelectPersona = remember(viewModel) { { id: String -> viewModel.switchPersona(id) } }
    val onDecrementAttr = remember(viewModel) { { key: String -> viewModel.adjustAttribute(key, -1) } }
    val onIncrementAttr = remember(viewModel) { { key: String -> viewModel.adjustAttribute(key, +1) } }
    val onSetAttrTarget = remember(viewModel) { { key: String, target: Int -> viewModel.setAttributeTarget(key, target) } }
    val onApplyAttrs = remember(viewModel) { { viewModel.applyAttributes() } }
    val onResetAttrs = remember(viewModel) { { viewModel.resetAttributes() } }
    val onToggleGroup = remember(viewModel) { { group: String -> viewModel.toggleStatGroup(group) } }

    encounterFeedback?.let { messageRes ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissFeedback() },
            modifier = Modifier.rotateDialogWithDevice(),
            title = { Text(stringResource(R.string.encounter_dialog_title)) },
            text = { Text(stringResource(messageRes)) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissFeedback() }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CharacterSharedTopAppBar(
                navController = navController,
                onRefresh = onRefreshAll,
                isRefreshing = uiState.isLoadingCharacter,
                refreshEnabled = !uiState.isLoadingCharacter && !uiState.isSubmittingAction,
                sharedViewModel = viewModel,
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {

            CharacterSubTabRow(navController = navController, selectedLogicalIndex = 0)

            val allAlerts = remember(page.navbarWarnings, page.staminaDrainWarning) {
                buildList {
                    addAll(page.navbarWarnings)
                    if (page.staminaDrainWarning.isNotBlank()) add(page.staminaDrainWarning)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ══ Prominent Character Status Alerts (Check Equipment / Repair / Low Riddle Accuracy) ══
                if (allAlerts.isNotEmpty()) {
                    item(key = "navbar_alerts") {
                        NavbarWarningsBanner(
                            rawWarnings = allAlerts,
                            language = language,
                            onJumpToEquipment = { navToCharacter(navController, 1) },
                            onJumpToAbilities = { navToCharacter(navController, 2) },
                            onJumpToArmory = {
                                navController.navigate(Screen.BazaarArmory.route) {
                                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onJumpToMail = {
                                navController.navigate(Screen.BazaarMoogleMail.route) {
                                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }

                uiState.errorMessageRes?.let { errRes ->
                    item(key = "error") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(errRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRefreshAll) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }
                    }
                }

                // ══ 可自定义排序与开关的首页模块（顶部状态栏固定不动；横屏自动双列瀑布布局） ══════════
                val cardModuleKeys = visibleHomeModules.filter { key ->
                    key != UiLayoutConfig.HOME_COMBAT_STATS && when (key) {
                        UiLayoutConfig.HOME_PERSONA -> page.personas.isNotEmpty()
                        UiLayoutConfig.HOME_ATTRIBUTES -> page.attributes.isNotEmpty()
                        UiLayoutConfig.HOME_PROFICIENCIES -> page.equipmentProficiencies.isNotEmpty() || page.magicProficiencies.isNotEmpty()
                        else -> true
                    }
                }
                if (isLandscape && cardModuleKeys.isNotEmpty()) {
                    item(key = "home_landscape_modules") {
                        AdaptiveTwoColumnContainer(
                            items = cardModuleKeys,
                            isLandscape = true,
                            horizontalSpacing = 10.dp,
                            verticalSpacing = 10.dp,
                        ) { moduleKey ->
                            when (moduleKey) {
                                UiLayoutConfig.HOME_NEWS_ENCOUNTER -> NewsAndEncounterSection(
                                    navController = navController,
                                    viewModel = viewModel,
                                    dawnHomeSessionId = dawnHomeSessionId,
                                )
                                UiLayoutConfig.HOME_CURRENCIES -> CurrencyBalancesCard(
                                    currencies = uiState.currencies,
                                    isLoading = uiState.isLoadingCurrencies,
                                    onRefresh = onRefreshCurrencies,
                                    onOpenExchange = {
                                        navController.navigate(Screen.BazaarCurrencyExchange.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                                UiLayoutConfig.HOME_LOTTERIES -> HomeLotterySection(
                                    viewModel = viewModel,
                                    onOpenWeaponLottery = {
                                        navController.navigate(Screen.BazaarWeaponLottery.route) {
                                            popUpTo(Screen.CharacterStats.route) {
                                                inclusive = false
                                                saveState = false
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenArmorLottery = {
                                        navController.navigate(Screen.BazaarArmorLottery.route) {
                                            popUpTo(Screen.CharacterStats.route) {
                                                inclusive = false
                                                saveState = false
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                )
                                UiLayoutConfig.HOME_PERSONA -> PersonaCard(
                                    personas = page.personas,
                                    slotsText = page.personaSlotsText,
                                    canCreateClone = page.canCreatePersonaClone,
                                    canCreateBlank = page.canCreatePersonaBlank,
                                    isSubmitting = uiState.isSubmittingAction || isPlaceholder,
                                    onSelectPersona = onSelectPersona,
                                    onRenamePersona = { newName -> viewModel.renamePersona(newName) },
                                    onCreatePersona = { mode -> viewModel.createPersona(mode) },
                                )
                                UiLayoutConfig.HOME_ATTRIBUTES -> PrimaryAttributesCard(
                                    attrs = page.attributes,
                                    pendingDeltas = pendingDeltas,
                                    usableExp = page.usableExp,
                                    usableExpText = page.usableExpText,
                                    isekaiBonusText = page.isekaiBonusText,
                                    hasPendingChanges = hasPendingChanges,
                                    isSubmitting = uiState.isSubmittingAction,
                                    isPlaceholder = isPlaceholder,
                                    onDecrement = onDecrementAttr,
                                    onIncrement = onIncrementAttr,
                                    onSetTarget = onSetAttrTarget,
                                    onApply = onApplyAttrs,
                                    onReset = onResetAttrs,
                                )
                                UiLayoutConfig.HOME_PROFICIENCIES -> ProficiencyCard(
                                    equipProficiencies = page.equipmentProficiencies,
                                    magicProficiencies = page.magicProficiencies,
                                )
                            }
                        }
                    }
                    if (UiLayoutConfig.HOME_COMBAT_STATS in visibleHomeModules && page.combatStatGroups.isNotEmpty()) {
                        item(key = "combat_stats_header", contentType = "section_header") {
                            Text(
                                text = stringResource(R.string.character_combat_stats),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                        val indexedGroups = page.combatStatGroups.mapIndexed { idx, g -> idx to g }
                        adaptiveItems(
                            items = indexedGroups,
                            isLandscape = true,
                            key = { (index, group) -> "combat_group_${index}_${group.title}" },
                        ) { (index, group) ->
                            val groupKey = if (page.combatStatGroups.count { it.title == group.title } > 1) {
                                "combat_group_${index}_${group.title}"
                            } else group.title
                            CombatStatGroupCard(
                                group = group,
                                isExpanded = groupKey in expandedGroups,
                                onToggle = { onToggleGroup(groupKey) },
                            )
                        }
                    }
                } else {
                visibleHomeModules.forEach { moduleKey ->
                    when (moduleKey) {
                        UiLayoutConfig.HOME_NEWS_ENCOUNTER -> {
                            item(key = "news_encounter") {
                                NewsAndEncounterSection(
                                    navController = navController,
                                    viewModel = viewModel,
                                    dawnHomeSessionId = dawnHomeSessionId,
                                )
                            }
                        }

                        UiLayoutConfig.HOME_CURRENCIES -> {
                            item(key = "currencies") {
                                CurrencyBalancesCard(
                                    currencies = uiState.currencies,
                                    isLoading = uiState.isLoadingCurrencies,
                                    onRefresh = onRefreshCurrencies,
                                    onOpenExchange = {
                                        navController.navigate(Screen.BazaarCurrencyExchange.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }

                        UiLayoutConfig.HOME_LOTTERIES -> {
                            item(key = "home_lotteries") {
                                HomeLotterySection(
                                    viewModel = viewModel,
                                    onOpenWeaponLottery = {
                                        navController.navigate(Screen.BazaarWeaponLottery.route) {
                                            popUpTo(Screen.CharacterStats.route) {
                                                inclusive = false
                                                saveState = false
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenArmorLottery = {
                                        navController.navigate(Screen.BazaarArmorLottery.route) {
                                            popUpTo(Screen.CharacterStats.route) {
                                                inclusive = false
                                                saveState = false
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }

                        UiLayoutConfig.HOME_PERSONA -> {
                            if (page.personas.isNotEmpty()) {
                                item(key = "persona") {
                                    PersonaCard(
                                        personas = page.personas,
                                        slotsText = page.personaSlotsText,
                                        canCreateClone = page.canCreatePersonaClone,
                                        canCreateBlank = page.canCreatePersonaBlank,
                                        isSubmitting = uiState.isSubmittingAction || isPlaceholder,
                                        onSelectPersona = onSelectPersona,
                                        onRenamePersona = { newName -> viewModel.renamePersona(newName) },
                                        onCreatePersona = { mode -> viewModel.createPersona(mode) },
                                    )
                                }
                            }
                        }

                        UiLayoutConfig.HOME_ATTRIBUTES -> {
                            if (page.attributes.isNotEmpty()) {
                                item(key = "attributes") {
                                    PrimaryAttributesCard(
                                        attrs = page.attributes,
                                        pendingDeltas = pendingDeltas,
                                        usableExp = page.usableExp,
                                        usableExpText = page.usableExpText,
                                        isekaiBonusText = page.isekaiBonusText,
                                        hasPendingChanges = hasPendingChanges,
                                        isSubmitting = uiState.isSubmittingAction,
                                        isPlaceholder = isPlaceholder,
                                        onDecrement = onDecrementAttr,
                                        onIncrement = onIncrementAttr,
                                        onSetTarget = onSetAttrTarget,
                                        onApply = onApplyAttrs,
                                        onReset = onResetAttrs,
                                    )
                                }
                            }
                        }

                        UiLayoutConfig.HOME_PROFICIENCIES -> {
                            if (page.equipmentProficiencies.isNotEmpty() || page.magicProficiencies.isNotEmpty()) {
                                item(key = "proficiencies") {
                                    ProficiencyCard(
                                        equipProficiencies = page.equipmentProficiencies,
                                        magicProficiencies = page.magicProficiencies,
                                    )
                                }
                            }
                        }

                        UiLayoutConfig.HOME_COMBAT_STATS -> {
                            if (page.combatStatGroups.isNotEmpty()) {
                                item(key = "combat_stats_header", contentType = "section_header") {
                                    Text(
                                        text = stringResource(R.string.character_combat_stats),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                                    )
                                }
                                itemsIndexed(
                                    items = page.combatStatGroups,
                                    key = { index, group -> "combat_group_${index}_${group.title}" },
                                    contentType = { _, _ -> "combat_group" },
                                ) { index, group ->
                                    val groupKey = if (page.combatStatGroups.count { it.title == group.title } > 1) {
                                        "combat_group_${index}_${group.title}"
                                    } else group.title
                                    CombatStatGroupCard(
                                        group = group,
                                        isExpanded = groupKey in expandedGroups,
                                        onToggle = { onToggleGroup(groupKey) },
                                    )
                                }
                            }
                        }
                    }
                }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** 独立收集 newsState / isEnteringEncounter，避免监测刷新触发整页角色属性卡片重组。 */
@Composable
private fun NewsAndEncounterSection(
    navController: NavController,
    viewModel: CharacterStatsViewModel,
    dawnHomeSessionId: String,
) {
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val appPrefs by viewModel.appPrefs.collectAsStateWithLifecycle()
    val isEnteringEncounter by viewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val customFontPrompt by viewModel.customFontPrompt.collectAsStateWithLifecycle()
    var showEncounterPreBattle by remember { mutableStateOf(false) }

    if (customFontPrompt.visible) {
        AlertDialog(
            onDismissRequest = {
                if (!customFontPrompt.isApplying) viewModel.dismissCustomFontPrompt()
            },
            title = { Text(stringResource(R.string.custom_font_dialog_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.custom_font_dialog_body1),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.custom_font_dialog_body2),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    customFontPrompt.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.enableCustomFontAndRefresh() },
                    enabled = !customFontPrompt.isApplying,
                ) {
                    if (customFontPrompt.isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(stringResource(R.string.custom_font_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissCustomFontPrompt() },
                    enabled = !customFontPrompt.isApplying,
                ) {
                    Text(stringResource(R.string.custom_font_dialog_later))
                }
            },
        )
    }

    if (showEncounterPreBattle) {
        PreBattleConfirmDialog(
            title = stringResource(R.string.encounter_title),
            details = stringResource(R.string.encounter_prebattle_details),
            isEntering = isEnteringEncounter,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force = force, forcePersistent = true) },
            onQuickRepair = { viewModel.quickRepairEquipped(forcePersistent = true) },
            onNavigateToRepair = {
                showEncounterPreBattle = false
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                showEncounterPreBattle = false
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { showEncounterPreBattle = false },
            onConfirm = {
                showEncounterPreBattle = false
                viewModel.enterCachedEncounter()
            },
        )
    }

    NewsAndEncounterCard(
        newsState = newsState,
        dailyEncounterCount = appPrefs.effectiveEncounterDailyCount(),
        isEnteringEncounter = isEnteringEncounter,
        dawnHomeSessionId = dawnHomeSessionId,
        onDawnSeen = { viewModel.markDawnHomeSeen(it, dawnHomeSessionId) },
        onDawnDismiss = { viewModel.markDawnHomeSeen(it, dawnHomeSessionId, dismiss = true) },
        onCheck = { viewModel.checkNewsNow() },
        onEnterEncounter = { showEncounterPreBattle = true },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Currency Balances Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CurrencyBalancesCard(
    currencies: CurrencyBalances,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenExchange: () -> Unit,
) {
    val isIsekai = com.hv.pocket.core.data.preferences.LocalIsIsekai.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.currency_balance_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isIsekai) Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.clickable(onClick = onOpenExchange),
                    ) {
                        Text(
                            text = "${stringResource(R.string.bazaar_tab_exchange)} ↗",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.common_refresh),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp).clickable(onClick = onRefresh),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurrencyTile(
                    label = stringResource(R.string.currency_credits),
                    value = currencies.credits,
                    accent = "💰",
                    modifier = Modifier.weight(1f),
                )
                if (!isIsekai) CurrencyTile(
                    label = stringResource(R.string.currency_hath),
                    value = currencies.hath,
                    accent = "💎",
                    modifier = Modifier.weight(1f),
                )
                if (!isIsekai) CurrencyTile(
                    label = stringResource(R.string.currency_gp),
                    value = if (currencies.gpUnit == GpUnit.KGP && currencies.gp != "-" && currencies.gp != "—") {
                        "${currencies.gp} k"
                    } else {
                        currencies.gp
                    },
                    accent = "🪙",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CurrencyTile(
    label: String,
    value: String,
    accent: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$accent $label",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Persona Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PersonaCard(
    personas: List<PersonaOption>,
    slotsText: String,
    canCreateClone: Boolean,
    canCreateBlank: Boolean,
    isSubmitting: Boolean,
    onSelectPersona: (String) -> Unit,
    onRenamePersona: (String) -> Unit,
    onCreatePersona: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var pendingCreateMode by remember { mutableStateOf<String?>(null) }
    val selectedOption = personas.firstOrNull { it.isSelected } ?: personas.first()

    if (showRenameDialog) {
        var nameInput by remember(selectedOption.name) { mutableStateOf(selectedOption.name) }
        val trimmed = nameInput.trim()
        val hasNonAscii = trimmed.any { it.code !in 0x20..0x7E }
        val isValid = trimmed.isNotEmpty() && !hasNonAscii && trimmed.length <= 24
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            modifier = Modifier.rotateDialogWithDevice(),
            title = { Text(stringResource(R.string.persona_rename_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.persona_rename_label)) },
                        singleLine = true,
                        isError = hasNonAscii || trimmed.length > 24,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = when {
                            hasNonAscii -> stringResource(R.string.persona_rename_err_non_ascii)
                            trimmed.length > 24 -> stringResource(R.string.persona_rename_err_too_long)
                            else -> stringResource(R.string.persona_rename_hint)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasNonAscii || trimmed.length > 24) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRenameDialog = false
                        onRenamePersona(trimmed)
                    },
                    enabled = isValid && !isSubmitting,
                ) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    pendingCreateMode?.let { mode ->
        val isClone = mode == "clone"
        AlertDialog(
            onDismissRequest = { pendingCreateMode = null },
            modifier = Modifier.rotateDialogWithDevice(),
            title = { Text(stringResource(if (isClone) R.string.persona_clone_title else R.string.persona_blank_title)) },
            text = {
                Text(
                    if (isClone) {
                        stringResource(R.string.persona_clone_confirm, selectedOption.name)
                    } else {
                        stringResource(R.string.persona_blank_confirm)
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingCreateMode = null
                        onCreatePersona(mode)
                    },
                    enabled = !isSubmitting,
                ) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCreateMode = null }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.character_persona),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (slotsText.isNotBlank()) {
                    Text(
                        slotsText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .clickable(enabled = !isSubmitting) { expanded = !expanded }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(selectedOption.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Icon(
                        imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { showRenameDialog = true },
                    enabled = !isSubmitting && selectedOption.id.isNotBlank(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.persona_rename_cd),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    personas.forEachIndexed { idx, persona ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting) {
                                    expanded = false
                                    onSelectPersona(persona.id)
                                }
                                .background(
                                    if (persona.isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(persona.name, style = MaterialTheme.typography.bodyMedium)
                            if (persona.isSelected) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < personas.lastIndex) HorizontalDivider()
                    }
                }
            }

            if (canCreateClone || canCreateBlank) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { pendingCreateMode = "clone" },
                        enabled = canCreateClone && !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.persona_clone_btn), style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { pendingCreateMode = "blank" },
                        enabled = canCreateBlank && !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.persona_blank_btn), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Primary Attributes + Stat Point Allocation
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PrimaryAttributesCard(
    attrs: List<PrimaryAttributeItem>,
    pendingDeltas: Map<String, Int>,
    usableExp: Long?,
    usableExpText: String,
    isekaiBonusText: String,
    hasPendingChanges: Boolean,
    isSubmitting: Boolean,
    isPlaceholder: Boolean = false,
    onDecrement: (String) -> Unit,
    onIncrement: (String) -> Unit,
    onSetTarget: (String, Int) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    var editingAttr by remember { mutableStateOf<PrimaryAttributeItem?>(null) }
    var infoAttr by remember { mutableStateOf<PrimaryAttributeItem?>(null) }
    val repeatScope = rememberCoroutineScope()

    val pendingExpCost = remember(attrs, pendingDeltas) {
        attrs.sumOf { AttributeExpCalculator.deltaCost(it.base, pendingDeltas[it.key] ?: 0) }
    }
    val remainingExp = usableExp?.let { it - pendingExpCost }
    val hasEnoughExp = remainingExp == null || remainingExp >= 0L

    editingAttr?.let { targetAttr ->
        val otherCost = remember(attrs, pendingDeltas, targetAttr.key) {
            attrs.filter { it.key != targetAttr.key }
                .sumOf { AttributeExpCalculator.deltaCost(it.base, pendingDeltas[it.key] ?: 0) }
        }
        val currentTarget = (targetAttr.base + (pendingDeltas[targetAttr.key] ?: 0)).coerceAtLeast(1)
        AttributeEditDialog(
            attr = targetAttr,
            nameLabel = localizedAttrName(targetAttr.key, targetAttr.name),
            initialTarget = currentTarget,
            usableExp = usableExp,
            otherPendingCost = otherCost,
            onDismiss = { editingAttr = null },
            onConfirm = { typedTarget ->
                onSetTarget(targetAttr.key, typedTarget)
                editingAttr = null
            },
        )
    }

    infoAttr?.let { targetAttr ->
        PrimaryAttributeInfoDialog(
            attrKey = targetAttr.key,
            nameLabel = localizedAttrName(targetAttr.key, targetAttr.name),
            onDismiss = { infoAttr = null },
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.character_primary_attrs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (hasPendingChanges) {
                    Badge(containerColor = MaterialTheme.colorScheme.tertiary) {
                        Text(stringResource(R.string.character_unsaved_changes), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (usableExpText.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.character_usable_exp, usableExpText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // 固定单行高度的信息槽：未加点时显示编辑提示，加点后原地切换为消耗/剩余经验，
            // 保证上方高度恒定，避免点击「+ / -」时下方整块属性行与按钮发生位移。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .height(18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (hasPendingChanges && usableExp != null && remainingExp != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (pendingExpCost >= 0L) {
                                stringResource(R.string.character_exp_cost, AttributeExpCalculator.formatExp(pendingExpCost))
                            } else {
                                stringResource(R.string.character_exp_refund, AttributeExpCalculator.formatExp(-pendingExpCost))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pendingExpCost <= 0L) HvColors.HpBar else MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.character_exp_remaining, AttributeExpCalculator.formatExp(remainingExp)),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasEnoughExp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.character_tap_edit_hint),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Text(stringResource(R.string.attr_header_name), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.4f))
                Text(stringResource(R.string.attr_header_base), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text(stringResource(R.string.attr_header_shrine), style = MaterialTheme.typography.labelSmall, color = Color(0xFFD32F2F), modifier = Modifier.weight(0.65f), textAlign = TextAlign.End)
                Text(stringResource(R.string.attr_header_equip), style = MaterialTheme.typography.labelSmall, color = Color(0xFF1976D2), modifier = Modifier.weight(0.65f), textAlign = TextAlign.End)
                Spacer(Modifier.weight(1.2f))
            }
            HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))

            attrs.forEachIndexed { idx, attr ->
                val pending = pendingDeltas[attr.key] ?: 0
                val stepCost = if (isPlaceholder) 0L else AttributeExpCalculator.stepCost(attr.base + pending)
                val canIncByExp = remainingExp == null || remainingExp >= stepCost
                AttributeAllocationRow(
                    attr = attr,
                    pending = pending,
                    isPlaceholder = isPlaceholder,
                    repeatScope = repeatScope,
                    nextStepCostText = if (isPlaceholder) {
                        "-"
                    } else if (pending == 0 && attr.nextPointExpCost.isNotBlank()) {
                        attr.nextPointExpCost
                    } else {
                        AttributeExpCalculator.formatExp(stepCost)
                    },
                    canIncrement = !isPlaceholder && !isSubmitting && canIncByExp && (pending < 0 || attr.canIncrement || remainingExp != null),
                    canDecrement = !isPlaceholder && !isSubmitting && (attr.base + pending) > 1,
                    nameLabel = localizedAttrName(attr.key, attr.name),
                    onShowInfo = { infoAttr = attr },
                    onEditValue = { if (!isPlaceholder) editingAttr = attr },
                    onDecrement = { onDecrement(attr.key) },
                    onIncrement = { onIncrement(attr.key) },
                )
                if (idx < attrs.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (isekaiBonusText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    isekaiBonusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }

            AnimatedVisibility(
                visible = hasPendingChanges,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Button(
                        onClick = onApply,
                        enabled = !isSubmitting && hasEnoughExp,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.character_apply))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttributeAllocationRow(
    attr: PrimaryAttributeItem,
    pending: Int,
    isPlaceholder: Boolean = false,
    repeatScope: CoroutineScope,
    nextStepCostText: String,
    canIncrement: Boolean,
    canDecrement: Boolean,
    nameLabel: String,
    onShowInfo: () -> Unit,
    onEditValue: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val hasPending = !isPlaceholder && pending != 0
    val displayBase = (attr.base + pending).coerceAtLeast(1)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1.4f)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onShowInfo)
                .padding(vertical = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(nameLabel, style = MaterialTheme.typography.bodyMedium)
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
            }
            if (nextStepCostText.isNotBlank()) {
                Text(
                    text = stringResource(R.string.character_next_point_cost, nextStepCostText),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // 加点后汇总基础数值（支持点击直接编辑）
        Box(
            modifier = Modifier.weight(0.9f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (hasPending) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.clickable(enabled = !isPlaceholder, onClick = onEditValue),
            ) {
                Text(
                    text = when {
                        isPlaceholder -> "-"
                        pending > 0 -> "$displayBase (+$pending)"
                        pending < 0 -> "$displayBase ($pending)"
                        else -> "$displayBase"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isPlaceholder -> MaterialTheme.colorScheme.onSurfaceVariant
                        pending > 0 -> MaterialTheme.colorScheme.tertiary
                        pending < 0 -> HvColors.HpBar
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
        }
        // 红色 = 奖杯/神龛献祭加成
        Text(
            text = if (isPlaceholder) "-" else "+${attr.redBonus}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD32F2F),
            modifier = Modifier.weight(0.65f),
            textAlign = TextAlign.End,
        )
        // 蓝色 = 装备加成
        Text(
            text = if (isPlaceholder) "-" else "+${attr.blueBonus}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF1976D2),
            modifier = Modifier.weight(0.65f),
            textAlign = TextAlign.End,
        )
        Row(
            modifier = Modifier.weight(1.2f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallIconButton(
                icon = Icons.Default.Remove,
                enabled = canDecrement,
                onClick = onDecrement,
                tint = Color(0xFFD32F2F),
                scope = repeatScope,
            )
            Spacer(Modifier.width(4.dp))
            SmallIconButton(
                icon = Icons.Default.Add,
                enabled = canIncrement,
                onClick = onIncrement,
                tint = MaterialTheme.colorScheme.primary,
                scope = repeatScope,
            )
        }
    }
}

@Composable
private fun SmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color,
    scope: CoroutineScope,
    enabled: Boolean = true,
) {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnClick by rememberUpdatedState(onClick)

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (enabled) 0.14f else 0.05f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (!currentEnabled) return@detectTapGestures
                        currentOnClick()
                        val repeatJob = scope.launch {
                            delay(350L)
                            var ticks = 0
                            while (currentEnabled) {
                                currentOnClick()
                                ticks++
                                delay(if (ticks > 12) 45L else 85L)
                            }
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            repeatJob.cancel()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AttributeEditDialog(
    attr: PrimaryAttributeItem,
    nameLabel: String,
    initialTarget: Int,
    usableExp: Long?,
    otherPendingCost: Long,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var inputText by remember(attr.key, initialTarget) { mutableStateOf(initialTarget.toString()) }
    val typedTarget = inputText.toIntOrNull()
    val validNumber = typedTarget != null && typedTarget >= 1
    val totalPendingCost = if (validNumber) {
        otherPendingCost + AttributeExpCalculator.deltaCost(attr.base, typedTarget!! - attr.base)
    } else 0L
    val remaining = usableExp?.let { it - totalPendingCost }
    val withinBudget = remaining == null || remaining >= 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.character_edit_attr_title, nameLabel)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() } },
                    label = { Text(stringResource(R.string.character_edit_attr_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-10, -1, +1, +10).forEach { step ->
                        OutlinedButton(
                            onClick = {
                                val baseVal = inputText.toIntOrNull() ?: initialTarget
                                inputText = (baseVal + step).coerceAtLeast(1).toString()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Text(if (step > 0) "+$step" else "$step", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (validNumber && usableExp != null && remaining != null) {
                    Text(
                        text = stringResource(R.string.character_exp_remaining, AttributeExpCalculator.formatExp(remaining)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (withinBudget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    if (!withinBudget) {
                        Text(
                            text = stringResource(R.string.character_insufficient_exp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (validNumber && withinBudget) onConfirm(typedTarget!!) },
                enabled = validNumber && withinBudget,
            ) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Proficiency Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ProficiencyCard(
    equipProficiencies: List<StatEntry>,
    magicProficiencies: List<StatEntry>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                stringResource(R.string.character_proficiency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.proficiency_equipment),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    equipProficiencies.forEach { entry ->
                        ProficiencyRow(localizedStatLabel(entry.label), entry.value)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.proficiency_magic),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    magicProficiencies.forEach { entry ->
                        ProficiencyRow(localizedStatLabel(entry.label), entry.value)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProficiencyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Combat Stats Card (collapsible groups)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CombatStatGroupCard(
    group: StatGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = localizedGroupTitle(group.title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (isExpanded) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                group.entries.forEach { entry ->
                    val color = when (entry.label.lowercase(Locale.ROOT)) {
                        "base health" -> HvColors.HpBar
                        "base mana" -> HvColors.MpBar
                        "base spirit" -> HvColors.SpBar
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    StatRow(localizedStatLabel(entry.label), entry.value, valueColor = color)
                }
            }
        }
    }
}

@Composable
private fun localizedAttrName(key: String, fallback: String): String = when (key.lowercase(Locale.ROOT)) {
    "str" -> stringResource(R.string.attr_strength)
    "dex" -> stringResource(R.string.attr_dexterity)
    "agi" -> stringResource(R.string.attr_agility)
    "end" -> stringResource(R.string.attr_endurance)
    "int" -> stringResource(R.string.attr_intelligence)
    "wis" -> stringResource(R.string.attr_wisdom)
    else -> fallback
}

private data class PrimaryAttributeGuide(
    val enName: String,
    val summaryBullets: List<String>,
    val formulas: List<String>,
)

private fun primaryAttributeGuideFor(key: String, isZh: Boolean): PrimaryAttributeGuide {
    if (!isZh) {
        return when (key.lowercase(Locale.ROOT)) {
            "str" -> PrimaryAttributeGuide(
                enName = "Strength",
                summaryBullets = listOf(
                    "Primary physical damage stat (+2 physical base damage input per point).",
                    "One-Handed: +1% Overwhelming Strikes trigger per 100 pts; +1% Counter-Attack per 50 pts.",
                    "Two-Handed / Niten Ichiryu: +1% Domino Strike chain trigger per 50 pts.",
                    "Universal: every point in any primary stat grants +0.2 max Spirit and +1/600 Spirit regen.",
                ),
                formulas = listOf(
                    "Base Physical Damage:\n(log(3330 + STR×2 + DEX, 1.0003) - 27029.81) + Weapon Prof × Type Factor + Gear Attack Damage",
                    "Type Factor (maxed weapon skill): Dual=5, 1H=4, Others=3; Unarmed fixed +10.",
                    "Max Spirit:\n(1 + Sum of 6 Stats / 5) × Spirit Multiplier × Hath Bonus",
                    "Spirit Regen per tick:\n1 + (Sum of 6 Stats / 600) × Bonus Multiplier",
                ),
            )
            "dex" -> PrimaryAttributeGuide(
                enName = "Dexterity",
                summaryBullets = listOf(
                    "Improves physical accuracy, Parry chance, and adds half-weight physical base damage (+1 input per point).",
                    "Per point: +0.5 physical attack accuracy, +0.4 Parry chance.",
                    "One-Handed: +1% Counter-Attack per 50 pts; Two-Handed / Niten: +1% Domino Strike per 50 pts.",
                    "Universal: +0.2 max Spirit and +1/600 Spirit regen per point.",
                ),
                formulas = listOf(
                    "Base Physical Damage:\n(log(3330 + STR×2 + DEX, 1.0003) - 27029.81) + Prof Bonus + Gear Bonus",
                    "Attack Accuracy:\nDEX × 0.05 + Prof Bonus + Gear Attack Accuracy",
                    "Parry:\nDEX × 0.4 + Mainhand Parry + (Offhand Parry × Offhand Factor) + Prof Bonus\n(Offhand Factor: Dagger/Wakizashi=1.5, Shortsword=1.2, Others=1)",
                ),
            )
            "agi" -> PrimaryAttributeGuide(
                enName = "Agility",
                summaryBullets = listOf(
                    "Core evasion and speed stat: boosts Evade, Physical Mitigation, and Attack Speed.",
                    "Per point: +0.4 Evade, +0.5 physical mitigation input.",
                    "Points above character level grant +(10% / Level) Attack Speed, capping at +10% when AGI = 2× Level.",
                    "Universal: +0.2 max Spirit and +1/600 Spirit regen per point.",
                ),
                formulas = listOf(
                    "Evade:\n(AGI × 0.4 + Gear Evade + Title Bonus) × f(Encumbrance)",
                    "Physical Mitigation:\n1 - (1 - Gear Mit) × (900 / (900 + END + AGI/2))\n(Primary stat mitigation caps at 80%; sources stack multiplicatively)",
                    "Attack Speed:\n(1 - (1 - min(0.1, max((AGI - Level) / Level, 0) × 0.1)) × (1 - Prof) × ∏(1 - Gear Speed)) × f(Encumbrance)",
                ),
            )
            "end" -> PrimaryAttributeGuide(
                enName = "Endurance",
                summaryBullets = listOf(
                    "Primary survivability stat: greatly increases Max HP plus both Physical and Magical Mitigation.",
                    "Per point: +6 Base HP, +1 physical mitigation input, +1 magical mitigation input.",
                    "One-Handed: +1% Overwhelming Strikes trigger per 100 pts.",
                    "Universal: +0.2 max Spirit and +1/600 Spirit regen per point.",
                ),
                formulas = listOf(
                    "Max HP:\n(500 + Level×10 + END×6) × HP Multiplier × Hath HP Bonus (1.10 or 1)",
                    "Physical Mitigation:\n1 - (1 - Gear Mit) × (900 / (900 + END + AGI/2))",
                    "Magical Mitigation:\n1 - (1 - Gear Mit) × (900 / (900 + END + WIS/2))",
                    "Note: Potions, Gems, and Cure scale off Base HP before HP Multiplier.",
                ),
            )
            "int" -> PrimaryAttributeGuide(
                enName = "Intelligence",
                summaryBullets = listOf(
                    "Core mage offense stat: greatly increases base magical damage (+2 magical base damage input per point).",
                    "Staff style: +1% Coalesced Mana trigger per 100 pts.",
                    "Early physical builds can skip INT until transitioning to mage around Lv.310.",
                    "Universal: +0.2 max Spirit and +1/600 Spirit regen per point.",
                ),
                formulas = listOf(
                    "Base Magical Damage:\n(log(3330 + INT×2 + WIS, 1.0003) - 27039.81) + Staff Prof×0.5 + Gear Magic Damage",
                    "Total EXP to allocate a stat from 0 to N:\n(N + 1) ^ (2.5475566751265 ^ (1 + N / 950))",
                ),
            )
            else -> PrimaryAttributeGuide(
                enName = "Wisdom",
                summaryBullets = listOf(
                    "All-around magic & resistance stat: boosts Max MP, MP Regen, Magic Accuracy, Resist, Magical Mitigation, and Magic Damage.",
                    "Per point: +1 Max MP, +0.04 MP regen, +1 magical base damage input.",
                    "Per point: +0.5 magical mitigation input, +0.5 Magic Accuracy, +0.4 Resist.",
                    "Staff style: +1% Coalesced Mana per 100 pts; universal +0.2 max Spirit & +1/600 Spirit regen.",
                ),
                formulas = listOf(
                    "Max MP:\n(10 + Level + WIS) × MP Multiplier × Hath MP Bonus (1.10 or 1)",
                    "MP Regen per tick:\n5 + (WIS / 25) × Bonus Multiplier (Resplendent/Venus=1.5, Both=2)",
                    "Magic Accuracy / Resist:\nMagic Accuracy = WIS × 0.05 + Prof + Gear Bonus\nResist = WIS × 0.4 + Gear Resist",
                    "Magical Mitigation:\n1 - (1 - Gear Mit) × (900 / (900 + END + WIS/2))",
                ),
            )
        }
    }
    return when (key.lowercase(Locale.ROOT)) {
        "str" -> PrimaryAttributeGuide(
            enName = "Strength",
            summaryBullets = listOf(
                "主要提升物理攻击的基础伤害（每 1 点提供 +2 物理基础伤害代入值）。",
                "单手风格：每 100 点 +1% 压制打击触发率，每 50 点 +1% 反击触发率。",
                "双手 / 二天风格：每 50 点 +1% 骨牌连锁攻击触发率。",
                "通用效果：任意属性每投入 1 点，提供 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "基础物理伤害：\n(log(3330 + 力量×2 + 灵巧, 1.0003) - 27029.81) + 武器熟练度×类型系数 + 装备攻击伤害奖励",
                "类型系数（满级武器技能）：双持=5，单手=4，其余=3；徒手固定 +10。",
                "灵力上限：\n(1 + 六维总和 / 5) × 灵力槽倍率 × Hath 加成",
                "每嘀嗒灵力再生：\n1 + (六维总和 / 600) × 奖励倍率",
            ),
        )
        "dex" -> PrimaryAttributeGuide(
            enName = "Dexterity",
            summaryBullets = listOf(
                "提升物理命中、招架率，并提供一半权重的物理基础伤害（每点 +1 代入值）。",
                "每 1 点：+0.5 物理攻击准确度、+0.4 招架率。",
                "单手风格每 50 点 +1% 反击触发率；双手 / 二天风格每 50 点 +1% 骨牌连锁触发率。",
                "通用效果：每投入 1 点提供 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "基础物理伤害：\n(log(3330 + 力量×2 + 灵巧, 1.0003) - 27029.81) + 熟练度加成 + 装备奖励",
                "物理攻击准确度：\n灵巧 × 0.05 + 熟练度奖励 + 装备攻击准确度加成",
                "招架率（Parry）：\n灵巧 × 0.4 + 主手招架 + (副手招架 × 副手系数) + 熟练度奖励\n（副手系数：匕首/胁差=1.5，短剑=1.2，其余=1）",
            ),
        )
        "agi" -> PrimaryAttributeGuide(
            enName = "Agility",
            summaryBullets = listOf(
                "核心生存与速度属性：提升回避率、物理减伤与物理攻击速度。",
                "每 1 点：+0.4 回避率、+0.5 物理减伤代入值。",
                "超出当前人物等级的部分每 1 点提供 +(10% / 等级) 攻击速度，敏捷达到等级 2 倍时吃满 +10% 上限。",
                "通用效果：每投入 1 点提供 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "回避率（Evade）：\n(敏捷 × 0.4 + 装备回避总和 + 称号奖励) × f(负重)",
                "物理减伤（Physical Mitigation）：\n1 - (1 - 装备减伤) × (900 / (900 + 体质 + 敏捷/2))\n（来自主属性的减伤上限为 80%，不同来源按乘法叠加）",
                "攻击速度（Attack Speed）：\n(1 - (1 - min(0.1, max((敏捷 - 等级) / 等级, 0) × 0.1)) × (1 - 熟练度) × ∏(1 - 装备攻速)) × f(负重)",
            ),
        )
        "end" -> PrimaryAttributeGuide(
            enName = "Endurance",
            summaryBullets = listOf(
                "最直接的坦度属性：大幅提高最大生命值，并同时提供物理与魔法双减伤。",
                "每 1 点：+6 基础生命值、+1 物理减伤代入值、+1 魔法减伤代入值。",
                "单手风格：每 100 点 +1% 压制打击触发率。",
                "通用效果：每投入 1 点提供 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "最大生命值（HP）：\n(500 + 等级×10 + 体质×6) × 生命槽倍率 × Hath 生命加成（1.10 或 1）",
                "物理减伤：\n1 - (1 - 装备减伤) × (900 / (900 + 体质 + 敏捷/2))",
                "魔法减伤：\n1 - (1 - 装备减伤) × (900 / (900 + 体质 + 智慧/2))",
                "注：药水/宝石/治疗术按未乘生命槽倍率前的「基础生命值」计算。",
            ),
        )
        "int" -> PrimaryAttributeGuide(
            enName = "Intelligence",
            summaryBullets = listOf(
                "法师核心输出属性：大幅提升魔法基础伤害（每 1 点提供 +2 魔法基础伤害代入值）。",
                "法杖风格：每 100 点 +1% 魔力合流（Coalesced Mana）触发率。",
                "前期物理过渡时可暂不加点，310 级左右转法师后再重点投入。",
                "通用效果：每投入 1 点提供 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "基础魔法伤害：\n(log(3330 + 智力×2 + 智慧, 1.0003) - 27039.81) + 法杖熟练度×0.5 + 装备魔法伤害奖励",
                "属性分配所需总 EXP（从 0 到目标值 N）：\n(N + 1) ^ (2.5475566751265 ^ (1 + N / 950))",
            ),
        )
        else -> PrimaryAttributeGuide(
            enName = "Wisdom",
            summaryBullets = listOf(
                "法系综合与魔抗属性：提升魔力上限、魔力再生、魔法命中、魔法抵抗、魔法减伤及法伤。",
                "每 1 点：+1 魔力上限、+0.04 魔力再生、+1 魔法基础伤害代入值。",
                "每 1 点：+0.5 魔法减伤代入值、+0.5 魔法准确度、+0.4 魔法抵抗率。",
                "法杖风格每 100 点 +1% 魔力合流触发率；通用每点 +0.2 灵力上限与 +1/600 灵力再生。",
            ),
            formulas = listOf(
                "最大魔力值（MP）：\n(10 + 等级 + 智慧) × 魔力槽倍率 × Hath 魔力加成（1.10 或 1）",
                "每嘀嗒魔力再生：\n5 + (智慧 / 25) × 奖励倍率（辉煌再起/金星=1.5，双持=2）",
                "魔法准确度 / 抵抗率：\n魔法准确度 = 智慧 × 0.05 + 熟练度 + 装备加成\n抵抗率（Resist） = 智慧 × 0.4 + 装备抵抗总和",
                "魔法减伤：\n1 - (1 - 装备减伤) × (900 / (900 + 体质 + 智慧/2))",
            ),
        )
    }
}

@Composable
private fun PrimaryAttributeInfoDialog(
    attrKey: String,
    nameLabel: String,
    onDismiss: () -> Unit,
) {
    val isZh = LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true
    val guide = remember(attrKey, isZh) { primaryAttributeGuideFor(attrKey, isZh) }
    var showFormulas by remember(attrKey) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(nameLabel, fontWeight = FontWeight.Bold)
                if (!nameLabel.equals(guide.enName, ignoreCase = true)) {
                    Text(
                        text = "(${guide.enName})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                guide.summaryBullets.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showFormulas = !showFormulas },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.stat_info_formulas_header),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = if (showFormulas) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showFormulas,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                RoundedCornerShape(8.dp),
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        guide.formulas.forEach { formula ->
                            Text(
                                text = formula,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(R.string.stat_info_open_wiki),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                runCatching {
                                    val wikiUrl = if (isZh) {
                                        "https://ehwiki.org/wiki/Character_Stats/Chinese"
                                    } else {
                                        "https://ehwiki.org/wiki/Character_Stats"
                                    }
                                    uriHandler.openUri(wikiUrl)
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

@Composable
private fun localizedGroupTitle(title: String): String {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    return when (title.trim().lowercase(Locale.ROOT)) {
        "mainhand attack" -> stringResource(R.string.combat_mainhand)
        "offhand attack" -> stringResource(R.string.combat_offhand)
        "magic attack" -> stringResource(R.string.combat_magic)
        "vitals" -> stringResource(R.string.combat_vitals)
        "avoidance" -> stringResource(R.string.combat_avoidance)
        "compromise" -> stringResource(R.string.combat_compromise)
        "damage mitigation" -> stringResource(R.string.combat_mitigation)
        "specific mitigation" -> stringResource(R.string.combat_specific_mitigation)
        "physical mitigation" -> stringResource(R.string.combat_physical_mitigation)
        "elemental mitigation" -> stringResource(R.string.combat_elemental_mitigation)
        "spell damage", "spell damage bonus", "damage bonus" -> stringResource(R.string.combat_spell_damage)
        "effective primary stats" -> stringResource(R.string.combat_effective_primary)
        "effective proficiency" -> stringResource(R.string.combat_effective_proficiency)
        "stats" -> stringResource(R.string.combat_other_stats)
        else -> {
            val viaEquip = HvDictionary.equipTerm(title, language)
            if (viaEquip != title) viaEquip else HvDictionary.text(title, language)
        }
    }
}

@Composable
private fun localizedStatLabel(label: String): String {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    return when (label.trim().lowercase(Locale.ROOT)) {
        "one-handed" -> stringResource(R.string.armory_type_onehanded)
        "two-handed" -> stringResource(R.string.armory_type_twohanded)
        "dual-wielding" -> stringResource(R.string.proficiency_dual_wield)
        "cloth armor" -> stringResource(R.string.armory_type_cloth)
        "light armor" -> stringResource(R.string.armory_type_light)
        "heavy armor" -> stringResource(R.string.armory_type_heavy)
        "staff" -> stringResource(R.string.proficiency_staff)
        "elemental" -> stringResource(R.string.proficiency_elemental)
        "divine", "holy" -> stringResource(R.string.stat_holy)
        "forbidden" -> stringResource(R.string.proficiency_forbidden)
        "deprecating" -> stringResource(R.string.proficiency_deprecating)
        "supportive" -> stringResource(R.string.proficiency_supportive)
        "crushing damage" -> stringResource(R.string.stat_crushing_damage)
        "slashing damage" -> stringResource(R.string.stat_slashing_damage)
        "piercing damage" -> stringResource(R.string.stat_piercing_damage)
        "fire damage" -> stringResource(R.string.stat_fire_damage)
        "cold damage" -> stringResource(R.string.stat_cold_damage)
        "elec damage" -> stringResource(R.string.stat_elec_damage)
        "wind damage" -> stringResource(R.string.stat_wind_damage)
        "holy damage" -> stringResource(R.string.stat_holy_damage)
        "dark damage" -> stringResource(R.string.stat_dark_damage)
        "void damage" -> stringResource(R.string.stat_void_damage)
        "accuracy" -> stringResource(R.string.stat_accuracy)
        "crit chance" -> stringResource(R.string.stat_crit_chance)
        "crit multiplier" -> stringResource(R.string.stat_crit_multiplier)
        "attack speed bonus" -> stringResource(R.string.stat_attack_speed)
        "coalesced mana on spell hit" -> stringResource(R.string.stat_coalesced_mana)
        "domino strike on hit" -> stringResource(R.string.stat_domino_strike)
        "overwhelming strikes on hit" -> stringResource(R.string.stat_overwhelming_strikes)
        "counter-attack on block/parry" -> stringResource(R.string.stat_counter_attack)
        "damage bonus" -> stringResource(R.string.stat_damage_bonus)
        "spell damage bonus" -> stringResource(R.string.stat_spell_damage_bonus)
        "mana cost modifier" -> stringResource(R.string.stat_mana_cost)
        "cast speed bonus" -> stringResource(R.string.stat_cast_speed)
        "base health" -> stringResource(R.string.stat_base_hp)
        "base mana" -> stringResource(R.string.stat_base_mp)
        "base spirit" -> stringResource(R.string.stat_base_sp)
        "health regen" -> stringResource(R.string.stat_health_regen)
        "mana regen" -> stringResource(R.string.stat_mana_regen)
        "spirit regen" -> stringResource(R.string.stat_spirit_regen)
        "evade" -> stringResource(R.string.stat_evade)
        "block" -> stringResource(R.string.stat_block)
        "parry" -> stringResource(R.string.stat_parry)
        "resist" -> stringResource(R.string.stat_resist)
        "interference" -> stringResource(R.string.stat_interference)
        "burden" -> stringResource(R.string.stat_burden)
        "physical" -> stringResource(R.string.stat_physical)
        "magical" -> stringResource(R.string.stat_magical)
        "fire" -> stringResource(R.string.stat_fire)
        "cold" -> stringResource(R.string.stat_cold)
        "elec" -> stringResource(R.string.stat_elec)
        "wind" -> stringResource(R.string.stat_wind)
        "dark" -> stringResource(R.string.stat_dark)
        "void" -> stringResource(R.string.stat_void)
        "soul" -> stringResource(R.string.stat_soul)
        "spell" -> stringResource(R.string.stat_spell)
        "crushing" -> stringResource(R.string.stat_crushing)
        "slashing" -> stringResource(R.string.stat_slashing)
        "piercing" -> stringResource(R.string.stat_piercing)
        "magic score" -> stringResource(R.string.stat_magic_score)
        "proficiency factor" -> stringResource(R.string.stat_proficiency_factor)
        "mitigation reduction" -> stringResource(R.string.stat_mitigation_reduction)
        "counter-resist" -> stringResource(R.string.stat_counter_resist)
        "counter-parry" -> stringResource(R.string.stat_counter_parry)
        else -> {
            val viaEquip = HvDictionary.equipTerm(label, language)
            if (viaEquip != label) viaEquip else HvDictionary.text(label, language)
        }
    }
}

@Composable
private fun CombatStatGroup(
    id: String,
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
            )
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = isExpanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) { content() }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = valueColor)
    }
}

@Composable
private fun NewsAndEncounterCard(
    newsState: NewsMonitorState,
    dailyEncounterCount: Int = 0,
    isEnteringEncounter: Boolean,
    dawnHomeSessionId: String,
    onDawnSeen: (String) -> Unit,
    onDawnDismiss: (String) -> Unit,
    onCheck: () -> Unit,
    onEnterEncounter: () -> Unit,
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        newsState.latestDawnReward?.takeIf { it.shouldShowOnHome(dawnHomeSessionId) }?.let { dawn ->
            LaunchedEffect(dawn.utcDate) { onDawnSeen(dawn.utcDate) }
            DawnRewardCard(dawn, onDismiss = { onDawnDismiss(dawn.utcDate) })
        }
        EncounterCheckControls(
            state = newsState,
            dailyEncounterCount = dailyEncounterCount,
            onCheck = onCheck,
        )
        // 2. Random Encounter Card (active or invalidated — preserved until a new URL arrives)
        newsState.currentEncounter?.let { encounter ->
            val isInvalid = encounter.status == EncounterStatus.INVALIDATED
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isInvalid) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isInvalid) Icons.Default.Warning else Icons.Default.FlashOn,
                                contentDescription = null,
                                tint = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = if (isInvalid) {
                                    stringResource(R.string.encounter_invalid_title)
                                } else {
                                    stringResource(R.string.encounter_active_title)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Text(
                            text = timeFormatter.format(Date(encounter.discoveredAtMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }

                    Text(
                        text = stringResource(R.string.encounter_cached_key, encounter.encounterKey),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                    )

                    if (isInvalid) {
                        Text(
                            text = stringResource(R.string.encounter_unavailable),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }

                    Button(
                        onClick = onEnterEncounter,
                        enabled = !isEnteringEncounter,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isEnteringEncounter) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isInvalid) {
                                stringResource(R.string.encounter_retry_enter)
                            } else {
                                stringResource(R.string.encounter_enter)
                            }
                        )
                    }
                }
            }
        }

    }
}

@Composable
private fun HomeLotterySection(
    viewModel: CharacterStatsViewModel,
    onOpenWeaponLottery: () -> Unit,
    onOpenArmorLottery: () -> Unit,
) {
    val lotteryState by viewModel.lotteryState.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_lottery_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                    onClick = { viewModel.refreshLotteries(force = true) },
                    enabled = !lotteryState.isLoading,
                    modifier = Modifier.size(26.dp),
                ) {
                    if (lotteryState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.sub_refresh),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            HomeLotteryRow(
                badge = stringResource(R.string.home_lottery_weapon_badge),
                badgeContainer = MaterialTheme.colorScheme.primaryContainer,
                badgeContent = MaterialTheme.colorScheme.onPrimaryContainer,
                page = lotteryState.weaponLottery,
                language = language,
                onClick = onOpenWeaponLottery,
            )
            HorizontalDivider()
            HomeLotteryRow(
                badge = stringResource(R.string.home_lottery_armor_badge),
                badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
                badgeContent = MaterialTheme.colorScheme.onSecondaryContainer,
                page = lotteryState.armorLottery,
                language = language,
                onClick = onOpenArmorLottery,
            )
        }
    }
}

@Composable
private fun HomeLotteryRow(
    badge: String,
    badgeContainer: Color,
    badgeContent: Color,
    page: BazaarLotteryPage?,
    language: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = badgeContainer,
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeContent,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            val rawName = page?.grandPrizeName.orEmpty()
            if (rawName.isBlank()) {
                Text(
                    text = "-",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                // 与彩票页一致：中文重排 + 品质/词缀着色
                com.hv.pocket.core.ui.components.EquipmentStyledName(
                    rawName = rawName,
                    quality = com.hv.pocket.feature.character.data.EquipmentQuality.fromName(rawName),
                    language = language,
                    nameStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            if (page != null && rawName.isNotBlank()) {
                val timer = LotteryDictZh.shortDrawTimer(page.drawTimerText, language)
                val ticketBrief = stringResource(
                    R.string.home_lottery_tickets_brief,
                    page.ticketsHeld.toString(),
                    page.totalTicketsSoldFormatted,
                )
                Text(
                    text = if (timer.isNotBlank()) "$ticketBrief · $timer" else ticketBrief,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NavbarWarningsBanner(
    rawWarnings: List<String>,
    language: String,
    onJumpToEquipment: () -> Unit,
    onJumpToAbilities: () -> Unit,
    onJumpToArmory: () -> Unit,
    onJumpToMail: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            rawWarnings.forEach { raw ->
                val text = SettingsDictZh.navbarWarning(raw, language)
                val action: (() -> Unit)? = when {
                    raw.contains("Check equipment", ignoreCase = true) -> onJumpToEquipment
                    raw.contains("Repair", ignoreCase = true) ||
                        raw.contains("Damage", ignoreCase = true) -> onJumpToArmory
                    raw.contains("Check abilities", ignoreCase = true) -> onJumpToAbilities
                    raw.contains("Mail", ignoreCase = true) -> onJumpToMail
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { m -> if (action != null) m.clickable(onClick = action) else m },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = border,
        modifier = if (onClick != null) {
            Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun StaminaRecoveryDialog(
    staminaText: String,
    staminaStatusText: String,
    staminaDrainWarning: String,
    language: String,
    dialogState: StaminaDialogState,
    onUseRestorative: () -> Unit,
    onDismiss: () -> Unit,
) {
    val staminaInt = staminaText.trim().toIntOrNull()
    val isFull = staminaInt != null && staminaInt >= 99
    val energyStock = dialogState.energyDrinkCount
    val candyStock = dialogState.candyCount
    val hasAnyStock = (energyStock ?: 0) > 0 || (candyStock ?: 0) > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.home_stamina_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.home_stamina_current, staminaText),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                if (staminaStatusText.isNotBlank()) {
                    Text(
                        text = SettingsDictZh.staminaCondition(staminaStatusText, language),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (staminaStatusText.contains("Exhausted", ignoreCase = true)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                if (staminaDrainWarning.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = SettingsDictZh.staminaCondition(staminaDrainWarning, language),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                if (dialogState.isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.common_loading), style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                com.hv.pocket.core.ui.components.HvItemLabel(
                                    name = "Energy Drink",
                                    label = stringResource(R.string.home_stamina_energy_drink),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.home_stamina_stock, energyStock?.toString() ?: "-"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if ((energyStock ?: 0) > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                com.hv.pocket.core.ui.components.HvItemLabel(
                                    name = "Caffeinated Candy",
                                    label = stringResource(R.string.home_stamina_candy),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = stringResource(R.string.home_stamina_stock, candyStock?.toString() ?: "-"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if ((candyStock ?: 0) > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.home_stamina_rule_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isFull) {
                    Text(
                        text = stringResource(R.string.home_stamina_full),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else if (!dialogState.isLoading && !hasAnyStock) {
                    Text(
                        text = stringResource(R.string.home_stamina_no_items),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (dialogState.restoredOnce) {
                    Text(
                        text = stringResource(R.string.home_stamina_restored),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                dialogState.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUseRestorative,
                enabled = !dialogState.isLoading && !dialogState.isSubmitting && !isFull && hasAnyStock,
            ) {
                if (dialogState.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(stringResource(R.string.home_stamina_use_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )
}

private data class CanonicalChallengeTier(
    val key: String,
    val multNum: String,
    val unlockLv: Int,
)

private val CANONICAL_CHALLENGE_TIERS = listOf(
    CanonicalChallengeTier("Normal", "×1", 0),
    CanonicalChallengeTier("Hard", "×2", 25),
    CanonicalChallengeTier("Nightmare", "×3", 50),
    CanonicalChallengeTier("Hell", "×5", 100),
    CanonicalChallengeTier("Nintendo", "×10", 150),
    CanonicalChallengeTier("IWBTH", "×15", 200),
    CanonicalChallengeTier("PFUDOR", "×20", 250),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickDifficultyDialog(
    dialogState: DifficultyDialogState,
    personas: List<com.hv.pocket.feature.character.data.PersonaOption>,
    language: String,
    onSelectSet: (Int) -> Unit,
    onSelectDifficulty: (SettingsRadioOption) -> Unit,
    onSelectPersona: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isZh = HvDictionary.isZh(language)
    val isBusy = dialogState.isSubmitting || dialogState.isSwitchingSet || dialogState.isSwitchingPersona

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(if (isZh) "快捷切换" else "Quick Switch", modifier = Modifier.weight(1f))
                if (dialogState.isLoading || isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ── 顶部：装备套装切换（① ② ③）──
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isZh) "装备套装" else "Equipment Set",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val sets = dialogState.availableSets.ifEmpty { listOf(dialogState.activeSet) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sets.forEach { setNum ->
                            val selected = setNum == dialogState.activeSet
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 0.75.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isBusy && !selected) { onSelectSet(setNum) },
                            ) {
                                Text(
                                    text = "${circledSetNumber(setNum)} SET $setNum",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // ── 中部：固定 7 档难度（×1 ～ ×20），未解锁置灰，防止弹窗尺寸跳变 ──
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isZh) "战斗难度（×1 ～ ×20）" else "Challenge Level (×1 – ×20)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val optionByKey = remember(dialogState.options) {
                        dialogState.options.associateBy { it.label.trim().lowercase(Locale.ROOT) }
                    }
                    // 固定 2 行（4 + 3 均分列宽），无论解锁几档布局完全稳定不跳变
                    val rows = listOf(
                        CANONICAL_CHALLENGE_TIERS.subList(0, 4),
                        CANONICAL_CHALLENGE_TIERS.subList(4, 7),
                    )
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowItems.forEach { tier ->
                                val matched = optionByKey[tier.key.lowercase(Locale.ROOT)]
                                val isUnlocked = !dialogState.isLoading && matched != null
                                val isSelected = matched != null && matched.value == dialogState.selectedValue
                                val shortName = SettingsDictZh.challengeShortName(tier.key, language)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.tertiaryContainer
                                        isUnlocked -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 0.75.dp,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.tertiary
                                            isUnlocked -> MaterialTheme.colorScheme.outlineVariant
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = isUnlocked && !isBusy && !isSelected) {
                                            matched?.let(onSelectDifficulty)
                                        },
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                                    ) {
                                        Text(
                                            text = tier.multNum,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onTertiaryContainer
                                                isUnlocked -> MaterialTheme.colorScheme.onSurface
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                            },
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = shortName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onTertiaryContainer
                                                isUnlocked -> MaterialTheme.colorScheme.onSurfaceVariant
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (rowItems.size < 4) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // ── 底部：人格切换（Persona）──
                if (personas.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isZh) "人格切换" else "Persona",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            personas.forEach { persona ->
                                FilterChip(
                                    selected = persona.isSelected,
                                    enabled = !isBusy && !persona.isSelected,
                                    onClick = { onSelectPersona(persona.id) },
                                    label = {
                                        Text(
                                            text = persona.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (persona.isSelected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                dialogState.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )
}

@Composable
private fun LevelProgressDialog(
    levelOnlyText: String,
    progress: LevelProgressInfo?,
    onDismiss: () -> Unit,
) {
    val nf = remember { NumberFormat.getNumberInstance(Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text("${stringResource(R.string.home_level_title)} · $levelOnlyText") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    progress == null -> {
                        Text(
                            text = stringResource(R.string.home_level_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    progress.isMaxLevel -> {
                        Text(
                            text = stringResource(R.string.home_level_max),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(
                            progress = { 1f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        )
                    }
                    else -> {
                        val pctText = String.format(Locale.US, "%.2f", progress.progressPercent)
                        Text(
                            text = stringResource(R.string.home_level_current_progress, pctText),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(
                            progress = { (progress.progressPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = stringResource(R.string.home_level_exp_remaining, nf.format(progress.expToNext)),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_level_exp_level,
                                nf.format(progress.currentLevelExp),
                                nf.format(progress.currentLevelRequired),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_level_exp_total,
                                nf.format(progress.totalExp),
                                nf.format(progress.nextLevelTotalExp),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) }
        },
    )
}

@Composable
private fun WorldSwitchDialog(
    isCurrentlyIsekai: Boolean,
    seasonText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = {
            Text(
                stringResource(
                    if (isCurrentlyIsekai) R.string.world_switch_to_main_title
                    else R.string.world_switch_to_isekai_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isCurrentlyIsekai && seasonText.isNotBlank()) {
                    Text(
                        text = seasonText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = stringResource(
                        if (isCurrentlyIsekai) R.string.world_switch_to_main_desc
                        else R.string.world_switch_to_isekai_desc,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(stringResource(R.string.world_switch)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

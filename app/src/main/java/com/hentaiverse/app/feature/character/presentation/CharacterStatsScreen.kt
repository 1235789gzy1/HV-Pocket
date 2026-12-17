package com.hentaiverse.app.feature.character.presentation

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import com.hentaiverse.app.feature.battle.presentation.PreBattleConfirmDialog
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
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.AdaptiveTwoColumnContainer
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.ui.rotation.rotateDialogWithDevice
import com.hentaiverse.app.core.ui.rotation.rotateWithDevice
import com.hentaiverse.app.core.data.preferences.LocalUiLayoutConfig
import com.hentaiverse.app.core.data.preferences.UiLayoutConfig
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.LotteryDictZh
import com.hentaiverse.app.core.hv.i18n.SettingsDictZh
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.theme.HvColors
import com.hentaiverse.app.feature.bazaar.data.BazaarLotteryPage
import com.hentaiverse.app.feature.character.data.AttributeExpCalculator
import com.hentaiverse.app.feature.character.data.CharacterOverviewPage
import com.hentaiverse.app.feature.character.data.CurrencyBalances
import com.hentaiverse.app.feature.character.data.GpUnit
import com.hentaiverse.app.feature.character.data.LevelProgressInfo
import com.hentaiverse.app.feature.character.data.PersonaOption
import com.hentaiverse.app.feature.character.data.PrimaryAttributeItem
import com.hentaiverse.app.feature.character.data.SettingsRadioOption
import com.hentaiverse.app.feature.character.data.StatEntry
import com.hentaiverse.app.feature.character.data.StatGroup
import java.text.NumberFormat
import com.hentaiverse.app.feature.news.data.EncounterRecord
import com.hentaiverse.app.feature.news.data.EncounterStatus
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.presentation.DawnRewardCard
import com.hentaiverse.app.feature.news.presentation.EncounterCheckControls
import com.hentaiverse.app.feature.news.presentation.LocalDawnHomeSession
import com.hentaiverse.app.navigation.Screen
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
fun CharacterStatsScreen(
    navController: NavController,
    viewModel: CharacterStatsViewModel = hiltViewModel(),
) {
    val dawnHomeSessionId = LocalDawnHomeSession.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val encounterFeedback by viewModel.encounterFeedback.collectAsStateWithLifecycle()
    val isIsekaiMode by viewModel.isIsekaiMode.collectAsStateWithLifecycle()
    val staminaDialog by viewModel.staminaDialog.collectAsStateWithLifecycle()
    val difficultyDialog by viewModel.difficultyDialog.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"

    var showLevelDialog by remember { mutableStateOf(false) }
    var showWorldSwitchDialog by remember { mutableStateOf(false) }

    val statusText = uiState.statusMessageRes?.let { stringResource(it) }
    LaunchedEffect(statusText) {
        if (statusText != null) {
            snackbarHostState.showSnackbar(statusText)
            viewModel.dismissStatusMessage()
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
            language = language,
            onSelect = { viewModel.applyDifficulty(it) },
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
            },
            onDismiss = { showWorldSwitchDialog = false },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                expandedHeight = 56.dp,
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.nav_character))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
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
                            if (page.difficultyName.isNotBlank()) {
                                val diffLabel = SettingsDictZh.challengeShortName(page.difficultyName, language)
                                val diffMult = SettingsDictZh.challengeMultiplier(page.difficultyName)
                                StatusChip(
                                    label = if (diffMult.isNotBlank()) "⚔️ $diffLabel $diffMult" else "⚔️ $diffLabel",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    onClick = { viewModel.openDifficultyDialog() },
                                )
                            }
                            StatusChip(
                                label = page.levelOnlyText,
                                onClick = { showLevelDialog = true },
                            )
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
                    if (page.hasUnreadMail) {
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
                                    Badge(containerColor = MaterialTheme.colorScheme.error)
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
                    IconButton(
                        onClick = onRefreshAll,
                        enabled = !uiState.isLoadingCharacter && !uiState.isSubmittingAction,
                    ) {
                        if (uiState.isLoadingCharacter) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.common_refresh),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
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
    val isEnteringEncounter by viewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    var showEncounterPreBattle by remember { mutableStateOf(false) }

    if (showEncounterPreBattle) {
        PreBattleConfirmDialog(
            title = stringResource(R.string.encounter_title),
            details = stringResource(R.string.encounter_prebattle_details),
            isEntering = isEnteringEncounter,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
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
    val isIsekai = com.hentaiverse.app.core.data.preferences.LocalIsIsekai.current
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
            title = { Text("重命名当前人格") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("新人格名称（仅限英文/数字）") },
                        singleLine = true,
                        isError = hasNonAscii || trimmed.length > 24,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = when {
                            hasNonAscii -> "网页不支持中文或特殊非 ASCII 字符，提交会报错，请仅使用英文、数字、空格或常用符号。"
                            trimmed.length > 24 -> "名称过长，请控制在 24 个字符以内。"
                            else -> "仅支持英文、数字、空格与基本符号（网页不支持中文）。"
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
            title = { Text(if (isClone) "克隆当前人格" else "新建空白人格") },
            text = {
                Text(
                    if (isClone) {
                        "确定要克隆「${selectedOption.name}」的属性加点、装备套装与技能配置来创建新人格吗？此操作不可逆，创建后的人格无法删除。"
                    } else {
                        "确定要创建一个空白人格吗？此操作不可逆，创建后的人格无法删除。"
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
                        contentDescription = "重命名人格",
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
                        Text("克隆新建人格", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { pendingCreateMode = "blank" },
                        enabled = canCreateBlank && !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("新建空白人格", style = MaterialTheme.typography.labelSmall)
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                )
            }
            if (hasPendingChanges && usableExp != null && remainingExp != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    )
                    Text(
                        text = stringResource(R.string.character_exp_remaining, AttributeExpCalculator.formatExp(remainingExp)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasEnoughExp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }

            Text(
                text = stringResource(R.string.character_tap_edit_hint),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.padding(top = 2.dp),
            )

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
        Column(modifier = Modifier.weight(1.4f)) {
            Text(nameLabel, style = MaterialTheme.typography.bodyMedium)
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
        EncounterCheckControls(newsState, onCheck)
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
                com.hentaiverse.app.core.ui.components.EquipmentStyledName(
                    rawName = rawName,
                    quality = com.hentaiverse.app.feature.character.data.EquipmentQuality.fromName(rawName),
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
                                com.hentaiverse.app.core.ui.components.HvItemLabel(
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
                                com.hentaiverse.app.core.ui.components.HvItemLabel(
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

@Composable
private fun QuickDifficultyDialog(
    dialogState: DifficultyDialogState,
    language: String,
    onSelect: (SettingsRadioOption) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.home_difficulty_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (dialogState.isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.common_loading), style = MaterialTheme.typography.bodySmall)
                    }
                } else if (dialogState.options.isEmpty()) {
                    Text(
                        text = dialogState.errorMessage ?: stringResource(R.string.home_difficulty_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    dialogState.options.forEach { opt ->
                        val isSelected = opt.value == dialogState.selectedValue
                        val info = SettingsDictZh.challengeInfo(opt.label, language)
                        val title = info?.titleZh ?: opt.label
                        val subtitle = info?.detailZh ?: opt.description
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !dialogState.isSubmitting) { onSelect(opt) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { if (!dialogState.isSubmitting) onSelect(opt) },
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val mult = SettingsDictZh.challengeMultiplier(opt.label)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (mult.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                            },
                                        ) {
                                            Text(
                                                text = mult,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
                dialogState.errorMessage?.takeIf { dialogState.options.isNotEmpty() }?.let { err ->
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

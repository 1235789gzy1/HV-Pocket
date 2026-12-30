package com.hv.pocket.feature.battle.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.RuleSkillCatalogEntry
import com.hv.pocket.feature.battle.domain.BattleMacro
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot

private const val BATTLE_SETTINGS_ANIM_DURATION = 280

private sealed interface BattleSettingsSubPage {
    val depth: Int

    data object Root : BattleSettingsSubPage {
        override val depth: Int = 0
    }
    data object Rules : BattleSettingsSubPage {
        override val depth: Int = 1
    }
    data class BasicPresets(val returnTo: BattleSettingsSubPage = Rules) : BattleSettingsSubPage {
        override val depth: Int = 2
    }
    data class EditRule(
        val existing: BattleRule?,
        val returnTo: BattleSettingsSubPage = Rules,
    ) : BattleSettingsSubPage {
        override val depth: Int = 3
    }
    data object ShortcutButtons : BattleSettingsSubPage {
        override val depth: Int = 1
    }
}

/**
 * 全屏「战斗设置」与子页面宿主（战斗内覆盖层 & 设置页完全共用）：
 * - 进出与子页面切换动画与全局 NavHost 保持完全一致（280ms 淡入淡出 + 横向滑入滑出 + 返回缩放）
 * - Root：战斗设置（战斗规则入口、快捷宏栏位入口、显示设置、布局与模块长按排序）
 * - Rules / EditRule：战斗规则列表与积木式编辑器
 * - Macros / EditMacro：快捷宏栏位管理与仅限自身生效的动作编辑器
 */
@Composable
fun BattleSettingsFullScreenHost(
    visible: Boolean = true,
    prefs: AppPreferences,
    rules: List<BattleRule>,
    isekaiRules: List<BattleRule> = emptyList(),
    macros: List<BattleMacro>,
    isInBattle: Boolean,
    equippedWeapon: EquippedWeaponSnapshot,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onSetBuffDisplay: (String) -> Unit,
    onSetShowHitEffects: (Boolean) -> Unit,
    onSetShowSpikeHitEffects: (Boolean) -> Unit = {},
    onSetShowMonsterHp: (Boolean) -> Unit,
    onSetShortenMonsterHpBars: (Boolean) -> Unit,
    onSetQuickBarAutoCompact: (Boolean) -> Unit = {},
    onSetRiddleAlert: (Boolean) -> Unit = {},
    onSetPipAutoEnter: (Boolean) -> Unit = {},
    onSetDisableSparkAlert: (Boolean) -> Unit = {},
    onSetShowLogDrawer: (Boolean) -> Unit,
    onSetShowSlot: (BattleModuleSlot, Boolean) -> Unit,
    onSetLayoutOrder: (List<BattleModuleSlot>) -> Unit,
    onSetShortcutLayout: (Int, Int) -> Unit = { _, _ -> },
    onToggleRule: (String, Boolean, Boolean) -> Unit,
    onMoveRule: (String, Int, Boolean) -> Unit,
    onReorderRule: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteRule: (String, Boolean) -> Unit,
    onSaveRule: (BattleRule, Boolean) -> Unit,
    onSaveRulesBatch: (List<BattleRule>, Boolean) -> Unit = { list, isekai -> list.forEach { onSaveRule(it, isekai) } },
    onImportRules: (String, Boolean, Boolean, com.hv.pocket.feature.battle.domain.RuleTriggerKind?, (Result<Int>) -> Unit) -> Unit,
    onSyncWorlds: (Boolean, Boolean, (Int) -> Unit) -> Unit = { _, _, _ -> },
    onToggleMacro: (String, Boolean) -> Unit,
    onMoveMacro: (String, Int) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onSaveMacro: (BattleMacro) -> Unit,
    onImportMacros: (String, (Result<Int>) -> Unit) -> Unit,
    onResetMacros: () -> Unit,
    onClose: () -> Unit,
) {
    var currentPage by remember { mutableStateOf<BattleSettingsSubPage>(BattleSettingsSubPage.Root) }
    // 当前正在编辑的战斗配置世界（主世界 vs 异世界，相互隔离，顶部支持一键同步）
    var editingIsekaiWorld by remember(visible, prefs.isekaiMode) { mutableStateOf(prefs.isekaiMode) }
    var showSyncConfirmDialog by remember { mutableStateOf(false) }
    val activeRules = if (editingIsekaiWorld) isekaiRules else rules
    val isZh = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh") == true
    val worldLabel = if (editingIsekaiWorld) {
        if (isZh) "异世界" else "Isekai"
    } else {
        if (isZh) "主世界" else "Persistent"
    }
    val otherWorldLabel = if (editingIsekaiWorld) {
        if (isZh) "主世界" else "Persistent"
    } else {
        if (isZh) "异世界" else "Isekai"
    }
    val hostContext = androidx.compose.ui.platform.LocalContext.current

    // 记忆规则列表、基础预设、快捷按钮栏位三页的滚动位置：编辑积木返回后精准停留在原处
    var presetSelectedCategory by remember { mutableStateOf("全部") }
    val rulesListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val presetListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val shortcutButtonsListState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(visible) {
        if (visible) {
            currentPage = BattleSettingsSubPage.Root
        }
    }

    BackHandler(enabled = visible) {
        currentPage = when (val p = currentPage) {
            BattleSettingsSubPage.Root -> {
                onClose()
                return@BackHandler
            }
            BattleSettingsSubPage.Rules -> BattleSettingsSubPage.Root
            is BattleSettingsSubPage.BasicPresets -> p.returnTo
            is BattleSettingsSubPage.EditRule -> p.returnTo
            BattleSettingsSubPage.ShortcutButtons -> BattleSettingsSubPage.Root
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize().zIndex(20f),
        enter = fadeIn(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
            slideInHorizontally(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) { it },
        exit = fadeOut(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
            scaleOut(targetScale = 0.92f, animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
            slideOutHorizontally(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) { it },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            AnimatedContent(
                targetState = currentPage,
                label = "battle_settings_subpage",
                transitionSpec = {
                    val isForward = targetState.depth >= initialState.depth
                    if (isForward) {
                        (fadeIn(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION),
                            )) togetherWith
                            (fadeOut(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
                                slideOutOfContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                    animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION),
                                ))
                    } else {
                        (fadeIn(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION),
                            )) togetherWith
                            (fadeOut(animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
                                scaleOut(targetScale = 0.92f, animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION)) +
                                slideOutOfContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                                    animationSpec = tween(BATTLE_SETTINGS_ANIM_DURATION),
                                ))
                    }
                },
            ) { page ->
                when (page) {
            BattleSettingsSubPage.Root -> {
                val buttonRuleCount = activeRules.count {
                    it.enabled && it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
                }
                BattleSettingsPage(
                    prefs = prefs,
                    editingIsekaiWorld = editingIsekaiWorld,
                    onSelectWorld = { editingIsekaiWorld = it },
                    onRequestSync = { showSyncConfirmDialog = true },
                    enabledRuleCount = activeRules.count {
                        it.enabled && it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.ENEMY_TAP
                    },
                    enabledMacroCount = buttonRuleCount,
                    onBack = onClose,
                    onOpenRules = { currentPage = BattleSettingsSubPage.Rules },
                    onOpenMacros = { currentPage = BattleSettingsSubPage.ShortcutButtons },
                    onSetBuffDisplay = onSetBuffDisplay,
                    onSetShowHitEffects = onSetShowHitEffects,
                    onSetShowSpikeHitEffects = onSetShowSpikeHitEffects,
                    onSetShowMonsterHp = onSetShowMonsterHp,
                    onSetShortenMonsterHpBars = onSetShortenMonsterHpBars,
                    onSetQuickBarAutoCompact = onSetQuickBarAutoCompact,
                    onSetDisableSparkAlert = onSetDisableSparkAlert,
                    onSetShowLogDrawer = onSetShowLogDrawer,
                    onSetShowSlot = onSetShowSlot,
                    onSetLayoutOrder = onSetLayoutOrder,
                )
            }

            BattleSettingsSubPage.Rules -> {
                // 战斗规则列表仅展示「点击怪物触发」的规则，不混入按钮积木（按钮统一在快捷按钮栏位管理）
                val tapOnlyRules = activeRules.filter {
                    it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.ENEMY_TAP
                }
                val displayedWeapon = remember(
                    editingIsekaiWorld,
                    prefs.isekaiMode,
                    prefs.lastMainHandName,
                    prefs.lastMainHandCategory,
                    prefs.lastMainHandNameIsekai,
                    prefs.lastMainHandCategoryIsekai,
                    equippedWeapon,
                ) {
                    if (editingIsekaiWorld == prefs.isekaiMode && equippedWeapon.isKnown) {
                        equippedWeapon
                    } else {
                        val raw = if (editingIsekaiWorld) prefs.lastMainHandNameIsekai else prefs.lastMainHandName
                        val cat = if (editingIsekaiWorld) prefs.lastMainHandCategoryIsekai else prefs.lastMainHandCategory
                        if (raw.isNotBlank()) {
                            EquippedWeaponSnapshot.fromRawName(rawName = raw, slotCategoryHint = cat)
                        } else {
                            EquippedWeaponSnapshot()
                        }
                    }
                }
                BattleRulesPage(
                    rules = tapOnlyRules,
                    worldLabel = worldLabel,
                    onRequestSync = { showSyncConfirmDialog = true },
                    equippedWeapon = displayedWeapon,
                    carriedItems = carriedItems,
                    listState = rulesListState,
                    onBack = { currentPage = BattleSettingsSubPage.Root },
                    onCreateNew = { currentPage = BattleSettingsSubPage.EditRule(null, returnTo = BattleSettingsSubPage.Rules) },
                    onEditRule = { rule -> currentPage = BattleSettingsSubPage.EditRule(rule, returnTo = BattleSettingsSubPage.Rules) },
                    onToggle = { id, en -> onToggleRule(id, en, editingIsekaiWorld) },
                    onMove = { id, d -> onMoveRule(id, d, editingIsekaiWorld) },
                    onReorder = { fromId, toId -> onReorderRule(fromId, toId, editingIsekaiWorld) },
                    onDelete = { id -> onDeleteRule(id, editingIsekaiWorld) },
                    onImport = { raw, overwrite, forceKind, cb -> onImportRules(raw, editingIsekaiWorld, overwrite, forceKind, cb) },
                    onOpenBasicPresets = {
                        currentPage = BattleSettingsSubPage.BasicPresets(returnTo = BattleSettingsSubPage.Rules)
                    },
                )
            }

            is BattleSettingsSubPage.BasicPresets -> {
                BasicRulePresetsPage(
                    selectedCategory = presetSelectedCategory,
                    onSelectCategory = { presetSelectedCategory = it },
                    listState = presetListState,
                    onBack = { currentPage = page.returnTo },
                    onAddDirectly = { tpl -> onSaveRule(tpl.buildRule(), editingIsekaiWorld) },
                    onAddRulesBatch = { rules ->
                        rules.forEach { onSaveRule(it, editingIsekaiWorld) }
                    },
                    onEditBeforeAdd = { tpl ->
                        currentPage = BattleSettingsSubPage.EditRule(
                            existing = tpl.buildRule(),
                            returnTo = page,
                        )
                    },
                    onEditRuleBeforeAdd = { rule ->
                        currentPage = BattleSettingsSubPage.EditRule(
                            existing = rule,
                            returnTo = page,
                        )
                    },
                )
            }

            is BattleSettingsSubPage.EditRule -> {
                BattleRuleEditPage(
                    existingRule = page.existing,
                    allRules = activeRules,
                    carriedItems = carriedItems,
                    skillCatalog = skillCatalog,
                    onBack = { currentPage = page.returnTo },
                    onSave = { saved ->
                        onSaveRule(saved, editingIsekaiWorld)
                        currentPage = page.returnTo
                    },
                    onExtractStandaloneRule = { extracted -> onSaveRule(extracted, editingIsekaiWorld) },
                    onDeleteMergedSourceRule = { mergedId -> onDeleteRule(mergedId, editingIsekaiWorld) },
                )
            }

            BattleSettingsSubPage.ShortcutButtons -> {
                val buttonRules = activeRules.filter {
                    it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
                }
                BattleShortcutButtonsPage(
                    buttonRules = buttonRules,
                    worldLabel = worldLabel,
                    onRequestSync = { showSyncConfirmDialog = true },
                    listState = shortcutButtonsListState,
                    shortcutColumns = prefs.battleShortcutColumns,
                    shortcutRows = prefs.battleShortcutRows,
                    onSetShortcutLayout = onSetShortcutLayout,
                    onBack = { currentPage = BattleSettingsSubPage.Root },
                    onToggle = { id, en -> onToggleRule(id, en, editingIsekaiWorld) },
                    onMove = { id, d -> onMoveRule(id, d, editingIsekaiWorld) },
                    onReorder = { fromId, toId -> onReorderRule(fromId, toId, editingIsekaiWorld) },
                    onSaveRule = { r -> onSaveRule(r, editingIsekaiWorld) },
                    onSaveRulesBatch = { list -> onSaveRulesBatch(list, editingIsekaiWorld) },
                    onImport = { raw, overwrite, cb ->
                        onImportRules(
                            raw,
                            editingIsekaiWorld,
                            overwrite,
                            com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON,
                            cb,
                        )
                    },
                    onEditRule = { rule ->
                        currentPage = BattleSettingsSubPage.EditRule(
                            existing = rule,
                            returnTo = BattleSettingsSubPage.ShortcutButtons,
                        )
                    },
                    onDelete = { id -> onDeleteRule(id, editingIsekaiWorld) },
                    onCreateNewButtonRule = {
                        currentPage = BattleSettingsSubPage.EditRule(
                            existing = BattleRule(
                                id = java.util.UUID.randomUUID().toString(),
                                name = "",
                                enabled = true,
                                triggerKind = com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON,
                            ),
                            returnTo = BattleSettingsSubPage.ShortcutButtons,
                        )
                    },
                    onOpenButtonPresets = {
                        presetSelectedCategory = "战斗快捷按钮"
                        currentPage = BattleSettingsSubPage.BasicPresets(returnTo = BattleSettingsSubPage.ShortcutButtons)
                    },
                )
            }
                }
            }

            if (showSyncConfirmDialog) {
                var syncOverwrite by remember { mutableStateOf(false) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showSyncConfirmDialog = false },
                    title = {
                        Text(
                            if (isZh) "同步战斗配置（二次确认）" else "Sync Battle Config",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isZh) {
                                    "来源：「$worldLabel」（共 ${activeRules.size} 条） → 目标：「$otherWorldLabel」"
                                } else {
                                    "Source: $worldLabel (${activeRules.size}) → Target: $otherWorldLabel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !syncOverwrite,
                                    onClick = { syncOverwrite = false },
                                    label = { Text(if (isZh) "增量同步" else "Incremental", style = MaterialTheme.typography.labelSmall) },
                                )
                                FilterChip(
                                    selected = syncOverwrite,
                                    onClick = { syncOverwrite = true },
                                    label = { Text(if (isZh) "覆盖同步" else "Overwrite", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                            Text(
                                text = if (syncOverwrite) {
                                    if (isZh) {
                                        "⚠ 覆盖模式：将清空「$otherWorldLabel」原有全部规则与快捷按钮，完全替换为「$worldLabel」配置。"
                                    } else {
                                        "⚠ Overwrite: clears all existing rules & shortcut buttons in $otherWorldLabel and replaces them with $worldLabel."
                                    }
                                } else {
                                    if (isZh) {
                                        "增量模式：保留「$otherWorldLabel」原有配置，仅追加目标中尚未存在的规则与快捷按钮。"
                                    } else {
                                        "Incremental: keeps existing $otherWorldLabel config and appends only missing rules & shortcut buttons."
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (syncOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val overwriteMode = syncOverwrite
                                showSyncConfirmDialog = false
                                onSyncWorlds(editingIsekaiWorld, overwriteMode) { count ->
                                    val msg = if (overwriteMode) {
                                        if (isZh) "已覆盖同步 $count 条配置到「$otherWorldLabel」" else "Overwrote $otherWorldLabel with $count rules"
                                    } else {
                                        if (isZh) "已增量追加 $count 条新配置到「$otherWorldLabel」" else "Appended $count new rules to $otherWorldLabel"
                                    }
                                    android.widget.Toast.makeText(
                                        hostContext,
                                        msg,
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        ) {
                            Text(
                                if (syncOverwrite) {
                                    if (isZh) "确认覆盖同步" else "Confirm Overwrite"
                                } else {
                                    if (isZh) "确认增量同步" else "Confirm Incremental"
                                },
                                color = if (syncOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showSyncConfirmDialog = false }) {
                            Text(if (isZh) "取消" else "Cancel")
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BattleSettingsPage(
    prefs: AppPreferences,
    editingIsekaiWorld: Boolean,
    onSelectWorld: (Boolean) -> Unit,
    onRequestSync: () -> Unit,
    enabledRuleCount: Int,
    enabledMacroCount: Int,
    onBack: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenMacros: () -> Unit,
    onSetBuffDisplay: (String) -> Unit,
    onSetShowHitEffects: (Boolean) -> Unit,
    onSetShowSpikeHitEffects: (Boolean) -> Unit = {},
    onSetShowMonsterHp: (Boolean) -> Unit,
    onSetShortenMonsterHpBars: (Boolean) -> Unit,
    onSetQuickBarAutoCompact: (Boolean) -> Unit = {},
    onSetRiddleAlert: (Boolean) -> Unit = {},
    onSetPipAutoEnter: (Boolean) -> Unit = {},
    onSetDisableSparkAlert: (Boolean) -> Unit = {},
    onSetShowLogDrawer: (Boolean) -> Unit,
    onSetShowSlot: (BattleModuleSlot, Boolean) -> Unit,
    onSetLayoutOrder: (List<BattleModuleSlot>) -> Unit,
    onSetShortcutLayout: (Int, Int) -> Unit = { _, _ -> },
) {
    var localOrder by remember { mutableStateOf(prefs.battleLayoutOrder) }
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 58.dp.toPx() }
    var draggingSlot by remember { mutableStateOf<BattleModuleSlot?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(prefs.battleLayoutOrder) {
        if (draggingSlot == null) {
            localOrder = prefs.battleLayoutOrder
        }
    }
    val currentOrder by rememberUpdatedState(localOrder)
    val currentOnSetOrder by rememberUpdatedState(onSetLayoutOrder)
    val isLandscape = LocalIsLandscape.current

    val rulesAndDisplayContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // ── 战斗规则入口卡片 ────────────────────────────────────────────────
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenRules),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.battle_settings_open_rules),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.battle_settings_rules_summary, enabledRuleCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ── 快捷宏栏位入口卡片 ──────────────────────────────────────────────
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMacros),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    val isZhShortcut = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh") == true
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isZhShortcut) "快捷按钮栏位" else "Battle Shortcut Buttons",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isZhShortcut) {
                                "已绑定 $enabledMacroCount 个战斗快捷按钮（由条件判断引擎统一管理）"
                            } else {
                                "$enabledMacroCount active shortcut buttons (managed by Condition Engine)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ── 显示设置 ────────────────────────────────────────────────────────
            Text(
                text = stringResource(R.string.battle_settings_section_display),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingSwitchRow(
                        title = stringResource(R.string.battle_settings_show_hit_effects),
                        subtitle = null,
                        checked = prefs.battleShowHitEffects,
                        onCheckedChange = onSetShowHitEffects,
                    )
                    if (prefs.battleShowHitEffects) {
                        SettingSwitchRow(
                            title = stringResource(R.string.battle_settings_show_spike_hit_effects),
                            subtitle = stringResource(R.string.battle_settings_show_spike_hit_effects_hint),
                            checked = prefs.battleShowSpikeHitEffects,
                            onCheckedChange = onSetShowSpikeHitEffects,
                        )
                    }
                    SettingSwitchRow(
                        title = stringResource(R.string.battle_settings_show_monster_hp),
                        subtitle = stringResource(R.string.battle_settings_show_monster_hp_hint),
                        checked = prefs.battleShowMonsterHp,
                        onCheckedChange = onSetShowMonsterHp,
                    )
                    SettingSwitchRow(
                        title = stringResource(R.string.battle_settings_shorten_monster_hp_bars),
                        subtitle = stringResource(R.string.battle_settings_shorten_monster_hp_bars_hint),
                        checked = prefs.battleShortenMonsterHpBars,
                        onCheckedChange = onSetShortenMonsterHpBars,
                    )
                    SettingSwitchRow(
                        title = stringResource(R.string.battle_settings_quick_bar_auto_compact),
                        subtitle = stringResource(R.string.battle_settings_quick_bar_auto_compact_hint),
                        checked = prefs.battleQuickBarAutoCompact,
                        onCheckedChange = onSetQuickBarAutoCompact,
                    )
                    val isZh = com.hv.pocket.core.hv.HvDictionary.isZh(prefs.language)
                    SettingSwitchRow(
                        title = if (isZh) "战斗小窗（画中画）" else "Battle Mini-Window (PiP)",
                        subtitle = if (isZh) {
                            "战斗中回到桌面或切换应用时自动进入系统画中画小窗，底部自动映射前 3 个已启用快捷按钮。"
                        } else {
                            "Automatically enter Picture-in-Picture when leaving the app during battle, mapping your first 3 enabled shortcut buttons."
                        },
                        checked = prefs.battlePipAutoEnter,
                        onCheckedChange = onSetPipAutoEnter,
                    )
                    SettingSwitchRow(
                        title = if (isZh) "小马题振动与提示音警告" else "Riddlemaster Vibration & Sound Alert",
                        subtitle = if (isZh) {
                            "战斗中出现小马答题（Riddlemaster）时触发三连振动与提示音（跟随系统媒体音量），便于息屏或切后台时及时回来作答。"
                        } else {
                            "Vibrate and play an alert tone (following media volume) when a Riddlemaster appears."
                        },
                        checked = prefs.battleRiddleAlert,
                        onCheckedChange = onSetRiddleAlert,
                    )
                    // 危险功能：关闭生命火花弹窗（标红警示）
                    val dangerColor = MaterialTheme.colorScheme.error
                    Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, dangerColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (isZh) "⚠️ 关闭生命火花弹窗（危险功能）" else "⚠️ Disable Spark of Life Popup (Dangerous)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = dangerColor,
                                )
                                Text(
                                    text = if (isZh) {
                                        "危险：开启后爆火花将不再弹窗、振动或中断长按/循环，极易导致未及时补救而死亡！请确保积木规则已完善爆火花处理。"
                                    } else {
                                        "Danger: Triggering Spark of Life will no longer show a warning popup, vibrate, or stop auto-loops. High risk of death unless your rules handle it!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = dangerColor.copy(alpha = 0.88f),
                                )
                            }
                            Switch(
                                checked = prefs.battleDisableSparkAlert,
                                onCheckedChange = onSetDisableSparkAlert,
                                colors = androidx.compose.material3.SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onError,
                                    checkedTrackColor = dangerColor,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    val layoutModulesContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // ── 布局与模块（长按拖拽排序 + 开关） ───────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.battle_settings_layout_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.battle_settings_layout_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { onSetLayoutOrder(BattleModuleSlot.DEFAULT_ORDER) }) {
                    Text(stringResource(R.string.battle_settings_layout_reset))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                localOrder.forEachIndexed { idx, slot ->
                    key(slot) {
                        val isDragging = draggingSlot == slot
                        val enabled = when (slot) {
                            BattleModuleSlot.STATUS_BAR -> prefs.battleShowStatusBar
                            BattleModuleSlot.ENEMY_LIST -> prefs.battleShowEnemyList
                            BattleModuleSlot.LOG_DRAWER -> prefs.battleShowLogDrawer
                            BattleModuleSlot.CUSTOM_BAR -> prefs.battleShowCustomBar
                            BattleModuleSlot.QUICK_BAR -> prefs.battleShowQuickBar
                            BattleModuleSlot.ACTION_BAR -> prefs.battleShowActionBar
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isDragging) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            tonalElevation = if (isDragging) 6.dp else 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                                .pointerInput(slot) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingSlot = slot
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val list = currentOrder
                                            val curIdx = list.indexOf(slot)
                                            if (curIdx >= 0) {
                                                if (dragOffsetY > rowHeightPx * 0.55f && curIdx < list.lastIndex) {
                                                    localOrder = list.toMutableList().apply {
                                                        add(curIdx + 1, removeAt(curIdx))
                                                    }
                                                    dragOffsetY -= rowHeightPx
                                                } else if (dragOffsetY < -rowHeightPx * 0.55f && curIdx > 0) {
                                                    localOrder = list.toMutableList().apply {
                                                        add(curIdx - 1, removeAt(curIdx))
                                                    }
                                                    dragOffsetY += rowHeightPx
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingSlot = null
                                            dragOffsetY = 0f
                                            currentOnSetOrder(currentOrder)
                                        },
                                        onDragCancel = {
                                            draggingSlot = null
                                            dragOffsetY = 0f
                                            currentOnSetOrder(currentOrder)
                                        },
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = slotDisplayName(slot),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val next = localOrder.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                                            localOrder = next
                                            onSetLayoutOrder(next)
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < localOrder.lastIndex) {
                                            val next = localOrder.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                                            localOrder = next
                                            onSetLayoutOrder(next)
                                        }
                                    },
                                    enabled = idx < localOrder.lastIndex,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = {
                                        if (slot == BattleModuleSlot.LOG_DRAWER) {
                                            onSetShowLogDrawer(it)
                                        }
                                        onSetShowSlot(slot, it)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = { Text(stringResource(R.string.battle_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ── 主世界 / 异世界 独立配置切换栏 ──────────────────────────────────
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val isZh = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh") == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !editingIsekaiWorld,
                            onClick = { onSelectWorld(false) },
                            label = { Text(if (isZh) "主世界配置" else "Persistent", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = editingIsekaiWorld,
                            onClick = { onSelectWorld(true) },
                            label = { Text(if (isZh) "异世界配置" else "Isekai", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    androidx.compose.material3.TextButton(
                        onClick = onRequestSync,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = if (editingIsekaiWorld) {
                                if (isZh) "同步→主世界" else "Sync→Persistent"
                            } else {
                                if (isZh) "同步→异世界" else "Sync→Isekai"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        rulesAndDisplayContent()
                    }
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        layoutModulesContent()
                    }
                }
            } else {
                rulesAndDisplayContent()
                layoutModulesContent()
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun slotDisplayName(slot: BattleModuleSlot): String = when (slot) {
    BattleModuleSlot.STATUS_BAR -> stringResource(R.string.battle_slot_status_bar)
    BattleModuleSlot.ENEMY_LIST -> stringResource(R.string.battle_slot_enemy_list)
    BattleModuleSlot.LOG_DRAWER -> stringResource(R.string.battle_slot_log_drawer)
    BattleModuleSlot.CUSTOM_BAR -> stringResource(R.string.battle_slot_custom_bar)
    BattleModuleSlot.QUICK_BAR -> stringResource(R.string.battle_slot_quick_bar)
    BattleModuleSlot.ACTION_BAR -> stringResource(R.string.battle_slot_action_bar)
}

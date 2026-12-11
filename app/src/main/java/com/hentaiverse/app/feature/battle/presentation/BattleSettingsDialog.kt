package com.hentaiverse.app.feature.battle.presentation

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
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.BattleModuleSlot
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.domain.BattleMacro
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot

private const val BATTLE_SETTINGS_ANIM_DURATION = 280

private sealed interface BattleSettingsSubPage {
    val depth: Int

    data object Root : BattleSettingsSubPage {
        override val depth: Int = 0
    }
    data object Rules : BattleSettingsSubPage {
        override val depth: Int = 1
    }
    data class EditRule(val existing: BattleRule?) : BattleSettingsSubPage {
        override val depth: Int = 2
    }
    data object Macros : BattleSettingsSubPage {
        override val depth: Int = 1
    }
    data class EditMacro(val existing: BattleMacro?) : BattleSettingsSubPage {
        override val depth: Int = 2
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
    macros: List<BattleMacro>,
    isInBattle: Boolean,
    equippedWeapon: EquippedWeaponSnapshot,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onSetBuffDisplay: (String) -> Unit,
    onSetShowHitEffects: (Boolean) -> Unit,
    onSetShowLogDrawer: (Boolean) -> Unit,
    onSetShowSlot: (BattleModuleSlot, Boolean) -> Unit,
    onSetLayoutOrder: (List<BattleModuleSlot>) -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
    onMoveRule: (String, Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSaveRule: (BattleRule) -> Unit,
    onImportRules: (String, (Result<Int>) -> Unit) -> Unit,
    onResetRules: () -> Unit,
    onToggleMacro: (String, Boolean) -> Unit,
    onMoveMacro: (String, Int) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onSaveMacro: (BattleMacro) -> Unit,
    onImportMacros: (String, (Result<Int>) -> Unit) -> Unit,
    onResetMacros: () -> Unit,
    onClose: () -> Unit,
) {
    var currentPage by remember { mutableStateOf<BattleSettingsSubPage>(BattleSettingsSubPage.Root) }

    LaunchedEffect(visible) {
        if (visible) {
            currentPage = BattleSettingsSubPage.Root
        }
    }

    BackHandler(enabled = visible) {
        currentPage = when (currentPage) {
            BattleSettingsSubPage.Root -> {
                onClose()
                return@BackHandler
            }
            BattleSettingsSubPage.Rules -> BattleSettingsSubPage.Root
            is BattleSettingsSubPage.EditRule -> BattleSettingsSubPage.Rules
            BattleSettingsSubPage.Macros -> BattleSettingsSubPage.Root
            is BattleSettingsSubPage.EditMacro -> BattleSettingsSubPage.Macros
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
                BattleSettingsPage(
                    prefs = prefs,
                    enabledRuleCount = rules.count { it.enabled },
                    enabledMacroCount = macros.count { it.enabled },
                    onBack = onClose,
                    onOpenRules = { currentPage = BattleSettingsSubPage.Rules },
                    onOpenMacros = { currentPage = BattleSettingsSubPage.Macros },
                    onSetBuffDisplay = onSetBuffDisplay,
                    onSetShowHitEffects = onSetShowHitEffects,
                    onSetShowLogDrawer = onSetShowLogDrawer,
                    onSetShowSlot = onSetShowSlot,
                    onSetLayoutOrder = onSetLayoutOrder,
                )
            }

            BattleSettingsSubPage.Rules -> {
                BattleRulesPage(
                    rules = rules,
                    equippedWeapon = equippedWeapon,
                    carriedItems = carriedItems,
                    onBack = { currentPage = BattleSettingsSubPage.Root },
                    onCreateNew = { currentPage = BattleSettingsSubPage.EditRule(null) },
                    onEditRule = { rule -> currentPage = BattleSettingsSubPage.EditRule(rule) },
                    onToggle = onToggleRule,
                    onMove = onMoveRule,
                    onDelete = onDeleteRule,
                    onImport = onImportRules,
                    onResetDefaults = onResetRules,
                )
            }

            is BattleSettingsSubPage.EditRule -> {
                BattleRuleEditPage(
                    existingRule = page.existing,
                    carriedItems = carriedItems,
                    skillCatalog = skillCatalog,
                    onBack = { currentPage = BattleSettingsSubPage.Rules },
                    onSave = { saved ->
                        onSaveRule(saved)
                        currentPage = BattleSettingsSubPage.Rules
                    },
                )
            }

            BattleSettingsSubPage.Macros -> {
                BattleMacrosPage(
                    macros = macros,
                    carriedItems = carriedItems,
                    onBack = { currentPage = BattleSettingsSubPage.Root },
                    onCreateNew = { currentPage = BattleSettingsSubPage.EditMacro(null) },
                    onEditMacro = { macro -> currentPage = BattleSettingsSubPage.EditMacro(macro) },
                    onToggle = onToggleMacro,
                    onMove = onMoveMacro,
                    onDelete = onDeleteMacro,
                    onImport = onImportMacros,
                    onResetDefaults = onResetMacros,
                )
            }

            is BattleSettingsSubPage.EditMacro -> {
                BattleMacroEditPage(
                    existingMacro = page.existing,
                    isInBattle = isInBattle,
                    carriedItems = carriedItems,
                    skillCatalog = skillCatalog,
                    onBack = { currentPage = BattleSettingsSubPage.Macros },
                    onSave = { saved ->
                        onSaveMacro(saved)
                        currentPage = BattleSettingsSubPage.Macros
                    },
                )
            }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BattleSettingsPage(
    prefs: AppPreferences,
    enabledRuleCount: Int,
    enabledMacroCount: Int,
    onBack: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenMacros: () -> Unit,
    onSetBuffDisplay: (String) -> Unit,
    onSetShowHitEffects: (Boolean) -> Unit,
    onSetShowLogDrawer: (Boolean) -> Unit,
    onSetShowSlot: (BattleModuleSlot, Boolean) -> Unit,
    onSetLayoutOrder: (List<BattleModuleSlot>) -> Unit,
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "快捷宏栏位",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "已启用 $enabledMacroCount 个快捷宏（仅限自身物品/卷轴与治疗增益魔法）",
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
                    SettingSwitchRow(
                        title = stringResource(R.string.battle_settings_show_log_drawer),
                        subtitle = stringResource(R.string.battle_settings_show_log_hint),
                        checked = prefs.battleShowLogDrawer,
                        onCheckedChange = onSetShowLogDrawer,
                    )
                }
            }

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
                                    onCheckedChange = { onSetShowSlot(slot, it) },
                                )
                            }
                        }
                    }
                }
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
    BattleModuleSlot.CUSTOM_BAR -> stringResource(R.string.battle_slot_custom_bar)
    BattleModuleSlot.QUICK_BAR -> stringResource(R.string.battle_slot_quick_bar)
    BattleModuleSlot.ACTION_BAR -> stringResource(R.string.battle_slot_action_bar)
}

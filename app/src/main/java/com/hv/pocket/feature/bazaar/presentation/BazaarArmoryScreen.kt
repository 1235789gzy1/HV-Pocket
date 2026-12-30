package com.hv.pocket.feature.bazaar.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.hv.pocket.R
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.ui.layout.rememberLandscapeHeaderCollapsible
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.EquipmentTextTranslator
import com.hv.pocket.core.ui.components.EquipFilterEmptyState
import com.hv.pocket.core.ui.components.EquipmentFilterSortBar
import com.hv.pocket.core.ui.components.ExcludeFilterConfig
import com.hv.pocket.core.ui.components.ExcludeFilterOption
import com.hv.pocket.core.ui.components.StandaloneQualityConfig
import com.hv.pocket.core.ui.components.EquipmentStyledName
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.feature.bazaar.data.ArmoryStatusTranslator
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.core.ui.components.rememberFilteredEquipment
import com.hv.pocket.core.ui.components.rememberPersistentEquipFilterState
import com.hv.pocket.core.ui.components.rememberPersistentStringSet
import com.hv.pocket.navigation.Screen
import com.hv.pocket.core.ui.theme.HvColors
import com.hv.pocket.feature.bazaar.data.ArmoryCharmEditState
import com.hv.pocket.feature.bazaar.data.ArmoryCharmSlot
import com.hv.pocket.feature.bazaar.data.ArmoryEquipRow
import com.hv.pocket.feature.bazaar.data.ArmoryFilter
import com.hv.pocket.feature.bazaar.data.ArmoryModifyAction
import com.hv.pocket.feature.bazaar.data.ArmoryModifyPage
import com.hv.pocket.feature.bazaar.data.ArmoryOrganizeAction
import com.hv.pocket.feature.bazaar.data.ArmoryScreenTab
import com.hv.pocket.feature.bazaar.data.ArmoryStatFusePage
import com.hv.pocket.feature.bazaar.data.StatFusionPlanner
import androidx.compose.foundation.BorderStroke
import com.hv.pocket.feature.character.data.EquipFilterState
import com.hv.pocket.feature.character.data.EquipSortOption
import com.hv.pocket.feature.character.data.EquipmentFilterSortEngine
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.QualityFacet
import com.hv.pocket.feature.character.presentation.EquipmentCompareDialog
import com.hv.pocket.feature.character.presentation.EquipmentDetailSheet
import java.text.NumberFormat
import java.util.Locale

// ─── The Armory (`?s=Bazaar&ss=am`) ───────────────────────────────────────────

private enum class ArmoryExcludeStatus(
    val labelRes: Int,
    val matches: (ArmoryEquipRow) -> Boolean,
) {
    EQUIPPED(R.string.eqa_armory_exclude_equipped, { it.isEquipped }),
    LOCKED(R.string.eqa_armory_exclude_locked, { it.isLocked }),
    PROTECTED(R.string.eqa_armory_exclude_protected, { it.isProtected }),
    PINNED(R.string.eqa_armory_exclude_pinned, { it.isPinned }),
    STORED(R.string.eqa_armory_exclude_stored, { it.isStored }),
}

@Composable
private fun ArmoryTabIntroBanner(screen: ArmoryScreenTab) {
    val introRes = when (screen) {
        ArmoryScreenTab.ORGANIZE -> R.string.armory_intro_organize
        ArmoryScreenTab.MODIFY -> R.string.armory_intro_modify
        ArmoryScreenTab.REPAIR -> R.string.armory_intro_repair
        ArmoryScreenTab.SOULBIND -> R.string.armory_intro_soulbind
        ArmoryScreenTab.PURCHASE -> R.string.armory_intro_purchase
        ArmoryScreenTab.SELL -> R.string.armory_intro_sell
        ArmoryScreenTab.SALVAGE -> R.string.armory_intro_salvage
    }
    var expanded by remember(screen) { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp),
                )
                Text(
                    text = stringResource(introRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(if (expanded) R.string.armory_intro_collapse else R.string.armory_intro_expand),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BazaarArmoryScreen(navController: NavController) {
    val viewModel: BazaarArmoryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsState()
    // Observe price updates so salvage estimates recompute automatically when prices change
    val priceSnapshot by viewModel.priceSnapshot.collectAsState()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val isZh = HvDictionary.isZh(language)

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    // 单件强化改造详情页/护符编辑/属性融合按返回键逐层退回
    BackHandler(enabled = state.charmEdit != null || state.statFusePage != null || state.modifyPage != null) {
        when {
            state.charmEdit != null -> viewModel.closeCharmSlot()
            state.statFusePage != null -> viewModel.closeStatFuse()
            else -> viewModel.closeModifyItem()
        }
    }

    val screenTabByKey = mapOf(
        "organize" to (ArmoryScreenTab.ORGANIZE to stringResource(R.string.armory_organize)),
        "modify" to (ArmoryScreenTab.MODIFY to stringResource(R.string.armory_modify)),
        "repair" to (ArmoryScreenTab.REPAIR to stringResource(R.string.armory_repair)),
        "soulbind" to (ArmoryScreenTab.SOULBIND to stringResource(R.string.armory_soulbind)),
        "purchase" to (ArmoryScreenTab.PURCHASE to stringResource(R.string.armory_purchase)),
        "sell" to (ArmoryScreenTab.SELL to stringResource(R.string.armory_sell)),
        "salvage" to (ArmoryScreenTab.SALVAGE to stringResource(R.string.armory_salvage)),
    )
    val screenTabs = com.hv.pocket.core.data.preferences.LocalUiLayoutConfig.current
        .normalizedArmoryTabs()
        .mapNotNull { screenTabByKey[it] }

    val allFilters = listOf(
        // 「全部」始终放在最前：不附加 filter 参数，一次列出整个军械库
        ArmoryFilter.ALL to stringResource(R.string.armory_type_all),
        ArmoryFilter.EQUIPPED to stringResource(R.string.eqa_armory_type_equipped),
        ArmoryFilter.NEW to stringResource(R.string.armory_type_new),
        ArmoryFilter.WEAPON_1H to stringResource(R.string.armory_type_onehanded),
        ArmoryFilter.WEAPON_2H to stringResource(R.string.armory_type_twohanded),
        ArmoryFilter.WEAPON_STAFF to stringResource(R.string.armory_type_staffs),
        ArmoryFilter.SHIELD to stringResource(R.string.armory_type_shield),
        ArmoryFilter.ARMOR_CLOTH to stringResource(R.string.armory_type_cloth),
        ArmoryFilter.ARMOR_LIGHT to stringResource(R.string.armory_type_light),
        ArmoryFilter.ARMOR_HEAVY to stringResource(R.string.armory_type_heavy),
        ArmoryFilter.SALVAGED to stringResource(R.string.armory_type_salvaged),
    )

    val visibleFilters = remember(state.page?.availableFilters, state.selectedScreen) {
        val avail = state.page?.availableFilters.orEmpty()
        val base = if (avail.isNotEmpty()) {
            allFilters.filter { it.first == ArmoryFilter.ALL || it.first in avail }
        } else {
            allFilters.filter { (f, _) ->
                f == ArmoryFilter.ALL || when (state.selectedScreen) {
                    ArmoryScreenTab.SALVAGE -> f != ArmoryFilter.SALVAGED && f != ArmoryFilter.EQUIPPED
                    ArmoryScreenTab.MODIFY -> f != ArmoryFilter.SALVAGED
                    else -> f != ArmoryFilter.EQUIPPED
                }
            }
        }
        // 稳定排序：只把「全部」提到最前，其余保持原有顺序
        base.sortedBy { if (it.first == ArmoryFilter.ALL) 0 else 1 }
    }

    var pendingConfirmAction by remember { mutableStateOf<Pair<String, ArmoryOrganizeAction?>?>(null) }
    var equipFilterState by rememberPersistentEquipFilterState("armory_${state.selectedScreen.name}")
    var excludedStatusKeys by rememberPersistentStringSet("armory_exclude_${state.selectedScreen.name}")
    val excludedStatuses = remember(excludedStatusKeys) {
        excludedStatusKeys.mapNotNull { key ->
            ArmoryExcludeStatus.entries.firstOrNull { it.name == key }
        }.toSet()
    }

    // 退出军械库页面时清空缓存窗口，保证下次重新进入军械库拉取最新数据
    DisposableEffect(Unit) {
        onDispose { viewModel.clearCacheOnExit() }
    }

    // 比较：选中恰好两件时，在列表底部居中浮动一个「比较」按钮
    var showCompare by remember { mutableStateOf(false) }
    // 将列表滚动状态提升到 showCompare / modifyPage / statFusePage 提前返回之前，
    // 确保从比较页或改造页返回时完整保留军械库列表滚动位置，不回到顶部。
    val armoryListState = rememberLazyListState()

    // 返回：分类是筛选项，不参与层级回退，直接交给导航栈
    BackHandler(enabled = state.modifyPage == null && state.statFusePage == null) {
        navController.popBackStack()
    }

    // 比较页：选中两件后点浮动按钮进入；返回时回到当前列表（不退出军械库）
    val compareRows = remember(state.selectedIds, state.page) {
        state.page?.items.orEmpty().filter { it.equipId in state.selectedIds }
    }
    if (showCompare && compareRows.size == 2) {
        BackHandler { showCompare = false }
        EquipmentComparePage(
            left = compareRows[0],
            right = compareRows[1],
            language = language,
            onBack = { showCompare = false },
        )
        return
    }

    val isLandscapeArmory = LocalIsLandscape.current
    val isInSubDetail = state.statFusePage != null || state.modifyPage != null

    Scaffold(
        topBar = {
            if (isInSubDetail) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_bazaar)) },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.isLoading && !state.isLoadingModify,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.eqa_refresh),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        },
        floatingActionButton = {
            // 选中恰好两件时，底部居中浮动「比较」按钮（点击进入对比页）
            if (state.selectedIds.size == 2 && state.page?.screen != ArmoryScreenTab.MODIFY) {
                androidx.compose.material3.ExtendedFloatingActionButton(
                    onClick = { showCompare = true },
                    modifier = Modifier.padding(bottom = 72.dp),
                ) {
                    Text("比较", fontWeight = FontWeight.Bold)
                }
            }
        },
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.Center,
    ) { ip ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(ip),
        ) {
            if (isInSubDetail) {
                BazaarSubTabRow(navController, selectedIndex = 4)
            }

            if (state.isLoading || state.isLoadingModify || state.isLoadingCharmEdit || state.isLoadingStatFuse) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.isLoggedIn) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_bazaar)) },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.isLoading && !state.isLoadingModify,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.eqa_refresh),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
                BazaarSubTabRow(navController, selectedIndex = 4)
                Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.eqa_login_expired),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                return@Scaffold
            }

            state.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_action_failed, err),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatusMessage() }) {
                            Text(stringResource(R.string.eqa_close))
                        }
                    }
                }
            }

            state.statusMessage?.let { msg ->
                val translatedMsg = remember(msg, language) {
                    ArmoryStatusTranslator.translate(msg, language)
                }
                val msgLines = remember(translatedMsg) {
                    translatedMsg.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
                }
                val isLong = msgLines.size > 2
                var statusExpanded by remember(msg) { mutableStateOf(false) }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isLong && !statusExpanded) {
                                    msgLines.first().removeSuffix(":").removeSuffix("：")
                                } else if (!isLong) {
                                    translatedMsg
                                } else {
                                    msgLines.first()
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isLong) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            if (isLong) {
                                TextButton(
                                    onClick = { statusExpanded = !statusExpanded },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text = if (statusExpanded) {
                                            if (isZh) "收起" else "Collapse"
                                        } else {
                                            if (isZh) "展开(${msgLines.size - 1})" else "Details(${msgLines.size - 1})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            TextButton(
                                onClick = { viewModel.clearStatusMessage() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text(stringResource(R.string.eqa_close), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (isLong && statusExpanded) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.16f),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                msgLines.drop(1).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stat Fusion full-screen view (with Auto-Pairing Optimizer)
            val statFusePage = state.statFusePage
            val modifyPage = state.modifyPage
            if (statFusePage != null && modifyPage != null) {
                StatFuseScreenContent(
                    modifyPage = modifyPage,
                    fusePage = statFusePage,
                    plan = state.statFusePlan,
                    isComputingPlan = state.isComputingStatFusePlan,
                    includeProtected = state.statFuseIncludeProtected,
                    minimizePeerless = state.statFuseMinimizePeerless,
                    isSubmitting = state.isLoadingStatFuse,
                    language = language,
                    isZh = isZh,
                    onBack = { viewModel.closeStatFuse() },
                    onToggleIncludeProtected = { viewModel.setStatFuseIncludeProtected(it) },
                    onToggleMinimizePeerless = { viewModel.setStatFuseMinimizePeerless(it) },
                    onComputePlan = { viewModel.computeStatFusePlan() },
                    onSacrifice = { donorId, keepOpen -> viewModel.executeStatFuse(donorId, keepOpen) },
                )
                return@Scaffold
            }

            // Single-Item Modify view
            if (modifyPage != null) {
                ArmoryModifyDetailContent(
                    modifyPage = modifyPage,
                    estimatedUpgradeCost = viewModel.estimatedUpgradeCost(modifyPage),
                    language = language,
                    isZh = isZh,
                    onBack = { viewModel.closeModifyItem() },
                    onConfirmUpgrade = { viewModel.executeUpgrade() },
                    onConfirmRepair = { replaceCharms -> viewModel.executeModifyRepair(replaceCharms) },
                    onCharmSlotClick = { slot -> viewModel.openCharmSlot(slot) },
                    onOpenStatFuse = { viewModel.openStatFuse() },
                    onOpenItemWorld = {
                        navController.navigate(Screen.BattleItemWorld.route) {
                            popUpTo(Screen.CharacterStats.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onExecuteExtraAction = { viewModel.executeExtraModifyAction(it) },
                )
                return@Scaffold
            }

            val page = state.page
            val screenIndex = screenTabs.indexOfFirst { it.first == state.selectedScreen }.coerceAtLeast(0)
            if (page == null) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_bazaar)) },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.isLoading && !state.isLoadingModify,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.eqa_refresh),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
                BazaarSubTabRow(navController, selectedIndex = 4)
                HvSubTabRow(
                    tabs = screenTabs.map { it.second },
                    selectedIndex = screenIndex,
                    onTabSelected = { idx -> screenTabs.getOrNull(idx)?.let { viewModel.selectScreen(it.first) } },
                    scrollable = true,
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (state.isLoading) {
                        CircularProgressIndicator()
                    }
                }
                return@Scaffold
            }

            // Header info bar (Capacity / Balance / Soul Fragment Stock)
            val soulFragmentStock = page.itemStock["Soul Fragment"]
            val isUpgradeSortActive = equipFilterState.sort == EquipSortOption.UPGRADE_DESC ||
                equipFilterState.sort == EquipSortOption.UPGRADE_ASC
            // 仅在切换到按提升排序、品质筛选变化、或后台详情/评分全部加载完成后触发一次提升估算，
            // 避免 ratingMap 流式入库期间每批都重复触发几十次全量计算。
            LaunchedEffect(isUpgradeSortActive, page.screen, page.filter, page.items.size, state.isComputingRatings, state.shopAllowedQualities, state.upgradeMap.isEmpty()) {
                if (isUpgradeSortActive && !state.isComputingRatings) {
                    viewModel.requestUpgradeEstimates()
                }
            }
            val filteredResult = rememberFilteredEquipment(
                items = page.items,
                filterState = equipFilterState,
                language = language,
                nameSelector = { it.name },
                qualitySelector = { it.quality },
                // 评分来自后台异步计算的 ratingMap（O(1) 查表，零主线程遍历卡顿）
                ratingSelector = { row ->
                    state.ratingMap[row.equipId]?.scorePercent ?: 0.0
                },
                ratingVersionKey = state.ratingMap,
                upgradeSelector = { row ->
                    state.upgradeMap[row.equipId]?.sortScore ?: -9999.0
                },
                upgradeVersionKey = state.upgradeMap,
                levelSelector = { row ->
                    EquipmentFilterSortEngine.parseEquipLevel(row.inlineDetail?.levelOrTier)
                },
            )
            val displayedItems = remember(filteredResult.items, excludedStatuses, page.screen, state.shopAllowedQualities) {
                val afterStatus = if (excludedStatuses.isEmpty()) {
                    filteredResult.items
                } else {
                    filteredResult.items.filter { row ->
                        excludedStatuses.none { it.matches(row) }
                    }
                }
                if (page.screen == ArmoryScreenTab.PURCHASE && state.shopAllowedQualities.isNotEmpty()) {
                    afterStatus.filter { it.quality in state.shopAllowedQualities }
                } else {
                    afterStatus
                }
            }
            val displayedIds = remember(displayedItems) { displayedItems.map { it.equipId }.toSet() }

            // 统一单列/双列滚动容器：顶栏、功能标签、余额与提示随列表自然滚出，最终顶部仅吸顶保留筛选项
            LazyColumn(
                state = armoryListState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 0. 顶栏 + 功能标签 + 容量余额（随滑动自然滚出）
                item(key = "armory_scroll_header") {
                    Column(Modifier.fillMaxWidth()) {
                        TopAppBar(
                            expandedHeight = 44.dp,
                            title = { Text(stringResource(R.string.nav_bazaar)) },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.refresh() },
                                    enabled = !state.isLoading && !state.isLoadingModify,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = stringResource(R.string.eqa_refresh),
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                        BazaarSubTabRow(navController, selectedIndex = 4)
                        HvSubTabRow(
                            tabs = screenTabs.map { it.second },
                            selectedIndex = screenIndex,
                            onTabSelected = { idx -> screenTabs.getOrNull(idx)?.let { viewModel.selectScreen(it.first) } },
                            scrollable = true,
                        )
                        ArmoryTabIntroBanner(screen = page.screen)
                        if (page.inventoryUsed != null || page.creditBalance != null || (page.screen == ArmoryScreenTab.SOULBIND && soulFragmentStock != null)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (page.inventoryUsed != null && page.inventoryMax != null) {
                                    Text(
                                        text = stringResource(R.string.eqa_armory_inv_cap, page.inventoryUsed, page.inventoryMax),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                if (page.storageUsed != null && page.storageMax != null) {
                                    Text(
                                        text = stringResource(R.string.eqa_armory_store_cap, page.storageUsed, page.storageMax),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (page.screen == ArmoryScreenTab.SOULBIND && soulFragmentStock != null) {
                                    Text(
                                        text = stringResource(R.string.eqa_armory_soul_fragment_stock, formatNumber(soulFragmentStock)),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                page.creditBalance?.let { bal ->
                                    Text(
                                        text = stringResource(R.string.eqa_armory_balance, formatNumber(bal)),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HvColors.GoldColor,
                                    )
                                }
                            }
                        }
                    }
                }

                // 1. 吸顶筛选栏（装备分类 + 品质/词缀/排序 + 快捷勾选）
                stickyHeader(key = "armory_sticky_filters") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                            HvSubTabRow(
                                tabs = visibleFilters.map { it.second },
                                selectedIndex = visibleFilters.indexOfFirst { it.first == state.selectedFilter }.coerceAtLeast(0),
                                onTabSelected = { idx ->
                                    visibleFilters.getOrNull(idx)?.let { viewModel.selectFilter(it.first) }
                                },
                                scrollable = true,
                            )
                            if (page.items.isNotEmpty()) {
                                val shopQualityConfig = if (page.screen == ArmoryScreenTab.PURCHASE) {
                                    val shopQualities = remember {
                                        listOf(
                                            EquipmentQuality.PEERLESS,
                                            EquipmentQuality.LEGENDARY,
                                            EquipmentQuality.MAGNIFICENT,
                                            EquipmentQuality.EXQUISITE,
                                            EquipmentQuality.SUPERIOR,
                                            EquipmentQuality.AVERAGE,
                                            EquipmentQuality.FAIR,
                                            EquipmentQuality.CRUDE,
                                        )
                                    }
                                    val shopFacets = remember(page.items, language) {
                                        val counts = page.items.groupingBy { it.quality }.eachCount()
                                        shopQualities.map { q ->
                                            QualityFacet(
                                                quality = q,
                                                label = EquipmentTextTranslator.qualityLabel(q, language),
                                                count = counts[q] ?: 0,
                                            )
                                        }
                                    }
                                    StandaloneQualityConfig(
                                        facets = shopFacets,
                                        selectedQualities = state.shopAllowedQualities,
                                        onChange = { viewModel.setShopQualityFilter(it) },
                                    )
                                } else null

                                val excludeConfig = if (page.screen != ArmoryScreenTab.PURCHASE) {
                                    ExcludeFilterConfig(
                                        title = stringResource(R.string.eqa_armory_exclude_status),
                                        options = ArmoryExcludeStatus.entries.map { status ->
                                            ExcludeFilterOption(
                                                key = status.name,
                                                label = stringResource(status.labelRes),
                                                count = page.items.count { status.matches(it) },
                                                selected = status in excludedStatuses,
                                            )
                                        },
                                        onToggle = { key ->
                                            excludedStatusKeys = if (key in excludedStatusKeys) {
                                                excludedStatusKeys - key
                                            } else {
                                                excludedStatusKeys + key
                                            }
                                        },
                                        onClear = { excludedStatusKeys = emptySet() },
                                    )
                                } else null

                                EquipmentFilterSortBar(
                                    state = equipFilterState,
                                    facets = filteredResult.facets,
                                    matchedCount = displayedItems.size,
                                    totalCount = filteredResult.totalCount,
                                    onStateChange = { equipFilterState = it },
                                    standaloneQualityConfig = shopQualityConfig,
                                    excludeFilterConfig = excludeConfig,
                                    showLevelFilter = true,
                                    showUpgradeSort = true,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                )
                                if (isUpgradeSortActive) {
                                    val ctxLabel = if (isZh) state.upgradeContextLabelZh else state.upgradeContextLabelEn
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 3.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = if (isZh) {
                                                    val ctxPart = if (ctxLabel != null) "（基准：$ctxLabel）" else ""
                                                    "⚠️ 近似单件提升排序$ctxPart：仅供参考、不准确不绝对，未计入护符与具体怪池；高出 1~100 级已按魂绑穿戴难度降权，超 +100 级暂不可穿已大幅降权，请点开详情对比后再决定购买！"
                                                } else {
                                                    val ctxPart = if (ctxLabel != null) " (Base: $ctxLabel)" else ""
                                                    "⚠️ Approx single-slot upgrade sort$ctxPart: NOT exact or authoritative. Items +1~100 Lv above you are penalized by Soulbind difficulty; >+100 Lv heavily penalized. Always inspect before buying!"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (state.isComputingUpgrades) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (page.items.isNotEmpty() && page.screen != ArmoryScreenTab.MODIFY) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.selectAllUnprotected(displayedIds) },
                                        label = { Text(stringResource(R.string.eqa_armory_select_unprotected)) },
                                    )
                                    if (page.screen == ArmoryScreenTab.SELL || page.screen == ArmoryScreenTab.SALVAGE) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { viewModel.selectBetterToSell(displayedIds) },
                                            label = { Text(stringResource(R.string.eqa_armory_select_better_sell)) },
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { viewModel.selectBetterToSalvage(displayedIds) },
                                            label = { Text(stringResource(R.string.eqa_armory_select_better_salvage)) },
                                        )
                                    }
                                    if (state.selectedIds.isNotEmpty()) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { viewModel.clearSelection() },
                                            label = { Text(stringResource(R.string.eqa_armory_clear_selection)) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. 分类流式加载进度条（首个分类返回后即呈现列表，其余分类边加载边追加）
                if (state.categoryLoadTotal > 0 && state.categoryLoadDone < state.categoryLoadTotal) {
                    item(key = "armory_category_progress") {
                        val frac = (state.categoryLoadDone.toFloat() / state.categoryLoadTotal.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isZh) "正在加载装备分类…" else "Loading equipment categories…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${state.categoryLoadDone} / ${state.categoryLoadTotal}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // 2. 异步装备评分可视化加载条
                if (state.isComputingRatings && state.ratingProgressTotal > 0) {
                    item(key = "armory_rating_progress") {
                        val frac = (state.ratingProgressDone.toFloat() / state.ratingProgressTotal.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isZh) {
                                            "正在异步计算装备评分…"
                                        } else {
                                            "Calculating equipment ratings…"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${state.ratingProgressDone} / ${state.ratingProgressTotal}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // 2. 分解/修理附加选项
                if (page.screen == ArmoryScreenTab.SALVAGE && page.hasSellSalvageOption) {
                    item(key = "armory_salvage_opt") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setSellSalvageRemains(!state.sellSalvageRemains) }
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = state.sellSalvageRemains,
                                onCheckedChange = { viewModel.setSellSalvageRemains(it) },
                            )
                            Text(
                                text = stringResource(R.string.eqa_armory_sell_salvage_remains),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                } else if (page.screen == ArmoryScreenTab.REPAIR && page.hasReplaceCharmsOption) {
                    item(key = "armory_repair_opt") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setReplaceCharms(!state.replaceCharms) }
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = state.replaceCharms,
                                onCheckedChange = { viewModel.setReplaceCharms(it) },
                            )
                            Text(
                                text = stringResource(R.string.eqa_armory_replace_charms),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                // 3. 装备列表（横屏双列、竖屏单列）
                if (page.items.isEmpty()) {
                    item(key = "armory_empty") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.eqa_armory_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (displayedItems.isEmpty()) {
                    item(key = "armory_filter_empty") {
                        EquipFilterEmptyState(
                            onReset = {
                                equipFilterState = equipFilterState.reset()
                                excludedStatusKeys = emptySet()
                                if (page.screen == ArmoryScreenTab.PURCHASE) {
                                    viewModel.clearShopQualityFilter()
                                }
                            },
                        )
                    }
                } else {
                    adaptiveItems(displayedItems, isLandscape = isLandscapeArmory, key = { it.equipId }) { row ->
                        val salvageVal = remember(row, priceSnapshot.updatedAtMillis, state.selectedScreen) {
                            viewModel.estimatedSalvageValue(row)
                        }
                        val sellVal = viewModel.sellPriceOf(row)
                        val rowUpgrade = if (isUpgradeSortActive) state.upgradeMap[row.equipId] else null
                        val canQuickCompare = rowUpgrade != null &&
                            rowUpgrade.isCompatible &&
                            rowUpgrade.targetSlot != null &&
                            row.inlineDetail != null
                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            ArmoryEquipRowCard(
                                row = row,
                                screen = page.screen,
                                selected = row.equipId in state.selectedIds,
                                sellPrice = sellVal,
                                salvageValue = salvageVal,
                                rating = state.ratingMap[row.equipId],
                                isRatingPending = (state.isComputingRatings || state.categoryLoadTotal > 0) && row.equipId !in state.ratingMap,
                                upgradeEstimate = rowUpgrade,
                                onCompareWithEquipped = if (canQuickCompare) {
                                    { viewModel.openCompareWithEquipped(rowUpgrade!!.targetSlot, row.inlineDetail!!) }
                                } else null,
                                language = language,
                                isZh = isZh,
                                onRowClick = {
                                    if (page.screen == ArmoryScreenTab.MODIFY) {
                                        viewModel.openModifyItem(row.equipId)
                                    } else {
                                        viewModel.toggleSelect(row.equipId)
                                    }
                                },
                                onInfoClick = {
                                    viewModel.openEquipmentDetail(row)
                                },
                            )
                        }
                    }
                }
            }

            // 商店/军械库一键与当前穿戴装备对比弹窗（横屏双列、含千分制评分与无等级缩放）
            state.quickComparePair?.let { (curDet, candDet) ->
                EquipmentCompareDialog(
                    currentDetail = curDet,
                    candidateDetail = candDet,
                    playerLevel = viewModel.getCachedPlayerLevel(),
                    language = language,
                    isZh = isZh,
                    onDismiss = { viewModel.dismissQuickCompare() },
                    onEquipCandidate = null,
                )
            }

            // Bottom Action Bar when items are selected
            if (state.selectedIds.isNotEmpty() && page.screen != ArmoryScreenTab.MODIFY) {
                val selectedRows = page.items.filter { it.equipId in state.selectedIds }
                val totalCredits = selectedRows.sumOf { it.credits ?: 0L }
                val totalMats = linkedMapOf<String, Long>()
                selectedRows.forEach { r ->
                    r.materials.forEach { (m, c) -> totalMats[m] = (totalMats[m] ?: 0L) + c }
                }

                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.eqa_armory_selected_count, state.selectedIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (totalCredits > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_armory_total_credits, formatNumber(totalCredits)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HvColors.GoldColor,
                                )
                            }
                        }

                        if (totalMats.isNotEmpty()) {
                            val hasInsufficient = totalMats.any { (k, need) ->
                                val st = page.itemStock[k]
                                st != null && st < need
                            }
                            val stockTemplate = stringResource(R.string.eqa_modify_mat_stock, "__STOCK__")
                            val matSummary = totalMats.entries.joinToString(", ") { (k, v) ->
                                val stockStr = page.itemStock[k]?.let { s ->
                                    " (${stockTemplate.replace("__STOCK__", formatNumber(s))})"
                                }.orEmpty()
                                "${v}x ${HvDictionary.item(k, language)}$stockStr"
                            }
                            Text(
                                text = "${stringResource(R.string.eqa_armory_total_materials)} $matSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (page.screen == ArmoryScreenTab.ORGANIZE) {
                            val orgActions = listOf(
                                ArmoryOrganizeAction.PIN to stringResource(R.string.eqa_armory_organize_pin),
                                ArmoryOrganizeAction.UNPIN to stringResource(R.string.eqa_armory_organize_unpin),
                                ArmoryOrganizeAction.STORE to stringResource(R.string.eqa_armory_organize_store),
                                ArmoryOrganizeAction.UNSTORE to stringResource(R.string.eqa_armory_organize_unstore),
                                ArmoryOrganizeAction.PROTECT to stringResource(R.string.eqa_armory_organize_protect),
                                ArmoryOrganizeAction.LOCK to stringResource(R.string.eqa_armory_organize_lock),
                                ArmoryOrganizeAction.CLEAR_PROTECT_LOCK to stringResource(R.string.eqa_armory_organize_unlock),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                orgActions.forEach { (action, label) ->
                                    OutlinedButton(onClick = { pendingConfirmAction = label to action }) {
                                        Text(label)
                                    }
                                }
                            }
                        } else {
                            val actionLabel = when (page.screen) {
                                ArmoryScreenTab.SOULBIND -> "🔗 ${stringResource(R.string.eqa_armory_submit_soulbind)}"
                                ArmoryScreenTab.REPAIR -> "🔧 ${stringResource(R.string.eqa_armory_submit_repair)}"
                                ArmoryScreenTab.SELL -> "💰 ${stringResource(R.string.eqa_armory_submit_sell)}"
                                ArmoryScreenTab.SALVAGE -> "♻️ ${stringResource(R.string.eqa_armory_submit_salvage)}"
                                ArmoryScreenTab.PURCHASE -> "🛒 ${stringResource(R.string.eqa_armory_submit_purchase)}"
                                else -> page.submitLabel.ifBlank {
                                    screenTabs.firstOrNull { it.first == page.screen }?.second ?: page.screen.screenParam
                                }
                            }
                            Button(
                                onClick = { pendingConfirmAction = actionLabel to null },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(actionLabel)
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog for batch Armory actions
    pendingConfirmAction?.let { (actionLabel, organizeAction) ->
        val selectedRows = state.page?.items.orEmpty().filter { it.equipId in state.selectedIds }
        val highValueCount = selectedRows.count { it.quality.isHighValue }
        AlertDialog(
            onDismissRequest = { pendingConfirmAction = null },
            title = { Text(stringResource(R.string.eqa_armory_confirm_title, actionLabel)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.eqa_armory_confirm_body, actionLabel, state.selectedIds.size))
                    if (highValueCount > 0 && state.selectedScreen in setOf(ArmoryScreenTab.SELL, ArmoryScreenTab.SALVAGE)) {
                        Text(
                            text = stringResource(R.string.eqa_armory_confirm_high_value_warn, highValueCount),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmAction = null
                        viewModel.executeBatchAction(organizeAction)
                    },
                ) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmAction = null }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    // Charm Slot Editor dialog
    state.charmEdit?.let { edit ->
        CharmEditDialog(
            editState = edit,
            itemStock = state.page?.itemStock.orEmpty(),
            language = language,
            isSubmitting = state.isLoadingCharmEdit,
            onDismiss = { viewModel.closeCharmSlot() },
            onApply = { charmVal, pouchVal -> viewModel.submitCharmEdit(charmVal, pouchVal) },
        )
    }

    // Stat Fusion is rendered full-screen above when state.statFusePage != null

    // Shared Equipment Detail Sheet
    if (state.detailSheetOpen) {
        EquipmentDetailSheet(
            detail = state.activeDetail,
            isLoading = state.isLoadingDetail,
            errorMessage = state.detailError,
            language = language,
            onDismiss = { viewModel.dismissDetailSheet() },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArmoryEquipRowCard(
    row: ArmoryEquipRow,
    screen: ArmoryScreenTab,
    selected: Boolean,
    sellPrice: Long?,
    salvageValue: Long,
    rating: com.hv.pocket.feature.character.data.EquipExcellenceRating? = null,
    isRatingPending: Boolean = false,
    upgradeEstimate: com.hv.pocket.feature.character.domain.ShopUpgradeEstimator.ShopUpgradeEstimate? = null,
    onCompareWithEquipped: (() -> Unit)? = null,
    language: String,
    isZh: Boolean,
    onRowClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val translated = HvDictionary.equipment(row.name, language)
    val badges = buildString {
        if (row.isEquipped) append("🗡️")
        if (row.isPinned) append("📌")
        if (row.isStored) append("📦")
        if (row.isProtected) append("🛡️")
        if (row.isLocked) append("🔒")
    }
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        row.quality != EquipmentQuality.UNKNOWN -> row.quality.color.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() },
        colors = CardDefaults.cardColors(containerColor = bgColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (screen != ArmoryScreenTab.MODIFY) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onRowClick() },
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp).size(18.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                if (badges.isNotEmpty()) {
                    Text(
                        text = badges,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                EquipmentStyledName(
                    rawName = row.name,
                    quality = row.quality,
                    language = language,
                    detail = row.inlineDetail,
                    excellenceRating = rating,
                    deferRatingComputation = true,
                    showPendingRatingDash = isRatingPending,
                    nameStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    showEnglishSubtitle = isZh,
                )

                // 对当前玩家的近似提升估算徽章（仅在「按当前提升」排序激活时展示）
                if (upgradeEstimate != null) {
                    val estColor = when {
                        !upgradeEstimate.isCompatible -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        upgradeEstimate.accessTier == com.hv.pocket.feature.character.domain.ShopUpgradeEstimator.LevelAccessTier.OVER_SOULBOUND_CAP ->
                            Color(0xFFFB8C00)
                        upgradeEstimate.rawGainScore > 0.5 -> Color(0xFF4CAF50)
                        upgradeEstimate.rawGainScore < -0.5 -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FlowRow(
                        modifier = Modifier.padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = estColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = if (isZh) upgradeEstimate.badgeZh else upgradeEstimate.badgeEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = estColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                        if (upgradeEstimate.isCompatible) {
                            val dpsTxt = if (upgradeEstimate.dpsDeltaPct >= 0) {
                                "+${String.format(java.util.Locale.US, "%.1f%%", upgradeEstimate.dpsDeltaPct)}"
                            } else {
                                String.format(java.util.Locale.US, "%.1f%%", upgradeEstimate.dpsDeltaPct)
                            }
                            val survTxt = if (upgradeEstimate.survivalDeltaPct >= 0) {
                                "+${String.format(java.util.Locale.US, "%.1f%%", upgradeEstimate.survivalDeltaPct)}"
                            } else {
                                String.format(java.util.Locale.US, "%.1f%%", upgradeEstimate.survivalDeltaPct)
                            }
                            Text(
                                text = if (isZh) "输出$dpsTxt · 生存$survTxt" else "DPS $dpsTxt · Surv $survTxt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                }

                // Value / Price / Tier comparison row
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (screen) {
                        ArmoryScreenTab.SELL, ArmoryScreenTab.SALVAGE -> {
                            val salvageBetter = sellPrice != null && salvageValue > sellPrice
                            sellPrice?.let { sp ->
                                Text(
                                    text = stringResource(R.string.eqa_armory_sell_value, formatNumber(sp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!salvageBetter) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (!salvageBetter) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                            if (salvageValue > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_armory_salvage_value, formatNumber(salvageValue)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (salvageBetter) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (salvageBetter) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                        ArmoryScreenTab.PURCHASE -> {
                            row.credits?.let { price ->
                                val profitable = salvageValue > price
                                Text(
                                    text = stringResource(R.string.eqa_armory_purchase_price, formatNumber(price)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (salvageValue > 0L) {
                                    Text(
                                        text = stringResource(R.string.eqa_armory_salvage_value, formatNumber(salvageValue)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (profitable) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (profitable) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        else -> {
                            if (row.extraColumnText.isNotBlank()) {
                                Text(
                                    text = row.extraColumnText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Materials preview (for Repair / Salvage / Soulbind)
                if (row.materials.isNotEmpty()) {
                    val matStr = row.materials.entries.joinToString(", ") { (k, v) ->
                        "${v}x ${HvDictionary.item(k, language)}"
                    }
                    Text(
                        text = matStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (onCompareWithEquipped != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .clickable { onCompareWithEquipped() },
                ) {
                    Text(
                        text = if (isZh) "对比" else "Diff",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            IconButton(onClick = onInfoClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.eqa_info),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ArmoryModifyDetailContent(
    modifyPage: ArmoryModifyPage,
    estimatedUpgradeCost: Long,
    language: String,
    isZh: Boolean,
    onBack: () -> Unit,
    onConfirmUpgrade: () -> Unit,
    onConfirmRepair: (replaceCharms: Boolean) -> Unit,
    onCharmSlotClick: (ArmoryCharmSlot) -> Unit,
    onOpenStatFuse: () -> Unit,
    onOpenItemWorld: () -> Unit,
    onExecuteExtraAction: (ArmoryModifyAction) -> Unit,
) {
    var showUpgradeConfirm by remember { mutableStateOf(false) }
    var showRepairConfirm by remember { mutableStateOf(false) }
    var repairReplaceCharms by remember { mutableStateOf(true) }
    var pendingExtraAction by remember { mutableStateOf<ArmoryModifyAction?>(null) }

    val translatedName = HvDictionary.equipment(modifyPage.name, language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Back bar + Styled Equipment Title (with Quality + Level/Tier + Excellence Rating)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.eqa_modify_back),
                )
            }
            EquipmentStyledName(
                rawName = modifyPage.name.ifBlank { stringResource(R.string.eqa_modify_title) },
                quality = modifyPage.quality,
                language = language,
                detail = modifyPage.detail,
                nameStyle = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                showEnglishSubtitle = isZh,
                modifier = Modifier.weight(1f),
            )
        }

        // Upgrade + Repair + Item World Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (modifyPage.upgradeTierText.isNotBlank()) {
                    val localizedTier = if (isZh) {
                        modifyPage.upgradeTierText.replace("Upgrade Tier:", "强化等级：", ignoreCase = true)
                    } else modifyPage.upgradeTierText
                    Text(
                        text = localizedTier,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (modifyPage.upgradeMatRows.isNotEmpty() || modifyPage.upgradeMaterials.isNotEmpty() || modifyPage.upgradeCredits > 0L) {
                    if (modifyPage.upgradeMatRows.isNotEmpty()) {
                        modifyPage.upgradeMatRows.forEach { matRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${matRow.required}x ${HvDictionary.item(matRow.name, language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (matRow.isInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (matRow.isInsufficient) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                matRow.stock?.let { st ->
                                    Text(
                                        text = stringResource(R.string.eqa_modify_mat_stock, formatNumber(st)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (matRow.isInsufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        modifyPage.upgradeMaterials.forEach { (mat, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(text = HvDictionary.item(mat, language), style = MaterialTheme.typography.bodySmall)
                                Text(text = "${count}x", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (modifyPage.upgradeCredits > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.currency_credits), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${formatNumber(modifyPage.upgradeCredits)} C",
                                style = MaterialTheme.typography.bodySmall,
                                color = HvColors.GoldColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (estimatedUpgradeCost > 0L) {
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.eqa_modify_upgrade_cost, formatNumber(estimatedUpgradeCost)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (!modifyPage.canUpgrade && modifyPage.upgradeDisabledReason.isNotBlank()) {
                    Text(
                        text = localizeModifyDisabledReason(modifyPage.upgradeDisabledReason, isZh),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = { showUpgradeConfirm = true },
                    enabled = modifyPage.canUpgrade,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (modifyPage.canUpgrade) stringResource(R.string.eqa_modify_upgrade_btn)
                        else if (modifyPage.upgradeMatRows.isEmpty() && modifyPage.upgradeMaterials.isEmpty()) {
                            stringResource(R.string.eqa_modify_fully_upgraded)
                        } else {
                            stringResource(R.string.eqa_modify_upgrade_btn)
                        },
                    )
                }

                if (modifyPage.canRepairOnModify) {
                    OutlinedButton(
                        onClick = { showRepairConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_modify_repair_btn))
                    }
                }

                modifyPage.itemWorldInfo?.let { iw ->
                    HorizontalDivider(thickness = 0.5.dp)
                    if (iw.iwLevel > 0) {
                        Text(
                            text = stringResource(
                                R.string.eqa_modify_itemworld_info,
                                iw.iwLevel,
                                iw.rounds,
                                iw.monsterLevel,
                                iw.reqWorldSeeds,
                                iw.hasWorldSeeds,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!iw.canEnter && iw.disabledReason.isNotBlank()) {
                        Text(
                            text = localizeModifyDisabledReason(iw.disabledReason, isZh),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenItemWorld,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_modify_itemworld_btn))
                    }
                }
            }
        }

        // Extra actions (Reforge / Forge / Enchant forms)
        if (modifyPage.extraActions.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_modify_actions),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    modifyPage.extraActions.forEach { action ->
                        OutlinedButton(
                            onClick = { pendingExtraAction = action },
                            enabled = action.enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(HvDictionary.equipTerm(action.label, language))
                        }
                    }
                }
            }
        }

        // Interactive Charm slots
        if (modifyPage.charmSlots.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_modify_charms),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (modifyPage.charmPoints.isNotBlank()) {
                            Text(
                                text = modifyPage.charmPoints,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    modifyPage.charmSlots.forEach { slot ->
                        val charmLabel = slot.charmName?.let { translateCharmOrPouchName(it, language) }
                            ?: stringResource(R.string.eqa_empty_slot)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (slot.isPouchDamaged) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCharmSlotClick(slot) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${slot.slotNumber} $charmLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (slot.charmName != null) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (slot.charmName != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (slot.isPouchDamaged) {
                                        Text(
                                            text = stringResource(R.string.eqa_modify_pouch_damaged),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                val meta = listOfNotNull(
                                    slot.conditionText,
                                    slot.pouchName?.let { translateCharmOrPouchName(it, language) },
                                ).joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (slot.isPouchDamaged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Base Stat Rolls + Stat Fusion entry
        if (modifyPage.baseRolls.isNotEmpty() || modifyPage.statFuseUrl != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_modify_base_rolls),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    HorizontalDivider()
                    modifyPage.baseRolls.forEach { (stat, roll) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = roll,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (modifyPage.statFuseUrl != null) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onOpenStatFuse,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.eqa_modify_stat_fuse_btn))
                        }
                    }
                }
            }
        }

        // Equipment stats summary
        modifyPage.detail?.let { detail ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detail.category.isNotBlank()) {
                            AssistChip(onClick = {}, label = { Text(HvDictionary.equipTerm(detail.category, language)) })
                        }
                        if (detail.tradeStatus.isNotBlank()) {
                            AssistChip(onClick = {}, label = { Text(HvDictionary.equipTerm(detail.tradeStatus, language)) })
                        }
                    }
                    detail.combatStats.forEach { stat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stat.value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    detail.statGroups.forEach { group ->
                        HorizontalDivider()
                        Text(
                            text = HvDictionary.equipTerm(group.title, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        group.entries.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = HvDictionary.equipTerm(entry.label, language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = entry.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUpgradeConfirm) {
        AlertDialog(
            onDismissRequest = { showUpgradeConfirm = false },
            title = { Text(stringResource(R.string.eqa_modify_confirm_upgrade)) },
            text = { Text(stringResource(R.string.eqa_modify_confirm_upgrade_body, translatedName)) },
            confirmButton = {
                Button(onClick = {
                    showUpgradeConfirm = false
                    onConfirmUpgrade()
                }) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpgradeConfirm = false }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }

    if (showRepairConfirm) {
        AlertDialog(
            onDismissRequest = { showRepairConfirm = false },
            title = { Text(stringResource(R.string.eqa_modify_repair_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(translatedName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { repairReplaceCharms = !repairReplaceCharms },
                    ) {
                        Checkbox(checked = repairReplaceCharms, onCheckedChange = { repairReplaceCharms = it })
                        Text(stringResource(R.string.eqa_armory_replace_charms), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showRepairConfirm = false
                    onConfirmRepair(repairReplaceCharms)
                }) { Text(stringResource(R.string.eqa_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRepairConfirm = false }) { Text(stringResource(R.string.eqa_cancel)) }
            },
        )
    }

    pendingExtraAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingExtraAction = null },
            title = { Text(stringResource(R.string.eqa_armory_confirm_title, HvDictionary.equipTerm(action.label, language))) },
            text = { Text(translatedName) },
            confirmButton = {
                Button(onClick = {
                    pendingExtraAction = null
                    onExecuteExtraAction(action)
                }) {
                    Text(stringResource(R.string.eqa_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExtraAction = null }) {
                    Text(stringResource(R.string.eqa_cancel))
                }
            },
        )
    }
}

private fun localizeModifyDisabledReason(raw: String, isZh: Boolean): String {
    if (!isZh || raw.isBlank()) return raw
    return when {
        raw.contains("only upgrade soulbound", ignoreCase = true) ->
            "只有灵魂绑定的装备才能进行升级。"
        raw.contains("only enter the item world of soulbound", ignoreCase = true) ->
            "只有灵魂绑定的装备才能进入道具界。"
        raw.contains("only fuse soulbound", ignoreCase = true) ->
            "只有灵魂绑定的装备才能进行属性融合。"
        raw.contains("missing the required materials", ignoreCase = true) ->
            "缺少升级装备所需的材料或 Credits。"
        raw.contains("clear an additional floor in the Item World", ignoreCase = true) ->
            "需要先在道具界通关更多层数才能继续升级。"
        raw.contains("already at maximum", ignoreCase = true) ->
            "该装备已达最高强化等级。"
        raw.contains("insufficient", ignoreCase = true) || raw.contains("additional materials", ignoreCase = true) ->
            "升级或修理材料不足。"
        raw.contains("equipped", ignoreCase = true) && raw.contains("Item World", ignoreCase = true) ->
            "无法进入当前已装备物品的道具界。"
        else -> raw
    }
}

private val CHARM_TIER_SUFFIX_REGEX = Regex("""^(.+?)\s*\((Lesser|Greater)\)$""", RegexOption.IGNORE_CASE)
private val CHARM_MISSING_ITEM_REGEX = Regex("""^Missing\s+(?:(\d+)\s*x\s+)?(.+)$""", RegexOption.IGNORE_CASE)
private val CHARM_CONFLICT_SLOT_REGEX = Regex("""cannot be attached due to the charm in Slot\s+(\d+)""", RegexOption.IGNORE_CASE)
private val CHARM_ALREADY_SLOT_REGEX = Regex("""already attached in Slot\s+(\d+)""", RegexOption.IGNORE_CASE)

private fun translateCharmOrPouchName(raw: String, language: String): String {
    if (!HvDictionary.isZh(language)) return raw
    val trimmed = raw.trim()
    if (trimmed.equals("No Charm", ignoreCase = true) || trimmed.equals("(none)", ignoreCase = true)) return "无护符"
    if (trimmed.equals("No Pouch", ignoreCase = true) || trimmed.equals("None", ignoreCase = true)) return "无护符袋"

    // 匹配 HV #eqselcharm 格式："Featherweight (Lesser)" -> "Lesser Featherweight Charm"
    CHARM_TIER_SUFFIX_REGEX.matchEntire(trimmed)?.let { m ->
        val base = m.groupValues[1].trim()
        val tier = m.groupValues[2].trim()
        val canonical = "$tier $base Charm"
        val zh = HvDictionary.item(canonical, language)
        if (zh != canonical) return zh
    }

    val itemZh = HvDictionary.item(trimmed, language)
    if (itemZh != trimmed) return itemZh
    val withCharm = HvDictionary.item("$trimmed Charm", language)
    if (withCharm != "$trimmed Charm") return withCharm
    val withPouch = HvDictionary.item(trimmed.replace("Pouch", "Charm Pouch", ignoreCase = true), language)
    if (withPouch != trimmed.replace("Pouch", "Charm Pouch", ignoreCase = true)) return withPouch
    val termZh = HvDictionary.equipTerm(trimmed, language)
    if (termZh != trimmed) return termZh
    return HvDictionary.translateEmbeddedItems(trimmed, language)
}

private fun translateCharmDisabledReason(reason: String, language: String): String {
    if (!HvDictionary.isZh(language) || reason.isBlank()) return reason
    val trimmed = reason.trim()
    CHARM_MISSING_ITEM_REGEX.matchEntire(trimmed)?.let { m ->
        val qty = m.groupValues[1].takeIf { it.isNotBlank() }?.let { "${it}× " }.orEmpty()
        val itemName = m.groupValues[2].trim().removeSuffix(".")
        return "缺少 $qty${translateCharmOrPouchName(itemName, language)}"
    }
    CHARM_CONFLICT_SLOT_REGEX.find(trimmed)?.let { m ->
        return "与护符槽 #${m.groupValues[1]} 中的护符冲突，无法装备"
    }
    CHARM_ALREADY_SLOT_REGEX.find(trimmed)?.let { m ->
        return "护符槽 #${m.groupValues[1]} 已装备此护符"
    }
    return when {
        trimmed.contains("not enough charm points", ignoreCase = true) -> "护符点数不足"
        trimmed.contains("do not have any", ignoreCase = true) ||
            trimmed.contains("none in inventory", ignoreCase = true) -> "背包中无库存"
        trimmed.contains("already attached", ignoreCase = true) ||
            trimmed.contains("duplicate", ignoreCase = true) -> "已装备同类护符"
        trimmed.contains("incompatible", ignoreCase = true) ||
            trimmed.contains("cannot be attached", ignoreCase = true) -> "该部位无法装备此护符"
        else -> HvDictionary.translateEmbeddedItems(trimmed, language)
    }
}

private fun formatCharmMaterialsSummary(
    mats: List<Pair<String, Int>>,
    itemStock: Map<String, Long>,
    language: String,
): String {
    if (mats.isEmpty()) return ""
    val isZh = HvDictionary.isZh(language)
    val parts = mats.map { (nameEn, qty) ->
        val disp = translateCharmOrPouchName(nameEn, language)
        val stock = itemStock[nameEn]
        if (stock != null) {
            if (isZh) "${qty}× $disp（库存 $stock）" else "${qty}x $disp (Have $stock)"
        } else {
            if (isZh) "${qty}× $disp" else "${qty}x $disp"
        }
    }
    return (if (isZh) "消耗：" else "Req: ") + parts.joinToString(" + ")
}

@Composable
private fun CharmEditDialog(
    editState: ArmoryCharmEditState,
    itemStock: Map<String, Long> = emptyMap(),
    language: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onApply: (charmValue: String, pouchValue: String) -> Unit,
) {
    var selectedCharm by remember(editState) {
        mutableStateOf(editState.charms.firstOrNull { it.isSelected }?.value ?: "0")
    }
    var selectedPouch by remember(editState) {
        mutableStateOf(
            editState.pouches.firstOrNull { it.isSelected }?.value
                ?: editState.pouches.firstOrNull { !it.isDisabled }?.value
                ?: "0"
        )
    }
    val selectedPouchOpt = editState.pouches.firstOrNull { it.value == selectedPouch }
    val needsPouch = selectedCharm != "0" && editState.pouches.isNotEmpty()
    val hasValidPouch = !needsPouch || (selectedPouchOpt != null && !selectedPouchOpt.isDisabled)

    val charmCp = editState.charms.firstOrNull { it.value == selectedCharm }?.cpCost ?: 0
    val pouchCp = if (selectedCharm == "0") 0 else (selectedPouchOpt?.cpCost ?: 0)
    val totalCp = editState.otherSlotsCp + charmCp + pouchCp
    val overCp = editState.maxCp > 0 && totalCp > editState.maxCp

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.eqa_modify_charm_edit_title, editState.slotNumber)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (editState.maxCp > 0) {
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_cp_usage, totalCp, editState.maxCp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overCp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }

                // 1. 始终先展示护符袋选择（丝绸 T1 / 凯夫拉 T2 / 秘银 T3），方便直观看到不同品质护符袋与 CP 消耗
                if (editState.pouches.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.eqa_modify_charm_select_pouch),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (HvDictionary.isZh(language)) {
                        Text(
                            text = "需搭配护符袋装备护符（总护符点数不可超上限；丝绸 T1 / 凯夫拉 T2 / 秘银 T3 保护等级递增，秘银护符袋耐久最高且战败不毁）。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    editState.pouches.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !opt.isDisabled) { selectedPouch = opt.value }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedPouch == opt.value,
                                onClick = { if (!opt.isDisabled) selectedPouch = opt.value },
                                enabled = !opt.isDisabled,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = translateCharmOrPouchName(opt.name, language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (opt.isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                                )
                                val matSummary = formatCharmMaterialsSummary(opt.requiredMaterials, itemStock, language)
                                if (matSummary.isNotBlank()) {
                                    Text(
                                        text = matSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (opt.isDisabled && opt.disabledReason.isNotBlank()) {
                                    Text(
                                        text = translateCharmDisabledReason(opt.disabledReason, language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            Text("${opt.cpCost} CP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    HorizontalDivider()
                }

                // 2. 护符选择（全部走物品词典翻译）
                Text(
                    text = stringResource(R.string.eqa_modify_charm_select_charm),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                editState.charms.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !opt.isDisabled) {
                                selectedCharm = opt.value
                                if (opt.value != "0" && (selectedPouchOpt == null || selectedPouchOpt.isDisabled)) {
                                    editState.pouches.firstOrNull { !it.isDisabled }?.let { selectedPouch = it.value }
                                }
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedCharm == opt.value,
                            onClick = {
                                if (!opt.isDisabled) {
                                    selectedCharm = opt.value
                                    if (opt.value != "0" && (selectedPouchOpt == null || selectedPouchOpt.isDisabled)) {
                                        editState.pouches.firstOrNull { !it.isDisabled }?.let { selectedPouch = it.value }
                                    }
                                }
                            },
                            enabled = !opt.isDisabled,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = translateCharmOrPouchName(opt.name, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (opt.isDisabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                            )
                            val charmMatSummary = formatCharmMaterialsSummary(opt.requiredMaterials, itemStock, language)
                            if (charmMatSummary.isNotBlank()) {
                                Text(
                                    text = charmMatSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (opt.isDisabled && opt.disabledReason.isNotBlank()) {
                                Text(
                                    text = translateCharmDisabledReason(opt.disabledReason, language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                )
                            }
                        }
                        if (opt.cpCost > 0) {
                            Text("${opt.cpCost} CP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                if (needsPouch && !hasValidPouch) {
                    Text(
                        text = if (HvDictionary.isZh(language)) "请先选择一个可用的护符袋（背包无库存时无法装备护符）" else "Select an available Charm Pouch first.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedCharm, selectedPouch) },
                enabled = !isSubmitting && !overCp && hasValidPouch,
            ) {
                Text(stringResource(R.string.eqa_modify_charm_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_cancel)) }
        },
    )
}

@Composable
private fun StatFuseScreenContent(
    modifyPage: ArmoryModifyPage,
    fusePage: ArmoryStatFusePage,
    plan: StatFusionPlanner.OptimalFusionPlan?,
    isComputingPlan: Boolean,
    includeProtected: Boolean,
    minimizePeerless: Boolean,
    isSubmitting: Boolean,
    language: String,
    isZh: Boolean,
    onBack: () -> Unit,
    onToggleIncludeProtected: (Boolean) -> Unit,
    onToggleMinimizePeerless: (Boolean) -> Unit,
    onComputePlan: () -> Unit,
    onSacrifice: (Long, Boolean) -> Unit,
) {
    val targetBaseStats = remember(modifyPage.detail) {
        StatFusionPlanner.extractBaseStats(modifyPage.detail)
    }
    val donorBaseStatsMap = remember(fusePage.donors) {
        fusePage.donors.associate { it.equipId to StatFusionPlanner.extractBaseStats(it.inlineDetail) }
    }
    val donorPreviewMap = remember(targetBaseStats, donorBaseStatsMap) {
        if (targetBaseStats.isEmpty()) {
            emptyMap()
        } else {
            donorBaseStatsMap.mapValues { (_, attrs) ->
                if (attrs.isEmpty()) null else StatFusionPlanner.calcPreview(targetBaseStats, attrs)
            }
        }
    }

    var selectedDonor by remember(fusePage.targetEquipId, fusePage.donors) {
        mutableStateOf<ArmoryEquipRow?>(null)
    }
    var expandedStepIdx by remember(plan) { mutableStateOf<Int?>(null) }
    var pendingSacrifice by remember { mutableStateOf<Triple<Long, String, Boolean>?>(null) }

    val activePreview: Map<String, StatFusionPlanner.StatDelta>? = remember(selectedDonor, plan, targetBaseStats) {
        val sel = selectedDonor
        if (sel != null) {
            donorPreviewMap[sel.equipId]?.changes
        } else if (plan != null && plan.steps.isNotEmpty()) {
            targetBaseStats.mapValues { (k, before) ->
                val after = plan.finalAttrs[k] ?: before
                StatFusionPlanner.StatDelta(key = k, before = before, gain = (after - before).coerceAtLeast(0))
            }
        } else {
            null
        }
    }

    val maxedCount = targetBaseStats.values.count { it >= StatFusionPlanner.MAX_BASE_ROLL }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Back row
        item(key = "fuse_back") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.eqa_stat_fuse_back), style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    text = stringResource(R.string.eqa_modify_stat_fuse_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Target Equipment + Base Stat Rolls Card
        item(key = "fuse_target") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EquipmentStyledName(
                        rawName = modifyPage.name,
                        quality = modifyPage.quality,
                        language = language,
                        detail = modifyPage.detail,
                        nameStyle = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        showEnglishSubtitle = isZh,
                    )
                    if (targetBaseStats.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.eqa_stat_fuse_target_rolls, maxedCount, targetBaseStats.size),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val entries = targetBaseStats.entries.toList()
                        entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { (key, valInt) ->
                                    val delta = activePreview?.get(key)
                                    val statLabel = translateFusionStatKey(key, language)
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = statLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (delta != null && delta.gain > 0) {
                                            Text(
                                                text = "${delta.before}→${delta.after} (+${delta.gain})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = HvColors.GoldColor,
                                            )
                                        } else {
                                            Text(
                                                text = valInt.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (valInt >= StatFusionPlanner.MAX_BASE_ROLL) {
                                                    HvColors.RarityUncommon
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Auto-Pairing Optimizer Card
        item(key = "fuse_auto_plan") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.eqa_stat_fuse_auto_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.eqa_stat_fuse_auto_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = minimizePeerless,
                            onClick = { onToggleMinimizePeerless(!minimizePeerless) },
                            label = { Text(stringResource(R.string.eqa_stat_fuse_opt_min_peerless), style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = includeProtected,
                            onClick = { onToggleIncludeProtected(!includeProtected) },
                            label = { Text(stringResource(R.string.eqa_stat_fuse_opt_include_protected), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Button(
                        onClick = {
                            selectedDonor = null
                            onComputePlan()
                        },
                        enabled = !isComputingPlan && !isSubmitting && fusePage.donors.isNotEmpty() && targetBaseStats.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isComputingPlan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.eqa_stat_fuse_auto_computing))
                        } else {
                            Text(stringResource(R.string.eqa_stat_fuse_auto_run))
                        }
                    }

                    if (plan != null) {
                        HorizontalDivider()
                        if (plan.steps.isEmpty()) {
                            Text(
                                text = stringResource(R.string.eqa_stat_fuse_plan_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.eqa_stat_fuse_plan_summary,
                                        plan.steps.size,
                                        plan.totalGain,
                                        plan.peerlessUsed,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (plan.isMaxed) {
                                    Surface(
                                        color = HvColors.RarityUncommon.copy(alpha = 0.2f),
                                        shape = MaterialTheme.shapes.extraSmall,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.eqa_stat_fuse_plan_maxed),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = HvColors.RarityUncommon,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            if (plan.totalCredits > 0L) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_plan_credits, formatNumber(plan.totalCredits)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HvColors.GoldColor,
                                )
                            }

                            plan.steps.forEach { step ->
                                val donorRow = fusePage.donors.firstOrNull { it.equipId == step.donor.equipId }
                                val isExpanded = expandedStepIdx == step.stepIndex
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedStepIdx = if (isExpanded) null else step.stepIndex
                                        },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.eqa_stat_fuse_step_label, step.stepIndex),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (step.donor.isProtected) {
                                                    Text("🛡️", style = MaterialTheme.typography.labelSmall)
                                                }
                                                Text(
                                                    text = stringResource(R.string.eqa_stat_fuse_gain_badge, step.preview.totalGain),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = HvColors.GoldColor,
                                                )
                                            }
                                        }
                                        EquipmentStyledName(
                                            rawName = step.donor.name,
                                            quality = step.donor.quality,
                                            language = language,
                                            detail = donorRow?.inlineDetail,
                                            nameStyle = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            showEnglishSubtitle = isZh,
                                        )
                                        if (step.donor.creditsCost > 0L) {
                                            Text(
                                                text = "${formatNumber(step.donor.creditsCost)} C",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (isExpanded) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                            step.preview.changes.values.filter { it.gain > 0 }.forEach { delta ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = translateFusionStatKey(delta.key, language),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = "${delta.before} → ${delta.after} (+${delta.gain})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = HvColors.GoldColor,
                                                    )
                                                }
                                            }
                                        }
                                        if (step.stepIndex == 1) {
                                            if (step.donor.isProtected) {
                                                Text(
                                                    text = stringResource(R.string.eqa_stat_fuse_protected_blocked),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            } else {
                                                Button(
                                                    onClick = {
                                                        pendingSacrifice = Triple(step.donor.equipId, step.donor.name, true)
                                                    },
                                                    enabled = !isSubmitting,
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(stringResource(R.string.eqa_stat_fuse_execute_next))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Manual donor list header
        item(key = "fuse_donors_header") {
            Text(
                text = stringResource(R.string.eqa_stat_fuse_all_donors, fusePage.donors.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (fusePage.donors.isEmpty()) {
            item(key = "fuse_empty") {
                Text(
                    text = stringResource(R.string.eqa_modify_stat_fuse_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(fusePage.donors, key = { it.equipId }) { donor ->
                val isSelected = selectedDonor?.equipId == donor.equipId
                val preview = donorPreviewMap[donor.equipId]
                val isProtected = donor.isProtected || donor.isLocked || donor.isCheckboxDisabled
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isSubmitting) {
                            selectedDonor = if (isSelected) null else donor
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                EquipmentStyledName(
                                    rawName = donor.name,
                                    quality = donor.quality,
                                    language = language,
                                    detail = donor.inlineDetail,
                                    nameStyle = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    showEnglishSubtitle = isZh,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (preview != null) {
                                    Text(
                                        text = stringResource(R.string.eqa_stat_fuse_gain_badge, preview.totalGain),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = HvColors.GoldColor,
                                    )
                                }
                                donor.credits?.let { c ->
                                    Text(
                                        text = "${formatNumber(c)} C",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isProtected) {
                                    Text("🛡️", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isSelected) {
                            if (preview != null) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_preview_gain, preview.totalGain),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (isProtected) {
                                Text(
                                    text = stringResource(R.string.eqa_stat_fuse_protected_blocked),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else {
                                Button(
                                    onClick = {
                                        pendingSacrifice = Triple(donor.equipId, donor.name, false)
                                    },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.eqa_stat_fuse_sacrifice_btn))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingSacrifice?.let { (donorId, donorName, keepOpen) ->
        AlertDialog(
            onDismissRequest = { pendingSacrifice = null },
            title = { Text(stringResource(R.string.eqa_modify_stat_fuse_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.eqa_modify_stat_fuse_confirm_body,
                        HvDictionary.equipment(donorName, language),
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSacrifice = null
                        onSacrifice(donorId, keepOpen)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.eqa_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingSacrifice = null }) { Text(stringResource(R.string.eqa_cancel)) }
            },
        )
    }
}

private fun translateFusionStatKey(key: String, language: String): String {
    if (key == "Physical Damage") {
        return if (HvDictionary.isZh(language)) "物理伤害" else "Physical Damage"
    }
    if (key.contains(": ")) {
        val group = key.substringBefore(": ")
        val stat = key.substringAfter(": ")
        return "${HvDictionary.equipTerm(group, language)} · ${HvDictionary.equipTerm(stat, language)}"
    }
    return HvDictionary.equipTerm(key, language)
}

private fun formatNumber(value: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(value)

/** 从属性值里取出可比较的数字（"12.5%" -> 12.5，"1,234" -> 1234）。 */
private fun parseStatNumber(raw: String?): Double? =
    raw?.let { Regex("""-?\d+(?:\.\d+)?""").find(it.replace(",", ""))?.value?.toDoubleOrNull() }

/** 越低越好的属性：差值方向反转着色（候选更低 = 更好）。 */
private val LOWER_IS_BETTER = setOf("burden", "interference", "负重", "干扰", "负荷")

/** 属性名翻译：先走装备词典，仍为英文时再用通用效果/装备词条兜底。 */
private fun compareLabel(raw: String, language: String): String {
    if (raw.isBlank()) return raw
    val direct = HvDictionary.equipTerm(raw, language)
    if (direct != raw) return direct
    val equip = HvDictionary.equipment(raw, language)
    if (equip != raw) return equip
    val effect = BattleLogTranslator.displayEffectName(raw, language)
    return effect
}

private data class CompareEntry(val label: String, val left: String?, val right: String?) {
    val different: Boolean get() = left != right
}

private data class CompareSection(val title: String?, val entries: List<CompareEntry>)

/**
 * 全屏装备对比页（不是弹窗），按装备详情页的形态组织：
 * 基础属性 → 各属性分组；每组内部「有差异的条目排在最前面」，其余保持原有顺序。
 */
@Composable
private fun EquipmentComparePage(
    left: ArmoryEquipRow,
    right: ArmoryEquipRow,
    language: String,
    onBack: () -> Unit,
) {
    val leftDetail = left.inlineDetail
    val rightDetail = right.inlineDetail
    val leftRating = remember(leftDetail) { leftDetail?.let { EquipmentStatScaler.computeExcellenceRating(it) } }
    val rightRating = remember(rightDetail) { rightDetail?.let { EquipmentStatScaler.computeExcellenceRating(it) } }
    val ratingDelta = if (leftRating != null && rightRating != null &&
        leftRating.breakdown?.isLegacyCollectible != true &&
        rightRating.breakdown?.isLegacyCollectible != true
    ) {
        (rightRating.scorePercent - leftRating.scorePercent).toInt()
    } else null

    val sections = remember(leftDetail, rightDetail, language) {
        val result = mutableListOf<CompareSection>()

        // 基础段：负重 / 干扰 / 状态 / 能量 + 战斗属性
        val baseEntries = mutableListOf<CompareEntry>()
        // 元数据字段自带英文前缀（"Burden: None" / "Condition: 63%"），先剥离前缀再把取值翻译掉
        fun metaValue(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val tail = raw.substringAfter(":", raw).trim()
            return when {
                tail.equals("None", ignoreCase = true) -> "无"
                tail.startsWith("N/A", ignoreCase = true) -> "—"
                else -> tail
            }
        }
        listOf(
            "Burden" to (metaValue(leftDetail?.burden) to metaValue(rightDetail?.burden)),
            "Interference" to (metaValue(leftDetail?.interference) to metaValue(rightDetail?.interference)),
            "Condition" to (metaValue(leftDetail?.condition) to metaValue(rightDetail?.condition)),
            "Energy" to (metaValue(leftDetail?.energy) to metaValue(rightDetail?.energy)),
        ).forEach { (label, pair) ->
            if (pair.first != null || pair.second != null) {
                baseEntries += CompareEntry(compareLabel(label, language), pair.first, pair.second)
            }
        }
        val leftBase = leftDetail?.combatStats.orEmpty().associate { it.label to it.value }
        val rightBase = rightDetail?.combatStats.orEmpty().associate { it.label to it.value }
        (leftBase.keys + rightBase.keys).distinct().forEach { label ->
            baseEntries += CompareEntry(compareLabel(label, language), leftBase[label], rightBase[label])
        }
        if (baseEntries.isNotEmpty()) {
            // 有差异的排前面（稳定排序，其余保持详情页原顺序）
            result += CompareSection(null, baseEntries.sortedByDescending { it.different })
        }

        // 分组段
        val leftGroups = leftDetail?.statGroups.orEmpty().associateBy { it.title }
        val rightGroups = rightDetail?.statGroups.orEmpty().associateBy { it.title }
        (leftGroups.keys + rightGroups.keys).distinct().forEach { title ->
            val le = leftGroups[title]?.entries.orEmpty().associate { it.label to it.value }
            val re = rightGroups[title]?.entries.orEmpty().associate { it.label to it.value }
            val entries = (le.keys + re.keys).distinct()
                .map { label -> CompareEntry(compareLabel(label, language), le[label], re[label]) }
                .sortedByDescending { it.different }
            if (entries.isNotEmpty()) {
                result += CompareSection(compareLabel(title, language), entries)
            }
        }
        result
    }

    val better = Color(0xFF66BB6A)
    val worse = Color(0xFFEF5350)
    val isLandscape = LocalIsLandscape.current

    @Composable
    fun CompareEntryRow(entry: CompareEntry) {
        val ln = parseStatNumber(entry.left)
        val rn = parseStatNumber(entry.right)
        val diff = if (ln != null && rn != null) rn - ln else null
        val lowerBetter = LOWER_IS_BETTER.any { entry.label.contains(it, ignoreCase = true) }
        val diffText = when {
            diff == null -> "—"
            kotlin.math.abs(diff) < 0.0001 -> "0"
            else -> (if (diff > 0) "+" else "") + formatCompact(diff)
        }
        val diffColor = when {
            diff == null || kotlin.math.abs(diff) < 0.0001 ->
                MaterialTheme.colorScheme.onSurfaceVariant
            (diff > 0) != lowerBetter -> better
            else -> worse
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.4f),
            )
            Text(
                text = entry.left ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = entry.right ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = diffText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = diffColor,
                modifier = Modifier.weight(0.9f),
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text("装备对比", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { ip ->
        if (isLandscape) {
            // 横屏双列对比：顶部双列展示两件装备名，下方按分组或条目均衡拆分左右两列
            val (leftSections, rightSections) = remember(sections) {
                if (sections.size == 1) {
                    val only = sections.first()
                    val half = (only.entries.size + 1) / 2
                    listOf(CompareSection(only.title, only.entries.take(half))) to
                        listOf(CompareSection(only.title, only.entries.drop(half))).filter { it.entries.isNotEmpty() }
                } else {
                    val l = mutableListOf<CompareSection>()
                    val r = mutableListOf<CompareSection>()
                    var lWeight = 0
                    var rWeight = 0
                    sections.forEach { sec ->
                        val w = sec.entries.size + if (sec.title != null) 2 else 0
                        if (lWeight <= rWeight) {
                            l += sec
                            lWeight += w
                        } else {
                            r += sec
                            rWeight += w
                        }
                    }
                    l.toList() to r.toList()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ip)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.weight(1f)) { CompareNameRow("当前", left, leftRating, null, language) }
                    Box(Modifier.weight(1f)) { CompareNameRow("候选", right, rightRating, ratingDelta, language) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        CompareHeaderCell("属性", 1.4f)
                        CompareHeaderCell("当前", 1f)
                        CompareHeaderCell("候选", 1f)
                        CompareHeaderCell("差值", 0.9f)
                    }
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        CompareHeaderCell("属性", 1.4f)
                        CompareHeaderCell("当前", 1f)
                        CompareHeaderCell("候选", 1f)
                        CompareHeaderCell("差值", 0.9f)
                    }
                }
                HorizontalDivider()

                if (sections.isEmpty()) {
                    Text(
                        "这两件装备还没有可对比的属性（需要先加载过它们的详情）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        @Composable
                        fun CompareSectionColumn(colSections: List<CompareSection>, modifier: Modifier) {
                            Column(modifier = modifier.padding(bottom = 20.dp)) {
                                colSections.forEachIndexed { sIdx, section ->
                                    if (section.title != null) {
                                        Text(
                                            text = section.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = if (sIdx == 0) 4.dp else 12.dp, bottom = 4.dp),
                                        )
                                    }
                                    section.entries.forEach { entry ->
                                        CompareEntryRow(entry)
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                        CompareSectionColumn(leftSections, Modifier.weight(1f))
                        CompareSectionColumn(rightSections, Modifier.weight(1f))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(ip),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
            ) {
                item(key = "names") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompareNameRow("当前", left, leftRating, null, language)
                        CompareNameRow("候选", right, rightRating, ratingDelta, language)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CompareHeaderCell("属性", 1.4f)
                        CompareHeaderCell("当前", 1f)
                        CompareHeaderCell("候选", 1f)
                        CompareHeaderCell("差值", 0.9f)
                    }
                    HorizontalDivider()
                }

                if (sections.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "这两件装备还没有可对比的属性（需要先加载过它们的详情）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }

                sections.forEachIndexed { sectionIndex, section ->
                    item(key = "section_$sectionIndex") {
                        if (section.title != null) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                            )
                        } else {
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    items(section.entries.size, key = { "${sectionIndex}_$it" }) { index ->
                        CompareEntryRow(section.entries[index])
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareNameRow(
    tag: String,
    row: ArmoryEquipRow,
    rating: com.hv.pocket.feature.character.data.EquipExcellenceRating?,
    scoreDelta: Int?,
    language: String,
) {
    val detail = row.inlineDetail
    val quality = detail?.quality ?: EquipmentQuality.UNKNOWN
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            EquipmentStyledName(
                rawName = row.name,
                quality = quality,
                language = language,
                detail = detail,
                excellenceRating = rating,
                nameStyle = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                showEnglishSubtitle = false,
            )
        }
        if (scoreDelta != null && scoreDelta != 0) {
            val deltaColor = if (scoreDelta > 0) Color(0xFF66BB6A) else Color(0xFFEF5350)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = deltaColor.copy(alpha = 0.16f),
            ) {
                Text(
                    text = if (scoreDelta > 0) "+$scoreDelta" else "$scoreDelta",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.CompareHeaderCell(text: String, weight: Float) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(weight),
    )
}

/** 差值显示：整数不带小数，非整数保留两位。 */
private fun formatCompact(value: Double): String =
    if (kotlin.math.abs(value - value.toLong()) < 0.0001) {
        value.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", value)
    }

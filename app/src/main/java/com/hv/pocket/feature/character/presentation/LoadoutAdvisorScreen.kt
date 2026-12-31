package com.hv.pocket.feature.character.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.compose.ui.platform.LocalConfiguration
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.components.EquipmentStyledName
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentSlotItem
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildRecommendation
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.ContentScenario
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.EvaluationMode
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.LoadoutPlan
import com.hv.pocket.navigation.Screen
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoadoutAdvisorScreen(
    navController: NavController,
    viewModel: LoadoutAdvisorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val language = LocalConfiguration.current.locales[0]?.language ?: "zh"
    val isZh = HvDictionary.isZh(language)
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingApplyPlan by remember { mutableStateOf<LoadoutPlan?>(null) }
    var comparePair by remember { mutableStateOf<Pair<EquipmentDetail, EquipmentDetail>?>(null) }
    var inspectDetail by remember { mutableStateOf<EquipmentDetail?>(null) }
    var showSmartSwitchConfirm by remember { mutableStateOf(false) }
    var promptedAfterApply by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.ensureScanned()
        viewModel.recheckAbilityConsistency()
    }
    LaunchedEffect(state.justAppliedGear, state.abilityConsistencyReport) {
        if (state.justAppliedGear) {
            navController.previousBackStackEntry?.savedStateHandle?.set("equipment_dirty", true)
            if (!promptedAfterApply && state.abilityConsistencyReport?.hasMismatches == true) {
                promptedAfterApply = true
                showSmartSwitchConfirm = true
            }
        } else {
            promptedAfterApply = false
        }
    }
    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val currentEquipIds = remember(state.equipPage) {
        state.equipPage?.slots.orEmpty()
            .mapIndexed { idx, s -> LoadoutAdvisorViewModel.toLogicalSlot(s.slotId, s.slotName, idx) to s.equipId }
            .toMap()
    }
    val currentDetailsBySlot = remember(state.equipPage) {
        state.equipPage?.slots.orEmpty()
            .mapIndexed { idx, s -> LoadoutAdvisorViewModel.toLogicalSlot(s.slotId, s.slotName, idx) to s.inlineDetail }
            .toMap()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isZh) "换装助手（图一乐）" else "Loadout Advisor (For Fun)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.scanAllSlots() },
                        enabled = !state.isScanning && !state.isApplying,
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (state.isScanning) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = if (isZh) {
                            "正在扫描 7 个装备槽位并识别适配流派… (${state.scanDone}/${state.scanTotal})"
                        } else {
                            "Scanning 7 slots & detecting suitable builds… (${state.scanDone}/${state.scanTotal})"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(
                        progress = { (state.scanDone.toFloat() / state.scanTotal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(0.75f),
                    )
                }
            }
            return@Scaffold
        }

        val isLandscape = LocalIsLandscape.current
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 0. 醒目免责声明（图一乐，防止误导新人）
            item(key = "fun_disclaimer") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isZh) {
                            "⚠️ 免责声明：本功能纯属图一乐的实验性小工具，仅按词缀与底材做粗略筛选，不代表真实实战强度，也没有严谨参考价值。请以 HV 教程与老玩家经验为准，切勿盲信推荐随意花钱打造或分解装备！"
                        } else {
                            "⚠️ Disclaimer: Experimental just-for-fun tool using rough affix/material heuristics only. It does NOT represent real combat strength or authoritative build advice—please rely on guides and veteran players before investing or salvaging gear."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }

            // 0.5 装备 ↔ 技能一致性警告（特别是换装切换轻甲/重甲/布甲或武器流派后，旧技能将失效）
            state.abilityConsistencyReport?.takeIf { it.hasMismatches }?.let { report ->
                item(key = "ability_mismatch_warning") {
                    GearAbilityMismatchBanner(
                        report = report,
                        isZh = isZh,
                        afterLoadoutApply = state.justAppliedGear,
                        onGoToAbilities = { navController.navigate(Screen.CharacterAbilities.route) },
                        onSmartConfigure = { showSmartSwitchConfirm = true },
                    )
                }
            }

            // 1. 根据当前主手/仓库最优武器高亮推荐的流派
            item(key = "build_selector") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (isZh) "1. 选择流派（已按当前主手与仓库武器自动高亮）" else "1. Select Build (Auto-highlighted from your weapons)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val orderedRecs = state.recommendations.ifEmpty {
                            BuildProfile.entries.map {
                                BuildRecommendation(it, false, false, true, 0.0, null, null, null, null)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            orderedRecs.forEach { rec ->
                                val selected = state.config.profile == rec.profile
                                val highlighted = rec.isCurrentWeaponMatch || rec.hasStrongWeapon
                                val badge = if (isZh) rec.badgeZh else rec.badgeEn
                                val labelText = if (badge != null) {
                                    "${rec.profile.label(isZh)} · $badge"
                                } else {
                                    rec.profile.label(isZh)
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setProfile(rec.profile) },
                                    label = {
                                        Text(
                                            text = labelText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected || highlighted) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    border = if (highlighted && !selected) {
                                        FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = false,
                                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            borderWidth = 1.2.dp,
                                        )
                                    } else {
                                        FilterChipDefaults.filterChipBorder(enabled = true, selected = selected)
                                    },
                                    modifier = Modifier.alpha(if (rec.hasAnyWeapon || selected) 1f else 0.52f),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Text(
                            text = if (isZh) "2. 关卡来源与评估模式" else "2. Content Scenario & Mode",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ContentScenario.entries.forEach { sc ->
                                FilterChip(
                                    selected = state.config.scenario == sc,
                                    onClick = { viewModel.setScenario(sc) },
                                    label = { Text(sc.label(isZh), style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                        if (state.config.scenario == ContentScenario.TOWER_IW) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isZh) "目标层数：" else "Floor:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                )
                                listOf(0, 50, 100, 150, 200).forEach { floor ->
                                    FilterChip(
                                        selected = state.config.towerFloor == floor,
                                        onClick = { viewModel.setTowerFloor(floor) },
                                        label = {
                                            Text(
                                                if (floor == 0) (if (isZh) "默认" else "Base") else "${floor}F",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EvaluationMode.entries.forEach { em ->
                                FilterChip(
                                    selected = state.config.evalMode == em,
                                    onClick = { viewModel.setEvalMode(em) },
                                    label = { Text(em.label(isZh), style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        if (state.config.profile == BuildProfile.MELEE_NITEN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isZh) "物理二天「压攻速流血」模式" else "Niten Slow-Speed Bleed Mode",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (isZh) "优先元素前缀主副手、避开迅敏/迅捷加速词缀" else "Prefer elemental prefixes & avoid attack speed affixes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.config.nitenSlowSpeedMode,
                                    onCheckedChange = { viewModel.setNitenSlowSpeedMode(it) },
                                )
                            }
                        }
                    }
                }
            }

            // 2. 状态概览行
            val out = state.output
            if (state.isComputing || state.isApplying) {
                item(key = "busy") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            if (out != null) {
                item(key = "summary_strip") {
                    Text(
                        text = if (isZh) {
                            "已扫描 ${out.totalCandidatesScanned} 件候选 · 评估 ${out.combinationsEvaluated} 组方案 (${out.elapsedMs}ms) · 当前穿戴 ${out.currentSummary.grade} (${out.currentSummary.totalScore}分)"
                        } else {
                            "Scanned ${out.totalCandidatesScanned} items · ${out.combinationsEvaluated} combos (${out.elapsedMs}ms) · Current: ${out.currentSummary.grade} (${out.currentSummary.totalScore})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // 3. 推荐方案列表（横屏双列并排 / 竖屏单列）
                if (isLandscape) {
                    val planRows = out.plans.chunked(2)
                    items(planRows, key = { row -> "plan_row_${row.first().rank}" }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            pair.forEach { plan ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AdvisorPlanCard(
                                        plan = plan,
                                        currentEquipIds = currentEquipIds,
                                        currentDetailsBySlot = currentDetailsBySlot,
                                        lockedSlots = state.config.lockedSlots,
                                        language = language,
                                        isZh = isZh,
                                        isApplying = state.isApplying,
                                        onToggleLock = { viewModel.toggleLockedSlot(it) },
                                        onCompareSlot = { curDet, candDet -> comparePair = curDet to candDet },
                                        onInspectDetail = { det -> inspectDetail = det },
                                        onApplyClick = { pendingApplyPlan = plan },
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(out.plans, key = { "plan_${it.rank}" }) { plan ->
                        AdvisorPlanCard(
                            plan = plan,
                            currentEquipIds = currentEquipIds,
                            currentDetailsBySlot = currentDetailsBySlot,
                            lockedSlots = state.config.lockedSlots,
                            language = language,
                            isZh = isZh,
                            isApplying = state.isApplying,
                            onToggleLock = { viewModel.toggleLockedSlot(it) },
                            onCompareSlot = { curDet, candDet -> comparePair = curDet to candDet },
                            onInspectDetail = { det -> inspectDetail = det },
                            onApplyClick = { pendingApplyPlan = plan },
                        )
                    }
                }
            }

            item(key = "bottom_pad") { Spacer(Modifier.height(20.dp)) }
        }
    }

    comparePair?.let { (curDet, candDet) ->
        EquipmentCompareDialog(
            currentDetail = curDet,
            candidateDetail = candDet,
            playerLevel = state.config.baseline.playerLevel,
            language = language,
            isZh = isZh,
            onDismiss = { comparePair = null },
            onEquipCandidate = null,
        )
    }

    inspectDetail?.let { det ->
        EquipmentDetailSheet(
            detail = det,
            isLoading = false,
            errorMessage = null,
            language = language,
            onDismiss = { inspectDetail = null },
        )
    }

    pendingApplyPlan?.let { plan ->
        val changedCount = plan.summary.changedSlotCount
        val eqPage = state.equipPage
        val availableSets = eqPage?.sets?.map { it.setNumber }?.distinct()?.sorted().orEmpty()
        val currentSet = eqPage?.activeSet ?: 1

        // 检测该方案是否与当前穿戴的护甲套装或武器流派不同（例如轻甲单手 → 重甲单手，或单手 → 双手/法杖）
        val isDifferentStyle = remember(plan, eqPage) {
            val curSlots = eqPage?.slots.orEmpty()
            val (curArmor, curArmorCounts) = GearAbilityConsistencyChecker.detectActiveArmorSet(curSlots)
            val curWeapon = GearAbilityConsistencyChecker.detectActiveWeaponStyle(curSlots)
            val planSlots = plan.slots.entries.mapNotNull { (logicalSlot, cand) ->
                if (cand == null) return@mapNotNull null
                EquipmentSlotItem(
                    slotId = LoadoutAdvisorViewModel.defaultHvSlotId(logicalSlot),
                    slotName = cand.slotName,
                    itemName = cand.name,
                    equipId = cand.equipId,
                    inlineDetail = cand.detail,
                )
            }
            val (planArmor, _) = GearAbilityConsistencyChecker.detectActiveArmorSet(planSlots)
            val planWeapon = GearAbilityConsistencyChecker.detectActiveWeaponStyle(planSlots)
            val armorDiff = curArmorCounts.values.sum() > 0 &&
                planArmor != GearAbilityConsistencyChecker.ActiveArmorSet.MIXED_OR_NONE &&
                planArmor != curArmor
            val weaponDiff = curWeapon != GearAbilityConsistencyChecker.ActiveWeaponStyle.NONE &&
                planWeapon != GearAbilityConsistencyChecker.ActiveWeaponStyle.NONE &&
                planWeapon != curWeapon
            armorDiff || weaponDiff
        }

        val alternateSet = availableSets.firstOrNull { it != currentSet }
        val defaultTargetSet = if (isDifferentStyle && alternateSet != null) alternateSet else currentSet
        var selectedTargetSet by remember(plan, currentSet) { mutableStateOf(defaultTargetSet) }

        AlertDialog(
            onDismissRequest = { pendingApplyPlan = null },
            title = { Text(if (isZh) "确认一键换装" else "Confirm Apply Loadout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isZh) {
                            if (selectedTargetSet != currentSet) {
                                "将自动切换到备用套装 SET $selectedTargetSet 并穿戴该方案装备，保留 SET $currentSet 原封不动。"
                            } else {
                                "将在当前套装 SET $currentSet 上更换 $changedCount 个槽位的装备，并自动刷新角色装备页。"
                            }
                        } else {
                            if (selectedTargetSet != currentSet) {
                                "Will switch to SET $selectedTargetSet and equip this loadout while keeping SET $currentSet untouched."
                            } else {
                                "This will update $changedCount slot(s) on SET $currentSet and refresh your equipment page."
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )

                    if (availableSets.size > 1) {
                        Text(
                            text = if (isZh) "应用到目标套装：" else "Apply to Equipment Set:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            availableSets.forEach { setNum ->
                                val isCur = setNum == currentSet
                                val isRecommendedAlt = isDifferentStyle && setNum == alternateSet
                                val label = when {
                                    isCur -> if (isZh) "SET $setNum (当前)" else "SET $setNum (Current)"
                                    isRecommendedAlt -> if (isZh) "SET $setNum (推荐备用)" else "SET $setNum (Recommended)"
                                    else -> "SET $setNum"
                                }
                                FilterChip(
                                    selected = selectedTargetSet == setNum,
                                    onClick = { selectedTargetSet = setNum },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                        if (isDifferentStyle && alternateSet != null) {
                            Text(
                                text = if (isZh) {
                                    "💡 检测到该方案与当前流派/护甲系不同，已预选备用套装 SET $alternateSet（换装后可一键配置独立技能）。"
                                } else {
                                    "💡 Different armor/weapon style detected—pre-selected SET $alternateSet so SET $currentSet stays intact."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosenSet = selectedTargetSet
                        pendingApplyPlan = null
                        navController.previousBackStackEntry?.savedStateHandle?.set("equipment_dirty", true)
                        viewModel.applyPlan(plan, isZh, targetSetNumber = chosenSet)
                    },
                ) {
                    Text(
                        if (isZh) {
                            if (selectedTargetSet != currentSet) "切至 SET $selectedTargetSet 并穿戴" else "确认更换"
                        } else {
                            if (selectedTargetSet != currentSet) "Switch to SET $selectedTargetSet & Apply" else "Apply"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingApplyPlan = null }) {
                    Text(if (isZh) "取消" else "Cancel")
                }
            },
        )
    }

    SmartAbilitySwitchDialogs(
        showConfirm = showSmartSwitchConfirm,
        onDismissConfirm = { showSmartSwitchConfirm = false },
        onConfirmRun = {
            showSmartSwitchConfirm = false
            viewModel.runSmartAbilitySwitch()
        },
        report = state.abilityConsistencyReport,
        isIsekai = state.currentWorldIsIsekai,
        activeSet = state.equipPage?.activeSet ?: 1,
        progress = state.smartSwitchProgress,
        result = state.smartSwitchResult,
        onDismissResult = { viewModel.dismissSmartSwitchResult() },
        onGoToAbilities = {
            viewModel.dismissSmartSwitchResult()
            navController.navigate(Screen.CharacterAbilities.route)
        },
        isZh = isZh,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvisorPlanCard(
    plan: LoadoutPlan,
    currentEquipIds: Map<Int, Long?>,
    currentDetailsBySlot: Map<Int, EquipmentDetail?>,
    lockedSlots: Set<Int>,
    language: String,
    isZh: Boolean,
    isApplying: Boolean,
    onToggleLock: (Int) -> Unit,
    onCompareSlot: (EquipmentDetail, EquipmentDetail) -> Unit,
    onInspectDetail: (EquipmentDetail) -> Unit,
    onApplyClick: () -> Unit,
) {
    val isBest = plan.rank == 1
    val s = plan.summary
    val deltaStr = when {
        plan.scoreDeltaVsCurrent > 0.1 -> "+${String.format(Locale.US, "%.1f", plan.scoreDeltaVsCurrent)}"
        plan.scoreDeltaVsCurrent < -0.1 -> String.format(Locale.US, "%.1f", plan.scoreDeltaVsCurrent)
        else -> "±0"
    }
    val deltaColor = when {
        plan.scoreDeltaVsCurrent > 0.1 -> Color(0xFF2E7D32)
        plan.scoreDeltaVsCurrent < -0.1 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isBest) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        border = BorderStroke(
            width = if (isBest) 1.25.dp else 0.75.dp,
            color = if (isBest) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isZh) "推荐方案 #${plan.rank}" else "Plan #${plan.rank}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${s.grade} · ${String.format(Locale.US, "%.1f", s.totalScore)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Surface(shape = RoundedCornerShape(6.dp), color = deltaColor.copy(alpha = 0.14f)) {
                        Text(
                            text = deltaStr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // 三维度量化拆解：输出(DPS) · 生存(EHP) · 循环(Cycle)，直接对比当前穿戴增减百分比
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(if (isZh) "输出" else "DPS", s.dpsIndex, s.dpsDeltaPct),
                    Triple(if (isZh) "生存" else "Surv", s.survivalIndex, s.survivalDeltaPct),
                    Triple(if (isZh) "循环" else "Cycle", s.cycleIndex, s.cycleDeltaPct),
                ).forEach { (axisName, idxVal, deltaPct) ->
                    val axisDeltaColor = when {
                        deltaPct > 0.4 -> Color(0xFF4CAF50)
                        deltaPct < -0.4 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val deltaTxt = when {
                        deltaPct > 0.05 -> "+${String.format(Locale.US, "%.1f%%", deltaPct)}"
                        deltaPct < -0.05 -> String.format(Locale.US, "%.1f%%", deltaPct)
                        else -> "±0%"
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "$axisName ${String.format(Locale.US, "%.0f", idxVal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Text(
                                text = deltaTxt,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = axisDeltaColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 确定性亮点标签（护甲套装 / PF / MACC / 命中暴伤 / 护符容量）
            val highlights = if (isZh) plan.highlightsZh else plan.highlightsEn
            if (highlights.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    highlights.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // 明确风险提示（例如 PF 未达标 / MACC 缺口 / 护甲不足 3 件）
            val warnings = if (isZh) plan.warningsZh else plan.warningsEn
            if (warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        warnings.forEach { w ->
                            Text(
                                text = "⚠ $w",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // 7 个槽位明细
            val slotLabels = if (isZh) {
                mapOf(1 to "主手", 2 to "副手", 3 to "头盔", 4 to "身体", 5 to "手部", 6 to "腿部", 7 to "足部")
            } else {
                mapOf(1 to "Main", 2 to "Off", 3 to "Head", 4 to "Body", 5 to "Hands", 6 to "Legs", 7 to "Feet")
            }

            for (slotId in 1..7) {
                val cand = plan.slots[slotId]
                val curId = currentEquipIds[slotId]
                val curDetail = currentDetailsBySlot[slotId]
                val candDetail = cand?.detail
                val isChanged = cand?.equipId != curId
                val canCompare = isChanged && curDetail != null && candDetail != null
                val isLocked = slotId in lockedSlots
                val reason = if (isZh) plan.slotReasonsZh[slotId] else plan.slotReasonsEn[slotId]

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = canCompare || candDetail != null) {
                            when {
                                canCompare -> onCompareSlot(curDetail!!, candDetail!!)
                                candDetail != null -> onInspectDetail(candDetail)
                            }
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = null,
                        tint = if (isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onToggleLock(slotId) },
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = slotLabels[slotId] ?: "#$slotId",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (cand != null) {
                            EquipmentStyledName(
                                rawName = cand.name,
                                quality = cand.quality,
                                language = language,
                                detail = cand.detail,
                                maxLines = 1,
                            )
                            if (!reason.isNullOrBlank()) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = if (isZh) "（空置 / 卸下）" else "(Empty / Unequip)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (canCompare) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = if (isZh) "对比" else "Diff",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    } else if (isChanged) {
                        Text(
                            text = if (isZh) "更换" else "Swap",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Button(
                onClick = onApplyClick,
                enabled = !isApplying && s.changedSlotCount > 0,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (s.changedSlotCount == 0) {
                        if (isZh) "当前已是此套配装" else "Already Equipped"
                    } else if (isZh) {
                        "一键应用此配装（更换 ${s.changedSlotCount} 件）"
                    } else {
                        "Apply Loadout (${s.changedSlotCount} changes)"
                    },
                )
            }
        }
    }
}

package com.hv.pocket.feature.character.presentation

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.ui.components.EquipFilterEmptyState
import com.hv.pocket.core.ui.components.EquipmentFilterSortBar
import com.hv.pocket.core.ui.components.EquipmentStyledName
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.core.ui.components.rememberFilteredEquipment
import com.hv.pocket.core.ui.components.rememberPersistentEquipFilterState
import com.hv.pocket.navigation.Screen
import com.hv.pocket.feature.character.data.CandidateEquipItem
import com.hv.pocket.feature.character.data.CharacterStatSection
import com.hv.pocket.feature.character.data.EquipFilterState
import com.hv.pocket.feature.character.data.EquipmentFilterSortEngine
import com.hv.pocket.feature.character.data.EquipSlotSelectionPage
import com.hv.pocket.feature.character.data.EquipStatDisplayMode
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentSlotItem
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.data.ScaledStatDisplay
import com.hv.pocket.feature.character.data.StatHighlightTone
import com.hv.pocket.feature.character.domain.GearAbilityConsistencyChecker.GearAbilityConsistencyReport
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilityProgress
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator.SmartAbilitySwitchResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import kotlinx.coroutines.delay

/**
 * CHARACTER → Equipment (`?s=Character&ss=eq`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterEquipmentScreen(navController: NavController) {
    val viewModel: CharacterEquipmentViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsState()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val isZh = HvDictionary.isZh(language)

    val equipmentDirty by (
        navController.currentBackStackEntry
            ?.savedStateHandle
            ?.getStateFlow("equipment_dirty", false)
            ?.collectAsState()
            ?: remember { mutableStateOf(false) }
        )

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
        viewModel.recheckAbilityConsistency()
    }

    LaunchedEffect(equipmentDirty) {
        if (equipmentDirty) {
            navController.currentBackStackEntry?.savedStateHandle?.set("equipment_dirty", false)
            viewModel.refresh()
        }
    }

    val subTabs = characterSubTabs()
    val overviewPage by viewModel.overviewPage.collectAsState()
    var showCombatStats by remember { mutableStateOf(false) }
    var showMageCalculator by remember { mutableStateOf(false) }
    var showSmartSwitchConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CharacterSharedTopAppBar(
                navController = navController,
                onRefresh = { viewModel.refresh() },
                isRefreshing = state.isLoading,
                refreshEnabled = !state.isLoading,
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            CharacterSubTabRow(navController, selectedLogicalIndex = 1)

            if (state.isLoading || state.isLoadingSlotPicker) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!state.isLoggedIn) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_load_failed, err),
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
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatusMessage() }) {
                            Text(stringResource(R.string.eqa_close))
                        }
                    }
                }
            }

            val page = state.page
            if (page == null) {
                if (state.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Equipment Set selector (SET 1, SET 2, ...)
                if (page.sets.isNotEmpty()) {
                    val setLabels = page.sets.map { stringResource(R.string.eqa_set_label, it.setNumber) }
                    val activeIdx = page.sets.indexOfFirst { it.isActive }.coerceAtLeast(0)
                    HvSubTabRow(
                        tabs = setLabels,
                        selectedIndex = activeIdx,
                        onTabSelected = { idx ->
                            page.sets.getOrNull(idx)?.let { viewModel.switchEquipmentSet(it.setNumber) }
                        },
                        scrollable = page.sets.size > 4,
                    )
                }

                // Gear <-> Abilities consistency warning banner
                state.abilityConsistencyReport?.takeIf { it.hasMismatches }?.let { report ->
                    GearAbilityMismatchBanner(
                        report = report,
                        isZh = isZh,
                        afterLoadoutApply = false,
                        onGoToAbilities = { navController.navigate(Screen.CharacterAbilities.route) },
                        onSmartConfigure = { showSmartSwitchConfirm = true },
                    )
                }

                // 7 Equipment slots
                page.slots.forEach { slot ->
                    EquipmentSlotCard(
                        slot = slot,
                        language = language,
                        isZh = isZh,
                        onChangeClick = { viewModel.openSlotPicker(slot) },
                        onInfoClick = {
                            if (!slot.isUnavailable && !slot.isEmpty) {
                                viewModel.openEquipmentDetail(
                                    equipId = slot.equipId,
                                    equipKey = slot.equipKey,
                                    inlineDetail = slot.inlineDetail,
                                )
                            }
                        },
                    )
                }

                // Loadout Advisor (Experimental / For Fun) + Collapsible Mage Damage Calculator (HVU style)
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { navController.navigate(Screen.LoadoutAdvisor.route) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isZh) "🎲 换装助手（图一乐 / 实验性）" else "🎲 Loadout Advisor (For Fun · Beta)")
                }
                OutlinedButton(
                    onClick = { showMageCalculator = !showMageCalculator },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (isZh) {
                            if (showMageCalculator) "收起法师伤害计算" else "🧙 法师伤害计算与面板评分"
                        } else {
                            if (showMageCalculator) "Hide Mage Damage Calculator" else "🧙 Mage Damage Calculator & Stats"
                        },
                    )
                }
                if (showMageCalculator) {
                    MageDamageCalculatorCard(
                        equipPage = page,
                        overviewPage = overviewPage,
                        isZh = isZh,
                    )
                }

                // Collapsible combat stats summary from #stats_scrollable
                if (page.statSections.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showCombatStats = !showCombatStats },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_combat_stats))
                    }
                    if (showCombatStats) {
                        page.statSections.forEach { section ->
                            CombatStatSectionCard(section = section, language = language)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Slot candidate picker dialog
    val playerLevel by viewModel.playerLevel.collectAsState()
    state.activeSlotPicker?.let { picker ->
        val currentSlotItem = state.page?.slots?.firstOrNull { it.slotId == picker.slotId }
        SlotCandidatePickerDialog(
            picker = picker,
            currentSlotItem = currentSlotItem,
            playerLevel = playerLevel,
            language = language,
            isZh = isZh,
            onDismiss = { viewModel.dismissSlotPicker() },
            onEquip = { viewModel.equipCandidate(it.equipId) },
            onUnequip = { viewModel.unequipCurrentSlot() },
            onInspect = { candidate ->
                // 保留装备备选弹窗在底层，在上方叠加打开大尺寸详情弹窗，返回时回到备选列表
                viewModel.openEquipmentDetail(
                    equipId = candidate.equipId,
                    equipKey = candidate.equipKey,
                    inlineDetail = candidate.inlineDetail,
                )
            },
            onInspectCurrent = { eqId, eqKey, inline ->
                viewModel.openEquipmentDetail(
                    equipId = eqId,
                    equipKey = eqKey,
                    inlineDetail = inline,
                )
            },
        )
    }

    // Equipment Detail Modal Bottom Sheet
    if (state.detailSheetOpen) {
        EquipmentDetailSheet(
            detail = state.activeDetail,
            isLoading = state.isLoadingDetail,
            errorMessage = state.detailError,
            language = language,
            onDismiss = { viewModel.dismissDetailSheet() },
        )
    }

    // Gear <-> Abilities smart switch dialogs
    SmartAbilitySwitchDialogs(
        showConfirm = showSmartSwitchConfirm,
        onDismissConfirm = { showSmartSwitchConfirm = false },
        onConfirmRun = {
            showSmartSwitchConfirm = false
            viewModel.runSmartAbilitySwitch()
        },
        report = state.abilityConsistencyReport,
        isIsekai = state.currentWorldIsIsekai,
        activeSet = state.page?.activeSet ?: 1,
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

@Composable
private fun EquipmentSlotCard(
    slot: EquipmentSlotItem,
    language: String,
    isZh: Boolean,
    onChangeClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val quality = slot.quality
    val hasItem = !slot.isUnavailable && !slot.isEmpty
    val translatedSlot = HvDictionary.equipTerm(slot.slotName, language)
    val translatedItem = if (hasItem) HvDictionary.equipment(slot.itemName, language) else slot.itemName
    val showEnglishSub = isZh && hasItem && translatedItem != slot.itemName

    val containerColor = when {
        slot.isUnavailable || slot.isEmpty -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        quality != EquipmentQuality.UNKNOWN -> quality.color.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = hasItem) { onInfoClick() },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = translatedSlot,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                if (!hasItem) {
                    Text(
                        text = if (slot.isUnavailable) {
                            stringResource(R.string.eqa_unavailable_slot)
                        } else {
                            stringResource(R.string.eqa_empty_slot)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    EquipmentStyledName(
                        rawName = slot.itemName,
                        quality = quality,
                        language = language,
                        detail = slot.inlineDetail,
                        nameStyle = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        showEnglishSubtitle = isZh,
                    )
                }
            }

            if (hasItem) {
                IconButton(onClick = onInfoClick) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.eqa_info),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (!slot.isUnavailable) {
                IconButton(onClick = onChangeClick) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = stringResource(R.string.eqa_change),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CombatStatSectionCard(
    section: CharacterStatSection,
    language: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = HvDictionary.equipTerm(section.title, language),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider()
            section.rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = HvDictionary.equipTerm(label, language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotCandidatePickerDialog(
    picker: EquipSlotSelectionPage,
    currentSlotItem: EquipmentSlotItem?,
    playerLevel: Int?,
    language: String,
    isZh: Boolean,
    onDismiss: () -> Unit,
    onEquip: (CandidateEquipItem) -> Unit,
    onUnequip: () -> Unit,
    onInspect: (CandidateEquipItem) -> Unit,
    onInspectCurrent: (Long?, String?, EquipmentDetail?) -> Unit,
) {
    val slotTitle = HvDictionary.equipTerm(picker.slotName.ifBlank { "Slot ${picker.slotId}" }, language)
    // 将当前正在穿戴的装备单独拎出，不再混在待选列表里
    val currentEquippedCandidate = remember(picker) { picker.candidates.firstOrNull { it.isEquipped } }
    val currentEquipId = currentEquippedCandidate?.equipId ?: currentSlotItem?.equipId
    val currentEquipKey = currentEquippedCandidate?.equipKey ?: currentSlotItem?.equipKey
    val currentEquipName = currentEquippedCandidate?.name
        ?: currentSlotItem?.takeUnless { it.isEmpty }?.itemName.orEmpty()
    val currentEquipQuality = currentEquippedCandidate?.quality
        ?: currentSlotItem?.quality ?: EquipmentQuality.UNKNOWN
    val currentEquipDetail = currentEquippedCandidate?.inlineDetail ?: currentSlotItem?.inlineDetail
    val hasCurrentEquipped = currentEquipName.isNotBlank()

    val swapCandidates = remember(picker, currentEquipId) {
        picker.candidates.filterNot { item ->
            item.isEquipped || (currentEquipId != null && item.equipId == currentEquipId)
        }
    }

    var filterState by rememberPersistentEquipFilterState("char_equip_picker")
    val filteredResult = rememberFilteredEquipment(
        items = swapCandidates,
        filterState = filterState,
        language = language,
        nameSelector = { it.name },
        qualitySelector = { it.quality },
        ratingSelector = { item ->
            item.inlineDetail?.let {
                com.hv.pocket.feature.character.data.EquipmentStatScaler.computeExcellenceRating(it)?.scorePercent
            } ?: 0.0
        },
        levelSelector = { EquipmentFilterSortEngine.parseEquipLevel(it.inlineDetail?.levelOrTier) },
    )
    val displayedCandidates = filteredResult.items
    val isLandscape = LocalIsLandscape.current
    var comparingCandidate by remember(picker.slotId) { mutableStateOf<CandidateEquipItem?>(null) }

    val candidateCard: @Composable (CandidateEquipItem) -> Unit = { item ->
        val badges = buildString {
            if (item.isPinned) append("📌")
            if (item.isLocked) append("🔒")
            if (item.isProtected) append("🛡️")
        }
        val canCompare = currentEquipDetail != null && item.inlineDetail != null
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = item.quality.color.copy(alpha = 0.08f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEquip(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (badges.isNotEmpty()) {
                        Text(
                            text = badges,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    EquipmentStyledName(
                        rawName = item.name,
                        quality = item.quality,
                        language = language,
                        detail = item.inlineDetail,
                        nameStyle = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        showEnglishSubtitle = isZh,
                    )
                }
                if (canCompare) {
                    OutlinedButton(
                        onClick = { comparingCandidate = item },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 28.dp),
                    ) {
                        Text(
                            text = if (isZh) "比较" else "Diff",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                IconButton(
                    onClick = { onInspect(item) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.eqa_info),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    // 统一大尺寸弹窗（竖屏 96%×88%，横屏 92% 最大 840dp × 92%），告别局促小窗
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.92f else 0.96f)
                .then(if (isLandscape) Modifier.widthIn(max = 840.dp) else Modifier)
                .fillMaxHeight(if (isLandscape) 0.92f else 0.88f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.eqa_select_for_slot, slotTitle),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.eqa_close))
                    }
                }

                // 顶部独立「当前穿戴」卡片（与待选列表彻底分离）
                if (hasCurrentEquipped) {
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = currentEquipQuality.color.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            currentEquipQuality.color.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isZh) "🗡️ 当前穿戴" else "🗡️ Equipped",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                EquipmentStyledName(
                                    rawName = currentEquipName,
                                    quality = currentEquipQuality,
                                    language = language,
                                    detail = currentEquipDetail,
                                    nameStyle = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    showEnglishSubtitle = isZh,
                                )
                            }
                            if (picker.canUnequip) {
                                OutlinedButton(
                                    onClick = onUnequip,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.heightIn(min = 28.dp),
                                ) {
                                    Text(stringResource(R.string.eqa_unequip), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(
                                onClick = { onInspectCurrent(currentEquipId, currentEquipKey, currentEquipDetail) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.eqa_info),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else if (picker.canUnequip) {
                    OutlinedButton(
                        onClick = onUnequip,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.eqa_unequip))
                    }
                }

                if (swapCandidates.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.eqa_no_candidates),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    EquipmentFilterSortBar(
                        state = filterState,
                        facets = filteredResult.facets,
                        matchedCount = displayedCandidates.size,
                        totalCount = filteredResult.totalCount,
                        onStateChange = { filterState = it },
                        showLevelFilter = true,
                    )
                    if (displayedCandidates.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            EquipFilterEmptyState(onReset = { filterState = filterState.reset() })
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            adaptiveItems(displayedCandidates, isLandscape = isLandscape, key = { it.equipId }) { item ->
                                candidateCard(item)
                            }
                        }
                    }
                }
            }
        }
    }

    // 装备属性对比弹窗（无等级装备默认按当前玩家等级缩放）
    val cmpCandidate = comparingCandidate
    val cmpCurDetail = currentEquipDetail
    val cmpCandDetail = cmpCandidate?.inlineDetail
    if (cmpCandidate != null && cmpCurDetail != null && cmpCandDetail != null) {
        EquipmentCompareDialog(
            currentDetail = cmpCurDetail,
            candidateDetail = cmpCandDetail,
            playerLevel = playerLevel,
            language = language,
            isZh = isZh,
            onDismiss = { comparingCandidate = null },
            onEquipCandidate = {
                comparingCandidate = null
                onEquip(cmpCandidate)
            },
        )
    }
}

@Composable
internal fun EquipmentCompareDialog(
    currentDetail: EquipmentDetail,
    candidateDetail: EquipmentDetail,
    playerLevel: Int?,
    language: String,
    isZh: Boolean,
    onDismiss: () -> Unit,
    onEquipCandidate: (() -> Unit)? = null,
) {
    var scaleUnassigned by remember(currentDetail.equipId, candidateDetail.equipId) { mutableStateOf(true) }
    val comparison = remember(currentDetail, candidateDetail, playerLevel, scaleUnassigned) {
        com.hv.pocket.feature.character.data.EquipmentStatScaler.compareEquipments(
            current = currentDetail,
            candidate = candidateDetail,
            playerLevel = playerLevel,
            scaleUnassigned = scaleUnassigned,
        )
    }
    val hasUnassigned = remember(currentDetail, candidateDetail) {
        com.hv.pocket.feature.character.data.EquipmentStatScaler.isUnassignedLevel(currentDetail) ||
            com.hv.pocket.feature.character.data.EquipmentStatScaler.isUnassignedLevel(candidateDetail)
    }

    val isLandscape = LocalIsLandscape.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = if (isLandscape) 1040.dp else 760.dp)
                .fillMaxHeight(if (isLandscape) 0.92f else 0.88f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = if (isLandscape) 10.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isZh) "装备属性对比" else "Equipment Comparison",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isLandscape && hasUnassigned && playerLevel != null && playerLevel > 0) {
                            androidx.compose.material3.FilterChip(
                                selected = scaleUnassigned,
                                onClick = { scaleUnassigned = !scaleUnassigned },
                                label = {
                                    Text(
                                        if (scaleUnassigned) "⚡ 按 Lv.$playerLevel 缩放" else "原始数值",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.eqa_close))
                        }
                    }
                }

                // 顶部双列装备摘要
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple(if (isZh) "当前穿戴" else "Current", currentDetail, comparison.currentScaledToLevel),
                        Triple(if (isZh) "待选装备" else "Candidate", candidateDetail, comparison.candidateScaledToLevel),
                    ).forEach { (tag, det, scaledLv) ->
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = det.quality.color.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = if (isLandscape) 6.dp else 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val lvText = if (scaledLv != null) {
                                        "Lv.$scaledLv（缩放）"
                                    } else {
                                        det.levelOrTier.ifBlank { "-" }
                                    }
                                    if (isLandscape) {
                                        Text(
                                            text = lvText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (scaledLv != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                val detRating = remember(det) {
                                    com.hv.pocket.feature.character.data.EquipmentStatScaler.computeExcellenceRating(det)
                                }
                                EquipmentStyledName(
                                    rawName = det.name,
                                    quality = det.quality,
                                    language = language,
                                    detail = det,
                                    excellenceRating = detRating,
                                    nameStyle = MaterialTheme.typography.labelMedium,
                                    maxLines = if (isLandscape) 1 else 2,
                                    showEnglishSubtitle = false,
                                )
                                if (!isLandscape) {
                                    val lvText = if (scaledLv != null) {
                                        "Lv.$scaledLv（缩放）"
                                    } else {
                                        det.levelOrTier.ifBlank { "-" }
                                    }
                                    Text(
                                        text = lvText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (scaledLv != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // 竖屏：无等级装备缩放提示与切换（横屏已内联至标题栏）
                if (!isLandscape && hasUnassigned && playerLevel != null && playerLevel > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (scaleUnassigned) {
                                "⚡ 无等级装备已按当前 Lv.$playerLevel 自动缩放"
                            } else {
                                "当前显示原始未缩放数值"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.FilterChip(
                            selected = scaleUnassigned,
                            onClick = { scaleUnassigned = !scaleUnassigned },
                            label = {
                                Text(
                                    if (scaleUnassigned) "按 Lv.$playerLevel 缩放" else "原始数值",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }

                @Composable
                fun CompareTableHeader(modifier: Modifier = Modifier) {
                    Row(
                        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(if (isZh) "属性" else "Stat", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.35f))
                        Text(if (isZh) "当前" else "Cur", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                        Text(if (isZh) "待选" else "New", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                        Text(if (isZh) "差值" else "Diff", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                    }
                }

                @Composable
                fun CompareStatRowItem(
                    row: com.hv.pocket.feature.character.data.EquipmentStatScaler.EquipCompareStatRow,
                    modifier: Modifier = Modifier,
                ) {
                    val deltaColor = when (row.tone) {
                        com.hv.pocket.feature.character.data.StatHighlightTone.GOOD -> Color(0xFF4CAF50)
                        com.hv.pocket.feature.character.data.StatHighlightTone.LOW -> Color(0xFFEF5350)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(modifier = modifier) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(row.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1.35f),
                            )
                            Column(modifier = Modifier.weight(0.85f)) {
                                Text(
                                    text = row.currentText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                row.currentSubLabel?.let { sub ->
                                    Text(
                                        text = HvDictionary.equipTerm(sub, language)
                                            .removeSuffix("伤害")
                                            .removeSuffix(" Damage"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(0.85f)) {
                                Text(
                                    text = row.candidateText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                row.candidateSubLabel?.let { sub ->
                                    Text(
                                        text = HvDictionary.equipTerm(sub, language)
                                            .removeSuffix("伤害")
                                            .removeSuffix(" Damage"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Text(
                                text = row.deltaText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor,
                                modifier = Modifier.weight(0.85f),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }

                // 表头（横屏双列 / 竖屏单列）
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CompareTableHeader(Modifier.weight(1f))
                        CompareTableHeader(Modifier.weight(1f))
                    }
                } else {
                    CompareTableHeader(Modifier.fillMaxWidth())
                }
                HorizontalDivider()

                // 属性逐行对比列表（横屏双列均分 / 竖屏单列）
                if (isLandscape) {
                    val halfCount = (comparison.rows.size + 1) / 2
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(halfCount) { idx ->
                            val leftRow = comparison.rows[idx]
                            val rightRow = comparison.rows.getOrNull(halfCount + idx)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                CompareStatRowItem(leftRow, Modifier.weight(1f))
                                if (rightRow != null) {
                                    CompareStatRowItem(rightRow, Modifier.weight(1f))
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(comparison.rows.size) { idx ->
                            CompareStatRowItem(comparison.rows[idx], Modifier.fillMaxWidth())
                        }
                    }
                }

                // 底部按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isZh) "返回" else "Back")
                    }
                    if (onEquipCandidate != null) {
                        androidx.compose.material3.Button(
                            onClick = onEquipCandidate,
                            modifier = Modifier.weight(1.3f),
                        ) {
                            Text(if (isZh) "更换为此装备" else "Equip This", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable large Equipment Detail Dialog used by both Character Equipment (over Slot Picker) and Armory.
 * 直接复用 [EquipmentDetailFullBody]，确保完整汉化、品质/词缀分色、优秀度评分卡与横屏双列排版完全一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentDetailSheet(
    detail: EquipmentDetail?,
    isLoading: Boolean,
    errorMessage: String?,
    language: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val equipUrl = detail?.let { d ->
        if (d.equipId != null && !d.equipKey.isNullOrBlank()) {
            "https://hentaiverse.org/equip/${d.equipId}/${d.equipKey}"
        } else {
            null
        }
    }
    var copied by remember(equipUrl) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 760.dp)
                .fillMaxHeight(0.88f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.eqa_detail_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (equipUrl != null) {
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(equipUrl))
                                copied = true
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(if (copied) R.string.eqa_copied else R.string.eqa_copy_url),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        val shareChooserTitle = stringResource(R.string.eqa_share_url)
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, detail?.name.orEmpty())
                                    putExtra(Intent.EXTRA_TEXT, equipUrl)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = shareChooserTitle,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.eqa_close))
                    }
                }
                HorizontalDivider()

                if (isLoading && detail != null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                when {
                    isLoading && detail == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(R.string.eqa_detail_loading))
                            }
                        }
                    }
                    detail == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (errorMessage == "no_key") {
                                    stringResource(R.string.eqa_detail_unavailable)
                                } else {
                                    stringResource(R.string.eqa_load_failed, errorMessage.orEmpty())
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    else -> {
                        EquipmentDetailFullBody(
                            detail = detail,
                            language = language,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaledStatValueText(
    scaled: ScaledStatDisplay,
    mode: EquipStatDisplayMode,
) {
    val toneColor = statToneColor(scaled.tone)
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = buildAnnotatedString {
            if (mode == EquipStatDisplayMode.PERCENTAGE && scaled.tone != StatHighlightTone.NEUTRAL) {
                withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                    append(scaled.primaryText)
                }
            } else {
                append(scaled.primaryText)
            }
            scaled.deltaText?.let { delta ->
                withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                    append(delta)
                }
            }
            if (scaled.suffixText.isNotEmpty()) {
                append(scaled.suffixText)
            }
            scaled.trailingNote?.let { note ->
                withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Normal)) {
                    append("  ")
                    append(note)
                }
            }
        },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun statToneColor(tone: StatHighlightTone): Color = when (tone) {
    StatHighlightTone.GOOD -> Color(0xFF0AB844)
    StatHighlightTone.MID -> Color(0xFF1E88E5)
    StatHighlightTone.LOW -> Color(0xFFF03939)
    StatHighlightTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
}

private fun translateMetaLine(raw: String, language: String): String {
    if (!HvDictionary.isZh(language)) return raw
    val parts = raw.split(":", limit = 2)
    if (parts.size != 2) return HvDictionary.equipTerm(raw, language)
    val key = HvDictionary.equipTerm(parts[0].trim(), language)
    val value = HvDictionary.equipTerm(parts[1].trim(), language)
    return "$key: $value"
}

/**
 * 装备 ↔ 技能一致性警告卡片（供装备页与一键换装页共用）。
 * 当护甲套装（需至少 3 件同系护甲）或武器流派与当前已槽位技能不匹配时醒目提示，支持一键跳转技能页。
 */
@Composable
internal fun GearAbilityMismatchBanner(
    report: GearAbilityConsistencyReport,
    isZh: Boolean,
    afterLoadoutApply: Boolean,
    onGoToAbilities: () -> Unit,
    onSmartConfigure: (() -> Unit)? = null,
) {
    if (!report.hasMismatches) return
    val warnAccent = Color(0xFFF59E0B)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = warnAccent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, warnAccent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = warnAccent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isZh) {
                        if (afterLoadoutApply) {
                            "换装后检测到 ${report.mismatches.size} 项技能已失效"
                        } else {
                            "技能与当前装备不匹配（${report.mismatches.size} 项已失效）"
                        }
                    } else {
                        if (afterLoadoutApply) {
                            "${report.mismatches.size} equipped abilities are inactive after swap"
                        } else {
                            "Abilities mismatch current gear (${report.mismatches.size} inactive)"
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = warnAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            report.mismatches.forEach { m ->
                Text(
                    text = if (isZh) {
                        if (m.isMissing) {
                            "• ${m.abilityNameZh}（当前穿戴：${m.currentGearZh}）"
                        } else {
                            "• ${m.abilityNameZh}（${m.abilityNameEn}）：需${m.requiredCategoryZh}，当前为${m.currentGearZh}"
                        }
                    } else {
                        if (m.isMissing) {
                            "• ${m.abilityNameEn} (currently ${m.currentGearEn})"
                        } else {
                            "• ${m.abilityNameEn}: requires ${m.requiredCategoryEn}, currently ${m.currentGearEn}"
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text = if (isZh) {
                    "提示：可开启游戏设置中的「独立技能配置」，让每套装备（SET 1/2/3）拥有各自独立的技能搭配，互不覆盖。"
                } else {
                    "Tip: Enable Per-Set Abilities in Game Settings so each Equipment Set keeps its own ability bar."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (onSmartConfigure != null) {
                    Button(
                        onClick = onSmartConfigure,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isZh) "一键智能配置" else "Smart Configure",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onGoToAbilities,
                    modifier = if (onSmartConfigure == null) Modifier.fillMaxWidth() else Modifier,
                ) {
                    Text(
                        text = if (isZh) "前往技能页 ▸" else "Abilities ▸",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

/**
 * 智能槽位技能切换全流程弹窗（确认提示 → 实时步骤进度 → 迁移/替换结果报告）。
 */
@Composable
internal fun SmartAbilitySwitchDialogs(
    showConfirm: Boolean,
    onDismissConfirm: () -> Unit,
    onConfirmRun: () -> Unit,
    report: GearAbilityConsistencyReport?,
    isIsekai: Boolean,
    activeSet: Int,
    progress: SmartAbilityProgress?,
    result: SmartAbilitySwitchResult?,
    onDismissResult: () -> Unit,
    onGoToAbilities: () -> Unit,
    isZh: Boolean,
) {
    val worldLabel = if (isZh) {
        SmartAbilitySwitchCoordinator.worldLabelZh(isIsekai)
    } else {
        SmartAbilitySwitchCoordinator.worldLabelEn(isIsekai)
    }

    // 1. 确认弹窗
    if (showConfirm && progress == null) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = {
                Text(
                    text = if (isZh) "✨ 智能配置独立技能" else "✨ Smart Per-Set Abilities",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isZh) {
                                "锁定操作环境：$worldLabel · 装备套装 SET $activeSet"
                            } else {
                                "Locked Target: $worldLabel · Equipment SET $activeSet"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    Text(
                        text = if (isZh) {
                            "检测到当前装备与已槽位技能不一致。你可以开启游戏设置里的「独立技能配置」，让不同装备套装各自保存独立技能栏。点击「一键配置」后将自动执行："
                        } else {
                            "Your equipped abilities do not match your current gear. Enabling Per-Set Abilities lets each Equipment Set keep its own ability bar. Proceeding will:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )

                    Text(
                        text = if (isZh) {
                            "1. 检查并开启当前世界的「独立技能配置」（完整保留其余游戏设置）；\n" +
                                "2. 迁移原技能栏中的兼容技能到当前套装；\n" +
                                "3. 仅使用【已解锁】的目标护甲/武器技能替换失效槽位。"
                        } else {
                            "1. Enable Per-Set Abilities (eqs_ability) in this world while preserving all other settings;\n" +
                                "2. Copy compatible abilities from your original setup;\n" +
                                "3. Replace mismatched slots ONLY using already-unlocked target abilities."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isZh) {
                                "🛡️ 安全承诺：全程绝不消耗技能点（不会自动加点或洗点）。若目标分支尚未解锁，将自动跳过并保留原状，由你自行决定是否前往技能页加点。"
                            } else {
                                "🛡️ Safety: Zero AP will be spent (no auto-unlock or reset). Unlearned target trees are safely skipped."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }

                    if (report != null && report.hasMismatches) {
                        HorizontalDivider()
                        Text(
                            text = if (isZh) "待处理冲突技能（${report.mismatches.size} 项）：" else "Mismatched abilities (${report.mismatches.size}):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        report.mismatches.forEach { m ->
                            Text(
                                text = if (isZh) "• ${m.abilityNameZh} → 需适配 ${m.currentGearZh}" else "• ${m.abilityNameEn} → ${m.currentGearEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = onConfirmRun) {
                    Text(if (isZh) "一键配置" else "Configure Now")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text(if (isZh) "暂不处理" else "Cancel")
                }
            },
        )
    }

    // 2. 实时步骤进度弹窗（不可中途误点关闭，防止半途中断）
    if (progress != null) {
        val progWorld = if (isZh) {
            SmartAbilitySwitchCoordinator.worldLabelZh(progress.isIsekai)
        } else {
            SmartAbilitySwitchCoordinator.worldLabelEn(progress.isIsekai)
        }
        AlertDialog(
            onDismissRequest = { /* 执行中禁止误触关闭 */ },
            title = {
                Text(
                    text = if (isZh) "正在智能配置技能…" else "Configuring Abilities…",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$progWorld · SET ${progress.activeSet} (${progress.stepIndex}/${progress.totalSteps})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    LinearProgressIndicator(
                        progress = { (progress.stepIndex.toFloat() / progress.totalSteps.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = if (isZh) progress.titleZh else progress.titleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    val detail = if (isZh) progress.detailZh else progress.detailEn
                    if (detail.isNotBlank()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {},
        )
    }

    // 3. 完成结果报告弹窗
    if (result != null) {
        val resWorld = if (isZh) {
            SmartAbilitySwitchCoordinator.worldLabelZh(result.isIsekai)
        } else {
            SmartAbilitySwitchCoordinator.worldLabelEn(result.isIsekai)
        }
        AlertDialog(
            onDismissRequest = onDismissResult,
            title = {
                Text(
                    text = if (!result.success) {
                        if (isZh) "智能配置未能完成" else "Configuration Failed"
                    } else {
                        if (isZh) "✅ 智能配置已完成" else "✅ Configuration Complete"
                    },
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "$resWorld · SET ${result.activeSet}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!result.success) {
                        Text(
                            text = result.errorMessage ?: if (isZh) "未知错误" else "Unknown error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        val settingLine = when {
                            result.enabledIndependentSetting ->
                                if (isZh) "• 已开启游戏设置「独立技能配置」" else "• Enabled Per-Set Abilities in settings"
                            result.alreadyIndependentSetting ->
                                if (isZh) "• 游戏设置「独立技能配置」已处于开启状态" else "• Per-Set Abilities was already enabled"
                            else -> null
                        }
                        settingLine?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

                        if (result.migratedCount > 0) {
                            Text(
                                text = if (isZh) {
                                    "• 已迁移 ${result.migratedCount} 个原兼容技能到当前套装"
                                } else {
                                    "• Migrated ${result.migratedCount} compatible abilities"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        if (result.replacedPairs.isNotEmpty()) {
                            Text(
                                text = if (isZh) "• 已替换 ${result.replacedPairs.size} 项已解锁技能：" else "• Replaced ${result.replacedPairs.size} unlocked abilities:",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            result.replacedPairs.forEach { p ->
                                Text(
                                    text = if (isZh) "   ${p.fromZh} → ${p.toZh}" else "   ${p.fromEn} → ${p.toEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0AB844),
                                )
                            }
                        }

                        if (result.skippedNotUnlocked.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (isZh) {
                                            "以下 ${result.skippedNotUnlocked.size} 项因目标分支尚未解锁，已跳过（未消耗技能点）："
                                        } else {
                                            "${result.skippedNotUnlocked.size} slot(s) skipped (target tree not unlocked, 0 AP spent):"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF59E0B),
                                    )
                                    result.skippedNotUnlocked.forEach { sk ->
                                        Text(
                                            text = if (isZh) "• ${sk.abilityZh}（缺少已解锁的${sk.targetCategoryZh}技能）" else "• ${sk.abilityEn} (no unlocked ${sk.targetCategoryEn} ability)",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (result.skippedNotUnlocked.isNotEmpty() || !result.success) {
                    Button(onClick = onGoToAbilities) {
                        Text(if (isZh) "前往技能页" else "Go to Abilities")
                    }
                } else {
                    Button(onClick = onDismissResult) {
                        Text(if (isZh) "完成" else "Done")
                    }
                }
            },
            dismissButton = {
                if (result.skippedNotUnlocked.isNotEmpty() || !result.success) {
                    TextButton(onClick = onDismissResult) {
                        Text(if (isZh) "关闭" else "Close")
                    }
                }
            },
        )
    }
}

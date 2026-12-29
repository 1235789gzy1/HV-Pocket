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

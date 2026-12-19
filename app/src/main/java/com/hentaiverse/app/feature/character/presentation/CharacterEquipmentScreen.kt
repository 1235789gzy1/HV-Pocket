package com.hentaiverse.app.feature.character.presentation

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
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipFilterEmptyState
import com.hentaiverse.app.core.ui.components.EquipmentFilterSortBar
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.components.rememberFilteredEquipment
import com.hentaiverse.app.navigation.Screen
import com.hentaiverse.app.feature.character.data.CandidateEquipItem
import com.hentaiverse.app.feature.character.data.CharacterStatSection
import com.hentaiverse.app.feature.character.data.EquipFilterState
import com.hentaiverse.app.feature.character.data.EquipSlotSelectionPage
import com.hentaiverse.app.feature.character.data.EquipStatDisplayMode
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import com.hentaiverse.app.feature.character.data.EquipmentSlotItem
import com.hentaiverse.app.feature.character.data.EquipmentStatScaler
import com.hentaiverse.app.feature.character.data.ScaledStatDisplay
import com.hentaiverse.app.feature.character.data.StatHighlightTone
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

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    val subTabs = characterSubTabs()
    var showCombatStats by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_character)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.eqa_refresh),
                        )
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
                                val eid = slot.equipId
                                if (eid != null) {
                                    viewModel.cacheInlineDetail(slot.inlineDetail)
                                    navController.navigate(Screen.EquipmentDetail.createRoute(eid, slot.equipKey))
                                } else {
                                    viewModel.openEquipmentDetail(
                                        equipId = slot.equipId,
                                        equipKey = slot.equipKey,
                                        inlineDetail = slot.inlineDetail,
                                    )
                                }
                            }
                        },
                    )
                }

                // Collapsible combat stats summary from #stats_scrollable
                if (page.statSections.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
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
                viewModel.dismissSlotPicker()
                viewModel.cacheInlineDetail(candidate.inlineDetail)
                navController.navigate(Screen.EquipmentDetail.createRoute(candidate.equipId, candidate.equipKey))
            },
            onInspectCurrent = { eqId, eqKey, inline ->
                viewModel.dismissSlotPicker()
                viewModel.cacheInlineDetail(inline)
                if (eqId != null) {
                    navController.navigate(Screen.EquipmentDetail.createRoute(eqId, eqKey))
                } else {
                    viewModel.openEquipmentDetail(eqId, eqKey, inline)
                }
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

    var filterState by remember(picker.slotId) { mutableStateOf(EquipFilterState()) }
    val filteredResult = rememberFilteredEquipment(
        items = swapCandidates,
        filterState = filterState,
        language = language,
        nameSelector = { it.name },
        qualitySelector = { it.quality },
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
private fun EquipmentCompareDialog(
    currentDetail: EquipmentDetail,
    candidateDetail: EquipmentDetail,
    playerLevel: Int?,
    language: String,
    isZh: Boolean,
    onDismiss: () -> Unit,
    onEquipCandidate: () -> Unit,
) {
    var scaleUnassigned by remember(currentDetail.equipId, candidateDetail.equipId) { mutableStateOf(true) }
    val comparison = remember(currentDetail, candidateDetail, playerLevel, scaleUnassigned) {
        com.hentaiverse.app.feature.character.data.EquipmentStatScaler.compareEquipments(
            current = currentDetail,
            candidate = candidateDetail,
            playerLevel = playerLevel,
            scaleUnassigned = scaleUnassigned,
        )
    }
    val hasUnassigned = remember(currentDetail, candidateDetail) {
        com.hentaiverse.app.feature.character.data.EquipmentStatScaler.isUnassignedLevel(currentDetail) ||
            com.hentaiverse.app.feature.character.data.EquipmentStatScaler.isUnassignedLevel(candidateDetail)
    }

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
                .widthIn(max = 760.dp)
                .fillMaxHeight(0.86f),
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
                        text = if (isZh) "装备属性对比" else "Equipment Comparison",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.eqa_close))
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
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                EquipmentStyledName(
                                    rawName = det.name,
                                    quality = det.quality,
                                    language = language,
                                    detail = det,
                                    nameStyle = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    showEnglishSubtitle = false,
                                )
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

                // 无等级装备缩放提示与切换
                if (hasUnassigned && playerLevel != null && playerLevel > 0) {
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

                // 表头
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text("属性", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.35f))
                    Text("当前", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                    Text("待选", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                    Text("差值", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.85f))
                }
                HorizontalDivider()

                // 属性逐行对比列表
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(comparison.rows.size) { idx ->
                        val row = comparison.rows[idx]
                        val deltaColor = when (row.tone) {
                            com.hentaiverse.app.feature.character.data.StatHighlightTone.GOOD -> Color(0xFF4CAF50)
                            com.hentaiverse.app.feature.character.data.StatHighlightTone.LOW -> Color(0xFFEF5350)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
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

                // 底部快捷换装按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isZh) "返回列表" else "Back")
                    }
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

/**
 * Reusable Equipment Detail Bottom Sheet used by both Character Equipment and Armory.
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isZh = HvDictionary.isZh(language)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isLoading && detail == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.eqa_detail_loading))
                }
            } else if (detail == null) {
                Text(
                    text = if (errorMessage == "no_key") {
                        stringResource(R.string.eqa_detail_unavailable)
                    } else {
                        stringResource(R.string.eqa_load_failed, errorMessage.orEmpty())
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                val context = LocalContext.current
                val clipboardManager = LocalClipboardManager.current
                val translatedName = HvDictionary.equipment(detail.name, language)
                val equipUrl = if (detail.equipId != null && !detail.equipKey.isNullOrBlank()) {
                    "https://hentaiverse.org/equip/${detail.equipId}/${detail.equipKey}"
                } else {
                    null
                }
                var copied by remember(equipUrl) { mutableStateOf(false) }
                LaunchedEffect(copied) {
                    if (copied) {
                        delay(2000)
                        copied = false
                    }
                }

                val avgRoll = remember(detail) { EquipmentStatScaler.computeAverageRollPercent(detail) }
                val canMaxPotency = remember(detail) { EquipmentStatScaler.canMaxPotency(detail) }
                val canLv500 = remember(detail) { EquipmentStatScaler.canScaleToLevel500(detail) }
                var displayMode by remember(detail.equipId, detail.name) {
                    mutableStateOf(EquipStatDisplayMode.RAW)
                }
                LaunchedEffect(canMaxPotency, canLv500) {
                    if (displayMode == EquipStatDisplayMode.MAX_POTENCY && !canMaxPotency) {
                        displayMode = EquipStatDisplayMode.RAW
                    } else if (displayMode == EquipStatDisplayMode.LEVEL_500 && !canLv500) {
                        displayMode = EquipStatDisplayMode.RAW
                    }
                }

                Text(
                    text = translatedName.ifBlank { stringResource(R.string.eqa_detail_title) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (detail.quality != EquipmentQuality.UNKNOWN) detail.quality.color else MaterialTheme.colorScheme.onSurface,
                )
                if (isZh && translatedName != detail.name && detail.name.isNotBlank()) {
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Copy / Share URL + Average Roll % badge row
                if (equipUrl != null || avgRoll != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (avgRoll != null) {
                            val avgColor = statToneColor(EquipmentStatScaler.averageRollTone(avgRoll))
                            Surface(
                                color = avgColor.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = stringResource(R.string.eqa_avg_roll, avgRoll),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = avgColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        if (equipUrl != null) {
                            AssistChip(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(equipUrl))
                                    copied = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(if (copied) R.string.eqa_copied else R.string.eqa_copy_url),
                                    )
                                },
                            )
                            val shareChooserTitle = stringResource(R.string.eqa_share_url)
                            AssistChip(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, detail.name)
                                        putExtra(Intent.EXTRA_TEXT, equipUrl)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(stringResource(R.string.eqa_share_url)) },
                            )
                        }
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Header meta chips (Category, Tier/Level, Trade Status)
                val formattedLevelOrTier = remember(detail, displayMode, language) {
                    EquipmentStatScaler.formatLevelOrTier(detail, displayMode, language)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (detail.category.isNotBlank()) {
                        AssistChip(
                            onClick = {},
                            label = { Text(HvDictionary.equipTerm(detail.category, language)) },
                        )
                    }
                    if (formattedLevelOrTier.isNotBlank()) {
                        AssistChip(
                            onClick = {},
                            label = { Text(formattedLevelOrTier) },
                        )
                    }
                    if (detail.tradeStatus.isNotBlank()) {
                        AssistChip(
                            onClick = {},
                            label = { Text(HvDictionary.equipTerm(detail.tradeStatus, language)) },
                        )
                    }
                }

                // Stat Display Mode FilterChip Row
                if (avgRoll != null || canMaxPotency || canLv500) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = displayMode == EquipStatDisplayMode.RAW,
                            onClick = { displayMode = EquipStatDisplayMode.RAW },
                            label = { Text(stringResource(R.string.eqa_mode_raw)) },
                        )
                        FilterChip(
                            selected = displayMode == EquipStatDisplayMode.PERCENTAGE,
                            onClick = { displayMode = EquipStatDisplayMode.PERCENTAGE },
                            enabled = avgRoll != null,
                            label = { Text(stringResource(R.string.eqa_mode_percent)) },
                        )
                        FilterChip(
                            selected = displayMode == EquipStatDisplayMode.MAX_POTENCY,
                            onClick = { displayMode = EquipStatDisplayMode.MAX_POTENCY },
                            enabled = canMaxPotency,
                            label = { Text(stringResource(R.string.eqa_mode_max_potency)) },
                        )
                        FilterChip(
                            selected = displayMode == EquipStatDisplayMode.LEVEL_500,
                            onClick = { displayMode = EquipStatDisplayMode.LEVEL_500 },
                            enabled = canLv500,
                            label = { Text(stringResource(R.string.eqa_mode_lv500)) },
                        )
                    }
                }

                // Condition / Energy / Burden / Interference
                val metaLines = listOfNotNull(
                    detail.condition,
                    detail.energy,
                    detail.burden,
                    detail.interference,
                )
                if (metaLines.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            metaLines.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    pair.forEach { entry ->
                                        Text(
                                            text = translateMetaLine(entry, language),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Highlights (Damage, Strike, Ether Tap, etc.)
                if (detail.highlights.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.eqa_detail_highlights),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    detail.highlights.forEach { line ->
                        val scaled = EquipmentStatScaler.formatHighlight(line, detail, displayMode)
                        val toneColor = statToneColor(scaled.tone)
                        val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = buildAnnotatedString {
                                append("• ")
                                if (displayMode == EquipStatDisplayMode.PERCENTAGE && scaled.deltaText == null && scaled.tone != StatHighlightTone.NEUTRAL) {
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
                }

                // Combat Stats (.ex)
                if (detail.combatStats.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.eqa_detail_combat),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    detail.combatStats.forEach { stat ->
                        val scaled = EquipmentStatScaler.formatStat(stat, detail, displayMode)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ScaledStatValueText(scaled = scaled, mode = displayMode)
                        }
                    }
                }

                // Grouped stats (.ep: Spell Damage, Proficiency, Primary Attributes, Mitigations, Upgrades)
                detail.statGroups.forEach { group ->
                    HorizontalDivider()
                    Text(
                        text = HvDictionary.equipTerm(group.title, language),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    group.entries.forEach { entry ->
                        val scaled = EquipmentStatScaler.formatStat(
                            entry = entry,
                            detail = detail,
                            mode = displayMode,
                            groupTitle = group.title,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(entry.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ScaledStatValueText(scaled = scaled, mode = displayMode)
                        }
                    }
                }

                // Owner / Drop Info
                detail.ownerOrDropInfo?.let { owner ->
                    HorizontalDivider()
                    Text(
                        text = owner,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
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

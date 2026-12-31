package com.hv.pocket.feature.character.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.AbilityDictZh
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.feature.character.data.AbilityCategoryTab
import com.hv.pocket.feature.character.data.AbilityEntry
import com.hv.pocket.feature.character.data.AbilitySlotEntry
import com.hv.pocket.feature.character.data.AbilitySlotType
import com.hv.pocket.feature.character.domain.SmartAbilitySwitchCoordinator

private val SLOT_RED = Color(0xFFC62828)
private val SLOT_GREEN = Color(0xFF2E7D32)
private val SLOT_BLUE = Color(0xFF1565C0)
private val SLOT_PURPLE = Color(0xFF6A1B9A)

private fun slotAccentColor(type: AbilitySlotType): Color = when (type) {
    AbilitySlotType.MAJOR_RED -> SLOT_RED
    AbilitySlotType.SUPPORTIVE_GREEN -> SLOT_GREEN
    AbilitySlotType.SPECIAL_BLUE -> SLOT_BLUE
    AbilitySlotType.SPECIAL_PURPLE -> SLOT_PURPLE
}

/**
 * CHARACTER → 技能 (ss=ab)
 * 忠实还原原版 HV 技能页布局与交互：
 *  1. 顶部三色技能装备槽位行（红槽主技能 / 绿槽辅助技能 / 蓝紫特殊槽）+ 技能点 / 精通点 + 重置全部
 *  2. 16 个官方技能分类横向切换（含二天一流，点击通过真实 &tree=<slug> 切换）
 *  3. 技能列表：同色槽位标记 + 原版风格分段等级进度条 + 升级(AP消耗/等级要求) + 同色装备/卸下 + 单技能重置
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CharacterAbilitiesScreen(navController: NavController) {
    val viewModel: CharacterAbilitiesViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val isLandscape = LocalIsLandscape.current
    val isZh = HvDictionary.isZh(language)

    var slotsExpanded by remember { mutableStateOf(false) }
    var pendingUpgrade by remember { mutableStateOf<AbilityEntry?>(null) }
    var pendingResetAbility by remember { mutableStateOf<AbilityEntry?>(null) }
    var pendingResetAll by remember { mutableStateOf(false) }
    var pendingUnlockSlot by remember { mutableStateOf<AbilitySlotEntry?>(null) }
    var pendingUnlockEquipAbility by remember { mutableStateOf<AbilityEntry?>(null) }
    var pendingUnequipSlot by remember { mutableStateOf<AbilitySlotEntry?>(null) }
    var pendingEquipAbility by remember { mutableStateOf<AbilityEntry?>(null) }

    val page = state.page
    val abilitiesByNameLower = remember(page.abilities) {
        page.abilities.associateBy { it.name.lowercase() }
    }
    val majorSlots = remember(page.slots) { page.slots.filter { it.slotType == AbilitySlotType.MAJOR_RED } }
    val supportiveSlots = remember(page.slots) { page.slots.filter { it.slotType == AbilitySlotType.SUPPORTIVE_GREEN } }
    val specialSlots = remember(page.slots) {
        page.slots.filter { it.slotType == AbilitySlotType.SPECIAL_BLUE || it.slotType == AbilitySlotType.SPECIAL_PURPLE }
    }

    Scaffold { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!page.isLoggedIn) {
                CharacterSharedTopAppBar(navController = navController)
                CharacterSubTabRow(navController, selectedLogicalIndex = 2)
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ── 0. 顶栏与二级标签随列表自然滚出，最终顶部仅保留技能分类筛选栏 ──
                item(key = "top_chrome") {
                    Column(Modifier.fillMaxWidth()) {
                        CharacterSharedTopAppBar(
                            navController = navController,
                            onRefresh = { viewModel.refresh() },
                            isRefreshing = state.isLoading,
                            refreshEnabled = !state.isLoading && !state.isSubmitting,
                        )
                        CharacterSubTabRow(navController, selectedLogicalIndex = 2)
                        state.errorMessage?.let { err ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        stringResource(R.string.sub_network_error, err),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.refresh() }) {
                                        Text(stringResource(R.string.sub_retry))
                                    }
                                }
                            }
                        }
                        state.statusMessage?.let { msg ->
                            val localizedMsg = AbilityDictZh.translateText(msg, language)
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        localizedMsg,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.clearStatus() }) {
                                        Text(stringResource(R.string.sub_close))
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 1. 原版 #ability_top：红/绿/蓝紫技能装备槽位 + 点数 + 重置全部 ──
                item(key = "ability_top_bar") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (majorSlots.isNotEmpty()) {
                                val used = majorSlots.count { !it.isLocked && !it.isEmpty }
                                val open = majorSlots.count { !it.isLocked }
                                SlotBarRow(
                                    title = stringResource(R.string.sub_ab_slot_row_major, used, open),
                                    accent = SLOT_RED,
                                    slots = majorSlots,
                                    expanded = slotsExpanded,
                                    spriteSheets = state.spriteSheets,
                                    abilitiesByNameLower = abilitiesByNameLower,
                                    availableAp = page.abilityPoints,
                                    playerLevel = page.playerLevel,
                                    language = language,
                                    enabled = !state.isSubmitting,
                                    onSlotClick = { s ->
                                        if (s.isLocked) pendingUnlockSlot = s else if (!s.isEmpty) pendingUnequipSlot = s
                                    },
                                    onSlotUpgrade = { ab -> pendingUpgrade = ab },
                                    onSlotUnequip = { s -> pendingUnequipSlot = s },
                                    onSlotMoveOrSwap = { src, dst -> viewModel.moveOrSwapSlot(src, dst) },
                                )
                            }
                            if (supportiveSlots.isNotEmpty()) {
                                val used = supportiveSlots.count { !it.isLocked && !it.isEmpty }
                                val open = supportiveSlots.count { !it.isLocked }
                                SlotBarRow(
                                    title = stringResource(R.string.sub_ab_slot_row_supportive, used, open),
                                    accent = SLOT_GREEN,
                                    slots = supportiveSlots,
                                    expanded = slotsExpanded,
                                    spriteSheets = state.spriteSheets,
                                    abilitiesByNameLower = abilitiesByNameLower,
                                    availableAp = page.abilityPoints,
                                    playerLevel = page.playerLevel,
                                    language = language,
                                    enabled = !state.isSubmitting,
                                    onSlotClick = { s ->
                                        if (s.isLocked) pendingUnlockSlot = s else if (!s.isEmpty) pendingUnequipSlot = s
                                    },
                                    onSlotUpgrade = { ab -> pendingUpgrade = ab },
                                    onSlotUnequip = { s -> pendingUnequipSlot = s },
                                    onSlotMoveOrSwap = { src, dst -> viewModel.moveOrSwapSlot(src, dst) },
                                )
                            }
                            if (specialSlots.isNotEmpty()) {
                                SlotBarRow(
                                    title = stringResource(R.string.sub_ab_slot_row_special),
                                    accent = SLOT_BLUE,
                                    slots = specialSlots,
                                    expanded = slotsExpanded,
                                    spriteSheets = state.spriteSheets,
                                    abilitiesByNameLower = abilitiesByNameLower,
                                    availableAp = page.abilityPoints,
                                    playerLevel = page.playerLevel,
                                    language = language,
                                    enabled = !state.isSubmitting,
                                    onSlotClick = { s ->
                                        if (s.isLocked) pendingUnlockSlot = s else if (!s.isEmpty) pendingUnequipSlot = s
                                    },
                                    onSlotUpgrade = { ab -> pendingUpgrade = ab },
                                    onSlotUnequip = { s -> pendingUnequipSlot = s },
                                    onSlotMoveOrSwap = { src, dst -> viewModel.moveOrSwapSlot(src, dst) },
                                )
                            }
                            if (slotsExpanded) {
                                Text(
                                    text = stringResource(R.string.sub_ab_drag_reorder_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            HorizontalDivider(thickness = 0.5.dp)

                            // AP / MP 数值 + 展开平铺 + RESET ALL 按钮
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.sub_ab_points_header,
                                        page.abilityPoints?.toString() ?: "-",
                                        page.masteryPoints?.toString() ?: "-",
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (page.slots.isNotEmpty()) {
                                        FilledTonalButton(
                                            onClick = { slotsExpanded = !slotsExpanded },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 30.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (slotsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                text = stringResource(
                                                    if (slotsExpanded) R.string.sub_ab_collapse_slots
                                                    else R.string.sub_ab_expand_slots,
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    if (page.canResetAll) {
                                        OutlinedButton(
                                            onClick = { pendingResetAll = true },
                                            enabled = !state.isSubmitting,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                        ) {
                                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.sub_ab_reset_all_btn), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            // 独立技能模式下的常驻「同步到其他套装」入口
                            val syncMeta = state.syncMeta
                            if (syncMeta != null && syncMeta.canSyncOtherSets) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isZh) {
                                            "独立技能已开启 · 当前 SET ${syncMeta.activeSet}"
                                        } else {
                                            "Per-Set Abilities ON · SET ${syncMeta.activeSet}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilledTonalButton(
                                        onClick = { viewModel.openSyncDialogManually() },
                                        enabled = !state.isSubmitting && state.syncProgress == null,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 30.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isZh) "同步到其他套装" else "Sync Other Sets",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 2. 原版 16 个技能分类（#ability_treelist） ──────────────────
                val categoryTabs = page.categories.ifEmpty {
                    AbilityDictZh.orderedCategorySlugs.map { (slug, nameEn) ->
                        AbilityCategoryTab(
                            slug = slug,
                            nameEn = nameEn,
                            url = if (slug == "general") {
                                CharacterAbilitiesViewModel.ABILITIES_URL
                            } else {
                                "${CharacterAbilitiesViewModel.ABILITIES_URL}&tree=$slug"
                            },
                            isSelected = nameEn.equals(page.activeCategoryEn, ignoreCase = true),
                        )
                    }
                }
                stickyHeader(key = "category_bar") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            categoryTabs.forEach { tab ->
                                val selected = tab.isSelected
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectCategory(tab) },
                                    label = { Text(AbilityDictZh.displayCategory(tab.nameEn, language)) },
                                )
                            }
                        }
                    }
                }

                // ── 3. 当前分类技能列表（#ability_treepane） ────────────────────
                if (page.abilities.isEmpty() && !state.isLoading) {
                    item(key = "empty_abilities") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.sub_empty_list),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    adaptiveItems(page.abilities, isLandscape = isLandscape, key = { "ab_${it.id}_${it.name}" }) { ab ->
                        val matchingSlots = page.slots.filter { it.slotType == ab.slotType }
                        AbilityItemCard(
                            ab = ab,
                            spriteSheet = state.spriteSheets[ab.iconSheetUrl],
                            language = language,
                            isZh = isZh,
                            hasFreeMatchingSlot = matchingSlots.isNotEmpty(),
                            availableAp = page.abilityPoints,
                            playerLevel = page.playerLevel,
                            isSubmitting = state.isSubmitting,
                            onUpgradeClick = { pendingUpgrade = ab },
                            onEquipClick = {
                                if (matchingSlots.isNotEmpty()) {
                                    pendingEquipAbility = ab
                                }
                            },
                            onUnequipClick = {
                                val slot = page.slots.firstOrNull { it.slotId == ab.slottedInSlotId }
                                if (slot != null) pendingUnequipSlot = slot
                                else if (!ab.slottedInSlotId.isNullOrBlank()) viewModel.unequipSlot(ab.slottedInSlotId)
                            },
                            onResetClick = { pendingResetAbility = ab },
                        )
                    }
                }

                item(key = "bottom_space") {
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    // 确认升级弹窗
    pendingUpgrade?.let { ab ->
        val displayName = AbilityDictZh.displayName(ab.name, language)
        val details = buildString {
            append(stringResource(R.string.sub_ab_confirm_upgrade, displayName))
            ab.nextApCost?.let { append("\n• ${stringResource(R.string.sub_ab_next_cost_ap, it)}") }
            ab.nextLevelReq?.takeIf { it > 0 }?.let { append("\n• ${stringResource(R.string.sub_ab_next_req_level, it)}") }
        }
        AlertDialog(
            onDismissRequest = { pendingUpgrade = null },
            title = { Text(stringResource(R.string.sub_ab_upgrade)) },
            text = { Text(details) },
            confirmButton = {
                Button(onClick = {
                    viewModel.upgradeAbility(ab.id)
                    pendingUpgrade = null
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingUpgrade = null }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 确认重置单个技能弹窗
    pendingResetAbility?.let { ab ->
        val displayName = AbilityDictZh.displayName(ab.name, language)
        val body = if (ab.resetCost <= 0) {
            stringResource(R.string.sub_ab_confirm_reset_free, displayName)
        } else {
            stringResource(R.string.sub_ab_confirm_reset_cost, displayName, ab.resetCost)
        }
        AlertDialog(
            onDismissRequest = { pendingResetAbility = null },
            title = { Text(stringResource(R.string.sub_ab_reset_btn)) },
            text = { Text(body) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAbility(ab.id)
                        pendingResetAbility = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingResetAbility = null }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 确认重置全部技能弹窗
    if (pendingResetAll) {
        val body = if (page.resetAllCost <= 0) {
            stringResource(R.string.sub_ab_confirm_reset_all_free)
        } else {
            stringResource(R.string.sub_ab_confirm_reset_all_cost, page.resetAllCost)
        }
        AlertDialog(
            onDismissRequest = { pendingResetAll = false },
            title = { Text(stringResource(R.string.sub_ab_reset_all_btn)) },
            text = { Text(body) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAllAbilities()
                        pendingResetAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingResetAll = false }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 确认解锁槽位弹窗（若从「装备技能」入口进入，解锁后自动填入该技能）
    pendingUnlockSlot?.let { slot ->
        val autoEquipAb = pendingUnlockEquipAbility
        val costNote = slot.unlockCostMasteryPoints?.let {
            if (isZh) "\n（消耗 $it 精通点）" else "\n(Costs $it Mastery Points)"
        }.orEmpty()
        val autoEquipNote = autoEquipAb?.let { ab ->
            val abDisplay = AbilityDictZh.displayName(ab.name, language)
            if (isZh) "\n解锁后将自动装备「$abDisplay」" else "\nWill automatically equip \"$abDisplay\" after unlocking"
        }.orEmpty()
        AlertDialog(
            onDismissRequest = {
                pendingUnlockSlot = null
                pendingUnlockEquipAbility = null
            },
            title = { Text(stringResource(R.string.sub_ab_unlock_slot)) },
            text = { Text(stringResource(R.string.sub_ab_confirm_unlock_slot, slot.slotId) + costNote + autoEquipNote) },
            confirmButton = {
                Button(onClick = {
                    if (autoEquipAb != null) {
                        viewModel.unlockAndEquipSlot(slot.slotId, autoEquipAb.id)
                    } else {
                        viewModel.unlockSlot(slot.slotId)
                    }
                    pendingUnlockSlot = null
                    pendingUnlockEquipAbility = null
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingUnlockSlot = null
                    pendingUnlockEquipAbility = null
                }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 确认卸下技能弹窗
    pendingUnequipSlot?.let { slot ->
        val displayName = AbilityDictZh.displayName(slot.name, language)
        AlertDialog(
            onDismissRequest = { pendingUnequipSlot = null },
            title = { Text(stringResource(R.string.sub_ab_unequip_btn)) },
            text = { Text(stringResource(R.string.sub_ab_confirm_unequip, displayName, slot.slotId)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.unequipSlot(slot.slotId)
                    pendingUnequipSlot = null
                }) { Text(stringResource(R.string.sub_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnequipSlot = null }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 同色槽位选择弹窗（支持空闲直接装备、已装备直接替换、未解锁槽位直接解锁）
    pendingEquipAbility?.let { ab ->
        val displayName = AbilityDictZh.displayName(ab.name, language)
        val sameColorSlots = page.slots.filter { it.slotType == ab.slotType }
        val chipAccent = slotAccentColor(ab.slotType)
        val availMp = page.masteryPoints
        AlertDialog(
            onDismissRequest = { pendingEquipAbility = null },
            title = { Text(stringResource(R.string.sub_ab_choose_slot_title, displayName)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sameColorSlots.forEach { slot ->
                        val unlockCost = slot.unlockCostMasteryPoints
                        val canUnlock = slot.isLocked && (unlockCost == null || availMp == null || availMp >= unlockCost)
                        val rowEnabled = !slot.isLocked || canUnlock
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                slot.isLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                slot.isEmpty -> chipAccent.copy(alpha = 0.10f)
                                else -> chipAccent.copy(alpha = 0.16f)
                            },
                            border = BorderStroke(
                                1.dp,
                                chipAccent.copy(alpha = if (slot.isLocked) 0.35f else 0.75f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = rowEnabled) {
                                    if (slot.isLocked) {
                                        pendingUnlockEquipAbility = ab
                                        pendingEquipAbility = null
                                        pendingUnlockSlot = slot
                                    } else {
                                        viewModel.equipAbility(ab.id, slot.slotId)
                                        pendingEquipAbility = null
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "#${slot.slotId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = chipAccent,
                                )
                                when {
                                    slot.isLocked -> {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (canUnlock) chipAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (canUnlock && unlockCost != null) {
                                                stringResource(R.string.sub_ab_slot_locked_cost, unlockCost)
                                            } else if (canUnlock) {
                                                stringResource(R.string.sub_ab_unlock_slot)
                                            } else {
                                                stringResource(R.string.sub_ab_slot_locked_short)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (canUnlock) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (canUnlock) {
                                            Text(
                                                text = stringResource(R.string.sub_ab_unlock_slot),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    slot.isEmpty -> {
                                        Text(
                                            text = stringResource(R.string.sub_inv_slot_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = chipAccent,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = stringResource(R.string.sub_ab_equip_btn),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = chipAccent,
                                        )
                                    }
                                    else -> {
                                        if (slot.iconSheetUrl.isNotBlank()) {
                                            AbilitySpriteIcon(
                                                sheet = state.spriteSheets[slot.iconSheetUrl],
                                                offsetX = slot.iconOffsetX,
                                                size = 22.dp,
                                                accent = chipAccent,
                                            )
                                        }
                                        Text(
                                            text = AbilityDictZh.displayName(slot.name, language),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.sub_ab_slot_replace),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingEquipAbility = null }) { Text(stringResource(R.string.sub_cancel)) }
            },
        )
    }

    // 独立技能模式下的「一键同步通用技能到其他套装」弹窗组（确认/进度/结果）
    CrossSetAbilitySyncDialogs(
        syncMeta = state.syncMeta,
        showPrompt = state.showSyncPrompt,
        reasonAbilityNameEn = state.syncPromptReasonName,
        progress = state.syncProgress,
        result = state.syncResult,
        language = language,
        isZh = isZh,
        onDismissPrompt = { viewModel.dismissSyncPrompt() },
        onConfirmSync = { targets, skipArmor, skipWeapon ->
            viewModel.executeSyncToOtherSets(targets, skipArmor, skipWeapon)
        },
        onDismissResult = { viewModel.dismissSyncResult() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrossSetAbilitySyncDialogs(
    syncMeta: SmartAbilitySwitchCoordinator.CrossSetSyncMeta?,
    showPrompt: Boolean,
    reasonAbilityNameEn: String?,
    progress: SmartAbilitySwitchCoordinator.SmartAbilityProgress?,
    result: SmartAbilitySwitchCoordinator.CrossSetSyncResult?,
    language: String,
    isZh: Boolean,
    onDismissPrompt: () -> Unit,
    onConfirmSync: (targetSets: List<Int>, skipArmor: Boolean, skipWeapon: Boolean) -> Unit,
    onDismissResult: () -> Unit,
) {
    // 1. 同步选项与确认弹窗
    if (showPrompt && syncMeta != null && syncMeta.canSyncOtherSets && progress == null) {
        var selectedTargets by remember(syncMeta) { mutableStateOf(syncMeta.otherSets.toSet()) }
        var skipArmor by remember { mutableStateOf(true) }
        var skipWeapon by remember { mutableStateOf(true) }

        val worldLabel = if (isZh) {
            SmartAbilitySwitchCoordinator.worldLabelZh(syncMeta.isIsekai)
        } else {
            SmartAbilitySwitchCoordinator.worldLabelEn(syncMeta.isIsekai)
        }

        AlertDialog(
            onDismissRequest = onDismissPrompt,
            title = {
                Text(
                    text = if (isZh) "🔄 同步通用技能到其他套装" else "🔄 Sync General Abilities",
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
                                "锁定环境：$worldLabel · 当前来源 SET ${syncMeta.activeSet}"
                            } else {
                                "Locked: $worldLabel · Source SET ${syncMeta.activeSet}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    if (!reasonAbilityNameEn.isNullOrBlank()) {
                        val displayAb = AbilityDictZh.displayName(reasonAbilityNameEn, language)
                        Text(
                            text = if (isZh) {
                                "你刚调整了通用技能「$displayAb」，是否顺手同步到其他装备套装？"
                            } else {
                                "You just updated \"$displayAb\". Sync general abilities to other sets?"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Text(
                            text = if (isZh) {
                                "将当前 SET ${syncMeta.activeSet} 的通用技能同步到所选套装，自动保留目标套装原有的装备精通技能。"
                            } else {
                                "Sync general abilities from SET ${syncMeta.activeSet} to selected sets while preserving their armor/weapon masteries."
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Text(
                        text = if (isZh) "同步目标套装：" else "Target sets:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        syncMeta.otherSets.forEach { setNum ->
                            val selected = setNum in selectedTargets
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTargets = if (selected) selectedTargets - setNum else selectedTargets + setNum
                                },
                                label = { Text("SET $setNum", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { skipArmor = !skipArmor },
                    ) {
                        Checkbox(checked = skipArmor, onCheckedChange = { skipArmor = it })
                        Text(
                            text = if (isZh) "跳过护甲精通技能（保留目标布/轻/重甲技能）" else "Skip armor masteries (Cloth/Light/Heavy)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { skipWeapon = !skipWeapon },
                    ) {
                        Checkbox(checked = skipWeapon, onCheckedChange = { skipWeapon = it })
                        Text(
                            text = if (isZh) "跳过武器精通技能（保留目标武器流派技能）" else "Skip weapon masteries (1H/2H/DW/Niten/Staff)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Text(
                        text = if (isZh) {
                            "🛡️ 全程锁定$worldLabel，同步完毕后自动切回 SET ${syncMeta.activeSet}，绝不消耗技能点。"
                        } else {
                            "🛡️ Locked to $worldLabel, automatically restores SET ${syncMeta.activeSet}, zero AP spent."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmSync(selectedTargets.sorted(), skipArmor, skipWeapon) },
                    enabled = selectedTargets.isNotEmpty(),
                ) {
                    Text(if (isZh) "开始同步" else "Sync Now")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPrompt) {
                    Text(if (isZh) "暂不同步" else "Not Now")
                }
            },
        )
    }

    // 2. 实时同步进度弹窗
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
                    text = if (isZh) "正在同步套装技能…" else "Syncing Ability Sets…",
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

    // 3. 同步结果报告弹窗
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
                    text = if (result.success) {
                        if (isZh) "✅ 套装技能同步完成" else "✅ Ability Sync Complete"
                    } else {
                        if (isZh) "同步未完全完成" else "Sync Incomplete"
                    },
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isZh) "$resWorld · 已切回原套装 SET ${result.sourceSet}" else "$resWorld · Restored SET ${result.sourceSet}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!result.restoredSourceSet) {
                        Text(
                            text = if (isZh) "⚠️ 自动切回 SET ${result.sourceSet} 失败，请到装备页确认当前套装。" else "⚠️ Failed to restore SET ${result.sourceSet}; please check Equipment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    result.errorMessage?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    result.outcomes.forEach { o ->
                        val extraSkip = if (o.skippedNoSpaceCount > 0) {
                            if (isZh) "，槽位不足跳过 ${o.skippedNoSpaceCount} 项" else ", ${o.skippedNoSpaceCount} skipped (full)"
                        } else ""
                        Text(
                            text = if (isZh) {
                                "• SET ${o.targetSet}：写入 ${o.updatedCount} 项、清理 ${o.clearedCount} 项，保留受保护精通 ${o.preservedProtectedCount} 项$extraSkip"
                            } else {
                                "• SET ${o.targetSet}: +${o.updatedCount} synced, -${o.clearedCount} cleared, ${o.preservedProtectedCount} protected kept$extraSkip"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissResult) {
                    Text(if (isZh) "完成" else "Done")
                }
            },
        )
    }
}

/**
 * 裁剪并绘制 HV 原版技能雪碧图中的 34×34 单个图标。
 */
@Composable
private fun AbilitySpriteIcon(
    sheet: ImageBitmap?,
    offsetX: Int,
    size: Dp,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier.size(size),
    ) {
        if (sheet != null && sheet.width > 0 && sheet.height > 0) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.5.dp)
                    .clip(RoundedCornerShape(4.dp)),
            ) {
                val tileSize = minOf(34, sheet.height, sheet.width)
                val safeX = offsetX.coerceIn(0, (sheet.width - tileSize).coerceAtLeast(0))
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(safeX, 0),
                    srcSize = IntSize(tileSize, tileSize),
                    dstSize = IntSize(this.size.width.toInt().coerceAtLeast(1), this.size.height.toInt().coerceAtLeast(1)),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotBarRow(
    title: String,
    accent: Color,
    slots: List<AbilitySlotEntry>,
    expanded: Boolean,
    spriteSheets: Map<String, ImageBitmap>,
    abilitiesByNameLower: Map<String, AbilityEntry>,
    availableAp: Int?,
    playerLevel: Int?,
    language: String,
    enabled: Boolean,
    onSlotClick: (AbilitySlotEntry) -> Unit,
    onSlotUpgrade: (AbilityEntry) -> Unit,
    onSlotUnequip: (AbilitySlotEntry) -> Unit,
    onSlotMoveOrSwap: (AbilitySlotEntry, AbilitySlotEntry) -> Unit,
) {
    val upgradeBlue = Color(0xFF29B6F6)
    val haptic = LocalHapticFeedback.current
    val slotBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingSlotId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetSlotId by remember { mutableStateOf<String?>(null) }
    val currentSlots by rememberUpdatedState(slots)

    val renderChips: @Composable () -> Unit = {
        slots.forEach { slot ->
            val chipAccent = slotAccentColor(slot.slotType)
            val isDraggingThis = draggingSlotId == slot.slotId
            val isHoveredTarget = hoveredTargetSlotId == slot.slotId && draggingSlotId != null && draggingSlotId != slot.slotId
            val matchedAb = if (!slot.isLocked && !slot.isEmpty && slot.name.isNotBlank()) {
                abilitiesByNameLower[slot.name.lowercase()]
            } else null
            val upgradeAbilityId = matchedAb?.id?.takeIf { it.isNotBlank() } ?: slot.equippedAbilityId
            val nextAp = matchedAb?.nextApCost ?: slot.nextApCost
            val nextLv = matchedAb?.nextLevelReq ?: slot.nextLevelReq
            val hasEnoughAp = nextAp == null || availableAp == null || availableAp >= nextAp
            val hasEnoughLevel = nextLv == null || nextLv == 0 || playerLevel == null || playerLevel >= nextLv
            val baseCanUpgrade = if (matchedAb != null) matchedAb.canUpgrade else slot.canUpgrade
            val canUpgradeNow = !slot.isLocked && !slot.isEmpty &&
                baseCanUpgrade &&
                upgradeAbilityId.isNotBlank() &&
                hasEnoughAp && hasEnoughLevel

            val bg = when {
                isHoveredTarget -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                slot.isLocked -> MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                slot.isEmpty -> chipAccent.copy(alpha = 0.06f)
                canUpgradeNow -> upgradeBlue.copy(alpha = 0.18f)
                else -> chipAccent.copy(alpha = 0.16f)
            }
            val borderColor = when {
                isHoveredTarget -> MaterialTheme.colorScheme.primary
                isDraggingThis -> MaterialTheme.colorScheme.tertiary
                canUpgradeNow -> upgradeBlue
                slot.isLocked -> chipAccent.copy(alpha = 0.35f)
                else -> chipAccent.copy(alpha = 0.75f)
            }
            val canDragSlot = expanded && enabled && !slot.isLocked && !slot.isEmpty
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = bg,
                border = BorderStroke(if (canUpgradeNow || isHoveredTarget || isDraggingThis) 1.8.dp else 1.dp, borderColor),
                shadowElevation = if (isDraggingThis) 8.dp else 0.dp,
                modifier = Modifier
                    .zIndex(if (isDraggingThis) 10f else 0f)
                    .graphicsLayer {
                        if (isDraggingThis) {
                            translationX = dragOffset.x
                            translationY = dragOffset.y
                            scaleX = 1.06f
                            scaleY = 1.06f
                            alpha = 0.92f
                        } else if (isHoveredTarget) {
                            scaleX = 1.04f
                            scaleY = 1.04f
                        }
                    }
                    .onGloballyPositioned { coords ->
                        if (!slot.isLocked && draggingSlotId != slot.slotId) {
                            slotBounds[slot.slotId] = coords.boundsInRoot()
                        }
                    }
                    .then(
                        if (canDragSlot) {
                            Modifier.pointerInput(slot.slotId, expanded, enabled) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingSlotId = slot.slotId
                                        dragOffset = Offset.Zero
                                        hoveredTargetSlotId = null
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffset += dragAmount
                                        val origin = slotBounds[slot.slotId]
                                        if (origin != null) {
                                            val pointerInRoot = origin.center + dragOffset
                                            val hit = currentSlots.firstOrNull { candidate ->
                                                !candidate.isLocked &&
                                                    candidate.slotType == slot.slotType &&
                                                    candidate.slotId != slot.slotId &&
                                                    slotBounds[candidate.slotId]?.contains(pointerInRoot) == true
                                            }
                                            hoveredTargetSlotId = hit?.slotId
                                        }
                                    },
                                    onDragEnd = {
                                        val targetId = hoveredTargetSlotId
                                        val src = currentSlots.firstOrNull { it.slotId == slot.slotId }
                                        val dst = targetId?.let { tid -> currentSlots.firstOrNull { it.slotId == tid } }
                                        draggingSlotId = null
                                        dragOffset = Offset.Zero
                                        hoveredTargetSlotId = null
                                        if (src != null && dst != null && src.slotId != dst.slotId) {
                                            onSlotMoveOrSwap(src, dst)
                                        }
                                    },
                                    onDragCancel = {
                                        draggingSlotId = null
                                        dragOffset = Offset.Zero
                                        hoveredTargetSlotId = null
                                    },
                                )
                            }
                        } else Modifier,
                    )
                    .clickable(enabled = enabled && draggingSlotId == null && (slot.isLocked || !slot.isEmpty)) {
                    if (canUpgradeNow) {
                        val targetAb = matchedAb ?: AbilityEntry(
                            id = upgradeAbilityId,
                            name = slot.name,
                            description = slot.description,
                            effectText = slot.effectText,
                            statusText = slot.statusText,
                            group = slot.group,
                            canUpgrade = true,
                            isMaxed = false,
                            slotType = slot.slotType,
                            nextApCost = nextAp,
                            nextLevelReq = nextLv,
                            isSlotted = true,
                            slottedInSlotId = slot.slotId,
                        )
                        onSlotUpgrade(targetAb)
                    } else {
                        onSlotClick(slot)
                    }
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        slot.isLocked -> {
                            Icon(Icons.Default.Lock, null, modifier = Modifier.size(12.dp), tint = chipAccent)
                            val costTxt = slot.unlockCostMasteryPoints?.let { "${it}MP" } ?: ""
                            Text(costTxt, style = MaterialTheme.typography.labelSmall, color = chipAccent)
                        }
                        slot.isEmpty -> {
                            Text(
                                stringResource(R.string.sub_inv_slot_empty),
                                style = MaterialTheme.typography.labelSmall,
                                color = chipAccent.copy(alpha = 0.7f),
                            )
                        }
                        else -> {
                            if (slot.iconSheetUrl.isNotBlank()) {
                                AbilitySpriteIcon(
                                    sheet = spriteSheets[slot.iconSheetUrl],
                                    offsetX = slot.iconOffsetX,
                                    size = 24.dp,
                                    accent = if (canUpgradeNow) upgradeBlue else chipAccent,
                                )
                            }
                            Text(
                                text = AbilityDictZh.displayName(slot.name, language),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (canUpgradeNow) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = upgradeBlue.copy(alpha = 0.25f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = null,
                                            tint = upgradeBlue,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.sub_ab_slot_upgrade_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = upgradeBlue,
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = chipAccent,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable(enabled = enabled) { onSlotUnequip(slot) },
                            )
                        }
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
        if (expanded) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                renderChips()
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                renderChips()
            }
        }
    }
}

@Composable
private fun AbilityItemCard(
    ab: AbilityEntry,
    spriteSheet: ImageBitmap?,
    language: String,
    isZh: Boolean,
    hasFreeMatchingSlot: Boolean,
    availableAp: Int?,
    playerLevel: Int?,
    isSubmitting: Boolean,
    onUpgradeClick: () -> Unit,
    onEquipClick: () -> Unit,
    onUnequipClick: () -> Unit,
    onResetClick: () -> Unit,
) {
    val accent = slotAccentColor(ab.slotType)
    val displayName = AbilityDictZh.displayName(ab.name, language)
    val localizedDesc = AbilityDictZh.translateText(ab.description, language)
    val localizedEffect = AbilityDictZh.translateText(ab.effectText, language)
    val hasEnoughAp = availableAp == null || ab.nextApCost == null || availableAp >= ab.nextApCost
    val hasEnoughLevel = playerLevel == null || ab.nextLevelReq == null || ab.nextLevelReq <= 0 || playerLevel >= ab.nextLevelReq

    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (ab.iconSheetUrl.isNotBlank()) {
                        AbilitySpriteIcon(
                            sheet = spriteSheet,
                            offsetX = ab.iconOffsetX,
                            size = 38.dp,
                            accent = accent,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = 4.dp, height = 28.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent),
                        )
                    }
                    Column {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (isZh && displayName != ab.name) {
                            Text(
                                text = ab.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val (badgeText, badgeBg, badgeFg) = when {
                    ab.isSlotted -> Triple(
                        stringResource(R.string.sub_ab_slotted_badge),
                        accent.copy(alpha = 0.16f),
                        accent,
                    )
                    ab.currentTier > 0 -> Triple(
                        stringResource(R.string.sub_ab_unslotted_warn),
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    else -> Triple(
                        stringResource(R.string.sub_ab_not_acquired),
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            // 原版风格分段等级条（例如 10 格红条 / 7 格绿条）
            if (ab.maxTier > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(ab.maxTier) { idx ->
                        val filled = idx < ab.currentTier
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (filled) accent else accent.copy(alpha = 0.16f),
                                ),
                        )
                    }
                }
            }

            // 等级进度 + AP 消耗 + 角色等级要求
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tierText = if (ab.isMaxed) {
                    stringResource(R.string.sub_ab_maxed)
                } else if (ab.maxTier > 0) {
                    stringResource(R.string.sub_ab_tier_progress, ab.currentTier, ab.maxTier)
                } else {
                    AbilityDictZh.translateText(ab.statusText, language)
                }
                if (tierText.isNotBlank()) {
                    Text(
                        text = tierText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                if (!ab.isMaxed) {
                    ab.nextApCost?.let { ap ->
                        Text(
                            text = stringResource(R.string.sub_ab_next_cost_ap, ap),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasEnoughAp) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                    ab.nextLevelReq?.takeIf { it > 0 }?.let { lv ->
                        Text(
                            text = stringResource(R.string.sub_ab_next_req_level, lv),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasEnoughLevel) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (localizedDesc.isNotBlank()) {
                Text(
                    text = localizedDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (localizedEffect.isNotBlank()) {
                Text(
                    text = localizedEffect,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            // 操作按钮：升级 + 装备/卸下 + 重置
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ab.canUpgrade) {
                    Button(
                        onClick = onUpgradeClick,
                        enabled = !isSubmitting && hasEnoughAp && hasEnoughLevel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        val label = when {
                            !hasEnoughLevel && ab.nextLevelReq != null -> "需 Lv.${ab.nextLevelReq}"
                            ab.nextApCost != null -> "${stringResource(R.string.sub_ab_upgrade)} (${ab.nextApCost} AP)"
                            else -> stringResource(R.string.sub_ab_upgrade)
                        }
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (ab.isSlotted) {
                    OutlinedButton(
                        onClick = onUnequipClick,
                        enabled = !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(stringResource(R.string.sub_ab_unequip_btn), style = MaterialTheme.typography.labelMedium)
                    }
                } else if (ab.currentTier > 0 && ab.id.isNotBlank()) {
                    FilledTonalButton(
                        onClick = onEquipClick,
                        enabled = !isSubmitting && hasFreeMatchingSlot,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (hasFreeMatchingSlot) stringResource(R.string.sub_ab_equip_btn) else stringResource(R.string.sub_ab_no_free_slot),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (ab.canReset) {
                    TextButton(
                        onClick = onResetClick,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(stringResource(R.string.sub_ab_reset_btn), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

package com.hv.pocket.feature.bazaar.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.ui.components.HvSubTabRow
import com.hv.pocket.core.ui.theme.HvColors
import com.hv.pocket.feature.bazaar.data.MonsterGiftBatch
import com.hv.pocket.feature.bazaar.data.MonsterLabParser
import com.hv.pocket.feature.bazaar.data.MonsterLabCatalog
import com.hv.pocket.feature.bazaar.data.MonsterLabPersistedData
import com.hv.pocket.feature.bazaar.data.MonsterSlotInfo
import com.hv.pocket.feature.bazaar.data.ParsedMonsterCreatePage
import com.hv.pocket.navigation.Screen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

internal data class MonsterSlotPage(val currentPage: Int, val totalPages: Int, val slots: List<MonsterSlotInfo>)

internal fun paginateMonsterSlots(
    slots: List<MonsterSlotInfo>,
    requestedPage: Int,
    mode: MonsterDisplayMode,
): MonsterSlotPage {
    val pageSize = BazaarMonsterLabViewModel.PAGE_SIZE
    val totalPages = if (mode == MonsterDisplayMode.ALL) 1 else
        ((slots.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val currentPage = requestedPage.coerceIn(0, totalPages - 1)
    val first = currentPage * pageSize
    val displayed = if (mode == MonsterDisplayMode.ALL) slots else
        slots.subList(first, (first + pageSize).coerceAtMost(slots.size))
    return MonsterSlotPage(currentPage, totalPages, displayed)
}

/**
 * BAZAAR → Monster Lab (ss=ml)
 *
 * Features:
 *  • Reward Summary & Log (start time, total gifts, material breakdown, chronological logs)
 *  • Captures #messagebox_inner daily gift popup when refreshing from HV
 *  • Displays ALL monsters (never hidden), with toggle between "每页 20 条" and "全部显示"
 *  • Retains and displays both Morale (心情) & Hunger (饥饿度) progress bars per monster
 *  • Appends cumulative gift count badge (🎁 N) at the end of each monster row
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BazaarMonsterLabScreen(
    navController: NavController,
    viewModel: BazaarMonsterLabViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()
    val statsRefreshProgress by viewModel.statsRefreshProgress.collectAsStateWithLifecycle()
    val singleDrafts by viewModel.singleDrafts.collectAsStateWithLifecycle()
    val batchDraft by viewModel.batchDraft.collectAsStateWithLifecycle()
    val giftPopupBatches by viewModel.giftPopupBatches.collectAsStateWithLifecycle()
    val priceSnapshot by viewModel.itemPrices.collectAsStateWithLifecycle()
    val prices = priceSnapshot.prices
    val data = state.data

    // 与彩票刷新机制一致：仅在跨过 UTC 00:00（或尚无本地缓存）时自动刷新，避免重复请求；手动刷新按钮仍可随时触发。
    LaunchedEffect(viewModel) {
        viewModel.ensureLoadedForUtcDay()
    }

    val monsterLabListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var showSummaryDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showBatchSheet by remember { mutableStateOf(false) }
    var selectedMonsterForDetail by remember { mutableStateOf<MonsterSlotInfo?>(null) }
    var pendingLabAction by remember { mutableStateOf<String?>(null) }

    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val language = locale.language
    val dateTimeFmt = remember(locale) { SimpleDateFormat("yyyy-MM-dd HH:mm", locale) }
    val firstEmptySlot = remember(data.monsters) { data.monsters.firstOrNull { it.isEmpty } }

    // Filter + Sort monsters
    val sortedMonsters = remember(
        data.monsters,
        state.showEmptySlots,
        state.sortKey,
        state.sortAscending,
        data.monsterGiftTotals,
    ) {
        val base = if (state.showEmptySlots) {
            data.monsters
        } else {
            data.monsters.filter { !it.isEmpty }
        }
        val comparator = Comparator<MonsterSlotInfo> { a, b ->
            // 按属性排序时空槽放在最后；按槽号排序保留真实顺序。
            if (state.sortKey != MonsterSortKey.SLOT && a.isEmpty != b.isEmpty) {
                return@Comparator if (a.isEmpty) 1 else -1
            }
            val cmp = when (state.sortKey) {
                MonsterSortKey.SLOT -> a.slot.compareTo(b.slot)
                MonsterSortKey.GIFTS -> {
                    val ga = data.monsterGiftTotals[a.name.lowercase()] ?: 0
                    val gb = data.monsterGiftTotals[b.name.lowercase()] ?: 0
                    ga.compareTo(gb)
                }
                MonsterSortKey.WINS -> (a.wins ?: -1).compareTo(b.wins ?: -1)
                MonsterSortKey.KILLS -> (a.kills ?: -1).compareTo(b.kills ?: -1)
                MonsterSortKey.MORALE -> a.morale.compareTo(b.morale)
                MonsterSortKey.HUNGER -> a.hunger.compareTo(b.hunger)
                MonsterSortKey.POWER_LEVEL -> a.powerLevel.compareTo(b.powerLevel)
            }
            if (state.sortAscending) cmp else -cmp
        }
        base.sortedWith(comparator)
    }

    val page = remember(sortedMonsters, state.displayMode, state.currentPage) {
        paginateMonsterSlots(sortedMonsters, state.currentPage, state.displayMode)
    }
    val totalPages = page.totalPages
    val safePage = page.currentPage
    val displayedMonsters = page.slots

    // ── Monster Gift Popup Dialog ─────────────────────────────────────────────
    if (giftPopupBatches.isNotEmpty()) {
        val totalMobs = giftPopupBatches.size
        val totalItems = giftPopupBatches.sumOf { it.items.values.sum() }
        val totalEstCredits = remember(giftPopupBatches, prices) {
            giftPopupBatches.sumOf { batch ->
                batch.items.entries.sumOf { (itemName, count) ->
                    val unitPrice = prices[itemName] ?: prices[itemName.lowercase()] ?: 0.0
                    unitPrice * count
                }
            }.roundToLong()
        }
        AlertDialog(
            onDismissRequest = { viewModel.dismissGiftPopup() },
            icon = {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = null,
                    tint = Color(0xFFFFD54F),
                )
            },
            title = { Text(stringResource(R.string.monsterlab_gift_popup_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.monsterlab_gift_popup_subtitle, totalMobs, totalItems),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (totalEstCredits > 0L) {
                        Text(
                            text = stringResource(
                                R.string.monsterlab_gift_popup_est_value,
                                String.format(locale, "%,d", totalEstCredits),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD54F),
                        )
                    }
                    HorizontalDivider()
                    giftPopupBatches.forEach { batch ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = batch.monsterName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                batch.items.forEach { (itemName, count) ->
                                    val displayItem = HvDictionary.item(itemName, language)
                                    val unitPrice = prices[itemName] ?: prices[itemName.lowercase()] ?: 0.0
                                    val estVal = (unitPrice * count).roundToLong()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "$displayItem ×$count",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (estVal > 0L) {
                                            Text(
                                                text = "~${String.format(locale, "%,d", estVal)} C",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                TextButton(onClick = { viewModel.dismissGiftPopup() }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissGiftPopup()
                        showSummaryDialog = true
                    },
                ) {
                    Text(stringResource(R.string.monsterlab_gift_popup_view_summary))
                }
            },
        )
    }

    // ── Summary & Reward Log Dialog ───────────────────────────────────────────
    if (showSummaryDialog) {
        MonsterLabSummaryDialog(
            data = data,
            prices = prices,
            language = language,
            dateTimeFmt = dateTimeFmt,
            locale = locale,
            onRequestReset = { showResetConfirm = true },
            onDismiss = { showSummaryDialog = false },
        )
    }

    // ── Lab Bulk Action Confirmation Dialog (Feed All / Drug All / Unlock Slot) ──
    pendingLabAction?.let { action ->
        val fc = data.feedCost
        val (titleRes, bodyText) = when (action) {
            "feed_all" -> R.string.mlc_feed_all_btn to stringResource(
                R.string.mlc_confirm_feed_all,
                fc?.cuisine ?: 0,
                fc?.chow ?: 0,
            )
            "drug_all" -> R.string.mlc_drug_all_btn to stringResource(
                R.string.mlc_confirm_drug_all,
                fc?.happyPills ?: 0,
            )
            else -> R.string.mlc_unlock_slot_btn to stringResource(
                R.string.mlc_confirm_unlock_slot,
                data.unlockSlotCost ?: 0,
            )
        }
        AlertDialog(
            onDismissRequest = { pendingLabAction = null },
            title = { Text(stringResource(titleRes)) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingLabAction = null
                        when (action) {
                            "feed_all" -> viewModel.feedAllMonsters("food")
                            "drug_all" -> viewModel.feedAllMonsters("drugs")
                            "unlock_slot" -> viewModel.unlockNewSlot()
                        }
                    },
                ) {
                    Text(stringResource(titleRes))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLabAction = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (state.showCreateDialog) {
        CreateMonsterBottomSheet(
            isLoadingPage = state.isLoadingCreatePage,
            createPage = state.createPage,
            isCreating = state.isCreatingMonster,
            error = state.createError,
            language = language,
            onRetry = { viewModel.openCreateMonster(state.createSlotUrl) },
            onSubmit = { name, selectedClass, selectedPatk ->
                viewModel.submitCreateMonster(
                    name = name,
                    selectedClass = selectedClass,
                    selectedPatk = selectedPatk,
                )
            },
            onDismiss = { viewModel.dismissCreateMonster() },
        )
    }

    // 独立怪物详情页（合并礼物信息、喂食、改名与水晶/混沌加点，适配横屏双列；保留列表滚动进度）
    detailState.slot?.let { activeSlot ->
        val activeMonster = remember(activeSlot, data.monsters) {
            data.monsters.firstOrNull { it.slot == activeSlot }
        }
        MonsterDetailFullScreen(
            monster = activeMonster,
            data = data,
            prices = prices,
            state = detailState,
            draft = singleDrafts[activeSlot] ?: SingleUpgradeDraft(),
            presets = data.upgradePresets,
            language = language,
            onFeed = { slot, action -> viewModel.feedMonster(slot, action) },
            onUpdateDraft = { transform -> viewModel.updateSingleDraft(activeSlot, transform) },
            onSavePreset = { name, crystalTargets, chaosTargets ->
                viewModel.saveUpgradePreset(name, crystalTargets, chaosTargets, renameTemplate = null)
            },
            onDeletePreset = { id -> viewModel.deleteUpgradePreset(id) },
            onRetry = { slot -> viewModel.loadMonsterDetail(slot) },
            onRename = { slot, newName -> viewModel.renameSingleMonster(slot, newName) },
            onApplyUpgrades = { slot, crystalTargets, chaosTargets ->
                viewModel.applySingleMonsterUpgrades(slot, crystalTargets, chaosTargets)
            },
            onBack = { viewModel.clearMonsterDetail() },
        )
        return
    }

    if (showBatchSheet) {
        BatchMonsterTemplateFullScreen(
            monsters = data.monsters,
            draft = batchDraft,
            presets = data.upgradePresets,
            progress = batchProgress,
            language = language,
            onUpdateDraft = { transform -> viewModel.updateBatchDraft(transform) },
            onSavePreset = { name, crystalTargets, chaosTargets, renameTemplate ->
                viewModel.saveUpgradePreset(name, crystalTargets, chaosTargets, renameTemplate)
            },
            onDeletePreset = { id -> viewModel.deleteUpgradePreset(id) },
            onRun = { slots, crystalTargets, chaosTargets, enableRename, template, startNum ->
                viewModel.runBatchTemplate(slots, crystalTargets, chaosTargets, enableRename, template, startNum)
            },
            onCancelRun = { viewModel.cancelBatchTemplate() },
            onDismiss = {
                viewModel.clearBatchSummary()
                showBatchSheet = false
            },
        )
        return
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.monsterlab_reset_title)) },
            text = { Text(stringResource(R.string.monsterlab_reset_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetRewardLogs()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.common_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    selectedMonsterForDetail?.let { mob ->
        MonsterDetailDialog(
            monster = mob,
            data = data,
            prices = prices,
            language = language,
            onFeed = { action ->
                viewModel.feedMonster(mob.slot, action)
                selectedMonsterForDetail = null
            },
            onOpenUpgrade = {
                val slot = mob.slot
                selectedMonsterForDetail = null
                viewModel.loadMonsterDetail(slot)
            },
            onDismiss = { selectedMonsterForDetail = null },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_bazaar)) },
                actions = {
                    if (firstEmptySlot != null) {
                        IconButton(
                            onClick = { viewModel.openCreateMonster(firstEmptySlot.createUrl) },
                            enabled = !state.isLoading,
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = stringResource(R.string.mlc_create_monster),
                            )
                        }
                    }
                    IconButton(onClick = { showSummaryDialog = true }) {
                        Icon(Icons.Outlined.Assessment, contentDescription = stringResource(R.string.monsterlab_summary_btn))
                    }
                    IconButton(onClick = { viewModel.fetchMonsterLab() }, enabled = !state.isLoading) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController = navController, selectedIndex = 0)

            LazyColumn(
                state = monsterLabListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ── 1. Reward Log & Summary Card ──────────────────────────────
                item {
                    RewardSummaryHeaderCard(
                        data = data,
                        prices = prices,
                        statusMessage = state.statusMessage,
                        dateTimeFmt = dateTimeFmt,
                        onOpenSummary = { showSummaryDialog = true },
                        onRefresh = { viewModel.fetchMonsterLab() },
                        isLoading = state.isLoading,
                    )
                }

                // ── 2. Lab Actions Summary Card ───────────────────────────────
                item {
                    val fc = data.feedCost
                    val feedCostCredits = remember(fc, prices) {
                        if (fc == null) return@remember 0.0
                        val cuisinePrice = prices["Monster Cuisine"]?.takeIf { it > 0.0 } ?: 0.0
                        val chowPrice = (prices["Monster Chow"] ?: prices["Happy Chow"])?.takeIf { it > 0.0 } ?: 0.0
                        val pillsPrice = prices["Happy Pills"]?.takeIf { it > 0.0 } ?: 0.0
                        fc.cuisine * cuisinePrice + fc.chow * chowPrice + fc.happyPills * pillsPrice
                    }
                    val cuisineNeed = fc?.cuisine ?: 0
                    val chowNeed = fc?.chow ?: 0
                    val pillsNeed = fc?.happyPills ?: 0
                    val cuisineStock = fc?.cuisineStock
                    val chowStock = fc?.chowStock
                    val pillsStock = fc?.happyPillsStock
                    val unlockCost = data.unlockSlotCost
                    val unlockStock = data.unlockSlotStock

                    val cuisineShort = cuisineStock != null && cuisineStock < cuisineNeed
                    val chowShort = chowStock != null && chowStock < chowNeed
                    val pillsShort = pillsStock != null && pillsStock < pillsNeed
                    val unlockShort = unlockCost != null && unlockStock != null && unlockStock < unlockCost
                    val hasMonsters = data.monsters.any { !it.isEmpty }
                    val canFeedAllNow = !state.isLoading && hasMonsters && (cuisineNeed > 0 || chowNeed > 0) && !cuisineShort && !chowShort
                    val canDrugAllNow = !state.isLoading && hasMonsters && pillsNeed > 0 && !pillsShort
                    val canUnlockNow = !state.isLoading && unlockCost != null && (unlockStock == null || unlockStock >= unlockCost)

                    Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.monsterlab_feed_all),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (feedCostCredits > 0.0) {
                                    Text(
                                        text = stringResource(R.string.mlc_est_feed_cost, formatCredits(feedCostCredits)),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            // Need / Stock breakdown for Cuisine, Chow, Happy Pills, Chaos Tokens
                            @Composable
                            fun NeedStockRow(
                                itemNameEn: String,
                                need: Int,
                                stock: Long?,
                                isShort: Boolean,
                            ) {
                                val label = HvDictionary.item(itemNameEn, language)
                                val text = if (stock != null) {
                                    stringResource(
                                        R.string.mlc_req_stock_line,
                                        label,
                                        String.format(locale, "%,d", need),
                                        String.format(locale, "%,d", stock),
                                    )
                                } else {
                                    stringResource(
                                        R.string.mlc_req_only_line,
                                        label,
                                        String.format(locale, "%,d", need),
                                    )
                                }
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isShort) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isShort) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }

                            NeedStockRow("Monster Cuisine", cuisineNeed, cuisineStock, cuisineShort)
                            NeedStockRow("Monster Chow", chowNeed, chowStock, chowShort)
                            NeedStockRow("Happy Pills", pillsNeed, pillsStock, pillsShort)
                            if (unlockCost != null) {
                                NeedStockRow("Chaos Token", unlockCost, unlockStock?.toLong(), unlockShort)
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = { pendingLabAction = "drug_all" },
                                    enabled = canDrugAllNow,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "💊 ${stringResource(R.string.mlc_drug_all_btn)}",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { pendingLabAction = "feed_all" },
                                    enabled = canFeedAllNow,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "🍖 ${stringResource(R.string.mlc_feed_all_btn)}",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                if (unlockCost != null) {
                                    OutlinedButton(
                                        onClick = { pendingLabAction = "unlock_slot" },
                                        enabled = canUnlockNow,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.mlc_unlock_slot_btn),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                                if (firstEmptySlot != null) {
                                    FilledTonalButton(
                                        onClick = { viewModel.openCreateMonster(firstEmptySlot.createUrl) },
                                        enabled = !state.isLoading,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.mlc_create_monster),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                                if (hasMonsters) {
                                    OutlinedButton(
                                        onClick = { showBatchSheet = true },
                                        enabled = !state.isLoading && !statsRefreshProgress.isRunning,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.mlc_batch_btn),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                    if (statsRefreshProgress.isRunning) {
                                        OutlinedButton(
                                            onClick = { viewModel.cancelStatsRefresh() },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.monsterlab_updating_stats_progress,
                                                    statsRefreshProgress.currentIndex,
                                                    statsRefreshProgress.totalCount,
                                                ) + " · " + stringResource(R.string.monsterlab_updating_stats_cancel),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { viewModel.refreshAllMonsterStats() },
                                            enabled = !state.isLoading && !batchProgress.isRunning,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.monsterlab_update_stats_btn),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }
                            }
                            if (statsRefreshProgress.isRunning && statsRefreshProgress.totalCount > 0) {
                                LinearProgressIndicator(
                                    progress = {
                                        (statsRefreshProgress.currentIndex.toFloat() / statsRefreshProgress.totalCount)
                                            .coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }

                // ── 3. List Controls: Sort + 20/page vs All + Empty slots ─────
                item {
                    MonsterListControls(
                        totalCount = sortedMonsters.size,
                        activeCount = data.monsters.count { !it.isEmpty },
                        sortKey = state.sortKey,
                        sortAscending = state.sortAscending,
                        displayMode = state.displayMode,
                        showEmptySlots = state.showEmptySlots,
                        onSortClick = { viewModel.onSortSelected(it) },
                        onDisplayModeChange = { viewModel.setDisplayMode(it) },
                        onToggleEmptySlots = { viewModel.setShowEmptySlots(!state.showEmptySlots) },
                    )
                }

                // ── 4. Pagination bar (top) when in 20/page mode ──────────────
                if (state.displayMode == MonsterDisplayMode.PAGINATED_20 && totalPages > 1) {
                    item {
                        PaginationBar(
                            currentPage = safePage,
                            totalPages = totalPages,
                            onPageChange = { viewModel.setPage(it) },
                        )
                    }
                }

                // ── 5. Monster Rows (ALL monsters accessible, never hidden) ───
                items(
                    items = displayedMonsters,
                    key = { it.slot },
                ) { monster ->
                    val mobKey = monster.name.trim().lowercase()
                    val totalGifts = data.monsterGiftTotals[mobKey] ?: 0
                    val latestGifts = data.latestGainsByMonster[mobKey]?.values?.sum() ?: 0

                    MonsterSlotRow(
                        monster = monster,
                        totalGifts = totalGifts,
                        latestGifts = latestGifts,
                        onClick = {
                            if (monster.isEmpty) {
                                viewModel.openCreateMonster(monster.createUrl)
                            } else {
                                viewModel.loadMonsterDetail(monster.slot)
                            }
                        },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }

                // ── 6. Pagination bar (bottom) when in 20/page mode ───────────
                if (state.displayMode == MonsterDisplayMode.PAGINATED_20 && totalPages > 1) {
                    item {
                        PaginationBar(
                            currentPage = safePage,
                            totalPages = totalPages,
                            onPageChange = { viewModel.setPage(it) },
                        )
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun RewardSummaryHeaderCard(
    data: MonsterLabPersistedData,
    prices: Map<String, Double>,
    statusMessage: MonsterLabStatus?,
    dateTimeFmt: SimpleDateFormat,
    onOpenSummary: () -> Unit,
    onRefresh: () -> Unit,
    isLoading: Boolean,
) {
    val totalGiftsValue = remember(data.totalItemsSummary, prices) {
        calculateItemsValue(data.totalItemsSummary, prices)
    }
    val latestGainsValue = remember(data.latestGainsByMonster, prices) {
        data.latestGainsByMonster.values.sumOf { calculateItemsValue(it, prices) }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Default.CardGiftcard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.monsterlab_reward_stats_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.monsterlab_total_gifts_badge, data.totalGiftsCount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (totalGiftsValue > 0.0) {
                        Text(
                            text = stringResource(R.string.mlc_est_value_credits, formatCredits(totalGiftsValue)),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            Text(
                text = stringResource(
                    R.string.monsterlab_tracking_since,
                    dateTimeFmt.format(Date(data.trackingStartedAtMillis)),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )

            val summary = data.latestPopupSummary
            val summaryDate = data.lastPopupUtcDate
            if (summary != null && summaryDate != null) {
                val baseSummary = stringResource(R.string.monsterlab_popup_summary, summaryDate, summary.monsterCount, summary.giftCount)
                val summaryWithValue = if (latestGainsValue > 0.0) {
                    "$baseSummary · ${stringResource(R.string.mlc_est_value_credits, formatCredits(latestGainsValue))}"
                } else {
                    baseSummary
                }
                Text(
                    text = summaryWithValue,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }

            statusMessage?.let { msg ->
                Text(
                    text = if (msg.number != null) stringResource(msg.resId, msg.number) else stringResource(msg.resId),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenSummary,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.monsterlab_view_summary_log), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.monsterlab_fetch_live), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun MonsterListControls(
    totalCount: Int,
    activeCount: Int,
    sortKey: MonsterSortKey,
    sortAscending: Boolean,
    displayMode: MonsterDisplayMode,
    showEmptySlots: Boolean,
    onSortClick: (MonsterSortKey) -> Unit,
    onDisplayModeChange: (MonsterDisplayMode) -> Unit,
    onToggleEmptySlots: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.monsterlab_monsters_count, activeCount, totalCount),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = displayMode == MonsterDisplayMode.PAGINATED_20,
                    onClick = {
                        onDisplayModeChange(
                            if (displayMode == MonsterDisplayMode.PAGINATED_20) MonsterDisplayMode.ALL
                            else MonsterDisplayMode.PAGINATED_20
                        )
                    },
                    label = {
                        Text(
                            text = if (displayMode == MonsterDisplayMode.PAGINATED_20) {
                                stringResource(R.string.monsterlab_mode_20)
                            } else {
                                stringResource(R.string.monsterlab_mode_all)
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
                FilterChip(
                    selected = showEmptySlots,
                    onClick = onToggleEmptySlots,
                    label = {
                        Text(
                            text = stringResource(R.string.monsterlab_show_empty),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
            }
        }

        // Sort chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val sortOptions = listOf(
                MonsterSortKey.SLOT to stringResource(R.string.monsterlab_sort_slot),
                MonsterSortKey.GIFTS to stringResource(R.string.monsterlab_sort_gifts),
                MonsterSortKey.WINS to stringResource(R.string.monsterlab_sort_wins),
                MonsterSortKey.KILLS to stringResource(R.string.monsterlab_sort_kills),
                MonsterSortKey.MORALE to stringResource(R.string.monsterlab_sort_morale),
                MonsterSortKey.HUNGER to stringResource(R.string.monsterlab_sort_hunger),
                MonsterSortKey.POWER_LEVEL to stringResource(R.string.monsterlab_sort_pl),
            )
            sortOptions.forEach { (key, label) ->
                val selected = sortKey == key
                val arrow = if (selected) (if (sortAscending) " ↑" else " ↓") else ""
                FilterChip(
                    selected = selected,
                    onClick = { onSortClick(key) },
                    label = { Text("$label$arrow", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}

@Composable
private fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    onPageChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { onPageChange(currentPage - 1) },
            enabled = currentPage > 0,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.monsterlab_prev_page), style = MaterialTheme.typography.labelMedium)
        }
        Text(
            text = stringResource(R.string.monsterlab_page_indicator, currentPage + 1, totalPages),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { onPageChange(currentPage + 1) },
            enabled = currentPage < totalPages - 1,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.monsterlab_next_page), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MonsterSlotRow(
    monster: MonsterSlotInfo,
    totalGifts: Int,
    latestGifts: Int,
    onClick: () -> Unit,
) {
    val bgColor = if (latestGifts > 0) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Left: Slot + Name + Level/Class + Morale & Hunger bars
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "#${monster.slot}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (monster.isEmpty) stringResource(R.string.monsterlab_empty_slot) else monster.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (monster.isEmpty) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (monster.isEmpty) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!monster.isEmpty) {
                    val race = MonsterRace.fromName(monster.monsterClass)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = race.emoji,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = stringResource(R.string.monsterlab_level_race, monster.powerLevel, stringResource(race.labelRes)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!monster.isEmpty) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Morale (心情)
                    MonsterGauge(
                        label = stringResource(R.string.monsterlab_morale),
                        value = monster.morale,
                        percent = monster.moralePercent,
                        barColor = gaugeColor(monster.moralePercent, defaultColor = HvColors.MpBar),
                        modifier = Modifier.weight(1f),
                    )
                    // Hunger (饥饿度)
                    MonsterGauge(
                        label = stringResource(R.string.monsterlab_hunger),
                        value = monster.hunger,
                        percent = monster.hungerPercent,
                        barColor = gaugeColor(monster.hungerPercent, defaultColor = HvColors.ExpBar),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Right: Gift count badge for active monsters, or Create Monster action for empty slots
        if (monster.isEmpty) {
            FilledTonalButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.mlc_create_monster),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (totalGifts > 0) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CardGiftcard,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = totalGifts.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                if (latestGifts > 0) {
                    Text(
                        text = "+$latestGifts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                if (monster.wins != null || monster.kills != null) {
                    Text(
                        text = stringResource(
                            R.string.monsterlab_wins_kills_badge,
                            monster.wins ?: 0,
                            monster.kills ?: 0,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonsterGauge(
    label: String,
    value: Int,
    percent: Int,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$percent% ($value)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { (percent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = barColor.copy(alpha = 0.2f),
        )
    }
}

@Composable
private fun gaugeColor(percent: Int, defaultColor: Color): Color = when {
    percent < 30 -> HvColors.HpBar
    percent < 70 -> HvColors.SpBar
    else -> defaultColor
}

private enum class MonsterGiftCategory(val zhLabel: String, val enLabel: String) {
    CRYSTALS("水晶与触媒", "Crystals & Catalysts"),
    POTIONS("饮剂 / 药水 / 秘药", "Draughts, Potions & Elixirs"),
    SCROLLS("卷轴与魔药", "Scrolls & Infusions"),
    CRAFTING("强化材料与口粮", "Crafting & Monster Food"),
    TROPHIES("奖杯 / 令牌 / 收藏", "Trophies, Tokens & Collectibles"),
    OTHER("其他礼物", "Other Gifts"),
    ;

    fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel
}

private fun classifyMonsterGiftItem(rawName: String): MonsterGiftCategory {
    val low = rawName.trim().lowercase(Locale.US)
    return when {
        low.contains("crystal") || low.contains("catalyst") -> MonsterGiftCategory.CRYSTALS
        low.contains("draught") || low.contains("potion") || low.contains("elixir") ||
            low.contains("energy drink") || low.contains("caffeinated") ||
            low.contains("bubble-gum") || low.contains("flower vase") -> MonsterGiftCategory.POTIONS
        low.contains("scroll") || low.contains("infusion") -> MonsterGiftCategory.SCROLLS
        low.contains("trophy") || low.contains("token") || low.contains("figurine") ||
            low.contains("artifact") || low.contains("figure") || low.contains("voucher") ||
            low.contains("gift") || low.contains("stocking") -> MonsterGiftCategory.TROPHIES
        low.contains("monster") || low.contains("happy pill") || low.contains("binding") ||
            low.contains("shard") || low.contains("scrap") || low.contains("fragment") ||
            low.contains("leather") || low.contains("cloth") || low.contains("wood") ||
            low.contains("metal") || low.contains("ore") || low.contains("gem") ||
            low.contains("essence") || low.contains("dust") || low.contains("crystal") -> MonsterGiftCategory.CRAFTING
        else -> MonsterGiftCategory.OTHER
    }
}

@Composable
private fun MonsterLabSummaryDialog(
    data: MonsterLabPersistedData,
    prices: Map<String, Double>,
    language: String,
    dateTimeFmt: SimpleDateFormat,
    locale: Locale,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isZh = HvDictionary.isZh(language)
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val elapsedDays = max(
        0.1,
        (System.currentTimeMillis() - data.trackingStartedAtMillis) / (1000.0 * 60.0 * 60.0 * 24.0),
    )
    var showAllMaterials by remember { mutableStateOf(false) }
    var collapsedCategories by remember { mutableStateOf<Set<MonsterGiftCategory>>(emptySet()) }
    val totalGiftsValue = remember(data.totalItemsSummary, prices) {
        calculateItemsValue(data.totalItemsSummary, prices)
    }

    val itemsToShow = remember(data.totalItemsSummary, showAllMaterials) {
        if (showAllMaterials) {
            val merged = linkedMapOf<String, Int>()
            MonsterLabParser.KNOWN_MATERIALS.forEach { merged[it] = data.totalItemsSummary[it] ?: 0 }
            data.totalItemsSummary.forEach { (k, v) -> if (!merged.containsKey(k)) merged[k] = v }
            merged.entries.toList()
        } else {
            data.totalItemsSummary.entries.sortedByDescending { it.value }
        }
    }

    val groupedGifts = remember(itemsToShow) {
        val buckets = linkedMapOf<MonsterGiftCategory, MutableList<Map.Entry<String, Int>>>()
        MonsterGiftCategory.entries.forEach { buckets[it] = mutableListOf() }
        itemsToShow.forEach { entry ->
            buckets.getValue(classifyMonsterGiftItem(entry.key)).add(entry)
        }
        buckets.filterValues { it.isNotEmpty() }.map { (cat, list) ->
            cat to list.sortedByDescending { it.value }
        }
    }

    val allCollapsed = groupedGifts.isNotEmpty() && groupedGifts.all { it.first in collapsedCategories }

    @Composable
    fun GiftsSectionContent() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.monsterlab_item_totals),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (groupedGifts.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            collapsedCategories = if (allCollapsed) {
                                emptySet()
                            } else {
                                groupedGifts.map { it.first }.toSet()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (allCollapsed) {
                                if (isZh) "展开全部" else "Expand All"
                            } else {
                                if (isZh) "折叠全部" else "Collapse All"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                TextButton(
                    onClick = { showAllMaterials = !showAllMaterials },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        if (showAllMaterials) stringResource(R.string.monsterlab_only_received)
                        else stringResource(R.string.monsterlab_show_all_materials),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        if (groupedGifts.isEmpty()) {
            Text(
                stringResource(R.string.monsterlab_no_logs_yet),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            groupedGifts.forEach { (category, entries) ->
                val isCollapsed = category in collapsedCategories
                val catTotalCount = entries.sumOf { it.value }
                val catTotalValue = entries.sumOf { (name, count) ->
                    if (count > 0) (prices[name]?.takeIf { it > 0.0 } ?: 0.0) * count else 0.0
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    collapsedCategories = if (isCollapsed) {
                                        collapsedCategories - category
                                    } else {
                                        collapsedCategories + category
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = if (isCollapsed) "▶" else "▼",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = category.label(isZh),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "(${entries.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (catTotalValue > 0.0) {
                                    Text(
                                        text = stringResource(R.string.mlc_est_value_credits, formatCredits(catTotalValue)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                Text(
                                    text = "x$catTotalCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (!isCollapsed) {
                            HorizontalDivider(thickness = 0.5.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                entries.forEach { (name, count) ->
                                    val displayName = HvDictionary.item(name, language)
                                    val itemValue = if (count > 0) (prices[name]?.takeIf { it > 0.0 } ?: 0.0) * count else 0.0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (itemValue > 0.0) {
                                                Text(
                                                    text = stringResource(R.string.mlc_est_value_credits, formatCredits(itemValue)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                )
                                            }
                                            Text(
                                                text = "x$count",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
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

    @Composable
    fun LogsSectionContent() {
        Text(
            stringResource(R.string.monsterlab_recent_logs),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (data.rewardLogs.isEmpty()) {
            Text(
                stringResource(R.string.monsterlab_no_logs_yet),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            data.rewardLogs.take(50).forEach { entry ->
                val itemsText = entry.items.entries.joinToString(", ") {
                    "${it.value}x ${HvDictionary.item(it.key, language)}"
                }
                val entryValue = calculateItemsValue(entry.items, prices)
                val headerText = if (entryValue > 0.0) {
                    "${entry.utcDate} · ${entry.monsterName} (${entry.totalCount}) · " +
                        stringResource(R.string.mlc_est_value_credits, formatCredits(entryValue))
                } else {
                    "${entry.utcDate} · ${entry.monsterName} (${entry.totalCount})"
                }
                Column(Modifier.padding(vertical = 3.dp)) {
                    Text(
                        headerText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        itemsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(thickness = 0.5.dp)
            }
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(if (isLandscape) 0.92f else 0.86f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 顶部固定标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.monsterlab_summary_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.common_close))
                    }
                }

                // 顶部固定：周期与收益汇总卡片（不随下方滚动）
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.monsterlab_tracking_since, dateTimeFmt.format(Date(data.trackingStartedAtMillis))),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    stringResource(
                                        R.string.monsterlab_summary_totals,
                                        data.totalGiftsCount,
                                        String.format(locale, "%.1f", elapsedDays),
                                        String.format(locale, "%.1f", data.totalGiftsCount / elapsedDays),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (totalGiftsValue > 0.0) {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.mlc_est_value_credits, formatCredits(totalGiftsValue)),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        text = stringResource(R.string.mlc_est_value_per_day, formatCredits(totalGiftsValue / elapsedDays)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        }
                    } else {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.monsterlab_tracking_since, dateTimeFmt.format(Date(data.trackingStartedAtMillis))),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                stringResource(
                                    R.string.monsterlab_summary_totals,
                                    data.totalGiftsCount,
                                    String.format(locale, "%.1f", elapsedDays),
                                    String.format(locale, "%.1f", data.totalGiftsCount / elapsedDays),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (totalGiftsValue > 0.0) {
                                Text(
                                    text = "${stringResource(R.string.mlc_est_value_credits, formatCredits(totalGiftsValue))} · " +
                                        stringResource(R.string.mlc_est_value_per_day, formatCredits(totalGiftsValue / elapsedDays)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }

                // 中间可滚动主内容区：横屏双列（左分类礼物 / 右收礼日志），竖屏单列
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GiftsSectionContent()
                        }
                        VerticalDivider(thickness = 0.5.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LogsSectionContent()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GiftsSectionContent()
                        Spacer(Modifier.height(4.dp))
                        HorizontalDivider()
                        LogsSectionContent()
                    }
                }

                // 底部固定操作栏
                HorizontalDivider(thickness = 0.5.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onRequestReset,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.monsterlab_reset_btn))
                    }
                    FilledTonalButton(onClick = onDismiss) {
                        Text(stringResource(R.string.common_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonsterDetailDialog(
    monster: MonsterSlotInfo,
    data: MonsterLabPersistedData,
    prices: Map<String, Double>,
    language: String,
    onFeed: (String) -> Unit,
    onOpenUpgrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mobKey = monster.name.trim().lowercase()
    val totalGifts = data.monsterGiftTotals[mobKey] ?: 0
    val itemBreakdown = data.monsterGiftDetails[mobKey].orEmpty()
    val monsterGiftsValue = remember(itemBreakdown, prices) {
        calculateItemsValue(itemBreakdown, prices)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("#${monster.slot} ${monster.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.monsterlab_level_race,
                        monster.powerLevel,
                        stringResource(MonsterRace.fromName(monster.monsterClass).labelRes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "${stringResource(R.string.monsterlab_morale)}: ${monster.moralePercent}% (${monster.morale})  |  " +
                        "${stringResource(R.string.monsterlab_hunger)}: ${monster.hungerPercent}% (${monster.hunger})",
                    style = MaterialTheme.typography.bodySmall,
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.monsterlab_monster_gift_total, totalGifts),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (monsterGiftsValue > 0.0) {
                        Text(
                            text = stringResource(R.string.mlc_est_value_credits, formatCredits(monsterGiftsValue)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                if (itemBreakdown.isEmpty()) {
                    Text(
                        stringResource(R.string.monsterlab_no_logs_yet),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    itemBreakdown.entries.sortedByDescending { it.value }.forEach { (item, count) ->
                        val displayName = HvDictionary.item(item, language)
                        val itemValue = if (count > 0) (prices[item]?.takeIf { it > 0.0 } ?: 0.0) * count else 0.0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(displayName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (itemValue > 0.0) {
                                    Text(
                                        text = stringResource(R.string.mlc_est_value_credits, formatCredits(itemValue)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                Text("x$count", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onFeed("drugs") }, modifier = Modifier.weight(1f)) {
                        Text("💊 ${stringResource(R.string.monsterlab_feed_pills)}", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { onFeed("food") }, modifier = Modifier.weight(1f)) {
                        Text("🍖 ${stringResource(R.string.monsterlab_feed_food)}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(
                    onClick = onOpenUpgrade,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.mlc_upgrade_rename_btn))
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateMonsterBottomSheet(
    isLoadingPage: Boolean,
    createPage: ParsedMonsterCreatePage?,
    isCreating: Boolean,
    error: MonsterCreateError?,
    language: String,
    onRetry: () -> Unit,
    onSubmit: (name: String, selectedClass: String, selectedPatk: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isZh = HvDictionary.isZh(language)
    var monsterName by remember { mutableStateOf("") }
    var selectedClassId by remember(createPage) {
        mutableStateOf(createPage?.classOptions?.firstOrNull()?.id.orEmpty())
    }
    val allowedPatks = remember(selectedClassId) {
        MonsterLabCatalog.allowedPatksFor(selectedClassId)
    }
    var selectedPatk by remember(createPage, selectedClassId) {
        mutableStateOf(allowedPatks.firstOrNull()?.code.orEmpty())
    }
    var validationErrorResId by remember(createPage) { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isCreating) onDismiss() },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.mlc_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            if (isLoadingPage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.mlc_loading_form),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                val resolvedErrorText = when {
                    validationErrorResId != null -> stringResource(validationErrorResId!!)
                    error?.rawMessage != null -> error.rawMessage
                    error?.resId != null && error.number != null -> stringResource(error.resId, error.number)
                    error?.resId != null -> stringResource(error.resId)
                    else -> null
                }

                if (resolvedErrorText != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = resolvedErrorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            if (createPage == null || !createPage.canCreate) {
                                TextButton(onClick = onRetry) {
                                    Text(stringResource(R.string.mlc_retry))
                                }
                            }
                        }
                    }
                }

                if (createPage != null && createPage.canCreate) {
                    // 1. Monster Name field (if present in form) or unlock hint
                    if (createPage.nameFieldName != null) {
                        OutlinedTextField(
                            value = monsterName,
                            onValueChange = {
                                monsterName = it
                                validationErrorResId = null
                            },
                            label = { Text(stringResource(R.string.mlc_name_label)) },
                            placeholder = { Text(stringResource(R.string.mlc_name_placeholder)) },
                            singleLine = true,
                            enabled = !isCreating,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.mlc_name_unlock_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // 2. Monster Class selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.mlc_class_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            createPage.classOptions.forEach { option ->
                                val race = MonsterRace.fromName(option.name)
                                val labelText = if (race != MonsterRace.UNKNOWN) {
                                    "${race.emoji} ${stringResource(race.labelRes)}"
                                } else {
                                    option.name
                                }
                                FilterChip(
                                    selected = selectedClassId == option.id,
                                    onClick = {
                                        if (!isCreating) {
                                            selectedClassId = option.id
                                            validationErrorResId = null
                                        }
                                    },
                                    label = { Text(labelText, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                    }

                    // 2b. Selected Class Introduction & Base Stats (localized)
                    val classProfile = MonsterLabCatalog.classesById[selectedClassId]
                    if (classProfile != null) {
                        val s = classProfile.baseStats
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${classProfile.emoji} ${if (isZh) classProfile.nameZh else classProfile.nameEn} · ${stringResource(R.string.mlc_class_intro_title)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = if (isZh) classProfile.descZh else classProfile.descEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                                Text(
                                    text = "${stringResource(R.string.mlc_base_primary)}: " +
                                        "STR ${s.str} · DEX ${s.dex} · AGI ${s.agi} · END ${s.end} · INT ${s.intStat} · WIS ${s.wis}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${stringResource(R.string.mlc_base_element)}: " +
                                        "🔥${s.fire} ❄️${s.cold} ⚡${s.elec} 🌪️${s.wind} ✨${s.holy} 🌑${s.dark}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${stringResource(R.string.mlc_base_defense)}: " +
                                        "${stringResource(R.string.mlc_patk_crushing)} ${s.crsh} · " +
                                        "${stringResource(R.string.mlc_patk_slashing)} ${s.slsh} · " +
                                        "${stringResource(R.string.mlc_patk_piercing)} ${s.prcg}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 3. Primary Attack selector (dynamically filtered per selected class!)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.mlc_patk_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            allowedPatks.forEach { option ->
                                val patkLabel = localizedPatkLabel(option.code, option.nameEn)
                                FilterChip(
                                    selected = selectedPatk == option.code,
                                    onClick = {
                                        if (!isCreating) {
                                            selectedPatk = option.code
                                            validationErrorResId = null
                                        }
                                    },
                                    label = { Text(patkLabel, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                        MonsterLabCatalog.patkMap[selectedPatk]?.let { patkProfile ->
                            Text(
                                text = if (isZh) patkProfile.descZh else patkProfile.descEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // 4. Cost / Requirement note parsed from page
                    val noteText = createPage.costNote ?: createPage.infoNotes.firstOrNull()
                    if (!noteText.isNullOrBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.mlc_requirements_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = noteText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 5. Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isCreating,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        Button(
                            onClick = {
                                when {
                                    selectedClassId.isBlank() -> {
                                        validationErrorResId = R.string.mlc_error_no_class
                                    }
                                    selectedPatk.isBlank() -> {
                                        validationErrorResId = R.string.mlc_error_no_patk
                                    }
                                    createPage.nameFieldName != null && monsterName.isBlank() -> {
                                        validationErrorResId = R.string.mlc_error_no_name
                                    }
                                    else -> {
                                        validationErrorResId = null
                                        onSubmit(monsterName.trim(), selectedClassId, selectedPatk)
                                    }
                                }
                            },
                            enabled = !isCreating,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isCreating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.mlc_creating_btn))
                            } else {
                                Text(stringResource(R.string.mlc_submit_btn))
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.common_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun localizedPatkLabel(value: String, fallback: String): String = when (value.trim().lowercase()) {
    "crsh", "crushing" -> stringResource(R.string.mlc_patk_crushing)
    "slsh", "slashing" -> stringResource(R.string.mlc_patk_slashing)
    "prcg", "piercing" -> stringResource(R.string.mlc_patk_piercing)
    "fire" -> stringResource(R.string.mlc_patk_fire)
    "cold" -> stringResource(R.string.mlc_patk_cold)
    "elec" -> stringResource(R.string.mlc_patk_elec)
    "wind" -> stringResource(R.string.mlc_patk_wind)
    else -> fallback
}

private fun calculateItemsValue(items: Map<String, Int>, prices: Map<String, Double>): Double =
    items.entries.sumOf { (name, count) ->
        if (count <= 0) 0.0 else (prices[name]?.takeIf { it > 0.0 } ?: 0.0) * count
    }

private fun formatCredits(value: Double): String = when {
    value >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", value / 1_000_000.0)
    value >= 1_000.0 -> String.format(Locale.US, "%.1fk", value / 1_000.0)
    else -> value.roundToLong().toString()
}

@Composable
internal fun BazaarSubTabRow(
    navController: NavController,
    selectedIndex: Int,
) {
    val logicalKeys = listOf(
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MONSTER_LAB,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ITEM_SHOP,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_SHRINE,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MARKET,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ARMORY,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MAIL,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_LOTTERY,
        com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_EXCHANGE,
    )
    // 横屏双列模式下，二级标签卡由 NavHost 侧边栏统一展示，不再占用顶部高度
    if (com.hv.pocket.core.ui.layout.LocalIsLandscape.current) return
    val orderedKeys = com.hv.pocket.core.data.preferences.LocalUiLayoutConfig.current.normalizedBazaarTabs()
    val currentKey = logicalKeys.getOrElse(selectedIndex) { logicalKeys.first() }
    val displaySelected = orderedKeys.indexOf(currentKey).coerceAtLeast(0)
    val bazaarSubTabs = orderedKeys.map { key ->
        when (key) {
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MONSTER_LAB -> stringResource(R.string.bazaar_tab_monsterlab)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ITEM_SHOP -> stringResource(R.string.bazaar_tab_itemshop)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_SHRINE -> stringResource(R.string.bazaar_tab_shrine)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MARKET -> stringResource(R.string.bazaar_tab_market)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ARMORY -> stringResource(R.string.bazaar_tab_armory)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MAIL -> stringResource(R.string.bazaar_tab_mail)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_LOTTERY -> stringResource(R.string.bazaar_tab_lottery)
            com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_EXCHANGE -> stringResource(R.string.bazaar_tab_exchange)
            else -> key
        }
    }
    HvSubTabRow(
        tabs = bazaarSubTabs,
        selectedIndex = displaySelected,
        onTabSelected = { displayIdx ->
            val targetKey = orderedKeys.getOrNull(displayIdx) ?: return@HvSubTabRow
            if (targetKey == currentKey) return@HvSubTabRow
            val route = when (targetKey) {
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MONSTER_LAB -> Screen.BazaarMonsterLab.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ITEM_SHOP -> Screen.BazaarItemShop.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_SHRINE -> Screen.BazaarShrine.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MARKET -> Screen.BazaarMarket.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ARMORY -> Screen.BazaarArmory.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MAIL -> Screen.BazaarMoogleMail.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_LOTTERY -> Screen.BazaarWeaponLottery.route
                com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_EXCHANGE -> Screen.BazaarCurrencyExchange.route
                else -> Screen.BazaarMonsterLab.route
            }
            navController.navigate(route) {
                // 只在大墟市内部弹栈并保留「入口标签页」：
                // 这样 市场 → 军械库 之后按返回会先回到入口标签（市场），再按才回主页。
                // 之前弹到主页会把中间那一层一起弹掉，导致返回直接退出大墟市。
                val firstRoute = when (orderedKeys.firstOrNull()) {
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MONSTER_LAB -> Screen.BazaarMonsterLab.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ITEM_SHOP -> Screen.BazaarItemShop.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_SHRINE -> Screen.BazaarShrine.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MARKET -> Screen.BazaarMarket.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_ARMORY -> Screen.BazaarArmory.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_MAIL -> Screen.BazaarMoogleMail.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_LOTTERY -> Screen.BazaarWeaponLottery.route
                    com.hv.pocket.core.data.preferences.UiLayoutConfig.BAZAAR_EXCHANGE -> Screen.BazaarCurrencyExchange.route
                    else -> Screen.BazaarMonsterLab.route
                }
                popUpTo(firstRoute) { inclusive = false }
                launchSingleTop = true
            }
        },
        scrollable = true,
    )
}

internal enum class MonsterRace(val labelRes: Int, val emoji: String, val legacyLabel: String) {
    ARTHROPOD(R.string.monsterlab_race_arthropod, "🕷️", "节肢动物"),
    AVION(R.string.monsterlab_race_avion, "🐦", "飞禽"),
    BEAST(R.string.monsterlab_race_beast, "🐺", "野兽"),
    CELESTIAL(R.string.monsterlab_race_celestial, "✨", "天人"),
    DAIMON(R.string.monsterlab_race_daimon, "😈", "魔灵"),
    DRAGONKIN(R.string.monsterlab_race_dragonkin, "🐉", "龙类"),
    ELEMENTAL(R.string.monsterlab_race_elemental, "🔥", "元素"),
    GIANT(R.string.monsterlab_race_giant, "🗿", "巨人"),
    HUMANOID(R.string.monsterlab_race_humanoid, "👤", "类人"),
    MECHANOID(R.string.monsterlab_race_mechanoid, "🤖", "机器人"),
    REPTILIAN(R.string.monsterlab_race_reptilian, "🦎", "爬行动物"),
    SPRITE(R.string.monsterlab_race_sprite, "🧚", "妖精"),
    UNDEAD(R.string.monsterlab_race_undead, "💀", "不死族"),
    UNKNOWN(R.string.monsterlab_race_unknown, "❓", ""),
    ;

    companion object {
        fun fromName(rawName: String): MonsterRace {
            val key = rawName.trim()
            return entries.firstOrNull { it.name.equals(key, ignoreCase = true) || it.legacyLabel == key }
                ?: UNKNOWN
        }
    }
}

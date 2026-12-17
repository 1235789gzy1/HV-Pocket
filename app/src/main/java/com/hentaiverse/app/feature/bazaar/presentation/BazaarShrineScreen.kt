package com.hentaiverse.app.feature.bazaar.presentation

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.EquipmentStyledName
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.feature.bazaar.data.SHRINE_EQUIPMENT_QUALITIES
import com.hentaiverse.app.feature.bazaar.data.SHRINE_REWARD_ORDER
import com.hentaiverse.app.feature.bazaar.data.ShrineItemSummary
import com.hentaiverse.app.feature.bazaar.data.ShrineOfferingEntry
import com.hentaiverse.app.feature.bazaar.data.ShrineSessionRecord
import com.hentaiverse.app.feature.bazaar.data.aggregateShrineSummaries
import com.hentaiverse.app.feature.bazaar.data.formatShrineDropRate
import com.hentaiverse.app.feature.bazaar.data.isArtifactOrNonEquipOffering
import com.hentaiverse.app.feature.bazaar.data.isShrineItemHidden
import com.hentaiverse.app.feature.character.data.EquipmentQuality
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PeerlessAccent = Color(0xFFFFB300)
private val LegendaryAccent = Color(0xFFAB47BC)

private fun triggerShrineJackpotVibration(context: Context, tier: ShrineJackpotTier) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        val effect = when (tier) {
            // 无双 (Peerless): 强烈三连渐强庆祝振动
            ShrineJackpotTier.PEERLESS -> VibrationEffect.createWaveform(
                longArrayOf(0L, 120L, 70L, 170L, 70L, 280L),
                intArrayOf(0, 220, 0, 255, 0, 255),
                -1,
            )
            // 传奇 (Legendary): 清脆双脉冲提醒振动
            ShrineJackpotTier.LEGENDARY -> VibrationEffect.createWaveform(
                longArrayOf(0L, 90L, 80L, 150L),
                intArrayOf(0, 180, 0, 220),
                -1,
            )
        }
        vibrator.vibrate(effect)
    }
}

private data class ShrineRewardChoice(
    val rewardType: String,
    val rewardSlot: String,
    val labelZh: String,
    val labelEn: String,
)

private val SHRINE_WEAPON_CHOICES = listOf(
    ShrineRewardChoice("weapon_1handed", "", "单手武器", "1H Weapon"),
    ShrineRewardChoice("weapon_2handed", "", "双手武器", "2H Weapon"),
    ShrineRewardChoice("weapon_staff", "", "法杖", "Staff"),
    ShrineRewardChoice("shield", "", "盾牌", "Shield"),
)

private val SHRINE_ARMOR_SLOTS = listOf(
    Triple("13", "头盔", "Helmet"),
    Triple("11", "胸甲", "Body"),
    Triple("14", "手套", "Hands"),
    Triple("12", "腿甲", "Legs"),
    Triple("15", "鞋子", "Feet"),
)

private val SHRINE_ARMOR_GROUPS = listOf(
    Triple("armor_cloth", "布甲", "Cloth Armor"),
    Triple("armor_light", "轻甲", "Light Armor"),
    Triple("armor_heavy", "重甲", "Heavy Armor"),
)

// ─── The Shrine (ss=ss) ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BazaarShrineScreen(navController: NavController) {
    val viewModel: BazaarShrineViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val isLandscape = LocalIsLandscape.current

    var showHistoryPage by remember { mutableStateOf(false) }
    var activeOfferItemId by remember { mutableStateOf<String?>(null) }
    var selectedRewardType by remember { mutableStateOf("weapon_1handed") }
    var selectedRewardSlot by remember { mutableStateOf("") }
    var countText by remember { mutableStateOf("1") }
    var showFilterRulesDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val shrineListState = rememberLazyListState()

    // Trigger distinct haptic vibration on Peerless / Legendary drops
    var lastHandledJackpotId by remember { mutableStateOf(state.latestJackpot?.id) }
    LaunchedEffect(state.latestJackpot?.id) {
        val evt = state.latestJackpot ?: return@LaunchedEffect
        if (evt.id != lastHandledJackpotId) {
            lastHandledJackpotId = evt.id
            triggerShrineJackpotVibration(context, evt.tier)
        }
    }

    val history = state.historyState
    val summaries = remember(history.sessions) { aggregateShrineSummaries(history.sessions) }
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val hiddenCount = remember(state.page.offerings, history.hiddenItems, history.unhiddenItems) {
        state.page.offerings.count {
            isShrineItemHidden(it.name, history.hiddenItems, history.unhiddenItems)
        }
    }
    val visibleOfferings = remember(state.page.offerings, history.filterEnabled, history.hiddenItems, history.unhiddenItems) {
        if (!history.filterEnabled) {
            state.page.offerings
        } else {
            state.page.offerings.filterNot {
                isShrineItemHidden(it.name, history.hiddenItems, history.unhiddenItems)
            }
        }
    }

    if (showHistoryPage) {
        ShrineHistoryFullScreen(
            summaries = summaries,
            sessions = history.sessions,
            forceNewSessionArmed = state.forceNewSessionNext,
            dateFormat = dateFormat,
            language = language,
            isLandscape = isLandscape,
            onBack = { showHistoryPage = false },
            onStartNewSession = { viewModel.startNewSession() },
            onRequestReset = { showResetConfirm = true },
            onDeleteSession = { viewModel.deleteSession(it) },
        )
        if (showResetConfirm) {
            ShrineResetConfirmDialog(
                onConfirm = {
                    showResetConfirm = false
                    viewModel.resetHistory()
                },
                onDismiss = { showResetConfirm = false },
            )
        }
        return
    }

    val activeOffering = remember(state.page.offerings, activeOfferItemId) {
        activeOfferItemId?.let { id -> state.page.offerings.firstOrNull { it.itemId == id } }
    }
    if (activeOfferItemId != null) {
        ShrineOfferFullScreen(
            item = activeOffering,
            selectedRewardType = selectedRewardType,
            selectedRewardSlot = selectedRewardSlot,
            onSelectReward = { type, slot ->
                selectedRewardType = type
                selectedRewardSlot = slot
            },
            countText = countText,
            onCountTextChange = { countText = it },
            state = state,
            language = language,
            isLandscape = isLandscape,
            onDonate = { item, times, rewardType, rewardSlot ->
                viewModel.donate(
                    itemId = item.itemId,
                    itemName = item.name,
                    times = times,
                    rewardType = rewardType,
                    rewardSlot = rewardSlot,
                )
            },
            onCancelBatch = { viewModel.cancelBatch() },
            onClearRewards = { viewModel.clearRewards() },
            onRetry = { viewModel.refresh() },
            onOpenHistory = { showHistoryPage = true },
            onBack = { activeOfferItemId = null },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_bazaar)) },
                actions = {
                    TextButton(onClick = { showHistoryPage = true }) {
                        Icon(
                            Icons.Default.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.shr_stats_btn))
                    }
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController, selectedIndex = 2)
            if (state.isLoading && !state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            LazyColumn(
                state = shrineListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.errorMessage?.let { err ->
                    item(key = "error") {
                        ShrineErrorBanner(err = err, onRetry = { viewModel.refresh() })
                    }
                }

                item(key = "shrine_header") {
                    ShrineHeaderAndFilterRow(
                        handedInCredits = state.page.handedInCredits,
                        maxPrimaryStatBonus = state.page.maxPrimaryStatBonus,
                        filterEnabled = history.filterEnabled,
                        hiddenCount = hiddenCount,
                        compact = isLandscape,
                        onToggleFilter = { viewModel.toggleFilter(!history.filterEnabled) },
                        onOpenFilterRules = { showFilterRulesDialog = true },
                    )
                }

                if (visibleOfferings.isEmpty() && !state.isLoading) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.sub_empty_list),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    adaptiveItems(visibleOfferings, isLandscape = isLandscape, key = { "${it.itemId}_${it.name}" }) { item ->
                        ShrineOfferingRowCard(
                            item = item,
                            isSubmitting = state.isSubmitting,
                            language = language,
                            onClick = {
                                activeOfferItemId = item.itemId
                                countText = "1"
                            },
                        )
                    }
                }
            }
        }
    }

    if (showFilterRulesDialog) {
        ShrineFilterRulesDialog(
            offerings = state.page.offerings,
            hiddenItems = history.hiddenItems,
            unhiddenItems = history.unhiddenItems,
            language = language,
            onToggleItem = { name, hidden -> viewModel.setItemHidden(name, hidden) },
            onResetDefault = { viewModel.resetHiddenItemsToDefault() },
            onDismiss = { showFilterRulesDialog = false },
        )
    }

    if (showResetConfirm) {
        ShrineResetConfirmDialog(
            onConfirm = {
                showResetConfirm = false
                viewModel.resetHistory()
            },
            onDismiss = { showResetConfirm = false },
        )
    }
}

@Composable
private fun ShrineResetConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shr_stats_reset_confirm_title)) },
        text = { Text(stringResource(R.string.shr_stats_reset_confirm_body)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(R.string.sub_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sub_cancel))
            }
        },
    )
}

@Composable
private fun ShrineErrorBanner(err: String, onRetry: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.sub_network_error, err),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.sub_retry))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrineHeaderAndFilterRow(
    handedInCredits: String,
    maxPrimaryStatBonus: String,
    filterEnabled: Boolean,
    hiddenCount: Int,
    compact: Boolean,
    onToggleFilter: () -> Unit,
    onOpenFilterRules: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (handedInCredits.isNotBlank() || maxPrimaryStatBonus.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (handedInCredits.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.shr_handed_in_progress, handedInCredits),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (maxPrimaryStatBonus.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.shr_artifact_stat_cap, maxPrimaryStatBonus),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = filterEnabled,
                onClick = onToggleFilter,
                label = {
                    Text(
                        stringResource(if (filterEnabled) R.string.shr_filter_on else R.string.shr_filter_off),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                modifier = if (compact) Modifier.height(30.dp) else Modifier,
            )
            AssistChip(
                onClick = onOpenFilterRules,
                label = {
                    Text(
                        stringResource(R.string.shr_filter_rules_btn),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                modifier = if (compact) Modifier.height(30.dp) else Modifier,
            )
            if (filterEnabled && hiddenCount > 0) {
                SuggestionChip(
                    onClick = onOpenFilterRules,
                    label = {
                        Text(
                            stringResource(R.string.shr_filter_hidden_count, hiddenCount),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = if (compact) Modifier.height(30.dp) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun ShrineOfferingRowCard(
    item: ShrineOfferingEntry,
    isSubmitting: Boolean,
    language: String,
    onClick: () -> Unit,
) {
    val translated = HvDictionary.item(item.name, language)
    val isNonEquip = isArtifactOrNonEquipOffering(item.name, item.itemType)
    val maxTimes = item.ownedQuantity / item.requiredQuantity.coerceAtLeast(1L)
    val canDonate = !isSubmitting && maxTimes > 0L

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isSubmitting, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                com.hentaiverse.app.core.ui.components.HvItemLabel(
                    item.name,
                    translated,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (translated != item.name) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (isNonEquip) R.string.shr_tag_non_equip else R.string.shr_tag_equip),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNonEquip) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "· ${stringResource(R.string.sub_shrine_owned, item.ownedQuantity)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canDonate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    )
                    if (item.requiredQuantity > 1L) {
                        Text(
                            "· ${stringResource(R.string.shr_required_per_offer, item.requiredQuantity)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onClick,
                enabled = canDonate,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.sub_shrine_donate_btn))
            }
        }
    }
}

/**
 * 独立的「雪花祭坛献祭」全屏页：
 * - 1:1 还原原版 HV 祭坛部位：武器/盾牌（单手/双手/法杖/盾牌）+ 布甲/轻甲/重甲各 5 部位（头/胸/手/腿/鞋）
 * - 横屏双列：左列平铺部位选择器 + 次数 + 一键献祭；右列实时献祭结果 + 当前批次统计
 * - 竖屏单列：顶部部位选择与献祭控制，下方实时献祭结果
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ShrineOfferFullScreen(
    item: ShrineOfferingEntry?,
    selectedRewardType: String,
    selectedRewardSlot: String,
    onSelectReward: (rewardType: String, rewardSlot: String) -> Unit,
    countText: String,
    onCountTextChange: (String) -> Unit,
    state: BazaarShrineUiState,
    language: String,
    isLandscape: Boolean,
    onDonate: (item: ShrineOfferingEntry, times: Int, rewardType: String, rewardSlot: String) -> Unit,
    onCancelBatch: () -> Unit,
    onClearRewards: () -> Unit,
    onRetry: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = !state.isSubmitting, onBack = onBack)
    val isZh = language.startsWith("zh", ignoreCase = true)
    val titleText = item?.let { HvDictionary.item(it.name, language) } ?: stringResource(R.string.shrine_title)

    val selectorAndDonateBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.errorMessage?.let { err ->
                ShrineErrorBanner(err = err, onRetry = onRetry)
            }

            if (item == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isZh) "该献祭品已全部献祭完毕。" else "This offering has been completely used up.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedButton(onClick = onBack) {
                            Text(if (isZh) "返回列表选择其他献祭品" else "Back to Offerings List")
                        }
                    }
                }
            } else {
                val translatedName = HvDictionary.item(item.name, language)
                val isNonEquip = isArtifactOrNonEquipOffering(item.name, item.itemType)
                val isCollectible = item.itemType.equals("Collectable", ignoreCase = true) ||
                    item.itemType.equals("Collectible", ignoreCase = true) ||
                    item.name.contains("Figurine", ignoreCase = true)
                val maxTimes = (item.ownedQuantity / item.requiredQuantity.coerceAtLeast(1L))
                    .coerceIn(0L, BazaarShrineViewModel.MAX_BATCH_COUNT.toLong())
                    .toInt()
                val parsedCount = (countText.toIntOrNull() ?: 0).coerceIn(0, maxTimes)
                val canSubmit = !state.isSubmitting && parsedCount > 0 && maxTimes > 0

                // 1. Selected Offering Header
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                com.hentaiverse.app.core.ui.components.HvItemLabel(
                                    item.name,
                                    translatedName,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (item.requiredQuantity > 1L) {
                                        "${stringResource(R.string.sub_shrine_owned, item.ownedQuantity)} · ${stringResource(R.string.shr_required_per_offer, item.requiredQuantity)} · ${if (isZh) "可献祭 $maxTimes 次" else "Max $maxTimes"}"
                                    } else {
                                        "${stringResource(R.string.sub_shrine_owned, item.ownedQuantity)} · ${if (isZh) "可献祭 $maxTimes 次" else "Max $maxTimes"}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                color = if (isNonEquip) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = stringResource(if (isNonEquip) R.string.shr_tag_non_equip else R.string.shr_tag_equip),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isNonEquip) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        // 2. Original HV Flat Equipment Slot Selector (only for Trophies / Peerless Voucher)
                        if (!isNonEquip) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 武器与盾牌（4 按钮平铺）
                                Text(
                                    text = if (isZh) "武器与盾牌" else "Weapons & Shield",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SHRINE_WEAPON_CHOICES.forEach { choice ->
                                        val isSelected = selectedRewardType == choice.rewardType && selectedRewardSlot == choice.rewardSlot
                                        ShrineSlotTile(
                                            label = if (isZh) choice.labelZh else choice.labelEn,
                                            selected = isSelected,
                                            enabled = !state.isSubmitting,
                                            onClick = { onSelectReward(choice.rewardType, choice.rewardSlot) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                // 布甲 / 轻甲 / 重甲，每种 5 个具体部位（头/胸/手/腿/鞋）
                                SHRINE_ARMOR_GROUPS.forEach { (armorType, groupZh, groupEn) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (isZh) groupZh else groupEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            SHRINE_ARMOR_SLOTS.forEach { (slotId, slotZh, slotEn) ->
                                                val isSelected = selectedRewardType == armorType && selectedRewardSlot == slotId
                                                ShrineSlotTile(
                                                    label = if (isZh) slotZh else slotEn,
                                                    selected = isSelected,
                                                    enabled = !state.isSubmitting,
                                                    onClick = { onSelectReward(armorType, slotId) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isCollectible) R.string.shr_collectible_hint else R.string.shr_artifact_no_equip_hint,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // 3. Quantity Input + Quick Presets + Donate Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = countText,
                                onValueChange = { raw -> onCountTextChange(raw.filter(Char::isDigit).take(3)) },
                                label = { Text(if (isZh) "次数" else "Qty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !state.isSubmitting && maxTimes > 0,
                                modifier = Modifier.width(84.dp),
                            )
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(1, 5, 10, 50).filter { it <= maxTimes }.forEach { preset ->
                                    FilterChip(
                                        selected = parsedCount == preset,
                                        onClick = { onCountTextChange(preset.toString()) },
                                        enabled = !state.isSubmitting,
                                        label = { Text("×$preset", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(30.dp),
                                    )
                                }
                                if (maxTimes > 1 && maxTimes !in listOf(5, 10, 50)) {
                                    FilterChip(
                                        selected = parsedCount == maxTimes,
                                        onClick = { onCountTextChange(maxTimes.toString()) },
                                        enabled = !state.isSubmitting,
                                        label = { Text(if (isZh) "全($maxTimes)" else "All($maxTimes)", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(30.dp),
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (isNonEquip) {
                                        onDonate(item, parsedCount, "", "")
                                    } else {
                                        onDonate(item, parsedCount, selectedRewardType, selectedRewardSlot)
                                    }
                                },
                                enabled = canSubmit,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(stringResource(R.string.sub_shrine_donate_btn), fontWeight = FontWeight.Bold)
                            }
                        }

                        // 4. Live Batch Progress
                        if (state.isSubmitting && state.batchTotal > 0) {
                            val batchLabel = HvDictionary.item(state.batchItemName, language)
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            stringResource(R.string.shr_batch_progress, batchLabel, state.batchCurrent, state.batchTotal),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = onCancelBatch,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text(stringResource(R.string.shr_batch_cancel), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { state.batchCurrent.toFloat() / state.batchTotal.coerceAtLeast(1) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val resultsBlock: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isZh) "实时献祭结果" else "Live Offering Results",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.rewardLogs.isNotEmpty()) {
                            TextButton(
                                onClick = onClearRewards,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp),
                            ) {
                                Text(if (isZh) "清空" else "Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        TextButton(
                            onClick = onOpenHistory,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(if (isZh) "完整日志 →" else "Full History →", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (state.rewardLogs.isEmpty()) {
                    Text(
                        text = if (isZh) "选择部位并点击「献祭」，结果将实时展示在这里（出无双/传奇会触发不同振动提醒）。" else "Pick a slot and tap Donate. Results appear here in real time (distinct vibration for Peerless/Legendary).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.rewardLogs.take(8).forEachIndexed { idx, log ->
                        val eqName = log.equipmentName?.takeIf { it.isNotBlank() }
                        val eqQuality = eqName?.let { EquipmentQuality.fromName(it) }
                            ?: EquipmentQuality.fromName(log.quality.orEmpty())
                        val isPeerless = eqQuality == EquipmentQuality.PEERLESS
                        val isLegendary = eqQuality == EquipmentQuality.LEGENDARY
                        val hasEquipColor = eqQuality != EquipmentQuality.UNKNOWN
                        val qualityColor = eqQuality.color
                        val extraNote = if (eqName != null) {
                            extractShrineEquipExtraNote(log.rawMessage, eqName, language)
                        } else {
                            HvDictionary.shrineRewardMessage(log.rawMessage, language)
                        }
                        Surface(
                            color = when {
                                isPeerless -> qualityColor.copy(alpha = 0.16f)
                                isLegendary -> qualityColor.copy(alpha = 0.14f)
                                hasEquipColor -> qualityColor.copy(alpha = if (idx == 0) 0.11f else 0.06f)
                                idx == 0 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = when {
                                isPeerless || isLegendary -> BorderStroke(1.4.dp, qualityColor)
                                hasEquipColor -> BorderStroke(0.8.dp, qualityColor.copy(alpha = 0.45f))
                                else -> null
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (isPeerless || isLegendary) {
                                    Text(
                                        text = if (isPeerless) {
                                            if (isZh) "☯ 无双出货！" else "☯ PEERLESS DROP!"
                                        } else {
                                            if (isZh) "✪ 传奇出货！" else "✪ LEGENDARY DROP!"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = qualityColor,
                                    )
                                }
                                if (eqName != null) {
                                    EquipmentStyledName(
                                        rawName = eqName,
                                        quality = eqQuality,
                                        language = language,
                                        nameStyle = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        showEnglishSubtitle = true,
                                    )
                                }
                                if (extraNote.isNotBlank()) {
                                    Text(
                                        text = extraNote,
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
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 46.dp,
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isSubmitting) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isZh) "返回" else "Back",
                        )
                    }
                },
                title = {
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    TextButton(onClick = onOpenHistory, enabled = !state.isSubmitting) {
                        Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.shr_stats_btn))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ip),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    selectorAndDonateBlock()
                    Spacer(Modifier.height(12.dp))
                }
                VerticalDivider()
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    resultsBlock()
                    Spacer(Modifier.height(12.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ip)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                selectorAndDonateBlock()
                resultsBlock()
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ShrineSlotTile(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        border = if (selected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 独立的「献祭统计与日志」全屏页面（汇总统计 + 分次记录），支持横屏双列与预测性返回
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShrineHistoryFullScreen(
    summaries: List<ShrineItemSummary>,
    sessions: List<ShrineSessionRecord>,
    forceNewSessionArmed: Boolean,
    dateFormat: SimpleDateFormat,
    language: String,
    isLandscape: Boolean,
    onBack: () -> Unit,
    onStartNewSession: () -> Unit,
    onRequestReset: () -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var historyTab by remember { mutableIntStateOf(0) } // 0=汇总统计, 1=分次记录

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (language.startsWith("zh", ignoreCase = true)) "返回" else "Back",
                        )
                    }
                },
                title = { Text(stringResource(R.string.shr_stats_title)) },
                actions = {
                    if (summaries.isNotEmpty() || sessions.isNotEmpty()) {
                        TextButton(
                            onClick = onRequestReset,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            TabRow(selectedTabIndex = historyTab) {
                Tab(
                    selected = historyTab == 0,
                    onClick = { historyTab = 0 },
                    text = { Text(stringResource(R.string.shr_tab_summary)) },
                )
                Tab(
                    selected = historyTab == 1,
                    onClick = { historyTab = 1 },
                    text = { Text(stringResource(R.string.shr_tab_sessions)) },
                )
            }
            when (historyTab) {
                0 -> ShrineSummaryTab(
                    summaries = summaries,
                    language = language,
                    isLandscape = isLandscape,
                    onRequestReset = onRequestReset,
                )
                else -> ShrineSessionsTab(
                    sessions = sessions,
                    forceNewSessionArmed = forceNewSessionArmed,
                    dateFormat = dateFormat,
                    language = language,
                    isLandscape = isLandscape,
                    onStartNewSession = onStartNewSession,
                    onRequestReset = onRequestReset,
                    onDeleteSession = onDeleteSession,
                )
            }
        }
    }
}

@Composable
private fun ShrineFilterRulesDialog(
    offerings: List<ShrineOfferingEntry>,
    hiddenItems: Set<String>,
    unhiddenItems: Set<String>,
    language: String,
    onToggleItem: (name: String, hidden: Boolean) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val distinctNames = remember(offerings) {
        offerings.map { it.name }.distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shr_filter_rules_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.shr_filter_rules_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                if (distinctNames.isEmpty()) {
                    Text(
                        stringResource(R.string.sub_empty_list),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(distinctNames, key = { it }) { name ->
                            val isHidden = isShrineItemHidden(name, hiddenItems, unhiddenItems)
                            val translated = HvDictionary.item(name, language)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleItem(name, !isHidden) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isHidden,
                                    onCheckedChange = { checked -> onToggleItem(name, checked) },
                                )
                                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                                    Text(translated, style = MaterialTheme.typography.bodyMedium)
                                    if (translated != name) {
                                        Text(
                                            name,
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
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sub_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onResetDefault) {
                Text(stringResource(R.string.shr_filter_reset_default))
            }
        },
    )
}

@Composable
private fun ShrineSummaryTab(
    summaries: List<ShrineItemSummary>,
    language: String,
    isLandscape: Boolean = false,
    onRequestReset: () -> Unit,
) {
    val totalOffered = remember(summaries) { summaries.sumOf { it.totalOffered } }
    val totalPeerless = remember(summaries) { summaries.sumOf { it.equipmentByQuality["Peerless"] ?: 0 } }
    val totalLegendary = remember(summaries) { summaries.sumOf { it.equipmentByQuality["Legendary"] ?: 0 } }
    val totalEquipOfferings = remember(summaries) {
        summaries.filter { it.equipmentByQuality.isNotEmpty() }.sumOf { it.totalOffered }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "summary_overview") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.shr_stats_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (summaries.isNotEmpty()) {
                            TextButton(
                                onClick = onRequestReset,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_total_offered),
                            value = totalOffered.toString(),
                            subValue = null,
                            modifier = Modifier.weight(1f),
                        )
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_peerless_total),
                            value = totalPeerless.toString(),
                            subValue = if (totalEquipOfferings > 0) formatShrineDropRate(totalPeerless, totalEquipOfferings) else null,
                            modifier = Modifier.weight(1f),
                        )
                        ShrineSummaryMetricBox(
                            label = stringResource(R.string.shr_summary_legendary_total),
                            value = totalLegendary.toString(),
                            subValue = if (totalEquipOfferings > 0) formatShrineDropRate(totalLegendary, totalEquipOfferings) else null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (summaries.isEmpty()) {
            item(key = "summary_empty") {
                Text(
                    stringResource(R.string.shr_stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            adaptiveItems(summaries, isLandscape = isLandscape, key = { it.itemName }) { summary ->
                ShrineSummaryTableCard(summary = summary, language = language)
            }
        }
    }
}

@Composable
private fun ShrineSummaryMetricBox(
    label: String,
    value: String,
    subValue: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subValue != null) {
                Text(subValue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * 对齐 HV Utils `_ss.log`：按献祭物品汇总的「奖励 / 数量 / 概率」统计表格卡片。
 */
@Composable
private fun ShrineSummaryTableCard(
    summary: ShrineItemSummary,
    language: String,
) {
    val translatedItem = HvDictionary.item(summary.itemName, language)
    val isZh = language.startsWith("zh", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    translatedItem,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.shr_summary_item_subtitle, summary.totalOffered, summary.sessionCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 表头：奖励 / 数量 / 概率
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.shr_summary_col_reward),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.8f),
                )
                Text(
                    stringResource(R.string.shr_summary_col_count),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.6f),
                )
                Text(
                    stringResource(R.string.shr_summary_col_rate),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.7f),
                )
            }
            HorizontalDivider()

            // 装备品质行（按 Peerless -> Crude 顺序）
            SHRINE_EQUIPMENT_QUALITIES.forEach { quality ->
                val count = summary.equipmentByQuality[quality] ?: return@forEach
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, summary.totalOffered)
                val isHighTier = quality == "Peerless" || quality == "Legendary"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatQualityLabel(quality, isZh),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                        color = if (isHighTier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1.8f),
                    )
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(0.6f),
                    )
                    Text(
                        rate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Medium,
                        color = if (isHighTier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            // 材料/货币/加成行（按 HV Utils 顺序）
            val orderedRewards = summary.rewards.entries.sortedWith(
                compareBy<Map.Entry<String, Int>> { entry ->
                    val idx = SHRINE_REWARD_ORDER.indexOf(entry.key)
                    if (idx >= 0) idx else Int.MAX_VALUE
                }.thenByDescending { it.value },
            )
            orderedRewards.forEach { (rewardKey, count) ->
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, summary.totalOffered)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatRewardLabel(rewardKey, language),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1.8f),
                    )
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(0.6f),
                    )
                    Text(
                        rate,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            // 高价值装备名展示（Peerless / Legendary / Magnificent / Exquisite）
            if (summary.notableEquipments.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.shr_summary_notable_equips),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    summary.notableEquipments.take(12).forEach { eqName ->
                        EquipmentStyledName(
                            rawName = eqName,
                            quality = EquipmentQuality.fromName(eqName),
                            language = language,
                            nameStyle = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShrineSessionsTab(
    sessions: List<ShrineSessionRecord>,
    forceNewSessionArmed: Boolean,
    dateFormat: SimpleDateFormat,
    language: String,
    isLandscape: Boolean = false,
    onStartNewSession: () -> Unit,
    onRequestReset: () -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "sessions_controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onStartNewSession,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.shr_stats_new_batch), style = MaterialTheme.typography.labelMedium)
                }
                if (sessions.isNotEmpty()) {
                    TextButton(
                        onClick = onRequestReset,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.shr_stats_reset), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (forceNewSessionArmed) {
            item(key = "new_batch_armed") {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.shr_stats_new_batch_armed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (sessions.isEmpty()) {
            item(key = "sessions_empty") {
                Text(
                    stringResource(R.string.shr_stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            adaptiveItems(sessions, isLandscape = isLandscape, key = { it.id }) { session ->
                ShrineSessionCard(
                    session = session,
                    formattedTime = dateFormat.format(Date(session.startedAtMillis)),
                    language = language,
                    onDelete = { onDeleteSession(session.id) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrineSessionStatsBody(
    offeredCount: Int,
    equipmentByQuality: Map<String, Int>,
    rewards: Map<String, Int>,
    notableEquipments: List<String>,
    language: String,
) {
    val isZh = language.startsWith("zh", ignoreCase = true)

    // Equipment Quality Summary
    if (equipmentByQuality.isNotEmpty()) {
        Text(
            stringResource(R.string.shr_stats_equip_section),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SHRINE_EQUIPMENT_QUALITIES.forEach { quality ->
                val count = equipmentByQuality[quality] ?: return@forEach
                if (count <= 0) return@forEach
                val rate = formatShrineDropRate(count, offeredCount)
                val label = formatQualityLabel(quality, isZh)
                val isHighTier = quality == "Peerless" || quality == "Legendary"
                Surface(
                    color = if (isHighTier) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = "$label $count · $rate",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isHighTier) FontWeight.Bold else FontWeight.Normal,
                        color = if (isHighTier) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    // Notable Equipment Names
    if (notableEquipments.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            notableEquipments.forEach { eqName ->
                EquipmentStyledName(
                    rawName = eqName,
                    quality = EquipmentQuality.fromName(eqName),
                    language = language,
                    nameStyle = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                )
            }
        }
    }

    // Material / Currency / Bonus Rewards
    if (rewards.isNotEmpty()) {
        Text(
            stringResource(R.string.shr_stats_reward_section),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            rewards.entries
                .sortedByDescending { it.value }
                .forEach { (rewardKey, count) ->
                    val rate = formatShrineDropRate(count, offeredCount)
                    val rewardLabel = formatRewardLabel(rewardKey, language)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            rewardLabel,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "$count · $rate",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
        }
    }
}

@Composable
private fun ShrineSessionCard(
    session: ShrineSessionRecord,
    formattedTime: String,
    language: String,
    onDelete: () -> Unit,
) {
    val translatedItem = HvDictionary.item(session.itemName, language)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            translatedItem,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                stringResource(R.string.shr_stats_offered_count, session.offeredCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.shr_stats_delete_session),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ShrineSessionStatsBody(
                offeredCount = session.offeredCount,
                equipmentByQuality = session.equipmentByQuality,
                rewards = session.rewards,
                notableEquipments = session.notableEquipments.take(10),
                language = language,
            )
        }
    }
}

/** 提取装备献祭响应中的附加说明（如自动出售/自动分解），剔除与 EquipmentStyledName 重复的标题与英文装备名行。 */
private fun extractShrineEquipExtraNote(
    rawMessage: String,
    equipmentName: String,
    language: String,
): String {
    val eqTrimmed = equipmentName.trim()
    val filtered = rawMessage.lines()
        .map { it.trim() }
        .filter { line ->
            line.isNotEmpty() &&
                !line.equals(eqTrimmed, ignoreCase = true) &&
                !line.startsWith("Snowflake has blessed you with an item", ignoreCase = true) &&
                !line.startsWith("Hit Space Bar", ignoreCase = true)
        }
        .joinToString("\n")
    if (filtered.isBlank()) return ""
    return HvDictionary.shrineRewardMessage(filtered, language)
}

private fun formatQualityLabel(quality: String, isZh: Boolean): String = when (quality) {
    "Peerless" -> if (isZh) "☯无双(P装)" else "☯ Peerless"
    "Legendary" -> if (isZh) "✪传奇(L装)" else "✪ Legendary"
    "Magnificent" -> if (isZh) "✧史诗" else "✧ Magnificent"
    "Exquisite" -> if (isZh) "✦精良" else "✦ Exquisite"
    "Superior" -> if (isZh) "★优秀" else "★ Superior"
    "Average" -> if (isZh) "普通" else "Average"
    "Fair" -> if (isZh) "尚可" else "Fair"
    "Crude" -> if (isZh) "粗糙" else "Crude"
    else -> quality
}

private fun formatRewardLabel(rewardKey: String, language: String): String {
    val isZh = language.startsWith("zh", ignoreCase = true)
    if (!isZh) return rewardKey
    return when (rewardKey) {
        "Primary Attributes Bonuses" -> "主属性加成 (+1)"
        "5000x Crystals" -> "5000× 水晶"
        "3000x Crystals" -> "3000× 水晶"
        "1000x Crystals" -> "1000× 水晶"
        "3x High-Grade Materials" -> "3× 高级材料"
        "2x High-Grade Materials" -> "2× 高级材料"
        "1x High-Grade Materials" -> "1× 高级材料"
        "High-Grade Materials" -> "高级材料"
        "Bindings" -> "魔石/绑定物"
        "Charm Pouch" -> "护符袋"
        "Charms" -> "护符"
        "2 Hath" -> "2 哈斯 (Hath)"
        "1 Hath" -> "1 哈斯 (Hath)"
        "3x Last Elixir" -> "3× 最终圣药"
        else -> HvDictionary.item(rewardKey, language)
    }
}

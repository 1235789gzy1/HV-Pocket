package com.hentaiverse.app.feature.bazaar.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.feature.bazaar.data.MonsterBatchProgress
import com.hentaiverse.app.feature.bazaar.data.MonsterLabCatalog
import com.hentaiverse.app.feature.bazaar.data.MonsterLabPersistedData
import com.hentaiverse.app.feature.bazaar.data.MonsterSlotInfo
import com.hentaiverse.app.feature.bazaar.data.MonsterUpgradeCalculator
import com.hentaiverse.app.feature.bazaar.data.MonsterUpgradePreset
import java.text.NumberFormat
import java.util.Locale

/**
 * 独立怪物详情页：合并展示怪物状态与喂食、改名、累计礼物明细与估值、水晶/混沌令牌加点及预设。
 * - 横屏：左右双列（左列=状态/喂食/改名/礼物明细，右列=预设/水晶&混沌加点/应用栏）
 * - 竖屏：3 标签页（概览与礼物 / 水晶加点 / 混沌加点）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonsterDetailFullScreen(
    monster: MonsterSlotInfo?,
    data: MonsterLabPersistedData,
    prices: Map<String, Double>,
    state: MonsterDetailUiState,
    draft: SingleUpgradeDraft,
    presets: List<MonsterUpgradePreset>,
    language: String,
    onFeed: (slot: Int, action: String) -> Unit,
    onUpdateDraft: ((SingleUpgradeDraft) -> SingleUpgradeDraft) -> Unit,
    onSavePreset: (name: String, crystalTargets: Map<String, Int>, chaosTargets: Map<String, Int>) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRetry: (Int) -> Unit,
    onRename: (Int, String) -> Unit,
    onApplyUpgrades: (Int, Map<String, Int>, Map<String, Int>) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = !state.isSubmitting) { onBack() }

    val isZh = HvDictionary.isZh(language)
    val isLandscape = LocalIsLandscape.current
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val page = state.page
    val activeSlot = page?.slot ?: monster?.slot ?: state.slot ?: 0
    val displayName = page?.name?.ifBlank { monster?.name } ?: monster?.name ?: "Unnamed"
    val displayPl = page?.powerLevel ?: monster?.powerLevel ?: 0
    val displayClass = page?.monsterClass?.ifBlank { monster?.monsterClass } ?: monster?.monsterClass.orEmpty()

    var portraitTab by remember { mutableIntStateOf(0) } // 0=概览与礼物, 1=水晶加点, 2=混沌加点
    var landscapeUpgradeTab by remember { mutableIntStateOf(0) } // 0=水晶加点, 1=混沌加点
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val renameText = draft.renameText ?: page?.name ?: monster?.name.orEmpty()

    val mobKey = displayName.trim().lowercase()
    val totalGifts = data.monsterGiftTotals[mobKey] ?: 0
    val itemBreakdown = data.monsterGiftDetails[mobKey].orEmpty()
    val monsterGiftsValue = remember(itemBreakdown, prices) {
        itemBreakdown.entries.sumOf { (item, count) ->
            if (count <= 0) 0.0 else (prices[item]?.takeIf { it > 0.0 } ?: 0.0) * count
        }
    }

    if (showSavePresetDialog && page != null) {
        val currentCrystalPlan = page.crystalStats.associate { stat ->
            stat.query to maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
        }
        val currentChaosPlan = page.chaosPerks.associate { perk ->
            perk.query to maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
        }
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { presetName ->
                onSavePreset(presetName, currentCrystalPlan, currentChaosPlan)
                showSavePresetDialog = false
            },
        )
    }

    // ── 概览、喂食、改名与礼物信息区 ─────────────────────────────────────────────
    val overviewAndGiftsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 1. 基本属性 + 士气/饱食度 + 快捷喂食
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#$activeSlot  $displayName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "PL $displayPl",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (displayClass.isNotBlank()) {
                        Text(
                            text = stringResource(
                                R.string.monsterlab_level_race,
                                displayPl,
                                stringResource(MonsterRace.fromName(displayClass).labelRes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val displayWins = page?.wins ?: monster?.wins
                    val displayKills = page?.kills ?: monster?.kills
                    val displayGiftMod = page?.giftChanceModifier ?: monster?.giftChanceModifier
                    if (displayWins != null || displayKills != null || !displayGiftMod.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (displayWins != null || displayKills != null) {
                                Text(
                                    text = stringResource(
                                        R.string.monsterlab_detail_combat_stats,
                                        displayWins ?: 0,
                                        displayKills ?: 0,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (!displayGiftMod.isNullOrBlank()) {
                                Text(
                                    text = stringResource(R.string.monsterlab_detail_gift_mod, displayGiftMod),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }

                    val liveMorale = page?.morale ?: monster?.morale
                    val liveMoralePct = page?.moralePercent ?: monster?.moralePercent
                    val liveHunger = page?.hunger ?: monster?.hunger
                    val liveHungerPct = page?.hungerPercent ?: monster?.hungerPercent

                    if (monster != null && liveMorale != null && liveMoralePct != null && liveHunger != null && liveHungerPct != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${stringResource(R.string.monsterlab_morale)}: $liveMoralePct% (${fmt.format(liveMorale)})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Text(
                                    text = "${stringResource(R.string.monsterlab_hunger)}: $liveHungerPct% (${fmt.format(liveHunger)})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { (liveMoralePct / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.weight(1f).height(6.dp),
                                )
                                LinearProgressIndicator(
                                    progress = { (liveHungerPct / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.weight(1f).height(6.dp),
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onFeed(activeSlot, "food") },
                                enabled = !state.isSubmitting,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.monsterlab_feed_food), style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onFeed(activeSlot, "drugs") },
                                enabled = !state.isSubmitting,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.monsterlab_feed_pills), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 2. 激活提醒 & 改名卡片
            if (page?.needsActivation == true) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.mlc_activation_warn),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                onUpdateDraft { cur ->
                                    val nextCrystal = cur.crystalTargets.toMutableMap()
                                    MonsterUpgradeCalculator.activationPresetPaTargets().forEach { (k, v) ->
                                        val lvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                                        nextCrystal[k] = maxOf(lvl, v)
                                    }
                                    MonsterUpgradeCalculator.activationPresetErTargets().forEach { (k, v) ->
                                        val lvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                                        nextCrystal[k] = maxOf(lvl, v)
                                    }
                                    cur.copy(crystalTargets = nextCrystal)
                                }
                            },
                        ) {
                            Text(stringResource(R.string.mlc_quick_pl25_btn), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (page?.canRename == true) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { txt -> onUpdateDraft { it.copy(renameText = txt) } },
                            label = { Text(stringResource(R.string.mlc_rename_section)) },
                            singleLine = true,
                            enabled = !state.isSubmitting,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { onRename(page.slot, renameText) },
                            enabled = !state.isSubmitting && renameText.isNotBlank() && renameText.trim() != page.name,
                        ) {
                            Text(stringResource(R.string.mlc_rename_btn))
                        }
                    }
                }
            }

            // 3. 累计礼物记录卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.CardGiftcard, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.monsterlab_monster_gift_total, totalGifts),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (monsterGiftsValue > 0.0) {
                            Text(
                                text = stringResource(R.string.mlc_est_value_credits, fmt.format(monsterGiftsValue.toLong())),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }

                    if (itemBreakdown.isEmpty()) {
                        Text(
                            text = stringResource(R.string.monsterlab_no_logs_yet),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        HorizontalDivider(thickness = 0.5.dp)
                        itemBreakdown.entries.sortedByDescending { it.value }.forEach { (item, count) ->
                            val itemName = HvDictionary.item(item, language)
                            val itemValue = if (count > 0) (prices[item]?.takeIf { it > 0.0 } ?: 0.0) * count else 0.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(itemName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (itemValue > 0.0) {
                                        Text(
                                            text = stringResource(R.string.mlc_est_value_credits, fmt.format(itemValue.toLong())),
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

    // ── 水晶 / 混沌加点内容区 ────────────────────────────────────────────────────
    val crystalStatsBlock: @Composable () -> Unit = {
        if (page != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.mlc_primary_attrs_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                page.primaryStats.forEach { stat ->
                    val def = MonsterLabCatalog.crystalUpgradeByQuery[stat.query]
                    val target = maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
                    val cost = MonsterUpgradeCalculator.paCrystalCost(stat.level, target)
                    UpgradeStepperRow(
                        title = if (isZh) (def?.nameZh ?: stat.query) else (def?.nameEn ?: stat.query),
                        subtitle = buildString {
                            append(if (isZh) def?.descZh.orEmpty() else def?.descEn.orEmpty())
                            stat.stock?.let { append(" · Stock ${fmt.format(it)}") }
                            if (cost > 0) append(" · -${fmt.format(cost)}")
                        },
                        current = stat.level,
                        target = target,
                        max = 25,
                        enabled = !state.isSubmitting,
                        onTargetChange = { next ->
                            onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (stat.query to next)) }
                        },
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.mlc_elem_mit_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                page.elementalStats.forEach { stat ->
                    val def = MonsterLabCatalog.crystalUpgradeByQuery[stat.query]
                    val target = maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
                    val cost = MonsterUpgradeCalculator.erCrystalCost(stat.level, target)
                    UpgradeStepperRow(
                        title = if (isZh) (def?.nameZh ?: stat.query) else (def?.nameEn ?: stat.query),
                        subtitle = buildString {
                            append(if (isZh) def?.descZh.orEmpty() else def?.descEn.orEmpty())
                            stat.stock?.let { append(" · Stock ${fmt.format(it)}") }
                            if (cost > 0) append(" · -${fmt.format(cost)}")
                        },
                        current = stat.level,
                        target = target,
                        max = 50,
                        enabled = !state.isSubmitting,
                        onTargetChange = { next ->
                            onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (stat.query to next)) }
                        },
                    )
                }
            }
        }
    }

    val chaosPerksBlock: @Composable () -> Unit = {
        if (page != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                page.chaosPerks.forEach { perk ->
                    val def = MonsterLabCatalog.chaosUpgradeByQuery[perk.query]
                    val target = maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
                    val cost = MonsterUpgradeCalculator.chaosTokenCost(perk.level, target)
                    UpgradeStepperRow(
                        title = if (isZh) (def?.nameZh ?: perk.nameEn) else perk.nameEn,
                        subtitle = buildString {
                            append(if (isZh) (def?.descZh ?: perk.descriptionEn) else perk.descriptionEn)
                            if (!perk.isUnlocked && perk.unlockHint != null) {
                                append(" (")
                                append(perk.unlockHint)
                                append(")")
                            }
                            if (cost > 0) append(" · -${fmt.format(cost)} CT")
                        },
                        current = perk.level,
                        target = target,
                        max = perk.maxLevel,
                        enabled = !state.isSubmitting && perk.isUnlocked,
                        onTargetChange = { next ->
                            onUpdateDraft { it.copy(chaosTargets = it.chaosTargets + (perk.query to next)) }
                        },
                    )
                }
            }
        }
    }

    val presetsBarBlock: @Composable () -> Unit = {
        if (page != null) {
            UpgradePresetsBar(
                presets = presets,
                enabled = !state.isSubmitting,
                onApplyPreset = { preset ->
                    onUpdateDraft { cur ->
                        val nextCrystal = cur.crystalTargets.toMutableMap()
                        preset.crystalTargets.forEach { (k, v) ->
                            val serverLvl = page.crystalStats.firstOrNull { it.query == k }?.level ?: 0
                            nextCrystal[k] = maxOf(serverLvl, v)
                        }
                        val nextChaos = cur.chaosTargets.toMutableMap()
                        preset.chaosTargets.forEach { (k, v) ->
                            val serverLvl = page.chaosPerks.firstOrNull { it.query == k }?.level ?: 0
                            nextChaos[k] = maxOf(serverLvl, v)
                        }
                        cur.copy(crystalTargets = nextCrystal, chaosTargets = nextChaos)
                    }
                },
                onDeletePreset = onDeletePreset,
                onRequestSave = { showSavePresetDialog = true },
            )
        }
    }

    val applyFooterBlock: @Composable () -> Unit = {
        if (page != null) {
            val resolvedCrystalTargets = page.crystalStats.associate { stat ->
                stat.query to maxOf(stat.level, draft.crystalTargets[stat.query] ?: stat.level)
            }
            val resolvedChaosTargets = page.chaosPerks.associate { perk ->
                perk.query to maxOf(perk.level, draft.chaosTargets[perk.query] ?: perk.level)
            }
            val totalCrystals = page.crystalStats.sumOf { stat ->
                val t = resolvedCrystalTargets[stat.query] ?: stat.level
                if (stat.isPrimary) MonsterUpgradeCalculator.paCrystalCost(stat.level, t)
                else MonsterUpgradeCalculator.erCrystalCost(stat.level, t)
            }
            val totalChaos = page.chaosPerks.sumOf { perk ->
                val t = resolvedChaosTargets[perk.query] ?: perk.level
                MonsterUpgradeCalculator.chaosTokenCost(perk.level, t)
            }
            val predictedPl = MonsterUpgradeCalculator.computePl(
                paLevels = page.primaryStats.associate { it.query to (resolvedCrystalTargets[it.query] ?: it.level) },
                erLevels = page.elementalStats.associate { it.query to (resolvedCrystalTargets[it.query] ?: it.level) },
            )
            val hasChanges = totalCrystals > 0L || totalChaos > 0L

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mlc_predicted_pl, page.powerLevel, predictedPl),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(
                                R.string.mlc_cost_crystals_tokens,
                                fmt.format(totalCrystals),
                                fmt.format(totalChaos),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onApplyUpgrades(page.slot, resolvedCrystalTargets, resolvedChaosTargets) },
                        enabled = !state.isSubmitting && hasChanges,
                    ) {
                        Text(stringResource(R.string.mlc_apply_upgrades_btn))
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = {
                    Text(
                        text = stringResource(R.string.mlc_detail_title, activeSlot, displayName, displayPl),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (!state.isSubmitting) onBack() },
                        enabled = !state.isSubmitting,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (activeSlot > 0) {
                        IconButton(
                            onClick = { onRetry(activeSlot) },
                            enabled = !state.isLoading && !state.isSubmitting,
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
        ) {
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.errorText?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (activeSlot > 0) {
                            TextButton(onClick = { onRetry(activeSlot) }) { Text(stringResource(R.string.mlc_retry)) }
                        }
                    }
                }
            }
            state.statusText?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (isLandscape) {
                // 横屏双列独立怪物页：左列概览/喂食/改名/礼物明细，右列预设 + 水晶/混沌加点 + 底部应用栏
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        overviewAndGiftsBlock()
                    }
                    VerticalDivider()
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                    ) {
                        if (page == null) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    OutlinedButton(onClick = { if (activeSlot > 0) onRetry(activeSlot) }) {
                                        Text(stringResource(R.string.mlc_retry))
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                presetsBarBlock()
                                TabRow(selectedTabIndex = landscapeUpgradeTab) {
                                    Tab(
                                        selected = landscapeUpgradeTab == 0,
                                        onClick = { landscapeUpgradeTab = 0 },
                                        text = { Text(stringResource(R.string.mlc_tab_crystal)) },
                                    )
                                    Tab(
                                        selected = landscapeUpgradeTab == 1,
                                        onClick = { landscapeUpgradeTab = 1 },
                                        text = { Text(stringResource(R.string.mlc_tab_chaos)) },
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                if (landscapeUpgradeTab == 0) crystalStatsBlock() else chaosPerksBlock()
                                Spacer(Modifier.height(10.dp))
                            }
                            HorizontalDivider()
                            applyFooterBlock()
                        }
                    }
                }
            } else {
                // 竖屏 3 标签独立页：概览与礼物 / 水晶加点 / 混沌加点
                TabRow(selectedTabIndex = portraitTab) {
                    Tab(
                        selected = portraitTab == 0,
                        onClick = { portraitTab = 0 },
                        text = { Text(stringResource(R.string.mlc_tab_overview_gifts)) },
                    )
                    Tab(
                        selected = portraitTab == 1,
                        onClick = { portraitTab = 1 },
                        text = { Text(stringResource(R.string.mlc_tab_crystal)) },
                    )
                    Tab(
                        selected = portraitTab == 2,
                        onClick = { portraitTab = 2 },
                        text = { Text(stringResource(R.string.mlc_tab_chaos)) },
                    )
                }

                when (portraitTab) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            overviewAndGiftsBlock()
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    else -> {
                        if (page == null) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    OutlinedButton(onClick = { if (activeSlot > 0) onRetry(activeSlot) }) {
                                        Text(stringResource(R.string.mlc_retry))
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                presetsBarBlock()
                                if (portraitTab == 1) crystalStatsBlock() else chaosPerksBlock()
                                Spacer(Modifier.height(12.dp))
                            }
                            HorizontalDivider()
                            applyFooterBlock()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BatchMonsterTemplateFullScreen(
    monsters: List<MonsterSlotInfo>,
    draft: BatchTemplateDraft,
    presets: List<MonsterUpgradePreset>,
    progress: MonsterBatchProgress,
    language: String,
    onUpdateDraft: ((BatchTemplateDraft) -> BatchTemplateDraft) -> Unit,
    onSavePreset: (name: String, crystalTargets: Map<String, Int>, chaosTargets: Map<String, Int>, renameTemplate: String?) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRun: (
        slots: List<Int>,
        crystalTargets: Map<String, Int>,
        chaosTargets: Map<String, Int>,
        enableRename: Boolean,
        renameTemplate: String,
        startNumber: Int,
    ) -> Unit,
    onCancelRun: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = !progress.isRunning) { onDismiss() }

    val isZh = HvDictionary.isZh(language)
    val isLandscape = LocalIsLandscape.current
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val activeMonsters = remember(monsters) { monsters.filter { !it.isEmpty }.sortedBy { it.slot } }

    LaunchedEffect(activeMonsters, draft.initializedSelection) {
        if (!draft.initializedSelection && activeMonsters.isNotEmpty()) {
            val defaultSelected = activeMonsters
                .filter { it.powerLevel < 25 || it.name.startsWith("Unnamed", ignoreCase = true) }
                .map { it.slot }
                .toSet()
            onUpdateDraft { it.copy(selectedSlots = defaultSelected, initializedSelection = true) }
        }
    }

    var showChaosSection by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val orderedSelected = activeMonsters.filter { it.slot in draft.selectedSlots }
    val startNum = draft.startNumberText.toIntOrNull() ?: 1

    val estCrystalsPerFresh = MonsterLabCatalog.primaryUpgrades.sumOf {
        MonsterUpgradeCalculator.paCrystalCost(0, draft.crystalTargets[it.query] ?: 0)
    } + MonsterLabCatalog.elementalUpgrades.sumOf {
        MonsterUpgradeCalculator.erCrystalCost(0, draft.crystalTargets[it.query] ?: 0)
    }
    val estChaosPerFresh = MonsterLabCatalog.chaosUpgrades.sumOf {
        MonsterUpgradeCalculator.chaosTokenCost(0, draft.chaosTargets[it.query] ?: 0)
    }
    val targetPl = MonsterUpgradeCalculator.computePl(
        paLevels = MonsterLabCatalog.primaryUpgrades.associate { it.query to (draft.crystalTargets[it.query] ?: 0) },
        erLevels = MonsterLabCatalog.elementalUpgrades.associate { it.query to (draft.crystalTargets[it.query] ?: 0) },
    )

    if (showSavePresetDialog) {
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { presetName ->
                onSavePreset(
                    presetName,
                    draft.crystalTargets,
                    draft.chaosTargets,
                    if (draft.enableRename) draft.renameTemplate else null,
                )
                showSavePresetDialog = false
            },
        )
    }

    val targetsAndRenameBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Progress or completion banner
            if (progress.isRunning) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.mlc_batch_running, progress.currentIndex, progress.totalCount, progress.currentStep),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (progress.totalCount > 0) progress.currentIndex.toFloat() / progress.totalCount else 0f
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(onClick = onCancelRun, modifier = Modifier.align(Alignment.End)) {
                            Text(stringResource(R.string.mlc_batch_stop_btn))
                        }
                    }
                }
            } else if (progress.summaryMessage != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        text = stringResource(
                            R.string.mlc_batch_done,
                            progress.succeededCount,
                            progress.skippedRenameCount,
                            progress.failedCount,
                        ),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Saved Presets Bar
            UpgradePresetsBar(
                presets = presets,
                enabled = !progress.isRunning,
                onApplyPreset = { preset ->
                    onUpdateDraft { cur ->
                        cur.copy(
                            crystalTargets = preset.crystalTargets,
                            chaosTargets = preset.chaosTargets,
                            renameTemplate = preset.renameTemplate ?: cur.renameTemplate,
                        )
                    }
                    if (preset.chaosTargets.values.any { it > 0 }) {
                        showChaosSection = true
                    }
                },
                onDeletePreset = onDeletePreset,
                onRequestSave = { showSavePresetDialog = true },
            )

            // 1. Target monster selection
            Text(
                text = stringResource(R.string.mlc_batch_select_targets, orderedSelected.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        val set = activeMonsters
                            .filter { it.powerLevel < 25 || it.name.startsWith("Unnamed", ignoreCase = true) }
                            .map { it.slot }
                            .toSet()
                        onUpdateDraft { it.copy(selectedSlots = set, initializedSelection = true) }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_select_unactivated), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { it.copy(selectedSlots = activeMonsters.map { m -> m.slot }.toSet(), initializedSelection = true) }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_select_all), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateDraft { it.copy(selectedSlots = emptySet(), initializedSelection = true) } },
                    label = { Text(stringResource(R.string.mlc_batch_clear), style = MaterialTheme.typography.labelSmall) },
                )
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (isLandscape) 220.dp else 160.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    activeMonsters.forEach { mob ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = mob.slot in draft.selectedSlots,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { cur ->
                                        val next = if (checked) cur.selectedSlots + mob.slot else cur.selectedSlots - mob.slot
                                        cur.copy(selectedSlots = next, initializedSelection = true)
                                    }
                                },
                                enabled = !progress.isRunning,
                            )
                            Text(
                                text = "#${mob.slot} ${mob.name} (${mob.monsterClass} · PL ${mob.powerLevel})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 2. Sequential Rename Template
            HorizontalDivider()
            Text(
                text = stringResource(R.string.mlc_batch_rename_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.mlc_batch_enable_rename), style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = draft.enableRename,
                    onCheckedChange = { enabled -> onUpdateDraft { it.copy(enableRename = enabled) } },
                    enabled = !progress.isRunning,
                )
            }
            if (draft.enableRename) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft.renameTemplate,
                        onValueChange = { txt -> onUpdateDraft { it.copy(renameTemplate = txt) } },
                        label = { Text(stringResource(R.string.mlc_batch_template_label)) },
                        singleLine = true,
                        enabled = !progress.isRunning,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draft.startNumberText,
                        onValueChange = { txt ->
                            onUpdateDraft { it.copy(startNumberText = txt.filter { ch -> ch.isDigit() }.take(4)) }
                        },
                        label = { Text(stringResource(R.string.mlc_batch_start_num)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !progress.isRunning,
                        modifier = Modifier.width(84.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.mlc_batch_template_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (orderedSelected.isNotEmpty()) {
                    val previewNames = orderedSelected.take(3).mapIndexed { i, m ->
                        MonsterUpgradeCalculator.formatRenameTemplate(draft.renameTemplate, startNum + i, m.slot, m.monsterClass)
                    }.joinToString(", ")
                    Text(
                        text = stringResource(R.string.mlc_batch_preview, previewNames),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    val upgradesBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.mlc_batch_upgrade_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            next.putAll(MonsterUpgradeCalculator.activationPresetPaTargets())
                            next.putAll(MonsterUpgradeCalculator.activationPresetErTargets())
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_preset_pl25), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            MonsterLabCatalog.primaryUpgrades.forEach { d ->
                                next[d.query] = ((next[d.query] ?: 0) + 1).coerceAtMost(d.maxLevel)
                            }
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_all_pa_plus), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateDraft { cur ->
                            val next = cur.crystalTargets.toMutableMap()
                            MonsterLabCatalog.elementalUpgrades.forEach { d ->
                                next[d.query] = ((next[d.query] ?: 0) + 1).coerceAtMost(d.maxLevel)
                            }
                            cur.copy(crystalTargets = next)
                        }
                    },
                    label = { Text(stringResource(R.string.mlc_batch_all_er_plus), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showChaosSection,
                    onClick = { showChaosSection = !showChaosSection },
                    label = { Text(stringResource(R.string.mlc_tab_chaos), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onUpdateDraft { it.copy(crystalTargets = emptyMap(), chaosTargets = emptyMap()) } },
                    label = { Text(stringResource(R.string.mlc_batch_preset_clear), style = MaterialTheme.typography.labelSmall) },
                )
            }

            // Primary & Elemental crystal targets
            MonsterLabCatalog.allCrystalUpgrades.forEach { def ->
                val target = draft.crystalTargets[def.query] ?: 0
                UpgradeStepperRow(
                    title = if (isZh) def.nameZh else def.nameEn,
                    subtitle = if (isZh) def.descZh else def.descEn,
                    current = 0,
                    target = target,
                    max = def.maxLevel,
                    enabled = !progress.isRunning,
                    onTargetChange = { next ->
                        onUpdateDraft { it.copy(crystalTargets = it.crystalTargets + (def.query to next)) }
                    },
                )
            }

            if (showChaosSection) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                MonsterLabCatalog.chaosUpgrades.forEach { def ->
                    val target = draft.chaosTargets[def.query] ?: 0
                    UpgradeStepperRow(
                        title = if (isZh) "${def.nameZh} (PL ${def.unlockPl}+)" else "${def.nameEn} (PL ${def.unlockPl}+)",
                        subtitle = if (isZh) def.descZh else def.descEn,
                        current = 0,
                        target = target,
                        max = def.maxLevel,
                        enabled = !progress.isRunning,
                        onTargetChange = { next ->
                            onUpdateDraft { it.copy(chaosTargets = it.chaosTargets + (def.query to next)) }
                        },
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 46.dp,
                navigationIcon = {
                    IconButton(onClick = { if (!progress.isRunning) onDismiss() }, enabled = !progress.isRunning) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_close))
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.mlc_batch_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.mlc_batch_est_per_mob,
                            fmt.format(estCrystalsPerFresh),
                            fmt.format(estChaosPerFresh),
                            targetPl,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !progress.isRunning,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        Button(
                            onClick = {
                                onRun(
                                    orderedSelected.map { it.slot },
                                    draft.crystalTargets,
                                    draft.chaosTargets,
                                    draft.enableRename,
                                    draft.renameTemplate,
                                    startNum,
                                )
                            },
                            enabled = !progress.isRunning && orderedSelected.isNotEmpty() &&
                                (draft.enableRename || estCrystalsPerFresh > 0L || estChaosPerFresh > 0L),
                            modifier = Modifier.weight(1.6f),
                        ) {
                            Text(stringResource(R.string.mlc_batch_run_btn, orderedSelected.size))
                        }
                    }
                }
            }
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
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    targetsAndRenameBlock()
                    Spacer(Modifier.height(12.dp))
                }
                VerticalDivider()
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    upgradesBlock()
                    Spacer(Modifier.height(12.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ip)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                targetsAndRenameBlock()
                HorizontalDivider()
                upgradesBlock()
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpgradePresetsBar(
    presets: List<MonsterUpgradePreset>,
    enabled: Boolean,
    onApplyPreset: (MonsterUpgradePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRequestSave: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                    text = stringResource(R.string.mlc_presets_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = onRequestSave,
                    enabled = enabled,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.mlc_save_preset_btn), style = MaterialTheme.typography.labelSmall)
                }
            }
            if (presets.isEmpty()) {
                Text(
                    text = stringResource(R.string.mlc_preset_empty_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { preset ->
                        InputChip(
                            selected = false,
                            enabled = enabled,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onDeletePreset(preset.id) },
                                    enabled = enabled,
                                    modifier = Modifier.size(18.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mlc_save_preset_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.mlc_preset_name_label)) },
                placeholder = { Text(stringResource(R.string.mlc_preset_name_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun UpgradeStepperRow(
    title: String,
    subtitle: String,
    current: Int,
    target: Int,
    max: Int,
    enabled: Boolean,
    onTargetChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = { if (target > current) onTargetChange(target - 1) },
            enabled = enabled && target > current,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        Text(
            text = if (target > current) "$current→$target" else "$target/$max",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (target > current) FontWeight.Bold else FontWeight.Normal,
            color = if (target > current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
            onClick = { if (target < max) onTargetChange(target + 1) },
            enabled = enabled && target < max,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

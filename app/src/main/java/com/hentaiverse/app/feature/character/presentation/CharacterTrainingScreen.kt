package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.hv.i18n.TrainingDictZh
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.ActiveTrainingInfo
import com.hentaiverse.app.feature.character.data.TrainingEntry
import kotlinx.coroutines.delay
import java.util.Locale

/** CHARACTER → 训练 (ss=tr) — 实时进度条、中文翻译、连续训练计划队列与完成通知 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharacterTrainingScreen(navController: NavController) {
    val viewModel: CharacterTrainingViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val isLandscape = LocalIsLandscape.current
    val isZh = language.startsWith("zh", ignoreCase = true)

    var pendingTrain by remember { mutableStateOf<TrainingEntry?>(null) }
    var pendingPlanEntry by remember { mutableStateOf<TrainingEntry?>(null) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_character)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            CharacterSubTabRow(navController, selectedLogicalIndex = 3)
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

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
                val localizedMsg = TrainingDictZh.translateServerMessage(msg, language) ?: msg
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

            val listState = rememberLazyListState()

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Credits Header (always rendered as top anchor so LazyColumn never scrolls past it on load)
                item(key = "credits_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.sub_credits_label, state.page.credits.ifBlank { "-" }),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                // Active Training Progress Card (live countdown + progress bar)
                state.page.activeTraining?.let { active ->
                    item(key = "active_training") {
                        ActiveTrainingProgressCard(
                            active = active,
                            language = language,
                            isZh = isZh,
                            isSubmitting = state.isSubmitting,
                            onFinished = { viewModel.refresh(notifyOnComplete = true) },
                            onCancelClick = { showCancelConfirm = true },
                        )
                    }
                }

                // Training Plan Queue Card
                item(key = "training_plan_card") {
                    val planState = state.planState
                    val levelMap = remember(state.page.items) {
                        state.page.items.associate { it.name.lowercase() to it }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.sub_tr_plan_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        stringResource(R.string.sub_tr_plan_subtitle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (planState.items.isNotEmpty()) {
                                        TextButton(
                                            onClick = { viewModel.clearPlans() },
                                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        ) {
                                            Text(stringResource(R.string.sub_tr_plan_clear), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Switch(
                                        checked = planState.autoRunEnabled,
                                        onCheckedChange = { viewModel.setAutoRunEnabled(it) },
                                    )
                                }
                            }

                            if (planState.items.isEmpty()) {
                                Text(
                                    stringResource(R.string.sub_tr_plan_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                planState.items.forEachIndexed { idx, plan ->
                                    val entry = levelMap[plan.trainingName.lowercase()]
                                    val curLv = entry?.currentLevel ?: 0
                                    val remLevels = (plan.targetLevel - curLv).coerceAtLeast(0)
                                    val displayName = TrainingDictZh.displayName(plan.trainingName, language)
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "${idx + 1}. $displayName",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    stringResource(R.string.sub_tr_plan_item_progress, curLv, plan.targetLevel, remLevels),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.removePlan(plan.id) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.sub_tr_plan_remove),
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Training List (translated)
                adaptiveItems(state.page.items, isLandscape = isLandscape, key = { it.name }) { item ->
                    val displayName = TrainingDictZh.displayName(item.name, language)
                    val displayEffect = TrainingDictZh.displayEffect(item.effect, language)
                    val displayDuration = TrainingDictZh.displayDuration(item.duration, language)
                    val plannedTarget = state.planState.items
                        .firstOrNull { it.trainingName.equals(item.name, ignoreCase = true) }
                        ?.targetLevel

                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            "${item.currentLevel} / ${item.maxLevel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (item.isMaxed) FontWeight.Bold else FontWeight.Normal,
                                            color = if (item.isMaxed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        )
                                        if (plannedTarget != null) {
                                            Surface(
                                                shape = MaterialTheme.shapes.extraSmall,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    stringResource(R.string.sub_tr_plan_badge, plannedTarget),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (isZh && displayName != item.name) {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        displayEffect,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!item.isMaxed) {
                                        Text(
                                            stringResource(R.string.sub_tr_cost_time, item.cost, displayDuration),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (item.isMaxed) {
                                    Text(
                                        stringResource(R.string.sub_tr_maxed),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { pendingPlanEntry = item },
                                            enabled = !state.isSubmitting,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(stringResource(R.string.sub_tr_plan_btn), style = MaterialTheme.typography.labelMedium)
                                        }
                                        Button(
                                            onClick = { pendingTrain = item },
                                            enabled = item.canTrain && !state.isSubmitting,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            Text(stringResource(R.string.sub_tr_train_btn), style = MaterialTheme.typography.labelMedium)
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

    pendingTrain?.let { item ->
        val displayName = TrainingDictZh.displayName(item.name, language)
        val displayDuration = TrainingDictZh.displayDuration(item.duration, language)
        AlertDialog(
            onDismissRequest = { pendingTrain = null },
            title = { Text(stringResource(R.string.sub_tr_confirm_title)) },
            text = { Text(stringResource(R.string.sub_tr_confirm_msg, displayName, item.cost, displayDuration)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = item.id
                        pendingTrain = null
                        if (!id.isNullOrBlank()) viewModel.startTraining(id)
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTrain = null }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }

    pendingPlanEntry?.let { item ->
        TrainingPlanEditDialog(
            item = item,
            displayName = TrainingDictZh.displayName(item.name, language),
            existingTarget = state.planState.items
                .firstOrNull { it.trainingName.equals(item.name, ignoreCase = true) }
                ?.targetLevel,
            onDismiss = { pendingPlanEntry = null },
            onConfirm = { targetLv ->
                pendingPlanEntry = null
                viewModel.addOrUpdatePlan(item.name, targetLv)
            },
        )
    }

    if (showCancelConfirm) {
        val active = state.page.activeTraining
        val activeDisplay = active?.name?.let { TrainingDictZh.displayName(it, language) }.orEmpty()
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text(stringResource(R.string.sub_tr_cancel_training)) },
            text = { Text(stringResource(R.string.sub_tr_cancel_confirm, activeDisplay)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        viewModel.cancelTraining(active?.cancelId ?: "1")
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActiveTrainingProgressCard(
    active: ActiveTrainingInfo,
    language: String,
    isZh: Boolean,
    isSubmitting: Boolean,
    onFinished: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val displayName = TrainingDictZh.displayName(active.name, language)
    var nowMillis by remember(active) { mutableLongStateOf(System.currentTimeMillis()) }
    var triggeredRefresh by remember(active) { mutableStateOf(false) }

    LaunchedEffect(active) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
            if (active.remainingSeconds > 0L) {
                val elapsed = ((nowMillis - active.fetchedAtMillis) / 1000L).coerceAtLeast(0L)
                if (elapsed >= active.remainingSeconds + 2L && !triggeredRefresh) {
                    triggeredRefresh = true
                    onFinished()
                    break
                }
            }
        }
    }

    val elapsedSinceFetch = ((nowMillis - active.fetchedAtMillis) / 1000L).coerceAtLeast(0L)
    val liveRemainingSec = (active.remainingSeconds - elapsedSinceFetch).coerceAtLeast(0L)
    val liveProgress = if (active.totalSeconds > 0L) {
        (((active.totalSeconds - liveRemainingSec).coerceAtLeast(0L)).toFloat() / active.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        (active.progressPercent / 100f).coerceIn(0f, 1f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.sub_tr_active_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    if (isZh && displayName != active.name) {
                        Text(
                            active.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f),
                        )
                    }
                }
                if (active.cancelId != null) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        enabled = !isSubmitting,
                    ) {
                        Text(stringResource(R.string.sub_tr_cancel_training))
                    }
                }
            }

            // 实时进度条 + 百分比 + 剩余时间
            LinearProgressIndicator(
                progress = { liveProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.sub_tr_progress_pct, String.format(Locale.US, "%.1f%%", liveProgress * 100f)),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                val timeText = if (active.remainingSeconds > 0L) {
                    stringResource(R.string.sub_tr_remaining_time, formatCountdown(liveRemainingSec))
                } else {
                    active.remainingText
                }
                if (timeText.isNotBlank()) {
                    Text(
                        timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingPlanEditDialog(
    item: TrainingEntry,
    displayName: String,
    existingTarget: Int?,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val minTarget = (item.currentLevel + 1).coerceAtMost(item.maxLevel)
    val defaultTarget = existingTarget?.coerceIn(minTarget, item.maxLevel) ?: (item.currentLevel + 5).coerceAtMost(item.maxLevel)
    var targetText by remember(item) { mutableStateOf(defaultTarget.toString()) }
    val parsedTarget = targetText.toIntOrNull()
    val valid = parsedTarget != null && parsedTarget in minTarget..item.maxLevel

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sub_tr_plan_dialog_title, displayName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.sub_tr_plan_dialog_desc, item.currentLevel, item.maxLevel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.sub_tr_plan_target_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 5, 10, 20).forEach { delta ->
                        val v = (item.currentLevel + delta).coerceAtMost(item.maxLevel)
                        if (v >= minTarget) {
                            AssistChip(
                                onClick = { targetText = v.toString() },
                                label = { Text("+$delta (Lv.$v)") },
                            )
                        }
                    }
                    if (item.maxLevel >= minTarget) {
                        AssistChip(
                            onClick = { targetText = item.maxLevel.toString() },
                            label = { Text(stringResource(R.string.sub_tr_plan_max_preset, item.maxLevel)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedTarget?.let(onConfirm) },
                enabled = valid,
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

private fun formatCountdown(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val h = s / 3600L
    val m = (s % 3600L) / 60L
    val sec = s % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
}

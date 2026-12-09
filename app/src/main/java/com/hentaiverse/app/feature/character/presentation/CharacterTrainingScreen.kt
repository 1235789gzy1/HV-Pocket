package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.TrainingEntry

/** CHARACTER → 训练 (ss=tr) — 实时 Credits、当前训练与训练提交 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterTrainingScreen(navController: NavController) {
    val viewModel: CharacterTrainingViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var pendingTrain by remember { mutableStateOf<TrainingEntry?>(null) }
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
            HvSubTabRow(characterSubTabs(), 3, { navToCharacter(navController, it) }, scrollable = true)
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
                            msg,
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Credits Header
                if (state.page.credits.isNotBlank()) {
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
                                    stringResource(R.string.sub_credits_label, state.page.credits),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }

                // Active Training Card
                state.page.activeTraining?.let { active ->
                    item(key = "active_training") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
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
                                        active.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    if (active.remainingText.isNotBlank()) {
                                        Text(
                                            active.remainingText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }
                                if (active.cancelId != null) {
                                    OutlinedButton(
                                        onClick = { showCancelConfirm = true },
                                        enabled = !state.isSubmitting,
                                    ) {
                                        Text(stringResource(R.string.sub_tr_cancel_training))
                                    }
                                }
                            }
                        }
                    }
                }

                // Training List
                items(state.page.items, key = { it.name }) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        item.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        "${item.currentLevel} / ${item.maxLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (item.isMaxed) FontWeight.Bold else FontWeight.Normal,
                                        color = if (item.isMaxed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    item.effect,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!item.isMaxed) {
                                    Text(
                                        stringResource(R.string.sub_tr_cost_time, item.cost, item.duration),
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
                                Button(
                                    onClick = { pendingTrain = item },
                                    enabled = item.canTrain && !state.isSubmitting,
                                ) {
                                    Text(stringResource(R.string.sub_tr_train_btn))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTrain?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingTrain = null },
            title = { Text(stringResource(R.string.sub_tr_confirm_title)) },
            text = { Text(stringResource(R.string.sub_tr_confirm_msg, item.name, item.cost, item.duration)) },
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

    if (showCancelConfirm) {
        val cancelId = state.page.activeTraining?.cancelId.orEmpty()
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text(stringResource(R.string.sub_tr_cancel_training)) },
            text = { Text(stringResource(R.string.sub_tr_cancel_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        viewModel.cancelTraining(cancelId)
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

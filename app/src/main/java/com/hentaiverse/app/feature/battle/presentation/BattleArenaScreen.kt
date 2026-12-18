package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.AdaptiveTwoColumnContainer
import com.hentaiverse.app.feature.battle.data.ArenaChallenge
import com.hentaiverse.app.navigation.Screen

/**
 * 竞技场 (ss=ar) — 动态抓取 https://hentaiverse.org/?s=Battle&ss=ar 并支持 APP 内确认入场。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleArenaScreen(
    navController: NavController,
    viewModel: BattleArenaViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preBattleCheck by viewModel.preBattleCheck.collectAsStateWithLifecycle()
    val message = uiState.message
    var pendingChallenge by remember { mutableStateOf<ArenaChallenge?>(null) }

    pendingChallenge?.let { ch ->
        val name = battleLobbyTerm(ch.name)
        val details = "${ch.minLevel} · ${ch.rounds}R · ${battleLobbyTerm(ch.entryCost)}"
        PreBattleConfirmDialog(
            title = name,
            details = details,
            isEntering = uiState.isEntering,
            checkState = preBattleCheck,
            onRequestLoad = { force -> viewModel.loadPreBattleCheck(force) },
            onQuickRepair = { viewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                pendingChallenge = null
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                pendingChallenge = null
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { pendingChallenge = null },
            onConfirm = {
                pendingChallenge = null
                viewModel.startChallenge(ch)
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_battle)) },
                actions = {
                    IconButton(
                        onClick = { navController.navigate(Screen.BattleHistory.route) },
                    ) {
                        Icon(Icons.Default.History, contentDescription = stringResource(R.string.battle_history_title))
                    }
                    IconButton(
                        onClick = { viewModel.fetchArena() },
                        enabled = !uiState.isLoading && !uiState.isEntering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BattleSubTabRow(navController, Battlefield.ARENA)

            when {
                uiState.isLoading && uiState.challenges.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.common_loading), style = MaterialTheme.typography.bodyMedium)
                    }
                }

                uiState.needsCustomFont && uiState.challenges.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "检测到未开启 HV 自定义字体",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "当前账号仍在使用 HV 原版位图字体引擎，页面没有纯文本导致无法解析竞技场列表。点击下方按钮将自动在游戏设置中开启 Use Custom Font（字体设为 sans-serif，其余设置不变）。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                uiState.serverError?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Button(
                                    onClick = { viewModel.enableCustomFontAndReload() },
                                    enabled = !uiState.isEnablingCustomFont,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (uiState.isEnablingCustomFont) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("一键开启自定义字体并刷新")
                                }
                            }
                        }
                    }
                }

                message != null && uiState.challenges.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(message.localizedText(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { viewModel.fetchArena() }) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }

                else -> {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (uiState.serverError ?: message?.localizedText())?.let { err ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Text(
                                    err,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.battle_arena_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        AdaptiveTwoColumnContainer(
                            items = uiState.challenges,
                            horizontalSpacing = 10.dp,
                            verticalSpacing = 10.dp,
                        ) { ch ->
                            ArenaChallengeCard(
                                ch = ch,
                                isEntering = uiState.isEntering,
                                onStartClick = { pendingChallenge = ch },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        OfficialBattleLobbyButton(Battlefield.ARENA)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArenaChallengeCard(
    ch: ArenaChallenge,
    isEntering: Boolean,
    onStartClick: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        battleLobbyTerm(ch.name),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (ch.highestClear.isNotBlank()) {
                        Text(
                            "${stringResource(R.string.battle_lobby_highest_clear)}: ${battleLobbyTerm(ch.highestClear)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (ch.canEnter) {
                    Button(
                        onClick = onStartClick,
                        enabled = !isEntering,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        if (isEntering) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.battle_enter_challenge), style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.battle_cooldown_unavailable), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatChip(stringResource(R.string.battle_min_level), ch.minLevel)
                StatChip(stringResource(R.string.battle_rounds), "${ch.rounds}")
                StatChip(stringResource(R.string.battle_exp_mod), ch.expMod)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatChip(stringResource(R.string.battle_entry_cost), battleLobbyTerm(ch.entryCost), emphasize = ch.hasCooldown)
                if (ch.clearBonus.isNotBlank()) {
                    StatChip(stringResource(R.string.battle_clear_bonus), battleLobbyTerm(ch.clearBonus))
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, emphasize: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = if (emphasize) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

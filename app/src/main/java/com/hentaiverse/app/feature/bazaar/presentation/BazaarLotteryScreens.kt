package com.hentaiverse.app.feature.bazaar.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.LotteryDictZh
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.feature.bazaar.data.LotterySchedule
import com.hentaiverse.app.navigation.Screen
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

// ─── Weapon Lottery (ss=lt) ───────────────────────────────────────────────────
@Composable
fun BazaarWeaponLotteryScreen(navController: NavController) {
    BazaarLotteryContent(navController = navController, isWeapon = true)
}

// ─── Armor Lottery (ss=la) ────────────────────────────────────────────────────
@Composable
fun BazaarArmorLotteryScreen(navController: NavController) {
    BazaarLotteryContent(navController = navController, isWeapon = false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BazaarLotteryContent(
    navController: NavController,
    isWeapon: Boolean,
) {
    val viewModel: BazaarLotteryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    LaunchedEffect(isWeapon) {
        viewModel.loadIfNeeded(isWeapon)
    }

    var showBuyConfirm by remember { mutableStateOf(false) }
    var showGoldenConfirm by remember { mutableStateOf(false) }
    val ticketCount = state.ticketInput.toIntOrNull() ?: 0
    val totalGpCost = ticketCount.toLong() * state.page.ticketCost

    // 实时 UTC 开奖倒计时（武器 UTC 00:00 / 防具 UTC 12:00，每秒跳动）
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val remainingMs = LotterySchedule.remainingMs(isWeapon, nowMs)
    val countdownText = LotterySchedule.formatCountdown(remainingMs)
    val inClosingWindow = LotterySchedule.isInSalesClosedWindow(remainingMs)
    val scheduleLabel = stringResource(
        if (isWeapon) R.string.sub_lot_schedule_weapon else R.string.sub_lot_schedule_armor,
    )

    val isLandscape = LocalIsLandscape.current

    Scaffold(
        topBar = {
            if (!isLandscape) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_bazaar)) },
                    actions = {
                        IconButton(onClick = { viewModel.refresh(isWeapon) }, enabled = !state.isLoading && !state.isSubmitting) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
            }
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            if (!isLandscape) {
                BazaarSubTabRow(navController, selectedIndex = 6)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    HvSubTabRow(
                        tabs = listOf(
                            stringResource(R.string.sub_lot_weapon_tab),
                            stringResource(R.string.sub_lot_armor_tab),
                        ),
                        selectedIndex = if (isWeapon) 0 else 1,
                        onTabSelected = { idx ->
                            if (idx == 0 && !isWeapon) navController.navigate(Screen.BazaarWeaponLottery.route) {
                                popUpTo(Screen.CharacterStats.route) { inclusive = false }
                                launchSingleTop = true
                            }
                            if (idx == 1 && isWeapon) navController.navigate(Screen.BazaarArmorLottery.route) {
                                popUpTo(Screen.CharacterStats.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                if (isLandscape) {
                    IconButton(
                        onClick = { viewModel.refresh(isWeapon) },
                        enabled = !state.isLoading && !state.isSubmitting,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                }
            }
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            val page = state.page

            // ── 顶部期数切换条（固定在顶部，切换上一期/本期/下一期时装备立即可见） ──
            if (page.prevLotteryUrl != null || page.nextLotteryUrl != null || page.todayLotteryUrl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { page.prevLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                        enabled = page.prevLotteryUrl != null && !state.isLoading && !state.isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.sub_lot_prev), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { page.todayLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                        enabled = page.todayLotteryUrl != null && !state.isLoading && !state.isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.sub_lot_today), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { page.nextLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                        enabled = page.nextLotteryUrl != null && !state.isLoading && !state.isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.sub_lot_next), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            val prizeAndSpecsBlock: @Composable () -> Unit = {
                state.errorMessage?.let { err ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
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
                            TextButton(onClick = { viewModel.refresh(isWeapon) }) {
                                Text(stringResource(R.string.sub_retry))
                            }
                        }
                    }
                }

                state.statusMessage?.let { msg ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                if (msg == "OK") stringResource(R.string.sub_action_success)
                                else LotteryDictZh.serverMessage(msg, language),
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

                // Grand Prize Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            page.headerTitle.takeIf { it.isNotBlank() }
                                ?.let { LotteryDictZh.headerTitle(it, language) }
                                ?: stringResource(R.string.sub_lot_grand_prize),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        // 用统一装备名组件渲染：中文重排（品质+前缀+核心+后缀）、品质徽章与词缀配色一次到位
                        if (page.grandPrizeName.isBlank()) {
                            Text(
                                "—",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            com.hentaiverse.app.core.ui.components.EquipmentStyledName(
                                rawName = page.grandPrizeName,
                                quality = com.hentaiverse.app.feature.character.data.EquipmentQuality
                                    .fromName(page.grandPrizeName),
                                language = language,
                                nameStyle = MaterialTheme.typography.titleMedium,
                                maxLines = 3,
                            )
                        }
                        page.grandPrizeMeta.forEach { line ->
                            Text(
                                LotteryDictZh.metaLine(line, language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                            )
                        }
                        if (!page.equipWinner.isNullOrBlank()) {
                            Text(
                                stringResource(R.string.sub_lot_equip_winner, page.equipWinner),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (!page.coreWinner.isNullOrBlank()) {
                            Text(
                                stringResource(R.string.sub_lot_core_winner, page.coreWinner),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                            )
                        }
                    }
                }

                // Grand Prize Specs
                if (page.grandPrizeStats.isNotEmpty()) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            page.grandPrizeStats.forEachIndexed { idx, group ->
                                Text(
                                    LotteryDictZh.statGroupTitle(group.title, language),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                group.stats.forEach { (statName, statVal) ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(HvDictionary.equipTerm(statName, language), style = MaterialTheme.typography.bodySmall)
                                        Text(statVal, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    }
                                }
                                if (idx < page.grandPrizeStats.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }

            val purchaseAndSecondaryBlock: @Composable () -> Unit = {
                // Ticket Purchase & Balance Card
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.sub_gp_label, page.gpBalance.ifBlank { "—" }),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            stringResource(R.string.sub_lot_ticket_cost, page.ticketCostFormatted),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(
                                R.string.sub_lot_tickets_held,
                                numberFmt.format(page.ticketsHeld),
                                page.totalTicketsSoldFormatted,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(R.string.sub_lot_golden_stock, page.goldenTicketStock),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // 实时 UTC 开奖倒计时（当期未开奖时显示精确 HH:mm:ss）
                        if (!page.isDrawn && page.todayLotteryUrl == null) {
                            Text(
                                text = stringResource(
                                    if (inClosingWindow) R.string.sub_lot_countdown_closing else R.string.sub_lot_countdown_open,
                                    countdownText,
                                    scheduleLabel,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (inClosingWindow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                            )
                        } else if (page.drawTimerText.isNotBlank()) {
                            Text(
                                LotteryDictZh.drawTimer(page.drawTimerText, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!page.isDrawn && page.ticketsHeld > 0L) {
                            Text(
                                text = stringResource(R.string.sub_lot_bet_tracked_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = state.ticketInput,
                                onValueChange = { viewModel.setTicketInput(it) },
                                label = { Text(stringResource(R.string.sub_lot_ticket_qty)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = page.canBuyTickets && !state.isSubmitting,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { showBuyConfirm = true },
                                enabled = page.canBuyTickets && !state.isSubmitting && ticketCount > 0 && page.postToken.isNotBlank(),
                            ) {
                                Text(stringResource(R.string.sub_lot_buy_tickets))
                            }
                        }

                        // ── 黄金彩票券（说明 + 库存 + 快捷使用按钮） ──
                        HorizontalDivider(thickness = 0.5.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.sub_lot_golden_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                Text(
                                    text = stringResource(R.string.sub_lot_golden_stock, page.goldenTicketStock),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.sub_lot_golden_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (page.goldenTicketUsed) {
                                Text(
                                    text = stringResource(R.string.sub_lot_golden_used_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            } else {
                                OutlinedButton(
                                    onClick = { showGoldenConfirm = true },
                                    enabled = !state.isSubmitting &&
                                        !page.isDrawn &&
                                        page.postToken.isNotBlank() &&
                                        (page.canUseGoldenTicket || page.goldenTicketStock > 0),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.sub_lot_golden_use_btn))
                                }
                            }
                        }
                    }
                }

                // Secondary Prizes
                if (page.secondaryPrizes.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sub_lot_secondary_prizes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            page.secondaryPrizes.forEachIndexed { idx, (label, prize) ->
                                val winner = page.secondaryWinners[label]
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            LotteryDictZh.prizeRank(label, language),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    supportingContent = if (!winner.isNullOrBlank()) {
                                        {
                                            Text(
                                                stringResource(R.string.sub_lot_winner_label, winner),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                    } else null,
                                    trailingContent = {
                                        Text(
                                            LotteryDictZh.prizeReward(prize, language),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    },
                                )
                                if (idx < page.secondaryPrizes.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }

            if (isLandscape) {
                // 横屏双列彩票布局：左列大奖详情与属性，右列购票、黄金票与副奖名单
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        prizeAndSpecsBlock()
                    }
                    VerticalDivider()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        purchaseAndSecondaryBlock()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    prizeAndSpecsBlock()
                    purchaseAndSecondaryBlock()
                }
            }
        }
    }

    if (showBuyConfirm) {
        AlertDialog(
            onDismissRequest = { showBuyConfirm = false },
            title = { Text(stringResource(R.string.sub_lot_buy_tickets)) },
            text = {
                Text(stringResource(R.string.sub_lot_buy_confirm, ticketCount, numberFmt.format(totalGpCost)))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBuyConfirm = false
                        viewModel.buyTickets(isWeapon = isWeapon, count = ticketCount)
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBuyConfirm = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }

    if (showGoldenConfirm) {
        AlertDialog(
            onDismissRequest = { showGoldenConfirm = false },
            title = { Text(stringResource(R.string.sub_lot_golden_title)) },
            text = { Text(stringResource(R.string.sub_lot_golden_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showGoldenConfirm = false
                        viewModel.useGoldenTicket(isWeapon = isWeapon)
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoldenConfirm = false }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }
}

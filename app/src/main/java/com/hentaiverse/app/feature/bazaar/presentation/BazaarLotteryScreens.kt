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
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.navigation.Screen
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
    val ticketCount = state.ticketInput.toIntOrNull() ?: 0
    val totalGpCost = ticketCount.toLong() * state.page.ticketCost

    Scaffold(
        topBar = {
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
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            BazaarSubTabRow(navController, selectedIndex = 6)
            HvSubTabRow(
                tabs = listOf(
                    stringResource(R.string.sub_lot_weapon_tab),
                    stringResource(R.string.sub_lot_armor_tab),
                ),
                selectedIndex = if (isWeapon) 0 else 1,
                onTabSelected = { idx ->
                    if (idx == 0 && !isWeapon) navController.navigate(Screen.BazaarWeaponLottery.route) {
                        popUpTo(Screen.BazaarMonsterLab.route) { inclusive = false }
                        launchSingleTop = true
                    }
                    if (idx == 1 && isWeapon) navController.navigate(Screen.BazaarArmorLottery.route) {
                        popUpTo(Screen.BazaarMonsterLab.route) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                                if (msg == "OK") stringResource(R.string.sub_action_success) else msg,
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
                            page.headerTitle.ifBlank { stringResource(R.string.sub_lot_grand_prize) },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        val translatedPrize = HvDictionary.equipment(page.grandPrizeName, language)
                        Text(
                            translatedPrize.ifBlank { "—" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (translatedPrize != page.grandPrizeName && page.grandPrizeName.isNotBlank()) {
                            Text(
                                page.grandPrizeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            )
                        }
                        page.grandPrizeMeta.forEach { line ->
                            Text(
                                line,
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
                                    HvDictionary.equipTerm(group.title, language),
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
                        if (page.drawTimerText.isNotBlank()) {
                            Text(
                                page.drawTimerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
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
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { showBuyConfirm = true },
                                enabled = !state.isSubmitting && ticketCount > 0 && page.postToken.isNotBlank(),
                            ) {
                                Text(stringResource(R.string.sub_lot_buy_tickets))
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
                                ListItem(
                                    headlineContent = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    trailingContent = { Text(prize, style = MaterialTheme.typography.bodySmall) },
                                )
                                if (idx < page.secondaryPrizes.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // Prev / Next / Today Lottery navigation
                if (page.prevLotteryUrl != null || page.nextLotteryUrl != null || page.todayLotteryUrl != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OutlinedButton(
                            onClick = { page.prevLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                            enabled = page.prevLotteryUrl != null && !state.isLoading,
                        ) {
                            Text(stringResource(R.string.sub_lot_prev))
                        }
                        OutlinedButton(
                            onClick = { page.todayLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                            enabled = page.todayLotteryUrl != null && !state.isLoading,
                        ) {
                            Text(stringResource(R.string.sub_lot_today))
                        }
                        OutlinedButton(
                            onClick = { page.nextLotteryUrl?.let { viewModel.loadUrl(it, isWeapon) } },
                            enabled = page.nextLotteryUrl != null && !state.isLoading,
                        ) {
                            Text(stringResource(R.string.sub_lot_next))
                        }
                    }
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
}

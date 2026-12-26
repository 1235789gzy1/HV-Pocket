package com.hv.pocket.feature.settings.presentation

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.hv.i18n.TrainingDictZh
import com.hv.pocket.core.service.KeepAliveController
import com.hv.pocket.feature.battle.presentation.PreBattleConfirmDialog
import com.hv.pocket.feature.character.domain.DaemonScheduleHelper
import com.hv.pocket.feature.news.data.EncounterStatus
import com.hv.pocket.feature.news.presentation.DawnRewardCard
import com.hv.pocket.feature.news.presentation.EncounterCheckControls
import com.hv.pocket.navigation.MainViewModel
import com.hv.pocket.navigation.Screen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DaemonSettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val mailState by viewModel.mailMonitorState.collectAsStateWithLifecycle()
    val monsterLabState by viewModel.monsterLabMonitorState.collectAsStateWithLifecycle()
    val watchedTraining by viewModel.watchedTrainingSnapshot.collectAsStateWithLifecycle()
    val preBattleCheck by mainViewModel.preBattleCheck.collectAsStateWithLifecycle()
    val isEnteringEncounter by mainViewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    var showEncounterPreBattle by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var batteryWhitelisted by remember {
        mutableStateOf(KeepAliveController.isIgnoringBatteryOptimizations(context))
    }

    LaunchedEffect(Unit) {
        viewModel.refreshWatchedTrainingSnapshot()
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryWhitelisted = KeepAliveController.isIgnoringBatteryOptimizations(context)
                viewModel.refreshWatchedTrainingSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateTimeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.daemon_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── 卡片 1：前台守护进程与电池白名单 ───────────────────────────────
            DaemonCard(
                icon = Icons.Outlined.NotificationsActive,
                title = stringResource(R.string.daemon_service_section),
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.settings_keep_alive_title),
                    subtitle = stringResource(R.string.settings_keep_alive_subtitle),
                    checked = prefs.keepAliveEnabled,
                    onCheckedChange = { viewModel.setKeepAliveEnabled(it) },
                )
                if (prefs.keepAliveEnabled) {
                    Text(
                        text = stringResource(R.string.settings_keep_alive_oem_tip),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Outlined.BatteryChargingFull,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.settings_battery_whitelist_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = stringResource(
                                if (batteryWhitelisted) R.string.settings_battery_whitelist_on
                                else R.string.settings_battery_whitelist_off,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(KeepAliveController.createBatteryOptimizationIntent(context))
                            }.onFailure {
                                runCatching {
                                    context.startActivity(KeepAliveController.createBatterySettingsFallbackIntent())
                                }
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (batteryWhitelisted) R.string.settings_battery_badge_on
                                else R.string.settings_battery_badge_off,
                            ),
                        )
                    }
                }
            }

            // ── 卡片 2：莫古力新邮件监控（默认 30 分钟） ─────────────────────────
            DaemonCard(
                icon = Icons.Outlined.Mail,
                title = stringResource(R.string.daemon_mail_title),
                badgeText = if (mailState.unreadCount > 0) {
                    stringResource(R.string.daemon_mail_unread_badge, mailState.unreadCount)
                } else null,
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.daemon_mail_enable),
                    subtitle = stringResource(R.string.daemon_mail_subtitle),
                    checked = prefs.daemonMailEnabled,
                    onCheckedChange = { viewModel.setDaemonMailEnabled(it) },
                )
                if (prefs.daemonMailEnabled) {
                    IntervalChipSelector(
                        label = stringResource(R.string.daemon_interval_label),
                        options = listOf(5, 15, 30, 60),
                        selectedMinutes = prefs.daemonMailIntervalMin,
                        onSelect = { viewModel.setDaemonMailIntervalMin(it) },
                    )
                    DaemonToggleRow(
                        title = stringResource(R.string.daemon_mail_popup_title),
                        subtitle = stringResource(R.string.daemon_mail_popup_subtitle),
                        checked = prefs.daemonMailInAppPopup,
                        onCheckedChange = { viewModel.setDaemonMailInAppPopup(it) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val lastStr = if (mailState.lastCheckedAtMillis > 0L) {
                            stringResource(R.string.daemon_last_checked, timeFmt.format(Date(mailState.lastCheckedAtMillis)))
                        } else {
                            stringResource(R.string.daemon_never_checked)
                        }
                        Text(
                            text = lastStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { viewModel.checkMailNow() },
                            enabled = !mailState.isChecking,
                        ) {
                            if (mailState.isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(stringResource(R.string.daemon_check_now))
                        }
                    }
                }
            }

            // ── 卡片 3：随机遭遇战与新的一天（默认 10 分钟） ──────────────────────
            DaemonCard(
                icon = Icons.Outlined.Notifications,
                title = stringResource(R.string.daemon_encounter_title),
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.settings_encounter_monitor),
                    subtitle = stringResource(R.string.settings_encounter_monitor_subtitle),
                    checked = newsState.autoCheckEnabled,
                    onCheckedChange = { viewModel.setEncounterAutoCheckEnabled(it) },
                )
                if (newsState.autoCheckEnabled) {
                    IntervalChipSelector(
                        label = stringResource(R.string.daemon_interval_label),
                        options = listOf(5, 10, 15, 30),
                        selectedMinutes = prefs.daemonEncounterIntervalMin,
                        onSelect = { viewModel.setEncounterIntervalMinutes(it) },
                    )
                }
                EncounterCheckControls(
                    state = newsState,
                    dailyEncounterCount = prefs.effectiveEncounterDailyCount(),
                    onCheck = { viewModel.checkEncounterNow() },
                )
                newsState.currentEncounter?.let { encounter ->
                    val isInvalid = encounter.status == EncounterStatus.INVALIDATED
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isInvalid) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.encounter_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = timeFmt.format(Date(encounter.discoveredAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Text(
                                text = stringResource(R.string.encounter_cached_key, encounter.encounterKey),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            if (isInvalid) {
                                Text(
                                    text = stringResource(R.string.encounter_unavailable),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Button(
                                onClick = { showEncounterPreBattle = true },
                                enabled = !isEnteringEncounter,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    stringResource(
                                        if (isInvalid) R.string.encounter_retry_enter else R.string.encounter_enter,
                                    ),
                                )
                            }
                        }
                    }
                }
                newsState.latestDawnReward?.let { DawnRewardCard(it) }
            }

            // ── 卡片 4：角色训练监控（自动 3 次校准 / 固定间隔） ────────────────────
            DaemonCard(
                icon = Icons.Outlined.FitnessCenter,
                title = stringResource(R.string.daemon_training_title),
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.daemon_training_enable),
                    subtitle = stringResource(R.string.daemon_training_subtitle),
                    checked = prefs.daemonTrainingEnabled,
                    onCheckedChange = { viewModel.setDaemonTrainingEnabled(it) },
                )
                if (prefs.daemonTrainingEnabled) {
                    val isAutoMode = prefs.daemonTrainingIntervalMin == 0
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.daemon_training_mode_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = isAutoMode,
                                onClick = { viewModel.setDaemonTrainingIntervalMin(0) },
                                label = {
                                    Text(
                                        stringResource(R.string.daemon_training_mode_auto),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                            listOf(5, 15, 30, 60).forEach { min ->
                                FilterChip(
                                    selected = prefs.daemonTrainingIntervalMin == min,
                                    onClick = { viewModel.setDaemonTrainingIntervalMin(min) },
                                    label = {
                                        Text(
                                            stringResource(R.string.daemon_interval_minutes, min),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (isAutoMode) {
                        val (activeName, finishAt) = watchedTraining
                        if (!activeName.isNullOrBlank() && finishAt > 0L) {
                            val now = System.currentTimeMillis()
                            val points = remember(finishAt) {
                                DaemonScheduleHelper.computeTrainingCalibrationPoints(now, finishAt)
                            }
                            val pointsText = points.joinToString(" → ") { timeFmt.format(Date(it)) }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.daemon_training_active_label,
                                            TrainingDictZh.displayName(activeName, prefs.language),
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (pointsText.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.daemon_training_checkpoints, pointsText),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.daemon_training_auto_idle_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(
                                R.string.daemon_training_fixed_hint,
                                prefs.daemonTrainingIntervalMin,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ── 卡片 5：彩票开奖监控（默认 UTC 00:00 & UTC 12:00） ────────────────
            DaemonCard(
                icon = Icons.Outlined.Casino,
                title = stringResource(R.string.daemon_lottery_title),
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.daemon_lottery_enable),
                    subtitle = stringResource(R.string.daemon_lottery_subtitle),
                    checked = prefs.daemonLotteryEnabled,
                    onCheckedChange = { viewModel.setDaemonLotteryEnabled(it) },
                )
                if (prefs.daemonLotteryEnabled) {
                    val presets = listOf(
                        "0,12" to stringResource(R.string.daemon_lottery_utc_0_12),
                        "0" to stringResource(R.string.daemon_lottery_utc_0),
                        "12" to stringResource(R.string.daemon_lottery_utc_12),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        presets.forEach { (csv, label) ->
                            FilterChip(
                                selected = prefs.daemonLotteryUtcHours == csv,
                                onClick = { viewModel.setDaemonLotteryUtcHours(csv) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    val nextUtcMs = remember(prefs.daemonLotteryUtcHours) {
                        DaemonScheduleHelper.nextLotteryUtcCheckMillis(
                            System.currentTimeMillis(),
                            prefs.daemonLotteryUtcHours,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.daemon_lottery_next_check, timeFmt.format(Date(nextUtcMs))),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = { viewModel.refreshLotteryNow() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.daemon_check_now))
                        }
                    }
                }
            }

            // ── 卡片 6：怪物实验室收礼监控（默认 8 小时，约距上次收礼 24h 刷新） ────
            DaemonCard(
                icon = Icons.Outlined.Pets,
                title = stringResource(R.string.daemon_monster_lab_title),
            ) {
                DaemonToggleRow(
                    title = stringResource(R.string.daemon_monster_lab_enable),
                    subtitle = stringResource(R.string.daemon_monster_lab_subtitle),
                    checked = prefs.daemonMonsterLabEnabled,
                    onCheckedChange = { viewModel.setDaemonMonsterLabEnabled(it) },
                )
                if (prefs.daemonMonsterLabEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.daemon_interval_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(4, 8, 12, 24).forEach { hours ->
                                FilterChip(
                                    selected = prefs.daemonMonsterLabIntervalHours == hours,
                                    onClick = { viewModel.setDaemonMonsterLabIntervalHours(hours) },
                                    label = {
                                        Text(
                                            stringResource(R.string.daemon_monster_lab_interval_hours, hours),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                            }
                        }
                    }
                    val giftInfoText = if (monsterLabState.lastGiftAtMillis > 0L) {
                        val lastGiftStr = dateTimeFmt.format(Date(monsterLabState.lastGiftAtMillis))
                        val nextGiftStr = dateTimeFmt.format(
                            Date(monsterLabState.lastGiftAtMillis + com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorManager.GIFT_COOLDOWN_MS),
                        )
                        stringResource(R.string.daemon_monster_lab_last_gift, lastGiftStr, nextGiftStr)
                    } else {
                        stringResource(R.string.daemon_monster_lab_no_gift)
                    }
                    Text(
                        text = giftInfoText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val lastStr = if (monsterLabState.lastCheckedAtMillis > 0L) {
                            stringResource(R.string.daemon_last_checked, timeFmt.format(Date(monsterLabState.lastCheckedAtMillis)))
                        } else {
                            stringResource(R.string.daemon_never_checked)
                        }
                        Text(
                            text = lastStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { viewModel.checkMonsterLabNow() },
                            enabled = !monsterLabState.isChecking,
                        ) {
                            if (monsterLabState.isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(stringResource(R.string.daemon_check_now))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showEncounterPreBattle) {
        PreBattleConfirmDialog(
            title = stringResource(R.string.encounter_title),
            details = stringResource(R.string.encounter_prebattle_details),
            isEntering = isEnteringEncounter,
            checkState = preBattleCheck,
            onRequestLoad = { force -> mainViewModel.loadPreBattleCheck(force) },
            onQuickRepair = { mainViewModel.quickRepairEquipped() },
            onNavigateToRepair = {
                showEncounterPreBattle = false
                navController.navigate(Screen.BazaarArmory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onNavigateToInventory = {
                showEncounterPreBattle = false
                navController.navigate(Screen.CharacterInventory.route) {
                    popUpTo(Screen.CharacterStats.route) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDismiss = { showEncounterPreBattle = false },
            onConfirm = {
                showEncounterPreBattle = false
                mainViewModel.enterCachedEncounterFromNotification {
                    Toast.makeText(
                        context,
                        context.getString(R.string.encounter_enter_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }
}

@Composable
private fun DaemonCard(
    icon: ImageVector,
    title: String,
    badgeText: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun DaemonToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntervalChipSelector(
    label: String,
    options: List<Int>,
    selectedMinutes: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { min ->
                FilterChip(
                    selected = selectedMinutes == min,
                    onClick = { onSelect(min) },
                    label = {
                        Text(
                            stringResource(R.string.daemon_interval_minutes, min),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                )
            }
        }
    }
}

package com.hv.pocket.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.BuildConfig
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.service.KeepAliveController
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.feature.battle.presentation.BattleSettingsFullScreenHost
import com.hv.pocket.feature.news.presentation.DawnRewardCard
import com.hv.pocket.feature.news.presentation.EncounterCheckControls
import com.hv.pocket.navigation.Screen

private val PING_OK_COLOR = Color(0xFF4CAF50)
private val PING_WARN_COLOR = Color(0xFFFFB300)
private val PING_ERR_COLOR = Color(0xFFEF5350)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHomeScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val pingState by viewModel.pingState.collectAsStateWithLifecycle()
    val battleRules by viewModel.battleRules.collectAsStateWithLifecycle()
    val isekaiBattleRules by viewModel.isekaiBattleRules.collectAsStateWithLifecycle()
    val battleMacros by viewModel.battleMacros.collectAsStateWithLifecycle()
    val equippedWeapon by viewModel.equippedWeapon.collectAsStateWithLifecycle()
    val carriedBattleItems by viewModel.carriedBattleItems.collectAsStateWithLifecycle()
    val skillCatalog by viewModel.skillCatalog.collectAsStateWithLifecycle()
    var showBattleSettingsPage by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLandscape = LocalIsLandscape.current
    var batteryWhitelisted by remember {
        mutableStateOf(KeepAliveController.isIgnoringBatteryOptimizations(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryWhitelisted = KeepAliveController.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ── 卡片 1：账号与后台提醒 ─────────────────────────────────────────────────
    val accountSection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_group_account),
            icon = Icons.Outlined.AccountCircle,
        ) {
            SettingsNavRow(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.settings_account),
                subtitle = stringResource(R.string.settings_account_subtitle),
                onClick = { navController.navigate(Screen.SettingsAccount.route) },
            )
            SettingsCardDivider()
            SettingsNavRow(
                icon = Icons.Outlined.NotificationsActive,
                title = stringResource(R.string.daemon_settings_title),
                subtitle = stringResource(R.string.daemon_settings_entry_subtitle),
                trailingBadge = stringResource(
                    if (prefs.keepAliveEnabled) R.string.daemon_badge_running
                    else R.string.daemon_badge_idle,
                ),
                trailingBadgeColor = if (prefs.keepAliveEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { navController.navigate(Screen.SettingsDaemon.route) },
            )
            newsState.latestDawnReward?.let { dawn ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    DawnRewardCard(dawn)
                }
            }
        }
    }

    // ── 卡片 2：游戏与战斗 ─────────────────────────────────────────────────────
    val gameplaySection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_group_gameplay),
            icon = Icons.Outlined.SportsEsports,
        ) {
            SettingsNavRow(
                icon = Icons.Outlined.Tune,
                title = stringResource(R.string.battle_settings_title),
                subtitle = stringResource(R.string.settings_battle_rules_subtitle, battleRules.count { it.enabled }),
                onClick = { showBattleSettingsPage = true },
            )
            SettingsCardDivider()
            SettingsChipRow(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.settings_buff_display),
                options = listOf(
                    "icon" to stringResource(R.string.settings_buff_icon),
                    "text" to stringResource(R.string.settings_buff_text),
                    "both" to stringResource(R.string.settings_buff_both),
                ),
                selected = prefs.battleBuffDisplay,
                onSelect = { viewModel.setBattleBuffDisplay(it) },
            )
            SettingsCardDivider()
            SettingsChipRow(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.settings_affix_display),
                options = listOf(
                    "name" to stringResource(R.string.settings_affix_name),
                    "effect" to stringResource(R.string.settings_affix_effect),
                    "both" to stringResource(R.string.settings_affix_both),
                ),
                selected = prefs.equipAffixDisplay,
                onSelect = { viewModel.setEquipAffixDisplay(it) },
            )
        }
    }

    // ── 卡片 3：外观与交互 ─────────────────────────────────────────────────────
    val appearanceSection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_group_appearance),
            icon = Icons.Outlined.ColorLens,
        ) {
            SettingsChipRow(
                icon = Icons.Outlined.Language,
                title = stringResource(R.string.settings_language),
                options = listOf(
                    "system" to stringResource(R.string.language_follow_system),
                    "zh" to "简体中文",
                    "en" to "English",
                ),
                selected = prefs.language,
                onSelect = { viewModel.setLanguage(it) },
            )
            SettingsCardDivider()
            SettingsChipRow(
                icon = Icons.Outlined.ColorLens,
                title = stringResource(R.string.settings_theme_mode),
                options = listOf(
                    "system" to stringResource(R.string.theme_system),
                    "light" to stringResource(R.string.theme_light),
                    "dark" to stringResource(R.string.theme_dark),
                ),
                selected = prefs.themeMode,
                onSelect = { viewModel.setThemeMode(it) },
            )
            SettingsCardDivider()
            SettingsChipRow(
                icon = Icons.Outlined.ScreenRotation,
                title = stringResource(R.string.settings_landscape_mode_title),
                subtitle = stringResource(
                    when (prefs.landscapeRotationMode) {
                        "camera" -> R.string.settings_landscape_mode_camera_desc
                        "off" -> R.string.settings_landscape_mode_off_desc
                        else -> R.string.settings_landscape_mode_native_desc
                    },
                ),
                options = listOf(
                    "native" to stringResource(R.string.settings_landscape_opt_native),
                    "camera" to stringResource(R.string.settings_landscape_opt_camera),
                    "off" to stringResource(R.string.settings_landscape_opt_off),
                ),
                selected = prefs.landscapeRotationMode,
                onSelect = { viewModel.setLandscapeRotationMode(it) },
            )
            SettingsCardDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.Fullscreen,
                title = stringResource(R.string.settings_fullscreen),
                subtitle = stringResource(R.string.settings_fullscreen_subtitle),
                checked = prefs.fullscreenMode,
                onCheckedChange = { viewModel.setFullscreenMode(it) },
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                SettingsCardDivider()
                SettingsSwitchRow(
                    icon = Icons.Outlined.AutoMode,
                    title = stringResource(R.string.settings_dynamic_color),
                    subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                    checked = prefs.dynamicColor,
                    onCheckedChange = { viewModel.setDynamicColor(it) },
                )
            }
            SettingsCardDivider()
            SettingsNavRow(
                icon = Icons.Outlined.Tune,
                title = stringResource(R.string.settings_ui_layout_title),
                subtitle = stringResource(R.string.settings_ui_layout_subtitle),
                onClick = { navController.navigate(Screen.SettingsUiLayout.route) },
            )
        }
    }

    // ── 卡片 4：网络与通讯（含手动不限次延迟检测） ────────────────────────────
    val networkSection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_group_network),
            icon = Icons.Outlined.Router,
        ) {
            HvEndpointWithPingSection(
                currentUrl = prefs.hvBaseUrl,
                pingTimeoutMs = prefs.pingTimeoutMs,
                pingState = pingState,
                onSave = { viewModel.setHvBaseUrl(it) },
                onPingTimeoutChange = { viewModel.setPingTimeoutMs(it) },
                onPing = { url, timeoutMs -> viewModel.pingEndpoint(url, timeoutMs) },
            )
            SettingsCardDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.Router,
                title = stringResource(R.string.settings_proxy),
                subtitle = if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
                    val isZhUi = com.hv.pocket.core.hv.HvDictionary.isZh(prefs.language)
                    val targets = com.hv.pocket.core.network.ProxyTarget.parseScope(prefs.proxyScope)
                    val scopeLabel = if (targets.isEmpty()) {
                        if (isZhUi) "全部直连" else "Direct"
                    } else {
                        buildList {
                            if (com.hv.pocket.core.network.ProxyTarget.HV in targets) add("HV")
                            if (com.hv.pocket.core.network.ProxyTarget.EH in targets) add("EH")
                            if (com.hv.pocket.core.network.ProxyTarget.JPXP in targets) add("JPXP")
                            if (com.hv.pocket.core.network.ProxyTarget.UPDATE in targets) add(if (isZhUi) "更新" else "Update")
                        }.joinToString(" + ")
                    }
                    "${prefs.proxyType.uppercase()} · ${prefs.proxyHost}:${prefs.proxyPort} ($scopeLabel)"
                } else {
                    stringResource(R.string.proxy_disabled)
                },
                checked = prefs.proxyEnabled,
                onCheckedChange = { enabled ->
                    viewModel.saveProxy(enabled, prefs.proxyType, prefs.proxyHost, prefs.proxyPort, prefs.proxyUser, prefs.proxyPass)
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, end = 14.dp, bottom = 10.dp),
            ) {
                OutlinedButton(
                    onClick = { navController.navigate(Screen.SettingsProxy.route) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
                            stringResource(R.string.proxy_tap_to_edit)
                        } else {
                            stringResource(R.string.proxy_configure)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    // ── 卡片 5：数据备份与同步（本地 JSON + WebDAV） ──────────────────────────
    val backupSection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_backup_title),
            icon = Icons.Outlined.CloudSync,
        ) {
            SettingsNavRow(
                icon = Icons.Outlined.CloudSync,
                title = stringResource(R.string.settings_backup_title),
                subtitle = stringResource(R.string.settings_backup_subtitle),
                onClick = { navController.navigate(Screen.SettingsBackup.route) },
            )
        }
    }

    // ── 卡片 6：关于 ───────────────────────────────────────────────────────────
    val aboutSection: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_group_about),
            icon = Icons.Outlined.Info,
        ) {
            SettingsNavRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.settings_about),
                subtitle = "HV Pocket v${BuildConfig.VERSION_NAME}",
                onClick = { navController.navigate(Screen.SettingsAbout.route) },
            )
            SettingsCardDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.SystemUpdate,
                title = stringResource(R.string.about_auto_check_update_title),
                subtitle = stringResource(R.string.about_auto_check_update_subtitle),
                checked = prefs.autoCheckUpdateEnabled,
                onCheckedChange = { viewModel.setAutoCheckUpdateEnabled(it) },
            )
            SettingsCardDivider()
            SettingsNavRow(
                icon = Icons.Outlined.SystemUpdate,
                title = if (com.hv.pocket.core.hv.HvDictionary.isZh(prefs.language)) "更新通道" else "Update Channel",
                subtitle = if (prefs.updateChannel.equals("beta", ignoreCase = true)) {
                    if (com.hv.pocket.core.hv.HvDictionary.isZh(prefs.language)) "Beta 测试版（抢先体验新功能，含正式版）" else "Beta (Pre-releases + Stable)"
                } else {
                    if (com.hv.pocket.core.hv.HvDictionary.isZh(prefs.language)) "稳定版（仅推送正式版）" else "Stable (Official releases only)"
                },
                onClick = {
                    val next = if (prefs.updateChannel.equals("beta", ignoreCase = true)) "stable" else "beta"
                    viewModel.setUpdateChannel(next)
                },
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_settings)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    accountSection()
                    gameplaySection()
                    backupSection()
                    Spacer(Modifier.height(12.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    networkSection()
                    appearanceSection()
                    aboutSection()
                    Spacer(Modifier.height(12.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                accountSection()
                gameplaySection()
                networkSection()
                appearanceSection()
                backupSection()
                aboutSection()
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    BattleSettingsFullScreenHost(
        visible = showBattleSettingsPage,
        prefs = prefs,
        rules = battleRules,
        isekaiRules = isekaiBattleRules,
        macros = battleMacros,
        isInBattle = false,
        equippedWeapon = equippedWeapon,
        carriedItems = carriedBattleItems,
        skillCatalog = skillCatalog,
        onSetBuffDisplay = { viewModel.setBattleBuffDisplay(it) },
        onSetShowHitEffects = { viewModel.setBattleShowHitEffects(it) },
        onSetShowSpikeHitEffects = { viewModel.setBattleShowSpikeHitEffects(it) },
        onSetShowMonsterHp = { viewModel.setBattleShowMonsterHp(it) },
        onSetShortenMonsterHpBars = { viewModel.setBattleShortenMonsterHpBars(it) },
        onSetQuickBarAutoCompact = { viewModel.setBattleQuickBarAutoCompact(it) },
        onSetRiddleAlert = { viewModel.setBattleRiddleAlert(it) },
        onSetPipAutoEnter = { viewModel.setBattlePipAutoEnter(it) },
        onSetDisableSparkAlert = { viewModel.setBattleDisableSparkAlert(it) },
        onSetShowLogDrawer = { viewModel.setBattleShowLogDrawer(it) },
        onSetShowSlot = { slot, enabled ->
            when (slot) {
                BattleModuleSlot.STATUS_BAR -> viewModel.setBattleShowStatusBar(enabled)
                BattleModuleSlot.ENEMY_LIST -> viewModel.setBattleShowEnemyList(enabled)
                BattleModuleSlot.LOG_DRAWER -> viewModel.setBattleShowLogDrawer(enabled)
                BattleModuleSlot.CUSTOM_BAR -> viewModel.setBattleShowCustomBar(enabled)
                BattleModuleSlot.QUICK_BAR -> viewModel.setBattleShowQuickBar(enabled)
                BattleModuleSlot.ACTION_BAR -> viewModel.setBattleShowActionBar(enabled)
            }
        },
        onSetLayoutOrder = { viewModel.setBattleLayoutOrder(it) },
        onSetShortcutLayout = { cols, rows -> viewModel.setBattleShortcutLayout(cols, rows) },
        onToggleRule = { id, enabled, isIsekai -> viewModel.toggleBattleRule(id, enabled, isIsekai) },
        onMoveRule = { id, delta, isIsekai -> viewModel.moveBattleRule(id, delta, isIsekai) },
        onReorderRule = { fromId, toId, isIsekai -> viewModel.reorderBattleRule(fromId, toId, isIsekai) },
        onDeleteRule = { id, isIsekai -> viewModel.deleteBattleRule(id, isIsekai) },
        onSaveRule = { rule, isIsekai -> viewModel.saveBattleRule(rule, isIsekai) },
        onSaveRulesBatch = { rules, isIsekai -> viewModel.saveBattleRulesBatch(rules, isIsekai) },
        onImportRules = { raw, isIsekai, overwrite, forceKind, cb ->
            viewModel.importBattleRules(raw, isIsekai, overwrite, forceKind, cb)
        },
        onSyncWorlds = { fromIsekai, overwrite, onDone -> viewModel.syncBattleRulesBetweenWorlds(fromIsekai, overwrite, onDone) },
        onToggleMacro = { id, enabled -> viewModel.toggleBattleMacro(id, enabled) },
        onMoveMacro = { id, delta -> viewModel.moveBattleMacro(id, delta) },
        onDeleteMacro = { id -> viewModel.deleteBattleMacro(id) },
        onSaveMacro = { macro -> viewModel.saveBattleMacro(macro) },
        onImportMacros = { raw, cb -> viewModel.importBattleMacros(raw, cb) },
        onResetMacros = { viewModel.resetBattleMacros() },
        onClose = { showBattleSettingsPage = false },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Unified Settings Card & Row Components
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            content()
        }
    }
}

@Composable
private fun SettingsCardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    trailingBadgeColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingBadge != null) {
            Text(
                text = trailingBadge,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = trailingBadgeColor,
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsChipRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (code, label) ->
                FilterChip(
                    selected = selected == code,
                    onClick = { onSelect(code) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// HV 通讯地址 + 手动延迟检测（不限次数）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun HvEndpointWithPingSection(
    currentUrl: String,
    pingTimeoutMs: Long,
    pingState: EndpointPingUiState,
    onSave: (String) -> Unit,
    onPingTimeoutChange: (Long) -> Unit,
    onPing: (String, Long) -> Unit,
) {
    val normalizedCurrent = AppPreferences.normalizeHvBaseUrl(currentUrl)
    var draftUrl by remember(normalizedCurrent) { mutableStateOf(normalizedCurrent) }
    var draftTimeoutText by remember(pingTimeoutMs) { mutableStateOf(pingTimeoutMs.toString()) }
    val parsedTimeoutMs = draftTimeoutText.toLongOrNull()?.coerceIn(500L, 60_000L) ?: pingTimeoutMs
    val normalizedDraft = AppPreferences.normalizeHvBaseUrl(draftUrl)
    val isValid = Regex("""^https?://[A-Za-z0-9.\-]+(:\d+)?(/[^\s]*)?$""").matches(normalizedDraft)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_hv_endpoint_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.settings_hv_endpoint_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draftUrl,
                onValueChange = { draftUrl = it },
                placeholder = { Text("https://hentaiverse.org") },
                isError = draftUrl.isNotBlank() && !isValid,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            // 手动触发延迟检测（不限制点击次数）
            FilledTonalButton(
                onClick = {
                    val timeoutToUse = draftTimeoutText.toLongOrNull()?.coerceIn(500L, 60_000L) ?: AppPreferences.DEFAULT_PING_TIMEOUT_MS
                    if (timeoutToUse != pingTimeoutMs) onPingTimeoutChange(timeoutToUse)
                    draftTimeoutText = timeoutToUse.toString()
                    onPing(normalizedDraft, timeoutToUse)
                },
                enabled = draftUrl.isNotBlank() && isValid,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                if (pingState.isPinging) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.settings_ping_btn), style = MaterialTheme.typography.labelMedium)
                }
            }
            Button(
                onClick = {
                    onSave(normalizedDraft)
                    draftUrl = normalizedDraft
                },
                enabled = draftUrl.isNotBlank() && isValid && !normalizedDraft.equals(normalizedCurrent, ignoreCase = true),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.common_save), style = MaterialTheme.typography.labelMedium)
            }
        }

        // 测速超时设置（默认 6000ms，超时直接丢弃请求）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draftTimeoutText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(5)
                    draftTimeoutText = digits
                    digits.toLongOrNull()?.takeIf { it in 500L..60_000L }?.let { validMs ->
                        onPingTimeoutChange(validMs)
                    }
                },
                label = { Text(stringResource(R.string.settings_ping_timeout_label), style = MaterialTheme.typography.labelSmall) },
                suffix = { Text("ms", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            listOf(3000L, 6000L, 10000L).forEach { preset ->
                FilterChip(
                    selected = parsedTimeoutMs == preset,
                    onClick = {
                        draftTimeoutText = preset.toString()
                        onPingTimeoutChange(preset)
                    },
                    label = { Text("${preset / 1000}s", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        pingState.lastResult?.let { res ->
            val (badgeColor, summaryText) = when {
                res.timedOut -> PING_ERR_COLOR to stringResource(R.string.settings_ping_timeout)
                !res.success -> PING_ERR_COLOR to stringResource(
                    R.string.settings_ping_failed,
                    res.error ?: "HTTP ${res.statusCode}",
                )
                (res.latencyMs ?: 9999L) <= 300L -> PING_OK_COLOR to stringResource(
                    R.string.settings_ping_fast,
                    res.latencyMs ?: 0L,
                    res.statusCode ?: 0,
                )
                (res.latencyMs ?: 9999L) <= 600L -> PING_WARN_COLOR to stringResource(
                    R.string.settings_ping_medium,
                    res.latencyMs ?: 0L,
                    res.statusCode ?: 0,
                )
                else -> PING_ERR_COLOR to stringResource(
                    R.string.settings_ping_slow,
                    res.latencyMs ?: 0L,
                    res.statusCode ?: 0,
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "#${pingState.testCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

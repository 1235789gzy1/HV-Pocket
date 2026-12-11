package com.hentaiverse.app.feature.settings.presentation

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.BattleModuleSlot
import com.hentaiverse.app.core.service.KeepAliveController
import com.hentaiverse.app.feature.battle.presentation.BattleSettingsFullScreenHost
import com.hentaiverse.app.feature.news.presentation.DawnRewardCard
import com.hentaiverse.app.feature.news.presentation.EncounterCheckControls
import com.hentaiverse.app.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHomeScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val battleRules by viewModel.battleRules.collectAsStateWithLifecycle()
    val battleMacros by viewModel.battleMacros.collectAsStateWithLifecycle()
    val equippedWeapon by viewModel.equippedWeapon.collectAsStateWithLifecycle()
    val carriedBattleItems by viewModel.carriedBattleItems.collectAsStateWithLifecycle()
    val skillCatalog by viewModel.skillCatalog.collectAsStateWithLifecycle()
    var showBattleSettingsPage by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {

            // ══ 账号 ══════════════════════════════════════════════════════════
            SettingsGroupHeader(stringResource(R.string.settings_group_account))
            SettingsNavigationItem(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.settings_account),
                subtitle = stringResource(R.string.settings_account_subtitle),
                onClick = { navController.navigate(Screen.SettingsAccount.route) },
            )

            // 遭遇战 / 每日奖励 自动检测开关
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_encounter_monitor)) },
                supportingContent = {
                    Text(
                        stringResource(R.string.settings_encounter_monitor_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.Notifications, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Switch(
                        checked = newsState.autoCheckEnabled,
                        onCheckedChange = { viewModel.setEncounterAutoCheckEnabled(it) },
                    )
                },
            )

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EncounterCheckControls(newsState) { viewModel.checkEncounterNow() }
                newsState.latestDawnReward?.let { DawnRewardCard(it) }
            }

            // 后台保活前景服务开关（训练完成/半小时遭遇战持续监测）
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_keep_alive_title)) },
                supportingContent = {
                    Text(
                        stringResource(R.string.settings_keep_alive_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Switch(
                        checked = prefs.keepAliveEnabled,
                        onCheckedChange = { viewModel.setKeepAliveEnabled(it) },
                    )
                },
            )

            // 忽略电池优化（防国产系统杀后台）
            ListItem(
                modifier = Modifier.clickable {
                    runCatching {
                        context.startActivity(KeepAliveController.createBatteryOptimizationIntent(context))
                    }.onFailure {
                        runCatching {
                            context.startActivity(KeepAliveController.createBatterySettingsFallbackIntent())
                        }
                    }
                },
                headlineContent = { Text(stringResource(R.string.settings_battery_whitelist_title)) },
                supportingContent = {
                    Text(
                        stringResource(
                            if (batteryWhitelisted) R.string.settings_battery_whitelist_on
                            else R.string.settings_battery_whitelist_off,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (batteryWhitelisted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.BatteryChargingFull, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Text(
                        text = stringResource(
                            if (batteryWhitelisted) R.string.settings_battery_badge_on
                            else R.string.settings_battery_badge_off,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (batteryWhitelisted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                },
            )

            if (prefs.keepAliveEnabled) {
                Text(
                    text = stringResource(R.string.settings_keep_alive_oem_tip),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // ══ 游戏与战斗 ════════════════════════════════════════════════════
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsGroupHeader(stringResource(R.string.settings_group_gameplay))

            // Enemy buff display selector (icon / text / both)
            SettingsInlineSection(title = stringResource(R.string.settings_buff_display), icon = Icons.Outlined.AutoAwesome) {
                BuffDisplaySelector(
                    current = prefs.battleBuffDisplay,
                    onSelect = { viewModel.setBattleBuffDisplay(it) },
                )
            }

            SettingsInlineSection(title = stringResource(R.string.settings_affix_display), icon = Icons.Outlined.AutoAwesome) {
                EquipAffixDisplaySelector(
                    current = prefs.equipAffixDisplay,
                    onSelect = { viewModel.setEquipAffixDisplay(it) },
                )
            }

            // 战斗界面布局、模块开关与战斗规则（独立全屏页，与战斗内右上角设置完全同步）
            SettingsNavigationItem(
                icon = Icons.Outlined.Tune,
                title = stringResource(R.string.battle_settings_title),
                subtitle = stringResource(R.string.settings_battle_rules_subtitle, battleRules.count { it.enabled }),
                onClick = { showBattleSettingsPage = true },
            )

            // ══ 外观 ══════════════════════════════════════════════════════════
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsGroupHeader(stringResource(R.string.settings_group_appearance))

            // Language inline selector
            SettingsInlineSection(title = stringResource(R.string.settings_language), icon = Icons.Outlined.Language) {
                LanguageSelector(
                    current = prefs.language,
                    onSelect = { viewModel.setLanguage(it) },
                )
            }

            // Theme mode inline selector
            SettingsInlineSection(title = stringResource(R.string.settings_theme_mode), icon = Icons.Outlined.ColorLens) {
                ThemeModeSelector(
                    current = prefs.themeMode,
                    onSelect = { viewModel.setThemeMode(it) },
                )
            }

            // Fullscreen immersive toggle (hide Android status & navigation bars)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_fullscreen)) },
                supportingContent = {
                    Text(
                        stringResource(R.string.settings_fullscreen_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.Fullscreen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingContent = {
                    Switch(
                        checked = prefs.fullscreenMode,
                        onCheckedChange = { viewModel.setFullscreenMode(it) },
                    )
                },
            )

            // Dynamic color toggle (Material You, Android 12+)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                    supportingContent = { Text(stringResource(R.string.settings_dynamic_color_subtitle), style = MaterialTheme.typography.bodySmall) },
                    leadingContent = {
                        Icon(Icons.Outlined.AutoMode, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingContent = {
                        Switch(
                            checked = prefs.dynamicColor,
                            onCheckedChange = { viewModel.setDynamicColor(it) },
                        )
                    },
                )
            }

            // 自定义界面：排序二三级菜单、首页模块排序与开关
            SettingsNavigationItem(
                icon = Icons.Outlined.Tune,
                title = "自定义界面",
                subtitle = "排序二三级菜单顺序、自定义首页模块显示与排序",
                onClick = { navController.navigate(Screen.SettingsUiLayout.route) },
            )

            // ══ 网络 ══════════════════════════════════════════════════════════
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsGroupHeader(stringResource(R.string.settings_group_network))

            // HV 通讯地址（官方主站 / alt.hentaiverse.org / 自定义反代）
            SettingsInlineSection(title = "HV 通讯地址", icon = Icons.Outlined.Language) {
                HvEndpointSelector(
                    currentUrl = prefs.hvBaseUrl,
                    onSave = { viewModel.setHvBaseUrl(it) },
                )
            }

            // Proxy inline section
            SettingsInlineSection(title = stringResource(R.string.settings_proxy), icon = Icons.Outlined.Router) {
                ProxyInlineSettings(
                    prefs = prefs,
                    onToggle = { enabled ->
                        viewModel.saveProxy(enabled, prefs.proxyType, prefs.proxyHost, prefs.proxyPort, prefs.proxyUser, prefs.proxyPass)
                    },
                    onNavigateToFull = { navController.navigate(Screen.SettingsProxy.route) },
                )
            }

            // ══ 关于 ══════════════════════════════════════════════════════════
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsGroupHeader(stringResource(R.string.settings_group_about))
            SettingsNavigationItem(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.settings_about),
                subtitle = "HentaiverseApp ${com.hentaiverse.app.BuildConfig.VERSION_NAME}",
                onClick = { navController.navigate(Screen.SettingsAbout.route) },
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    BattleSettingsFullScreenHost(
        visible = showBattleSettingsPage,
        prefs = prefs,
            rules = battleRules,
            macros = battleMacros,
            isInBattle = false,
            equippedWeapon = equippedWeapon,
            carriedItems = carriedBattleItems,
            skillCatalog = skillCatalog,
            onSetBuffDisplay = { viewModel.setBattleBuffDisplay(it) },
            onSetShowHitEffects = { viewModel.setBattleShowHitEffects(it) },
            onSetShowLogDrawer = { viewModel.setBattleShowLogDrawer(it) },
            onSetShowSlot = { slot, enabled ->
                when (slot) {
                    BattleModuleSlot.STATUS_BAR -> viewModel.setBattleShowStatusBar(enabled)
                    BattleModuleSlot.ENEMY_LIST -> viewModel.setBattleShowEnemyList(enabled)
                    BattleModuleSlot.CUSTOM_BAR -> viewModel.setBattleShowCustomBar(enabled)
                    BattleModuleSlot.QUICK_BAR -> viewModel.setBattleShowQuickBar(enabled)
                    BattleModuleSlot.ACTION_BAR -> viewModel.setBattleShowActionBar(enabled)
                }
            },
            onSetLayoutOrder = { viewModel.setBattleLayoutOrder(it) },
            onToggleRule = { id, enabled -> viewModel.toggleBattleRule(id, enabled) },
            onMoveRule = { id, delta -> viewModel.moveBattleRule(id, delta) },
            onDeleteRule = { id -> viewModel.deleteBattleRule(id) },
            onSaveRule = { rule -> viewModel.saveBattleRule(rule) },
            onImportRules = { raw, cb -> viewModel.importBattleRules(raw, cb) },
            onResetRules = { viewModel.resetBattleRules() },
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
// Language Selector
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun LanguageSelector(current: String, onSelect: (String) -> Unit) {
    val options = listOf(
        "zh" to stringResource(R.string.language_simplified_chinese),
        "en" to stringResource(R.string.language_english),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (code, label) ->
            val selected = current == code
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(code) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                     else MaterialTheme.colorScheme.surfaceVariant,
                ),
                elevation = CardDefaults.cardElevation(if (selected) 2.dp else 0.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (selected) Icon(
                        Icons.Outlined.CheckCircle, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    ) else Icon(
                        Icons.Outlined.Circle, null,
                        tint = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Theme Mode Selector
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ThemeModeSelector(current: String, onSelect: (String) -> Unit) {
    val options = listOf(
        Triple("system", Icons.Outlined.AutoMode,     stringResource(R.string.theme_system)),
        Triple("light",  Icons.Outlined.BrightnessHigh, stringResource(R.string.theme_light)),
        Triple("dark",   Icons.Outlined.Brightness4,  stringResource(R.string.theme_dark)),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (mode, icon, label) ->
            val selected = current == mode
            Card(
                modifier = Modifier.weight(1f).clickable { onSelect(mode) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                     else MaterialTheme.colorScheme.surfaceVariant,
                ),
                elevation = CardDefaults.cardElevation(if (selected) 2.dp else 0.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        icon, null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Proxy Inline Settings (quick toggle + summary)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BuffDisplaySelector(current: String, onSelect: (String) -> Unit) {
    val options = listOf(
        "icon" to stringResource(R.string.settings_buff_icon),
        "text" to stringResource(R.string.settings_buff_text),
        "both" to stringResource(R.string.settings_buff_both),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (mode, label) ->
            val selected = current == mode
            Card(
                modifier = Modifier.weight(1f).clickable { onSelect(mode) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                     else MaterialTheme.colorScheme.surfaceVariant,
                ),
                elevation = CardDefaults.cardElevation(if (selected) 2.dp else 0.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EquipAffixDisplaySelector(current: String, onSelect: (String) -> Unit) {
    val options = listOf(
        "name" to stringResource(R.string.settings_affix_name),
        "effect" to stringResource(R.string.settings_affix_effect),
        "both" to stringResource(R.string.settings_affix_both),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (mode, label) ->
            val selected = current == mode
            Card(
                modifier = Modifier.weight(1f).clickable { onSelect(mode) },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                     else MaterialTheme.colorScheme.surfaceVariant,
                ),
                elevation = CardDefaults.cardElevation(if (selected) 2.dp else 0.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Proxy Inline Settings (quick toggle + summary)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ProxyInlineSettings(
    prefs: com.hentaiverse.app.core.data.preferences.AppPreferences,
    onToggle: (Boolean) -> Unit,
    onNavigateToFull: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Enable/disable toggle row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (prefs.proxyEnabled) stringResource(R.string.proxy_enabled) else stringResource(R.string.proxy_disabled),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
                    Text(
                        "${prefs.proxyType.uppercase()}  ${prefs.proxyHost}:${prefs.proxyPort}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Switch(
                checked = prefs.proxyEnabled,
                onCheckedChange = onToggle,
            )
        }

        // Current proxy summary card
        if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateToFull),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                elevation = CardDefaults.cardElevation(0.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(stringResource(R.string.proxy_server), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text("${prefs.proxyHost}:${prefs.proxyPort}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(stringResource(R.string.proxy_tap_to_edit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f))
                }
            }
        } else {
            androidx.compose.material3.OutlinedButton(
                onClick = onNavigateToFull,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.proxy_configure))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shared composables
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingsNavigationItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Expandable settings section with inline controls (no separate navigation). */
@Composable
private fun SettingsInlineSection(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 10.dp),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        content()
    }
}

@Composable
private fun HvEndpointSelector(
    currentUrl: String,
    onSave: (String) -> Unit,
) {
    val normalizedCurrent = com.hentaiverse.app.core.data.preferences.AppPreferences.normalizeHvBaseUrl(currentUrl)
    var draftUrl by remember(normalizedCurrent) { mutableStateOf(normalizedCurrent) }
    val normalizedDraft = com.hentaiverse.app.core.data.preferences.AppPreferences.normalizeHvBaseUrl(draftUrl)
    val isValid = Regex("""^https?://[A-Za-z0-9.\-]+(:\d+)?(/[^\s]*)?$""").matches(normalizedDraft)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draftUrl,
            onValueChange = { draftUrl = it },
            placeholder = { Text("https://hentaiverse.org") },
            isError = draftUrl.isNotBlank() && !isValid,
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = {
                onSave(normalizedDraft)
                draftUrl = normalizedDraft
            },
            enabled = draftUrl.isNotBlank() && isValid && !normalizedDraft.equals(normalizedCurrent, ignoreCase = true),
        ) {
            Text(stringResource(R.string.common_save))
        }
    }
}

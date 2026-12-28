package com.hv.pocket.feature.settings.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences

/**
 * Proxy Settings — full configuration page.
 * Reached from Settings → 代理设置 → 配置代理
 *
 * Fields:
 *  • Enable/disable toggle
 *  • Proxy type: HTTP / SOCKS5
 *  • Host (text input)
 *  • Port (number input)
 *  • Username (optional)
 *  • Password (optional, masked)
 *  • [Save] button
 *  • Quick presets: (local Clash 7890)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxySettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val pingState by viewModel.pingState.collectAsStateWithLifecycle()

    // Local state for form fields
    var enabled  by remember(prefs.proxyEnabled) { mutableStateOf(prefs.proxyEnabled) }
    var type     by remember(prefs.proxyType)    { mutableStateOf(prefs.proxyType) }
    var scope    by remember(prefs.proxyScope)   { mutableStateOf(prefs.proxyScope) }
    var host     by remember(prefs.proxyHost)    { mutableStateOf(prefs.proxyHost) }
    var portStr  by remember(prefs.proxyPort)    { mutableStateOf(prefs.proxyPort.toString()) }
    var user     by remember(prefs.proxyUser)    { mutableStateOf(prefs.proxyUser) }
    var pass     by remember(prefs.proxyPass)    { mutableStateOf(prefs.proxyPass) }
    var ehBaseUrl by remember(prefs.ehBaseUrl)   { mutableStateOf(prefs.ehBaseUrl) }
    var showPass by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(true) }
    var saved    by remember { mutableStateOf(false) }

    val port = portStr.toIntOrNull() ?: 7890
    val isValid = host.isNotBlank() && port in 1..65535
    val normalizedEh = AppPreferences.normalizeEhBaseUrl(ehBaseUrl)
    val ehUrlValid = Regex("""^https?://[A-Za-z0-9.\-]+(:\d+)?(/[^\s]*)?$""").matches(normalizedEh)

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.settings_proxy)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(ip)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {

            // ── Enable toggle ─────────────────────────────────────────────────
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(stringResource(R.string.proxy_enable_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.proxy_enable_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it; saved = false })
                }
            }

            AnimatedVisibility(visible = enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    // ── Proxy type ────────────────────────────────────────────
                    Text(stringResource(R.string.proxy_type_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("http" to "HTTP", "socks5" to "SOCKS5").forEach { (code, label) ->
                            FilterChip(
                                selected = type == code,
                                onClick = { type = code; saved = false },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // ── Quick presets ─────────────────────────────────────────
                    Text(stringResource(R.string.proxy_presets), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Clash (HTTP)",  "127.0.0.1", 7890),
                            Triple("Clash (SOCKS)", "127.0.0.1", 7891),
                            Triple("v2rayN",        "127.0.0.1", 10808),
                        ).forEach { (name, h, p) ->
                            AssistChip(
                                onClick = { host = h; portStr = p.toString(); type = if (name.contains("SOCKS")) "socks5" else "http"; saved = false },
                                label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    // ── Host & Port ───────────────────────────────────────────
                    Text(stringResource(R.string.proxy_server_address), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it; saved = false },
                            label = { Text(stringResource(R.string.proxy_host)) },
                            modifier = Modifier.weight(3f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            placeholder = { Text("127.0.0.1") },
                        )
                        OutlinedTextField(
                            value = portStr,
                            onValueChange = { if (it.length <= 5) { portStr = it; saved = false } },
                            label = { Text(stringResource(R.string.proxy_port)) },
                            modifier = Modifier.weight(1.5f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = portStr.toIntOrNull()?.let { it !in 1..65535 } ?: true,
                            placeholder = { Text("7890") },
                        )
                    }

                    // ── Auth (optional) ───────────────────────────────────────
                    Text(stringResource(R.string.proxy_auth_optional), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it; saved = false },
                        label = { Text(stringResource(R.string.proxy_username)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it; saved = false },
                        label = { Text(stringResource(R.string.proxy_password)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showPass = !showPass }) {
                                Text(if (showPass) stringResource(R.string.proxy_hide) else stringResource(R.string.proxy_show))
                            }
                        },
                    )
                }
            }

            // ── 高级设置（代理作用范围：HV / EH / 两者 + 自定义 EH 通讯地址） ──────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedExpanded = !advancedExpanded }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.proxy_advanced_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HorizontalDivider(thickness = 0.5.dp)

                            // 代理范围多选（可自由点亮任意组合：HV / EH / JPX-PLUS 商店）
                            val isZh = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh") == true
                            val selectedTargets = remember(scope) {
                                com.hv.pocket.core.network.ProxyTarget.parseScope(scope)
                            }
                            fun toggleTarget(target: com.hv.pocket.core.network.ProxyTarget) {
                                val next = if (target in selectedTargets) {
                                    selectedTargets - target
                                } else {
                                    selectedTargets + target
                                }
                                scope = com.hv.pocket.core.network.ProxyTarget.serializeScope(next)
                                saved = false
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.proxy_scope_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                val activeLabels = buildList {
                                    if (com.hv.pocket.core.network.ProxyTarget.HV in selectedTargets) add(if (isZh) "HV 主站/异世界" else "HV")
                                    if (com.hv.pocket.core.network.ProxyTarget.EH in selectedTargets) add(if (isZh) "EH 站/登录" else "EH")
                                    if (com.hv.pocket.core.network.ProxyTarget.JPXP in selectedTargets) add(if (isZh) "JPX-PLUS 商店" else "JPX-PLUS Store")
                                    if (com.hv.pocket.core.network.ProxyTarget.UPDATE in selectedTargets) add(if (isZh) "更新检测" else "Update Check")
                                }
                                Text(
                                    text = if (activeLabels.isEmpty()) {
                                        if (isZh) "当前未点亮任何项目（所有流量均直连），点亮下方按钮以选择走代理的流量。"
                                        else "No targets selected (all traffic goes direct). Tap chips below to route traffic through proxy."
                                    } else {
                                        if (isZh) "点亮按钮自由组合走代理的流量，当前已启用：${activeLabels.joinToString("、")}（未点亮的直连）。"
                                        else "Tap chips to toggle proxied traffic. Active: ${activeLabels.joinToString(", ")} (others direct)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(
                                        com.hv.pocket.core.network.ProxyTarget.HV to (if (isZh) "HV 主站/异世界" else "HV"),
                                        com.hv.pocket.core.network.ProxyTarget.EH to (if (isZh) "EH 站 / 登录" else "EH / Login"),
                                        com.hv.pocket.core.network.ProxyTarget.JPXP to (if (isZh) "JPX-PLUS 商店" else "JPX-PLUS Store"),
                                        com.hv.pocket.core.network.ProxyTarget.UPDATE to (if (isZh) "更新检测" else "Update Check"),
                                    ).forEach { (target, label) ->
                                        FilterChip(
                                            selected = target in selectedTargets,
                                            onClick = { toggleTarget(target) },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp)

                            // 自定义 EH 通讯地址（用于新闻、Hath 能力、货币交易等 e-hentai.org 接口）
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(stringResource(R.string.proxy_eh_endpoint_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    if (!normalizedEh.equals(AppPreferences.DEFAULT_EH_BASE_URL, ignoreCase = true)) {
                                        TextButton(
                                            onClick = { ehBaseUrl = AppPreferences.DEFAULT_EH_BASE_URL; saved = false },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            modifier = Modifier.height(26.dp),
                                        ) {
                                            Text(stringResource(R.string.proxy_restore_default), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.proxy_eh_endpoint_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = ehBaseUrl,
                                        onValueChange = { ehBaseUrl = it; saved = false },
                                        placeholder = { Text(AppPreferences.DEFAULT_EH_BASE_URL) },
                                        isError = ehBaseUrl.isNotBlank() && !ehUrlValid,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalButton(
                                        onClick = { viewModel.pingEndpoint(normalizedEh) },
                                        enabled = ehBaseUrl.isNotBlank() && ehUrlValid,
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
                                }
                                pingState.lastResult?.takeIf { it.url.equals(normalizedEh, ignoreCase = true) }?.let { res ->
                                    Text(
                                        text = when {
                                            res.timedOut -> stringResource(
                                                R.string.proxy_eh_ping_timeout,
                                                pingState.testCount,
                                            )
                                            res.success -> stringResource(
                                                R.string.proxy_eh_ping_ok,
                                                pingState.testCount,
                                                res.latencyMs ?: 0L,
                                                res.statusCode ?: 0,
                                            )
                                            else -> stringResource(
                                                R.string.proxy_eh_ping_fail,
                                                pingState.testCount,
                                                res.error ?: "HTTP ${res.statusCode}",
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (res.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Save button ───────────────────────────────────────────────────
            Button(
                onClick = {
                    viewModel.saveProxy(
                        enabled = enabled,
                        type = type,
                        host = host,
                        port = port,
                        user = user,
                        pass = pass,
                        scope = scope,
                        ehBaseUrl = normalizedEh,
                    )
                    ehBaseUrl = normalizedEh
                    saved = true
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = (!enabled || isValid) && (ehBaseUrl.isBlank() || ehUrlValid),
            ) {
                Text(if (saved) "✓  ${stringResource(R.string.common_saved)}" else stringResource(R.string.common_save),
                     style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }

            // Note
            Text(
                stringResource(R.string.proxy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}

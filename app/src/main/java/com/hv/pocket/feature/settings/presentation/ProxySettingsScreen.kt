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

                            // 代理范围选择（HV / EH / 两者）
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.proxy_scope_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(
                                        when (scope) {
                                            "hv" -> R.string.proxy_scope_hv_desc
                                            "eh" -> R.string.proxy_scope_eh_desc
                                            else -> R.string.proxy_scope_both_desc
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "both" to stringResource(R.string.proxy_scope_opt_both),
                                        "hv" to stringResource(R.string.proxy_scope_opt_hv),
                                        "eh" to stringResource(R.string.proxy_scope_opt_eh),
                                    ).forEach { (code, label) ->
                                        FilterChip(
                                            selected = scope == code,
                                            onClick = { scope = code; saved = false },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.weight(1f),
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

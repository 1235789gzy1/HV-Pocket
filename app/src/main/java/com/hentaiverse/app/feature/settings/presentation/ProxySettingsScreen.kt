package com.hentaiverse.app.feature.settings.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.hentaiverse.app.R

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

    // Local state for form fields
    var enabled  by remember(prefs.proxyEnabled) { mutableStateOf(prefs.proxyEnabled) }
    var type     by remember(prefs.proxyType)    { mutableStateOf(prefs.proxyType) }
    var host     by remember(prefs.proxyHost)    { mutableStateOf(prefs.proxyHost) }
    var portStr  by remember(prefs.proxyPort)    { mutableStateOf(prefs.proxyPort.toString()) }
    var user     by remember(prefs.proxyUser)    { mutableStateOf(prefs.proxyUser) }
    var pass     by remember(prefs.proxyPass)    { mutableStateOf(prefs.proxyPass) }
    var showPass by remember { mutableStateOf(false) }
    var saved    by remember { mutableStateOf(false) }

    val port = portStr.toIntOrNull() ?: 7890
    val isValid = host.isNotBlank() && port in 1..65535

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

            // ── Save button ───────────────────────────────────────────────────
            Button(
                onClick = {
                    viewModel.saveProxy(enabled, type, host, port, user, pass)
                    saved = true
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !enabled || isValid,
            ) {
                Text(if (saved) "✓  ${stringResource(R.string.common_save)}d" else stringResource(R.string.common_save),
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

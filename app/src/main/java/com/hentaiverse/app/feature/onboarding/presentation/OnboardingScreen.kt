package com.hentaiverse.app.feature.onboarding.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hentaiverse.app.R

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val restoreState by viewModel.restoreState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showWebDavRestoreDialog by remember { mutableStateOf(false) }
    var webdavUrl by remember(prefs.webdavUrl) { mutableStateOf(prefs.webdavUrl) }
    var webdavUser by remember(prefs.webdavUser) { mutableStateOf(prefs.webdavUser) }
    var webdavPass by remember(prefs.webdavPass) { mutableStateOf(prefs.webdavPass) }
    var webdavFileName by remember(prefs.webdavFileName) { mutableStateOf(prefs.webdavFileName.ifBlank { "hentaiverse_backup.zip" }) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error(context.getString(R.string.backup_err_read_file))
        }.onSuccess { bytes ->
            viewModel.restoreFromLocalBytes(bytes)
        }
    }

    var hvBaseUrl    by remember(prefs.hvBaseUrl)    { mutableStateOf(prefs.hvBaseUrl) }
    var proxyEnabled by remember(prefs.proxyEnabled) { mutableStateOf(prefs.proxyEnabled) }
    var proxyType    by remember(prefs.proxyType)    { mutableStateOf(prefs.proxyType) }
    var proxyHost    by remember(prefs.proxyHost)    { mutableStateOf(prefs.proxyHost.ifBlank { "127.0.0.1" }) }
    var proxyPortStr by remember(prefs.proxyPort)    { mutableStateOf(prefs.proxyPort.toString()) }
    var proxyUser    by remember(prefs.proxyUser)    { mutableStateOf(prefs.proxyUser) }
    var proxyPass    by remember(prefs.proxyPass)    { mutableStateOf(prefs.proxyPass) }
    var showAuth     by remember { mutableStateOf(false) }
    var showPass     by remember { mutableStateOf(false) }

    val port = proxyPortStr.toIntOrNull() ?: 7890
    val normalizedEndpoint = com.hentaiverse.app.core.data.preferences.AppPreferences.normalizeHvBaseUrl(hvBaseUrl)
    val isEndpointValid = Regex("""^https?://[A-Za-z0-9.\-]+(:\d+)?(/[^\s]*)?$""").matches(normalizedEndpoint)
    val isProxyValid = isEndpointValid && (!proxyEnabled || (proxyHost.isNotBlank() && port in 1..65535))

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ── Header / Welcome Banner ───────────────────────────────────────
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_hv_favicon),
                    contentDescription = null,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
                Text(
                    text = stringResource(R.string.onboarding_welcome_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.onboarding_welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ── Quick Entry: Continue from Backup (Local ZIP/JSON or WebDAV) ──
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Restore, null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.onboarding_restore_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.onboarding_restore_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (restoreState.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    restoreState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                openBackupLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
                            },
                            enabled = !restoreState.isBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.onboarding_restore_local), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showWebDavRestoreDialog = true },
                            enabled = !restoreState.isBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.onboarding_restore_webdav), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // ── Step 1: Language Selection ────────────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Language, null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.onboarding_step_language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "system" to stringResource(R.string.language_follow_system),
                            "zh" to stringResource(R.string.language_simplified_chinese),
                            "en" to stringResource(R.string.language_english),
                        ).forEach { (code, label) ->
                            val selected = prefs.language == code
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setLanguage(code) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Icon(
                                        imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.Circle,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Step 2: HV Endpoint URL Setup ─────────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Language, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = stringResource(R.string.onboarding_step_endpoint),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_endpoint_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "hentaiverse.org" to "https://hentaiverse.org",
                            "alt.hentaiverse.org" to "https://alt.hentaiverse.org",
                        ).forEach { (label, url) ->
                            FilterChip(
                                selected = normalizedEndpoint.equals(url, ignoreCase = true),
                                onClick = { hvBaseUrl = url },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = hvBaseUrl,
                        onValueChange = { hvBaseUrl = it },
                        placeholder = { Text("https://hentaiverse.org") },
                        isError = hvBaseUrl.isNotBlank() && !isEndpointValid,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // ── Step 3: Proxy Server Setup ────────────────────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Router, null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = stringResource(R.string.onboarding_step_proxy),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_proxy_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = proxyEnabled,
                            onCheckedChange = { proxyEnabled = it },
                        )
                    }

                    AnimatedVisibility(visible = proxyEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("http" to "HTTP", "socks5" to "SOCKS5").forEach { (code, label) ->
                                    FilterChip(
                                        selected = proxyType == code,
                                        onClick = { proxyType = code },
                                        label = { Text(label) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple("Clash 7890", "127.0.0.1", 7890),
                                    Triple("SOCKS 7891", "127.0.0.1", 7891),
                                    Triple("v2ray 10808", "127.0.0.1", 10808),
                                ).forEach { (label, h, p) ->
                                    AssistChip(
                                        onClick = {
                                            proxyHost = h
                                            proxyPortStr = p.toString()
                                            proxyType = if (label.contains("SOCKS")) "socks5" else "http"
                                        },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = proxyHost,
                                    onValueChange = { proxyHost = it },
                                    label = { Text(stringResource(R.string.proxy_host)) },
                                    modifier = Modifier.weight(3f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                )
                                OutlinedTextField(
                                    value = proxyPortStr,
                                    onValueChange = { if (it.length <= 5) proxyPortStr = it },
                                    label = { Text(stringResource(R.string.proxy_port)) },
                                    modifier = Modifier.weight(1.5f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = proxyPortStr.toIntOrNull()?.let { it !in 1..65535 } ?: true,
                                )
                            }

                            TextButton(
                                onClick = { showAuth = !showAuth },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text(
                                    text = if (showAuth) stringResource(R.string.onboarding_hide_auth)
                                    else stringResource(R.string.onboarding_show_auth),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }

                            AnimatedVisibility(visible = showAuth) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = proxyUser,
                                        onValueChange = { proxyUser = it },
                                        label = { Text(stringResource(R.string.proxy_username)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                    )
                                    OutlinedTextField(
                                        value = proxyPass,
                                        onValueChange = { proxyPass = it },
                                        label = { Text(stringResource(R.string.proxy_password)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            TextButton(onClick = { showPass = !showPass }) {
                                                Text(
                                                    if (showPass) stringResource(R.string.proxy_hide)
                                                    else stringResource(R.string.proxy_show)
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Tip Card: Battle Condition Engine & Basic Presets ─────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Tune, null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = stringResource(R.string.onboarding_rule_tip_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.onboarding_rule_tip_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_rule_tip_path),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // ── Primary Continue Button ───────────────────────────────────────
            Button(
                onClick = {
                    viewModel.completeOnboarding(
                        hvBaseUrl = hvBaseUrl,
                        proxyEnabled = proxyEnabled,
                        proxyType = proxyType,
                        proxyHost = proxyHost,
                        proxyPort = port,
                        proxyUser = proxyUser,
                        proxyPass = proxyPass,
                        onReady = onFinished,
                    )
                },
                enabled = isProxyValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_continue_login),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }

            TextButton(
                onClick = {
                    viewModel.completeOnboarding(
                        hvBaseUrl = hvBaseUrl,
                        proxyEnabled = false,
                        proxyType = proxyType,
                        proxyHost = "",
                        proxyPort = 7890,
                        proxyUser = "",
                        proxyPass = "",
                        onReady = onFinished,
                    )
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.onboarding_skip_direct))
            }
        }
    }

    if (showWebDavRestoreDialog) {
        var showWebDavPass by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!restoreState.isBusy) showWebDavRestoreDialog = false },
            title = { Text(stringResource(R.string.onboarding_restore_webdav)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = webdavUrl,
                        onValueChange = { webdavUrl = it },
                        label = { Text(stringResource(R.string.backup_webdav_url_label)) },
                        placeholder = { Text("https://dav.jianguoyun.com/dav/HV/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = webdavUser,
                        onValueChange = { webdavUser = it },
                        label = { Text(stringResource(R.string.backup_webdav_user_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = webdavPass,
                        onValueChange = { webdavPass = it },
                        label = { Text(stringResource(R.string.backup_webdav_pass_label)) },
                        singleLine = true,
                        visualTransformation = if (showWebDavPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showWebDavPass = !showWebDavPass }) {
                                Text(
                                    stringResource(
                                        if (showWebDavPass) R.string.proxy_hide else R.string.proxy_show
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = webdavFileName,
                        onValueChange = { webdavFileName = it },
                        label = { Text(stringResource(R.string.backup_webdav_filename_label)) },
                        placeholder = { Text("hentaiverse_backup.zip") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWebDavRestoreDialog = false
                        viewModel.restoreFromWebDav(
                            url = webdavUrl.trim(),
                            user = webdavUser.trim(),
                            pass = webdavPass,
                            fileName = webdavFileName.trim().ifBlank { "hentaiverse_backup.zip" },
                        )
                    },
                    enabled = webdavUrl.isNotBlank() && !restoreState.isBusy,
                ) {
                    Text(stringResource(R.string.onboarding_restore_webdav))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWebDavRestoreDialog = false },
                    enabled = !restoreState.isBusy,
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    restoreState.restoredSummary?.let { s ->
        val summaryText = remember(s, context) {
            val parts = mutableListOf<String>()
            if (s.restoredPrefs) parts += context.getString(R.string.backup_summary_prefs)
            if (s.restoredLayout) parts += context.getString(R.string.backup_summary_layout)
            if (s.rulesCount > 0) parts += context.getString(R.string.backup_summary_rules, s.rulesCount)
            if (s.macrosCount > 0) parts += context.getString(R.string.backup_summary_macros, s.macrosCount)
            if (s.mailCount > 0) parts += context.getString(R.string.backup_summary_mails, s.mailCount)
            if (s.monsterLogCount > 0) parts += context.getString(R.string.backup_summary_monster_logs, s.monsterLogCount)
            if (s.shrineSessionCount > 0) parts += context.getString(R.string.backup_summary_shrine, s.shrineSessionCount)
            if (s.trainingPlanCount > 0) parts += context.getString(R.string.backup_summary_training, s.trainingPlanCount)
            if (s.battleHistoryCount > 0) parts += context.getString(R.string.backup_summary_battle_history, s.battleHistoryCount)
            if (s.restoredCookies) parts += context.getString(R.string.backup_summary_cookies)
            val joined = if (parts.isEmpty()) {
                context.getString(R.string.backup_summary_fallback)
            } else {
                parts.joinToString(" · ")
            }
            val prefix = s.memberId?.let { "[UID $it] " }.orEmpty()
            prefix + context.getString(R.string.backup_summary_prefix, joined)
        }
        AlertDialog(
            onDismissRequest = { viewModel.clearRestoreState() },
            title = { Text(stringResource(R.string.onboarding_restore_success_title)) },
            text = { Text(summaryText) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearRestoreState()
                        viewModel.finishAfterRestore(onFinished)
                    },
                ) {
                    Text(stringResource(R.string.onboarding_restore_enter_app))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearRestoreState() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

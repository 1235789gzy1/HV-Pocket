package com.hentaiverse.app.feature.settings.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.feature.settings.data.BackupExportOptions
import com.hentaiverse.app.feature.settings.data.WebDavBackupIntervalUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 数据备份与恢复页：
 * - 本地 JSON 导出 / 导入（使用系统文件选择器 SAF，无需额外存储权限）
 * - WebDAV 云端同步（支持测试连接、上传备份、拉取恢复，适配坚果云 / Alist / Nextcloud 等）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupSettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isLandscape = LocalIsLandscape.current
    val currentUid = remember { viewModel.currentMemberId() }

    var webdavUrl by remember(prefs.webdavUrl) { mutableStateOf(prefs.webdavUrl) }
    var webdavUser by remember(prefs.webdavUser) { mutableStateOf(prefs.webdavUser) }
    var webdavPass by remember(prefs.webdavPass) { mutableStateOf(prefs.webdavPass) }
    var webdavFileName by remember(prefs.webdavFileName) { mutableStateOf(prefs.webdavFileName) }
    var autoBackupEnabled by remember(prefs.webdavAutoBackupEnabled) { mutableStateOf(prefs.webdavAutoBackupEnabled) }
    var autoBackupIntervalText by remember(prefs.webdavAutoBackupIntervalValue) { mutableStateOf(prefs.webdavAutoBackupIntervalValue.toString()) }
    var autoBackupUnit by remember(prefs.webdavAutoBackupIntervalUnit) { mutableStateOf(prefs.webdavAutoBackupIntervalUnit) }
    var showPass by remember { mutableStateOf(false) }
    var exportOptions by remember(prefs.backupExportOptionsJson) {
        mutableStateOf(viewModel.decodeExportOptions(prefs.backupExportOptionsJson))
    }

    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri == null || bytes == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
            } ?: error(context.getString(R.string.backup_err_open_out))
        }.onSuccess {
            val kb = bytes.size / 1024.0
            viewModel.notifyLocalBackupMessage(
                context.getString(R.string.backup_exported_ok, String.format(Locale.US, "%.1f", kb)),
            )
        }.onFailure { e ->
            viewModel.notifyLocalBackupMessage(
                context.getString(R.string.backup_export_failed, e.localizedMessage ?: e.javaClass.simpleName),
                isError = true,
            )
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes()
            } ?: error(context.getString(R.string.backup_err_read_file))
        }.onSuccess { bytes ->
            viewModel.importBackupBytes(bytes)
        }.onFailure { e ->
            viewModel.notifyLocalBackupMessage(
                context.getString(R.string.backup_read_failed, e.localizedMessage ?: e.javaClass.simpleName),
                isError = true,
            )
        }
    }

    val exportScopeCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.backup_scope_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = {
                            exportOptions = if (exportOptions.hasAnySelected) {
                                BackupExportOptions(
                                    includePreferencesAndLayout = false,
                                    includeBattleRules = false,
                                    includeBattleMacros = false,
                                    includeMonsterLab = false,
                                    includeShrine = false,
                                    includeMails = false,
                                    includeTrainingPlan = false,
                                    includeBattleHistory = false,
                                    includeCookies = false,
                                )
                            } else {
                                BackupExportOptions()
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (exportOptions.hasAnySelected) R.string.backup_scope_clear_all else R.string.backup_scope_reset_default,
                            ),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.backup_scope_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_prefs_layout),
                    checked = exportOptions.includePreferencesAndLayout,
                    onCheckedChange = { exportOptions = exportOptions.copy(includePreferencesAndLayout = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_battle_rules),
                    checked = exportOptions.includeBattleRules,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeBattleRules = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_battle_macros),
                    checked = exportOptions.includeBattleMacros,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeBattleMacros = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_monster_lab),
                    checked = exportOptions.includeMonsterLab,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeMonsterLab = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_shrine),
                    checked = exportOptions.includeShrine,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeShrine = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_mails),
                    checked = exportOptions.includeMails,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeMails = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_training_plan),
                    checked = exportOptions.includeTrainingPlan,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeTrainingPlan = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_battle_history),
                    subtitle = stringResource(R.string.backup_opt_battle_history_hint),
                    checked = exportOptions.includeBattleHistory,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeBattleHistory = it) },
                )
                BackupOptionRow(
                    title = stringResource(R.string.backup_opt_cookies),
                    subtitle = stringResource(R.string.backup_opt_cookies_warn),
                    isWarning = exportOptions.includeCookies,
                    checked = exportOptions.includeCookies,
                    onCheckedChange = { exportOptions = exportOptions.copy(includeCookies = it) },
                )
            }
        }
    }

    val localBackupCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.backup_local_card_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = stringResource(R.string.backup_local_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!currentUid.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.backup_current_uid, currentUid),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            viewModel.exportBackupZip(exportOptions) { res ->
                                res.onSuccess { bytes ->
                                    pendingExportBytes = bytes
                                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                    val uidPart = currentUid?.let { "-uid$it" }.orEmpty()
                                    createDocLauncher.launch("HentaiverseAPP$uidPart-backup-$stamp.zip")
                                }.onFailure { e ->
                                    viewModel.notifyLocalBackupMessage(
                                        context.getString(R.string.backup_generate_failed, e.localizedMessage ?: ""),
                                        isError = true,
                                    )
                                }
                            }
                        },
                        enabled = !backupState.isBusy && exportOptions.hasAnySelected,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_export_btn))
                    }
                    OutlinedButton(
                        onClick = {
                            openDocLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
                        },
                        enabled = !backupState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_import_btn))
                    }
                }
            }
        }
    }

    val webDavCard: @Composable () -> Unit = {
        val urlValid = webdavUrl.trim().let {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.backup_webdav_card_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = stringResource(R.string.backup_webdav_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = webdavUrl,
                    onValueChange = { webdavUrl = it },
                    label = { Text(stringResource(R.string.backup_webdav_url_label)) },
                    placeholder = { Text("https://dav.jianguoyun.com/dav/HentaiverseAPP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = webdavUser,
                        onValueChange = { webdavUser = it },
                        label = { Text(stringResource(R.string.backup_webdav_user_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = webdavFileName,
                        onValueChange = { webdavFileName = it },
                        label = { Text(stringResource(R.string.backup_webdav_filename_label)) },
                        placeholder = { Text("hentaiverse_backup.zip") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = webdavPass,
                    onValueChange = { webdavPass = it },
                    label = { Text(stringResource(R.string.backup_webdav_pass_label)) },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPass = !showPass }) {
                            Text(stringResource(if (showPass) R.string.backup_pass_hide else R.string.backup_pass_show))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.saveWebDavConfig(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.backup_save_config_btn))
                    }
                    FilledTonalButton(
                        onClick = { viewModel.testWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.backup_test_conn_btn))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.uploadToWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName, exportOptions) },
                        enabled = !backupState.isBusy && urlValid && exportOptions.hasAnySelected,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_upload_btn))
                    }
                    OutlinedButton(
                        onClick = { viewModel.downloadFromWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_download_btn))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // ── WebDAV 自动备份周期（按 UTC 00:00 对齐） ─────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.backup_webdav_auto_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.backup_webdav_auto_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoBackupEnabled,
                        enabled = urlValid,
                        onCheckedChange = { enabled ->
                            autoBackupEnabled = enabled
                            val parsedVal = autoBackupIntervalText.toIntOrNull()?.coerceIn(1, 9999) ?: 1
                            autoBackupIntervalText = parsedVal.toString()
                            viewModel.saveWebDavConfig(webdavUrl, webdavUser, webdavPass, webdavFileName)
                            viewModel.saveBackupExportOptions(exportOptions)
                            viewModel.saveWebDavAutoBackup(enabled, parsedVal, autoBackupUnit)
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = autoBackupIntervalText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            autoBackupIntervalText = digits
                            val parsedVal = digits.toIntOrNull()?.coerceIn(1, 9999)
                            if (parsedVal != null && autoBackupEnabled && urlValid) {
                                viewModel.saveWebDavAutoBackup(true, parsedVal, autoBackupUnit)
                            }
                        },
                        label = { Text(stringResource(R.string.backup_webdav_auto_interval_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(104.dp),
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val unitItems = listOf(
                            WebDavBackupIntervalUnit.MINUTE to R.string.backup_unit_minute,
                            WebDavBackupIntervalUnit.HOUR to R.string.backup_unit_hour,
                            WebDavBackupIntervalUnit.DAY to R.string.backup_unit_day,
                            WebDavBackupIntervalUnit.WEEK to R.string.backup_unit_week,
                            WebDavBackupIntervalUnit.MONTH to R.string.backup_unit_month,
                            WebDavBackupIntervalUnit.QUARTER to R.string.backup_unit_quarter,
                            WebDavBackupIntervalUnit.YEAR to R.string.backup_unit_year,
                        )
                        unitItems.forEach { (u, labelRes) ->
                            FilterChip(
                                selected = autoBackupUnit == u.key,
                                onClick = {
                                    autoBackupUnit = u.key
                                    val parsedVal = autoBackupIntervalText.toIntOrNull()?.coerceIn(1, 9999) ?: 1
                                    viewModel.saveWebDavAutoBackup(autoBackupEnabled, parsedVal, u.key)
                                },
                                label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
                if (prefs.webdavLastAutoBackupMillis > 0L) {
                    val lastFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
                    Text(
                        text = stringResource(
                            R.string.backup_webdav_last_auto,
                            lastFmt.format(Date(prefs.webdavLastAutoBackupMillis)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.backup_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
        ) {
            if (backupState.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            backupState.statusMessage?.let { msg ->
                Surface(
                    color = if (backupState.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (backupState.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearBackupMessage() }) {
                            Text(stringResource(R.string.backup_close_btn))
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        exportScopeCard()
                        localBackupCard()
                    }
                    VerticalDivider()
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        webDavCard()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    exportScopeCard()
                    localBackupCard()
                    webDavCard()
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    // 多账号防误导入确认弹窗：当备份数据头 UID 与当前登录 UID 不一致时提醒确认
    backupState.pendingMismatch?.let { mismatch ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissUidMismatch() },
            title = { Text(stringResource(R.string.backup_uid_mismatch_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_uid_mismatch_body,
                        mismatch.backupMemberId,
                        mismatch.currentMemberId,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmUidMismatchImport() }) {
                    Text(stringResource(R.string.backup_uid_mismatch_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUidMismatch() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun BackupOptionRow(
    title: String,
    subtitle: String? = null,
    isWarning: Boolean = false,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

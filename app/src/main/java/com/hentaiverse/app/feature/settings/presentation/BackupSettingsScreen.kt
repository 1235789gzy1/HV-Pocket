package com.hentaiverse.app.feature.settings.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 数据备份与恢复页：
 * - 本地 JSON 导出 / 导入（使用系统文件选择器 SAF，无需额外存储权限）
 * - WebDAV 云端同步（支持测试连接、上传备份、拉取恢复，适配坚果云 / Alist / Nextcloud 等）
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    var showPass by remember { mutableStateOf(false) }

    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("无法打开输出文件")
        }.onSuccess {
            val kb = json.toByteArray(Charsets.UTF_8).size / 1024.0
            viewModel.notifyLocalBackupMessage("已导出本地备份 (${String.format(Locale.US, "%.1f", kb)} KB)")
        }.onFailure { e ->
            viewModel.notifyLocalBackupMessage("导出失败：${e.localizedMessage ?: e.javaClass.simpleName}", isError = true)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("无法读取备份文件")
        }.onSuccess { raw ->
            viewModel.importBackupJson(raw)
        }.onFailure { e ->
            viewModel.notifyLocalBackupMessage("读取失败：${e.localizedMessage ?: e.javaClass.simpleName}", isError = true)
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
                    Text("本地文件备份 (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "包含全部外观与网络设置、自定义布局、战斗规则与快捷宏、莫古力邮件存档、怪物实验室送礼记录与预设、祭坛献祭历史（数据头附带当前账号 UID，不含登录密码哈希）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!currentUid.isNullOrBlank()) {
                    Text(
                        text = "当前登录账号标识：UID $currentUid",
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
                            viewModel.exportBackupJson { res ->
                                res.onSuccess { json ->
                                    pendingExportJson = json
                                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                    val uidPart = currentUid?.let { "-uid$it" }.orEmpty()
                                    createDocLauncher.launch("HentaiverseAPP$uidPart-backup-$stamp.json")
                                }.onFailure { e ->
                                    viewModel.notifyLocalBackupMessage("生成备份失败：${e.localizedMessage}", isError = true)
                                }
                            }
                        },
                        enabled = !backupState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出备份")
                    }
                    OutlinedButton(
                        onClick = {
                            openDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !backupState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导入恢复")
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
                    Text("WebDAV 云端同步", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "支持坚果云、Alist、Nextcloud、群晖等标准 WebDAV 目录地址，一键上传或拉取恢复全量配置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = webdavUrl,
                    onValueChange = { webdavUrl = it },
                    label = { Text("WebDAV 目录地址") },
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
                        label = { Text("用户名") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = webdavFileName,
                        onValueChange = { webdavFileName = it },
                        label = { Text("备份文件名") },
                        placeholder = { Text("hentaiverse_backup.json") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = webdavPass,
                    onValueChange = { webdavPass = it },
                    label = { Text("密码 / 应用专用密码") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPass = !showPass }) {
                            Text(if (showPass) "隐藏" else "显示")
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
                        Text("保存配置")
                    }
                    FilledTonalButton(
                        onClick = { viewModel.testWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("测试连接")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.uploadToWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("上传到云端")
                    }
                    OutlinedButton(
                        onClick = { viewModel.downloadFromWebDav(webdavUrl, webdavUser, webdavPass, webdavFileName) },
                        enabled = !backupState.isBusy && urlValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("从云端恢复")
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text("数据备份与 WebDAV 同步") },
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
                            Text("关闭")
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
            title = { Text("账号 UID 不一致") },
            text = {
                Text(
                    "该备份文件归属账号为 UID ${mismatch.backupMemberId}，而当前登录账号为 UID ${mismatch.currentMemberId}。\n\n继续导入将覆盖当前账号的设置、莫古力邮件、怪物实验室与献祭历史，是否确认继续？",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmUidMismatchImport() }) {
                    Text("确认覆盖导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUidMismatch() }) {
                    Text("取消")
                }
            },
        )
    }
}

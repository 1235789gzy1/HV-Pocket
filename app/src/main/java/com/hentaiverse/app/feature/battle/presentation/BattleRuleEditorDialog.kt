package com.hentaiverse.app.feature.battle.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.domain.BattleMacroEngine
import com.hentaiverse.app.feature.battle.domain.RuleTargetFilter
import com.hentaiverse.app.feature.battle.data.BattleRuleCodec
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.battle.domain.BattleRuleEngine
import com.hentaiverse.app.feature.battle.domain.ConditionLogic
import com.hentaiverse.app.feature.battle.domain.JpxConfigImporter
import com.hentaiverse.app.feature.battle.domain.JpxModeSummary
import com.hentaiverse.app.feature.battle.domain.RuleAction
import com.hentaiverse.app.feature.battle.domain.RuleCondition
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import com.hentaiverse.app.feature.character.data.WeaponCategory

/**
 * 全屏「战斗规则」管理页：
 * - 以积木缩略图直观展示每条规则的嵌套条件与动作
 * - 支持编辑任意规则（含默认预设），进入 Scratch/Blockly 风格积木编辑器
 * - 支持单条分享/复制 JSON（自动剔除个人物品槽位）、批量导出与剪贴板导入
 * - 自动检测规则中的物品槽位变动或未装备状态并高亮提醒
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleRulesPage(
    rules: List<BattleRule>,
    worldLabel: String = "主世界",
    onRequestSync: (() -> Unit)? = null,
    equippedWeapon: EquippedWeaponSnapshot,
    carriedItems: List<CarriedBattleItem>,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onEditRule: (BattleRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onImport: (String, Boolean, (Result<Int>) -> Unit) -> Unit,
    onOpenBasicPresets: () -> Unit,
) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()

    // 删除规则前二次确认（整条规则连同嵌套条件与动作一起删除，无法撤销）
    var pendingDeleteRule by remember { mutableStateOf<BattleRule?>(null) }
    var importMenuExpanded by remember { mutableStateOf(false) }
    var pendingJpxRaw by remember { mutableStateOf<String?>(null) }
    var pendingJpxModes by remember { mutableStateOf<List<JpxModeSummary>>(emptyList()) }
    var selectedJpxModes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var jpxImportOverwrite by remember { mutableStateOf(false) }
    var pendingJsonImport by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var jsonImportOverwrite by remember { mutableStateOf(false) }
    var jpxReportText by remember { mutableStateOf<String?>(null) }

    fun handleRawImport(raw: String) {
        if (raw.isBlank()) {
            Toast.makeText(context, context.getString(R.string.battle_rule_import_failed), Toast.LENGTH_SHORT).show()
            return
        }
        if (JpxConfigImporter.isJpxConfig(raw)) {
            JpxConfigImporter.inspectModes(raw)
                .onSuccess { modes ->
                    pendingJpxRaw = raw
                    pendingJpxModes = modes
                    selectedJpxModes = modes.mapTo(LinkedHashSet()) { it.modeKey }
                    jpxImportOverwrite = false
                }
                .onFailure { err ->
                    Toast.makeText(
                        context,
                        err.message ?: context.getString(R.string.battle_rule_import_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            return
        }
        BattleRuleCodec.decodeImportedRules(raw)
            .onSuccess { decoded ->
                pendingJsonImport = raw to decoded.size
                jsonImportOverwrite = false
            }
            .onFailure {
                Toast.makeText(
                    context,
                    context.getString(R.string.battle_rule_import_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (raw.isNullOrBlank()) {
            Toast.makeText(context, context.getString(R.string.battle_rule_import_failed), Toast.LENGTH_SHORT).show()
        } else {
            handleRawImport(raw)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = { Text("${stringResource(R.string.battle_rule_manager_title)} · $worldLabel", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNew) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.battle_rule_add))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "rules_action_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onOpenBasicPresets,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("基础预设", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Box {
                        OutlinedButton(
                            onClick = { importMenuExpanded = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.battle_rule_import), style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(
                            expanded = importMenuExpanded,
                            onDismissRequest = { importMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("从剪贴板导入（原生 / JPX）") },
                                onClick = {
                                    importMenuExpanded = false
                                    handleRawImport(readClipboardText(context).orEmpty())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("从文件导入（JPX txt / JSON）") },
                                onClick = {
                                    importMenuExpanded = false
                                    fileImportLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                                },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (rules.isEmpty()) return@OutlinedButton
                            writeClipboardText(context, "Hentaiverse Battle Rules", BattleRuleCodec.encodeRules(rules))
                            Toast.makeText(
                                context,
                                context.getString(R.string.battle_rule_exported_all, rules.size),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.battle_rule_export_all), style = MaterialTheme.typography.labelSmall)
                    }
                    if (onRequestSync != null) {
                        OutlinedButton(
                            onClick = onRequestSync,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("⇄ 同步", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item(key = "weapon_banner") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (equippedWeapon.isKnown) {
                            stringResource(
                                R.string.battle_rule_current_weapon,
                                equippedWeapon.rawName,
                                equippedWeapon.category.zhLabel,
                                equippedWeapon.prefixZh.ifBlank { equippedWeapon.prefixEn.ifBlank { "-" } },
                            )
                        } else {
                            stringResource(R.string.battle_rule_weapon_unknown)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            if (rules.isEmpty()) {
                item(key = "empty") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "当前还没有战斗条件规则",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "你可以直接从「基础预设」挑选适合自己流派的模板（低血量保护、元素法师循环、三长效+法师魔药快捷按钮等），也可以从零自由拼接积木。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                androidx.compose.material3.Button(
                                    onClick = onOpenBasicPresets,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("浏览基础预设", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCreateNew,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("新建空白规则", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(rules, key = { _, r -> r.id }) { idx, rule ->
                    val warnings = remember(rule, carriedItems) {
                        BattleRuleEngine.inspectRuleItemWarnings(rule, carriedItems)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (rule.enabled) 0.55f else 0.25f,
                            ),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${rule.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (rule.triggerKind == com.hentaiverse.app.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON) {
                                        val gestureText = if (rule.buttonGestureMode == com.hentaiverse.app.feature.battle.domain.ButtonGestureMode.LONG_PRESS) {
                                            "长按 ${rule.buttonHoldSeconds}秒"
                                        } else if (rule.buttonTapCount <= 1) {
                                            "单击"
                                        } else {
                                            "连点 ${rule.buttonTapCount}次"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                        ) {
                                            Text(
                                                text = "🔘 战斗按钮「${rule.effectiveButtonLabel}」· $gestureText",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggle(rule.id, it) },
                                )
                            }
                            RuleBlockMiniPreview(
                                rule = rule,
                                skillCatalog = EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG,
                                language = language,
                            )
                            if (warnings.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE65100).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color(0xFFE65100).copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                        warnings.forEach { w ->
                                            Text(
                                                text = "⚠ $w",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE65100),
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { onEditRule(rule) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.battle_rule_edit_title), style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = {
                                            writeClipboardText(context, rule.name, BattleRuleCodec.encodeRule(rule))
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.battle_rule_copied),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.eqa_copy_url).replace("链接", "规则"), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { onMove(rule.id, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMove(rule.id, +1) },
                                        enabled = idx < rules.lastIndex,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteRule = rule },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        pendingDeleteRule?.let { rule ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDeleteRule = null },
                title = { Text("删除规则？", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "将删除规则「${rule.name.ifBlank { "未命名规则" }}」及其全部嵌套条件与执行动作，此操作无法撤销。",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(rule.id)
                            pendingDeleteRule = null
                        },
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteRule = null }) { Text("取消") }
                },
            )
        }

        val jpxRaw = pendingJpxRaw
        if (jpxRaw != null && pendingJpxModes.isNotEmpty()) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {
                    pendingJpxRaw = null
                    pendingJpxModes = emptyList()
                },
                title = { Text("识别到 JPX 战斗配置", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "请选择要转换为本应用规则的流派：",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        pendingJpxModes.forEach { mode ->
                            val checked = mode.modeKey in selectedJpxModes
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedJpxModes = if (checked) {
                                            selectedJpxModes - mode.modeKey
                                        } else {
                                            selectedJpxModes + mode.modeKey
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedJpxModes = if (isChecked) {
                                            selectedJpxModes + mode.modeKey
                                        } else {
                                            selectedJpxModes - mode.modeKey
                                        }
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "${mode.modeKey} · ${mode.supportCount} 辅助 / ${mode.attackCount} 攻击",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "导入方式：",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !jpxImportOverwrite,
                                onClick = { jpxImportOverwrite = false },
                                label = { Text("增量导入（保留现有）", style = MaterialTheme.typography.labelSmall) },
                            )
                            FilterChip(
                                selected = jpxImportOverwrite,
                                onClick = { jpxImportOverwrite = true },
                                label = { Text("覆盖导入（替换规则）", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = selectedJpxModes.isNotEmpty(),
                        onClick = {
                            val chosen = selectedJpxModes
                            val overwrite = jpxImportOverwrite
                            pendingJpxRaw = null
                            pendingJpxModes = emptyList()
                            JpxConfigImporter.convert(jpxRaw, chosen)
                                .onSuccess { converted ->
                                    val encoded = BattleRuleCodec.encodeRules(converted.rules)
                                    onImport(encoded, overwrite) { saveRes ->
                                        saveRes.onSuccess {
                                            jpxReportText = converted.buildSummaryText()
                                        }.onFailure {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.battle_rule_import_failed),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                }
                                .onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: context.getString(R.string.battle_rule_import_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                        },
                    ) {
                        Text(
                            text = if (jpxImportOverwrite) {
                                "覆盖导入 (${selectedJpxModes.size})"
                            } else {
                                "增量导入 (${selectedJpxModes.size})"
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (jpxImportOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingJpxRaw = null
                            pendingJpxModes = emptyList()
                        },
                    ) {
                        Text("取消")
                    }
                },
            )
        }

        pendingJsonImport?.let { (rawJson, count) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingJsonImport = null },
                title = { Text("导入战斗规则配置", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "已解析到 $count 条规则（目标：$worldLabel），请选择导入方式：",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !jsonImportOverwrite,
                                onClick = { jsonImportOverwrite = false },
                                label = { Text("增量导入（保留现有）", style = MaterialTheme.typography.labelSmall) },
                            )
                            FilterChip(
                                selected = jsonImportOverwrite,
                                onClick = { jsonImportOverwrite = true },
                                label = { Text("覆盖导入（替换现有）", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        if (jsonImportOverwrite) {
                            Text(
                                text = "覆盖导入将清空当前世界的同类现有规则后再写入（纯战斗规则不会清除快捷按钮）。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val overwrite = jsonImportOverwrite
                            pendingJsonImport = null
                            onImport(rawJson, overwrite) { result ->
                                result.onSuccess { importedCount ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.battle_rule_imported_ok, importedCount),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.battle_rule_import_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    ) {
                        Text(
                            text = if (jsonImportOverwrite) "确认覆盖导入" else "确认增量导入",
                            fontWeight = FontWeight.Bold,
                            color = if (jsonImportOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingJsonImport = null }) { Text("取消") }
                },
            )
        }

        jpxReportText?.let { report ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { jpxReportText = null },
                title = { Text("JPX 配置导入完成", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        text = report,
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { jpxReportText = null }) {
                        Text("知道了", fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
    }
}

/** 带官方状态图标 + 名称的平铺快捷选择区（用于怪物状态 / 自身状态条件选择）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EffectPresetStrip(
    options: List<EffectPresetOption>,
    selectedLabel: String,
    onPick: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { opt ->
            val selected = selectedLabel.equals(opt.label, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.clickable { onPick(opt.label) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (opt.iconUrl.isNotBlank()) {
                        val url = if (opt.iconUrl.startsWith("http")) opt.iconUrl else "https://hentaiverse.org${opt.iconUrl}"
                        AsyncImage(
                            model = url,
                            contentDescription = opt.label,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                    Text(
                        text = opt.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 带官方技能图标 + 名称的平铺快捷选择区（与物品选择页的 FlowRow 平铺样式保持一致）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkillCatalogStrip(
    skills: List<RuleSkillCatalogEntry>,
    language: String,
    onPick: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        skills.forEach { entry ->
            val label = remember(entry.nameEn, language) {
                BattleLogTranslator.displayEffectName(entry.nameEn, language)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.clickable { onPick(entry.nameEn) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (entry.iconUrl.isNotBlank()) {
                        val url = if (entry.iconUrl.startsWith("http")) entry.iconUrl else "https://hentaiverse.org${entry.iconUrl}"
                        AsyncImage(
                            model = url,
                            contentDescription = label,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun writeClipboardText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

internal fun formatRuleSummary(rule: BattleRule): String = buildString {
    val joiner = if (rule.logic == ConditionLogic.ALL) " 且 " else " 或 "
    if (rule.conditions.isEmpty()) {
        append("始终满足")
    } else {
        append("如果 ")
        append(rule.conditions.joinToString(joiner) { formatCondition(it) })
    }
    if (rule.childRules.isNotEmpty()) {
        rule.childRules.forEach { child ->
            append("\n  ↳ ")
            append(formatRuleSummary(child))
        }
    }
    // 多动作：按执行顺序逐条列出
    val acts = rule.effectiveActions
    acts.forEachIndexed { idx, act ->
        append(if (idx == 0) "\n那么 " else "\n然后 ")
        append(formatAction(act))
    }
}

internal fun displayWeaponCategory(raw: String): String =
    WeaponCategory.fromQuery(raw)?.zhLabel ?: raw

/** 自身资源条件的中文名（HP/MP/SP/斗气）。 */
internal fun displayVitalKind(kind: com.hentaiverse.app.feature.battle.domain.VitalKind): String = when (kind) {
    com.hentaiverse.app.feature.battle.domain.VitalKind.HP -> "生命"
    com.hentaiverse.app.feature.battle.domain.VitalKind.MP -> "魔力"
    com.hentaiverse.app.feature.battle.domain.VitalKind.SP -> "灵力"
    com.hentaiverse.app.feature.battle.domain.VitalKind.OVERCHARGE -> "斗气"
}

private fun displayRuleSkillOrItemZh(raw: String): String {
    val isKnownItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
        it.nameEn.equals(raw, ignoreCase = true) ||
            HvDictionary.item(it.nameEn, "zh").equals(raw, ignoreCase = true)
    }
    if (isKnownItem) return HvDictionary.item(raw, "zh")
    val itemZh = HvDictionary.item(raw, "zh")
    if (itemZh != raw) return itemZh
    return BattleLogTranslator.displayEffectName(raw, "zh")
}

internal fun formatTargetFilter(filter: RuleTargetFilter?): String = when (filter) {
    null -> ""
    is RuleTargetFilter.ByEffect -> {
        val yn = if (filter.negated) "无" else "有"
        "【选${yn}「${BattleLogTranslator.displayEffectName(filter.effectName, "zh")}」怪】"
    }
    RuleTargetFilter.LowestHp -> "【选血量最低怪】"
    RuleTargetFilter.HighestHp -> "【选血量最高怪】"
    RuleTargetFilter.Elite -> "【选精英怪】"
    is RuleTargetFilter.ByPosition -> if (filter.reverse) "【选倒数第${filter.index}怪】" else "【选正序第${filter.index}怪】"
    is RuleTargetFilter.PriorityChain -> "【优先选怪(${filter.tiers.size}级)】"
}

internal fun formatCondition(c: RuleCondition): String {
    val yn = if (c.negated) "否" else "是"
    return when (c) {
        is RuleCondition.WeaponCategoryIs -> "主手 $yn ${displayWeaponCategory(c.category)}"
        is RuleCondition.WeaponPrefixIs -> "主手前缀 $yn ${HvDictionary.equipment(c.prefix, "zh")}"
        is RuleCondition.WeaponSuffixIs -> "主手后缀 $yn ${HvDictionary.equipment(c.suffix, "zh")}"
        is RuleCondition.OffHandCategoryIs -> "副手 $yn ${displayWeaponCategory(c.category)}"
        is RuleCondition.OffHandPrefixIs -> "副手前缀 $yn ${HvDictionary.equipment(c.prefix, "zh")}"
        is RuleCondition.OffHandSuffixIs -> "副手后缀 $yn ${HvDictionary.equipment(c.suffix, "zh")}"
        is RuleCondition.TargetHasEffect -> "怪物 $yn ${BattleLogTranslator.displayEffectName(c.effectName, "zh")}"
        is RuleCondition.TargetHpCompare -> "怪物HP ${c.op.symbol} ${c.percent}%"
        is RuleCondition.TargetIsElite -> "怪物 $yn 精英"
        is RuleCondition.PlayerHasEffect -> "自身 $yn ${BattleLogTranslator.displayEffectName(c.effectName, "zh")}"
        is RuleCondition.PlayerVitalCompare -> "自身${displayVitalKind(c.vital)} ${c.op.symbol} ${c.percent}%"
        is RuleCondition.PlayerSparkTriggered -> "生命火花 $yn 已触发"
        is RuleCondition.EnemyCountCompare -> "存活怪数 ${c.op.symbol} ${c.count}"
        is RuleCondition.SkillReady -> "技能「${BattleLogTranslator.displayEffectName(c.skillQuery, "zh")}」$yn 可用"
        is RuleCondition.AllEnemiesHaveEffect -> {
            // 取反时真正的语义是「存在任意一只怪没有该状态」，直接写清楚避免误读成「所有怪都没有」
            val eff = BattleLogTranslator.displayEffectName(c.effectName, "zh")
            if (c.negated) "存在怪物缺少「$eff」" else "所有怪物都有「$eff」"
        }
        is RuleCondition.PlayerEffectDurationCompare -> {
            val eff = BattleLogTranslator.displayEffectName(c.effectName, "zh")
            val neg = if (c.negated) "否 " else ""
            "自身「$eff」${neg}剩余 ${c.op.symbol} ${c.turns} 回合"
        }
        is RuleCondition.TargetEffectDurationCompare -> {
            val eff = BattleLogTranslator.displayEffectName(c.effectName, "zh")
            val neg = if (c.negated) "否 " else ""
            "怪物「$eff」${neg}剩余 ${c.op.symbol} ${c.turns} 回合"
        }
        is RuleCondition.PlayerSpiritActive -> "灵动架势 $yn 开启"
        is RuleCondition.RoundCompare -> "当前轮次 ${c.op.symbol} ${c.round}"
        is RuleCondition.TargetNameMatches -> "怪物名称 $yn 含「${c.nameQuery}」"
        is RuleCondition.BattleTypeIs -> {
            val label = com.hentaiverse.app.feature.battle.domain.BattleType.fromQuery(c.battleType)?.zhLabel ?: c.battleType
            "战局类型 $yn 「$label」"
        }
        is RuleCondition.EliteCountCompare -> "精英/Boss数 ${c.op.symbol} ${c.count}"
        is RuleCondition.TowerFloorCompare -> "塔楼层数 ${c.op.symbol} 第${c.floor}层"
    }
}

internal fun formatAction(a: RuleAction): String = when (a) {
    is RuleAction.CastSkill -> "${formatTargetFilter(a.targetFilter)}释放「${BattleLogTranslator.displayEffectName(a.skillQuery, "zh")}」"
    is RuleAction.CastSequence -> "${formatTargetFilter(a.targetFilter)}顺序使用 {${a.skillQueries.joinToString(" → ") { displayRuleSkillOrItemZh(it) }}}"
    is RuleAction.UseItem -> {
        val slotPart = a.slotKey?.takeIf { it.isNotBlank() }?.let {
            " [槽位 ${EquippedBattleItemsCache.formatSlotLabel(it)}]"
        }.orEmpty()
        "使用道具「${HvDictionary.item(a.itemQuery, "zh")}」$slotPart"
    }
    is RuleAction.UseItemsBatch -> {
        val joined = a.itemQueries.joinToString(" + ") { HvDictionary.item(it, "zh") }
        val suffix = if (a.skipIfBuffActive) "（<${a.refreshBelowTurns}T 可续）" else ""
        "同时使用 {$joined}$suffix"
    }
    is RuleAction.BasicAction -> {
        val modeZh = when (a.mode.lowercase()) {
            "attack" -> "普通攻击"
            "spirit" -> "灵动架势"
            "defend" -> "防御"
            "focus" -> "专注"
            else -> a.mode
        }
        "${formatTargetFilter(a.targetFilter)}基础动作($modeZh)"
    }
    is RuleAction.GuiAlert -> "弹窗提醒「${a.title}」"
    is RuleAction.GuiToast -> "提示「${a.message}」"
    is RuleAction.PauseHoldAttack -> if (a.message.isNotBlank()) "暂停长按连击（${a.message}）" else "暂停长按连击"
    is RuleAction.StopAllLoops -> if (a.message.isNotBlank()) "停止所有循环（${a.message}）" else "停止所有循环"
    is RuleAction.PlaySound -> "提示音「${com.hentaiverse.app.feature.battle.domain.RuleAlertSound.fromName(a.sound).labelZh}」音量 ${a.volumePercent}%"
    is RuleAction.Vibrate -> "振动 ${a.durationMs}ms（强度 ${a.amplitude}）"
}

/** 安全解析自定义快捷按钮颜色（支持 #RRGGBB 或 #AARRGGBB，无效或为空返回 null）。 */
internal fun parseShortcutHexColor(raw: String): Color? {
    val hex = raw.trim()
    if (hex.isEmpty()) return null
    val normalized = if (hex.startsWith("#")) hex else "#$hex"
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

/**
 * 全屏「基础预设」页面：按分类浏览（全部 / 安全防护 / 流派循环 / 战斗快捷按钮），
 * 状态（[selectedCategory] 与 [listState]）由外层宿主记忆，预览/编辑返回后精准停留在原位置。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicRulePresetsPage(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onBack: () -> Unit,
    onAddDirectly: (BattleRuleEngine.RulePresetTemplate) -> Unit,
    onEditBeforeAdd: (BattleRuleEngine.RulePresetTemplate) -> Unit,
) {
    val context = LocalContext.current
    val allTemplates = remember { BattleRuleEngine.basicPresets() }
    val categories = remember(allTemplates) {
        listOf("全部") + allTemplates.map { it.category }.distinct()
    }
    val visibleTemplates = remember(allTemplates, selectedCategory) {
        if (selectedCategory == "全部") allTemplates else allTemplates.filter { it.category == selectedCategory }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("基础预设", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Text(
                text = "可按需直接添加多个预设，或点「预览并编辑」微调后保存；返回时会自动记住当前浏览位置。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { cat ->
                    androidx.compose.material3.FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(visibleTemplates, key = { _, tpl -> tpl.id }) { _, tpl ->
                    val isButtonRule = tpl.triggerKind == com.hentaiverse.app.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isButtonRule) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                ) {
                                    Text(
                                        text = if (isButtonRule) "🔘 战斗按钮" else "🎯 点击怪物",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isButtonRule) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = tpl.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = { onEditBeforeAdd(tpl) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                ) {
                                    Text("预览并编辑", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.width(6.dp))
                                androidx.compose.material3.FilledTonalButton(
                                    onClick = {
                                        onAddDirectly(tpl)
                                        Toast.makeText(context, "已添加预设「${tpl.title}」", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("直接添加", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 全屏「快捷按钮栏位」管理页（取代旧版快捷宏）：
 * 自动汇总条件判断引擎中所有触发方式为「战斗快捷按钮」的积木规则，
 * 可勾选绑定到战斗快捷栏、调整显示顺序、跳转编辑积木或从基础预设添加。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BattleShortcutButtonsPage(
    buttonRules: List<BattleRule>,
    worldLabel: String = "主世界",
    onRequestSync: (() -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    shortcutColumns: Int = 0,
    shortcutRows: Int = 1,
    onSetShortcutLayout: (Int, Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onMove: (String, Int) -> Unit,
    onSaveRule: (BattleRule) -> Unit = {},
    onEditRule: (BattleRule) -> Unit,
    onDelete: (String) -> Unit,
    onCreateNewButtonRule: () -> Unit,
    onOpenButtonPresets: () -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    var pendingDeleteRule by remember { mutableStateOf<BattleRule?>(null) }
    var editingStyleRule by remember { mutableStateOf<BattleRule?>(null) }
    var showLayoutEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("快捷按钮 · $worldLabel", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNewButtonRule) {
                Icon(Icons.Default.Add, contentDescription = "新建按钮规则")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "buttons_action_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onOpenButtonPresets,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("基础预设", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showLayoutEditor = !showLayoutEditor },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(if (showLayoutEditor) "收起布局" else "布局设置", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    if (onRequestSync != null) {
                        OutlinedButton(
                            onClick = onRequestSync,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("⇄ 同步", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item(key = "header_tip") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "所有触发方式设为「战斗快捷按钮」的条件积木会自动汇聚到这里。可开关绑定、排序，也可自定义栏位行列数、按钮颜色与 Emoji 文字。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val colsDesc = if (shortcutColumns == 0) "自动列数" else "${shortcutColumns} 列"
                        val rowsDesc = if (shortcutRows == 0) "全部铺开" else "最多 ${shortcutRows} 行"
                        Text(
                            text = "当前栏位布局：$colsDesc × $rowsDesc（点右上角「布局设置」调整）",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (showLayoutEditor) {
                item(key = "layout_editor_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "快捷栏网格布局（竖屏 / 相机旋转生效）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("每行列数", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0 to "自动", 1 to "1 列", 2 to "2 列", 3 to "3 列", 4 to "4 列").forEach { (c, lbl) ->
                                    androidx.compose.material3.FilterChip(
                                        selected = shortcutColumns == c,
                                        onClick = { onSetShortcutLayout(c, shortcutRows) },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Text("显示行数", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1 to "1 行", 2 to "2 行", 3 to "3 行", 0 to "全部换行").forEach { (r, lbl) ->
                                    androidx.compose.material3.FilterChip(
                                        selected = shortcutRows == r,
                                        onClick = { onSetShortcutLayout(shortcutColumns, r) },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (buttonRules.isEmpty()) {
                item(key = "empty_buttons") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "还没有战斗快捷按钮规则",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "可以直接从「基础预设」添加现成的快捷按钮（三长效+法师魔药、顺序治疗、一键补卷轴、单轮循环清怪等），或点击下方新建按钮积木。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                androidx.compose.material3.Button(
                                    onClick = onOpenButtonPresets,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("浏览按钮预设", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCreateNewButtonRule,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("新建按钮积木", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(buttonRules, key = { _, r -> r.id }) { idx, rule ->
                    val gestureText = when {
                        rule.buttonGestureMode == com.hentaiverse.app.feature.battle.domain.ButtonGestureMode.LONG_PRESS ->
                            "长按 ${rule.buttonHoldSeconds}秒"
                        rule.buttonTapCount <= 1 -> "单击"
                        else -> "连点 ${rule.buttonTapCount}次"
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (rule.enabled) 0.58f else 0.28f,
                            ),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "🔘 ${rule.effectiveButtonLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                        ) {
                                            Text(
                                                text = gestureText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (rule.repeatInRound) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF00838F).copy(alpha = 0.85f),
                                            ) {
                                                Text(
                                                    text = "🔁 本轮循环",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (rule.enabled) "已绑定到快捷栏" else "未绑定",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rule.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                    }
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggle(rule.id, it) },
                                )
                            }

                            RuleBlockMiniPreview(
                                rule = rule,
                                skillCatalog = EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG,
                                language = language,
                            )

                            HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = { editingStyleRule = rule },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("🎨 外观/文字", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = { onEditRule(rule) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("编辑积木", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onMove(rule.id, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMove(rule.id, 1) },
                                        enabled = idx < buttonRules.lastIndex,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteRule = rule },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        editingStyleRule?.let { rule ->
            var labelText by remember(rule.id) { mutableStateOf(rule.buttonLabel.ifBlank { rule.name }) }
            var colorHex by remember(rule.id) { mutableStateOf(rule.buttonColorHex) }
            val colorPresets = remember {
                listOf(
                    "" to "默认",
                    "#00838F" to "青蓝",
                    "#2E7D32" to "翠绿",
                    "#D84315" to "烈焰",
                    "#C62828" to "绯红",
                    "#1565C0" to "深蓝",
                    "#6A1B9A" to "紫罗兰",
                    "#EF6C00" to "琥珀",
                    "#AD1457" to "玫瑰",
                )
            }
            val emojiPresets = remember {
                listOf("⚡", "🔥", "❄️", "🌪️", "🧪", "💊", "🛡️", "⚔️", "🔮", "✨", "🔁", "⏹️")
            }
            val parsedPreviewColor = remember(colorHex) {
                parseShortcutHexColor(colorHex)
            }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { editingStyleRule = null },
                title = { Text("自定义按钮外观与文字", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // 实时预览
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = parsedPreviewColor ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = labelText.trim().ifBlank { rule.effectiveButtonLabel },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (parsedPreviewColor != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        androidx.compose.material3.OutlinedTextField(
                            value = labelText,
                            onValueChange = { labelText = it },
                            label = { Text("按钮文字（支持 Emoji）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            emojiPresets.forEach { emoji ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { labelText = "$emoji$labelText" },
                                ) {
                                    Text(
                                        text = emoji,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Text("按钮颜色", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            colorPresets.forEach { (hex, name) ->
                                val swColor = parseShortcutHexColor(hex)
                                val selected = colorHex.equals(hex, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = swColor ?: MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.4f),
                                    ),
                                    modifier = Modifier.clickable { colorHex = hex },
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (swColor != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        androidx.compose.material3.OutlinedTextField(
                            value = colorHex,
                            onValueChange = { colorHex = it.trim().take(9) },
                            label = { Text("自定义色值（如 #00838F，留空恢复默认）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onSaveRule(
                                rule.copy(
                                    buttonLabel = labelText.trim(),
                                    buttonColorHex = colorHex.trim(),
                                ),
                            )
                            editingStyleRule = null
                        },
                    ) {
                        Text("保存", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingStyleRule = null }) { Text("取消") }
                },
            )
        }

        pendingDeleteRule?.let { rule ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDeleteRule = null },
                title = { Text("删除快捷按钮规则？", fontWeight = FontWeight.Bold) },
                text = { Text("将删除按钮「${rule.effectiveButtonLabel}」及其条件积木，此操作无法撤销。") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(rule.id)
                            pendingDeleteRule = null
                        },
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteRule = null }) { Text("取消") }
                },
            )
        }
    }
}

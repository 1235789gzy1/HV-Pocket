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
    equippedWeapon: EquippedWeaponSnapshot,
    carriedItems: List<CarriedBattleItem>,
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onEditRule: (BattleRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onImport: (String, (Result<Int>) -> Unit) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()

    // 删除规则前二次确认（整条规则连同嵌套条件与动作一起删除，无法撤销）
    var pendingDeleteRule by remember { mutableStateOf<BattleRule?>(null) }
    var importMenuExpanded by remember { mutableStateOf(false) }
    var pendingJpxRaw by remember { mutableStateOf<String?>(null) }
    var pendingJpxModes by remember { mutableStateOf<List<JpxModeSummary>>(emptyList()) }
    var selectedJpxModes by remember { mutableStateOf<Set<String>>(emptySet()) }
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
        onImport(raw) { result ->
            result.onSuccess { count ->
                Toast.makeText(
                    context,
                    context.getString(R.string.battle_rule_imported_ok, count),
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
                title = { Text(stringResource(R.string.battle_rule_manager_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    Box {
                        TextButton(
                            onClick = { importMenuExpanded = true },
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.battle_rule_import))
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
                    TextButton(
                        onClick = {
                            if (rules.isEmpty()) return@TextButton
                            writeClipboardText(context, "Hentaiverse Battle Rules", BattleRuleCodec.encodeRules(rules))
                            Toast.makeText(
                                context,
                                context.getString(R.string.battle_rule_exported_all, rules.size),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.battle_rule_export_all))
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "weapon_banner") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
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
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onResetDefaults,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(stringResource(R.string.battle_rule_reset), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (rules.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.battle_rule_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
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
                                Text(
                                    text = "${idx + 1}. ${rule.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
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
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = selectedJpxModes.isNotEmpty(),
                        onClick = {
                            val chosen = selectedJpxModes
                            pendingJpxRaw = null
                            pendingJpxModes = emptyList()
                            JpxConfigImporter.convert(jpxRaw, chosen)
                                .onSuccess { converted ->
                                    val encoded = BattleRuleCodec.encodeRules(converted.rules)
                                    onImport(encoded) { saveRes ->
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
                        Text("转换并替换导入 (${selectedJpxModes.size})", fontWeight = FontWeight.Bold)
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
    is RuleAction.BasicAction -> {
        val modeZh = when (a.mode.lowercase()) {
            "attack" -> "普通攻击"
            "spirit" -> "灵动架势"
            "defend" -> "防御"
            "focus" -> "专注"
            else -> a.mode
        }
        "基础动作($modeZh)"
    }
    is RuleAction.GuiAlert -> "弹窗提醒「${a.title}」"
    is RuleAction.GuiToast -> "提示「${a.message}」"
    is RuleAction.PauseHoldAttack -> if (a.message.isNotBlank()) "暂停长按连击（${a.message}）" else "暂停长按连击"
    is RuleAction.PlaySound -> "提示音「${com.hentaiverse.app.feature.battle.domain.RuleAlertSound.fromName(a.sound).labelZh}」音量 ${a.volumePercent}%"
    is RuleAction.Vibrate -> "振动 ${a.durationMs}ms（强度 ${a.amplitude}）"
}

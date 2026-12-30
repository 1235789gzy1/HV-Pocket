package com.hv.pocket.feature.battle.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.hv.pocket.feature.battle.domain.ShortcutGridLayout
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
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
import androidx.compose.runtime.LaunchedEffect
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
import com.hv.pocket.R
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.domain.BattleMacroEngine
import com.hv.pocket.feature.battle.domain.RuleTargetFilter
import com.hv.pocket.feature.battle.data.BattleRuleCodec
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
import com.hv.pocket.feature.battle.data.RuleSkillCatalogEntry
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.battle.domain.BattleRuleEngine
import com.hv.pocket.feature.battle.domain.ConditionLogic
import com.hv.pocket.feature.battle.domain.JpxConfigImporter
import com.hv.pocket.feature.battle.domain.JpxModeSummary
import com.hv.pocket.feature.battle.domain.RuleAction
import com.hv.pocket.feature.battle.domain.RuleCondition
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot
import com.hv.pocket.feature.character.data.WeaponCategory

private fun tr(isZh: Boolean, zh: String, en: String): String = if (isZh) zh else en

/**
 * 全屏「战斗规则」管理页：
 * - 以积木缩略图直观展示每条规则的嵌套条件与动作
 * - 支持编辑任意规则（含默认预设），进入 Scratch/Blockly 风格积木编辑器
 * - 支持单条分享/复制 JSON（自动剔除个人物品槽位）、批量导出与剪贴板导入
 * - 自动检测规则中的物品槽位变动或未装备状态并高亮提醒
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    onReorder: (String, String) -> Unit = { _, _ -> },
    onDelete: (String) -> Unit,
    onImport: (String, Boolean, com.hv.pocket.feature.battle.domain.RuleTriggerKind?, (Result<Int>) -> Unit) -> Unit,
    onOpenBasicPresets: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = language.startsWith("zh")
    var pickedRuleId by remember { mutableStateOf<String?>(null) }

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
        val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val renderRuleCard: @Composable (Int, BattleRule, Modifier) -> Unit = { idx, rule, cardModifier ->
            val warnings = remember(rule, carriedItems) {
                BattleRuleEngine.inspectRuleItemWarnings(rule, carriedItems)
            }
            val isPicked = pickedRuleId == rule.id
            val isDropTarget = pickedRuleId != null && !isPicked
            Card(
                modifier = cardModifier
                    .combinedClickable(
                        onClick = {
                            val from = pickedRuleId
                            if (from != null) {
                                if (from != rule.id) onReorder(from, rule.id)
                                pickedRuleId = null
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            pickedRuleId = if (isPicked) null else rule.id
                        },
                    ),
                border = when {
                    isPicked -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    isDropTarget -> BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                    else -> null
                },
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
                            if (rule.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON) {
                                val gestureText = if (rule.buttonGestureMode == com.hv.pocket.feature.battle.domain.ButtonGestureMode.LONG_PRESS) {
                                    tr(isZh, "长按 ${rule.buttonHoldSeconds}秒", "Hold ${rule.buttonHoldSeconds}s")
                                } else if (rule.buttonTapCount <= 1) {
                                    tr(isZh, "单击", "Tap")
                                } else {
                                    tr(isZh, "连点 ${rule.buttonTapCount}次", "Tap ×${rule.buttonTapCount}")
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                ) {
                                    Text(
                                        text = tr(isZh, "🔘 战斗按钮「${rule.effectiveButtonLabel}」· $gestureText", "🔘 Shortcut \"${rule.effectiveButtonLabel}\" · $gestureText"),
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
                                Text(
                                    if (isZh) stringResource(R.string.eqa_copy_url).replace("链接", "规则") else "Copy Rule",
                                    style = MaterialTheme.typography.labelMedium,
                                )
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
                        Text(tr(isZh, "基础预设", "Basic Presets"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                                text = { Text(tr(isZh, "从剪贴板导入（原生 / JPX）", "Import from Clipboard (Native / JPX)")) },
                                onClick = {
                                    importMenuExpanded = false
                                    handleRawImport(readClipboardText(context).orEmpty())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr(isZh, "从文件导入（JPX txt / JSON）", "Import from File (JPX txt / JSON)")) },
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
                            Text(tr(isZh, "⇄ 同步", "⇄ Sync"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                            val localizedWeaponName = if (isZh) {
                                HvDictionary.equipment(equippedWeapon.rawName, "zh")
                            } else {
                                equippedWeapon.rawName
                            }
                            stringResource(
                                R.string.battle_rule_current_weapon,
                                localizedWeaponName,
                                if (isZh) equippedWeapon.category.zhLabel else equippedWeapon.category.enLabel,
                                if (isZh) {
                                    equippedWeapon.prefixZh.ifBlank { equippedWeapon.prefixEn.ifBlank { "-" } }
                                } else {
                                    equippedWeapon.prefixEn.ifBlank { equippedWeapon.prefixZh.ifBlank { "-" } }
                                },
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
                                text = tr(isZh, "当前还没有战斗条件规则", "No battle rules yet"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = tr(
                                    isZh,
                                    "你可以直接从「基础预设」挑选适合自己流派的模板（低血量保护、元素法师循环、三长效+法师魔药快捷按钮等），也可以从零自由拼接积木。",
                                    "Pick ready-made templates from Basic Presets (low-HP safety, elemental mage rotation, buff + potion shortcuts, etc.) or build your own from scratch.",
                                ),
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
                                    Text(tr(isZh, "浏览基础预设", "Browse Presets"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCreateNew,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(tr(isZh, "新建空白规则", "New Blank Rule"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                if (pickedRuleId != null) {
                    item(key = "reorder_banner") {
                        val pickedName = rules.firstOrNull { it.id == pickedRuleId }?.name ?: tr(isZh, "规则", "Rule")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tr(isZh, "✋ 已拿起「$pickedName」· 点击任意目标卡片插入排序", "✋ Picked up \"$pickedName\" · Tap any card to reorder"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { pickedRuleId = null }) {
                                    Text(tr(isZh, "取消", "Cancel"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                if (isLandscape) {
                    val rulePairs = rules.withIndex().toList().chunked(2)
                    itemsIndexed(
                        items = rulePairs,
                        key = { _, pair -> pair.joinToString("_") { it.value.id } },
                    ) { _, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            renderRuleCard(pair[0].index, pair[0].value, Modifier.weight(1f))
                            if (pair.size > 1) {
                                renderRuleCard(pair[1].index, pair[1].value, Modifier.weight(1f))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    itemsIndexed(rules, key = { _, r -> r.id }) { idx, rule ->
                        renderRuleCard(idx, rule, Modifier.fillMaxWidth().animateItem())
                    }
                }
            }
        }

        pendingDeleteRule?.let { rule ->
            val displayName = rule.name.ifBlank { tr(isZh, "未命名规则", "Untitled Rule") }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDeleteRule = null },
                title = { Text(tr(isZh, "删除规则？", "Delete Rule?"), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        tr(
                            isZh,
                            "将删除规则「$displayName」及其全部嵌套条件与执行动作，此操作无法撤销。",
                            "Delete rule \"$displayName\" along with all nested conditions and actions? This cannot be undone.",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(rule.id)
                            pendingDeleteRule = null
                        },
                    ) {
                        Text(tr(isZh, "删除", "Delete"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteRule = null }) { Text(tr(isZh, "取消", "Cancel")) }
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
                title = { Text(tr(isZh, "识别到 JPX 战斗配置", "JPX Battle Config Detected"), fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = tr(isZh, "请选择要转换为本应用规则的流派：", "Select profiles to convert into app rules:"),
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
                                        text = tr(
                                            isZh,
                                            "${mode.modeKey} · ${mode.supportCount} 辅助 / ${mode.attackCount} 攻击",
                                            "${mode.modeKey} · ${mode.supportCount} support / ${mode.attackCount} attack",
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = tr(isZh, "导入方式：", "Import mode:"),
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
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "增量导入\n(保留现有)", "Append\n(Keep existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                            FilterChip(
                                selected = jpxImportOverwrite,
                                onClick = { jpxImportOverwrite = true },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "覆盖导入\n(替换现有)", "Overwrite\n(Replace existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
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
                                    onImport(encoded, overwrite, null) { saveRes ->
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
                                tr(isZh, "覆盖导入 (${selectedJpxModes.size})", "Overwrite (${selectedJpxModes.size})")
                            } else {
                                tr(isZh, "增量导入 (${selectedJpxModes.size})", "Append (${selectedJpxModes.size})")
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
                        Text(tr(isZh, "取消", "Cancel"))
                    }
                },
            )
        }

        pendingJsonImport?.let { (rawJson, count) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingJsonImport = null },
                title = { Text(tr(isZh, "导入战斗规则配置", "Import Battle Rules"), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr(
                                isZh,
                                "已解析到 $count 条规则（目标：$worldLabel），请选择导入方式：",
                                "Parsed $count rule(s) (Target: $worldLabel). Choose import mode:",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !jsonImportOverwrite,
                                onClick = { jsonImportOverwrite = false },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "增量导入\n(保留现有)", "Append\n(Keep existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                            FilterChip(
                                selected = jsonImportOverwrite,
                                onClick = { jsonImportOverwrite = true },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "覆盖导入\n(替换现有)", "Overwrite\n(Replace existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                        }
                        if (jsonImportOverwrite) {
                            Text(
                                text = tr(
                                    isZh,
                                    "覆盖导入将清空当前世界的同类现有规则后再写入（纯战斗规则不会清除快捷按钮）。",
                                    "Overwriting clears existing rules of the same type in this world (battle rules will not clear shortcut buttons).",
                                ),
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
                            onImport(
                                rawJson,
                                overwrite,
                                com.hv.pocket.feature.battle.domain.RuleTriggerKind.ENEMY_TAP,
                            ) { result ->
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
                            text = if (jsonImportOverwrite) tr(isZh, "确认覆盖导入", "Confirm Overwrite") else tr(isZh, "确认增量导入", "Confirm Append"),
                            fontWeight = FontWeight.Bold,
                            color = if (jsonImportOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingJsonImport = null }) { Text(tr(isZh, "取消", "Cancel")) }
                },
            )
        }

        jpxReportText?.let { report ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { jpxReportText = null },
                title = { Text(tr(isZh, "JPX 配置导入完成", "JPX Import Complete"), fontWeight = FontWeight.Bold) },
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
                        Text(tr(isZh, "知道了", "OK"), fontWeight = FontWeight.Bold)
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

internal fun formatRuleSummary(rule: BattleRule, language: String = "zh"): String = buildString {
    val isZh = language.startsWith("zh")
    val joiner = if (rule.logic == ConditionLogic.ALL) tr(isZh, " 且 ", " AND ") else tr(isZh, " 或 ", " OR ")
    if (rule.conditions.isEmpty()) {
        append(tr(isZh, "始终满足", "Always"))
    } else {
        append(tr(isZh, "如果 ", "If "))
        append(rule.conditions.joinToString(joiner) { formatCondition(it, language) })
    }
    if (rule.childRules.isNotEmpty()) {
        rule.childRules.forEach { child ->
            append("\n  ↳ ")
            append(formatRuleSummary(child, language))
        }
    }
    // 多动作：按执行顺序逐条列出
    val acts = rule.effectiveActions
    acts.forEachIndexed { idx, act ->
        append(if (idx == 0) tr(isZh, "\n那么 ", "\nThen ") else tr(isZh, "\n然后 ", "\nNext "))
        append(formatAction(act, language))
    }
}

internal fun displayWeaponCategory(raw: String, language: String = "zh"): String {
    val cat = WeaponCategory.fromQuery(raw) ?: return raw
    return if (language.startsWith("zh")) cat.zhLabel else cat.enLabel
}

/** 自身资源条件的中文名（HP/MP/SP/斗气）。 */
internal fun displayVitalKind(
    kind: com.hv.pocket.feature.battle.domain.VitalKind,
    language: String = "zh",
): String {
    val isZh = language.startsWith("zh")
    return when (kind) {
        com.hv.pocket.feature.battle.domain.VitalKind.HP -> tr(isZh, "生命", "HP")
        com.hv.pocket.feature.battle.domain.VitalKind.MP -> tr(isZh, "魔力", "MP")
        com.hv.pocket.feature.battle.domain.VitalKind.SP -> tr(isZh, "灵力", "SP")
        com.hv.pocket.feature.battle.domain.VitalKind.OVERCHARGE -> tr(isZh, "斗气", "OC")
    }
}

private fun displayRuleSkillOrItemZh(raw: String, language: String = "zh"): String {
    val isZh = language.startsWith("zh")
    val lang = if (isZh) "zh" else "en"
    val knownItem = BattleMacroEngine.ALL_BATTLE_ITEMS.firstOrNull {
        it.nameEn.equals(raw, ignoreCase = true) ||
            HvDictionary.item(it.nameEn, "zh").equals(raw, ignoreCase = true)
    }
    if (knownItem != null) {
        return if (isZh) HvDictionary.item(raw, "zh") else knownItem.nameEn
    }
    val itemLoc = HvDictionary.item(raw, lang)
    if (itemLoc != raw) return itemLoc
    return BattleLogTranslator.displayEffectName(raw, lang)
}

internal fun formatTargetFilter(filter: RuleTargetFilter?, language: String = "zh"): String {
    val isZh = language.startsWith("zh")
    val lang = if (isZh) "zh" else "en"
    return when (filter) {
        null -> ""
        is RuleTargetFilter.ByEffect -> {
            val eff = BattleLogTranslator.displayEffectName(filter.effectName, lang)
            if (isZh) {
                val yn = if (filter.negated) "无" else "有"
                "【选${yn}「$eff」怪】"
            } else {
                val yn = if (filter.negated) "w/o" else "w/"
                "[Target $yn $eff] "
            }
        }
        RuleTargetFilter.LowestHp -> tr(isZh, "【选血量最低怪】", "[Lowest HP] ")
        RuleTargetFilter.HighestHp -> tr(isZh, "【选血量最高怪】", "[Highest HP] ")
        RuleTargetFilter.Elite -> tr(isZh, "【选精英怪】", "[Elite] ")
        is RuleTargetFilter.ByPosition -> if (isZh) {
            if (filter.reverse) "【选倒数第${filter.index}怪】" else "【选正序第${filter.index}怪】"
        } else {
            if (filter.reverse) "[#${filter.index} from end] " else "[#${filter.index}] "
        }
        is RuleTargetFilter.PriorityChain -> tr(isZh, "【优先选怪(${filter.tiers.size}级)】", "[Priority(${filter.tiers.size})] ")
    }
}

internal fun formatCondition(c: RuleCondition, language: String = "zh"): String {
    val isZh = language.startsWith("zh")
    val lang = if (isZh) "zh" else "en"
    val yn = if (isZh) (if (c.negated) "否" else "是") else (if (c.negated) "is not" else "is")
    val hasYn = if (isZh) (if (c.negated) "否" else "是") else (if (c.negated) "lacks" else "has")
    return when (c) {
        is RuleCondition.WeaponCategoryIs -> if (isZh) {
            "主手 $yn ${displayWeaponCategory(c.category, lang)}"
        } else {
            "Main Hand $yn ${displayWeaponCategory(c.category, lang)}"
        }
        is RuleCondition.WeaponPrefixIs -> if (isZh) {
            "主手前缀 $yn ${HvDictionary.equipment(c.prefix, "zh")}"
        } else {
            "Main Prefix $yn ${HvDictionary.equipment(c.prefix, lang)}"
        }
        is RuleCondition.WeaponSuffixIs -> if (isZh) {
            "主手后缀 $yn ${HvDictionary.equipment(c.suffix, "zh")}"
        } else {
            "Main Suffix $yn ${HvDictionary.equipment(c.suffix, lang)}"
        }
        is RuleCondition.OffHandCategoryIs -> if (isZh) {
            "副手 $yn ${displayWeaponCategory(c.category, lang)}"
        } else {
            "Off Hand $yn ${displayWeaponCategory(c.category, lang)}"
        }
        is RuleCondition.OffHandPrefixIs -> if (isZh) {
            "副手前缀 $yn ${HvDictionary.equipment(c.prefix, "zh")}"
        } else {
            "Off Prefix $yn ${HvDictionary.equipment(c.prefix, lang)}"
        }
        is RuleCondition.OffHandSuffixIs -> if (isZh) {
            "副手后缀 $yn ${HvDictionary.equipment(c.suffix, "zh")}"
        } else {
            "Off Suffix $yn ${HvDictionary.equipment(c.suffix, lang)}"
        }
        is RuleCondition.TargetHasEffect -> if (isZh) {
            "怪物 $yn ${BattleLogTranslator.displayEffectName(c.effectName, "zh")}"
        } else {
            "Target $hasYn ${BattleLogTranslator.displayEffectName(c.effectName, lang)}"
        }
        is RuleCondition.TargetHpCompare -> if (isZh) {
            "怪物HP ${c.op.symbol} ${c.percent}%"
        } else {
            "Target HP ${c.op.symbol} ${c.percent}%"
        }
        is RuleCondition.TargetIsElite -> if (isZh) "怪物 $yn 精英" else "Target $yn Elite"
        is RuleCondition.PlayerHasEffect -> if (isZh) {
            "自身 $yn ${BattleLogTranslator.displayEffectName(c.effectName, "zh")}"
        } else {
            "Self $hasYn ${BattleLogTranslator.displayEffectName(c.effectName, lang)}"
        }
        is RuleCondition.PlayerVitalCompare -> if (isZh) {
            "自身${displayVitalKind(c.vital, lang)} ${c.op.symbol} ${c.percent}%"
        } else {
            "Self ${displayVitalKind(c.vital, lang)} ${c.op.symbol} ${c.percent}%"
        }
        is RuleCondition.PlayerSparkTriggered -> if (isZh) "生命火花 $yn 已触发" else "Spark of Life $yn triggered"
        is RuleCondition.EnemyCountCompare -> if (isZh) {
            "存活怪数 ${c.op.symbol} ${c.count}"
        } else {
            "Alive Enemies ${c.op.symbol} ${c.count}"
        }
        is RuleCondition.SkillReady -> {
            val disp = displayRuleSkillOrItemZh(c.skillQuery, lang)
            if (isZh) "「$disp」$yn 可用" else "\"$disp\" $yn ready"
        }
        is RuleCondition.AllEnemiesHaveEffect -> {
            // 取反时真正的语义是「存在任意一只怪没有该状态」，直接写清楚避免误读成「所有怪都没有」
            val eff = BattleLogTranslator.displayEffectName(c.effectName, lang)
            if (isZh) {
                if (c.negated) "存在怪物缺少「$eff」" else "所有怪物都有「$eff」"
            } else {
                if (c.negated) "Any enemy lacks \"$eff\"" else "All enemies have \"$eff\""
            }
        }
        is RuleCondition.PlayerEffectDurationCompare -> {
            val eff = BattleLogTranslator.displayEffectName(c.effectName, lang)
            if (isZh) {
                val neg = if (c.negated) "否 " else ""
                "自身「$eff」${neg}剩余 ${c.op.symbol} ${c.turns} 回合"
            } else {
                val neg = if (c.negated) "NOT " else ""
                "Self \"$eff\" ${neg}left ${c.op.symbol} ${c.turns}T"
            }
        }
        is RuleCondition.TargetEffectDurationCompare -> {
            val eff = BattleLogTranslator.displayEffectName(c.effectName, lang)
            if (isZh) {
                val neg = if (c.negated) "否 " else ""
                "怪物「$eff」${neg}剩余 ${c.op.symbol} ${c.turns} 回合"
            } else {
                val neg = if (c.negated) "NOT " else ""
                "Target \"$eff\" ${neg}left ${c.op.symbol} ${c.turns}T"
            }
        }
        is RuleCondition.PlayerSpiritActive -> if (isZh) "灵动架势 $yn 开启" else "Spirit Stance $yn active"
        is RuleCondition.RoundCompare -> if (isZh) "当前轮次 ${c.op.symbol} ${c.round}" else "Round ${c.op.symbol} ${c.round}"
        is RuleCondition.TargetNameMatches -> if (isZh) {
            "怪物名称 $yn 含「${c.nameQuery}」"
        } else {
            val verb = if (c.negated) "does not contain" else "contains"
            "Target name $verb \"${c.nameQuery}\""
        }
        is RuleCondition.BattleTypeIs -> {
            val bt = com.hv.pocket.feature.battle.domain.BattleType.fromQuery(c.battleType)
            val label = if (isZh) bt?.zhLabel ?: c.battleType else bt?.enLabel ?: c.battleType
            if (isZh) "战局类型 $yn 「$label」" else "Battle Type $yn \"$label\""
        }
        is RuleCondition.EliteCountCompare -> if (isZh) "精英/Boss数 ${c.op.symbol} ${c.count}" else "Elites/Bosses ${c.op.symbol} ${c.count}"
        is RuleCondition.TowerFloorCompare -> if (isZh) "塔楼层数 ${c.op.symbol} 第${c.floor}层" else "Tower Floor ${c.op.symbol} F${c.floor}"
        is RuleCondition.PlayerLevelCompare -> if (isZh) "角色等级 ${c.op.symbol} Lv.${c.level}" else "Player Level ${c.op.symbol} Lv.${c.level}"
        is RuleCondition.DefeatedCountCompare -> if (isZh) "已击杀数 ${c.op.symbol} ${c.count}" else "Defeated ${c.op.symbol} ${c.count}"
        is RuleCondition.TargetSlotCompare -> if (isZh) "怪物站位 ${c.op.symbol} ${c.slot}号位" else "Target Slot ${c.op.symbol} #${c.slot}"
        is RuleCondition.RoundLeftCompare -> if (isZh) "剩余轮次 ${c.op.symbol} ${c.rounds}" else "Rounds Left ${c.op.symbol} ${c.rounds}"
        is RuleCondition.RoundTotalCompare -> if (isZh) "总轮次 ${c.op.symbol} ${c.rounds}" else "Total Rounds ${c.op.symbol} ${c.rounds}"
        is RuleCondition.DifficultyIs -> if (isZh) "挑战难度 $yn ${c.difficulty}" else "Difficulty $yn ${c.difficulty}"
        is RuleCondition.Disabled -> if (isZh) "🚫 禁用" else "🚫 Disabled"
    }
}

internal fun formatAction(a: RuleAction, language: String = "zh"): String {
    val isZh = language.startsWith("zh")
    val lang = if (isZh) "zh" else "en"
    return when (a) {
        is RuleAction.CastSkill -> if (isZh) {
            "${formatTargetFilter(a.targetFilter, lang)}释放「${BattleLogTranslator.displayEffectName(a.skillQuery, "zh")}」"
        } else {
            "${formatTargetFilter(a.targetFilter, lang)}Cast \"${BattleLogTranslator.displayEffectName(a.skillQuery, lang)}\""
        }
        is RuleAction.CastSequence -> if (isZh) {
            "${formatTargetFilter(a.targetFilter, lang)}顺序使用 {${a.skillQueries.joinToString(" → ") { displayRuleSkillOrItemZh(it, lang) }}}"
        } else {
            "${formatTargetFilter(a.targetFilter, lang)}Sequence {${a.skillQueries.joinToString(" → ") { displayRuleSkillOrItemZh(it, lang) }}}"
        }
        is RuleAction.UseItem -> {
            val slotPart = a.slotKey?.takeIf { it.isNotBlank() }?.let {
                if (isZh) " [槽位 ${EquippedBattleItemsCache.formatSlotLabel(it)}]" else " [Slot ${EquippedBattleItemsCache.formatSlotLabel(it)}]"
            }.orEmpty()
            if (isZh) "使用道具「${HvDictionary.item(a.itemQuery, "zh")}」$slotPart" else "Use \"${HvDictionary.item(a.itemQuery, lang)}\"$slotPart"
        }
        is RuleAction.UseItemsBatch -> {
            val joined = a.itemQueries.joinToString(" + ") { displayRuleSkillOrItemZh(it, lang) }
            val suffix = if (a.skipIfBuffActive) tr(isZh, "（<${a.refreshBelowTurns}T 可续）", " (refresh <${a.refreshBelowTurns}T)") else ""
            val tgt = formatTargetFilter(a.targetFilter, lang)
            if (isZh) "同时使用 {$joined}$suffix$tgt" else "Use Together {$joined}$suffix$tgt"
        }
        is RuleAction.BasicAction -> {
            val modeLabel = if (isZh) {
                when (a.mode.lowercase()) {
                    "attack" -> "普通攻击"
                    "spirit_on" -> "开启灵动架势"
                    "spirit_off" -> "关闭灵动架势"
                    "spirit" -> "切换灵动架势"
                    "defend" -> "防御"
                    "focus" -> "专注"
                    else -> a.mode
                }
            } else {
                when (a.mode.lowercase()) {
                    "attack" -> "Attack"
                    "spirit_on" -> "Enable Spirit"
                    "spirit_off" -> "Disable Spirit"
                    "spirit" -> "Toggle Spirit"
                    "defend" -> "Defend"
                    "focus" -> "Focus"
                    else -> a.mode
                }
            }
            if (isZh) "${formatTargetFilter(a.targetFilter, lang)}基础动作($modeLabel)" else "${formatTargetFilter(a.targetFilter, lang)}Basic ($modeLabel)"
        }
        is RuleAction.GuiAlert -> if (isZh) "弹窗提醒「${a.title}」" else "Alert \"${a.title}\""
        is RuleAction.GuiToast -> if (isZh) "提示「${a.message}」" else "Toast \"${a.message}\""
        is RuleAction.PauseHoldAttack -> if (isZh) {
            if (a.message.isNotBlank()) "暂停长按连击（${a.message}）" else "暂停长按连击"
        } else {
            if (a.message.isNotBlank()) "Pause Hold-Attack (${a.message})" else "Pause Hold-Attack"
        }
        is RuleAction.StopAllLoops -> if (isZh) {
            if (a.message.isNotBlank()) "停止所有循环（${a.message}）" else "停止所有循环"
        } else {
            if (a.message.isNotBlank()) "Stop All Loops (${a.message})" else "Stop All Loops"
        }
        is RuleAction.PlaySound -> {
            val soundEnum = com.hv.pocket.feature.battle.domain.RuleAlertSound.fromName(a.sound)
            val soundLabel = if (isZh) soundEnum.labelZh else soundEnum.name.lowercase().replaceFirstChar { it.uppercase() }
            if (isZh) "提示音「$soundLabel」音量 ${a.volumePercent}%" else "Sound \"$soundLabel\" (${a.volumePercent}%)"
        }
        is RuleAction.Vibrate -> if (isZh) "振动 ${a.durationMs}ms（强度 ${a.amplitude}）" else "Vibrate ${a.durationMs}ms (amp ${a.amplitude})"
    }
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
    onAddRulesBatch: (List<BattleRule>) -> Unit = {},
    onEditBeforeAdd: (BattleRuleEngine.RulePresetTemplate) -> Unit,
    onEditRuleBeforeAdd: (BattleRule) -> Unit = {},
) {
    val context = LocalContext.current
    val isZh = LocalConfiguration.current.locales[0]?.language?.startsWith("zh") == true
    var activeTab by rememberSaveable { mutableStateOf(0) } // 0 = 内置预设, 1 = JPX-PLUS 商店
    val allTemplates = remember { BattleRuleEngine.basicPresets() }
    val categories = remember(allTemplates) {
        listOf("全部") + allTemplates.map { it.category }.distinct()
    }
    val visibleTemplates = remember(allTemplates, selectedCategory) {
        if (selectedCategory == "全部") allTemplates else allTemplates.filter { it.category == selectedCategory }
    }
    fun displayCategory(cat: String): String = if (isZh) {
        cat
    } else {
        when (cat) {
            "全部" -> "All"
            "安全防护" -> "Safety"
            "流派循环" -> "Rotations"
            "半自动战斗" -> "Semi-Auto"
            "战斗快捷按钮" -> "Shortcut Buttons"
            else -> cat
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr(isZh, "预设与策略商店", "Presets & Store"), fontWeight = FontWeight.Bold) },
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
            androidx.compose.material3.TabRow(selectedTabIndex = activeTab) {
                androidx.compose.material3.Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Text(
                            text = tr(isZh, "内置预设", "Built-in"),
                            fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
                androidx.compose.material3.Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Text(
                            text = tr(isZh, "JPX-PLUS 商店", "JPX-PLUS Store"),
                            fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }

            if (activeTab == 1) {
                JpxPlusStoreTabContent(
                    isZh = isZh,
                    onImportRules = onAddRulesBatch,
                    onEditRuleBeforeAdd = onEditRuleBeforeAdd,
                )
                return@Column
            }

            Text(
                text = tr(
                    isZh,
                    "可按需直接添加多个预设，或点「预览并编辑」微调后保存；返回时会自动记住当前浏览位置。",
                    "Add multiple presets directly, or tap \"Preview & Edit\" to customize before saving. Your scroll position is remembered.",
                ),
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
                        label = { Text(displayCategory(cat), style = MaterialTheme.typography.labelSmall) },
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
                    val isButtonRule = tpl.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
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
                                    text = tpl.displayTitle(isZh),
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
                                        text = if (isButtonRule) tr(isZh, "🔘 战斗按钮", "🔘 Shortcut") else tr(isZh, "🎯 点击怪物", "🎯 Enemy Tap"),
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
                                text = tpl.displaySummary(isZh),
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
                                    Text(tr(isZh, "预览并编辑", "Preview & Edit"), style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.width(6.dp))
                                androidx.compose.material3.FilledTonalButton(
                                    onClick = {
                                        onAddDirectly(tpl)
                                        Toast.makeText(
                                            context,
                                            tr(isZh, "已添加预设「${tpl.title}」", "Added preset \"${tpl.displayTitle(false)}\""),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr(isZh, "直接添加", "Add"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                item(key = "community_jpx_portal") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = tr(
                                    isZh,
                                    "需要爬塔 / 压榨界 / 战法师等进阶配置？",
                                    "Looking for Tower / Grindfest / Battlecaster JPX presets?",
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = tr(
                                    isZh,
                                    "App 内置预设定位为安全开箱即用；更多高难场景与全流派原版 JPX 配置（狗头哥 / qiao 姐），请前往官网「脚本推荐」查看积木预览并下载，随后在本页通过「导入」导入即可。",
                                    "Built-in presets are designed for safe everyday use. For high-difficulty Tower, Grindfest, and full-build JPX configs, visit the website Presets page to preview and download, then import here.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse("https://1235789gzy1.github.io/HV-Pocket/presets/"),
                                                ),
                                            )
                                        }
                                    },
                                ) {
                                    Text(
                                        text = tr(isZh, "打开官网脚本推荐 ↗", "Open Website Presets ↗"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JpxPlusStoreTabContent(
    isZh: Boolean,
    onImportRules: (List<BattleRule>) -> Unit,
    onEditRuleBeforeAdd: (BattleRule) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<com.hv.pocket.feature.battle.data.JpxPlusStoreCatalog?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var worldFilter by rememberSaveable { mutableStateOf("ALL") } // ALL / Persistent / Isekai
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var busyEntryId by remember { mutableStateOf<Int?>(null) }
    var importReportText by remember { mutableStateOf<String?>(null) }
    var expandedDescIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    fun loadCatalog(force: Boolean) {
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = com.hv.pocket.feature.battle.data.JpxPlusStoreRepository.fetchCatalog(forceRefresh = force)
            res.onSuccess { catalog = it }
                .onFailure { errorMsg = it.message ?: tr(isZh, "加载策略商店失败", "Failed to load store catalog") }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadCatalog(force = false)
    }

    importReportText?.let { report ->
        AlertDialog(
            onDismissRequest = { importReportText = null },
            title = { Text(tr(isZh, "策略导入完成", "Strategy Imported"), fontWeight = FontWeight.Bold) },
            text = { Text(report, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { importReportText = null }) {
                    Text(tr(isZh, "知道了", "OK"))
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 来源署名与刷新栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = tr(
                    isZh,
                    "来源：JPX-PLUS 社区策略商店（只读，SHA-256 校验后自动转为本应用积木）",
                    "Source: JPX-PLUS Community Config Store (read-only, SHA-256 verified)",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(com.hv.pocket.feature.battle.data.JpxPlusStoreRepository.REPO_URL),
                            ),
                        )
                    }
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            ) {
                Text(tr(isZh, "仓库 ↗", "Repo ↗"), style = MaterialTheme.typography.labelSmall)
            }
            IconButton(
                onClick = { if (!isLoading) loadCatalog(force = true) },
                enabled = !isLoading,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = tr(isZh, "刷新", "Refresh"),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 世界筛选 + 搜索框
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "ALL" to tr(isZh, "全部", "All"),
                "Persistent" to tr(isZh, "主世界", "Persistent"),
                "Isekai" to tr(isZh, "异世界", "Isekai"),
            ).forEach { (key, label) ->
                androidx.compose.material3.FilterChip(
                    selected = worldFilter == key,
                    onClick = { worldFilter = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = {
                Text(
                    tr(isZh, "搜索标题、作者、流派（如 Staff / Tower）…", "Search title, author, mode…"),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            textStyle = MaterialTheme.typography.bodySmall,
        )

        when {
            isLoading && catalog == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = tr(isZh, "正在拉取 JPX-PLUS 策略目录…", "Loading JPX-PLUS catalog…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            errorMsg != null && catalog == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = tr(
                                isZh,
                                "无法连接到 JPX-PLUS 策略仓库：$errorMsg",
                                "Failed to reach JPX-PLUS store: $errorMsg",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        androidx.compose.material3.FilledTonalButton(onClick = { loadCatalog(force = true) }) {
                            Text(tr(isZh, "重试", "Retry"))
                        }
                    }
                }
            }
            else -> {
                val q = searchQuery.trim().lowercase()
                val entries = remember(catalog, worldFilter, q) {
                    catalog?.entries.orEmpty().filter { e ->
                        val worldOk = worldFilter == "ALL" ||
                            e.world.equals(worldFilter, ignoreCase = true) ||
                            e.world.equals("Any", ignoreCase = true)
                        val queryOk = q.isEmpty() ||
                            e.title.lowercase().contains(q) ||
                            e.author.lowercase().contains(q) ||
                            e.description.lowercase().contains(q) ||
                            e.effectiveModes().any { it.lowercase().contains(q) }
                        worldOk && queryOk
                    }
                }

                if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tr(isZh, "没有匹配的社区策略", "No matching community strategies"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(entries, key = { _, e -> e.id }) { _, entry ->
                            val isBusy = busyEntryId == entry.id
                            val isDescExpanded = entry.id in expandedDescIds
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = entry.title.ifBlank { entry.effectiveModes().joinToString(", ") },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (entry.world.equals("Isekai", ignoreCase = true)) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            },
                                        ) {
                                            Text(
                                                text = entry.displayWorld(isZh),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (entry.world.equals("Isekai", ignoreCase = true)) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }

                                    // 作者、流派、评分、更新时间
                                    val metaParts = buildList {
                                        if (entry.author.isNotBlank()) add("@${entry.author}")
                                        entry.effectiveModes().firstOrNull()?.let { add(it) }
                                        if (entry.rating.count > 0) {
                                            add("★ ${String.format(java.util.Locale.US, "%.1f", entry.rating.average)} (${entry.rating.count})")
                                        }
                                        if (entry.shortDate().isNotBlank()) add(entry.shortDate())
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    if (entry.description.isNotBlank()) {
                                        Text(
                                            text = entry.description.trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (isDescExpanded) Int.MAX_VALUE else 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable {
                                                expandedDescIds = if (isDescExpanded) {
                                                    expandedDescIds - entry.id
                                                } else {
                                                    expandedDescIds + entry.id
                                                }
                                            },
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (entry.issueUrl.isNotBlank()) {
                                            TextButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            android.content.Intent(
                                                                android.content.Intent.ACTION_VIEW,
                                                                android.net.Uri.parse(entry.issueUrl),
                                                            ),
                                                        )
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(tr(isZh, "原帖 ↗", "Source ↗"), style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        TextButton(
                                            enabled = busyEntryId == null,
                                            onClick = {
                                                scope.launch {
                                                    busyEntryId = entry.id
                                                    val res = com.hv.pocket.feature.battle.data.JpxPlusStoreRepository.fetchAndConvert(entry)
                                                    busyEntryId = null
                                                    res.onSuccess { converted ->
                                                        val first = converted.rules.firstOrNull()
                                                        if (first != null) {
                                                            onEditRuleBeforeAdd(first)
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                tr(isZh, "未解析出可用规则", "No rules found in config"),
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        }
                                                    }.onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            tr(isZh, "拉取失败：${err.message}", "Fetch failed: ${err.message}"),
                                                            Toast.LENGTH_LONG,
                                                        ).show()
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(tr(isZh, "预览并编辑", "Preview"), style = MaterialTheme.typography.labelMedium)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        androidx.compose.material3.FilledTonalButton(
                                            enabled = busyEntryId == null,
                                            onClick = {
                                                scope.launch {
                                                    busyEntryId = entry.id
                                                    val res = com.hv.pocket.feature.battle.data.JpxPlusStoreRepository.fetchAndConvert(entry)
                                                    busyEntryId = null
                                                    res.onSuccess { converted ->
                                                        onImportRules(converted.rules)
                                                        importReportText = buildString {
                                                            append(tr(isZh, "已从 JPX-PLUS 商店导入「${entry.title}」\n", "Imported \"${entry.title}\" from JPX-PLUS Store\n"))
                                                            append(converted.buildSummaryText())
                                                        }
                                                    }.onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            tr(isZh, "导入失败：${err.message}", "Import failed: ${err.message}"),
                                                            Toast.LENGTH_LONG,
                                                        ).show()
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        ) {
                                            if (isBusy) {
                                                androidx.compose.material3.CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            } else {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = if (isBusy) tr(isZh, "导入中…", "Importing…") else tr(isZh, "一键导入", "Import"),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    onReorder: (String, String) -> Unit = { _, _ -> },
    onSaveRule: (BattleRule) -> Unit = {},
    onSaveRulesBatch: (List<BattleRule>) -> Unit = { list -> list.forEach(onSaveRule) },
    onImport: (String, Boolean, (Result<Int>) -> Unit) -> Unit = { _, _, _ -> },
    onEditRule: (BattleRule) -> Unit,
    onDelete: (String) -> Unit,
    onCreateNewButtonRule: () -> Unit,
    onOpenButtonPresets: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = language.startsWith("zh")
    var pendingDeleteRule by remember { mutableStateOf<BattleRule?>(null) }
    var editingStyleRule by remember { mutableStateOf<BattleRule?>(null) }
    var expandedPreviewIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickedButtonId by remember { mutableStateOf<String?>(null) }
    var draggedButtonId by remember { mutableStateOf<String?>(null) }
    var dragButtonOffsetY by remember { mutableStateOf(0f) }
    var dragButtonAutoScrollPx by remember { mutableStateOf(0f) }
    var dragButtonStartIdx by remember { mutableStateOf(-1) }
    var dragButtonCurrentIdx by remember { mutableStateOf(-1) }
    var selectedGridRuleId by remember { mutableStateOf<String?>(null) }
    var isGridDragging by remember { mutableStateOf(false) }
    var showBtnImportMenu by remember { mutableStateOf(false) }
    var pendingBtnImport by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var btnImportOverwrite by remember { mutableStateOf(false) }
    var localButtonRules by remember { mutableStateOf(buttonRules) }
    val latestButtonRules by androidx.compose.runtime.rememberUpdatedState(buttonRules)
    LaunchedEffect(buttonRules, draggedButtonId) {
        if (draggedButtonId == null) {
            localButtonRules = buttonRules
        }
    }
    // 长按拿起卡片拖动至列表顶部/底部边缘时，持续自动滚动并同步检测穿插换位
    LaunchedEffect(draggedButtonId) {
        val activeId = draggedButtonId ?: return@LaunchedEffect
        while (draggedButtonId == activeId) {
            val speed = dragButtonAutoScrollPx
            if (speed != 0f) {
                val consumed = listState.scrollBy(speed)
                if (consumed != 0f) {
                    val visible = listState.layoutInfo.visibleItemsInfo
                    val curItem = visible.firstOrNull { it.key == activeId }
                    if (curItem != null) {
                        val draggedCenter = curItem.offset + curItem.size / 2f + dragButtonOffsetY
                        val curIdx = localButtonRules.indexOfFirst { it.id == activeId }
                        if (curIdx >= 0) {
                            val swapTarget = visible.firstOrNull { info ->
                                val keyStr = info.key as? String ?: return@firstOrNull false
                                if (keyStr == activeId) return@firstOrNull false
                                val tIdx = localButtonRules.indexOfFirst { it.id == keyStr }
                                if (tIdx < 0) return@firstOrNull false
                                val tCenter = info.offset + info.size / 2f
                                (tIdx > curIdx && draggedCenter > tCenter) || (tIdx < curIdx && draggedCenter < tCenter)
                            }
                            if (swapTarget != null) {
                                val targetId = swapTarget.key as String
                                val tIdx = localButtonRules.indexOfFirst { it.id == targetId }
                                if (tIdx >= 0 && tIdx != curIdx) {
                                    val mutable = localButtonRules.toMutableList()
                                    val moved = mutable.removeAt(curIdx)
                                    mutable.add(tIdx, moved)
                                    localButtonRules = mutable
                                    dragButtonCurrentIdx = tIdx
                                    dragButtonOffsetY += (curItem.offset - swapTarget.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                }
            }
            kotlinx.coroutines.delay(16L)
        }
    }
    fun commitGridBatch(updated: List<BattleRule>) {
        if (updated.isEmpty()) return
        val byId = updated.associateBy { it.id }
        localButtonRules = localButtonRules.map { byId[it.id] ?: it }
        onSaveRulesBatch(updated)
    }
    fun handleButtonRawImport(raw: String) {
        if (raw.isBlank()) {
            Toast.makeText(context, context.getString(R.string.battle_rule_import_failed), Toast.LENGTH_SHORT).show()
            return
        }
        val parsedCount = if (JpxConfigImporter.isJpxConfig(raw)) {
            JpxConfigImporter.convert(raw).map { it.rules.size }
        } else {
            BattleRuleCodec.decodeImportedRules(raw).map { it.size }
        }
        parsedCount.onSuccess { count ->
            pendingBtnImport = raw to count
            btnImportOverwrite = false
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.battle_rule_import_failed), Toast.LENGTH_SHORT).show()
        }
    }
    val btnFileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (raw.isNullOrBlank()) {
            Toast.makeText(context, context.getString(R.string.battle_rule_import_failed), Toast.LENGTH_SHORT).show()
        } else {
            handleButtonRawImport(raw)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = { Text("${tr(isZh, "快捷按钮", "Shortcut Buttons")} · $worldLabel", fontWeight = FontWeight.Bold) },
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
                Icon(Icons.Default.Add, contentDescription = tr(isZh, "新建按钮规则", "New Shortcut Button"))
            }
        },
    ) { innerPadding ->
        val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

        val actionBarContent: @Composable () -> Unit = {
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
                        Text(tr(isZh, "基础预设", "Basic Presets"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Box {
                        OutlinedButton(
                            onClick = { showBtnImportMenu = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(stringResource(R.string.battle_rule_import), style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(
                            expanded = showBtnImportMenu,
                            onDismissRequest = { showBtnImportMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(tr(isZh, "从剪贴板导入（绑定为快捷按钮）", "Import from Clipboard (as Shortcut Buttons)")) },
                                onClick = {
                                    showBtnImportMenu = false
                                    val raw = readClipboardText(context).orEmpty()
                                    handleButtonRawImport(raw)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr(isZh, "从文件导入 (.json / .txt)", "Import from File (.json / .txt)")) },
                                onClick = {
                                    showBtnImportMenu = false
                                    btnFileImportLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                                },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (buttonRules.isEmpty()) {
                                Toast.makeText(context, tr(isZh, "当前没有可导出的快捷按钮", "No shortcut buttons to export"), Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            writeClipboardText(context, "HV Shortcut Buttons", BattleRuleCodec.encodeRules(buttonRules))
                            Toast.makeText(
                                context,
                                context.getString(R.string.battle_rule_exported_all, buttonRules.size),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.battle_rule_export_all), style = MaterialTheme.typography.labelSmall)
                    }
                    if (onRequestSync != null) {
                        OutlinedButton(
                            onClick = onRequestSync,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(tr(isZh, "⇄ 同步", "⇄ Sync"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
        }

        val headerTipContent: @Composable () -> Unit = {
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
                            text = tr(
                                isZh,
                                "所有触发方式设为「战斗快捷按钮」的条件积木会自动汇聚到这里。可开关绑定、排序，也可自定义栏位行列数、按钮颜色与 Emoji 文字。",
                                "All rules set to \"Shortcut Button\" trigger appear here. Toggle binding, reorder, or customize grid dimensions, button colors, and emoji labels.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val colsDesc = if (shortcutColumns == 0) tr(isZh, "自动列数", "Auto cols") else tr(isZh, "${shortcutColumns} 列", "$shortcutColumns cols")
                        val rowsDesc = if (shortcutRows == 0) tr(isZh, "全部铺开", "Auto rows") else tr(isZh, "最多 ${shortcutRows} 行", "Max $shortcutRows rows")
                        Text(
                            text = tr(
                                isZh,
                                "当前栏位布局：$colsDesc × $rowsDesc（在下方实时预览中可直接拖动排布与缩放）",
                                "Grid layout: $colsDesc × $rowsDesc (drag to arrange & resize below)",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
        }

        val layoutEditorCardContent: @Composable () -> Unit = {
                val enabledButtons = remember(localButtonRules) { localButtonRules.filter { it.enabled } }
                    val gridLayout = remember(enabledButtons, shortcutColumns, shortcutRows) {
                        ShortcutGridLayout.resolve(enabledButtons, shortcutColumns, shortcutRows)
                    }
                    val selectedPlacement = gridLayout.placements.firstOrNull { it.rule.id == selectedGridRuleId }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = tr(
                                        isZh,
                                        "📐 快捷按钮实时预览（${gridLayout.columns} 列 × ${gridLayout.rows} 行）",
                                        "📐 Live Grid Preview (${gridLayout.columns} cols × ${gridLayout.rows} rows)",
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                TextButton(
                                    onClick = {
                                        val resetList = enabledButtons.mapNotNull { r ->
                                            if (r.buttonGridRow != null || r.buttonGridCol != null || r.buttonRowSpan != 1 || r.buttonColSpan != 1) {
                                                r.copy(buttonGridRow = null, buttonGridCol = null, buttonRowSpan = 1, buttonColSpan = 1)
                                            } else null
                                        }
                                        commitGridBatch(resetList)
                                        selectedGridRuleId = null
                                        Toast.makeText(context, tr(isZh, "已重置所有按钮位置与大小", "Reset all button positions and sizes"), Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(tr(isZh, "重置网格", "Reset Grid"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                text = tr(
                                    isZh,
                                    "直接按住按钮拖动即可自由移动或互换位置（无需等待长按、允许留空）；点击选中后，拖拉右边缘 / 下边缘 / 右下角黄色拉手调整大小，周围按钮自动挤压让位。",
                                    "Drag any button to move or swap (empty cells allowed). Tap to select, then drag the yellow right, bottom, or corner handle to resize—neighboring buttons shift automatically.",
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            // 列数 / 行数选择
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tr(isZh, "列数", "Cols"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(0 to tr(isZh, "自动", "Auto"), 1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5").forEach { (c, lbl) ->
                                        FilterChip(
                                            selected = shortcutColumns == c,
                                            onClick = { onSetShortcutLayout(c, shortcutRows) },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tr(isZh, "行数", "Rows"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 0 to tr(isZh, "自动", "Auto")).forEach { (r, lbl) ->
                                        FilterChip(
                                            selected = shortcutRows == r,
                                            onClick = { onSetShortcutLayout(shortcutColumns, r) },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }

                            // 实时 2D 网格交互画布（支持长按拖拽移动/互换 + 边缘/角点拉动缩放 + 自动挤压）
                            val density = LocalDensity.current
                            val cellHeightDp = 50.dp
                            val gapDp = 6.dp
                            val totalHeightDp = cellHeightDp * gridLayout.rows + gapDp * (gridLayout.rows - 1).coerceAtLeast(0)
                            val allowExpandRows = shortcutRows == 0

                            // 拖拽移动状态
                            var dragMoveRuleId by remember { mutableStateOf<String?>(null) }
                            var dragMoveOffsetX by remember { mutableStateOf(0f) }
                            var dragMoveOffsetY by remember { mutableStateOf(0f) }
                            var dragPreviewRow by remember { mutableStateOf<Int?>(null) }
                            var dragPreviewCol by remember { mutableStateOf<Int?>(null) }

                            // 边缘拉动缩放状态
                            var resizeRuleId by remember { mutableStateOf<String?>(null) }
                            var resizePreviewColSpan by remember { mutableStateOf<Int?>(null) }
                            var resizePreviewRowSpan by remember { mutableStateOf<Int?>(null) }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(totalHeightDp),
                            ) {
                                val cellWidthDp = (maxWidth - gapDp * (gridLayout.columns - 1).coerceAtLeast(0)) / gridLayout.columns
                                val stepXPx = with(density) { (cellWidthDp + gapDp).toPx() }.coerceAtLeast(1f)
                                val stepYPx = with(density) { (cellHeightDp + gapDp).toPx() }.coerceAtLeast(1f)

                                // 底层网格槽：支持留空，也支持选中按钮后点任意格直接移动并自动挤压
                                for (r in 0 until gridLayout.rows) {
                                    for (c in 0 until gridLayout.columns) {
                                        val isHoverCell = dragPreviewRow != null && dragPreviewCol != null &&
                                            r == dragPreviewRow && c == dragPreviewCol
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = when {
                                                isHoverCell -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                                selectedPlacement != null -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                                            },
                                            border = BorderStroke(
                                                width = if (isHoverCell) 2.dp else 1.dp,
                                                color = when {
                                                    isHoverCell -> MaterialTheme.colorScheme.primary
                                                    selectedPlacement != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                },
                                            ),
                                            modifier = Modifier
                                                .offset(x = (cellWidthDp + gapDp) * c, y = (cellHeightDp + gapDp) * r)
                                                .width(cellWidthDp)
                                                .height(cellHeightDp)
                                                .clickable(enabled = selectedPlacement != null) {
                                                    val sp = selectedPlacement ?: return@clickable
                                                    val updated = ShortcutGridLayout.placeWithAutoPush(
                                                        placements = gridLayout.placements,
                                                        targetRuleId = sp.rule.id,
                                                        newRow = r,
                                                        newCol = c,
                                                        newRowSpan = sp.rowSpan,
                                                        newColSpan = sp.colSpan,
                                                        columns = gridLayout.columns,
                                                        maxRows = gridLayout.rows,
                                                        allowExpandRows = allowExpandRows,
                                                    )
                                                    commitGridBatch(updated)
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (selectedPlacement != null) "+" else "${r + 1},${c + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (selectedPlacement != null) 0.75f else 0.32f),
                                                )
                                            }
                                        }
                                    }
                                }

                                // 顶层已放置的快捷按钮（按真实 rowSpan × colSpan 渲染，支持长按拖拽移动/互换 + 边缘拉动缩放）
                                gridLayout.placements.forEach { p ->
                                    val isSelected = p.rule.id == selectedGridRuleId
                                    val isDraggingMove = dragMoveRuleId == p.rule.id
                                    val isResizing = resizeRuleId == p.rule.id
                                    val displayColSpan = if (isResizing) (resizePreviewColSpan ?: p.colSpan) else p.colSpan
                                    val displayRowSpan = if (isResizing) (resizePreviewRowSpan ?: p.rowSpan) else p.rowSpan
                                    val btnW = cellWidthDp * displayColSpan + gapDp * (displayColSpan - 1)
                                    val btnH = cellHeightDp * displayRowSpan + gapDp * (displayRowSpan - 1)
                                    val customBg = remember(p.rule.buttonColorHex) {
                                        p.rule.buttonColorHex.takeIf { it.isNotBlank() }?.let { hex ->
                                            runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
                                        }
                                    }
                                    val offsetX = (cellWidthDp + gapDp) * p.col +
                                        if (isDraggingMove) with(density) { dragMoveOffsetX.toDp() } else 0.dp
                                    val offsetY = (cellHeightDp + gapDp) * p.row +
                                        if (isDraggingMove) with(density) { dragMoveOffsetY.toDp() } else 0.dp

                                    Box(
                                        modifier = Modifier
                                            .zIndex(if (isDraggingMove || isResizing) 10f else if (isSelected) 5f else 1f)
                                            .offset(x = offsetX, y = offsetY)
                                            .width(btnW)
                                            .height(btnH),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = (customBg ?: MaterialTheme.colorScheme.secondaryContainer).copy(
                                                alpha = if (isDraggingMove) 0.86f else 1f,
                                            ),
                                            border = BorderStroke(
                                                width = if (isDraggingMove || isResizing || isSelected) 2.5.dp else 1.dp,
                                                color = when {
                                                    isDraggingMove || isResizing -> Color(0xFFFFCA28)
                                                    isSelected -> Color(0xFFFFD54F)
                                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                },
                                            ),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .pointerInput(p.rule.id, p.row, p.col, p.rowSpan, p.colSpan, gridLayout.columns, gridLayout.rows) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            isGridDragging = true
                                                            selectedGridRuleId = p.rule.id
                                                            dragMoveRuleId = p.rule.id
                                                            dragMoveOffsetX = 0f
                                                            dragMoveOffsetY = 0f
                                                            dragPreviewRow = p.row
                                                            dragPreviewCol = p.col
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragMoveOffsetX += dragAmount.x
                                                            dragMoveOffsetY += dragAmount.y
                                                            val targetC = (p.col + (dragMoveOffsetX / stepXPx).roundToInt())
                                                                .coerceIn(0, (gridLayout.columns - p.colSpan).coerceAtLeast(0))
                                                            val maxR = if (allowExpandRows) (gridLayout.rows + 1) else (gridLayout.rows - p.rowSpan).coerceAtLeast(0)
                                                            val targetR = (p.row + (dragMoveOffsetY / stepYPx).roundToInt()).coerceIn(0, maxR)
                                                            dragPreviewCol = targetC
                                                            dragPreviewRow = targetR
                                                        },
                                                        onDragEnd = {
                                                            val targetR = dragPreviewRow ?: p.row
                                                            val targetC = dragPreviewCol ?: p.col
                                                            if (targetR != p.row || targetC != p.col) {
                                                                val updated = ShortcutGridLayout.placeWithAutoPush(
                                                                    placements = gridLayout.placements,
                                                                    targetRuleId = p.rule.id,
                                                                    newRow = targetR,
                                                                    newCol = targetC,
                                                                    newRowSpan = p.rowSpan,
                                                                    newColSpan = p.colSpan,
                                                                    columns = gridLayout.columns,
                                                                    maxRows = gridLayout.rows,
                                                                    allowExpandRows = allowExpandRows,
                                                                )
                                                                commitGridBatch(updated)
                                                            }
                                                            dragMoveRuleId = null
                                                            dragMoveOffsetX = 0f
                                                            dragMoveOffsetY = 0f
                                                            dragPreviewRow = null
                                                            dragPreviewCol = null
                                                            isGridDragging = false
                                                        },
                                                        onDragCancel = {
                                                            dragMoveRuleId = null
                                                            dragMoveOffsetX = 0f
                                                            dragMoveOffsetY = 0f
                                                            dragPreviewRow = null
                                                            dragPreviewCol = null
                                                            isGridDragging = false
                                                        },
                                                    )
                                                }
                                                .clickable {
                                                    selectedGridRuleId = if (isSelected) null else p.rule.id
                                                },
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Text(
                                                    text = p.rule.effectiveButtonLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (customBg != null) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = displayRowSpan.coerceAtLeast(1),
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (displayColSpan > 1 || displayRowSpan > 1 || isResizing) {
                                                    Text(
                                                        text = "${displayColSpan}×${displayRowSpan}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = (if (customBg != null) Color.White else MaterialTheme.colorScheme.onSecondaryContainer).copy(alpha = 0.8f),
                                                    )
                                                }
                                            }
                                        }

                                        // 选中时显示 3 个可拉动缩放手柄：右边缘（宽）、下边缘（高）、右下角（宽×高同时拉）
                                        if (isSelected && !isDraggingMove) {
                                            // 右边缘拉手（调宽 colSpan）
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(16.dp)
                                                    .height((btnH - 18.dp).coerceAtLeast(18.dp))
                                                    .pointerInput(p.rule.id, p.row, p.col, p.rowSpan, p.colSpan, gridLayout.columns, gridLayout.rows) {
                                                        var accX = 0f
                                                        detectDragGestures(
                                                            onDragStart = {
                                                                accX = 0f
                                                                isGridDragging = true
                                                                resizeRuleId = p.rule.id
                                                                resizePreviewColSpan = p.colSpan
                                                                resizePreviewRowSpan = p.rowSpan
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                accX += dragAmount.x
                                                                val maxCs = (gridLayout.columns - p.col).coerceAtLeast(1)
                                                                resizePreviewColSpan = (p.colSpan + (accX / stepXPx).roundToInt()).coerceIn(1, maxCs)
                                                            },
                                                            onDragEnd = {
                                                                val finalCs = resizePreviewColSpan ?: p.colSpan
                                                                if (finalCs != p.colSpan) {
                                                                    val updated = ShortcutGridLayout.placeWithAutoPush(
                                                                        placements = gridLayout.placements,
                                                                        targetRuleId = p.rule.id,
                                                                        newRow = p.row,
                                                                        newCol = p.col,
                                                                        newRowSpan = p.rowSpan,
                                                                        newColSpan = finalCs,
                                                                        columns = gridLayout.columns,
                                                                        maxRows = gridLayout.rows,
                                                                        allowExpandRows = allowExpandRows,
                                                                    )
                                                                    commitGridBatch(updated)
                                                                }
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                            onDragCancel = {
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.CenterEnd,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(3.dp),
                                                    color = Color(0xFFFFD54F),
                                                    modifier = Modifier.width(5.dp).height(18.dp),
                                                ) {}
                                            }

                                            // 下边缘拉手（调高 rowSpan）
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .height(16.dp)
                                                    .width((btnW - 18.dp).coerceAtLeast(18.dp))
                                                    .pointerInput(p.rule.id, p.row, p.col, p.rowSpan, p.colSpan, gridLayout.columns, gridLayout.rows) {
                                                        var accY = 0f
                                                        detectDragGestures(
                                                            onDragStart = {
                                                                accY = 0f
                                                                isGridDragging = true
                                                                resizeRuleId = p.rule.id
                                                                resizePreviewColSpan = p.colSpan
                                                                resizePreviewRowSpan = p.rowSpan
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                accY += dragAmount.y
                                                                val maxRs = if (allowExpandRows) 6 else (gridLayout.rows - p.row).coerceAtLeast(1)
                                                                resizePreviewRowSpan = (p.rowSpan + (accY / stepYPx).roundToInt()).coerceIn(1, maxRs)
                                                            },
                                                            onDragEnd = {
                                                                val finalRs = resizePreviewRowSpan ?: p.rowSpan
                                                                if (finalRs != p.rowSpan) {
                                                                    val updated = ShortcutGridLayout.placeWithAutoPush(
                                                                        placements = gridLayout.placements,
                                                                        targetRuleId = p.rule.id,
                                                                        newRow = p.row,
                                                                        newCol = p.col,
                                                                        newRowSpan = finalRs,
                                                                        newColSpan = p.colSpan,
                                                                        columns = gridLayout.columns,
                                                                        maxRows = gridLayout.rows,
                                                                        allowExpandRows = allowExpandRows,
                                                                    )
                                                                    commitGridBatch(updated)
                                                                }
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                            onDragCancel = {
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.BottomCenter,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(3.dp),
                                                    color = Color(0xFFFFD54F),
                                                    modifier = Modifier.height(5.dp).width(18.dp),
                                                ) {}
                                            }

                                            // 右下角拉手（同时拉宽×高，例如直接拉成 2×3）
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .size(20.dp)
                                                    .pointerInput(p.rule.id, p.row, p.col, p.rowSpan, p.colSpan, gridLayout.columns, gridLayout.rows) {
                                                        var accX = 0f
                                                        var accY = 0f
                                                        detectDragGestures(
                                                            onDragStart = {
                                                                accX = 0f
                                                                accY = 0f
                                                                isGridDragging = true
                                                                resizeRuleId = p.rule.id
                                                                resizePreviewColSpan = p.colSpan
                                                                resizePreviewRowSpan = p.rowSpan
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                accX += dragAmount.x
                                                                accY += dragAmount.y
                                                                val maxCs = (gridLayout.columns - p.col).coerceAtLeast(1)
                                                                val maxRs = if (allowExpandRows) 6 else (gridLayout.rows - p.row).coerceAtLeast(1)
                                                                resizePreviewColSpan = (p.colSpan + (accX / stepXPx).roundToInt()).coerceIn(1, maxCs)
                                                                resizePreviewRowSpan = (p.rowSpan + (accY / stepYPx).roundToInt()).coerceIn(1, maxRs)
                                                            },
                                                            onDragEnd = {
                                                                val finalCs = resizePreviewColSpan ?: p.colSpan
                                                                val finalRs = resizePreviewRowSpan ?: p.rowSpan
                                                                if (finalCs != p.colSpan || finalRs != p.rowSpan) {
                                                                    val updated = ShortcutGridLayout.placeWithAutoPush(
                                                                        placements = gridLayout.placements,
                                                                        targetRuleId = p.rule.id,
                                                                        newRow = p.row,
                                                                        newCol = p.col,
                                                                        newRowSpan = finalRs,
                                                                        newColSpan = finalCs,
                                                                        columns = gridLayout.columns,
                                                                        maxRows = gridLayout.rows,
                                                                        allowExpandRows = allowExpandRows,
                                                                    )
                                                                    commitGridBatch(updated)
                                                                }
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                            onDragCancel = {
                                                                resizeRuleId = null
                                                                resizePreviewColSpan = null
                                                                resizePreviewRowSpan = null
                                                                isGridDragging = false
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.BottomEnd,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(topStart = 6.dp, bottomEnd = 10.dp),
                                                    color = Color(0xFFFFC107),
                                                    modifier = Modifier.size(13.dp),
                                                ) {}
                                            }
                                        }
                                    }
                                }
                            }

                            // 选中按钮的快捷样式与还原条
                            if (selectedPlacement != null) {
                                val r = selectedPlacement.rule
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = tr(
                                                isZh,
                                                "已选：${r.effectiveButtonLabel}（${selectedPlacement.colSpan}×${selectedPlacement.rowSpan} · 拖动黄边可缩放）",
                                                "Selected: ${r.effectiveButtonLabel} (${selectedPlacement.colSpan}×${selectedPlacement.rowSpan} · drag yellow handles)",
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(
                                            onClick = { editingStyleRule = r },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        ) {
                                            Text(tr(isZh, "改色/文字", "Style"), style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (selectedPlacement.colSpan > 1 || selectedPlacement.rowSpan > 1) {
                                            TextButton(
                                                onClick = {
                                                    onSaveRule(r.copy(buttonRowSpan = 1, buttonColSpan = 1))
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            ) {
                                                Text(tr(isZh, "还原1×1", "Reset 1×1"), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
        }

        val renderButtonRuleItems: LazyListScope.() -> Unit = {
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
                                text = tr(isZh, "还没有战斗快捷按钮规则", "No shortcut buttons yet"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = tr(
                                    isZh,
                                    "可以直接从「基础预设」添加现成的快捷按钮（三长效+法师魔药、顺序治疗、一键补卷轴、单轮循环清怪等），或点击下方新建按钮积木。",
                                    "Add ready-made buttons from Basic Presets (buff + potion, healing sequence, scrolls, round loop, etc.) or create a new button rule below.",
                                ),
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
                                    Text(tr(isZh, "浏览按钮预设", "Browse Presets"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCreateNewButtonRule,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(tr(isZh, "新建按钮积木", "New Button Rule"), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                if (pickedButtonId != null) {
                    item(key = "btn_reorder_banner") {
                        val pickedName = buttonRules.firstOrNull { it.id == pickedButtonId }?.effectiveButtonLabel ?: tr(isZh, "按钮", "Button")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tr(isZh, "✋ 已拿起「$pickedName」· 点击任意目标卡片插入排序", "✋ Picked up \"$pickedName\" · Tap any card to reorder"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { pickedButtonId = null }) {
                                    Text(tr(isZh, "取消", "Cancel"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                val pipRankById = localButtonRules.filter { it.enabled }.take(3).mapIndexed { i, r -> r.id to (i + 1) }.toMap()
                itemsIndexed(localButtonRules, key = { _, r -> r.id }) { idx, rule ->
                    val gestureText = when {
                        rule.buttonGestureMode == com.hv.pocket.feature.battle.domain.ButtonGestureMode.LONG_PRESS ->
                            tr(isZh, "长按 ${rule.buttonHoldSeconds}秒", "Hold ${rule.buttonHoldSeconds}s")
                        rule.buttonTapCount <= 1 -> tr(isZh, "单击", "Tap")
                        else -> tr(isZh, "连点 ${rule.buttonTapCount}次", "Tap ×${rule.buttonTapCount}")
                    }
                    val isAnyDragging = draggedButtonId != null
                    val isDraggingThis = draggedButtonId == rule.id
                    val isPicked = pickedButtonId == rule.id
                    val isDropTarget = pickedButtonId != null && !isPicked
                    val pipRank = pipRankById[rule.id]
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDraggingThis) 12f else 0f)
                            .graphicsLayer {
                                if (isDraggingThis) {
                                    translationY = dragButtonOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 14f
                                }
                            }
                            .then(if (isDraggingThis) Modifier else Modifier.animateItem())
                            .pointerInput(rule.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        pickedButtonId = null
                                        val startIdx = localButtonRules.indexOfFirst { it.id == rule.id }
                                        draggedButtonId = rule.id
                                        dragButtonStartIdx = startIdx
                                        dragButtonCurrentIdx = startIdx
                                        dragButtonOffsetY = 0f
                                        dragButtonAutoScrollPx = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragButtonOffsetY += dragAmount.y
                                        val layoutInfo = listState.layoutInfo
                                        val visible = layoutInfo.visibleItemsInfo
                                        val curItem = visible.firstOrNull { it.key == rule.id }
                                        val vpStart = layoutInfo.viewportStartOffset.toFloat()
                                        val vpEnd = layoutInfo.viewportEndOffset.toFloat()
                                        val edgeZone = ((vpEnd - vpStart) * 0.22f).coerceAtLeast(100f)
                                        if (curItem != null) {
                                            val draggedCenter = curItem.offset + curItem.size / 2f + dragButtonOffsetY
                                            dragButtonAutoScrollPx = when {
                                                draggedCenter < vpStart + edgeZone -> {
                                                    val ratio = ((vpStart + edgeZone - draggedCenter) / edgeZone).coerceIn(0.25f, 1.4f)
                                                    -28f * ratio
                                                }
                                                draggedCenter > vpEnd - edgeZone -> {
                                                    val ratio = ((draggedCenter - (vpEnd - edgeZone)) / edgeZone).coerceIn(0.25f, 1.4f)
                                                    28f * ratio
                                                }
                                                else -> 0f
                                            }
                                            val curIdx = localButtonRules.indexOfFirst { it.id == rule.id }
                                            if (curIdx >= 0) {
                                                val swapTarget = visible.firstOrNull { info ->
                                                    val keyStr = info.key as? String ?: return@firstOrNull false
                                                    if (keyStr == rule.id) return@firstOrNull false
                                                    val tIdx = localButtonRules.indexOfFirst { it.id == keyStr }
                                                    if (tIdx < 0) return@firstOrNull false
                                                    val tCenter = info.offset + info.size / 2f
                                                    (tIdx > curIdx && draggedCenter > tCenter) || (tIdx < curIdx && draggedCenter < tCenter)
                                                }
                                                if (swapTarget != null) {
                                                    val targetId = swapTarget.key as String
                                                    val tIdx = localButtonRules.indexOfFirst { it.id == targetId }
                                                    if (tIdx >= 0 && tIdx != curIdx) {
                                                        val mutable = localButtonRules.toMutableList()
                                                        val moved = mutable.removeAt(curIdx)
                                                        mutable.add(tIdx, moved)
                                                        localButtonRules = mutable
                                                        dragButtonCurrentIdx = tIdx
                                                        dragButtonOffsetY += (curItem.offset - swapTarget.offset)
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        val finalIdx = localButtonRules.indexOfFirst { it.id == rule.id }
                                        val startIdx = dragButtonStartIdx
                                        if (finalIdx >= 0 && startIdx >= 0 && finalIdx != startIdx) {
                                            // 目标锚点：取原始列表里 finalIdx 位置的规则 ID，确保 onReorder 精确插入到目标索引
                                            val anchorId = latestButtonRules.getOrNull(finalIdx)?.id
                                            if (anchorId != null && anchorId != rule.id) {
                                                onReorder(rule.id, anchorId)
                                            }
                                        }
                                        draggedButtonId = null
                                        dragButtonOffsetY = 0f
                                        dragButtonAutoScrollPx = 0f
                                        dragButtonStartIdx = -1
                                        dragButtonCurrentIdx = -1
                                    },
                                    onDragCancel = {
                                        localButtonRules = latestButtonRules
                                        draggedButtonId = null
                                        dragButtonOffsetY = 0f
                                        dragButtonAutoScrollPx = 0f
                                        dragButtonStartIdx = -1
                                        dragButtonCurrentIdx = -1
                                    },
                                )
                            },
                        border = when {
                            isDraggingThis -> BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                            isPicked -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            isDropTarget -> BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                            else -> null
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (isDraggingThis) 0.92f else if (rule.enabled) 0.58f else 0.28f,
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "🔘 ${rule.effectiveButtonLabel}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (pipRank != null) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                            ) {
                                                Text(
                                                    text = tr(isZh, "小窗 #$pipRank", "PiP #$pipRank"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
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
                                                    text = tr(isZh, "🔁 本轮循环", "🔁 Round Loop"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (rule.enabled) tr(isZh, "已绑定到快捷栏", "Bound to bar") else tr(isZh, "未绑定", "Unbound"),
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

                            val isPreviewExpanded = rule.id in expandedPreviewIds
                            if (isPreviewExpanded) {
                                RuleBlockMiniPreview(
                                    rule = rule,
                                    skillCatalog = EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG,
                                    language = language,
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            expandedPreviewIds = if (isPreviewExpanded) {
                                                expandedPreviewIds - rule.id
                                            } else {
                                                expandedPreviewIds + rule.id
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = if (isPreviewExpanded) tr(isZh, "收起", "Hide") else tr(isZh, "预览", "Preview"),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                    TextButton(
                                        onClick = { editingStyleRule = rule },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(tr(isZh, "🎨 外观", "🎨 Style"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    TextButton(
                                        onClick = { onEditRule(rule) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(tr(isZh, "编辑", "Edit"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    TextButton(
                                        onClick = {
                                            writeClipboardText(context, rule.effectiveButtonLabel, BattleRuleCodec.encodeRule(rule))
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.battle_rule_copied),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(tr(isZh, "导出", "Export"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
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
                                        enabled = idx < localButtonRules.lastIndex,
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

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState(), enabled = !isGridDragging)
                        .padding(top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    layoutEditorCardContent()
                    headerTipContent()
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "buttons_action_bar") { actionBarContent() }
                    renderButtonRuleItems()
                }
            }
        } else {
            LazyColumn(
                state = listState,
                userScrollEnabled = !isGridDragging,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "buttons_action_bar") { actionBarContent() }
                item(key = "header_tip") { headerTipContent() }
                item(key = "layout_editor_card") { layoutEditorCardContent() }
                renderButtonRuleItems()
            }
        }

        editingStyleRule?.let { rule ->
            var labelText by remember(rule.id) { mutableStateOf(rule.buttonLabel.ifBlank { rule.name }) }
            var colorHex by remember(rule.id) { mutableStateOf(rule.buttonColorHex) }
            val colorPresets = remember(isZh) {
                listOf(
                    "" to tr(isZh, "默认", "Default"),
                    "#00838F" to tr(isZh, "青蓝", "Teal"),
                    "#2E7D32" to tr(isZh, "翠绿", "Green"),
                    "#D84315" to tr(isZh, "烈焰", "Flame"),
                    "#C62828" to tr(isZh, "绯红", "Crimson"),
                    "#1565C0" to tr(isZh, "深蓝", "Blue"),
                    "#6A1B9A" to tr(isZh, "紫罗兰", "Violet"),
                    "#EF6C00" to tr(isZh, "琥珀", "Amber"),
                    "#AD1457" to tr(isZh, "玫瑰", "Rose"),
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
                title = { Text(tr(isZh, "自定义按钮外观与文字", "Customize Button Style"), fontWeight = FontWeight.Bold) },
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
                            label = { Text(tr(isZh, "按钮文字（支持 Emoji）", "Button Label (Emoji supported)")) },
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

                        Text(tr(isZh, "按钮颜色", "Button Color"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                            label = { Text(tr(isZh, "自定义色值（如 #00838F，留空恢复默认）", "Custom Hex (e.g. #00838F, blank for default)")) },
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
                        Text(tr(isZh, "保存", "Save"), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingStyleRule = null }) { Text(tr(isZh, "取消", "Cancel")) }
                },
            )
        }

        pendingBtnImport?.let { (rawJson, count) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingBtnImport = null },
                title = { Text(tr(isZh, "导入快捷按钮配置", "Import Shortcut Buttons"), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr(
                                isZh,
                                "已解析到 $count 条规则（目标：$worldLabel），导入后将自动绑定为「战斗快捷按钮」：",
                                "Parsed $count rule(s) (Target: $worldLabel). Imported rules will bind as shortcut buttons:",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !btnImportOverwrite,
                                onClick = { btnImportOverwrite = false },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "增量导入\n(保留现有)", "Append\n(Keep existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                            FilterChip(
                                selected = btnImportOverwrite,
                                onClick = { btnImportOverwrite = true },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        tr(isZh, "覆盖导入\n(替换现有)", "Overwrite\n(Replace existing)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                },
                            )
                        }
                        if (btnImportOverwrite) {
                            Text(
                                text = tr(
                                    isZh,
                                    "覆盖导入将替换当前世界现有的快捷按钮（不会影响点击怪物战斗规则）。",
                                    "Overwriting replaces existing shortcut buttons in this world (enemy-tap battle rules are unaffected).",
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val overwrite = btnImportOverwrite
                            pendingBtnImport = null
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
                            text = if (btnImportOverwrite) tr(isZh, "确认覆盖导入", "Confirm Overwrite") else tr(isZh, "确认增量导入", "Confirm Append"),
                            fontWeight = FontWeight.Bold,
                            color = if (btnImportOverwrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBtnImport = null }) { Text(tr(isZh, "取消", "Cancel")) }
                },
            )
        }

        pendingDeleteRule?.let { rule ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDeleteRule = null },
                title = { Text(tr(isZh, "删除快捷按钮规则？", "Delete Shortcut Button?"), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        tr(
                            isZh,
                            "将删除按钮「${rule.effectiveButtonLabel}」及其条件积木，此操作无法撤销。",
                            "Delete button \"${rule.effectiveButtonLabel}\" and its rule blocks? This cannot be undone.",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(rule.id)
                            pendingDeleteRule = null
                        },
                    ) {
                        Text(tr(isZh, "删除", "Delete"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteRule = null }) { Text(tr(isZh, "取消", "Cancel")) }
                },
            )
        }
    }
}

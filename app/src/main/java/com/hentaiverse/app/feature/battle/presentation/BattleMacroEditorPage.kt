package com.hentaiverse.app.feature.battle.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattleMacroCodec
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.domain.BattleMacro
import com.hentaiverse.app.feature.battle.domain.BattleMacroEngine
import com.hentaiverse.app.feature.battle.domain.BattleMacroStep
import com.hentaiverse.app.feature.battle.domain.MacroConfirmMode
import com.hentaiverse.app.feature.battle.domain.MacroTriggerMode
import java.util.UUID

/**
 * 全屏「快捷宏栏位」管理页：
 * - 支持启用/停用、上下排序、新建/编辑/删除、剪贴板导入导出（导出自动剔除个人物品槽位）
 * - 自动检测宏中引用的物品槽位变动或未携带状态并高亮预警
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BattleMacrosPage(
    macros: List<BattleMacro>,
    carriedItems: List<CarriedBattleItem>,
    onBack: () -> Unit,
    onCreateNew: () -> Unit,
    onEditMacro: (BattleMacro) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onImport: (String, (Result<Int>) -> Unit) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0]?.language ?: "zh"
    val density = LocalDensity.current
    val cardStepPx = with(density) { 124.dp.toPx() }
    var localMacros by remember { mutableStateOf(macros) }
    var draggingMacroId by remember { mutableStateOf<String?>(null) }
    var macroDragOffsetY by remember { mutableFloatStateOf(0f) }

    // 删除宏前二次确认
    var pendingDeleteMacro by remember { mutableStateOf<BattleMacro?>(null) }

    LaunchedEffect(macros, draggingMacroId) {
        if (draggingMacroId == null) {
            localMacros = macros
        }
    }
    val currentLocalMacros by rememberUpdatedState(localMacros)
    val currentOnMove by rememberUpdatedState(onMove)

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = { Text("快捷宏栏位") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val raw = readMacroClipboard(context)
                            if (raw.isNullOrBlank()) {
                                Toast.makeText(context, "剪贴板为空或格式无效", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            onImport(raw) { res ->
                                res.onSuccess { n ->
                                    Toast.makeText(context, "已导入 $n 条快捷宏", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, "导入失败，请检查 JSON 格式", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入")
                    }
                    TextButton(
                        onClick = {
                            if (macros.isEmpty()) return@TextButton
                            writeMacroClipboard(context, "Hentaiverse Battle Macros", BattleMacroCodec.encodeMacros(macros))
                            Toast.makeText(context, "已复制 ${macros.size} 条快捷宏（已剔除个人槽位）", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导出")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNew) {
                Icon(Icons.Default.Add, contentDescription = "新建快捷宏")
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
            item(key = "header_banner") {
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
                            text = "快捷宏仅限对自身生效的物品/卷轴与治疗增益魔法；点击按钮后按步骤顺序执行第一个可用动作。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onResetDefaults,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("恢复默认", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (localMacros.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "暂无快捷宏，点击右下角 + 号新建。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else {
                itemsIndexed(localMacros, key = { _, m -> m.id }) { idx, macro ->
                    val isDragging = draggingMacroId == macro.id
                    val warnings = remember(macro, carriedItems) {
                        BattleMacroEngine.inspectMacroItemWarnings(macro, carriedItems)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = macroDragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                }
                            }
                            .pointerInput(macro.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingMacroId = macro.id
                                        macroDragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        macroDragOffsetY += dragAmount.y
                                        val list = currentLocalMacros
                                        val curIdx = list.indexOfFirst { it.id == macro.id }
                                        if (curIdx >= 0) {
                                            if (macroDragOffsetY > cardStepPx * 0.55f && curIdx < list.lastIndex) {
                                                localMacros = list.toMutableList().apply {
                                                    add(curIdx + 1, removeAt(curIdx))
                                                }
                                                currentOnMove(macro.id, +1)
                                                macroDragOffsetY -= cardStepPx
                                            } else if (macroDragOffsetY < -cardStepPx * 0.55f && curIdx > 0) {
                                                localMacros = list.toMutableList().apply {
                                                    add(curIdx - 1, removeAt(curIdx))
                                                }
                                                currentOnMove(macro.id, -1)
                                                macroDragOffsetY += cardStepPx
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingMacroId = null
                                        macroDragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingMacroId = null
                                        macroDragOffsetY = 0f
                                    },
                                )
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDragging) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (macro.enabled) 0.55f else 0.25f,
                                )
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "${idx + 1}. ${macro.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                val isBatch = macro.triggerMode == MacroTriggerMode.BATCH_ALL
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isBatch) Color(0xFFE69B00).copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                ) {
                                    Text(
                                        text = if (isBatch) "同时触发" else "顺序触发",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isBatch) Color(0xFFB87800) else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (macro.confirmMode != MacroConfirmMode.NONE) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                    ) {
                                        Text(
                                            text = when (macro.confirmMode) {
                                                MacroConfirmMode.DOUBLE_TAP -> "双击确认"
                                                MacroConfirmMode.LONG_PRESS_3S -> "长按3秒"
                                                MacroConfirmMode.NONE -> ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Switch(
                                    checked = macro.enabled,
                                    onCheckedChange = { onToggle(macro.id, it) },
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                macro.steps.forEachIndexed { sIdx, step ->
                                    val isItem = step is BattleMacroStep.UseItem
                                    val bg = if (isItem) Color(0xFF9966FF) else Color(0xFF3992E6)
                                    val text = when (step) {
                                        is BattleMacroStep.UseItem -> {
                                            val slot = step.slotKey?.takeIf { it.isNotBlank() }?.let {
                                                "[${EquippedBattleItemsCache.formatSlotLabel(it)}] "
                                            }.orEmpty()
                                            val disp = HvDictionary.item(BattleMacroEngine.canonicalizeItemQuery(step.itemQuery), language)
                                            "$slot$disp"
                                        }
                                        is BattleMacroStep.CastSelfMagic ->
                                            BattleLogTranslator.displayEffectName(
                                                BattleMacroEngine.canonicalizeSkillQuery(step.skillQuery),
                                                language,
                                            )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = bg.copy(alpha = 0.9f),
                                        ) {
                                            Text(
                                                text = text,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                        if (sIdx < macro.steps.lastIndex) {
                                            Text("→", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            if (warnings.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE65100).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color(0xFFE65100).copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                        warnings.forEach { w ->
                                            Text(text = "⚠ $w", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE65100))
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
                                        onClick = { onEditMacro(macro) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("编辑", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = {
                                            writeMacroClipboard(context, macro.name, BattleMacroCodec.encodeMacro(macro))
                                            Toast.makeText(context, "已复制快捷宏 JSON", Toast.LENGTH_SHORT).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("分享", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { onMove(macro.id, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMove(macro.id, +1) },
                                        enabled = idx < localMacros.lastIndex,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteMacro = macro },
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

        pendingDeleteMacro?.let { macro ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDeleteMacro = null },
                title = { Text("删除宏？", fontWeight = FontWeight.Bold) },
                text = {
                    Text("将删除快捷宏「${macro.name.ifBlank { "未命名宏" }}」及其全部步骤，此操作无法撤销。")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete(macro.id)
                            pendingDeleteMacro = null
                        },
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteMacro = null }) { Text("取消") }
                },
            )
        }
    }
}

/**
 * 全屏「新建 / 编辑快捷宏」页：
 * - 严格限定仅支持对自身生效的动作：使用物品/卷轴 与 自身治疗/增益魔法（剔除所有攻击/减益魔法）
 * - 战斗内编辑优先显示当前携带的战斗物品与槽位；非战斗场景编辑展示全量回复品/魔药/卷轴列表
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BattleMacroEditPage(
    existingMacro: BattleMacro?,
    isInBattle: Boolean,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onBack: () -> Unit,
    onSave: (BattleMacro) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val selfSkills = remember(skillCatalog) { BattleMacroEngine.filterSelfOnlySkills(skillCatalog) }

    var macroName by remember(existingMacro?.id) { mutableStateOf(existingMacro?.name.orEmpty()) }
    var triggerMode by remember(existingMacro?.id) {
        mutableStateOf(existingMacro?.triggerMode ?: MacroTriggerMode.SEQUENTIAL)
    }
    var confirmMode by remember(existingMacro?.id) {
        mutableStateOf(existingMacro?.confirmMode ?: MacroConfirmMode.NONE)
    }
    var hapticFeedback by remember(existingMacro?.id) {
        mutableStateOf(existingMacro?.hapticFeedback ?: true)
    }
    val steps = remember(existingMacro?.id) {
        mutableStateListOf<BattleMacroStep>().apply {
            existingMacro?.steps?.let { addAll(it) }
        }
    }

    val stepIds = remember(existingMacro?.id) {
        mutableStateListOf<String>().apply { repeat(steps.size) { add(UUID.randomUUID().toString()) } }
    }
    var editingStepId by remember(existingMacro?.id) { mutableStateOf<String?>(null) }
    var draggingStepId by remember { mutableStateOf<String?>(null) }
    var stepDragOffset by remember { mutableFloatStateOf(0f) }
    val stepHeights = remember { mutableMapOf<String, Int>() }
    val stepSpacingPx = with(LocalDensity.current) { 6.dp.toPx() }

    // 0 = 使用物品/卷轴, 1 = 自身魔法
    var pickerTab by remember { mutableIntStateOf(0) }
    var itemCategoryFilter by remember { mutableStateOf("全部") }
    var inputQuery by remember { mutableStateOf("") }
    var selectedSlotKey by remember { mutableStateOf<String?>(null) }
    // true = 忽略已有效果强制使用；false = 已有对应效果时跳过（效果名由动作自动推导）
    var ignoreExistingBuff by remember { mutableStateOf(false) }

    fun saveAndFinish() {
        onSave(
            BattleMacro(
                id = existingMacro?.id ?: UUID.randomUUID().toString(),
                name = macroName.trim().ifBlank { "自定义宏" },
                enabled = existingMacro?.enabled ?: true,
                triggerMode = triggerMode,
                confirmMode = confirmMode,
                hapticFeedback = hapticFeedback,
                steps = steps.toList(),
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = { Text(if (existingMacro != null) "编辑快捷宏" else "新建快捷宏") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    TextButton(onClick = ::saveAndFinish) {
                        Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = macroName,
                onValueChange = { macroName = it },
                label = { Text("快捷按钮名称") },
                placeholder = { Text("例如：三长效饮剂 / 紧急治疗") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 触发方式选择：顺序触发 vs 同时触发
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("触发方式", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = triggerMode == MacroTriggerMode.SEQUENTIAL,
                            onClick = { triggerMode = MacroTriggerMode.SEQUENTIAL },
                            label = { Text("顺序触发（点一次执行一步）", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = triggerMode == MacroTriggerMode.BATCH_ALL,
                            onClick = { triggerMode = MacroTriggerMode.BATCH_ALL },
                            label = { Text("同时触发（一键连续全放）", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Text(
                        text = if (triggerMode == MacroTriggerMode.SEQUENTIAL) {
                            "每次点击执行第一个可用步骤；仅填写跳过条件的步骤会检查已有状态，条件留空即可提前续药 / 续增益。"
                        } else {
                            "点击一次依次执行全部可用步骤；冷却中 / 未携带的动作会跳过，已有状态是否跳过由每一步的可编辑条件决定。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 防误触二次确认与振动反馈
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("防误触二次确认", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = confirmMode == MacroConfirmMode.NONE,
                            onClick = { confirmMode = MacroConfirmMode.NONE },
                            label = { Text("关闭（单击直接触发）", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = confirmMode == MacroConfirmMode.DOUBLE_TAP,
                            onClick = { confirmMode = MacroConfirmMode.DOUBLE_TAP },
                            label = { Text("点击 2 次触发", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = confirmMode == MacroConfirmMode.LONG_PRESS_3S,
                            onClick = { confirmMode = MacroConfirmMode.LONG_PRESS_3S },
                            label = { Text("长按 3 秒触发", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Text(
                        text = when (confirmMode) {
                            MacroConfirmMode.NONE -> "单击按钮即刻触发，适合高频治疗或常规增益。"
                            MacroConfirmMode.DOUBLE_TAP -> "第 1 次点击进入「待确认」状态（3 秒内再次点击触发，超时自动取消），防止误触贵重消耗品。"
                            MacroConfirmMode.LONG_PRESS_3S -> "需持续按住满 3 秒（按钮显示蓄力进度）才触发，中途松手自动取消，适合终极秘药/珍贵卷轴。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("振动反馈", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = when (confirmMode) {
                                    MacroConfirmMode.NONE -> "触发时给予轻短振确认。"
                                    MacroConfirmMode.DOUBLE_TAP -> "第 1 次误触拦截时双短振提醒，第 2 次确认触发时强振反馈。"
                                    MacroConfirmMode.LONG_PRESS_3S -> "按住蓄力每秒阶梯递增振动，满 3 秒触发强振，中途松手轻振提示取消。"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = hapticFeedback,
                            onCheckedChange = { hapticFeedback = it },
                        )
                    }
                }
            }

            // 已添加的执行步骤列表（顺序执行第一个可用且未重复挂 Buff 的动作）
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("执行顺序（共 ${steps.size} 步，长按拖动排序）", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    if (steps.isEmpty()) {
                        Text(
                            text = "尚未添加步骤，请从下方选择物品/卷轴或自身魔法。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        steps.forEachIndexed { idx, step ->
                            val stepId = stepIds[idx]
                            key(stepId) {
                            val isItem = step is BattleMacroStep.UseItem
                            val label = when (step) {
                                is BattleMacroStep.UseItem -> {
                                    val slot = step.slotKey?.takeIf { it.isNotBlank() }?.let {
                                        "[${EquippedBattleItemsCache.formatSlotLabel(it)}] "
                                    }.orEmpty()
                                    val disp = HvDictionary.item(BattleMacroEngine.canonicalizeItemQuery(step.itemQuery), language)
                                    "道具：$slot$disp"
                                }
                                is BattleMacroStep.CastSelfMagic -> {
                                    val disp = BattleLogTranslator.displayEffectName(
                                        BattleMacroEngine.canonicalizeSkillQuery(step.skillQuery),
                                        language,
                                    )
                                    "自身魔法：$disp"
                                }
                            }
                            val skipNote = step.skipIfBuffActive?.takeIf { it.isNotBlank() }?.let {
                                "（已有「${BattleLogTranslator.displayEffectName(it, language)}」跳过）"
                            }.orEmpty()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = (if (isItem) Color(0xFF9966FF) else Color(0xFF3992E6)).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, (if (isItem) Color(0xFF9966FF) else Color(0xFF3992E6)).copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                                    .onSizeChanged { stepHeights[stepId] = it.height }
                                    .zIndex(if (draggingStepId == stepId) 1f else 0f)
                                    .graphicsLayer {
                                        if (draggingStepId == stepId) translationY = stepDragOffset
                                    }
                                    .pointerInput(stepId) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { draggingStepId = stepId; stepDragOffset = 0f },
                                            onDragEnd = { draggingStepId = null; stepDragOffset = 0f },
                                            onDragCancel = { draggingStepId = null; stepDragOffset = 0f },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                stepDragOffset += amount.y
                                                val from = stepIds.indexOf(stepId)
                                                val direction = if (stepDragOffset > 0) 1 else -1
                                                val to = from + direction
                                                if (from >= 0 && to in steps.indices) {
                                                    val distance = (stepHeights[stepIds[to]] ?: 80) + stepSpacingPx
                                                    if (kotlin.math.abs(stepDragOffset) > distance / 2f) {
                                                        steps.add(to, steps.removeAt(from))
                                                        stepIds.add(to, stepIds.removeAt(from))
                                                        stepDragOffset -= direction * distance
                                                    }
                                                }
                                            },
                                        )
                                    },
                            ) {
                                Column {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${idx + 1}. $label$skipNote",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = "长按拖动排序",
                                        modifier = Modifier.size(20.dp),
                                    )
                                    IconButton(
                                        onClick = {
                                            editingStepId = stepId
                                            pickerTab = if (step is BattleMacroStep.UseItem) 0 else 1
                                            inputQuery = when (step) {
                                                is BattleMacroStep.UseItem -> step.itemQuery
                                                is BattleMacroStep.CastSelfMagic -> step.skillQuery
                                            }
                                            selectedSlotKey = (step as? BattleMacroStep.UseItem)?.slotKey
                                            ignoreExistingBuff = step.skipIfBuffActive.isNullOrBlank()
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "编辑步骤", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            val curIdx = stepIds.indexOf(stepId)
                                            if (curIdx in steps.indices) {
                                                steps.removeAt(curIdx)
                                                stepIds.removeAt(curIdx)
                                                if (editingStepId == stepId) editingStepId = null
                                            }
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "删除步骤", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                                }
                            }
                            }
                        }
                    }
                }
            }

            // 自身动作选择器（仅限物品/卷轴 & 自身治疗/增益魔法）
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(if (editingStepId == null) "添加动作（仅限对自身生效）" else "编辑步骤（保存后替换原动作）", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = pickerTab == 0,
                            onClick = {
                                pickerTab = 0
                                inputQuery = ""
                                selectedSlotKey = null
                                ignoreExistingBuff = false
                            },
                            label = { Text("使用物品 / 卷轴") },
                        )
                        FilterChip(
                            selected = pickerTab == 1,
                            onClick = {
                                pickerTab = 1
                                inputQuery = ""
                                selectedSlotKey = null
                                ignoreExistingBuff = false
                            },
                            label = { Text("自身治疗 / 增益魔法") },
                        )
                    }

                    if (pickerTab == 0) {
                        if (isInBattle) {
                            Text(
                                text = "当前战斗已携带物品（点击自动绑定槽位+物品；导出分享时自动剔除槽位）：",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (carriedItems.isEmpty()) {
                                Text(
                                    text = "当前战斗栏位为空，可直接手动输入物品名。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    carriedItems.forEach { ci ->
                                        val disp = HvDictionary.item(ci.itemName, language)
                                        FilterChip(
                                            selected = selectedSlotKey.equals(ci.slotKey, ignoreCase = true),
                                            onClick = {
                                                inputQuery = ci.itemName
                                                selectedSlotKey = ci.slotKey
                                                ignoreExistingBuff = false
                                            },
                                            label = { com.hentaiverse.app.core.ui.components.HvItemLabel(ci.itemName, "[${ci.slotLabel}] $disp", style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                        } else {
                            // 非战斗场景：显示全部战斗消耗品/魔药/卷轴，并标注当前已携带的槽位
                            val categories = listOf("全部", "回复品", "魔药", "卷轴")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = itemCategoryFilter == cat,
                                        onClick = { itemCategoryFilter = cat },
                                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            val filtered = remember(itemCategoryFilter) {
                                if (itemCategoryFilter == "全部") BattleMacroEngine.ALL_BATTLE_ITEMS
                                else BattleMacroEngine.ALL_BATTLE_ITEMS.filter { it.categoryZh == itemCategoryFilter }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                filtered.forEach { entry ->
                                    val disp = HvDictionary.item(entry.nameEn, language)
                                    val carried = carriedItems.firstOrNull {
                                        it.itemName.equals(entry.nameEn, ignoreCase = true)
                                    }
                                    val chipLabel = if (carried != null) "[${carried.slotLabel}] $disp" else disp
                                    FilterChip(
                                        selected = inputQuery.equals(entry.nameEn, ignoreCase = true) || inputQuery.equals(disp, ignoreCase = true),
                                        onClick = {
                                            inputQuery = entry.nameEn
                                            selectedSlotKey = carried?.slotKey
                                            ignoreExistingBuff = false
                                        },
                                        label = { com.hentaiverse.app.core.ui.components.HvItemLabel(entry.nameEn, chipLabel, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }

                        if (!selectedSlotKey.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "已绑定槽位：[${EquippedBattleItemsCache.formatSlotLabel(selectedSlotKey!!)}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                TextButton(
                                    onClick = { selectedSlotKey = null },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                ) {
                                    Text("改为仅按物品名匹配", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "仅列出对自身生效的治疗与增益魔法（已剔除所有攻击/减益魔法）：",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SkillCatalogStrip(
                            skills = selfSkills,
                            language = language,
                            onPick = { picked ->
                                inputQuery = picked
                                ignoreExistingBuff = false
                            },
                        )
                    }

                    OutlinedTextField(
                        value = inputQuery,
                        onValueChange = { newVal ->
                            inputQuery = newVal
                            if (pickerTab == 0 && selectedSlotKey != null) {
                                val bound = carriedItems.firstOrNull { it.slotKey == selectedSlotKey }
                                val boundDisp = bound?.let { HvDictionary.item(it.itemName, language) }
                                if (bound != null && !newVal.equals(boundDisp, ignoreCase = true) && !newVal.equals(bound.itemName, ignoreCase = true)) {
                                    selectedSlotKey = null
                                }
                            }
                        },
                        label = { Text(if (pickerTab == 0) "物品 / 卷轴名称（支持自定义）" else "自身魔法名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 用单选框代替原来的「跳过条件」文本框：效果名由动作自动推导，无需手填。
                    val derivedBuff = when {
                        pickerTab == 0 -> BattleMacroEngine.defaultBuffForItem(
                            BattleMacroEngine.canonicalizeItemQuery(inputQuery),
                        )
                        else -> BattleMacroEngine.defaultBuffForSkill(
                            BattleMacroEngine.canonicalizeSkillQuery(inputQuery),
                        )
                    }
                    val buffHint = when {
                        ignoreExistingBuff -> "强制使用：即使身上已有对应效果也会再次使用"
                        derivedBuff.isNullOrBlank() -> "已有对应效果时跳过（该动作没有可判断的效果，将始终执行）"
                        else -> "已有「${BattleLogTranslator.displayEffectName(derivedBuff, language)}」时跳过"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = ignoreExistingBuff,
                            onCheckedChange = { ignoreExistingBuff = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "忽略已有效果强制使用",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = buffHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val q = inputQuery.trim()
                            if (q.isEmpty()) return@Button
                            // 未勾选「强制使用」时，自动用该动作对应的效果名作为跳过条件
                            val skip = if (ignoreExistingBuff) {
                                null
                            } else if (pickerTab == 0) {
                                BattleMacroEngine.defaultBuffForItem(BattleMacroEngine.canonicalizeItemQuery(q))
                            } else {
                                BattleMacroEngine.defaultBuffForSkill(BattleMacroEngine.canonicalizeSkillQuery(q))
                            }
                            val newStep = if (pickerTab == 0) {
                                BattleMacroStep.UseItem(
                                    itemQuery = q,
                                    slotKey = selectedSlotKey?.takeIf { it.isNotBlank() },
                                    skipIfBuffActive = skip,
                                )
                            } else {
                                BattleMacroStep.CastSelfMagic(
                                    skillQuery = q,
                                    skipIfBuffActive = skip,
                                )
                            }
                            val editIndex = editingStepId?.let { stepIds.indexOf(it) } ?: -1
                            if (editIndex >= 0) {
                                steps[editIndex] = newStep
                            } else {
                                steps += newStep
                                stepIds += UUID.randomUUID().toString()
                            }
                            editingStepId = null
                            inputQuery = ""
                            selectedSlotKey = null
                            ignoreExistingBuff = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (editingStepId == null) "添加到执行顺序" else "保存步骤修改")
                    }
                    if (editingStepId != null) {
                        TextButton(onClick = {
                            editingStepId = null
                            inputQuery = ""
                            selectedSlotKey = null
                            ignoreExistingBuff = false
                        }) { Text("取消编辑") }
                    }
                }
            }

            Button(
                onClick = ::saveAndFinish,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun writeMacroClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readMacroClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

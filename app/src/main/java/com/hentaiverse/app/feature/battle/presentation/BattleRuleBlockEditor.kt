package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.EquipmentDictZh
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.domain.BattleMacroEngine
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.battle.domain.CompareOp
import com.hentaiverse.app.feature.battle.domain.BattleType
import com.hentaiverse.app.feature.battle.domain.ConditionLogic
import com.hentaiverse.app.feature.battle.domain.GuiAlertSeverity
import com.hentaiverse.app.feature.battle.domain.RuleAction
import com.hentaiverse.app.feature.battle.domain.RuleAlertSound
import com.hentaiverse.app.feature.battle.domain.RuleCondition
import com.hentaiverse.app.feature.battle.domain.RuleTargetFilter
import com.hentaiverse.app.feature.battle.domain.VitalKind
import java.util.UUID

// ── Scratch / Blockly 配色方案 ────────────────────────────────────────────────
private val ControlColors = listOf(
    Color(0xFFE69B00) to Color(0xFFB87800), // Depth 0: 经典控制琥珀黄
    Color(0xFFEC7A1C) to Color(0xFFBC5A0B), // Depth 1: 嵌套橙
    Color(0xFFD95B26) to Color(0xFFA83E13), // Depth 2+: 深嵌套赤橙
)
private val CondEquipColor = Color(0xFF1F9D97)
private val CondTargetColor = Color(0xFF3992E6)
private val CondPlayerColor = Color(0xFF38A860)
private val CondFieldColor = Color(0xFF5C6BC0)

private val ActionSkillColor = Color(0xFF4C97FF)
private val ActionSkillBorder = Color(0xFF2D72D2)
private val ActionItemColor = Color(0xFF9966FF)
private val ActionItemBorder = Color(0xFF723CD9)
private val ActionBasicColor = Color(0xFF4CB854)
private val ActionBasicBorder = Color(0xFF2F8E37)
private val ActionAlertColor = Color(0xFFE85A6A)
private val ActionAlertBorder = Color(0xFFBE3646)

internal data class EffectPresetOption(
    val label: String,
    val iconUrl: String,
)

internal val DEBUFF_PRESETS: List<EffectPresetOption> = listOf(
    EffectPresetOption("陷危", "/y/e/imperil.png"),
    EffectPresetOption("虚弱", "/y/a/0333.png"),
    EffectPresetOption("缓慢", "/y/a/0233.png"),
    EffectPresetOption("沉眠", "/y/a/0433.png"),
    EffectPresetOption("沉默", "/y/a/0833.png"),
    EffectPresetOption("盲目", "/y/a/0933.png"),
    EffectPresetOption("混乱", "/y/a/0733.png"),
    EffectPresetOption("枯竭", "/y/a/0133.png"),
    EffectPresetOption("固定", "/y/a/m2082.png"),
    EffectPresetOption("冰封肢体", "/y/e/coldslow.png"),
    EffectPresetOption("灼烧皮肤", "/y/e/firedot.png"),
    EffectPresetOption("破甲", "/y/e/wpn_ap.png"),
)

internal val BUFF_PRESETS: List<EffectPresetOption> = listOf(
    EffectPresetOption("引导", "/y/e/channeling.png"),
    EffectPresetOption("生命火花", "/y/e/sparklife.png"),
    EffectPresetOption("细胞活化", "/y/e/regen.png"),
    EffectPresetOption("加速", "/y/e/haste.png"),
    EffectPresetOption("守护", "/y/e/protection.png"),
    EffectPresetOption("影纱", "/y/e/shadowveil.png"),
    EffectPresetOption("吸收结界", "/y/e/absorb.png"),
    EffectPresetOption("灵力盾", "/y/e/spiritshield.png"),
    EffectPresetOption("奥术集中", "/y/e/arcanemeditation.png"),
    EffectPresetOption("觅心者", "/y/e/heartseeker.png"),
    EffectPresetOption("海扁（泡泡糖）", "/y/e/kickingass.png"),
    EffectPresetOption("御谜士的祝福", "/y/e/riddlemaster.png"),
    EffectPresetOption("生命恢复", "/y/e/healthpot.png"),
    EffectPresetOption("魔力恢复", "/y/e/manapot.png"),
    EffectPresetOption("灵力恢复", "/y/e/spiritpot.png"),
    EffectPresetOption("火焰注入", "/y/e/infusion_fire.png"),
    EffectPresetOption("冰霜缠绕", "/y/e/infusion_cold.png"),
    EffectPresetOption("雷电缠身", "/y/e/infusion_elec.png"),
    EffectPresetOption("暴风环绕", "/y/e/infusion_wind.png"),
    EffectPresetOption("神圣附体", "/y/e/infusion_holy.png"),
    EffectPresetOption("黑暗笼罩", "/y/e/infusion_dark.png"),
    EffectPresetOption("魔力回流", "/y/e/ethertap.png"),
)

private fun resolveEffectIconUrl(effectQuery: String): String? {
    val q = effectQuery.trim().lowercase()
    if (q.isEmpty()) return null
    val all = DEBUFF_PRESETS + BUFF_PRESETS
    all.firstOrNull { it.label.equals(q, ignoreCase = true) }?.let { return it.iconUrl }
    val zh = BattleLogTranslator.displayEffectName(effectQuery, "zh").trim().lowercase()
    all.firstOrNull { it.label.equals(zh, ignoreCase = true) }?.let { return it.iconUrl }
    return when {
        q.contains("imperil") -> "/y/e/imperil.png"
        q.contains("weaken") -> "/y/a/0333.png"
        q.contains("slow") -> "/y/a/0233.png"
        q.contains("sleep") -> "/y/a/0433.png"
        q.contains("silence") -> "/y/a/0833.png"
        q.contains("blind") -> "/y/a/0933.png"
        q.contains("spark") -> "/y/e/sparklife.png"
        q.contains("regen") -> "/y/e/regen.png"
        q.contains("haste") -> "/y/e/haste.png"
        q.contains("shadow") -> "/y/e/shadowveil.png"
        q.contains("channel") -> "/y/e/channeling.png"
        q.contains("protect") -> "/y/e/protection.png"
        else -> null
    }
}

private fun resolveSkillIconUrl(
    skillQuery: String,
    catalog: List<RuleSkillCatalogEntry>,
    language: String,
): String? {
    val q = skillQuery.trim().lowercase()
    if (q.isEmpty()) return null
    return catalog.firstOrNull { entry ->
        val en = entry.nameEn.lowercase()
        val zh = BattleLogTranslator.displayEffectName(entry.nameEn, language).lowercase()
        en == q || zh == q || en.contains(q) || zh.contains(q)
    }?.iconUrl?.takeIf { it.isNotBlank() }
}

private fun fullHvUrl(path: String): String =
    if (path.startsWith("http://") || path.startsWith("https://")) path
    else "https://hentaiverse.org${if (path.startsWith("/")) path else "/$path"}"

// ── 不可变规则树操作辅助函数（支持任意层级嵌套） ───────────────────────────────

private fun updateNodeById(
    root: BattleRule,
    targetId: String,
    transform: (BattleRule) -> BattleRule,
): BattleRule {
    if (root.id == targetId) return transform(root)
    if (root.childRules.isEmpty()) return root
    return root.copy(
        childRules = root.childRules.map { updateNodeById(it, targetId, transform) },
    )
}

private fun removeNodeById(root: BattleRule, targetId: String): BattleRule {
    if (root.childRules.isEmpty()) return root
    return root.copy(
        childRules = root.childRules
            .filterNot { it.id == targetId }
            .map { removeNodeById(it, targetId) },
    )
}

private fun moveChildInParent(root: BattleRule, childId: String, delta: Int): BattleRule {
    val idx = root.childRules.indexOfFirst { it.id == childId }
    if (idx >= 0) {
        val target = (idx + delta).coerceIn(0, root.childRules.lastIndex)
        if (target == idx) return root
        val mutable = root.childRules.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return root.copy(childRules = mutable)
    }
    return root.copy(childRules = root.childRules.map { moveChildInParent(it, childId, delta) })
}

private fun findNodeById(root: BattleRule, targetId: String): BattleRule? {
    if (root.id == targetId) return root
    for (child in root.childRules) {
        findNodeById(child, targetId)?.let { return it }
    }
    return null
}

private sealed interface RuleSwapSelection {
    data class Node(val nodeId: String) : RuleSwapSelection
    data class Condition(val nodeId: String, val index: Int) : RuleSwapSelection
    data class Action(val nodeId: String) : RuleSwapSelection
}

/** 等待二次确认的删除请求：删除积木 / 触发器 / 动作都必须先确认。 */
private sealed interface PendingRuleDelete {
    data class Node(val nodeId: String) : PendingRuleDelete
    data class Condition(val nodeId: String, val index: Int) : PendingRuleDelete
    data class Action(val nodeId: String, val index: Int) : PendingRuleDelete
}

/** 拖动来源：积木层级 / 单个触发器 / 单个执行动作。 */
private sealed interface RuleDragSource {
    data class Node(val nodeId: String) : RuleDragSource
    data class Condition(val nodeId: String, val index: Int) : RuleDragSource
    data class Action(val nodeId: String, val index: Int) : RuleDragSource
}

private fun ruleDragKey(source: RuleDragSource): String = when (source) {
    is RuleDragSource.Node -> "node:${source.nodeId}"
    is RuleDragSource.Condition -> "cond:${source.nodeId}:${source.index}"
    is RuleDragSource.Action -> "act:${source.nodeId}:${source.index}"
}

/** 一次拖动结束请求：把 [source] 放到 [targetKey] 所在位置。 */
private data class RuleDropRequest(val source: RuleDragSource, val targetKey: String)

/**
 * 规则积木的拖动状态（编辑页单实例）。
 * 所有可拖动块把自己 bounds 按 [ruleDragKey] 登记进来；拖动结束用「自块中心 + 位移」命中目标块。
 */
private object RuleDragTracker {
    val bounds: MutableMap<String, androidx.compose.ui.geometry.Rect> = mutableMapOf()
    var source by mutableStateOf<RuleDragSource?>(null)
    var offsetX by mutableStateOf(0f)
    var offsetY by mutableStateOf(0f)
    var targetKey by mutableStateOf<String?>(null)
    var dropRequest by mutableStateOf<RuleDropRequest?>(null)

    @Volatile
    private var suppressClickUntil: Long = 0L

    /** 拖动起点的中心坐标（固定值，避免块自身位移污染命中测试）。 */
    private var startCenterX: Float = 0f
    private var startCenterY: Float = 0f

    fun start(src: RuleDragSource) {
        source = src
        offsetX = 0f
        offsetY = 0f
        targetKey = null
        // 记下起点的中心：拖动过程中块自身会位移，若实时读 bounds 会导致指针位置漂移
        bounds[ruleDragKey(src)]?.let {
            startCenterX = it.left + it.width / 2f
            startCenterY = it.center.y
        }
    }

    /** 2D 拖动命中测试（支持横向 FlowRow 条件胶囊互换，也支持纵向跨层级互换）。返回是否切换了新目标（用于触发触觉反馈）。 */
    fun drag(deltaX: Float, deltaY: Float): Boolean {
        offsetX += deltaX
        offsetY += deltaY
        val selfKey = source?.let { ruleDragKey(it) } ?: return false
        val pt = Offset(startCenterX + offsetX, startCenterY + offsetY)
        val nextTarget = bounds.entries.firstOrNull { (key, rect) ->
            key != selfKey && rect.contains(pt)
        }?.key
        val changed = nextTarget != targetKey && nextTarget != null
        targetKey = nextTarget
        return changed
    }

    fun end() {
        val src = source
        val target = targetKey
        if (src != null && target != null && target != ruleDragKey(src)) {
            dropRequest = RuleDropRequest(src, target)
        }
        // 拖动结束后短暂屏蔽点击：否则抬手会被内层 clickable 当成一次普通点击（例如弹出编辑框）
        suppressClickUntil = System.currentTimeMillis() + 350L
        reset()
    }

    /** 拖动刚结束的瞬间不要响应点击。 */
    fun shouldSuppressClick(): Boolean = System.currentTimeMillis() < suppressClickUntil

    fun reset() {
        source = null
        offsetX = 0f
        offsetY = 0f
        targetKey = null
    }

    fun isDragging(src: RuleDragSource): Boolean = source == src
}

private fun isDescendant(node: BattleRule, targetId: String): Boolean {
    if (node.id == targetId) return true
    return node.childRules.any { isDescendant(it, targetId) }
}

private fun replaceNodeById(root: BattleRule, idA: String, replA: BattleRule, idB: String, replB: BattleRule): BattleRule {
    return when (root.id) {
        idA -> replA
        idB -> replB
        else -> if (root.childRules.isEmpty()) root else root.copy(
            childRules = root.childRules.map { replaceNodeById(it, idA, replA, idB, replB) },
        )
    }
}

/** 交换两个层级节点：若存在父子/祖孙关系则互换两者条件与动作，否则直接互换两棵子树位置。 */
private fun swapRuleNodes(root: BattleRule, idA: String, idB: String): BattleRule {
    if (idA == idB) return root
    val nodeA = findNodeById(root, idA) ?: return root
    val nodeB = findNodeById(root, idB) ?: return root
    return if (isDescendant(nodeA, idB) || isDescendant(nodeB, idA)) {
        val afterA = updateNodeById(root, idA) {
            it.copy(logic = nodeB.logic, conditions = nodeB.conditions)
                .withActions(nodeB.effectiveActions)
        }
        updateNodeById(afterA, idB) {
            it.copy(logic = nodeA.logic, conditions = nodeA.conditions)
                .withActions(nodeA.effectiveActions)
        }
    } else {
        replaceNodeById(root, idA, nodeB, idB, nodeA)
    }
}

/** 交换任意两个触发器（支持同节点或跨层级互换）。 */
private fun swapRuleConditions(
    root: BattleRule,
    nodeAId: String,
    idxA: Int,
    nodeBId: String,
    idxB: Int,
): BattleRule {
    if (nodeAId == nodeBId) {
        if (idxA == idxB) return root
        return updateNodeById(root, nodeAId) { n ->
            if (idxA !in n.conditions.indices || idxB !in n.conditions.indices) return@updateNodeById n
            val list = n.conditions.toMutableList()
            val tmp = list[idxA]
            list[idxA] = list[idxB]
            list[idxB] = tmp
            n.copy(conditions = list)
        }
    }
    val condA = findNodeById(root, nodeAId)?.conditions?.getOrNull(idxA) ?: return root
    val condB = findNodeById(root, nodeBId)?.conditions?.getOrNull(idxB) ?: return root
    val step1 = updateNodeById(root, nodeAId) { n ->
        n.copy(conditions = n.conditions.mapIndexed { i, c -> if (i == idxA) condB else c })
    }
    return updateNodeById(step1, nodeBId) { n ->
        n.copy(conditions = n.conditions.mapIndexed { i, c -> if (i == idxB) condA else c })
    }
}

/** 将一个触发器移动到另一个层级节点。 */
private fun moveRuleConditionToNode(
    root: BattleRule,
    fromNodeId: String,
    idx: Int,
    toNodeId: String,
): BattleRule {
    if (fromNodeId == toNodeId) return root
    val cond = findNodeById(root, fromNodeId)?.conditions?.getOrNull(idx) ?: return root
    val removed = updateNodeById(root, fromNodeId) { n ->
        n.copy(conditions = n.conditions.filterIndexed { i, _ -> i != idx })
    }
    return updateNodeById(removed, toNodeId) { n ->
        n.copy(conditions = n.conditions + cond)
    }
}

/** 交换两个层级的操作动作（整组动作一起交换，支持移入空动作层级）。 */
private fun swapRuleActions(root: BattleRule, nodeAId: String, nodeBId: String): BattleRule {
    if (nodeAId == nodeBId) return root
    val actA = findNodeById(root, nodeAId)?.effectiveActions.orEmpty()
    val actB = findNodeById(root, nodeBId)?.effectiveActions.orEmpty()
    val step1 = updateNodeById(root, nodeAId) { it.withActions(actB) }
    return updateNodeById(step1, nodeBId) { it.withActions(actA) }
}

/** 拖动落点分发：把拖动的块放到命中位置上。 */
private fun applyRuleDrop(root: BattleRule, source: RuleDragSource, targetKey: String): BattleRule {
    val parts = targetKey.split(":")
    val targetType = parts.getOrNull(0)
    val targetNodeId = parts.getOrNull(1)
    val targetIndex = parts.getOrNull(2)?.toIntOrNull()
    if (targetNodeId.isNullOrBlank()) return root
    return when (source) {
        is RuleDragSource.Node ->
            if (targetType == "node") swapRuleNodes(root, source.nodeId, targetNodeId) else root
        is RuleDragSource.Condition -> when (targetType) {
            "cond" -> if (targetIndex != null) {
                swapRuleConditions(root, source.nodeId, source.index, targetNodeId, targetIndex)
            } else root
            "node" -> moveRuleConditionToNode(root, source.nodeId, source.index, targetNodeId)
            else -> root
        }
        is RuleDragSource.Action -> when (targetType) {
            "act" -> moveRuleAction(root, source.nodeId, source.index, targetNodeId, targetIndex)
            "node" -> moveRuleAction(root, source.nodeId, source.index, targetNodeId, null)
            else -> root
        }
    }
}

/**
 * 移动单个执行动作：同节点内调整顺序，跨节点则插入到目标节点的动作列表。
 * 多动作按数组顺序执行，所以顺序本身就是优先级。
 */
private fun moveRuleAction(
    root: BattleRule,
    fromNodeId: String,
    fromIndex: Int,
    toNodeId: String,
    toIndex: Int?,
): BattleRule {
    val src = findNodeById(root, fromNodeId) ?: return root
    val action = src.effectiveActions.getOrNull(fromIndex) ?: return root
    if (fromNodeId == toNodeId) {
        if (toIndex == null || toIndex == fromIndex) return root
        val list = src.effectiveActions.toMutableList()
        list.removeAt(fromIndex)
        list.add(toIndex.coerceIn(0, list.size), action)
        return updateNodeById(root, fromNodeId) { it.withActions(list) }
    }
    val removed = updateNodeById(root, fromNodeId) { n ->
        n.withActions(n.effectiveActions.filterIndexed { i, _ -> i != fromIndex })
    }
    return updateNodeById(removed, toNodeId) { n ->
        val list = n.effectiveActions.toMutableList()
        list.add((toIndex ?: list.size).coerceIn(0, list.size), action)
        n.withActions(list)
    }
}

/**
 * 积木式战斗规则编辑器（Scratch / Blockly 风格）：
 * - 琥珀色 C 型「如果…那么」控制积木，左侧竖脊包裹所有嵌套子规则与动作积木，支持任意多层嵌套；
 * - 彩色胶囊条件积木（装备/怪物状态/自身状态/数值），自带官方 HV 状态图标，轻点「是/否」直接取反；
 * - 蓝色技能动作积木、紫色道具积木、绿色基础动作积木、珊瑚红弹窗积木；
 * - 底部弹出「积木箱」供可视化拼接条件与动作，同时完整保留自定义文本输入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleRuleEditPage(
    existingRule: BattleRule?,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onBack: () -> Unit,
    onSave: (BattleRule) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isEditing = existingRule != null

    var rootRule by remember(existingRule?.id) {
        mutableStateOf(
            existingRule ?: BattleRule(
                id = UUID.randomUUID().toString(),
                name = "",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = emptyList(),
                childRules = emptyList(),
                action = null,
            )
        )
    }

    val haptic = LocalHapticFeedback.current
    var conditionToolboxTargetId by remember { mutableStateOf<String?>(null) }
    var actionToolboxTargetId by remember { mutableStateOf<String?>(null) }

    /** 正在编辑的动作下标；null 表示新增动作。 */
    var actionToolboxEditIndex by remember { mutableStateOf<Int?>(null) }

    /** 待确认的删除请求（删除积木/条件/动作都需要二次确认）。 */
    var pendingDelete by remember { mutableStateOf<PendingRuleDelete?>(null) }

    var swapSelection by remember { mutableStateOf<RuleSwapSelection?>(null) }

    // 退出或重新进入编辑页时清空全局拖动坐标缓存，防止旧节点残影误命中
    androidx.compose.runtime.DisposableEffect(Unit) {
        RuleDragTracker.bounds.clear()
        RuleDragTracker.reset()
        onDispose {
            RuleDragTracker.bounds.clear()
            RuleDragTracker.reset()
        }
    }

    // 拖动过程命中新目标时触发一次轻触觉反馈，明确告知玩家「松手即可交换」
    LaunchedEffect(RuleDragTracker.targetKey) {
        if (RuleDragTracker.source != null && RuleDragTracker.targetKey != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // 拖动结束：按落点类型把块交换/移动到目标位置
    LaunchedEffect(RuleDragTracker.dropRequest) {
        val request = RuleDragTracker.dropRequest ?: return@LaunchedEffect
        RuleDragTracker.dropRequest = null
        rootRule = applyRuleDrop(rootRule, request.source, request.targetKey)
        // 拖动开始时为了高亮走过的 onLongPress* 会把块标记为选中，落点处理完立刻清掉
        swapSelection = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = {
                    Text(
                        stringResource(
                            if (isEditing) R.string.battle_rule_edit_title else R.string.battle_rule_create_title,
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            onSave(rootRule.copy(name = rootRule.name.trim().ifBlank { "自定义规则" }))
                        },
                    ) {
                        Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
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
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = rootRule.name,
                onValueChange = { rootRule = rootRule.copy(name = it) },
                label = { Text(stringResource(R.string.battle_rule_name_label)) },
                placeholder = { Text("例如：疾风法杖半自动循环") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "点击「+ 条件」「+ 嵌套如果」「添加动作积木」拼接逻辑；长按任意层级、触发器或操作后，再点按目标即可交换位置或跨层移动。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            swapSelection?.let { sel ->
                val bannerText = when (sel) {
                    is RuleSwapSelection.Node -> "已选中层级：点按另一个「如果 / 子如果」顶盖交换位置或层级"
                    is RuleSwapSelection.Condition -> "已选中触发器：点按另一个触发器互换，或点按其他「如果」顶盖移入该层级"
                    is RuleSwapSelection.Action -> "已选中操作：点按另一个操作互换，或点按其他「如果」顶盖移入该层级"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { swapSelection = null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("取消", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // 核心积木画布（支持任意多层 C 型积木嵌套 + 长按交换层级/触发器/操作）
            RuleCBlockNode(
                node = rootRule,
                depth = 0,
                isRoot = true,
                canMoveUp = false,
                canMoveDown = false,
                swapSelection = swapSelection,
                skillCatalog = skillCatalog,
                language = language,
                onToggleLogic = { nodeId ->
                    rootRule = updateNodeById(rootRule, nodeId) { n ->
                        n.copy(logic = if (n.logic == ConditionLogic.ALL) ConditionLogic.ANY else ConditionLogic.ALL)
                    }
                },
                onToggleConditionNegation = { nodeId, condIdx ->
                    rootRule = updateNodeById(rootRule, nodeId) { n ->
                        val updated = n.conditions.mapIndexed { idx, c ->
                            if (idx == condIdx) negateCondition(c) else c
                        }
                        n.copy(conditions = updated)
                    }
                },
                onRemoveCondition = { nodeId, condIdx ->
                    pendingDelete = PendingRuleDelete.Condition(nodeId, condIdx)
                },
                onOpenConditionToolbox = { nodeId ->
                    swapSelection = null
                    conditionToolboxTargetId = nodeId
                },
                onAddNestedBlock = { parentId ->
                    swapSelection = null
                    val newChild = BattleRule(
                        id = UUID.randomUUID().toString(),
                        name = "",
                        enabled = true,
                        logic = ConditionLogic.ALL,
                        conditions = emptyList(),
                        childRules = emptyList(),
                        action = null,
                    )
                    rootRule = updateNodeById(rootRule, parentId) { n ->
                        n.copy(childRules = n.childRules + newChild)
                    }
                },
                onOpenActionToolbox = { nodeId, actionIndex ->
                    swapSelection = null
                    actionToolboxTargetId = nodeId
                    actionToolboxEditIndex = actionIndex
                },
                onClearAction = { nodeId, actionIndex ->
                    pendingDelete = PendingRuleDelete.Action(nodeId, actionIndex)
                },
                onMoveNode = { nodeId, delta ->
                    rootRule = moveChildInParent(rootRule, nodeId, delta)
                },
                onDeleteNode = { nodeId ->
                    pendingDelete = PendingRuleDelete.Node(nodeId)
                },
                onLongPressNode = { nodeId ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    swapSelection = if (swapSelection == RuleSwapSelection.Node(nodeId)) null else RuleSwapSelection.Node(nodeId)
                },
                onTapNodeForSwap = { targetNodeId ->
                    when (val sel = swapSelection) {
                        is RuleSwapSelection.Node -> {
                            rootRule = swapRuleNodes(rootRule, sel.nodeId, targetNodeId)
                            swapSelection = null
                        }
                        is RuleSwapSelection.Condition -> {
                            rootRule = moveRuleConditionToNode(rootRule, sel.nodeId, sel.index, targetNodeId)
                            swapSelection = null
                        }
                        is RuleSwapSelection.Action -> {
                            rootRule = swapRuleActions(rootRule, sel.nodeId, targetNodeId)
                            swapSelection = null
                        }
                        null -> Unit
                    }
                },
                onLongPressCondition = { nodeId, condIdx ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val next = RuleSwapSelection.Condition(nodeId, condIdx)
                    swapSelection = if (swapSelection == next) null else next
                },
                onTapConditionForSwap = { nodeId, condIdx ->
                    val sel = swapSelection
                    if (sel is RuleSwapSelection.Condition) {
                        rootRule = swapRuleConditions(rootRule, sel.nodeId, sel.index, nodeId, condIdx)
                        swapSelection = null
                    }
                },
                onLongPressAction = { nodeId ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val next = RuleSwapSelection.Action(nodeId)
                    swapSelection = if (swapSelection == next) null else next
                },
                onTapActionForSwap = { nodeId ->
                    val sel = swapSelection
                    if (sel is RuleSwapSelection.Action) {
                        rootRule = swapRuleActions(rootRule, sel.nodeId, nodeId)
                        swapSelection = null
                    }
                },
            )

            Button(
                onClick = {
                    onSave(rootRule.copy(name = rootRule.name.trim().ifBlank { "自定义规则" }))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // 底部「条件积木箱」
    conditionToolboxTargetId?.let { targetId ->
        ConditionToolboxSheet(
            onDismiss = { conditionToolboxTargetId = null },
            onAddCondition = { cond ->
                rootRule = updateNodeById(rootRule, targetId) { n ->
                    n.copy(conditions = n.conditions + cond)
                }
                conditionToolboxTargetId = null
            },
        )
    }

    // 底部「动作积木箱」（支持一条规则挂多个动作）
    actionToolboxTargetId?.let { targetId ->
        val targetNode = findNodeById(rootRule, targetId)
        val targetActions = targetNode?.effectiveActions.orEmpty()
        val editingIndex = actionToolboxEditIndex
        ActionToolboxSheet(
            existingAction = editingIndex?.let { targetActions.getOrNull(it) },
            carriedItems = carriedItems,
            skillCatalog = skillCatalog,
            language = language,
            onDismiss = {
                actionToolboxTargetId = null
                actionToolboxEditIndex = null
            },
            onConfirmAction = { act ->
                rootRule = updateNodeById(rootRule, targetId) { n ->
                    val list = n.effectiveActions.toMutableList()
                    val idx = editingIndex
                    if (idx != null && idx in list.indices) list[idx] = act else list += act
                    n.withActions(list)
                }
                actionToolboxTargetId = null
                actionToolboxEditIndex = null
            },
        )
    }

    // 删除前二次确认：积木、触发器、动作都要显式确认，避免误触丢失配置
    pendingDelete?.let { request ->
        val (title, body) = when (request) {
            is PendingRuleDelete.Node ->
                "删除整块积木" to "将删除这个「如果」积木及其内部全部触发器与动作，无法撤销。"
            is PendingRuleDelete.Condition ->
                "删除触发器" to "将删除这个触发器条件，规则的其他部分保持不变。"
            is PendingRuleDelete.Action ->
                "删除执行动作" to "将删除这个执行动作，规则的其他部分保持不变。"
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (request) {
                            is PendingRuleDelete.Node ->
                                rootRule = removeNodeById(rootRule, request.nodeId)
                            is PendingRuleDelete.Condition ->
                                rootRule = updateNodeById(rootRule, request.nodeId) { n ->
                                    n.copy(conditions = n.conditions.filterIndexed { i, _ -> i != request.index })
                                }
                            is PendingRuleDelete.Action ->
                                rootRule = updateNodeById(rootRule, request.nodeId) { n ->
                                    n.withActions(n.effectiveActions.filterIndexed { i, _ -> i != request.index })
                                }
                        }
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

/** Scratch 风格 C 型控制积木节点（递归渲染嵌套子积木与执行动作积木）。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun RuleCBlockNode(
    node: BattleRule,
    depth: Int,
    isRoot: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    swapSelection: RuleSwapSelection?,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onToggleLogic: (String) -> Unit,
    onToggleConditionNegation: (String, Int) -> Unit,
    onRemoveCondition: (String, Int) -> Unit,
    onOpenConditionToolbox: (String) -> Unit,
    onAddNestedBlock: (String) -> Unit,
    onOpenActionToolbox: (String, Int?) -> Unit,
    onClearAction: (String, Int) -> Unit,
    onMoveNode: (String, Int) -> Unit,
    onDeleteNode: (String) -> Unit,
    onLongPressNode: (String) -> Unit,
    onTapNodeForSwap: (String) -> Unit,
    onLongPressCondition: (String, Int) -> Unit,
    onTapConditionForSwap: (String, Int) -> Unit,
    onLongPressAction: (String) -> Unit,
    onTapActionForSwap: (String) -> Unit,
) {
    val (blockColor, borderColor) = ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    val isNodePicked = swapSelection == RuleSwapSelection.Node(node.id)
    val isNodeSwapTarget = swapSelection != null && !isNodePicked

    // 长按拖动：块浮起放大带阴影跟随手指、悬停目标高亮描边 + 轻震动反馈，松手即交换/调整层级
    val dragActive = RuleDragTracker.isDragging(RuleDragSource.Node(node.id))
    val dragTarget = RuleDragTracker.targetKey == "node:${node.id}"
    val anyDragging = RuleDragTracker.source != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragActive) 10f else if (dragTarget) 2f else 0f)
            .graphicsLayer {
                when {
                    dragActive -> {
                        translationX = RuleDragTracker.offsetX
                        translationY = RuleDragTracker.offsetY
                        scaleX = 1.03f
                        scaleY = 1.03f
                        shadowElevation = 24f
                        alpha = 0.95f
                    }
                    dragTarget -> {
                        scaleX = 1.015f
                        scaleY = 1.015f
                    }
                    anyDragging -> {
                        alpha = 0.78f
                    }
                }
            }
            .onGloballyPositioned { RuleDragTracker.bounds["node:${node.id}"] = it.boundsInRoot() },
    ) {
        // 1. C 型积木顶盖（长按拖动可交换/调整层级；长按不动仍是选中，点按其他顶盖也可交换）
        Surface(
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomEnd = 10.dp,
                bottomStart = 0.dp,
            ),
            color = if (dragTarget) Color(0xFF00897B) else blockColor,
            border = BorderStroke(
                width = when {
                    dragTarget -> 3.dp
                    dragActive || isNodePicked -> 2.5.dp
                    isNodeSwapTarget -> 1.5.dp
                    else -> 1.dp
                },
                color = when {
                    dragTarget -> Color(0xFF64FFDA)
                    dragActive || isNodePicked -> Color(0xFFFFF176)
                    isNodeSwapTarget -> Color.White.copy(alpha = 0.9f)
                    else -> borderColor
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(node.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            RuleDragTracker.start(RuleDragSource.Node(node.id))
                            onLongPressNode(node.id)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            RuleDragTracker.drag(amount.x, amount.y)
                        },
                        onDragEnd = { RuleDragTracker.end() },
                        onDragCancel = { RuleDragTracker.reset() },
                    )
                }
                .clickable {
                    // 拖动刚结束时抬手不应被当成点击（避免误触发交换/编辑）
                    if (RuleDragTracker.shouldSuppressClick()) return@clickable
                    if (swapSelection != null) onTapNodeForSwap(node.id)
                },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isRoot) "如果" else "子如果",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (dragTarget) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF64FFDA),
                            ) {
                                Text(
                                    text = "松手交换",
                                    color = Color(0xFF00382E),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (node.conditions.size >= 2) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.22f),
                                modifier = Modifier.clickable { onToggleLogic(node.id) },
                            ) {
                                Text(
                                    text = if (node.logic == ConditionLogic.ALL) "且（全满足）" else "或（任一满足）",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (node.conditions.isEmpty()) {
                            Text(
                                text = "（始终满足）",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                            )
                        }
                    }

                    if (!isRoot) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (canMoveUp) {
                                IconButton(
                                    onClick = { onMoveNode(node.id, -1) },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (canMoveDown) {
                                IconButton(
                                    onClick = { onMoveNode(node.id, 1) },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(
                                onClick = { onDeleteNode(node.id) },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // 条件积木槽（彩色胶囊 + 图标 + 内联取反 + 添加按钮）
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    node.conditions.forEachIndexed { idx, cond ->
                        // 触发器块：长按拖动可与其他触发器互换，或拖到别的积木顶盖上移入该层级
                        val condSource = RuleDragSource.Condition(node.id, idx)
                        val condKey = ruleDragKey(condSource)
                        val condDragging = RuleDragTracker.isDragging(condSource)
                        val condIsTarget = RuleDragTracker.targetKey == condKey
                        Box(
                            modifier = Modifier
                                .zIndex(if (condDragging) 10f else if (condIsTarget) 2f else 0f)
                                .graphicsLayer {
                                    when {
                                        condDragging -> {
                                            translationX = RuleDragTracker.offsetX
                                            translationY = RuleDragTracker.offsetY
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                            shadowElevation = 20f
                                            alpha = 0.95f
                                        }
                                        condIsTarget -> {
                                            scaleX = 1.06f
                                            scaleY = 1.06f
                                        }
                                    }
                                }
                                .onGloballyPositioned { RuleDragTracker.bounds[condKey] = it.boundsInRoot() }
                                .pointerInput(condKey) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            RuleDragTracker.start(condSource)
                                            onLongPressCondition(node.id, idx)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            RuleDragTracker.drag(amount.x, amount.y)
                                        },
                                        onDragEnd = { RuleDragTracker.end() },
                                        onDragCancel = { RuleDragTracker.reset() },
                                    )
                                },
                        ) {
                        ConditionReporterBlock(
                            condition = cond,
                            isPicked = condIsTarget || swapSelection == RuleSwapSelection.Condition(node.id, idx),
                            isSwapTarget = swapSelection is RuleSwapSelection.Condition &&
                                swapSelection != RuleSwapSelection.Condition(node.id, idx),
                            onToggleNegation = { onToggleConditionNegation(node.id, idx) },
                            onRemove = { onRemoveCondition(node.id, idx) },
                            onLongPress = { onLongPressCondition(node.id, idx) },
                            onTapForSwap = { onTapConditionForSwap(node.id, idx) },
                        )
                        }
                    }
                    // "+ 条件" 凹槽积木按钮
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onOpenConditionToolbox(node.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("条件", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. C 型积木凹口：左侧竖脊 + 内部嵌套子积木 & 动作积木
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // 左侧竖脊（Scratch C-Block 标志性连接柱）
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(blockColor)
                    .padding(end = 1.dp),
            )

            // 内部积木区
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(blockColor.copy(alpha = 0.08f))
                    .padding(start = 8.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 嵌套的子「如果」积木（按从上到下优先级依次执行）
                node.childRules.forEachIndexed { idx, child ->
                    RuleCBlockNode(
                        node = child,
                        depth = depth + 1,
                        isRoot = false,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < node.childRules.lastIndex,
                        swapSelection = swapSelection,
                        skillCatalog = skillCatalog,
                        language = language,
                        onToggleLogic = onToggleLogic,
                        onToggleConditionNegation = onToggleConditionNegation,
                        onRemoveCondition = onRemoveCondition,
                        onOpenConditionToolbox = onOpenConditionToolbox,
                        onAddNestedBlock = onAddNestedBlock,
                        onOpenActionToolbox = onOpenActionToolbox,
                        onClearAction = onClearAction,
                        onMoveNode = onMoveNode,
                        onDeleteNode = onDeleteNode,
                        onLongPressNode = onLongPressNode,
                        onTapNodeForSwap = onTapNodeForSwap,
                        onLongPressCondition = onLongPressCondition,
                        onTapConditionForSwap = onTapConditionForSwap,
                        onLongPressAction = onLongPressAction,
                        onTapActionForSwap = onTapActionForSwap,
                    )
                }

                // 执行动作积木：支持一条规则挂多个动作，按顺序串行执行
                node.effectiveActions.forEachIndexed { actionIdx, act ->
                    // 动作块：长按拖动可调整执行顺序，或拖到别的积木/动作上移动位置
                    val actionSource = RuleDragSource.Action(node.id, actionIdx)
                    val actionKey = ruleDragKey(actionSource)
                    val actionDragging = RuleDragTracker.isDragging(actionSource)
                    val actionIsTarget = RuleDragTracker.targetKey == actionKey
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (actionDragging) 10f else if (actionIsTarget) 2f else 0f)
                            .graphicsLayer {
                                when {
                                    actionDragging -> {
                                        translationX = RuleDragTracker.offsetX
                                        translationY = RuleDragTracker.offsetY
                                        scaleX = 1.04f
                                        scaleY = 1.04f
                                        shadowElevation = 20f
                                        alpha = 0.95f
                                    }
                                    actionIsTarget -> {
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                            }
                            .onGloballyPositioned { RuleDragTracker.bounds[actionKey] = it.boundsInRoot() }
                            .pointerInput(actionKey) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        RuleDragTracker.start(actionSource)
                                        onLongPressAction(node.id)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        RuleDragTracker.drag(amount.x, amount.y)
                                    },
                                    onDragEnd = { RuleDragTracker.end() },
                                    onDragCancel = { RuleDragTracker.reset() },
                                )
                            },
                    ) {
                        ActionStackBlock(
                            action = act,
                            isPicked = actionIsTarget || (actionIdx == 0 && swapSelection == RuleSwapSelection.Action(node.id)),
                            isSwapTarget = actionIdx == 0 && swapSelection is RuleSwapSelection.Action &&
                                swapSelection != RuleSwapSelection.Action(node.id),
                            skillCatalog = skillCatalog,
                            language = language,
                            onEdit = { onOpenActionToolbox(node.id, actionIdx) },
                            onClear = { onClearAction(node.id, actionIdx) },
                            onLongPress = { if (actionIdx == 0) onLongPressAction(node.id) },
                            onTapForSwap = { if (actionIdx == 0) onTapActionForSwap(node.id) },
                        )
                    }
                }

                // 凹口底部快捷拼接按钮（+ 嵌套如果 / + 动作积木）
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (depth < 3) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].first.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].first),
                            modifier = Modifier.clickable { onAddNestedBlock(node.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    tint = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].second,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "嵌套如果",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].second,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ActionSkillColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ActionSkillColor),
                        modifier = Modifier.clickable { onOpenActionToolbox(node.id, null) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = ActionSkillBorder,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (node.effectiveActions.isEmpty()) "添加动作积木" else "再加一个动作",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ActionSkillBorder,
                            )
                        }
                    }
                }
            }
        }

        // 3. C 型积木底盖
        Surface(
            shape = RoundedCornerShape(
                topStart = 0.dp,
                topEnd = 8.dp,
                bottomStart = 12.dp,
                bottomEnd = 12.dp,
            ),
            color = blockColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {}
    }
}

/** 彩色条件胶囊积木（含官方 HV 状态图标 + 内联点按切换「是/否」+ 长按互换 + 删除）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConditionReporterBlock(
    condition: RuleCondition,
    isPicked: Boolean,
    isSwapTarget: Boolean,
    onToggleNegation: () -> Unit,
    onRemove: () -> Unit,
    onLongPress: () -> Unit,
    onTapForSwap: () -> Unit,
) {
    val bgColor = when (condition) {
        is RuleCondition.WeaponCategoryIs,
        is RuleCondition.WeaponPrefixIs,
        is RuleCondition.WeaponSuffixIs,
        is RuleCondition.OffHandCategoryIs,
        is RuleCondition.OffHandPrefixIs,
        is RuleCondition.OffHandSuffixIs -> CondEquipColor
        is RuleCondition.TargetHasEffect,
        is RuleCondition.TargetHpCompare,
        is RuleCondition.TargetIsElite,
        is RuleCondition.AllEnemiesHaveEffect,
        is RuleCondition.TargetEffectDurationCompare,
        is RuleCondition.TargetNameMatches -> CondTargetColor
        is RuleCondition.PlayerHasEffect,
        is RuleCondition.PlayerVitalCompare,
        is RuleCondition.PlayerSparkTriggered,
        is RuleCondition.PlayerEffectDurationCompare,
        is RuleCondition.PlayerSpiritActive -> CondPlayerColor
        is RuleCondition.EnemyCountCompare,
        is RuleCondition.SkillReady,
        is RuleCondition.RoundCompare,
        is RuleCondition.BattleTypeIs -> CondFieldColor
    }
    val iconUrl = when (condition) {
        is RuleCondition.TargetHasEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.PlayerHasEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.AllEnemiesHaveEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.PlayerEffectDurationCompare -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.TargetEffectDurationCompare -> resolveEffectIconUrl(condition.effectName)
        else -> null
    }
    val (prefixLabel, valueLabel) = when (condition) {
        is RuleCondition.WeaponCategoryIs -> "主手" to displayWeaponCategory(condition.category)
        is RuleCondition.WeaponPrefixIs -> "主手前缀" to HvDictionary.equipment(condition.prefix, "zh")
        is RuleCondition.WeaponSuffixIs -> "主手后缀" to HvDictionary.equipment(condition.suffix, "zh")
        is RuleCondition.OffHandCategoryIs -> "副手" to displayWeaponCategory(condition.category)
        is RuleCondition.OffHandPrefixIs -> "副手前缀" to HvDictionary.equipment(condition.prefix, "zh")
        is RuleCondition.OffHandSuffixIs -> "副手后缀" to HvDictionary.equipment(condition.suffix, "zh")
        is RuleCondition.TargetHasEffect -> "怪物状态" to BattleLogTranslator.displayEffectName(condition.effectName, "zh")
        is RuleCondition.TargetHpCompare -> "怪物HP ${condition.op.symbol}" to "${condition.percent}%"
        is RuleCondition.TargetIsElite -> "怪物" to "精英"
        is RuleCondition.PlayerHasEffect -> "自身状态" to BattleLogTranslator.displayEffectName(condition.effectName, "zh")
        is RuleCondition.PlayerVitalCompare -> "自身${displayVitalKind(condition.vital)} ${condition.op.symbol}" to "${condition.percent}%"
        is RuleCondition.PlayerSparkTriggered -> "生命火花" to "已触发"
        is RuleCondition.EnemyCountCompare -> "存活怪数 ${condition.op.symbol}" to "${condition.count}"
        is RuleCondition.SkillReady -> "技能可用" to BattleLogTranslator.displayEffectName(condition.skillQuery, "zh")
        is RuleCondition.AllEnemiesHaveEffect -> {
            val eff = BattleLogTranslator.displayEffectName(condition.effectName, "zh")
            // 取反 = 存在任意一怪没有该状态（不是「所有怪都没有」）
            if (condition.negated) "存在怪物缺少" to eff else "所有怪物都有" to eff
        }
        is RuleCondition.PlayerEffectDurationCompare -> "自身倒计时" to "${BattleLogTranslator.displayEffectName(condition.effectName, "zh")} ${condition.op.symbol} ${condition.turns}T"
        is RuleCondition.TargetEffectDurationCompare -> "怪物倒计时" to "${BattleLogTranslator.displayEffectName(condition.effectName, "zh")} ${condition.op.symbol} ${condition.turns}T"
        is RuleCondition.PlayerSpiritActive -> "灵动架势" to "已开启"
        is RuleCondition.RoundCompare -> "当前轮次 ${condition.op.symbol}" to "第${condition.round}轮"
        is RuleCondition.TargetNameMatches -> "怪物名称" to condition.nameQuery
        is RuleCondition.BattleTypeIs -> {
            val label = BattleType.fromQuery(condition.battleType)?.zhLabel ?: condition.battleType
            "战局类型" to label
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isPicked) 2.5.dp else if (isSwapTarget) 1.5.dp else 1.dp,
            color = when {
                isPicked -> Color(0xFFFFF176)
                isSwapTarget -> Color.White
                else -> Color.White.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier.clickable {
            if (RuleDragTracker.shouldSuppressClick()) return@clickable
            if (isSwapTarget) onTapForSwap()
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(prefixLabel, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (condition.negated) Color(0xFFD32F2F) else Color.Black.copy(alpha = 0.25f),
                modifier = Modifier.clickable(onClick = onToggleNegation),
            ) {
                Text(
                    text = if (condition.negated) "否" else "是",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            if (!iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = fullHvUrl(iconUrl),
                    contentDescription = valueLabel,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
            Text(
                text = valueLabel,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.2f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}

/** Scratch 风格动作堆叠积木（技能=蓝、道具=紫、基础动作=绿、弹窗=红；支持长按互换）。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ActionStackBlock(
    action: RuleAction,
    isPicked: Boolean,
    isSwapTarget: Boolean,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    onLongPress: () -> Unit,
    onTapForSwap: () -> Unit,
) {
    val (bgColor, borderColor, headerLabel) = when (action) {
        is RuleAction.CastSkill -> Triple(ActionSkillColor, ActionSkillBorder, "释放技能")
        is RuleAction.CastSequence -> Triple(ActionSkillColor, ActionSkillBorder, "顺序使用")
        is RuleAction.UseItem -> Triple(ActionItemColor, ActionItemBorder, "使用道具")
        is RuleAction.BasicAction -> Triple(ActionBasicColor, ActionBasicBorder, "基础动作")
        is RuleAction.GuiAlert -> Triple(ActionAlertColor, ActionAlertBorder, "弹窗提醒")
        is RuleAction.GuiToast -> Triple(ActionAlertColor, ActionAlertBorder, "轻提示")
        is RuleAction.PauseHoldAttack -> Triple(ActionAlertColor, ActionAlertBorder, "暂停长按连击")
        is RuleAction.PlaySound -> Triple(ActionAlertColor, ActionAlertBorder, "提示音")
        is RuleAction.Vibrate -> Triple(ActionAlertColor, ActionAlertBorder, "振动")
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isPicked) 2.5.dp else if (isSwapTarget) 1.5.dp else 1.dp,
            color = when {
                isPicked -> Color(0xFFFFF176)
                isSwapTarget -> Color.White
                else -> borderColor
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (RuleDragTracker.shouldSuppressClick()) return@clickable
                if (isSwapTarget) onTapForSwap() else onEdit()
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val targetTag = when (action) {
                    is RuleAction.CastSkill -> formatTargetFilter(action.targetFilter)
                    is RuleAction.CastSequence -> formatTargetFilter(action.targetFilter)
                    else -> ""
                }
                Text(
                    text = if (targetTag.isNotBlank()) "那么 · $headerLabel $targetTag" else "那么 · $headerLabel",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                when (action) {
                    is RuleAction.CastSkill -> {
                        val icon = resolveSkillIconUrl(action.skillQuery, skillCatalog, language)
                        SkillPillOnBlock(
                            label = BattleLogTranslator.displayEffectName(action.skillQuery, language),
                            iconUrl = icon,
                        )
                    }
                    is RuleAction.CastSequence -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            action.skillQueries.forEachIndexed { idx, q ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val canonicalItem = BattleMacroEngine.canonicalizeItemQuery(q)
                                    val isKnownItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                                        it.nameEn.equals(canonicalItem, ignoreCase = true)
                                    } || canonicalItem in listOf("Energy Drink", "Caffeinated Candy", "Scroll of the Avatar")
                                    SkillPillOnBlock(
                                        label = if (isKnownItem) {
                                            HvDictionary.item(canonicalItem, language)
                                        } else {
                                            BattleLogTranslator.displayEffectName(q, language)
                                        },
                                        iconUrl = if (isKnownItem) null else resolveSkillIconUrl(q, skillCatalog, language),
                                        itemName = canonicalItem.takeIf { isKnownItem },
                                    )
                                    if (idx < action.skillQueries.lastIndex) {
                                        Text("→", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    is RuleAction.UseItem -> {
                        val slotText = action.slotKey?.takeIf { it.isNotBlank() }?.let {
                            "[槽位 ${EquippedBattleItemsCache.formatSlotLabel(it)}] "
                        }.orEmpty()
                        val canonicalItem = BattleMacroEngine.canonicalizeItemQuery(action.itemQuery)
                        SkillPillOnBlock(
                            label = "$slotText${HvDictionary.item(canonicalItem, language)}",
                            iconUrl = null,
                            itemName = canonicalItem,
                        )
                    }
                    is RuleAction.BasicAction -> {
                        val modeZh = when (action.mode.lowercase()) {
                            "attack" -> "普通攻击 / 法杖敲击"
                            "spirit" -> "灵动架势"
                            "defend" -> "防御"
                            "focus" -> "专注"
                            else -> action.mode
                        }
                        Text(modeZh, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    is RuleAction.GuiAlert -> {
                        Text(
                            text = "【${action.title}】${action.message}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.GuiToast -> {
                        Text(action.message, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    is RuleAction.PauseHoldAttack -> {
                        Text(
                            text = action.message.ifBlank { "触发后立即中止长按连击模式" },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.PlaySound -> {
                        Text(
                            text = "🔊 ${RuleAlertSound.fromName(action.sound).labelZh} · 音量 ${action.volumePercent}%",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.Vibrate -> {
                        Text(
                            text = "📳 振动 ${action.durationMs}ms · 强度 ${action.amplitude}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(26.dp),
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SkillPillOnBlock(label: String, iconUrl: String?, itemName: String? = null) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.22f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (itemName != null) {
                com.hentaiverse.app.core.ui.components.HvItemIcon(itemName, Modifier.size(18.dp))
            } else if (!iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = fullHvUrl(iconUrl),
                    contentDescription = label,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 规则列表页的紧凑积木缩略预览（让列表页与积木编辑器视觉风格完全统一）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleBlockMiniPreview(
    rule: BattleRule,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    depth: Int = 0,
) {
    val (blockColor, _) = ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 6.dp, bottomStart = 0.dp),
            color = blockColor.copy(alpha = 0.92f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (depth == 0) "如果" else "子如果",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (rule.conditions.isEmpty()) {
                    Text("始终满足", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
                } else {
                    rule.conditions.forEachIndexed { idx, c ->
                        if (idx > 0) {
                            Text(
                                text = if (rule.logic == ConditionLogic.ALL) "且" else "或",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                        ) {
                            val icon = when (c) {
                                is RuleCondition.TargetHasEffect -> resolveEffectIconUrl(c.effectName)
                                is RuleCondition.PlayerHasEffect -> resolveEffectIconUrl(c.effectName)
                                else -> null
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (!icon.isNullOrBlank()) {
                                    AsyncImage(
                                        model = fullHvUrl(icon),
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp).clip(RoundedCornerShape(2.dp)),
                                    )
                                }
                                Text(
                                    text = formatCondition(c),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(blockColor.copy(alpha = 0.92f)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(blockColor.copy(alpha = 0.06f))
                    .padding(start = 6.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rule.childRules.forEach { child ->
                    RuleBlockMiniPreview(
                        rule = child,
                        skillCatalog = skillCatalog,
                        language = language,
                        depth = depth + 1,
                    )
                }
                rule.effectiveActions.forEachIndexed { actionIdx, act ->
                    val actBg = when (act) {
                        is RuleAction.CastSkill, is RuleAction.CastSequence -> ActionSkillColor
                        is RuleAction.UseItem -> ActionItemColor
                        is RuleAction.BasicAction -> ActionBasicColor
                        is RuleAction.GuiAlert, is RuleAction.GuiToast, is RuleAction.PauseHoldAttack -> ActionAlertColor
                        is RuleAction.PlaySound, is RuleAction.Vibrate -> ActionAlertColor
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = actBg.copy(alpha = 0.92f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            // 多动作时标注序号，明确执行顺序
                            text = if (rule.effectiveActions.size > 1) {
                                "${actionIdx + 1}. ${formatAction(act)}"
                            } else {
                                "那么 ${formatAction(act)}"
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 4.dp))
                .background(blockColor.copy(alpha = 0.92f)),
        )
    }
}

// ── 底部积木箱：条件积木 ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ConditionToolboxSheet(
    onDismiss: () -> Unit,
    onAddCondition: (RuleCondition) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // 合并后的九大条件分类（底层仍产出完全兼容的 RuleCondition 序列化对象）：
    // 0=装备条件(主/副手 × 种类/前缀/后缀), 1=状态效果(怪物/自身/所有怪 × 拥有/剩余回合),
    // 2=自身资源, 3=怪物血量, 4=存活怪数, 5=灵动架势, 6=当前轮次, 7=怪物名称, 8=战局类型
    val condCategories = listOf("装备条件", "状态效果", "自身资源", "怪物血量", "存活怪数", "灵动架势", "当前轮次", "怪物名称", "战局类型")
    var categoryIdx by remember { mutableIntStateOf(0) }
    var equipHand by remember { mutableIntStateOf(0) } // 0=主手, 1=副手
    var equipAttr by remember { mutableIntStateOf(0) } // 0=种类, 1=前缀, 2=后缀
    var effectTarget by remember { mutableIntStateOf(0) } // 0=选中怪物, 1=自身, 2=所有存活怪物
    var effectMode by remember { mutableIntStateOf(0) } // 0=拥有状态, 1=剩余回合
    var condNegated by remember { mutableStateOf(false) }
    var condValue by remember { mutableStateOf("法杖") }
    var durationOp by remember { mutableStateOf(CompareOp.LTE) }
    var durationTurns by remember { mutableStateOf("3") }
    var vitalKind by remember { mutableStateOf(VitalKind.HP) }
    var vitalOp by remember { mutableStateOf(CompareOp.LT) }
    var targetHpOp by remember { mutableStateOf(CompareOp.LT) }
    var enemyCountOp by remember { mutableStateOf(CompareOp.GTE) }
    var roundOp by remember { mutableStateOf(CompareOp.GTE) }

    fun defaultValueForCurrent(): String = when (categoryIdx) {
        0 -> when {
            equipHand == 0 && equipAttr == 0 -> "法杖"
            equipHand == 0 && equipAttr == 1 -> "疾风"
            equipHand == 0 && equipAttr == 2 -> "毁灭"
            equipHand == 1 && equipAttr == 0 -> "盾牌"
            equipHand == 1 && equipAttr == 1 -> "盾化"
            else -> "屠戮"
        }
        1 -> when {
            effectTarget == 1 && effectMode == 0 -> "生命火花"
            effectTarget == 1 && effectMode == 1 -> "细胞活化"
            else -> "陷危"
        }
        2 -> "30"
        3 -> "50"
        4 -> "2"
        5 -> ""
        6 -> "10"
        7 -> "Yggdrasil"
        else -> "遭遇战"
    }

    val prefixPresets = remember {
        val core = listOf("疾风", "灼热", "极寒", "闪电", "神圣", "恶魔", "虚空", "魔光", "神秘", "充能", "盾化", "残暴")
        val extra = EquipmentDictZh.prefixes.values.distinct().filterNot { it in core }.take(18)
        core + extra
    }
    val suffixPresets = remember {
        val core = listOf("毁灭", "专注", "屠戮", "猫头鹰", "狐狸", "元素使", "芬里尔", "弗雷", "雷神", "魔导", "格挡", "屏障")
        val extra = EquipmentDictZh.suffixes.values.distinct().filterNot { it in core }.take(18)
        core + extra
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("积木箱 · 条件积木", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            // 顶层 5 大分类
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                condCategories.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = categoryIdx == idx,
                        onClick = {
                            categoryIdx = idx
                            condValue = defaultValueForCurrent()
                            if (idx == 1 && effectTarget == 2) condNegated = true
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // 子维度切换：装备条件（主/副手 + 种类/前缀/后缀）
            if (categoryIdx == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("部位", style = MaterialTheme.typography.labelSmall)
                    listOf("主手", "副手").forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = equipHand == i,
                            onClick = {
                                equipHand = i
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("属性", style = MaterialTheme.typography.labelSmall)
                    listOf("种类", "前缀", "后缀").forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = equipAttr == i,
                            onClick = {
                                equipAttr = i
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 子维度切换：状态效果（怪物/自身/所有怪 + 拥有/剩余回合）
            if (categoryIdx == 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("选中怪物", "自身", "所有存活怪").forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = effectTarget == i,
                            onClick = {
                                effectTarget = i
                                if (i == 2) {
                                    effectMode = 0
                                    condNegated = true
                                }
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    if (effectTarget != 2) {
                        listOf("拥有状态", "剩余回合").forEachIndexed { i, lbl ->
                            FilterChip(
                                selected = effectMode == i,
                                onClick = {
                                    effectMode = i
                                    condValue = defaultValueForCurrent()
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            // 带官方图标的状态选单或品类快捷选单
            when {
                categoryIdx == 1 && effectTarget != 1 ->
                    EffectPresetStrip(options = DEBUFF_PRESETS, selectedLabel = condValue, onPick = { condValue = it })
                categoryIdx == 1 && effectTarget == 1 ->
                    EffectPresetStrip(options = BUFF_PRESETS, selectedLabel = condValue, onPick = { condValue = it })
                else -> {
                    val quickOptions = when (categoryIdx) {
                        0 -> when {
                            equipHand == 0 && equipAttr == 0 -> listOf(
                                "法杖", "单手武器", "双手武器",
                                "斧", "棍", "西洋剑", "短剑", "胁差", "匕首",
                                "长剑", "太刀", "刺剑", "战锤", "镰刀", "战斧", "长戟",
                            )
                            equipHand == 1 && equipAttr == 0 -> listOf(
                                "盾牌", "单手武器", "空手/无",
                                "小圆盾", "鸢盾", "力场盾",
                                "斧", "棍", "西洋剑", "短剑", "胁差", "匕首",
                            )
                            equipAttr == 1 -> prefixPresets
                            else -> suffixPresets
                        }
                        2, 3 -> listOf("20", "30", "40", "50", "70")
                        4 -> listOf("1", "2", "3", "4", "5")
                        5 -> emptyList()
                        6 -> listOf("1", "5", "10", "15", "20")
                        7 -> listOf("Yggdrasil", "Konata", "Ryouko")
                        else -> BattleType.SELECTABLE.map { it.zhLabel }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        quickOptions.forEach { opt ->
                            FilterChip(
                                selected = condValue.equals(opt, ignoreCase = true),
                                onClick = { condValue = opt },
                                label = { Text(opt, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            if (categoryIdx == 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("资源", style = MaterialTheme.typography.labelSmall)
                    listOf(
                        VitalKind.HP to "生命",
                        VitalKind.MP to "魔力",
                        VitalKind.SP to "灵力",
                        VitalKind.OVERCHARGE to "斗气",
                    ).forEach { (kind, label) ->
                        FilterChip(
                            selected = vitalKind == kind,
                            onClick = { vitalKind = kind },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
            if (categoryIdx == 2 || categoryIdx == 3 || categoryIdx == 4 || categoryIdx == 6) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("比较", style = MaterialTheme.typography.labelSmall)
                    val currentOp = when (categoryIdx) {
                        2 -> vitalOp
                        3 -> targetHpOp
                        4 -> enemyCountOp
                        else -> roundOp
                    }
                    listOf(CompareOp.LT, CompareOp.LTE, CompareOp.GT, CompareOp.GTE, CompareOp.EQ).forEach { op ->
                        FilterChip(
                            selected = currentOp == op,
                            onClick = {
                                when (categoryIdx) {
                                    2 -> vitalOp = op
                                    3 -> targetHpOp = op
                                    4 -> enemyCountOp = op
                                    else -> roundOp = op
                                }
                            },
                            label = { Text(op.symbol, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            if (categoryIdx == 1 && effectTarget != 2 && effectMode == 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("剩余回合", style = MaterialTheme.typography.labelSmall)
                    listOf(CompareOp.LTE, CompareOp.EQ, CompareOp.LT, CompareOp.GTE).forEach { op ->
                        FilterChip(
                            selected = durationOp == op,
                            onClick = { durationOp = op },
                            label = { Text(op.symbol, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    OutlinedTextField(
                        value = durationTurns,
                        onValueChange = { durationTurns = it.filter { ch -> ch.isDigit() } },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = condNegated,
                    onClick = { condNegated = !condNegated },
                    label = {
                        Text(
                            if (categoryIdx == 5) {
                                if (condNegated) "未开启灵动架势" else "已开启灵动架势"
                            } else {
                                if (condNegated) "否（取反）" else "是"
                            },
                        )
                    },
                )
                if (categoryIdx != 5) {
                    OutlinedTextField(
                        value = condValue,
                        onValueChange = { condValue = it },
                        placeholder = { Text("点选上方预设或输入自定义字符") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Button(
                onClick = {
                    val v = condValue.trim()
                    if (categoryIdx != 5 && v.isEmpty()) return@Button
                    val cond = when (categoryIdx) {
                        0 -> when {
                            equipHand == 0 && equipAttr == 0 -> RuleCondition.WeaponCategoryIs(v, condNegated)
                            equipHand == 0 && equipAttr == 1 -> RuleCondition.WeaponPrefixIs(v, condNegated)
                            equipHand == 0 && equipAttr == 2 -> RuleCondition.WeaponSuffixIs(v, condNegated)
                            equipHand == 1 && equipAttr == 0 -> RuleCondition.OffHandCategoryIs(v, condNegated)
                            equipHand == 1 && equipAttr == 1 -> RuleCondition.OffHandPrefixIs(v, condNegated)
                            else -> RuleCondition.OffHandSuffixIs(v, condNegated)
                        }
                        1 -> when {
                            effectTarget == 2 -> RuleCondition.AllEnemiesHaveEffect(v, condNegated)
                            effectTarget == 1 && effectMode == 0 -> RuleCondition.PlayerHasEffect(v, condNegated)
                            effectTarget == 1 && effectMode == 1 -> RuleCondition.PlayerEffectDurationCompare(v, durationOp, durationTurns.toIntOrNull() ?: 3, condNegated)
                            effectMode == 0 -> RuleCondition.TargetHasEffect(v, condNegated)
                            else -> RuleCondition.TargetEffectDurationCompare(v, durationOp, durationTurns.toIntOrNull() ?: 3, condNegated)
                        }
                        2 -> RuleCondition.PlayerVitalCompare(vitalKind, vitalOp, v.toIntOrNull() ?: 30, condNegated)
                        3 -> RuleCondition.TargetHpCompare(targetHpOp, v.toIntOrNull() ?: 50, condNegated)
                        4 -> RuleCondition.EnemyCountCompare(enemyCountOp, v.toIntOrNull() ?: 2, condNegated)
                        5 -> RuleCondition.PlayerSpiritActive(condNegated)
                        6 -> RuleCondition.RoundCompare(roundOp, v.toIntOrNull() ?: 10, condNegated)
                        7 -> RuleCondition.TargetNameMatches(v, condNegated)
                        else -> RuleCondition.BattleTypeIs(v, condNegated)
                    }
                    onAddCondition(cond)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("拼接条件积木", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

// ── 底部积木箱：动作积木 ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActionToolboxSheet(
    existingAction: RuleAction?,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onDismiss: () -> Unit,
    onConfirmAction: (RuleAction) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val actionTypes = listOf("顺序使用", "释放技能", "基础动作", "弹窗提醒", "暂停长按", "提示音", "振动")
    var actionTypeIdx by remember(existingAction) {
        mutableIntStateOf(
            when (existingAction) {
                is RuleAction.CastSequence, is RuleAction.UseItem -> 0
                is RuleAction.CastSkill -> 1
                is RuleAction.BasicAction -> 2
                is RuleAction.GuiAlert, is RuleAction.GuiToast -> 3
                is RuleAction.PauseHoldAttack -> 4
                is RuleAction.PlaySound -> 5
                is RuleAction.Vibrate -> 6
                null -> 0
            }
        )
    }

    // 提示音 / 振动 的参数
    var soundTypeIdx by remember(existingAction) {
        mutableIntStateOf(RuleAlertSound.fromName((existingAction as? RuleAction.PlaySound)?.sound).ordinal)
    }
    var soundVolume by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.PlaySound)?.volumePercent ?: 80)
    }
    var vibrateDuration by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.Vibrate)?.durationMs ?: 300)
    }
    var vibrateAmplitude by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.Vibrate)?.amplitude ?: 180)
    }
    var actionParam by remember(existingAction) {
        mutableStateOf(
            when (existingAction) {
                is RuleAction.CastSequence -> existingAction.skillQueries.joinToString(", ")
                is RuleAction.CastSkill -> existingAction.skillQuery
                is RuleAction.UseItem -> existingAction.itemQuery
                is RuleAction.BasicAction -> existingAction.mode
                is RuleAction.GuiAlert -> existingAction.message
                is RuleAction.GuiToast -> existingAction.message
                is RuleAction.PauseHoldAttack -> existingAction.message
                is RuleAction.PlaySound -> RuleAlertSound.fromName(existingAction.sound).labelZh
                is RuleAction.Vibrate -> "${existingAction.durationMs}ms"
                null -> ""
            }
        )
    }
    val initialFilter = when (existingAction) {
        is RuleAction.CastSkill -> existingAction.targetFilter
        is RuleAction.CastSequence -> existingAction.targetFilter
        else -> null
    }
    // 0=默认(当前点击怪), 1=缺少指定状态, 2=拥有指定状态, 3=血量最低, 4=血量最高, 5=精英怪
    var targetFilterMode by remember(existingAction) {
        mutableIntStateOf(
            when (initialFilter) {
                null -> 0
                is RuleTargetFilter.ByEffect -> if (initialFilter.negated) 1 else 2
                RuleTargetFilter.LowestHp -> 3
                RuleTargetFilter.HighestHp -> 4
                RuleTargetFilter.Elite -> 5
            }
        )
    }
    var targetFilterEffect by remember(existingAction) {
        mutableStateOf((initialFilter as? RuleTargetFilter.ByEffect)?.effectName ?: "陷危")
    }
    var selectedItemSlotKey by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.UseItem)?.slotKey)
    }
    var alertTitle by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.GuiAlert)?.title ?: "战斗提醒")
    }
    var alertSeverity by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.GuiAlert)?.severity ?: GuiAlertSeverity.WARNING)
    }
    var seqSourceTab by remember(existingAction) {
        mutableIntStateOf(if (existingAction is RuleAction.UseItem) 1 else 0) // 0 = 技能, 1 = 物品
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("积木箱 · 动作积木", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            // 归组展示：顶层「技能/物品」「基础动作」「提醒与控制」，避免 7 个平铺按钮过于零散
            val actionGroup = when (actionTypeIdx) {
                0, 1 -> 0
                2 -> 1
                else -> 2
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("技能 / 物品", "基础动作", "提醒与控制").forEachIndexed { gIdx, gLabel ->
                    FilterChip(
                        selected = actionGroup == gIdx,
                        onClick = {
                            actionTypeIdx = when (gIdx) {
                                0 -> 0
                                1 -> 2
                                else -> if (actionTypeIdx in 3..6) actionTypeIdx else 3
                            }
                            selectedItemSlotKey = null
                            actionParam = when (actionTypeIdx) {
                                0 -> ""
                                2 -> "attack"
                                3 -> "血量过低，请及时回复！"
                                else -> "效果即将到期，已暂停长按连击"
                            }
                        },
                        label = { Text(gLabel, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            if (actionGroup == 2) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(3 to "弹窗提醒", 4 to "暂停长按", 5 to "提示音", 6 to "振动").forEach { (idx, label) ->
                        FilterChip(
                            selected = actionTypeIdx == idx,
                            onClick = {
                                actionTypeIdx = idx
                                actionParam = when (idx) {
                                    3 -> "血量过低，请及时回复！"
                                    else -> "效果即将到期，已暂停长按连击"
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            if (actionTypeIdx == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = seqSourceTab == 0,
                        onClick = { seqSourceTab = 0 },
                        label = { Text("追加技能", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = seqSourceTab == 1,
                        onClick = { seqSourceTab = 1 },
                        label = { Text("追加物品", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            if ((actionTypeIdx == 0 && seqSourceTab == 0) || actionTypeIdx == 1) {
                SkillCatalogStrip(
                    skills = skillCatalog,
                    language = language,
                    onPick = { picked ->
                        if (actionTypeIdx == 0) {
                            val cur = actionParam.trim()
                            actionParam = if (cur.isEmpty()) picked else "$cur, $picked"
                            selectedItemSlotKey = null
                        } else {
                            actionParam = picked
                        }
                    },
                )
            }

            if (actionTypeIdx == 0 && seqSourceTab == 1) {
                var itemCategoryFilter by remember(carriedItems.isNotEmpty()) {
                    mutableStateOf(if (carriedItems.isNotEmpty()) "已携带" else "全部")
                }
                val categories = remember(carriedItems.isNotEmpty()) {
                    if (carriedItems.isNotEmpty()) listOf("已携带", "全部", "回复品", "魔药", "卷轴")
                    else listOf("全部", "回复品", "魔药", "卷轴")
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = itemCategoryFilter == cat,
                            onClick = { itemCategoryFilter = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (itemCategoryFilter == "已携带") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        carriedItems.forEach { ci ->
                            val disp = HvDictionary.item(ci.itemName, language)
                            FilterChip(
                                selected = selectedItemSlotKey.equals(ci.slotKey, ignoreCase = true) ||
                                    actionParam.equals(ci.itemName, ignoreCase = true),
                                onClick = {
                                    val cur = actionParam.trim()
                                    if (cur.isEmpty()) {
                                        actionParam = ci.itemName
                                        selectedItemSlotKey = ci.slotKey
                                    } else {
                                        actionParam = "$cur, ${ci.itemName}"
                                        selectedItemSlotKey = null
                                    }
                                },
                                label = { com.hentaiverse.app.core.ui.components.HvItemLabel(ci.itemName, "[${ci.slotLabel}] $disp", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                } else {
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
                                selected = actionParam.equals(entry.nameEn, ignoreCase = true) ||
                                    actionParam.equals(disp, ignoreCase = true),
                                onClick = {
                                    val cur = actionParam.trim()
                                    if (cur.isEmpty()) {
                                        actionParam = entry.nameEn
                                        selectedItemSlotKey = carried?.slotKey
                                    } else {
                                        actionParam = "$cur, ${entry.nameEn}"
                                        selectedItemSlotKey = null
                                    }
                                },
                                label = { com.hentaiverse.app.core.ui.components.HvItemLabel(entry.nameEn, chipLabel, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
                if (!selectedItemSlotKey.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "已绑定槽位：[${EquippedBattleItemsCache.formatSlotLabel(selectedItemSlotKey!!)}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { selectedItemSlotKey = null },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text("改为仅按物品名匹配", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (actionTypeIdx == 5) {
                // 提示音：选音色 + 音量
                Text(
                    "提示音：",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RuleAlertSound.entries.forEach { s ->
                        FilterChip(
                            selected = soundTypeIdx == s.ordinal,
                            onClick = { soundTypeIdx = s.ordinal },
                            label = { Text(s.labelZh) },
                        )
                    }
                }
                OutlinedTextField(
                    value = soundVolume.toString(),
                    onValueChange = { raw ->
                        soundVolume = raw.filter { it.isDigit() }.take(3).toIntOrNull()?.coerceIn(0, 100) ?: 0
                    },
                    label = { Text("音量（0-100）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (actionTypeIdx == 6) {
                // 振动：时长 + 强度
                OutlinedTextField(
                    value = vibrateDuration.toString(),
                    onValueChange = { raw ->
                        vibrateDuration = raw.filter { it.isDigit() }.take(4).toIntOrNull()
                            ?.coerceIn(20, 5000) ?: 100
                    },
                    label = { Text("振动时长（毫秒，20-5000）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vibrateAmplitude.toString(),
                    onValueChange = { raw ->
                        vibrateAmplitude = raw.filter { it.isDigit() }.take(3).toIntOrNull()
                            ?.coerceIn(1, 255) ?: 100
                    },
                    label = { Text("振动强度（1-255）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (actionTypeIdx == 2) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "attack" to "普通攻击",
                        "spirit" to "灵动架势",
                        "defend" to "防御",
                        "focus" to "专注",
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = actionParam.equals(mode, ignoreCase = true),
                            onClick = { actionParam = mode },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (actionTypeIdx == 3) {
                OutlinedTextField(
                    value = alertTitle,
                    onValueChange = { alertTitle = it },
                    label = { Text("弹窗标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        GuiAlertSeverity.INFO to "普通",
                        GuiAlertSeverity.WARNING to "警告",
                        GuiAlertSeverity.CRITICAL to "严重",
                    ).forEach { (sev, label) ->
                        FilterChip(
                            selected = alertSeverity == sev,
                            onClick = { alertSeverity = sev },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (actionTypeIdx == 0 || actionTypeIdx == 1) {
                Text(
                    text = "目标怪物（可选，不选则作用于当前点击/长按的怪物）：",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        0 to "当前怪",
                        1 to "无指定状态",
                        2 to "有指定状态",
                        3 to "血量最低",
                        4 to "血量最高",
                        5 to "精英怪",
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = targetFilterMode == mode,
                            onClick = { targetFilterMode = mode },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (targetFilterMode == 1 || targetFilterMode == 2) {
                    EffectPresetStrip(
                        options = DEBUFF_PRESETS,
                        selectedLabel = targetFilterEffect,
                        onPick = { targetFilterEffect = it },
                    )
                    OutlinedTextField(
                        value = targetFilterEffect,
                        onValueChange = { targetFilterEffect = it },
                        label = { Text(if (targetFilterMode == 1) "选择缺少该状态的怪物" else "选择拥有该状态的怪物") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (actionTypeIdx != 2 && actionTypeIdx != 5 && actionTypeIdx != 6) {
                OutlinedTextField(
                    value = actionParam,
                    onValueChange = { newVal ->
                        actionParam = newVal
                        if (actionTypeIdx == 0) {
                            val curSlot = selectedItemSlotKey
                            if (curSlot != null) {
                                val bound = carriedItems.firstOrNull { it.slotKey == curSlot }
                                val boundDisp = bound?.let { HvDictionary.item(it.itemName, language) }
                                if (bound != null && !newVal.equals(boundDisp, ignoreCase = true) && !newVal.equals(bound.itemName, ignoreCase = true)) {
                                    selectedItemSlotKey = null
                                }
                            }
                        }
                    },
                    label = {
                        Text(
                            when (actionTypeIdx) {
                                0 -> "使用顺序（可单选物品或混排技能与物品，逗号分隔）"
                                1 -> "技能名（点选上方图标或输入自定义字符）"
                                3 -> "弹窗提醒内容"
                                else -> "暂停提示文案（可选）"
                            }
                        )
                    },
                    singleLine = actionTypeIdx != 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = {
                    val resolvedFilter: RuleTargetFilter? = when (targetFilterMode) {
                        1 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = true) }
                        2 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = false) }
                        3 -> RuleTargetFilter.LowestHp
                        4 -> RuleTargetFilter.HighestHp
                        5 -> RuleTargetFilter.Elite
                        else -> null
                    }
                    val built = when (actionTypeIdx) {
                        0 -> {
                            val list = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                            if (list.isEmpty()) return@Button
                            if (list.size == 1 && !selectedItemSlotKey.isNullOrBlank()) {
                                RuleAction.UseItem(list.first(), selectedItemSlotKey)
                            } else if (list.size == 1 && seqSourceTab == 0) {
                                RuleAction.CastSkill(list.first(), targetFilter = resolvedFilter)
                            } else {
                                RuleAction.CastSequence(list, targetFilter = resolvedFilter)
                            }
                        }
                        1 -> {
                            val q = actionParam.trim()
                            if (q.isEmpty()) return@Button
                            RuleAction.CastSkill(q, targetFilter = resolvedFilter)
                        }
                        2 -> RuleAction.BasicAction(actionParam.trim().ifBlank { "attack" })
                        3 -> RuleAction.GuiAlert(
                            title = alertTitle.ifBlank { "战斗提醒" },
                            message = actionParam.ifBlank { "触发提醒条件" },
                            severity = alertSeverity,
                        )
                        5 -> RuleAction.PlaySound(
                            sound = RuleAlertSound.entries[soundTypeIdx.coerceIn(0, RuleAlertSound.entries.lastIndex)].name,
                            volumePercent = soundVolume.coerceIn(0, 100),
                        )
                        6 -> RuleAction.Vibrate(
                            durationMs = vibrateDuration.coerceIn(20, 5000),
                            amplitude = vibrateAmplitude.coerceIn(1, 255),
                        )
                        else -> RuleAction.PauseHoldAttack(actionParam.trim())
                    }
                    onConfirmAction(built)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("拼接动作积木", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun negateCondition(c: RuleCondition): RuleCondition = when (c) {
    is RuleCondition.WeaponCategoryIs -> c.copy(negated = !c.negated)
    is RuleCondition.WeaponPrefixIs -> c.copy(negated = !c.negated)
    is RuleCondition.WeaponSuffixIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandCategoryIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandPrefixIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandSuffixIs -> c.copy(negated = !c.negated)
    is RuleCondition.TargetHasEffect -> c.copy(negated = !c.negated)
    is RuleCondition.TargetHpCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetIsElite -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerHasEffect -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerVitalCompare -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerSparkTriggered -> c.copy(negated = !c.negated)
    is RuleCondition.EnemyCountCompare -> c.copy(negated = !c.negated)
    is RuleCondition.SkillReady -> c.copy(negated = !c.negated)
    is RuleCondition.AllEnemiesHaveEffect -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerEffectDurationCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetEffectDurationCompare -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerSpiritActive -> c.copy(negated = !c.negated)
    is RuleCondition.RoundCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetNameMatches -> c.copy(negated = !c.negated)
    is RuleCondition.BattleTypeIs -> c.copy(negated = !c.negated)
}

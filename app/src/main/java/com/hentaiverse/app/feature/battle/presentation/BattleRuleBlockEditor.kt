package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.hentaiverse.app.feature.battle.domain.ButtonGestureMode
import com.hentaiverse.app.feature.battle.domain.CompareOp
import com.hentaiverse.app.feature.battle.domain.BattleType
import com.hentaiverse.app.feature.battle.domain.ConditionLogic
import com.hentaiverse.app.feature.battle.domain.GuiAlertSeverity
import com.hentaiverse.app.feature.battle.domain.RuleAction
import com.hentaiverse.app.feature.battle.domain.RuleAlertSound
import com.hentaiverse.app.feature.battle.domain.RuleCondition
import com.hentaiverse.app.feature.battle.domain.RuleTargetFilter
import com.hentaiverse.app.feature.battle.domain.RuleTriggerKind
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
    /** 每次拖放结束且实际发生过位移时递增，通知外层自动退出选中态（即使松手放回原位）。 */
    var draggedEndToken by mutableStateOf(0L)

    @Volatile
    private var suppressClickUntil: Long = 0L

    /** 拖动起点的中心坐标与自身原始区域（固定值，避免块自身位移污染命中测试）。 */
    private var startCenterX: Float = 0f
    private var startCenterY: Float = 0f
    private var startRect: androidx.compose.ui.geometry.Rect? = null
    private var maxDragDistSq: Float = 0f

    fun start(src: RuleDragSource) {
        source = src
        offsetX = 0f
        offsetY = 0f
        targetKey = null
        maxDragDistSq = 0f
        val rect = bounds[ruleDragKey(src)]
        startRect = rect
        if (rect != null) {
            startCenterX = rect.left + rect.width / 2f
            startCenterY = rect.center.y
        }
    }

    private fun isCompatibleTarget(src: RuleDragSource, targetKey: String): Boolean {
        val targetType = targetKey.substringBefore(':')
        return when (src) {
            is RuleDragSource.Node -> targetType == "node"
            is RuleDragSource.Condition -> targetType == "cond" || targetType == "node"
            is RuleDragSource.Action -> targetType == "act" || targetType == "node"
        }
    }

    /** 2D 拖动命中测试：指针仍在自身原位区域内时返回 null（松手放回原位）；否则命中面积最小的兼容目标。 */
    fun drag(deltaX: Float, deltaY: Float): Boolean {
        offsetX += deltaX
        offsetY += deltaY
        val distSq = offsetX * offsetX + offsetY * offsetY
        if (distSq > maxDragDistSq) maxDragDistSq = distSq
        val src = source ?: return false
        val selfKey = ruleDragKey(src)
        val pt = Offset(startCenterX + offsetX, startCenterY + offsetY)
        // 指针仍停留在原位矩形内 -> 放回原位，不触发误交换
        val nextTarget = if (startRect?.contains(pt) == true) {
            null
        } else {
            bounds.entries
                .asSequence()
                .filter { (key, rect) ->
                    key != selfKey && isCompatibleTarget(src, key) && rect.contains(pt)
                }
                .minByOrNull { (_, rect) -> rect.width * rect.height }
                ?.key
        }
        val changed = nextTarget != targetKey && nextTarget != null
        targetKey = nextTarget
        return changed
    }

    fun end() {
        val src = source
        val target = targetKey
        val wasDragged = maxDragDistSq > 256f // 实际拖动超过 16px
        if (src != null && target != null && target != ruleDragKey(src)) {
            dropRequest = RuleDropRequest(src, target)
        }
        if (wasDragged) {
            draggedEndToken += 1L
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
        startRect = null
        maxDragDistSq = 0f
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

/** 若 idA 与 idB 是同一父节点下的兄弟子规则，则执行插入式重排（移除 idA 并插到 idB 位置，其余顺延）。 */
private fun reorderSiblingNodes(node: BattleRule, idA: String, idB: String): BattleRule? {
    val idxA = node.childRules.indexOfFirst { it.id == idA }
    val idxB = node.childRules.indexOfFirst { it.id == idB }
    if (idxA >= 0 && idxB >= 0 && idxA != idxB) {
        val list = node.childRules.toMutableList()
        val moved = list.removeAt(idxA)
        list.add(idxB.coerceIn(0, list.size), moved)
        return node.copy(childRules = list)
    }
    for (i in node.childRules.indices) {
        val updatedChild = reorderSiblingNodes(node.childRules[i], idA, idB)
        if (updatedChild != null) {
            val nextChildren = node.childRules.toMutableList()
            nextChildren[i] = updatedChild
            return node.copy(childRules = nextChildren)
        }
    }
    return null
}

/** 调整两个层级节点顺序：同父节点下走插入式重排（其余顺延）；跨层级或父子关系则互换。 */
private fun swapRuleNodes(root: BattleRule, idA: String, idB: String): BattleRule {
    if (idA == idB) return root
    reorderSiblingNodes(root, idA, idB)?.let { return it }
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

/** 调整两个触发器位置：同节点内走插入式重排（其余顺延）；跨层级则互换。 */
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
            val moved = list.removeAt(idxA)
            list.add(idxB.coerceIn(0, list.size), moved)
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

private fun cloneRuleWithFreshIds(rule: BattleRule): BattleRule = rule.copy(
    id = UUID.randomUUID().toString(),
    childRules = rule.childRules.map { cloneRuleWithFreshIds(it) },
)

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
    allRules: List<BattleRule> = emptyList(),
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onBack: () -> Unit,
    onSave: (BattleRule) -> Unit,
    onExtractStandaloneRule: (BattleRule) -> Unit = {},
    onDeleteMergedSourceRule: (String) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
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
    /** 正在编辑的条件下标；null 表示新增条件。 */
    var conditionToolboxEditIndex by remember { mutableStateOf<Int?>(null) }
    var actionToolboxTargetId by remember { mutableStateOf<String?>(null) }

    /** 正在编辑的动作下标；null 表示新增动作。 */
    var actionToolboxEditIndex by remember { mutableStateOf<Int?>(null) }

    /** 待确认的删除请求（删除积木/条件/动作都需要二次确认）。 */
    var pendingDelete by remember { mutableStateOf<PendingRuleDelete?>(null) }

    /** 待拆分成为独立规则的子积木节点。 */
    var pendingExtractNode by remember { mutableStateOf<BattleRule?>(null) }

    /** 目标父节点 ID：打开「塞入 / 合并子积木」弹窗（支持剪贴板粘贴或合并现有规则）。 */
    var mergeTargetParentId by remember { mutableStateOf<String?>(null) }

    var swapSelection by remember { mutableStateOf<RuleSwapSelection?>(null) }
    var undoStack by remember(existingRule?.id) { mutableStateOf<List<BattleRule>>(emptyList()) }
    var redoStack by remember(existingRule?.id) { mutableStateOf<List<BattleRule>>(emptyList()) }
    var recentlyLandedNodeId by remember { mutableStateOf<String?>(null) }

    fun commitRuleChange(next: BattleRule, highlightNodeId: String? = null) {
        if (next == rootRule) return
        undoStack = (undoStack + rootRule).takeLast(30)
        redoStack = emptyList()
        rootRule = next
        if (highlightNodeId != null) {
            recentlyLandedNodeId = highlightNodeId
        }
    }

    fun undo() {
        val prev = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = (redoStack + rootRule).takeLast(30)
        rootRule = prev
        swapSelection = null
    }

    fun redo() {
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = (undoStack + rootRule).takeLast(30)
        rootRule = next
        swapSelection = null
    }

    LaunchedEffect(recentlyLandedNodeId) {
        if (recentlyLandedNodeId != null) {
            kotlinx.coroutines.delay(900L)
            recentlyLandedNodeId = null
        }
    }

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

    // 拖动实际移动后松手（包括放回原位）：自动退出选中态，不卡在“只能交换”状态
    LaunchedEffect(RuleDragTracker.draggedEndToken) {
        if (RuleDragTracker.draggedEndToken > 0L) {
            swapSelection = null
        }
    }

    // 拖动结束：按落点类型把块交换/移动到目标位置，并记录撤销栈 + 高亮落点
    LaunchedEffect(RuleDragTracker.dropRequest) {
        val request = RuleDragTracker.dropRequest ?: return@LaunchedEffect
        RuleDragTracker.dropRequest = null
        val targetNodeId = request.targetKey.split(':').getOrNull(1)
        commitRuleChange(
            next = applyRuleDrop(rootRule, request.source, request.targetKey),
            highlightNodeId = targetNodeId,
        )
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
                    IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销")
                    }
                    IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "重做")
                    }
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
                placeholder = { Text("例如：疾风法杖半自动循环 / 三长效+法师魔药") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 触发方式卡片：点击怪物自动评估 vs 战斗快捷按钮手动触发（合并原快捷宏）
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "触发方式",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        FilterChip(
                            selected = rootRule.triggerKind == RuleTriggerKind.ENEMY_TAP,
                            onClick = { commitRuleChange(rootRule.copy(triggerKind = RuleTriggerKind.ENEMY_TAP)) },
                            label = { Text("点击怪物触发", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON,
                            onClick = { commitRuleChange(rootRule.copy(triggerKind = RuleTriggerKind.CUSTOM_BUTTON)) },
                            label = { Text("战斗快捷按钮", style = MaterialTheme.typography.labelSmall) },
                        )
                    }

                    if (rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON) {
                        OutlinedTextField(
                            value = rootRule.buttonLabel,
                            onValueChange = { rootRule = rootRule.copy(buttonLabel = it) },
                            label = { Text("按钮名称（留空则使用规则名称）") },
                            placeholder = { Text("例如：三长效+法师魔药") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "触发手势",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilterChip(
                                selected = rootRule.buttonGestureMode == ButtonGestureMode.TAP_COUNT,
                                onClick = { commitRuleChange(rootRule.copy(buttonGestureMode = ButtonGestureMode.TAP_COUNT)) },
                                label = { Text("点击 X 次", style = MaterialTheme.typography.labelSmall) },
                            )
                            FilterChip(
                                selected = rootRule.buttonGestureMode == ButtonGestureMode.LONG_PRESS,
                                onClick = { commitRuleChange(rootRule.copy(buttonGestureMode = ButtonGestureMode.LONG_PRESS)) },
                                label = { Text("长按 X 秒", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        if (rootRule.buttonGestureMode == ButtonGestureMode.TAP_COUNT) {
                            var tapText by remember(rootRule.id) { mutableStateOf(rootRule.buttonTapCount.toString()) }
                            OutlinedTextField(
                                value = tapText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(2)
                                    tapText = digits
                                    digits.toIntOrNull()?.coerceIn(1, 20)?.let { parsed ->
                                        rootRule = rootRule.copy(buttonTapCount = parsed)
                                    }
                                },
                                label = { Text("点击次数（1=单击触发，≥2 需 3 秒内连点确认）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            var holdText by remember(rootRule.id) { mutableStateOf(rootRule.buttonHoldSeconds.toString()) }
                            OutlinedTextField(
                                value = holdText,
                                onValueChange = { raw ->
                                    val cleaned = buildString {
                                        var dotSeen = false
                                        raw.forEach { ch ->
                                            if (ch.isDigit()) append(ch)
                                            else if (ch == '.' && !dotSeen) {
                                                dotSeen = true
                                                append(ch)
                                            }
                                        }
                                    }.take(4)
                                    holdText = cleaned
                                    cleaned.toFloatOrNull()?.coerceIn(0.3f, 10f)?.let { parsed ->
                                        rootRule = rootRule.copy(buttonHoldSeconds = parsed)
                                    }
                                },
                                label = { Text("长按时长（秒，支持小数如 0.8 / 1.5 / 3）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = "按钮触发时会依次执行：本节点提醒/振动 → 所有命中的子如果分支 → 本节点剩余战斗动作（非常适合「法杖前缀自动补魔药 + 同时喝三长效饮剂」）。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = "长按拖动可调整位置（拖回原位松手即可取消）；点选后再次点自身或「取消」可放下；右上角支持随时撤销 / 重做。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (RuleDragTracker.source != null) {
                val hasTarget = RuleDragTracker.targetKey != null
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasTarget) Color(0xFF004D40) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (hasTarget) Color(0xFF64FFDA) else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (hasTarget) {
                            "已瞄准目标：松手交换 / 移入位置"
                        } else {
                            "拖动中：松手放回原位（不会改变位置）"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasTarget) Color(0xFF64FFDA) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            } else {
            swapSelection?.let { sel ->
                val bannerText = when (sel) {
                    is RuleSwapSelection.Node -> "已选中层级：点按另一个「如果 / 子如果」顶盖交换；再点自身或「取消」放回原位"
                    is RuleSwapSelection.Condition -> "已选中触发器：点按目标交换/移入；再点自身或「取消」放回原位"
                    is RuleSwapSelection.Action -> "已选中操作：点按目标交换/移入；再点自身或「取消」放回原位"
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
            }

            // 核心积木画布（支持任意多层 C 型积木嵌套 + 长按交换层级/触发器/操作）
            RuleCBlockNode(
                node = rootRule,
                depth = 0,
                isRoot = true,
                canMoveUp = false,
                canMoveDown = false,
                swapSelection = swapSelection,
                recentlyLandedNodeId = recentlyLandedNodeId,
                skillCatalog = skillCatalog,
                language = language,
                onToggleLogic = { nodeId ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            n.copy(logic = if (n.logic == ConditionLogic.ALL) ConditionLogic.ANY else ConditionLogic.ALL)
                        },
                    )
                },
                onToggleRepeatInRound = { nodeId ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            n.copy(repeatInRound = !n.repeatInRound)
                        },
                        highlightNodeId = nodeId,
                    )
                },
                onToggleConditionNegation = { nodeId, condIdx ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            val updated = n.conditions.mapIndexed { idx, c ->
                                if (idx == condIdx) negateCondition(c) else c
                            }
                            n.copy(conditions = updated)
                        },
                    )
                },
                onRemoveCondition = { nodeId, condIdx ->
                    pendingDelete = PendingRuleDelete.Condition(nodeId, condIdx)
                },
                onOpenConditionToolbox = { nodeId, condIdx ->
                    swapSelection = null
                    conditionToolboxTargetId = nodeId
                    conditionToolboxEditIndex = condIdx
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
                    commitRuleChange(
                        updateNodeById(rootRule, parentId) { n ->
                            n.copy(childRules = n.childRules + newChild)
                        },
                        highlightNodeId = newChild.id,
                    )
                },
                onOpenMergeBlock = { parentId ->
                    swapSelection = null
                    mergeTargetParentId = parentId
                },
                onCopyNodeToClipboard = { nodeId ->
                    val node = findNodeById(rootRule, nodeId)
                    if (node != null) {
                        val encoded = com.hentaiverse.app.feature.battle.data.BattleRuleCodec.encodeRule(node)
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("HV Rule Block", encoded))
                        android.widget.Toast.makeText(context, "已复制该积木到剪贴板", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                onRequestExtractNode = { nodeId ->
                    pendingExtractNode = findNodeById(rootRule, nodeId)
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
                    commitRuleChange(moveChildInParent(rootRule, nodeId, delta), highlightNodeId = nodeId)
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
                            if (sel.nodeId != targetNodeId) {
                                commitRuleChange(swapRuleNodes(rootRule, sel.nodeId, targetNodeId), highlightNodeId = targetNodeId)
                            }
                            swapSelection = null
                        }
                        is RuleSwapSelection.Condition -> {
                            if (sel.nodeId != targetNodeId) {
                                commitRuleChange(moveRuleConditionToNode(rootRule, sel.nodeId, sel.index, targetNodeId), highlightNodeId = targetNodeId)
                            }
                            swapSelection = null
                        }
                        is RuleSwapSelection.Action -> {
                            if (sel.nodeId != targetNodeId) {
                                commitRuleChange(swapRuleActions(rootRule, sel.nodeId, targetNodeId), highlightNodeId = targetNodeId)
                            }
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
                        if (sel.nodeId != nodeId || sel.index != condIdx) {
                            commitRuleChange(swapRuleConditions(rootRule, sel.nodeId, sel.index, nodeId, condIdx), highlightNodeId = nodeId)
                        }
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
                        if (sel.nodeId != nodeId) {
                            commitRuleChange(swapRuleActions(rootRule, sel.nodeId, nodeId), highlightNodeId = nodeId)
                        }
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

    // 底部「条件积木箱」（支持点按已有条件积木直接编辑）
    conditionToolboxTargetId?.let { targetId ->
        val targetNode = findNodeById(rootRule, targetId)
        val editingCondIdx = conditionToolboxEditIndex
        ConditionToolboxSheet(
            existingCondition = editingCondIdx?.let { targetNode?.conditions?.getOrNull(it) },
            onDismiss = {
                conditionToolboxTargetId = null
                conditionToolboxEditIndex = null
            },
            onAddCondition = { cond ->
                commitRuleChange(
                    updateNodeById(rootRule, targetId) { n ->
                        val list = n.conditions.toMutableList()
                        val idx = editingCondIdx
                        if (idx != null && idx in list.indices) list[idx] = cond else list += cond
                        n.copy(conditions = list)
                    },
                    highlightNodeId = targetId,
                )
                conditionToolboxTargetId = null
                conditionToolboxEditIndex = null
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
                commitRuleChange(
                    updateNodeById(rootRule, targetId) { n ->
                        val list = n.effectiveActions.toMutableList()
                        val idx = editingIndex
                        if (idx != null && idx in list.indices) list[idx] = act else list += act
                        n.withActions(list)
                    },
                    highlightNodeId = targetId,
                )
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
                                commitRuleChange(removeNodeById(rootRule, request.nodeId))
                            is PendingRuleDelete.Condition ->
                                commitRuleChange(
                                    updateNodeById(rootRule, request.nodeId) { n ->
                                        n.copy(conditions = n.conditions.filterIndexed { i, _ -> i != request.index })
                                    },
                                )
                            is PendingRuleDelete.Action ->
                                commitRuleChange(
                                    updateNodeById(rootRule, request.nodeId) { n ->
                                        n.withActions(n.effectiveActions.filterIndexed { i, _ -> i != request.index })
                                    },
                                )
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

    // 拆分为独立顶层规则弹窗
    pendingExtractNode?.let { node ->
        var newName by remember(node.id) {
            mutableStateOf(node.name.ifBlank { "拆分规则" })
        }
        var removeFromCurrent by remember(node.id) { mutableStateOf(true) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingExtractNode = null },
            title = { Text("拆分为独立规则", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "将该子积木拆出为一条独立的顶层规则（可单独开关或改成快捷按钮）：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("独立规则名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { removeFromCurrent = !removeFromCurrent },
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = removeFromCurrent,
                            onCheckedChange = { removeFromCurrent = it },
                        )
                        Text("拆分后从当前大积木中移出", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val standalone = cloneRuleWithFreshIds(node).copy(
                            name = newName.trim().ifBlank { "拆分规则" },
                            enabled = true,
                        )
                        onExtractStandaloneRule(standalone)
                        if (removeFromCurrent) {
                            commitRuleChange(removeNodeById(rootRule, node.id))
                        }
                        android.widget.Toast.makeText(
                            context,
                            "已拆分为独立规则「${standalone.name}」",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        pendingExtractNode = null
                    },
                ) {
                    Text("确认拆分", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExtractNode = null }) { Text("取消") }
            },
        )
    }

    // 塞入 / 合并子积木弹窗（支持剪贴板粘贴 + 合并现有规则）
    mergeTargetParentId?.let { parentId ->
        val otherRules = remember(allRules, rootRule.id) {
            allRules.filter { it.id != rootRule.id }
        }
        var deleteSourceAfterMerge by remember(parentId) { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { mergeTargetParentId = null },
            title = { Text("塞入 / 合并子积木", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clipText = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            val decoded = com.hentaiverse.app.feature.battle.data.BattleRuleCodec.decodeImportedRules(clipText)
                            decoded.onSuccess { list ->
                                val fresh = list.map { cloneRuleWithFreshIds(it) }
                                commitRuleChange(
                                    updateNodeById(rootRule, parentId) { n ->
                                        n.copy(childRules = n.childRules + fresh)
                                    },
                                    highlightNodeId = fresh.firstOrNull()?.id,
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "已从剪贴板塞入 ${fresh.size} 个子积木",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                                mergeTargetParentId = null
                            }.onFailure {
                                android.widget.Toast.makeText(
                                    context,
                                    "剪贴板里没有有效的规则积木 JSON",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("📋 从剪贴板粘贴子积木", fontWeight = FontWeight.Bold)
                    }

                    if (otherRules.isNotEmpty()) {
                        Text(
                            text = "或从现有规则列表中挑选塞入：",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { deleteSourceAfterMerge = !deleteSourceAfterMerge },
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = deleteSourceAfterMerge,
                                onCheckedChange = { deleteSourceAfterMerge = it },
                            )
                            Text("塞入后删除原顶层规则（移动合并）", style = MaterialTheme.typography.bodySmall)
                        }
                        otherRules.forEach { src ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val nested = cloneRuleWithFreshIds(src)
                                        commitRuleChange(
                                            updateNodeById(rootRule, parentId) { n ->
                                                n.copy(childRules = n.childRules + nested)
                                            },
                                            highlightNodeId = nested.id,
                                        )
                                        if (deleteSourceAfterMerge) {
                                            onDeleteMergedSourceRule(src.id)
                                        }
                                        android.widget.Toast.makeText(
                                            context,
                                            "已将「${src.name.ifBlank { "未命名规则" }}」塞入当前积木",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                        mergeTargetParentId = null
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = src.name.ifBlank { "未命名规则" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "塞入 →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mergeTargetParentId = null }) { Text("关闭") }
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
    recentlyLandedNodeId: String?,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onToggleLogic: (String) -> Unit,
    onToggleRepeatInRound: (String) -> Unit,
    onToggleConditionNegation: (String, Int) -> Unit,
    onRemoveCondition: (String, Int) -> Unit,
    onOpenConditionToolbox: (String, Int?) -> Unit,
    onAddNestedBlock: (String) -> Unit,
    onOpenMergeBlock: (String) -> Unit,
    onCopyNodeToClipboard: (String) -> Unit,
    onRequestExtractNode: (String) -> Unit,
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
    val (blockColor, borderColor) = if (node.repeatInRound) {
        Color(0xFF00838F) to Color(0xFF005662)
    } else {
        ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    }
    val isNodePicked = swapSelection == RuleSwapSelection.Node(node.id)
    val isNodeSwapTarget = swapSelection != null && !isNodePicked

    // 长按拖动：块浮起放大带阴影跟随手指、悬停目标高亮描边 + 轻震动反馈，松手即交换/调整层级
    val dragActive = RuleDragTracker.isDragging(RuleDragSource.Node(node.id))
    val dragTarget = RuleDragTracker.targetKey == "node:${node.id}"
    val anyDragging = RuleDragTracker.source != null

    val isRecentlyLanded = recentlyLandedNodeId == node.id
    val animatedScale by animateFloatAsState(
        targetValue = when {
            dragActive -> 1.03f
            dragTarget -> 1.018f
            isRecentlyLanded -> 1.015f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "node_scale",
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = when {
            dragActive -> 0.94f
            anyDragging && !dragTarget -> 0.78f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "node_alpha",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragActive) 10f else if (dragTarget) 2f else 0f)
            .graphicsLayer {
                if (dragActive) {
                    translationX = RuleDragTracker.offsetX
                    translationY = RuleDragTracker.offsetY
                    shadowElevation = 24f
                }
                scaleX = animatedScale
                scaleY = animatedScale
                alpha = animatedAlpha
            },
    ) {
        // 1. C 型积木顶盖（bounds 仅登记顶盖区域，避免父级大框吞掉子积木的落点命中！）
        Surface(
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomEnd = 10.dp,
                bottomStart = 0.dp,
            ),
            color = when {
                dragTarget -> Color(0xFF00897B)
                isRecentlyLanded -> Color(0xFF00796B)
                else -> blockColor
            },
            border = BorderStroke(
                width = when {
                    dragTarget || isRecentlyLanded -> 3.dp
                    dragActive || isNodePicked -> 2.5.dp
                    isNodeSwapTarget -> 1.5.dp
                    else -> 1.dp
                },
                color = when {
                    dragTarget || isRecentlyLanded -> Color(0xFF64FFDA)
                    dragActive || isNodePicked -> Color(0xFFFFF176)
                    isNodeSwapTarget -> Color.White.copy(alpha = 0.9f)
                    else -> borderColor
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    if (RuleDragTracker.source == null) {
                        RuleDragTracker.bounds["node:${node.id}"] = it.boundsInRoot()
                    }
                }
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
                            text = when {
                                node.repeatInRound -> "🔁 循环判断(本轮)"
                                isRoot -> "如果"
                                else -> "子如果"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (node.repeatInRound) Color(0xFF64FFDA).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.20f),
                            border = BorderStroke(
                                1.dp,
                                if (node.repeatInRound) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier.clickable { onToggleRepeatInRound(node.id) },
                        ) {
                            Text(
                                text = if (node.repeatInRound) "换轮即停 · 切单次" else "🔁 改循环",
                                color = if (node.repeatInRound) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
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
                        var moreMenuOpen by remember(node.id) { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.20f),
                                    modifier = Modifier.clickable { moreMenuOpen = true },
                                ) {
                                    Text(
                                        text = "拆分/复制",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                androidx.compose.material3.DropdownMenu(
                                    expanded = moreMenuOpen,
                                    onDismissRequest = { moreMenuOpen = false },
                                ) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("📋 复制子积木到剪贴板") },
                                        onClick = {
                                            moreMenuOpen = false
                                            onCopyNodeToClipboard(node.id)
                                        },
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("✂ 拆分为独立规则") },
                                        onClick = {
                                            moreMenuOpen = false
                                            onRequestExtractNode(node.id)
                                        },
                                    )
                                }
                            }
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
                                .onGloballyPositioned {
                                    if (RuleDragTracker.source == null) {
                                        RuleDragTracker.bounds[condKey] = it.boundsInRoot()
                                    }
                                }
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
                            onEdit = { onOpenConditionToolbox(node.id, idx) },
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
                        modifier = Modifier.clickable { onOpenConditionToolbox(node.id, null) },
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

        // 2. C 型积木凹口：用 drawBehind 绘制左侧竖脊，避免嵌套 IntrinsicSize.Min 与 FlowRow 冲突导致底部积木被压扁
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val spinePx = 12.dp.toPx()
                    drawRect(
                        color = blockColor,
                        topLeft = Offset.Zero,
                        size = Size(spinePx, size.height),
                    )
                    drawRect(
                        color = blockColor.copy(alpha = 0.08f),
                        topLeft = Offset(spinePx, 0f),
                        size = Size((size.width - spinePx).coerceAtLeast(0f), size.height),
                    )
                }
                .padding(start = 20.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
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
                        recentlyLandedNodeId = recentlyLandedNodeId,
                        skillCatalog = skillCatalog,
                        language = language,
                        onToggleLogic = onToggleLogic,
                        onToggleRepeatInRound = onToggleRepeatInRound,
                        onToggleConditionNegation = onToggleConditionNegation,
                        onRemoveCondition = onRemoveCondition,
                        onOpenConditionToolbox = onOpenConditionToolbox,
                        onAddNestedBlock = onAddNestedBlock,
                        onOpenMergeBlock = onOpenMergeBlock,
                        onCopyNodeToClipboard = onCopyNodeToClipboard,
                        onRequestExtractNode = onRequestExtractNode,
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
                            .onGloballyPositioned {
                                if (RuleDragTracker.source == null) {
                                    RuleDragTracker.bounds[actionKey] = it.boundsInRoot()
                                }
                            }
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

                // 凹口底部快捷拼接按钮（+ 嵌套如果 / 📥 塞入 / + 动作积木）
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF00838F).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF00838F)),
                            modifier = Modifier.clickable { onOpenMergeBlock(node.id) },
                        ) {
                            Text(
                                text = "📥 塞入/合并",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00838F),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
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
    onEdit: () -> Unit,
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
        is RuleCondition.EliteCountCompare,
        is RuleCondition.SkillReady,
        is RuleCondition.RoundCompare,
        is RuleCondition.TowerFloorCompare,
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
        is RuleCondition.EliteCountCompare -> "精英/Boss数 ${condition.op.symbol}" to "${condition.count}"
        is RuleCondition.TowerFloorCompare -> "塔楼层数 ${condition.op.symbol}" to "第${condition.floor}层"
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
            if (isSwapTarget) onTapForSwap() else onEdit()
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
        is RuleAction.UseItemsBatch -> Triple(
            ActionItemColor,
            ActionItemBorder,
            if (action.skipIfBuffActive) "同时使用物品（剩余 <${action.refreshBelowTurns}T 可续）" else "同时使用物品",
        )
        is RuleAction.BasicAction -> Triple(ActionBasicColor, ActionBasicBorder, "基础动作")
        is RuleAction.GuiAlert -> Triple(ActionAlertColor, ActionAlertBorder, "弹窗提醒")
        is RuleAction.GuiToast -> Triple(ActionAlertColor, ActionAlertBorder, "轻提示")
        is RuleAction.PauseHoldAttack -> Triple(ActionAlertColor, ActionAlertBorder, "暂停长按连击")
        is RuleAction.StopAllLoops -> Triple(ActionAlertColor, ActionAlertBorder, "停止所有循环")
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
                    is RuleAction.BasicAction -> formatTargetFilter(action.targetFilter)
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
                    is RuleAction.UseItemsBatch -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            action.itemQueries.forEachIndexed { idx, q ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val canonicalItem = BattleMacroEngine.canonicalizeItemQuery(q)
                                    SkillPillOnBlock(
                                        label = HvDictionary.item(canonicalItem, language),
                                        iconUrl = null,
                                        itemName = canonicalItem,
                                    )
                                    if (idx < action.itemQueries.lastIndex) {
                                        Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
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
                    is RuleAction.StopAllLoops -> {
                        Text(
                            text = action.message.ifBlank { "触发后立即停止所有本轮循环与长按连击" },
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
    val (blockColor, _) = if (rule.repeatInRound) {
        Color(0xFF00838F) to Color(0xFF005662)
    } else {
        ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    }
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
                    text = when {
                        rule.repeatInRound -> "🔁 循环(本轮)"
                        depth == 0 -> "如果"
                        else -> "子如果"
                    },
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val spinePx = 6.dp.toPx()
                    drawRect(
                        color = blockColor.copy(alpha = 0.92f),
                        topLeft = Offset.Zero,
                        size = Size(spinePx, size.height),
                    )
                    drawRect(
                        color = blockColor.copy(alpha = 0.06f),
                        topLeft = Offset(spinePx, 0f),
                        size = Size((size.width - spinePx).coerceAtLeast(0f), size.height),
                    )
                }
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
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
                        is RuleAction.UseItem, is RuleAction.UseItemsBatch -> ActionItemColor
                        is RuleAction.BasicAction -> ActionBasicColor
                        is RuleAction.GuiAlert, is RuleAction.GuiToast, is RuleAction.PauseHoldAttack, is RuleAction.StopAllLoops -> ActionAlertColor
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 4.dp))
                .background(blockColor.copy(alpha = 0.92f)),
        )
    }
}

// ── 全屏积木箱：条件积木（5 大分类 + 实时搜索框） ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ConditionToolboxSheet(
    existingCondition: RuleCondition? = null,
    onDismiss: () -> Unit,
    onAddCondition: (RuleCondition) -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)

    // 内部仍使用 0..8 细分子类型，顶层界面压缩合并为 5 大类：
    // 0=装备(0), 1=状态效果(1), 2=自身(2=资源, 5=灵动架势), 3=怪物(3=血量, 4=存活怪数, 7=名称), 4=战局(6=轮次, 8=战局类型)
    var categoryIdx by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponCategoryIs,
                is RuleCondition.WeaponPrefixIs,
                is RuleCondition.WeaponSuffixIs,
                is RuleCondition.OffHandCategoryIs,
                is RuleCondition.OffHandPrefixIs,
                is RuleCondition.OffHandSuffixIs,
                null -> 0
                is RuleCondition.TargetHasEffect,
                is RuleCondition.PlayerHasEffect,
                is RuleCondition.AllEnemiesHaveEffect,
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.TargetEffectDurationCompare,
                is RuleCondition.PlayerSparkTriggered -> 1
                is RuleCondition.PlayerVitalCompare -> 2
                is RuleCondition.TargetHpCompare -> 3
                is RuleCondition.EnemyCountCompare,
                is RuleCondition.EliteCountCompare -> 4
                is RuleCondition.PlayerSpiritActive -> 5
                is RuleCondition.RoundCompare,
                is RuleCondition.TowerFloorCompare -> 6
                is RuleCondition.TargetNameMatches,
                is RuleCondition.TargetIsElite,
                is RuleCondition.SkillReady -> 7
                is RuleCondition.BattleTypeIs -> 8
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var equipHand by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.OffHandCategoryIs,
                is RuleCondition.OffHandPrefixIs,
                is RuleCondition.OffHandSuffixIs -> 1
                else -> 0
            }
        )
    }
    var equipAttr by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponPrefixIs, is RuleCondition.OffHandPrefixIs -> 1
                is RuleCondition.WeaponSuffixIs, is RuleCondition.OffHandSuffixIs -> 2
                else -> 0
            }
        )
    }
    var effectTarget by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerHasEffect,
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.PlayerSparkTriggered -> 1
                is RuleCondition.AllEnemiesHaveEffect -> 2
                else -> 0
            }
        )
    }
    var effectMode by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.TargetEffectDurationCompare -> 1
                else -> 0
            }
        )
    }
    var condNegated by remember(existingCondition) {
        mutableStateOf(existingCondition?.negated ?: false)
    }
    var condValue by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponCategoryIs -> existingCondition.category
                is RuleCondition.WeaponPrefixIs -> existingCondition.prefix
                is RuleCondition.WeaponSuffixIs -> existingCondition.suffix
                is RuleCondition.OffHandCategoryIs -> existingCondition.category
                is RuleCondition.OffHandPrefixIs -> existingCondition.prefix
                is RuleCondition.OffHandSuffixIs -> existingCondition.suffix
                is RuleCondition.TargetHasEffect -> existingCondition.effectName
                is RuleCondition.PlayerHasEffect -> existingCondition.effectName
                is RuleCondition.AllEnemiesHaveEffect -> existingCondition.effectName
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.effectName
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.effectName
                is RuleCondition.PlayerSparkTriggered -> "生命火花"
                is RuleCondition.PlayerVitalCompare -> existingCondition.percent.toString()
                is RuleCondition.TargetHpCompare -> existingCondition.percent.toString()
                is RuleCondition.EnemyCountCompare -> existingCondition.count.toString()
                is RuleCondition.EliteCountCompare -> existingCondition.count.toString()
                is RuleCondition.PlayerSpiritActive -> ""
                is RuleCondition.RoundCompare -> existingCondition.round.toString()
                is RuleCondition.TowerFloorCompare -> existingCondition.floor.toString()
                is RuleCondition.TargetNameMatches -> existingCondition.nameQuery
                is RuleCondition.TargetIsElite -> "Elite"
                is RuleCondition.SkillReady -> existingCondition.skillQuery
                is RuleCondition.BattleTypeIs -> existingCondition.battleType
                null -> "法杖"
            }
        )
    }
    var durationOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.op
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.op
                else -> CompareOp.LTE
            }
        )
    }
    var durationTurns by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.turns.toString()
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.turns.toString()
                else -> "3"
            }
        )
    }
    var vitalKind by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.PlayerVitalCompare)?.vital ?: VitalKind.HP)
    }
    var vitalOp by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.PlayerVitalCompare)?.op ?: CompareOp.LT)
    }
    var targetHpOp by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.TargetHpCompare)?.op ?: CompareOp.LT)
    }
    var enemyCountOp by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.EnemyCountCompare)?.op ?: CompareOp.GTE)
    }
    var roundOp by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.RoundCompare)?.op ?: CompareOp.GTE)
    }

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

    fun submitCondition() {
        val v = condValue.trim()
        if (categoryIdx != 5 && v.isEmpty()) return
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
    }

    val condGroup = when (categoryIdx) {
        0 -> 0
        1 -> 1
        2, 5 -> 2
        3, 4, 7 -> 3
        else -> 4
    }
    val q = searchQuery.trim()
    val quickCategoryMatches = remember(q) {
        if (q.isEmpty()) emptyList()
        else listOf(
            Triple(0, "装备（主/副手·种类/前缀/后缀）", "装备 武器 主手 副手 法杖 盾牌 单手 双手 前缀 后缀 疾风 灼热 极寒 闪电 神圣 恶魔"),
            Triple(1, "状态效果（怪物/自身/全怪·倒计时）", "状态 效果 buff debuff 陷危 虚弱 缓慢 引导 再生 细胞活化 守护 加速 生命火花 倒计时 回合"),
            Triple(2, "自身资源（HP/MP/SP/斗气）", "自身 资源 血量 hp mp sp 生命 魔力 灵力 斗气 oc overcharge"),
            Triple(5, "自身 · 灵动架势", "灵动 架势 spirit stance"),
            Triple(3, "怪物 · 血量百分比", "怪物 血量 hp 百分比"),
            Triple(4, "怪物 · 存活怪数", "怪物 数量 存活 怪数 enemy count"),
            Triple(7, "怪物 · 怪物名称", "怪物 名称 名字 name boss yggdrasil"),
            Triple(6, "战局 · 当前轮次", "轮次 回合 第几轮 round wave"),
            Triple(8, "战局 · 战局类型", "战局 类型 遭遇战 竞技场 浴血擂台 压榨界 塔楼 道具界"),
        ).filter { (_, label, kw) ->
            label.contains(q, ignoreCase = true) || kw.contains(q, ignoreCase = true)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existingCondition != null) "编辑条件积木" else "添加条件积木",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        TextButton(onClick = { submitCondition() }) {
                            Text(
                                if (existingCondition != null) "保存" else "添加",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { submitCondition() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (existingCondition != null) "保存修改" else "拼接条件积木",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 实时搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索条件或预设（如：陷危、法杖、HP、轮次、遭遇战）", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (quickCategoryMatches.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    quickCategoryMatches.forEach { (targetCatIdx, label, _) ->
                        FilterChip(
                            selected = categoryIdx == targetCatIdx,
                            onClick = {
                                categoryIdx = targetCatIdx
                                condValue = defaultValueForCurrent()
                                if (targetCatIdx == 1 && effectTarget == 2) condNegated = true
                            },
                            label = { Text("→ $label", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 压缩后的 5 大顶层分类
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("装备", "状态效果", "自身", "怪物", "战局").forEachIndexed { gIdx, label ->
                    FilterChip(
                        selected = condGroup == gIdx,
                        onClick = {
                            categoryIdx = when (gIdx) {
                                0 -> 0
                                1 -> 1
                                2 -> if (categoryIdx == 5) 5 else 2
                                3 -> if (categoryIdx in listOf(3, 4, 7)) categoryIdx else 3
                                else -> if (categoryIdx == 8) 8 else 6
                            }
                            condValue = defaultValueForCurrent()
                            if (categoryIdx == 1 && effectTarget == 2) condNegated = true
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // 自身子维度：资源百分比 / 灵动架势
            if (condGroup == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("判定项", style = MaterialTheme.typography.labelSmall)
                    listOf(2 to "资源百分比", 5 to "灵动架势").forEach { (idx, lbl) ->
                        FilterChip(
                            selected = categoryIdx == idx,
                            onClick = {
                                categoryIdx = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 怪物子维度：血量 / 存活怪数 / 名称
            if (condGroup == 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("判定项", style = MaterialTheme.typography.labelSmall)
                    listOf(3 to "血量%", 4 to "存活怪数", 7 to "怪物名称").forEach { (idx, lbl) ->
                        FilterChip(
                            selected = categoryIdx == idx,
                            onClick = {
                                categoryIdx = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 战局子维度：当前轮次 / 战局类型
            if (condGroup == 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("判定项", style = MaterialTheme.typography.labelSmall)
                    listOf(6 to "当前轮次", 8 to "战局类型").forEach { (idx, lbl) ->
                        FilterChip(
                            selected = categoryIdx == idx,
                            onClick = {
                                categoryIdx = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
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

            // 带官方图标的状态选单或品类快捷选单（支持顶部搜索词实时过滤）
            when {
                categoryIdx == 1 && effectTarget != 1 -> {
                    val filteredDebuffs = if (q.isEmpty()) DEBUFF_PRESETS else DEBUFF_PRESETS.filter {
                        it.label.contains(q, true) || it.iconUrl.contains(q, true)
                    }.ifEmpty { DEBUFF_PRESETS }
                    EffectPresetStrip(options = filteredDebuffs, selectedLabel = condValue, onPick = { condValue = it })
                }
                categoryIdx == 1 && effectTarget == 1 -> {
                    val filteredBuffs = if (q.isEmpty()) BUFF_PRESETS else BUFF_PRESETS.filter {
                        it.label.contains(q, true) || it.iconUrl.contains(q, true)
                    }.ifEmpty { BUFF_PRESETS }
                    EffectPresetStrip(options = filteredBuffs, selectedLabel = condValue, onPick = { condValue = it })
                }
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
                    val displayOptions = if (q.isEmpty()) quickOptions else quickOptions.filter {
                        it.contains(q, ignoreCase = true)
                    }.ifEmpty { quickOptions }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        displayOptions.forEach { opt ->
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

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

// ── 全屏积木箱：动作积木（4 大分类 + 实时搜索框） ─────────────────────────────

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
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    var searchQuery by remember { mutableStateOf("") }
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
                is RuleAction.UseItemsBatch -> 7
                is RuleAction.StopAllLoops -> 8
                null -> 0
            }
        )
    }
    var batchSkipIfActive by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.UseItemsBatch)?.skipIfBuffActive ?: true)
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
                is RuleAction.UseItemsBatch -> existingAction.itemQueries.joinToString(", ")
                is RuleAction.BasicAction -> existingAction.mode
                is RuleAction.GuiAlert -> existingAction.message
                is RuleAction.GuiToast -> existingAction.message
                is RuleAction.PauseHoldAttack -> existingAction.message
                is RuleAction.StopAllLoops -> existingAction.message
                is RuleAction.PlaySound -> RuleAlertSound.fromName(existingAction.sound).labelZh
                is RuleAction.Vibrate -> "${existingAction.durationMs}ms"
                null -> ""
            }
        )
    }
    val initialFilter = when (existingAction) {
        is RuleAction.CastSkill -> existingAction.targetFilter
        is RuleAction.CastSequence -> existingAction.targetFilter
        is RuleAction.BasicAction -> existingAction.targetFilter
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
                is RuleTargetFilter.ByPosition -> 6
                is RuleTargetFilter.PriorityChain -> 7
            }
        )
    }
    var targetPosIndex by remember(existingAction) {
        mutableStateOf(((initialFilter as? RuleTargetFilter.ByPosition)?.index ?: 2).toString())
    }
    var targetPosReverse by remember(existingAction) {
        mutableStateOf((initialFilter as? RuleTargetFilter.ByPosition)?.reverse ?: false)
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

    fun submitAction() {
        val resolvedFilter: RuleTargetFilter? = when (targetFilterMode) {
            1 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = true) }
            2 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = false) }
            3 -> RuleTargetFilter.LowestHp
            4 -> RuleTargetFilter.HighestHp
            5 -> RuleTargetFilter.Elite
            6 -> RuleTargetFilter.ByPosition(
                index = (targetPosIndex.toIntOrNull() ?: 2).coerceAtLeast(1),
                reverse = targetPosReverse,
            )
            7 -> initialFilter
            else -> null
        }
        val built = when (actionTypeIdx) {
            0 -> {
                val list = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                if (list.isEmpty()) return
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
                if (q.isEmpty()) return
                RuleAction.CastSkill(q, targetFilter = resolvedFilter)
            }
            2 -> {
                val m = actionParam.trim().ifBlank { "attack" }
                RuleAction.BasicAction(
                    mode = m,
                    targetFilter = if (m.equals("attack", ignoreCase = true)) resolvedFilter else null,
                )
            }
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
            7 -> {
                val list = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                if (list.isEmpty()) return
                RuleAction.UseItemsBatch(
                    itemQueries = list,
                    skipIfBuffActive = batchSkipIfActive,
                )
            }
            8 -> RuleAction.StopAllLoops(actionParam.trim())
            else -> RuleAction.PauseHoldAttack(actionParam.trim())
        }
        onConfirmAction(built)
    }

    val aq = searchQuery.trim()
    val filteredSkills = remember(skillCatalog, aq, language) {
        if (aq.isEmpty()) skillCatalog
        else skillCatalog.filter { s ->
            s.nameEn.contains(aq, ignoreCase = true) ||
                BattleLogTranslator.displayEffectName(s.nameEn, language).contains(aq, ignoreCase = true)
        }
    }
    val actionQuickMatches = remember(aq) {
        if (aq.isEmpty()) emptyList()
        else listOf(
            Triple(0, "技能 / 顺序使用", "技能 顺序 施法 释放 法术 魔法"),
            Triple(7, "物品 · 同时使用多物品", "物品 道具 饮剂 药水 魔药 卷轴 同时 批量"),
            Triple(2, "基础动作（普攻/灵动/防御/专注）", "普攻 攻击 灵动 防御 专注 attack spirit defend focus"),
            Triple(3, "弹窗提醒", "弹窗 警告 提醒 alert"),
            Triple(8, "停止所有循环", "停止 循环 stop loop"),
            Triple(4, "暂停长按连击", "暂停 长按 连击 pause"),
            Triple(5, "提示音", "声音 提示音 音效 sound"),
            Triple(6, "振动", "振动 震动 vibrate"),
        ).filter { (_, label, kw) ->
            label.contains(aq, ignoreCase = true) || kw.contains(aq, ignoreCase = true)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(30f),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existingAction != null) "编辑动作积木" else "添加动作积木",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        TextButton(onClick = { submitAction() }) {
                            Text(if (existingAction != null) "保存" else "添加", fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { submitAction() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (existingAction != null) "保存修改" else "拼接动作积木",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 实时搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索技能、物品或控制动作（如：烈风、魔药、饮剂、停止、振动）", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (actionQuickMatches.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actionQuickMatches.forEach { (idx, label, _) ->
                        FilterChip(
                            selected = actionTypeIdx == idx,
                            onClick = { actionTypeIdx = idx },
                            label = { Text("→ $label", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 压缩后的 4 大顶层分类：技能/顺序、同时用物品、基础动作、提醒与控制
            val actionGroup = when (actionTypeIdx) {
                0, 1 -> 0
                7 -> 1
                2 -> 2
                else -> 3
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("技能 / 顺序", "同时用物品", "基础动作", "提醒与控制").forEachIndexed { gIdx, gLabel ->
                    FilterChip(
                        selected = actionGroup == gIdx,
                        onClick = {
                            actionTypeIdx = when (gIdx) {
                                0 -> 0
                                1 -> 7
                                2 -> 2
                                else -> if (actionTypeIdx in listOf(3, 4, 5, 6, 8)) actionTypeIdx else 3
                            }
                            selectedItemSlotKey = null
                            actionParam = when (actionTypeIdx) {
                                0, 7 -> ""
                                2 -> "attack"
                                3 -> "血量过低，请及时回复！"
                                8 -> "已停止所有循环"
                                else -> "效果即将到期，已暂停长按连击"
                            }
                        },
                        label = { Text(gLabel, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            if (actionGroup == 3) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        3 to "弹窗提醒",
                        8 to "停止所有循环",
                        4 to "暂停长按",
                        5 to "提示音",
                        6 to "振动",
                    ).forEach { (idx, label) ->
                        FilterChip(
                            selected = actionTypeIdx == idx,
                            onClick = {
                                actionTypeIdx = idx
                                actionParam = when (idx) {
                                    3 -> "血量过低，请及时回复！"
                                    8 -> "已停止所有循环"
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
                    skills = filteredSkills,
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

            if (actionTypeIdx == 0 || actionTypeIdx == 1 || (actionTypeIdx == 2 && (actionParam.isBlank() || actionParam.equals("attack", ignoreCase = true)))) {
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
                        6 to "怪物位置",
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
                if (targetFilterMode == 6) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !targetPosReverse,
                            onClick = { targetPosReverse = false },
                            label = { Text("正序", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = targetPosReverse,
                            onClick = { targetPosReverse = true },
                            label = { Text("倒序", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    OutlinedTextField(
                        value = targetPosIndex,
                        onValueChange = { raw -> targetPosIndex = raw.filter { it.isDigit() }.take(2) },
                        label = { Text(if (targetPosReverse) "倒数第几只怪（不足自动顺延到第1只）" else "正数第几只怪（不足自动顺延到最后1只）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (actionTypeIdx == 7) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = batchSkipIfActive,
                        onClick = { batchSkipIfActive = !batchSkipIfActive },
                        label = {
                            Text(
                                if (batchSkipIfActive) "✓ 已有 Buff ≥ 3T 时跳过（< 3T 可续）" else "不跳过已有 Buff（强制使用）",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
                Text(
                    text = "点选物品加入「同时使用」列表（点击已选项可移除）：",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val currentBatch = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val filteredBatchItems = if (aq.isEmpty()) BattleMacroEngine.ALL_BATTLE_ITEMS
                    else BattleMacroEngine.ALL_BATTLE_ITEMS.filter { item ->
                        item.nameEn.contains(aq, ignoreCase = true) ||
                            HvDictionary.item(item.nameEn, language).contains(aq, ignoreCase = true)
                    }.ifEmpty { BattleMacroEngine.ALL_BATTLE_ITEMS }
                    filteredBatchItems.forEach { item ->
                        val zhName = HvDictionary.item(item.nameEn, language)
                        val isSelected = currentBatch.any {
                            it.equals(item.nameEn, ignoreCase = true) || it.equals(zhName, ignoreCase = true)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val next = currentBatch.toMutableList()
                                if (isSelected) {
                                    next.removeAll { it.equals(item.nameEn, ignoreCase = true) || it.equals(zhName, ignoreCase = true) }
                                } else {
                                    next += zhName
                                }
                                actionParam = next.joinToString(", ")
                            },
                            label = { Text(zhName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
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
                                7 -> "同时使用的物品（逗号分隔，自动连续触发）"
                                8 -> "停止循环提示文案（可选）"
                                else -> "暂停提示文案（可选）"
                            }
                        )
                    },
                    singleLine = actionTypeIdx != 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
        }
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
    is RuleCondition.EliteCountCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TowerFloorCompare -> c.copy(negated = !c.negated)
}

package com.hv.pocket.feature.battle.presentation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hv.pocket.R
import com.hv.pocket.feature.battle.data.BattleLogEntry
import com.hv.pocket.feature.battle.data.BattleLogStyler
import com.hv.pocket.feature.battle.data.BattleLogTranslator

/**
 * 战斗日志展示样式扩展点。
 *
 * 日志渲染（[BattleLogFeed]）与承载容器（[BattleLogHost]）已完全解耦：
 * 后续新增悬浮窗、战斗背景层或侧边栏样式时，仅需在此枚举新增分支并在 [BattleLogHost] 中实现对应容器，
 * 无需修改战斗主界面的业务逻辑。
 */
enum class BattleLogLayoutStyle {
    /** 默认：底部可自由上下拖拽并任意高度悬停的抽屉。 */
    BOTTOM_DRAWER,
}

const val BATTLE_LOG_DEFAULT_FRACTION = 0.44f

/**
 * 根据拖拽结束时的高度（像素）计算应保留的高度比例（0f..1f）。
 * - 极接近底部（< 6%）吸附到完全收起（0f），极接近顶部（> 94%）吸附到全展开（1f）；
 * - 中间区域保留任意悬停高度，不强制回弹到固定档位。
 */
internal fun resolveBattleLogHeightFraction(
    currentHeightPx: Float,
    hiddenHeightPx: Float,
    fullHeightPx: Float,
    edgeSnapFraction: Float = 0.06f,
): Float {
    val span = (fullHeightPx - hiddenHeightPx).coerceAtLeast(1f)
    val raw = ((currentHeightPx - hiddenHeightPx) / span).coerceIn(0f, 1f)
    return when {
        raw <= edgeSnapFraction -> 0f
        raw >= 1f - edgeSnapFraction -> 1f
        else -> raw
    }
}

/** 轻点手柄栏时的快捷切换：收起 -> 默认展开 -> 全展开 -> 收起。 */
internal fun nextBattleLogTapFraction(currentFraction: Float): Float = when {
    currentFraction <= 0.05f -> BATTLE_LOG_DEFAULT_FRACTION
    currentFraction < 0.85f -> 1f
    else -> 0f
}

/**
 * 解耦的战斗日志承载容器：包裹战斗主内容区域，并按 [layoutStyle] 叠加/布局战斗日志。
 *
 * @param heightFraction 当前抽屉高度比例（0f=仅手柄，1f=全展开，支持任意中间高度并持久化记忆）。
 * @param onHeightFractionChange 用户松手或点击手柄后回调新高度比例，由上层持久化到偏好设置。
 * @param content 战斗区域主内容（例如敌人列表），回调参数 `bottomOverlayPadding` 表示底部被手柄/抽屉占用的最小安全边距。
 */
@Composable
fun BattleLogHost(
    log: List<BattleLogEntry>,
    heightFraction: Float,
    onHeightFractionChange: (Float) -> Unit,
    layoutStyle: BattleLogLayoutStyle = BattleLogLayoutStyle.BOTTOM_DRAWER,
    modifier: Modifier = Modifier,
    content: @Composable (bottomOverlayPadding: Dp) -> Unit,
) {
    when (layoutStyle) {
        BattleLogLayoutStyle.BOTTOM_DRAWER -> {
            BoxWithConstraints(modifier = modifier) {
                val maxContainerHeight = maxHeight
                val handleOnlyHeight = 36.dp
                val fullHeight = (maxContainerHeight * 0.96f).coerceAtLeast(handleOnlyHeight + 100.dp)

                // 主战斗区（敌人列表）保留底部手柄安全距离，避免最后一个敌人被收起态手柄遮挡
                content(handleOnlyHeight)

                DraggableBattleLogDrawer(
                    log = log,
                    heightFraction = heightFraction.coerceIn(0f, 1f),
                    onHeightFractionChange = onHeightFractionChange,
                    hiddenHeight = handleOnlyHeight,
                    fullHeight = fullHeight,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/**
 * 可自由上下拖拽、支持任意高度悬停并记忆高度的战斗日志抽屉。
 */
@Composable
fun DraggableBattleLogDrawer(
    log: List<BattleLogEntry>,
    heightFraction: Float,
    onHeightFractionChange: (Float) -> Unit,
    hiddenHeight: Dp,
    fullHeight: Dp,
    modifier: Modifier = Modifier,
    expandDownward: Boolean = false,
) {
    val density = LocalDensity.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val hiddenPx = with(density) { hiddenHeight.toPx() }
    val fullPx = with(density) { fullHeight.toPx() }

    val clampedFraction = heightFraction.coerceIn(0f, 1f)
    val targetDp = hiddenHeight + (fullHeight - hiddenHeight) * clampedFraction

    var isDragging by remember { mutableStateOf(false) }
    var dragHeightPx by remember { mutableFloatStateOf(with(density) { targetDp.toPx() }) }

    val animatedHeight by animateDpAsState(
        targetValue = if (isDragging) with(density) { dragHeightPx.toDp() } else targetDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "battle_log_drawer_height",
    )

    val displayHeight = if (isDragging) with(density) { dragHeightPx.toDp() } else animatedHeight
    val showFeed = displayHeight > hiddenHeight + 12.dp

    val latestSummary = remember(log.lastOrNull()?.raw, language) {
        log.lastOrNull()?.raw?.let { BattleLogTranslator.displayText(it, language) }.orEmpty()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(displayHeight)
            .padding(horizontal = 6.dp),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (showFeed) 0.96f else 0.92f),
        tonalElevation = if (showFeed) 6.dp else 3.dp,
        shadowElevation = if (showFeed) 8.dp else 2.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxSize()) {
            // ── 可拖拽手柄 + 标题栏（支持上下任意高度悬停，也可轻点快捷切换） ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(clampedFraction, hiddenPx, fullPx) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDragging = true
                                dragHeightPx = hiddenPx + (fullPx - hiddenPx) * clampedFraction
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val delta = if (expandDownward) dragAmount else -dragAmount
                                dragHeightPx = (dragHeightPx + delta).coerceIn(hiddenPx, fullPx)
                            },
                            onDragEnd = {
                                val nextFraction = resolveBattleLogHeightFraction(
                                    currentHeightPx = dragHeightPx,
                                    hiddenHeightPx = hiddenPx,
                                    fullHeightPx = fullPx,
                                )
                                isDragging = false
                                onHeightFractionChange(nextFraction)
                            },
                            onDragCancel = {
                                isDragging = false
                            },
                        )
                    }
                    .clickable { onHeightFractionChange(nextBattleLogTapFraction(clampedFraction)) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 视觉拖拽条
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "📜 ${stringResource(R.string.battle_log_title)} (${log.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "↓",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    )
                    if (!showFeed && latestSummary.isNotBlank()) {
                        Text(
                            text = latestSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Icon(
                        imageVector = if (clampedFraction >= 0.85f) {
                            Icons.Default.KeyboardArrowDown
                        } else {
                            Icons.Default.KeyboardArrowUp
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (showFeed) {
                HorizontalDivider(thickness = 0.5.dp)
                Box(modifier = Modifier.fillMaxSize()) {
                    BattleLogFeed(
                        log = log,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "↓",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * 横屏模式下的独立战斗日志侧栏槽位（可随布局自由拖拽排序，轻点顶栏可展开/收起）。
 */
@Composable
fun VerticalBattleLogPanel(
    log: List<BattleLogEntry>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panelWidth by animateDpAsState(
        targetValue = if (expanded) 172.dp else 34.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "battle_log_vertical_width",
    )
    Surface(
        modifier = modifier.width(panelWidth),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = if (expanded) 3.dp else 1.dp,
    ) {
        if (!expanded) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(text = "📜", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = "${log.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleExpanded)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "📜 ${stringResource(R.string.battle_log_title)} (${log.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                HorizontalDivider(thickness = 0.5.dp)
                BattleLogFeed(
                    log = log,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * 纯战斗日志列表组件（与容器布局完全解耦，可直接复用于抽屉、悬浮窗或背景层）。
 */
@Composable
fun BattleLogFeed(
    log: List<BattleLogEntry>,
    modifier: Modifier = Modifier,
    reverseLayout: Boolean = true,
    textAlpha: Float = 1f,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val knownMonsterNames = remember(log) {
        BattleLogStyler.extractMonsterNames(log)
    }

    LazyColumn(
        modifier = modifier,
        reverseLayout = reverseLayout,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(log.asReversed()) { entry ->
            val styled = remember(entry.raw) {
                BattleLogStyler.style(entry.raw)
            }
            val annotatedText = remember(entry.raw, language, isDark, knownMonsterNames, textAlpha) {
                val displayText = BattleLogTranslator.displayText(entry.raw, language, knownMonsterNames)
                BattleLogStyler.buildAnnotatedLog(
                    raw = entry.raw,
                    displayText = displayText,
                    isDark = isDark,
                    knownMonsterNames = knownMonsterNames,
                    textAlpha = textAlpha,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = styled.emoji,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = annotatedText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

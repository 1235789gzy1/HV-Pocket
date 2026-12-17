package com.hentaiverse.app.core.ui.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 当前窗口是否处于横屏 / 宽屏模式（`ORIENTATION_LANDSCAPE` 或 `screenWidthDp >= 600`）。
 * 由 [com.hentaiverse.app.MainActivity] 根据 `LocalConfiguration` 实时提供。
 */
val LocalIsLandscape = compositionLocalOf { false }

/**
 * 当前屏幕物理旋转角（`Surface.ROTATION_0 / 90 / 180 / 270`）：
 * - `ROTATION_90`（手机逆时针横置）：物理顶部在左、物理底部在右；
 * - `ROTATION_270`（手机顺时针横置）：物理顶部在右、物理底部在左。
 */
val LocalDisplayRotation = compositionLocalOf { android.view.Surface.ROTATION_0 }

/** 当前建议的列表列数：横屏 2 列，竖屏 1 列。 */
@Composable
fun adaptiveColumnCount(): Int = if (LocalIsLandscape.current) 2 else 1

/**
 * 横屏模式下的「上滑收纳顶部栏 / 下滑恢复」联动状态：
 * - 竖屏时恒返回 `visible = true`（不隐藏）；
 * - 横屏时向上滑动列表（`available.y < -12f`）自动收纳顶部搜索/估值/筛选栏，向下轻滑（`available.y > 12f`）立即恢复显示。
 */
@Composable
fun rememberLandscapeHeaderCollapsible(
    isLandscape: Boolean = LocalIsLandscape.current,
): Pair<Boolean, NestedScrollConnection> {
    var visible by remember(isLandscape) { mutableStateOf(true) }
    val connection = remember(isLandscape) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isLandscape) return Offset.Zero
                if (available.y < -12f && visible) {
                    visible = false
                } else if (available.y > 12f && !visible) {
                    visible = true
                }
                return Offset.Zero
            }
        }
    }
    return (if (isLandscape) visible else true) to connection
}

/**
 * 在 [LazyColumn] 中自适应展示 1 列（竖屏）或 2 列（横屏）条目，
 * 兼容与顶部筛选栏、分组标题、空状态等异构 `item {}` 混排。
 */
inline fun <T> LazyListScope.adaptiveItems(
    items: List<T>,
    isLandscape: Boolean,
    horizontalSpacing: Dp = 8.dp,
    crossinline key: (T) -> Any,
    crossinline itemContent: @Composable (T) -> Unit,
) {
    if (!isLandscape) {
        itemsIndexed(items = items, key = { idx, item -> "${idx}_${key(item)}" }) { _, item ->
            itemContent(item)
        }
    } else {
        val rows = items.chunked(2)
        itemsIndexed(
            items = rows,
            key = { rowIdx, row ->
                if (row.size == 2) "${rowIdx}_${key(row[0])}_${key(row[1])}" else "${rowIdx}_${key(row[0])}_single"
            },
        ) { _, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    itemContent(row[0])
                }
                if (row.size > 1) {
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(row[1])
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 非懒加载场景下的双列瀑布/配对容器（如主页模块列表、设置项等）：
 * 竖屏时逐项纵向排列，横屏时自动两两配对为双列。
 */
@Composable
fun <T> AdaptiveTwoColumnContainer(
    items: List<T>,
    isLandscape: Boolean = LocalIsLandscape.current,
    horizontalSpacing: Dp = 10.dp,
    verticalSpacing: Dp = 10.dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    if (!isLandscape) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        ) {
            items.forEach { item ->
                itemContent(item)
            }
        }
    } else {
        // 左右两列交错分配，实现自然的瀑布流双列布局（避免单侧卡片很高时另一侧大面积留白）
        val leftItems = items.filterIndexed { index, _ -> index % 2 == 0 }
        val rightItems = items.filterIndexed { index, _ -> index % 2 == 1 }
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            ) {
                leftItems.forEach { item -> itemContent(item) }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            ) {
                rightItems.forEach { item -> itemContent(item) }
            }
        }
    }
}

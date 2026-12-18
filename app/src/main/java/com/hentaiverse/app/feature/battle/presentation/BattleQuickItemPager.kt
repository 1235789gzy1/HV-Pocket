package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.components.HvItemIcon
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import kotlinx.coroutines.launch

/**
 * 战斗页三页可左右滑动快捷栏：
 *  - Page 0（左）：6 卷轴 (S1..S6) + 6 魔药/注入 (N1..N6)
 *  - Page 1（中，默认）：快捷技能栏
 *  - Page 2（右）：15 消耗品 (1..15) + 1 随机宝石 (P)
 *
 * 物品严格按槽位号摆放，空槽保留占位（可不连续），保证手感稳定。
 */
@Composable
internal fun SwipeableQuickAndItemsBar(
    items: List<BattleItem>,
    onUseItem: (BattleItem) -> Unit,
    quickSkillContent: @Composable () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()

    val itemByKey = remember(items) {
        items.associateBy { it.ikey.lowercase() }
    }
    val readyScrollInfusionCount = remember(items) {
        items.count { (it.isScroll || it.isInfusion) && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0) }
    }
    val readyConsumableCount = remember(items) {
        items.count { !it.isScroll && !it.isInfusion && !it.isBattleGem && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0) }
    }
    val hasActiveGem = remember(items) {
        items.any { it.isBattleGem && it.isAvailable }
    }

    val tabTitles = listOf(
        stringResource(R.string.battle_pager_scrolls_infusions),
        stringResource(R.string.battle_pager_quick_skills),
        stringResource(R.string.battle_pager_consumables),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        // 顶部紧凑滑动指示栏：左右箭头 + 3 页可点切换胶囊，明确提示可左右滑动
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = null,
                tint = if (pagerState.currentPage > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                },
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable(enabled = pagerState.currentPage > 0) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabTitles.forEachIndexed { idx, title ->
                    val selected = pagerState.currentPage == idx
                    val badgeCount = when (idx) {
                        0 -> readyScrollInfusionCount
                        2 -> readyConsumableCount
                        else -> 0
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        border = if (selected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                        } else {
                            null
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 5.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            idx == 2 && hasActiveGem -> Color(0xFFFFB300)
                                            selected -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                    ),
                            )
                            Text(
                                text = if (badgeCount > 0) "$title·$badgeCount" else title,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (pagerState.currentPage < 2) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                },
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable(enabled = pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
            )
        }

        // 左右边缘微弱滑块提示条 + HorizontalPager 主体
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxWidth(),
            ) { pageIdx ->
                when (pageIdx) {
                    0 -> ScrollsAndInfusionsGrid(
                        itemByKey = itemByKey,
                        language = language,
                        onUseItem = onUseItem,
                    )
                    1 -> quickSkillContent()
                    else -> ConsumablesAndGemGrid(
                        itemByKey = itemByKey,
                        language = language,
                        onUseItem = onUseItem,
                    )
                }
            }

            if (pagerState.currentPage > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 1.dp)
                        .width(2.5.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
            }
            if (pagerState.currentPage < 2) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 1.dp)
                        .width(2.5.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun ScrollsAndInfusionsGrid(
    itemByKey: Map<String, BattleItem>,
    language: String,
    onUseItem: (BattleItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // 第 1 行：6 卷轴 (S1..S6)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (slot in 1..6) {
                val item = itemByKey["ikey_s$slot"]
                BattleItemSlotCell(
                    slotTag = "S$slot",
                    item = item,
                    accentColor = Color(0xFF7E57C2),
                    language = language,
                    onClick = { item?.let(onUseItem) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // 第 2 行：6 魔药/注入 (N1..N6)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (slot in 1..6) {
                val item = itemByKey["ikey_n$slot"]
                BattleItemSlotCell(
                    slotTag = "N$slot",
                    item = item,
                    accentColor = Color(0xFF00897B),
                    language = language,
                    onClick = { item?.let(onUseItem) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ConsumablesAndGemGrid(
    itemByKey: Map<String, BattleItem>,
    language: String,
    onUseItem: (BattleItem) -> Unit,
) {
    val gemSlotLabel = stringResource(R.string.battle_pager_gem_slot)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // 第 1 行：消耗品 1..8
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (slot in 1..8) {
                val item = itemByKey["ikey_$slot"]
                BattleItemSlotCell(
                    slotTag = "$slot",
                    item = item,
                    accentColor = itemAccentColor(item),
                    language = language,
                    onClick = { item?.let(onUseItem) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // 第 2 行：消耗品 9..15 + 随机宝石 (ikey_p)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (slot in 9..15) {
                val item = itemByKey["ikey_$slot"]
                BattleItemSlotCell(
                    slotTag = "$slot",
                    item = item,
                    accentColor = itemAccentColor(item),
                    language = language,
                    onClick = { item?.let(onUseItem) },
                    modifier = Modifier.weight(1f),
                )
            }
            val gem = itemByKey["ikey_p"]
            BattleItemSlotCell(
                slotTag = "💎",
                emptyHint = gemSlotLabel,
                item = gem,
                accentColor = Color(0xFFFFB300),
                language = language,
                onClick = { gem?.let(onUseItem) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun itemAccentColor(item: BattleItem?): Color {
    val n = item?.name?.lowercase().orEmpty()
    return when {
        n.contains("health") || n.contains("life") -> Color(0xFF43A047)
        n.contains("mana") -> Color(0xFF1E88E5)
        n.contains("spirit") -> Color(0xFFFF8F00)
        n.contains("flower") || n.contains("vase") -> Color(0xFFEC407A)
        n.contains("energy") || n.contains("bubble") || n.contains("candy") || n.contains("elixir") -> Color(0xFFAB47BC)
        else -> Color(0xFF5C6BC0)
    }
}

@Composable
private fun BattleItemSlotCell(
    slotTag: String,
    item: BattleItem?,
    accentColor: Color,
    language: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emptyHint: String? = null,
) {
    if (item == null) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = modifier.height(50.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = emptyHint ?: slotTag,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }

    val cd = item.cooldownTurns?.takeIf { it > 0 }
    val enabled = item.isAvailable && cd == null
    val label = remember(item.name, language) {
        BattleNameTranslator.displayItem(item.name, language)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) {
            accentColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (item.isBattleGem && enabled) 1.5.dp else 0.9.dp,
            color = if (enabled) accentColor.copy(alpha = 0.58f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(
                        accentColor.copy(alpha = if (enabled) 0.18f else 0.08f),
                        RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val iconAlpha = if (enabled) 1f else 0.42f
                HvItemIcon(
                    name = item.name,
                    modifier = Modifier
                        .size(26.dp)
                        .alpha(iconAlpha),
                )
                Text(
                    text = slotTag,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 6.5.sp,
                    lineHeight = 8.sp,
                )
                if (cd != null) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.56f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$cd",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                text = label,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alpha(if (enabled) 1f else 0.42f),
            )
        }
    }
}

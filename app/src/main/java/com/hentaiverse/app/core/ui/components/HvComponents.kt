package com.hentaiverse.app.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hentaiverse.app.core.ui.rotation.RotatableGlyphText

/**
 * Reusable horizontal sub-tab row for sections with multiple sub-pages.
 * Scrollable when there are many tabs (e.g., Armory has 7 sub-tabs).
 */
@Composable
fun HvSubTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollable: Boolean = false,
    contentWeighted: Boolean = false,
    rotateLabels: Boolean = false,
) {
    if (tabs.isEmpty()) return
    val safeSelectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    if (contentWeighted) {
        val style = MaterialTheme.typography.labelLarge
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val textWidths = remember(tabs, style, density) {
            tabs.map { measurer.measure(AnnotatedString(it), style, softWrap = false).size.width.toFloat() }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val widthPx = with(density) { maxWidth.toPx() }
                val paddingPx = with(density) { 12.dp.toPx() }
                val textTotal = textWidths.sum().coerceAtLeast(1f)
                val scale = ((widthPx - paddingPx * tabs.size).coerceAtLeast(1f) / textTotal).coerceIn(0.65f, 1f)
                val widths = textWidths.map { it * scale + paddingPx }
                Row(Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, title ->
                        val selected = safeSelectedIndex == index
                        Tab(
                            selected = selected,
                            onClick = { onTabSelected(index) },
                            modifier = Modifier.weight(widths[index].coerceAtLeast(1f)),
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                    if (rotateLabels) {
                                        RotatableGlyphText(
                                            text = title,
                                            style = style.copy(fontSize = style.fontSize * scale),
                                        )
                                    } else {
                                        Text(
                                            title,
                                            style = style.copy(fontSize = style.fontSize * scale),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth().height(2.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    } else if (scrollable) {
        ScrollableTabRow(
            selectedTabIndex = safeSelectedIndex,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 8.dp,
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = safeSelectedIndex == index,
                    onClick = { onTabSelected(index) },
                    text = {
                        if (rotateLabels) {
                            RotatableGlyphText(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    },
                )
            }
        }
    } else {
        TabRow(
            selectedTabIndex = safeSelectedIndex,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = safeSelectedIndex == index,
                    onClick = { onTabSelected(index) },
                    text = {
                        if (rotateLabels) {
                            RotatableGlyphText(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    },
                )
            }
        }
    }
}

/**
 * Horizontal stat progress bar (HP / MP / SP / EXP).
 */
@Composable
fun HvStatBar(
    label: String,
    current: Long,
    max: Long,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$current / $max", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(2.dp))
        androidx.compose.material3.LinearProgressIndicator(
            progress = { if (max > 0) (current.toFloat() / max).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = color,
            trackColor = color.copy(alpha = 0.2f),
        )
    }
}

/**
 * Section list item — a clickable row with leading icon slot, title, subtitle, and trailing content.
 */
@Composable
fun HvListItem(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

package com.hv.pocket.feature.battle.presentation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.rotation.rotateViewportWithDevice
import com.hv.pocket.feature.battle.data.BattleRiddleData
import com.hv.pocket.feature.battle.data.BattleRiddleOption
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 彩虹小马参考图与中英文名称目录（源自 HV 彩虹小马参考脚本）。
 */
data class PonyInfo(
    val enName: String,
    val zhName: String,
    @DrawableRes val drawableRes: Int,
)

object PonyCatalog {
    val ALL: List<PonyInfo> = listOf(
        PonyInfo("Twilight Sparkle", "紫悦", R.drawable.pony_twilight_sparkle),
        PonyInfo("Rarity", "珍奇", R.drawable.pony_rarity),
        PonyInfo("Fluttershy", "柔柔", R.drawable.pony_fluttershy),
        PonyInfo("Rainbow Dash", "云宝", R.drawable.pony_rainbow_dash),
        PonyInfo("Pinkie Pie", "碧琪", R.drawable.pony_pinkie_pie),
        PonyInfo("Applejack", "苹果嘉儿", R.drawable.pony_applejack),
    )

    fun find(name: String): PonyInfo? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        return ALL.firstOrNull { trimmed.equals(it.enName, ignoreCase = true) }
            ?: ALL.firstOrNull { trimmed.contains(it.enName, ignoreCase = true) }
            ?: ALL.firstOrNull { trimmed.contains(it.zhName) }
    }
}

/**
 * 实时倒计时角标（默认 30 秒，≤10 秒切为红色警示，供战斗弹窗、测试页与全屏看图共用）。
 */
@Composable
private fun RiddleCountdownBadge(
    remainingSec: Int,
    modifier: Modifier = Modifier,
) {
    if (remainingSec < 0) return
    val urgent = remainingSec <= 10
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (urgent) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = modifier,
    ) {
        Text(
            text = "${remainingSec}s",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (urgent) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun rememberRiddleCountdown(riddle: BattleRiddleData?): Int {
    val initial = riddle?.remainingSeconds ?: -1
    var remainingSec by remember(riddle) { mutableIntStateOf(initial) }
    LaunchedEffect(riddle) {
        var cur = riddle?.remainingSeconds ?: return@LaunchedEffect
        remainingSec = cur
        while (cur > 0) {
            delay(1_000L)
            cur -= 1
            remainingSec = cur
        }
    }
    return remainingSec
}

/**
 * 小马答题倒计时红框闪烁修饰符（不拦截任何触摸事件）：
 * - 剩余 10..6 秒：中速红框呼吸闪烁（半周期 520ms，4dp）
 * - 剩余 5..4 秒：较快急促闪烁（半周期 260ms，6dp）
 * - 剩余 3..1 秒：极速高频红框闪烁（半周期 130ms，8dp + 边缘红晕）
 * - 0 秒：常亮红框警示
 */
@Composable
private fun Modifier.riddleUrgencyBorder(remainingSec: Int): Modifier {
    if (remainingSec < 0 || remainingSec > 10) return this
    val tier = when {
        remainingSec == 0 -> 4
        remainingSec <= 3 -> 3
        remainingSec <= 5 -> 2
        else -> 1
    }
    val pulseAlpha: Float = if (tier == 4) {
        0.85f
    } else {
        androidx.compose.runtime.key(tier) {
            val (minA, maxA, halfDurationMs) = when (tier) {
                3 -> Triple(0.28f, 1.0f, 130)
                2 -> Triple(0.22f, 0.92f, 260)
                else -> Triple(0.14f, 0.72f, 520)
            }
            val transition = rememberInfiniteTransition(label = "riddleUrgencyTier$tier")
            val animated by transition.animateFloat(
                initialValue = minA,
                targetValue = maxA,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = halfDurationMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "riddleUrgencyAlpha$tier",
            )
            animated
        }
    }
    val borderWidthDp = when (tier) {
        3 -> 8.dp
        2 -> 6.dp
        4 -> 6.dp
        else -> 4.dp
    }
    val glowAlpha = pulseAlpha * when (tier) {
        3 -> 0.28f
        2 -> 0.18f
        else -> 0.10f
    }
    return this.drawWithContent {
        drawContent()
        val strokePx = borderWidthDp.toPx()
        val half = strokePx / 2f
        val alertRed = Color(0xFFFF1744)
        // 外层柔和红晕边
        val glowPx = strokePx * 2.2f
        drawRect(
            color = alertRed.copy(alpha = glowAlpha),
            topLeft = Offset(glowPx / 2f, glowPx / 2f),
            size = Size(size.width - glowPx, size.height - glowPx),
            style = Stroke(width = glowPx),
        )
        // 核心闪烁红框
        drawRect(
            color = alertRed.copy(alpha = pulseAlpha),
            topLeft = Offset(half, half),
            size = Size(size.width - strokePx, size.height - strokePx),
            style = Stroke(width = strokePx),
        )
    }
}

/**
 * 战斗中触发小马验证（Riddlemaster）时弹出的完整交互界面。
 * 严格由玩家本人观察验证图与参考图后手动勾选并提交答案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiddlemasterDialog(
    riddle: BattleRiddleData?,
    imageBytes: ByteArray?,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onSubmit: (Set<String>) -> Unit,
    onReloadImage: () -> Unit = {},
    onRefresh: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val remainingSec = rememberRiddleCountdown(riddle)
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .rotateViewportWithDevice()
                .riddleUrgencyBorder(remainingSec),
            topBar = {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.battle_riddle_title)) },
                    actions = {
                        RiddleCountdownBadge(
                            remainingSec = remainingSec,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        IconButton(
                            onClick = {
                                if (imageBytes == null && !riddle?.imageUrl.isNullOrBlank() && remainingSec != 0) {
                                    onReloadImage()
                                } else {
                                    onRefresh()
                                }
                            },
                            enabled = !isLoading && !isSubmitting,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.common_refresh),
                            )
                        }
                    },
                )
            },
        ) { ip ->
            RiddlemasterContent(
                riddle = riddle,
                imageBytes = imageBytes,
                demoBitmap = null,
                remainingSec = remainingSec,
                isLoading = isLoading,
                isSubmitting = isSubmitting,
                feedbackBanner = null,
                onSubmit = onSubmit,
                onRetryImage = onReloadImage,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ip)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * 可复用的小马验证内容区（供战斗弹窗与调试测试菜单共用）。
 * 标题统一放在外层页面顶栏；底部提交按钮固定可见，无需下滑即可一眼看到。
 */
@Composable
fun RiddlemasterContent(
    riddle: BattleRiddleData?,
    imageBytes: ByteArray?,
    demoBitmap: ImageBitmap? = null,
    remainingSec: Int = -1,
    isLoading: Boolean = false,
    isSubmitting: Boolean = false,
    feedbackBanner: String? = null,
    onSubmit: (Set<String>) -> Unit,
    onRetryImage: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val decodedBitmap: ImageBitmap? = remember(imageBytes) {
        imageBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val displayBitmap = decodedBitmap ?: demoBitmap

    // 与 HV 彩虹小马脚本一致的图像调节参数（与全屏视图共享）
    var scale by remember(riddle, demoBitmap) { mutableFloatStateOf(1f) }
    var rotation by remember(riddle, demoBitmap) { mutableFloatStateOf(0f) }
    var contrast by remember(riddle, demoBitmap) { mutableFloatStateOf(1.2f) }
    var offsetX by remember(riddle, demoBitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(riddle, demoBitmap) { mutableFloatStateOf(0f) }
    var selectedValues by remember(riddle) { mutableStateOf<Set<String>>(emptySet()) }
    var showFullscreenImage by remember { mutableStateOf(false) }

    val contrastFilter = remember(contrast) {
        ColorFilter.colorMatrix(buildContrastColorMatrix(contrast))
    }

    val resetView = {
        scale = 1f
        rotation = 0f
        contrast = 1.2f
        offsetX = 0f
        offsetY = 0f
    }

    if (showFullscreenImage) {
        RiddleFullscreenImageDialog(
            displayBitmap = displayBitmap,
            imageUrl = riddle?.imageUrl,
            remainingSec = remainingSec,
            scale = scale,
            rotation = rotation,
            contrast = contrast,
            offsetX = offsetX,
            offsetY = offsetY,
            contrastFilter = contrastFilter,
            onTransform = { panX, panY, zoom, rotateDelta ->
                scale = (scale * zoom).coerceIn(0.5f, 4.0f)
                rotation = ((rotation + rotateDelta + 180f) % 360f + 360f) % 360f - 180f
                offsetX = (offsetX + panX).coerceIn(-800f, 800f)
                offsetY = (offsetY + panY).coerceIn(-800f, 800f)
            },
            onContrastChange = { contrast = it },
            onResetView = resetView,
            onDismiss = { showFullscreenImage = false },
        )
    }

    val options = riddle?.options.orEmpty()
    val isLandscape = LocalIsLandscape.current

    val imageBox: @Composable (Modifier) -> Unit = { boxMod ->
        Box(
            modifier = boxMod
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1F1D24))
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 4.0f)
                        offsetX = (offsetX + pan.x).coerceIn(-500f, 500f)
                        offsetY = (offsetY + pan.y).coerceIn(-500f, 500f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            RiddleImageLayer(
                displayBitmap = displayBitmap,
                imageUrl = riddle?.imageUrl,
                isLoading = isLoading,
                scale = scale,
                rotation = rotation,
                offsetX = offsetX,
                offsetY = offsetY,
                contrastFilter = contrastFilter,
                onRetryImage = onRetryImage,
            )

            // 右上角：全屏查看 + 重置视图
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalIconButton(
                    onClick = { showFullscreenImage = true },
                    enabled = displayBitmap != null || !riddle?.imageUrl.isNullOrBlank(),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fullscreen,
                        contentDescription = stringResource(R.string.battle_riddle_fullscreen),
                        modifier = Modifier.size(18.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = resetView,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = stringResource(R.string.battle_riddle_reset_view),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 左下角手势提示
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.battle_riddle_gesture_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }

    val controlsCard: @Composable () -> Unit = {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                RiddleSliderRow(
                    label = stringResource(R.string.battle_riddle_rotate),
                    valueText = "${rotation.roundToInt()}°",
                    value = rotation,
                    valueRange = -180f..180f,
                    onValueChange = { rotation = it },
                )
                RiddleSliderRow(
                    label = stringResource(R.string.battle_riddle_zoom),
                    valueText = String.format(Locale.US, "%.1fx", scale),
                    value = scale,
                    valueRange = 0.5f..3.5f,
                    onValueChange = { scale = it },
                )
                RiddleSliderRow(
                    label = stringResource(R.string.battle_riddle_contrast),
                    valueText = String.format(Locale.US, "%.1f", contrast),
                    value = contrast,
                    valueRange = 1.0f..2.5f,
                    onValueChange = { contrast = it },
                )
            }
        }
    }

    val optionsList: @Composable () -> Unit = {
        if (options.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEach { option ->
                    val checked = option.value in selectedValues
                    RiddleOptionCard(
                        option = option,
                        checked = checked,
                        enabled = !isSubmitting && !isLoading && (checked || selectedValues.size < 3),
                        onToggle = {
                            selectedValues = if (checked) {
                                selectedValues - option.value
                            } else if (selectedValues.size < 3) {
                                selectedValues + option.value
                            } else {
                                selectedValues
                            }
                        },
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.battle_riddle_no_options),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val submitButton: @Composable () -> Unit = {
        Button(
            onClick = { onSubmit(selectedValues) },
            enabled = selectedValues.size in 1..3 && !isSubmitting && !isLoading && options.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = if (selectedValues.isEmpty()) {
                    stringResource(R.string.battle_riddle_submit)
                } else {
                    stringResource(R.string.battle_riddle_submit_count, selectedValues.size)
                },
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    if (isLandscape) {
        // 横屏双列布局：左侧（对应竖屏上半部分）= 验证图 + 确认按钮；右侧（对应下半部分）= 图片调节面板 + 小马选项
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!feedbackBanner.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = feedbackBanner,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                imageBox(Modifier.weight(1f))
                submitButton()
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                controlsCard()
                optionsList()
            }
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!feedbackBanner.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = feedbackBanner,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                imageBox(Modifier.height(185.dp))
                controlsCard()
                optionsList()
            }
            submitButton()
        }
    }
}

@Composable
private fun RiddleImageLayer(
    displayBitmap: ImageBitmap?,
    imageUrl: String?,
    isLoading: Boolean,
    scale: Float,
    rotation: Float,
    offsetX: Float,
    offsetY: Float,
    contrastFilter: ColorFilter,
    onRetryImage: (() -> Unit)? = null,
) {
    val imgModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationZ = rotation
            translationX = offsetX
            translationY = offsetY
        }

    when {
        isLoading && displayBitmap == null -> {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
        }
        displayBitmap != null -> {
            Image(
                bitmap = displayBitmap,
                contentDescription = stringResource(R.string.battle_riddle_title),
                contentScale = ContentScale.Fit,
                colorFilter = contrastFilter,
                modifier = imgModifier,
            )
        }
        !imageUrl.isNullOrBlank() && onRetryImage != null -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.battle_riddle_no_image),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                )
                androidx.compose.material3.FilledTonalButton(onClick = onRetryImage) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.common_refresh), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        !imageUrl.isNullOrBlank() -> {
            AsyncImage(
                model = imageUrl,
                contentDescription = stringResource(R.string.battle_riddle_title),
                contentScale = ContentScale.Fit,
                colorFilter = contrastFilter,
                modifier = imgModifier,
            )
        }
        else -> {
            Text(
                text = stringResource(R.string.battle_riddle_no_image),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
    }
}

/**
 * 验证图全屏查看弹窗：支持单指拖动、双指缩放与双指旋转；
 * 顶部单行集成对比度调节条 + 重置 + 退出全屏，既完全避免底部系统手势条遮挡/冲突，又让下方整屏用于看图。
 */
@Composable
private fun RiddleFullscreenImageDialog(
    displayBitmap: ImageBitmap?,
    imageUrl: String?,
    remainingSec: Int,
    scale: Float,
    rotation: Float,
    contrast: Float,
    offsetX: Float,
    offsetY: Float,
    contrastFilter: ColorFilter,
    onTransform: (panX: Float, panY: Float, zoom: Float, rotateDelta: Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onResetView: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .rotateViewportWithDevice()
                .background(Color(0xFF0E0D12))
                .riddleUrgencyBorder(remainingSec),
        ) {
            // 顶部控制栏：对比度调节条 + 重置 + 退出全屏（位于顶部安全区，绝不被底部手势条遮挡）
            Surface(
                color = Color(0xE618171F),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RiddleCountdownBadge(remainingSec = remainingSec)
                    Box(modifier = Modifier.weight(1f)) {
                        RiddleSliderRow(
                            label = stringResource(R.string.battle_riddle_contrast),
                            valueText = String.format(Locale.US, "%.1f", contrast),
                            value = contrast,
                            valueRange = 1.0f..2.5f,
                            onValueChange = onContrastChange,
                            labelColor = Color.White.copy(alpha = 0.9f),
                            valueColor = Color.White,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onResetView,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = stringResource(R.string.battle_riddle_reset_view),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.battle_riddle_exit_fullscreen),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 下方整屏手势看图区（单指平移 / 双指缩放 / 双指旋转）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, rotateDelta ->
                            onTransform(pan.x, pan.y, zoom, rotateDelta)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                RiddleImageLayer(
                    displayBitmap = displayBitmap,
                    imageUrl = imageUrl,
                    isLoading = false,
                    scale = scale,
                    rotation = rotation,
                    offsetX = offsetX,
                    offsetY = offsetY,
                    contrastFilter = contrastFilter,
                )
            }
        }
    }
}

@Composable
private fun RiddleSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            modifier = Modifier.width(46.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .height(26.dp),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = valueColor,
            modifier = Modifier.width(40.dp),
        )
    }
}

@Composable
private fun RiddleOptionCard(
    option: BattleRiddleOption,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val isZh = LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true
    val pony = remember(option.ponyNameEn, option.label) {
        PonyCatalog.find(option.ponyNameEn) ?: PonyCatalog.find(option.label)
    }
    val containerColor = if (checked) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val borderColor = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (checked) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = if (enabled) { _ -> onToggle() } else null,
            )

            // 小马参考图缩略图
            if (pony != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Image(
                        painter = painterResource(pony.drawableRes),
                        contentDescription = if (isZh) "${pony.zhName} (${pony.enName})" else pony.enName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    )
                }
            }

            // 选项编号 + 中英文小马名
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = option.value,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    val primaryName = if (isZh) {
                        pony?.zhName ?: option.label
                    } else {
                        pony?.enName ?: option.ponyNameEn.ifBlank { option.label }
                    }
                    Text(
                        text = primaryName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isZh) {
                    Text(
                        text = pony?.enName ?: option.ponyNameEn.ifBlank { option.label },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun buildContrastColorMatrix(contrast: Float): ColorMatrix {
    val translate = (-0.5f * contrast + 0.5f) * 255f
    return ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}

/**
 * 合成离线调试用的三小马题目图（随机抽取 3 只小马，允许重复，带轻微旋转与位移）。
 */
private fun buildDebugCompositePonyBitmap(context: Context, ponies: List<PonyInfo>): ImageBitmap {
    val width = 660
    val height = 280
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    // 浅暖灰底色 + 轻微干扰线，模拟验证图观感
    canvas.drawColor(android.graphics.Color.rgb(228, 222, 206))
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 3f
        color = android.graphics.Color.argb(45, 92, 13, 17)
    }
    repeat(10) {
        canvas.drawLine(
            Random.nextFloat() * width,
            Random.nextFloat() * height,
            Random.nextFloat() * width,
            Random.nextFloat() * height,
            linePaint,
        )
    }

    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val slotWidth = width / 3f
    ponies.take(3).forEachIndexed { idx, pony ->
        val src = BitmapFactory.decodeResource(context.resources, pony.drawableRes) ?: return@forEachIndexed
        val cx = slotWidth * idx + slotWidth / 2f + Random.nextFloat() * 16f - 8f
        val cy = height / 2f + Random.nextFloat() * 24f - 12f
        val angle = Random.nextFloat() * 50f - 25f
        val targetSize = 176f
        val ratio = minOf(targetSize / src.width.coerceAtLeast(1), targetSize / src.height.coerceAtLeast(1))
        val drawW = src.width * ratio
        val drawH = src.height * ratio
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angle)
        canvas.drawBitmap(src, null, RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f), imgPaint)
        canvas.restore()
    }
    return bmp.asImageBitmap()
}

private data class DebugRiddleQuestion(
    val riddle: BattleRiddleData,
    val shownPonies: List<PonyInfo>,
    val answerValues: Set<String>,
    val compositeBitmap: ImageBitmap,
)

/**
 * 离线调试测试页：小马答题测试（由版本号调试菜单进入）。
 * 每次进入随机生成一张含 3 只小马（可重复）的合成题图，并提供 5 个多选选项供本地测试。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugRiddleTestScreen(
    navController: NavController,
    settingsViewModel: com.hv.pocket.feature.settings.presentation.SettingsViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val context = LocalContext.current
    val alertPlayer = remember(context) {
        com.hv.pocket.core.system.AlertFeedbackPlayer(context.applicationContext)
    }
    LaunchedEffect(Unit) {
        if (settingsViewModel.prefs.value.battleRiddleAlert) {
            alertPlayer.alertRiddle()
        }
    }
    val question = remember {
        // 每张图随机 3 只小马（允许重复），下方展示原版全部 6 个固定选项（ts/ra/fs/rd/pp/aj）
        val shown = List(3) { PonyCatalog.ALL.random() }
        val distinctShown = shown.distinctBy { it.enName }
        val codes = listOf("ts", "ra", "fs", "rd", "pp", "aj")
        val options = PonyCatalog.ALL.mapIndexed { idx, pony ->
            BattleRiddleOption(
                value = codes.getOrElse(idx) { ('a' + idx).toString() },
                label = pony.enName,
                ponyNameEn = pony.enName,
                fieldName = "riddleanswer[]",
            )
        }
        val answerValues = options
            .filter { opt -> distinctShown.any { it.enName == opt.ponyNameEn } }
            .map { it.value }
            .toSet()
        DebugRiddleQuestion(
            riddle = BattleRiddleData(
                options = options,
                remainingSeconds = 30,
                isDebugDemo = true,
            ),
            shownPonies = shown,
            answerValues = answerValues,
            compositeBitmap = buildDebugCompositePonyBitmap(context, shown),
        )
    }

    val isZh = LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true
    var feedback by remember { mutableStateOf<String?>(null) }
    val remainingSec = rememberRiddleCountdown(question.riddle)
    val correctTemplate = stringResource(R.string.debug_riddle_correct)
    val wrongTemplate = stringResource(R.string.debug_riddle_wrong)
    val containsTemplate = stringResource(R.string.battle_riddle_debug_contains)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .riddleUrgencyBorder(remainingSec),
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.debug_enter_test_riddle)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                actions = {
                    RiddleCountdownBadge(
                        remainingSec = remainingSec,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { ip ->
        RiddlemasterContent(
            riddle = question.riddle,
            imageBytes = null,
            demoBitmap = question.compositeBitmap,
            remainingSec = remainingSec,
            isLoading = false,
            isSubmitting = false,
            feedbackBanner = feedback,
            onSubmit = { selectedVals ->
                val sep = if (isZh) "、" else ", "
                val chosenText = question.riddle.options
                    .filter { it.value in selectedVals }
                    .joinToString(sep) { opt ->
                        val p = PonyCatalog.find(opt.ponyNameEn)
                        if (p != null) "${opt.value}.${if (isZh) p.zhName else p.enName}" else opt.value
                    }
                val answerText = question.riddle.options
                    .filter { it.value in question.answerValues }
                    .joinToString(sep) { opt ->
                        val p = PonyCatalog.find(opt.ponyNameEn)
                        if (p != null) "${opt.value}.${if (isZh) p.zhName else p.enName}" else opt.value
                    }
                val shownSummary = question.shownPonies.joinToString(" + ") { if (isZh) it.zhName else it.enName }
                val containsSuffix = String.format(containsTemplate, shownSummary)
                feedback = if (selectedVals == question.answerValues) {
                    String.format(correctTemplate, "$chosenText$containsSuffix")
                } else {
                    String.format(wrongTemplate, chosenText, "$answerText$containsSuffix")
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(ip)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

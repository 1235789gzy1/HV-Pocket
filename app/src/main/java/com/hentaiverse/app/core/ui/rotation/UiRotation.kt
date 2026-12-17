package com.hentaiverse.app.core.ui.rotation

import android.content.Context
import android.database.ContentObserver
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

/**
 * 相机式「锁定竖屏 + 控件原地旋转（Counter-rotating UI）」的全局状态：
 * - [LocalUiRotationState]：平滑插值后的旋转角度（单位：度），在 `graphicsLayer` 阶段读取，动画期间零重组。
 * - [LocalUiRotationTarget]：离散目标角度（`0 / 90 / -90 / 180`），用于弹窗宽高约束交换等布局适配。
 */
val LocalUiRotationState = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }
val LocalUiRotationTarget = compositionLocalOf { 0 }

/**
 * 监听系统「自动旋转」开关与设备物理重力方向，输出平滑的 UI 反向旋转角度：
 * - 仅在 [enabled] 为 true **且** 系统自动旋转开启（`ACCELEROMETER_ROTATION == 1`）时启用传感器；
 * - 关闭任一开关时立即停用传感器并平滑回正到 0°；
 * - 使用 ±30° 迟滞区间避免 45° 斜握时抖动，并通过最短路径插值避免 270° 绕圈。
 */
@Composable
fun rememberDeviceUiRotation(enabled: Boolean): Pair<State<Float>, Int> {
    val context = LocalContext.current
    var systemAutoRotate by remember(context) {
        mutableStateOf(isSystemAutoRotateEnabled(context))
    }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            onDispose { }
        } else {
            systemAutoRotate = isSystemAutoRotateEnabled(context)
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    systemAutoRotate = isSystemAutoRotateEnabled(context)
                }
            }
            val uri = Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION)
            runCatching {
                context.contentResolver.registerContentObserver(uri, false, observer)
            }
            onDispose {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }

    var snappedSensorDeg by remember { mutableIntStateOf(0) }
    var continuousTargetDeg by remember { mutableFloatStateOf(0f) }

    val active = enabled && systemAutoRotate

    DisposableEffect(context, active) {
        if (!active) {
            snappedSensorDeg = 0
            continuousTargetDeg = nearestTargetAngle(continuousTargetDeg, 0f)
            onDispose { }
        } else {
            val listener = object : OrientationEventListener(context, SensorManager.SENSOR_DELAY_UI) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    val nextSnapped = snapOrientationWithHysteresis(orientation, snappedSensorDeg)
                    if (nextSnapped != snappedSensorDeg) {
                        snappedSensorDeg = nextSnapped
                        val desiredUiDeg = sensorToUiRotation(nextSnapped).toFloat()
                        continuousTargetDeg = nearestTargetAngle(continuousTargetDeg, desiredUiDeg)
                    }
                }
            }
            if (listener.canDetectOrientation()) {
                listener.enable()
            }
            onDispose {
                listener.disable()
            }
        }
    }

    val discreteUiTarget = if (active) sensorToUiRotation(snappedSensorDeg) else 0
    val animatedAngle = animateFloatAsState(
        targetValue = continuousTargetDeg,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "ui_in_place_rotation",
    )
    return animatedAngle to discreteUiTarget
}

/**
 * 控件原地旋转修饰符：在渲染层（`graphicsLayer`）原地旋转图标、按钮、徽章等控件，
 * 保持布局位置不变且旋转动画过程不触发 Compose 重组。
 */
fun Modifier.rotateWithDevice(): Modifier = composed {
    val angleState = LocalUiRotationState.current
    graphicsLayer {
        val deg = angleState.value
        if (deg != 0f) {
            rotationZ = deg
        }
    }
}

/**
 * 中间内容区视口旋转修饰符（锁定竖屏下的相机式内容旋转）：
 * - 当设备横握（±90°）时，将父容器给的（窄×高）约束交换为（宽×矮）交给子内容测量，
 *   居中放置后再旋转 ±90°，使中间内容区精准填满原视口且以真正的横屏双列方向阅读与滚动；
 * - 动画过程完全在 `graphicsLayer` 阶段完成，零系统黑屏闪烁。
 */
fun Modifier.rotateViewportWithDevice(active: Boolean = true): Modifier = composed {
    if (!active) return@composed this
    val targetDeg = LocalUiRotationTarget.current
    val isSideways = abs(targetDeg) == 90
    val isRotated = targetDeg != 0

    // 修复 Compose 1.7 Scrollable 在旋转 graphicsLayer 内抬手惯性（fling）使用未旋转屏幕坐标导致的诡异回弹：
    // 在旋转后的本地坐标系内用 VelocityTracker 采集真实本地滑动速度，并在 onPreFling 中替换掉错误的屏幕速度。
    val localVelocityTracker = remember { VelocityTracker() }
    val latestRotated = androidx.compose.runtime.rememberUpdatedState(isRotated)
    val flingFixConnection = remember {
        object : NestedScrollConnection {
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!latestRotated.value) return Velocity.Zero
                val trueVel = localVelocityTracker.calculateVelocity()
                val trueX = trueVel.x.coerceIn(-8000f, 8000f)
                val trueY = trueVel.y.coerceIn(-8000f, 8000f)
                // Scrollable 实际使用 (available - consumed)，返回 (available - true) 即可让其按真实本地速度惯性滚动
                val consumeX = if (available.x != 0f) available.x - trueX else 0f
                val consumeY = if (available.y != 0f) available.y - trueY else 0f
                return Velocity(consumeX, consumeY)
            }
        }
    }

    this
        .layout { measurable, constraints ->
            val childConstraints = if (isSideways) {
                Constraints(
                    minWidth = constraints.minHeight,
                    maxWidth = constraints.maxHeight,
                    minHeight = constraints.minWidth,
                    maxHeight = constraints.maxWidth,
                )
            } else {
                constraints
            }
            val placeable = measurable.measure(childConstraints)
            val layoutWidth = constraints.maxWidth
            val layoutHeight = constraints.maxHeight
            layout(layoutWidth, layoutHeight) {
                val x = (layoutWidth - placeable.width) / 2
                val y = (layoutHeight - placeable.height) / 2
                placeable.place(x, y)
            }
        }
        .graphicsLayer {
            // 中间整块视口直接瞬切到目标角度，不做突兀的整屏旋转门动画（仅外围小图标/文字保留平滑自转）
            val deg = targetDeg.toFloat()
            if (deg != 0f) {
                rotationZ = deg
            }
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    if (change.pressed && !change.previousPressed) {
                        localVelocityTracker.resetTracking()
                    }
                    if (change.pressed) {
                        localVelocityTracker.addPosition(change.uptimeMillis, change.position)
                    }
                }
            }
        }
        .nestedScroll(flingFixConnection)
}

/**
 * 弹窗整体旋转修饰符：当设备横握（±90°）时交换测量约束的宽高，使横屏内容在竖屏窗口内完整呈现不裁切，
 * 再通过 `graphicsLayer` 平滑旋转到对应方向。
 */
fun Modifier.rotateDialogWithDevice(): Modifier = composed {
    val targetDeg = LocalUiRotationTarget.current
    val isSideways = abs(targetDeg) == 90
    this
        .layout { measurable, constraints ->
            val maxSidewaysWidth = 560.dp.roundToPx()
            val childConstraints = if (isSideways) {
                val targetMaxW = if (constraints.hasBoundedHeight) {
                    constraints.maxHeight.coerceAtMost(maxSidewaysWidth)
                } else {
                    maxSidewaysWidth
                }
                Constraints(
                    minWidth = constraints.minHeight.coerceAtMost(targetMaxW),
                    maxWidth = targetMaxW,
                    minHeight = constraints.minWidth.coerceAtMost(constraints.maxWidth),
                    maxHeight = constraints.maxWidth,
                )
            } else {
                constraints
            }
            val placeable = measurable.measure(childConstraints)
            val layoutWidth = if (isSideways) placeable.height else placeable.width
            val layoutHeight = if (isSideways) placeable.width else placeable.height
            layout(layoutWidth, layoutHeight) {
                val x = (layoutWidth - placeable.width) / 2
                val y = (layoutHeight - placeable.height) / 2
                placeable.place(x, y)
            }
        }
        .graphicsLayer {
            // 中间整块视口直接瞬切到目标角度，不做突兀的整屏旋转门动画（仅外围小图标/文字保留平滑自转）
            val deg = targetDeg.toFloat()
            if (deg != 0f) {
                rotationZ = deg
            }
        }
}

/**
 * 逐字原地旋转文本（竖屏横排，横握时每个汉字原地转 ±90° 变为竖排纵书，不撑高栏位）：
 * - 竖屏（0°）：正常单行文本；
 * - 倒置（180°）：整词旋转 180°；
 * - 横握（±90°）且包含中文：拆成单字各自原地旋转，并根据左横/右横方向自动排布字序，
 *   保证无论哪侧横握，阅读方向始终是「从上到下」；纯英文则保持整词旋转。
 */
@Composable
fun RotatableGlyphText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
) {
    val targetDeg = LocalUiRotationTarget.current
    val isSideways = abs(targetDeg) == 90
    val hasCjk = remember(text) { text.any { it.code in 0x4E00..0x9FFF } }

    if (!isSideways || !hasCjk) {
        Text(
            text = text,
            color = color,
            style = style,
            fontWeight = fontWeight,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.rotateWithDevice(),
        )
    } else {
        // +90°（逆时针横握，顶边在左）：竖屏坐标右侧=视觉上方，故字序反转使首字在上；
        // -90°（顺时针横握，顶边在右）：竖屏坐标左侧=视觉上方，故字序正序使首字在上。
        val chars = remember(text, targetDeg) {
            val list = text.toList()
            if (targetDeg == 90) list.reversed() else list
        }
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chars.forEach { ch ->
                Text(
                    text = ch.toString(),
                    color = color,
                    style = style,
                    fontWeight = fontWeight,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.rotateWithDevice(),
                )
            }
        }
    }
}

/**
 * 支持跟随设备方向整体原地旋转的通用弹窗容器。
 * 适合替代 `Dialog` 或包裹需要整体旋转的自定义弹窗内容。
 */
@Composable
fun RotatableDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val targetDeg = LocalUiRotationTarget.current
    val isSideways = abs(targetDeg) == 90
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            usePlatformDefaultWidth = if (isSideways) false else properties.usePlatformDefaultWidth,
        ),
    ) {
        Box(
            modifier = Modifier
                .then(if (isSideways) Modifier.fillMaxSize().padding(16.dp) else Modifier)
                .rotateDialogWithDevice(),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.widthIn(min = 280.dp, max = 520.dp)) {
                content()
            }
        }
    }
}

/** 读取 Android 系统「自动旋转屏幕」开关状态。 */
internal fun isSystemAutoRotateEnabled(context: Context): Boolean = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
}.getOrDefault(false)

/**
 * 带迟滞区间的方向吸附（AOSP Camera 同款逻辑）：
 * 只有偏离当前吸附角度超过 60°（即 45° 边界 + 15° 迟滞）才切换到新象限。
 */
internal fun snapOrientationWithHysteresis(orientationDeg: Int, currentSnapped: Int): Int {
    val normalized = ((orientationDeg % 360) + 360) % 360
    val diff = abs(normalized - currentSnapped).let { d -> if (d > 180) 360 - d else d }
    if (diff < 60) return currentSnapped
    return (((normalized + 45) / 90) * 90) % 360
}

/**
 * Android `OrientationEventListener` 物理角度 → Compose `rotationZ` UI 反向补偿角度：
 * - 0°（正常竖屏）→ 0°
 * - 90°（手机顺时针旋转 90°，左侧朝上）→ -90°（控件逆时针转 90° 保持正向）
 * - 180°（手机倒置）→ 180°
 * - 270°（手机逆时针旋转 90°，右侧朝上）→ +90°（控件顺时针转 90° 保持正向）
 */
internal fun sensorToUiRotation(snappedSensorDeg: Int): Int = when (((snappedSensorDeg % 360) + 360) % 360) {
    90 -> -90
    180 -> 180
    270 -> 90
    else -> 0
}

/** 计算从 [current] 到目标角度 [desired] 的最短连续路径目标值（±180° 内）。 */
internal fun nearestTargetAngle(current: Float, desired: Float): Float {
    var delta = (desired - current) % 360f
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    return current + delta
}

package com.hv.pocket.feature.battle.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.layout.adaptiveItems
import com.hv.pocket.core.ui.rotation.rotateWithDevice
import com.hv.pocket.feature.battle.data.BattleDamagePopup
import com.hv.pocket.feature.battle.data.BattleEffect
import com.hv.pocket.feature.battle.data.BattleEnemy
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.data.BattlePage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 怪物列表展示样式扩展点。
 *
 * 与 [BattleLogLayoutStyle] 保持一致的解耦设计：
 * 后续新增网格卡片、精简条形或头像式怪物列表时，仅需扩展此枚举并在 [BattleEnemyListHost] 中新增分支。
 */
enum class EnemyListLayoutStyle {
    /** 默认：紧凑卡片列表（带三围条、状态图标与受击跳字动画）。 */
    COMPACT_CARDS,
}

private val ENEMY_HP_COLOR = Color(0xFF4CAF50)
private val ENEMY_MP_COLOR = Color(0xFF2196F3)
private val ENEMY_SP_COLOR = Color(0xFFF44336)
private val ENEMY_ELITE_GOLD = Color(0xFFFFB300)

/**
 * 解耦的怪物列表宿主组件：
 * - 统一承载列表样式切换（[layoutStyle]）；
 * - 支持目标选中高亮（供半自动规则系统按选中怪物判定状态）；
 * - 集成受击抖动与伤害跳字动画（参考 `HV打击效果和伤害数字.user.js`）。
 */
@Composable
fun BattleEnemyListHost(
    page: BattlePage,
    buffDisplay: String,
    aiming: Boolean,
    selectedTargetIndex: Int?,
    hitPopups: List<BattleDamagePopup>,
    friendshipCannonEvent: FriendshipCannonEvent? = null,
    onFriendshipCannonConsumed: (Long) -> Unit = {},
    showHitEffects: Boolean = true,
    showMonsterHp: Boolean = true,
    shortenMonsterHpBars: Boolean = true,
    isActionBusy: Boolean = false,
    pauseHoldSignal: Long = 0L,
    showFriendlySelfAction: Boolean,
    onCastFriendlySelf: () -> Unit,
    onEnemyClick: (BattleEnemy) -> Unit,
    onEffectClick: (BattleEffect) -> Unit = {},
    layoutStyle: EnemyListLayoutStyle = EnemyListLayoutStyle.COMPACT_CARDS,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isLandscape = LocalIsLandscape.current
    val enemyBounds = remember { mutableMapOf<Int, Rect>() }
    var listCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var holdActive by remember { mutableStateOf(false) }
    var holdTargetIndex by remember { mutableStateOf<Int?>(null) }
    var holdRootPos by remember { mutableStateOf<Offset?>(null) }

    val latestEnemies by rememberUpdatedState(page.enemies)
    val latestBusy by rememberUpdatedState(isActionBusy)
    val latestOnEnemyClick by rememberUpdatedState(onEnemyClick)

    // 本回合被打死（已从敌人列表消失）的怪物：仍要播放跳字特效，
    // 否则「一下秒杀」会吞掉全部伤害数字。位置取其消失前的最后已知坐标。
    val orphanPopups = if (!showHitEffects) {
        emptyList()
    } else {
        hitPopups.filter { hit ->
            page.enemies.none { enemy ->
                enemy.name.contains(hit.monsterName, ignoreCase = true) ||
                    hit.monsterName.contains(enemy.name, ignoreCase = true)
            }
        }
    }
    // 怪物名 → 最后一次渲染时的屏幕区域，用于给已消失的怪物定位特效
    val lastBoundsByName = remember { mutableMapOf<String, Rect>() }
    var listOrigin by remember { mutableStateOf<Offset?>(null) }

    // 规则引擎触发「暂停长按连击」或弹窗警告时，立即中止长按连击模式
    LaunchedEffect(pauseHoldSignal) {
        if (pauseHoldSignal > 0L && holdActive) {
            holdActive = false
            holdTargetIndex = null
            holdRootPos = null
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun findEnemyAtRootOffset(rootPos: Offset): Int? {
        return enemyBounds.entries.firstOrNull { (idx, rect) ->
            rect.contains(rootPos) && latestEnemies.any { it.targetIndex == idx }
        }?.key
    }

    // 长按连点循环：按住任意怪物（或拖动切换目标）时紧贴网络往返节奏自动连续触发；
    // 当原目标死亡或切换轮次时，无需挪动手指：优先自动命中当前手指位置下顶上来的新怪物，
    // 若手指处已无怪物则自动顺延锁定列表首个存活目标，保持全程连贯不中断。
    // 注：page.enemies 仅包含带 commit_target(N) 的存活可攻击目标，不再按 hpPercent > 0 过滤，
    // 防止最后一只丝血怪被误跳过导致长按卡住。
    LaunchedEffect(holdActive) {
        if (!holdActive) return@LaunchedEffect
        while (holdActive) {
            if (!latestBusy) {
                val directTarget = holdTargetIndex?.let { idx ->
                    latestEnemies.firstOrNull { it.targetIndex == idx }
                }
                val resolvedTarget = directTarget
                    ?: holdRootPos?.let { pos ->
                        findEnemyAtRootOffset(pos)?.let { idx ->
                            latestEnemies.firstOrNull { it.targetIndex == idx }
                        }
                    }
                    ?: latestEnemies.firstOrNull()
                if (resolvedTarget != null) {
                    if (holdTargetIndex != resolvedTarget.targetIndex) {
                        holdTargetIndex = resolvedTarget.targetIndex
                    }
                    latestOnEnemyClick(resolvedTarget)
                    // 等待本次动作进入提交态（最多 80ms，避免规则弹窗/跳过时卡死）
                    var waitStart = 0
                    while (holdActive && !latestBusy && waitStart < 80) {
                        delay(10L)
                        waitStart += 10
                    }
                    // 等待本次网络请求完成
                    while (holdActive && latestBusy) {
                        delay(12L)
                    }
                    // 仅保留极短帧间隔，让 UI 状态刷新完毕后立刻发下一招
                    delay(20L)
                    continue
                }
            }
            delay(35L)
        }
    }

    when (layoutStyle) {
        EnemyListLayoutStyle.COMPACT_CARDS -> {
            Column(modifier) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.battle_enemies_header, page.enemies.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (holdActive) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "⚡ 长按连击中",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        orphanPopups.forEach { hit ->
                            // 已删除：改为全屏浮动特效层（见列表下方 SlainHitFxOverlay）
                        }
                    }
                    if (showFriendlySelfAction) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable(onClick = onCastFriendlySelf),
                        ) {
                            Text(
                                text = stringResource(R.string.battle_cast_self),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned {
                            listCoords = it
                            listOrigin = it.positionInRoot()
                        }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { localOffset ->
                                    val coords = listCoords ?: return@detectDragGesturesAfterLongPress
                                    val rootPos = coords.localToRoot(localOffset)
                                    val targetIdx = findEnemyAtRootOffset(rootPos)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    holdRootPos = rootPos
                                    holdTargetIndex = targetIdx
                                    holdActive = true
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val coords = listCoords ?: return@detectDragGesturesAfterLongPress
                                    val rootPos = coords.localToRoot(change.position)
                                    holdRootPos = rootPos
                                    holdTargetIndex = findEnemyAtRootOffset(rootPos)
                                },
                                onDragEnd = {
                                    holdActive = false
                                    holdTargetIndex = null
                                    holdRootPos = null
                                },
                                onDragCancel = {
                                    holdActive = false
                                    holdTargetIndex = null
                                    holdRootPos = null
                                },
                            )
                        },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val isLandscapeEnemies = isLandscape
                    adaptiveItems(
                        items = page.enemies,
                        isLandscape = isLandscapeEnemies,
                        horizontalSpacing = 8.dp,
                        key = { it.targetIndex },
                    ) { enemy ->
                        DisposableEffect(enemy.targetIndex) {
                            onDispose { enemyBounds.remove(enemy.targetIndex) }
                        }
                        val popup = if (showHitEffects) {
                            hitPopups.firstOrNull { hit ->
                                enemy.name.contains(hit.monsterName, ignoreCase = true) ||
                                    hit.monsterName.contains(enemy.name, ignoreCase = true)
                            }
                        } else null
                        EnemyCardItem(
                            enemy = enemy,
                            monsterRefMaxHp = page.monsterRefMaxHp,
                            showMonsterHp = showMonsterHp,
                            shortenMonsterHpBars = shortenMonsterHpBars,
                            buffDisplay = buffDisplay,
                            aiming = aiming,
                            isSelected = selectedTargetIndex == enemy.targetIndex ||
                                (holdActive && holdTargetIndex == enemy.targetIndex),
                            damagePopup = popup,
                            onClick = { onEnemyClick(enemy) },
                            onEffectClick = onEffectClick,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                enemyBounds[enemy.targetIndex] = bounds
                                lastBoundsByName[enemy.name.trim()] = bounds
                            },
                        )
                    }
                }
                // 已消失怪物的斩击特效层：纯粹为了打击感，满屏飘字 + 抖动 + 冲击环。
                // clipToBounds 把特效严格限制在怪物列表区域内——战斗页各模块可自由开关/排序，
                // 不能让跳字溢出到状态栏或其它模块上。
                if (showHitEffects && orphanPopups.isNotEmpty()) {
                    SlainHitFxOverlay(
                        popups = orphanPopups,
                        boundsByName = lastBoundsByName,
                        listOrigin = listOrigin,
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                    )
                }
                if (friendshipCannonEvent != null) {
                    OrbitalFriendshipCannonOverlay(
                        event = friendshipCannonEvent,
                        onFinished = { onFriendshipCannonConsumed(friendshipCannonEvent.id) },
                        modifier = Modifier.fillMaxSize().clipToBounds().zIndex(30f),
                    )
                }
                }
            }
        }
    }
}

/**
 * 友谊小马炮（Orbital Friendship Cannon）专属炫彩轨道炮爆炸特效 + 渐强重震动：
 * - 阶段 1（0.00~0.28）：七色彩虹轨道光束从天而降 + 聚能光环
 * - 阶段 2（0.22~0.78）：超新星白金闪光 + 4 层彩虹冲击波 + 24 道旋转星芒射线 + 42 颗彩虹星尘粒子 + 屏幕震动 + 彩虹标题徽章
 * - 阶段 3（0.72~1.00）：漫天彩虹星火余烬渐隐
 */
@Composable
private fun OrbitalFriendshipCannonOverlay(
    event: FriendshipCannonEvent,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val progress = remember(event.id) { Animatable(0f) }

    val rainbow = remember {
        listOf(
            Color(0xFFFF3B30),
            Color(0xFFFF9500),
            Color(0xFFFFCC00),
            Color(0xFF34C759),
            Color(0xFF00C7BE),
            Color(0xFF007AFF),
            Color(0xFFAF52DE),
        )
    }

    // 预生成 42 颗确定性彩虹粒子（角度 / 速度倍率 / 大小 / 颜色索引）
    val particles = remember(event.id) {
        val rng = java.util.Random(event.id)
        List(42) { idx ->
            val angle = (idx * (2.0 * kotlin.math.PI / 42.0)) + (rng.nextDouble() - 0.5) * 0.22
            val speed = 0.45f + rng.nextFloat() * 0.85f
            val radius = 3.5f + rng.nextFloat() * 5.5f
            val colorIdx = idx % 7
            val spin = (rng.nextFloat() - 0.5f) * 3.5f
            arrayOf(angle.toFloat(), speed, radius, colorIdx.toFloat(), spin)
        }
    }

    LaunchedEffect(event.id) {
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                (context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                val timings = longArrayOf(0L, 45L, 25L, 55L, 25L, 65L, 20L, 170L, 55L, 85L, 45L, 60L)
                if (vibrator.hasAmplitudeControl()) {
                    val amps = intArrayOf(0, 95, 0, 145, 0, 210, 0, 255, 0, 185, 0, 110)
                    vibrator.vibrate(android.os.VibrationEffect.createWaveform(timings, amps, -1))
                } else {
                    vibrator.vibrate(android.os.VibrationEffect.createWaveform(timings, -1))
                }
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }.onFailure {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }

        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1850, easing = LinearEasing),
        )
        onFinished()
    }

    val t = progress.value
    // 爆炸峰值期的剧烈震动偏移
    val shakeIntensity = if (t in 0.18f..0.58f) {
        val local = (t - 0.18f) / 0.40f
        (1f - local) * 14f
    } else 0f
    val shakeX = kotlin.math.sin(t * 140f) * shakeIntensity
    val shakeY = kotlin.math.cos(t * 115f) * shakeIntensity * 0.7f

    val badgeAlpha = when {
        t < 0.22f -> 0f
        t < 0.32f -> (t - 0.22f) / 0.10f
        t > 0.76f -> ((1f - t) / 0.24f).coerceIn(0f, 1f)
        else -> 1f
    }
    val badgeScale = when {
        t < 0.22f -> 0.5f
        t < 0.34f -> 0.5f + ((t - 0.22f) / 0.12f) * 0.68f
        t < 0.44f -> 1.18f - ((t - 0.34f) / 0.10f) * 0.18f
        else -> 1f
    }

    Box(
        modifier = modifier.offset { IntOffset(shakeX.roundToInt(), shakeY.roundToInt()) },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxDim = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat()

            // 1. 阶段 1 & 2：从天而降的七色彩虹轨道激光柱
            if (t < 0.52f) {
                val beamDrop = (t / 0.18f).coerceIn(0f, 1f)
                val beamFade = if (t < 0.30f) 1f else (1f - (t - 0.30f) / 0.22f).coerceIn(0f, 1f)
                val beamHalfW = (size.width * 0.14f) * (0.45f + 0.85f * (t / 0.28f).coerceIn(0f, 1f))
                val beamBottom = cy + (size.height * 0.55f) * beamDrop
                val bandW = (beamHalfW * 2f) / rainbow.size
                rainbow.forEachIndexed { idx, col ->
                    val left = cx - beamHalfW + idx * bandW
                    drawRect(
                        color = col.copy(alpha = 0.78f * beamFade),
                        topLeft = Offset(left, 0f),
                        size = androidx.compose.ui.geometry.Size(bandW + 1f, beamBottom),
                    )
                }
                // 中心炽白激光核
                drawRect(
                    color = Color.White.copy(alpha = 0.88f * beamFade),
                    topLeft = Offset(cx - beamHalfW * 0.28f, 0f),
                    size = androidx.compose.ui.geometry.Size(beamHalfW * 0.56f, beamBottom),
                )
            }

            // 2. 超新星引爆瞬间全屏虹白闪光
            if (t in 0.16f..0.48f) {
                val local = (t - 0.16f) / 0.32f
                val flashAlpha = if (local < 0.22f) {
                    (local / 0.22f) * 0.72f
                } else {
                    (1f - (local - 0.22f) / 0.78f).coerceIn(0f, 1f) * 0.72f
                }
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = flashAlpha),
                            Color(0xFFFFEE58).copy(alpha = flashAlpha * 0.75f),
                            Color(0xFFE040FB).copy(alpha = flashAlpha * 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = maxDim * 0.75f,
                    ),
                )
            }

            // 3. 24 道旋转星芒射线
            if (t in 0.18f..0.82f) {
                val local = (t - 0.18f) / 0.64f
                val rayAlpha = (1f - local).coerceIn(0f, 1f) * 0.82f
                val rayLen = maxDim * (0.18f + 0.65f * local)
                val rotOffset = local * 0.65f
                for (i in 0 until 24) {
                    val angle = (i * (2.0 * kotlin.math.PI / 24.0) + rotOffset).toFloat()
                    val col = rainbow[i % rainbow.size].copy(alpha = rayAlpha)
                    val end = Offset(
                        cx + kotlin.math.cos(angle) * rayLen,
                        cy + kotlin.math.sin(angle) * rayLen,
                    )
                    drawLine(
                        color = col,
                        start = Offset(cx, cy),
                        end = end,
                        strokeWidth = (if (i % 2 == 0) 9f else 4.5f) * (1f - local * 0.65f),
                    )
                }
            }

            // 4. 4 层错峰扩散的彩虹冲击波环
            for (ring in 0 until 4) {
                val startT = 0.18f + ring * 0.075f
                if (t > startT) {
                    val local = ((t - startT) / 0.56f).coerceIn(0f, 1f)
                    if (local < 1f) {
                        val radius = maxDim * 0.68f * (1f - (1f - local) * (1f - local))
                        val alpha = (1f - local).coerceIn(0f, 1f) * 0.90f
                        val col = rainbow[(ring * 2) % rainbow.size].copy(alpha = alpha)
                        drawCircle(
                            color = col,
                            radius = radius,
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = (18f - ring * 2.5f) * (1f - local * 0.7f),
                            ),
                        )
                    }
                }
            }

            // 5. 42 颗四散飞溅的彩虹星尘与光斑粒子
            if (t > 0.19f) {
                val local = ((t - 0.19f) / 0.81f).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - local) * (1f - local)
                val alpha = if (local > 0.6f) ((1f - local) / 0.4f).coerceIn(0f, 1f) else 1f
                particles.forEach { p ->
                    val angle = p[0] + p[4] * local * 0.25f
                    val dist = maxDim * 0.56f * p[1] * easeOut
                    val px = cx + kotlin.math.cos(angle) * dist
                    val py = cy + kotlin.math.sin(angle) * dist + (local * local * 42f)
                    val twinkle = 0.65f + 0.35f * kotlin.math.sin(local * 26f + p[0] * 5f)
                    val col = rainbow[p[3].toInt() % rainbow.size].copy(alpha = alpha * twinkle)
                    val r = p[2] * (1.25f - local * 0.65f)
                    drawCircle(color = col, radius = r, center = Offset(px, py))
                    drawCircle(color = Color.White.copy(alpha = alpha * twinkle * 0.75f), radius = r * 0.42f, center = Offset(px, py))
                }
            }
        }

        // 居中震撼彩虹标题徽章
        if (badgeAlpha > 0.01f) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE6140A24).copy(alpha = 0.92f * badgeAlpha),
                border = BorderStroke(
                    width = 2.dp,
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(rainbow),
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .rotateWithDevice()
                    .graphicsLayer {
                        scaleX = badgeScale
                        scaleY = badgeScale
                        alpha = badgeAlpha
                    },
            ) {
                Text(
                    text = if (language == "zh") "🌈 友谊小马炮！" else "🌈 ORBITAL FRIENDSHIP CANNON!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/**
 * 已消失怪物的受击特效：在它最后出现的位置播放跳字、抖动与冲击环。
 * 位置找不到（例如列表已滚走）时按索引错开分布，保证每次出手都有可见反馈。
 */
@Composable
private fun SlainHitFxOverlay(
    popups: List<BattleDamagePopup>,
    boundsByName: Map<String, Rect>,
    listOrigin: Offset?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        popups.forEachIndexed { index, hit ->
            val rect = boundsByName.entries.firstOrNull { (name, _) ->
                name.contains(hit.monsterName.trim(), ignoreCase = true) ||
                    hit.monsterName.trim().contains(name, ignoreCase = true)
            }?.value
            val x = if (rect != null && listOrigin != null) rect.left - listOrigin.x else 28f + index * 34f
            val y = if (rect != null && listOrigin != null) rect.top - listOrigin.y else 52f + index * 38f
            androidx.compose.runtime.key(hit.id) {
                SlainHitFx(hit = hit, anchorX = x, anchorY = y)
            }
        }
    }
}

@Composable
private fun SlainHitFx(hit: BattleDamagePopup, anchorX: Float, anchorY: Float) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(hit.id) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
    }
    val t = anim.value
    val fade = (1f - t).coerceIn(0f, 1f)
    // 斩杀抖动：前 40% 时间左右高频抖动，之后快速衰减
    val shake = kotlin.math.sin(t * 42f) * 9f * (1f - t) * (1f - t)
    val rise = -78f * t
    val numberScale = 1.25f - 0.55f * t
    val accent = if (hit.isCrit) Color(0xFFFFD54F) else Color(0xFFFF5252)

    Box(
        modifier = Modifier
            .offset { IntOffset((anchorX + shake).roundToInt(), (anchorY + rise).roundToInt()) }
            .graphicsLayer {
                alpha = fade
                scaleX = numberScale
                scaleY = numberScale
            },
    ) {
        // 冲击环：快速扩散并淡出的红圈
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size((36f + 64f * t).dp)
                .graphicsLayer { alpha = (1f - t).coerceIn(0f, 1f) * 0.55f }
                .clip(CircleShape)
                .background(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                    ),
                ),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (hit.isCrit) "${hit.damage}!" else hit.damage.toString(),
                style = TextStyle(
                    fontSize = if (hit.isCrit) 30.sp else 24.sp,
                    fontWeight = FontWeight.Black,
                    shadow = Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 6f),
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
            if (hit.isCrit) {
                Text(
                    text = "CRITICAL",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun EnemyCardItem(
    enemy: BattleEnemy,
    monsterRefMaxHp: Int?,
    showMonsterHp: Boolean,
    shortenMonsterHpBars: Boolean,
    buffDisplay: String,
    aiming: Boolean,
    isSelected: Boolean,
    damagePopup: BattleDamagePopup?,
    onClick: () -> Unit,
    onEffectClick: (BattleEffect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(damagePopup?.id) {
        if (damagePopup != null) {
            shakeX.snapTo(0f)
            shakeX.animateTo(10f, animationSpec = tween(60))
            shakeX.animateTo(-6f, animationSpec = tween(70))
            shakeX.animateTo(0f, animationSpec = tween(70))
        }
    }

    val eliteAccent = parseEnemyEliteColor(enemy.eliteColorHex) ?: ENEMY_ELITE_GOLD
    val cardBg = when {
        isSelected && !aiming -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        enemy.isElite -> eliteAccent.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        aiming -> MaterialTheme.colorScheme.primary
        isSelected -> MaterialTheme.colorScheme.tertiary
        enemy.isElite -> eliteAccent
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cardBg,
            tonalElevation = if (aiming || isSelected) 3.dp else if (enemy.isElite) 2.dp else 1.dp,
            border = BorderStroke(if (aiming || isSelected || enemy.isElite) 2.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(shakeX.value.roundToInt(), 0) }
                .clickable(onClick = onClick),
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val slotLetter = ('A' + (enemy.targetIndex - 1).coerceIn(0, 25))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                aiming -> MaterialTheme.colorScheme.primary
                                isSelected -> MaterialTheme.colorScheme.tertiary
                                enemy.isElite -> eliteAccent
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                        ) {
                            Text(
                                text = slotLetter.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    aiming -> MaterialTheme.colorScheme.onPrimary
                                    isSelected -> MaterialTheme.colorScheme.onTertiary
                                    enemy.isElite -> Color.Black
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            enemy.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (enemy.isElite) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = eliteAccent.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, eliteAccent),
                            ) {
                                Text(
                                    text = "★ ${stringResource(R.string.battle_elite_badge)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = eliteAccent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    val hpLabel = if (showMonsterHp && enemy.maxHp != null && enemy.estimatedHp != null) {
                        val fmt = remember { java.text.NumberFormat.getIntegerInstance(java.util.Locale.US) }
                        "HP ${fmt.format(enemy.estimatedHp)} / ${fmt.format(enemy.maxHp)}"
                    } else if (enemy.hp.isNotBlank()) {
                        "HP ${enemy.hp}"
                    } else {
                        "HP ${enemy.hpPercent}%"
                    }
                    Text(
                        hpLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ENEMY_HP_COLOR,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                val hpBarWidthFraction = if (
                    shortenMonsterHpBars &&
                    enemy.maxHp != null &&
                    monsterRefMaxHp != null &&
                    monsterRefMaxHp > 0 &&
                    enemy.maxHp < monsterRefMaxHp
                ) {
                    (enemy.maxHp.toFloat() / monsterRefMaxHp.toFloat()).coerceIn(0.08f, 1f)
                } else {
                    1f
                }
                EnemyStatBar(enemy.hpPercent, ENEMY_HP_COLOR, widthFraction = hpBarWidthFraction)
                EnemyStatBar(enemy.mpPercent, ENEMY_MP_COLOR)
                EnemyStatBar(enemy.spPercent, ENEMY_SP_COLOR)

                // 固定预留单行状态栏高度（28.dp），避免怪物挂上或消除状态时卡片增高引起列表位移
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (enemy.effects.isNotEmpty()) {
                        EnemyEffectTags(enemy.effects, buffDisplay, onEffectClick)
                    }
                }
            }
        }

        // 受击伤害跳字浮层
        if (damagePopup != null) {
            FloatingDamageNumber(
                popup = damagePopup,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f),
            )
        }
    }
}

@Composable
private fun FloatingDamageNumber(
    popup: BattleDamagePopup,
    modifier: Modifier = Modifier,
) {
    val scale = remember(popup.id) { Animatable(if (popup.isCrit) 2.0f else 1.65f) }
    val offsetY = remember(popup.id) { Animatable(8f) }
    val alpha = remember(popup.id) { Animatable(1f) }

    LaunchedEffect(popup.id) {
        val targetScale = if (popup.isCrit) 1.35f else 1.12f
        val targetOffset = if (popup.isCrit) -34f else -26f
        val holdMs = if (popup.isCrit) 580L else 420L

        val enterJob = launch {
            launch { scale.animateTo(targetScale, tween(200, easing = FastOutSlowInEasing)) }
            launch { offsetY.animateTo(targetOffset, tween(240, easing = FastOutSlowInEasing)) }
        }
        enterJob.join()
        delay(holdMs)
        alpha.animateTo(0f, tween(220))
    }

    val textColor = when {
        popup.isCrit && popup.isResisted -> Color(0xFFD5AA54)
        popup.isCrit -> Color(0xFFFFCC66)
        popup.isResisted -> Color(0xFFCCCCCC)
        popup.element == "fire" -> Color(0xFFFF6E40)
        popup.element == "cold" -> Color(0xFF80D8FF)
        popup.element == "elec" -> Color(0xFFFFEA00)
        popup.element == "wind" -> Color(0xFF69F0AE)
        popup.element == "holy" -> Color(0xFFFFF59D)
        popup.element == "dark" -> Color(0xFFCE93D8)
        else -> Color.White
    }
    val shadowColor = when {
        popup.isCrit -> Color(0xFF8B0000)
        popup.isResisted -> Color(0xFF00008B)
        else -> Color(0xFF222222)
    }
    val displayText = buildString {
        if (popup.isCrit) append("💥 ")
        append(popup.damage)
        if (popup.resistPercent != null) append(" (-${popup.resistPercent}%)")
    }

    Text(
        text = displayText,
        style = TextStyle(
            fontSize = if (popup.isCrit) 22.sp else 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            shadow = Shadow(
                color = shadowColor,
                offset = Offset(2f, 2f),
                blurRadius = 4f,
            ),
        ),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationY = offsetY.value
                this.alpha = alpha.value
            }
            .padding(top = 6.dp),
    )
}

@Composable
private fun EnemyStatBar(percent: Int, color: Color, widthFraction: Float = 1f) {
    val fraction = (percent.coerceIn(0, 100)) / 100f
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction.coerceIn(0.08f, 1f))
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color.copy(alpha = 0.16f)),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(5.dp)
                    .background(color),
            )
        }
    }
}

@Composable
private fun EnemyEffectTags(
    effects: List<BattleEffect>,
    display: String,
    onEffectClick: (BattleEffect) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val hasExpiring = effects.any { it.durationTurns != null && it.durationTurns in 0..3 }
    val blinkAlphaState = if (hasExpiring) {
        val transition = rememberInfiniteTransition(label = "enemy_effect_blink")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "enemy_effect_blink_alpha",
        )
    } else {
        null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        effects.forEach { effect ->
            val name = remember(effect.name, language) {
                BattleLogTranslator.displayEffectName(effect.name, language)
            }
            val expiring = effect.durationTurns != null && effect.durationTurns in 0..3
            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = if (expiring) blinkAlphaState?.value ?: 1f else 1f }
                    .clickable { onEffectClick(effect) },
            ) {
                when (display) {
                    "text" -> EnemyEffectTextTag(name, effect.durationTurns, effect.stacks)
                    "both" -> EnemyEffectBothTag(effect, name)
                    else -> EnemyEffectIconTag(effect, name)
                }
            }
        }
    }
}

@Composable
private fun EnemyEffectIconTag(effect: BattleEffect, fallbackName: String) {
    if (effect.iconUrl.isBlank()) {
        EnemyEffectTextTag(fallbackName, effect.durationTurns, effect.stacks)
        return
    }
    val expiring = effect.durationTurns != null && effect.durationTurns in 0..3
    Box(modifier = Modifier.size(26.dp)) {
        AsyncImage(
            model = resolveBattleIconUrl(effect.iconUrl),
            contentDescription = fallbackName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp)),
        )
        val badgeText = when {
            effect.durationTurns != null -> effect.durationTurns.toString()
            effect.isAutocast -> "∞"
            else -> null
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(
                        if (expiring) Color(0xFFD84315).copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.78f),
                        RoundedCornerShape(3.dp),
                    )
                    .padding(horizontal = 2.dp),
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        if (effect.stacks != null && effect.stacks > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color(0xFF1565C0).copy(alpha = 0.94f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 2.dp),
            ) {
                Text(
                    text = "×${effect.stacks}",
                    color = Color.White,
                    fontSize = 7.5.sp,
                    lineHeight = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun EnemyEffectTextTag(name: String, durationTurns: Int? = null, stacks: Int? = null) {
    val label = buildString {
        append(name)
        if (durationTurns != null) append(" ${durationTurns}T")
        if (stacks != null && stacks > 1) append(" ×$stacks")
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun EnemyEffectBothTag(effect: BattleEffect, name: String) {
    val label = buildString {
        append(name)
        if (effect.stacks != null && effect.stacks > 1) append(" ×${effect.stacks}")
        if (effect.iconUrl.isBlank() && effect.durationTurns != null) append(" ${effect.durationTurns}T")
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (effect.iconUrl.isNotBlank()) {
                EnemyEffectIconTag(effect, name)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

private fun parseEnemyEliteColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

private fun resolveBattleIconUrl(iconUrl: String): String {
    if (iconUrl.startsWith("http://") || iconUrl.startsWith("https://")) return iconUrl
    val path = if (iconUrl.startsWith("/")) iconUrl else "/$iconUrl"
    return "https://hentaiverse.org$path"
}

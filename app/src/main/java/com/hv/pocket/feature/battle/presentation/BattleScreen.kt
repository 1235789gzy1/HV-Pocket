package com.hv.pocket.feature.battle.presentation

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.rotation.RotatableGlyphText
import com.hv.pocket.core.ui.rotation.rotateDialogWithDevice
import com.hv.pocket.core.ui.rotation.rotateViewportWithDevice
import com.hv.pocket.core.ui.rotation.rotateWithDevice
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.HvSpellCatalog
import com.hv.pocket.core.hv.SkillTargetRegistry
import com.hv.pocket.core.ui.theme.IsekaiStarryThemeOverride
import com.hv.pocket.feature.battle.data.BattleDamagePopup
import com.hv.pocket.feature.battle.data.BattleEffect
import com.hv.pocket.feature.battle.domain.GuiAlertSeverity
import com.hv.pocket.feature.battle.domain.MacroConfirmMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hv.pocket.feature.battle.data.BattleEnemy
import com.hv.pocket.feature.battle.data.BattleItem
import com.hv.pocket.feature.battle.data.BattleLogEntry
import com.hv.pocket.feature.battle.data.BattleLogStyler
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.data.BattleNameTranslator
import com.hv.pocket.feature.battle.data.BattlePage
import com.hv.pocket.feature.battle.data.BattleRound
import com.hv.pocket.feature.battle.data.BattleVitals
import com.hv.pocket.feature.battle.data.MagicSchool
import com.hv.pocket.feature.battle.data.QuickSkill
import com.hv.pocket.feature.battle.data.SKILL_NAMES
import com.hv.pocket.feature.battle.data.SKILL_SCHOOL
import com.hv.pocket.feature.battle.data.Spell
import com.hv.pocket.feature.battle.data.fullIconUrl
import com.hv.pocket.feature.settings.presentation.SettingsViewModel
import com.hv.pocket.navigation.Screen
import kotlinx.coroutines.delay

private val HP_COLOR = Color(0xFF4CAF50)
private val MP_COLOR = Color(0xFF2196F3)
private val SP_COLOR = Color(0xFFF44336)
private val OC_COLOR = Color(0xFFFFB300)
private val ELITE_GOLD = Color(0xFFFFA000)

/** 顶部玩家状态条：斗气小黄点 + HP/MP/SP 数值 + 进度条 + 实时速率 + 刷新/退出测试按钮。 */
@Composable
private fun PlayerStatusBar(
    vitals: BattleVitals?,
    playerEffects: List<BattleEffect>,
    buffDisplay: String,
    sparkTriggered: Boolean,
    missingSparkDanger: Boolean = false,
    actionsPerSecond: Float,
    lastLatencyMs: Long?,
    round: BattleRound?,
    isRefreshing: Boolean,
    isDebugTest: Boolean,
    levelUpEvent: BattleLevelUpEvent? = null,
    onLevelUpConsumed: (Long) -> Unit = {},
    applyStatusBarPadding: Boolean = true,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onExitDebug: () -> Unit,
    onEffectClick: (BattleEffect) -> Unit,
) {
    if (vitals == null) return
    val dangerBlink = if (missingSparkDanger) {
        val transition = rememberInfiniteTransition(label = "missing_spark_danger")
        transition.animateFloat(
            initialValue = 0.12f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 450, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "missing_spark_danger_alpha",
        ).value
    } else {
        0f
    }
    val statusBg = when {
        missingSparkDanger -> Color(0xFFD32F2F).copy(alpha = dangerBlink)
        sparkTriggered -> Color(0xFFC2185B).copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(modifier = Modifier.fillMaxWidth()) {
    Surface(
        color = statusBg,
        border = if (missingSparkDanger) {
            BorderStroke(2.dp, Color(0xFFFF1744).copy(alpha = (dangerBlink * 2.2f).coerceIn(0.35f, 1f)))
        } else null,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)) {
            if (isDebugTest) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🛠️ ${stringResource(R.string.battle_debug_banner)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        TextButton(
                            onClick = onExitDebug,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.battle_debug_exit), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            val isSideways = kotlin.math.abs(com.hv.pocket.core.ui.rotation.LocalUiRotationTarget.current) == 90
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (isSideways) 6.dp else 4.dp)) {
                    OverchargeDotsRow(
                        orbs = vitals.overchargeOrbs,
                        percent = vitals.overchargePercent,
                        spiritActive = vitals.spiritStanceActive,
                        showLabels = !isSideways,
                    )
                    VitalRow(label = "HP", value = vitals.hp, percent = vitals.hpPercent, color = HP_COLOR, showLabels = !isSideways)
                    VitalRow(label = "MP", value = vitals.mp, percent = vitals.mpPercent, color = MP_COLOR, showLabels = !isSideways)
                    VitalRow(label = "SP", value = vitals.sp, percent = vitals.spPercent, color = SP_COLOR, showLabels = !isSideways)
                }
                if (isSideways) {
                    // 横握时把四行三围数值聚合成一张整体旋转 90° 的紧凑卡片，彻底避免相邻血条数字上下挤压重叠
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier.rotateDialogWithDevice(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            listOf(
                                Triple("OC", "${vitals.overchargePercent}%", OC_COLOR),
                                Triple("HP", vitals.hp, HP_COLOR),
                                Triple("MP", vitals.mp, MP_COLOR),
                                Triple("SP", vitals.sp, SP_COLOR),
                            ).forEach { (lbl, num, col) ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = col,
                                    )
                                    Text(
                                        text = num,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = col,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).rotateWithDevice(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = if (round != null) "${round.current}/${round.total}" else "1/1",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.battle_round_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).rotateWithDevice(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.battle_action_rate_value, actionsPerSecond),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (actionsPerSecond >= 3f) HP_COLOR else MP_COLOR,
                            )
                            Text(
                                text = stringResource(R.string.battle_action_rate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val latencyColor = when {
                                lastLatencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                lastLatencyMs <= 300L -> HP_COLOR
                                lastLatencyMs <= 600L -> OC_COLOR
                                else -> SP_COLOR
                            }
                            Text(
                                text = if (lastLatencyMs != null) "${lastLatencyMs}ms" else "--ms",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = latencyColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.battle_settings_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp).rotateWithDevice(),
                        )
                    }
                    if (!isDebugTest) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.size(28.dp),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.common_refresh),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp).rotateWithDevice(),
                                )
                            }
                        }
                    }
                }
            }
            if (playerEffects.isNotEmpty()) {
                PlayerEffectsBar(
                    effects = playerEffects,
                    display = buffDisplay,
                    onEffectClick = onEffectClick,
                )
            }
            vitals.expPercent?.let { expFrac ->
                SubtleExpProgressBar(
                    progress = expFrac,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (levelUpEvent != null) {
        StatusBarLevelUpOverlay(
            event = levelUpEvent,
            onFinished = { onLevelUpConsumed(levelUpEvent.id) },
            modifier = Modifier.matchParentSize(),
        )
    }
    }
}

@Composable
private fun SubtleExpProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(3.dp)
            .background(MP_COLOR.copy(alpha = 0.12f)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(MP_COLOR.copy(alpha = 0.55f)),
            )
        }
    }
}

/**
 * 玩家状态栏升级动画 + 庆祝振动：
 * - 金色光晕边框 + 扫光高光 + 居中弹出的「★ LEVEL UP! Lv.N ★」徽章；
 * - 触发一次双脉冲振动反馈（兼容 Android 8+ VibrationEffect，失败回退 HapticFeedback）。
 */
@Composable
private fun StatusBarLevelUpOverlay(
    event: BattleLevelUpEvent,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language.orEmpty()
    val progress = remember(event.id) { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(event.id) {
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                (context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(
                    android.os.VibrationEffect.createWaveform(longArrayOf(0L, 55L, 65L, 115L), -1),
                )
            } else {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            }
        }.onFailure {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }

        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2200, easing = LinearEasing),
        )
        onFinished()
    }

    val t = progress.value
    val fade = when {
        t < 0.12f -> t / 0.12f
        t > 0.78f -> ((1f - t) / 0.22f).coerceIn(0f, 1f)
        else -> 1f
    }
    val badgeScale = when {
        t < 0.14f -> 0.65f + (t / 0.14f) * 0.45f
        t < 0.24f -> 1.10f - ((t - 0.14f) / 0.10f) * 0.10f
        else -> 1f
    }
    val gold = Color(0xFFFFD54F)
    val goldBright = Color(0xFFFFF176)
    val labelText = if (language == "zh") "★ 升级！Lv.${event.level} ★" else "★ LEVEL UP! Lv.${event.level} ★"

    Box(
        modifier = modifier
            .background(
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors = listOf(
                        gold.copy(alpha = 0.08f * fade),
                        goldBright.copy(alpha = 0.26f * fade),
                        gold.copy(alpha = 0.08f * fade),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xDD2B2100).copy(alpha = 0.90f * fade),
            border = BorderStroke(1.5.dp, gold.copy(alpha = 0.95f * fade)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .rotateWithDevice()
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                    alpha = fade
                },
        ) {
            Text(
                text = labelText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = goldBright,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }
    }
}

/**
 * 玩家自身状态栏（#pane_effects）：
 * - 第一行：常规技能/法术/常驻 Buff；
 * - 第二行：专门展示药水/魔药/恢复剂效果（🧪 药水）；
 * - 所有图标均叠加 Monsterbation 风格的回合倒计时（含 ∞ 常驻与 ×N 层数，≤2 回合橙红预警）。
 */
@Composable
private fun PlayerEffectsBar(
    effects: List<BattleEffect>,
    display: String,
    onEffectClick: (BattleEffect) -> Unit,
) {
    val (potionEffects, regularEffects) = remember(effects) {
        val (potions, regular) = effects.partition { it.isPotionEffect }
        // 引导（Channeling）置顶到 Buff 栏最前面
        potions to regular.sortedByDescending { it.isChanneling }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (regularEffects.isNotEmpty()) {
            PlayerEffectsRow(effects = regularEffects, display = display, rowPrefixTag = null, onEffectClick = onEffectClick)
        }
        if (potionEffects.isNotEmpty()) {
            PlayerEffectsRow(
                effects = potionEffects,
                display = display,
                rowPrefixTag = "🧪 ${stringResource(R.string.battle_buff_potions_tag)}",
                onEffectClick = onEffectClick,
            )
        }
    }
}

@Composable
private fun PlayerEffectsRow(
    effects: List<BattleEffect>,
    display: String,
    rowPrefixTag: String?,
    onEffectClick: (BattleEffect) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val hasExpiring = effects.any { !it.isChanneling && it.durationTurns != null && it.durationTurns in 0..3 }
    val blinkAlphaState = if (hasExpiring) {
        val blinkTransition = rememberInfiniteTransition(label = "player_effect_blink")
        blinkTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "player_effect_blink_alpha",
        )
    } else {
        null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rowPrefixTag != null) {
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
            ) {
                Text(
                    text = rowPrefixTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        effects.forEach { effect ->
            val name = remember(effect.name, language) {
                BattleLogTranslator.displayEffectName(effect.name, language)
            }
            val isChanneling = effect.isChanneling
            val isFallenShield = effect.iconUrl.contains("fallenshield", ignoreCase = true)
            val isExpiring = !isChanneling && effect.durationTurns != null && effect.durationTurns in 0..3
            val bgColor = when {
                isFallenShield -> Color(0xFFD81B60).copy(alpha = 0.22f)
                isChanneling -> Color(0xFF7B1FA2).copy(alpha = 0.20f)
                isExpiring -> Color(0xFFE65100).copy(alpha = 0.20f)
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            }
            val borderColor = when {
                isFallenShield -> Color(0xFFD81B60)
                isChanneling -> Color(0xFF00ACC1)
                isExpiring -> Color(0xFFE65100)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
            val durSuffix = buildString {
                when {
                    effect.durationTurns != null -> append("${effect.durationTurns}T")
                    effect.isAutocast -> append("∞")
                }
                if (effect.stacks != null && effect.stacks > 1) {
                    if (isNotEmpty()) append(" ")
                    append("×${effect.stacks}")
                }
            }
            val rainbowModifier = if (isChanneling) {
                val infiniteTransition = rememberInfiniteTransition(label = "channeling_rainbow")
                val phase by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 240f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "channeling_rainbow_phase",
                )
                val rainbowBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFF5252),
                        Color(0xFFFFAB40),
                        Color(0xFFFFFF00),
                        Color(0xFF69F0AE),
                        Color(0xFF40C4FF),
                        Color(0xFFE040FB),
                        Color(0xFFFF5252),
                    ),
                    start = Offset(phase - 240f, 0f),
                    end = Offset(phase, 60f),
                )
                Modifier.border(width = 2.dp, brush = rainbowBrush, shape = RoundedCornerShape(7.dp))
            } else {
                Modifier
            }
            Surface(
                shape = RoundedCornerShape(if (isChanneling) 7.dp else 6.dp),
                color = bgColor,
                border = if (isChanneling) null else BorderStroke(if (isExpiring) 1.5.dp else 1.dp, borderColor),
                modifier = Modifier
                    .graphicsLayer { alpha = if (isExpiring) blinkAlphaState?.value ?: 1f else 1f }
                    .then(rainbowModifier)
                    .clickable { onEffectClick(effect) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (isChanneling) 6.dp else 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (display != "text") {
                        EffectIconWithTimer(
                            iconUrl = effect.iconUrl,
                            name = name,
                            durationTurns = effect.durationTurns,
                            stacks = effect.stacks,
                            isAutocast = effect.isAutocast,
                            isExpiring = isExpiring,
                        )
                    }
                    if (isChanneling || display == "text" || display == "both") {
                        RotatableGlyphText(
                            text = if (isChanneling) "✨$name" else name,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = if (isChanneling) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (isChanneling) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (display == "text" && durSuffix.isNotBlank()) {
                        Text(
                            text = durSuffix,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isFallenShield -> Color(0xFFD81B60)
                                isExpiring -> Color(0xFFE65100)
                                isChanneling -> Color(0xFF00838F)
                                else -> MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            modifier = Modifier.rotateWithDevice(),
                        )
                    }
                }
            }
        }
    }
}

/** 带倒计时数字（与 ∞ 常驻 / ×N 层数）角标的 Buff 图标，风格对齐 Monsterbation。 */
@Composable
private fun EffectIconWithTimer(
    iconUrl: String,
    name: String,
    durationTurns: Int?,
    stacks: Int?,
    isAutocast: Boolean,
    isExpiring: Boolean,
) {
    Box(modifier = Modifier.size(26.dp).rotateWithDevice()) {
        if (iconUrl.isNotBlank()) {
            AsyncImage(
                model = fullIconUrl(iconUrl),
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(name.take(1), fontSize = 10.sp, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
        val badgeText = when {
            durationTurns != null -> durationTurns.toString()
            isAutocast -> "∞"
            else -> null
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(
                        if (isExpiring) Color(0xFFD84315).copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.78f),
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
        if (stacks != null && stacks > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color(0xFF1565C0).copy(alpha = 0.88f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 2.dp),
            ) {
                Text(
                    text = "×$stacks",
                    color = Color.White,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** 血条上方的斗气小黄点（共 10 颗 = 250%，4 颗 / 100% 起可开启灵动架势）。 */
@Composable
private fun OverchargeDotsRow(
    orbs: Float,
    percent: Int,
    spiritActive: Boolean,
    showLabels: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showLabels) {
            Text(
                text = "OC",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = OC_COLOR,
                modifier = Modifier.width(22.dp),
            )
        }
        Row(
            modifier = Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (idx in 0 until 10) {
                val fillFraction = (orbs - idx).coerceIn(0f, 1f)
                val dotColor = when {
                    fillFraction >= 0.99f -> OC_COLOR
                    fillFraction > 0.05f -> OC_COLOR.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dotColor, CircleShape)
                )
            }
        }
        // 状态徽标放在点行之外：原先塞在 weight(1f) 的点行里，10 颗点占满后
        // 会被挤出 Row 边界裁掉（表现为「可开启」被挡住）。
        if (spiritActive) {
            Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.22f)) {
                RotatableGlyphText(
                    text = stringResource(R.string.battle_action_spirit_on),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = OC_COLOR,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        } else if (percent >= 100) {
            Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.16f)) {
                RotatableGlyphText(
                    text = stringResource(R.string.battle_oc_ready),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = OC_COLOR,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        if (showLabels) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = OC_COLOR,
                modifier = Modifier.width(44.dp),
                textAlign = TextAlign.End,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VitalRow(
    label: String,
    value: String,
    percent: Int,
    color: Color,
    showLabels: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showLabels) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.width(22.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .background(color.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(4.dp)),
            )
        }
        if (showLabels) {
            Text(
                text = value.ifBlank { "${percent.coerceIn(0, 100)}%" },
                style = MaterialTheme.typography.labelSmall,
                color = color,
                modifier = Modifier.width(58.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

/**
 * 战斗页面（强制锁定）。以战斗为核心：
 *  - 敌人最优先（可滚动，血条/蓝条/红条 + 状态效果，效果显示方式可在设置中配置）
 *  - 快捷技能两行图标，选中后点击敌人释放
 *  - 技能 / 物品作为独立子面板
 *  - 实际战斗动作通过 POST /json 提交
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleScreen(
    navController: NavController,
    isDebugTest: Boolean = false,
    viewModel: BattleViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val itemPriceSnapshot by viewModel.itemPriceSnapshot.collectAsStateWithLifecycle()
    val prefs by settingsViewModel.prefs.collectAsStateWithLifecycle()
    val buffDisplay = prefs.battleBuffDisplay

    var selectedSkill by remember { mutableStateOf<QuickSkill?>(null) }
    var selectedAction by remember { mutableStateOf<String?>(null) }
    var selectedTargetIndex by remember { mutableStateOf<Int?>(null) }
    var showSkillPanel by remember { mutableStateOf(false) }
    var showItemPanel by remember { mutableStateOf(false) }
    var inspectedEffect by remember { mutableStateOf<BattleEffect?>(null) }
    val logHeightFraction by viewModel.battleLogHeightFraction.collectAsStateWithLifecycle()
    val battleMacros by viewModel.battleMacros.collectAsStateWithLifecycle()
    val battleRules by viewModel.battleRules.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isInPip = LocalIsInPictureInPicture.current
    val isZhBattle = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true
    val hostActivity = remember(context) {
        var cur: android.content.Context? = context
        while (cur is android.content.ContextWrapper && cur !is android.app.Activity) {
            cur = cur.baseContext
        }
        cur as? android.app.Activity
    }
    val enabledButtonRules = remember(battleRules) {
        battleRules.filter {
            it.enabled && it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
        }
    }
    val topPipButtons = remember(enabledButtonRules) { enabledButtonRules.take(3) }
    val latestEnabledButtons by androidx.compose.runtime.rememberUpdatedState(enabledButtonRules)

    // 同步更新原生画中画（PiP）底部前 3 个快捷按钮、运行中暂停图标及「切后台自动进小窗」状态
    LaunchedEffect(hostActivity, isInPip, topPipButtons, uiState.activeLoopRuleId, prefs.battlePipAutoEnter) {
        BattlePipController.updatePipParams(
            activity = hostActivity,
            topButtons = topPipButtons,
            activeLoopRuleId = uiState.activeLoopRuleId,
            autoEnter = prefs.battlePipAutoEnter,
        )
        val mainAct = hostActivity as? com.hv.pocket.MainActivity
        mainAct?.pipAutoEnterCallback = if (prefs.battlePipAutoEnter) {
            {
                BattlePipController.enterPip(
                    activity = hostActivity,
                    topButtons = topPipButtons,
                    activeLoopRuleId = uiState.activeLoopRuleId,
                )
            }
        } else null
    }

    // 监听 PiP 底部 RemoteAction 广播：仅按 hostActivity 绑定生命周期（不要绑定 LocalContext，
    // 否则进出 PiP 引起 configuration 变更重建 ContextWrapper 时会误触发 onDispose 清空 3 个按钮！）
    androidx.compose.runtime.DisposableEffect(hostActivity) {
        val appCtx = hostActivity?.applicationContext ?: context.applicationContext
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action != BattlePipController.ACTION_PIP_TRIGGER_RULE) return
                val ruleId = intent.getStringExtra(BattlePipController.EXTRA_RULE_ID) ?: return
                val targetRule = latestEnabledButtons.firstOrNull { it.id == ruleId } ?: return
                viewModel.executeButtonRule(targetRule)
            }
        }
        val filter = android.content.IntentFilter(BattlePipController.ACTION_PIP_TRIGGER_RULE)
        androidx.core.content.ContextCompat.registerReceiver(
            appCtx,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { appCtx.unregisterReceiver(receiver) }
            (hostActivity as? com.hv.pocket.MainActivity)?.pipAutoEnterCallback = null
            BattlePipController.clearPipConfig(hostActivity)
        }
    }

    LaunchedEffect(uiState.ruleToast) {
        val msg = uiState.ruleToast ?: return@LaunchedEffect
        val text = msg.ifBlank { context.getString(R.string.battle_rule_no_match) }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.dismissRuleToast()
    }

    BackHandler(enabled = !isDebugTest) { /* 真实战斗中不可退出 */ }

    // 仅在离开战斗页面（导航跳走）时停止本轮循环；息屏、切后台或使用小窗/画中画时保持当前本轮半自动继续执行。
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            viewModel.cancelActiveLoopForUserAction()
        }
    }

    LaunchedEffect(uiState.isFinished, isDebugTest) {
        if (!isDebugTest && uiState.isFinished) {
            val returnRoute = viewModel.consumeBattleReturnRoute() ?: Screen.MainGraph.route
            navController.navigate(returnRoute) {
                popUpTo(Screen.Battle.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(isDebugTest) {
        if (isDebugTest) {
            viewModel.startDebugTestMode()
        } else {
            while (true) {
                viewModel.fetchBattle(userInitiated = false)
                delay(BattleViewModel.BATTLE_POLL_INTERVAL_MS)
            }
        }
    }

    // 放在所有 LaunchedEffect / DisposableEffect 之后再切小窗 UI：
    // 防止进入小窗时提前 return 触发 onDispose 误停循环或中断 5 秒轮询。
    if (isInPip) {
        BattlePipMiniDashboard(
            uiState = uiState,
            isZh = isZhBattle,
        )
        return
    }

    // 本场战斗实际所在的世界（可能与全局设置不同：异世界爬塔时通过通知进入主世界遭遇战）。
    // 首帧尚未拉到战斗页时暂沿用当前全局世界，避免异世界进战瞬间闪切配色。
    val globalIsIsekai = com.hv.pocket.core.data.preferences.LocalIsIsekai.current
    val battleIsIsekai = uiState.page?.isIsekaiWorld ?: globalIsIsekai

    IsekaiStarryThemeOverride(enabled = battleIsIsekai) {
    Box(Modifier.fillMaxSize()) {
        Scaffold { innerPadding ->
            val page = uiState.page
            when {
                uiState.isLoading && page == null -> {
                    Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                page == null -> {
                    Box(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(uiState.message?.localizedText() ?: stringResource(R.string.common_loading), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { viewModel.fetchBattle(userInitiated = true) }) { Text(stringResource(R.string.common_retry)) }
                        }
                    }
                }

                else -> {
                    val activeTargetIdx = selectedTargetIndex
                        ?.takeIf { idx -> page.enemies.any { it.targetIndex == idx } }
                    BattleLayout(
                        page = page,
                        prefs = prefs,
                        log = uiState.log,
                        logHeightFraction = logHeightFraction,
                        onLogHeightFractionChange = { viewModel.setBattleLogHeightFraction(it) },
                        buffDisplay = buffDisplay,
                        actionsPerSecond = uiState.actionsPerSecond,
                        lastLatencyMs = uiState.lastLatencyMs,
                        round = uiState.round,
                        isRefreshing = uiState.isLoading || uiState.isSubmitting,
                        isDebugTest = isDebugTest,
                        selectedAction = selectedAction,
                        selectedSkill = selectedSkill,
                        selectedTargetIndex = activeTargetIdx,
                        hitPopups = uiState.latestHitPopups,
                        levelUpEvent = uiState.levelUpEvent,
                        onLevelUpConsumed = { viewModel.consumeLevelUpEvent(it) },
                        friendshipCannonEvent = uiState.friendshipCannonEvent,
                        onFriendshipCannonConsumed = { viewModel.consumeFriendshipCannonEvent(it) },
                        pauseHoldSignal = uiState.pauseHoldSignal,
                        modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()),
                        onEnemyClick = { enemy ->
                            val skill = selectedSkill
                            when {
                                skill != null && !skill.isFriendly -> {
                                    if (page.quickSkills.none { it.skillId == skill.skillId && !it.isAvailable }) {
                                        viewModel.castSkill(skill, enemy)
                                    }
                                    selectedSkill = null
                                }
                                selectedAction == "attack" -> {
                                    viewModel.attack(enemy)
                                    selectedAction = null
                                }
                                else -> {
                                    // 对自身生效的增益/治疗技能不作用于怪物：点击怪物时取消该技能选中并按常规点击怪物处理
                                    if (skill != null && skill.isFriendly) {
                                        selectedSkill = null
                                    }
                                    // 单纯点击怪物：战斗测试页直接攻击怪物以触发升级动画与受击效果；正常战斗则走条件判断规则
                                    selectedTargetIndex = null
                                    if (isDebugTest) {
                                        viewModel.attack(enemy)
                                    } else {
                                        viewModel.executeRuleStep(enemy.targetIndex, fallbackBasicAttack = true)
                                    }
                                }
                            }
                        },
                        onOpenSettings = {
                            viewModel.cancelActiveLoopForUserAction()
                            navController.navigate(Screen.SettingsHome.route)
                        },
                        onRefresh = { viewModel.fetchBattle(userInitiated = true) },
                        onExitDebug = {
                            viewModel.cancelActiveLoopForUserAction()
                            navController.popBackStack()
                        },
                        onEffectClick = { eff -> inspectedEffect = eff },
                        onUseGem = { gem -> viewModel.useItem(gem) },
                        macros = emptyList(),
                        onRunMacro = {},
                        buttonRules = battleRules.filter {
                            it.enabled && it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON
                        },
                        shortcutColumns = prefs.battleShortcutColumns,
                        shortcutRows = prefs.battleShortcutRows,
                        activeLoopRuleId = uiState.activeLoopRuleId,
                        onRunButtonRule = { rule -> viewModel.executeButtonRule(rule) },
                        onSkillSelect = { skill ->
                            viewModel.cancelActiveLoopForUserAction()
                            if (selectedSkill?.skillId == skill.skillId && skill.isFriendly) {
                                viewModel.castSkill(skill, null)
                                selectedSkill = null
                            } else {
                                selectedSkill = if (selectedSkill?.skillId == skill.skillId) null else skill
                            }
                            selectedAction = null
                            showSkillPanel = false
                        },
                        onCastFriendlySelf = {
                            viewModel.cancelActiveLoopForUserAction()
                            val skill = selectedSkill
                            if (skill != null && skill.isFriendly) {
                                viewModel.castSkill(skill, null)
                                selectedSkill = null
                            }
                        },
                        onAction = { action ->
                            viewModel.cancelActiveLoopForUserAction()
                            selectedSkill = null
                            when (action) {
                                "attack" -> selectedAction = if (selectedAction == "attack") null else "attack"
                                "skill" -> showSkillPanel = true
                                "items" -> showItemPanel = true
                                else -> viewModel.doAction(action)
                            }
                        },
                    )
                }
            }
        }

        if (uiState.settlement == null && !uiState.canAdvanceRound && !uiState.isRiddle && showSkillPanel) {
            val quickIconById = uiState.page?.quickSkills.orEmpty()
                .filter { it.skillId > 0 && it.iconUrl.isNotBlank() }
                .associate { it.skillId to it.iconUrl }
            SkillbookPanel(
                spells = uiState.page?.spells.orEmpty(),
                quickIconById = quickIconById,
                onDismiss = { showSkillPanel = false },
                onSelect = { spell ->
                    val isSelf = SkillTargetRegistry.isSelfCast(
                        skillId = spell.skillId,
                        name = spell.name,
                        fallback = spell.isFriendly,
                    )
                    val chosen = QuickSkill(
                        skillId = spell.skillId,
                        name = spell.name,
                        iconUrl = spell.iconUrl,
                        isFriendly = isSelf,
                        isAvailable = spell.isAvailable,
                        actionMode = spell.actionMode,
                    )
                    if (isSelf) {
                        // 对自身生效的增益/治疗/逃跑技能，从技能列表点选后直接施放（逃跑仍走二次确认弹窗），
                        // 避免未放入快捷栏的技能选中后无处二次点击而放不出来。
                        viewModel.castSkill(chosen, null)
                        selectedSkill = null
                    } else {
                        selectedSkill = chosen
                    }
                    selectedAction = null
                    showSkillPanel = false
                },
            )
        }

        if (uiState.settlement == null && !uiState.canAdvanceRound && !uiState.isRiddle && showItemPanel) {
            ItemPanel(
                items = uiState.page?.items.orEmpty(),
                onDismiss = { showItemPanel = false },
                onUse = { item ->
                    viewModel.useItem(item)
                    showItemPanel = false
                },
            )
        }

        uiState.ruleAlert?.let { alert ->
            val alertIsZh = HvDictionary.isZh(prefs.language)
            AlertDialog(
                onDismissRequest = { viewModel.dismissRuleAlert() },
                modifier = Modifier.rotateDialogWithDevice(),
                containerColor = if (alert.severity == GuiAlertSeverity.CRITICAL) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                title = {
                    Text(
                        text = com.hv.pocket.feature.battle.domain.BattleRuleEngine.localizePresetText(alert.title, alertIsZh),
                        fontWeight = FontWeight.Bold,
                        color = if (alert.severity == GuiAlertSeverity.CRITICAL) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                },
                text = { Text(com.hv.pocket.feature.battle.domain.BattleRuleEngine.localizePresetText(alert.message, alertIsZh)) },
                confirmButton = {
                    Button(onClick = { viewModel.dismissRuleAlert() }) {
                        Text(stringResource(R.string.eqa_confirm))
                    }
                },
            )
        }

        // 当玩家状态栏被隐藏时，在右上角保留一个精巧的悬浮设置入口，确保随时可以重新开启
        if (!prefs.battleShowStatusBar) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 6.dp, end = 8.dp),
            ) {
                IconButton(
                    onClick = { navController.navigate(Screen.SettingsHome.route) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.battle_settings_title),
                        modifier = Modifier.size(18.dp).rotateWithDevice(),
                    )
                }
            }
        }

        inspectedEffect?.let { eff ->
            BattleEffectDetailDialog(
                effect = eff,
                onDismiss = { inspectedEffect = null },
            )
        }

        when {
            uiState.isFinished -> Unit
            uiState.settlement != null -> BattleSettlementDialog(
                stats = uiState.settlement ?: return@Box,
                itemPrices = itemPriceSnapshot.prices,
                onConfirm = viewModel::confirmSettlement,
            )
            uiState.canAdvanceRound -> {
                LaunchedEffect(uiState.canAdvanceRound) {
                    selectedSkill = null
                    selectedAction = null
                    showSkillPanel = false
                    showItemPanel = false
                    viewModel.advanceRound()
                }
            }
            uiState.showSparkAlert && uiState.page != null -> {
                val curPage = uiState.page!!
                val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
                // 优先级从低到高：生命药水 -> 生命秘药 -> 终极秘药（按携带情况与冷却状态筛选）
                val healItemPriority = listOf("Health Potion", "Health Elixir", "Last Elixir")
                val carriedHealItems = healItemPriority.mapNotNull { targetName ->
                    curPage.items.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
                }
                val unavailableQuickIds = curPage.quickSkills
                    .filter { !it.isAvailable || (it.cooldownTurns != null && it.cooldownTurns > 0) }
                    .map { it.skillId }
                    .toSet()
                val bestHealSkill = listOf(313, 311).firstNotNullOfOrNull { id ->
                    curPage.quickSkills.firstOrNull {
                        it.skillId == id && it.isAvailable && (it.cooldownTurns == null || it.cooldownTurns <= 0)
                    } ?: curPage.spells.firstOrNull {
                        it.skillId == id && it.isAvailable && it.skillId !in unavailableQuickIds
                    }?.let { sp ->
                        QuickSkill(
                            skillId = sp.skillId,
                            name = sp.name,
                            iconUrl = sp.iconUrl,
                            isFriendly = true,
                            isAvailable = true,
                            actionMode = sp.actionMode,
                        )
                    }
                }
                AlertDialog(
                    onDismissRequest = { /* 强制弹窗：不可点击外部或返回键误关 */ },
                    modifier = Modifier.rotateDialogWithDevice(),
                    properties = DialogProperties(
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                    ),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    title = {
                        Text(
                            text = stringResource(R.string.battle_spark_alert_title),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.battle_spark_alert_body,
                                    curPage.vitals.hp.ifBlank { "—" },
                                    curPage.vitals.hpPercent,
                                ),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (carriedHealItems.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.battle_spark_heal_options_hint),
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                carriedHealItems.forEach { healItem ->
                                    val canUse = healItem.isAvailable && (healItem.cooldownTurns == null || healItem.cooldownTurns <= 0)
                                    val itemDisplayName = BattleNameTranslator.displayItem(healItem.name, language)
                                    val itemDesc = HvDictionary.itemDescription(healItem.name, language)
                                    val cdSuffix = healItem.cooldownTurns?.takeIf { it > 0 }?.let {
                                        " (${stringResource(R.string.battle_item_cooldown_short, it)})"
                                    }.orEmpty()
                                    Button(
                                        onClick = {
                                            viewModel.dismissSparkAlert()
                                            viewModel.useItem(healItem)
                                        },
                                        enabled = canUse,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            com.hv.pocket.core.ui.components.HvItemLabel(
                                                healItem.name,
                                                stringResource(R.string.battle_spark_use_item, itemDisplayName) + cdSuffix,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            if (itemDesc != null) {
                                                Text(
                                                    text = itemDesc,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (canUse) {
                                                        MaterialTheme.colorScheme.onError.copy(alpha = 0.9f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.battle_spark_no_heal_items),
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (bestHealSkill != null) {
                                Button(
                                    onClick = {
                                        viewModel.dismissSparkAlert()
                                        viewModel.castSkill(bestHealSkill, null)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.battle_spark_cast_heal,
                                            BattleNameTranslator.displaySkill(bestHealSkill.name, language),
                                        ),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissSparkAlert) {
                            Text(
                                stringResource(R.string.battle_spark_dismiss),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    },
                )
            }
            // 逃跑的二次确认：HV 端逃跑是「对自己」的动作（mode=magic, target=0），
            // 一次性执行会直接结束战斗，所以必须由玩家确认。
            uiState.pendingFleeSkill != null -> {
                val fleeSkill = uiState.pendingFleeSkill
                AlertDialog(
                    onDismissRequest = viewModel::dismissFleeConfirm,
                    modifier = Modifier.rotateDialogWithDevice(),
                    title = { Text("确认逃跑？", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("逃跑会立即结束当前战斗并放弃本场收益（竞技场 / 浴血擂台等场景可能无法逃跑）。")
                            Text(
                                text = "技能：" + BattleNameTranslator.displaySkill(
                                    fleeSkill?.name ?: "Flee",
                                    LocalConfiguration.current.locales[0]?.language.orEmpty(),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = viewModel::confirmFlee) { Text("逃跑") }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissFleeConfirm) { Text("取消") }
                    },
                )
            }
            uiState.isRiddle -> RiddlemasterDialog(
                riddle = uiState.riddle,
                imageBytes = uiState.riddleImageBytes,
                isLoading = uiState.isLoading || uiState.isRiddleImageLoading,
                isSubmitting = uiState.isRiddleSubmitting,
                onSubmit = viewModel::submitRiddleAnswer,
                onReloadImage = viewModel::retryRiddleImage,
                onRefresh = viewModel::refreshAfterRiddle,
            )
        }
    }
    }
}

/**
 * 战斗界面右下角的世界标识。
 * 异世界=星空青紫，主世界=橙金：爬塔途中通过通知进入主世界遭遇战时也能一眼分辨。
 */
@Composable
private fun BattleWorldBadge(isIsekai: Boolean, modifier: Modifier = Modifier) {
    val accent = if (isIsekai) Color(0xFF7DD3FC) else Color(0xFFFFB300)
    val bg = if (isIsekai) Color(0xFF163B5C).copy(alpha = 0.88f) else Color(0xFF3A2A00).copy(alpha = 0.88f)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(if (isIsekai) "🌌" else "🏛", style = MaterialTheme.typography.labelSmall)
            Text(
                text = if (isIsekai) "异世界" else "主世界",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 主布局// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BattleLayout(
    page: BattlePage,
    prefs: AppPreferences,
    log: List<BattleLogEntry>,
    logHeightFraction: Float,
    onLogHeightFractionChange: (Float) -> Unit,
    buffDisplay: String,
    actionsPerSecond: Float,
    lastLatencyMs: Long?,
    round: BattleRound?,
    isRefreshing: Boolean,
    isDebugTest: Boolean,
    selectedAction: String?,
    selectedSkill: QuickSkill?,
    selectedTargetIndex: Int?,
    hitPopups: List<BattleDamagePopup>,
    levelUpEvent: BattleLevelUpEvent? = null,
    onLevelUpConsumed: (Long) -> Unit = {},
    friendshipCannonEvent: FriendshipCannonEvent? = null,
    onFriendshipCannonConsumed: (Long) -> Unit = {},
    pauseHoldSignal: Long = 0L,
    onEnemyClick: (BattleEnemy) -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onExitDebug: () -> Unit,
    onEffectClick: (BattleEffect) -> Unit,
    onUseGem: (BattleItem) -> Unit,
    macros: List<com.hv.pocket.feature.battle.domain.BattleMacro>,
    onRunMacro: (com.hv.pocket.feature.battle.domain.BattleMacro) -> Unit,
    buttonRules: List<com.hv.pocket.feature.battle.domain.BattleRule> = emptyList(),
    shortcutColumns: Int = 0,
    shortcutRows: Int = 1,
    activeLoopRuleId: String? = null,
    onRunButtonRule: (com.hv.pocket.feature.battle.domain.BattleRule) -> Unit = {},
    onSkillSelect: (QuickSkill) -> Unit,
    onCastFriendlySelf: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 友好/增益技能（如细胞活化、守护、加速、生命火花等）是对自身施放，不高亮怪物，点两次技能图标即可释放
    val aiming = (selectedSkill != null && !selectedSkill.isFriendly) || selectedAction == "attack"
    val canCastSpark = remember(page.quickSkills, page.spells) {
        page.quickSkills.any {
            (it.skillId == 422 || it.name.equals("Spark of Life", ignoreCase = true)) && it.isAvailable
        } || page.spells.any {
            (it.skillId == 422 || it.name.equals("Spark of Life", ignoreCase = true)) && it.isAvailable
        }
    }
    val hasSparkActive = remember(page.playerEffects) {
        page.playerEffects.any {
            it.name.equals("Spark of Life", ignoreCase = true) ||
                it.iconUrl.contains("sparklife", ignoreCase = true)
        }
    }
    val missingSparkDanger = canCastSpark && !hasSparkActive
    val visibleSlots = remember(prefs) {
        prefs.battleLayoutOrder.filter { slot ->
            when (slot) {
                BattleModuleSlot.STATUS_BAR -> prefs.battleShowStatusBar
                BattleModuleSlot.ENEMY_LIST -> prefs.battleShowEnemyList
                BattleModuleSlot.LOG_DRAWER -> prefs.battleShowLogDrawer
                BattleModuleSlot.CUSTOM_BAR -> prefs.battleShowCustomBar
                BattleModuleSlot.QUICK_BAR -> prefs.battleShowQuickBar
                BattleModuleSlot.ACTION_BAR -> prefs.battleShowActionBar
            }
        }
    }
    val renderedSlots = remember(visibleSlots, buttonRules) {
        visibleSlots.filter { slot ->
            slot != BattleModuleSlot.CUSTOM_BAR || buttonRules.isNotEmpty()
        }
    }
    val activeGem = remember(page.items) {
        page.items.firstOrNull { it.isBattleGem && it.isAvailable }
    }
    val isNativeLandscape = LocalIsLandscape.current &&
        kotlin.math.abs(com.hv.pocket.core.ui.rotation.LocalUiRotationTarget.current) != 90

    if (isNativeLandscape) {
        // 原生横屏战斗布局：严格按用户自定义模块顺序从左到右排列，战斗日志固定收在怪物列表底部抽屉中（不额外占水平列宽）：
        // 例如 [动作栏(1列) | 玩家状态与Buff | 怪物双列列表+底部日志 | 快捷宏(1列) | 快捷技能(2×8)]
        val landscapeSlots = renderedSlots.filter { it != BattleModuleSlot.LOG_DRAWER }
        Row(
            modifier = modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding(),
        ) {
            landscapeSlots.forEachIndexed { idx, slot ->
                if (idx > 0) {
                    VerticalDivider()
                }
                when (slot) {
                    BattleModuleSlot.ACTION_BAR -> {
                        VerticalActionBar(
                            selectedAction = selectedAction,
                            isSkillSelected = selectedSkill != null,
                            spiritStanceActive = page.vitals.spiritStanceActive,
                            overchargeReady = page.vitals.overchargePercent >= 50,
                            onAction = onAction,
                            modifier = Modifier
                                .width(56.dp)
                                .fillMaxHeight(),
                        )
                    }

                    BattleModuleSlot.STATUS_BAR -> {
                        LandscapePlayerStatusPanel(
                            vitals = page.vitals,
                            playerEffects = page.playerEffects,
                            buffDisplay = buffDisplay,
                            sparkTriggered = page.sparkTriggered,
                            missingSparkDanger = missingSparkDanger,
                            actionsPerSecond = actionsPerSecond,
                            lastLatencyMs = lastLatencyMs,
                            round = round,
                            isRefreshing = isRefreshing,
                            isDebugTest = isDebugTest,
                            levelUpEvent = levelUpEvent,
                            onLevelUpConsumed = onLevelUpConsumed,
                            onOpenSettings = onOpenSettings,
                            onRefresh = onRefresh,
                            onExitDebug = onExitDebug,
                            onEffectClick = onEffectClick,
                            modifier = Modifier
                                .width(154.dp)
                                .fillMaxHeight(),
                        )
                    }

                    BattleModuleSlot.ENEMY_LIST -> {
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (activeGem != null) {
                                BattleGemBanner(
                                    gem = activeGem,
                                    onUse = { onUseGem(activeGem) },
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (prefs.battleShowLogDrawer) {
                                    BattleLogHost(
                                        log = log,
                                        heightFraction = logHeightFraction,
                                        onHeightFractionChange = onLogHeightFractionChange,
                                        layoutStyle = BattleLogLayoutStyle.BOTTOM_DRAWER,
                                        modifier = Modifier.fillMaxSize(),
                                    ) { bottomOverlayPadding ->
                                        Box(Modifier.fillMaxSize().padding(bottom = bottomOverlayPadding)) {
                                            BattleEnemyListHost(
                                                page = page,
                                                buffDisplay = buffDisplay,
                                                aiming = aiming,
                                                selectedTargetIndex = selectedTargetIndex,
                                                hitPopups = hitPopups,
                                                friendshipCannonEvent = friendshipCannonEvent,
                                                onFriendshipCannonConsumed = onFriendshipCannonConsumed,
                                                showHitEffects = prefs.battleShowHitEffects,
                                                showMonsterHp = prefs.battleShowMonsterHp,
                                                shortenMonsterHpBars = prefs.battleShortenMonsterHpBars,
                                                isActionBusy = isRefreshing,
                                                pauseHoldSignal = pauseHoldSignal,
                                                showFriendlySelfAction = selectedSkill?.isFriendly == true,
                                                onCastFriendlySelf = onCastFriendlySelf,
                                                onEnemyClick = onEnemyClick,
                                                onEffectClick = onEffectClick,
                                                layoutStyle = EnemyListLayoutStyle.COMPACT_CARDS,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            BattleWorldBadge(
                                                isIsekai = page.isIsekaiWorld,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(end = 8.dp, bottom = 4.dp),
                                            )
                                        }
                                    }
                                } else {
                                    BattleEnemyListHost(
                                        page = page,
                                        buffDisplay = buffDisplay,
                                        aiming = aiming,
                                        selectedTargetIndex = selectedTargetIndex,
                                        hitPopups = hitPopups,
                                        friendshipCannonEvent = friendshipCannonEvent,
                                        onFriendshipCannonConsumed = onFriendshipCannonConsumed,
                                        showHitEffects = prefs.battleShowHitEffects,
                                        showMonsterHp = prefs.battleShowMonsterHp,
                                        shortenMonsterHpBars = prefs.battleShortenMonsterHpBars,
                                        isActionBusy = isRefreshing,
                                        pauseHoldSignal = pauseHoldSignal,
                                        showFriendlySelfAction = selectedSkill?.isFriendly == true,
                                        onCastFriendlySelf = onCastFriendlySelf,
                                        onEnemyClick = onEnemyClick,
                                        onEffectClick = onEffectClick,
                                        layoutStyle = EnemyListLayoutStyle.COMPACT_CARDS,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    BattleWorldBadge(
                                        isIsekai = page.isIsekaiWorld,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 8.dp, bottom = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    BattleModuleSlot.LOG_DRAWER -> Unit

                    BattleModuleSlot.CUSTOM_BAR -> {
                        VerticalCustomShortcutBar(
                            macros = macros,
                            onRunMacro = onRunMacro,
                            buttonRules = buttonRules,
                            shortcutColumns = shortcutColumns,
                            shortcutRows = shortcutRows,
                            activeLoopRuleId = activeLoopRuleId,
                            onRunButtonRule = onRunButtonRule,
                            modifier = Modifier.fillMaxHeight(),
                        )
                    }

                    BattleModuleSlot.QUICK_BAR -> {
                        VerticalSwipeableQuickAndItemsBar(
                            items = page.items,
                            onUseItem = onUseGem,
                            autoCompact = prefs.battleQuickBarAutoCompact,
                            modifier = Modifier
                                .width(114.dp)
                                .fillMaxHeight(),
                        ) { contentModifier ->
                            VerticalQuickSkillBar(
                                skills = page.quickSkills,
                                selectedSkillId = selectedSkill?.skillId,
                                onSkillSelect = onSkillSelect,
                                autoCompact = prefs.battleQuickBarAutoCompact,
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier) {
        renderedSlots.forEachIndexed { idx, slot ->
            val isFirst = idx == 0
            when (slot) {
                BattleModuleSlot.STATUS_BAR -> {
                    PlayerStatusBar(
                        vitals = page.vitals,
                        playerEffects = page.playerEffects,
                        buffDisplay = buffDisplay,
                        sparkTriggered = page.sparkTriggered,
                        missingSparkDanger = missingSparkDanger,
                        actionsPerSecond = actionsPerSecond,
                        lastLatencyMs = lastLatencyMs,
                        round = round,
                        isRefreshing = isRefreshing,
                        isDebugTest = isDebugTest,
                        levelUpEvent = levelUpEvent,
                        onLevelUpConsumed = onLevelUpConsumed,
                        applyStatusBarPadding = isFirst,
                        onOpenSettings = onOpenSettings,
                        onRefresh = onRefresh,
                        onExitDebug = onExitDebug,
                        onEffectClick = onEffectClick,
                    )
                }

                BattleModuleSlot.ENEMY_LIST -> {
                    val slotModifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(if (isFirst) Modifier.statusBarsPadding() else Modifier)
                        .rotateViewportWithDevice()
                    Box(modifier = slotModifier) {
                        BattleEnemyListHost(
                            page = page,
                            buffDisplay = buffDisplay,
                            aiming = aiming,
                            selectedTargetIndex = selectedTargetIndex,
                            hitPopups = hitPopups,
                            friendshipCannonEvent = friendshipCannonEvent,
                            onFriendshipCannonConsumed = onFriendshipCannonConsumed,
                            showHitEffects = prefs.battleShowHitEffects,
                            showMonsterHp = prefs.battleShowMonsterHp,
                            shortenMonsterHpBars = prefs.battleShortenMonsterHpBars,
                            isActionBusy = isRefreshing,
                            pauseHoldSignal = pauseHoldSignal,
                            showFriendlySelfAction = selectedSkill?.isFriendly == true,
                            onCastFriendlySelf = onCastFriendlySelf,
                            onEnemyClick = onEnemyClick,
                            onEffectClick = onEffectClick,
                            layoutStyle = EnemyListLayoutStyle.COMPACT_CARDS,
                            modifier = Modifier.fillMaxSize(),
                        )
                        BattleWorldBadge(
                            isIsekai = page.isIsekaiWorld,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = 4.dp),
                        )
                    }
                }

                BattleModuleSlot.LOG_DRAWER -> {
                    val enemyIdx = renderedSlots.indexOf(BattleModuleSlot.ENEMY_LIST)
                    val expandDownward = enemyIdx >= 0 && idx < enemyIdx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isFirst) Modifier.statusBarsPadding() else Modifier),
                    ) {
                        DraggableBattleLogDrawer(
                            log = log,
                            heightFraction = logHeightFraction,
                            onHeightFractionChange = onLogHeightFractionChange,
                            hiddenHeight = 36.dp,
                            fullHeight = 260.dp,
                            expandDownward = expandDownward,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                BattleModuleSlot.CUSTOM_BAR -> {
                    Column(modifier = if (isFirst) Modifier.statusBarsPadding() else Modifier) {
                        HorizontalDivider()
                        CustomShortcutBar(
                            macros = macros,
                            onRunMacro = onRunMacro,
                            buttonRules = buttonRules,
                            shortcutColumns = shortcutColumns,
                            shortcutRows = shortcutRows,
                            activeLoopRuleId = activeLoopRuleId,
                            onRunButtonRule = onRunButtonRule,
                        )
                    }
                }

                BattleModuleSlot.QUICK_BAR -> {
                    Column(modifier = if (isFirst) Modifier.statusBarsPadding() else Modifier) {
                        HorizontalDivider()
                        if (activeGem != null) {
                            BattleGemBanner(
                                gem = activeGem,
                                onUse = { onUseGem(activeGem) },
                            )
                        }
                        SwipeableQuickAndItemsBar(
                            items = page.items,
                            onUseItem = onUseGem,
                            autoCompact = prefs.battleQuickBarAutoCompact,
                        ) {
                            QuickSkillBar(
                                skills = page.quickSkills,
                                selectedSkillId = selectedSkill?.skillId,
                                onSkillSelect = onSkillSelect,
                                autoCompact = prefs.battleQuickBarAutoCompact,
                            )
                        }
                    }
                }

                BattleModuleSlot.ACTION_BAR -> {
                    Column(modifier = if (isFirst) Modifier.statusBarsPadding() else Modifier) {
                        if (!prefs.battleShowQuickBar && activeGem != null) {
                            BattleGemBanner(
                                gem = activeGem,
                                onUse = { onUseGem(activeGem) },
                            )
                        }
                        ActionBar(
                            selectedAction = selectedAction,
                            isSkillSelected = selectedSkill != null,
                            spiritStanceActive = page.vitals.spiritStanceActive,
                            overchargeReady = page.vitals.overchargePercent >= 50,
                            onAction = onAction,
                        )
                    }
                }
            }
        }
    }
}

private enum class MacroHapticType {
    TRIGGER_LIGHT,
    TRIGGER_CONFIRM,
    MISCLICK_WARN,
    MISCLICK_CANCEL,
    HOLD_START,
    HOLD_TICK_1,
    HOLD_TICK_2,
    HOLD_COMPLETE,
}

private fun triggerMacroHaptic(context: Context, type: MacroHapticType) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        val effect = when (type) {
            MacroHapticType.TRIGGER_LIGHT -> VibrationEffect.createOneShot(18L, 90)
            MacroHapticType.TRIGGER_CONFIRM -> VibrationEffect.createOneShot(55L, 200)
            MacroHapticType.MISCLICK_WARN -> VibrationEffect.createWaveform(
                longArrayOf(0L, 22L, 45L, 22L),
                intArrayOf(0, 110, 0, 110),
                -1,
            )
            MacroHapticType.MISCLICK_CANCEL -> VibrationEffect.createOneShot(20L, 75)
            MacroHapticType.HOLD_START -> VibrationEffect.createOneShot(16L, 80)
            MacroHapticType.HOLD_TICK_1 -> VibrationEffect.createOneShot(28L, 130)
            MacroHapticType.HOLD_TICK_2 -> VibrationEffect.createOneShot(40L, 180)
            MacroHapticType.HOLD_COMPLETE -> VibrationEffect.createWaveform(
                longArrayOf(0L, 75L, 45L, 95L),
                intArrayOf(0, 230, 0, 255),
                -1,
            )
        }
        vibrator.vibrate(effect)
    }
}

@Composable
private fun MacroShortcutButton(
    macro: com.hv.pocket.feature.battle.domain.BattleMacro,
    onRunMacro: (com.hv.pocket.feature.battle.domain.BattleMacro) -> Unit,
    isVertical: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnRunMacro by rememberUpdatedState(onRunMacro)

    var armed by remember(macro.id, macro.confirmMode) { mutableStateOf(false) }
    var isHolding by remember(macro.id, macro.confirmMode) { mutableStateOf(false) }
    var holdProgress by remember(macro.id, macro.confirmMode) { mutableFloatStateOf(0f) }

    LaunchedEffect(armed) {
        if (armed) {
            delay(3000L)
            armed = false
        }
    }

    val confirmAccent = Color(0xFFFFB300)
    val isProtected = macro.confirmMode != MacroConfirmMode.NONE
    val isActiveConfirm = armed || isHolding

    val interactionModifier = when (macro.confirmMode) {
        MacroConfirmMode.NONE -> Modifier.clickable {
            if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.TRIGGER_LIGHT)
            currentOnRunMacro(macro)
        }
        MacroConfirmMode.DOUBLE_TAP -> Modifier.clickable {
            if (!armed) {
                armed = true
                if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.MISCLICK_WARN)
            } else {
                armed = false
                if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.TRIGGER_CONFIRM)
                currentOnRunMacro(macro)
            }
        }
        MacroConfirmMode.LONG_PRESS_3S -> Modifier.pointerInput(macro.id, macro.confirmMode, macro.hapticFeedback) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val startMs = SystemClock.elapsedRealtime()
                isHolding = true
                holdProgress = 0f
                var triggered = false
                if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.HOLD_START)
                val holdJob = coroutineScope.launch {
                    var lastSec = 0
                    while (true) {
                        val elapsed = SystemClock.elapsedRealtime() - startMs
                        holdProgress = (elapsed / 3000f).coerceIn(0f, 1f)
                        val sec = (elapsed / 1000L).toInt()
                        if (sec in 1..2 && sec > lastSec) {
                            lastSec = sec
                            if (macro.hapticFeedback) {
                                triggerMacroHaptic(
                                    context,
                                    if (sec == 1) MacroHapticType.HOLD_TICK_1 else MacroHapticType.HOLD_TICK_2,
                                )
                            }
                        }
                        if (elapsed >= 3000L) {
                            triggered = true
                            isHolding = false
                            holdProgress = 0f
                            if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.HOLD_COMPLETE)
                            currentOnRunMacro(macro)
                            break
                        }
                        delay(32L)
                    }
                }
                waitForUpOrCancellation()
                holdJob.cancel()
                if (!triggered) {
                    isHolding = false
                    holdProgress = 0f
                    if (macro.hapticFeedback) triggerMacroHaptic(context, MacroHapticType.MISCLICK_CANCEL)
                }
            }
        }
    }

    val displayLabel = when {
        armed -> "再点确认"
        isHolding -> {
            val remain = ((1f - holdProgress) * 3f).toInt().coerceIn(0, 2) + 1
            "按住 ${remain}s"
        }
        else -> macro.name
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
            armed -> confirmAccent.copy(alpha = 0.24f)
            else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        },
        border = BorderStroke(
            width = if (isActiveConfirm) 1.5.dp else 1.dp,
            color = when {
                isActiveConfirm -> confirmAccent
                isProtected -> confirmAccent.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier.then(interactionModifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 长按 3 秒蓄力进度条背景
            if (isHolding && holdProgress > 0f) {
                Box(
                    modifier = if (isVertical) {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(holdProgress)
                            .align(Alignment.BottomCenter)
                            .background(confirmAccent.copy(alpha = 0.34f))
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress)
                            .align(Alignment.CenterStart)
                            .background(confirmAccent.copy(alpha = 0.34f))
                    },
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isVertical) 4.dp else 6.dp, vertical = if (isVertical) 4.dp else 0.dp),
            ) {
                if (isVertical) {
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        fontWeight = if (isActiveConfirm) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isActiveConfirm) confirmAccent else MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    RotatableGlyphText(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isActiveConfirm) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isActiveConfirm) confirmAccent else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

/** 条件引擎「战斗快捷按钮」渲染组件：支持点击 X 次（防误触连点）与长按 X 秒蓄力触发。 */
@Composable
private fun RuleButtonShortcutButton(
    rule: com.hv.pocket.feature.battle.domain.BattleRule,
    isLoopRunning: Boolean,
    onRunRule: (com.hv.pocket.feature.battle.domain.BattleRule) -> Unit,
    isVertical: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnRunRule by rememberUpdatedState(onRunRule)
    var tapProgress by remember(rule.id, rule.buttonGestureMode, rule.buttonTapCount) { mutableStateOf(0) }
    var isHolding by remember(rule.id, rule.buttonGestureMode) { mutableStateOf(false) }
    var holdProgress by remember(rule.id, rule.buttonGestureMode) { mutableFloatStateOf(0f) }

    LaunchedEffect(tapProgress) {
        if (tapProgress > 0) {
            delay(3000L)
            tapProgress = 0
        }
    }

    val confirmAccent = MaterialTheme.colorScheme.tertiary
    val isProtected = rule.buttonGestureMode == com.hv.pocket.feature.battle.domain.ButtonGestureMode.LONG_PRESS ||
        rule.buttonTapCount > 1
    val isActiveConfirm = tapProgress > 0 || isHolding
    val targetTaps = rule.buttonTapCount.coerceAtLeast(1)
    val holdDurationMs = (rule.buttonHoldSeconds.coerceIn(0.3f, 10f) * 1000f).toLong()

    val interactionModifier = if (isLoopRunning) {
        // 本轮循环运行中：任意手势模式都支持单击立刻停止！
        Modifier.clickable {
            triggerMacroHaptic(context, MacroHapticType.MISCLICK_CANCEL)
            currentOnRunRule(rule)
        }
    } else when (rule.buttonGestureMode) {
        com.hv.pocket.feature.battle.domain.ButtonGestureMode.TAP_COUNT -> Modifier.clickable {
            if (targetTaps <= 1) {
                triggerMacroHaptic(context, MacroHapticType.TRIGGER_LIGHT)
                currentOnRunRule(rule)
            } else {
                val next = tapProgress + 1
                if (next >= targetTaps) {
                    tapProgress = 0
                    triggerMacroHaptic(context, MacroHapticType.TRIGGER_CONFIRM)
                    currentOnRunRule(rule)
                } else {
                    tapProgress = next
                    triggerMacroHaptic(context, MacroHapticType.MISCLICK_WARN)
                }
            }
        }
        com.hv.pocket.feature.battle.domain.ButtonGestureMode.LONG_PRESS -> Modifier.pointerInput(
            rule.id,
            rule.buttonGestureMode,
            holdDurationMs,
        ) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val startMs = SystemClock.elapsedRealtime()
                isHolding = true
                holdProgress = 0f
                var triggered = false
                triggerMacroHaptic(context, MacroHapticType.HOLD_START)
                val holdJob = coroutineScope.launch {
                    while (true) {
                        val elapsed = SystemClock.elapsedRealtime() - startMs
                        holdProgress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                        if (elapsed >= holdDurationMs) {
                            triggered = true
                            isHolding = false
                            holdProgress = 0f
                            triggerMacroHaptic(context, MacroHapticType.HOLD_COMPLETE)
                            currentOnRunRule(rule)
                            break
                        }
                        delay(32L)
                    }
                }
                waitForUpOrCancellation()
                holdJob.cancel()
                if (!triggered) {
                    isHolding = false
                    holdProgress = 0f
                    triggerMacroHaptic(context, MacroHapticType.MISCLICK_CANCEL)
                }
            }
        }
    }

    val displayLabel = when {
        isLoopRunning -> "⏹ 停止循环"
        tapProgress > 0 -> "再点 ${targetTaps - tapProgress} 次"
        isHolding -> {
            val remainSec = ((1f - holdProgress) * (holdDurationMs / 1000f)).coerceAtLeast(0.1f)
            String.format(java.util.Locale.US, "%.1fs", remainSec)
        }
        else -> rule.effectiveButtonLabel
    }

    val customBgColor = remember(rule.buttonColorHex) {
        parseShortcutHexColor(rule.buttonColorHex)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
            isLoopRunning -> Color(0xFF00838F).copy(alpha = 0.85f)
            tapProgress > 0 -> confirmAccent.copy(alpha = 0.24f)
            customBgColor != null -> customBgColor.copy(alpha = 0.88f)
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        },
        border = BorderStroke(
            width = if (isLoopRunning || isActiveConfirm) 1.5.dp else 1.dp,
            color = when {
                isLoopRunning -> Color(0xFF64FFDA)
                isActiveConfirm -> confirmAccent
                isProtected -> confirmAccent.copy(alpha = 0.5f)
                customBgColor != null -> Color.White.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            },
        ),
        modifier = modifier.then(interactionModifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isHolding && holdProgress > 0f) {
                Box(
                    modifier = if (isVertical) {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(holdProgress)
                            .align(Alignment.BottomCenter)
                            .background(confirmAccent.copy(alpha = 0.34f))
                    } else {
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress)
                            .align(Alignment.CenterStart)
                            .background(confirmAccent.copy(alpha = 0.34f))
                    },
                )
            }
            if (isVertical) {
                val verticalLines = remember(displayLabel) { formatVerticalShortcutLabel(displayLabel) }
                val verticalText = remember(verticalLines) { verticalLines.joinToString("\n") }
                androidx.compose.foundation.layout.BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 3.dp, vertical = 3.dp),
                ) {
                    val lineCount = verticalLines.size.coerceAtLeast(1)
                    val availDp = maxHeight.value.coerceAtLeast(14f)
                    val targetLineHeight = (availDp / lineCount).coerceIn(10f, 13.5f)
                    val fontSizeSp = when {
                        targetLineHeight >= 13f -> 11f
                        targetLineHeight >= 11.5f -> 10f
                        targetLineHeight >= 10.5f -> 9.2f
                        else -> 8.5f
                    }
                    val maxVisibleLines = (availDp / targetLineHeight).toInt().coerceAtLeast(1)
                    Text(
                        text = verticalText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = fontSizeSp.sp,
                            lineHeight = targetLineHeight.sp,
                        ),
                        fontWeight = if (isLoopRunning || isActiveConfirm) FontWeight.Bold else FontWeight.SemiBold,
                        color = when {
                            isLoopRunning || customBgColor != null -> Color.White
                            isActiveConfirm -> confirmAccent
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        textAlign = TextAlign.Center,
                        maxLines = maxVisibleLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                ) {
                    RotatableGlyphText(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isLoopRunning || isActiveConfirm) FontWeight.Bold else FontWeight.SemiBold,
                        color = when {
                            isLoopRunning || customBgColor != null -> Color.White
                            isActiveConfirm -> confirmAccent
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    )
                }
            }
        }
    }
}

/** 将快捷按钮文案转为竖直排列行：按字素（保留完整 Emoji）逐字竖排，短英文/数字（≤4 字符，如 SS、IMP、0.8s）同行保留。 */
private fun formatVerticalShortcutLabel(raw: String): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    val iter = java.text.BreakIterator.getCharacterInstance()
    iter.setText(trimmed)
    var start = iter.first()
    var end = iter.next()
    val asciiBuf = StringBuilder()

    fun flushAscii() {
        if (asciiBuf.isEmpty()) return
        val token = asciiBuf.toString()
        asciiBuf.setLength(0)
        if (token.length <= 4) {
            result += token
        } else {
            token.forEach { ch -> result += ch.toString() }
        }
    }

    while (end != java.text.BreakIterator.DONE) {
        val grapheme = trimmed.substring(start, end)
        if (grapheme.isBlank()) {
            flushAscii()
        } else if (grapheme.length == 1 && grapheme[0].code in 0x21..0x7E) {
            asciiBuf.append(grapheme[0])
        } else {
            flushAscii()
            result += grapheme
        }
        start = end
        end = iter.next()
    }
    flushAscii()
    return result
}

/** 自定义快捷按钮栏：支持自定义列数（0=自动, 1..4）与行数（1..3, 0=全部换行）以及单按钮颜色/Emoji。 */
@Composable
private fun CustomShortcutBar(
    macros: List<com.hv.pocket.feature.battle.domain.BattleMacro>,
    onRunMacro: (com.hv.pocket.feature.battle.domain.BattleMacro) -> Unit,
    buttonRules: List<com.hv.pocket.feature.battle.domain.BattleRule> = emptyList(),
    shortcutColumns: Int = 0,
    shortcutRows: Int = 1,
    activeLoopRuleId: String? = null,
    onRunButtonRule: (com.hv.pocket.feature.battle.domain.BattleRule) -> Unit = {},
) {
    if (buttonRules.isEmpty()) return
    val hasCustomGrid = buttonRules.any {
        it.buttonGridRow != null || it.buttonGridCol != null || it.buttonRowSpan > 1 || it.buttonColSpan > 1
    }
    // 自动单行模式（默认：未自定义网格时 <=3 均分，>3 横向滚动）
    if (shortcutColumns == 0 && shortcutRows == 1 && !hasCustomGrid) {
        val useScroll = buttonRules.size > 3
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (useScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            buttonRules.forEach { rule ->
                RuleButtonShortcutButton(
                    rule = rule,
                    isLoopRunning = activeLoopRuleId == rule.id,
                    onRunRule = onRunButtonRule,
                    isVertical = false,
                    modifier = Modifier
                        .then(if (useScroll) Modifier.width(104.dp) else Modifier.weight(1f))
                        .height(30.dp),
                )
            }
        }
        return
    }

    // 自定义 2D 自由网格模式（支持任意放置、留空与跨行/跨列拉伸）
    val grid = remember(buttonRules, shortcutColumns, shortcutRows) {
        com.hv.pocket.feature.battle.domain.ShortcutGridLayout.resolve(
            rules = buttonRules,
            columnsSetting = shortcutColumns,
            rowsSetting = shortcutRows,
        )
    }
    val cellHeight = 32.dp
    val gap = 5.dp
    val totalHeight = cellHeight * grid.rows + gap * (grid.rows - 1).coerceAtLeast(0)
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .height(totalHeight),
    ) {
        val cellWidth = (maxWidth - gap * (grid.columns - 1).coerceAtLeast(0)) / grid.columns
        grid.placements.forEach { p ->
            val btnW = cellWidth * p.colSpan + gap * (p.colSpan - 1)
            val btnH = cellHeight * p.rowSpan + gap * (p.rowSpan - 1)
            RuleButtonShortcutButton(
                rule = p.rule,
                isLoopRunning = activeLoopRuleId == p.rule.id,
                onRunRule = onRunButtonRule,
                isVertical = false,
                modifier = Modifier
                    .offset(x = (cellWidth + gap) * p.col, y = (cellHeight + gap) * p.row)
                    .width(btnW)
                    .height(btnH),
            )
        }
    }
}

/** 原生横屏专用：竖向 1 列玩家状态与 Buff 面板，避免宽行被挤爆。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapePlayerStatusPanel(
    vitals: BattleVitals?,
    playerEffects: List<BattleEffect>,
    buffDisplay: String,
    sparkTriggered: Boolean,
    missingSparkDanger: Boolean,
    actionsPerSecond: Float,
    lastLatencyMs: Long?,
    round: BattleRound?,
    isRefreshing: Boolean,
    isDebugTest: Boolean,
    levelUpEvent: BattleLevelUpEvent? = null,
    onLevelUpConsumed: (Long) -> Unit = {},
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onExitDebug: () -> Unit,
    onEffectClick: (BattleEffect) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (vitals == null) return
    val dangerBlink = if (missingSparkDanger) {
        val transition = rememberInfiniteTransition(label = "ls_missing_spark_danger")
        transition.animateFloat(
            initialValue = 0.12f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 450, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ls_missing_spark_danger_alpha",
        ).value
    } else {
        0f
    }
    val statusBg = when {
        missingSparkDanger -> Color(0xFFD32F2F).copy(alpha = dangerBlink)
        sparkTriggered -> Color(0xFFC2185B).copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(modifier = modifier) {
    Surface(
        color = statusBg,
        border = if (missingSparkDanger) {
            BorderStroke(2.dp, Color(0xFFFF1744).copy(alpha = (dangerBlink * 2.2f).coerceIn(0.35f, 1f)))
        } else null,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isDebugTest) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🛠️ 沙盒",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                        )
                        TextButton(
                            onClick = onExitDebug,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(24.dp),
                        ) {
                            Text(
                                stringResource(R.string.battle_debug_exit),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // 顶部紧凑状态栏：场次 + 速率 + 设置/刷新
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (round != null) "${round.current}/${round.total}" else "1/1",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.battle_round_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.battle_action_rate_value, actionsPerSecond),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (actionsPerSecond >= 3f) HP_COLOR else MP_COLOR,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.battle_action_rate),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        val lsLatencyColor = when {
                            lastLatencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            lastLatencyMs <= 300L -> HP_COLOR
                            lastLatencyMs <= 600L -> OC_COLOR
                            else -> SP_COLOR
                        }
                        Text(
                            text = if (lastLatencyMs != null) "${lastLatencyMs}ms" else "--ms",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = lsLatencyColor,
                            maxLines = 1,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.battle_settings_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (!isDebugTest) {
                        IconButton(onClick = onRefresh, modifier = Modifier.size(24.dp)) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.common_refresh),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }

            // OC + HP/MP/SP 紧凑四条进度条
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // OC 行：标题+徽标+百分比，下方 10 颗能量点
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "OC",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = OC_COLOR,
                            )
                            if (vitals.spiritStanceActive) {
                                Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.22f)) {
                                    Text(
                                        text = stringResource(R.string.battle_action_spirit_on),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = OC_COLOR,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                                    )
                                }
                            } else if (vitals.overchargePercent >= 100) {
                                Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.16f)) {
                                    Text(
                                        text = stringResource(R.string.battle_oc_ready),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = OC_COLOR,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${vitals.overchargePercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = OC_COLOR,
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (idx in 0 until 10) {
                            val fillFraction = (vitals.overchargeOrbs - idx).coerceIn(0f, 1f)
                            val dotColor = when {
                                fillFraction >= 0.99f -> OC_COLOR
                                fillFraction > 0.05f -> OC_COLOR.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                            }
                            Box(modifier = Modifier.size(7.dp).background(dotColor, CircleShape))
                        }
                    }
                }
                LandscapeVitalBar(label = "HP", value = vitals.hp, percent = vitals.hpPercent, color = HP_COLOR)
                LandscapeVitalBar(label = "MP", value = vitals.mp, percent = vitals.mpPercent, color = MP_COLOR)
                LandscapeVitalBar(label = "SP", value = vitals.sp, percent = vitals.spPercent, color = SP_COLOR)
            }

            if (playerEffects.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                val (potionEffects, regularEffects) = remember(playerEffects) {
                    val (potions, regular) = playerEffects.partition { it.isPotionEffect }
                    potions to regular.sortedByDescending { it.isChanneling }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (regularEffects.isNotEmpty()) {
                        LandscapeEffectsFlow(
                            effects = regularEffects,
                            display = buffDisplay,
                            prefixTag = null,
                            onEffectClick = onEffectClick,
                        )
                    }
                    if (potionEffects.isNotEmpty()) {
                        LandscapeEffectsFlow(
                            effects = potionEffects,
                            display = buffDisplay,
                            prefixTag = "🧪 ${stringResource(R.string.battle_buff_potions_tag)}",
                            onEffectClick = onEffectClick,
                        )
                    }
                }
            }
            vitals.expPercent?.let { expFrac ->
                SubtleExpProgressBar(
                    progress = expFrac,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (levelUpEvent != null) {
        StatusBarLevelUpOverlay(
            event = levelUpEvent,
            onFinished = { onLevelUpConsumed(levelUpEvent.id) },
            modifier = Modifier.matchParentSize(),
        )
    }
    }
}

@Composable
private fun LandscapeVitalBar(
    label: String,
    value: String,
    percent: Int,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text(
                text = value.ifBlank { "${percent.coerceIn(0, 100)}%" },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(color.copy(alpha = 0.16f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent.coerceIn(0, 100) / 100f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(3.dp)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapeEffectsFlow(
    effects: List<BattleEffect>,
    display: String,
    prefixTag: String?,
    onEffectClick: (BattleEffect) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val hasExpiring = effects.any { !it.isChanneling && it.durationTurns != null && it.durationTurns in 0..3 }
    val blinkAlphaState = if (hasExpiring) {
        val blinkTransition = rememberInfiniteTransition(label = "ls_player_effect_blink")
        blinkTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ls_player_effect_blink_alpha",
        )
    } else null

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (prefixTag != null) {
            Text(
                text = prefixTag,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            effects.forEach { effect ->
                val name = remember(effect.name, language) {
                    BattleLogTranslator.displayEffectName(effect.name, language)
                }
                val isChanneling = effect.isChanneling
                val isFallenShield = effect.iconUrl.contains("fallenshield", ignoreCase = true)
                val isExpiring = !isChanneling && effect.durationTurns != null && effect.durationTurns in 0..3
                val bgColor = when {
                    isFallenShield -> Color(0xFFD81B60).copy(alpha = 0.22f)
                    isChanneling -> Color(0xFF7B1FA2).copy(alpha = 0.20f)
                    isExpiring -> Color(0xFFE65100).copy(alpha = 0.20f)
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                }
                val borderColor = when {
                    isFallenShield -> Color(0xFFD81B60)
                    isChanneling -> Color(0xFF00ACC1)
                    isExpiring -> Color(0xFFE65100)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                }
                val rainbowModifier = if (isChanneling) {
                    val infiniteTransition = rememberInfiniteTransition(label = "ls_channeling_rainbow")
                    val phase by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 240f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1600, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "ls_channeling_rainbow_phase",
                    )
                    val rainbowBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFF5252), Color(0xFFFFAB40), Color(0xFFFFFF00),
                            Color(0xFF69F0AE), Color(0xFF40C4FF), Color(0xFFE040FB), Color(0xFFFF5252),
                        ),
                        start = Offset(phase - 240f, 0f),
                        end = Offset(phase, 60f),
                    )
                    Modifier.border(width = 2.dp, brush = rainbowBrush, shape = RoundedCornerShape(6.dp))
                } else Modifier

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = bgColor,
                    border = if (isChanneling) null else BorderStroke(if (isExpiring) 1.5.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .graphicsLayer { alpha = if (isExpiring) blinkAlphaState?.value ?: 1f else 1f }
                        .then(rainbowModifier)
                        .clickable { onEffectClick(effect) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (display != "text") {
                            EffectIconWithTimer(
                                iconUrl = effect.iconUrl,
                                name = name,
                                durationTurns = effect.durationTurns,
                                stacks = effect.stacks,
                                isAutocast = effect.isAutocast,
                                isExpiring = isExpiring,
                            )
                        }
                        if (isChanneling || display == "text" || display == "both") {
                            Text(
                                text = if (isChanneling) "✨$name" else name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = if (isChanneling) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (isChanneling) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 原生横屏专用：竖向 1 列 6 个基础动作按钮，与相机横屏侧栏对齐。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerticalActionBar(
    selectedAction: String?,
    isSkillSelected: Boolean,
    spiritStanceActive: Boolean,
    overchargeReady: Boolean,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inspectingAction by remember { mutableStateOf<String?>(null) }
    val actions = listOf(
        "attack" to R.string.battle_action_attack,
        "skill" to R.string.battle_action_skill,
        "items" to R.string.battle_action_items,
        "spirit" to R.string.battle_action_spirit,
        "defend" to R.string.battle_action_defend,
        "focus" to R.string.battle_action_focus,
    )
    Column(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        actions.forEach { (key, labelId) ->
            val isSpirit = key == "spirit"
            val active = (key == selectedAction) || (key == "skill" && isSkillSelected) || (isSpirit && spiritStanceActive)
            val bgColor = when {
                isSpirit && spiritStanceActive -> OC_COLOR.copy(alpha = 0.28f)
                isSpirit && overchargeReady -> OC_COLOR.copy(alpha = 0.12f)
                active -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val border = when {
                isSpirit && spiritStanceActive -> BorderStroke(1.5.dp, OC_COLOR)
                isSpirit && overchargeReady -> BorderStroke(1.dp, OC_COLOR.copy(alpha = 0.7f))
                active -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                else -> null
            }
            val textColor = when {
                isSpirit && spiritStanceActive -> OC_COLOR
                active -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val labelText = if (isSpirit && spiritStanceActive) {
                stringResource(R.string.battle_action_spirit_on)
            } else {
                stringResource(labelId)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = bgColor,
                border = border,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onAction(key) },
                        onLongClick = { inspectingAction = key },
                    ),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    inspectingAction?.let { key ->
        BattleActionInfoDialog(
            actionKey = key,
            onDismiss = { inspectingAction = null },
        )
    }
}

/** 原生横屏专用：自定义快捷按钮栏，与竖屏 2D 网格布局保持一致（行列转置：竖屏行→横屏列，竖屏列→横屏行）。 */
@Composable
private fun VerticalCustomShortcutBar(
    macros: List<com.hv.pocket.feature.battle.domain.BattleMacro>,
    onRunMacro: (com.hv.pocket.feature.battle.domain.BattleMacro) -> Unit,
    buttonRules: List<com.hv.pocket.feature.battle.domain.BattleRule> = emptyList(),
    shortcutColumns: Int = 0,
    shortcutRows: Int = 1,
    activeLoopRuleId: String? = null,
    onRunButtonRule: (com.hv.pocket.feature.battle.domain.BattleRule) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (buttonRules.isEmpty()) return
    val hasCustomGrid = buttonRules.any {
        it.buttonGridRow != null || it.buttonGridCol != null || it.buttonRowSpan > 1 || it.buttonColSpan > 1
    }
    // 自动单行模式（与竖屏默认单行一致，按列表顺序从上到下排列）
    if (shortcutColumns == 0 && shortcutRows == 1 && !hasCustomGrid) {
        val useScroll = buttonRules.size > 4
        Column(
            modifier = modifier
                .width(56.dp)
                .then(if (useScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            buttonRules.forEach { rule ->
                RuleButtonShortcutButton(
                    rule = rule,
                    isLoopRunning = activeLoopRuleId == rule.id,
                    onRunRule = onRunButtonRule,
                    isVertical = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (useScroll) Modifier.height(72.dp) else Modifier.weight(1f)),
                )
            }
        }
        return
    }

    // 自定义 2D 自由网格模式：复用 ShortcutGridLayout.resolve 并转置映射到竖条，保留位置、留空与跨格拉伸
    val grid = remember(buttonRules, shortcutColumns, shortcutRows) {
        com.hv.pocket.feature.battle.domain.ShortcutGridLayout.resolve(
            rules = buttonRules,
            columnsSetting = shortcutColumns,
            rowsSetting = shortcutRows,
        )
    }
    val lsCols = grid.rows.coerceAtLeast(1)
    val lsRows = grid.columns.coerceAtLeast(1)
    val barWidth = when (lsCols) {
        1 -> 56.dp
        2 -> 106.dp
        else -> (50 * lsCols + 6).coerceAtMost(168).dp
    }
    val gap = 4.dp
    val minCellHeight = 44.dp

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .width(barWidth)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        val cellWidth = (maxWidth - gap * (lsCols - 1).coerceAtLeast(0)) / lsCols
        val fittedCellHeight = (maxHeight - gap * (lsRows - 1).coerceAtLeast(0)) / lsRows
        val needScroll = fittedCellHeight < minCellHeight
        val cellHeight = if (needScroll) minCellHeight else fittedCellHeight
        val contentHeight = cellHeight * lsRows + gap * (lsRows - 1).coerceAtLeast(0)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (needScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentHeight),
            ) {
                grid.placements.forEach { p ->
                    val btnW = cellWidth * p.rowSpan + gap * (p.rowSpan - 1)
                    val btnH = cellHeight * p.colSpan + gap * (p.colSpan - 1)
                    RuleButtonShortcutButton(
                        rule = p.rule,
                        isLoopRunning = activeLoopRuleId == p.rule.id,
                        onRunRule = onRunButtonRule,
                        isVertical = true,
                        modifier = Modifier
                            .offset(x = (cellWidth + gap) * p.row, y = (cellHeight + gap) * p.col)
                            .width(btnW)
                            .height(btnH),
                    )
                }
            }
        }
    }
}

/** 原生横屏专用：竖向 2 列 × 最多 8 行（共 16 格）快捷技能栏，一屏铺满免滚动。 */
@Composable
private fun VerticalQuickSkillBar(
    skills: List<QuickSkill>,
    selectedSkillId: Int?,
    onSkillSelect: (QuickSkill) -> Unit,
    autoCompact: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    var inspectingSkill by remember { mutableStateOf<QuickSkill?>(null) }
    inspectingSkill?.let { sk ->
        BattleSkillInfoDialog(
            skillId = sk.skillId,
            skillName = sk.name,
            iconUrl = sk.iconUrl,
            currentCooldown = sk.cooldownTurns,
            language = language,
            onDismiss = { inspectingSkill = null },
        )
    }
    if (!autoCompact) {
        val bySlot = remember(skills) {
            val map = HashMap<Int, QuickSkill>(skills.size)
            skills.forEachIndexed { idx, sk ->
                val target = if (sk.slotIndex in 0..15) sk.slotIndex else idx
                if (target in 0..15 && !map.containsKey(target)) map[target] = sk
            }
            map
        }
        Column(
            modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (rowIdx in 0 until 8) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val leftSlot = rowIdx
                    val rightSlot = rowIdx + 8
                    val leftSkill = bySlot[leftSlot]
                    if (leftSkill != null) {
                        CompactLandscapeQuickSkillCell(
                            skill = leftSkill,
                            selected = leftSkill.isAvailable && leftSkill.skillId == selectedSkillId,
                            language = language,
                            onClick = { onSkillSelect(leftSkill) },
                            onLongClick = { inspectingSkill = leftSkill },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${leftSlot + 1}",
                                    fontSize = 8.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                )
                            }
                        }
                    }
                    val rightSkill = bySlot[rightSlot]
                    if (rightSkill != null) {
                        CompactLandscapeQuickSkillCell(
                            skill = rightSkill,
                            selected = rightSkill.isAvailable && rightSkill.skillId == selectedSkillId,
                            language = language,
                            onClick = { onSkillSelect(rightSkill) },
                            onLongClick = { inspectingSkill = rightSkill },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${rightSlot + 1}",
                                    fontSize = 8.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }
    if (skills.isEmpty()) {
        Box(modifier = modifier.padding(6.dp), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.battle_quick_skills_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val visibleSkills = skills.take(16)
    val rows = if (visibleSkills.size <= 8) {
        visibleSkills.map { listOf(it) }
    } else {
        val half = (visibleSkills.size + 1) / 2
        val col1 = visibleSkills.take(half)
        val col2 = visibleSkills.drop(half)
        (0 until half).map { r ->
            listOfNotNull(col1.getOrNull(r), col2.getOrNull(r))
        }
    }
    val colCount = if (visibleSkills.size <= 8) 1 else 2

    Column(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        rows.forEach { rowSkills ->
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                rowSkills.forEach { skill ->
                    CompactLandscapeQuickSkillCell(
                        skill = skill,
                        selected = skill.isAvailable && skill.skillId == selectedSkillId,
                        language = language,
                        onClick = { onSkillSelect(skill) },
                        onLongClick = { inspectingSkill = skill },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat((colCount - rowSkills.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactLandscapeQuickSkillCell(
    skill: QuickSkill,
    selected: Boolean,
    language: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = BattleNameTranslator.displaySkill(skill.name, language)
    val cooldown = skill.cooldownTurns
    val cooldownLabel = cooldown?.let { pluralStringResource(R.plurals.battle_cooldown_turns, it, it) }

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .combinedClickable(
                onClick = { if (skill.isAvailable) onClick() },
                onLongClick = onLongClick,
            )
            .semantics { if (cooldownLabel != null) stateDescription = cooldownLabel },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(24.dp).background(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    RoundedCornerShape(5.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                val iconAlpha = if (skill.isAvailable) 1f else 0.42f
                if (skill.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = fullIconUrl(skill.iconUrl),
                        contentDescription = label,
                        modifier = Modifier.size(24.dp).alpha(iconAlpha),
                    )
                } else {
                    Text(
                        label.take(2),
                        modifier = Modifier.alpha(iconAlpha),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (skill.hotkey.isNotBlank()) {
                    Text(
                        text = skill.hotkey.uppercase(),
                        modifier = Modifier.align(Alignment.TopStart)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 2.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 6.5.sp,
                    )
                }
                if (cooldown != null && cooldown > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cooldown.toString(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 点击任意玩家 Buff 或怪物 Debuff 弹出的效果详情弹窗。 */
@Composable
private fun BattleEffectDetailDialog(
    effect: BattleEffect,
    onDismiss: () -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val displayName = remember(effect.name, language) {
        BattleLogTranslator.displayEffectName(effect.name, language)
    }
    val displayDesc = remember(effect.name, effect.description, language) {
        BattleLogTranslator.displayEffectDescription(effect.name, effect.description, language)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EffectIconWithTimer(
                    iconUrl = effect.iconUrl,
                    name = displayName,
                    durationTurns = effect.durationTurns,
                    stacks = effect.stacks,
                    isAutocast = effect.isAutocast,
                    isExpiring = effect.durationTurns != null && effect.durationTurns <= 3,
                )
                Column {
                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (displayName != effect.name) {
                        Text(
                            effect.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val timeLine = when {
                    effect.durationTurns != null -> stringResource(R.string.battle_effect_duration_turns, effect.durationTurns)
                    effect.isAutocast -> stringResource(R.string.battle_effect_autocast)
                    else -> null
                }
                if (timeLine != null) {
                    Text(
                        text = timeLine,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (effect.stacks != null && effect.stacks > 1) {
                    Text(
                        text = stringResource(R.string.battle_effect_stacks, effect.stacks),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = displayDesc.ifBlank { stringResource(R.string.battle_effect_no_desc) },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (language == "zh" && effect.description.isNotBlank() && displayDesc != effect.description) {
                    Text(
                        text = effect.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_close)) }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 敌人区（核心，可滚动）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EnemiesSection(
    page: BattlePage,
    buffDisplay: String,
    aiming: Boolean,
    showFriendlySelfAction: Boolean,
    onCastFriendlySelf: () -> Unit,
    onEnemyClick: (BattleEnemy) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.battle_enemies_header, page.enemies.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(page.enemies, key = { it.targetIndex }) { enemy ->
                EnemyCard(
                    enemy = enemy,
                    buffDisplay = buffDisplay,
                    clickable = aiming,
                    onClick = { onEnemyClick(enemy) },
                )
            }
        }
    }
}

@Composable
private fun EnemyCard(
    enemy: BattleEnemy,
    buffDisplay: String,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val eliteAccent = parseEliteColor(enemy.eliteColorHex) ?: ELITE_GOLD
    val cardBg = if (enemy.isElite) {
        eliteAccent.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        clickable -> MaterialTheme.colorScheme.primary
        enemy.isElite -> eliteAccent
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        tonalElevation = if (clickable) 3.dp else if (enemy.isElite) 2.dp else 1.dp,
        border = BorderStroke(if (clickable || enemy.isElite) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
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
                            clickable -> MaterialTheme.colorScheme.primary
                            enemy.isElite -> eliteAccent
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = slotLetter.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                clickable -> MaterialTheme.colorScheme.onPrimary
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
                Text("HP ${enemy.hp}", style = MaterialTheme.typography.labelMedium, color = HP_COLOR, fontWeight = FontWeight.Bold)
            }

            EnemyBar(enemy.hpPercent, HP_COLOR)
            EnemyBar(enemy.mpPercent, MP_COLOR)
            EnemyBar(enemy.spPercent, SP_COLOR)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (enemy.effects.isNotEmpty()) {
                    EnemyEffects(enemy.effects, buffDisplay)
                }
            }
        }
    }
}

private fun parseEliteColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

@Composable
private fun EnemyEffects(effects: List<BattleEffect>, display: String) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val hasExpiring = effects.any { !it.isChanneling && it.durationTurns != null && it.durationTurns in 0..3 }
    val blinkAlphaState = if (hasExpiring) {
        val blinkTransition = rememberInfiniteTransition(label = "player_effect_blink")
        blinkTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "player_effect_blink_alpha",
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
            when (display) {
                "text" -> EffectTextTag(name)
                "both" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        EffectIcon(effect.iconUrl, name)
                        EffectTextTag(name)
                    }
                }
                else -> EffectIcon(effect.iconUrl, name)
            }
        }
    }
}

@Composable
private fun EffectIcon(iconUrl: String, name: String) {
    Box(
        modifier = Modifier.size(20.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl.isNotBlank()) {
            AsyncImage(
                model = fullIconUrl(iconUrl),
                contentDescription = name,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(name.take(1), fontSize = 10.sp, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun EffectTextTag(name: String) {
    Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun EnemyBar(value: Int, color: Color) {
    Box(
        modifier = Modifier.fillMaxWidth().height(6.dp).background(color.copy(alpha = 0.18f), RoundedCornerShape(3.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color, RoundedCornerShape(3.dp))
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 战斗日志（可隐藏 / 精简 / 展开 + 彩色动作 Emoji）
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 战斗中随机拾取的宝石/特殊消耗品气泡（#ikey_p），位于快捷栏上方，直观展示名称与效果，点击即用。
 */
@Composable
private fun BattleGemBanner(
    gem: BattleItem,
    onUse: () -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val displayName = remember(gem.name, language) {
        BattleNameTranslator.displayItem(gem.name, language)
    }
    val lower = gem.name.lowercase()
    val isMystic = lower.contains("mystic")
    val accent = when {
        isMystic -> Color(0xFFAB47BC)
        lower.contains("health") -> Color(0xFF43A047)
        lower.contains("mana") -> Color(0xFF1E88E5)
        lower.contains("spirit") -> Color(0xFFE53935)
        else -> MaterialTheme.colorScheme.tertiary
    }
    val effectDesc = when {
        isMystic -> stringResource(R.string.battle_gem_mystic_desc)
        lower.contains("health") -> stringResource(R.string.battle_gem_health_desc)
        lower.contains("mana") -> stringResource(R.string.battle_gem_mana_desc)
        lower.contains("spirit") -> stringResource(R.string.battle_gem_spirit_desc)
        else -> HvDictionary.itemDescription(gem.name, language).orEmpty()
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, accent),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(onClick = onUse),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = if (isMystic) "✨💎" else "💎", fontSize = 15.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (effectDesc.isNotBlank()) {
                    Text(
                        text = effectDesc,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent,
            ) {
                RotatableGlyphText(
                    text = stringResource(R.string.battle_gem_tap_use),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 快捷技能（最多 16 槽：紧凑两行等宽网格，适合快节奏单指点按）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun QuickSkillBar(
    skills: List<QuickSkill>,
    selectedSkillId: Int?,
    onSkillSelect: (QuickSkill) -> Unit,
    autoCompact: Boolean = true,
    fixedColumns: Int? = null,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    var inspectingSkill by remember { mutableStateOf<QuickSkill?>(null) }
    inspectingSkill?.let { sk ->
        BattleSkillInfoDialog(
            skillId = sk.skillId,
            skillName = sk.name,
            iconUrl = sk.iconUrl,
            currentCooldown = sk.cooldownTurns,
            language = language,
            onDismiss = { inspectingSkill = null },
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!autoCompact) {
            val bySlot = remember(skills) {
                val map = HashMap<Int, QuickSkill>(skills.size)
                skills.forEachIndexed { idx, sk ->
                    val target = if (sk.slotIndex in 0..15) sk.slotIndex else idx
                    if (target in 0..15 && !map.containsKey(target)) map[target] = sk
                }
                map
            }
            for (rowStart in listOf(0, 8)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    for (slot in rowStart until rowStart + 8) {
                        val sk = bySlot[slot]
                        if (sk != null) {
                            QuickSkillCell(
                                skill = sk,
                                selected = sk.isAvailable && sk.skillId == selectedSkillId,
                                language = language,
                                onClick = { onSkillSelect(sk) },
                                onLongClick = { inspectingSkill = sk },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f).height(50.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    RotatableGlyphText(
                                        text = "${slot + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return
        }
        if (skills.isEmpty()) {
            Text(
                stringResource(R.string.battle_quick_skills_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(4.dp),
            )
            return
        }

        val visibleSkills = skills.take(16)
        val rows = if (fixedColumns != null && fixedColumns > 0) {
            visibleSkills.chunked(fixedColumns)
        } else if (visibleSkills.size <= 8) {
            listOf(visibleSkills)
        } else {
            val splitAt = (visibleSkills.size + 1) / 2
            listOf(visibleSkills.take(splitAt), visibleSkills.drop(splitAt))
        }
        val columns = fixedColumns ?: rows.maxOf { it.size }.coerceAtLeast(1)

        rows.forEach { rowSkills ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowSkills.forEach { skill ->
                    QuickSkillCell(
                        skill = skill,
                        selected = skill.isAvailable && skill.skillId == selectedSkillId,
                        language = language,
                        onClick = { onSkillSelect(skill) },
                        onLongClick = { inspectingSkill = skill },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat((columns - rowSkills.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickSkillCell(
    skill: QuickSkill,
    selected: Boolean,
    language: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = BattleNameTranslator.displaySkill(skill.name, language)
    val cooldown = skill.cooldownTurns
    val cooldownLabel = cooldown?.let { pluralStringResource(R.plurals.battle_cooldown_turns, it, it) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .combinedClickable(
                onClick = { if (skill.isAvailable) onClick() },
                onLongClick = onLongClick,
            )
            .semantics { if (cooldownLabel != null) stateDescription = cooldownLabel },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(30.dp).rotateWithDevice().background(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    RoundedCornerShape(6.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                val iconAlpha = if (skill.isAvailable) 1f else 0.42f
                if (skill.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = fullIconUrl(skill.iconUrl),
                        contentDescription = label,
                        modifier = Modifier.size(30.dp).alpha(iconAlpha),
                    )
                } else {
                    Text(
                        label.take(2),
                        modifier = Modifier.alpha(iconAlpha),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (skill.hotkey.isNotBlank()) {
                    Text(
                        text = skill.hotkey.uppercase(),
                        modifier = Modifier.align(Alignment.TopStart)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 2.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp,
                    )
                }
                if (cooldown != null && cooldown > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cooldown.toString(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            RotatableGlyphText(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 底部动作栏
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionBar(
    selectedAction: String?,
    isSkillSelected: Boolean,
    spiritStanceActive: Boolean,
    overchargeReady: Boolean,
    onAction: (String) -> Unit,
    twoRowGrid: Boolean = false,
) {
    var inspectingAction by remember { mutableStateOf<String?>(null) }
    val actions = listOf(
        "attack" to R.string.battle_action_attack,
        "skill" to R.string.battle_action_skill,
        "items" to R.string.battle_action_items,
        "spirit" to R.string.battle_action_spirit,
        "defend" to R.string.battle_action_defend,
        "focus" to R.string.battle_action_focus,
    )
    val actionRows = if (twoRowGrid) actions.chunked(3) else listOf(actions)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        actionRows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                rowItems.forEach { (key, labelId) ->
                    val isSpirit = key == "spirit"
                    val active = (key == selectedAction) || (key == "skill" && isSkillSelected) || (isSpirit && spiritStanceActive)
                    val bgColor = when {
                        isSpirit && spiritStanceActive -> OC_COLOR.copy(alpha = 0.28f)
                        isSpirit && overchargeReady -> OC_COLOR.copy(alpha = 0.12f)
                        active -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val border = when {
                        isSpirit && spiritStanceActive -> BorderStroke(1.5.dp, OC_COLOR)
                        isSpirit && overchargeReady -> BorderStroke(1.dp, OC_COLOR.copy(alpha = 0.7f))
                        active -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        else -> null
                    }
                    val textColor = when {
                        isSpirit && spiritStanceActive -> OC_COLOR
                        active -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val labelText = if (isSpirit && spiritStanceActive) {
                        stringResource(R.string.battle_action_spirit_on)
                    } else {
                        stringResource(labelId)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bgColor,
                        border = border,
                        modifier = Modifier
                            .weight(if (!twoRowGrid && isSpirit) 1.35f else 1f)
                            .padding(horizontal = 2.dp)
                            .combinedClickable(
                                onClick = { onAction(key) },
                                onLongClick = { inspectingAction = key },
                            ),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            RotatableGlyphText(
                                text = labelText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor,
                            )
                        }
                    }
                }
            }
        }
    }
    inspectingAction?.let { key ->
        BattleActionInfoDialog(
            actionKey = key,
            onDismiss = { inspectingAction = null },
        )
    }
}

/** 底部战斗动作栏长按说明弹窗（参考 ehwiki.org/wiki/Battles/Chinese）。 */
@Composable
private fun BattleActionInfoDialog(
    actionKey: String,
    onDismiss: () -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = language.startsWith("zh", ignoreCase = true)
    val (title, subtitle, body) = when (actionKey) {
        "attack" -> Triple(
            if (isZh) "攻击" else "Attack",
            if (isZh) "Attack · 基础物理攻击" else "Basic Physical Attack",
            if (isZh) {
                "使用当前装备的武器对单个目标发动普通物理攻击。\n\n• 命中、格挡、招架与暴击取决于武器熟练度与双方属性；\n• 普通攻击、格挡与反击会累积斗气（Overcharge，上限 250%），用于释放武器特技、防御、专注或开启灵动架势。"
            } else {
                "Perform a basic physical attack against a single target using your equipped weapon.\n\n• Hit, block, parry, and crit depend on weapon proficiency and stats.\n• Basic attacks, blocks, and counters build Overcharge (up to 250%) to fuel skills, Defend, Focus, and Spirit Stance."
            },
        )
        "skill" -> Triple(
            if (isZh) "技能" else "Skill / Spells",
            if (isZh) "Skills & Spells · 技能与法术书" else "Weapon Skills & Magic",
            if (isZh) {
                "打开技能与法术书，施放已学习的武器特技或各类法术（元素 / 神圣 / 禁忌 / 减益 / 辅助与治疗）。\n\n• 武器特技通常消耗斗气（Overcharge）；\n• 魔法咒语消耗魔力（MP），威力与命中受对应法术熟练度影响。"
            } else {
                "Open the Skillbook to cast learned weapon skills or spells (Elemental, Divine, Forbidden, Deprecating, Supportive).\n\n• Weapon skills consume Overcharge.\n• Spells consume MP and scale with your corresponding magic proficiency."
            },
        )
        "items" -> Triple(
            if (isZh) "物品" else "Items",
            if (isZh) "Battle Items · 战斗补给栏" else "Equipped Battle Consumables",
            if (isZh) {
                "打开战斗物品栏，使用已装备在补给槽位中的消耗品（饮剂、药水、秘药、卷轴、魔药与宝石）。\n\n• 使用后会进入物品冷却期，冷却中无法重复使用同类物品；\n• 仅存在于库存中、未装备到战斗物品槽位的道具无法在战斗内使用。"
            } else {
                "Open the Battle Items panel to use consumables equipped in your battle slots (draughts, potions, elixirs, scrolls, infusions, and gems).\n\n• Used items enter cooldown before they can be used again.\n• Items left unequipped in inventory cannot be used in battle."
            },
        )
        "spirit" -> Triple(
            if (isZh) "灵动架势" else "Spirit Stance",
            if (isZh) "Spirit Stance · 战斗强化姿态" else "Empowered Combat Stance",
            if (isZh) {
                "可自由切换开启或关闭的高阶战斗姿态（开启需满足斗气/灵力阈值）。\n\n• 开启期间每回合持续消耗灵力（SP）；\n• 物理与武器技能伤害大幅提高（近战最高 ×2），同时所有法术魔力消耗降低 25%；\n• 当灵力耗尽时会自动关闭。"
            } else {
                "Toggle an empowered combat stance (requires Overcharge/Spirit threshold to activate).\n\n• Drains Spirit (SP) each turn while active.\n• Heavily boosts physical/weapon skill damage (up to ×2) and reduces spell MP costs by 25%.\n• Automatically disables when SP runs out."
            },
        )
        "defend" -> Triple(
            if (isZh) "防御" else "Defend",
            if (isZh) "Defend · 防御姿态" else "Defensive Stance",
            if (isZh) {
                "进入防御姿态，本回合显著提高物理与魔法减伤及格挡/招架几率。\n\n• 当斗气（Overcharge）充足时，消耗 10% 斗气立即恢复约 10% 基础生命值（HP）；\n• 适合高压回合或血线危险时应急减伤与续航。"
            } else {
                "Enter a defensive stance for the turn, greatly boosting physical/magical mitigation and block/parry rates.\n\n• When Overcharge is available, spends 10% Overcharge to restore ~10% base HP.\n• Useful for surviving heavy hits or stabilizing low health."
            },
        )
        "focus" -> Triple(
            if (isZh) "专注" else "Focus",
            if (isZh) "Focus · 专注姿态" else "Focused Stance",
            if (isZh) {
                "进入专注回魔姿态，调整战斗节奏并集中精神。\n\n• 消耗 25% 斗气（Overcharge）立即恢复约 5% 基础魔力值（MP）；\n• 提高施法稳定性（降低敌人闪避与抵抗概率），适合法系或持久战回复魔力。"
            } else {
                "Enter a focused stance to steady your casting and recover mana.\n\n• Spends 25% Overcharge to immediately restore ~5% base MP.\n• Stabilizes spellcasting (reducing enemy evade/resist chances), ideal for casters and long fights."
            },
        )
        else -> return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 技能面板（Skillbook）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SkillbookPanel(
    spells: List<Spell>,
    quickIconById: Map<Int, String>,
    onDismiss: () -> Unit,
    onSelect: (Spell) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    var inspectingSpell by remember { mutableStateOf<Spell?>(null) }
    inspectingSpell?.let { sp ->
        BattleSkillInfoDialog(
            skillId = sp.skillId,
            skillName = sp.name,
            iconUrl = sp.iconUrl,
            currentCooldown = null,
            language = language,
            onDismiss = { inspectingSpell = null },
        )
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.battle_skillbook_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
            HorizontalDivider()

            // 优先用战斗页解析的法术（含图标），并用快捷栏图标补全
            val source = if (spells.isNotEmpty()) {
                spells.map { sp ->
                    if (sp.iconUrl.isBlank()) sp.copy(iconUrl = quickIconById[sp.skillId].orEmpty()) else sp
                }
            } else {
                SKILL_NAMES.map { (id, name) ->
                    Spell(
                        skillId = id,
                        name = name,
                        iconUrl = quickIconById[id].orEmpty(),
                        school = SKILL_SCHOOL[id] ?: MagicSchool.OTHER,
                    )
                }
            }

            val groups = listOf(
                R.string.battle_school_damage to MagicSchool.DAMAGE,
                R.string.battle_school_debuff to MagicSchool.DEBUFF,
                R.string.battle_school_curative to MagicSchool.CURATIVE,
                R.string.battle_school_support to MagicSchool.SUPPORT,
                R.string.battle_school_other to MagicSchool.OTHER,
            )

            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                groups.forEach { (labelId, school) ->
                    val groupSpells = source.filter { it.school == school }
                    if (groupSpells.isNotEmpty()) {
                        item {
                            Text(stringResource(labelId), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        }
                        items(groupSpells, key = { it.skillId }) { spell ->
                            val label = BattleNameTranslator.displaySkill(spell.name, language)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                    .alpha(if (spell.isAvailable) 1f else 0.45f)
                                    .clickable(enabled = spell.isAvailable) { onSelect(spell) },
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                        if (spell.iconUrl.isNotBlank()) {
                                            AsyncImage(model = fullIconUrl(spell.iconUrl), contentDescription = label, modifier = Modifier.size(28.dp))
                                        } else {
                                            Text(label.take(1), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(label, style = MaterialTheme.typography.bodyMedium)
                                        HvSpellCatalog.find(spell.skillId, spell.name)?.summary(language)?.let { summary ->
                                            Text(
                                                text = summary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { inspectingSpell = spell },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BattleSkillInfoDialog(
    skillId: Int,
    skillName: String,
    iconUrl: String,
    currentCooldown: Int?,
    language: String,
    onDismiss: () -> Unit,
) {
    val isZh = HvDictionary.isZh(language)
    val displayName = BattleNameTranslator.displaySkill(skillName, language)
    val info = remember(skillId, skillName) { HvSpellCatalog.find(skillId, skillName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconUrl.isNotBlank()) {
                        AsyncImage(
                            model = fullIconUrl(iconUrl),
                            contentDescription = displayName,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Text(displayName.take(2), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Column {
                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isZh && displayName != skillName) {
                        Text(skillName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(
                                text = info.category(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                text = info.target(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        info.cooldownTurns?.takeIf { it > 0 }?.let { cd ->
                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(
                                    text = if (isZh) "冷却 $cd 回合" else "CD ${cd}t",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        info.overchargeCost?.takeIf { it > 0 }?.let { oc ->
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0x33FFB300)) {
                                Text(
                                    text = if (isZh) "耗 $oc 斗气 (${oc * 25}% OC)" else "$oc OC Orbs (${oc * 25}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OC_COLOR,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = info.detail(language),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = if (isZh) "暂无该技能的详细说明（#$skillId）。" else "No description available (#$skillId).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (currentCooldown != null && currentCooldown > 0) {
                    Text(
                        text = if (isZh) "当前剩余冷却：$currentCooldown 回合" else "Remaining cooldown: $currentCooldown turns",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_ok))
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 物品面板
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ItemPanel(
    items: List<BattleItem>,
    onDismiss: () -> Unit,
    onUse: (BattleItem) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.battle_action_items), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
            HorizontalDivider()

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.battle_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(items, key = { it.ikey }) { item ->
                        val label = BattleNameTranslator.displayItem(item.name, language)
                        val desc = HvDictionary.itemDescription(item.name, language)
                        val cd = item.cooldownTurns?.takeIf { it > 0 }
                        val enabled = item.isAvailable && cd == null
                        // 槽位标签固定显示：物品按 1..N / N1..N6 / S1..S6 稳定排序（解析层已排序），
                        // 避免喝药后列表项位置跳动导致误点。
                        val slotLabel = com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
                            .formatSlotLabel(item.ikey)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clickable(enabled = enabled) { onUse(item) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    com.hv.pocket.core.ui.components.HvItemLabel(
                                        item.name, "[$slotLabel] $label",
                                        modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
                                        iconSize = 32.dp,
                                    )
                                    if (desc != null) {
                                        Text(
                                            desc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (cd != null) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.battle_item_cooldown_short, cd),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    } else if (!enabled) {
                                        Text(
                                            text = "不可用",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    if (item.isScroll) {
                                        Text(
                                            stringResource(R.string.battle_item_scroll),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

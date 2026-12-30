package com.hv.pocket.feature.battle.presentation

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hv.pocket.feature.battle.domain.BattleRule
import java.text.BreakIterator

/** 当前 Activity 是否处于 Android 原生画中画（PiP）模式。 */
val LocalIsInPictureInPicture = staticCompositionLocalOf { false }

/**
 * 战斗界面原生画中画（PiP）控制器：
 * - 将前 3 个已启用的战斗快捷按钮动态映射为 PiP 底部 RemoteAction；
 * - 按钮图标取快捷按钮标签的第一个字形（支持汉字 / 英文 / Emoji），运行中的循环按钮自动切为暂停图标；
 * - 点击按钮通过应用内显式广播回调 BattleScreen -> BattleViewModel.executeButtonRule。
 */
object BattlePipController {

    const val ACTION_PIP_TRIGGER_RULE = "com.hv.pocket.ACTION_PIP_TRIGGER_RULE"
    const val EXTRA_RULE_ID = "rule_id"

    fun isSupported(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** 使用 BreakIterator 提取第一个完整可见字符（兼容汉字、英文及多码点 Emoji）。 */
    fun extractFirstGrapheme(label: String): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return "⚡"
        val it = BreakIterator.getCharacterInstance()
        it.setText(trimmed)
        val start = it.first()
        val end = it.next()
        return if (end != BreakIterator.DONE && end > start) {
            trimmed.substring(start, end)
        } else {
            trimmed.take(1)
        }
    }

    /** 生成清晰的高分辨率单色图标 Bitmap（供 Android SystemUI PiP 按钮渲染）。 */
    private fun createButtonIconBitmap(label: String, isRunning: Boolean): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        if (isRunning) {
            // 绘制清晰的「暂停」双竖条
            val barW = 16f
            val barH = 52f
            val top = (size - barH) / 2f
            canvas.drawRoundRect(26f, top, 26f + barW, top + barH, 4f, 4f, paint)
            canvas.drawRoundRect(54f, top, 54f + barW, top + barH, 4f, 4f, paint)
            return bmp
        }

        val glyph = extractFirstGrapheme(label)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = if (glyph.length == 1 && glyph[0].code < 128) 64f else 56f
        val fm = paint.fontMetrics
        val baselineY = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(glyph, size / 2f, baselineY, paint)
        return bmp
    }

    fun buildPipParams(
        context: Context,
        topButtons: List<BattleRule>,
        activeLoopRuleId: String?,
        autoEnter: Boolean = false,
    ): PictureInPictureParams {
        val actions = topButtons.take(3).mapIndexed { index, rule ->
            val isRunning = activeLoopRuleId != null && activeLoopRuleId == rule.id
            val label = rule.effectiveButtonLabel
            val icon = Icon.createWithBitmap(createButtonIconBitmap(label, isRunning))
            val title = if (isRunning) "停止 $label" else label
            val intent = Intent(ACTION_PIP_TRIGGER_RULE).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_RULE_ID, rule.id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                9100 + index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            RemoteAction(icon, title, title, pendingIntent)
        }
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 10))
            .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun updatePipParams(
        activity: Activity?,
        topButtons: List<BattleRule>,
        activeLoopRuleId: String?,
        autoEnter: Boolean = false,
    ) {
        if (activity == null || !isSupported(activity)) return
        runCatching {
            activity.setPictureInPictureParams(
                buildPipParams(activity, topButtons, activeLoopRuleId, autoEnter),
            )
        }
    }

    fun enterPip(
        activity: Activity?,
        topButtons: List<BattleRule>,
        activeLoopRuleId: String?,
    ): Boolean {
        if (activity == null || !isSupported(activity)) return false
        return runCatching {
            activity.enterPictureInPictureMode(
                buildPipParams(activity, topButtons, activeLoopRuleId, autoEnter = false),
            )
            true
        }.getOrDefault(false)
    }

    fun clearPipConfig(activity: Activity?) {
        if (activity == null || !isSupported(activity)) return
        runCatching {
            val builder = PictureInPictureParams.Builder().setActions(emptyList())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(false)
            }
            activity.setPictureInPictureParams(builder.build())
        }
    }
}

/**
 * 画中画（PiP）小窗专属极简战斗仪表盘：
 * 展示轮次、当前状态（循环/小马题/爆火花/待下一轮/结算）、四维血蓝灵斗气条与首怪信息。
 */
@Composable
internal fun BattlePipMiniDashboard(
    uiState: BattleUiState,
    isZh: Boolean,
) {
    val page = uiState.page
    val vitals = page?.vitals
    val isUrgent = uiState.isRiddle || uiState.showSparkAlert
    val borderColor = when {
        uiState.isRiddle -> Color(0xFFFF1744)
        uiState.showSparkAlert -> Color(0xFFFFB300)
        uiState.activeLoopRuleId != null -> Color(0xFF00E5FF)
        else -> Color(0xFF39415A)
    }
    val (statusText, statusBg) = when {
        uiState.isRiddle -> (if (isZh) "🐴 小马题!" else "🐴 Riddle!") to Color(0xFFD50000)
        uiState.showSparkAlert -> (if (isZh) "⚠️ 爆火花!" else "⚠️ Spark!") to Color(0xFFE65100)
        uiState.settlement != null -> (if (isZh) "🏆 已结算" else "🏆 Done") to Color(0xFF2E7D32)
        uiState.canAdvanceRound -> (if (isZh) "⏭ 下一轮" else "⏭ Next") to Color(0xFF1565C0)
        uiState.activeLoopRuleId != null -> (if (isZh) "⚡ 运行中" else "⚡ Loop") to Color(0xFF00838F)
        else -> (if (isZh) "待机" else "Idle") to Color(0xFF37474F)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10131C))
            .border(width = if (isUrgent) 3.dp else 1.5.dp, color = borderColor)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 顶部：轮次 + 速率/延迟 + 状态胶囊
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val roundTxt = uiState.round?.let { r ->
                if (r.total != null && r.total > 0) "${r.current}/${r.total}" else "R${r.current}"
            } ?: "HV"
            Text(
                text = roundTxt,
                color = Color(0xFFE3E8F8),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            val rateStr = String.format(java.util.Locale.US, "%.1f/s", uiState.actionsPerSecond)
            val latMs = uiState.lastLatencyMs
            val latStr = if (latMs != null && latMs > 0L) "${latMs}ms" else "--"
            val latColor = when {
                latMs == null || latMs <= 0L -> Color(0xFF8C96B0)
                latMs < 300L -> Color(0xFF66BB6A)
                latMs < 800L -> Color(0xFFFFCA28)
                else -> Color(0xFFEF5350)
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rateStr,
                    color = Color(0xFF80DEEA),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = "·",
                    color = Color(0xFF66708A),
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                Text(
                    text = latStr,
                    color = latColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = statusBg,
            ) {
                Text(
                    text = statusText,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }

        // 中部：HP / MP / SP / OC 紧凑进度条
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            PipVitalBar("HP", vitals?.hpPercent ?: 0, vitals?.hp.orEmpty(), Color(0xFF4CAF50))
            PipVitalBar("MP", vitals?.mpPercent ?: 0, vitals?.mp.orEmpty(), Color(0xFF42A5F5))
            PipVitalBar("SP", vitals?.spPercent ?: 0, vitals?.sp.orEmpty(), Color(0xFFEF5350))
            val ocPct = ((vitals?.overchargePercent ?: 0) / 2.5f).toInt().coerceIn(0, 100)
            PipVitalBar("OC", ocPct, "${vitals?.overchargePercent ?: 0}%", Color(0xFFFFB300))
        }

        // 底部：怪物存活概况
        val enemies = page?.enemies.orEmpty()
        val footerText = when {
            uiState.isRiddle -> if (isZh) "请立即展开小窗完成小马验证" else "Expand window to answer Riddlemaster"
            uiState.showSparkAlert -> if (isZh) "已触发陨落斗篷，请展开处理" else "Spark triggered, expand to recover"
            enemies.isNotEmpty() -> {
                val lead = enemies.first()
                if (isZh) "怪×${enemies.size} · ${lead.name} (${lead.hpPercent}%)"
                else "Mob×${enemies.size} · ${lead.name} (${lead.hpPercent}%)"
            }
            else -> if (isZh) "点击下方按钮执行快捷规则" else "Use buttons below to trigger shortcuts"
        }
        Text(
            text = footerText,
            color = if (isUrgent) Color(0xFFFF8A80) else Color(0xFFB0B8D0),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PipVitalBar(
    label: String,
    percent: Int,
    valueText: String,
    color: Color,
) {
    val frac = (percent.coerceIn(0, 100)) / 100f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF232838)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .background(color),
            )
        }
        if (valueText.isNotBlank()) {
            Text(
                text = valueText,
                color = Color(0xFFD6DCEB),
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
    }
}

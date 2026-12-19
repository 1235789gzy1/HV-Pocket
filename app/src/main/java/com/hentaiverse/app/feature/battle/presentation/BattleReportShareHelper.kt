package com.hentaiverse.app.feature.battle.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import kotlin.math.sqrt
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.hentaiverse.app.feature.battle.data.BattleSettlement
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 战后统计导出原始日志 & 原生 Compose 横屏双列战报截图分享工具（自带缓存目录及时清理）。
 */
internal object BattleReportShareHelper {

    private const val SHARE_DIR = "battle_share"
    private const val MAX_CACHE_AGE_MS = 10L * 60L * 1000L

    fun cleanupShareCache(context: Context, forceClearAll: Boolean = false) {
        runCatching {
            val dir = File(context.cacheDir, SHARE_DIR)
            if (!dir.exists()) return
            val now = System.currentTimeMillis()
            dir.listFiles()?.forEach { file ->
                if (forceClearAll || (now - file.lastModified() > MAX_CACHE_AGE_MS)) {
                    file.delete()
                }
            }
        }
    }

    /** 导出原始英文战斗日志为 `.txt` 并调起系统分享/保存面板。 */
    fun shareRawLog(
        context: Context,
        stats: BattleSettlement,
        chooserTitle: String,
    ): Boolean {
        if (stats.lines.isEmpty()) return false
        return runCatching {
            cleanupShareCache(context)
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "hv_battle_log_$ts.txt")
            outFile.writeText(stats.lines.joinToString("\n") { it.text }, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, outFile.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.onFailure { Timber.w(it, "Failed to share raw battle log") }.getOrDefault(false)
    }

    /**
     * 使用原生 Compose 离屏渲染与战后结算页完全一致的横屏双列布局并导出 PNG 分享，
     * 渲染完成后立刻移除临时视图并定期清理缓存目录。
     */
    fun shareSettlementImage(
        context: Context,
        stats: BattleSettlement,
        itemPrices: Map<String, Double>,
        colorScheme: ColorScheme,
        typography: Typography,
        chooserTitle: String,
    ) {
        val activity = context.findActivity() ?: return
        val root = activity.window?.decorView as? ViewGroup ?: return
        cleanupShareCache(context)

        val composeView = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                MaterialTheme(colorScheme = colorScheme, typography = typography) {
                    BattleSettlementDialog(
                        stats = stats,
                        itemPrices = itemPrices,
                        onConfirm = {},
                        forShareCapture = true,
                        // 860.dp 双列每列约 410.dp，确保表格数字与表头绝不截断
                        captureModifier = Modifier.width(860.dp),
                    )
                }
            }
        }

        // 同时用 ScrollView + HorizontalScrollView 包裹：
        // - HorizontalScrollView 解除竖屏窗口宽度对 860.dp 的压缩
        // - ScrollView 解除窗口高度对长战报的截断（否则高度超过屏幕会被裁剪）
        val verticalScroll = ScrollView(activity).apply {
            isFillViewport = false
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        val container = HorizontalScrollView(activity).apply {
            visibility = View.INVISIBLE
            isFillViewport = false
            addView(
                verticalScroll,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        root.addView(container, lp)

        // 等待两帧确保 Compose 完成真实 860.dp 测量与全高排版后再绘制 Bitmap，随即卸载临时视图
        composeView.post {
            composeView.post {
                try {
                    val w = composeView.width
                    val h = composeView.height
                    if (w > 0 && h > 0) {
                        val maxPixels = 24_000_000.0
                        val totalPixels = w.toDouble() * h.toDouble()
                        val scale = if (totalPixels > maxPixels) sqrt(maxPixels / totalPixels).toFloat() else 1f
                        val bmpW = (w * scale).toInt().coerceAtLeast(1)
                        val bmpH = (h * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        if (scale < 1f) canvas.scale(scale, scale)
                        composeView.draw(canvas)
                        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
                        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val outFile = File(dir, "hv_battle_report_$ts.png")
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                        }
                        bmp.recycle()
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } catch (e: Throwable) {
                    Timber.w(e, "Failed to capture and share settlement image")
                } finally {
                    runCatching { root.removeView(container) }
                }
            }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

package com.hentaiverse.app.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// ─── Theme Style Enum ───────────────────────────────────────────────────────
enum class AppThemeStyle {
    MATERIAL,       // Material You / Material 3 (Persistent World default)
    ISEKAI_STARRY,  // Forced Cosmic Starry Sky palette for Isekai World
}

val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.MATERIAL }

// ─── Color Schemes ───────────────────────────────────────────────────────────
private val MaterialLightColors = lightColorScheme(
    primary = HvColors.PrimaryLight,
    onPrimary = HvColors.OnPrimaryLight,
    primaryContainer = HvColors.PrimaryContainerLight,
    onPrimaryContainer = HvColors.OnPrimaryContainerLight,
    secondary = HvColors.SecondaryLight,
    onSecondary = HvColors.OnSecondaryLight,
    secondaryContainer = HvColors.SecondaryContainerLight,
    onSecondaryContainer = HvColors.OnSecondaryContainerLight,
    tertiary = HvColors.TertiaryLight,
    onTertiary = HvColors.OnTertiaryLight,
    tertiaryContainer = HvColors.TertiaryContainerLight,
    onTertiaryContainer = HvColors.OnTertiaryContainerLight,
    background = HvColors.BackgroundLight,
    onBackground = HvColors.OnBackgroundLight,
    surface = HvColors.SurfaceLight,
    onSurface = HvColors.OnSurfaceLight,
    surfaceVariant = HvColors.SurfaceVariantLight,
    onSurfaceVariant = HvColors.OnSurfaceVariantLight,
    error = HvColors.ErrorLight,
    onError = HvColors.OnErrorLight,
)

private val MaterialDarkColors = darkColorScheme(
    primary = HvColors.PrimaryDark,
    onPrimary = HvColors.OnPrimaryDark,
    primaryContainer = HvColors.PrimaryContainerDark,
    onPrimaryContainer = HvColors.OnPrimaryContainerDark,
    secondary = HvColors.SecondaryDark,
    onSecondary = HvColors.OnSecondaryDark,
    secondaryContainer = HvColors.SecondaryContainerDark,
    onSecondaryContainer = HvColors.OnSecondaryContainerDark,
    tertiary = HvColors.TertiaryDark,
    onTertiary = HvColors.OnTertiaryDark,
    tertiaryContainer = HvColors.TertiaryContainerDark,
    onTertiaryContainer = HvColors.OnTertiaryContainerDark,
    background = HvColors.BackgroundDark,
    onBackground = HvColors.OnBackgroundDark,
    surface = HvColors.SurfaceDark,
    onSurface = HvColors.OnSurfaceDark,
    surfaceVariant = HvColors.SurfaceVariantDark,
    onSurfaceVariant = HvColors.OnSurfaceVariantDark,
    error = HvColors.ErrorDark,
    onError = HvColors.OnErrorDark,
)

/**
 * 异世界强制星空配色（深邃夜空靛蓝底色 + 星辉冰蓝主色 + 极光紫罗兰辅色 + 星芒金点缀），
 * 与主世界配色形成鲜明对比，防止误操作跨世界。
 */
private val IsekaiStarryColors = darkColorScheme(
    primary = Color(0xFF7DD3FC),              // Starlight Cyan
    onPrimary = Color(0xFF062033),
    primaryContainer = Color(0xFF163B5C),
    onPrimaryContainer = Color(0xFFD6F1FF),
    secondary = Color(0xFFC084FC),            // Nebula Aurora Violet
    onSecondary = Color(0xFF280B47),
    secondaryContainer = Color(0xFF2E1E59),
    onSecondaryContainer = Color(0xFFEDD9FF),
    tertiary = Color(0xFFFDE047),             // Starlight Gold
    onTertiary = Color(0xFF2E2400),
    tertiaryContainer = Color(0xFF42360A),
    onTertiaryContainer = Color(0xFFFFF4B8),
    background = Color(0xFF0A0F24),           // Deep Midnight Cosmos
    onBackground = Color(0xFFE6ECFF),
    surface = Color(0xFF111834),              // Cosmic Navy Surface
    onSurface = Color(0xFFE6ECFF),
    surfaceVariant = Color(0xFF1C264D),       // Nebula Card Surface
    onSurfaceVariant = Color(0xFFAAB8E6),
    surfaceContainerLowest = Color(0xFF070B1A),
    surfaceContainerLow = Color(0xFF101730),
    surfaceContainer = Color(0xFF151E3F),
    surfaceContainerHigh = Color(0xFF1D2852),
    surfaceContainerHighest = Color(0xFF253263),
    outline = Color(0xFF4C5E96),
    outlineVariant = Color(0xFF2C3A6B),
    error = Color(0xFFFF7B89),
    onError = Color(0xFF4A0A14),
    errorContainer = Color(0xFF5C1524),
    onErrorContainer = Color(0xFFFFD9DE),
)

// ─── Main Theme Composable ───────────────────────────────────────────────────

/**
 * 局部强制使用异世界星空配色。
 *
 * 战斗界面可能和全局设置不在同一个世界（例如在异世界爬塔时通过通知进入主世界遭遇战），
 * 因此战斗页必须按「这场战斗实际所在的世界」覆盖配色，而不是跟着全局 isekaiMode 走。
 */
@Composable
fun IsekaiStarryThemeOverride(enabled: Boolean = true, content: @Composable () -> Unit) {
    val scheme = if (enabled) IsekaiStarryColors else MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme, content = content)
}
@Composable
fun HentaiverseTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.MATERIAL,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true, // Material You dynamic color
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when (themeStyle) {
        AppThemeStyle.ISEKAI_STARRY -> IsekaiStarryColors
        AppThemeStyle.MATERIAL -> when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context)
                else dynamicLightColorScheme(context)
            }
            darkTheme -> MaterialDarkColors
            else -> MaterialLightColors
        }
    }

    CompositionLocalProvider(LocalAppThemeStyle provides themeStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HvTypography,
            shapes = HvShapes,
            content = content,
        )
    }
}

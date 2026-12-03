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
import androidx.compose.ui.platform.LocalContext

// ─── Theme Style Enum ───────────────────────────────────────────────────────
// Reserved slots for future theme styles beyond Material
enum class AppThemeStyle {
    MATERIAL,       // Material You / Material 3 (default)
    // CLASSIC,     // Reserved: retro game style
    // AMOLED,      // Reserved: pure black dark theme
    // CUSTOM,      // Reserved: fully user-customized colors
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

// ─── Main Theme Composable ───────────────────────────────────────────────────
@Composable
fun HentaiverseTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.MATERIAL,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true, // Material You dynamic color
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when (themeStyle) {
        AppThemeStyle.MATERIAL -> when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context)
                else dynamicLightColorScheme(context)
            }
            darkTheme -> MaterialDarkColors
            else -> MaterialLightColors
        }
        // Future theme styles can be added here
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

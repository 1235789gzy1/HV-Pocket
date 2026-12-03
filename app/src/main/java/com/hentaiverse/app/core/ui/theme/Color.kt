package com.hentaiverse.app.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * HentaiVerse App Color Palette
 * Inspired by the game's dark fantasy aesthetic with deep purples and golds.
 * 
 * Light Theme: warm parchment background with deep crimson/purple accents
 * Dark Theme:  deep charcoal background with vivid purple/gold accents
 */
object HvColors {
    // ── Light Theme ──────────────────────────────────────────────────────────
    val PrimaryLight = Color(0xFF6B2D6B)           // Deep purple
    val OnPrimaryLight = Color(0xFFFFFFFF)
    val PrimaryContainerLight = Color(0xFFEED6F5)
    val OnPrimaryContainerLight = Color(0xFF280B2E)

    val SecondaryLight = Color(0xFF8B5E3C)          // Warm brown/gold
    val OnSecondaryLight = Color(0xFFFFFFFF)
    val SecondaryContainerLight = Color(0xFFFFDDBB)
    val OnSecondaryContainerLight = Color(0xFF311400)

    val TertiaryLight = Color(0xFF36618E)           // Steel blue (magic)
    val OnTertiaryLight = Color(0xFFFFFFFF)
    val TertiaryContainerLight = Color(0xFFD1E4FF)
    val OnTertiaryContainerLight = Color(0xFF001D36)

    val BackgroundLight = Color(0xFFF5EFE6)         // Warm parchment
    val OnBackgroundLight = Color(0xFF1E1A1D)
    val SurfaceLight = Color(0xFFF5EFE6)
    val OnSurfaceLight = Color(0xFF1E1A1D)
    val SurfaceVariantLight = Color(0xFFECDEF1)
    val OnSurfaceVariantLight = Color(0xFF4D3F52)

    val ErrorLight = Color(0xFFBA1A1A)
    val OnErrorLight = Color(0xFFFFFFFF)

    // ── Dark Theme ───────────────────────────────────────────────────────────
    val PrimaryDark = Color(0xFFD9A8E0)             // Soft lavender
    val OnPrimaryDark = Color(0xFF3E0047)
    val PrimaryContainerDark = Color(0xFF581361)
    val OnPrimaryContainerDark = Color(0xFFEED6F5)

    val SecondaryDark = Color(0xFFFFB979)           // Warm gold
    val OnSecondaryDark = Color(0xFF4A2800)
    val SecondaryContainerDark = Color(0xFF6A3E20)
    val OnSecondaryContainerDark = Color(0xFFFFDDBB)

    val TertiaryDark = Color(0xFF9ECAFF)            // Bright blue
    val OnTertiaryDark = Color(0xFF003257)
    val TertiaryContainerDark = Color(0xFF1A4974)
    val OnTertiaryContainerDark = Color(0xFFD1E4FF)

    val BackgroundDark = Color(0xFF161218)          // Deep dark purple-black
    val OnBackgroundDark = Color(0xFFEAE0EE)
    val SurfaceDark = Color(0xFF161218)
    val OnSurfaceDark = Color(0xFFEAE0EE)
    val SurfaceVariantDark = Color(0xFF4D3F52)
    val OnSurfaceVariantDark = Color(0xFFD0C1D6)

    val ErrorDark = Color(0xFFFFB4AB)
    val OnErrorDark = Color(0xFF690005)

    // ── Game-specific semantic colors ────────────────────────────────────────
    val HpBar = Color(0xFFE53935)                   // Health bar red
    val MpBar = Color(0xFF1E88E5)                   // MP bar blue
    val SpBar = Color(0xFFFFB300)                   // SP bar amber
    val ExpBar = Color(0xFF43A047)                  // EXP bar green
    val GoldColor = Color(0xFFFFD700)               // Gold currency
    val CrystalColor = Color(0xFF7B1FA2)            // Crystal/premium currency
    val RarityCommon = Color(0xFF9E9E9E)
    val RarityUncommon = Color(0xFF4CAF50)
    val RarityRare = Color(0xFF2196F3)
    val RarityEpic = Color(0xFF9C27B0)
    val RarityLegendary = Color(0xFFFF9800)
}

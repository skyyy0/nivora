package com.example.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Token spasi kelipatan 4dp untuk seluruh layout Nivora. */
object NivoraSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Xxxl = 32.dp
}

/** Token radius sudut Nivora sesuai spesifikasi M3 Expressive + Liquid Glass. */
object NivoraRadius {
    val Small = 12.dp
    val Card = 16.dp
    val QuickTile = 18.dp
    val Sheet = 28.dp
    val Pill = 999.dp
}

/** Palet warna desain Nivora (terang dan gelap dirancang terpisah). */
object NivoraColors {
    // Backdrop & Twilight Glass Signatures
    val TwilightDeep = Color(0xFF1D1E32)
    val TwilightMid = Color(0xFF3A355C)
    val AmberGlow = Color(0xFFE0A86F)
    val MistySky = Color(0xFF6F95C2)
    val WarmBronze = Color(0xFF9A745E)

    // Light Theme Surfaces (clean warm paper for web/data screens)
    val LightBackground = Color(0xFFF6F3EE)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFECE7DF)
    val LightPrimary = Color(0xFF4F468E)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightSecondary = Color(0xFFB57B48)
    val LightOnSurface = Color(0xFF1B1B24)
    val LightOnSurfaceMuted = Color(0xFF5D5C6E)
    val LightOutline = Color(0xFFD9D3C9)

    // Dark Theme Surfaces
    val DarkBackground = Color(0xFF141422)
    val DarkSurface = Color(0xFF1E1E30)
    val DarkSurfaceVariant = Color(0xFF2B2A42)
    val DarkPrimary = Color(0xFFD4C4FF)
    val DarkOnPrimary = Color(0xFF251A52)
    val DarkSecondary = Color(0xFFEAB885)
    val DarkOnSurface = Color(0xFFF4F1EC)
    val DarkOnSurfaceMuted = Color(0xFFB4B1C4)
    val DarkOutline = Color(0xFF3E3D58)

    // Glass Surface Tokens (light vs dark tint & border highlights)
    val GlassWhiteFill = Color(0x38FFFFFF)
    val GlassWhiteFillStrong = Color(0x52FFFFFF)
    val GlassLightBarFill = Color(0xD9EAE4DC)
    val GlassLightChipFill = Color(0xB8F5F1EB)
    val GlassDarkFill = Color(0x28FFFFFF)
    val GlassDarkBarFill = Color(0xB826253A)
    val GlassBorderLight = Color(0x5CFFFFFF)
    val GlassBorderSubtle = Color(0x33FFFFFF)
    val GlassWarmTint = Color(0x40E8B37C)
    val GlassOnWallpaper = Color(0xFFFBF9F5)
    val GlassOnWallpaperMuted = Color(0xDDEEEAF4)

    // Tab Card Header Accents (matching mockup screen 2)
    val TabAccentViolet = Color(0xFF6B5D9E)
    val TabAccentForest = Color(0xFF2B7A58)
    val TabAccentAmber = Color(0xFF9C6E42)
    val TabAccentSlate = Color(0xFF476A8F)
    val TabAccentPlum = Color(0xFF7D4B6D)

    // Semantic Status Colors
    val StatusSafe = Color(0xFF3EA874)
    val StatusWarning = Color(0xFFE4A255)
    val StatusDanger = Color(0xFFE06666)
    val DeveloperBadgeRed = Color(0xFFD93025)
    val PartnerBadgeGold = Color(0xFFE0A86F)
    val WebPageSolid = Color(0xFFFFFFFF)

    // Liquid Glass Spec v1.0.1 (14% light, 10% dark, 28% border, specular top)
    val GlassLightTint = Color(0x24FFFFFF)
    val GlassDarkTint = Color(0x1AFFFFFF)
    val GlassSpecularBorder = Color(0x47FFFFFF)
    val GlassSpecularHighlight = Color(0x66FFFFFF)
    val GlassOmniboxStart = Color(0x52827DA0)
    val GlassOmniboxMid = Color(0x4D9F8B9C)
    val GlassOmniboxEnd = Color(0x7AE8B074)
    val GlassChipDarkFill = Color(0x38FFFFFF)
    val GlassCardTrackerTint = Color(0x458A85B8)
    val GlassFabTint = Color(0x8CE0DBD6)
    val GlassDotLight = Color(0xE8F7F4EE)
    val GlassCardBorderActive = Color(0xCCFFFFFF)
    val GlassBarDarkOverlay = Color(0xB8222134)
    val GlassBarLightOverlay = Color(0xE6EFEBE4)
}

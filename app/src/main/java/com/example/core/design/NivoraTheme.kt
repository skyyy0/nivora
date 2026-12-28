package com.example.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val NivoraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val NivoraShapes = Shapes(
    small = RoundedCornerShape(NivoraRadius.Small),
    medium = RoundedCornerShape(NivoraRadius.Card),
    large = RoundedCornerShape(NivoraRadius.Sheet),
    extraLarge = RoundedCornerShape(NivoraRadius.Sheet)
)

private val NivoraLightColorScheme = lightColorScheme(
    primary = NivoraColors.LightPrimary,
    onPrimary = NivoraColors.LightOnPrimary,
    secondary = NivoraColors.LightSecondary,
    onSecondary = NivoraColors.LightOnPrimary,
    background = NivoraColors.LightBackground,
    onBackground = NivoraColors.LightOnSurface,
    surface = NivoraColors.LightSurface,
    onSurface = NivoraColors.LightOnSurface,
    surfaceVariant = NivoraColors.LightSurfaceVariant,
    onSurfaceVariant = NivoraColors.LightOnSurfaceMuted,
    outline = NivoraColors.LightOutline,
    error = NivoraColors.StatusDanger,
    onError = NivoraColors.LightOnPrimary
)

private val NivoraDarkColorScheme = darkColorScheme(
    primary = NivoraColors.DarkPrimary,
    onPrimary = NivoraColors.DarkOnPrimary,
    secondary = NivoraColors.DarkSecondary,
    onSecondary = NivoraColors.DarkOnPrimary,
    background = NivoraColors.DarkBackground,
    onBackground = NivoraColors.DarkOnSurface,
    surface = NivoraColors.DarkSurface,
    onSurface = NivoraColors.DarkOnSurface,
    surfaceVariant = NivoraColors.DarkSurfaceVariant,
    onSurfaceVariant = NivoraColors.DarkOnSurfaceMuted,
    outline = NivoraColors.DarkOutline,
    error = NivoraColors.StatusDanger,
    onError = NivoraColors.DarkBackground
)

data class NivoraVisualConfig(
    val isDark: Boolean = true,
    val enableGlassBlur: Boolean = false,
    val useHeavyShadows: Boolean = false,
    val useScaleTransitions: Boolean = true,
    val compactCardDraw: Boolean = false,
    val transitionDurationMs: Int = 200,
    val refreshRateHz: Int = 60
)

val LocalNivoraConfig = staticCompositionLocalOf { NivoraVisualConfig() }

@Composable
fun NivoraTheme(
    darkTheme: Boolean = true,
    enableGlassBlur: Boolean = false,
    useHeavyShadows: Boolean = false,
    useScaleTransitions: Boolean = true,
    compactCardDraw: Boolean = false,
    transitionDurationMs: Int = 200,
    refreshRateHz: Int = 60,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NivoraDarkColorScheme else NivoraLightColorScheme
    CompositionLocalProvider(
        LocalNivoraConfig provides NivoraVisualConfig(
            isDark = darkTheme,
            enableGlassBlur = enableGlassBlur,
            useHeavyShadows = useHeavyShadows,
            useScaleTransitions = useScaleTransitions,
            compactCardDraw = compactCardDraw,
            transitionDurationMs = transitionDurationMs,
            refreshRateHz = refreshRateHz
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NivoraTypography,
            shapes = NivoraShapes,
            content = content
        )
    }
}

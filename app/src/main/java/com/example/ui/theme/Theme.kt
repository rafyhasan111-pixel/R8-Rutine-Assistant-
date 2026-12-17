package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class R8ExtendedColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val neonGlow: Color,
    val electricAccent: Color,
    val purpleAccent: Color,
    val success: Color,
    val warning: Color,
    val isDark: Boolean
)

val LocalR8Colors = staticCompositionLocalOf {
    R8ExtendedColors(
        glassSurface = DarkNavyCard,
        glassBorder = BorderGlowDark,
        neonGlow = NeonCyan,
        electricAccent = ElectricBlue,
        purpleAccent = PurpleAccent,
        success = MintSuccess,
        warning = AmberWarning,
        isDark = true
    )
}

private val R8DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepBlack,
    primaryContainer = DarkNavyCard,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricBlue,
    onSecondary = TextPrimaryDark,
    secondaryContainer = DarkNavyElevated,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = PurpleAccent,
    onTertiary = TextPrimaryDark,
    tertiaryContainer = Color(0xFF28174B),
    onTertiaryContainer = Color(0xFFE7CEFF),
    background = DeepBlack,
    onBackground = TextPrimaryDark,
    surface = DarkNavy,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkNavyElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderGlowDark,
    error = CrimsonError,
    onError = DeepBlack
)

private val R8LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCardElevated,
    onPrimaryContainer = LightPrimary,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F7FA),
    onSecondaryContainer = TextPrimaryLight,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    background = LightSurface,
    onBackground = TextPrimaryLight,
    surface = LightCard,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCardElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderGlowLight,
    error = CrimsonError,
    onError = Color.White
)

private val R8Shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun R8DailyTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) R8DarkColorScheme else R8LightColorScheme
    val extended = if (darkTheme) {
        R8ExtendedColors(
            glassSurface = Color(0xCC111B38),
            glassBorder = Color(0x5500F5FF),
            neonGlow = NeonCyan,
            electricAccent = ElectricBlue,
            purpleAccent = PurpleAccent,
            success = MintSuccess,
            warning = AmberWarning,
            isDark = true
        )
    } else {
        R8ExtendedColors(
            glassSurface = Color(0xEEFFFFFF),
            glassBorder = Color(0x440066CC),
            neonGlow = LightSecondary,
            electricAccent = LightPrimary,
            purpleAccent = LightTertiary,
            success = Color(0xFF00A854),
            warning = Color(0xFFD97706),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalR8Colors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = R8Shapes,
            content = content
        )
    }
}

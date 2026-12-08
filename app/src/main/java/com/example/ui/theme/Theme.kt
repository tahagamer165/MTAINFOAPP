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
data class MtaExtendedColors(
    val signalGood: Color,
    val signalWarn: Color,
    val signalBad: Color,
    val gold: Color,
    val cyanAccent: Color,
    val cardElevated: Color,
    val heroScrim: Color,
)

val LocalMtaExtendedColors = staticCompositionLocalOf {
    MtaExtendedColors(
        signalGood = SignalGreen,
        signalWarn = SignalAmber,
        signalBad = SignalRed,
        gold = GoldHighlight,
        cyanAccent = ElectricCyan,
        cardElevated = SlateSurfaceHigh,
        heroScrim = ObsidianBg,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = SunsetOrange,
    onPrimary = Color(0xFF1A0D00),
    primaryContainer = OrangeMuted,
    onPrimaryContainer = SunsetAmber,
    secondary = ElectricCyan,
    onSecondary = Color(0xFF001F26),
    secondaryContainer = CyanMuted,
    onSecondaryContainer = ElectricCyan,
    tertiary = SignalGreen,
    onTertiary = Color(0xFF00210B),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = OutlineDark,
    error = SignalRed,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = SunsetOrangeDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5CC),
    onPrimaryContainer = Color(0xFF331800),
    secondary = TealCyanDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF7FF),
    onSecondaryContainer = Color(0xFF00252C),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerHigh = DaylightSurfaceHigh,
    outline = OutlineLight,
    error = SignalRed,
    onError = Color.White,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MtaRadarTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = MtaExtendedColors(
        signalGood = SignalGreen,
        signalWarn = SignalAmber,
        signalBad = SignalRed,
        gold = GoldHighlight,
        cyanAccent = if (darkTheme) ElectricCyan else TealCyanDark,
        cardElevated = if (darkTheme) SlateSurfaceHigh else DaylightSurfaceHigh,
        heroScrim = if (darkTheme) ObsidianBg else DaylightBg,
    )

    CompositionLocalProvider(LocalMtaExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val PulseDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = SignalEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = SignalEmerald,
    tertiary = JioCobalt,
    onTertiary = TextPrimary,
    tertiaryContainer = CobaltContainer,
    onTertiaryContainer = JioCobalt,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = SlateSurfaceElevated,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = AlertCoral,
    onError = ObsidianBg,
    errorContainer = CoralContainer,
    onErrorContainer = AlertCoral
)

private val PulseLightColorScheme = lightColorScheme(
    primary = LightPrimaryCyan,
    onPrimary = LightSurface,
    primaryContainer = ColorTokens.LightCyanContainer,
    onPrimaryContainer = LightPrimaryCyan,
    secondary = LightEmerald,
    onSecondary = LightSurface,
    secondaryContainer = ColorTokens.LightEmeraldContainer,
    onSecondaryContainer = LightEmerald,
    tertiary = JioCobalt,
    onTertiary = LightSurface,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = AlertCoral,
    onError = LightSurface
)

private object ColorTokens {
    val LightCyanContainer = androidx.compose.ui.graphics.Color(0xFFD6F4FA)
    val LightEmeraldContainer = androidx.compose.ui.graphics.Color(0xFFD7F5E5)
}

val PulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseRouteTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PulseDarkColorScheme else PulseLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}

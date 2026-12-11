package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CockpitDarkColorScheme = darkColorScheme(
    primary = StadiaCoral,
    onPrimary = Color.White,
    primaryContainer = StadiaCoralDeep,
    onPrimaryContainer = Color.White,
    secondary = SignalCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = SignalCyanDim,
    onSecondaryContainer = SignalCyan,
    tertiary = StatusEmerald,
    onTertiary = ObsidianBg,
    tertiaryContainer = StatusEmeraldBg,
    onTertiaryContainer = StatusEmerald,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonSurfaceHigh,
    surfaceContainerHigh = CarbonSurfaceHighest,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger,
)

private val CockpitShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun StadiaBridgeTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CockpitDarkColorScheme,
        typography = CockpitTypography,
        shapes = CockpitShapes,
        content = content,
    )
}

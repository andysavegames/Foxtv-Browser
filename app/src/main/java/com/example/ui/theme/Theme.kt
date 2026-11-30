package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val FoxTvDarkColorScheme = darkColorScheme(
    primary = EmberOrange,
    onPrimary = ObsidianMidnight,
    primaryContainer = EmberOrangeDark,
    onPrimaryContainer = TextPrimary,
    secondary = AuroraViolet,
    onSecondary = TextPrimary,
    secondaryContainer = AuroraVioletDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = SolarAmber,
    onTertiary = ObsidianMidnight,
    background = ObsidianMidnight,
    onBackground = TextPrimary,
    surface = MidnightSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianMidnight,
    surfaceContainerLow = MidnightSlate,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = HighSurfaceSlate,
    surfaceContainerHighest = HighSurfaceSlate,
    outline = BorderSubtle,
    outlineVariant = ElevatedSlate,
    error = CrimsonAlert,
    onError = ObsidianMidnight,
)

private val FoxTvShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FoxTvTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = FoxTvDarkColorScheme,
        typography = FoxTvTypography,
        shapes = FoxTvShapes,
        content = content,
    )
}

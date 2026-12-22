package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SignalLabDarkColorScheme = darkColorScheme(
    primary = PulseCyan,
    onPrimary = InkOnAccent,
    primaryContainer = PulseCyanContainer,
    onPrimaryContainer = PulseCyanOnContainer,
    secondary = DownloadSky,
    onSecondary = InkOnAccent,
    secondaryContainer = DownloadSkyContainer,
    onSecondaryContainer = InkPrimary,
    tertiary = UploadAmber,
    onTertiary = InkOnAccent,
    tertiaryContainer = UploadAmberContainer,
    onTertiaryContainer = InkPrimary,
    background = ObsidianBg,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceHigh,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = Color(0xFF28374B),
    outline = HairlineBorderStrong,
    outlineVariant = HairlineBorder,
    error = SignalWeak,
    onError = InkPrimary,
    errorContainer = SignalWeakBg,
    onErrorContainer = InkPrimary
)

@Composable
fun MeshPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SignalLabDarkColorScheme,
        typography = MeshPulseTypography,
        shapes = MeshPulseShapes,
        content = content
    )
}

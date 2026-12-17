package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = IceText,
    secondary = CobaltGlow,
    onSecondary = IceText,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = IceText,
    tertiary = ElectricTeal,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = IceText,
    surface = DeepSpaceSurface,
    onSurface = IceText,
    surfaceVariant = HudCardSurface,
    onSurfaceVariant = MutedSteelText,
    surfaceContainerHigh = HudCardElevated,
    outline = HudBorder,
    error = CrimsonStop,
    onError = IceText,
    errorContainer = CrimsonContainer,
    onErrorContainer = IceText
)

@Composable
fun JarvisAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        content = content
    )
}

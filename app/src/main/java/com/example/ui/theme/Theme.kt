package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PatchForgeDarkColorScheme = darkColorScheme(
    primary = ElectricIndigoLight,
    onPrimary = OnElectricIndigo,
    primaryContainer = DeepIndigoContainer,
    onPrimaryContainer = ElectricIndigoLight,
    secondary = EmeraldAccent,
    onSecondary = OnEmerald,
    secondaryContainer = DeepEmeraldContainer,
    onSecondaryContainer = EmeraldAccent,
    tertiary = AmberAccent,
    onTertiary = OnAmber,
    tertiaryContainer = DeepAmberContainer,
    onTertiaryContainer = AmberAccent,
    error = CrimsonError,
    onError = OnCrimson,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = CrimsonError,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurfaceLow,
    surfaceContainer = SlateSurfaceContainer,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = TextMuted,
    outlineVariant = HairlineBorder
)

@Composable
fun PatchForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PatchForgeDarkColorScheme,
        typography = Typography,
        content = content
    )
}

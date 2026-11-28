package com.brightcue.teleprompter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BrightCueColorScheme = darkColorScheme(
    primary = CueGold,
    onPrimary = ObsidianBg,
    primaryContainer = CueGoldDim,
    onPrimaryContainer = CueGold,
    secondary = LiveEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = LiveEmeraldDim,
    onSecondaryContainer = LiveEmerald,
    background = ObsidianBg,
    onBackground = WarmIvory,
    surface = ObsidianSurface,
    onSurface = WarmIvory,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MutedSlate,
    outline = HairlineBorder,
    outlineVariant = HairlineBorderStrong,
    error = SoftCoral,
    onError = ObsidianBg
)

@Composable
fun BrightCueTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BrightCueColorScheme,
        typography = BrightCueTypography,
        content = content
    )
}

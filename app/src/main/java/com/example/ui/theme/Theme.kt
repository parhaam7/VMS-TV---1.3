package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VmsDarkColorScheme = darkColorScheme(
    primary = VmsColors.Primary,
    onPrimary = Color.White,
    primaryContainer = VmsColors.PrimaryContainer,
    onPrimaryContainer = VmsColors.OnPrimaryContainer,
    secondary = VmsColors.Sky400,
    onSecondary = Color(0xFF071B26),
    tertiary = VmsColors.Warning,
    onTertiary = Color(0xFF2B1902),
    tertiaryContainer = VmsColors.WarningContainer,
    onTertiaryContainer = VmsColors.OnWarningContainer,
    background = VmsColors.SurfaceDim,
    onBackground = VmsColors.OnSurface,
    surface = VmsColors.SurfaceLow,
    onSurface = VmsColors.OnSurface,
    surfaceVariant = VmsColors.SurfaceContainer,
    onSurfaceVariant = VmsColors.OnSurfaceVariant,
    surfaceContainerLowest = VmsColors.SurfaceLowest,
    surfaceContainerLow = VmsColors.SurfaceLow,
    surfaceContainer = VmsColors.SurfaceContainer,
    surfaceContainerHigh = VmsColors.SurfaceHigh,
    surfaceContainerHighest = VmsColors.SurfaceHighest,
    outline = VmsColors.Outline,
    outlineVariant = VmsColors.OutlineVariant,
    error = VmsColors.PrimaryBright,
    onError = Color.White,
)

@Composable
fun VmsTvTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VmsDarkColorScheme,
        typography = Typography,
        content = content,
    )
}

package com.aven.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AvenColorScheme = darkColorScheme(
    primary = MintAccent,
    onPrimary = DarkIndigoBackground,
    primaryContainer = MintAccentDark,
    secondary = DarkIndigoSurfaceVariant,
    onSecondary = TextPrimary,
    background = DarkIndigoBackground,
    onBackground = TextPrimary,
    surface = DarkIndigoSurface,
    onSurface = TextPrimary,
    error = ErrorRed
)

@Composable
fun AvenTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AvenColorScheme,
        typography = AvenTypography,
        shapes = AvenShapes,
        content = content
    )
}

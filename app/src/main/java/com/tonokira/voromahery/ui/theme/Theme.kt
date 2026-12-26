package com.tonokira.voromahery.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = TkPrimary,
    onPrimary = TkOnPrimary,
    primaryContainer = TkPrimaryContainer,
    onPrimaryContainer = TkOnPrimaryContainer,
    secondary = TkSecondary,
    onSecondary = TkOnSecondary,
    secondaryContainer = TkSecondaryContainer,
    onSecondaryContainer = TkOnSecondaryContainer,
    tertiary = TkTertiary,
    background = TkBackground,
    onBackground = TkOnBackground,
    surface = TkSurface,
    onSurface = TkOnSurface,
    surfaceVariant = TkSurfaceVariant,
    onSurfaceVariant = TkOnSurfaceVariant,
    outline = TkOutline
)

@Composable
fun TonokiraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = TonokiraTypography,
        shapes = TonokiraShapes,
        content = content
    )
}

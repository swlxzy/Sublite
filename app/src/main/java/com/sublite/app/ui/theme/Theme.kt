package com.sublite.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6C9EFF),
    onPrimary = Color(0xFF0A1930),
    secondary = Color(0xFF8BE9FD),
    background = Color(0xFF101218),
    surface = Color(0xFF181B24),
    surfaceVariant = Color(0xFF222634),
    onBackground = Color(0xFFECEFF4),
    onSurface = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFFA6B0C3)
)

@Composable
fun SubLiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}

package com.duo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DuoColors = darkColorScheme(
    primary = Color(0xFFB69CFF),
    onPrimary = Color(0xFF241447),
    secondary = Color(0xFF8F80B8),
    background = Color(0xFF0D0B12),
    surface = Color(0xFF191620),
    surfaceVariant = Color(0xFF282431),
    onBackground = Color(0xFFF4F0FA),
    onSurface = Color(0xFFF4F0FA)
)

@Composable
fun DuoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DuoColors, content = content)
}

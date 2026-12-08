package com.duo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AnnaColors = lightColorScheme(
    primary = Color(0xFFD87578),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE1DF),
    onPrimaryContainer = Color(0xFF57272A),
    secondary = Color(0xFF897DB8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE7FA),
    onSecondaryContainer = Color(0xFF30294B),
    tertiary = Color(0xFF5F9E8C),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF9F6),
    onBackground = Color(0xFF332D31),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF332D31),
    surfaceVariant = Color(0xFFF4ECEA),
    onSurfaceVariant = Color(0xFF786D70),
    outline = Color(0xFFD9C9C6),
    error = Color(0xFFBA1A1A)
)

@Composable
fun DuoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AnnaColors, content = content)
}

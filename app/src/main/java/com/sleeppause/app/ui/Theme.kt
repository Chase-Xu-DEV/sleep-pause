package com.sleeppause.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NightColors = darkColorScheme(
    primary = Color(0xFF9EC1FF),
    onPrimary = Color(0xFF062A4D),
    primaryContainer = Color(0xFF123A66),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFBFC7DB),
    onSecondary = Color(0xFF1B2331),
    secondaryContainer = Color(0xFF2A3446),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = Color(0xFF7FD1C1),
    onTertiary = Color(0xFF062A4D),
    background = Color(0xFF0B0F16),
    onBackground = Color(0xFFE4E8EF),
    surface = Color(0xFF111721),
    onSurface = Color(0xFFE4E8EF),
    surfaceVariant = Color(0xFF1B2331),
    onSurfaceVariant = Color(0xFFA7B1C2),
    outline = Color(0xFF303A4B),
)

@Composable
fun SleepPauseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightColors,
        content = content,
    )
}

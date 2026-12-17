package com.sleeppause.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NightColors = darkColorScheme(
    primary = Color(0xFF9EC1FF),
    onPrimary = Color(0xFF062A4D),
    primaryContainer = Color(0xFF123A66),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFBFC7DB),
    tertiary = Color(0xFF7FD1C1),
    surface = Color(0xFF111721),
    surfaceVariant = Color(0xFF1B2331),
    onSurface = Color(0xFFE4E8EF),
    onSurfaceVariant = Color(0xFFA7B1C2),
    background = Color(0xFF0B0F16),
    onBackground = Color(0xFFE4E8EF),
    outline = Color(0xFF303A4B)
)

@Composable
fun SleepPauseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightColors,
        typography = Typography(),
        content = content
    )
}

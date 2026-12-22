package com.mikhaildezprofi.mobileaiagent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuroraColors = darkColorScheme(
    primary = Color(0xFF58E1D2),
    onPrimary = Color(0xFF062A2B),
    primaryContainer = Color(0xFF174C50),
    onPrimaryContainer = Color(0xFFC5FFF7),
    secondary = Color(0xFFB6A0FF),
    onSecondary = Color(0xFF25164A),
    secondaryContainer = Color(0xFF3A2C68),
    onSecondaryContainer = Color(0xFFE7DEFF),
    tertiary = Color(0xFFFFC36B),
    onTertiary = Color(0xFF382100),
    background = Color(0xFF090E1B),
    onBackground = Color(0xFFEAF1FF),
    surface = Color(0xFF10182A),
    onSurface = Color(0xFFEAF1FF),
    surfaceVariant = Color(0xFF1B2940),
    onSurfaceVariant = Color(0xFFB6C4DB),
    outline = Color(0xFF53627D),
    outlineVariant = Color(0xFF34435D),
    error = Color(0xFFFF7B86)
)

@Composable
fun MobileAIAgentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuroraColors,
        typography = MaterialTheme.typography,
        content = content
    )
}

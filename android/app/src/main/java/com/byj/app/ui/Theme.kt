package com.byj.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ByjColors = lightColorScheme(
    primary = Color(0xFFFE2C55),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6EC),
    onPrimaryContainer = Color(0xFF7A1024),
    secondary = Color(0xFF161823),
    onSecondary = Color.White,
    tertiary = Color(0xFF23885D),
    background = Color(0xFFF7F7F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFF2F3F5),
    error = Color(0xFFB3261E),
)

@Composable
fun ByjTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ByjColors,
        typography = Typography(),
        content = content,
    )
}

package com.silas.screenrecorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B34C6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4D9FF),
    onPrimaryContainer = Color(0xFF1B0B45),
    secondaryContainer = Color(0xFFE4D9FF),
    onSecondaryContainer = Color(0xFF1B0B45),
    tertiary = Color(0xFFDC2626),
    onTertiary = Color.White,
    background = Color(0xFFFBF9FF),
    onBackground = Color(0xFF1B1A22),
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF1B1A22),
    onSurfaceVariant = Color(0xFF5E5A6E),
    surfaceContainerLow = Color(0xFFF5F1FC),
    surfaceContainer = Color(0xFFF1ECFA),
    surfaceContainerHigh = Color(0xFFE9E3F5),
    outline = Color(0xFF7C778B),
    outlineVariant = Color(0xFFD5CEE3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC7B6FF),
    onPrimary = Color(0xFF24104F),
    primaryContainer = Color(0xFF3B2A73),
    onPrimaryContainer = Color(0xFFE4D9FF),
    secondaryContainer = Color(0xFFC7B6FF),
    onSecondaryContainer = Color(0xFF1B0B45),
    tertiary = Color(0xFFFCA5A5),
    onTertiary = Color(0xFF450A0A),
    background = Color(0xFF100F15),
    onBackground = Color(0xFFF1EEF8),
    surface = Color(0xFF100F15),
    onSurface = Color(0xFFF1EEF8),
    onSurfaceVariant = Color(0xFFB5B1C4),
    surfaceContainerLow = Color(0xFF15141C),
    surfaceContainer = Color(0xFF191821),
    surfaceContainerHigh = Color(0xFF23222D),
    outline = Color(0xFF8E8A9C),
    outlineVariant = Color(0xFF34323F),
)

@Composable
fun RecordNowTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}

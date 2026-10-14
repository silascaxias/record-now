package com.silas.screenrecorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Purple = Color(0xFF4C1D95)
private val Red = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = Purple,
    onPrimary = Color.White,
    tertiary = Red,
    onTertiary = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    onPrimary = Color(0xFF2E1065),
    tertiary = Color(0xFFFCA5A5),
    onTertiary = Color(0xFF450A0A),
)

@Composable
fun RecordNowTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}

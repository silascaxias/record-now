package com.silas.screenrecorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.ThemeMode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val LightColors =
    lightColorScheme(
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

private val DarkColors =
    darkColorScheme(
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
fun RecordNowTheme(
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(systemIsDark = isSystemInDarkTheme())
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

/** The app theme following the mode chosen in the settings, updating as soon as it changes. */
@Composable
fun SettingsTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val modes =
        remember(context) {
            SettingsRepository.create(context).settings.map { it.themeMode }.distinctUntilChanged()
        }
    val themeMode by modes.collectAsState(initial = ThemeMode.System)
    RecordNowTheme(themeMode, content)
}

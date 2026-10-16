package com.silas.screenrecorder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.ThemeMode
import com.silas.screenrecorder.data.TreeFolders
import com.silas.screenrecorder.ui.components.AppCard
import com.silas.screenrecorder.ui.components.RadioRow
import com.silas.screenrecorder.ui.components.SectionHeader
import com.silas.screenrecorder.ui.components.SwitchRow

@Composable
fun SettingsScreen(
    settings: AppSettings,
    appVersion: String,
    onRememberChoicesChange: (Boolean) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onAutoStopChange: (Int) -> Unit,
    onStopOnLowStorageChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onChooseFolder: () -> Unit,
    onResetFolder: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SettingsTopBar(onBack = onBack)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FolderSection(settings.recordingsFolder, onChooseFolder, onResetFolder)
                RecordingSection(
                    settings = settings,
                    onRememberChoicesChange = onRememberChoicesChange,
                    onCountdownChange = onCountdownChange,
                    onAutoStopChange = onAutoStopChange,
                    onStopOnLowStorageChange = onStopOnLowStorageChange,
                )
                AppearanceSection(settings.themeMode, onThemeModeChange)
                AboutSection(appVersion)
            }
        }
    }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.gallery_back),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderSection(
    folder: String?,
    onChooseFolder: () -> Unit,
    onResetFolder: () -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                iconRes = R.drawable.ic_folder,
                title = stringResource(R.string.settings_folder_title),
                subtitle = folderLabel(folder),
            )
            Text(
                text = stringResource(R.string.settings_folder_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_folder_choose))
            }
            if (folder != null) {
                TextButton(onClick = onResetFolder, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_folder_reset))
                }
            }
        }
    }
}

/** "Pasta padrão do app", or "Armazenamento interno › Movies/RecordNow" for a chosen folder. */
@Composable
private fun folderLabel(folder: String?): String {
    if (folder == null) return stringResource(R.string.settings_folder_default)
    val location = TreeFolders.location(folder) ?: return folder
    val volume =
        stringResource(if (location.isInternal) R.string.settings_folder_internal else R.string.settings_folder_card)
    return if (location.path.isEmpty()) volume else stringResource(R.string.settings_folder_path, volume, location.path)
}

@Composable
private fun RecordingSection(
    settings: AppSettings,
    onRememberChoicesChange: (Boolean) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onAutoStopChange: (Int) -> Unit,
    onStopOnLowStorageChange: (Boolean) -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(R.drawable.ic_videocam, stringResource(R.string.settings_section_recording))
            SwitchRow(
                title = stringResource(R.string.settings_remember),
                description = stringResource(R.string.settings_remember_description),
                checked = settings.rememberChoices,
                onCheckedChange = onRememberChoicesChange,
            )
            SectionHeader(
                iconRes = R.drawable.ic_timer,
                title = stringResource(R.string.settings_countdown),
                subtitle = stringResource(R.string.settings_countdown_description),
            )
            Column(modifier = Modifier.selectableGroup()) {
                for (seconds in AppSettings.COUNTDOWN_OPTIONS) {
                    RadioRow(
                        title =
                            if (seconds == 0) {
                                stringResource(R.string.countdown_off)
                            } else {
                                pluralStringResource(R.plurals.countdown_seconds, seconds, seconds)
                            },
                        selected = settings.countdownSeconds == seconds,
                        onClick = { onCountdownChange(seconds) },
                    )
                }
            }
            SectionHeader(
                iconRes = R.drawable.ic_timer,
                title = stringResource(R.string.settings_auto_stop),
                subtitle = stringResource(R.string.settings_auto_stop_description),
            )
            Column(modifier = Modifier.selectableGroup()) {
                for (minutes in AppSettings.AUTO_STOP_OPTIONS) {
                    RadioRow(
                        title =
                            if (minutes == 0) {
                                stringResource(R.string.auto_stop_off)
                            } else {
                                pluralStringResource(R.plurals.auto_stop_minutes, minutes, minutes)
                            },
                        selected = settings.autoStopMinutes == minutes,
                        onClick = { onAutoStopChange(minutes) },
                    )
                }
            }
            SwitchRow(
                title = stringResource(R.string.settings_stop_on_low_storage),
                description = stringResource(R.string.settings_stop_on_low_storage_description),
                checked = settings.stopOnLowStorage,
                onCheckedChange = onStopOnLowStorageChange,
            )
        }
    }
}

@Composable
private fun AppearanceSection(
    selected: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                iconRes = R.drawable.ic_palette,
                title = stringResource(R.string.settings_theme),
                subtitle = stringResource(R.string.settings_theme_description),
            )
            Column(modifier = Modifier.selectableGroup()) {
                for (mode in ThemeMode.entries) {
                    RadioRow(
                        title = stringResource(mode.labelRes()),
                        selected = mode == selected,
                        onClick = { onThemeModeChange(mode) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutSection(appVersion: String) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(R.drawable.ic_info, stringResource(R.string.settings_section_about))
            Text(
                text = stringResource(R.string.settings_version, appVersion),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.theme_system
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    }

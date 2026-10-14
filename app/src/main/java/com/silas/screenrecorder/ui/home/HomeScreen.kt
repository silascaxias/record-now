package com.silas.screenrecorder.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality

@Composable
fun HomeScreen(
    state: HomeUiState,
    onQualityChange: (VideoQuality) -> Unit,
    onAudioModeChange: (AudioMode) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.home_intro),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp),
            )

            OptionGroup(
                title = stringResource(R.string.home_quality),
                options = VideoQuality.entries,
                selected = state.quality,
                label = { stringResource(it.labelRes()) },
                onSelect = onQualityChange,
            )
            OptionGroup(
                title = stringResource(R.string.home_audio),
                options = state.audioModes,
                selected = state.audioMode,
                label = { stringResource(it.labelRes()) },
                onSelect = onAudioModeChange,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = state.showOverlay,
                        role = Role.Checkbox,
                        onValueChange = onOverlayChange,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = state.showOverlay, onCheckedChange = null)
                Text(
                    text = stringResource(R.string.home_overlay),
                    modifier = Modifier.padding(start = 12.dp),
                )
            }

            Text(
                text = stringResource(state.recordingState.statusRes()),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )

            Button(onClick = onStart, enabled = !state.isRecording, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_start))
            }
            OutlinedButton(onClick = onStop, enabled = state.isRecording, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_stop))
            }
            OutlinedButton(onClick = onOpenGallery, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_gallery))
            }
        }
    }
}

@Composable
private fun <T> OptionGroup(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )
    Column(modifier = Modifier.selectableGroup()) {
        for (option in options) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = option == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(text = label(option), modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

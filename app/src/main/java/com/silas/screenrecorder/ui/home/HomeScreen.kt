package com.silas.screenrecorder.ui.home

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.silas.screenrecorder.R
import com.silas.screenrecorder.recording.AudioMode
import com.silas.screenrecorder.recording.VideoQuality
import com.silas.screenrecorder.ui.components.ExpandableCard
import com.silas.screenrecorder.ui.components.RadioRow

@Composable
fun HomeScreen(
    state: HomeUiState,
    onQualityChange: (VideoQuality) -> Unit,
    onAudioModeChange: (AudioMode) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onChooseContentChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Visual only, so it lives here and not in the ViewModel: it survives rotation and every
    // launch starts with the cards closed.
    var qualityExpanded by rememberSaveable { mutableStateOf(false) }
    var audioExpanded by rememberSaveable { mutableStateOf(false) }
    var controlsExpanded by rememberSaveable { mutableStateOf(false) }
    var targetExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            HomeActions(
                state = state,
                onStart = onStart,
                onStop = onStop,
                onOpenGallery = onOpenGallery,
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.home_intro),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.home_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ProtectedContentNotice()

            QualityCard(state.quality, onQualityChange, qualityExpanded) { qualityExpanded = it }
            AudioCard(state.audioModes, state.audioMode, onAudioModeChange, audioExpanded) { audioExpanded = it }
            RecordingControlsCard(
                showOverlay = state.showOverlay,
                onOverlayChange = onOverlayChange,
                expanded = controlsExpanded,
                onExpandedChange = { controlsExpanded = it },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                CaptureTargetCard(
                    chooseContent = state.chooseContent,
                    onChooseContentChange = onChooseContentChange,
                    expanded = targetExpanded,
                    onExpandedChange = { targetExpanded = it },
                )
            }
        }
    }
}

/** The actions stay at the bottom, where the thumb reaches them, while the options scroll above. */
@Composable
private fun HomeActions(
    state: HomeUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.recordingState.statusRes()?.let { status ->
                Text(
                    text = stringResource(status),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            if (state.canStop) {
                Button(
                    onClick = onStop,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                        ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    ButtonContent(R.drawable.ic_overlay_stop, R.string.home_stop)
                }
            } else {
                Button(
                    onClick = onStart,
                    enabled = !state.isRecording,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    ButtonContent(R.drawable.ic_videocam, R.string.home_start)
                }
            }
            OutlinedButton(
                onClick = onOpenGallery,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                ButtonContent(R.drawable.ic_video_library, R.string.home_gallery)
            }
        }
    }
}

@Composable
private fun ProtectedContentNotice() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.home_protected_notice_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.home_protected_notice),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ButtonContent(
    iconRes: Int,
    labelRes: Int,
) {
    Icon(painter = painterResource(iconRes), contentDescription = null, modifier = Modifier.size(24.dp))
    Spacer(Modifier.width(12.dp))
    Text(text = stringResource(labelRes), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun HeaderIcon(iconRes: Int) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(32.dp),
    )
}

@Composable
private fun QualityCard(
    selected: VideoQuality,
    onSelect: (VideoQuality) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    ExpandableCard(
        icon = { HeaderIcon(R.drawable.ic_monitor) },
        title = stringResource(R.string.home_quality),
        subtitle = stringResource(R.string.home_quality_subtitle),
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        QualityOptions(selected, onSelect)
    }
}

/** The qualities side by side; the Home screen and the tutorial both offer them. */
@Composable
internal fun QualityOptions(
    selected: VideoQuality,
    onSelect: (VideoQuality) -> Unit,
) {
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (quality in VideoQuality.entries) {
            QualityOption(
                quality = quality,
                selected = quality == selected,
                onClick = { onSelect(quality) },
                modifier =
                    Modifier.weight(
                        when {
                            quality == selected -> 1.5f
                            quality == VideoQuality.NATIVE -> 1.25f
                            else -> 1f
                        },
                    ),
            )
        }
    }
}

@Composable
private fun QualityOption(
    quality: VideoQuality,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.secondaryContainer else Color.Transparent,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Box {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(quality.titleRes()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(quality.noteRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (selected) {
                // A badge in the corner, so the mark takes no width from the text beside it.
                Surface(
                    shape = CircleShape,
                    color = colors.onSecondaryContainer,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.secondaryContainer,
                        modifier = Modifier.padding(2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioCard(
    modes: List<AudioMode>,
    selected: AudioMode,
    onSelect: (AudioMode) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    ExpandableCard(
        icon = { HeaderIcon(R.drawable.ic_mic) },
        title = stringResource(R.string.home_audio),
        subtitle = stringResource(R.string.home_audio_subtitle),
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        AudioOptions(modes, selected, onSelect)
    }
}

/** The audio modes as a list of radio rows; the Home screen and the tutorial both offer them. */
@Composable
internal fun AudioOptions(
    modes: List<AudioMode>,
    selected: AudioMode,
    onSelect: (AudioMode) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        for (mode in modes) {
            AudioOption(mode = mode, selected = mode == selected, onClick = { onSelect(mode) })
        }
    }
}

@Composable
private fun AudioOption(
    mode: AudioMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(mode.iconRes()),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp).size(24.dp),
        )
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(text = stringResource(mode.titleRes()), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(mode.descriptionRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecordingControlsCard(
    showOverlay: Boolean,
    onOverlayChange: (Boolean) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    ExpandableCard(
        icon = { HeaderIcon(R.drawable.ic_settings) },
        title = stringResource(R.string.home_controls_title),
        subtitle = stringResource(if (showOverlay) R.string.home_controls_overlay else R.string.home_clean_screen),
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            RadioRow(
                title = stringResource(R.string.home_controls_overlay),
                description = stringResource(R.string.home_overlay_description),
                selected = showOverlay,
                onClick = { onOverlayChange(true) },
            )
            RadioRow(
                title = stringResource(R.string.home_clean_screen),
                description = stringResource(R.string.home_clean_screen_description),
                selected = !showOverlay,
                onClick = { onOverlayChange(false) },
            )
        }
    }
}

@Composable
private fun CaptureTargetCard(
    chooseContent: Boolean,
    onChooseContentChange: (Boolean) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    ExpandableCard(
        icon = { HeaderIcon(R.drawable.ic_monitor) },
        title = stringResource(R.string.home_target_title),
        subtitle = stringResource(if (chooseContent) R.string.home_choose_content else R.string.home_target_screen),
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            RadioRow(
                title = stringResource(R.string.home_target_screen),
                description = stringResource(R.string.home_target_screen_description),
                selected = !chooseContent,
                onClick = { onChooseContentChange(false) },
            )
            RadioRow(
                title = stringResource(R.string.home_choose_content),
                description = stringResource(R.string.home_choose_content_description),
                selected = chooseContent,
                onClick = { onChooseContentChange(true) },
            )
        }
    }
}

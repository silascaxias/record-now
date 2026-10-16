package com.silas.screenrecorder.ui.gallery

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.silas.screenrecorder.R
import kotlinx.coroutines.delay

private const val LOOP_CHECK_MILLIS = 100L

@Composable
fun TrimScreen(
    state: TrimUiState,
    videoUri: Uri,
    title: String,
    onRangeChange: (Long, Long) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TrimTopBar(title = title, onBack = onBack)
            LoopingPreview(
                uri = videoUri,
                startMs = state.startMs,
                endMs = state.endMs,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            TrimControls(state = state, onRangeChange = onRangeChange, onSave = onSave)
        }
    }
}

@Composable
private fun TrimTopBar(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.gallery_back))
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(R.string.trim_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Plays the picked range over and over, jumping back to its start when it reaches the end. */
@Composable
private fun LoopingPreview(
    uri: Uri,
    startMs: Long,
    endMs: Long,
    modifier: Modifier = Modifier,
) {
    val view = remember { mutableStateOf<VideoView?>(null) }
    val currentStart = rememberUpdatedState(startMs)
    val currentEnd = rememberUpdatedState(endMs)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            VideoView(context).apply {
                setVideoURI(uri)
                setOnPreparedListener {
                    seekTo(currentStart.value.toInt())
                    start()
                }
                view.value = this
            }
        },
    )
    LaunchedEffect(startMs) { view.value?.seekTo(startMs.toInt()) }
    LaunchedEffect(view.value) {
        while (true) {
            delay(LOOP_CHECK_MILLIS)
            val video = view.value ?: continue
            if (video.currentPosition >= currentEnd.value) {
                video.seekTo(currentStart.value.toInt())
                video.start()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimControls(
    state: TrimUiState,
    onRangeChange: (Long, Long) -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RangeSlider(
            value = state.startMs.toFloat()..state.endMs.toFloat(),
            onValueChange = { onRangeChange(it.start.toLong(), it.endInclusive.toLong()) },
            valueRange = 0f..state.durationMs.coerceAtLeast(1).toFloat(),
            enabled = state.isReady && !state.isSaving,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(state.startMs), style = MaterialTheme.typography.bodyMedium)
            Text(formatDuration(state.endMs), style = MaterialTheme.typography.bodyMedium)
        }
        if (state.isSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Button(
            onClick = onSave,
            enabled = state.isReady && !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.isSaving) R.string.trim_saving else R.string.trim_save))
        }
    }
}

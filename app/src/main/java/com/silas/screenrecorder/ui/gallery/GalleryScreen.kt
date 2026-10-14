package com.silas.screenrecorder.ui.gallery

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import java.text.DateFormat
import java.util.Date

@Composable
fun GalleryScreen(
    state: GalleryUiState,
    onResume: () -> Unit,
    onPlay: (Recording) -> Unit,
    onShare: (Recording) -> Unit,
    onDelete: (Recording) -> Unit,
    onDeleteFailureShown: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Names, not Recording objects, so the open dialog survives a configuration change.
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteFor by rememberSaveable { mutableStateOf<String?>(null) }

    LifecycleResumeEffect(Unit) {
        onResume()
        onPauseOrDispose { }
    }
    LaunchedEffect(state.deleteFailed) {
        if (state.deleteFailed) {
            Toast.makeText(context, R.string.toast_delete_failed, Toast.LENGTH_LONG).show()
            onDeleteFailureShown()
        }
    }

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.gallery_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (!state.isLoading && state.recordings.isEmpty()) {
                Text(
                    text = stringResource(R.string.gallery_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.recordings, key = { it.name }) { recording ->
                    ListItem(
                        headlineContent = { Text(recording.name) },
                        supportingContent = { Text(recording.details()) },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .clickable { actionsFor = recording.name },
                    )
                }
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gallery_back))
            }
        }
    }

    state.recordings.firstOrNull { it.name == actionsFor }?.let { recording ->
        AlertDialog(
            onDismissRequest = { actionsFor = null },
            title = { Text(recording.name) },
            text = {
                Column {
                    DialogAction(R.string.gallery_play) { actionsFor = null; onPlay(recording) }
                    DialogAction(R.string.gallery_share) { actionsFor = null; onShare(recording) }
                    DialogAction(R.string.gallery_delete) {
                        actionsFor = null
                        confirmDeleteFor = recording.name
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionsFor = null }) { Text(stringResource(R.string.gallery_cancel)) }
            },
        )
    }

    state.recordings.firstOrNull { it.name == confirmDeleteFor }?.let { recording ->
        AlertDialog(
            onDismissRequest = { confirmDeleteFor = null },
            title = { Text(stringResource(R.string.gallery_delete_title)) },
            text = { Text(recording.name) },
            dismissButton = {
                TextButton(onClick = { confirmDeleteFor = null }) { Text(stringResource(R.string.gallery_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = { confirmDeleteFor = null; onDelete(recording) }) {
                    Text(stringResource(R.string.gallery_delete))
                }
            },
        )
    }
}

@Composable
private fun DialogAction(labelRes: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text = stringResource(labelRes), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Recording.details(): String {
    val context = LocalContext.current
    val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(lastModified))
    return stringResource(R.string.gallery_item_details, date, Formatter.formatShortFileSize(context, sizeBytes))
}

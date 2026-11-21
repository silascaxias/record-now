package com.silas.screenrecorder.ui.gallery

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.Recording
import com.silas.screenrecorder.data.RecordingPreview
import com.silas.screenrecorder.ui.components.AppCard
import com.silas.screenrecorder.ui.components.AppDropdownMenu
import java.text.DateFormat
import java.util.Date

@Composable
fun GalleryScreen(
    state: GalleryUiState,
    loadPreview: suspend (Recording) -> RecordingPreview,
    onResume: () -> Unit,
    onPlay: (Recording) -> Unit,
    onTrim: (Recording) -> Unit,
    onShare: (Recording) -> Unit,
    onSendToPhotos: (List<Recording>) -> Unit,
    onDelete: (Recording) -> Unit,
    onToggleSelection: (Recording) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDeleteFailureShown: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSortChange: (RecordingSort) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // The name, not the Recording, so the open dialog survives a configuration change.
    var confirmDeleteFor by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    var confirmDeleteSelected by rememberSaveable { mutableStateOf(false) }
    // Names waiting behind the one-time note about which Google Photos account receives the upload.
    var photosHintFor by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    val sendToPhotos: (List<Recording>) -> Unit = { recordings ->
        if (context.photosHintSeen()) onSendToPhotos(recordings) else photosHintFor = ArrayList(recordings.map { it.name })
    }

    BackHandler(enabled = state.isSelecting, onBack = onClearSelection)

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

    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.isSelecting) {
                SelectionTopBar(
                    count = state.selected.size,
                    onClose = onClearSelection,
                    onSelectAll = onSelectAll,
                    onShare = onShareSelected,
                    onSendToPhotos = { sendToPhotos(state.recordings.filter { it.name in state.selected }) },
                    onDelete = { confirmDeleteSelected = true },
                )
            } else {
                GalleryTopBar(
                    searching = searching,
                    query = state.query,
                    sort = state.sort,
                    onBack = {
                        if (searching) {
                            searching = false
                            onQueryChange("")
                        } else {
                            onBack()
                        }
                    },
                    onSearch = { searching = true },
                    onQueryChange = onQueryChange,
                    onSortChange = onSortChange,
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.folderUnavailable) {
                    item { FolderUnavailable(onOpenSettings) }
                } else if (!state.isLoading && state.recordings.isEmpty()) {
                    item { EmptyGallery(hasRecordings = state.totalCount > 0) }
                }
                items(state.recordings, key = { it.name }) { recording ->
                    RecordingCard(
                        recording = recording,
                        loadPreview = loadPreview,
                        selected = recording.name in state.selected,
                        onClick = { if (state.isSelecting) onToggleSelection(recording) else onPlay(recording) },
                        onLongClick = { onToggleSelection(recording) },
                        onPlay = { onPlay(recording) },
                        onTrim = { onTrim(recording) },
                        onShare = { onShare(recording) },
                        onSendToPhotos = { sendToPhotos(listOf(recording)) },
                        onDelete = { confirmDeleteFor = recording.name },
                        onSelect = { onToggleSelection(recording) },
                    )
                }
                if (state.totalCount > 0) {
                    item { StorageFooter(state) }
                }
            }
        }
    }

    photosHintFor?.let { names ->
        AlertDialog(
            onDismissRequest = { photosHintFor = null },
            title = { Text(stringResource(R.string.photos_hint_title)) },
            text = { Text(stringResource(R.string.photos_hint_message)) },
            dismissButton = {
                TextButton(onClick = {
                    photosHintFor = null
                    context.openGooglePhotos()
                }) { Text(stringResource(R.string.photos_hint_open)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    photosHintFor = null
                    context.markPhotosHintSeen()
                    onSendToPhotos(state.recordings.filter { it.name in names })
                }) { Text(stringResource(R.string.photos_hint_continue)) }
            },
        )
    }

    if (confirmDeleteSelected && state.isSelecting) {
        val count = state.selected.size
        val size = state.recordings.filter { it.name in state.selected }.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text(pluralStringResource(R.plurals.gallery_delete_selected_title, count, count)) },
            text = {
                Text(
                    stringResource(
                        R.string.gallery_delete_selected_message,
                        Formatter.formatShortFileSize(context, size),
                    ),
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteSelected = false },
                ) { Text(stringResource(R.string.gallery_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteSelected = false
                    onDeleteSelected()
                }) {
                    Text(stringResource(R.string.gallery_delete))
                }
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
                TextButton(onClick = {
                    confirmDeleteFor = null
                    onDelete(recording)
                }) {
                    Text(stringResource(R.string.gallery_delete))
                }
            },
        )
    }
}

@Composable
private fun FolderUnavailable(onOpenSettings: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.gallery_folder_unavailable),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.gallery_folder_unavailable_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.gallery_open_settings)) }
        }
    }
}

@Composable
private fun GalleryTopBar(
    searching: Boolean,
    query: String,
    sort: RecordingSort,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSortChange: (RecordingSort) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription =
                    stringResource(
                        if (searching) R.string.gallery_search_close else R.string.gallery_back,
                    ),
            )
        }
        if (searching) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text(stringResource(R.string.gallery_search_hint)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.gallery_search_clear))
                        }
                    }
                },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        } else {
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = stringResource(R.string.gallery_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.gallery_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.gallery_search))
            }
        }
        SortMenu(sort = sort, onSortChange = onSortChange)
    }
}

@Composable
private fun SelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onSendToPhotos: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.gallery_clear_selection))
        }
        Text(
            text = pluralStringResource(R.plurals.gallery_selected_count, count, count),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        TextButton(onClick = onSelectAll) { Text(stringResource(R.string.gallery_select_all)) }
        IconButton(onClick = onShare) {
            Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.gallery_share))
        }
        IconButton(onClick = onSendToPhotos) {
            Icon(painterResource(R.drawable.ic_cloud_upload), contentDescription = stringResource(R.string.photos_send))
        }
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.gallery_delete))
        }
    }
}

@Composable
private fun SortMenu(
    sort: RecordingSort,
    onSortChange: (RecordingSort) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.gallery_more))
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in RecordingSort.entries) {
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes())) },
                    leadingIcon = {
                        if (option == sort) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        } else {
                            Spacer(Modifier.size(24.dp))
                        }
                    },
                    onClick = {
                        expanded = false
                        onSortChange(option)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingCard(
    recording: Recording,
    loadPreview: suspend (Recording) -> RecordingPreview,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onTrim: () -> Unit,
    onShare: () -> Unit,
    onSendToPhotos: () -> Unit,
    onDelete: () -> Unit,
    onSelect: () -> Unit,
) {
    val context = LocalContext.current
    val metadata = recording.metadata
    // The picked card is light in both themes, so its secondary text has to be dark there.
    val detailColor =
        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        onClick = onClick,
        onLongClick = onLongClick,
        containerColor =
            if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Thumbnail(recording, loadPreview, selected)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = recording.name.breakableAfterUnderscores(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(top = 4.dp),
                    )
                    ItemMenu(
                        onPlay = onPlay,
                        onTrim = onTrim,
                        onShare = onShare,
                        onSendToPhotos = onSendToPhotos,
                        onDelete = onDelete,
                        onSelect = onSelect,
                    )
                }
                Text(
                    text = recording.dateAndTime(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = detailColor,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (metadata != null) {
                        MetaItem(R.drawable.ic_monitor, stringResource(metadata.quality.galleryLabelRes()), detailColor)
                        MetaItem(
                            metadata.audioMode.galleryIconRes(),
                            stringResource(metadata.audioMode.galleryLabelRes()),
                            detailColor,
                        )
                    }
                    Text(
                        text = Formatter.formatShortFileSize(context, recording.sizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = detailColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(
    recording: Recording,
    loadPreview: suspend (Recording) -> RecordingPreview,
    selected: Boolean,
) {
    val preview by produceState<RecordingPreview?>(null, recording.name, recording.lastModified, recording.sizeBytes) {
        value = loadPreview(recording)
    }
    Box(
        modifier =
            Modifier
                .size(width = 96.dp, height = 72.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = preview?.thumbnail
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_video_library),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        val duration = preview?.durationMillis ?: 0L
        if (duration > 0) {
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun MetaItem(
    iconRes: Int,
    label: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}

@Composable
private fun ItemMenu(
    onPlay: () -> Unit,
    onTrim: () -> Unit,
    onShare: () -> Unit,
    onSendToPhotos: () -> Unit,
    onDelete: () -> Unit,
    onSelect: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.gallery_more))
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gallery_play)) },
                onClick = {
                    expanded = false
                    onPlay()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.trim_action)) },
                onClick = {
                    expanded = false
                    onTrim()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gallery_share)) },
                onClick = {
                    expanded = false
                    onShare()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.photos_send)) },
                onClick = {
                    expanded = false
                    onSendToPhotos()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gallery_select)) },
                onClick = {
                    expanded = false
                    onSelect()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gallery_delete)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun StorageFooter(state: GalleryUiState) {
    val context = LocalContext.current
    val storage = state.storage
    AppCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_storage),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(R.plurals.gallery_count, state.totalCount, state.totalCount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text =
                        stringResource(
                            R.string.gallery_storage_used,
                            Formatter.formatFileSize(context, state.totalBytes),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (storage != null && storage.totalBytes > 0) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { (state.totalBytes.toFloat() / storage.totalBytes).coerceIn(0f, 1f) },
                        modifier = Modifier.width(112.dp),
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.gallery_storage_free,
                                Formatter.formatFileSize(context, storage.freeBytes),
                                Formatter.formatFileSize(context, storage.totalBytes),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Recording.dateAndTime(): String {
    val date = Date(lastModified)
    return stringResource(
        R.string.gallery_item_date,
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(date),
        DateFormat.getTimeInstance(DateFormat.SHORT).format(date),
    )
}

/** Lets a long file name wrap after an underscore instead of in the middle of a word. */
private fun String.breakableAfterUnderscores(): String = replace("_", "_\u200B")

/** An empty gallery says what will be here and what to do, instead of leaving a blank list. */
@Composable
private fun EmptyGallery(hasRecordings: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_video_library),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(if (hasRecordings) R.string.gallery_no_results else R.string.gallery_empty),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        if (!hasRecordings) {
            Text(
                text = stringResource(R.string.gallery_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

package com.silas.screenrecorder.ui.result

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.silas.screenrecorder.R

/**
 * Asks what to do with a recording that just ended. It is already stored, so [onSave] only keeps it and
 * closing the dialog any other way keeps it too; only [onDelete] removes it.
 */
@Composable
fun RecordingResultDialog(
    message: String,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onSave,
        title = { Text(stringResource(R.string.result_dialog_title)) },
        text = { Text(message) },
        dismissButton = {
            TextButton(onClick = onDelete) { Text(stringResource(R.string.result_dialog_delete)) }
        },
        confirmButton = {
            TextButton(onClick = onSave) { Text(stringResource(R.string.result_dialog_save)) }
        },
    )
}

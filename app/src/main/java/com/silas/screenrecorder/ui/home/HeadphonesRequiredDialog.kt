package com.silas.screenrecorder.ui.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.silas.screenrecorder.R

/** Tells why recording the microphone needs headphones; a toast cuts a message this long. */
@Composable
fun HeadphonesRequiredDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_headphones_title)) },
        text = { Text(stringResource(R.string.dialog_headphones_message)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_ok)) }
        },
    )
}

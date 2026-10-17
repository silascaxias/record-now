package com.silas.screenrecorder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.StorageLocation
import com.silas.screenrecorder.ui.components.AppCard
import com.silas.screenrecorder.ui.components.RadioRow
import com.silas.screenrecorder.ui.components.SectionHeader

/**
 * Chooses between the public Movies folder and the private folder of the app. Changing it asks first: the
 * recordings already made stay where they are, and the private ones go away with the app.
 */
@Composable
fun StorageLocationSection(
    selected: StorageLocation,
    publicAvailable: Boolean,
    onChange: (StorageLocation) -> Unit,
    modifier: Modifier = Modifier,
    /** Off in the tutorial, where there are no recordings yet to warn about. */
    confirmChange: Boolean = true,
) {
    // The name, so the open dialog survives a configuration change.
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    val effective = if (publicAvailable) selected else StorageLocation.Private

    fun choose(target: StorageLocation) {
        if (target == effective) return
        if (confirmChange) asking = target.name else onChange(target)
    }

    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                iconRes = R.drawable.ic_folder,
                title = stringResource(R.string.settings_storage_title),
                subtitle = stringResource(R.string.settings_storage_subtitle),
            )
            Column(modifier = Modifier.selectableGroup()) {
                if (publicAvailable) {
                    RadioRow(
                        title = stringResource(R.string.settings_storage_public),
                        description = stringResource(R.string.settings_storage_public_description),
                        selected = effective == StorageLocation.Public,
                        onClick = { choose(StorageLocation.Public) },
                    )
                }
                RadioRow(
                    title = stringResource(R.string.settings_storage_private),
                    description = stringResource(R.string.settings_storage_private_description),
                    selected = effective == StorageLocation.Private,
                    onClick = { choose(StorageLocation.Private) },
                )
            }
            if (!publicAvailable) {
                Text(
                    text = stringResource(R.string.settings_storage_old_android),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    asking?.let { name ->
        val target = StorageLocation.valueOf(name)
        val labelRes =
            if (target == StorageLocation.Public) {
                R.string.settings_storage_public_short
            } else {
                R.string.settings_storage_private_short
            }
        val label = stringResource(labelRes)
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(R.string.settings_storage_switch_title)) },
            text = { Text(stringResource(R.string.settings_storage_switch_message, label)) },
            dismissButton = {
                TextButton(onClick = { asking = null }) { Text(stringResource(R.string.gallery_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    onChange(target)
                }) {
                    Text(stringResource(R.string.settings_storage_switch_confirm))
                }
            },
        )
    }
}

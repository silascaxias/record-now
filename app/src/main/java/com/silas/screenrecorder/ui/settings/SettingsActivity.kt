package com.silas.screenrecorder.ui.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.TreeFolderStore
import com.silas.screenrecorder.data.TreeFolders
import com.silas.screenrecorder.ui.theme.SettingsTheme

class SettingsActivity : ComponentActivity() {
    private val viewModel: SettingsViewModel by viewModels {
        viewModelFactory {
            initializer { SettingsViewModel(SettingsRepository.create(applicationContext)) }
        }
    }

    private val pickFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) onFolderPicked(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val version = versionName()
        setContent {
            SettingsTheme {
                val settings by viewModel.uiState.collectAsState()
                SettingsScreen(
                    settings = settings,
                    appVersion = version,
                    onRememberChoicesChange = viewModel::onRememberChoicesChange,
                    onCountdownChange = viewModel::onCountdownChange,
                    onAutoStopChange = viewModel::onAutoStopChange,
                    onStopOnLowStorageChange = viewModel::onStopOnLowStorageChange,
                    onThemeModeChange = viewModel::onThemeModeChange,
                    onChooseFolder = { pickFolder.launch(null) },
                    onResetFolder = ::useDefaultFolder,
                    onBack = ::finish,
                )
            }
        }
    }

    private fun onFolderPicked(uri: Uri) {
        if (!TreeFolders.isLocalStorage(uri.toString())) {
            toast(R.string.settings_folder_unsupported)
            return
        }
        try {
            contentResolver.takePersistableUriPermission(uri, FOLDER_PERMISSIONS)
        } catch (_: SecurityException) {
            toast(R.string.settings_folder_not_writable)
            return
        }
        if (!TreeFolderStore.canCreateIn(this, uri)) {
            releaseFolder(uri.toString())
            toast(R.string.settings_folder_not_writable)
            return
        }
        val previous = viewModel.uiState.value.recordingsFolder
        viewModel.onFolderChange(uri.toString())
        if (previous != null && previous != uri.toString()) releaseFolder(previous)
    }

    private fun useDefaultFolder() {
        viewModel.uiState.value.recordingsFolder?.let(::releaseFolder)
        viewModel.onFolderChange(null)
    }

    /** The system keeps a limited number of folder grants, so the ones no longer used are given back. */
    private fun releaseFolder(folder: String) {
        runCatching { contentResolver.releasePersistableUriPermission(folder.toUri(), FOLDER_PERMISSIONS) }
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    @Suppress("DEPRECATION")
    private fun versionName(): String {
        val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                packageManager.getPackageInfo(packageName, 0)
            }
        return info.versionName.orEmpty()
    }

    private companion object {
        const val FOLDER_PERMISSIONS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

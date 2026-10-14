package com.silas.screenrecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.ui.gallery.GalleryActivity
import com.silas.screenrecorder.ui.home.HomeScreen
import com.silas.screenrecorder.ui.home.HomeViewModel
import com.silas.screenrecorder.ui.home.RecordingStarter
import com.silas.screenrecorder.ui.settings.SettingsActivity
import com.silas.screenrecorder.ui.theme.SettingsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels {
        viewModelFactory {
            initializer { HomeViewModel(settings = SettingsRepository.create(applicationContext)) }
        }
    }
    private val starter = RecordingStarter(this) { viewModel.uiState.value }
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()
        setContent {
            SettingsTheme {
                val state by viewModel.uiState.collectAsState()
                HomeScreen(
                    state = state,
                    onQualityChange = viewModel::onQualityChange,
                    onAudioModeChange = viewModel::onAudioModeChange,
                    onOverlayChange = viewModel::onOverlayChange,
                    onCleanScreenChange = viewModel::onCleanScreenChange,
                    onStart = starter::start,
                    onStop = starter::stop,
                    onOpenGallery = { startActivity(Intent(this, GalleryActivity::class.java)) },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                )
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

package com.silas.screenrecorder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.service.BubbleService
import com.silas.screenrecorder.ui.gallery.GalleryActivity
import com.silas.screenrecorder.ui.home.HomeScreen
import com.silas.screenrecorder.ui.home.HomeViewModel
import com.silas.screenrecorder.ui.home.RecordingStarter
import com.silas.screenrecorder.ui.home.toRecordingOptions
import com.silas.screenrecorder.ui.settings.SettingsActivity
import com.silas.screenrecorder.ui.theme.SettingsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels {
        viewModelFactory {
            initializer { HomeViewModel(settings = SettingsRepository.create(applicationContext)) }
        }
    }
    private val starter =
        RecordingStarter(this, currentOptions = { viewModel.uiState.value.toRecordingOptions() })
    private var bubbleMode = false
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (bubbleMode) startBubble()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bubbleMode = wantsBubble()
        if (bubbleMode) {
            openBubble()
            return
        }
        if (!intent.getBooleanExtra(EXTRA_SHOW_HOME, false)) requestOverlayPermission()
        enableEdgeToEdge()
        if (needsNotificationPermission()) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            SettingsTheme {
                val state by viewModel.uiState.collectAsState()
                HomeScreen(
                    state = state,
                    onQualityChange = viewModel::onQualityChange,
                    onAudioModeChange = viewModel::onAudioModeChange,
                    onOverlayChange = viewModel::onOverlayChange,
                    onCleanScreenChange = viewModel::onCleanScreenChange,
                    onChooseContentChange = viewModel::onChooseContentChange,
                    onStart = starter::start,
                    onStop = starter::stop,
                    onOpenGallery = { startActivity(Intent(this, GalleryActivity::class.java)) },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                )
            }
        }
    }

    /** The launcher icon reaches an open Home here instead of creating a new one, and still means "show the bubble". */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bubbleMode = wantsBubble()
        if (bubbleMode) openBubble()
    }

    private fun wantsBubble() = !intent.getBooleanExtra(EXTRA_SHOW_HOME, false) && Settings.canDrawOverlays(this)

    private fun openBubble() {
        if (needsNotificationPermission()) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startBubble()
        }
    }

    private fun startBubble() {
        BubbleService.start(this)
        finish()
    }

    private fun requestOverlayPermission() {
        Toast.makeText(this, R.string.toast_bubble_needs_overlay, Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
    }

    private fun needsNotificationPermission() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_SHOW_HOME = "showHome"

        fun homeIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_SHOW_HOME, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

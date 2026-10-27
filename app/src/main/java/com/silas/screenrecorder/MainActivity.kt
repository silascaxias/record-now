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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.service.BubbleService
import com.silas.screenrecorder.ui.gallery.GalleryActivity
import com.silas.screenrecorder.ui.home.HeadphonesRequiredDialog
import com.silas.screenrecorder.ui.home.HomeScreen
import com.silas.screenrecorder.ui.home.HomeViewModel
import com.silas.screenrecorder.ui.home.RecordingStarter
import com.silas.screenrecorder.ui.home.toRecordingOptions
import com.silas.screenrecorder.ui.onboarding.OnboardingScreen
import com.silas.screenrecorder.ui.settings.SettingsActivity
import com.silas.screenrecorder.ui.settings.SettingsViewModel
import com.silas.screenrecorder.ui.settings.settingsViewModelFactory
import com.silas.screenrecorder.ui.theme.SettingsTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: HomeViewModel by viewModels {
        viewModelFactory {
            initializer { HomeViewModel(settings = SettingsRepository.create(applicationContext)) }
        }
    }
    private val settingsViewModel: SettingsViewModel by viewModels { settingsViewModelFactory(this) }
    private val starter =
        RecordingStarter(this, currentOptions = { viewModel.uiState.value.toRecordingOptions() })
    private var bubbleMode = false
    private var openedFromBubble = false
    private var navigatingInside = false

    /**
     * Coming back from the overlay permission screen with the permission granted, the bubble is what the user came
     * for; without it, the Home is what is left.
     */
    private val overlayPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(this)) {
                bubbleMode = true
                openBubble()
            } else {
                showHome()
            }
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (bubbleMode) startBubble()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedFromBubble = intent.getBooleanExtra(EXTRA_SHOW_HOME, false)
        if (intent.getBooleanExtra(EXTRA_SHOW_HOME, false)) {
            launchNormally()
            return
        }
        lifecycleScope.launch {
            val seen = SettingsRepository.create(applicationContext).settings.first().onboardingSeen
            if (seen) launchNormally() else showOnboarding()
        }
    }

    private fun showOnboarding() {
        enableEdgeToEdge()
        setContent {
            SettingsTheme {
                val settings by settingsViewModel.uiState.collectAsState()
                OnboardingScreen(
                    settings = settings,
                    onSettingsChange = settingsViewModel::change,
                    onFinish = ::finishOnboarding,
                )
            }
        }
    }

    private fun finishOnboarding() {
        lifecycleScope.launch {
            SettingsRepository.create(applicationContext).update { it.copy(onboardingSeen = true) }
            launchNormally()
        }
    }

    /** What opening the app has always done: the bubble when it can be shown, the Home when it cannot. */
    private fun launchNormally() {
        bubbleMode = wantsBubble()
        if (bubbleMode) {
            openBubble()
            return
        }
        if (intent.getBooleanExtra(EXTRA_SHOW_HOME, false)) {
            showHome()
        } else {
            // The Home waits for the answer, so it never shows up for an instant before the permission screen.
            showBlank()
            requestOverlayPermission()
        }
    }

    private fun showBlank() {
        enableEdgeToEdge()
        setContent {
            SettingsTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            }
        }
    }

    private fun showHome() {
        enableEdgeToEdge()
        if (needsNotificationPermission()) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            SettingsTheme {
                if (starter.headphonesDialogVisible) HeadphonesRequiredDialog(starter::dismissHeadphonesDialog)
                val state by viewModel.uiState.collectAsState()
                HomeScreen(
                    state = state,
                    onQualityChange = viewModel::onQualityChange,
                    onAudioModeChange = viewModel::onAudioModeChange,
                    onOverlayChange = viewModel::onOverlayChange,
                    onChooseContentChange = viewModel::onChooseContentChange,
                    onStart = {
                        navigatingInside = true
                        starter.start()
                    },
                    onStop = starter::stop,
                    onOpenGallery = { openInside(GalleryActivity::class.java) },
                    onOpenSettings = { openInside(SettingsActivity::class.java) },
                )
            }
        }
    }

    /** The launcher icon reaches an open Home here instead of creating a new one, and still means "show the bubble". */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openedFromBubble = intent.getBooleanExtra(EXTRA_SHOW_HOME, false)
        bubbleMode = wantsBubble()
        if (bubbleMode) openBubble()
    }

    private fun openInside(target: Class<*>) {
        navigatingInside = true
        startActivity(Intent(this, target))
    }

    override fun onStart() {
        super.onStart()
        navigatingInside = false
    }

    /** The Home the bubble opened is not an app of its own: leaving it destroys it and drops it from the recents. */
    override fun onStop() {
        super.onStop()
        if (openedFromBubble && !navigatingInside && !isChangingConfigurations) finishAndRemoveTask()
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
        overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
    }

    private fun needsNotificationPermission() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_SHOW_HOME = "showHome"

        fun homeIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_SHOW_HOME, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
    }
}

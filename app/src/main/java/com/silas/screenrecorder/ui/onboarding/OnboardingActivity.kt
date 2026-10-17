package com.silas.screenrecorder.ui.onboarding

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.silas.screenrecorder.ui.settings.SettingsViewModel
import com.silas.screenrecorder.ui.settings.settingsViewModelFactory
import com.silas.screenrecorder.ui.theme.SettingsTheme

/** Shows the tutorial again, from the settings, with the choices as they are now; it only goes back when it ends. */
class OnboardingActivity : ComponentActivity() {
    private val viewModel: SettingsViewModel by viewModels { settingsViewModelFactory(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SettingsTheme {
                val settings by viewModel.uiState.collectAsState()
                OnboardingScreen(settings = settings, onSettingsChange = viewModel::change, onFinish = ::finish)
            }
        }
    }
}

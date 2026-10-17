package com.silas.screenrecorder.ui.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.silas.screenrecorder.ui.onboarding.OnboardingActivity
import com.silas.screenrecorder.ui.theme.SettingsTheme

class SettingsActivity : ComponentActivity() {
    private val viewModel: SettingsViewModel by viewModels { settingsViewModelFactory(this) }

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
                    onStorageLocationChange = viewModel::onStorageLocationChange,
                    onShowTutorial = { startActivity(Intent(this, OnboardingActivity::class.java)) },
                    onBack = ::finish,
                )
            }
        }
    }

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
}

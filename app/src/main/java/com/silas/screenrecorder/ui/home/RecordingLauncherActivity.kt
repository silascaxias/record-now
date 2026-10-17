package com.silas.screenrecorder.ui.home

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.ui.theme.SettingsTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Transparent host for the permission and consent flow, opened from the floating bubble. */
class RecordingLauncherActivity : ComponentActivity() {
    private var options = AppSettings().toRecordingOptions()
    private val starter = RecordingStarter(this, { options }, onNotStarted = ::finish)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SettingsTheme {
                if (starter.headphonesDialogVisible) HeadphonesRequiredDialog(starter::dismissHeadphonesDialog)
            }
        }
        lifecycleScope.launch {
            options = SettingsRepository.create(applicationContext).settings.first().toRecordingOptions()
            if (savedInstanceState == null) starter.start()
        }
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, RecordingLauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

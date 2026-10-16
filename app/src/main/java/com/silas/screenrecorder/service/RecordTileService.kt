package com.silas.screenrecorder.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.silas.screenrecorder.R
import com.silas.screenrecorder.ui.home.RecordingLauncherActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Quick Settings tile that starts the consent flow when idle and stops the recording otherwise. */
@RequiresApi(Build.VERSION_CODES.N)
class RecordTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var listening: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listening = RecordingStateHolder.state.onEach(::render).launchIn(scope)
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        when (RecordingStateHolder.state.value) {
            RecordingState.Idle -> openLauncher()
            RecordingState.Recording,
            RecordingState.Paused,
            -> startService(ScreenRecordService.command(this, ScreenRecordService.ACTION_STOP))
            RecordingState.Starting, RecordingState.Saving -> Unit
        }
    }

    private fun render(state: RecordingState) {
        val tile = qsTile ?: return
        val appearance = TileStatePolicy.appearanceFor(state)
        tile.state =
            when {
                !appearance.clickable -> Tile.STATE_UNAVAILABLE
                appearance.active -> Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(subtitleFor(appearance.action))
        }
        tile.updateTile()
    }

    private fun subtitleFor(action: TileAction): Int =
        when (action) {
            TileAction.Record -> R.string.tile_subtitle_record
            TileAction.Stop -> R.string.tile_subtitle_stop
            TileAction.Busy -> R.string.tile_subtitle_busy
        }

    private fun openLauncher() {
        val intent = RecordingLauncherActivity.intent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else {
            launchLegacy(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun launchLegacy(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }
}

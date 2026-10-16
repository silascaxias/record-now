package com.silas.screenrecorder.service

enum class TileAction { Record, Stop, Busy }

data class TileAppearance(
    val action: TileAction,
    val active: Boolean,
    val clickable: Boolean,
)

/** Decides how the Quick Settings tile looks and whether it reacts, so the service only applies it. */
object TileStatePolicy {
    fun appearanceFor(state: RecordingState): TileAppearance =
        when (state) {
            RecordingState.Idle -> TileAppearance(TileAction.Record, active = false, clickable = true)
            RecordingState.Starting,
            RecordingState.Saving,
            -> TileAppearance(TileAction.Busy, active = false, clickable = false)
            RecordingState.Recording,
            RecordingState.Paused,
            -> TileAppearance(TileAction.Stop, active = true, clickable = true)
        }
}

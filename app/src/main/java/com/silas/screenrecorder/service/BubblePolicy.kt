package com.silas.screenrecorder.service

/** What the floating bubble shows for the current recording state. */
internal sealed interface BubbleMode {
    data object Hidden : BubbleMode

    data class Visible(val state: RecordingState) : BubbleMode
}

internal object BubblePolicy {
    /**
     * The bubble is always there between recordings. While one runs it stays only when the user
     * asked for it, and it leaves before the capture starts and while the file is saved so it
     * never lands in the video.
     */
    fun modeFor(
        state: RecordingState,
        overlayRequested: Boolean,
    ): BubbleMode =
        when (state) {
            RecordingState.Idle -> BubbleMode.Visible(state)
            RecordingState.Starting, RecordingState.Saving -> BubbleMode.Hidden
            RecordingState.Recording, RecordingState.Paused ->
                if (overlayRequested) BubbleMode.Visible(state) else BubbleMode.Hidden
        }
}

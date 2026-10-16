package com.silas.screenrecorder.recording

/** Failures the user can be told about; anything else is reported with its own message. */
sealed class RecordingException : Exception() {
    class AudioPermissionMissing : RecordingException()

    class DeviceAudioUnsupported : RecordingException()

    class AudioCaptureUnavailable : RecordingException()
}

package com.silas.screenrecorder.data

/** Where new recordings are kept. */
enum class StorageLocation {
    /** Movies/RecordNow, shown in the gallery of the device and kept when the app is uninstalled. */
    Public,

    /** The folder of the app: only the app sees it, and it goes away with the app. */
    Private,
}

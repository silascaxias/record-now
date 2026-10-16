package com.silas.screenrecorder.service

import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager

/** Full display size, including the areas under the status and navigation bars. */
internal fun Context.realDisplayMetrics(): DisplayMetrics {
    val metrics = DisplayMetrics()
    @Suppress("DEPRECATION")
    getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)
    return metrics
}

/** Height in pixels of the system bar named by the android dimen [name], or 0 when the device has none. */
internal fun Context.systemBarHeight(name: String): Int {
    val id = resources.getIdentifier(name, "dimen", "android")
    return if (id > 0) resources.getDimensionPixelSize(id) else 0
}

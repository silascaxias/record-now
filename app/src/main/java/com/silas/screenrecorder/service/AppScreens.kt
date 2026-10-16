package com.silas.screenrecorder.service

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.silas.screenrecorder.ui.home.RecordingLauncherActivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Tells whether one of the app's own screens (Home, gallery, settings...) is on display. The
 * transparent [RecordingLauncherActivity] does not count: it sits over other apps, not over the app.
 */
internal class AppScreens(private val application: Application) {
    private val started = MutableStateFlow(0)

    val isOpen: Flow<Boolean> = started.map { it > 0 }.distinctUntilChanged()

    private val callbacks =
        object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                if (activity.isAppScreen()) started.value += 1
            }

            override fun onActivityStopped(activity: Activity) {
                if (activity.isAppScreen()) started.value = (started.value - 1).coerceAtLeast(0)
            }

            override fun onActivityCreated(
                activity: Activity,
                savedInstanceState: Bundle?,
            ) = Unit

            override fun onActivityResumed(activity: Activity) = Unit

            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivitySaveInstanceState(
                activity: Activity,
                outState: Bundle,
            ) = Unit

            override fun onActivityDestroyed(activity: Activity) = Unit
        }

    fun register() = application.registerActivityLifecycleCallbacks(callbacks)

    fun unregister() = application.unregisterActivityLifecycleCallbacks(callbacks)

    private fun Activity.isAppScreen() = this !is RecordingLauncherActivity
}

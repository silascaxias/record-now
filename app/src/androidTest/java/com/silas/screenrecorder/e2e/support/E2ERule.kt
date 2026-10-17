package com.silas.screenrecorder.e2e.support

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.data.SettingsRepository
import com.silas.screenrecorder.data.StorageLocation
import com.silas.screenrecorder.service.BubbleService
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.service.RecordingStateHolder
import com.silas.screenrecorder.service.ScreenRecordService
import kotlinx.coroutines.runBlocking
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Puts the device in a known state before each test and cleans up after it. The test runs inside
 * the app's own process, so the app's data cannot be cleared from here; settings are reset through
 * the repository instead.
 */
class E2ERule : TestWatcher() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context: Context = instrumentation.targetContext
    val device: UiDevice = UiDevice.getInstance(instrumentation)

    override fun starting(description: Description) {
        allowOverlay(true)
        shell("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
        shell("pm grant $PACKAGE android.permission.RECORD_AUDIO")
        configure { AppSettings(onboardingSeen = true, storageLocation = StorageLocation.Private) }
        RecordingsAssert.clear(context)
        resetScreen()
    }

    override fun finished(description: Description) {
        stopServices()
        dismissResultDialog()
        RecordingsAssert.clear(context)
        resetScreen()
    }

    private fun resetScreen() {
        shell("cmd statusbar collapse")
        device.pressHome()
        device.waitForIdle()
    }

    /** A recording that ends leaves a dialog open; keeping the recording is what closing it does. */
    private fun dismissResultDialog() {
        val save = By.text(context.getString(R.string.result_dialog_save))
        device.wait(Until.findObject(save), DIALOG_WAIT_MS)?.click()
    }

    fun allowOverlay(allowed: Boolean) {
        shell("appops set $PACKAGE SYSTEM_ALERT_WINDOW ${if (allowed) "allow" else "deny"}")
    }

    fun configure(transform: (AppSettings) -> AppSettings) {
        runBlocking { SettingsRepository.create(context).update(transform) }
    }

    /**
     * Sends what the notification's Parar button sends. The button itself is hard to reach in the
     * shade when the app has two notifications, and the Fechar button already covers pressing one.
     */
    fun stopRecording() {
        context.startService(ScreenRecordService.command(context, ScreenRecordService.ACTION_STOP))
    }

    fun isServiceRunning(name: String): Boolean = shell("dumpsys activity services $PACKAGE").contains(name)

    fun shell(command: String): String = device.executeShellCommand(command)

    private fun stopServices() {
        runCatching { context.startService(ScreenRecordService.command(context, ScreenRecordService.ACTION_STOP)) }
        waitUntil(STOP_TIMEOUT_MS) { RecordingStateHolder.state.value == RecordingState.Idle }
        runCatching { context.startService(BubbleService.command(context, BubbleService.ACTION_CLOSE)) }
        waitUntil(STOP_TIMEOUT_MS) { !isServiceRunning("BubbleService") }
    }

    companion object {
        const val PACKAGE = "com.silas.screenrecorder"
        private const val STOP_TIMEOUT_MS = 10_000L
        private const val DIALOG_WAIT_MS = 2_000L
    }
}

package com.silas.screenrecorder.e2e.support

import android.content.Context
import android.content.Intent
import android.graphics.Point
import androidx.annotation.StringRes
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.silas.screenrecorder.MainActivity
import com.silas.screenrecorder.R
import com.silas.screenrecorder.service.RecordingState
import com.silas.screenrecorder.service.RecordingStateHolder
import java.util.regex.Pattern

/** High-level actions on the floating bubble, found by content description rather than position. */
class BubbleRobot(
    private val device: UiDevice,
    private val context: Context,
) {
    fun openApp() {
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun awaitBubble(timeoutMs: Long = UI_TIMEOUT_MS): UiObject2 =
        device.wait(Until.findObject(describedBy(R.string.overlay_controls_description)), timeoutMs)
            ?: error("The floating bubble is not on screen")

    fun awaitBubbleGone(timeoutMs: Long = UI_TIMEOUT_MS): Boolean =
        device.wait(Until.gone(describedBy(R.string.overlay_controls_description)), timeoutMs)

    fun isBubbleShown(): Boolean = device.hasObject(describedBy(R.string.overlay_controls_description))

    fun tapBubble() = awaitBubble().click()

    fun hasAction(
        @StringRes description: Int,
        timeoutMs: Long = UI_TIMEOUT_MS,
    ): Boolean = device.wait(Until.hasObject(describedBy(description)), timeoutMs)

    fun tapAction(
        @StringRes description: Int,
    ) {
        val action =
            device.wait(Until.findObject(describedBy(description)), UI_TIMEOUT_MS)
                ?: error("No bubble action described as '${context.getString(description)}'")
        action.click()
    }

    fun dragBubbleTo(
        x: Int,
        y: Int,
    ) {
        awaitBubble().drag(Point(x, y), DRAG_SPEED)
    }

    fun dragBubbleToTopEdge() = dragBubbleTo(device.displayWidth / 2, 0)

    fun dragBubbleToBottomEdge() = dragBubbleTo(device.displayWidth / 2, device.displayHeight - 1)

    fun dragBubbleToMiddle() = dragBubbleTo(device.displayWidth / 2, device.displayHeight / 2)

    fun acceptCaptureConsent() {
        val start =
            device.wait(Until.findObject(CONSENT_BUTTON), UI_TIMEOUT_MS)
                ?: error("The screen capture consent dialog did not appear")
        start.click()
    }

    /** Opens the bubble's panel, retrying a tap that landed while the previous panel state was settling. */
    fun expandBubble(
        @StringRes expectedAction: Int,
    ) {
        repeat(EXPAND_ATTEMPTS) {
            if (hasAction(expectedAction, EXPAND_CHECK_MS)) return
            tapBubble()
        }
        check(hasAction(expectedAction)) { "The bubble did not offer '${context.getString(expectedAction)}'" }
    }

    /** Opens the panel, taps Gravar, then accepts the system consent. */
    fun startRecordingFromBubble() {
        expandBubble(R.string.overlay_record_description)
        tapAction(R.string.overlay_record_description)
        acceptCaptureConsent()
    }

    fun awaitState(
        state: RecordingState,
        timeoutMs: Long = RECORDING_TIMEOUT_MS,
    ): Boolean = waitUntil(timeoutMs) { RecordingStateHolder.state.value == state }

    fun isHomeShown(timeoutMs: Long = UI_TIMEOUT_MS): Boolean =
        device.wait(Until.hasObject(By.text(context.getString(R.string.home_start))), timeoutMs)

    /** The dialog that follows a recording; it keeps the bubble away until it is answered. */
    fun saveFromResultDialog() {
        val save =
            device.wait(Until.findObject(By.text(context.getString(R.string.result_dialog_save))), UI_TIMEOUT_MS)
                ?: error("The dialog at the end of the recording did not appear")
        save.click()
    }

    fun hasNotificationTitle(
        @StringRes title: Int,
    ): Boolean {
        device.openNotification()
        val found = device.wait(Until.hasObject(textMatching(title)), UI_TIMEOUT_MS)
        device.pressHome()
        return found
    }

    /** Presses an action of the notification titled [title], expanding it first when the action is hidden. */
    fun tapNotificationAction(
        @StringRes label: Int,
        @StringRes title: Int,
    ) {
        device.openNotification()
        val action =
            device.wait(Until.findObject(textMatching(label)), EXPAND_CHECK_MS)
                ?: expandNotification(title).let { device.wait(Until.findObject(textMatching(label)), UI_TIMEOUT_MS) }
                ?: error(
                    "No notification action labelled '${context.getString(label)}'. " +
                        "Texts in the shade: ${textsInShade()}",
                )
        action.click()
        device.pressHome()
    }

    /** Expands the notification by its chevron, or by pulling its title down when no chevron is found. */
    private fun expandNotification(
        @StringRes title: Int,
    ) {
        val heading = device.wait(Until.findObject(textMatching(title)), UI_TIMEOUT_MS) ?: return
        val row = notificationRowOf(heading)
        val chevron = row.findObject(EXPAND_BUTTON) ?: row.findObject(EXPAND_DESCRIPTION)
        if (chevron != null) chevron.click() else row.swipe(Direction.DOWN, 1f, PULL_SPEED)
    }

    /** The row that holds only this notification; climbing further would reach other notifications' chevrons. */
    private fun notificationRowOf(heading: UiObject2): UiObject2 {
        var node: UiObject2 = heading
        repeat(NOTIFICATION_DEPTH) {
            if (node.resourceName == NOTIFICATION_ROW_ID) return node
            node = node.parent ?: return node
        }
        return node
    }

    private fun textsInShade(): String {
        val nodes = device.findObjects(By.pkg("com.android.systemui"))
        val texts = nodes.mapNotNull { it.text }.distinct().joinToString(" | ")
        val ids = nodes.mapNotNull { it.resourceName }.filter { ID_HINT.containsMatchIn(it) }.distinct()
        return "$texts. Related ids: ${ids.joinToString(", ")}"
    }

    private fun describedBy(
        @StringRes id: Int,
    ): BySelector = By.desc(context.getString(id))

    private fun textMatching(
        @StringRes id: Int,
    ): BySelector = By.text(Pattern.compile(Pattern.quote(context.getString(id)), Pattern.CASE_INSENSITIVE))

    companion object {
        const val UI_TIMEOUT_MS = 8_000L
        const val RECORDING_TIMEOUT_MS = 20_000L
        private const val EXPAND_ATTEMPTS = 3
        private const val EXPAND_CHECK_MS = 1_500L
        private const val NOTIFICATION_DEPTH = 6
        private const val PULL_SPEED = 300
        private const val NOTIFICATION_ROW_ID = "com.android.systemui:id/expandableNotificationRow"
        private val ID_HINT = Regex("expand|action|notification", RegexOption.IGNORE_CASE)
        private val EXPAND_BUTTON: BySelector = By.res(Pattern.compile(".*:id/expand_button"))
        private val EXPAND_DESCRIPTION: BySelector = By.desc(Pattern.compile("(?i).*(expand|expandir).*"))
        private const val DRAG_SPEED = 600
        private val CONSENT_BUTTON: BySelector =
            By.pkg("com.android.systemui")
                .clazz("android.widget.Button")
                .text(
                    Pattern.compile(
                        "(?i)(start( now| recording)?|come[çc]ar( agora)?|iniciar( agora| grava[çc][ãa]o)?)",
                    ),
                )
    }
}

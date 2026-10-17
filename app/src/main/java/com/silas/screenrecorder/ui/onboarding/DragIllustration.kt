package com.silas.screenrecorder.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** The share of the screen height taken by the status bar and by the navigation bar in the drawing. */
private const val BAR_SHARE = 0.12f
private const val BUBBLE_RADIUS_SHARE = 0.11f
private const val DRAG_MILLIS = 2_200
private const val CLOSING_EDGE = 0.1f

/** 0 is the bubble at the top bar, 1 at the bottom bar; it goes back and forth for ever. */
@Composable
internal fun rememberDragProgress(): State<Float> =
    rememberInfiniteTransition(label = "drag").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = DRAG_MILLIS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "dragProgress",
    )

/** The outline of a phone with its status bar and navigation bar marked as the zones that close the bubble. */
internal fun DrawScope.drawPhone(
    outline: Color,
    zone: Color,
) {
    val corner = CornerRadius(size.width * 0.14f)
    val strokeWidth = size.width * 0.03f
    drawRoundRect(
        color = outline,
        size = size,
        cornerRadius = corner,
        style = Stroke(width = strokeWidth),
    )
    val bar = size.height * BAR_SHARE
    val inset = strokeWidth
    drawRoundRect(
        color = zone.copy(alpha = ZONE_ALPHA),
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, bar),
        cornerRadius = CornerRadius(corner.x / 2),
    )
    drawRoundRect(
        color = zone.copy(alpha = ZONE_ALPHA),
        topLeft = Offset(inset, size.height - bar - inset),
        size = Size(size.width - inset * 2, bar),
        cornerRadius = CornerRadius(corner.x / 2),
    )
}

/** The bubble at [progress] between the two bars; it turns the colour of the bars when it reaches either one. */
internal fun DrawScope.drawBubble(
    progress: Float,
    normal: Color,
    closing: Color,
) {
    val radius = size.width * BUBBLE_RADIUS_SHARE * 2
    val top = size.height * BAR_SHARE + radius
    val bottom = size.height * (1f - BAR_SHARE) - radius
    val centre = Offset(size.width / 2, top + (bottom - top) * progress)
    val atEdge = progress < CLOSING_EDGE || progress > 1f - CLOSING_EDGE
    drawCircle(color = if (atEdge) closing else normal, radius = radius, center = centre)
    drawCircle(color = Color.White.copy(alpha = INNER_ALPHA), radius = radius * INNER_RADIUS_SHARE, center = centre)
}

private const val ZONE_ALPHA = 0.3f
private const val INNER_ALPHA = 0.9f
private const val INNER_RADIUS_SHARE = 0.35f

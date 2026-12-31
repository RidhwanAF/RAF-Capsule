package com.raf.capsuleos.presentation.capsule.ui

import android.os.SystemClock
import android.view.View
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import com.raf.capsuleos.domain.model.CapsuleContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tracks a continuous 1:1 expand/collapse scrub drag gesture on the capsule overlay with
 * velocity smoothing, rubber-band over-drag physics, and whisper-light slide haptic callbacks.
 */
internal suspend fun AwaitPointerEventScope.trackExpandCollapseScrub(
    startFraction: Float,
    travelPx: Float,
    engageCoord: Float,
    axisHorizontal: Boolean,
    expandSign: Float,
    initiallyFromExpanded: Boolean,
    rootView: View,
    screenLoc: IntArray,
    coroutineScope: CoroutineScope,
    onProgress: (Float) -> Unit,
    onInteractionPulse: () -> Unit,
    onSlideMove: () -> Unit = {},
    onSlideStop: () -> Unit = {},
    onComplete: (commitExpanded: Boolean, velocityPxPerSec: Float, isFastDirectSwipe: Boolean) -> Unit,
) {
    val scrubStartedAtMs = SystemClock.uptimeMillis()
    var currentFraction = startFraction
    var lastMovedFraction = startFraction
    var lastSampleCoord = engageCoord
    var lastSampleTimeMs = scrubStartedAtMs
    var smoothedV = 0f
    var lastPulseTimeMs = lastSampleTimeMs
    var slideIdleJob: Job? = null

    try {
        do {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull()
            if (change != null) {
                change.consume()
                rootView.getLocationOnScreen(screenLoc)
                val currentCoord = if (axisHorizontal) {
                    screenLoc[0] + change.position.x
                } else {
                    screenLoc[1] + change.position.y
                }
                val effectiveDelta = (currentCoord - engageCoord) * expandSign
                val raw = startFraction + effectiveDelta / travelPx
                currentFraction = applyScrubRubberBand(raw)
                if (abs(currentFraction - lastMovedFraction) > 0.004f) {
                    lastMovedFraction = currentFraction
                    onSlideMove()
                    slideIdleJob?.cancel()
                    slideIdleJob = coroutineScope.launch {
                        delay(85.milliseconds)
                        onSlideStop()
                    }
                }
                onProgress(currentFraction)

                val dtMs = change.uptimeMillis - lastSampleTimeMs
                if (dtMs in 4L..120L) {
                    val instantV = ((currentCoord - lastSampleCoord) * expandSign) / (dtMs / 1000f)
                    smoothedV = if (smoothedV == 0f) instantV else smoothedV * 0.55f + instantV * 0.45f
                    lastSampleCoord = currentCoord
                    lastSampleTimeMs = change.uptimeMillis
                } else if (dtMs > 120L) {
                    smoothedV = 0f
                    lastSampleCoord = currentCoord
                    lastSampleTimeMs = change.uptimeMillis
                }

                if (change.uptimeMillis - lastPulseTimeMs >= 350L) {
                    lastPulseTimeMs = change.uptimeMillis
                    onInteractionPulse()
                }
            }
        } while (event.changes.any { it.pressed })
    } finally {
        slideIdleJob?.cancel()
        onSlideStop()
    }

    val gestureDurationMs = SystemClock.uptimeMillis() - scrubStartedAtMs
    val isFastDirectSwipe = (abs(smoothedV) >= 560f && gestureDurationMs <= 340L) ||
        (gestureDurationMs <= 180L && abs(smoothedV) >= 340f)
    val commitExpanded = if (initiallyFromExpanded) {
        (currentFraction >= 0.75f && smoothedV > -600f) || smoothedV > 380f
    } else {
        (currentFraction >= 0.25f && smoothedV >= -350f) || smoothedV > 620f
    }
    onComplete(commitExpanded, smoothedV, isFastDirectSwipe)
}

/** Applies progressive rubber-band damping beyond `[0f, 1f]` scrub boundaries. */
internal fun applyScrubRubberBand(raw: Float): Float = when {
    raw > 1f -> {
        val over = raw - 1f
        1f + (over / (1f + over * 3.2f)) * 0.14f
    }
    raw < 0f -> {
        val under = -raw
        -(under / (1f + under * 4f)) * 0.04f
    }
    else -> raw
}

/** Returns true when [content] belongs to the separated status satellite bubble. */
internal fun isSatelliteCardContent(content: CapsuleContent): Boolean = when (content) {
    is CapsuleContent.Torch,
    is CapsuleContent.Hotspot,
    is CapsuleContent.LiveActivity,
    is CapsuleContent.SystemStatus,
    -> true
    else -> false
}

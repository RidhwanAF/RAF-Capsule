package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.presentation.capsule.ui.CapsuleBeatEnvelopeState
import com.raf.capsuleos.presentation.common.LocalCapsuleSliderTouchCount
import com.raf.capsuleos.presentation.common.rememberCapsuleHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pixel-style squiggly media progress seekbar whose sinusoidal amplitude flattens smoothly when
 * paused, breathes gently on calm tracks, and swells organically on live beat pulses. Uses
 * [LocalCapsuleSliderTouchCount] so parent swipe/dismiss gestures always yield while scrubbing.
 *
 * @param modifier Applied to the seekbar canvas container.
 * @param value Normalized playback progress (`0f..1f`).
 * @param isPlaying True when active playback drives the wavy track animation.
 * @param activeColor Color of the played wavy segment and vertical pill thumb.
 * @param inactiveColor Color of the unplayed flat track segment.
 * @param beatEnvelope Unified zero-recomposition frame clock and audio envelope.
 * @param enabled Whether touch scrubbing is enabled.
 * @param onValueChange Fired continuously as the user drags or taps the seekbar.
 * @param onValueChangeFinished Fired once the drag finishes.
 * @param onInteraction Keeps expanded cards open while interacting.
 */
@Composable
fun WavyMediaSlider(
    modifier: Modifier = Modifier,
    value: Float,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    beatEnvelope: CapsuleBeatEnvelopeState,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onInteraction: () -> Unit = {},
) {
    val capsuleHaptics = rememberCapsuleHaptics()
    val localHaptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val activeSliderTouchCount = LocalCapsuleSliderTouchCount.current

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestOnInteraction by rememberUpdatedState(onInteraction)

    val playAmpFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "wavySeekbarPlayAmp",
    )

    var lastMovedValue by remember { mutableFloatStateOf(value) }
    var boundaryEdge by remember { mutableIntStateOf(0) }
    var lastBucket by remember { mutableIntStateOf((value.coerceIn(0f, 1f) * 28).roundToInt()) }
    var slideIdleJob by remember { mutableStateOf<Job?>(null) }
    var isTouched by remember { mutableStateOf(false) }

    DisposableEffect(capsuleHaptics, activeSliderTouchCount) {
        onDispose {
            slideIdleJob?.cancel()
            capsuleHaptics.stopSmoothSlideWave()
            if (isTouched) {
                isTouched = false
                activeSliderTouchCount?.let { counter ->
                    counter.intValue = (counter.intValue - 1).coerceAtLeast(0)
                }
            }
        }
    }

    val thumbGrow by animateFloatAsState(
        targetValue = if (isTouched) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "wavySeekbarThumbGrow",
    )

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(enabled, activeSliderTouchCount) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isTouched = true
                    localHaptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    activeSliderTouchCount?.let { it.intValue += 1 }
                    try {
                        down.consume()
                        latestOnInteraction()
                        val updateFromX: (Float) -> Unit = { x ->
                            val padPx = 8.dp.toPx()
                            val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)
                            val next = ((x - padPx) / usableW).coerceIn(0f, 1f)
                            if (abs(next - lastMovedValue) > 0.002f) {
                                lastMovedValue = next
                                val newEdge = when {
                                    next <= 0.005f -> -1
                                    next >= 0.995f -> 1
                                    else -> 0
                                }
                                if (newEdge != 0 && newEdge != boundaryEdge) {
                                    boundaryEdge = newEdge
                                    slideIdleJob?.cancel()
                                    capsuleHaptics.slideBoundaryThud()
                                } else {
                                    boundaryEdge = newEdge
                                    if (capsuleHaptics.supportsAmplitudeWave) {
                                        capsuleHaptics.onSmoothSlideMove()
                                        slideIdleJob?.cancel()
                                        slideIdleJob = coroutineScope.launch {
                                            delay(85.milliseconds)
                                            capsuleHaptics.stopSmoothSlideWave()
                                        }
                                    } else {
                                        val bucket = (next * 28).roundToInt()
                                        if (bucket != lastBucket) {
                                            lastBucket = bucket
                                            localHaptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                        }
                                    }
                                }
                            }
                            latestOnValueChange(next)
                        }
                        updateFromX(down.position.x)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            if (change != null && change.pressed) {
                                change.consume()
                                latestOnInteraction()
                                updateFromX(change.position.x)
                            }
                        } while (event.changes.any { it.pressed })
                        slideIdleJob?.cancel()
                        capsuleHaptics.stopSmoothSlideWave()
                        localHaptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                        latestOnFinished()
                    } finally {
                        if (isTouched) {
                            isTouched = false
                            activeSliderTouchCount?.let { counter ->
                                counter.intValue = (counter.intValue - 1).coerceAtLeast(0)
                            }
                        }
                    }
                }
            },
    ) {
        val padPx = 8.dp.toPx()
        val centerY = size.height * 0.5f
        val startX = padPx
        val endX = (size.width - padPx).coerceAtLeast(startX + 1f)
        val clampedValue = value.coerceIn(0f, 1f)
        val thumbX = startX + (endX - startX) * clampedValue
        val trackStrokePx = 4.8.dp.toPx()

        // Flat unplayed track
        if (thumbX < endX - 2.dp.toPx()) {
            drawLine(
                color = inactiveColor,
                start = Offset(thumbX + 6.dp.toPx(), centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackStrokePx,
                cap = StrokeCap.Round,
            )
        }

        // Active Pixel squiggly wave driven by moodFlowTime and subtle beatPulse swell
        val activeLen = (thumbX - startX).coerceAtLeast(0f)
        if (activeLen > 1f) {
            val live = beatEnvelope.isAudioLive && isPlaying
            val baseAmpDp = 2.75f + (if (live) beatEnvelope.beatPulse * 0.85f + beatEnvelope.bass * 0.45f else 0f)
            val ampPx = (baseAmpDp * playAmpFactor).dp.toPx()
            val phase = beatEnvelope.moodFlowTime * 3.8f
            val wavelengthPx = 26.dp.toPx()
            val stepPx = 1.75.dp.toPx()

            wavePath.rewind()
            var x = startX
            var first = true
            while (x <= thumbX) {
                val distFromEnd = thumbX - x
                val endTaper = (distFromEnd / 12.dp.toPx()).coerceIn(0f, 1f)
                val y = centerY + sin(((x - startX) / wavelengthPx) * 6.2831853f - phase) * ampPx * endTaper
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += stepPx
            }
            if (!first) {
                wavePath.lineTo(thumbX, centerY)
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = trackStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // Tactile vertical pill thumb that grows smoothly while scrubbed
        val thumbW = (5.5f + 1.3f * thumbGrow).dp.toPx()
        val thumbH = (22f + 4f * thumbGrow).dp.toPx()
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(thumbX - thumbW * 0.5f, centerY - thumbH * 0.5f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW * 0.5f, thumbW * 0.5f),
        )
    }
}

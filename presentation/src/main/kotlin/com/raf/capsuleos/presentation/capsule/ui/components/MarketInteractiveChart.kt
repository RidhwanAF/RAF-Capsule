package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.LocalCapsuleSliderTouchCount
import kotlin.math.abs
import kotlin.math.roundToInt

/** Active interactive inspection state emitted by [MarketInteractiveChart]. */
internal sealed interface MarketChartInspection {
    data object None : MarketChartInspection
    data class SinglePoint(val point: MarketKlinePoint, val index: Int) : MarketChartInspection
    data class RulerRange(val start: MarketKlinePoint, val end: MarketKlinePoint) : MarketChartInspection
}

/**
 * Smoothly animated Binance price line chart with:
 * - Animated cubic Bézier curve morphing on symbol switch or new tick arrival.
 * - Pulsing live endpoint dot.
 * - **1-finger tap & hold / drag**: snapped crosshair + haptic ticks.
 * - **2-finger ruler**: dual-pin shaded range showing `Δ Price`, `Δ %`, and `Δ Time` with haptics.
 * - Full [LocalCapsuleSliderTouchCount] protection so parent capsule collapse/swipe gestures yield.
 */
@Composable
internal fun MarketInteractiveChart(
    modifier: Modifier = Modifier,
    symbolKey: String,
    points: List<MarketKlinePoint>,
    lineColor: Color,
    gainColor: Color,
    lossColor: Color,
    isLoading: Boolean,
    onInspectionChanged: (MarketChartInspection) -> Unit,
    onUserInteraction: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val activeSliderTouchCount = LocalCapsuleSliderTouchCount.current
    val latestPoints by rememberUpdatedState(points)
    val latestOnInspection by rememberUpdatedState(onInspectionChanged)
    val latestOnInteraction by rememberUpdatedState(onUserInteraction)

    val revealProgress = remember { Animatable(1f) }
    LaunchedEffect(symbolKey, points.isNotEmpty()) {
        if (points.isNotEmpty()) {
            revealProgress.snapTo(0.08f)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
    }

    var inspectionMode by remember(symbolKey) { mutableIntStateOf(0) } // 0=none, 1=single, 2=ruler
    var scrubIndexA by remember(symbolKey) { mutableIntStateOf(-1) }
    var scrubIndexB by remember(symbolKey) { mutableIntStateOf(-1) }
    var previousValues by remember { mutableStateOf<List<Double>>(emptyList()) }
    val morphAnim = remember { Animatable(1f) }
    val currentCloses = remember(points) { points.map { it.close } }
    LaunchedEffect(symbolKey, currentCloses) {
        if (currentCloses.isNotEmpty()) {
            if (previousValues.size == currentCloses.size) {
                morphAnim.snapTo(0f)
                morphAnim.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            }
            previousValues = currentCloses
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "marketLivePulse")
    val liveDotPulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "marketLiveDotPulse",
    )

    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        if (isLoading && points.isEmpty()) {
            CircularProgressIndicator(
                color = lineColor,
                strokeWidth = 2.dp,
            )
        } else if (points.size < 2) {
            Text(
                text = stringResource(R.string.msg_market_chart_waiting),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(symbolKey) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            activeSliderTouchCount?.let { it.intValue += 1 }
                            latestOnInteraction()
                            down.consume()

                            var lastReportedMode = 0
                            var lastIdxA = -1
                            var lastIdxB = -1
                            var lastPulseMs = 0L

                            fun indexForX(x: Float, count: Int): Int {
                                if (count <= 1 || size.width <= 0) return 0
                                val pad = 8f
                                val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                                val frac = ((x - pad) / usable).coerceIn(0f, 1f)
                                return (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
                            }

                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    val pts = latestPoints
                                    if (pressed.isNotEmpty() && pts.size >= 2) {
                                        pressed.forEach { it.consume() }
                                        val nowMs = pressed.first().uptimeMillis
                                        if (nowMs - lastPulseMs > 280L) {
                                            lastPulseMs = nowMs
                                            latestOnInteraction()
                                        }
                                        if (pressed.size >= 2) {
                                            val x1 = pressed[0].position.x
                                            val x2 = pressed[1].position.x
                                            val idxA = indexForX(minOf(x1, x2), pts.size)
                                            val idxB = indexForX(maxOf(x1, x2), pts.size)
                                            if (lastReportedMode != 2) {
                                                lastReportedMode = 2
                                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            } else if (idxA != lastIdxA || idxB != lastIdxB) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            lastIdxA = idxA
                                            lastIdxB = idxB
                                            inspectionMode = 2
                                            scrubIndexA = idxA
                                            scrubIndexB = idxB
                                            latestOnInspection(
                                                MarketChartInspection.RulerRange(pts[idxA], pts[idxB]),
                                            )
                                        } else {
                                            val idx = indexForX(pressed[0].position.x, pts.size)
                                            if (lastReportedMode != 1) {
                                                lastReportedMode = 1
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            } else if (idx != lastIdxA) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            lastIdxA = idx
                                            lastIdxB = -1
                                            inspectionMode = 1
                                            scrubIndexA = idx
                                            scrubIndexB = -1
                                            latestOnInspection(
                                                MarketChartInspection.SinglePoint(pts[idx], idx),
                                            )
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                inspectionMode = 0
                                scrubIndexA = -1
                                scrubIndexB = -1
                                latestOnInspection(MarketChartInspection.None)
                                activeSliderTouchCount?.let {
                                    it.intValue = (it.intValue - 1).coerceAtLeast(0)
                                }
                            }
                        }
                    },
            ) {
                val padX = 8f
                val padTop = 10f
                val padBottom = 10f
                val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                val morphT = morphAnim.value
                val interpolated = points.mapIndexed { idx, pt ->
                    val prev = previousValues.getOrNull(idx)
                    if (prev != null && previousValues.size == points.size && morphT < 1f) {
                        prev + (pt.close - prev) * morphT
                    } else {
                        pt.close
                    }
                }
                val minVal = interpolated.minOrNull() ?: 0.0
                val maxVal = interpolated.maxOrNull() ?: 1.0
                val span = (maxVal - minVal).takeIf { it > 1e-12 } ?: (abs(maxVal) * 0.01).coerceAtLeast(1e-6)

                fun pointOffset(index: Int): Offset {
                    val x = padX + (index.toFloat() / (interpolated.size - 1).coerceAtLeast(1)) * chartW
                    val normY = ((interpolated[index] - minVal) / span).toFloat().coerceIn(0f, 1f)
                    val y = padTop + (1f - normY) * chartH
                    return Offset(x, y)
                }

                // Subtle horizontal reference grid
                val dashGrid = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                for (i in 0..2) {
                    val y = padTop + (chartH / 2f) * i
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 1f,
                        pathEffect = dashGrid,
                    )
                }

                val coords = List(interpolated.size, ::pointOffset)
                val visibleCount = (coords.size * revealProgress.value).roundToInt().coerceIn(2, coords.size)
                val linePath = Path().apply {
                    moveTo(coords[0].x, coords[0].y)
                    for (i in 1 until visibleCount) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val cx = (prev.x + curr.x) * 0.5f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    val last = coords[visibleCount - 1]
                    lineTo(last.x, padTop + chartH)
                    lineTo(coords[0].x, padTop + chartH)
                    close()
                }

                // Two-finger shaded ruler range
                if (inspectionMode == 2 && scrubIndexA in coords.indices && scrubIndexB in coords.indices) {
                    val pA = coords[scrubIndexA]
                    val pB = coords[scrubIndexB]
                    val isUp = interpolated[scrubIndexB] >= interpolated[scrubIndexA]
                    val rulerColor = if (isUp) gainColor else lossColor
                    drawRect(
                        color = rulerColor.copy(alpha = 0.16f),
                        topLeft = Offset(minOf(pA.x, pB.x), padTop),
                        size = androidx.compose.ui.geometry.Size(
                            width = (abs(pB.x - pA.x)).coerceAtLeast(2f),
                            height = chartH,
                        ),
                    )
                    drawLine(
                        color = rulerColor.copy(alpha = 0.85f),
                        start = Offset(pA.x, padTop),
                        end = Offset(pA.x, padTop + chartH),
                        strokeWidth = 1.6f,
                    )
                    drawLine(
                        color = rulerColor.copy(alpha = 0.85f),
                        start = Offset(pB.x, padTop),
                        end = Offset(pB.x, padTop + chartH),
                        strokeWidth = 1.6f,
                    )
                    drawLine(
                        color = rulerColor,
                        start = pA,
                        end = pB,
                        strokeWidth = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    )
                    drawCircle(color = rulerColor, radius = 6.dp.toPx(), center = pA)
                    drawCircle(color = Color.Black, radius = 2.5.dp.toPx(), center = pA)
                    drawCircle(color = rulerColor, radius = 6.dp.toPx(), center = pB)
                    drawCircle(color = Color.Black, radius = 2.5.dp.toPx(), center = pB)
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f)),
                        startY = padTop,
                        endY = padTop + chartH,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Live endpoint beacon when not actively inspecting
                if (inspectionMode == 0) {
                    val tail = coords[visibleCount - 1]
                    val haloRadius = (4.5f + liveDotPulse * 8f).dp.toPx()
                    drawCircle(
                        color = lineColor.copy(alpha = (1f - liveDotPulse) * 0.42f),
                        radius = haloRadius,
                        center = tail,
                    )
                    drawCircle(color = lineColor, radius = 4.dp.toPx(), center = tail)
                    drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = tail)
                } else if (inspectionMode == 1 && scrubIndexA in coords.indices) {
                    val focus = coords[scrubIndexA]
                    drawLine(
                        color = crosshairColor,
                        start = Offset(focus.x, padTop),
                        end = Offset(focus.x, padTop + chartH),
                        strokeWidth = 1.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                    )
                    drawCircle(
                        color = lineColor.copy(alpha = 0.28f),
                        radius = 10.dp.toPx(),
                        center = focus,
                    )
                    drawCircle(color = lineColor, radius = 4.8.dp.toPx(), center = focus)
                    drawCircle(color = Color.White, radius = 2.dp.toPx(), center = focus)
                }
            }
        }
    }
}

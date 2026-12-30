package com.raf.capsuleos.presentation.capsule.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleUiState
import com.raf.capsuleos.domain.model.LandscapeCameraSide
import com.raf.capsuleos.presentation.capsule.ui.components.LeftSatelliteBubbleIcon
import com.raf.capsuleos.presentation.shader.LiquidMetaballShader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

/**
 * Renders the AGSL polynomial smooth-minimum (`smin`) liquid mercury bridge and satellite droplet
 * body connecting the main capsule and separated status bubble in Portrait or Landscape.
 */
@Composable
internal fun CapsuleSatelliteMetaballCanvas(
    modifier: Modifier = Modifier,
    uiState: CapsuleUiState,
    activeSatellite: CapsuleContent.LeftSatelliteItem,
    isSatVertical: Boolean,
    satOnTop: Boolean,
    satOnLeft: Boolean,
    satDimDp: Float,
    liveSatLeadDp: Float,
    sepFrac: Float,
    outerPadDp: Float,
    mainBoxWidthDp: Float,
    mainBoxHeightDp: Float,
    clampedReactionTxPx: Float,
    jiggleOffsetDpProvider: () -> Float,
    satGlowProvider: () -> Float,
    beatEnvelope: CapsuleBeatEnvelopeState,
    primaryColor: Color,
    tertiaryColor: Color,
) {
    val metaballShader = remember { LiquidMetaballShader.create() }
    val density = LocalDensity.current.density

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val metaballBrush = ShaderBrush(metaballShader)
                onDrawBehind {
                    val radiusPx = (satDimDp * 0.5f) * density
                    val leadPx = liveSatLeadDp * density
                    val outerPadPx = outerPadDp * density
                    val jigglePx = jiggleOffsetDpProvider() * density

                    val satCx: Float
                    val satCy: Float
                    val mainCx: Float
                    val mainCy: Float
                    val mainHalfW: Float
                    val mainHalfH: Float
                    if (isSatVertical) {
                        satCx = size.width * 0.5f
                        satCy = if (satOnTop) outerPadPx + radiusPx + jigglePx else size.height - outerPadPx - radiusPx + jigglePx
                        mainHalfW = (mainBoxWidthDp * density) * 0.5f
                        mainHalfH = (mainBoxHeightDp * density) * 0.5f
                        mainCx = size.width * 0.5f
                        mainCy = if (satOnTop) leadPx + mainHalfH else (size.height - leadPx - mainHalfH).coerceAtLeast(mainHalfH)
                    } else {
                        satCx = if (satOnLeft) outerPadPx + radiusPx + jigglePx else size.width - outerPadPx - radiusPx + jigglePx
                        satCy = radiusPx
                        mainHalfW = (mainBoxWidthDp * density) * 0.5f
                        mainHalfH = (mainBoxHeightDp * density) * 0.5f
                        mainCx = if (satOnLeft) {
                            leadPx + mainHalfW + clampedReactionTxPx
                        } else {
                            (mainBoxWidthDp * density - mainHalfW + clampedReactionTxPx).coerceAtLeast(mainHalfW)
                        }
                        mainCy = radiusPx
                    }

                    // Polynomial smooth-min neck peaks mid-separation and pinches cleanly into mercury droplets
                    val bridgeEnvelope = (1f - abs(sepFrac - 0.36f) / 0.64f).coerceIn(0f, 1f)
                    val blendK = if (sepFrac in 0.02f..0.88f) radiusPx * 0.72f * bridgeEnvelope else 0f

                    LiquidMetaballShader.updateUniforms(
                        shader = metaballShader,
                        widthPx = size.width,
                        heightPx = size.height,
                        satCenterX = satCx,
                        satCenterY = satCy,
                        satRadiusPx = radiusPx,
                        mainCenterX = mainCx,
                        mainCenterY = mainCy,
                        mainHalfWidthPx = mainHalfW,
                        mainHalfHeightPx = mainHalfH,
                        mainCornerPx = minOf(mainHalfW, mainHalfH),
                        blendKPx = blendK,
                    )
                    drawRect(brush = metaballBrush)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radiusPx = (satDimDp * 0.5f) * density
            val outerPadPx = outerPadDp * density
            val jigglePx = jiggleOffsetDpProvider() * density
            val satCx = if (isSatVertical) {
                size.width * 0.5f
            } else if (satOnLeft) {
                outerPadPx + radiusPx + jigglePx
            } else {
                size.width - outerPadPx - radiusPx + jigglePx
            }
            val satCy = if (!isSatVertical) {
                radiusPx
            } else if (satOnTop) {
                outerPadPx + radiusPx + jigglePx
            } else {
                size.height - outerPadPx - radiusPx + jigglePx
            }

            val satGlow = satGlowProvider()
            if (satGlow > 0.01f) {
                val glowAngle = (beatEnvelope.shaderTime * 190f) % 360f
                withTransform({ rotate(degrees = glowAngle, pivot = Offset(satCx, satCy)) }) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.0f to primaryColor.copy(alpha = 0.95f * satGlow),
                            0.35f to tertiaryColor.copy(alpha = 0.88f * satGlow),
                            0.70f to Color.White.copy(alpha = 0.92f * satGlow),
                            1.0f to primaryColor.copy(alpha = 0.95f * satGlow),
                            center = Offset(satCx, satCy),
                        ),
                        radius = (radiusPx - 1.1f * density).coerceAtLeast(4f),
                        center = Offset(satCx, satCy),
                        style = Stroke(width = 2.2f * density),
                    )
                }
            }

            val dotFade = ((sepFrac - 0.55f) / 0.45f).coerceIn(0f, 1f)
            if (dotFade > 0.02f && activeSatellite.totalCount > 1) {
                val totalDots = activeSatellite.totalCount
                val activeDotIdx = activeSatellite.activeIndex.coerceIn(0, totalDots - 1)
                val stepDeg = if (totalDots <= 4) 22f else (240f / totalDots).coerceIn(18f, 42f)
                val centerDeg = if (isSatVertical) {
                    if (uiState.cutout.landscapeCameraSide == LandscapeCameraSide.RIGHT) 180f else 0f
                } else {
                    90f
                }
                val startDeg = centerDeg - stepDeg * (totalDots - 1) * 0.5f
                val dotOrbitRadiusPx = (radiusPx - 1.55f * density).coerceAtLeast(4f)
                (0 until totalDots).forEach { i ->
                    val angleRad = (startDeg + i * stepDeg) * (PI / 180.0)
                    val dotX = satCx + (cos(angleRad) * dotOrbitRadiusPx).toFloat()
                    val dotY = satCy + (sin(angleRad) * dotOrbitRadiusPx).toFloat()
                    val isCurrentDot = i == activeDotIdx
                    val dotR = (if (isCurrentDot) 1.45f else 1.05f) * density
                    val haloR = (if (isCurrentDot) 2.15f else 1.65f) * density
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.86f * dotFade),
                        radius = haloR,
                        center = Offset(dotX, dotY),
                    )
                    drawCircle(
                        color = if (isCurrentDot) {
                            primaryColor.copy(alpha = dotFade)
                        } else {
                            Color.White.copy(alpha = 0.46f * dotFade)
                        },
                        radius = dotR,
                        center = Offset(dotX, dotY),
                    )
                }
            }
        }
    }
}

/**
 * Interactive satellite droplet touch target with swipe cycling and merge-then-expand handling.
 */
@Composable
internal fun BoxScope.CapsuleSatelliteTouchTarget(
    modifier: Modifier = Modifier,
    uiState: CapsuleUiState,
    activeSatellite: CapsuleContent.LeftSatelliteItem,
    isSatVertical: Boolean,
    satOnTop: Boolean,
    satOnLeft: Boolean,
    satDimDp: Float,
    circleDp: Float,
    outerPadDp: Float,
    sepFrac: Float,
    jiggleOffsetDpProvider: () -> Float,
    interactionsEnabledProvider: () -> Boolean,
    isMergingProvider: () -> Boolean,
    primaryColor: Color,
    coroutineScope: CoroutineScope,
    onCycleSatellite: (Int) -> Unit,
    onTriggerExpand: () -> Unit,
) {
    val composeHaptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val latestUiState by rememberUpdatedState(uiState)
    val latestCycleSatellite by rememberUpdatedState(onCycleSatellite)
    val latestTriggerExpand by rememberUpdatedState(onTriggerExpand)
    val iconProgress = ((sepFrac - 0.25f) / 0.75f).coerceIn(0f, 1f)
    val satInteractAlign = when {
        isSatVertical && satOnTop -> Alignment.TopCenter
        isSatVertical -> Alignment.BottomCenter
        satOnLeft -> Alignment.TopStart
        else -> Alignment.TopEnd
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .align(satInteractAlign)
            .padding(
                start = if (!isSatVertical && satOnLeft) outerPadDp.dp else 0.dp,
                end = if (!isSatVertical && !satOnLeft) outerPadDp.dp else 0.dp,
                top = if (isSatVertical && satOnTop) outerPadDp.dp else 0.dp,
                bottom = if (isSatVertical && !satOnTop) outerPadDp.dp else 0.dp,
            )
            .offset {
                val px = (jiggleOffsetDpProvider() * density).roundToInt()
                if (isSatVertical) IntOffset(0, px) else IntOffset(px, 0)
            }
            .size(
                width = if (isSatVertical) satDimDp.dp else circleDp.dp,
                height = if (isSatVertical) circleDp.dp else satDimDp.dp,
            )
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!interactionsEnabledProvider() || latestUiState.isQsRingOnlyActive) return@awaitEachGesture
                    down.consume()
                    val isVerticalSwipe = latestUiState.isLandscape
                    var swiped = false
                    var holdTriggered = false
                    var totalDx = 0f
                    var totalDy = 0f
                    val holdJob = coroutineScope.launch {
                        delay(320.milliseconds)
                        if (!swiped && !isMergingProvider() && hypot(totalDx, totalDy) < 22f) {
                            holdTriggered = true
                            composeHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            latestTriggerExpand()
                        }
                    }
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull()
                        if (change != null) {
                            if (holdTriggered) {
                                change.consume()
                                continue
                            }
                            totalDx = change.position.x - down.position.x
                            totalDy = change.position.y - down.position.y
                            val primaryAxis = if (isVerticalSwipe) totalDy else totalDx
                            val crossAxis = if (isVerticalSwipe) totalDx else totalDy
                            if (!swiped && abs(primaryAxis) > 26f && abs(primaryAxis) > abs(crossAxis) * 1.15f) {
                                swiped = true
                                holdJob.cancel()
                                change.consume()
                                composeHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                latestCycleSatellite(if (primaryAxis < 0f) 1 else -1)
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    holdJob.cancel()

                    if (!swiped && !holdTriggered && !isMergingProvider() && hypot(totalDx, totalDy) < 22f) {
                        composeHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        latestTriggerExpand()
                    }
                }
            },
    ) {
        if (iconProgress > 0.02f) {
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = iconProgress
                    val sc = 0.45f + 0.55f * iconProgress
                    scaleX = sc
                    scaleY = sc
                },
            ) {
                LeftSatelliteBubbleIcon(
                    satellite = activeSatellite,
                    primaryColor = primaryColor,
                    swipeSeq = uiState.satelliteSwipeSeq,
                    swipeDirection = uiState.satelliteSwipeDirection,
                )
            }
        }
    }
}

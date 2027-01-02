package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Battery2Bar
import androidx.compose.material.icons.rounded.Battery4Bar
import androidx.compose.material.icons.rounded.Battery6Bar
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WifiTethering
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.AudioBeatState
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CutoutGeometry
import com.raf.capsuleos.domain.model.HorizontalMediaGlowStyle
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.domain.model.SatelliteSource
import com.raf.capsuleos.domain.model.SystemStatusKind
import com.raf.capsuleos.domain.model.UnlockMethod
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.capsule.ui.CapsuleBeatEnvelopeState
import com.raf.capsuleos.presentation.capsule.ui.rememberCapsuleBeatEnvelope
import com.raf.capsuleos.presentation.common.customViewIconVector
import com.raf.capsuleos.presentation.common.rememberCachedImageBitmap
import com.raf.capsuleos.presentation.shader.AlbumGlowRingShader
import com.raf.capsuleos.presentation.shader.NeuralBorderShader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal const val PILL_SLOT_DP = 52f
private const val MAX_RIGHT_WING_DP = PILL_SLOT_DP * 2f
private const val MIN_RIGHT_WING_DP = 42f
private const val CORNER_ICON_WING_DP = 36f

/**
 * Anchor-aware State 2 horizontal pill geometry locking the physical camera hole inside
 * [cutoutGapDp] across Left, Center, or Right camera placements.
 */
internal data class SidePillGeometry(
    val anchorPosition: CameraAnchorPosition,
    val leftWingDp: Float,
    val cutoutGapDp: Float,
    val rightWingDp: Float,
    val circleDiameterDp: Float,
    val isWideRight: Boolean,
) {
    val totalWidthDp: Float
        get() = leftWingDp + cutoutGapDp + rightWingDp

    val cutoutOffsetXDp: Float
        get() = when (anchorPosition) {
            CameraAnchorPosition.CENTER -> (rightWingDp - leftWingDp) * 0.5f
            CameraAnchorPosition.LEFT -> (totalWidthDp - circleDiameterDp) * 0.5f
            CameraAnchorPosition.RIGHT -> -(totalWidthDp - circleDiameterDp) * 0.5f
        }
}

/** Computes consistent 1-icon pill dimensions with right-wing content-wrapped width capped at [MAX_RIGHT_WING_DP]. */
internal fun computeSidePillGeometry(
    content: CapsuleContent,
    cutout: CutoutGeometry,
    anchorPosition: CameraAnchorPosition = CameraAnchorPosition.CENTER,
    circleDiameterDp: Float = cutout.holeWidthDp + 12f,
    isLandscape: Boolean = false,
    isMinimalIconOnly: Boolean = false,
): SidePillGeometry {
    val effectiveAnchor = if (isLandscape) CameraAnchorPosition.CENTER else anchorPosition
    if (isMinimalIconOnly) {
        return SidePillGeometry(
            anchorPosition = effectiveAnchor,
            leftWingDp = 38f,
            cutoutGapDp = circleDiameterDp,
            rightWingDp = 0f,
            circleDiameterDp = circleDiameterDp,
            isWideRight = false,
        )
    }
    val estimatedRightDp = estimateWrappedRightWingDp(content)
    val cutoutGap = when {
        isLandscape -> 10f
        effectiveAnchor == CameraAnchorPosition.CENTER -> cutout.holeWidthDp + 8f
        else -> circleDiameterDp
    }
    val rawIconWing = estimateWrappedLeftWingDp(content, effectiveAnchor)
    val maxTotal = (cutout.screenWidthDp - 24f).coerceAtLeast(160f)
    val availableWings = (maxTotal - cutoutGap).coerceAtLeast(PILL_SLOT_DP * 1.5f)
    val scale = (availableWings / (rawIconWing + estimatedRightDp)).coerceAtMost(1f)
    val scaledIcon = rawIconWing * scale
    val scaledInfo = estimatedRightDp * scale
    return SidePillGeometry(
        anchorPosition = effectiveAnchor,
        leftWingDp = scaledIcon,
        cutoutGapDp = cutoutGap,
        rightWingDp = scaledInfo,
        circleDiameterDp = circleDiameterDp,
        isWideRight = scaledInfo > PILL_SLOT_DP + 6f,
    )
}

private fun estimateWrappedLeftWingDp(
    content: CapsuleContent,
    anchorPosition: CameraAnchorPosition,
): Float {
    val defaultWing = if (anchorPosition == CameraAnchorPosition.CENTER) PILL_SLOT_DP else CORNER_ICON_WING_DP
    if (content !is CapsuleContent.MarketTicker) return defaultWing
    val shortLabel = BinancePopularSymbols.displayShortLabel(content.activeSymbol).take(6)
    val horizontalPaddingDp = if (anchorPosition == CameraAnchorPosition.CENTER) 20f else 8f
    return (16f + shortLabel.length * 6.8f + horizontalPaddingDp).coerceIn(54f, 86f)
}

private fun estimateWrappedRightWingDp(content: CapsuleContent): Float {
    val paddingHorizontalDp = 24f
    val charWidthDp = 7.4f
    return when (content) {
        is CapsuleContent.Media -> 46f
        is CapsuleContent.Charging -> "${content.batteryPercent}%".length * charWidthDp + paddingHorizontalDp
        is CapsuleContent.BatteryPeek -> "${content.batteryPercent}%".length * charWidthDp + paddingHorizontalDp
        is CapsuleContent.Torch -> "${content.brightnessPercent}%".length * charWidthDp + paddingHorizontalDp
        is CapsuleContent.Volume -> "100%".length * charWidthDp + paddingHorizontalDp
        is CapsuleContent.NotificationAlert -> {
            val label = content.title.ifBlank { content.appName }
            label.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.NotificationSummary -> {
            val approxLabel = if (content.count == 1) "1 notification" else "${content.count} notifications"
            approxLabel.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.CallAlert -> {
            content.callerName.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.BluetoothDevice -> {
            val text = content.batteryPercent?.let { "$it%" } ?: content.name
            text.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.Hotspot -> {
            val text = if (content.isEnabled) "Hotspot" else "Off"
            text.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.SystemStatus -> {
            val len = content.detailLabel.ifBlank { content.kind.name }.length.coerceIn(4, 10)
            len * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.LiveActivity -> {
            content.statusText.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.Alarm -> {
            val len = if (content.isSet) content.formattedTime.length else 8
            len * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.Unlock -> {
            val len = when (content.unlockMethod) {
                UnlockMethod.FINGERPRINT -> 11
                UnlockMethod.FACE -> 7
                UnlockMethod.GENERIC -> 8
            }
            len * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.MarketTicker -> {
            val priceText = content.snapshots[content.activeSymbol]
                ?.let { MarketPriceFormatter.formatCompactPrice(it.lastPrice) }
                ?: "—"
            return (priceText.length * 7.2f + 22f).coerceIn(44f, 82f)
        }
        is CapsuleContent.AppShortcuts -> {
            val count = content.totalAppCount
            val len = if (count == 0) "Apps".length else "Apps ($count)".length
            len * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.CustomView -> {
            val label = content.pillText.ifBlank { "Custom" }
            label.length * charWidthDp + paddingHorizontalDp
        }
        is CapsuleContent.AppUpdateAvailable -> "Update".length * charWidthDp + paddingHorizontalDp
        is CapsuleContent.NowBrief, CapsuleContent.Idle -> MIN_RIGHT_WING_DP
    }.coerceIn(MIN_RIGHT_WING_DP, MAX_RIGHT_WING_DP)
}

/**
 * State 2 single-icon horizontal camera pill supporting directional horizontal swipe switching.
 * Anchors cleanly around Center, Left, or Right camera holes without covering the physical lens.
 */
@Composable
fun State2HorizontalPill(
    modifier: Modifier = Modifier,
    content: CapsuleContent,
    cutout: CutoutGeometry,
    anchorPosition: CameraAnchorPosition = CameraAnchorPosition.CENTER,
    circleDiameterDp: Float = cutout.holeWidthDp + 12f,
    isLandscape: Boolean = false,
    isMinimalIconOnly: Boolean = false,
    horizontalMediaGlowStyle: HorizontalMediaGlowStyle = HorizontalMediaGlowStyle.OFF,
    mediaAnimationColorMode: MediaAnimationColorMode = MediaAnimationColorMode.ALBUM_COLOR,
    audioBeatState: AudioBeatState = AudioBeatState.Silent,
    beatEnvelope: CapsuleBeatEnvelopeState? = null,
    swipeDirection: Int,
    manualSwipeSeq: Int,
    enableAlbumSharedTransition: Boolean = true,
    showWaterWave: Boolean = true,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val isMediaPlaying = (content as? CapsuleContent.Media)?.isPlaying == true
    val resolvedBeatEnvelope = beatEnvelope ?: rememberCapsuleBeatEnvelope(
        isClockActive = isMediaPlaying,
        isMediaPlaying = isMediaPlaying,
        audioBeatState = audioBeatState,
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val targetGeom = computeSidePillGeometry(
        content = content,
        cutout = cutout,
        anchorPosition = anchorPosition,
        circleDiameterDp = circleDiameterDp,
        isLandscape = isLandscape,
        isMinimalIconOnly = isMinimalIconOnly,
    )
    val animatedGapDp by animateFloatAsState(
        targetValue = targetGeom.cutoutGapDp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "state2CutoutGap",
    )
    val animatedLeftWingDp by animateFloatAsState(
        targetValue = targetGeom.leftWingDp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "state2LeftWing",
    )
    val animatedRightWingDp by animateFloatAsState(
        targetValue = targetGeom.rightWingDp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "state2RightWing",
    )
    val geom = targetGeom.copy(
        leftWingDp = animatedLeftWingDp,
        cutoutGapDp = animatedGapDp,
        rightWingDp = animatedRightWingDp,
    )
    val snapshot = State2SwipeSnapshot(
        swipeSeq = manualSwipeSeq,
        content = content,
        geom = geom,
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize(),
    ) {
        if (showWaterWave && content is CapsuleContent.Charging) {
            ChargingWaterWaveFill(
                batteryPercent = content.batteryPercent,
                primaryColor = primaryColor,
                geom = geom,
                modifier = Modifier.fillMaxSize(),
            )
        }
        AnimatedContent(
            targetState = snapshot,
            contentKey = { it.swipeSeq },
            transitionSpec = {
                val dir = if (swipeDirection < 0) -1 else 1
                (slideInHorizontally(animationSpec = tween(240)) { w -> dir * (w / 3) } +
                    scaleIn(initialScale = 0.90f, animationSpec = tween(240)) +
                    fadeIn(animationSpec = tween(190))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(170)) { w -> -dir * (w / 3) } +
                        scaleOut(targetScale = 0.90f, animationSpec = tween(170)) +
                        fadeOut(animationSpec = tween(140))) using
                    SizeTransform(clip = false)
            },
            label = "state2ManualSwipe",
        ) { active ->
            val liveRowContent = if (active.swipeSeq == manualSwipeSeq) content else active.content
            SymmetricSingleIconPillRow(
                content = liveRowContent,
                geom = active.geom,
                isMinimalIconOnly = isMinimalIconOnly,
                primaryColor = primaryColor,
                tertiaryColor = tertiaryColor,
                horizontalMediaGlowStyle = horizontalMediaGlowStyle,
                mediaAnimationColorMode = mediaAnimationColorMode,
                beatEnvelope = resolvedBeatEnvelope,
                enableAlbumSharedTransition = enableAlbumSharedTransition,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    }
}

private data class State2SwipeSnapshot(
    val swipeSeq: Int,
    val content: CapsuleContent,
    val geom: SidePillGeometry,
)

@Composable
private fun SymmetricSingleIconPillRow(
    modifier: Modifier = Modifier,
    content: CapsuleContent,
    geom: SidePillGeometry,
    isMinimalIconOnly: Boolean = false,
    primaryColor: Color,
    tertiaryColor: Color,
    horizontalMediaGlowStyle: HorizontalMediaGlowStyle,
    mediaAnimationColorMode: MediaAnimationColorMode,
    beatEnvelope: CapsuleBeatEnvelopeState,
    enableAlbumSharedTransition: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    with(sharedTransitionScope) {
        val isLeftAnchor = geom.anchorPosition == CameraAnchorPosition.LEFT
        val isRightAnchor = geom.anchorPosition == CameraAnchorPosition.RIGHT
        val isNotification = content is CapsuleContent.NotificationAlert

        val iconBox: @Composable () -> Unit = {
            Box(
                contentAlignment = when {
                    isMinimalIconOnly -> Alignment.Center
                    isLeftAnchor -> Alignment.CenterStart
                    isRightAnchor -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                },
                modifier = Modifier
                    .width(geom.leftWingDp.dp)
                    .fillMaxHeight()
                    .padding(
                        start = when {
                            isMinimalIconOnly -> 6.dp
                            isLeftAnchor -> 2.dp
                            else -> 14.dp
                        },
                        end = when {
                            isMinimalIconOnly -> 2.dp
                            isRightAnchor -> 2.dp
                            else -> 6.dp
                        },
                    ),
            ) {
                AnimatedContent(
                    targetState = content,
                    contentKey = ::contentCarouselKey,
                    transitionSpec = {
                        (slideInHorizontally(animationSpec = spring(0.84f, 380f)) { it / 2 } +
                            fadeIn(animationSpec = tween(210)) +
                            scaleIn(initialScale = 0.78f, animationSpec = spring(0.80f, 380f))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(150)) { it / 2 } +
                                fadeOut(animationSpec = tween(140)) +
                                scaleOut(targetScale = 0.78f, animationSpec = tween(140))) using
                            SizeTransform(clip = false)
                    },
                    label = "leftSingleIcon",
                ) { active ->
                    val liveLeft = if (contentCarouselKey(active) == contentCarouselKey(content)) content else active
                    PrimaryLeftIcon(
                        active = liveLeft,
                        primaryColor = primaryColor,
                        tertiaryColor = tertiaryColor,
                        horizontalMediaGlowStyle = horizontalMediaGlowStyle,
                        mediaAnimationColorMode = mediaAnimationColorMode,
                        beatEnvelope = beatEnvelope,
                        enableAlbumSharedTransition = enableAlbumSharedTransition,
                        sharedTransitionScope = this@with,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
            }
        }

        val infoBox: @Composable (Modifier) -> Unit = { boxMod ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = boxMod
                    .fillMaxHeight()
                    .let { base ->
                        if (isNotification) {
                            base
                        } else {
                            base.padding(
                                start = if (isRightAnchor) 10.dp else 4.dp,
                                end = if (isRightAnchor) 4.dp else 10.dp,
                            )
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = content,
                    contentKey = ::contentCarouselKey,
                    transitionSpec = {
                        (slideInHorizontally(animationSpec = spring(0.84f, 380f)) { -it / 2 } +
                            fadeIn(animationSpec = tween(210)) +
                            scaleIn(initialScale = 0.90f, animationSpec = tween(210))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(150)) { -it / 2 } +
                                fadeOut(animationSpec = tween(140)) +
                                scaleOut(targetScale = 0.90f, animationSpec = tween(140)))
                    },
                    label = "rightWingInfo",
                ) { activeRight ->
                    val liveRight = if (contentCarouselKey(activeRight) == contentCarouselKey(content)) content else activeRight
                    RightWingContent(
                        active = liveRight,
                        primaryColor = primaryColor,
                        mediaAnimationColorMode = mediaAnimationColorMode,
                        beatEnvelope = beatEnvelope,
                        sharedTransitionScope = this@with,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
            }
        }

        val cameraCutoutSlot: @Composable (Float) -> Unit = { slotWidthDp ->
            val playingMedia = (content as? CapsuleContent.Media)?.takeIf {
                it.isPlaying && horizontalMediaGlowStyle == HorizontalMediaGlowStyle.CAMERA_RING
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(slotWidthDp.dp)
                    .fillMaxHeight(),
            ) {
                if (playingMedia != null) {
                    CameraCutoutMediaGlowRing(
                        media = playingMedia,
                        ringDiameterDp = geom.circleDiameterDp.coerceAtMost(slotWidthDp + 4f),
                        primaryColor = primaryColor,
                        tertiaryColor = tertiaryColor,
                        mediaAnimationColorMode = mediaAnimationColorMode,
                        beatEnvelope = beatEnvelope,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.fillMaxSize(),
        ) {
            if (isMinimalIconOnly) {
                when (geom.anchorPosition) {
                    CameraAnchorPosition.LEFT -> {
                        cameraCutoutSlot(geom.cutoutGapDp)
                        iconBox()
                    }
                    CameraAnchorPosition.CENTER,
                    CameraAnchorPosition.RIGHT,
                    -> {
                        iconBox()
                        cameraCutoutSlot(geom.cutoutGapDp)
                    }
                }
            } else {
                when (geom.anchorPosition) {
                    CameraAnchorPosition.LEFT -> {
                        cameraCutoutSlot(geom.cutoutGapDp)
                        iconBox()
                        infoBox(Modifier.weight(1f))
                    }
                    CameraAnchorPosition.CENTER -> {
                        iconBox()
                        val centerGapDp = if (isNotification) {
                            (geom.cutoutGapDp - 6f).coerceAtLeast(0f)
                        } else {
                            geom.cutoutGapDp
                        }
                        cameraCutoutSlot(centerGapDp)
                        infoBox(Modifier.weight(1f))
                    }
                    CameraAnchorPosition.RIGHT -> {
                        infoBox(Modifier.weight(1f))
                        iconBox()
                        cameraCutoutSlot(geom.cutoutGapDp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryLeftIcon(
    modifier: Modifier = Modifier,
    active: CapsuleContent,
    primaryColor: Color,
    tertiaryColor: Color,
    horizontalMediaGlowStyle: HorizontalMediaGlowStyle,
    mediaAnimationColorMode: MediaAnimationColorMode,
    beatEnvelope: CapsuleBeatEnvelopeState,
    enableAlbumSharedTransition: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    with(sharedTransitionScope) {
        val sharedMod = if (active is CapsuleContent.Media && !enableAlbumSharedTransition) {
            modifier
        } else {
            modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "capsule_icon"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.82f, stiffness = 410f) },
                clipInOverlayDuringTransition = OverlayClip(CircleShape),
            )
        }
        when (active) {
            is CapsuleContent.Media -> {
                val artBitmap = rememberDecodedBytes(active.artworkBytes)
                val showAlbumRing = active.isPlaying && horizontalMediaGlowStyle == HorizontalMediaGlowStyle.ALBUM_ART_RING
                val glowModifier = if (showAlbumRing) {
                    val artA = if (mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
                        primaryColor
                    } else {
                        Color(active.primaryColorArgb)
                    }
                    val artB = if (mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
                        tertiaryColor
                    } else {
                        Color(active.secondaryColorArgb)
                    }
                    val ringShader = remember { AlbumGlowRingShader.create() }
                    val density = LocalDensity.current.density
                    Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            val live = beatEnvelope.isAudioLive && active.isPlaying
                            val scale = if (live) {
                                0.985f + beatEnvelope.beatPulse * 0.022f + beatEnvelope.bass * 0.010f
                            } else {
                                1f
                            }
                            scaleX = scale
                            scaleY = scale
                        }
                        .drawWithCache {
                            val brush = ShaderBrush(ringShader)
                            onDrawBehind {
                                val live = beatEnvelope.isAudioLive && active.isPlaying
                                val drive = if (live) {
                                    (beatEnvelope.beatPulse * 0.50f + beatEnvelope.bass * 0.34f + beatEnvelope.energy * 0.16f)
                                        .coerceIn(0f, 1f)
                                } else {
                                    0.38f + 0.18f * sin(beatEnvelope.shaderTime * 1.8f).coerceAtLeast(0f)
                                }
                                AlbumGlowRingShader.updateUniforms(
                                    shader = ringShader,
                                    widthPx = size.width,
                                    heightPx = size.height,
                                    cornerRadiusPx = 11f * density,
                                    strokeWidthPx = (1.45f + drive * 0.70f) * density,
                                    angleRad = (beatEnvelope.albumGlowAngleDeg * (PI / 180.0)).toFloat(),
                                    drive = drive,
                                    beatPulse = if (live) beatEnvelope.beatPulse else 0f,
                                    alpha = 1f,
                                    colorA = artA,
                                    colorB = artB,
                                    ringInsetPx = 3f * density,
                                )
                                drawRect(brush = brush)
                            }
                        }
                } else {
                    Modifier
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = glowModifier,
                ) {
                    CircleImageOrIcon(
                        bitmap = artBitmap,
                        fallbackIcon = Icons.Rounded.MusicNote,
                        desc = stringResource(R.string.desc_album_art),
                        tint = primaryColor,
                        bgTint = null,
                        sizeDp = 22,
                        modifier = sharedMod,
                    )
                }
            }
            is CapsuleContent.NotificationAlert -> {
                CircleImageOrIcon(
                    bitmap = null,
                    packageName = active.packageName,
                    iconBytes = active.iconBytes,
                    isAppIcon = true,
                    fallbackIcon = Icons.Rounded.Notifications,
                    desc = active.appName,
                    tint = primaryColor,
                    bgTint = primaryColor.copy(alpha = 0.2f),
                    sizeDp = 22,
                    modifier = sharedMod,
                )
            }
            is CapsuleContent.NotificationSummary -> NotificationSummaryBellIcon(
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.Charging -> {
                val chargeTint = capsuleBatteryAccentColor(
                    batteryPercent = active.batteryPercent,
                    isCharging = true,
                    primaryColor = primaryColor,
                )
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = stringResource(R.string.label_charging),
                    tint = chargeTint,
                    modifier = sharedMod.size(18.dp),
                )
            }
            is CapsuleContent.BatteryPeek -> Icon(
                imageVector = batteryIconForLevel(active.batteryPercent),
                contentDescription = stringResource(R.string.desc_battery_icon),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.Volume -> {
                val activeInfo = active.streams.firstOrNull { it.streamType == active.activeStream }
                    ?: active.streams.firstOrNull()
                val isMuted = activeInfo == null || activeInfo.current <= 0
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.desc_volume_icon),
                    tint = primaryColor,
                    modifier = sharedMod.size(18.dp),
                )
            }
            is CapsuleContent.LiveActivity -> {
                CircleImageOrIcon(
                    bitmap = null,
                    packageName = active.packageName,
                    iconBytes = active.iconBytes,
                    isAppIcon = true,
                    fallbackIcon = Icons.Rounded.Timer,
                    desc = active.title,
                    tint = primaryColor,
                    bgTint = primaryColor.copy(alpha = 0.2f),
                    sizeDp = 22,
                    modifier = sharedMod,
                )
            }
            is CapsuleContent.BluetoothDevice -> Icon(
                imageVector = bluetoothIconForCategory(active.category),
                contentDescription = active.name,
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.Hotspot -> Icon(
                imageVector = Icons.Rounded.WifiTethering,
                contentDescription = stringResource(R.string.desc_hotspot_icon),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.SystemStatus -> Icon(
                imageVector = systemStatusSatelliteIcon(active),
                contentDescription = active.kind.name,
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.CallAlert -> {
                CircleImageOrIcon(
                    bitmap = null,
                    packageName = active.packageName,
                    iconBytes = active.appIconBytes,
                    isAppIcon = true,
                    fallbackIcon = Icons.Rounded.Call,
                    desc = active.callerName,
                    tint = Color(0xFF2E9E5B),
                    bgTint = Color(0xFF2E9E5B).copy(alpha = 0.22f),
                    sizeDp = 22,
                    modifier = sharedMod,
                )
            }
            is CapsuleContent.Torch -> Icon(
                imageVector = Icons.Rounded.FlashlightOn,
                contentDescription = stringResource(R.string.desc_torch_icon),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.Alarm -> Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = stringResource(R.string.desc_alarm_icon),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.Unlock -> {
                val visuals = resolveUnlockVisuals(active.unlockMethod)
                Icon(
                    imageVector = visuals.icon,
                    contentDescription = stringResource(R.string.desc_unlock_icon),
                    tint = primaryColor,
                    modifier = sharedMod.size(18.dp),
                )
            }
            is CapsuleContent.MarketTicker -> {
                val snap = active.snapshots[active.activeSymbol]
                val isUp = (snap?.changePercent24h ?: 0.0) >= 0.0
                val tint = if (snap == null) primaryColor else if (isUp) Color(0xFF34D399) else Color(0xFFFB7185)
                val shortLabel = BinancePopularSymbols.displayShortLabel(active.activeSymbol)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = sharedMod,
                ) {
                    Icon(
                        imageVector = if (isUp) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                        contentDescription = active.activeSymbol,
                        tint = tint,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = shortLabel.take(6),
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            is CapsuleContent.AppShortcuts -> Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = stringResource(R.string.label_app_shortcuts),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.CustomView -> Icon(
                imageVector = customViewIconVector(active.pillIcon),
                contentDescription = active.pillText.ifBlank { stringResource(R.string.title_custom_view) },
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.AppUpdateAvailable -> Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = stringResource(R.string.label_update_available_short),
                tint = primaryColor,
                modifier = sharedMod.size(18.dp),
            )
            is CapsuleContent.NowBrief, CapsuleContent.Idle -> Spacer(modifier = modifier.size(18.dp))
        }
    }
}

@Composable
private fun RightWingContent(
    modifier: Modifier = Modifier,
    active: CapsuleContent,
    primaryColor: Color,
    mediaAnimationColorMode: MediaAnimationColorMode,
    beatEnvelope: CapsuleBeatEnvelopeState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    with(sharedTransitionScope) {
        when (active) {
            is CapsuleContent.Media -> {
                val eqTint = if (mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
                    primaryColor
                } else {
                    Color(active.primaryColorArgb)
                }
                MiniEqualizerBars(
                    isPlaying = active.isPlaying,
                    tint = eqTint,
                    beatEnvelope = beatEnvelope,
                    modifier = modifier,
                )
            }
            is CapsuleContent.NotificationAlert -> {
                val marqueeText = if (active.title.isNotBlank()) active.title else active.appName
                MarqueeValueText(
                    text = marqueeText,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    useMarquee = true,
                    modifier = modifier
                        .fillMaxWidth()
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "capsule_title"),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = { _, _ -> spring(dampingRatio = 0.86f, stiffness = 420f) },
                        ),
                )
            }
            is CapsuleContent.Unlock -> {
                val visuals = resolveUnlockVisuals(active.unlockMethod)
                MarqueeValueText(
                    text = visuals.label,
                    color = primaryColor,
                    fontWeight = FontWeight.Bold,
                    useMarquee = true,
                    modifier = modifier,
                )
            }
            is CapsuleContent.Charging -> MarqueeValueText(
                text = "${active.batteryPercent}%",
                color = capsuleBatteryAccentColor(active.batteryPercent, isCharging = true, primaryColor = primaryColor),
                fontWeight = FontWeight.Bold,
                useMarquee = false,
                modifier = modifier,
            )
            is CapsuleContent.BatteryPeek -> MarqueeValueText(
                text = "${active.batteryPercent}%",
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = false,
                modifier = modifier,
            )
            is CapsuleContent.Volume -> {
                val activeInfo = active.streams.firstOrNull { it.streamType == active.activeStream }
                    ?: active.streams.firstOrNull()
                val percent = if (activeInfo != null && activeInfo.max > 0) {
                    (activeInfo.current * 100) / activeInfo.max
                } else {
                    0
                }
                MarqueeValueText(
                    text = "$percent%",
                    color = primaryColor,
                    fontWeight = FontWeight.Bold,
                    useMarquee = false,
                    modifier = modifier,
                )
            }
            is CapsuleContent.LiveActivity -> {
                val liveStatus = rememberLiveActivityStatusText(active)
                MarqueeValueText(
                    text = liveStatus,
                    color = primaryColor,
                    fontWeight = FontWeight.Bold,
                    useMarquee = liveStatus.length > 7,
                    modifier = modifier,
                )
            }
            is CapsuleContent.Torch -> MarqueeValueText(
                text = "${active.brightnessPercent}%",
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = false,
                modifier = modifier,
            )
            is CapsuleContent.Alarm -> MarqueeValueText(
                text = if (active.isSet) active.formattedTime else stringResource(R.string.label_no_alarm),
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = false,
                modifier = modifier,
            )
            is CapsuleContent.BluetoothDevice -> MarqueeValueText(
                text = active.batteryPercent?.let { "$it%" } ?: active.name,
                color = active.batteryPercent?.let {
                    capsuleBatteryAccentColor(it, isCharging = it >= 60, primaryColor = primaryColor)
                } ?: primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = active.batteryPercent == null && active.name.length > 6,
                modifier = modifier,
            )
            is CapsuleContent.Hotspot -> MarqueeValueText(
                text = stringResource(if (active.isEnabled) R.string.label_hotspot_active else R.string.label_hotspot_inactive),
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.SystemStatus -> MarqueeValueText(
                text = active.detailLabel.ifBlank { stringResource(R.string.label_status_active) },
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.CallAlert -> MarqueeValueText(
                text = active.callerName,
                color = Color(0xFF69F0AE),
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.NotificationSummary -> MarqueeValueText(
                text = pluralStringResource(
                    R.plurals.label_notification_count_summary,
                    active.count,
                    active.count,
                ),
                color = primaryColor,
                fontWeight = FontWeight.SemiBold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.MarketTicker -> {
                val snap = active.snapshots[active.activeSymbol]
                val isUp = (snap?.changePercent24h ?: 0.0) >= 0.0
                val tint = if (snap == null) Color.White else if (isUp) Color(0xFF34D399) else Color(0xFFFB7185)
                MarqueeValueText(
                    text = snap?.let { MarketPriceFormatter.formatCompactPrice(it.lastPrice) } ?: "—",
                    color = tint,
                    fontWeight = FontWeight.Bold,
                    useMarquee = false,
                    modifier = modifier,
                )
            }
            is CapsuleContent.AppShortcuts -> MarqueeValueText(
                text = if (active.totalAppCount == 0) {
                    stringResource(R.string.label_app_shortcuts_pill_empty)
                } else {
                    stringResource(R.string.label_app_shortcuts_pill, active.totalAppCount)
                },
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.CustomView -> MarqueeValueText(
                text = active.pillText.ifBlank { stringResource(R.string.title_custom_view) },
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.AppUpdateAvailable -> MarqueeValueText(
                text = stringResource(R.string.label_update_available_short),
                color = primaryColor,
                fontWeight = FontWeight.Bold,
                useMarquee = true,
                modifier = modifier,
            )
            is CapsuleContent.NowBrief, CapsuleContent.Idle -> Spacer(modifier = modifier.width(1.dp))
        }
    }
}

@Composable
private fun CircleImageOrIcon(
    modifier: Modifier = Modifier,
    bitmap: ImageBitmap?,
    packageName: String? = null,
    iconBytes: ByteArray? = null,
    isAppIcon: Boolean = false,
    fallbackIcon: ImageVector,
    desc: String,
    tint: Color,
    bgTint: Color?,
    sizeDp: Int,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .let { base -> if (bgTint != null) base.background(bgTint) else base },
    ) {
        when {
            isAppIcon && (!packageName.isNullOrBlank() || iconBytes != null) -> {
                com.raf.capsuleos.presentation.common.CapsuleAppIconImage(
                    packageName = packageName,
                    iconBytes = iconBytes,
                    contentDescription = desc,
                    size = sizeDp.dp,
                    clipShape = CircleShape,
                    fallbackVector = fallbackIcon,
                    fallbackTint = tint,
                    contentScale = ContentScale.Crop,
                )
            }
            bitmap != null -> {
                Image(
                    bitmap = bitmap,
                    contentDescription = desc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = desc,
                    tint = tint,
                    modifier = Modifier.size((sizeDp - 6).coerceAtLeast(12).dp),
                )
            }
        }
    }
}

@Composable
private fun MarqueeValueText(
    modifier: Modifier = Modifier,
    text: String,
    color: Color,
    fontWeight: FontWeight,
    useMarquee: Boolean,
) {
    val applied = if (useMarquee) {
        modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            initialDelayMillis = 350,
            repeatDelayMillis = 900,
            velocity = 34.dp,
        )
    } else {
        modifier
    }
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = fontWeight,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = applied,
    )
}

@Composable
internal fun ChargingWaterWaveFill(
    modifier: Modifier = Modifier,
    batteryPercent: Int,
    primaryColor: Color,
    geom: SidePillGeometry,
) {
    val chargeColor = capsuleBatteryAccentColor(
        batteryPercent = batteryPercent,
        isCharging = true,
        primaryColor = primaryColor,
    )
    val neuralCoreColor = lerp(chargeColor, Color(0xFFF5FCFF), 0.74f)
    val fillFraction by animateFloatAsState(
        targetValue = (batteryPercent.coerceIn(0, 100) / 100f).coerceIn(0.10f, 1f),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "chargingWaterFill",
    )
    val inf = rememberInfiniteTransition(label = "chargingWave")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "chargingWavePhase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Vertical water fill rising smoothly from the bottom edge up to [surfaceY]
        val surfaceY = h * (1f - fillFraction)
        val ampScale = if (fillFraction >= 0.97f) 0.25f else 1f
        val amp1 = (h * 0.085f).coerceAtLeast(1.8f) * ampScale
        val amp2 = (h * 0.055f).coerceAtLeast(1.2f) * ampScale
        val steps = 36

        val backWavePath = Path().apply {
            moveTo(0f, h)
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val x = w * u
                val y = (surfaceY + cos(u * 4.2f * PI.toFloat() - phase * 1.1f) * amp2)
                    .coerceIn(1f, h - 1f)
                lineTo(x, y)
            }
            lineTo(w, h)
            close()
        }
        drawPath(
            path = backWavePath,
            color = chargeColor.copy(alpha = 0.22f),
        )

        val frontWavePath = Path().apply {
            moveTo(0f, h)
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val x = w * u
                val y = (surfaceY + sin(u * 3.6f * PI.toFloat() + phase) * amp1)
                    .coerceIn(1f, h - 1f)
                lineTo(x, y)
            }
            lineTo(w, h)
            close()
        }
        drawPath(
            path = frontWavePath,
            brush = Brush.verticalGradient(
                0.0f to chargeColor.copy(alpha = 0.56f),
                0.45f to chargeColor.copy(alpha = 0.42f),
                1.0f to chargeColor.copy(alpha = 0.28f),
                startY = surfaceY.coerceAtLeast(0f),
                endY = h,
            ),
        )

        // Glowing top meniscus ridge across the rising vertical wave
        val crestPath = Path().apply {
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val x = w * u
                val y = (surfaceY + sin(u * 3.6f * PI.toFloat() + phase) * amp1)
                    .coerceIn(1f, h - 1f)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(
            path = crestPath,
            color = Color.White.copy(alpha = 0.52f),
            style = Stroke(width = 1.2.dp.toPx()),
        )

        // Neuron dot effect bursting out from the camera circle hole perimeter and spreading all around
        // inside the water volume using FastOutSlowInEasing (rapid burst from camera rim -> smooth spread)
        clipPath(frontWavePath) {
            val totalW = geom.totalWidthDp.coerceAtLeast(1f)
            val camCenterFracX = when (geom.anchorPosition) {
                CameraAnchorPosition.LEFT -> (geom.cutoutGapDp * 0.5f) / totalW
                CameraAnchorPosition.CENTER -> (geom.leftWingDp + geom.cutoutGapDp * 0.5f) / totalW
                CameraAnchorPosition.RIGHT -> (totalW - geom.cutoutGapDp * 0.5f) / totalW
            }
            val camCenterX = w * camCenterFracX
            val camCenterY = h * 0.5f
            val camHoleRadiusPx = ((geom.cutoutGapDp - 8f).coerceAtLeast(18f) * 0.46f).dp.toPx()
            val maxHorizontalSpanPx = max(camCenterX, w - camCenterX).coerceAtLeast(camHoleRadiusPx + 12f)
            val maxTravelXPx = (maxHorizontalSpanPx - camHoleRadiusPx * 0.85f).coerceAtLeast(16f)
            val maxTravelYPx = (h * 0.56f).coerceAtLeast(8f)

            val phase01 = (phase / (2.0 * PI).toFloat()).coerceIn(0f, 1f)
            val neuronDotCount = 28
            for (idx in 0 until neuronDotCount) {
                val fIdx = idx.toFloat()
                // Staggered radial burst cycles emerging from the camera circle rim
                val rawProgress = ((phase01 + fIdx * 0.137f) % 1f).coerceIn(0f, 1f)
                val easedBurst = FastOutSlowInEasing.transform(rawProgress)

                // Golden-angle distribution around the camera hole so dots spread all around inside the water
                val baseAngle = fIdx * 2.399963f + (idx % 3) * 0.21f
                val neuralCurl = sin(easedBurst * PI.toFloat() + fIdx * 0.9f) * 0.14f
                val angle = baseAngle + neuralCurl
                val dirX = cos(angle)
                val dirY = sin(angle)

                val reachScale = 0.56f + 0.44f * (((idx * 7 + 3) % 11) / 10f)
                val px = camCenterX + dirX * (camHoleRadiusPx * 0.88f + easedBurst * maxTravelXPx * reachScale)
                val py = camCenterY + dirY * (camHoleRadiusPx * 0.72f + easedBurst * maxTravelYPx * reachScale)

                // Neural stipple twinkle & fast-burst / soft-settle envelope
                val emergeFade = (rawProgress / 0.12f).coerceIn(0f, 1f)
                val settleFade = ((1f - rawProgress) / 0.28f).coerceIn(0f, 1f)
                val sinWave = 0.5f + 0.5f * sin(phase * 3.0f + fIdx * 2.17f)
                val twinkle = 0.36f + 0.64f * (sinWave * sinWave)
                val alphaEnvelope = emergeFade * settleFade * twinkle

                if (alphaEnvelope > 0.03f) {
                    val dotScale = 0.78f + 0.34f * (1f - easedBurst * 0.45f)
                    val dotRadiusPx = ((1.25f + (idx % 3) * 0.32f) * dotScale).dp.toPx()

                    drawCircle(
                        color = chargeColor.copy(alpha = 0.52f * alphaEnvelope),
                        radius = dotRadiusPx * 2.15f,
                        center = Offset(px, py),
                    )
                    drawCircle(
                        color = neuralCoreColor.copy(alpha = 0.94f * alphaEnvelope),
                        radius = dotRadiusPx,
                        center = Offset(px, py),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CameraCutoutMediaGlowRing(
    modifier: Modifier = Modifier,
    media: CapsuleContent.Media,
    ringDiameterDp: Float,
    primaryColor: Color,
    tertiaryColor: Color,
    mediaAnimationColorMode: MediaAnimationColorMode,
    beatEnvelope: CapsuleBeatEnvelopeState,
) {
    val density = LocalDensity.current.density
    val shader = remember { NeuralBorderShader.create() }
    val artA = if (mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
        primaryColor
    } else {
        Color(media.primaryColorArgb)
    }
    val artB = if (mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
        tertiaryColor
    } else {
        Color(media.secondaryColorArgb)
    }

    Box(
        modifier = modifier
            .size(ringDiameterDp.dp)
            .drawWithCache {
                val brush = ShaderBrush(shader)
                onDrawBehind {
                    val live = beatEnvelope.isAudioLive && media.isPlaying
                    val smoothBeat = if (live) beatEnvelope.beatPulse else 0f
                    val smoothBass = if (live) beatEnvelope.bass else 0f
                    val smoothEnergy = if (live) beatEnvelope.energy else 0f
                    val strokeDp = if (live) {
                        1.8f + smoothBass * 0.45f + smoothBeat * 0.60f
                    } else {
                        2.2f
                    }
                    val effectiveIntensity = if (live) {
                        (0.62f + smoothEnergy * 0.20f + smoothBeat * 0.22f).coerceIn(0.62f, 1f)
                    } else {
                        0.92f
                    }
                    val effectiveDotIntensity = if (live) {
                        (0.42f + smoothEnergy * 0.24f + smoothBeat * 0.30f).coerceIn(0.42f, 0.92f)
                    } else {
                        0.72f
                    }
                    NeuralBorderShader.updateUniforms(
                        shader = shader,
                        widthPx = size.width,
                        heightPx = size.height,
                        timeSeconds = beatEnvelope.moodFlowTime,
                        cornerRadiusPx = size.minDimension * 0.5f,
                        strokeWidthPx = strokeDp * density,
                        intensity = effectiveIntensity,
                        dotIntensity = effectiveDotIntensity,
                        neuralMode = 1.0f,
                        ringMix = 0f,
                        ringProgress = 1f,
                        ringGlow = 0f,
                        colorA = artA,
                        colorB = artB,
                        beatPulse = smoothBeat,
                        density = density,
                    )
                    drawRect(brush = brush)
                }
            },
    )
}

@Composable
private fun rememberDecodedBytes(bytes: ByteArray?): ImageBitmap? = rememberCachedImageBitmap(bytes)

/** Renders the prioritized secondary icon inside the detached left satellite bubble. */
@Composable
fun LeftSatelliteBubbleIcon(
    modifier: Modifier = Modifier,
    satellite: CapsuleContent.LeftSatelliteItem,
    primaryColor: Color,
    swipeSeq: Int = 0,
    swipeDirection: Int = 1,
) {
    AnimatedContent(
        targetState = satellite to swipeSeq,
        contentKey = { (item, seq) -> "$seq:${item.source}:${(item.content as? CapsuleContent.LiveActivity)?.key ?: ""}" },
        transitionSpec = {
            val dir = if (swipeDirection < 0) -1 else 1
            (slideInHorizontally(animationSpec = tween(220)) { w -> dir * (w / 2) } +
                fadeIn(animationSpec = tween(210)) +
                scaleIn(initialScale = 0.68f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f))) togetherWith
                (slideOutHorizontally(animationSpec = tween(160)) { w -> -dir * (w / 2) } +
                    fadeOut(animationSpec = tween(140)) +
                    scaleOut(targetScale = 0.68f, animationSpec = tween(140)))
        },
        label = "leftSatelliteIcon",
        modifier = modifier,
    ) { (active, _) ->
        when (active.source) {
            SatelliteSource.APP_UPDATE -> Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = stringResource(R.string.label_update_available_short),
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                )
            }
            SatelliteSource.TORCH -> Icon(
                imageVector = Icons.Rounded.FlashlightOn,
                contentDescription = stringResource(R.string.desc_torch_icon),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.HOTSPOT -> Icon(
                imageVector = Icons.Rounded.WifiTethering,
                contentDescription = stringResource(R.string.desc_hotspot_icon),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.LIVE_ACTIVITY -> {
                val live = active.content as? CapsuleContent.LiveActivity
                CircleImageOrIcon(
                    bitmap = null,
                    packageName = live?.packageName,
                    iconBytes = live?.iconBytes,
                    isAppIcon = true,
                    fallbackIcon = Icons.Rounded.Timer,
                    desc = live?.title ?: stringResource(R.string.desc_battery_icon),
                    tint = primaryColor,
                    bgTint = primaryColor.copy(alpha = 0.2f),
                    sizeDp = 22,
                )
            }
            SatelliteSource.AIRPLANE_MODE -> Icon(
                imageVector = Icons.Rounded.AirplanemodeActive,
                contentDescription = stringResource(R.string.label_status_airplane),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.DO_NOT_DISTURB -> Icon(
                imageVector = Icons.Rounded.DoNotDisturbOn,
                contentDescription = stringResource(R.string.label_status_dnd),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.BATTERY_SAVER -> Icon(
                imageVector = Icons.Rounded.BatterySaver,
                contentDescription = stringResource(R.string.label_status_battery_saver),
                tint = Color(0xFFFFCA28),
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.VPN -> Icon(
                imageVector = Icons.Rounded.VpnKey,
                contentDescription = stringResource(R.string.label_status_vpn),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
            SatelliteSource.RINGER_MUTED -> {
                val detail = (active.content as? CapsuleContent.SystemStatus)?.detailLabel
                val icon = if (detail.equals("Vibrate", ignoreCase = true)) {
                    Icons.Rounded.Vibration
                } else {
                    Icons.Rounded.NotificationsOff
                }
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.label_status_ringer_muted),
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            SatelliteSource.DATA_SAVER -> Icon(
                imageVector = Icons.Rounded.DataSaverOn,
                contentDescription = stringResource(R.string.label_status_data_saver),
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun systemStatusSatelliteIcon(status: CapsuleContent.SystemStatus): ImageVector = when (status.kind) {
    SystemStatusKind.AIRPLANE_MODE -> Icons.Rounded.AirplanemodeActive
    SystemStatusKind.DO_NOT_DISTURB -> Icons.Rounded.DoNotDisturbOn
    SystemStatusKind.BATTERY_SAVER -> Icons.Rounded.BatterySaver
    SystemStatusKind.VPN -> Icons.Rounded.VpnKey
    SystemStatusKind.RINGER_MUTED -> if (status.detailLabel.equals("Vibrate", ignoreCase = true)) {
        Icons.Rounded.Vibration
    } else {
        Icons.Rounded.NotificationsOff
    }
    SystemStatusKind.DATA_SAVER -> Icons.Rounded.DataSaverOn
}

private fun contentCarouselKey(content: CapsuleContent): String = when (content) {
    is CapsuleContent.Media -> "media"
    is CapsuleContent.Charging -> "charge"
    is CapsuleContent.BatteryPeek -> "battery"
    is CapsuleContent.Volume -> "volume"
    is CapsuleContent.BluetoothDevice -> "bt:${content.address}"
    is CapsuleContent.Hotspot -> "hotspot"
    is CapsuleContent.SystemStatus -> "sys:${content.kind.name}"
    is CapsuleContent.CallAlert -> "call:${content.key}"
    is CapsuleContent.Torch -> "torch"
    is CapsuleContent.Alarm -> "alarm"
    is CapsuleContent.Unlock -> "unlock"
    is CapsuleContent.NotificationAlert -> "notif:${content.key}"
    is CapsuleContent.NotificationSummary -> "notif_summary"
    is CapsuleContent.LiveActivity -> "live:${content.key}"
    is CapsuleContent.MarketTicker -> "market:${content.activeSymbol}"
    is CapsuleContent.AppShortcuts -> "shortcuts"
    is CapsuleContent.CustomView -> "custom_view"
    is CapsuleContent.AppUpdateAvailable -> "app_update:${content.info.versionCode}"
    is CapsuleContent.NowBrief -> "brief"
    CapsuleContent.Idle -> "idle"
}

@Composable
private fun NotificationSummaryBellIcon(
    modifier: Modifier = Modifier,
    tint: Color,
) {
    val rotationDeg = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        val jiggleSteps = listOf(
            24f to 90,
            -22f to 120,
            18f to 125,
            -14f to 130,
            10f to 135,
            -6f to 140,
            3f to 130,
            0f to 130,
        )
        jiggleSteps.forEach { (angle, durationMs) ->
            rotationDeg.animateTo(
                targetValue = angle,
                animationSpec = tween(durationMillis = durationMs),
            )
        }
    }
    LaunchedEffect(Unit) {
        scale.animateTo(1.14f, tween(durationMillis = 130))
        scale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f))
    }

    Icon(
        imageVector = Icons.Rounded.Notifications,
        contentDescription = stringResource(R.string.desc_notification_count),
        tint = tint,
        modifier = modifier.graphicsLayer {
            rotationZ = rotationDeg.value
            scaleX = scale.value
            scaleY = scale.value
            transformOrigin = TransformOrigin(0.5f, 0.14f)
        },
    )
}

private fun batteryIconForLevel(percent: Int): ImageVector = when {
    percent >= 85 -> Icons.Rounded.BatteryFull
    percent >= 60 -> Icons.Rounded.Battery6Bar
    percent >= 35 -> Icons.Rounded.Battery4Bar
    else -> Icons.Rounded.Battery2Bar
}

@Composable
private fun MiniEqualizerBars(
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    tint: Color,
    beatEnvelope: CapsuleBeatEnvelopeState,
) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val fallback1 = transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq1",
    )
    val fallback2 = transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(540, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq2",
    )
    val fallback3 = transition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq3",
    )
    Canvas(modifier = modifier.size(width = 14.dp, height = 14.dp)) {
        val barWidthPx = 3.dp.toPx()
        val gapPx = 2.5.dp.toPx()
        val cornerPx = 2.dp.toPx()
        val live = isPlaying && beatEnvelope.isAudioLive
        val h0 = when {
            !isPlaying -> 0.24f
            live -> (0.22f + beatEnvelope.bass * 0.54f + beatEnvelope.beatPulse * 0.22f).coerceIn(0.22f, 1f)
            else -> fallback1.value
        }
        val h1 = when {
            !isPlaying -> 0.24f
            live -> (0.22f + beatEnvelope.mid * 0.50f + beatEnvelope.beatPulse * 0.24f).coerceIn(0.22f, 1f)
            else -> fallback2.value
        }
        val h2 = when {
            !isPlaying -> 0.24f
            live -> (0.22f + beatEnvelope.high * 0.52f + beatEnvelope.energy * 0.22f).coerceIn(0.22f, 1f)
            else -> fallback3.value
        }
        val barH0 = (size.height * h0).coerceAtLeast(3.dp.toPx())
        val barH1 = (size.height * h1).coerceAtLeast(3.dp.toPx())
        val barH2 = (size.height * h2).coerceAtLeast(3.dp.toPx())
        val cr = CornerRadius(cornerPx, cornerPx)
        drawRoundRect(
            color = tint,
            topLeft = Offset(0f, (size.height - barH0) * 0.5f),
            size = Size(barWidthPx, barH0),
            cornerRadius = cr,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(barWidthPx + gapPx, (size.height - barH1) * 0.5f),
            size = Size(barWidthPx, barH1),
            cornerRadius = cr,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset((barWidthPx + gapPx) * 2f, (size.height - barH2) * 0.5f),
            size = Size(barWidthPx, barH2),
            cornerRadius = cr,
        )
    }
}

package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.ExpandedMediaGlowEffect
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.domain.model.MediaOutputKind
import com.raf.capsuleos.domain.model.SleepTimerState
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.capsule.ui.CapsuleBeatEnvelopeState
import com.raf.capsuleos.presentation.common.CapsuleExpressiveSurface
import com.raf.capsuleos.presentation.common.CapsuleSlider
import com.raf.capsuleos.presentation.common.MorphingCookieShape
import com.raf.capsuleos.presentation.common.capsuleExpressiveIconButtonShapes
import com.raf.capsuleos.presentation.common.rememberCachedImageBitmap
import com.raf.capsuleos.presentation.common.rememberCapsuleHaptics
import com.raf.capsuleos.presentation.common.rememberCookieToCircleMorph
import com.raf.capsuleos.presentation.shader.AlbumGlowRingShader
import com.raf.capsuleos.presentation.shader.rememberGeminiSparkleRipple
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * State 3 expanded media player card featuring a blurred album-art backdrop with audio-synced
 * AGSL aurora waves and beat shockwaves, zero-allocation [AlbumGlowRingShader] frame, Pixel-style
 * [WavyMediaSlider], depth-focused [MediaSyncedLyricsPane], staggered entry reveal tiers, and
 * an M3 Expressive spinning cookie button with Gemini sparkle touch ripple.
 */
@Composable
fun MediaExpandedContent(
    modifier: Modifier = Modifier,
    media: CapsuleContent.Media,
    mediaSessions: List<CapsuleContent.Media> = emptyList(),
    selectedMediaIndex: Int = 0,
    expandedMediaGlowEffects: Set<ExpandedMediaGlowEffect> = setOf(
        ExpandedMediaGlowEffect.CARD_BORDER_NEURON,
        ExpandedMediaGlowEffect.OUTER_SCREEN_GLOW,
        ExpandedMediaGlowEffect.ALBUM_ART_RING,
    ),
    mediaAnimationColorMode: MediaAnimationColorMode = MediaAnimationColorMode.ALBUM_COLOR,
    enableWavySeekbar: Boolean = true,
    topClearanceDp: Float,
    startClearanceDp: Float = 0f,
    endClearanceDp: Float = 0f,
    bottomDotsClearanceDp: Float = 0f,
    isLandscape: Boolean = false,
    contentPaddingDp: Float = 18f,
    beatEnvelope: CapsuleBeatEnvelopeState,
    interactionsEnabled: Boolean = true,
    showBackdrop: Boolean = true,
    enableAlbumSharedTransition: Boolean = true,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenMediaApp: (String) -> Unit,
    onSelectMediaSession: (Int) -> Unit = {},
    onOpenAudioOutput: () -> Unit = {},
    onLyricsActiveChanged: (Boolean) -> Unit = {},
    onUserInteraction: () -> Unit,
    onTogglePlayPause: (String) -> Unit,
    onSkipNext: (String) -> Unit,
    onSkipPrevious: (String) -> Unit,
    onSeekTo: (String, Long) -> Unit,
    sleepTimer: com.raf.capsuleos.domain.model.SleepTimerState = com.raf.capsuleos.domain.model.SleepTimerState(),
    onStartSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
) {
    val sessions = remember(media, mediaSessions) {
        mediaSessions.ifEmpty { listOf(media) }
    }
    val safeSelectedIdx = selectedMediaIndex.coerceIn(0, sessions.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeSelectedIdx,
        pageCount = { sessions.size },
    )

    LaunchedEffect(safeSelectedIdx, sessions.size) {
        if (!pagerState.isScrollInProgress && pagerState.currentPage != safeSelectedIdx) {
            pagerState.scrollToPage(safeSelectedIdx)
        }
    }
    LaunchedEffect(pagerState.settledPage, sessions.size) {
        if (pagerState.settledPage != safeSelectedIdx && pagerState.settledPage in sessions.indices) {
            onSelectMediaSession(pagerState.settledPage)
        }
    }

    val activePageMedia = sessions.getOrNull(pagerState.currentPage) ?: media
    val maxParallaxPx = with(LocalDensity.current) { 44.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        if (showBackdrop) {
            MediaBackdropLayer(
                media = activePageMedia,
                beatEnvelope = beatEnvelope,
                mediaAnimationColorMode = mediaAnimationColorMode,
                isVerticalParallax = isLandscape,
                parallaxOffsetProvider = { -pagerState.currentPageOffsetFraction * maxParallaxPx },
                modifier = Modifier.fillMaxSize(),
            )
        }

        val pageRenderer: @Composable (Int) -> Unit = { pageIndex ->
            val pageMedia = sessions.getOrNull(pageIndex) ?: activePageMedia
            MediaPlayerPage(
                media = pageMedia,
                expandedMediaGlowEffects = expandedMediaGlowEffects,
                mediaAnimationColorMode = mediaAnimationColorMode,
                enableWavySeekbar = enableWavySeekbar,
                contentPaddingDp = contentPaddingDp,
                topClearanceDp = topClearanceDp,
                startClearanceDp = startClearanceDp,
                endClearanceDp = endClearanceDp,
                bottomClearanceDp = (contentPaddingDp * 0.78f).coerceAtLeast(12f) + bottomDotsClearanceDp,
                isLandscape = isLandscape,
                isActivePage = pageIndex == pagerState.currentPage,
                beatEnvelope = beatEnvelope,
                interactionsEnabled = interactionsEnabled,
                isActiveSharedPage = pageIndex == pagerState.currentPage,
                enableAlbumSharedTransition = enableAlbumSharedTransition,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onOpenMediaApp = { onOpenMediaApp(pageMedia.packageName) },
                onOpenAudioOutput = onOpenAudioOutput,
                onLyricsActiveChanged = { active ->
                    if (pageIndex == pagerState.currentPage) {
                        onLyricsActiveChanged(active)
                    }
                },
                onUserInteraction = onUserInteraction,
                onTogglePlayPause = { onTogglePlayPause(pageMedia.sessionTokenKey) },
                onSkipNext = { onSkipNext(pageMedia.sessionTokenKey) },
                onSkipPrevious = { onSkipPrevious(pageMedia.sessionTokenKey) },
                onSeekTo = { targetMs -> onSeekTo(pageMedia.sessionTokenKey, targetMs) },
                sleepTimer = sleepTimer,
                onStartSleepTimer = onStartSleepTimer,
                onCancelSleepTimer = onCancelSleepTimer,
            )
        }

        if (isLandscape) {
            VerticalPager(
                state = pagerState,
                userScrollEnabled = interactionsEnabled && sessions.size > 1,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                pageRenderer(pageIndex)
            }
        } else {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = interactionsEnabled && sessions.size > 1,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                pageRenderer(pageIndex)
            }
        }
    }
}

@Composable
private fun MediaPlayerPage(
    modifier: Modifier = Modifier,
    media: CapsuleContent.Media,
    expandedMediaGlowEffects: Set<ExpandedMediaGlowEffect>,
    mediaAnimationColorMode: MediaAnimationColorMode,
    enableWavySeekbar: Boolean,
    contentPaddingDp: Float,
    topClearanceDp: Float,
    startClearanceDp: Float,
    endClearanceDp: Float,
    bottomClearanceDp: Float,
    isLandscape: Boolean = false,
    isActivePage: Boolean = true,
    beatEnvelope: CapsuleBeatEnvelopeState,
    interactionsEnabled: Boolean,
    isActiveSharedPage: Boolean,
    enableAlbumSharedTransition: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenMediaApp: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onLyricsActiveChanged: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    sleepTimer: com.raf.capsuleos.domain.model.SleepTimerState = com.raf.capsuleos.domain.model.SleepTimerState(),
    onStartSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
) {
    val haptics = rememberCapsuleHaptics()
    val (resolvedPrimary, resolvedSecondary) = resolveMediaAnimationColors(
        media = media,
        colorMode = mediaAnimationColorMode,
        themePrimary = MaterialTheme.colorScheme.primary,
        themeTertiary = MaterialTheme.colorScheme.tertiary,
    )
    val primaryColor by animateColorAsState(
        targetValue = resolvedPrimary,
        animationSpec = tween(durationMillis = 360),
        label = "mediaPagePrimary",
    )
    val secondaryColor by animateColorAsState(
        targetValue = resolvedSecondary,
        animationSpec = tween(durationMillis = 360),
        label = "mediaPageSecondary",
    )
    val artworkBitmap = rememberCachedImageBitmap(media.artworkBytes)
    val albumGlowShader = remember { AlbumGlowRingShader.create() }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    var showLyrics by remember(media.sessionTokenKey) { mutableStateOf(false) }
    val hasLyrics = media.lyrics.isNotEmpty()
    LaunchedEffect(hasLyrics) {
        if (!hasLyrics) showLyrics = false
    }
    LaunchedEffect(showLyrics, hasLyrics) {
        onLyricsActiveChanged(showLyrics && hasLyrics)
    }
    DisposableEffect(Unit) {
        onDispose {
            onLyricsActiveChanged(false)
        }
    }

    val durationMs = media.durationMs.coerceAtLeast(1L)
    val remoteProgress = (media.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    LaunchedEffect(remoteProgress, isScrubbing) {
        if (!isScrubbing) {
            scrubProgress = remoteProgress
        }
    }

    val cookieMorph = rememberCookieToCircleMorph()
    val playPauseInteraction = remember { MutableInteractionSource() }
    val cookieSparkleRipple = rememberGeminiSparkleRipple(color = Color.White.copy(alpha = 0.82f), bounded = true)
    val isPlayPausePressed by playPauseInteraction.collectIsPressedAsState()
    val targetMorphProgress = when {
        !media.isPlaying -> 1f
        isPlayPausePressed -> 0.56f
        else -> 0f
    }
    val cookieStateMorph by animateFloatAsState(
        targetValue = targetMorphProgress,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "cookieStateMorph",
    )
    val cookiePressScale by animateFloatAsState(
        targetValue = if (isPlayPausePressed && interactionsEnabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 880f),
        label = "cookiePressScale",
    )

    val showAlbumGlow = (ExpandedMediaGlowEffect.ALBUM_ART_RING in expandedMediaGlowEffects) &&
        media.isPlaying &&
        (!enableAlbumSharedTransition || !sharedTransitionScope.isTransitionActive)
    val albumGlowAlphaState = animateFloatAsState(
        targetValue = if (showAlbumGlow) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "albumGlowAlpha",
    )

    val lyricsActive = showLyrics && hasLyrics
    val landscapeLyricsMorph by animateFloatAsState(
        targetValue = if (isLandscape && lyricsActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
        label = "landscapeLyricsMorph",
    )
    val landscapeArtSizeDp by animateDpAsState(
        targetValue = if (isLandscape && lyricsActive) 48.dp else 96.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
        label = "landscapeArtSize",
    )
    val landscapeArtCornerDp by animateDpAsState(
        targetValue = if (isLandscape && lyricsActive) 12.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
        label = "landscapeArtCorner",
    )

    val density = LocalDensity.current.density

    with(sharedTransitionScope) {
        val artSizeDp = if (isLandscape) landscapeArtSizeDp else 58.dp
        val artCornerDp = if (isLandscape) landscapeArtCornerDp else 14.dp
        val artBaseMod = if (isActiveSharedPage && enableAlbumSharedTransition) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "capsule_icon"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.80f, stiffness = 395f) },
                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(artCornerDp)),
            )
        } else {
            Modifier
        }

        val artFrameInsetDp by animateDpAsState(
            targetValue = if (showAlbumGlow) 3.dp else 0.dp,
            animationSpec = tween(durationMillis = 260),
            label = "albumFrameInset",
        )
        val innerArtCornerDp = (artCornerDp - artFrameInsetDp).coerceAtLeast(10.dp)

        // Zero-allocation AGSL rotating album glow frame
        val albumArtworkBox: @Composable () -> Unit = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(artSizeDp)
                    .graphicsLayer {
                        val live = isActivePage && beatEnvelope.isAudioLive && media.isPlaying
                        val pulseScale = if (live) 1f + beatEnvelope.beatPulse * 0.032f else 1f
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .drawWithCache {
                        val ringBrush = ShaderBrush(albumGlowShader)
                        onDrawBehind {
                            val glowAlpha = albumGlowAlphaState.value
                            if (glowAlpha <= 0.02f) return@onDrawBehind
                            val live = isActivePage && beatEnvelope.isAudioLive && media.isPlaying
                            val pulse = if (live) beatEnvelope.beatPulse else 0f
                            val bass = if (live) beatEnvelope.bass else 0f
                            val energy = if (live) beatEnvelope.energy else 0f
                            val drive = if (live) {
                                (pulse * 0.56f + bass * 0.30f + energy * 0.18f).coerceIn(0f, 1f)
                            } else {
                                val breath = 0.5f + 0.5f * sin(beatEnvelope.moodFlowTime * 1.9f)
                                0.25f + 0.24f * breath
                            }
                            AlbumGlowRingShader.updateUniforms(
                                shader = albumGlowShader,
                                widthPx = size.width,
                                heightPx = size.height,
                                cornerRadiusPx = artCornerDp.value * density,
                                strokeWidthPx = (1.65f + drive * 1.15f) * density,
                                angleRad = beatEnvelope.albumGlowAngleDeg * (PI.toFloat() / 180f),
                                drive = drive,
                                beatPulse = pulse,
                                alpha = glowAlpha,
                                colorA = primaryColor,
                                colorB = secondaryColor,
                            )
                            drawRect(brush = ringBrush)
                        }
                    }
                    .clip(RoundedCornerShape(artCornerDp))
                    .clickable(enabled = interactionsEnabled) {
                        haptics.click()
                        onOpenMediaApp()
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = artBaseMod
                        .fillMaxSize()
                        .padding(artFrameInsetDp)
                        .graphicsLayer {
                            val innerScale = if (showAlbumGlow) {
                                val live = isActivePage && beatEnvelope.isAudioLive && media.isPlaying
                                val innerDrive = if (live) {
                                    (beatEnvelope.beatPulse * 0.58f + beatEnvelope.bass * 0.34f).coerceIn(0f, 1f)
                                } else {
                                    0.25f
                                }
                                (0.972f + innerDrive * 0.028f).coerceIn(0.968f, 1f)
                            } else {
                                1f
                            }
                            scaleX = innerScale
                            scaleY = innerScale
                        }
                        .clip(RoundedCornerShape(innerArtCornerDp))
                        .background(primaryColor.copy(alpha = 0.22f))
                        .drawWithContent {
                            drawContent()
                            val glowAlpha = albumGlowAlphaState.value
                            if (glowAlpha > 0.02f) {
                                val live = isActivePage && beatEnvelope.isAudioLive && media.isPlaying
                                val innerDrive = if (live) beatEnvelope.beatPulse * 0.65f + beatEnvelope.bass * 0.35f else 0.25f
                                val sheenAlpha = ((0.10f + innerDrive * 0.22f) * glowAlpha).coerceIn(0f, 0.34f)
                                val sheenStroke = 1.dp.toPx()
                                val halfSheen = sheenStroke * 0.5f
                                val sheenCorner = (innerArtCornerDp.toPx() - halfSheen).coerceAtLeast(1f)
                                drawRoundRect(
                                    color = Color.White.copy(alpha = sheenAlpha),
                                    topLeft = Offset(halfSheen, halfSheen),
                                    size = Size(
                                        (size.width - sheenStroke).coerceAtLeast(1f),
                                        (size.height - sheenStroke).coerceAtLeast(1f),
                                    ),
                                    cornerRadius = CornerRadius(sheenCorner, sheenCorner),
                                    style = Stroke(width = sheenStroke),
                                )
                            }
                        },
                ) {
                    if (artworkBitmap != null) {
                        Image(
                            bitmap = artworkBitmap,
                            contentDescription = stringResource(R.string.desc_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = stringResource(R.string.desc_album_art),
                            tint = primaryColor,
                            modifier = Modifier.size(if (isLandscape) 40.dp else 28.dp),
                        )
                    }
                }
            }
        }

        val seekbarBlock: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (enableWavySeekbar) {
                    WavyMediaSlider(
                        value = scrubProgress,
                        isPlaying = media.isPlaying,
                        activeColor = primaryColor,
                        inactiveColor = Color.White.copy(alpha = 0.24f),
                        beatEnvelope = beatEnvelope,
                        enabled = interactionsEnabled,
                        onValueChange = { next ->
                            isScrubbing = true
                            scrubProgress = next
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onUserInteraction()
                            onSeekTo((scrubProgress * durationMs).toLong())
                        },
                        onInteraction = onUserInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    )
                } else {
                    CapsuleSlider(
                        value = scrubProgress,
                        onValueChange = { next ->
                            isScrubbing = true
                            scrubProgress = next
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onUserInteraction()
                            onSeekTo((scrubProgress * durationMs).toLong())
                        },
                        enabled = interactionsEnabled,
                        onInteraction = onUserInteraction,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = primaryColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val displayedMs = (scrubProgress * durationMs).toLong()
                    Text(
                        text = formatDuration(displayedMs),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                    )
                    Text(
                        text = formatDuration(media.durationMs),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                    )
                }
            }
        }

        val transportRow: @Composable () -> Unit = {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val expressiveTransportShapes = capsuleExpressiveIconButtonShapes(
                    restRadius = 22.dp,
                    pressedRadius = 10.dp,
                )
                val transportColors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.White.copy(alpha = 0.12f),
                    contentColor = Color.White,
                )

                FilledTonalIconButton(
                    enabled = interactionsEnabled,
                    onClick = {
                        haptics.click()
                        onUserInteraction()
                        onSkipPrevious()
                    },
                    shapes = expressiveTransportShapes,
                    colors = transportColors,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.desc_skip_previous),
                        modifier = Modifier.size(26.dp),
                    )
                }

                // M3 Expressive rotating 7-sided cookie morphing into Circle with Gemini sparkle ripple
                val liveCookieShape = MorphingCookieShape(morph = cookieMorph, progress = cookieStateMorph)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(54.dp)
                        .graphicsLayer {
                            val live = isActivePage && beatEnvelope.isAudioLive && media.isPlaying
                            val beatScale = if (live) {
                                1f + beatEnvelope.beatPulse * 0.032f + beatEnvelope.bass * 0.015f
                            } else {
                                1f
                            }
                            val combined = cookiePressScale * beatScale
                            scaleX = combined
                            scaleY = combined
                        }
                        .clip(liveCookieShape)
                        .clickable(
                            enabled = interactionsEnabled,
                            interactionSource = playPauseInteraction,
                            indication = cookieSparkleRipple,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                onTogglePlayPause()
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                rotationZ = beatEnvelope.cookieAngleDeg
                            }
                            .clip(liveCookieShape)
                            .background(Color.White),
                    )
                    AnimatedContent(
                        targetState = media.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(170)) + scaleIn(initialScale = 0.72f, animationSpec = tween(170))) togetherWith
                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.72f, animationSpec = tween(110)))
                        },
                        label = "mediaPlayPauseGlyph",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.desc_play_pause),
                            tint = Color.Black,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                FilledTonalIconButton(
                    enabled = interactionsEnabled,
                    onClick = {
                        haptics.click()
                        onUserInteraction()
                        onSkipNext()
                    },
                    shapes = expressiveTransportShapes,
                    colors = transportColors,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.desc_skip_next),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        Column(
            verticalArrangement = if (isLandscape) Arrangement.Top else Arrangement.SpaceBetween,
            horizontalAlignment = if (isLandscape) Alignment.CenterHorizontally else Alignment.Start,
            modifier = modifier
                .fillMaxSize()
                .padding(
                    start = (contentPaddingDp + startClearanceDp).dp,
                    end = (contentPaddingDp + endClearanceDp).dp,
                    top = topClearanceDp.dp,
                    bottom = bottomClearanceDp.dp,
                ),
        ) {
            if (isLandscape) {
                val centerWeight = (1f - landscapeLyricsMorph).coerceAtLeast(0f)
                if (centerWeight > 0.005f) {
                    Spacer(modifier = Modifier.weight(centerWeight))
                }

                if (lyricsActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .capsuleEnterReveal(tier = 0),
                    ) {
                        albumArtworkBox()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = interactionsEnabled) {
                                    haptics.click()
                                    onOpenMediaApp()
                                },
                        ) {
                            Text(
                                text = media.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (media.artist.isNotBlank()) {
                                Text(
                                    text = media.artist,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        CapsuleExpressiveSurface(
                            enabled = interactionsEnabled,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                onTogglePlayPause()
                            },
                            restCornerDp = 18f,
                            pressedCornerDp = 9f,
                            backgroundColor = Color.White,
                            rippleColor = Color.Black,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.desc_play_pause),
                                tint = Color.Black,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .capsuleEnterReveal(tier = 0),
                    ) {
                        albumArtworkBox()
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = interactionsEnabled) {
                                    haptics.click()
                                    onOpenMediaApp()
                                },
                        ) {
                            Text(
                                text = media.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (media.artist.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = media.artist,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height((14f - 8f * landscapeLyricsMorph).dp))
                Box(modifier = Modifier.capsuleEnterReveal(tier = 1)) {
                    seekbarBlock()
                }

                if (landscapeLyricsMorph > 0.02f && hasLyrics) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight((landscapeLyricsMorph * 2.2f).coerceAtLeast(0.01f))
                            .graphicsLayer { alpha = landscapeLyricsMorph }
                            .padding(top = 6.dp),
                    ) {
                        MediaSyncedLyricsPane(
                            lyrics = media.lyrics,
                            positionMs = media.positionMs,
                            durationMs = durationMs,
                            isPlaying = media.isPlaying,
                            primaryColor = primaryColor,
                            beatEnvelope = beatEnvelope,
                            interactionsEnabled = interactionsEnabled && lyricsActive,
                            onUserInteraction = onUserInteraction,
                            onSeekTo = onSeekTo,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !lyricsActive,
                    enter = expandVertically(spring(dampingRatio = 0.84f, stiffness = 360f)) + fadeIn(tween(200)),
                    exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 400f)) + fadeOut(tween(140)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .capsuleEnterReveal(tier = 2),
                    ) {
                        transportRow()
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (lyricsActive) 8.dp else 14.dp)
                        .capsuleEnterReveal(tier = 2),
                ) {
                    MediaSleepTimerChip(
                        sleepTimer = sleepTimer,
                        primaryColor = primaryColor,
                        interactionsEnabled = interactionsEnabled,
                        onUserInteraction = onUserInteraction,
                        onStartSleepTimer = onStartSleepTimer,
                        onCancelSleepTimer = onCancelSleepTimer,
                    )
                    if (hasLyrics) {
                        CapsuleExpressiveSurface(
                            enabled = interactionsEnabled,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                showLyrics = !showLyrics
                            },
                            restCornerDp = 14f,
                            pressedCornerDp = 7f,
                            backgroundColor = if (showLyrics) primaryColor else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = stringResource(R.string.desc_toggle_lyrics),
                                    tint = if (showLyrics) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    if (media.audioOutputLabel.isNotBlank()) {
                        CapsuleExpressiveSurface(
                            enabled = interactionsEnabled,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                onOpenAudioOutput()
                            },
                            restCornerDp = 14f,
                            pressedCornerDp = 7f,
                            backgroundColor = primaryColor.copy(alpha = 0.22f),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    imageVector = outputIconForKind(media.audioOutputKind),
                                    contentDescription = stringResource(R.string.desc_audio_output),
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = media.audioOutputLabel,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (centerWeight > 0.005f) {
                    Spacer(modifier = Modifier.weight(centerWeight))
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .capsuleEnterReveal(tier = 0),
                ) {
                    albumArtworkBox()

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = interactionsEnabled) {
                                haptics.click()
                                onOpenMediaApp()
                            },
                    ) {
                        Text(
                            text = media.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (media.artist.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = media.artist,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    MediaSleepTimerChip(
                        sleepTimer = sleepTimer,
                        primaryColor = primaryColor,
                        interactionsEnabled = interactionsEnabled,
                        onUserInteraction = onUserInteraction,
                        onStartSleepTimer = onStartSleepTimer,
                        onCancelSleepTimer = onCancelSleepTimer,
                    )

                    if (hasLyrics) {
                        Spacer(modifier = Modifier.width(6.dp))
                        CapsuleExpressiveSurface(
                            enabled = interactionsEnabled,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                showLyrics = !showLyrics
                            },
                            restCornerDp = 14f,
                            pressedCornerDp = 7f,
                            backgroundColor = if (showLyrics) primaryColor else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = stringResource(R.string.desc_toggle_lyrics),
                                tint = if (showLyrics) Color.Black else Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    if (media.audioOutputLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        CapsuleExpressiveSurface(
                            enabled = interactionsEnabled,
                            onClick = {
                                haptics.click()
                                onUserInteraction()
                                onOpenAudioOutput()
                            },
                            restCornerDp = 14f,
                            pressedCornerDp = 7f,
                            backgroundColor = primaryColor.copy(alpha = 0.22f),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) {
                                Icon(
                                    imageVector = outputIconForKind(media.audioOutputKind),
                                    contentDescription = stringResource(R.string.desc_audio_output),
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = media.audioOutputLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = lyricsActive,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "mediaLyricsToggle",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { showingLyrics ->
                    if (showingLyrics) {
                        MediaSyncedLyricsPane(
                            lyrics = media.lyrics,
                            positionMs = media.positionMs,
                            durationMs = durationMs,
                            isPlaying = media.isPlaying,
                            primaryColor = primaryColor,
                            beatEnvelope = beatEnvelope,
                            interactionsEnabled = interactionsEnabled,
                            onUserInteraction = onUserInteraction,
                            onSeekTo = onSeekTo,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp)
                                .capsuleEnterReveal(tier = 1),
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp),
                        ) {
                            Box(modifier = Modifier.capsuleEnterReveal(tier = 1)) {
                                seekbarBlock()
                            }
                            Box(modifier = Modifier.capsuleEnterReveal(tier = 2)) {
                                transportRow()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaSleepTimerChip(
    modifier: Modifier = Modifier,
    sleepTimer: SleepTimerState,
    primaryColor: Color,
    interactionsEnabled: Boolean,
    onUserInteraction: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
) {
    val localHaptics = LocalHapticFeedback.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var justTurnedOff by remember { mutableStateOf(false) }

    LaunchedEffect(sleepTimer.isActive) {
        if (sleepTimer.isActive) {
            justTurnedOff = false
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1.seconds)
            }
        }
    }
    LaunchedEffect(justTurnedOff) {
        if (justTurnedOff) {
            delay(1200.milliseconds)
            justTurnedOff = false
        }
    }

    val remainingMinutes = if (sleepTimer.isActive && sleepTimer.endsAtEpochMs > 0L) {
        ceil(((sleepTimer.endsAtEpochMs - nowMs).coerceAtLeast(1L)) / 60_000.0).toInt()
    } else {
        sleepTimer.totalDurationMinutes
    }

    CapsuleExpressiveSurface(
        enabled = interactionsEnabled,
        onClick = {
            onUserInteraction()
            when {
                !sleepTimer.isActive -> {
                    localHaptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    justTurnedOff = false
                    onStartSleepTimer(15)
                }
                sleepTimer.totalDurationMinutes == 15 -> {
                    localHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onStartSleepTimer(30)
                }
                sleepTimer.totalDurationMinutes == 30 -> {
                    localHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onStartSleepTimer(60)
                }
                else -> {
                    localHaptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                    justTurnedOff = true
                    onCancelSleepTimer()
                }
            }
        },
        restCornerDp = 14f,
        pressedCornerDp = 7f,
        backgroundColor = if (sleepTimer.isActive) primaryColor else Color.White.copy(alpha = 0.14f),
        modifier = modifier.height(28.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = stringResource(R.string.label_sleep_timer),
                tint = if (sleepTimer.isActive) Color.Black else Color.White,
                modifier = Modifier.size(13.dp),
            )
            if (sleepTimer.isActive) {
                Text(
                    text = "${remainingMinutes}m",
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            } else if (justTurnedOff) {
                Text(
                    text = stringResource(R.string.label_sleep_off),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun outputIconForKind(kind: MediaOutputKind): ImageVector = when (kind) {
    MediaOutputKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    MediaOutputKind.WIRED -> Icons.Rounded.Headphones
    MediaOutputKind.CAST -> Icons.Rounded.Cast
    MediaOutputKind.SPEAKER,
    MediaOutputKind.UNKNOWN,
    -> Icons.Rounded.Speaker
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

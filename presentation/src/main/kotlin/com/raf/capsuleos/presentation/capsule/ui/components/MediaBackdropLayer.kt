package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.presentation.capsule.ui.CapsuleBeatEnvelopeState
import com.raf.capsuleos.presentation.common.rememberCachedBlurredImageBitmap
import com.raf.capsuleos.presentation.shader.MusicWaveShader

/**
 * Full-bleed cropped & blurred media backdrop with crossfade, multi-session parallax, and
 * audio-synced AGSL aurora waves + expanding beat shockwaves. All 120 Hz beat and clock reads
 * occur exclusively inside `graphicsLayer` and `drawWithCache` for zero recompositions.
 *
 * @param modifier Applied to the backdrop root box.
 * @param media Active media session displayed behind the expanded player card.
 * @param beatEnvelope Unified zero-recomposition frame clock and audio envelope.
 * @param mediaAnimationColorMode Color source (`ALBUM_COLOR` or `PRIMARY_COLOR`).
 * @param isVerticalParallax True in landscape vertical pager mode.
 * @param parallaxOffsetProvider Deferred scroll parallax offset in pixels.
 */
@Composable
fun MediaBackdropLayer(
    modifier: Modifier = Modifier,
    media: CapsuleContent.Media,
    beatEnvelope: CapsuleBeatEnvelopeState,
    mediaAnimationColorMode: MediaAnimationColorMode = MediaAnimationColorMode.ALBUM_COLOR,
    isVerticalParallax: Boolean = false,
    parallaxOffsetProvider: () -> Float = { 0f },
) {
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeTertiary = MaterialTheme.colorScheme.tertiary

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = media,
            contentKey = { "${it.sessionTokenKey}:${it.title}:${it.artist}:${it.primaryColorArgb}:${mediaAnimationColorMode.name}" },
            transitionSpec = {
                fadeIn(animationSpec = tween(durationMillis = 360)) togetherWith
                    fadeOut(animationSpec = tween(durationMillis = 280))
            },
            label = "mediaBackdropCrossfade",
            modifier = Modifier.fillMaxSize(),
        ) { targetMedia ->
            val (targetPrimary, targetSecondary) = resolveMediaAnimationColors(
                media = targetMedia,
                colorMode = mediaAnimationColorMode,
                themePrimary = themePrimary,
                themeTertiary = themeTertiary,
            )
            val blurredBitmap = rememberCachedBlurredImageBitmap(targetMedia.artworkBytes)
            if (blurredBitmap != null) {
                Image(
                    bitmap = blurredBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val live = beatEnvelope.isAudioLive && targetMedia.isPlaying
                            val beatScaleBoost = if (live) beatEnvelope.beatPulse * 0.018f + beatEnvelope.bass * 0.010f else 0f
                            val beatAlphaBoost = if (live) beatEnvelope.beatPulse * 0.045f + beatEnvelope.energy * 0.025f else 0f
                            alpha = (0.58f + beatAlphaBoost).coerceAtMost(0.68f)
                            val s = 1.16f + beatScaleBoost
                            scaleX = s
                            scaleY = s
                            val p = parallaxOffsetProvider()
                            if (isVerticalParallax) translationY = p else translationX = p
                        },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val live = beatEnvelope.isAudioLive && targetMedia.isPlaying
                            val beatScaleBoost = if (live) beatEnvelope.beatPulse * 0.018f + beatEnvelope.bass * 0.010f else 0f
                            val s = 1.16f + beatScaleBoost
                            scaleX = s
                            scaleY = s
                            val p = parallaxOffsetProvider()
                            if (isVerticalParallax) translationY = p else translationX = p
                        }
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    targetPrimary.copy(alpha = 0.34f),
                                    targetSecondary.copy(alpha = 0.44f),
                                ),
                            ),
                        ),
                )
            }
        }

        MediaWaveShimmerOverlay(
            media = media,
            beatEnvelope = beatEnvelope,
            mediaAnimationColorMode = mediaAnimationColorMode,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun MediaWaveShimmerOverlay(
    modifier: Modifier = Modifier,
    media: CapsuleContent.Media,
    beatEnvelope: CapsuleBeatEnvelopeState,
    mediaAnimationColorMode: MediaAnimationColorMode,
) {
    val (resolvedPrimary, resolvedSecondary) = resolveMediaAnimationColors(
        media = media,
        colorMode = mediaAnimationColorMode,
        themePrimary = MaterialTheme.colorScheme.primary,
        themeTertiary = MaterialTheme.colorScheme.tertiary,
    )
    val primaryColor by animateColorAsState(
        targetValue = resolvedPrimary,
        animationSpec = tween(durationMillis = 380),
        label = "mediaBackdropPrimary",
    )
    val secondaryColor by animateColorAsState(
        targetValue = resolvedSecondary,
        animationSpec = tween(durationMillis = 380),
        label = "mediaBackdropSecondary",
    )
    val waveActivity by animateFloatAsState(
        targetValue = if (media.isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "mediaBackdropWaveActivity",
    )
    val waveShader = remember { MusicWaveShader.create() }

    Box(
        modifier = modifier
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.42f),
                        Color.Black.copy(alpha = 0.10f),
                    ),
                ),
            )
            .drawWithCache {
                val brush = ShaderBrush(waveShader)
                onDrawBehind {
                    val live = beatEnvelope.isAudioLive && media.isPlaying
                    MusicWaveShader.updateUniforms(
                        shader = waveShader,
                        widthPx = size.width,
                        heightPx = size.height,
                        timeSeconds = beatEnvelope.moodFlowTime,
                        waveActivity = waveActivity,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        bass = if (live) beatEnvelope.bass else 0f,
                        mid = if (live) beatEnvelope.mid else 0f,
                        high = if (live) beatEnvelope.high else 0f,
                        mood = if (live) beatEnvelope.mood else if (media.isPlaying) 0.25f else 0f,
                        beatPulse = if (live) beatEnvelope.beatPulse else 0f,
                        beatRipple = if (live) beatEnvelope.beatRippleProgress else 0f,
                        beatRippleStrength = if (live) beatEnvelope.beatRippleStrength else 0f,
                    )
                    drawRect(brush = brush)
                }
            },
    )
}

internal fun resolveMediaAnimationColors(
    media: CapsuleContent.Media,
    colorMode: MediaAnimationColorMode,
    themePrimary: Color,
    themeTertiary: Color,
): Pair<Color, Color> = when (colorMode) {
    MediaAnimationColorMode.ALBUM_COLOR -> Color(media.primaryColorArgb) to Color(media.secondaryColorArgb)
    MediaAnimationColorMode.PRIMARY_COLOR -> themePrimary to themeTertiary
}

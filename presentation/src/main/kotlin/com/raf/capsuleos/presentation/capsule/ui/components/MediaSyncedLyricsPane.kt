package com.raf.capsuleos.presentation.capsule.ui.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raf.capsuleos.domain.model.LrcLyricsParser
import com.raf.capsuleos.domain.model.LyricLine
import com.raf.capsuleos.presentation.capsule.ui.CapsuleBeatEnvelopeState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * Depth-focused synced lyrics list with distance-based scale/alpha falloff, soft top/bottom edge
 * fades, and subtle beat-reactive active-line highlight drawn without recomposition churn.
 *
 * @param modifier Applied to the clipped lyrics viewport.
 * @param lyrics Parsed LRC or plain-text lyric lines.
 * @param positionMs Current media playback position in milliseconds.
 * @param durationMs Total media track duration in milliseconds.
 * @param isPlaying True while playback advances the active lyric line.
 * @param primaryColor Accent color highlighting the active line.
 * @param beatEnvelope Unified zero-recomposition frame clock and audio envelope.
 * @param interactionsEnabled True when tap-to-seek and manual scrolling are enabled.
 * @param onUserInteraction Resets card auto-collapse timers.
 * @param onSeekTo Seeks playback to the tapped lyric line's timestamp.
 */
@Composable
fun MediaSyncedLyricsPane(
    modifier: Modifier = Modifier,
    lyrics: List<LyricLine>,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    primaryColor: Color,
    beatEnvelope: CapsuleBeatEnvelopeState,
    interactionsEnabled: Boolean,
    onUserInteraction: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val topPeekPx = remember(density) { with(density) { 26.dp.roundToPx() } }
    var livePositionMs by remember(lyrics) { mutableLongStateOf(positionMs) }
    var hasInitialSynced by remember(lyrics) { mutableStateOf(false) }
    var isManualBrowsePaused by remember(lyrics) { mutableStateOf(false) }

    LaunchedEffect(positionMs, durationMs, isPlaying) {
        livePositionMs = positionMs
        if (!isPlaying) return@LaunchedEffect
        val anchorElapsedMs = SystemClock.elapsedRealtime()
        while (true) {
            delay(100.milliseconds)
            val delta = SystemClock.elapsedRealtime() - anchorElapsedMs
            livePositionMs = (positionMs + delta).coerceAtMost(durationMs)
        }
    }

    val activeIdx = remember(lyrics, livePositionMs) {
        LrcLyricsParser.activeLineIndex(lyrics, livePositionMs + 220L)
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            isManualBrowsePaused = true
            onUserInteraction()
        } else if (isManualBrowsePaused) {
            delay(2_200.milliseconds)
            isManualBrowsePaused = false
            if (activeIdx >= 0) {
                listState.animateScrollToItem(index = activeIdx, scrollOffset = -topPeekPx)
            }
        }
    }

    LaunchedEffect(activeIdx, isManualBrowsePaused) {
        if (activeIdx < 0) return@LaunchedEffect
        if (!hasInitialSynced) {
            hasInitialSynced = true
            listState.scrollToItem(index = activeIdx, scrollOffset = -topPeekPx)
        } else if (!isManualBrowsePaused && !listState.isScrollInProgress) {
            listState.animateScrollToItem(index = activeIdx, scrollOffset = -topPeekPx)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.28f)),
    ) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(lyrics) { index, line ->
                val isSynced = line.timestampMs >= 0L
                val isActive = isSynced && index == activeIdx
                val distance = if (isSynced && activeIdx >= 0) abs(index - activeIdx) else 1
                val targetScale = when {
                    isActive -> 1.03f
                    distance == 1 -> 0.96f
                    else -> 0.92f
                }
                val targetAlpha = when {
                    isActive -> 1f
                    !isSynced -> 0.86f
                    distance == 1 -> 0.62f
                    index < activeIdx -> 0.34f
                    else -> 0.44f
                }
                val scale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                    label = "lyricLineScale",
                )
                val lineAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(durationMillis = 220),
                    label = "lyricLineAlpha",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.92f),
                    animationSpec = tween(durationMillis = 200),
                    label = "lyricLineColor",
                )

                Text(
                    text = line.text,
                    color = textColor,
                    fontSize = if (isActive) 14.sp else 12.sp,
                    lineHeight = if (isActive) 19.sp else 16.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = scale
                            scaleY = scale
                            alpha = lineAlpha
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .drawBehind {
                            if (isActive) {
                                val pulse = if (beatEnvelope.isAudioLive && isPlaying) {
                                    beatEnvelope.beatPulse * 0.14f
                                } else {
                                    0f
                                }
                                drawRoundRect(
                                    color = primaryColor.copy(alpha = (0.16f + pulse).coerceAtMost(0.32f)),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                )
                            }
                        }
                        .let { base ->
                            if (isSynced && interactionsEnabled) {
                                base.clickable {
                                    isManualBrowsePaused = false
                                    livePositionMs = line.timestampMs
                                    onUserInteraction()
                                    onSeekTo(line.timestampMs)
                                }
                            } else {
                                base
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }

        // Soft top & bottom depth fade overlays
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(14.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.36f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(14.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.36f),
                    ),
                ),
        )
    }
}

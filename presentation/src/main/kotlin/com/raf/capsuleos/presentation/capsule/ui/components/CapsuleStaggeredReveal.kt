package com.raf.capsuleos.presentation.capsule.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Applies a subtle staggered Gemini-style entering settle (`alpha 0 -> 1` and slight upward
 * translation) exclusively in the draw/graphicsLayer phase so expanded card interiors arrive in
 * choreographed tiers (`0` = header/art, `1` = body/slider, `2` = controls/actions) with zero
 * layout churn.
 *
 * @param tier Stagger order (`0`, `1`, `2`, ...); delayed by `tier * 28 ms`.
 * @param enabled When false, renders immediately at full opacity and resting offset.
 */
fun Modifier.capsuleEnterReveal(
    tier: Int,
    enabled: Boolean = true,
): Modifier = composed {
    if (!enabled) return@composed this
    val density = LocalDensity.current.density
    val safeTier = tier.coerceIn(0, 4)
    val startOffsetPx = (6f + safeTier * 3f) * density
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(startOffsetPx) }

    LaunchedEffect(safeTier) {
        if (safeTier > 0) {
            delay((safeTier * 28L).milliseconds)
        }
        val spec = spring<Float>(dampingRatio = 0.82f, stiffness = 440f)
        launch { alpha.animateTo(1f, spec) }
        offsetY.animateTo(0f, spec)
    }

    this.graphicsLayer {
        this.alpha = alpha.value.coerceIn(0f, 1f)
        this.translationY = offsetY.value
    }
}

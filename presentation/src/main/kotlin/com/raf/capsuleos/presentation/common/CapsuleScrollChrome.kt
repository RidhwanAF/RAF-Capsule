package com.raf.capsuleos.presentation.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Returns true once [scrollState] has moved below the top edge, driving the subtle top shadow gradient.
 */
@Composable
fun rememberIsScrolled(scrollState: ScrollState): Boolean {
    val scrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }
    return scrolled
}

/**
 * Returns true once [listState] has moved below the first item's top edge, driving the top shadow gradient.
 */
@Composable
fun rememberIsScrolled(listState: LazyListState): Boolean {
    val scrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    return scrolled
}

/**
 * Smoothly fading top scroll-edge shadow gradient matching the Behavior & Layout detail screen.
 * Fades completely away (`alpha = 0f`) when [isScrolled] is false.
 */
@Composable
fun ScrollTopShadowOverlay(
    modifier: Modifier = Modifier,
    isScrolled: Boolean,
    shadowHeight: Dp = 22.dp,
) {
    val topScrollShadowAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "capsuleTopScrollShadow",
    )
    if (topScrollShadowAlpha <= 0.01f) return
    val scrimColor = MaterialTheme.colorScheme.scrim
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(shadowHeight)
            .background(
                Brush.verticalGradient(
                    0.0f to scrimColor.copy(alpha = 0.14f * topScrollShadowAlpha),
                    0.45f to scrimColor.copy(alpha = 0.05f * topScrollShadowAlpha),
                    1.0f to Color.Transparent,
                ),
            ),
    )
}

/**
 * Viewport container that clips scrollable content to [clipShape] and overlays [ScrollTopShadowOverlay]
 * cleanly along the top edge whenever [isScrolled] is true.
 */
@Composable
fun ScrollShadowViewport(
    modifier: Modifier = Modifier,
    isScrolled: Boolean,
    clipShape: Shape = RectangleShape,
    shadowHeight: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.clip(clipShape),
    ) {
        content()
        ScrollTopShadowOverlay(
            isScrolled = isScrolled,
            shadowHeight = shadowHeight,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

/**
 * Centered indeterminate progress indicator paired with a short status [message] for async lists and dialogs.
 */
@Composable
fun CapsuleLoadingContent(
    modifier: Modifier = Modifier,
    message: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        CircularProgressIndicator(
            strokeWidth = 3.dp,
            modifier = Modifier.size(30.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

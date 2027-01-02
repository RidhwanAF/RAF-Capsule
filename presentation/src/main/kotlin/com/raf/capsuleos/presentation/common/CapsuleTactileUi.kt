package com.raf.capsuleos.presentation.common

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val RELEASE_HAPTIC_DEDUP_MS = 60L

/**
 * Tactile press/release feedback modifier driven by [interactionSource].
 *
 * Keeps pure Material 3 Expressive visuals (no custom rim border, raised shadow override, or
 * vertical drop) while providing single-source tactile feel: Compose `LocalHapticFeedback`
 * (`pressHaptic` on press down, `releaseConfirmHaptic` on confirm release, and
 * `releaseCancelHaptic` on drag-out cancel) plus a subtle bouncy spring scale compression.
 */
fun Modifier.tactilePress(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    enableHaptics: Boolean = true,
    pressHaptic: HapticFeedbackType? = HapticFeedbackType.VirtualKey,
    releaseConfirmHaptic: HapticFeedbackType? = HapticFeedbackType.GestureEnd,
    releaseCancelHaptic: HapticFeedbackType? = HapticFeedbackType.GestureEnd,
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val latestEnabled by rememberUpdatedState(enabled)
    val latestEnableHaptics by rememberUpdatedState(enableHaptics)
    val latestPressHaptic by rememberUpdatedState(pressHaptic)
    val latestReleaseConfirmHaptic by rememberUpdatedState(releaseConfirmHaptic)
    val latestReleaseCancelHaptic by rememberUpdatedState(releaseCancelHaptic)
    var lastPressHapticMs by remember { mutableLongStateOf(0L) }
    var lastReleaseHapticMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (!latestEnabled || !latestEnableHaptics) return@collect
            when (interaction) {
                is PressInteraction.Press -> {
                    lastPressHapticMs = SystemClock.uptimeMillis()
                    latestPressHaptic?.let { haptics.performHapticFeedback(it) }
                }
                is PressInteraction.Release -> {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastReleaseHapticMs >= RELEASE_HAPTIC_DEDUP_MS && now - lastPressHapticMs >= 35L) {
                        lastReleaseHapticMs = now
                        latestReleaseConfirmHaptic?.let { haptics.performHapticFeedback(it) }
                    }
                }
                is PressInteraction.Cancel -> {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastReleaseHapticMs >= RELEASE_HAPTIC_DEDUP_MS && now - lastPressHapticMs >= 35L) {
                        lastReleaseHapticMs = now
                        latestReleaseCancelHaptic?.let { haptics.performHapticFeedback(it) }
                    }
                }
            }
        }
    }

    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "tactilePress",
    )

    this.graphicsLayer {
        val scale = 1f - (1f - pressedScale) * pressProgress
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Material 3 [Switch] with tactile Compose haptics (`ToggleOn` / `ToggleOff`) and subtle spring press scale.
 */
@Composable
fun CapsuleHapticSwitch(
    modifier: Modifier = Modifier,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean = true,
    thumbContent: (@Composable () -> Unit)? = null,
    colors: SwitchColors = SwitchDefaults.colors(),
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "capsuleHapticSwitchScale",
    )

    Switch(
        checked = checked,
        onCheckedChange = if (onCheckedChange != null) {
            { next ->
                haptics.performHapticFeedback(
                    if (next) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                )
                onCheckedChange(next)
            }
        } else {
            null
        },
        enabled = enabled,
        thumbContent = thumbContent,
        colors = colors,
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
    )
}

/**
 * Native Material 3 [Button] with Expressive press-morphing shape and tactile press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tactileModifier = modifier.tactilePress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.97f,
    )
    if (shape != null) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            shapes = capsuleExpressiveButtonShapes(restRadius = 20.dp, pressedRadius = 10.dp),
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    }
}

/**
 * Native Material 3 [FilledTonalButton] with Expressive press-morphing shape and tactile press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileTonalButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tactileModifier = modifier.tactilePress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.97f,
    )
    if (shape != null) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    } else {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shapes = capsuleExpressiveButtonShapes(restRadius = 20.dp, pressedRadius = 10.dp),
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    }
}

/**
 * Native Material 3 [OutlinedButton] with Expressive press-morphing shape and tactile press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileOutlinedButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tactileModifier = modifier.tactilePress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.97f,
    )
    if (shape != null) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = colors,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shapes = capsuleExpressiveButtonShapes(restRadius = 20.dp, pressedRadius = 10.dp),
            colors = colors,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            modifier = tactileModifier,
            content = content,
        )
    }
}

/**
 * Native Material 3 [TextButton] with tactile press/release haptics and subtle spring scale.
 */
@Composable
fun CapsuleTactileTextButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        modifier = modifier.tactilePress(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = 0.96f,
        ),
        content = content,
    )
}

/**
 * Native Material 3 [IconButton] with Expressive press-morphing shape and tactile press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shapes = capsuleExpressiveIconButtonShapes(restRadius = 20.dp, pressedRadius = 10.dp),
        interactionSource = interactionSource,
        modifier = modifier.tactilePress(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = 0.93f,
        ),
        content = content,
    )
}

/**
 * Native Material 3 [FilledTonalIconButton] with Expressive press-morphing shape and single-source
 * tactile press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileFilledTonalIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    restRadius: Dp = 22.dp,
    pressedRadius: Dp = 10.dp,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shapes = capsuleExpressiveIconButtonShapes(restRadius = restRadius, pressedRadius = pressedRadius),
        interactionSource = interactionSource,
        modifier = modifier.tactilePress(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = 0.92f,
        ),
        content = content,
    )
}

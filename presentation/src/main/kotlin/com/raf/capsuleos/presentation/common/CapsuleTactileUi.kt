package com.raf.capsuleos.presentation.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tactile 3D push-down & spring-back modifier driven by [interactionSource].
 *
 * Applies crisp Compose `LocalHapticFeedback` (`VirtualKey` on press down, `GestureEnd` on release),
 * subtle vertical travel, compression scale, shadow elevation drop, and a soft top specular highlight
 * rim that fades as the control depresses into the surface.
 */
fun Modifier.tactile3dPress(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.945f,
    pressedTranslationYDp: Float = 2.5f,
    shadowElevationRestDp: Float = 0f,
    shadowElevationPressedDp: Float = 0f,
    cornerRadiusDp: Float = 20f,
    enableSpecularRim: Boolean = true,
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val isPressed by interactionSource.collectIsPressedAsState()
    var wasPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed, enabled) {
        if (!enabled) {
            wasPressed = false
            return@LaunchedEffect
        }
        if (isPressed && !wasPressed) {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        } else if (!isPressed && wasPressed) {
            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        }
        wasPressed = isPressed
    }

    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 860f),
        label = "tactile3dPress",
    )

    val rimShape = remember(cornerRadiusDp) { RoundedCornerShape(cornerRadiusDp.dp) }

    this
        .graphicsLayer {
            val scale = 1f - (1f - pressedScale) * pressProgress
            scaleX = scale
            scaleY = scale
            translationY = (pressedTranslationYDp * pressProgress).dp.toPx()
            val restElev = shadowElevationRestDp.dp.toPx()
            val pressedElev = shadowElevationPressedDp.dp.toPx()
            if (restElev > 0f || pressedElev > 0f) {
                shadowElevation = restElev + (pressedElev - restElev) * pressProgress
                shape = rimShape
                clip = false
            }
        }
        .then(
            if (enableSpecularRim) {
                Modifier.drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    val radiusPx = cornerRadiusDp.dp.toPx().coerceAtMost(size.minDimension * 0.5f)
                    val topAlpha = 0.22f * (1f - pressProgress)
                    val bottomAlpha = 0.16f * (1f - pressProgress)
                    if (topAlpha > 0.01f || bottomAlpha > 0.01f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = topAlpha),
                                0.45f to Color.Transparent,
                                1f to Color.Black.copy(alpha = bottomAlpha),
                            ),
                            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                            size = Size(
                                (size.width - strokePx).coerceAtLeast(1f),
                                (size.height - strokePx).coerceAtLeast(1f),
                            ),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = strokePx),
                        )
                    }
                }
            } else {
                Modifier
            },
        )
}

/**
 * Material 3 [Switch] with tactile Compose haptics (`ToggleOn` / `ToggleOff`) and subtle 3D press physics.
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
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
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
 * Material 3 [Button] with Expressive press-morphing shape, 3D depression physics, and press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(
        defaultElevation = 2.dp,
        pressedElevation = 0.dp,
    ),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tactileModifier = modifier.tactile3dPress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.95f,
        pressedTranslationYDp = 2.2f,
        shadowElevationRestDp = 3f,
        shadowElevationPressedDp = 0.5f,
        cornerRadiusDp = 20f,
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
 * Material 3 [FilledTonalButton] with Expressive press-morphing shape, 3D depression physics, and press/release haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleTactileTonalButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(
        defaultElevation = 1.5.dp,
        pressedElevation = 0.dp,
    ),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tactileModifier = modifier.tactile3dPress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.95f,
        pressedTranslationYDp = 2f,
        shadowElevationRestDp = 2f,
        shadowElevationPressedDp = 0.5f,
        cornerRadiusDp = 20f,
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
 * Material 3 [OutlinedButton] with Expressive press-morphing shape, 3D depression physics, and press/release haptics.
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
    val tactileModifier = modifier.tactile3dPress(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.955f,
        pressedTranslationYDp = 1.8f,
        cornerRadiusDp = 20f,
        enableSpecularRim = false,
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
 * Material 3 [TextButton] with tactile press/release haptics and soft scale compression.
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
        modifier = modifier.tactile3dPress(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = 0.94f,
            pressedTranslationYDp = 1.2f,
            enableSpecularRim = false,
        ),
        content = content,
    )
}

/**
 * Material 3 [IconButton] with tactile 3D depression physics and press/release haptics.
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
        modifier = modifier.tactile3dPress(
            interactionSource = interactionSource,
            enabled = enabled,
            pressedScale = 0.9f,
            pressedTranslationYDp = 1.5f,
            enableSpecularRim = false,
        ),
        content = content,
    )
}

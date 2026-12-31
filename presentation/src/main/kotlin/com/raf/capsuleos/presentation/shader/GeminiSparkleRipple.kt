package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.intellij.lang.annotations.Language

/**
 * AGSL GPU shader powering the Gemini sparkle touch ripple:
 * - Soft radial surface wash expanding outward from the exact touch coordinate.
 * - Feathered specular shock-ring crest catching organic value-noise micro-sparkles.
 * - Zero composition overhead via Compose [IndicationNodeFactory] + [DrawModifierNode].
 */
object GeminiSparkleRippleShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float2 uOrigin;
        uniform float uProgress;
        uniform float uAlpha;
        uniform float uTime;
        uniform float4 uColor;

        float hash21(float2 p) {
            p = fract(p * float2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            float2 u = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        half4 main(float2 fragCoord) {
            if (uAlpha <= 0.004 || uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }

            float maxR = length(max(uOrigin, uResolution - uOrigin)) + 10.0;
            float currentR = maxR * (0.06 + 0.94 * uProgress);
            float dist = length(fragCoord - uOrigin);

            // Soft radial fill inside the expanding wave
            float innerFill = smoothstep(currentR + 14.0, max(currentR - 36.0, 0.0), dist) * 0.16;

            // Specular luminous shock-ring crest
            float ringWidth = max(maxR * 0.14, 18.0);
            float ringDelta = (dist - currentR) / ringWidth;
            float ringCrest = exp(-ringDelta * ringDelta * 3.8) * 0.42;

            // Organic value-noise micro-sparkles concentrated along the expanding crest
            float nA = valueNoise(fragCoord * 0.11 + float2(uTime * 1.4, -uTime * 0.9));
            float nB = valueNoise(fragCoord * 0.23 - float2(uTime * 1.1, uTime * 1.7));
            float sparkleRaw = smoothstep(0.68, 0.95, nA * 0.55 + nB * 0.45);
            float crestBand = exp(-ringDelta * ringDelta * 2.2);
            float sparkles = sparkleRaw * crestBand * (1.0 - uProgress * 0.45) * 0.65;

            float lum = clamp((innerFill + ringCrest + sparkles) * uAlpha, 0.0, 0.85);
            float3 tint = mix(uColor.rgb, float3(0.96, 0.99, 1.0), clamp(sparkles * 1.2 + ringCrest * 0.4, 0.0, 0.85));
            return half4(tint * lum, lum);
        }
    """

    /** Creates a new [RuntimeShader] instance for Gemini sparkle ripples. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SOURCE)

    /** Updates uniform parameters before drawing the ripple overlay. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        originX: Float,
        originY: Float,
        progress: Float,
        alpha: Float,
        timeSeconds: Float,
        color: Color,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uOrigin", originX, originY)
        shader.setFloatUniform("uProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("uAlpha", alpha.coerceIn(0f, 1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uColor", color.red, color.green, color.blue, color.alpha)
    }
}

/**
 * Remembers a reusable [IndicationNodeFactory] rendering an AGSL Gemini sparkle ripple emanating
 * from the exact finger contact point with zero recompositions.
 *
 * @param color Base tint color blended with soft white-hot sparkles along the ripple crest.
 * @param bounded Whether to clip the ripple strictly to the component bounds.
 */
@Composable
fun rememberGeminiSparkleRipple(
    color: Color = Color.White,
    bounded: Boolean = true,
): IndicationNodeFactory = remember(color, bounded) {
    GeminiSparkleRippleIndication(color = color, bounded = bounded)
}

private data class GeminiSparkleRippleIndication(
    val color: Color,
    val bounded: Boolean,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        GeminiSparkleRippleNode(
            interactionSource = interactionSource,
            color = color,
            bounded = bounded,
        )
}

private class GeminiSparkleRippleNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val bounded: Boolean,
) : Modifier.Node(), DrawModifierNode {

    private val shader = GeminiSparkleRippleShader.create()
    private val brush = ShaderBrush(shader)
    private val progress = Animatable(0f)
    private val alpha = Animatable(0f)
    private var origin = Offset.Zero
    private var pressAnimJob: Job? = null
    private var fadeAnimJob: Job? = null
    private var startTimeNanos = System.nanoTime()

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        origin = interaction.pressPosition
                        startTimeNanos = System.nanoTime()
                        pressAnimJob?.cancel()
                        fadeAnimJob?.cancel()
                        progress.snapTo(0f)
                        alpha.snapTo(1f)
                        invalidateDraw()
                        pressAnimJob = coroutineScope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                            ) {
                                invalidateDraw()
                            }
                        }
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> {
                        fadeAnimJob?.cancel()
                        fadeAnimJob = coroutineScope.launch {
                            alpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 300),
                            ) {
                                invalidateDraw()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val currentAlpha = alpha.value
        if (currentAlpha <= 0.004f || size.width <= 1f || size.height <= 1f) return
        val elapsedSec = ((System.nanoTime() - startTimeNanos) / 1_000_000_000f).coerceAtLeast(0f)
        val drawRipple: () -> Unit = {
            GeminiSparkleRippleShader.updateUniforms(
                shader = shader,
                widthPx = size.width,
                heightPx = size.height,
                originX = origin.x.coerceIn(0f, size.width),
                originY = origin.y.coerceIn(0f, size.height),
                progress = progress.value,
                alpha = currentAlpha,
                timeSeconds = elapsedSec,
                color = color,
            )
            drawRect(brush = brush)
        }
        if (bounded) {
            clipRect { drawRipple() }
        } else {
            drawRipple()
        }
    }
}

package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.intellij.lang.annotations.Language
import kotlin.time.Duration.Companion.milliseconds

/**
 * AGSL GPU shader powering the Gemini sparkle touch ripple:
 * - Smooth radial wash expanding outward from the exact touch coordinate.
 * - Feathered specular shock-ring crest catching analytical circular dp-space micro-sparkles.
 * - `layout(color)` color-space conversion, strict `lo < hi` smoothsteps, and IGN dithering.
 */
object GeminiSparkleRippleShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float uDensity;
        uniform float2 uOrigin;
        uniform float uProgress;
        uniform float uAlpha;
        uniform float uTime;
        layout(color) uniform half4 uColor;

        float2 hash22(float2 p) {
            float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.xx + p3.yz) * p3.zy);
        }

        float dotNeuronLayer(float2 dpCoord, float cellDp, float coreRadiusDp, float timeSec, float speed) {
            float2 g = dpCoord / cellDp;
            float2 cellId = floor(g);
            float2 localDp = (fract(g) - 0.5) * cellDp;
            float2 rnd = hash22(cellId);
            float active = step(0.24, rnd.x);
            if (active < 0.5) return 0.0;
            float driftPhase = rnd.y * 6.2831853 + timeSec * speed;
            float2 jitterDp = ((rnd - 0.5) * 0.36 + float2(cos(driftPhase), sin(driftPhase * 0.83)) * 0.05) * cellDp;
            float d = length(localDp - jitterDp);
            float edgeFade = 1.0 - smoothstep(cellDp * 0.18, cellDp * 0.27, d);
            float core = 1.0 - smoothstep(coreRadiusDp * 0.35, coreRadiusDp * 1.15, d);
            float halo = exp(-(d * d) / max(coreRadiusDp * coreRadiusDp * 2.2, 0.1)) * 0.42;
            float twinkleWave = 0.5 + 0.5 * sin(timeSec * (1.8 + rnd.x * 1.3) + rnd.y * 6.2831853);
            float twinkle = 0.32 + 0.68 * (twinkleWave * twinkleWave);
            return (core * 0.85 + halo) * edgeFade * twinkle;
        }

        float ignDither(float2 fragCoord) {
            float n = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
            return (n - 0.5) / 255.0;
        }

        half4 main(float2 fragCoord) {
            if (uAlpha <= 0.004 || uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }

            float safeDensity = max(uDensity, 1.0);
            float2 dpCoord = fragCoord / safeDensity;
            float maxR = length(max(uOrigin, uResolution - uOrigin)) + 10.0;
            float currentR = maxR * (0.06 + 0.94 * uProgress);
            float dist = length(fragCoord - uOrigin);

            // Soft radial fill inside the expanding wave (strict lo < hi smoothstep)
            float innerFill = (1.0 - smoothstep(currentR - 42.0, currentR + 18.0, dist)) * 0.15;

            // Specular luminous shock-ring crest
            float ringWidth = max(maxR * 0.16, 20.0);
            float ringDelta = (dist - currentR) / ringWidth;
            float ringCrest = exp(-ringDelta * ringDelta * 3.4) * 0.38;

            // Crisp analytical circular micro-sparkles hugging the expanding wave crest
            float crestBand = exp(-ringDelta * ringDelta * 2.0);
            float sparkleField = 0.0;
            if (crestBand > 0.02) {
                float2 rotDp = float2(
                    dpCoord.x * 0.84 - dpCoord.y * 0.54,
                    dpCoord.x * 0.54 + dpCoord.y * 0.84
                ) + float2(13.7, 7.9);
                float dotsA = dotNeuronLayer(dpCoord, 7.5, 0.72, uTime, 0.85);
                float dotsB = dotNeuronLayer(rotDp, 10.5, 0.56, uTime + 2.9, 0.62);
                sparkleField = clamp(dotsA * 0.80 + dotsB * 0.65, 0.0, 1.0);
            }
            float sparkles = sparkleField * crestBand * (1.0 - uProgress * 0.38) * 0.68;

            float rawAlpha = clamp((innerFill + ringCrest + sparkles) * uAlpha, 0.0, 0.82);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 baseColor = float3(uColor.rgb);
            float3 tint = mix(baseColor, float3(0.97, 0.99, 1.0), clamp(sparkles * 1.15 + ringCrest * 0.36, 0.0, 0.85));
            float d = ignDither(fragCoord);
            float finalA = clamp(rawAlpha + d, 0.0, 1.0);
            float3 finalRgb = clamp(tint * rawAlpha + d, float3(0.0), float3(finalA));
            return half4(half3(finalRgb), half(finalA));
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
        density: Float = 3f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uDensity", density.coerceAtLeast(1f))
        shader.setFloatUniform("uOrigin", originX, originY)
        shader.setFloatUniform("uProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("uAlpha", alpha.coerceIn(0f, 1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setColorUniform("uColor", color.toArgb())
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
    private val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    private var origin = Offset.Zero
    private var pressAnimJob: Job? = null
    private var alphaAnimJob: Job? = null
    private var twinkleLoopJob: Job? = null
    private var startTimeNanos = System.nanoTime()

    private fun startTwinkleLoop() {
        twinkleLoopJob?.cancel()
        twinkleLoopJob = coroutineScope.launch {
            while (isActive) {
                withFrameNanos {
                    invalidateDraw()
                }
            }
        }
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        origin = interaction.pressPosition
                        startTimeNanos = System.nanoTime()
                        pressAnimJob?.cancel()
                        alphaAnimJob?.cancel()
                        progress.snapTo(0f)
                        invalidateDraw()
                        startTwinkleLoop()
                        alphaAnimJob = coroutineScope.launch {
                            alpha.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing),
                            )
                        }
                        pressAnimJob = coroutineScope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 480, easing = emphasizedDecelerate),
                            )
                        }
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> {
                        alphaAnimJob?.cancel()
                        alphaAnimJob = coroutineScope.launch {
                            if (progress.value < 0.35f) {
                                delay(120.milliseconds)
                            }
                            alpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            )
                            twinkleLoopJob?.cancel()
                            twinkleLoopJob = null
                            invalidateDraw()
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
        val densityScale = density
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
                density = densityScale,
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

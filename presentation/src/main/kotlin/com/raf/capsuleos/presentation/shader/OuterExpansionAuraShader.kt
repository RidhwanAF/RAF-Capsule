package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.domain.model.AudioBeatState
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleUiState
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.ExpandedMediaGlowEffect
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.presentation.capsule.ui.components.capsuleBatteryAccentColor
import com.raf.capsuleos.presentation.capsule.ui.rememberCapsuleBeatEnvelope
import org.intellij.lang.annotations.Language

/**
 * AGSL shader rendering a fluid domain-warped Gemini outer phone-frame expansion aura with a
 * directional wavefront reveal curtain (`uRevealProgress`) anchored at the camera cutout origin.
 *
 * Replaces static grid stipples with organic value-noise plasma filaments, HDR-like bezel rim
 * luminance, and beat-synced crest sparkles concentrated strictly along the moving wavefront.
 */
object OuterExpansionAuraShader {

    @Language("AGSL")
    private const val SHADER_SRC = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uCornerRadius;
        uniform float uSpreadPx;
        uniform float uIntensity;
        uniform float uRevealProgress;
        uniform float2 uCutoutOrigin;
        uniform float uEdgeMode;
        uniform float uMood;
        uniform float uBeatPulse;
        uniform float uBeatRipple;
        uniform float4 uColorA;
        uniform float4 uColorB;

        float hash21(float2 p) {
            p = fract(p * float2(127.1, 311.7));
            p += dot(p, p + 34.12);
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
            if (uIntensity <= 0.004 || uRevealProgress <= 0.004 || uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }

            // Remap coordinates when anchored to LEFT (1.0) or RIGHT (2.0) bezel in Landscape
            float2 coord = fragCoord;
            float w = uResolution.x;
            float h = uResolution.y;
            float2 originNorm = uCutoutOrigin;
            if (uEdgeMode > 0.5 && uEdgeMode < 1.5) {
                coord = float2(fragCoord.y, fragCoord.x);
                w = uResolution.y;
                h = uResolution.x;
                originNorm = float2(uCutoutOrigin.y, uCutoutOrigin.x);
            } else if (uEdgeMode >= 1.5) {
                coord = float2(fragCoord.y, uResolution.x - fragCoord.x);
                w = uResolution.y;
                h = uResolution.x;
                originNorm = float2(uCutoutOrigin.y, 1.0 - uCutoutOrigin.x);
            }

            float u = clamp(coord.x / w, 0.0, 1.0);
            float v = clamp(coord.y / h, 0.0, 1.0);

            // Edge-to-interior fade: crisp at camera bezel, 100% transparent before opposite edge
            float vTopBoost = 1.0 - smoothstep(0.0, 0.96, v);
            float verticalMask = pow(clamp(vTopBoost, 0.0, 1.0), 1.45);
            if (verticalMask <= 0.002) {
                return half4(0.0);
            }

            // Physical rounded phone frame contour SDF
            float rTop = clamp(uCornerRadius, 8.0, min(w, h) * 0.48);
            float rBot = min(rTop * 0.85, h * 0.35);
            float2 halfSize = float2(w * 0.5, h * 0.5);
            float2 pBox = coord - halfSize;
            float rActive = (pBox.y < 0.0) ? rTop : rBot;
            float2 q = abs(pBox) - halfSize + float2(rActive, rActive);
            float sd = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rActive;
            if (sd > 1.5) {
                return half4(0.0);
            }
            float outerCornerMask = smoothstep(1.5, -0.5, sd);
            float dOuterEdge = max(-sd, 0.0);

            // Directional Gemini light curtain expanding outward from camera cutout origin
            float2 originPx = float2(clamp(originNorm.x, 0.0, 1.0) * w, clamp(originNorm.y, 0.0, 0.25) * h);
            float distFromCutout = length(coord - originPx);
            float maxDiag = length(float2(w, h));
            float revealRadius = uRevealProgress * maxDiag * 1.12;
            float curtainMask = (uRevealProgress >= 0.995)
                ? 1.0
                : smoothstep(revealRadius + 24.0, max(revealRadius - 96.0, 0.0), distFromCutout);
            float frontCrest = (uRevealProgress >= 0.995)
                ? 0.0
                : exp(-pow((distFromCutout - revealRadius) / 68.0, 2.0)) * (1.0 - uRevealProgress * 0.45);

            // Domain-warped fluid plasma filaments flowing smoothly along screen edges
            float flowSpeed = 0.65 + 0.55 * uMood;
            float2 pNoise = coord * 0.0085;
            float n1 = valueNoise(pNoise + float2(uTime * 0.42 * flowSpeed, -uTime * 0.58 * flowSpeed));
            float n2 = valueNoise(pNoise * 1.9 - float2(uTime * 0.35 * flowSpeed, uTime * 0.62 * flowSpeed) + n1 * 1.55);
            float plasma = n1 * 0.52 + n2 * 0.48;

            float spread = max(uSpreadPx, 28.0) * (0.86 + 0.28 * plasma + 0.22 * uBeatPulse);
            float inwardNorm = clamp(dOuterEdge / max(spread, 12.0), 0.0, 1.0);
            float auraBody = pow(1.0 - inwardNorm, 1.85) * (0.58 + 0.22 * plasma);
            float bezelRim = exp(-dOuterEdge / max(spread * 0.13, 3.0)) * (0.72 + 0.24 * uBeatPulse);
            float ribbonPos = fract(uTime * (0.28 + 0.25 * uMood) + v * 0.36 + n1 * 0.18) * (spread * 0.85);
            float inwardRibbon = exp(-abs(dOuterEdge - ribbonPos) / max(spread * 0.16, 4.0))
                * (1.0 - inwardNorm) * (0.32 + 0.24 * uBeatRipple);
            float waveLum = (auraBody + bezelRim + inwardRibbon + frontCrest * 0.48) * curtainMask;

            // Fine organic sparkles strictly concentrated along the moving wavefront & beat crest
            float sparkles = 0.0;
            float activeBand = clamp(frontCrest * 1.2 + uBeatRipple * inwardRibbon * 2.1 + uBeatPulse * bezelRim * 0.55, 0.0, 1.0);
            if (activeBand > 0.02) {
                float sA = valueNoise(coord * 0.095 + float2(uTime * 1.15, -uTime * 0.85));
                float sB = valueNoise(coord * 0.19 - float2(uTime * 0.9, uTime * 1.25));
                float glint = smoothstep(0.68, 0.96, sA * 0.52 + sB * 0.48);
                sparkles = glint * activeBand * (1.0 - inwardNorm * 0.85) * curtainMask * 0.85;
            }

            float colorMix = clamp(
                0.5 + 0.42 * sin(u * 3.8 + v * 2.6 + uTime * 0.95 + n1 * 2.2),
                0.0,
                1.0
            );
            float3 baseCol = mix(uColorA.rgb, uColorB.rgb, colorMix);
            float3 hdrCore = mix(baseCol, float3(0.97, 0.99, 1.0), clamp(bezelRim * 0.36 + frontCrest * 0.42, 0.0, 0.72));
            float3 sparkCol = mix(baseCol, float3(0.98, 0.99, 1.0), 0.82);

            float envMask = verticalMask * outerCornerMask * uIntensity;
            float rawWaveAlpha = clamp(waveLum * envMask, 0.0, 0.82);
            float rawSparkAlpha = clamp(sparkles * envMask, 0.0, 0.85);
            float combinedAlpha = clamp(rawWaveAlpha + rawSparkAlpha, 0.0, 0.88);
            float3 outRgb = hdrCore * rawWaveAlpha + sparkCol * rawSparkAlpha;

            return half4(half3(min(outRgb, float3(combinedAlpha))), half(combinedAlpha));
        }
    """

    /** Creates a new [RuntimeShader] instance for the outer expansion aura. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SRC)

    /** Updates uniform parameters before drawing inside `onDrawBehind`. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        timeSeconds: Float,
        cornerRadiusPx: Float,
        spreadPx: Float,
        intensity: Float,
        revealProgress: Float = 1f,
        cutoutOriginX: Float = 0.5f,
        cutoutOriginY: Float = 0f,
        edgeMode: Int = 0,
        mood: Float = 0f,
        beatPulse: Float = 0f,
        beatRipple: Float = 0f,
        colorA: Color,
        colorB: Color,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uSpreadPx", spreadPx.coerceAtLeast(16f))
        shader.setFloatUniform("uIntensity", intensity.coerceIn(0f, 1f))
        shader.setFloatUniform("uRevealProgress", revealProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("uCutoutOrigin", cutoutOriginX.coerceIn(0f, 1f), cutoutOriginY.coerceIn(0f, 1f))
        shader.setFloatUniform("uEdgeMode", edgeMode.toFloat())
        shader.setFloatUniform("uMood", mood.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatRipple", beatRipple.coerceIn(0f, 1f))
        shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, colorA.alpha)
        shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, colorB.alpha)
    }
}

/**
 * Resolves the primary/secondary outer aura colors for [state].
 */
fun resolveOuterExpansionAuraColors(
    state: CapsuleUiState,
    primaryColor: Color,
    tertiaryColor: Color,
): Pair<Color, Color> = when (val content = state.content) {
    is CapsuleContent.Media -> {
        if (state.preferences.mediaAnimationColorMode == MediaAnimationColorMode.PRIMARY_COLOR) {
            primaryColor to tertiaryColor
        } else {
            val colorSession = state.mediaSessions.firstOrNull { it.isPlaying }
                ?: state.mediaSessions.getOrNull(state.selectedMediaIndex)
                ?: content
            Color(colorSession.primaryColorArgb.toLong() and 0xFFFFFFFFL) to
                Color(colorSession.secondaryColorArgb.toLong() and 0xFFFFFFFFL)
        }
    }
    is CapsuleContent.Charging -> {
        val batteryCol = capsuleBatteryAccentColor(
            batteryPercent = content.batteryPercent,
            isCharging = true,
            primaryColor = primaryColor,
        )
        batteryCol to batteryCol.copy(alpha = 0.78f)
    }
    else -> primaryColor to tertiaryColor
}

/**
 * Determines whether the outer phone-frame expansion aura should currently render for [state].
 */
fun shouldShowOuterExpansionAura(state: CapsuleUiState): Boolean {
    val prefs = state.preferences
    if (!prefs.enableOuterNeuronGlow) return false
    if (state.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED) return false
    if (state.content is CapsuleContent.Torch) return false
    if (state.isBatterySaverActive && prefs.throttleShadersOnBatterySaver) return false
    if (state.content is CapsuleContent.Media) {
        return ExpandedMediaGlowEffect.OUTER_SCREEN_GLOW in prefs.expandedMediaGlowEffects &&
            (state.isNeuralPulseActive || prefs.keepOuterMediaGlowAlways)
    }
    return state.isNeuralPulseActive
}

/**
 * Renders the outer phone-frame Gemini fluid plasma expansion aura with a cutout-origin directional
 * reveal curtain. Uses deferred state reads inside `drawWithCache` for zero 120 Hz recompositions.
 *
 * @param modifier Applied to the aura drawing box.
 * @param visible Whether the aura should currently expand outward and remain visible.
 * @param colorA Primary gradient color.
 * @param colorB Secondary gradient color.
 * @param screenCornerRadiusDp Physical display corner radius in dp.
 * @param spreadDp Base inward plasma spread width in dp.
 * @param edgeMode Edge orientation (`0` = top portrait, `1` = left landscape, `2` = right landscape).
 * @param cutoutOriginNormalized Normalized `(x, y)` cutout origin powering the directional light curtain.
 * @param audioBeatState Latest live or simulated [AudioBeatState] telemetry.
 * @param isMediaPlaying True when active media playback should pace beat-synced luminance.
 * @param isBatterySaverThrottled True when Battery Saver halts continuous shader animation.
 */
@Composable
fun OuterScreenExpansionAura(
    modifier: Modifier = Modifier,
    visible: Boolean,
    colorA: Color,
    colorB: Color,
    screenCornerRadiusDp: Float = 36f,
    spreadDp: Float = 72f,
    edgeMode: Int = 0,
    cutoutOriginNormalized: Offset = Offset(0.5f, 0f),
    audioBeatState: AudioBeatState = AudioBeatState.Silent,
    isMediaPlaying: Boolean = true,
    isBatterySaverThrottled: Boolean = false,
) {
    val revealAnim = remember { Animatable(if (visible) 1f else 0f) }
    val intensityAnim = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, isBatterySaverThrottled) {
        if (visible && !isBatterySaverThrottled) {
            intensityAnim.animateTo(1f, tween(durationMillis = 220))
            revealAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        } else {
            revealAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
            intensityAnim.animateTo(0f, tween(durationMillis = 240))
        }
    }

    val animatedColorA by animateColorAsState(
        targetValue = colorA,
        animationSpec = tween(durationMillis = 360),
        label = "outerAuraColorA",
    )
    val animatedColorB by animateColorAsState(
        targetValue = colorB,
        animationSpec = tween(durationMillis = 360),
        label = "outerAuraColorB",
    )

    val envelope = rememberCapsuleBeatEnvelope(
        isClockActive = visible || intensityAnim.value > 0.005f,
        isMediaPlaying = isMediaPlaying && visible,
        audioBeatState = audioBeatState,
        isBatterySaverThrottled = isBatterySaverThrottled,
    )

    val density = LocalDensity.current
    val cornerPx = with(density) { screenCornerRadiusDp.dp.toPx() }
    val densityScale = density.density
    val auraShader = remember { OuterExpansionAuraShader.create() }

    if (visible || intensityAnim.value > 0.005f || revealAnim.value > 0.005f) {
        Box(
            modifier = modifier.drawWithCache {
                val brush = ShaderBrush(auraShader)
                onDrawBehind {
                    val baseInt = intensityAnim.value
                    val rev = revealAnim.value
                    if (baseInt <= 0.004f || rev <= 0.004f) return@onDrawBehind
                    val live = envelope.isAudioLive
                    val pulse = if (live) envelope.beatPulse else 0f
                    val bass = if (live) envelope.bass else 0f
                    val energy = if (live) envelope.energy else 0f
                    val mood = if (live) envelope.mood else 0f
                    val ripple = if (live) envelope.beatRippleProgress else 0f
                    val effectiveSpreadDp = if (live) {
                        (spreadDp * 0.68f) + bass * 22f + pulse * 30f
                    } else {
                        spreadDp
                    }
                    val effectiveIntensity = if (live) {
                        (baseInt * (0.34f + energy * 0.36f + pulse * 0.42f)).coerceIn(0.22f, 1f)
                    } else {
                        baseInt
                    }
                    OuterExpansionAuraShader.updateUniforms(
                        shader = auraShader,
                        widthPx = size.width,
                        heightPx = size.height,
                        timeSeconds = if (live) envelope.moodFlowTime else envelope.shaderTime,
                        cornerRadiusPx = cornerPx,
                        spreadPx = effectiveSpreadDp * densityScale,
                        intensity = effectiveIntensity,
                        revealProgress = rev,
                        cutoutOriginX = cutoutOriginNormalized.x,
                        cutoutOriginY = cutoutOriginNormalized.y,
                        edgeMode = edgeMode,
                        mood = mood,
                        beatPulse = pulse,
                        beatRipple = ripple,
                        colorA = animatedColorA,
                        colorB = animatedColorB,
                    )
                    drawRect(brush = brush)
                }
            },
        )
    }
}

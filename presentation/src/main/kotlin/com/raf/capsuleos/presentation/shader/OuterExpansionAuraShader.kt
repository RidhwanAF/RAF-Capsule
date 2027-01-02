package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.domain.model.AudioBeatState
import com.raf.capsuleos.domain.model.CapsuleAnimationStyle
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleUiState
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.ExpandedMediaGlowEffect
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.presentation.capsule.ui.components.capsuleBatteryAccentColor
import com.raf.capsuleos.presentation.capsule.ui.rememberCapsuleBeatEnvelope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.intellij.lang.annotations.Language
import kotlin.math.roundToInt

/**
 * AGSL shader rendering a calm, silky 2D simplex-warped Gemini outer phone-frame expansion aura
 * with a directional wavefront reveal curtain (`uRevealProgress`) anchored at the camera cutout
 * origin, analytical circular dot neurons in `dp` space, `layout(color)` color-space conversion,
 * strict `lo < hi` smoothsteps, and IGN micro-dithering to eliminate OLED banding.
 */
object OuterExpansionAuraShader {

    @Language("AGSL")
    private const val SHADER_SRC = """
        uniform float2 uResolution;
        uniform float uDensity;
        uniform float uTime;
        uniform float uCornerRadius;
        uniform float uSpreadPx;
        uniform float uIntensity;
        uniform float uDotIntensity;
        uniform float uStyleMode;
        uniform float uRevealProgress;
        uniform float2 uCutoutOrigin;
        uniform float uEdgeMode;
        uniform float uMood;
        uniform float uBeatPulse;
        layout(color) uniform half4 uColorA;
        layout(color) uniform half4 uColorB;

        float3 mod289_3(float3 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
        float2 mod289_2(float2 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
        float3 permute3(float3 x) { return mod289_3(((x * 34.0) + 1.0) * x); }

        float snoise(float2 v) {
            float4 C = float4(0.211324865405187, 0.366025403784439, -0.577350269189626, 0.024390243902439);
            float2 i = floor(v + dot(v, C.yy));
            float2 x0 = v - i + dot(i, C.xx);
            float2 i1 = (x0.x > x0.y) ? float2(1.0, 0.0) : float2(0.0, 1.0);
            float4 x12 = x0.xyxy + C.xxzz;
            x12.xy -= i1;
            i = mod289_2(i);
            float3 p = permute3(permute3(i.y + float3(0.0, i1.y, 1.0)) + i.x + float3(0.0, i1.x, 1.0));
            float3 m = max(0.5 - float3(dot(x0, x0), dot(x12.xy, x12.xy), dot(x12.zw, x12.zw)), 0.0);
            m = m * m;
            m = m * m;
            float3 x = 2.0 * fract(p * C.www) - 1.0;
            float3 h = abs(x) - 0.5;
            float3 ox = floor(x + 0.5);
            float3 a0 = x - ox;
            m *= 1.79284291400159 - 0.85373472095314 * (a0 * a0 + h * h);
            float3 g;
            g.x = a0.x * x0.x + h.x * x0.y;
            g.yz = a0.yz * x12.xz + h.yz * x12.yw;
            return 130.0 * dot(m, g);
        }

        float2 hash22(float2 p) {
            float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.xx + p3.yz) * p3.zy);
        }

        float dotNeuronLayer(float2 dpCoord, float cellDp, float coreRadiusDp, float timeSec, float speed, float2 driftVel) {
            float2 advected = dpCoord + driftVel * timeSec;
            float2 g = advected / cellDp;
            float2 cellId = floor(g);
            float2 localDp = (fract(g) - 0.5) * cellDp;
            float2 rnd = hash22(cellId);
            float active = step(0.20, rnd.x);
            if (active < 0.5) return 0.0;
            float driftPhase = rnd.y * 6.2831853 + timeSec * (speed + rnd.x * 0.70);
            float2 jitterDp = ((rnd - 0.5) * 0.24 + float2(cos(driftPhase), sin(driftPhase * 0.87)) * 0.18) * cellDp;
            float d = length(localDp - jitterDp);
            float edgeFade = 1.0 - smoothstep(cellDp * 0.22, cellDp * 0.34, d);
            float core = 1.0 - smoothstep(coreRadiusDp * 0.35, coreRadiusDp * 1.25, d);
            float halo = exp(-(d * d) / max(coreRadiusDp * coreRadiusDp * 2.4, 0.1)) * 0.48;
            float twinkleWave = 0.5 + 0.5 * sin(timeSec * (1.9 + rnd.x * 1.3) + rnd.y * 6.2831853);
            float twinkle = 0.44 + 0.56 * (twinkleWave * twinkleWave);
            return (core * 0.90 + halo) * edgeFade * twinkle;
        }

        float ignDither(float2 fragCoord) {
            float n = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
            return (n - 0.5) / 255.0;
        }

        half4 main(float2 fragCoord) {
            if (uIntensity <= 0.004 || uRevealProgress <= 0.004 || uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }

            float safeDensity = max(uDensity, 1.0);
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

            float2 dpCoord = coord / safeDensity;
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
            float outerCornerMask = 1.0 - smoothstep(-0.5, 1.5, sd);
            float dOuterEdge = max(-sd, 0.0);

            // Style modes: 0 = Gemini Flow, 1 = Aurora Soft, 2 = Starlight Dots, 3 = Minimal Edge
            float isAurora = 1.0 - smoothstep(0.5, 1.5, abs(uStyleMode - 1.0) * 1.5);
            float isStarlight = 1.0 - smoothstep(0.5, 1.5, abs(uStyleMode - 2.0) * 1.5);
            float isMinimal = smoothstep(2.4, 2.9, uStyleMode);

            // Directional Gemini light curtain expanding outward from camera cutout origin (strict lo < hi)
            float2 originPx = float2(clamp(originNorm.x, 0.0, 1.0) * w, clamp(originNorm.y, 0.0, 0.25) * h);
            float distFromCutout = length(coord - originPx);
            float maxDiag = length(float2(w, h));
            float revealRadius = uRevealProgress * maxDiag * 1.12;
            float curtainMask = (uRevealProgress >= 0.995)
                ? 1.0
                : (1.0 - smoothstep(revealRadius - 110.0, revealRadius + 32.0, distFromCutout));
            float frontCrest = (uRevealProgress >= 0.995)
                ? 0.0
                : exp(-pow((distFromCutout - revealRadius) / 80.0, 2.0)) * (1.0 - uRevealProgress * 0.45);

            // Calm 2D simplex-warped fluid plasma (uTime already scaled by user speed & mood clock)
            float2 pNoise = dpCoord * 0.0060;
            float n1 = 0.5 + 0.5 * snoise(pNoise + float2(uTime * 0.38, -uTime * 0.42));
            float n2 = 0.5 + 0.5 * snoise(pNoise * 1.75 - float2(uTime * 0.32, uTime * 0.48) + float2(n1 * 0.90, -n1 * 0.65));
            float plasma = n1 * 0.56 + n2 * 0.44;

            float spreadScale = mix(1.0, 1.24, isAurora) * mix(1.0, 0.52, isMinimal);
            float spread = max(uSpreadPx * spreadScale, 20.0) * (0.86 + 0.22 * plasma + 0.20 * uBeatPulse);
            float inwardNorm = clamp(dOuterEdge / max(spread, 12.0), 0.0, 1.0);
            float auraBody = pow(max(1.0 - inwardNorm, 0.0), mix(1.80, 2.50, isMinimal)) * (0.56 + 0.20 * plasma);
            float bezelRim = exp(-dOuterEdge / max(spread * 0.14, 3.0)) * (0.72 + 0.24 * uBeatPulse);
            float ribbonPos = fract(uTime * 0.28 + v * 0.34 + n1 * 0.14) * (spread * 0.88);
            float inwardRibbon = exp(-abs(dOuterEdge - ribbonPos) / max(spread * 0.18, 4.0))
                * (1.0 - inwardNorm) * 0.30;
            float waveStyleGain = mix(1.0, 0.68, isStarlight);
            float waveLum = (auraBody + bezelRim + inwardRibbon + frontCrest * 0.38) * curtainMask * waveStyleGain;

            // Dual-layer advected analytical circular dot neurons streaming gently inward along bezel wave
            float dotStyleGain = mix(1.0, 0.35, isAurora) * mix(1.0, 1.35, isStarlight) * (1.0 - isMinimal);
            float dotLum = 0.0;
            float dotMask = smoothstep(0.05, 0.30, waveLum / max(waveStyleGain, 0.2)) * (1.0 - smoothstep(0.18, 0.94, inwardNorm));
            if (uDotIntensity > 0.004 && dotStyleGain > 0.01 && dotMask > 0.01) {
                float2 rotDp = float2(
                    dpCoord.x * 0.84 - dpCoord.y * 0.54,
                    dpCoord.x * 0.54 + dpCoord.y * 0.84
                ) + float2(23.7, 11.3);
                float dotsA = dotNeuronLayer(dpCoord, 8.8, 0.88, uTime, 1.10, float2(8.0, 6.5));
                float dotsB = dotNeuronLayer(rotDp, 12.2, 0.70, uTime + 4.1, 0.90, float2(-6.0, 9.0));
                float combinedDots = clamp(dotsA * 0.82 + dotsB * 0.66, 0.0, 1.0);
                dotLum = combinedDots * dotMask * (0.76 + 0.28 * uBeatPulse + 0.28 * frontCrest)
                    * curtainMask * uDotIntensity * dotStyleGain * 0.88;
            }

            float3 colA = float3(uColorA.rgb);
            float3 colB = float3(uColorB.rgb);
            float colorMix = clamp(
                0.5 + 0.45 * sin(u * 3.4 + v * 2.4 + uTime * 0.95 + n1 * 1.9),
                0.0,
                1.0
            );
            float3 baseCol = mix(colA, colB, colorMix);
            float3 hdrCore = mix(baseCol, float3(0.97, 0.99, 1.0), clamp(bezelRim * 0.28 + frontCrest * 0.34, 0.0, 0.64));
            float3 dotCol = mix(baseCol, float3(0.98, 0.99, 1.0), 0.78);

            float envMask = verticalMask * outerCornerMask * uIntensity;
            float rawWaveAlpha = clamp(waveLum * envMask, 0.0, 0.80);
            float rawDotAlpha = clamp(dotLum * envMask, 0.0, 0.84);
            float rawAlpha = clamp(rawWaveAlpha + rawDotAlpha, 0.0, 0.88);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 rawRgb = hdrCore * rawWaveAlpha + dotCol * rawDotAlpha;
            float d = ignDither(fragCoord);
            float finalA = clamp(rawAlpha + d, 0.0, 1.0);
            float3 finalRgb = clamp(rawRgb + d, float3(0.0), float3(finalA));

            return half4(half3(finalRgb), half(finalA));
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
        dotIntensity: Float = 1f,
        styleMode: Int = 0,
        revealProgress: Float = 1f,
        cutoutOriginX: Float = 0.5f,
        cutoutOriginY: Float = 0f,
        edgeMode: Int = 0,
        mood: Float = 0f,
        beatPulse: Float = 0f,
        colorA: Color,
        colorB: Color,
        density: Float = 3f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uDensity", density.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uSpreadPx", spreadPx.coerceAtLeast(16f))
        shader.setFloatUniform("uIntensity", intensity.coerceIn(0f, 1.5f))
        shader.setFloatUniform("uDotIntensity", dotIntensity.coerceIn(0f, 1.5f))
        shader.setFloatUniform("uStyleMode", styleMode.toFloat().coerceIn(0f, 3f))
        shader.setFloatUniform("uRevealProgress", revealProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("uCutoutOrigin", cutoutOriginX.coerceIn(0f, 1f), cutoutOriginY.coerceIn(0f, 1f))
        shader.setFloatUniform("uEdgeMode", edgeMode.toFloat())
        shader.setFloatUniform("uMood", mood.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setColorUniform("uColorA", colorA.toArgb())
        shader.setColorUniform("uColorB", colorB.toArgb())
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
 * @param animationStyle Visual preset shaping wave reach and dot neuron balance.
 * @param animationSpeed Speed multiplier scaling reveal curtain and shader flow speed smoothly.
 * @param intensityScale User multiplier scaling outer aura brightness.
 * @param dotIntensityScale User multiplier scaling drifting stardust dot neuron visibility.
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
    animationStyle: CapsuleAnimationStyle = CapsuleAnimationStyle.GEMINI_FLOW,
    animationSpeed: Float = 1.0f,
    intensityScale: Float = 1.0f,
    dotIntensityScale: Float = 1.0f,
    edgeMode: Int = 0,
    cutoutOriginNormalized: Offset = Offset(0.5f, 0f),
    audioBeatState: AudioBeatState = AudioBeatState.Silent,
    isMediaPlaying: Boolean = true,
    isBatterySaverThrottled: Boolean = false,
) {
    val revealAnim = remember { Animatable(if (visible) 1f else 0f) }
    val intensityAnim = remember { Animatable(if (visible) 1f else 0f) }
    val emphasizedDecelerate = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }
    val safeSpeed = animationSpeed.coerceIn(0.4f, 2.0f)
    LaunchedEffect(visible, isBatterySaverThrottled, safeSpeed) {
        if (visible && !isBatterySaverThrottled) {
            val fadeInMs = (420f / safeSpeed).roundToInt().coerceIn(200, 900)
            val revealMs = (680f / safeSpeed).roundToInt().coerceIn(320, 1400)
            coroutineScope {
                launch {
                    intensityAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = fadeInMs, easing = emphasizedDecelerate),
                    )
                }
                launch {
                    if (revealAnim.value <= 0.05f) {
                        revealAnim.snapTo(0f)
                    }
                    revealAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = revealMs, easing = emphasizedDecelerate),
                    )
                }
            }
        } else {
            val fadeOutMs = (520f / safeSpeed).roundToInt().coerceIn(240, 1100)
            coroutineScope {
                launch {
                    intensityAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = fadeOutMs, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    revealAnim.animateTo(
                        targetValue = 0.65f,
                        animationSpec = tween(durationMillis = fadeOutMs, easing = FastOutSlowInEasing),
                    )
                }
            }
            revealAnim.snapTo(0f)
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
        speedMultiplier = safeSpeed,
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
                    val effectiveSpreadDp = if (live) {
                        spreadDp * (0.66f + bass * 0.30f + pulse * 0.36f)
                    } else {
                        spreadDp
                    }
                    val scaledBase = (baseInt * intensityScale.coerceIn(0.3f, 1.5f)).coerceIn(0f, 1.5f)
                    val effectiveIntensity = if (live) {
                        val beatGain = (0.34f + energy * 0.32f + pulse * 0.40f).coerceIn(0.26f, 1.0f)
                        (scaledBase * beatGain).coerceIn(0f, 1.5f)
                    } else {
                        scaledBase
                    }
                    OuterExpansionAuraShader.updateUniforms(
                        shader = auraShader,
                        widthPx = size.width,
                        heightPx = size.height,
                        timeSeconds = if (live) envelope.moodFlowTime else envelope.shaderTime,
                        cornerRadiusPx = cornerPx,
                        spreadPx = effectiveSpreadDp * densityScale,
                        intensity = effectiveIntensity,
                        dotIntensity = dotIntensityScale.coerceIn(0f, 1.5f),
                        styleMode = animationStyle.ordinal,
                        revealProgress = rev,
                        cutoutOriginX = cutoutOriginNormalized.x,
                        cutoutOriginY = cutoutOriginNormalized.y,
                        edgeMode = edgeMode,
                        mood = mood,
                        beatPulse = pulse,
                        colorA = animatedColorA,
                        colorB = animatedColorB,
                        density = densityScale,
                    )
                    drawRect(brush = brush)
                }
            },
        )
    }
}

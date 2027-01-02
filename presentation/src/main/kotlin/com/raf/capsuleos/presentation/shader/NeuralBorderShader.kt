package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * Unified GPU shader powering all capsule border, battery ring, and fluid Gemini neural wash states:
 * - **State 1 (`uRingMix = 1`)**: Unified circular battery progress ring around the camera cutout
 *   with smooth animated orbital glow.
 * - **State 2 (`uRingMix = 0, uNeuralMode = 0`)**: Clean subtle perimeter border aura.
 * - **State 3 (`uRingMix = 0, uNeuralMode = 1`)**: 2D simplex-warped fluid Gemini light ribbon
 *   flowing smoothly around the rounded card edge with optical entry sweep (`uRevealProgress`),
 *   analytical circular stardust dot neurons in `dp` space, `layout(color)` space conversion,
 *   strict `lo < hi` smoothsteps, and IGN micro-dithering to eliminate OLED banding.
 */
object NeuralBorderShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float uDensity;
        uniform float uTime;
        uniform float uCornerRadius;
        uniform float uStrokeWidth;
        uniform float uIntensity;
        uniform float uDotIntensity;
        uniform float uNeuralMode;
        uniform float uRingMix;
        uniform float uRingProgress;
        uniform float uRingGlow;
        uniform float uRevealProgress;
        uniform float uBeatPulse;
        uniform float uStyleMode;
        layout(color) uniform half4 uColorA;
        layout(color) uniform half4 uColorB;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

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
            float driftPhase = rnd.y * 6.2831853 + timeSec * (speed + rnd.x * 0.75);
            float2 jitterDp = ((rnd - 0.5) * 0.24 + float2(cos(driftPhase), sin(driftPhase * 0.87)) * 0.18) * cellDp;
            float d = length(localDp - jitterDp);
            float edgeFade = 1.0 - smoothstep(cellDp * 0.22, cellDp * 0.34, d);
            float core = 1.0 - smoothstep(coreRadiusDp * 0.35, coreRadiusDp * 1.25, d);
            float halo = exp(-(d * d) / max(coreRadiusDp * coreRadiusDp * 2.4, 0.1)) * 0.48;
            float twinkleWave = 0.5 + 0.5 * sin(timeSec * (2.0 + rnd.x * 1.4) + rnd.y * 6.2831853);
            float twinkle = 0.44 + 0.56 * (twinkleWave * twinkleWave);
            return (core * 0.90 + halo) * edgeFade * twinkle;
        }

        float ignDither(float2 fragCoord) {
            float n = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
            return (n - 0.5) / 255.0;
        }

        float3 sampleFluidGeminiColor(float phase, float3 colA, float3 colB, float shimmer) {
            float t1 = 0.5 + 0.5 * sin(phase);
            float t2 = 0.5 + 0.5 * cos(phase * 1.45 + 1.3);
            float3 blend = mix(colA, colB, t1);
            float3 hdrCrest = mix(blend, float3(0.97, 0.99, 1.0), 0.30 * shimmer);
            return mix(blend * (0.86 + 0.22 * t2), hdrCrest, 0.24 + 0.30 * shimmer);
        }

        half4 main(float2 fragCoord) {
            if (uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }
            float safeDensity = max(uDensity, 1.0);
            float2 dpCoord = fragCoord / safeDensity;
            float2 halfSize = uResolution * 0.5;
            float2 p = fragCoord - halfSize;
            float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
            float dist = sdRoundedBox(
                p,
                max(halfSize - uStrokeWidth, float2(1.0)),
                max(radius - uStrokeWidth, 1.0)
            );
            float distDp = dist / safeDensity;
            float inwardDp = max(-dist, 0.0) / safeDensity;

            float2 normP = p / max(halfSize, float2(1.0));
            float angle = atan(normP.y, normP.x);
            float3 colA = float3(uColorA.rgb);
            float3 colB = float3(uColorB.rgb);

            // Style modes: 0 = Gemini Flow, 1 = Aurora Soft, 2 = Starlight Dots, 3 = Minimal Edge
            float isAurora = 1.0 - smoothstep(0.5, 1.5, abs(uStyleMode - 1.0) * 1.5);
            float isStarlight = 1.0 - smoothstep(0.5, 1.5, abs(uStyleMode - 2.0) * 1.5);
            float isMinimal = smoothstep(2.4, 2.9, uStyleMode);

            // State 1: Circular battery progress arc starting at 12 o'clock top with orbital glow
            float topAngle01 = fract((angle + 1.5707963) / 6.2831853);
            float arcMask = (uRingProgress >= 0.995)
                ? 1.0
                : (1.0 - smoothstep(max(uRingProgress - 0.014, 0.0), max(uRingProgress + 0.014, 0.015), topAngle01));
            float ringStroke = exp(-abs(distDp) * 2.1);
            float ringFlowWave = 0.5 + 0.5 * sin(angle * 2.0 - uTime * 1.15 + 0.35 * cos(angle * 3.0 + uTime * 0.65));
            float glowHalo = exp(-abs(distDp) * 0.62) * (0.36 + 0.36 * ringFlowWave + 0.28 * uBeatPulse) * uRingGlow;
            float arcWeight = 0.24 + 0.76 * arcMask;
            float ringLum = clamp(ringStroke * arcWeight * (1.0 + 0.26 * uRingGlow * ringFlowWave + 0.22 * uBeatPulse) + glowHalo, 0.0, 1.0);
            float3 flowingRingAccent = mix(colA, colB, ringFlowWave);
            float3 ringBloomRgb = mix(flowingRingAccent, float3(1.0), (0.20 * ringFlowWave + 0.16 * uBeatPulse) * uRingGlow);
            float3 ringRgb = mix(colA, ringBloomRgb, clamp(uRingGlow * 0.90 + glowHalo * 0.95, 0.0, 1.0));

            // State 2: Calm compact border aura only
            float compactMix = 0.5 + 0.5 * sin(angle * 2.0 + uTime * 0.55);
            float3 compactRgb = mix(colA, colB, compactMix);
            float state2Border = exp(-abs(distDp) * 2.0) * 0.54;

            // State 3 & Media Pill: Calm 2D simplex-warped Gemini perimeter ribbon + reveal sweep
            float borderCrest = exp(-abs(distDp) * ((0.48 + 0.22 * isMinimal) - 0.06 * uBeatPulse));
            float2 nCoord = dpCoord * 0.0095;
            float causticA = 0.5 + 0.5 * snoise(nCoord + float2(uTime * 0.42, -uTime * 0.34));
            float causticB = 0.5 + 0.5 * snoise(nCoord * 1.75 - float2(uTime * 0.50, -uTime * 0.30) + float2(causticA * 0.85, -causticA * 0.55));
            float fluidWarp = causticA * 0.58 + causticB * 0.42;

            float reachScale = mix(1.0, 1.32, isAurora) * mix(1.0, 0.45, isMinimal);
            float waveReachDp = (10.0 + 7.0 * fluidWarp + 8.5 * uBeatPulse) * reachScale;
            float inwardRatio = inwardDp / max(waveReachDp, 1.0);
            float inwardDecay = exp(-pow(inwardRatio, 1.45) * mix(1.75, 2.6, isMinimal))
                * (1.0 - smoothstep(8.0 * reachScale, 42.0 * reachScale, inwardDp));
            float travelSurge = 0.44 + 0.56 * (0.5 + 0.5 * sin(angle - uTime * 1.15 + fluidWarp * 2.0));
            float innerMask = 1.0 - smoothstep(-0.6, 1.4, dist);

            // Optical entry sweep from top edge downward while expanding into State 3 (strict lo < hi)
            float revealY = clamp(fragCoord.y / max(uResolution.y, 1.0), 0.0, 1.0);
            float sweepFront = uRevealProgress * 1.35;
            float revealMask = (uRevealProgress >= 0.995)
                ? 1.0
                : (1.0 - smoothstep(sweepFront - 0.42, sweepFront + 0.02, revealY));
            float sweepCrest = (uRevealProgress >= 0.995)
                ? 0.0
                : exp(-pow((revealY - sweepFront * 0.80) / 0.16, 2.0)) * (1.0 - uRevealProgress);

            float waveStyleGain = mix(1.0, 0.68, isStarlight);
            float waveBody = (innerMask * inwardDecay * 0.78 + borderCrest * (0.38 + 0.20 * uBeatPulse) + sweepCrest * 0.38 * borderCrest)
                * travelSurge * revealMask * waveStyleGain;
            float3 geminiGrad = sampleFluidGeminiColor(
                angle - uTime * 1.05 + 0.40 * sin(angle * 2.0 + uTime * 0.65) + fluidWarp * 1.6,
                colA,
                colB,
                clamp(causticB * 0.68 + uBeatPulse * 0.30 + sweepCrest * 0.48, 0.0, 1.0)
            );

            float3 activeCapsuleRgb = mix(compactRgb, geminiGrad, uNeuralMode);
            float capsuleLum = mix(state2Border, waveBody, uNeuralMode) * uIntensity;

            // Dual-layer advected analytical circular stardust dot neurons in dp coordinates
            float dotStyleGain = mix(1.0, 0.35, isAurora) * mix(1.0, 1.35, isStarlight) * (1.0 - isMinimal);
            float dotLum = 0.0;
            float crestBand = smoothstep(mix(0.08, 0.04, isStarlight), mix(0.42, 0.28, isStarlight), waveBody / max(waveStyleGain, 0.2)) * innerMask;
            if (uDotIntensity > 0.004 && dotStyleGain > 0.01 && uNeuralMode > 0.05 && crestBand > 0.01) {
                float2 rotCoord = float2(
                    dpCoord.x * 0.84 - dpCoord.y * 0.54,
                    dpCoord.x * 0.54 + dpCoord.y * 0.84
                ) + float2(17.3, 9.1);
                float dotsA = dotNeuronLayer(dpCoord, 8.6, 0.86, uTime, 1.15, float2(7.5, -5.0));
                float dotsB = dotNeuronLayer(rotCoord, 11.8, 0.68, uTime + 3.7, 0.95, float2(-5.5, 6.8));
                float combinedDots = clamp(dotsA * 0.82 + dotsB * 0.66, 0.0, 1.0);
                dotLum = combinedDots * crestBand * (0.76 + 0.26 * uBeatPulse + 0.26 * sweepCrest)
                    * uDotIntensity * dotStyleGain * uNeuralMode * 0.88 * revealMask;
            }

            float3 dotRgb = mix(activeCapsuleRgb, float3(0.97, 0.99, 1.0), 0.74);
            float capsuleAlpha = clamp(capsuleLum + dotLum, 0.0, 1.0);
            float3 capsuleOutRgb = activeCapsuleRgb * capsuleLum + dotRgb * dotLum;

            float baseAlpha = mix(capsuleAlpha, ringLum, uRingMix);
            float3 baseRgb = mix(capsuleOutRgb, ringRgb * ringLum, uRingMix);
            float collapseWaveOverlay = smoothstep(0.55, 1.0, uIntensity) * uNeuralMode * uRingMix;
            float rawAlpha = clamp(max(baseAlpha, capsuleAlpha * collapseWaveOverlay), 0.0, 1.0);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 rawRgb = baseRgb + capsuleOutRgb * collapseWaveOverlay * (1.0 - ringStroke * 0.45);
            float d = ignDither(fragCoord);
            float finalA = clamp(rawAlpha + d, 0.0, 1.0);
            float3 finalRgb = clamp(rawRgb + d, float3(0.0), float3(finalA));
            return half4(half3(finalRgb), half(finalA));
        }
    """

    /** Creates a new [RuntimeShader] instance configured for fluid Gemini capsule borders & ring progress. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SOURCE)

    /** Updates uniform parameters on [shader] before drawing inside `onDrawWithContent`/`onDrawBehind`. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        timeSeconds: Float,
        cornerRadiusPx: Float,
        strokeWidthPx: Float,
        intensity: Float,
        dotIntensity: Float,
        neuralMode: Float,
        ringMix: Float,
        ringProgress: Float,
        ringGlow: Float,
        colorA: Color = Color(0xFF4285F4),
        colorB: Color = Color(0xFF9B72CB),
        revealProgress: Float = 1f,
        beatPulse: Float = 0f,
        styleMode: Int = 0,
        density: Float = 3f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uDensity", density.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
        shader.setFloatUniform("uStrokeWidth", strokeWidthPx)
        shader.setFloatUniform("uIntensity", intensity.coerceIn(0f, 1.5f))
        shader.setFloatUniform("uDotIntensity", dotIntensity.coerceIn(0f, 1.5f))
        shader.setFloatUniform("uNeuralMode", neuralMode.coerceIn(0f, 1f))
        shader.setFloatUniform("uRingMix", ringMix.coerceIn(0f, 1f))
        shader.setFloatUniform("uRingProgress", ringProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("uRingGlow", ringGlow.coerceIn(0f, 1f))
        shader.setFloatUniform("uRevealProgress", revealProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setFloatUniform("uStyleMode", styleMode.toFloat().coerceIn(0f, 3f))
        shader.setColorUniform("uColorA", colorA.toArgb())
        shader.setColorUniform("uColorB", colorB.toArgb())
    }
}

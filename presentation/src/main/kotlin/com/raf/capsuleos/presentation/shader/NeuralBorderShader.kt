package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import org.intellij.lang.annotations.Language

/**
 * Unified GPU shader powering all capsule border, battery ring, and fluid Gemini neural wash states:
 * - **State 1 (`uRingMix = 1`)**: Unified circular battery progress ring around the camera cutout
 *   with smooth animated orbital glow.
 * - **State 2 (`uRingMix = 0, uNeuralMode = 0`)**: Clean subtle perimeter border aura.
 * - **State 3 (`uRingMix = 0, uNeuralMode = 1`)**: Domain-warped fluid Gemini light ribbon undulating
 *   inward around the rounded card edge with optical entry sweep (`uRevealProgress`) and beat-synced
 *   luminance breath (`uBeatPulse`, `uBeatRipple`).
 */
object NeuralBorderShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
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
        uniform float uBeatRipple;
        uniform float4 uColorA;
        uniform float4 uColorB;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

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

        float3 sampleFluidGeminiColor(float phase, float3 colA, float3 colB, float shimmer) {
            float t1 = 0.5 + 0.5 * sin(phase);
            float t2 = 0.5 + 0.5 * cos(phase * 1.6 + 1.4);
            float3 blend = mix(colA, colB, t1);
            float3 hdrCrest = mix(blend, float3(0.97, 0.99, 1.0), 0.34 * shimmer);
            return mix(blend * (0.86 + 0.24 * t2), hdrCrest, 0.32 + 0.35 * shimmer);
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uResolution * 0.5;
            float2 p = fragCoord - halfSize;
            float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
            float dist = sdRoundedBox(p, max(halfSize - uStrokeWidth, float2(1.0)), max(radius - uStrokeWidth, 1.0));

            float2 normP = p / max(halfSize, float2(1.0));
            float angle = atan(normP.y, normP.x);

            // State 1: Circular battery progress arc starting at 12 o'clock top with orbital glow
            float topAngle01 = fract((angle + 1.5707963) / 6.2831853);
            float arcMask = uRingProgress >= 0.995
                ? 1.0
                : smoothstep(uRingProgress + 0.016, uRingProgress - 0.012, topAngle01);
            float ringStroke = exp(-abs(dist) * 0.76);
            float ringFlowWave = 0.5 + 0.5 * sin(angle * 2.0 - uTime * 2.1 + 0.45 * cos(angle * 3.0 + uTime * 1.1));
            float glowHalo = exp(-abs(dist) * 0.22) * (0.44 + 0.46 * ringFlowWave + 0.35 * uBeatPulse) * uRingGlow;
            float arcWeight = 0.24 + 0.76 * arcMask;
            float ringLum = min(ringStroke * arcWeight * (1.0 + 0.36 * uRingGlow * ringFlowWave + 0.26 * uBeatPulse) + glowHalo, 1.0);
            float3 flowingRingAccent = mix(uColorA.rgb, uColorB.rgb, ringFlowWave);
            float3 ringBloomRgb = mix(flowingRingAccent, float3(1.0), (0.22 * ringFlowWave + 0.18 * uBeatPulse) * uRingGlow);
            float3 ringRgb = mix(uColorA.rgb, ringBloomRgb, clamp(uRingGlow * 0.92 + glowHalo * 1.1, 0.0, 1.0));

            // State 2: Calm compact border aura only
            float compactMix = 0.5 + 0.5 * sin(angle * 2.0 + uTime * 0.55);
            float3 compactRgb = mix(uColorA.rgb, uColorB.rgb, compactMix);
            float state2Border = exp(-abs(dist) * 0.72) * 0.56;

            // State 3 & Media Pill: Smooth domain-warped fluid Gemini perimeter wave + reveal sweep
            float inwardDist = max(-dist, 0.0);
            float borderCrest = exp(-abs(dist) * (0.17 - 0.03 * uBeatPulse));
            float2 nCoord = fragCoord * 0.014;
            float causticA = valueNoise(nCoord + float2(uTime * 0.55, -uTime * 0.42));
            float causticB = valueNoise(nCoord * 1.85 - float2(uTime * 0.72, uTime * 0.38) + causticA * 1.4);
            float fluidWarp = causticA * 0.55 + causticB * 0.45;

            float waveReachPx = 18.0 + 28.0 * fluidWarp + 14.0 * uBeatPulse + 10.0 * sin(uBeatRipple * 3.1415926);
            float inwardDecay = exp(-pow(inwardDist / max(waveReachPx, 1.0), 1.50) * 1.95)
                * smoothstep(76.0, 10.0, inwardDist);
            float travelSurge = 0.38 + 0.62 * (0.5 + 0.5 * sin(angle - uTime * 1.65 + fluidWarp * 3.2));
            float innerMask = step(dist, 1.4);

            // Optical entry sweep from top edge downward while expanding into State 3
            float revealY = clamp(fragCoord.y / max(uResolution.y, 1.0), 0.0, 1.0);
            float sweepFront = uRevealProgress * 1.25;
            float revealMask = (uRevealProgress >= 0.995)
                ? 1.0
                : smoothstep(sweepFront, max(sweepFront - 0.32, 0.0), revealY);
            float sweepCrest = (uRevealProgress >= 0.995)
                ? 0.0
                : exp(-pow((revealY - sweepFront * 0.85) / 0.14, 2.0)) * (1.0 - uRevealProgress);

            float waveBody = (innerMask * inwardDecay * 0.74 + borderCrest * (0.36 + 0.18 * uBeatPulse) + sweepCrest * 0.45 * borderCrest)
                * travelSurge * revealMask;
            float3 geminiGrad = sampleFluidGeminiColor(
                angle - uTime * 1.15 + fluidWarp * 2.2,
                uColorA.rgb,
                uColorB.rgb,
                clamp(causticB * 0.8 + uBeatPulse * 0.4 + sweepCrest * 0.7, 0.0, 1.0)
            );

            float3 activeCapsuleRgb = mix(compactRgb, geminiGrad, uNeuralMode);
            float capsuleLum = mix(state2Border, waveBody, uNeuralMode) * uIntensity;

            // Organic fluid caustics/glints strictly hugging the luminous wave crest (no static hex grid)
            float shimmerLum = 0.0;
            float crestBand = smoothstep(0.14, 0.52, waveBody);
            if (uDotIntensity > 0.004 && uNeuralMode > 0.05 && dist <= 1.2 && crestBand > 0.01) {
                float glintA = valueNoise(fragCoord * 0.085 + float2(uTime * 1.2, -uTime * 0.9));
                float glintB = valueNoise(fragCoord * 0.165 - float2(uTime * 0.95, uTime * 1.35));
                float sparkleField = smoothstep(0.66, 0.94, glintA * 0.52 + glintB * 0.48);
                shimmerLum = sparkleField * crestBand * (0.55 + 0.45 * uBeatPulse + 0.5 * sweepCrest)
                    * uDotIntensity * uNeuralMode * 0.72 * revealMask;
            }

            float3 shimmerRgb = mix(activeCapsuleRgb, float3(0.97, 0.99, 1.0), 0.76);
            float capsuleAlpha = clamp(capsuleLum + shimmerLum, 0.0, 1.0);
            float3 capsuleOutRgb = activeCapsuleRgb * capsuleLum + shimmerRgb * shimmerLum;

            float baseAlpha = mix(capsuleAlpha, ringLum, uRingMix);
            float3 baseRgb = mix(capsuleOutRgb, ringRgb * ringLum, uRingMix);
            float collapseWaveOverlay = smoothstep(0.55, 1.0, uIntensity) * uNeuralMode * uRingMix;
            float finalAlpha = clamp(max(baseAlpha, capsuleAlpha * collapseWaveOverlay), 0.0, 1.0);
            float3 finalRgb = baseRgb + capsuleOutRgb * collapseWaveOverlay * (1.0 - ringStroke * 0.45);

            return half4(min(finalRgb, float3(finalAlpha)), finalAlpha);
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
        beatRipple: Float = 0f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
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
        shader.setFloatUniform("uBeatRipple", beatRipple.coerceIn(0f, 1f))
        shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, colorA.alpha)
        shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, colorB.alpha)
    }
}

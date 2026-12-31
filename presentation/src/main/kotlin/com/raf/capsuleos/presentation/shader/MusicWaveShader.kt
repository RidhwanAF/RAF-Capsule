package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * AGSL GPU shader rendering a silky Apple Music / Gemini simplex-warped liquid ambient aurora
 * mesh inside the expanded media card, paired with a wide subtle ambient glow wave on confirmed
 * adaptive beat hits. Uses `layout(color)` uniforms, single clean premultiplied alpha output,
 * and IGN micro-dithering to eliminate OLED banding over dark blurred artwork.
 */
object MusicWaveShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uPlaying;
        uniform float uBass;
        uniform float uMid;
        uniform float uHigh;
        uniform float uMood;
        uniform float uBeatPulse;
        uniform float uBeatRipple;
        uniform float uBeatRippleStrength;
        layout(color) uniform half4 uPrimaryColor;
        layout(color) uniform half4 uSecondaryColor;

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

        float ignDither(float2 fragCoord) {
            float n = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
            return (n - 0.5) / 255.0;
        }

        half4 main(float2 fragCoord) {
            if (uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }
            float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
            float aspect = uResolution.x / max(uResolution.y, 1.0);
            float2 aspectUv = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

            // Use uTime directly (already mood-paced by CapsuleBeatClock — no double dilation)
            float t = uTime;
            float warpX = snoise(aspectUv * 1.55 + float2(t * 0.62, -t * 0.44));
            float warpY = snoise(aspectUv * 1.45 + float2(-t * 0.48, t * 0.58) + float2(3.1, -1.7));
            float2 warped = aspectUv + float2(warpX, warpY) * (0.14 + 0.09 * uMid * uPlaying + 0.06 * uBeatPulse * uPlaying);

            float3 colA = float3(uPrimaryColor.rgb);
            float3 colB = float3(uSecondaryColor.rgb);
            float3 colC = mix(colA, colB, 0.5 + 0.35 * sin(t * 0.9 + warpX));
            float3 sheenCol = mix(colC, float3(0.96, 0.98, 1.0), 0.36);

            // Flowing dual/tri-color aurora wash
            float2 centerA = float2(-0.30 * aspect + 0.16 * sin(t * 0.78), 0.32 + 0.10 * cos(t * 0.56) - 0.10 * uBass * uPlaying);
            float2 centerB = float2(0.30 * aspect + 0.16 * cos(t * 0.68), 0.28 + 0.10 * sin(t * 0.50) - 0.08 * uMid * uPlaying);
            float2 centerC = float2(0.10 * sin(t * 0.92), 0.08 + 0.11 * cos(t * 0.46) - 0.06 * uBeatPulse * uPlaying);

            float dA = dot(warped - centerA, warped - centerA);
            float dB = dot(warped - centerB, warped - centerB);
            float dC = dot(warped - centerC, warped - centerC);

            float wA = exp(-dA / (0.34 + 0.18 * uBass * uPlaying + 0.10 * uBeatPulse * uPlaying));
            float wB = exp(-dB / (0.32 + 0.14 * uMid * uPlaying));
            float wC = exp(-dC / (0.40 + 0.12 * uBeatPulse * uPlaying));

            float verticalLift = smoothstep(0.0, 0.90, uv.y);
            float weightSum = max(wA + wB + wC, 0.0001);
            float3 cloudColor = (colA * wA + colB * wB + colC * wC) / weightSum;
            float baseGlow = clamp((wA * 0.34 + wB * 0.30 + wC * 0.24) * (0.42 + 0.58 * verticalLift), 0.0, 0.52);
            float activityGain = (0.48 + 0.52 * uPlaying) * (0.85 + 0.34 * uBeatPulse * uPlaying + 0.22 * uBass * uPlaying);
            float cloudAlpha = clamp(baseGlow * activityGain, 0.0, 0.58);

            // Three overlapping silky harmonic audio-reactive wave ribbons (wide smooth Gaussians, strict lo < hi)
            float bassAmp = (0.045 + 0.095 * uBass + 0.065 * uBeatPulse) * uPlaying;
            float yBass = 0.80 - 0.14 * uBass * uPlaying - 0.08 * uBeatPulse * uPlaying
                + sin(uv.x * 5.2 - t * 1.95 + warpX * 1.1) * bassAmp
                + sin(uv.x * 2.8 + t * 1.15) * (0.025 + 0.03 * uBass * uPlaying);
            float bassDist = (uv.y - yBass) / (0.14 + 0.05 * uBass * uPlaying);
            float bassRibbon = exp(-bassDist * bassDist * 1.65) * (0.20 + 0.28 * uBass + 0.22 * uBeatPulse) * uPlaying;

            float midAmp = (0.035 + 0.065 * uMid) * uPlaying;
            float yMid = 0.62 - 0.06 * uMid * uPlaying
                + sin(uv.x * 6.4 + t * 1.65 + warpY * 1.3 + 1.2) * midAmp;
            float midDist = (uv.y - yMid) / 0.115;
            float midRibbon = exp(-midDist * midDist * 1.85) * (0.14 + 0.22 * uMid) * uPlaying;

            float highAmp = (0.024 + 0.040 * uHigh) * uPlaying;
            float yHigh = 0.44 + sin(uv.x * 8.0 - t * 2.35 + warpX * 0.9 + 2.4) * highAmp;
            float highDist = (uv.y - yHigh) / 0.085;
            float highRibbon = exp(-highDist * highDist * 2.0) * (0.08 + 0.16 * uHigh) * uPlaying * smoothstep(0.05, 0.55, uv.y);

            float waveRibbonAlpha = clamp(bassRibbon + midRibbon + highRibbon, 0.0, 0.44);
            float3 waveRibbonColor = (colA * bassRibbon + colB * midRibbon + sheenCol * highRibbon)
                / max(bassRibbon + midRibbon + highRibbon, 0.0001);

            // Crisp soft expanding radial beat shockwave radiating from album-art center
            float rippleAlpha = 0.0;
            float3 rippleColor = sheenCol;
            if (uBeatRipple > 0.001 && uBeatRipple < 0.999 && uBeatRippleStrength > 0.01) {
                float2 originUv = float2((uv.x - 0.18) * aspect, uv.y - 0.34);
                float dOrigin = length(originUv);
                float waveRadius = uBeatRipple * (0.95 * max(aspect, 1.0));
                float bandWidth = 0.13 + 0.07 * uBeatRipple;
                float delta = (dOrigin - waveRadius) / bandWidth;
                float envelope = sin(uBeatRipple * 3.14159265) * (1.0 - uBeatRipple * 0.28);
                float crest = exp(-delta * delta * 2.4);
                float pulseWeight = 0.45 + 0.55 * max(uBeatPulse, uBeatRippleStrength * 0.72);
                rippleAlpha = clamp(crest * envelope * uBeatRippleStrength * pulseWeight * 0.34 * uPlaying, 0.0, 0.34);
                rippleColor = mix(colB, colA, clamp(0.5 + delta * 0.4, 0.0, 1.0));
                rippleColor = mix(rippleColor, float3(0.98, 0.99, 1.0), crest * 0.34);
            }

            float rawAlpha = clamp(cloudAlpha + waveRibbonAlpha * 0.85 + rippleAlpha, 0.0, 0.72);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float ribbonContrib = waveRibbonAlpha * 0.85;
            float totalWeight = max(cloudAlpha + ribbonContrib + rippleAlpha, 0.0001);
            float3 blendedColor = (cloudColor * cloudAlpha + waveRibbonColor * ribbonContrib + rippleColor * rippleAlpha) / totalWeight;
            float d = ignDither(fragCoord);
            float finalA = clamp(rawAlpha + d, 0.0, 1.0);
            // Single clean premultiplied alpha multiplication (no double alpha scaling)
            float3 finalRgb = clamp(blendedColor * rawAlpha + d, float3(0.0), float3(finalA));
            return half4(half3(finalRgb), half(finalA));
        }
    """

    /** Creates a new [RuntimeShader] instance for the audio-synced media aurora backdrop. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SOURCE)

    /** Updates audio-synced uniform values for the music wave and beat shockwave shader. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        timeSeconds: Float,
        waveActivity: Float,
        primaryColor: Color,
        secondaryColor: Color,
        bass: Float = 0f,
        mid: Float = 0f,
        high: Float = 0f,
        mood: Float = 0f,
        beatPulse: Float = 0f,
        beatRipple: Float = 0f,
        beatRippleStrength: Float = 0f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uPlaying", waveActivity.coerceIn(0f, 1.5f))
        shader.setFloatUniform("uBass", bass.coerceIn(0f, 1f))
        shader.setFloatUniform("uMid", mid.coerceIn(0f, 1f))
        shader.setFloatUniform("uHigh", high.coerceIn(0f, 1f))
        shader.setFloatUniform("uMood", mood.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatRipple", beatRipple.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatRippleStrength", beatRippleStrength.coerceIn(0f, 1f))
        shader.setColorUniform("uPrimaryColor", primaryColor.toArgb())
        shader.setColorUniform("uSecondaryColor", secondaryColor.toArgb())
    }
}

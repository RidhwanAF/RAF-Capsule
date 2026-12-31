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

            // 2-octave simplex domain warp for fluid, non-striped ambient aurora clouds
            float t = uTime * (0.28 + 0.22 * uMood);
            float warpX = snoise(aspectUv * 1.45 + float2(t * 0.65, -t * 0.42));
            float warpY = snoise(aspectUv * 1.35 + float2(-t * 0.48, t * 0.56) + float2(3.1, -1.7));
            float2 warped = aspectUv + float2(warpX, warpY) * (0.14 + 0.06 * uMid * uPlaying);

            float3 colA = float3(uPrimaryColor.rgb);
            float3 colB = float3(uSecondaryColor.rgb);
            float3 colC = mix(colA, colB, 0.5) * (0.94 + 0.08 * uHigh * uPlaying);

            float2 centerA = float2(-0.28 * aspect + 0.14 * sin(t * 0.72), 0.34 + 0.08 * cos(t * 0.55) - 0.05 * uBass * uPlaying);
            float2 centerB = float2(0.28 * aspect + 0.14 * cos(t * 0.63), 0.30 + 0.09 * sin(t * 0.48) - 0.04 * uMid * uPlaying);
            float2 centerC = float2(0.06 * sin(t * 0.85), 0.10 + 0.10 * cos(t * 0.42) - 0.03 * uBeatPulse * uPlaying);

            float dA = dot(warped - centerA, warped - centerA);
            float dB = dot(warped - centerB, warped - centerB);
            float dC = dot(warped - centerC, warped - centerC);

            float wA = exp(-dA / (0.34 + 0.12 * uBass * uPlaying));
            float wB = exp(-dB / (0.32 + 0.10 * uMid * uPlaying));
            float wC = exp(-dC / (0.42 + 0.08 * uBeatPulse * uPlaying));

            // Keep top edge subtly darker for lyric/title readability; bloom gently from lower half
            float verticalLift = smoothstep(0.0, 0.92, uv.y);
            float weightSum = max(wA + wB + wC, 0.0001);
            float3 cloudColor = (colA * wA + colB * wB + colC * wC) / weightSum;
            float baseGlow = clamp((wA * 0.30 + wB * 0.28 + wC * 0.24) * (0.45 + 0.55 * verticalLift), 0.0, 0.46);
            float activityGain = (0.58 + 0.42 * uPlaying) * (1.0 + 0.14 * uBeatPulse * uPlaying + 0.08 * uBass * uPlaying);
            float cloudAlpha = clamp(baseGlow * activityGain, 0.0, 0.52);

            // Wide, silky ambient beat wash (zero harsh ring flashes)
            float rippleAlpha = 0.0;
            float3 rippleColor = colB;
            if (uBeatRipple > 0.001 && uBeatRipple < 0.999 && uBeatRippleStrength > 0.01) {
                float yFromBottom = 1.0 - uv.y;
                float2 originUv = float2((uv.x - 0.5) * aspect, yFromBottom + 0.16);
                float dOrigin = length(originUv);
                float waveRadius = uBeatRipple * 1.18;
                float bandWidth = 0.26;
                float delta = (dOrigin - waveRadius) / bandWidth;
                float envelope = sin(uBeatRipple * 3.1415926) * (1.0 - uBeatRipple * 0.45);
                float crest = exp(-delta * delta * 2.1);
                rippleAlpha = clamp(crest * envelope * uBeatRippleStrength * 0.16 * uPlaying, 0.0, 0.16);
                rippleColor = mix(colB, colA, clamp(0.5 + delta * 0.4, 0.0, 1.0));
                rippleColor = mix(rippleColor, float3(0.97, 0.98, 1.0), crest * 0.18);
            }

            float rawAlpha = clamp(cloudAlpha + rippleAlpha, 0.0, 0.58);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 blendedColor = (cloudColor * cloudAlpha + rippleColor * rippleAlpha) / max(cloudAlpha + rippleAlpha, 0.0001);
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

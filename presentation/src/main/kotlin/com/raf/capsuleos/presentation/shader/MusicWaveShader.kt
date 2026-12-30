package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import org.intellij.lang.annotations.Language

/**
 * AGSL GPU shader rendering audio-synced fluid aurora waves inside the expanded media card
 * paired with an expanding luminous beat shockwave spawned on discrete adaptive beat hits.
 *
 * Calm/mellow tracks drift slowly with subtle vocal `mid` undulation; energetic tracks swell with
 * `bass`, shimmer on `high`, and send crisp harmonic ripples upward across the card backdrop.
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
        uniform float4 uPrimaryColor;
        uniform float4 uSecondaryColor;

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
            float yFromBottom = 1.0 - uv.y;

            // Gentle breathing on calm songs; fuller organic swells on energetic bass & vocals
            float bassAmp = (0.014 + 0.042 * uBass + 0.032 * uBeatPulse) * uPlaying;
            float midAmp = (0.010 + 0.030 * uMid + 0.016 * uMood) * uPlaying;
            float highShimmer = (0.004 + 0.018 * uHigh) * uPlaying;

            float warp = sin(uv.x * 4.5 + uTime * 0.65) * 0.020 * (0.35 + 0.65 * uMood);
            float wave1 = 0.23 + uBass * 0.07 * uPlaying
                + bassAmp * sin(uv.x * 6.2 + uTime * 1.15 + warp * 8.0) * cos(uv.x * 2.6 - uTime * 0.72);
            float wave2 = 0.16 + uMid * 0.055 * uPlaying
                + midAmp * sin(uv.x * 9.0 - uTime * 1.35 + 1.4 - warp * 6.0);
            float wave3 = 0.10 + uHigh * 0.035 * uPlaying
                + (highShimmer + bassAmp * 0.35) * cos(uv.x * 12.0 + uTime * 1.55 + 2.2);

            float layer1 = smoothstep(wave1 + 0.07, wave1 - 0.045, yFromBottom);
            float layer2 = smoothstep(wave2 + 0.055, wave2 - 0.035, yFromBottom);
            float layer3 = smoothstep(wave3 + 0.045, wave3 - 0.025, yFromBottom);

            // Discrete beat-synced radial/rising harmonic shockwave sweeping through the card interior
            float rippleLum = 0.0;
            float3 rippleRgb = float3(0.0);
            if (uBeatRipple > 0.001 && uBeatRipple < 0.999 && uBeatRippleStrength > 0.01) {
                float2 aspectUv = float2((uv.x - 0.5) * (uResolution.x / max(uResolution.y, 1.0)), yFromBottom + 0.08);
                float dOrigin = length(aspectUv);
                float waveRadius = uBeatRipple * 1.28;
                float bandWidth = 0.085 + 0.05 * uBeatRipple;
                float delta = (dOrigin - waveRadius) / bandWidth;
                float envelope = (1.0 - uBeatRipple) * (1.0 - smoothstep(0.65, 1.0, uBeatRipple));
                float crest = exp(-delta * delta * 3.4);
                float innerHarmonic = exp(-pow((dOrigin - waveRadius * 0.72) / (bandWidth * 0.9), 2.0) * 3.8) * 0.42;
                float dispersion = smoothstep(-0.8, 0.8, delta);
                float3 chromatic = mix(uSecondaryColor.rgb, uPrimaryColor.rgb, dispersion);
                chromatic = mix(chromatic, float3(0.96, 0.98, 1.0), crest * 0.38);
                rippleLum = clamp((crest + innerHarmonic) * envelope * uBeatRippleStrength * 0.42 * uPlaying, 0.0, 0.46);
                rippleRgb = chromatic * rippleLum;
            }

            float3 col1 = uPrimaryColor.rgb * (0.68 + 0.14 * uMood);
            float3 col2 = mix(uPrimaryColor.rgb, uSecondaryColor.rgb, 0.52) * (0.84 + 0.12 * uMid);
            float3 col3 = mix(uSecondaryColor.rgb, float3(0.95, 0.98, 1.0), 0.16 * uHigh);

            float boost = 1.0 + 0.28 * uBeatPulse * uPlaying;
            float3 waveColor = (col1 * layer1 * 0.40 + col2 * layer2 * 0.44 + col3 * layer3 * 0.48) * boost;
            float waveAlpha = clamp((layer1 * 0.32 + layer2 * 0.36 + layer3 * 0.42) * (0.68 + 0.32 * uPlaying), 0.0, 0.82);

            float finalAlpha = clamp(waveAlpha + rippleLum, 0.0, 0.88);
            float3 finalColor = waveColor * waveAlpha + rippleRgb;
            return half4(min(finalColor, float3(finalAlpha)), finalAlpha);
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
        shader.setFloatUniform(
            "uPrimaryColor",
            primaryColor.red,
            primaryColor.green,
            primaryColor.blue,
            primaryColor.alpha,
        )
        shader.setFloatUniform(
            "uSecondaryColor",
            secondaryColor.red,
            secondaryColor.green,
            secondaryColor.blue,
            secondaryColor.alpha,
        )
    }
}

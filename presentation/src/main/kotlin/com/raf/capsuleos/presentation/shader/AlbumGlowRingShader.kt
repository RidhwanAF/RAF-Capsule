package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * Zero-allocation AGSL shader rendering an anti-aliased rotating specular rim and silky outer
 * bloom tightly hugging the exact contour of album artwork frames (rounded-square State 3 cards
 * and circular State 2 icons). Uses `uRingInset` padding so the bloom fades smoothly to zero
 * before the draw bounds with zero hard edge clipping.
 */
object AlbumGlowRingShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float uCornerRadius;
        uniform float uStrokeWidth;
        uniform float uRingInset;
        uniform float uAngleRad;
        uniform float uDrive;
        uniform float uBeatPulse;
        uniform float uAlpha;
        layout(color) uniform half4 uColorA;
        layout(color) uniform half4 uColorB;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        float ignDither(float2 fragCoord) {
            float n = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715))));
            return (n - 0.5) / 255.0;
        }

        half4 main(float2 fragCoord) {
            if (uAlpha <= 0.004 || uResolution.x <= 1.0 || uResolution.y <= 1.0) {
                return half4(0.0);
            }

            float2 halfSize = uResolution * 0.5;
            float2 p = fragCoord - halfSize;
            float strokeW = max(uStrokeWidth, 1.5);
            float inset = (uRingInset > 0.5) ? min(uRingInset, min(halfSize.x, halfSize.y) - 1.0) : strokeW * 0.5;
            float2 boxHalf = max(halfSize - float2(inset), float2(1.0));
            float radius = clamp(uCornerRadius, 0.0, min(boxHalf.x, boxHalf.y));
            float sd = sdRoundedBox(p, boxHalf, radius);

            // Fade smoothly to zero well inside the padded canvas edge so glow never clips flat
            float outerDist = max(sd, 0.0);
            float fadeStart = max(inset * 0.25, 0.5);
            float fadeEnd = max(inset, fadeStart + 1.0);
            float edgeFade = 1.0 - smoothstep(fadeStart, fadeEnd, outerDist);
            if (edgeFade <= 0.002) {
                return half4(0.0);
            }

            // Keep the interior under the artwork clean so only the silhouette rim and halo show
            float outerMask = smoothstep(-1.4, 0.35, sd);
            float rimDist = sd - strokeW * 0.36;
            float crispRim = exp(-pow(rimDist / max(strokeW * 0.72, 0.9), 2.0));
            float softBloom = exp(-outerDist / max(inset * 0.44, 1.6)) * (0.28 + 0.32 * uDrive + 0.14 * uBeatPulse);

            float3 colA = float3(uColorA.rgb);
            float3 colB = float3(uColorB.rgb);

            float angle = atan(p.y, p.x) - uAngleRad;
            float w1 = 0.5 + 0.5 * sin(angle);
            float w2 = pow(max(0.5 + 0.5 * cos(angle * 2.0 + 0.6), 0.0), 2.6);
            float3 highlight = mix(colA, float3(1.0), 0.34 + 0.12 * uBeatPulse);
            float3 rimRgb = mix(colA, colB, w1);
            rimRgb = mix(rimRgb, highlight, w2 * (0.30 + 0.34 * uDrive));

            float rimGain = (0.38 + 0.56 * uDrive) * uAlpha;
            float rawAlpha = clamp((crispRim * 0.92 + softBloom * 0.68) * rimGain * outerMask * edgeFade, 0.0, 1.0);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 rawRgb = rimRgb * rawAlpha;
            float d = ignDither(fragCoord);
            float finalA = clamp(rawAlpha + d, 0.0, 1.0);
            float3 finalRgb = clamp(rawRgb + d, float3(0.0), float3(finalA));
            return half4(half3(finalRgb), half(finalA));
        }
    """

    /** Creates a new [RuntimeShader] instance for album glow rings. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SOURCE)

    /** Updates shader uniforms before drawing inside `onDrawBehind`. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        cornerRadiusPx: Float,
        strokeWidthPx: Float,
        angleRad: Float,
        drive: Float,
        beatPulse: Float,
        alpha: Float,
        colorA: Color,
        colorB: Color,
        ringInsetPx: Float = 0f,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uStrokeWidth", strokeWidthPx.coerceAtLeast(1f))
        shader.setFloatUniform("uRingInset", ringInsetPx.coerceAtLeast(0f))
        shader.setFloatUniform("uAngleRad", angleRad)
        shader.setFloatUniform("uDrive", drive.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setFloatUniform("uAlpha", alpha.coerceIn(0f, 1f))
        shader.setColorUniform("uColorA", colorA.toArgb())
        shader.setColorUniform("uColorB", colorB.toArgb())
    }
}

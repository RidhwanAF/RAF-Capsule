package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * Zero-allocation AGSL shader rendering an anti-aliased rotating specular rim and soft interior
 * glow pad around album artwork frames (both rounded-square State 3 and circular State 2 icons).
 * Uses `layout(color)` color-space conversion, strict `lo < hi` smoothsteps, and IGN dithering.
 */
object AlbumGlowRingShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float uCornerRadius;
        uniform float uStrokeWidth;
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
            float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
            float halfStroke = max(uStrokeWidth * 0.5, 0.75);
            float sd = sdRoundedBox(p, max(halfSize - halfStroke, float2(1.0)), max(radius - halfStroke, 1.0));

            float3 colA = float3(uColorA.rgb);
            float3 colB = float3(uColorB.rgb);

            // Rotating multi-stop specular angle gradient (zero per-frame Kotlin allocations)
            float angle = atan(p.y, p.x) - uAngleRad;
            float w1 = 0.5 + 0.5 * sin(angle);
            float w2 = pow(max(0.5 + 0.5 * cos(angle * 2.0 + 0.6), 0.0), 2.6);
            float3 highlight = mix(colA, float3(1.0), 0.36 + 0.14 * uBeatPulse);
            float3 rimRgb = mix(colA, colB, w1);
            rimRgb = mix(rimRgb, highlight, w2 * (0.36 + 0.38 * uDrive));

            // Soft interior ambient pad + smooth anti-aliased glowing border stroke (strict lo < hi)
            float insideMask = 1.0 - smoothstep(-0.8, 0.8, sd);
            float padLum = insideMask * (0.08 + 0.16 * uDrive + 0.09 * uBeatPulse) * uAlpha;
            float strokeBand = exp(-pow(abs(sd) / max(halfStroke * 1.25, 1.0), 1.85));
            float haloBand = exp(-abs(sd) / max(halfStroke * 3.8, 2.8)) * (0.24 + 0.34 * uDrive + 0.18 * uBeatPulse);
            float rimAlpha = (0.32 + 0.60 * uDrive) * uAlpha;
            float rimLum = clamp((strokeBand + haloBand * 0.48) * rimAlpha, 0.0, 1.0);

            float rawAlpha = clamp(padLum + rimLum, 0.0, 1.0);
            if (rawAlpha <= 0.002) {
                return half4(0.0);
            }
            float3 rawRgb = colA * padLum + rimRgb * rimLum;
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
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uStrokeWidth", strokeWidthPx.coerceAtLeast(1f))
        shader.setFloatUniform("uAngleRad", angleRad)
        shader.setFloatUniform("uDrive", drive.coerceIn(0f, 1f))
        shader.setFloatUniform("uBeatPulse", beatPulse.coerceIn(0f, 1f))
        shader.setFloatUniform("uAlpha", alpha.coerceIn(0f, 1f))
        shader.setColorUniform("uColorA", colorA.toArgb())
        shader.setColorUniform("uColorB", colorB.toArgb())
    }
}

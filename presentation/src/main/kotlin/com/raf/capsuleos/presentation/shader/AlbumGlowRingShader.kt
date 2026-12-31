package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.Color
import org.intellij.lang.annotations.Language

/**
 * Zero-allocation AGSL shader rendering an anti-aliased rotating specular rim and soft interior
 * glow pad around album artwork frames (both rounded-square State 3 and circular State 2 icons).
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
        uniform float4 uColorA;
        uniform float4 uColorB;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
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

            // Rotating multi-stop specular angle gradient (zero per-frame Kotlin allocations)
            float angle = atan(p.y, p.x) - uAngleRad;
            float w1 = 0.5 + 0.5 * sin(angle);
            float w2 = pow(0.5 + 0.5 * cos(angle * 2.0 + 0.6), 3.0);
            float3 highlight = mix(uColorA.rgb, float3(1.0), 0.48 + 0.20 * uBeatPulse);
            float3 rimRgb = mix(uColorA.rgb, uColorB.rgb, w1);
            rimRgb = mix(rimRgb, highlight, w2 * (0.45 + 0.45 * uDrive));

            // Soft interior ambient pad + crisp anti-aliased glowing border stroke
            float insideMask = smoothstep(0.8, -0.8, sd);
            float padLum = insideMask * (0.09 + 0.22 * uDrive + 0.14 * uBeatPulse) * uAlpha;
            float strokeBand = exp(-pow(abs(sd) / max(halfStroke * 1.15, 1.0), 1.9));
            float haloBand = exp(-abs(sd) / max(halfStroke * 3.4, 2.5)) * (0.28 + 0.42 * uDrive + 0.26 * uBeatPulse);
            float rimAlpha = (0.30 + 0.68 * uDrive) * uAlpha;
            float rimLum = clamp((strokeBand + haloBand * 0.55) * rimAlpha, 0.0, 1.0);

            float outAlpha = clamp(padLum + rimLum, 0.0, 1.0);
            float3 outRgb = uColorA.rgb * padLum + rimRgb * rimLum;
            return half4(min(outRgb, float3(outAlpha)), outAlpha);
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
        shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, colorA.alpha)
        shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, colorB.alpha)
    }
}

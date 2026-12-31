package com.raf.capsuleos.presentation.shader

import android.graphics.RuntimeShader
import org.intellij.lang.annotations.Language

/**
 * AGSL GPU shader rendering the liquid mercury satellite bubble and organic smooth-minimum (`smin`)
 * metaball meniscus neck connecting the main capsule and separated status droplet in both Portrait
 * (horizontal) and Landscape (vertical) orientations.
 */
object LiquidMetaballShader {

    @Language("AGSL")
    private const val SHADER_SOURCE = """
        uniform float2 uResolution;
        uniform float2 uSatCenter;
        uniform float uSatRadius;
        uniform float2 uMainCenter;
        uniform float2 uMainHalfSize;
        uniform float uMainCorner;
        uniform float uBlendK;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        float smin(float a, float b, float k) {
            float safeK = max(k, 0.001);
            float h = clamp(0.5 + 0.5 * (b - a) / safeK, 0.0, 1.0);
            return mix(b, a, h) - safeK * h * (1.0 - h);
        }

        half4 main(float2 fragCoord) {
            float dSat = length(fragCoord - uSatCenter) - uSatRadius;
            float dMain = sdRoundedBox(
                fragCoord - uMainCenter,
                max(uMainHalfSize, float2(1.0)),
                max(uMainCorner, 1.0)
            );
            float merged = (uBlendK > 0.25) ? smin(dSat, dMain, uBlendK) : dSat;
            float alpha = 1.0 - smoothstep(-0.8, 1.0, merged);
            return half4(0.0, 0.0, 0.0, half(alpha));
        }
    """

    /** Creates a new [RuntimeShader] instance for smooth-min liquid metaball rendering. */
    fun create(): RuntimeShader = RuntimeShader(SHADER_SOURCE)

    /** Updates SDF geometry and smooth-min blend radius for one frame. */
    fun updateUniforms(
        shader: RuntimeShader,
        widthPx: Float,
        heightPx: Float,
        satCenterX: Float,
        satCenterY: Float,
        satRadiusPx: Float,
        mainCenterX: Float,
        mainCenterY: Float,
        mainHalfWidthPx: Float,
        mainHalfHeightPx: Float,
        mainCornerPx: Float,
        blendKPx: Float,
    ) {
        shader.setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uSatCenter", satCenterX, satCenterY)
        shader.setFloatUniform("uSatRadius", satRadiusPx.coerceAtLeast(1f))
        shader.setFloatUniform("uMainCenter", mainCenterX, mainCenterY)
        shader.setFloatUniform("uMainHalfSize", mainHalfWidthPx.coerceAtLeast(1f), mainHalfHeightPx.coerceAtLeast(1f))
        shader.setFloatUniform("uMainCorner", mainCornerPx.coerceAtLeast(1f))
        shader.setFloatUniform("uBlendK", blendKPx.coerceAtLeast(0f))
    }
}

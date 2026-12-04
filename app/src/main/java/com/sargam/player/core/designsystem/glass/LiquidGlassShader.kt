package com.sargam.player.core.designsystem.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language

/**
 * Liquid Glass AGSL RuntimeShader for Android 13+ (API 33).
 *
 * Why AGSL?
 * Android Graphics Shading Language (AGSL) allows custom pixel-level shaders
 * running directly on the GPU. Here we calculate a subtle refraction vector based on
 * distance from the center and edge normal, giving our floating navigation bar
 * genuine physical depth, optical bending of content scrolling beneath it,
 * and a luminous frosted glass border.
 */
object LiquidGlassShader {

    @Language("AGSL")
    const val SHADER_SRC = """
        uniform shader content;
        uniform float2 size;
        uniform float refractionStrength; // recommended 0.04
        uniform float cornerRadius;

        // Signed distance function for a rounded rectangle
        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = size * 0.5;
            float2 centered = fragCoord - halfSize;
            
            // Calculate distance to edge
            float d = sdRoundedBox(centered, halfSize, cornerRadius);
            
            // Normal approximation for refraction displacement
            float2 normal = normalize(centered + float2(0.001, 0.001));
            float edgeFactor = smoothstep(-24.0, 0.0, d);
            
            // Displace sampling coordinate slightly near borders
            float2 displacedCoord = fragCoord - (normal * edgeFactor * refractionStrength * 16.0);
            
            half4 color = content.eval(displacedCoord);
            
            // Apply subtle chromatic tint & brightness boost to simulate glass volume
            color.rgb += half3(0.04, 0.04, 0.05);
            
            // 1dp inner highlight border
            float rim = smoothstep(-1.5, -0.5, d) * (1.0 - smoothstep(-0.5, 0.5, d));
            color.rgb += half3(rim * 0.22);
            
            return color;
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createShader(): RuntimeShader {
        return RuntimeShader(SHADER_SRC)
    }
}

/**
 * Modifier extension to apply the liquid glass refraction on API 33+.
 */
fun Modifier.liquidGlassEffect(
    enabled: Boolean = true,
    widthPx: Float = 0f,
    heightPx: Float = 0f,
    cornerRadiusPx: Float = 60f
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || widthPx <= 0f || heightPx <= 0f) {
        return this
    }

    return this.graphicsLayer {
        try {
            val shader = LiquidGlassShader.createShader().apply {
                setFloatUniform("size", widthPx, heightPx)
                setFloatUniform("refractionStrength", 0.035f)
                setFloatUniform("cornerRadius", cornerRadiusPx)
            }
            val effect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            renderEffect = effect.asComposeRenderEffect()
        } catch (_: Throwable) {
            // Gracefully ignore if GPU does not support runtime shader
        }
    }
}

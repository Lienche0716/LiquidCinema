package com.liquidcinema.ui.components.glass

import android.graphics.RenderEffect
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.effect
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

enum class ProgressiveBlurEdge {
    TOP,
    BOTTOM
}

/**
 * Scroll-edge progressive blur overlay using Kyant0/AndroidLiquidGlass drawPlainBackdrop + AGSL
 * alpha-mask shader on API 33+, gracefully falling back to a smooth theme gradient scrim.
 */
@Composable
fun ProgressiveEdgeBlur(
    backdrop: Backdrop,
    edge: ProgressiveBlurEdge,
    height: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val tintColor = palette.canvasBase

    if (policy.useOpaqueFallback || !policy.supportsAgslLens || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val colors = when (edge) {
            ProgressiveBlurEdge.TOP -> listOf(
                tintColor.copy(alpha = 0.92f),
                tintColor.copy(alpha = 0.55f),
                Color.Transparent
            )
            ProgressiveBlurEdge.BOTTOM -> listOf(
                Color.Transparent,
                tintColor.copy(alpha = 0.58f),
                tintColor.copy(alpha = 0.94f)
            )
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .background(Brush.verticalGradient(colors))
        )
        return
    }

    val shaderKey = if (edge == ProgressiveBlurEdge.TOP) "AlphaMaskTop" else "AlphaMaskBottom"
    val shaderSource = if (edge == ProgressiveBlurEdge.TOP) {
        """
        uniform shader content;
        uniform float2 size;
        layout(color) uniform half4 tint;
        uniform float tintIntensity;

        half4 main(float2 coord) {
            float alpha = smoothstep(size.y, size.y * 0.25, coord.y);
            return mix(content.eval(coord) * alpha, tint * alpha, tintIntensity);
        }
        """.trimIndent()
    } else {
        """
        uniform shader content;
        uniform float2 size;
        layout(color) uniform half4 tint;
        uniform float tintIntensity;

        half4 main(float2 coord) {
            float alpha = smoothstep(0.0, size.y * 0.78, coord.y);
            return mix(content.eval(coord) * alpha, tint * alpha, tintIntensity);
        }
        """.trimIndent()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    blur(8.dp.toPx())
                    effect(
                        RenderEffect.createRuntimeShaderEffect(
                            obtainRuntimeShader(shaderKey, shaderSource).apply {
                                setFloatUniform("size", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                                setColorUniform("tint", tintColor.toArgb())
                                setFloatUniform("tintIntensity", 0.68f)
                            },
                            "content"
                        )
                    )
                }
            )
    )
}

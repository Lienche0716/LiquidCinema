package com.liquidcinema.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

/**
 * Unified Liquid Glass modifier adhering to LiquidCinema visual rules:
 * - Zero drop shadows (shadow = null); specular rim highlights carry elevation cues.
 * - Strict backdrop effect order: color filter -> blur -> lens.
 * - Automatic degradation on API < 31, High Contrast, Power Save, or user override.
 * - Safe glass-on-glass nesting via [exportedBackdrop].
 */
fun Modifier.liquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape = RoundedRectangle(24.dp),
    blurRadius: Dp = 10.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 28.dp,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false,
    surfaceTint: Color = Color.Unspecified,
    accentTint: Color = Color.Unspecified,
    highlightAlpha: Float = 0.72f,
    highlightWidth: Dp = 0.8.dp,
    exportedBackdrop: LayerBackdrop? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier = composed {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current

    val resolvedSurfaceTint = if (surfaceTint.isSpecified) surfaceTint else palette.glassSurfaceTint
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassBorderHighlight.copy(alpha = highlightAlpha),
            palette.glassBorderSubtle.copy(alpha = highlightAlpha * 0.45f),
            palette.glassBorderHighlight.copy(alpha = highlightAlpha * 0.3f)
        )
    )

    if (policy.useOpaqueFallback) {
        val solidColor = if (accentTint.isSpecified) {
            accentTint.copy(alpha = 0.92f)
        } else {
            palette.glassOpaqueSurface
        }
        return@composed this
            .clip(shape)
            .background(solidColor, shape)
            .border(1.dp, palette.glassBorderHighlight.copy(alpha = 0.85f), shape)
    }

    if (!policy.supportsLiveBlur) {
        // Classic frosted fallback for API 26-30: dark translucent card with crisp specular rim.
        val frostedColor = if (accentTint.isSpecified) {
            accentTint.copy(alpha = 0.82f)
        } else {
            palette.glassFallbackSurface
        }
        return@composed this
            .clip(shape)
            .background(frostedColor, shape)
            .border(highlightWidth, rimBrush, shape)
    }

    // API 31+ RenderEffect blur + API 33+ AGSL SDF lens refraction & specular rim highlight.
    this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            colorControls(brightness = 0.02f, contrast = 1.04f, saturation = 1.35f)
            blur(blurRadius.toPx())
            if (policy.supportsAgslLens) {
                lens(
                    refractionHeight = refractionHeight.toPx(),
                    refractionAmount = refractionAmount.toPx(),
                    depthEffect = depthEffect,
                    chromaticAberration = chromaticAberration
                )
            }
        },
        highlight = {
            Highlight(
                width = highlightWidth,
                blurRadius = highlightWidth / 2f,
                alpha = highlightAlpha,
                style = HighlightStyle.Default(
                    color = palette.glassBorderHighlight,
                    angle = 45f,
                    falloff = 1.15f
                )
            )
        },
        shadow = null,
        innerShadow = null,
        layerBlock = layerBlock,
        exportedBackdrop = exportedBackdrop,
        onDrawSurface = {
            if (accentTint.isSpecified) {
                drawRect(accentTint, blendMode = BlendMode.Hue)
                drawRect(accentTint.copy(alpha = 0.68f))
            } else {
                drawRect(resolvedSurfaceTint)
            }
        }
    )
}

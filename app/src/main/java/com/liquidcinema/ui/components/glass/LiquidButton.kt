package com.liquidcinema.ui.components.glass

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.shapes.Capsule
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Interactive Liquid Glass capsule button with press-to-scale & subtle drag elasticity.
 * Uses drawBackdrop(layerBlock = ...) so the underlying refracted backdrop never scales.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    shape: Shape = Capsule(),
    minHeight: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val animationScope = rememberCoroutineScope()
    val interactive = enabled && policy.animationsEnabled

    val interactiveHighlight = remember(animationScope, interactive) {
        InteractiveHighlight(
            animationScope = animationScope,
            enabled = interactive
        )
    }

    val resolvedSurface = if (surfaceColor.isSpecified) surfaceColor else palette.glassSurfaceTint

    val surfaceModifier = when {
        policy.useOpaqueFallback -> {
            val bg = if (tint.isSpecified) tint else palette.glassOpaqueSurface
            Modifier
                .clip(shape)
                .background(bg, shape)
                .border(1.dp, palette.glassBorderHighlight.copy(alpha = 0.8f), shape)
        }
        !policy.supportsLiveBlur -> {
            val bg = if (tint.isSpecified) tint.copy(alpha = 0.86f) else palette.glassFallbackSurface
            Modifier
                .clip(shape)
                .background(bg, shape)
                .border(0.85.dp, palette.glassBorderHighlight.copy(alpha = 0.65f), shape)
        }
        else -> {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(4.dp.toPx())
                    if (policy.supportsAgslLens) {
                        lens(12.dp.toPx(), 24.dp.toPx())
                    }
                },
                highlight = {
                    Highlight(
                        width = 0.8.dp,
                        alpha = 0.8f,
                        style = HighlightStyle.Default(color = palette.glassBorderHighlight)
                    )
                },
                shadow = null,
                layerBlock = if (interactive) {
                    {
                        val width = size.width
                        val height = size.height
                        val progress = interactiveHighlight.pressProgress
                        val scale = lerp(1f, 1f + 4.dp.toPx() / height.coerceAtLeast(1f), progress)

                        val maxOffset = size.minDimension.coerceAtLeast(1f)
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                        translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)

                        val maxDragScale = 4.dp.toPx() / height.coerceAtLeast(1f)
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX = scale + maxDragScale *
                            abs(cos(offsetAngle) * offset.x / size.maxDimension.coerceAtLeast(1f)) *
                            (width / height.coerceAtLeast(1f)).fastCoerceAtMost(1f)
                        scaleY = scale + maxDragScale *
                            abs(sin(offsetAngle) * offset.y / size.maxDimension.coerceAtLeast(1f)) *
                            (height / width.coerceAtLeast(1f)).fastCoerceAtMost(1f)
                    }
                } else {
                    null
                },
                onDrawSurface = {
                    if (tint.isSpecified) {
                        drawRect(tint, blendMode = BlendMode.Hue)
                        drawRect(tint.copy(alpha = 0.72f))
                    } else {
                        drawRect(resolvedSurface)
                    }
                }
            )
        }
    }

    Row(
        modifier = modifier
            .then(surfaceModifier)
            .clickable(
                enabled = enabled,
                interactionSource = null,
                indication = if (interactive) null else LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .then(
                if (interactive && !policy.useOpaqueFallback) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else {
                    Modifier
                }
            )
            .heightIn(min = minHeight)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

package com.liquidcinema.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.flow.collectLatest

/**
 * Liquid Glass toggle switch adapted from Kyant0/AndroidLiquidGlass 1.0.6 catalog.
 * Uses specular rim highlights without drop shadows and respects Reduced Motion / fallback policy.
 */
@Composable
fun LiquidToggle(
    selected: () -> Boolean,
    onSelect: (Boolean) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val accentColor = palette.accentPrimary
    val trackColor = palette.textPrimary.copy(alpha = 0.24f)

    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidth = with(density) { 20.dp.toPx() }
    val animationScope = rememberCoroutineScope()
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (selected()) 1f else 0f) }

    val dampedDragAnimation = remember(animationScope, policy.animationsEnabled) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.4f,
            animationsEnabled = policy.animationsEnabled,
            onDragStarted = {},
            onDragStopped = {
                if (didDrag) {
                    fraction = if (targetValue >= 0.5f) 1f else 0f
                    onSelect(fraction == 1f)
                    didDrag = false
                } else {
                    fraction = if (selected()) 0f else 1f
                    onSelect(fraction == 1f)
                }
            },
            onDrag = { _, dragAmount ->
                if (!didDrag) didDrag = dragAmount.x != 0f
                val delta = dragAmount.x / dragWidth
                fraction = if (isLtr) {
                    (fraction + delta).fastCoerceIn(0f, 1f)
                } else {
                    (fraction - delta).fastCoerceIn(0f, 1f)
                }
            }
        )
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { fraction }.collectLatest { dampedDragAnimation.updateValue(it) }
    }
    LaunchedEffect(selected) {
        snapshotFlow { selected() }.collectLatest { isSelected ->
            val target = if (isSelected) 1f else 0f
            if (target != fraction) {
                fraction = target
                dampedDragAnimation.animateToValue(target)
            }
        }
    }

    val trackBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .semantics { role = Role.Switch }
            .then(dampedDragAnimation.modifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .clip(Capsule())
                .drawBehind {
                    drawRect(lerp(trackColor, accentColor, dampedDragAnimation.value))
                }
                .size(62.dp, 28.dp)
        )

        val thumbSurface = if (policy.useOpaqueFallback || !policy.supportsLiveBlur) {
            Modifier
                .clip(Capsule())
                .background(palette.textPrimary, Capsule())
                .border(0.8.dp, palette.glassBorderSubtle, Capsule())
        } else {
            Modifier.drawBackdrop(
                backdrop = rememberCombinedBackdrop(
                    backdrop,
                    rememberBackdrop(trackBackdrop) { drawBackdrop ->
                        val progress = dampedDragAnimation.pressProgress
                        scale(
                            lerp(2f / 3f, 0.78f, progress),
                            lerp(0f, 0.78f, progress)
                        ) { drawBackdrop() }
                    }
                ),
                shape = { Capsule() },
                effects = {
                    val progress = dampedDragAnimation.pressProgress
                    blur(8.dp.toPx() * (1f - progress))
                    if (policy.supportsAgslLens) {
                        lens(
                            refractionHeight = 5.dp.toPx() * progress,
                            refractionAmount = 10.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    }
                },
                highlight = {
                    val progress = dampedDragAnimation.pressProgress
                    Highlight.Ambient.copy(
                        width = 0.7.dp,
                        alpha = 0.35f + 0.65f * progress
                    )
                },
                shadow = null,
                innerShadow = null,
                layerBlock = {
                    scaleX = dampedDragAnimation.scaleX
                    scaleY = dampedDragAnimation.scaleY
                    val velocity = dampedDragAnimation.velocity / 50f
                    scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                    scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                },
                onDrawSurface = {
                    val progress = dampedDragAnimation.pressProgress
                    drawRect(Color.White.copy(alpha = 0.95f - 0.85f * progress))
                }
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    val pad = 2.dp.toPx()
                    val v = dampedDragAnimation.value
                    translationX = if (isLtr) {
                        lerp(pad, pad + dragWidth, v)
                    } else {
                        lerp(-pad, -(pad + dragWidth), v)
                    }
                }
                .then(thumbSurface)
                .size(38.dp, 24.dp)
        )
    }
}

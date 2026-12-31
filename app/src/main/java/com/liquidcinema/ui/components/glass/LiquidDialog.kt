package com.liquidcinema.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.ui.theme.LocalLiquidPalette

/**
 * Full-screen dimmed Liquid Glass modal overlay.
 * Passes [exportedBackdrop] to child content so nested glass buttons safely refract the dialog
 * surface without triggering a RenderThread recursive draw SIGSEGV.
 */
@Composable
fun LiquidDialogOverlay(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(dialogBackdrop: Backdrop) -> Unit
) {
    val palette = LocalLiquidPalette.current
    val dialogBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvasBase.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .liquidGlassSurface(
                    backdrop = backdrop,
                    shape = RoundedRectangle(32.dp),
                    blurRadius = 14.dp,
                    refractionHeight = 20.dp,
                    refractionAmount = 36.dp,
                    depthEffect = true,
                    surfaceTint = palette.canvasElevated.copy(alpha = 0.58f),
                    highlightAlpha = 0.85f,
                    exportedBackdrop = dialogBackdrop
                )
                .padding(24.dp)
        ) {
            content(dialogBackdrop)
        }
    }
}

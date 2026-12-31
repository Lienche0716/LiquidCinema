package com.liquidcinema.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.liquidcinema.domain.util.ProceduralPoster
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

/**
 * Dynamic ambient cinema canvas that enlarges and blurs the active poster (or its procedural
 * palette when no image URL is present) behind a readable 65-75% dark scrim.
 */
@Composable
fun DynamicCinemaBackground(
    posterUrl: String?,
    titleSeed: String?,
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0.68f
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val context = LocalContext.current
    val spec = remember(titleSeed) { titleSeed?.let { ProceduralPoster.fromTitle(it) } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvasBase)
    ) {
        if (!posterUrl.isNullOrBlank() && !policy.useOpaqueFallback) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(36.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = remember(posterUrl) {
                    ImageRequest.Builder(context)
                        .data(posterUrl)
                        .size(240, 360)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(palette.canvasBase)
                val topGlow = spec?.topColor ?: palette.ambientGlowTop
                val accent = spec?.accentColor ?: palette.accentPrimary
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topGlow.copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.14f),
                        radius = size.width * 0.92f
                    ),
                    radius = size.width * 0.92f,
                    center = Offset(size.width * 0.22f, size.height * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.84f, size.height * 0.42f),
                        radius = size.width * 0.78f
                    ),
                    radius = size.width * 0.78f,
                    center = Offset(size.width * 0.84f, size.height * 0.42f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.ambientGlowBottom.copy(alpha = 0.82f), Color.Transparent),
                        center = Offset(size.width * 0.48f, size.height * 0.92f),
                        radius = size.width * 0.90f
                    ),
                    radius = size.width * 0.90f,
                    center = Offset(size.width * 0.48f, size.height * 0.92f)
                )
            }
        }

        // Readable dark vertical gradient scrim protecting WCAG AA typography over posters
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.canvasBase.copy(alpha = scrimAlpha * 0.65f),
                            palette.canvasBase.copy(alpha = scrimAlpha),
                            palette.canvasBase.copy(alpha = (scrimAlpha + 0.22f).coerceAtMost(0.96f))
                        )
                    )
                )
        )
    }
}

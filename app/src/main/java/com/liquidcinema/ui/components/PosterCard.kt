package com.liquidcinema.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kyant.shapes.Capsule
import com.liquidcinema.domain.util.ProceduralPoster
import com.liquidcinema.ui.theme.LocalLiquidPalette

/**
 * Deterministic title-hashed procedural gradient poster rendered whenever a real poster URL is
 * missing or fails to load — zero network dependency and rich geometry for overlying glass.
 */
@Composable
fun ProceduralPosterArtwork(
    title: String,
    modifier: Modifier = Modifier,
    showMonogram: Boolean = true
) {
    val spec = remember(title) { ProceduralPoster.fromTitle(title) }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(spec.topColor, spec.midColor, spec.bottomColor)
                )
            )
            val cx = size.width * (0.24f + (spec.patternSeed % 52) / 100f)
            val cy = size.height * 0.34f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spec.accentColor.copy(alpha = 0.56f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.78f
                ),
                radius = size.width * 0.78f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = size.width * 0.42f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(
                color = spec.accentColor.copy(alpha = 0.30f),
                radius = size.width * 0.24f,
                center = Offset(size.width * 0.76f, size.height * 0.58f),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
        if (showMonogram) {
            Text(
                text = spec.monogram,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 26.dp)
            )
        }
    }
}

/**
 * 2:3 rounded-16dp cinema poster card with Coil 3 network loading, deterministic procedural
 * fallback, specular hairline border (no shadows), rating / source-count badges, and optional
 * watch-progress bar.
 */
@Composable
fun CinemaPosterCard(
    title: String,
    posterUrl: String?,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
    rating: String = "",
    sourceCount: Int = 0,
    remarks: String = "",
    progressFraction: Float? = null
) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedCornerShape(16.dp)
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(shape)
            .border(0.75.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = posterModifier.fillMaxSize()) {
            // Zero-subcomposition deterministic base poster underneath Coil 3 AsyncImage
            // for instant placeholder rendering, automatic error fallback, and 60fps scrolling.
            ProceduralPosterArtwork(title = title, modifier = Modifier.fillMaxSize())
            if (!posterUrl.isNullOrBlank()) {
                val request = remember(posterUrl) {
                    ImageRequest.Builder(context)
                        .data(posterUrl)
                        .size(420, 630)
                        .crossfade(180)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Top badges (rating + source count or remarks)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (rating.isNotBlank()) {
                PosterBadgePill(
                    text = "★ $rating",
                    textColor = palette.accentPrimary
                )
            } else if (remarks.isNotBlank()) {
                PosterBadgePill(
                    text = remarks.take(8),
                    textColor = Color.White
                )
            } else {
                Box(Modifier.height(1.dp))
            }

            if (sourceCount > 1) {
                PosterBadgePill(
                    text = "$sourceCount 源",
                    textColor = Color.White
                )
            }
        }

        // Bottom readable title scrim + optional progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.62f),
                            Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (progressFraction != null) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(Capsule())
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction.coerceIn(0.03f, 1f))
                            .fillMaxHeight()
                            .clip(Capsule())
                            .background(palette.accentPrimary)
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterBadgePill(
    text: String,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .clip(Capsule())
            .background(Color.Black.copy(alpha = 0.58f))
            .border(0.6.dp, Color.White.copy(alpha = 0.24f), Capsule())
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

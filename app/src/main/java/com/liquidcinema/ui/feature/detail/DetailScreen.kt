package com.liquidcinema.ui.feature.detail

import android.os.Build
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.ui.components.CinemaStateCard
import com.liquidcinema.ui.components.ProceduralPosterArtwork
import com.liquidcinema.ui.components.glass.LiquidButton
import com.liquidcinema.ui.components.glass.LiquidChip
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    sourceId: String,
    vodId: String,
    videoKey: String,
    fallbackTitle: String,
    fallbackPosterUrl: String?,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onPlayEpisode: (routeIndex: Int, episodeIndex: Int) -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val heroHeight = (screenHeightDp * 0.42f).coerceIn(280f, 420f).dp

    var synopsisExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sourceId, vodId, videoKey) {
        viewModel.load(sourceId, vodId, videoKey)
    }

    val video = uiState.video
    val displayTitle = video?.title ?: fallbackTitle
    val displayPoster = video?.posterUrl ?: fallbackPosterUrl

    // Sibling 1: Blurred 40%-height poster hero fading to deep cinema black, recorded into backdrop.
    val backdrop = rememberLayerBackdrop {
        drawRect(palette.canvasBase)
        drawContent()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBase)
    ) {
        // 1. Background Hero Layer (sampled by all floating glass cards, chips & CTA buttons)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
            ) {
                val blurMod = if (!policy.useOpaqueFallback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(20.dp)
                } else {
                    Modifier
                }
                if (displayPoster.isNullOrBlank()) {
                    ProceduralPosterArtwork(
                        title = displayTitle,
                        showMonogram = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurMod)
                    )
                } else {
                    AsyncImage(
                        model = remember(displayPoster) {
                            ImageRequest.Builder(context).data(displayPoster).build()
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurMod)
                    )
                }
                // Smooth top-40% poster fade into deep black/midnight canvas
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to palette.canvasBase.copy(alpha = 0.25f),
                                    0.55f to palette.canvasBase.copy(alpha = 0.58f),
                                    1.0f to palette.canvasBase
                                )
                            )
                        )
                )
            }
        }

        // 2. Scrollable Foreground Detail Content (sibling ABOVE layerBackdrop -> zero RenderNode cycles!)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 92.dp,
                bottom = 64.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Poster + Liquid Glass Info Card
            item(key = "hero_info_card") {
                val infoCardBackdrop = rememberLayerBackdrop()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (heroHeight - 230.dp).coerceAtLeast(36.dp))
                        .liquidGlassSurface(
                            backdrop = backdrop,
                            shape = RoundedRectangle(28.dp),
                            blurRadius = 12.dp,
                            refractionHeight = 16.dp,
                            refractionAmount = 30.dp,
                            depthEffect = true,
                            surfaceTint = palette.contentScrim,
                            highlightAlpha = 0.84f,
                            exportedBackdrop = infoCardBackdrop
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Crisp 2:3 Poster thumbnail participating in SharedTransition
                        val sharedPosterMod = with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "poster_$videoKey"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                .then(sharedPosterMod)
                        ) {
                            if (displayPoster.isNullOrBlank()) {
                                ProceduralPosterArtwork(title = displayTitle, modifier = Modifier.fillMaxSize())
                            } else {
                                AsyncImage(
                                    model = remember(displayPoster) {
                                        ImageRequest.Builder(context).data(displayPoster).build()
                                    },
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!video?.rating.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = palette.accentPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = video.rating,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.accentPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                val metaLine = listOfNotNull(
                                    video?.year?.takeIf { it.isNotBlank() },
                                    video?.area?.takeIf { it.isNotBlank() },
                                    video?.category?.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (metaLine.isNotEmpty()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!video?.director.isNullOrBlank()) {
                                Text(
                                    text = "导演：${video.director}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!video?.actor.isNullOrBlank()) {
                                Text(
                                    text = "主演：${video.actor}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textTertiary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Expandable synopsis
                    if (!video?.synopsis.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                                .clickable { synopsisExpanded = !synopsisExpanded },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = video.synopsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (synopsisExpanded) "收起简介" else "展开全部简介",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary
                            )
                        }
                    }

                    // Primary Play CTA + Favorite glass buttons (refract infoCardBackdrop safely)
                    val activeRoutes = video?.routes.orEmpty()
                    val activeRouteIdx = uiState.selectedRouteIndex.coerceIn(0, (activeRoutes.size - 1).coerceAtLeast(0))
                    val resumeEpisodeIdx = uiState.watchHistory?.episodeIndex ?: 0
                    val ctaLabel = uiState.watchHistory?.let { "继续播放 · ${it.episodeTitle}" } ?: "立即播放"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidButton(
                            onClick = {
                                viewModel.prepareForPlayback(videoKey)
                                onPlayEpisode(activeRouteIdx, resumeEpisodeIdx)
                            },
                            backdrop = infoCardBackdrop,
                            enabled = activeRoutes.isNotEmpty(),
                            tint = palette.accentPrimary,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = palette.accentOnColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accentOnColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        LiquidButton(
                            onClick = { viewModel.toggleFavorite(videoKey) },
                            backdrop = infoCardBackdrop
                        ) {
                            Icon(
                                imageVector = if (uiState.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (uiState.isFavorite) "取消收藏" else "收藏",
                                tint = if (uiState.isFavorite) palette.accentPrimary else palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isFavorite) "已收藏" else "收藏",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                item(key = "detail_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.accentPrimary)
                    }
                }
            } else if (uiState.errorMessage != null && video == null) {
                item(key = "detail_error") {
                    CinemaStateCard(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "加载详情失败",
                        description = uiState.errorMessage.orEmpty(),
                        primaryActionLabel = "重试",
                        onPrimaryAction = { viewModel.load(sourceId, vodId, videoKey) }
                    )
                }
            } else if (video != null) {
                val routes = video.routes
                if (routes.isNotEmpty()) {
                    // Route selector glass single-choice chips (Source -> Route)
                    item(key = "route_selector") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "播放线路（${routes.size} 条）",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                if (video.sourceCount > 1) {
                                    Text(
                                        text = "已聚合 ${video.sourceCount} 个来源",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentPrimary
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(routes, key = { idx, r -> "${r.id}_$idx" }) { idx, route ->
                                    val chipLabel = if (video.sourceCount > 1) {
                                        "${route.sourceName} · ${route.routeName}"
                                    } else {
                                        route.routeName
                                    }
                                    LiquidChip(
                                        label = chipLabel,
                                        selected = uiState.selectedRouteIndex == idx,
                                        onClick = { viewModel.selectRoute(idx) },
                                        backdrop = backdrop
                                    )
                                }
                            }
                        }
                    }

                    // Episode Liquid Glass chip grid (highlights watched / active episode)
                    item(key = "episodes_grid") {
                        val activeRoute = routes[uiState.selectedRouteIndex.coerceIn(0, routes.lastIndex)]
                        val watchedEpisodeIdx = uiState.watchHistory?.episodeIndex
                        Column(
                            modifier = Modifier.navigationBarsPadding(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "选集（共 ${activeRoute.episodes.size} 集）",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeRoute.episodes.forEachIndexed { epIdx, ep ->
                                    val isWatched = watchedEpisodeIdx == epIdx
                                    LiquidChip(
                                        label = if (isWatched) "▶ ${ep.title}" else ep.title,
                                        selected = isWatched,
                                        onClick = {
                                            viewModel.prepareForPlayback(videoKey)
                                            onPlayEpisode(
                                                uiState.selectedRouteIndex.coerceIn(0, routes.lastIndex),
                                                epIdx
                                            )
                                        },
                                        backdrop = backdrop
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "no_routes") {
                        CinemaStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "暂无可播线路",
                            description = "该片源暂未返回可直连播放的剧集地址，可在搜索页尝试其他来源。"
                        )
                    }
                }
            }
        }

        // 3. Floating Top Back Glass Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .liquidGlassSurface(
                        backdrop = backdrop,
                        shape = Capsule(),
                        blurRadius = 8.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp
                    )
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = palette.textPrimary
                )
            }
        }
    }
}

package com.liquidcinema.ui.feature.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.ui.components.AllSourcesFailedCard
import com.liquidcinema.ui.components.CinemaPosterCard
import com.liquidcinema.ui.components.DynamicCinemaBackground
import com.liquidcinema.ui.components.EmptySourcesStateCard
import com.liquidcinema.ui.components.OfflineStateCard
import com.liquidcinema.ui.components.glass.LiquidChip
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidPalette

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    backdrop: LayerBackdrop,
    gridColumns: Int,
    bottomBarInset: Dp,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenSearch: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenVideoDetail: (Video) -> Unit,
    onResumeHistory: (WatchHistory) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val lazyPagingItems = viewModel.pagedVideos.collectAsLazyPagingItems()

    val featuredVideo = if (lazyPagingItems.itemCount > 0) lazyPagingItems.peek(0) else null
    val unavailableCount = sources.count { it.enabled && it.isUnavailable }
    val gridState = rememberLazyGridState()

    // Ensure dynamically inserted Continue Watching or warning sections start cleanly visible below the glass header.
    LaunchedEffect(continueWatching.isNotEmpty(), unavailableCount > 0) {
        if (gridState.firstVisibleItemIndex <= 1) {
            gridState.scrollToItem(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Scrollable backdrop layer (ZERO drawBackdrop descendants inside this subtree)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            DynamicCinemaBackground(
                posterUrl = featuredVideo?.posterUrl,
                titleSeed = featuredVideo?.title ?: "液态影院"
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 212.dp,
                    bottom = bottomBarInset + 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Warning strip when some sources are marked unavailable
                if (unavailableCount > 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "unavail_banner", contentType = "banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedRectangle(16.dp))
                                .background(palette.statusWarning.copy(alpha = 0.14f))
                                .border(0.8.dp, palette.statusWarning.copy(alpha = 0.55f), RoundedRectangle(16.dp))
                                .clickable(onClick = onOpenSources)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = palette.statusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$unavailableCount 个片源连续异常已标记不可用，点此查看管理",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Continue Watching horizontal row with watch-progress bar
                if (continueWatching.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "continue_watching_section", contentType = "continue_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "继续观看",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(continueWatching, key = { it.videoKey }) { item ->
                                    Box(modifier = Modifier.width(126.dp)) {
                                        CinemaPosterCard(
                                            title = item.title,
                                            posterUrl = item.posterUrl,
                                            subtitle = item.episodeTitle,
                                            progressFraction = item.progressFraction,
                                            onClick = { onResumeHistory(item) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section header for main poster wall
                item(span = { GridItemSpan(maxLineSpan) }, key = "hot_wall_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedCategory == "推荐") "热门与最新" else "$selectedCategory · 精选",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        if (sources.isNotEmpty()) {
                            Text(
                                text = "${sources.count { it.enabled }} 个启用源",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textTertiary
                            )
                        }
                    }
                }

                // Paging load states (initial error / empty / loading)
                val refreshState = lazyPagingItems.loadState.refresh
                if (refreshState is LoadState.Loading && lazyPagingItems.itemCount == 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "home_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accentPrimary)
                        }
                    }
                } else if (refreshState is LoadState.Error && lazyPagingItems.itemCount == 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "home_error") {
                        val msg = refreshState.error.message.orEmpty()
                        when {
                            msg.contains("NO_SOURCES") -> EmptySourcesStateCard(onImportSources = onOpenSources)
                            msg.contains("OFFLINE") -> OfflineStateCard(onRetry = { viewModel.refresh() })
                            else -> AllSourcesFailedCard(
                                failedCount = sources.count { it.enabled }.coerceAtLeast(1),
                                onRetry = { viewModel.refresh() },
                                onManageSources = onOpenSources
                            )
                        }
                    }
                } else if (refreshState is LoadState.NotLoading && lazyPagingItems.itemCount == 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "home_empty") {
                        EmptySourcesStateCard(onImportSources = onOpenSources)
                    }
                }

                // Main 2-5 column poster wall with SharedTransition sharedElement posters
                items(
                    count = lazyPagingItems.itemCount,
                    key = { idx -> lazyPagingItems.peek(idx)?.id ?: "idx_$idx" },
                    contentType = { "poster_card" }
                ) { index ->
                    val video = lazyPagingItems[index]
                    if (video != null) {
                        val sharedPosterMod = with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "poster_${video.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                        val meta = listOf(video.year, video.category.ifBlank { video.area })
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        CinemaPosterCard(
                            title = video.title,
                            posterUrl = video.posterUrl,
                            subtitle = meta.ifBlank { video.remarks },
                            rating = video.rating,
                            sourceCount = video.sourceCount,
                            remarks = video.remarks,
                            posterModifier = sharedPosterMod,
                            onClick = {
                                viewModel.rememberSelection(video)
                                onOpenVideoDetail(video)
                            }
                        )
                    }
                }

                if (lazyPagingItems.loadState.append is LoadState.Loading) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "append_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = palette.accentPrimary
                            )
                        }
                    }
                }
            }
        }

        // 2. Top progressive edge blur + floating Liquid Glass header, search pill, and category capsules
        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 186.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "液态影院",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "LIQUID CINEMA",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary,
                        letterSpacing = 1.6.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .liquidGlassSurface(
                            backdrop = backdrop,
                            shape = Capsule(),
                            blurRadius = 8.dp,
                            refractionHeight = 10.dp,
                            refractionAmount = 18.dp
                        )
                        .clickable(onClick = onOpenSources)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLink,
                        contentDescription = "片源管理",
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (sources.isEmpty()) "导入片源" else "${sources.count { it.enabled }} 源",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }

            // Floating Liquid Glass search bar -> navigates to SearchScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        backdrop = backdrop,
                        shape = Capsule(),
                        blurRadius = 10.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 26.dp,
                        chromaticAberration = true
                    )
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "搜索电影、剧集、综艺、动漫…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Scrollable Liquid Glass category capsules
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id + "_" + it.name }) { category ->
                    LiquidChip(
                        label = category.name,
                        selected = selectedCategory == category.name,
                        onClick = { viewModel.selectCategory(category.name) },
                        backdrop = backdrop
                    )
                }
            }
        }
    }
}

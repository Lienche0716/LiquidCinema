package com.liquidcinema.ui.feature.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Capsule
import com.liquidcinema.domain.model.Video
import com.liquidcinema.ui.components.AllSourcesFailedCard
import com.liquidcinema.ui.components.CinemaPosterCard
import com.liquidcinema.ui.components.CinemaStateCard
import com.liquidcinema.ui.components.DynamicCinemaBackground
import com.liquidcinema.ui.components.EmptySourcesStateCard
import com.liquidcinema.ui.components.OfflineStateCard
import com.liquidcinema.ui.components.glass.LiquidChip
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidPalette

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    backdrop: LayerBackdrop,
    gridColumns: Int,
    bottomBarInset: Dp,
    autoFocus: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpenSources: () -> Unit,
    onOpenVideoDetail: (Video) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val query by viewModel.query.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun triggerSearch(customTerm: String? = null) {
        focusManager.clearFocus()
        keyboardController?.hide()
        if (customTerm != null) {
            viewModel.submitSearch(customTerm)
        } else {
            viewModel.submitSearch()
        }
    }

    LaunchedEffect(autoFocus) {
        if (autoFocus && query.isEmpty()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val topResult = searchState?.results?.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Scrollable results layer sampled by top glass search bar and bottom navigation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            DynamicCinemaBackground(
                posterUrl = topResult?.posterUrl,
                titleSeed = topResult?.title ?: "聚合搜索"
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = if (searchState != null) 182.dp else 142.dp,
                    bottom = bottomBarInset + 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val state = searchState
                if (state == null) {
                    // Search history & discovery hints when idle
                    if (history.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "history_block") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "搜索历史",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Row(
                                        modifier = Modifier.clickable { viewModel.clearHistory() },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = "清空历史",
                                            tint = palette.textTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "清空",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textTertiary
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    history.forEach { term ->
                                        // Plain styled pills inside layerBackdrop subtree to maintain cycle-free DAG
                                        Box(
                                            modifier = Modifier
                                                .clickable { triggerSearch(term) }
                                                .padding(vertical = 2.dp)
                                        ) {
                                            HistoryTagChip(text = term)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "idle_hint") {
                            CinemaStateCard(
                                icon = Icons.Rounded.Search,
                                title = "全源并发聚合搜索",
                                description = "输入片名、演员或关键词，将并发查询所有已启用片源，自动繁简归一化、去重并合并多线路。"
                            )
                        }
                    }
                } else {
                    // Error / empty / all-sources-failed states
                    val errMsg = state.errorMessage
                    if (errMsg != null && state.results.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_err") {
                            when {
                                errMsg.contains("NO_SOURCES") -> EmptySourcesStateCard(onImportSources = onOpenSources)
                                errMsg.contains("OFFLINE") -> OfflineStateCard(onRetry = { viewModel.submitSearch() })
                                else -> AllSourcesFailedCard(
                                    failedCount = state.failedSources.coerceAtLeast(1),
                                    onRetry = { viewModel.submitSearch() },
                                    onManageSources = onOpenSources
                                )
                            }
                        }
                    } else if (state.isFinished && state.results.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_empty") {
                            if (state.totalSources > 0 && state.failedSources == state.totalSources) {
                                AllSourcesFailedCard(
                                    failedCount = state.failedSources,
                                    onRetry = { viewModel.submitSearch() },
                                    onManageSources = onOpenSources
                                )
                            } else {
                                CinemaStateCard(
                                    icon = Icons.Rounded.SearchOff,
                                    title = "未找到「${state.query}」相关片源",
                                    description = if (state.failedSources > 0) {
                                        "本次查询中有 ${state.failedSources} 个源超时或失败，可尝试更换关键词或在片源管理中补充片源。"
                                    } else {
                                        "请尝试缩短关键词、去掉标点，或在片源管理中启用更多片源。"
                                    },
                                    primaryActionLabel = "片源管理",
                                    onPrimaryAction = onOpenSources
                                )
                            }
                        }
                    }

                    items(state.results, key = { it.id }) { video ->
                        val sharedPosterMod = with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "poster_${video.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                        val meta = listOf(video.year, video.area.ifBlank { video.category })
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        CinemaPosterCard(
                            title = video.title,
                            posterUrl = video.posterUrl,
                            subtitle = meta.ifBlank { video.sourceName },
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
            }
        }

        // 2. Top progressive blur + floating Liquid Glass Search Bar + live aggregation status pill
        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 172.dp,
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
            Text(
                text = "聚合搜索",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )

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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "输入片名、剧集、演员，回车聚合搜索…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textTertiary
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accentPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { viewModel.onQueryChange("") }
                    )
                }
            }

            // Live aggregation status glass pill
            searchState?.let { st ->
                Row(
                    modifier = Modifier
                        .liquidGlassSurface(
                            backdrop = backdrop,
                            shape = Capsule(),
                            blurRadius = 8.dp,
                            refractionHeight = 10.dp,
                            refractionAmount = 18.dp
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!st.isFinished) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.accentPrimary
                        )
                        Text(
                            text = "正在查询 ${st.queryingSources.coerceAtLeast(1)}/${st.totalSources} 个源 · 已聚合 ${st.results.size} 部",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    } else {
                        val failNote = if (st.failedSources > 0) " · ${st.failedSources} 个源超时/失败" else ""
                        Text(
                            text = "已聚合 ${st.results.size} 部（共查 ${st.totalSources} 源$failNote）",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (st.failedSources > 0) palette.statusWarning else palette.accentPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTagChip(text: String) {
    val palette = LocalLiquidPalette.current
    Box(
        modifier = Modifier
            .padding(0.dp)
    ) {
        androidx.compose.material3.Surface(
            shape = Capsule(),
            color = palette.contentScrim,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, palette.glassBorderSubtle)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

package com.liquidcinema.ui.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.ui.components.CinemaPosterCard
import com.liquidcinema.ui.components.DynamicCinemaBackground
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.theme.LocalLiquidPalette

@Composable
fun ProfileScreen(
    backdrop: LayerBackdrop,
    bottomBarInset: Dp,
    onOpenSources: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGlassDemo: () -> Unit,
    onResumeHistory: (WatchHistory) -> Unit,
    onOpenFavorite: (FavoriteItem) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.watchHistory.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()

    val heroPoster = history.firstOrNull()?.posterUrl ?: favorites.firstOrNull()?.posterUrl
    val heroTitle = history.firstOrNull()?.title ?: favorites.firstOrNull()?.title ?: "我的影院"

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            DynamicCinemaBackground(posterUrl = heroPoster, titleSeed = heroTitle)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 104.dp,
                    bottom = bottomBarInset + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick theme switch + core management cards
                item(key = "quick_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val enabledCount = sources.count { it.enabled }
                        val brokenCount = sources.count { it.isUnavailable }
                        val sourceSubtitle = when {
                            sources.isEmpty() -> "点击导入 TVBox / 苹果 CMS 片源配置"
                            brokenCount > 0 -> "共 ${sources.size} 源 · 启用 $enabledCount · $brokenCount 个异常"
                            else -> "共 ${sources.size} 源 · 启用 $enabledCount · 每 ${settings.autoRefreshHours}h 自动刷新"
                        }

                        ProfileMenuCard(
                            icon = Icons.Rounded.Dns,
                            title = "片源管理与导入",
                            subtitle = sourceSubtitle,
                            onClick = onOpenSources
                        )
                        ProfileMenuCard(
                            icon = Icons.Rounded.Palette,
                            title = "外观主题：${settings.themeMode.displayName}",
                            subtitle = "点击快速切换「深海 / 暮色」双主题",
                            onClick = {
                                val next = if (settings.themeMode == AppThemeMode.DEEP_SEA) {
                                    AppThemeMode.TWILIGHT
                                } else {
                                    AppThemeMode.DEEP_SEA
                                }
                                viewModel.setThemeMode(next)
                            }
                        )
                        ProfileMenuCard(
                            icon = Icons.Rounded.Settings,
                            title = "播放器与偏好设置",
                            subtitle = "倍速 ${settings.defaultPlaybackSpeed}x · 自动切源${if (settings.autoFailoverEnabled) "开" else "关"} · TMDB 补全 · 缓存清理",
                            onClick = onOpenSettings
                        )
                        ProfileMenuCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "液态玻璃实验室",
                            subtitle = "查看 AGSL 折射、色散、降级策略实时预览",
                            onClick = onOpenGlassDemo
                        )
                    }
                }

                // Continue Watching History Section
                item(key = "history_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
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
                                    text = "观看历史（${history.size}）",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                            }
                            if (history.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.clickable { viewModel.clearWatchHistory() },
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
                        }

                        if (history.isEmpty()) {
                            EmptyLibraryHint("暂无观看记录，播放任意影片后将自动记录续播进度。")
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(history, key = { it.videoKey }) { item ->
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

                // Favorites Section
                item(key = "favorites_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "我的收藏（${favorites.size}）",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        if (favorites.isEmpty()) {
                            EmptyLibraryHint("尚未收藏影片，在详情页点击「收藏」即可加入片单。")
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(favorites, key = { it.videoKey }) { fav ->
                                    Box(modifier = Modifier.width(126.dp)) {
                                        CinemaPosterCard(
                                            title = fav.title,
                                            posterUrl = fav.posterUrl,
                                            subtitle = listOf(fav.year, fav.area).filter { it.isNotBlank() }.joinToString(" · "),
                                            rating = fav.rating,
                                            onClick = { onOpenFavorite(fav) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 96.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "我的影院",
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun ProfileMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedRectangle(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.contentScrim)
            .border(0.8.dp, palette.glassBorderSubtle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accentPrimary,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary
        )
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedRectangle(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.contentScrim)
            .border(0.7.dp, palette.glassBorderSubtle, shape)
            .padding(16.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}

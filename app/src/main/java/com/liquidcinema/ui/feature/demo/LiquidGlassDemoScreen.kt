package com.liquidcinema.ui.feature.demo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.domain.util.ProceduralPoster
import com.liquidcinema.ui.components.glass.LiquidBottomTab
import com.liquidcinema.ui.components.glass.LiquidBottomTabs
import com.liquidcinema.ui.components.glass.LiquidButton
import com.liquidcinema.ui.components.glass.LiquidChip
import com.liquidcinema.ui.components.glass.LiquidDialogOverlay
import com.liquidcinema.ui.components.glass.LiquidSlider
import com.liquidcinema.ui.components.glass.LiquidToggle
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

private data class DemoPoster(
    val title: String,
    val year: String,
    val rating: String,
    val genre: String,
    val sources: Int
)

private val demoPosters = listOf(
    DemoPoster("深海回响", "2026", "9.1", "科幻", 5),
    DemoPoster("暮色航线", "2025", "8.7", "悬疑", 4),
    DemoPoster("星尘档案馆", "2026", "9.3", "剧集", 6),
    DemoPoster("极昼来信", "2024", "8.4", "剧情", 3),
    DemoPoster("玻璃海湾", "2025", "8.9", "文艺", 4),
    DemoPoster("霓虹潮汐", "2026", "9.0", "动画", 5),
    DemoPoster("风起群岛", "2025", "8.6", "冒险", 3),
    DemoPoster("零度地平线", "2026", "9.2", "纪录", 2),
    DemoPoster("琥珀纪元", "2024", "8.5", "奇幻", 4),
    DemoPoster("夜航船长", "2025", "8.8", "动作", 5),
    DemoPoster("潮汐天文台", "2026", "9.0", "科幻", 6),
    DemoPoster("银翼追光者", "2025", "8.7", "动作", 4)
)

private val demoCategories = listOf("推荐", "电影", "剧集", "综艺", "动漫", "纪录片")

/**
 * M0 verification playground validating Kyant0/AndroidLiquidGlass 1.0.6 rendering.
 *
 * Strictly enforces a cycle-free RenderNode DAG:
 * - [Modifier.layerBackdrop] wraps ONLY the pure scrollable poster wall background layer.
 * - All floating Liquid Glass surfaces, controls, bottom tabs, and dialogs are siblings rendered
 *   above the backdrop layer; nested controls inside the floating showcase card / modal sample
 *   the parent panel's [exportedBackdrop].
 */
@Composable
fun LiquidGlassDemoScreen(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    forceOpaqueFallback: Boolean,
    onForceOpaqueFallbackChange: (Boolean) -> Unit
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategory by rememberSaveable { mutableStateOf(demoCategories.first()) }
    var sliderProgress by rememberSaveable { mutableFloatStateOf(0.42f) }
    var showControlPanel by rememberSaveable { mutableStateOf(true) }
    var showGlassDialog by rememberSaveable { mutableStateOf(false) }

    // Draw theme base color inside layerBackdrop to avoid transparent edge fringes under lens().
    val backdrop = rememberLayerBackdrop {
        drawRect(palette.canvasBase)
        drawContent()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBase)
    ) {
        // 1. Pure background & poster wall layer (ZERO drawBackdrop descendants inside this subtree).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            AmbientCinemaBackground()

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 204.dp,
                    bottom = if (showControlPanel) 360.dp else 124.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(demoPosters, key = { it.title }) { poster ->
                    ProceduralDemoPosterCard(poster = poster)
                }
            }
        }

        // 2. Top progressive edge blur + floating Liquid Glass header chrome
        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 178.dp,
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
                        text = "LIQUID CINEMA · ${themeMode.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary,
                        letterSpacing = 1.4.sp
                    )
                }
                LiquidButton(
                    onClick = { showControlPanel = !showControlPanel },
                    backdrop = backdrop,
                    minHeight = 36.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (showControlPanel) "收起面板" else "玻璃面板",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                }
            }

            // Floating Liquid Glass search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        backdrop = backdrop,
                        shape = Capsule(),
                        blurRadius = 10.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 28.dp,
                        chromaticAberration = true
                    )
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
                    text = "搜索电影、剧集、演员 · 聚合片源",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Scrollable Liquid Glass category capsules
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(demoCategories) { category ->
                    LiquidChip(
                        label = category,
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        backdrop = backdrop
                    )
                }
            }
        }

        // 3. Bottom progressive edge blur
        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.BOTTOM,
            height = 112.dp,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // 4. Floating Liquid Glass Showcase Panel (sibling above backdrop, exporting its own layer)
        AnimatedVisibility(
            visible = showControlPanel,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
        ) {
            val panelBackdrop = rememberLayerBackdrop()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        backdrop = backdrop,
                        shape = RoundedRectangle(28.dp),
                        blurRadius = 12.dp,
                        refractionHeight = 16.dp,
                        refractionAmount = 30.dp,
                        depthEffect = true,
                        surfaceTint = palette.contentScrim,
                        highlightAlpha = 0.82f,
                        exportedBackdrop = panelBackdrop
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "M0 液态玻璃组件实测",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = policy.tierLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentPrimary
                        )
                    }
                    LiquidToggle(
                        selected = { forceOpaqueFallback },
                        onSelect = onForceOpaqueFallbackChange,
                        backdrop = panelBackdrop
                    )
                }

                // Theme switcher chips (refract panelBackdrop safely via exportedBackdrop)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        LiquidChip(
                            label = "${mode.displayName}主题",
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            backdrop = panelBackdrop
                        )
                    }
                }

                // Liquid Glass playback scrubber preview
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "播放进度条（拖动折射+色散）",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${(sliderProgress * 120).toInt()} / 120 min",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }
                    LiquidSlider(
                        value = { sliderProgress },
                        onValueChange = { sliderProgress = it },
                        valueRange = 0f..1f,
                        backdrop = panelBackdrop
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidButton(
                        onClick = { showGlassDialog = true },
                        backdrop = panelBackdrop,
                        tint = palette.accentPrimary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = palette.accentOnColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "液态弹窗",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentOnColor
                        )
                    }
                    LiquidButton(
                        onClick = {
                            onThemeModeChange(
                                if (themeMode == AppThemeMode.DEEP_SEA) AppThemeMode.TWILIGHT
                                else AppThemeMode.DEEP_SEA
                            )
                        },
                        backdrop = panelBackdrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "切换主题",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        // 5. Floating LiquidBottomTabs navigation bar
        val tabs = remember {
            listOf(
                Triple("首页", Icons.Rounded.Home, 0),
                Triple("搜索", Icons.Rounded.Search, 1),
                Triple("我的", Icons.Rounded.Person, 2)
            )
        }

        LiquidBottomTabs(
            selectedTabIndex = { selectedTab },
            onTabSelected = { selectedTab = it },
            backdrop = backdrop,
            tabsCount = tabs.size,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth()
        ) {
            tabs.forEach { (label, icon, idx) ->
                DemoTabItem(
                    label = label,
                    icon = icon,
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx }
                )
            }
        }

        // 6. Glass-on-glass modal verification (uses exportedBackdrop safely)
        if (showGlassDialog) {
            LiquidDialogOverlay(
                backdrop = backdrop,
                onDismiss = { showGlassDialog = false }
            ) { dialogBackdrop ->
                Text(
                    text = "嵌套液态玻璃弹窗",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "弹窗容器通过 exportedBackdrop 导出玻璃层供内部按钮折射，确保 RenderNode 绘制图严格无环。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidButton(
                        onClick = { showGlassDialog = false },
                        backdrop = dialogBackdrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "关闭",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                    LiquidButton(
                        onClick = { showGlassDialog = false },
                        backdrop = dialogBackdrop,
                        tint = palette.accentPrimary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "确认正常",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentOnColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DemoTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val tint = if (selected) palette.accentPrimary else palette.textSecondary
    LiquidBottomTab(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

@Composable
private fun AmbientCinemaBackground() {
    val palette = LocalLiquidPalette.current
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(palette.canvasBase)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.ambientGlowTop.copy(alpha = 0.78f), Color.Transparent),
                center = Offset(size.width * 0.22f, size.height * 0.14f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.22f, size.height * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.accentPrimary.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.45f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.86f, size.height * 0.45f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.ambientGlowBottom.copy(alpha = 0.85f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.92f),
                radius = size.width * 0.9f
            ),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.5f, size.height * 0.92f)
        )
    }
}

@Composable
private fun ProceduralDemoPosterCard(poster: DemoPoster) {
    val spec = remember(poster.title) { ProceduralPoster.fromTitle(poster.title) }
    val palette = LocalLiquidPalette.current
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(shape)
            .border(0.75.dp, Color.White.copy(alpha = 0.18f), shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(spec.topColor, spec.midColor, spec.bottomColor)
                )
            )
            // High-detail luminous lens arcs so overlying Liquid Glass shows vivid refraction.
            val cx = size.width * (0.25f + (spec.patternSeed % 50) / 100f)
            val cy = size.height * 0.34f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spec.accentColor.copy(alpha = 0.58f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.78f
                ),
                radius = size.width * 0.78f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.width * 0.42f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = spec.accentColor.copy(alpha = 0.35f),
                radius = size.width * 0.24f,
                center = Offset(size.width * 0.75f, size.height * 0.58f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.25f), Capsule())
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "★ ${poster.rating}",
                    style = MaterialTheme.typography.labelMedium,
                    color = spec.accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), Capsule())
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${poster.sources} 源",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }

        Text(
            text = spec.monogram,
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 24.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = poster.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${poster.year} · ${poster.genre}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }
    }
}

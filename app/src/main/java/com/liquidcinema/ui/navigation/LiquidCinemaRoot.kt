package com.liquidcinema.ui.navigation

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.ui.components.glass.LiquidBottomTab
import com.liquidcinema.ui.components.glass.LiquidBottomTabs
import com.liquidcinema.ui.components.glass.LiquidButton
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.feature.demo.LiquidGlassDemoScreen
import com.liquidcinema.ui.feature.detail.DetailScreen
import com.liquidcinema.ui.feature.home.HomeScreen
import com.liquidcinema.ui.feature.player.PlayerScreen
import com.liquidcinema.ui.feature.profile.ProfileScreen
import com.liquidcinema.ui.feature.profile.SettingsScreen
import com.liquidcinema.ui.feature.search.SearchScreen
import com.liquidcinema.ui.feature.sources.QrScannerScreen
import com.liquidcinema.ui.feature.sources.SourcesScreen
import com.liquidcinema.ui.feature.sources.SourcesViewModel
import com.liquidcinema.ui.feature.update.AppUpdateViewModel
import com.liquidcinema.ui.feature.update.LiquidUpdateDialog
import com.liquidcinema.ui.theme.LocalLiquidPalette

private data class TopTabSpec(
    val label: String,
    val icon: ImageVector,
    val index: Int
)

/**
 * Root navigation shell hosting SharedTransitionLayout, adaptive phone/tablet Liquid Glass chrome,
 * and startup clipboard configuration auto-detection.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LiquidCinemaRoot(
    widthSizeClass: WindowWidthSizeClass,
    themeMode: AppThemeMode,
    forceOpaqueFallback: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onForceOpaqueFallbackChange: (Boolean) -> Unit,
    clipboardText: String?
) {
    val palette = LocalLiquidPalette.current
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val sourcesViewModel: SourcesViewModel = hiltViewModel()
    val sourcesUiState by sourcesViewModel.uiState.collectAsStateWithLifecycle()

    val updateViewModel: AppUpdateViewModel = hiltViewModel()
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        updateViewModel.checkOnStartup()
    }

    LaunchedEffect(clipboardText) {
        if (!clipboardText.isNullOrBlank()) {
            sourcesViewModel.checkClipboardText(clipboardText)
        }
    }

    val isExpandedWidth = widthSizeClass != WindowWidthSizeClass.Compact
    val gridColumns = when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 2
        WindowWidthSizeClass.Medium -> 3
        else -> 5
    }

    val selectedTabIndex = when {
        destination == null || destination.hasRoute<HomeRoute>() -> 0
        destination.hasRoute<SearchRoute>() -> 1
        destination.hasRoute<ProfileRoute>() -> 2
        else -> -1
    }
    val showTopLevelNav = selectedTabIndex >= 0

    val tabBackdrop = rememberLayerBackdrop {
        drawRect(palette.canvasBase)
        drawContent()
    }

    val tabs = remember {
        listOf(
            TopTabSpec("首页", Icons.Rounded.Home, 0),
            TopTabSpec("搜索", Icons.Rounded.Search, 1),
            TopTabSpec("我的", Icons.Rounded.Person, 2)
        )
    }

    fun navigateToTab(index: Int) {
        val route: Any = when (index) {
            0 -> HomeRoute
            1 -> SearchRoute(autoFocus = false)
            else -> ProfileRoute
        }
        navController.navigate(route) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    SharedTransitionLayout {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasBase)
        ) {
            val contentStartPadding = if (showTopLevelNav && isExpandedWidth) 92.dp else 0.dp
            val bottomInset = if (showTopLevelNav && !isExpandedWidth) 96.dp else 16.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = contentStartPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            backdrop = tabBackdrop,
                            gridColumns = gridColumns,
                            bottomBarInset = bottomInset,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                            onOpenSearch = {
                                navController.navigate(SearchRoute(autoFocus = true)) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSources = { navController.navigate(SourcesRoute) },
                            onOpenVideoDetail = { video ->
                                navController.navigate(
                                    DetailRoute(
                                        sourceId = video.sourceId,
                                        vodId = video.vodId,
                                        videoKey = video.id,
                                        title = video.title,
                                        posterUrl = video.posterUrl
                                    )
                                )
                            },
                            onResumeHistory = { history ->
                                navController.navigate(
                                    DetailRoute(
                                        sourceId = history.sourceId,
                                        vodId = history.vodId,
                                        videoKey = history.videoKey,
                                        title = history.title,
                                        posterUrl = history.posterUrl
                                    )
                                )
                            }
                        )
                    }

                    composable<SearchRoute> { entry ->
                        val args = entry.toRoute<SearchRoute>()
                        SearchScreen(
                            backdrop = tabBackdrop,
                            gridColumns = gridColumns,
                            bottomBarInset = bottomInset,
                            autoFocus = args.autoFocus,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                            onOpenSources = { navController.navigate(SourcesRoute) },
                            onOpenVideoDetail = { video ->
                                navController.navigate(
                                    DetailRoute(
                                        sourceId = video.sourceId,
                                        vodId = video.vodId,
                                        videoKey = video.id,
                                        title = video.title,
                                        posterUrl = video.posterUrl
                                    )
                                )
                            }
                        )
                    }

                    composable<ProfileRoute> {
                        ProfileScreen(
                            backdrop = tabBackdrop,
                            bottomBarInset = bottomInset,
                            onOpenSources = { navController.navigate(SourcesRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenGlassDemo = { navController.navigate(GlassDemoRoute) },
                            onResumeHistory = { history ->
                                navController.navigate(
                                    DetailRoute(
                                        sourceId = history.sourceId,
                                        vodId = history.vodId,
                                        videoKey = history.videoKey,
                                        title = history.title,
                                        posterUrl = history.posterUrl
                                    )
                                )
                            },
                            onOpenFavorite = { fav ->
                                navController.navigate(
                                    DetailRoute(
                                        sourceId = fav.sourceId,
                                        vodId = fav.vodId,
                                        videoKey = fav.videoKey,
                                        title = fav.title,
                                        posterUrl = fav.posterUrl
                                    )
                                )
                            }
                        )
                    }

                    composable<DetailRoute> { entry ->
                        val args = entry.toRoute<DetailRoute>()
                        DetailScreen(
                            sourceId = args.sourceId,
                            vodId = args.vodId,
                            videoKey = args.videoKey,
                            fallbackTitle = args.title,
                            fallbackPosterUrl = args.posterUrl,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                            onBack = { navController.popBackStack() },
                            onPlayEpisode = { routeIdx, epIdx ->
                                navController.navigate(
                                    PlayerRoute(
                                        sourceId = args.sourceId,
                                        vodId = args.vodId,
                                        videoKey = args.videoKey,
                                        routeIndex = routeIdx,
                                        episodeIndex = epIdx
                                    )
                                )
                            }
                        )
                    }

                    composable<PlayerRoute> { entry ->
                        val args = entry.toRoute<PlayerRoute>()
                        PlayerScreen(
                            sourceId = args.sourceId,
                            vodId = args.vodId,
                            videoKey = args.videoKey,
                            routeIndex = args.routeIndex,
                            episodeIndex = args.episodeIndex,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SourcesRoute> {
                        SourcesScreen(
                            onBack = { navController.popBackStack() },
                            onOpenQrScanner = { navController.navigate(QrScanRoute) },
                            viewModel = sourcesViewModel
                        )
                    }

                    composable<QrScanRoute> {
                        QrScannerScreen(
                            onBack = { navController.popBackStack() },
                            onQrScanned = { scanned ->
                                navController.popBackStack()
                                sourcesViewModel.previewConfigInput(scanned)
                            }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            updateViewModel = updateViewModel
                        )
                    }

                    composable<GlassDemoRoute> {
                        Box(Modifier.fillMaxSize()) {
                            LiquidGlassDemoScreen(
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                forceOpaqueFallback = forceOpaqueFallback,
                                onForceOpaqueFallbackChange = onForceOpaqueFallbackChange
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, end = 16.dp)
                                    .clip(Capsule())
                                    .background(palette.canvasBase.copy(alpha = 0.72f))
                                    .clickable { navController.popBackStack() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("返回应用", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            // Adaptive floating Liquid Glass navigation: bottom tabs on phone, left rail on tablet/foldable
            if (showTopLevelNav) {
                if (!isExpandedWidth) {
                    ProgressiveEdgeBlur(
                        backdrop = tabBackdrop,
                        edge = ProgressiveBlurEdge.BOTTOM,
                        height = 104.dp,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                    LiquidBottomTabs(
                        selectedTabIndex = { selectedTabIndex.coerceAtLeast(0) },
                        onTabSelected = ::navigateToTab,
                        backdrop = tabBackdrop,
                        tabsCount = tabs.size,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                            .fillMaxWidth()
                    ) {
                        tabs.forEach { tab ->
                            RootTabItem(
                                tab = tab,
                                selected = selectedTabIndex == tab.index,
                                onClick = { navigateToTab(tab.index) }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
                            .width(72.dp)
                            .liquidGlassSurface(
                                backdrop = tabBackdrop,
                                shape = RoundedRectangle(28.dp),
                                blurRadius = 10.dp,
                                refractionHeight = 14.dp,
                                refractionAmount = 22.dp
                            )
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        tabs.forEach { tab ->
                            val selected = selectedTabIndex == tab.index
                            val tint = if (selected) palette.accentPrimary else palette.textSecondary
                            val railView = LocalView.current
                            Column(
                                modifier = Modifier
                                    .clip(RoundedRectangle(18.dp))
                                    .background(
                                        if (selected) palette.accentPrimary.copy(alpha = 0.18f)
                                        else palette.canvasBase.copy(alpha = 0f)
                                    )
                                    .clickable {
                                        val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                            HapticFeedbackConstants.SEGMENT_TICK
                                        } else {
                                            HapticFeedbackConstants.KEYBOARD_TAP
                                        }
                                        railView.performHapticFeedback(feedback)
                                        navigateToTab(tab.index)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tint
                                )
                            }
                        }
                    }
                }
            }

            // Global floating Liquid Glass clipboard auto-detect prompt on top-level tabs
            val clipCandidate = sourcesUiState.clipboardCandidate
            if (showTopLevelNav && clipCandidate != null) {
                val promptBackdrop = rememberLayerBackdrop()
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            start = if (isExpandedWidth) 104.dp else 16.dp,
                            end = 16.dp,
                            bottom = if (isExpandedWidth) 20.dp else 94.dp
                        )
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            backdrop = tabBackdrop,
                            shape = RoundedRectangle(22.dp),
                            blurRadius = 10.dp,
                            refractionHeight = 14.dp,
                            refractionAmount = 24.dp,
                            surfaceTint = palette.contentScrim,
                            exportedBackdrop = promptBackdrop
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "检测到剪贴板片源配置",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = clipCandidate,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiquidButton(
                        onClick = {
                            navController.navigate(SourcesRoute)
                            sourcesViewModel.importFromClipboard()
                        },
                        backdrop = promptBackdrop,
                        tint = palette.accentPrimary,
                        minHeight = 36.dp
                    ) {
                        Text("导入", style = MaterialTheme.typography.labelMedium, color = palette.accentOnColor)
                    }
                    Text(
                        text = "忽略",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textTertiary,
                        modifier = Modifier
                            .clickable { sourcesViewModel.dismissClipboardCandidate() }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }

            // Global Liquid Glass GitHub Release update dialog
            if (updateUiState.showDialog && updateUiState.availableUpdate != null) {
                LiquidUpdateDialog(
                    state = updateUiState,
                    backdrop = tabBackdrop,
                    onStartDownload = { updateViewModel.startDownload(context) },
                    onCancelDownload = updateViewModel::cancelDownload,
                    onInstallApk = { updateViewModel.installDownloadedApk(context) },
                    onOpenInstallPermission = { updateViewModel.openInstallPermissionSettings(context) },
                    onOpenInBrowser = { updateViewModel.openReleaseInBrowser(context) },
                    onDismiss = updateViewModel::dismissDialog,
                    onIgnoreVersion = updateViewModel::ignoreThisVersion
                )
            }
        }
    }
}

@Composable
private fun RowScope.RootTabItem(
    tab: TopTabSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val tint = if (selected) palette.accentPrimary else palette.textSecondary
    LiquidBottomTab(onClick = onClick) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

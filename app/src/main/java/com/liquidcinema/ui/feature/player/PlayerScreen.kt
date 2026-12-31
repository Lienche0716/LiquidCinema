package com.liquidcinema.ui.feature.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.player.BrightnessVolumeHelper
import com.liquidcinema.ui.components.glass.LiquidSlider
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.delay
import java.util.Locale

private enum class PlayerDrawerPanel {
    NONE,
    EPISODES,
    ROUTES,
    SPEED,
    TRACKS
}

private enum class GestureHudType {
    NONE,
    BRIGHTNESS,
    VOLUME
}

/**
 * Immersive landscape Media3 ExoPlayer screen with auto-hiding Liquid Glass control chrome,
 * scrub time-preview slider, brightness/volume vertical gestures, multi-audio & external subtitle
 * loading, episode/route drawers, and automatic cross-source failover with progress resume.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    sourceId: String,
    vodId: String,
    videoKey: String,
    routeIndex: Int,
    episodeIndex: Int,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalLiquidPalette.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val runtime by viewModel.runtimeState.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawerPanel.NONE) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    var gestureHudType by remember { mutableStateOf(GestureHudType.NONE) }
    var gestureHudFraction by remember { mutableFloatStateOf(0.5f) }

    BackHandler(enabled = activeDrawer != PlayerDrawerPanel.NONE) {
        activeDrawer = PlayerDrawerPanel.NONE
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "外挂字幕"
            viewModel.loadExternalSubtitle(uri, fileName)
        }
    }

    LaunchedEffect(sourceId, vodId, videoKey, routeIndex, episodeIndex) {
        viewModel.initialize(sourceId, vodId, videoKey, routeIndex, episodeIndex)
    }

    // Immersive landscape + hidden system bars + keep screen on while playing
    DisposableEffect(activity) {
        val win = activity?.window
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = win?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            viewModel.flushProgress()
            controller?.show(WindowInsetsCompat.Type.systemBars())
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = prevOrientation
        }
    }

    // Pause cleanly on lifecycle backgrounding
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.flushProgress()
                viewModel.playerController.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-hide controls after 4.5s while playing and not interacting
    LaunchedEffect(controlsVisible, runtime.isPlaying, isScrubbing, activeDrawer) {
        if (controlsVisible && runtime.isPlaying && !isScrubbing && activeDrawer == PlayerDrawerPanel.NONE) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    // Auto-dismiss failover toast after 4s
    LaunchedEffect(uiState.failoverNotice) {
        if (uiState.failoverNotice != null) {
            delay(4_000L)
            viewModel.clearFailoverNotice()
        }
    }

    val durationMs = runtime.durationMs.coerceAtLeast(1L)
    val displayPosMs = if (isScrubbing) scrubPositionMs.toLong() else runtime.positionMs

    // Lightweight coordinate-independent ambient glass backdrop so player control bars get true
    // AGSL Liquid Glass refraction & specular rim highlights without copying hardware video frames.
    val playerGlassBackdrop = remember(palette) {
        object : Backdrop {
            override val isCoordinatesDependent: Boolean = false
            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?
            ) {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.canvasElevated.copy(alpha = 0.72f),
                            palette.canvasBase.copy(alpha = 0.66f),
                            palette.accentPrimary.copy(alpha = 0.16f)
                        )
                    )
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Hardware Media3 PlayerView surface (no default controller UI — Compose owns controls)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = viewModel.playerController.exoPlayer
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player !== viewModel.playerController.exoPlayer) {
                    view.player = viewModel.playerController.exoPlayer
                }
            }
        )

        // 2. Full-screen touch gesture layer (tap to toggle controls, double-tap seek, left/right brightness/volume)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (activeDrawer != PlayerDrawerPanel.NONE) {
                                activeDrawer = PlayerDrawerPanel.NONE
                            } else {
                                controlsVisible = !controlsVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) {
                                viewModel.playerController.seekBy(-10_000L)
                            } else {
                                viewModel.playerController.seekBy(10_000L)
                            }
                        }
                    )
                }
                .pointerInput(activity) {
                    var startX = 0f
                    var runningValue = 0.5f
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            startX = offset.x
                            val isLeft = startX < size.width / 2f
                            gestureHudType = if (isLeft) GestureHudType.BRIGHTNESS else GestureHudType.VOLUME
                            runningValue = if (isLeft && activity != null) {
                                BrightnessVolumeHelper.getCurrentBrightness(activity)
                            } else {
                                BrightnessVolumeHelper.getCurrentVolumeFraction(context)
                            }
                            gestureHudFraction = runningValue
                        },
                        onDragEnd = { gestureHudType = GestureHudType.NONE },
                        onDragCancel = { gestureHudType = GestureHudType.NONE },
                        onVerticalDrag = { _, dragAmount ->
                            val delta = -dragAmount / (size.height.coerceAtLeast(1) * 0.72f)
                            runningValue = (runningValue + delta).coerceIn(0f, 1f)
                            gestureHudFraction = if (gestureHudType == GestureHudType.BRIGHTNESS && activity != null) {
                                BrightnessVolumeHelper.setBrightness(activity, runningValue)
                            } else {
                                BrightnessVolumeHelper.setVolumeFraction(context, runningValue)
                            }
                        }
                    )
                }
        )

        // 3. Buffering spinner
        if (runtime.isBuffering && uiState.fatalError == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(Capsule())
                    .background(palette.canvasBase.copy(alpha = 0.74f))
                    .border(0.8.dp, palette.glassBorderHighlight.copy(alpha = 0.55f), Capsule())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.accentPrimary
                    )
                    Text(
                        text = "正在缓冲…",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }
        }

        // 4. Brightness / Volume Floating Glass HUD
        AnimatedVisibility(
            visible = gestureHudType != GestureHudType.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                modifier = Modifier
                    .clip(Capsule())
                    .background(palette.canvasBase.copy(alpha = 0.78f))
                    .border(0.9.dp, palette.glassBorderHighlight.copy(alpha = 0.65f), Capsule())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (gestureHudType == GestureHudType.BRIGHTNESS) {
                        Icons.Rounded.Brightness6
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${if (gestureHudType == GestureHudType.BRIGHTNESS) "亮度" else "音量"} ${(gestureHudFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
            }
        }

        // 5. Auto-failover / Subtitle toast pill (hidden while side drawer is open to prevent overlap)
        AnimatedVisibility(
            visible = uiState.failoverNotice != null && activeDrawer == PlayerDrawerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 74.dp, start = 24.dp, end = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(palette.canvasBase.copy(alpha = 0.86f))
                    .border(0.85.dp, palette.accentPrimary.copy(alpha = 0.78f), Capsule())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = uiState.failoverNotice.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 6. Auto-hiding Top & Bottom Liquid Glass Control Chrome
        AnimatedVisibility(
            visible = controlsVisible && uiState.fatalError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.65f),
                                0.28f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .displayCutoutPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Top Glass Header Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            backdrop = playerGlassBackdrop,
                            shape = Capsule(),
                            blurRadius = 10.dp,
                            refractionHeight = 12.dp,
                            refractionAmount = 22.dp,
                            surfaceTint = palette.canvasBase.copy(alpha = 0.56f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(Capsule())
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = palette.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildString {
                                append(uiState.video?.title ?: "正在加载…")
                                uiState.activeEpisode?.title?.let { append(" · $it") }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        uiState.activeRoute?.let { r ->
                            Text(
                                text = "${r.sourceName} · ${r.routeName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    // Quick top glass pills for Route, Speed, Tracks/Subtitles
                    PlayerChromePill(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "线路",
                        onClick = { activeDrawer = PlayerDrawerPanel.ROUTES }
                    )
                    PlayerChromePill(
                        icon = Icons.Rounded.Speed,
                        label = "${runtime.playbackSpeed}x",
                        onClick = { activeDrawer = PlayerDrawerPanel.SPEED }
                    )
                    PlayerChromePill(
                        icon = Icons.Rounded.ClosedCaption,
                        label = "音轨/字幕",
                        onClick = { activeDrawer = PlayerDrawerPanel.TRACKS }
                    )
                }

                // Bottom Liquid Glass Control Dock
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag-to-scrub preview timestamp bubble
                    if (isScrubbing) {
                        Box(
                            modifier = Modifier
                                .clip(Capsule())
                                .background(palette.canvasBase.copy(alpha = 0.88f))
                                .border(0.9.dp, palette.accentPrimary, Capsule())
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${formatTimeMs(scrubPositionMs.toLong())} / ${formatTimeMs(durationMs)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accentPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                backdrop = playerGlassBackdrop,
                                shape = RoundedRectangle(24.dp),
                                blurRadius = 10.dp,
                                refractionHeight = 14.dp,
                                refractionAmount = 24.dp,
                                surfaceTint = palette.canvasBase.copy(alpha = 0.58f)
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Glass scrubber bar + timestamps
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = formatTimeMs(displayPosMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                            LiquidSlider(
                                value = { (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                                onValueChange = { fraction ->
                                    scrubPositionMs = fraction * durationMs.toFloat()
                                    if (!isScrubbing) {
                                        viewModel.playerController.seekTo(scrubPositionMs.toLong())
                                    }
                                },
                                valueRange = 0f..1f,
                                backdrop = playerGlassBackdrop,
                                onDragStateChange = { dragging ->
                                    if (dragging) {
                                        scrubPositionMs = runtime.positionMs.toFloat()
                                        isScrubbing = true
                                    } else {
                                        isScrubbing = false
                                        viewModel.playerController.seekTo(scrubPositionMs.toLong())
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatTimeMs(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }

                        // Playback transport & Episode drawer button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlayerTransportIconButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    desc = "上一集",
                                    enabled = uiState.episodeIndex > 0,
                                    onClick = viewModel::playPreviousEpisodeIfAvailable
                                )
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(Capsule())
                                        .background(palette.accentPrimary)
                                        .clickable { viewModel.playerController.togglePlayPause() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (runtime.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (runtime.isPlaying) "暂停" else "播放",
                                        tint = palette.accentOnColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                val totalEps = uiState.activeRoute?.episodes?.size ?: 0
                                PlayerTransportIconButton(
                                    icon = Icons.Rounded.SkipNext,
                                    desc = "下一集",
                                    enabled = uiState.episodeIndex < totalEps - 1,
                                    onClick = viewModel::playNextEpisodeIfAvailable
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlayerChromePill(
                                    icon = Icons.Rounded.Subtitles,
                                    label = runtime.externalSubtitleLabel ?: "加载外挂字幕",
                                    onClick = { subtitlePicker.launch(arrayOf("*/*")) }
                                )
                                PlayerChromePill(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    label = "选集 (${uiState.episodeIndex + 1}/${uiState.activeRoute?.episodes?.size ?: 0})",
                                    onClick = { activeDrawer = PlayerDrawerPanel.EPISODES }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Side Glass Drawer for Episodes / Routes / Speed / Audio & Subtitles
        AnimatedVisibility(
            visible = activeDrawer != PlayerDrawerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(min = 280.dp, max = 360.dp)
                .displayCutoutPadding()
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassSurface(
                        backdrop = playerGlassBackdrop,
                        shape = RoundedRectangle(26.dp),
                        blurRadius = 12.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 24.dp,
                        surfaceTint = palette.canvasBase.copy(alpha = 0.90f)
                    )
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeDrawer) {
                    PlayerDrawerPanel.EPISODES -> {
                        Text("选择剧集", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        val eps = uiState.activeRoute?.episodes.orEmpty()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            eps.forEachIndexed { idx, ep ->
                                DrawerOptionPill(
                                    label = ep.title,
                                    selected = idx == uiState.episodeIndex,
                                    onClick = {
                                        viewModel.switchEpisode(idx)
                                        activeDrawer = PlayerDrawerPanel.NONE
                                    }
                                )
                            }
                        }
                    }
                    PlayerDrawerPanel.ROUTES -> {
                        Text("切换线路 / 来源（保留进度续播）", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        uiState.video?.routes.orEmpty().forEachIndexed { idx, r ->
                            DrawerOptionPill(
                                label = "${r.sourceName} · ${r.routeName} (${r.episodes.size}集)",
                                selected = idx == uiState.routeIndex,
                                onClick = {
                                    viewModel.switchRoute(idx, keepPosition = true)
                                    activeDrawer = PlayerDrawerPanel.NONE
                                },
                                fullWidth = true
                            )
                        }
                    }
                    PlayerDrawerPanel.SPEED -> {
                        Text("播放倍速", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                                DrawerOptionPill(
                                    label = "${spd}x",
                                    selected = runtime.playbackSpeed == spd,
                                    onClick = {
                                        viewModel.setPlaybackSpeed(spd)
                                        activeDrawer = PlayerDrawerPanel.NONE
                                    }
                                )
                            }
                        }
                    }
                    PlayerDrawerPanel.TRACKS -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Audiotrack, null, tint = palette.accentPrimary, modifier = Modifier.size(18.dp))
                            Text("音轨选择", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        }
                        if (runtime.audioTracks.isEmpty()) {
                            Text("当前流仅含默认音轨", style = MaterialTheme.typography.bodyMedium, color = palette.textTertiary)
                        } else {
                            runtime.audioTracks.forEach { track ->
                                DrawerOptionPill(
                                    label = track.label,
                                    selected = track.selected,
                                    onClick = { viewModel.selectAudioTrack(track) },
                                    fullWidth = true
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.ClosedCaption, null, tint = palette.accentPrimary, modifier = Modifier.size(18.dp))
                            Text("字幕轨道", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        }
                        DrawerOptionPill(
                            label = "关闭字幕",
                            selected = runtime.subtitleTracks.none { it.selected },
                            onClick = { viewModel.selectSubtitleTrack(null) },
                            fullWidth = true
                        )
                        runtime.subtitleTracks.forEach { sub ->
                            DrawerOptionPill(
                                label = sub.label,
                                selected = sub.selected,
                                onClick = { viewModel.selectSubtitleTrack(sub) },
                                fullWidth = true
                            )
                        }
                        DrawerOptionPill(
                            label = "+ 导入本地外挂字幕 (SRT / VTT / ASS)",
                            selected = false,
                            onClick = { subtitlePicker.launch(arrayOf("*/*")) },
                            fullWidth = true
                        )
                    }
                    PlayerDrawerPanel.NONE -> Unit
                }
            }
        }

        // 8. Fatal / All-routes-failed error overlay with manual route switch & retry
        uiState.fatalError?.let { errMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .clip(RoundedRectangle(26.dp))
                        .background(palette.canvasElevated)
                        .border(0.9.dp, palette.statusError.copy(alpha = 0.65f), RoundedRectangle(26.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = palette.statusError,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DrawerOptionPill(label = "返回详情", selected = false, onClick = onBack)
                        if ((uiState.video?.routes?.size ?: 0) > 1) {
                            DrawerOptionPill(
                                label = "手动切线路",
                                selected = false,
                                onClick = { activeDrawer = PlayerDrawerPanel.ROUTES }
                            )
                        }
                        DrawerOptionPill(label = "重试播放", selected = true, onClick = viewModel::retryCurrent)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerChromePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    Row(
        modifier = Modifier
            .clip(Capsule())
            .background(palette.canvasBase.copy(alpha = 0.56f))
            .border(0.75.dp, palette.glassBorderSubtle, Capsule())
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerTransportIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(Capsule())
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) palette.textPrimary else palette.textTertiary.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DrawerOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    fullWidth: Boolean = false
) {
    val palette = LocalLiquidPalette.current
    Box(
        modifier = Modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .clip(Capsule())
            .background(if (selected) palette.accentPrimary else palette.canvasElevated)
            .border(
                0.8.dp,
                if (selected) palette.accentPrimary else palette.glassBorderSubtle,
                Capsule()
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.accentOnColor else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

package com.liquidcinema.ui.feature.player

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.repository.VideoSelectionStore
import com.liquidcinema.player.AutoFailoverManager
import com.liquidcinema.player.LiquidPlayerController
import com.liquidcinema.player.MediaTrackOption
import com.liquidcinema.player.PlayerRuntimeState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import javax.inject.Inject

data class PlayerScreenUiState(
    val isLoadingMetadata: Boolean = true,
    val video: Video? = null,
    val routeIndex: Int = 0,
    val episodeIndex: Int = 0,
    val failoverNotice: String? = null,
    val fatalError: String? = null
) {
    val activeRoute: PlayRoute?
        get() = video?.routes?.getOrNull(routeIndex)

    val activeEpisode: Episode?
        get() = activeRoute?.episodes?.getOrNull(episodeIndex)
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    okHttpClient: OkHttpClient,
    private val catalogRepository: VideoCatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val selectionStore: VideoSelectionStore
) : ViewModel() {

    private val failoverManager = AutoFailoverManager()
    private var currentVideoKey: String = ""
    private var autoFailoverEnabled: Boolean = true
    private var defaultSpeed: Float = 1.0f
    private var initializedKey: String? = null

    private val _uiState = MutableStateFlow(PlayerScreenUiState())
    val uiState: StateFlow<PlayerScreenUiState> = _uiState.asStateFlow()

    val playerController = LiquidPlayerController(
        context = appContext,
        okHttpClient = okHttpClient,
        scope = viewModelScope,
        onPlaybackFailureOrStall = { reason, resumeMs -> handlePlaybackFailure(reason, resumeMs) },
        onProgressTick = { pos, dur -> persistProgress(pos, dur) },
        onEpisodeCompleted = { playNextEpisodeIfAvailable() }
    )

    val runtimeState: StateFlow<PlayerRuntimeState> = playerController.state

    fun initialize(
        sourceId: String,
        vodId: String,
        videoKey: String,
        initialRouteIndex: Int,
        initialEpisodeIndex: Int
    ) {
        val initSig = "$videoKey|$initialRouteIndex|$initialEpisodeIndex"
        if (initializedKey == initSig) return
        initializedKey = initSig
        currentVideoKey = videoKey
        failoverManager.reset()

        viewModelScope.launch {
            val settings = settingsRepository.getCurrent()
            autoFailoverEnabled = settings.autoFailoverEnabled
            defaultSpeed = settings.defaultPlaybackSpeed

            val seeded = selectionStore.get(videoKey)
            val resolvedVideo = if (seeded != null && seeded.routes.isNotEmpty()) {
                seeded
            } else {
                catalogRepository.getVideoDetail(sourceId, vodId, seeded).getOrNull() ?: seeded
            }

            if (resolvedVideo == null || resolvedVideo.routes.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoadingMetadata = false,
                        video = resolvedVideo,
                        fatalError = "未找到可播放的直链剧集，请返回更换片源"
                    )
                }
                return@launch
            }

            selectionStore.put(videoKey, resolvedVideo)
            val safeRoute = initialRouteIndex.coerceIn(0, resolvedVideo.routes.lastIndex)
            val route = resolvedVideo.routes[safeRoute]
            val safeEp = initialEpisodeIndex.coerceIn(0, (route.episodes.size - 1).coerceAtLeast(0))

            // Restore last watched position if resuming the same episode.
            val history = userLibraryRepository.getWatchHistory(videoKey)
            val resumeMs = if (history != null && history.episodeIndex == safeEp) {
                history.positionMs
            } else {
                0L
            }

            _uiState.update {
                it.copy(
                    isLoadingMetadata = false,
                    video = resolvedVideo,
                    routeIndex = safeRoute,
                    episodeIndex = safeEp,
                    fatalError = null
                )
            }
            startEpisodePlayback(safeRoute, safeEp, resumeMs)
        }
    }

    fun switchEpisode(episodeIndex: Int) {
        val video = _uiState.value.video ?: return
        val route = video.routes.getOrNull(_uiState.value.routeIndex) ?: return
        val safeEp = episodeIndex.coerceIn(0, (route.episodes.size - 1).coerceAtLeast(0))
        failoverManager.reset()
        _uiState.update { it.copy(episodeIndex = safeEp, failoverNotice = null, fatalError = null) }
        startEpisodePlayback(_uiState.value.routeIndex, safeEp, 0L)
    }

    fun switchRoute(newRouteIndex: Int, keepPosition: Boolean = true) {
        val video = _uiState.value.video ?: return
        if (newRouteIndex !in video.routes.indices) return
        val resumeMs = if (keepPosition) runtimeState.value.positionMs else 0L
        val targetRoute = video.routes[newRouteIndex]
        val safeEp = _uiState.value.episodeIndex.coerceIn(0, (targetRoute.episodes.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                routeIndex = newRouteIndex,
                episodeIndex = safeEp,
                failoverNotice = "已切换至「${targetRoute.sourceName} · ${targetRoute.routeName}」",
                fatalError = null
            )
        }
        startEpisodePlayback(newRouteIndex, safeEp, resumeMs)
    }

    fun retryCurrent() {
        val st = _uiState.value
        val pos = runtimeState.value.positionMs
        _uiState.update { it.copy(fatalError = null, failoverNotice = null) }
        startEpisodePlayback(st.routeIndex, st.episodeIndex, pos)
    }

    fun playNextEpisodeIfAvailable() {
        val route = _uiState.value.activeRoute ?: return
        val next = _uiState.value.episodeIndex + 1
        if (next in route.episodes.indices) {
            switchEpisode(next)
        }
    }

    fun playPreviousEpisodeIfAvailable() {
        val prev = _uiState.value.episodeIndex - 1
        if (prev >= 0) {
            switchEpisode(prev)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
    }

    fun selectAudioTrack(option: MediaTrackOption) {
        playerController.selectAudioTrack(option)
    }

    fun selectSubtitleTrack(option: MediaTrackOption?) {
        playerController.selectSubtitleTrack(option)
    }

    fun loadExternalSubtitle(uri: Uri, label: String) {
        playerController.attachExternalSubtitle(uri, label)
        _uiState.update { it.copy(failoverNotice = "已挂载外挂字幕：$label") }
    }

    fun clearFailoverNotice() {
        _uiState.update { it.copy(failoverNotice = null) }
    }

    fun flushProgress() {
        val rt = runtimeState.value
        persistProgress(rt.positionMs, rt.durationMs, surviveClear = true)
    }

    private fun startEpisodePlayback(routeIndex: Int, episodeIndex: Int, startPositionMs: Long) {
        val video = _uiState.value.video ?: return
        val route = video.routes.getOrNull(routeIndex) ?: return
        val ep = route.episodes.getOrNull(episodeIndex) ?: return
        if (ep.url.isBlank()) {
            _uiState.update { it.copy(fatalError = "该演示条目未关联真实流媒体直链，请先导入片源播放真实影片") }
            return
        }
        playerController.playStream(
            url = ep.url,
            startPositionMs = startPositionMs,
            speed = defaultSpeed
        )
        persistProgress(startPositionMs, runtimeState.value.durationMs)
    }

    private fun handlePlaybackFailure(reason: String, resumePositionMs: Long) {
        val st = _uiState.value
        val video = st.video ?: return
        if (autoFailoverEnabled) {
            val nextRouteIdx = failoverManager.findNextCandidateRouteIndex(
                routes = video.routes,
                currentRouteIndex = st.routeIndex,
                episodeIndex = st.episodeIndex
            )
            if (nextRouteIdx != null) {
                val targetRoute = video.routes[nextRouteIdx]
                val safeEp = st.episodeIndex.coerceIn(0, (targetRoute.episodes.size - 1).coerceAtLeast(0))
                val shortReason = when {
                    reason.contains("404") || reason.contains("HTTP") -> "线路不可用"
                    reason.contains("缓冲") -> "缓冲超时"
                    else -> "网络波动"
                }
                _uiState.update {
                    it.copy(
                        routeIndex = nextRouteIdx,
                        episodeIndex = safeEp,
                        failoverNotice = "原线路$shortReason，已自动切换至「${targetRoute.routeName}」续播",
                        fatalError = null
                    )
                }
                startEpisodePlayback(nextRouteIdx, safeEp, resumePositionMs)
                return
            }
        }
        _uiState.update {
            it.copy(
                fatalError = "播放失败（$reason），同片所有备用线路均已尝试。请检查网络或手动切换其他片源。"
            )
        }
    }

    private fun persistProgress(positionMs: Long, durationMs: Long, surviveClear: Boolean = false) {
        val st = _uiState.value
        val video = st.video ?: return
        val route = st.activeRoute ?: return
        val ep = st.activeEpisode ?: return
        if (currentVideoKey.isBlank()) return

        val record = WatchHistory(
            videoKey = currentVideoKey,
            sourceId = video.sourceId,
            vodId = video.vodId,
            title = video.title,
            posterUrl = video.posterUrl,
            year = video.year,
            routeName = route.routeName,
            episodeIndex = ep.index,
            episodeTitle = ep.title,
            episodeUrl = ep.url,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis()
        )
        val targetScope = if (surviveClear) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO)
        } else {
            viewModelScope
        }
        targetScope.launch {
            userLibraryRepository.saveWatchProgress(record)
        }
    }

    override fun onCleared() {
        flushProgress()
        playerController.release()
        super.onCleared()
    }
}

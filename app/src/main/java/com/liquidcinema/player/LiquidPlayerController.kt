package com.liquidcinema.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.liquidcinema.data.remote.ConfigUrlFetcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class PlayerRuntimeState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val subtitleTracks: List<MediaTrackOption> = emptyList(),
    val externalSubtitleLabel: String? = null,
    val errorMessage: String? = null
)

/**
 * Lifecycle-aware wrapper around Media3 [ExoPlayer] supporting HLS (m3u8), MP4, multi-audio,
 * embedded & external subtitles, playback speed, buffer stall detection, and position polling.
 */
class LiquidPlayerController(
    context: Context,
    okHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val onPlaybackFailureOrStall: (reason: String, resumePositionMs: Long) -> Unit,
    private val onProgressTick: (positionMs: Long, durationMs: Long) -> Unit,
    private val onEpisodeCompleted: () -> Unit
) {
    private val _state = MutableStateFlow(PlayerRuntimeState())
    val state: StateFlow<PlayerRuntimeState> = _state.asStateFlow()

    private var currentStreamUrl: String = ""
    private var currentExternalSubtitle: MediaItem.SubtitleConfiguration? = null
    private var pollJob: Job? = null
    private var stallJob: Job? = null
    private var tickCounter = 0

    @OptIn(UnstableApi::class)
    val exoPlayer: ExoPlayer = run {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(ConfigUrlFetcher.USER_AGENT)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update {
                it.copy(
                    isBuffering = buffering,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }
            if (buffering && exoPlayer.playWhenReady) {
                armBufferStallWatchdog()
            } else {
                stallJob?.cancel()
            }
            if (playbackState == Player.STATE_READY) {
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (dur > 0L) {
                    onProgressTick(pos, dur)
                }
            }
            if (playbackState == Player.STATE_ENDED) {
                onEpisodeCompleted()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            _state.update {
                it.copy(
                    audioTracks = TrackSelectorHelper.extractTracks(tracks, C.TRACK_TYPE_AUDIO),
                    subtitleTracks = TrackSelectorHelper.extractTracks(tracks, C.TRACK_TYPE_TEXT)
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stallJob?.cancel()
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val msg = error.errorCodeName + (error.cause?.message?.let { ": $it" } ?: "")
            _state.update { it.copy(isBuffering = false, isPlaying = false, errorMessage = msg) }
            onPlaybackFailureOrStall(msg, pos)
        }
    }

    init {
        exoPlayer.addListener(listener)
        startPolling()
    }

    fun playStream(
        url: String,
        startPositionMs: Long = 0L,
        speed: Float = _state.value.playbackSpeed,
        externalSubtitle: MediaItem.SubtitleConfiguration? = currentExternalSubtitle
    ) {
        if (url.isBlank()) {
            _state.update { it.copy(errorMessage = "当前剧集播放地址为空") }
            return
        }
        currentStreamUrl = url
        currentExternalSubtitle = externalSubtitle
        _state.update {
            it.copy(
                errorMessage = null,
                isBuffering = true,
                playbackSpeed = speed,
                externalSubtitleLabel = externalSubtitle?.label
            )
        }

        val itemBuilder = MediaItem.Builder().setUri(url)
        if (externalSubtitle != null) {
            itemBuilder.setSubtitleConfigurations(listOf(externalSubtitle))
        }

        exoPlayer.setMediaItem(itemBuilder.build(), startPositionMs.coerceAtLeast(0L))
        exoPlayer.playbackParameters = PlaybackParameters(speed)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    fun attachExternalSubtitle(uri: Uri, label: String = "外挂字幕") {
        val config = TrackSelectorHelper.buildExternalSubtitleConfig(uri, label)
        val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (currentStreamUrl.isNotBlank()) {
            playStream(
                url = currentStreamUrl,
                startPositionMs = resumePos,
                speed = _state.value.playbackSpeed,
                externalSubtitle = config
            )
        } else {
            currentExternalSubtitle = config
            _state.update { it.copy(externalSubtitleLabel = label) }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, exoPlayer.duration.coerceAtLeast(positionMs))
        exoPlayer.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun selectAudioTrack(option: MediaTrackOption) {
        TrackSelectorHelper.selectTrack(exoPlayer, C.TRACK_TYPE_AUDIO, option)
    }

    fun selectSubtitleTrack(option: MediaTrackOption?) {
        TrackSelectorHelper.selectTrack(exoPlayer, C.TRACK_TYPE_TEXT, option)
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun release() {
        pollJob?.cancel()
        stallJob?.cancel()
        exoPlayer.removeListener(listener)
        exoPlayer.release()
    }

    private fun armBufferStallWatchdog() {
        stallJob?.cancel()
        stallJob = scope.launch {
            delay(BUFFER_STALL_TIMEOUT_MS)
            if (exoPlayer.playbackState == Player.STATE_BUFFERING && exoPlayer.playWhenReady) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                onPlaybackFailureOrStall("缓冲超时", pos)
            }
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                _state.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buf
                    )
                }
                tickCounter++
                if (tickCounter % 5 == 0 && pos > 0L) {
                    onProgressTick(pos, dur)
                }
                delay(1_000L)
            }
        }
    }

    companion object {
        private const val BUFFER_STALL_TIMEOUT_MS = 12_000L
    }
}

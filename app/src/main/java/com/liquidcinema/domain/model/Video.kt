package com.liquidcinema.domain.model

/**
 * Single playable episode belonging to a specific route and source.
 */
data class Episode(
    val index: Int,
    val title: String,
    val url: String,
    val routeName: String,
    val sourceId: String
)

/**
 * A playback route/line (e.g. "m3u8", "HD线路") provided by a specific source.
 */
data class PlayRoute(
    val id: String,
    val sourceId: String,
    val sourceName: String,
    val routeName: String,
    val episodes: List<Episode>
)

/**
 * Unified video domain model organizing playable streams in a three-level hierarchy:
 * Source -> PlayRoute -> Episode.
 */
data class Video(
    val id: String,
    val sourceId: String,
    val sourceName: String,
    val vodId: String,
    val title: String,
    val normalizedTitle: String,
    val year: String = "",
    val area: String = "",
    val posterUrl: String? = null,
    val synopsis: String = "",
    val rating: String = "",
    val category: String = "",
    val actor: String = "",
    val director: String = "",
    val remarks: String = "",
    val routes: List<PlayRoute> = emptyList(),
    val sourceCount: Int = 1,
    val altSourceRefs: List<VideoSourceRef> = emptyList()
)

/**
 * Reference to the same title on another source for on-demand detail hydration or failover.
 */
data class VideoSourceRef(
    val sourceId: String,
    val sourceName: String,
    val vodId: String
)

data class VideoCategory(
    val id: String,
    val name: String
)

data class WatchHistory(
    val videoKey: String,
    val sourceId: String,
    val vodId: String,
    val title: String,
    val posterUrl: String?,
    val year: String,
    val routeName: String,
    val episodeIndex: Int,
    val episodeTitle: String,
    val episodeUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class FavoriteItem(
    val videoKey: String,
    val sourceId: String,
    val vodId: String,
    val title: String,
    val posterUrl: String?,
    val year: String,
    val rating: String,
    val area: String,
    val category: String,
    val addedAt: Long
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.DEEP_SEA,
    val forceOpaqueFallback: Boolean = false,
    val autoRefreshHours: Int = 12,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoFailoverEnabled: Boolean = true,
    val tmdbApiKey: String = "",
    val dismissedClipboardHash: String = "",
    val ignoredUpdateTag: String = ""
)

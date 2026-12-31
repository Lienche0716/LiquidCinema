package com.liquidcinema.domain.repository

import com.liquidcinema.domain.model.AppSettings
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.WatchHistory
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun getCurrent(): AppSettings
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setForceOpaqueFallback(enabled: Boolean)
    suspend fun setAutoRefreshHours(hours: Int)
    suspend fun setDefaultPlaybackSpeed(speed: Float)
    suspend fun setAutoFailoverEnabled(enabled: Boolean)
    suspend fun setTmdbApiKey(apiKey: String)
    suspend fun setDismissedClipboardHash(hash: String)
    suspend fun setIgnoredUpdateTag(tag: String)
}

interface UserLibraryRepository {
    fun observeWatchHistory(limit: Int = 50): Flow<List<WatchHistory>>
    fun observeWatchHistoryForVideo(videoKey: String): Flow<WatchHistory?>
    suspend fun getWatchHistory(videoKey: String): WatchHistory?
    suspend fun saveWatchProgress(history: WatchHistory)
    suspend fun removeWatchHistory(videoKey: String)
    suspend fun clearWatchHistory()

    fun observeFavorites(): Flow<List<FavoriteItem>>
    fun observeIsFavorite(videoKey: String): Flow<Boolean>
    suspend fun toggleFavorite(item: FavoriteItem): Boolean

    fun observeSearchHistory(limit: Int = 16): Flow<List<String>>
    suspend fun addSearchQuery(query: String)
    suspend fun removeSearchQuery(query: String)
    suspend fun clearSearchHistory()
}

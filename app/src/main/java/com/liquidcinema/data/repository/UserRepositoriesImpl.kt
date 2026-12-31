package com.liquidcinema.data.repository

import com.liquidcinema.data.local.datastore.SettingsDataStore
import com.liquidcinema.data.local.db.FavoriteDao
import com.liquidcinema.data.local.db.FavoriteEntity
import com.liquidcinema.data.local.db.SearchHistoryDao
import com.liquidcinema.data.local.db.SearchHistoryEntity
import com.liquidcinema.data.local.db.WatchHistoryDao
import com.liquidcinema.data.local.db.WatchHistoryEntity
import com.liquidcinema.domain.model.AppSettings
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsDataStore
) : SettingsRepository {
    override val settings: Flow<AppSettings> = dataStore.settingsFlow
    override suspend fun getCurrent(): AppSettings = dataStore.getCurrent()
    override suspend fun setThemeMode(mode: AppThemeMode) = dataStore.setThemeMode(mode)
    override suspend fun setForceOpaqueFallback(enabled: Boolean) = dataStore.setForceOpaqueFallback(enabled)
    override suspend fun setAutoRefreshHours(hours: Int) = dataStore.setAutoRefreshHours(hours)
    override suspend fun setDefaultPlaybackSpeed(speed: Float) = dataStore.setDefaultPlaybackSpeed(speed)
    override suspend fun setAutoFailoverEnabled(enabled: Boolean) = dataStore.setAutoFailoverEnabled(enabled)
    override suspend fun setTmdbApiKey(apiKey: String) = dataStore.setTmdbApiKey(apiKey)
    override suspend fun setDismissedClipboardHash(hash: String) = dataStore.setDismissedClipboardHash(hash)
    override suspend fun setIgnoredUpdateTag(tag: String) = dataStore.setIgnoredUpdateTag(tag)
}

@Singleton
class UserLibraryRepositoryImpl @Inject constructor(
    private val watchHistoryDao: WatchHistoryDao,
    private val favoriteDao: FavoriteDao,
    private val searchHistoryDao: SearchHistoryDao
) : UserLibraryRepository {

    override fun observeWatchHistory(limit: Int): Flow<List<WatchHistory>> =
        watchHistoryDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeWatchHistoryForVideo(videoKey: String): Flow<WatchHistory?> =
        watchHistoryDao.observeByVideoKey(videoKey).map { it?.toDomain() }

    override suspend fun getWatchHistory(videoKey: String): WatchHistory? =
        watchHistoryDao.getByVideoKey(videoKey)?.toDomain()

    override suspend fun saveWatchProgress(history: WatchHistory) {
        watchHistoryDao.upsert(WatchHistoryEntity.fromDomain(history))
    }

    override suspend fun removeWatchHistory(videoKey: String) {
        watchHistoryDao.deleteByVideoKey(videoKey)
    }

    override suspend fun clearWatchHistory() {
        watchHistoryDao.clearAll()
    }

    override fun observeFavorites(): Flow<List<FavoriteItem>> =
        favoriteDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeIsFavorite(videoKey: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(videoKey)

    override suspend fun toggleFavorite(item: FavoriteItem): Boolean {
        return if (favoriteDao.isFavorite(item.videoKey)) {
            favoriteDao.deleteByVideoKey(item.videoKey)
            false
        } else {
            favoriteDao.upsert(FavoriteEntity.fromDomain(item))
            true
        }
    }

    override fun observeSearchHistory(limit: Int): Flow<List<String>> =
        searchHistoryDao.observeRecent(limit)

    override suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    override suspend fun removeSearchQuery(query: String) {
        searchHistoryDao.delete(query)
    }

    override suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }
}

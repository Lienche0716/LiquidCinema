package com.liquidcinema.data.local.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.WatchHistory
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoKey: String,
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
    fun toDomain(): WatchHistory = WatchHistory(
        videoKey = videoKey,
        sourceId = sourceId,
        vodId = vodId,
        title = title,
        posterUrl = posterUrl,
        year = year,
        routeName = routeName,
        episodeIndex = episodeIndex,
        episodeTitle = episodeTitle,
        episodeUrl = episodeUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(h: WatchHistory): WatchHistoryEntity = WatchHistoryEntity(
            videoKey = h.videoKey,
            sourceId = h.sourceId,
            vodId = h.vodId,
            title = h.title,
            posterUrl = h.posterUrl,
            year = h.year,
            routeName = h.routeName,
            episodeIndex = h.episodeIndex,
            episodeTitle = h.episodeTitle,
            episodeUrl = h.episodeUrl,
            positionMs = h.positionMs,
            durationMs = h.durationMs,
            updatedAt = h.updatedAt
        )
    }
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE videoKey = :videoKey LIMIT 1")
    fun observeByVideoKey(videoKey: String): Flow<WatchHistoryEntity?>

    @Query("SELECT * FROM watch_history WHERE videoKey = :videoKey LIMIT 1")
    suspend fun getByVideoKey(videoKey: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE videoKey = :videoKey")
    suspend fun deleteByVideoKey(videoKey: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val videoKey: String,
    val sourceId: String,
    val vodId: String,
    val title: String,
    val posterUrl: String?,
    val year: String,
    val rating: String,
    val area: String,
    val category: String,
    val addedAt: Long
) {
    fun toDomain(): FavoriteItem = FavoriteItem(
        videoKey = videoKey,
        sourceId = sourceId,
        vodId = vodId,
        title = title,
        posterUrl = posterUrl,
        year = year,
        rating = rating,
        area = area,
        category = category,
        addedAt = addedAt
    )

    companion object {
        fun fromDomain(f: FavoriteItem): FavoriteEntity = FavoriteEntity(
            videoKey = f.videoKey,
            sourceId = f.sourceId,
            vodId = f.vodId,
            title = f.title,
            posterUrl = f.posterUrl,
            year = f.year,
            rating = f.rating,
            area = f.area,
            category = f.category,
            addedAt = f.addedAt
        )
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE videoKey = :videoKey)")
    fun observeIsFavorite(videoKey: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE videoKey = :videoKey)")
    suspend fun isFavorite(videoKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE videoKey = :videoKey")
    suspend fun deleteByVideoKey(videoKey: String)
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long
)

@Dao
interface SearchHistoryDao {
    @Query("SELECT query FROM search_history ORDER BY searchedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Entity(tableName = "cached_payloads")
data class CachedPayloadEntity(
    @PrimaryKey val cacheKey: String,
    val category: String,
    val payloadJson: String,
    val cachedAt: Long
)

@Dao
interface CachedPayloadDao {
    @Query("SELECT * FROM cached_payloads WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): CachedPayloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CachedPayloadEntity)

    @Query("DELETE FROM cached_payloads WHERE cachedAt < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)

    @Query("DELETE FROM cached_payloads")
    suspend fun clearAll()
}

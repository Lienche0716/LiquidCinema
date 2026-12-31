package com.liquidcinema.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SourceEntity::class,
        WatchHistoryEntity::class,
        FavoriteEntity::class,
        SearchHistoryEntity::class,
        CachedPayloadEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class LiquidCinemaDatabase : RoomDatabase() {
    abstract fun sourceDao(): SourceDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun cachedPayloadDao(): CachedPayloadDao
}

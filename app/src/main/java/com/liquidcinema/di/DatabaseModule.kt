package com.liquidcinema.di

import android.content.Context
import androidx.room.Room
import com.liquidcinema.data.local.db.CachedPayloadDao
import com.liquidcinema.data.local.db.FavoriteDao
import com.liquidcinema.data.local.db.LiquidCinemaDatabase
import com.liquidcinema.data.local.db.SearchHistoryDao
import com.liquidcinema.data.local.db.SourceDao
import com.liquidcinema.data.local.db.WatchHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LiquidCinemaDatabase =
        Room.databaseBuilder(
            context,
            LiquidCinemaDatabase::class.java,
            "liquid_cinema.db"
        ).fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideSourceDao(db: LiquidCinemaDatabase): SourceDao = db.sourceDao()

    @Provides
    fun provideWatchHistoryDao(db: LiquidCinemaDatabase): WatchHistoryDao = db.watchHistoryDao()

    @Provides
    fun provideFavoriteDao(db: LiquidCinemaDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    fun provideSearchHistoryDao(db: LiquidCinemaDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideCachedPayloadDao(db: LiquidCinemaDatabase): CachedPayloadDao = db.cachedPayloadDao()
}

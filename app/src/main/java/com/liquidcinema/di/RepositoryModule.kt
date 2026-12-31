package com.liquidcinema.di

import com.liquidcinema.data.repository.RealCatalogRepositoryImpl
import com.liquidcinema.data.repository.SettingsRepositoryImpl
import com.liquidcinema.data.repository.SourceRepositoryImpl
import com.liquidcinema.data.repository.UserLibraryRepositoryImpl
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.SourceRepository
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSourceRepository(impl: SourceRepositoryImpl): SourceRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindUserLibraryRepository(impl: UserLibraryRepositoryImpl): UserLibraryRepository

    @Binds
    @Singleton
    abstract fun bindVideoCatalogRepository(impl: RealCatalogRepositoryImpl): VideoCatalogRepository
}

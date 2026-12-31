package com.liquidcinema.ui.feature.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.data.worker.SourceRefreshScheduler
import com.liquidcinema.domain.model.AppSettings
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.SourceRepository
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val sourceRepository: SourceRepository,
    private val catalogRepository: VideoCatalogRepository,
    private val refreshScheduler: SourceRefreshScheduler
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val watchHistory: StateFlow<List<WatchHistory>> = userLibraryRepository.observeWatchHistory(limit = 30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<FavoriteItem>> = userLibraryRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sources: StateFlow<List<SourceConfig>> = sourceRepository.observeAllSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setForceOpaqueFallback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setForceOpaqueFallback(enabled) }
    }

    fun setAutoRefreshHours(hours: Int) {
        viewModelScope.launch {
            settingsRepository.setAutoRefreshHours(hours)
            refreshScheduler.schedule(appContext, hours)
            _toastMessage.value = "已更新定时刷新间隔为每 $hours 小时"
        }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { settingsRepository.setDefaultPlaybackSpeed(speed) }
    }

    fun setAutoFailover(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoFailoverEnabled(enabled) }
    }

    fun setTmdbApiKey(key: String) {
        viewModelScope.launch {
            settingsRepository.setTmdbApiKey(key)
            _toastMessage.value = if (key.isBlank()) "已关闭 TMDB 元数据补全" else "已保存 TMDB API Key"
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            userLibraryRepository.clearWatchHistory()
            _toastMessage.value = "已清空观看历史"
        }
    }

    fun clearCaches() {
        viewModelScope.launch {
            catalogRepository.clearCaches()
            _toastMessage.value = "已清理本地内存与数据库缓存"
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}

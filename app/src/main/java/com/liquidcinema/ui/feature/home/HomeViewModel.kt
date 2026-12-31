package com.liquidcinema.ui.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.domain.repository.SourceRepository
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.repository.VideoSelectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: VideoCatalogRepository,
    private val sourceRepository: SourceRepository,
    userLibraryRepository: UserLibraryRepository,
    private val selectionStore: VideoSelectionStore
) : ViewModel() {

    private val defaultCategories = listOf(
        VideoCategory("all", "推荐"),
        VideoCategory("movie", "电影"),
        VideoCategory("series", "剧集"),
        VideoCategory("variety", "综艺"),
        VideoCategory("anime", "动漫"),
        VideoCategory("doc", "纪录片")
    )

    private val _categories = MutableStateFlow(defaultCategories)
    val categories: StateFlow<List<VideoCategory>> = _categories.asStateFlow()

    private val _selectedCategory = MutableStateFlow("推荐")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _refreshSignal = MutableStateFlow(0)

    val sources: StateFlow<List<SourceConfig>> = sourceRepository.observeAllSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val continueWatching: StateFlow<List<WatchHistory>> = userLibraryRepository.observeWatchHistory(limit = 12)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedVideos: Flow<PagingData<Video>> = combine(
        _selectedCategory,
        _refreshSignal,
        sources
    ) { category, _, _ -> category }
        .flatMapLatest { category ->
            catalogRepository.observeHomeVideos(categoryName = category.takeIf { it != "推荐" })
        }
        .cachedIn(viewModelScope)

    init {
        loadCategories()
    }

    fun selectCategory(name: String) {
        if (_selectedCategory.value != name) {
            _selectedCategory.value = name
        }
    }

    fun refresh() {
        _refreshSignal.value++
        loadCategories()
    }

    fun rememberSelection(video: Video) {
        selectionStore.put(video.id, video)
    }

    private fun loadCategories() {
        viewModelScope.launch {
            catalogRepository.getHomeCategories().onSuccess { fetched ->
                if (fetched.isNotEmpty()) {
                    val merged = buildList {
                        add(VideoCategory("all", "推荐"))
                        fetched.forEach { cat ->
                            if (none { it.name == cat.name }) add(cat)
                        }
                    }
                    _categories.value = merged
                }
            }
        }
    }
}

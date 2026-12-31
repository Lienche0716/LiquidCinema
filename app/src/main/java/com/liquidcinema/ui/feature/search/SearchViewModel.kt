package com.liquidcinema.ui.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.repository.AggregatedSearchUpdate
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.repository.VideoSelectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalogRepository: VideoCatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val selectionStore: VideoSelectionStore
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val searchHistory: StateFlow<List<String>> = userLibraryRepository.observeSearchHistory(limit = 16)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchState = MutableStateFlow<AggregatedSearchUpdate?>(null)
    val searchState: StateFlow<AggregatedSearchUpdate?> = _searchState.asStateFlow()

    private var activeSearchJob: Job? = null

    fun onQueryChange(value: String) {
        _query.value = value
        if (value.isBlank()) {
            activeSearchJob?.cancel()
            _searchState.value = null
        }
    }

    fun submitSearch(rawQuery: String = _query.value) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        _query.value = clean
        activeSearchJob?.cancel()

        viewModelScope.launch {
            userLibraryRepository.addSearchQuery(clean)
        }

        activeSearchJob = viewModelScope.launch {
            catalogRepository.searchAggregated(clean)
                .catch { err ->
                    _searchState.value = AggregatedSearchUpdate(
                        query = clean,
                        results = emptyList(),
                        isFinished = true,
                        errorMessage = err.message ?: "搜索失败，请检查网络或片源状态"
                    )
                }
                .collect { update ->
                    _searchState.value = update
                }
        }
    }

    fun removeHistoryItem(term: String) {
        viewModelScope.launch { userLibraryRepository.removeSearchQuery(term) }
    }

    fun clearHistory() {
        viewModelScope.launch { userLibraryRepository.clearSearchHistory() }
    }

    fun rememberSelection(video: Video) {
        selectionStore.put(video.id, video)
    }
}

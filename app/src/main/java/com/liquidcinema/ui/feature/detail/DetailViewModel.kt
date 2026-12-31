package com.liquidcinema.ui.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.domain.model.FavoriteItem
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.WatchHistory
import com.liquidcinema.domain.repository.UserLibraryRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.repository.VideoSelectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val isLoading: Boolean = true,
    val video: Video? = null,
    val selectedRouteIndex: Int = 0,
    val watchHistory: WatchHistory? = null,
    val isFavorite: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val catalogRepository: VideoCatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val selectionStore: VideoSelectionStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var loadedKey: String? = null

    fun load(sourceId: String, vodId: String, videoKey: String) {
        if (loadedKey == videoKey && _uiState.value.video != null) return
        loadedKey = videoKey
        val seeded = selectionStore.get(videoKey)

        _uiState.update {
            it.copy(
                isLoading = seeded == null || seeded.routes.isEmpty(),
                video = seeded,
                errorMessage = null
            )
        }

        // Observe watch history & favorite status reactively from Room.
        viewModelScope.launch {
            userLibraryRepository.observeWatchHistoryForVideo(videoKey).collect { history ->
                _uiState.update { state ->
                    val matchedRoute = history?.let { h ->
                        state.video?.routes?.indexOfFirst { it.routeName == h.routeName }?.takeIf { it >= 0 }
                    } ?: state.selectedRouteIndex
                    state.copy(watchHistory = history, selectedRouteIndex = matchedRoute)
                }
            }
        }
        viewModelScope.launch {
            userLibraryRepository.observeIsFavorite(videoKey).collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }

        // Fetch full details (routes, episodes, synopsis, optional TMDB metadata).
        viewModelScope.launch {
            catalogRepository.getVideoDetail(sourceId, vodId, seedVideo = seeded)
                .onSuccess { detailed ->
                    selectionStore.put(videoKey, detailed)
                    _uiState.update { state ->
                        val matchedRoute = state.watchHistory?.let { h ->
                            detailed.routes.indexOfFirst { it.routeName == h.routeName }.takeIf { it >= 0 }
                        } ?: state.selectedRouteIndex.coerceIn(0, (detailed.routes.size - 1).coerceAtLeast(0))
                        state.copy(
                            isLoading = false,
                            video = detailed,
                            selectedRouteIndex = matchedRoute,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = if (state.video == null) {
                                err.message ?: "无法加载影片详情，请检查网络或切换片源"
                            } else {
                                null
                            }
                        )
                    }
                }
        }
    }

    fun selectRoute(index: Int) {
        _uiState.update { it.copy(selectedRouteIndex = index) }
    }

    fun toggleFavorite(videoKey: String) {
        val v = _uiState.value.video ?: return
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                FavoriteItem(
                    videoKey = videoKey,
                    sourceId = v.sourceId,
                    vodId = v.vodId,
                    title = v.title,
                    posterUrl = v.posterUrl,
                    year = v.year,
                    rating = v.rating,
                    area = v.area,
                    category = v.category,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun prepareForPlayback(videoKey: String) {
        _uiState.value.video?.let { selectionStore.put(videoKey, it) }
    }
}

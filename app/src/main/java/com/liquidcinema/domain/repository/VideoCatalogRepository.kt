package com.liquidcinema.domain.repository

import androidx.paging.PagingData
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import kotlinx.coroutines.flow.Flow

/**
 * Progressive streaming snapshot emitted during multi-source aggregated search.
 */
data class AggregatedSearchUpdate(
    val query: String,
    val results: List<Video> = emptyList(),
    val totalSources: Int = 0,
    val completedSources: Int = 0,
    val failedSources: Int = 0,
    val isFinished: Boolean = false,
    val errorMessage: String? = null
) {
    val queryingSources: Int get() = (totalSources - completedSources).coerceAtLeast(0)
}

interface VideoCatalogRepository {
    fun observeHomeVideos(categoryName: String?): Flow<PagingData<Video>>
    suspend fun getHomeCategories(): Result<List<VideoCategory>>
    fun searchAggregated(query: String): Flow<AggregatedSearchUpdate>
    suspend fun getVideoDetail(
        sourceId: String,
        vodId: String,
        seedVideo: Video? = null
    ): Result<Video>
    suspend fun clearCaches()
}

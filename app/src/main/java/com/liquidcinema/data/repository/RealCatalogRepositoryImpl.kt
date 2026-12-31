package com.liquidcinema.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.liquidcinema.data.local.cache.CachedCategoryDto
import com.liquidcinema.data.local.cache.CachedVideoDto
import com.liquidcinema.data.local.cache.MemoryLruCache
import com.liquidcinema.data.local.db.CachedPayloadDao
import com.liquidcinema.data.local.db.CachedPayloadEntity
import com.liquidcinema.data.remote.MacCmsRemoteDataSource
import com.liquidcinema.data.remote.NetworkConnectivityChecker
import com.liquidcinema.data.remote.TmdbRemoteDataSource
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.repository.AggregatedSearchUpdate
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.SourceRepository
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.util.VideoAggregator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production implementation of [VideoCatalogRepository] powered by user-imported MacCMS v10
 * JSON/XML sources, 6-way concurrent 8s-timeout aggregated search, two-level Memory LRU + Room
 * persistent caching, domain failure tracking, and optional non-blocking TMDB enrichment.
 */
@Singleton
class RealCatalogRepositoryImpl @Inject constructor(
    private val sourceRepository: SourceRepository,
    private val settingsRepository: SettingsRepository,
    private val macCmsRemote: MacCmsRemoteDataSource,
    private val tmdbRemote: TmdbRemoteDataSource,
    private val networkChecker: NetworkConnectivityChecker,
    private val memoryCache: MemoryLruCache,
    private val cachedPayloadDao: CachedPayloadDao,
    private val json: Json
) : VideoCatalogRepository {

    override fun observeHomeVideos(categoryName: String?): Flow<PagingData<Video>> {
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                prefetchDistance = 6,
                enablePlaceholders = false
            ),
            pagingSourceFactory = {
                HomeFeedPagingSource(categoryName = categoryName)
            }
        ).flow
    }

    override suspend fun getHomeCategories(): Result<List<VideoCategory>> = withContext(Dispatchers.IO) {
        val enabled = orderedEnabledSources()
        if (enabled.isEmpty()) {
            return@withContext Result.success(defaultEditorialCategories())
        }

        val primary = enabled.first()
        val cacheKey = "cat_${primary.id}"

        memoryCache.get<List<VideoCategory>>(cacheKey)?.let {
            return@withContext Result.success(it)
        }

        val roomCached = readRoomCategories(cacheKey, allowStale = !networkChecker.isOnline())
        if (roomCached != null) {
            memoryCache.put(cacheKey, roomCached, MemoryLruCache.DEFAULT_TTL_MS)
            return@withContext Result.success(roomCached)
        }

        if (!networkChecker.isOnline()) {
            return@withContext Result.success(defaultEditorialCategories())
        }

        for (src in enabled.take(3)) {
            val res = runCatching {
                withTimeout(SOURCE_TIMEOUT_MS) { macCmsRemote.fetchCategories(src) }
            }
            val cats = res.getOrNull()?.categories.orEmpty()
            if (cats.isNotEmpty()) {
                sourceRepository.markSourceSuccess(src.id)
                memoryCache.put(cacheKey, cats, MemoryLruCache.DEFAULT_TTL_MS)
                writeRoomCategories(cacheKey, cats)
                return@withContext Result.success(cats)
            }
        }
        Result.success(defaultEditorialCategories())
    }

    override fun searchAggregated(query: String): Flow<AggregatedSearchUpdate> = channelFlow {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            send(AggregatedSearchUpdate(query = "", isFinished = true))
            return@channelFlow
        }

        val searchableSources = orderedEnabledSources().filter { it.searchable }
        if (searchableSources.isEmpty()) {
            send(
                AggregatedSearchUpdate(
                    query = cleanQuery,
                    isFinished = true,
                    errorMessage = "NO_SOURCES"
                )
            )
            return@channelFlow
        }

        if (!networkChecker.isOnline()) {
            send(
                AggregatedSearchUpdate(
                    query = cleanQuery,
                    totalSources = searchableSources.size,
                    isFinished = true,
                    errorMessage = "OFFLINE"
                )
            )
            return@channelFlow
        }

        val total = searchableSources.size
        send(
            AggregatedSearchUpdate(
                query = cleanQuery,
                results = emptyList(),
                totalSources = total,
                completedSources = 0,
                failedSources = 0,
                isFinished = false
            )
        )

        val semaphore = Semaphore(SEARCH_CONCURRENCY)
        val stateMutex = Mutex()
        val rawResults = mutableListOf<Video>()
        var completed = 0
        var failed = 0

        coroutineScope {
            searchableSources.forEach { source ->
                launch(Dispatchers.IO) {
                    val outcome = semaphore.withPermit {
                        runCatching {
                            withTimeout(SOURCE_TIMEOUT_MS) {
                                macCmsRemote.search(source = source, keyword = cleanQuery, page = 1)
                            }
                        }
                    }

                    // Update source health first so the final send inside stateMutex stays strictly monotonic.
                    runCatching {
                        if (outcome.isSuccess) {
                            sourceRepository.markSourceSuccess(source.id)
                        } else {
                            sourceRepository.markSourceFailure(
                                source.id,
                                outcome.exceptionOrNull()?.message ?: "Timeout or error"
                            )
                        }
                    }

                    stateMutex.withLock {
                        completed++
                        val page = outcome.getOrNull()
                        if (page != null) {
                            rawResults += page.videos
                        } else {
                            failed++
                        }
                        val merged = VideoAggregator.merge(rawResults)
                        send(
                            AggregatedSearchUpdate(
                                query = cleanQuery,
                                results = merged,
                                totalSources = total,
                                completedSources = completed,
                                failedSources = failed,
                                isFinished = completed >= total
                            )
                        )
                    }
                }
            }
        }
    }

    override suspend fun getVideoDetail(
        sourceId: String,
        vodId: String,
        seedVideo: Video?
    ): Result<Video> = withContext(Dispatchers.IO) {
        val cacheKey = "detail_${sourceId}_$vodId"
        val isOnline = networkChecker.isOnline()

        memoryCache.get<Video>(cacheKey)?.let { cached ->
            if (cached.routes.isNotEmpty()) {
                return@withContext Result.success(mergeSeedMetadata(cached, seedVideo))
            }
        }

        val roomCached = readRoomVideo(cacheKey, allowStale = !isOnline)
        if (roomCached != null && roomCached.routes.isNotEmpty()) {
            val merged = mergeSeedMetadata(roomCached, seedVideo)
            memoryCache.put(cacheKey, merged, MemoryLruCache.DETAIL_TTL_MS)
            return@withContext Result.success(merged)
        }

        if (!isOnline) {
            return@withContext if (seedVideo != null) {
                Result.success(seedVideo)
            } else {
                Result.failure(IOException("OFFLINE"))
            }
        }

        val primarySource = sourceRepository.getSourceById(sourceId)
            ?: return@withContext if (seedVideo != null) {
                Result.success(seedVideo)
            } else {
                Result.failure(IllegalStateException("片源不存在或已被删除"))
            }

        val primaryResult = runCatching {
            withTimeout(SOURCE_TIMEOUT_MS) {
                macCmsRemote.fetchDetail(primarySource, vodId).videos.firstOrNull()
            }
        }

        var detailed = primaryResult.getOrNull()
        if (detailed != null) {
            sourceRepository.markSourceSuccess(primarySource.id)
        } else {
            sourceRepository.markSourceFailure(
                primarySource.id,
                primaryResult.exceptionOrNull()?.message ?: "Detail failed"
            )
            if (seedVideo == null) {
                return@withContext Result.failure(
                    primaryResult.exceptionOrNull() ?: IOException("无法获取影片详情")
                )
            }
            detailed = seedVideo
        }

        // Hydrate alternate source routes (from aggregated multi-source search) in parallel up to 3 sources.
        val extraRefs = seedVideo?.altSourceRefs
            .orEmpty()
            .filter { it.sourceId != sourceId }
            .take(3)

        if (extraRefs.isNotEmpty()) {
            val extraVideos = coroutineScope {
                extraRefs.map { ref ->
                    async(Dispatchers.IO) {
                        val altSrc = sourceRepository.getSourceById(ref.sourceId) ?: return@async null
                        withTimeoutOrNull(5_000L) {
                            runCatching {
                                macCmsRemote.fetchDetail(altSrc, ref.vodId).videos.firstOrNull()
                            }.getOrNull()
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (extraVideos.isNotEmpty()) {
                val combined = VideoAggregator.merge(listOf(detailed) + extraVideos)
                detailed = combined.firstOrNull() ?: detailed
            }
        }

        // Optional non-blocking TMDB metadata enrichment (skipped when key is blank).
        val tmdbKey = settingsRepository.getCurrent().tmdbApiKey
        if (tmdbKey.isNotBlank() && (detailed.posterUrl.isNullOrBlank() || detailed.rating.isBlank() || detailed.synopsis.isBlank())) {
            val enriched = tmdbRemote.enrichIfConfigured(tmdbKey, detailed.title, detailed.year)
            if (enriched != null) {
                detailed = detailed.copy(
                    posterUrl = detailed.posterUrl?.takeIf(String::isNotBlank) ?: enriched.posterUrl,
                    rating = detailed.rating.ifBlank { enriched.rating.orEmpty() },
                    synopsis = detailed.synopsis.ifBlank { enriched.synopsis.orEmpty() }
                )
            }
        }

        val finalVideo = mergeSeedMetadata(detailed, seedVideo)
        memoryCache.put(cacheKey, finalVideo, MemoryLruCache.DETAIL_TTL_MS)
        writeRoomVideo(cacheKey, finalVideo)
        Result.success(finalVideo)
    }

    override suspend fun clearCaches() {
        memoryCache.clear()
        withContext(Dispatchers.IO) {
            cachedPayloadDao.clearAll()
        }
    }

    private suspend fun orderedEnabledSources(): List<SourceConfig> {
        val enabled = sourceRepository.getEnabledSources()
        // Prefer healthy sources first while preserving user's manual priority within each tier.
        return enabled.sortedWith(compareBy<SourceConfig> { it.isUnavailable }.thenBy { it.priority })
    }

    private fun mergeSeedMetadata(detailed: Video, seed: Video?): Video {
        if (seed == null) return detailed
        val mergedRefs = (detailed.altSourceRefs + seed.altSourceRefs)
            .distinctBy { "${it.sourceId}:${it.vodId}" }
        val mergedRoutes = buildList {
            val seen = HashSet<String>()
            for (r in detailed.routes + seed.routes) {
                val k = "${r.sourceId}|${r.routeName}|${r.episodes.firstOrNull()?.url}"
                if (seen.add(k)) add(r)
            }
        }
        return detailed.copy(
            posterUrl = detailed.posterUrl?.takeIf(String::isNotBlank) ?: seed.posterUrl,
            rating = detailed.rating.ifBlank { seed.rating },
            year = detailed.year.ifBlank { seed.year },
            area = detailed.area.ifBlank { seed.area },
            synopsis = detailed.synopsis.ifBlank { seed.synopsis },
            routes = mergedRoutes,
            altSourceRefs = mergedRefs,
            sourceCount = maxOf(detailed.sourceCount, seed.sourceCount, mergedRefs.map { it.sourceId }.distinct().size)
        )
    }

    private inner class HomeFeedPagingSource(
        private val categoryName: String?
    ) : PagingSource<Int, Video>() {

        override fun getRefreshKey(state: PagingState<Int, Video>): Int? {
            val anchor = state.anchorPosition ?: return null
            val page = state.closestPageToPosition(anchor)
            return page?.prevKey?.plus(1) ?: page?.nextKey?.minus(1)
        }

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Video> {
            val page = params.key ?: 1
            val sources = orderedEnabledSources()
            if (sources.isEmpty()) {
                return LoadResult.Error(IllegalStateException("NO_SOURCES"))
            }

            val catKey = categoryName ?: "all"
            val cacheKey = "home_${sources.first().id}_${catKey}_p$page"
            val isOnline = networkChecker.isOnline()

            memoryCache.get<List<Video>>(cacheKey)?.let { cached ->
                return LoadResult.Page(
                    data = cached,
                    prevKey = if (page == 1) null else page - 1,
                    nextKey = if (cached.size >= 12) page + 1 else null
                )
            }

            val roomCached = readRoomVideoList(cacheKey, allowStale = !isOnline)
            if (roomCached != null && (!isOnline || page == 1)) {
                memoryCache.put(cacheKey, roomCached, MemoryLruCache.DEFAULT_TTL_MS)
                return LoadResult.Page(
                    data = roomCached,
                    prevKey = if (page == 1) null else page - 1,
                    nextKey = if (roomCached.size >= 12 && isOnline) page + 1 else null
                )
            }

            if (!isOnline) {
                return LoadResult.Error(IOException("OFFLINE"))
            }

            // Try enabled sources in priority order until one returns valid poster items.
            var lastError: Throwable? = null
            for (source in sources) {
                val typeId = resolveTypeIdForCategory(source, categoryName)
                val fetched = runCatching {
                    withTimeout(SOURCE_TIMEOUT_MS) {
                        macCmsRemote.fetchList(source = source, page = page, typeId = typeId, pageSize = 20)
                    }
                }
                val result = fetched.getOrNull()
                if (result != null && result.videos.isNotEmpty()) {
                    sourceRepository.markSourceSuccess(source.id)
                    if (result.categories.isNotEmpty()) {
                        memoryCache.put("cat_${source.id}", result.categories, MemoryLruCache.DEFAULT_TTL_MS)
                    }
                    memoryCache.put(cacheKey, result.videos, MemoryLruCache.DEFAULT_TTL_MS)
                    if (page == 1) {
                        writeRoomVideoList(cacheKey, result.videos)
                    }
                    val hasMore = page < result.pageCount && result.videos.size >= 10
                    return LoadResult.Page(
                        data = result.videos,
                        prevKey = if (page == 1) null else page - 1,
                        nextKey = if (hasMore) page + 1 else null
                    )
                } else if (fetched.isFailure) {
                    lastError = fetched.exceptionOrNull()
                    sourceRepository.markSourceFailure(source.id, lastError?.message ?: "Feed error")
                }
            }

            return LoadResult.Error(lastError ?: IOException("ALL_SOURCES_FAILED"))
        }

        private suspend fun resolveTypeIdForCategory(source: SourceConfig, targetName: String?): String? {
            if (targetName.isNullOrBlank() || targetName == "推荐") return null
            val cachedCats = memoryCache.get<List<VideoCategory>>("cat_${source.id}")
                ?: runCatching {
                    withTimeout(4_000L) { macCmsRemote.fetchCategories(source).categories }
                }.getOrNull()?.also {
                    if (it.isNotEmpty()) memoryCache.put("cat_${source.id}", it, MemoryLruCache.DEFAULT_TTL_MS)
                }
                ?: return null

            // Exact match first, then fuzzy synonym matching (e.g. 剧集 <-> 连续剧 / 电视剧).
            cachedCats.firstOrNull { it.name.equals(targetName, ignoreCase = true) }?.let { return it.id }
            val keywords = when (targetName) {
                "电影" -> listOf("电影", "动作片", "科幻片", "剧情片", "喜剧片")
                "剧集" -> listOf("剧", "连续剧", "电视剧", "国产剧", "美剧", "日剧", "韩剧")
                "综艺" -> listOf("综艺")
                "动漫" -> listOf("动漫", "动画", "番剧")
                "纪录片" -> listOf("纪录", "记录")
                else -> listOf(targetName)
            }
            return cachedCats.firstOrNull { cat ->
                keywords.any { kw -> cat.name.contains(kw, ignoreCase = true) }
            }?.id
        }
    }

    private suspend fun readRoomCategories(key: String, allowStale: Boolean): List<VideoCategory>? {
        val row = cachedPayloadDao.get(key) ?: return null
        if (!allowStale && System.currentTimeMillis() - row.cachedAt > ROOM_FEED_TTL_MS) return null
        return runCatching {
            json.decodeFromString<List<CachedCategoryDto>>(row.payloadJson).map { it.toDomain() }
        }.getOrNull()
    }

    private suspend fun writeRoomCategories(key: String, categories: List<VideoCategory>) {
        runCatching {
            val encoded = json.encodeToString(categories.map { CachedCategoryDto.fromDomain(it) })
            cachedPayloadDao.put(CachedPayloadEntity(key, "categories", encoded, System.currentTimeMillis()))
        }
    }

    private suspend fun readRoomVideoList(key: String, allowStale: Boolean): List<Video>? {
        val row = cachedPayloadDao.get(key) ?: return null
        if (!allowStale && System.currentTimeMillis() - row.cachedAt > ROOM_FEED_TTL_MS) return null
        return runCatching {
            json.decodeFromString<List<CachedVideoDto>>(row.payloadJson).map { it.toDomain() }
        }.getOrNull()
    }

    private suspend fun writeRoomVideoList(key: String, videos: List<Video>) {
        runCatching {
            val encoded = json.encodeToString(videos.map { CachedVideoDto.fromDomain(it) })
            cachedPayloadDao.put(CachedPayloadEntity(key, "feed", encoded, System.currentTimeMillis()))
        }
    }

    private suspend fun readRoomVideo(key: String, allowStale: Boolean): Video? {
        val row = cachedPayloadDao.get(key) ?: return null
        if (!allowStale && System.currentTimeMillis() - row.cachedAt > ROOM_DETAIL_TTL_MS) return null
        return runCatching {
            json.decodeFromString<CachedVideoDto>(row.payloadJson).toDomain()
        }.getOrNull()
    }

    private suspend fun writeRoomVideo(key: String, video: Video) {
        runCatching {
            val encoded = json.encodeToString(CachedVideoDto.fromDomain(video))
            cachedPayloadDao.put(CachedPayloadEntity(key, "detail", encoded, System.currentTimeMillis()))
        }
    }

    private fun defaultEditorialCategories(): List<VideoCategory> = listOf(
        VideoCategory("movie", "电影"),
        VideoCategory("series", "剧集"),
        VideoCategory("variety", "综艺"),
        VideoCategory("anime", "动漫"),
        VideoCategory("doc", "纪录片")
    )

    companion object {
        const val SEARCH_CONCURRENCY = 6
        const val SOURCE_TIMEOUT_MS = 8_000L
        const val ROOM_FEED_TTL_MS = 15 * 60 * 1000L
        const val ROOM_DETAIL_TTL_MS = 60 * 60 * 1000L
    }
}

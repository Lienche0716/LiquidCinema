package com.liquidcinema.data.repository

import com.liquidcinema.data.local.db.SourceDao
import com.liquidcinema.data.local.db.SourceEntity
import com.liquidcinema.data.parser.TvBoxConfigParser
import com.liquidcinema.data.parser.UrlResolver
import com.liquidcinema.data.remote.ConfigUrlFetcher
import com.liquidcinema.domain.model.ImportStats
import com.liquidcinema.domain.model.ParsedConfigResult
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import com.liquidcinema.domain.repository.SourceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SourceRepositoryImpl @Inject constructor(
    private val sourceDao: SourceDao,
    private val configParser: TvBoxConfigParser,
    private val configUrlFetcher: ConfigUrlFetcher
) : SourceRepository {

    override fun observeAllSources(): Flow<List<SourceConfig>> =
        sourceDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEnabledSources(): Flow<List<SourceConfig>> =
        sourceDao.observeEnabled().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllSources(): List<SourceConfig> =
        sourceDao.getAll().map { it.toDomain() }

    override suspend fun getEnabledSources(): List<SourceConfig> =
        sourceDao.getEnabled().map { it.toDomain() }

    override suspend fun getSourceById(id: String): SourceConfig? =
        sourceDao.getById(id)?.toDomain()

    override suspend fun previewImportFromInput(input: String): Result<ParsedConfigResult> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("请输入有效的配置链接、JSON 文本或采集站 API"))
        }

        // Case 1: Raw TVBox JSON pasted directly.
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val parsed = configParser.parseTvBoxJson(trimmed)
            return if (parsed.sources.isNotEmpty() || parsed.stats.totalRaw > 0) {
                Result.success(parsed)
            } else {
                Result.failure(IllegalArgumentException("JSON 中未解析出可用片源（仅支持 type=0/1/4）"))
            }
        }

        // Case 2: HTTP(S) URL -> fetch first; if response is TVBox JSON parse it, else treat as MacCMS API URL.
        if (!UrlResolver.isValidHttpUrl(trimmed)) {
            return Result.failure(IllegalArgumentException("无效的 HTTP/HTTPS 链接"))
        }

        val fetchedResult = runCatching { configUrlFetcher.fetchText(trimmed) }
        val body = fetchedResult.getOrNull()
        if (body != null) {
            val tvBoxParsed = configParser.parseTvBoxJson(body, subscriptionUrl = trimmed)
            if (tvBoxParsed.sources.isNotEmpty() || tvBoxParsed.stats.totalRaw > 0) {
                return Result.success(tvBoxParsed)
            }
            // If URL directly responds with a MacCMS list/xml payload, register it as a single API source.
            val looksLikeMacCms = body.contains("\"vod_id\"") ||
                body.contains("\"list\"") ||
                body.contains("<rss") ||
                body.contains("<video>")
            if (looksLikeMacCms) {
                val detectedType = if (body.trimStart().startsWith("<")) SourceType.XML else SourceType.JSON
                return Result.success(configParser.parseSingleApiUrl(trimmed, explicitType = detectedType))
            }
        }

        // Fallback: if URL matches common MacCMS endpoint patterns, allow single-API preview.
        if (trimmed.contains("provide/vod", ignoreCase = true) ||
            trimmed.contains("api.php", ignoreCase = true)
        ) {
            return Result.success(configParser.parseSingleApiUrl(trimmed))
        }

        val cause = fetchedResult.exceptionOrNull()?.message ?: "无法从该链接解析出 TVBox 配置或采集站接口"
        return Result.failure(IllegalStateException(cause))
    }

    override fun previewSingleApi(apiUrl: String, name: String?, type: SourceType?): ParsedConfigResult =
        configParser.parseSingleApiUrl(apiUrl = apiUrl, customName = name, explicitType = type)

    override suspend fun commitImportedSources(selectedSources: List<SourceConfig>): Int {
        if (selectedSources.isEmpty()) return 0
        val existingById = sourceDao.getAll().associateBy { it.id }
        var nextPriority = (existingById.values.maxOfOrNull { it.priority } ?: -1) + 1
        val now = System.currentTimeMillis()

        val entities = selectedSources.map { incoming ->
            val prev = existingById[incoming.id]
            if (prev != null) {
                // Preserve user's manual enabled toggle and priority when updating an existing source.
                SourceEntity.fromDomain(
                    incoming.copy(
                        enabled = prev.enabled,
                        priority = prev.priority,
                        updatedAt = now,
                        consecutiveFailures = 0,
                        isUnavailable = false,
                        lastError = null
                    )
                )
            } else {
                val assignedPriority = nextPriority++
                SourceEntity.fromDomain(
                    incoming.copy(
                        priority = assignedPriority,
                        updatedAt = now
                    )
                )
            }
        }
        sourceDao.upsertAll(entities)
        return entities.size
    }

    override suspend fun setSourceEnabled(id: String, enabled: Boolean) {
        sourceDao.setEnabled(id, enabled)
    }

    override suspend fun reorderSources(orderedIds: List<String>) {
        val currentMap = sourceDao.getAll().associateBy { it.id }
        val updated = orderedIds.mapIndexedNotNull { idx, id ->
            currentMap[id]?.copy(priority = idx)
        }
        if (updated.isNotEmpty()) {
            sourceDao.updateAll(updated)
        }
    }

    override suspend fun deleteSource(id: String) {
        sourceDao.deleteById(id)
    }

    override suspend fun clearAllSources() {
        sourceDao.deleteAll()
    }

    override suspend fun markSourceSuccess(id: String) {
        sourceDao.updateHealth(
            id = id,
            failures = 0,
            unavailable = false,
            lastError = null,
            checkedAt = System.currentTimeMillis()
        )
    }

    override suspend fun markSourceFailure(id: String, error: String?) {
        val current = sourceDao.getById(id) ?: return
        val nextFailures = current.consecutiveFailures + 1
        val unavailable = nextFailures >= UNAVAILABLE_FAILURE_THRESHOLD
        sourceDao.updateHealth(
            id = id,
            failures = nextFailures,
            unavailable = unavailable,
            lastError = error?.take(200),
            checkedAt = System.currentTimeMillis()
        )
    }

    override suspend fun refreshSubscriptions(): ImportStats {
        val urls = sourceDao.getDistinctSubscriptionUrls()
        if (urls.isEmpty()) return ImportStats()

        var totalRaw = 0
        var totalParsed = 0
        var skippedDisabled = 0
        var skippedDuplicate = 0
        var skippedUnsupported = 0
        var skippedInvalid = 0

        for (url in urls) {
            val raw = runCatching { configUrlFetcher.fetchText(url) }.getOrNull() ?: continue
            val parsed = configParser.parseTvBoxJson(raw, subscriptionUrl = url)
            totalRaw += parsed.stats.totalRaw
            totalParsed += parsed.stats.parsedCount
            skippedDisabled += parsed.stats.skippedDisabled
            skippedDuplicate += parsed.stats.skippedDuplicate
            skippedUnsupported += parsed.stats.skippedUnsupported
            skippedInvalid += parsed.stats.skippedInvalid

            // Commit preserves existing enabled toggle & priority while adding newly appeared sites.
            if (parsed.sources.isNotEmpty()) {
                commitImportedSources(parsed.sources)
            }
        }

        return ImportStats(
            totalRaw = totalRaw,
            parsedCount = totalParsed,
            skippedDisabled = skippedDisabled,
            skippedDuplicate = skippedDuplicate,
            skippedUnsupported = skippedUnsupported,
            skippedInvalid = skippedInvalid
        )
    }

    companion object {
        const val UNAVAILABLE_FAILURE_THRESHOLD = 3
    }
}

package com.liquidcinema.domain.repository

import com.liquidcinema.domain.model.ImportStats
import com.liquidcinema.domain.model.ParsedConfigResult
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import kotlinx.coroutines.flow.Flow

interface SourceRepository {
    fun observeAllSources(): Flow<List<SourceConfig>>
    fun observeEnabledSources(): Flow<List<SourceConfig>>
    suspend fun getAllSources(): List<SourceConfig>
    suspend fun getEnabledSources(): List<SourceConfig>
    suspend fun getSourceById(id: String): SourceConfig?

    /** Fetches and parses a TVBox config URL or raw JSON string without saving yet. */
    suspend fun previewImportFromInput(input: String): Result<ParsedConfigResult>

    /** Parses a standalone MacCMS API URL for preview or immediate addition. */
    fun previewSingleApi(apiUrl: String, name: String? = null, type: SourceType? = null): ParsedConfigResult

    /** Persists user-selected sources, preserving existing enabled/priority where ids match. */
    suspend fun commitImportedSources(selectedSources: List<SourceConfig>): Int

    suspend fun setSourceEnabled(id: String, enabled: Boolean)
    suspend fun reorderSources(orderedIds: List<String>)
    suspend fun deleteSource(id: String)
    suspend fun clearAllSources()

    /** Records a successful request (resets consecutive failures and marks source healthy). */
    suspend fun markSourceSuccess(id: String)

    /** Records a failure; after threshold consecutive failures marks source unavailable. */
    suspend fun markSourceFailure(id: String, error: String?)

    /** Refreshes all remote subscription URLs while preserving manual enabled state and order. */
    suspend fun refreshSubscriptions(): ImportStats
}

package com.liquidcinema.domain.model

/**
 * Supported TVBox / MacCMS source interface types.
 * Type 0 = MacCMS XML API, Type 1 = MacCMS JSON API, Type 4 = Remote HTTP JSON API.
 */
enum class SourceType(val code: Int, val label: String) {
    XML(0, "XML 采集站"),
    JSON(1, "JSON 采集站"),
    REMOTE(4, "远端接口");

    companion object {
        fun fromCode(code: Int): SourceType? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Unified user-imported source configuration persisted in Room.
 */
data class SourceConfig(
    val id: String,
    val name: String,
    val type: SourceType,
    val api: String,
    val ext: String = "",
    val searchable: Boolean = true,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val subscriptionUrl: String? = null,
    val consecutiveFailures: Int = 0,
    val isUnavailable: Boolean = false,
    val lastError: String? = null,
    val lastCheckedAt: Long = 0L
)

/**
 * Summary counts reported after parsing a TVBox config or single-source entry.
 */
data class ImportStats(
    val totalRaw: Int = 0,
    val parsedCount: Int = 0,
    val skippedDisabled: Int = 0,
    val skippedDuplicate: Int = 0,
    val skippedUnsupported: Int = 0,
    val skippedInvalid: Int = 0
)

/**
 * Result of parsing a TVBox JSON payload or single MacCMS API URL prior to user confirmation.
 */
data class ParsedConfigResult(
    val sources: List<SourceConfig>,
    val stats: ImportStats,
    val subscriptionUrl: String? = null
)

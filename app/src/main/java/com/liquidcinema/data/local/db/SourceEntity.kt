package com.liquidcinema.data.local.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val typeCode: Int,
    val api: String,
    val ext: String,
    val searchable: Boolean,
    val enabled: Boolean,
    val priority: Int,
    val updatedAt: Long,
    val subscriptionUrl: String?,
    val consecutiveFailures: Int,
    val isUnavailable: Boolean,
    val lastError: String?,
    val lastCheckedAt: Long
) {
    fun toDomain(): SourceConfig = SourceConfig(
        id = id,
        name = name,
        type = SourceType.fromCode(typeCode) ?: SourceType.JSON,
        api = api,
        ext = ext,
        searchable = searchable,
        enabled = enabled,
        priority = priority,
        updatedAt = updatedAt,
        subscriptionUrl = subscriptionUrl,
        consecutiveFailures = consecutiveFailures,
        isUnavailable = isUnavailable,
        lastError = lastError,
        lastCheckedAt = lastCheckedAt
    )

    companion object {
        fun fromDomain(source: SourceConfig): SourceEntity = SourceEntity(
            id = source.id,
            name = source.name,
            typeCode = source.type.code,
            api = source.api,
            ext = source.ext,
            searchable = source.searchable,
            enabled = source.enabled,
            priority = source.priority,
            updatedAt = source.updatedAt,
            subscriptionUrl = source.subscriptionUrl,
            consecutiveFailures = source.consecutiveFailures,
            isUnavailable = source.isUnavailable,
            lastError = source.lastError,
            lastCheckedAt = source.lastCheckedAt
        )
    }
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY priority ASC, updatedAt DESC")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE enabled = 1 ORDER BY priority ASC")
    fun observeEnabled(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources ORDER BY priority ASC")
    suspend fun getAll(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE enabled = 1 ORDER BY priority ASC")
    suspend fun getEnabled(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SourceEntity?

    @Query("SELECT DISTINCT subscriptionUrl FROM sources WHERE subscriptionUrl IS NOT NULL AND subscriptionUrl != ''")
    suspend fun getDistinctSubscriptionUrls(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SourceEntity)

    @Update
    suspend fun updateAll(entities: List<SourceEntity>)

    @Query("UPDATE sources SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE sources SET priority = :priority WHERE id = :id")
    suspend fun setPriority(id: String, priority: Int)

    @Query(
        """
        UPDATE sources
        SET consecutiveFailures = :failures,
            isUnavailable = :unavailable,
            lastError = :lastError,
            lastCheckedAt = :checkedAt
        WHERE id = :id
        """
    )
    suspend fun updateHealth(
        id: String,
        failures: Int,
        unavailable: Boolean,
        lastError: String?,
        checkedAt: Long
    )

    @Query("DELETE FROM sources WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM sources")
    suspend fun deleteAll()
}

package com.liquidcinema.data.local.cache

import android.util.LruCache
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe in-memory LRU cache with per-entry TTL for source categories, feeds, and details.
 */
@Singleton
class MemoryLruCache @Inject constructor() {

    private data class CacheEntry(
        val value: Any,
        val expiresAtMs: Long
    )

    private val lru = object : LruCache<String, CacheEntry>(256) {}

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(key: String): T? {
        val entry = synchronized(lru) { lru.get(key) } ?: return null
        if (System.currentTimeMillis() > entry.expiresAtMs) {
            synchronized(lru) { lru.remove(key) }
            return null
        }
        return entry.value as? T
    }

    fun put(key: String, value: Any, ttlMs: Long = DEFAULT_TTL_MS) {
        val entry = CacheEntry(value = value, expiresAtMs = System.currentTimeMillis() + ttlMs)
        synchronized(lru) { lru.put(key, entry) }
    }

    fun removePrefix(prefix: String) {
        synchronized(lru) {
            val snapshot = lru.snapshot()
            for (k in snapshot.keys) {
                if (k.startsWith(prefix)) lru.remove(k)
            }
        }
    }

    fun clear() {
        synchronized(lru) { lru.evictAll() }
    }

    companion object {
        const val DEFAULT_TTL_MS = 10 * 60 * 1000L // 10 minutes
        const val DETAIL_TTL_MS = 30 * 60 * 1000L  // 30 minutes
    }
}

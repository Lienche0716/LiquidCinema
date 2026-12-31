package com.liquidcinema.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches remote TVBox configuration JSON payloads with one automatic retry on transient failure.
 */
@Singleton
class ConfigUrlFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient
) {

    suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                val request = Request.Builder()
                    .url(url.trim())
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}: ${response.message}")
                    }
                    val body = response.body.string()
                    if (body.isBlank()) throw IOException("Empty response body")
                    return@withContext body
                }
            } catch (t: Throwable) {
                lastError = t
                if (attempt == 1) throw t
            }
        }
        throw lastError ?: IOException("Failed to fetch $url")
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

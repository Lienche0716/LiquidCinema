package com.liquidcinema.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class TmdbEnrichment(
    val posterUrl: String?,
    val rating: String?,
    val synopsis: String?
)

/**
 * Optional TMDB API v3 metadata enricher.
 * Disabled when user leaves TMDB API Key blank; failures are silently ignored and never block UI.
 */
@Singleton
class TmdbRemoteDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {

    suspend fun enrichIfConfigured(
        apiKey: String,
        title: String,
        year: String
    ): TmdbEnrichment? {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty() || title.isBlank()) return null

        return withTimeoutOrNull(4_000L) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val encodedTitle = URLEncoder.encode(title.trim(), StandardCharsets.UTF_8.name())
                    val encodedKey = URLEncoder.encode(cleanKey, StandardCharsets.UTF_8.name())
                    val url = "https://api.themoviedb.org/3/search/multi?api_key=$encodedKey&language=zh-CN&query=$encodedTitle"
                    val req = Request.Builder().url(url).build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching null
                        val root = json.parseToJsonElement(resp.body.string()) as? JsonObject
                            ?: return@runCatching null
                        val results = root["results"] as? JsonArray ?: return@runCatching null
                        val match = pickBestMatch(results, year) ?: return@runCatching null

                        val posterPath = (match["poster_path"] as? JsonPrimitive)?.contentOrNull
                        val posterUrl = posterPath?.takeIf { it.startsWith("/") }
                            ?.let { "https://image.tmdb.org/t/p/w500$it" }
                        val voteAvg = (match["vote_average"] as? JsonPrimitive)?.doubleOrNull
                        val rating = voteAvg?.takeIf { it > 0.0 }
                            ?.let { String.format(Locale.US, "%.1f", it) }
                        val overview = (match["overview"] as? JsonPrimitive)?.contentOrNull?.trim()
                            ?.takeIf { it.isNotEmpty() }

                        TmdbEnrichment(posterUrl = posterUrl, rating = rating, synopsis = overview)
                    }
                }.getOrNull()
            }
        }
    }

    private fun pickBestMatch(results: JsonArray, targetYear: String): JsonObject? {
        val mediaItems = results.mapNotNull { it as? JsonObject }
            .filter {
                val type = (it["media_type"] as? JsonPrimitive)?.contentOrNull
                type == "movie" || type == "tv" || type == null
            }
        if (mediaItems.isEmpty()) return null
        if (targetYear.length == 4) {
            mediaItems.firstOrNull { item ->
                val date = (item["release_date"] as? JsonPrimitive)?.contentOrNull
                    ?: (item["first_air_date"] as? JsonPrimitive)?.contentOrNull
                    ?: ""
                date.startsWith(targetYear)
            }?.let { return it }
        }
        return mediaItems.firstOrNull()
    }
}

package com.liquidcinema.data.parser

import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute

/**
 * Fault-tolerant parser for MacCMS v10 `vod_play_from` and `vod_play_url` payloads.
 *
 * Handles real-world quirks:
 * - Multi-route separation by `$$$` (standard MacCMS) OR `,` (comma-separated route names).
 * - Episode name/URL separation by `$` OR `¥`.
 * - Missing episode names (auto-numbered as `第N集` or `正片`).
 * - URLs containing `#` fragments (never falsely splits a single URL on its own `#fragment`).
 * - Empty routes, extra separators, and mismatched route counts.
 */
object EpisodeUrlParser {

    private val routeSeparatorTripleDollar = "$$$"

    fun parseRoutes(
        sourceId: String,
        sourceName: String,
        vodPlayFrom: String?,
        vodPlayUrl: String?
    ): List<PlayRoute> {
        val rawUrls = vodPlayUrl?.trim().orEmpty()
        if (rawUrls.isEmpty()) return emptyList()

        val rawFrom = vodPlayFrom?.trim().orEmpty()
        val routeNames: List<String> = when {
            rawFrom.contains(routeSeparatorTripleDollar) ->
                rawFrom.split(routeSeparatorTripleDollar).map { it.trim() }
            rawFrom.contains(",") ->
                rawFrom.split(",").map { it.trim() }
            rawFrom.isNotEmpty() ->
                listOf(rawFrom)
            else ->
                emptyList()
        }

        val routeBlocks: List<String> = when {
            rawUrls.contains(routeSeparatorTripleDollar) ->
                rawUrls.split(routeSeparatorTripleDollar)
            routeNames.size > 1 && rawUrls.contains(",") && looksLikeCommaSeparatedRouteBlocks(rawUrls, routeNames.size) ->
                rawUrls.split(",")
            else ->
                listOf(rawUrls)
        }

        val routes = mutableListOf<PlayRoute>()
        routeBlocks.forEachIndexed { routeIdx, block ->
            val routeName = routeNames.getOrNull(routeIdx)
                ?.takeIf { it.isNotBlank() }
                ?: "线路 ${routeIdx + 1}"
            val episodes = parseEpisodesBlock(
                block = block,
                routeName = routeName,
                sourceId = sourceId
            )
            if (episodes.isNotEmpty()) {
                routes += PlayRoute(
                    id = "${sourceId}_${routeIdx}_$routeName",
                    sourceId = sourceId,
                    sourceName = sourceName,
                    routeName = routeName,
                    episodes = episodes
                )
            }
        }
        return routes
    }

    private fun looksLikeCommaSeparatedRouteBlocks(rawUrls: String, expectedCount: Int): Boolean {
        val parts = rawUrls.split(",")
        if (parts.size != expectedCount) return false
        return parts.all { part ->
            val trimmed = part.trim()
            trimmed.contains("http://", ignoreCase = true) ||
                trimmed.contains("https://", ignoreCase = true)
        }
    }

    internal fun parseEpisodesBlock(
        block: String,
        routeName: String,
        sourceId: String
    ): List<Episode> {
        val segments = splitEpisodeEntriesSafely(block)
        val parsed = mutableListOf<Pair<String?, String>>()

        for (seg in segments) {
            val trimmed = seg.trim()
            if (trimmed.isEmpty()) continue
            val (epTitle, epUrl) = splitTitleAndUrl(trimmed)
            val cleanUrl = epUrl.trim()
            if (cleanUrl.isNotEmpty() && isSupportedPlayableOrDirectUrl(cleanUrl)) {
                parsed += epTitle?.trim()?.takeIf { it.isNotEmpty() } to cleanUrl
            }
        }

        return parsed.mapIndexed { idx, (rawTitle, url) ->
            val finalTitle = rawTitle ?: if (parsed.size == 1) "正片" else "第${idx + 1}集"
            Episode(
                index = idx,
                title = finalTitle,
                url = url,
                routeName = routeName,
                sourceId = sourceId
            )
        }
    }

    /**
     * Splits an episode list by `#` without breaking URLs that legitimately contain `#` fragments
     * (e.g., `EP1$https://host/a.m3u8#token=123#EP2$https://host/b.m3u8`).
     */
    internal fun splitEpisodeEntriesSafely(block: String): List<String> {
        val normalized = block.replace("\r\n", "\n").replace("\n", "#")
        val rawTokens = normalized.split("#")
        if (rawTokens.size <= 1) return rawTokens

        val merged = mutableListOf<String>()
        for (token in rawTokens) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue

            val startsNewEpisode = hasTitleUrlSeparator(trimmed) ||
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)

            if (merged.isEmpty() || startsNewEpisode) {
                merged += trimmed
            } else {
                // Re-attach fragment (e.g. `#token=xyz` or `#t=10`) back onto the preceding URL.
                val prevIndex = merged.lastIndex
                val prev = merged[prevIndex]
                if (prev.contains("http://", ignoreCase = true) ||
                    prev.contains("https://", ignoreCase = true)
                ) {
                    merged[prevIndex] = "$prev#$trimmed"
                } else {
                    merged += trimmed
                }
            }
        }
        return merged
    }

    private fun hasTitleUrlSeparator(entry: String): Boolean {
        val idxDollar = entry.indexOf('$')
        val idxYen = entry.indexOf('¥')
        return idxDollar >= 0 || idxYen >= 0
    }

    private fun splitTitleAndUrl(entry: String): Pair<String?, String> {
        // Locate the first `$` or `¥` that precedes a URL or acts as the title/url delimiter.
        val sepIndex = findDelimiterIndex(entry)
        if (sepIndex < 0) {
            return null to entry
        }
        val titlePart = entry.substring(0, sepIndex).trim()
        val urlPart = entry.substring(sepIndex + 1).trim()
        // Some sources append trailing flags like `第1集$https://...$m3u8`; strip trailing `$flag`.
        val cleanedUrl = stripTrailingFlag(urlPart)
        return titlePart.takeIf { it.isNotEmpty() } to cleanedUrl
    }

    private fun findDelimiterIndex(entry: String): Int {
        val httpIdx = indexOfHttp(entry)
        if (httpIdx > 0) {
            // Check immediately before http(s):// for `$` or `¥`.
            val prefix = entry.substring(0, httpIdx)
            val lastSep = maxOf(prefix.lastIndexOf('$'), prefix.lastIndexOf('¥'))
            if (lastSep >= 0) return lastSep
        }
        val dollar = entry.indexOf('$')
        val yen = entry.indexOf('¥')
        return when {
            dollar >= 0 && yen >= 0 -> minOf(dollar, yen)
            dollar >= 0 -> dollar
            else -> yen
        }
    }

    private fun stripTrailingFlag(urlPart: String): String {
        val extraDollar = urlPart.indexOf('$')
        val extraYen = urlPart.indexOf('¥')
        val cut = when {
            extraDollar > 0 && extraYen > 0 -> minOf(extraDollar, extraYen)
            extraDollar > 0 -> extraDollar
            extraYen > 0 -> extraYen
            else -> -1
        }
        return if (cut > 0) urlPart.substring(0, cut).trim() else urlPart
    }

    private fun indexOfHttp(text: String): Int {
        val a = text.indexOf("http://", ignoreCase = true)
        val b = text.indexOf("https://", ignoreCase = true)
        return when {
            a >= 0 && b >= 0 -> minOf(a, b)
            a >= 0 -> a
            else -> b
        }
    }

    private fun isSupportedPlayableOrDirectUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }
}

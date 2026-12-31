package com.liquidcinema.data.parser

import java.net.URI

/**
 * Resolves relative poster or stream URLs against a source API origin while preserving
 * the original scheme (never forces HTTP -> HTTPS).
 */
object UrlResolver {

    fun resolvePosterUrl(rawPic: String?, sourceApiUrl: String): String? {
        val cleaned = rawPic?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) {
            return cleaned
        }

        val origin = extractOrigin(sourceApiUrl) ?: return null
        return when {
            cleaned.startsWith("//") -> "${origin.scheme}:$cleaned"
            cleaned.startsWith("/") -> "${origin.origin}$cleaned"
            else -> "${origin.origin}/$cleaned"
        }
    }

    fun extractHost(url: String): String? = runCatching {
        URI(url.trim()).host?.lowercase()
    }.getOrNull()

    fun isValidHttpUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        return runCatching {
            val uri = URI(trimmed)
            !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    private data class OriginParts(val scheme: String, val origin: String)

    private fun extractOrigin(apiUrl: String): OriginParts? = runCatching {
        val uri = URI(apiUrl.trim())
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
        OriginParts(scheme = scheme, origin = "$scheme://$host$portSuffix")
    }.getOrNull()
}

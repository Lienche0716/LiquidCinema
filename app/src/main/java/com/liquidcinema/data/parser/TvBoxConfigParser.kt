package com.liquidcinema.data.parser

import com.liquidcinema.domain.model.ImportStats
import com.liquidcinema.domain.model.ParsedConfigResult
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses TVBox JSON configs (`{"sites":[...]}`) and standalone MacCMS API URLs.
 *
 * Tolerates real-world formatting issues: UTF-8 BOM, `//` and `/* */` comments (without
 * corrupting `http://` URLs), trailing commas, missing optional fields, duplicate keys/APIs,
 * disabled sites, and unsupported spider types (e.g. type=3 local jars).
 */
@Singleton
class TvBoxConfigParser @Inject constructor(
    private val json: Json
) {

    fun parseTvBoxJson(
        rawText: String,
        subscriptionUrl: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ParsedConfigResult {
        val cleaned = sanitizeJsonText(rawText)
        if (cleaned.isEmpty()) {
            return ParsedConfigResult(emptyList(), ImportStats(), subscriptionUrl)
        }

        val root = runCatching { json.parseToJsonElement(cleaned) }.getOrNull()
            ?: return ParsedConfigResult(emptyList(), ImportStats(totalRaw = 1, skippedInvalid = 1), subscriptionUrl)

        val sitesArray: JsonArray = when (root) {
            is JsonObject -> {
                (root["sites"] as? JsonArray)
                    ?: (root["data"] as? JsonObject)?.get("sites") as? JsonArray
                    ?: JsonArray(emptyList())
            }
            is JsonArray -> root
            else -> JsonArray(emptyList())
        }

        val seenKeys = mutableSetOf<String>()
        val seenApis = mutableSetOf<String>()
        val parsed = mutableListOf<SourceConfig>()

        var skippedDisabled = 0
        var skippedDuplicate = 0
        var skippedUnsupported = 0
        var skippedInvalid = 0

        for (element in sitesArray) {
            val obj = element as? JsonObject
            if (obj == null) {
                skippedInvalid++
                continue
            }

            // Skip explicitly disabled or hidden entries.
            if (isExplicitlyDisabled(obj)) {
                skippedDisabled++
                continue
            }

            val rawType = obj["type"]?.primitiveIntOrNull() ?: 1
            val sourceType = SourceType.fromCode(rawType)
            if (sourceType == null) {
                skippedUnsupported++
                continue
            }

            val api = obj["api"]?.primitiveStringOrNull()?.trim().orEmpty()
            if (!UrlResolver.isValidHttpUrl(api)) {
                skippedInvalid++
                continue
            }

            val rawKey = obj["key"]?.primitiveStringOrNull()?.trim().orEmpty()
            val id = rawKey.ifEmpty { "src_${shortHash(api)}" }
            val normalizedApi = api.trimEnd('/').lowercase()

            if (!seenKeys.add(id.lowercase()) || !seenApis.add(normalizedApi)) {
                skippedDuplicate++
                continue
            }

            val hostFallback = UrlResolver.extractHost(api) ?: id
            val name = obj["name"]?.primitiveStringOrNull()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: hostFallback

            val ext = extractExt(obj["ext"])
            val searchable = obj["searchable"]?.primitiveBooleanOrInt(default = true) ?: true

            parsed += SourceConfig(
                id = id,
                name = name,
                type = sourceType,
                api = api,
                ext = ext,
                searchable = searchable,
                enabled = true,
                priority = parsed.size,
                updatedAt = nowMs,
                subscriptionUrl = subscriptionUrl
            )
        }

        return ParsedConfigResult(
            sources = parsed,
            stats = ImportStats(
                totalRaw = sitesArray.size,
                parsedCount = parsed.size,
                skippedDisabled = skippedDisabled,
                skippedDuplicate = skippedDuplicate,
                skippedUnsupported = skippedUnsupported,
                skippedInvalid = skippedInvalid
            ),
            subscriptionUrl = subscriptionUrl
        )
    }

    /**
     * Builds a single [SourceConfig] from a direct MacCMS API URL.
     */
    fun parseSingleApiUrl(
        apiUrl: String,
        customName: String? = null,
        explicitType: SourceType? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ParsedConfigResult {
        val trimmed = apiUrl.trim()
        if (!UrlResolver.isValidHttpUrl(trimmed)) {
            return ParsedConfigResult(
                sources = emptyList(),
                stats = ImportStats(totalRaw = 1, skippedInvalid = 1)
            )
        }
        val detectedType = explicitType ?: if (
            trimmed.contains("/xml", ignoreCase = true) ||
            trimmed.contains("at/xml", ignoreCase = true)
        ) {
            SourceType.XML
        } else {
            SourceType.JSON
        }
        val host = UrlResolver.extractHost(trimmed) ?: "custom"
        val name = customName?.trim()?.takeIf { it.isNotEmpty() } ?: host
        val source = SourceConfig(
            id = "direct_${shortHash(trimmed)}",
            name = name,
            type = detectedType,
            api = trimmed,
            searchable = true,
            enabled = true,
            priority = 0,
            updatedAt = nowMs,
            subscriptionUrl = null
        )
        return ParsedConfigResult(
            sources = listOf(source),
            stats = ImportStats(totalRaw = 1, parsedCount = 1)
        )
    }

    /**
     * Heuristic check for clipboard auto-detection on app startup/resume.
     */
    fun detectClipboardConfigCandidate(rawClipboard: String?): String? {
        val text = rawClipboard?.trim().orEmpty()
        if (text.isEmpty() || text.length > 512_000) return null

        // Direct TVBox JSON payload pasted in clipboard.
        if (text.startsWith("{") && text.contains("\"sites\"")) {
            return text
        }

        // Single URL pointing to a config JSON or MacCMS API endpoint.
        val firstLine = text.lineSequence().firstOrNull()?.trim().orEmpty()
        if (UrlResolver.isValidHttpUrl(firstLine)) {
            val lower = firstLine.lowercase()
            val looksLikeConfig = lower.endsWith(".json") ||
                lower.contains("tvbox") ||
                lower.contains("config") ||
                lower.contains("api.php/provide/vod") ||
                lower.contains("/provide/vod") ||
                lower.contains("vod/at/xml") ||
                lower.contains("vod/at/json")
            if (looksLikeConfig) return firstLine
        }
        return null
    }

    /**
     * Strips UTF-8 BOM, line comments (`//`), block comments (`/* */`), and trailing commas
     * while preserving string literals (including `http://` and `https://`).
     */
    internal fun sanitizeJsonText(raw: String): String {
        val noBom = raw.removePrefix("\uFEFF").trim()
        if (noBom.isEmpty()) return ""

        val out = StringBuilder(noBom.length)
        var inString = false
        var escape = false
        var i = 0
        val n = noBom.length

        while (i < n) {
            val c = noBom[i]
            if (inString) {
                out.append(c)
                if (escape) {
                    escape = false
                } else if (c == '\\') {
                    escape = true
                } else if (c == '"') {
                    inString = false
                }
                i++
                continue
            }

            if (c == '"') {
                inString = true
                out.append(c)
                i++
                continue
            }

            // Line comment //
            if (c == '/' && i + 1 < n && noBom[i + 1] == '/') {
                i += 2
                while (i < n && noBom[i] != '\n') i++
                continue
            }

            // Block comment /* ... */
            if (c == '/' && i + 1 < n && noBom[i + 1] == '*') {
                i += 2
                while (i + 1 < n && !(noBom[i] == '*' && noBom[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(n)
                continue
            }

            out.append(c)
            i++
        }

        // Remove trailing commas before `}` or `]` outside strings.
        return removeTrailingCommas(out.toString()).trim()
    }

    private fun removeTrailingCommas(input: String): String {
        val sb = StringBuilder(input.length)
        var inString = false
        var escape = false
        var i = 0
        val n = input.length

        while (i < n) {
            val c = input[i]
            if (inString) {
                sb.append(c)
                if (escape) {
                    escape = false
                } else if (c == '\\') {
                    escape = true
                } else if (c == '"') {
                    inString = false
                }
                i++
                continue
            }

            if (c == '"') {
                inString = true
                sb.append(c)
                i++
                continue
            }

            if (c == ',') {
                var j = i + 1
                while (j < n && input[j].isWhitespace()) j++
                if (j < n && (input[j] == '}' || input[j] == ']')) {
                    i++
                    continue
                }
            }

            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun isExplicitlyDisabled(obj: JsonObject): Boolean {
        val enabled = obj["enabled"]?.primitiveBooleanOrInt(default = true)
        if (enabled == false) return true
        val hide = obj["hide"]?.primitiveBooleanOrInt(default = false)
        if (hide == true) return true
        val status = obj["status"]?.primitiveIntOrNull()
        if (status == 0) return true
        return false
    }

    private fun extractExt(element: JsonElement?): String {
        return when (element) {
            null -> ""
            is JsonPrimitive -> element.contentOrNull.orEmpty()
            else -> element.toString()
        }
    }

    private fun JsonElement.primitiveStringOrNull(): String? =
        (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement.primitiveIntOrNull(): Int? =
        (this as? JsonPrimitive)?.intOrNull ?: (this as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

    private fun JsonElement.primitiveBooleanOrInt(default: Boolean): Boolean {
        val p = this as? JsonPrimitive ?: return default
        p.booleanOrNull?.let { return it }
        p.intOrNull?.let { return it != 0 }
        return when (p.contentOrNull?.lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> default
        }
    }

    private fun shortHash(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }
}

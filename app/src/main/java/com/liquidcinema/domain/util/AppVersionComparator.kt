package com.liquidcinema.domain.util

/**
 * Semantic version comparator handling GitHub release tags (e.g. "v0.2.0", "V1.0.1")
 * and BuildConfig version suffixes (e.g. "0.1.0-debug").
 */
object AppVersionComparator {

    fun normalize(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        // Strip build suffixes such as "-debug", "-rc1", "+build".
        val base = trimmed.substringBefore('-').substringBefore('+').trim()
        return base
    }

    fun parseParts(raw: String): List<Int> {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split('.')
            .mapNotNull { seg -> seg.filter(Char::isDigit).toIntOrNull() }
    }

    /**
     * Returns true strictly when [remoteTag] represents a higher numeric version than [currentVersion].
     */
    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseParts(remoteTag)
        val currentParts = parseParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }
}

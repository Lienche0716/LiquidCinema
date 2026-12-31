package com.liquidcinema.domain.util

import java.util.Locale

/**
 * Normalizes video titles for cross-source deduplication:
 * 1. Traditional -> Simplified Chinese conversion.
 * 2. Fullwidth ASCII -> halfwidth ASCII conversion.
 * 3. Strips whitespace, punctuation, and bracket decorations.
 * 4. Lowercases Latin letters.
 */
object TitleNormalizer {

    private val stripRegex = Regex("[\\s\\p{P}\\p{S}·•—–―～~：:、，。！？「」『』【】（）()\\[\\]《》<>\"'`]+")
    private val yearRegex = Regex("(19|20)\\d{2}")

    fun normalize(title: String): String {
        if (title.isBlank()) return ""
        val simplified = ChineseConverter.toSimplified(title.trim())
        val halfwidth = toHalfwidth(simplified)
        return stripRegex.replace(halfwidth, "").lowercase(Locale.ROOT)
    }

    fun extractYear(rawYear: String?): String {
        if (rawYear.isNullOrBlank()) return ""
        return yearRegex.find(rawYear)?.value.orEmpty()
    }

    /**
     * Canonical aggregation key combining normalized title and optional 4-digit release year.
     */
    fun aggregationKey(title: String, rawYear: String?): String {
        val norm = normalize(title)
        val year = extractYear(rawYear)
        return if (year.isNotEmpty()) "$norm#$year" else norm
    }

    private fun toHalfwidth(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            when {
                code == 0x3000 -> sb.append(' ')
                code in 0xFF01..0xFF5E -> sb.append((code - 0xFEE0).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}

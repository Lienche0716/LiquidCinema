package com.liquidcinema.domain.util

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Deterministic poster palette generated purely from the title string so missing or failed
 * cover images render as cohesive editorial cinema cards with zero network dependency.
 */
data class ProceduralPosterSpec(
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
    val accentColor: Color,
    val monogram: String,
    val patternSeed: Int
)

object ProceduralPoster {

    private val palettes: List<List<Long>> = listOf(
        // Deep Abyss Cyan
        listOf(0xFF0A2E4D, 0xFF0C1D36, 0xFF050A14, 0xFF38BDF8),
        // Twilight Amber Rose
        listOf(0xFF4C1D3D, 0xFF23112E, 0xFF0B0714, 0xFFF59E0B),
        // Emerald Aurora
        listOf(0xFF0B3B3A, 0xFF0B2029, 0xFF050C12, 0xFF34D399),
        // Crimson Noir
        listOf(0xFF521828, 0xFF260E1B, 0xFF0D070C, 0xFFFB7185),
        // Cobalt Nebula
        listOf(0xFF1D2B64, 0xFF15193B, 0xFF080A18, 0xFF818CF8),
        // Solar Copper
        listOf(0xFF542A14, 0xFF29140E, 0xFF0F0807, 0xFFFB923C),
        // Arctic Teal
        listOf(0xFF134057, 0xFF0E2333, 0xFF060D17, 0xFF22D3EE),
        // Velvet Plum
        listOf(0xFF3B1E54, 0xFF1F1133, 0xFF0B0714, 0xFFC084FC)
    )

    fun fromTitle(title: String): ProceduralPosterSpec {
        val clean = title.trim().ifEmpty { "LC" }
        // FNV-1a 32-bit hash for cross-JVM deterministic stability.
        var hash = -0x7ee3623b
        for (ch in clean) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        val positiveHash = abs(hash)
        val palette = palettes[positiveHash % palettes.size]
        val monogram = clean.take(2).uppercase()
        return ProceduralPosterSpec(
            topColor = Color(palette[0]),
            midColor = Color(palette[1]),
            bottomColor = Color(palette[2]),
            accentColor = Color(palette[3]),
            monogram = monogram,
            patternSeed = positiveHash
        )
    }
}

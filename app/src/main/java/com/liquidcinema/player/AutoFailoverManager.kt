package com.liquidcinema.player

import com.liquidcinema.domain.model.PlayRoute

/**
 * Tracks tried route indices for a playback session and selects the next candidate route/source
 * carrying the requested episode index when playback fails or stalls.
 */
class AutoFailoverManager {

    private val failedRouteIndices = mutableSetOf<Int>()

    fun reset() {
        failedRouteIndices.clear()
    }

    fun markFailed(routeIndex: Int) {
        failedRouteIndices += routeIndex
    }

    fun findNextCandidateRouteIndex(
        routes: List<PlayRoute>,
        currentRouteIndex: Int,
        episodeIndex: Int
    ): Int? {
        failedRouteIndices += currentRouteIndex
        // First prefer another route with the exact episode index and non-blank URL.
        routes.indices.firstOrNull { idx ->
            idx !in failedRouteIndices &&
                routes[idx].episodes.getOrNull(episodeIndex)?.url?.isNotBlank() == true
        }?.let { return it }

        // Fallback: another route with at least one playable episode (e.g. movie single-episode match).
        return routes.indices.firstOrNull { idx ->
            idx !in failedRouteIndices &&
                routes[idx].episodes.any { it.url.isNotBlank() }
        }
    }
}

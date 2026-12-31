package com.liquidcinema.domain.util

import com.liquidcinema.domain.model.Video

/**
 * Pure domain aggregator merging multi-source search results by normalized title + release year.
 *
 * Rules:
 * - Converts Traditional -> Simplified, strips whitespace/symbols, and pairs with 4-digit year.
 * - Merges duplicate entries from different sources into a single multi-route [Video] with
 *   accurate [Video.sourceCount] and [Video.altSourceRefs].
 * - Always prefers entries that carry a valid poster URL and richer metadata.
 */
object VideoAggregator {

    fun merge(incoming: List<Video>): List<Video> {
        if (incoming.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<Video>>()
        val titleOnlyIndex = HashMap<String, String>()

        for (video in incoming) {
            val normTitle = video.normalizedTitle.ifBlank { TitleNormalizer.normalize(video.title) }
            if (normTitle.isEmpty()) continue

            val year = TitleNormalizer.extractYear(video.year)
            val exactKey = if (year.isNotEmpty()) "$normTitle#$year" else normTitle

            val targetKey = when {
                grouped.containsKey(exactKey) -> exactKey
                // If this result omits year, attach to an existing same-title bucket if present.
                year.isEmpty() && titleOnlyIndex.containsKey(normTitle) -> titleOnlyIndex.getValue(normTitle)
                // If an earlier entry had no year and now a year arrives, upgrade that bucket's key.
                year.isNotEmpty() && grouped.containsKey(normTitle) -> {
                    val migrated = grouped.remove(normTitle)!!
                    grouped[exactKey] = migrated
                    titleOnlyIndex[normTitle] = exactKey
                    exactKey
                }
                else -> exactKey
            }

            grouped.getOrPut(targetKey) { mutableListOf() }.add(video)
            titleOnlyIndex.putIfAbsent(normTitle, targetKey)
        }

        return grouped.values.map { bucket -> mergeBucket(bucket) }
            .sortedWith(
                compareByDescending<Video> { it.sourceCount }
                    .thenByDescending { !it.posterUrl.isNullOrBlank() }
                    .thenByDescending { it.year }
            )
    }

    private fun mergeBucket(bucket: List<Video>): Video {
        // Choose the richest representative (prioritize non-blank poster -> routes -> synopsis -> rating).
        val primary = bucket.maxWith(
            compareBy<Video>(
                { !it.posterUrl.isNullOrBlank() },
                { it.routes.isNotEmpty() },
                { it.synopsis.length },
                { it.rating.isNotBlank() }
            )
        )

        val mergedRoutes = buildList {
            val seenRouteKey = HashSet<String>()
            for (v in bucket) {
                for (route in v.routes) {
                    val key = "${route.sourceId}|${route.routeName}|${route.episodes.firstOrNull()?.url}"
                    if (seenRouteKey.add(key)) {
                        add(route)
                    }
                }
            }
        }

        val distinctRefs = bucket
            .flatMap { v ->
                if (v.altSourceRefs.isNotEmpty()) v.altSourceRefs
                else listOf(com.liquidcinema.domain.model.VideoSourceRef(v.sourceId, v.sourceName, v.vodId))
            }
            .distinctBy { "${it.sourceId}:${it.vodId}" }

        val bestPoster = bucket.firstNotNullOfOrNull { it.posterUrl?.takeIf(String::isNotBlank) }
        val bestYear = bucket.firstNotNullOfOrNull { it.year.takeIf(String::isNotBlank) }.orEmpty()
        val bestArea = bucket.firstNotNullOfOrNull { it.area.takeIf(String::isNotBlank) }.orEmpty()
        val bestRating = bucket.firstNotNullOfOrNull { it.rating.takeIf(String::isNotBlank) }.orEmpty()
        val bestCategory = bucket.firstNotNullOfOrNull { it.category.takeIf(String::isNotBlank) }.orEmpty()
        val bestActor = bucket.firstNotNullOfOrNull { it.actor.takeIf(String::isNotBlank) }.orEmpty()
        val bestDirector = bucket.firstNotNullOfOrNull { it.director.takeIf(String::isNotBlank) }.orEmpty()
        val bestRemarks = bucket.firstNotNullOfOrNull { it.remarks.takeIf(String::isNotBlank) }.orEmpty()
        val bestSynopsis = bucket.maxByOrNull { it.synopsis.length }?.synopsis.orEmpty()

        return primary.copy(
            posterUrl = bestPoster,
            year = bestYear,
            area = bestArea,
            rating = bestRating,
            category = bestCategory,
            actor = bestActor,
            director = bestDirector,
            remarks = bestRemarks,
            synopsis = bestSynopsis,
            routes = mergedRoutes,
            sourceCount = distinctRefs.map { it.sourceId }.distinct().size.coerceAtLeast(1),
            altSourceRefs = distinctRefs
        )
    }
}

package com.liquidcinema.data.local.cache

import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.model.VideoSourceRef
import kotlinx.serialization.Serializable

@Serializable
data class CachedEpisodeDto(
    val index: Int,
    val title: String,
    val url: String,
    val routeName: String,
    val sourceId: String
)

@Serializable
data class CachedPlayRouteDto(
    val id: String,
    val sourceId: String,
    val sourceName: String,
    val routeName: String,
    val episodes: List<CachedEpisodeDto>
)

@Serializable
data class CachedVideoSourceRefDto(
    val sourceId: String,
    val sourceName: String,
    val vodId: String
)

@Serializable
data class CachedVideoDto(
    val id: String,
    val sourceId: String,
    val sourceName: String,
    val vodId: String,
    val title: String,
    val normalizedTitle: String,
    val year: String = "",
    val area: String = "",
    val posterUrl: String? = null,
    val synopsis: String = "",
    val rating: String = "",
    val category: String = "",
    val actor: String = "",
    val director: String = "",
    val remarks: String = "",
    val routes: List<CachedPlayRouteDto> = emptyList(),
    val sourceCount: Int = 1,
    val altSourceRefs: List<CachedVideoSourceRefDto> = emptyList()
) {
    fun toDomain(): Video = Video(
        id = id,
        sourceId = sourceId,
        sourceName = sourceName,
        vodId = vodId,
        title = title,
        normalizedTitle = normalizedTitle,
        year = year,
        area = area,
        posterUrl = posterUrl,
        synopsis = synopsis,
        rating = rating,
        category = category,
        actor = actor,
        director = director,
        remarks = remarks,
        routes = routes.map { r ->
            PlayRoute(
                id = r.id,
                sourceId = r.sourceId,
                sourceName = r.sourceName,
                routeName = r.routeName,
                episodes = r.episodes.map { e ->
                    Episode(e.index, e.title, e.url, e.routeName, e.sourceId)
                }
            )
        },
        sourceCount = sourceCount,
        altSourceRefs = altSourceRefs.map { VideoSourceRef(it.sourceId, it.sourceName, it.vodId) }
    )

    companion object {
        fun fromDomain(v: Video): CachedVideoDto = CachedVideoDto(
            id = v.id,
            sourceId = v.sourceId,
            sourceName = v.sourceName,
            vodId = v.vodId,
            title = v.title,
            normalizedTitle = v.normalizedTitle,
            year = v.year,
            area = v.area,
            posterUrl = v.posterUrl,
            synopsis = v.synopsis,
            rating = v.rating,
            category = v.category,
            actor = v.actor,
            director = v.director,
            remarks = v.remarks,
            routes = v.routes.map { r ->
                CachedPlayRouteDto(
                    id = r.id,
                    sourceId = r.sourceId,
                    sourceName = r.sourceName,
                    routeName = r.routeName,
                    episodes = r.episodes.map { e ->
                        CachedEpisodeDto(e.index, e.title, e.url, e.routeName, e.sourceId)
                    }
                )
            },
            sourceCount = v.sourceCount,
            altSourceRefs = v.altSourceRefs.map { CachedVideoSourceRefDto(it.sourceId, it.sourceName, it.vodId) }
        )
    }
}

@Serializable
data class CachedCategoryDto(
    val id: String,
    val name: String
) {
    fun toDomain() = VideoCategory(id, name)

    companion object {
        fun fromDomain(c: VideoCategory) = CachedCategoryDto(c.id, c.name)
    }
}

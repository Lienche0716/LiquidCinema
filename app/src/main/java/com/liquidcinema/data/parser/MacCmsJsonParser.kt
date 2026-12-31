package com.liquidcinema.data.parser

import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.model.VideoSourceRef
import com.liquidcinema.domain.util.TitleNormalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class MacCmsPageResult(
    val videos: List<Video>,
    val categories: List<VideoCategory>,
    val page: Int,
    val pageCount: Int,
    val total: Int
)

/**
 * Parses MacCMS v10 JSON payloads for `ac=videolist`, `ac=list`, and `ac=detail`.
 */
@Singleton
class MacCmsJsonParser @Inject constructor(
    private val json: Json
) {

    fun parse(rawJson: String, source: SourceConfig): MacCmsPageResult {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject
            ?: return MacCmsPageResult(emptyList(), emptyList(), 1, 1, 0)

        val page = root["page"]?.asIntOrDefault(1) ?: 1
        val pageCount = root["pagecount"]?.asIntOrDefault(1) ?: 1
        val total = root["total"]?.asIntOrDefault(0) ?: 0

        val categories = (root["class"] as? JsonArray).orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["type_id"]?.asStringOrEmpty().orEmpty()
            val name = obj["type_name"]?.asStringOrEmpty().orEmpty()
            if (id.isNotEmpty() && name.isNotEmpty()) VideoCategory(id, name) else null
        }

        val videos = (root["list"] as? JsonArray).orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            parseVideoObject(obj, source)
        }

        return MacCmsPageResult(
            videos = videos,
            categories = categories,
            page = page,
            pageCount = pageCount,
            total = total
        )
    }

    private fun parseVideoObject(obj: JsonObject, source: SourceConfig): Video? {
        val vodId = obj["vod_id"]?.asStringOrEmpty().orEmpty()
        val title = obj["vod_name"]?.asStringOrEmpty()?.trim().orEmpty()
        if (vodId.isEmpty() || title.isEmpty()) return null

        val rawPic = obj["vod_pic"]?.asStringOrEmpty()
        val posterUrl = UrlResolver.resolvePosterUrl(rawPic, source.api)
        val year = TitleNormalizer.extractYear(obj["vod_year"]?.asStringOrEmpty())
        val rating = pickRating(
            obj["vod_douban_score"]?.asStringOrEmpty(),
            obj["vod_score"]?.asStringOrEmpty()
        )
        val synopsis = cleanHtml(
            obj["vod_content"]?.asStringOrEmpty()
                ?: obj["vod_blurb"]?.asStringOrEmpty()
                ?: ""
        )
        val routes = EpisodeUrlParser.parseRoutes(
            sourceId = source.id,
            sourceName = source.name,
            vodPlayFrom = obj["vod_play_from"]?.asStringOrEmpty(),
            vodPlayUrl = obj["vod_play_url"]?.asStringOrEmpty()
        )

        val normTitle = TitleNormalizer.normalize(title)
        return Video(
            id = "${source.id}:$vodId",
            sourceId = source.id,
            sourceName = source.name,
            vodId = vodId,
            title = title,
            normalizedTitle = normTitle,
            year = year,
            area = obj["vod_area"]?.asStringOrEmpty().orEmpty().trim(),
            posterUrl = posterUrl,
            synopsis = synopsis,
            rating = rating,
            category = obj["type_name"]?.asStringOrEmpty().orEmpty().trim(),
            actor = obj["vod_actor"]?.asStringOrEmpty().orEmpty().trim(),
            director = obj["vod_director"]?.asStringOrEmpty().orEmpty().trim(),
            remarks = obj["vod_remarks"]?.asStringOrEmpty().orEmpty().trim(),
            routes = routes,
            sourceCount = 1,
            altSourceRefs = listOf(VideoSourceRef(source.id, source.name, vodId))
        )
    }

    private fun pickRating(douban: String?, vodScore: String?): String {
        val candidate = listOfNotNull(douban, vodScore)
            .map { it.trim() }
            .firstOrNull { score ->
                val v = score.toFloatOrNull()
                v != null && v > 0f && v <= 10f
            }
        return candidate.orEmpty()
    }

    private fun JsonElement.asStringOrEmpty(): String =
        (this as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonElement.asIntOrDefault(default: Int): Int =
        (this as? JsonPrimitive)?.intOrNull
            ?: (this as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: default

    companion object {
        private val htmlTagRegex = Regex("<[^>]+>")
        private val multiSpaceRegex = Regex("\\s+")

        fun cleanHtml(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace("<br\\s*/?>".toRegex(RegexOption.IGNORE_CASE), "\n")
                .replace("</p>".toRegex(RegexOption.IGNORE_CASE), "\n")
                .replace(htmlTagRegex, "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&#39;", "'")
                .replace(multiSpaceRegex, " ")
                .trim()
        }
    }
}

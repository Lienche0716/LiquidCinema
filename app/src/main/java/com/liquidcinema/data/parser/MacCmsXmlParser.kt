package com.liquidcinema.data.parser

import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.model.VideoSourceRef
import com.liquidcinema.domain.util.TitleNormalizer
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

/**
 * Parses MacCMS / AppleCMS XML endpoints (TVBox `type = 0`).
 * Uses standard JAXP DOM so it runs identically on Android and pure JVM unit tests.
 */
@Singleton
class MacCmsXmlParser @Inject constructor() {

    fun parse(rawXml: String, source: SourceConfig): MacCmsPageResult {
        val trimmed = rawXml.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return MacCmsPageResult(emptyList(), emptyList(), 1, 1, 0)

        val doc = runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        }.getOrNull() ?: return MacCmsPageResult(emptyList(), emptyList(), 1, 1, 0)

        val listEl = doc.getElementsByTagName("list").item(0) as? Element
        val page = listEl?.getAttribute("page")?.toIntOrNull() ?: 1
        val pageCount = listEl?.getAttribute("pagecount")?.toIntOrNull() ?: 1
        val total = listEl?.getAttribute("recordcount")?.toIntOrNull() ?: 0

        val categories = mutableListOf<VideoCategory>()
        val tyNodes = doc.getElementsByTagName("ty")
        for (i in 0 until tyNodes.length) {
            val el = tyNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("id").trim()
            val name = el.textContent.orEmpty().trim()
            if (id.isNotEmpty() && name.isNotEmpty()) {
                categories += VideoCategory(id, name)
            }
        }

        val videos = mutableListOf<Video>()
        val videoNodes = doc.getElementsByTagName("video")
        for (i in 0 until videoNodes.length) {
            val el = videoNodes.item(i) as? Element ?: continue
            parseVideoElement(el, source)?.let { videos += it }
        }

        return MacCmsPageResult(
            videos = videos,
            categories = categories,
            page = page,
            pageCount = pageCount,
            total = total
        )
    }

    private fun parseVideoElement(el: Element, source: SourceConfig): Video? {
        val vodId = el.childText("id")
        val title = el.childText("name")
        if (vodId.isEmpty() || title.isEmpty()) return null

        val posterUrl = UrlResolver.resolvePosterUrl(el.childText("pic"), source.api)
        val year = TitleNormalizer.extractYear(el.childText("year"))
        val routes = parseDlRoutes(el, source)

        return Video(
            id = "${source.id}:$vodId",
            sourceId = source.id,
            sourceName = source.name,
            vodId = vodId,
            title = title,
            normalizedTitle = TitleNormalizer.normalize(title),
            year = year,
            area = el.childText("area"),
            posterUrl = posterUrl,
            synopsis = MacCmsJsonParser.cleanHtml(el.childText("des")),
            rating = "",
            category = el.childText("type"),
            actor = el.childText("actor"),
            director = el.childText("director"),
            remarks = el.childText("note"),
            routes = routes,
            sourceCount = 1,
            altSourceRefs = listOf(VideoSourceRef(source.id, source.name, vodId))
        )
    }

    private fun parseDlRoutes(videoEl: Element, source: SourceConfig): List<PlayRoute> {
        val ddNodes = videoEl.getElementsByTagName("dd")
        val routes = mutableListOf<PlayRoute>()
        for (i in 0 until ddNodes.length) {
            val dd = ddNodes.item(i) as? Element ?: continue
            val flag = dd.getAttribute("flag").trim().ifEmpty { "线路 ${i + 1}" }
            val body = dd.textContent.orEmpty().trim()
            val episodes: List<Episode> = EpisodeUrlParser.parseEpisodesBlock(
                block = body,
                routeName = flag,
                sourceId = source.id
            )
            if (episodes.isNotEmpty()) {
                routes += PlayRoute(
                    id = "${source.id}_${i}_$flag",
                    sourceId = source.id,
                    sourceName = source.name,
                    routeName = flag,
                    episodes = episodes
                )
            }
        }
        return routes
    }

    private fun Element.childText(tag: String): String {
        val node = getElementsByTagName(tag).item(0) ?: return ""
        return node.textContent.orEmpty().trim()
    }
}

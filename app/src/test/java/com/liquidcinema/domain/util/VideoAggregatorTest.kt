package com.liquidcinema.domain.util

import com.liquidcinema.data.parser.MacCmsJsonParser
import com.liquidcinema.data.parser.MacCmsXmlParser
import com.liquidcinema.data.remote.MacCmsRemoteDataSource
import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoSourceRef
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3 tests validating cross-source deduplication, Traditional/Simplified merging,
 * poster preservation, multi-route union, year disambiguation, and MacCMS URL construction.
 */
class VideoAggregatorTest {

    private fun makeVideo(
        sourceId: String,
        sourceName: String,
        vodId: String,
        title: String,
        year: String,
        posterUrl: String?,
        routeName: String = "m3u8",
        streamUrl: String = "http://cdn.test/$sourceId/$vodId.m3u8",
        synopsis: String = ""
    ): Video = Video(
        id = "$sourceId:$vodId",
        sourceId = sourceId,
        sourceName = sourceName,
        vodId = vodId,
        title = title,
        normalizedTitle = TitleNormalizer.normalize(title),
        year = year,
        posterUrl = posterUrl,
        synopsis = synopsis,
        routes = listOf(
            PlayRoute(
                id = "${sourceId}_${vodId}_$routeName",
                sourceId = sourceId,
                sourceName = sourceName,
                routeName = routeName,
                episodes = listOf(Episode(0, "第1集", streamUrl, routeName, sourceId))
            )
        ),
        sourceCount = 1,
        altSourceRefs = listOf(VideoSourceRef(sourceId, sourceName, vodId))
    )

    @Test
    fun `merges same title across traditional simplified punctuation and preserves poster`() {
        val v1 = makeVideo(
            sourceId = "s1",
            sourceName = "源一",
            vodId = "10",
            title = "復仇者聯盟：終局之戰",
            year = "2019",
            posterUrl = null,
            routeName = "线路A"
        )
        val v2 = makeVideo(
            sourceId = "s2",
            sourceName = "源二",
            vodId = "20",
            title = "复仇者联盟: 终局之战",
            year = "2019",
            posterUrl = "http://img.test/endgame.jpg",
            routeName = "线路B",
            synopsis = "终局之战完整剧情简介"
        )
        val v3 = makeVideo(
            sourceId = "s3",
            sourceName = "源三",
            vodId = "30",
            title = "复仇者联盟 终局之战",
            year = "",
            posterUrl = "",
            routeName = "线路C"
        )

        val merged = VideoAggregator.merge(listOf(v1, v2, v3))
        assertEquals(1, merged.size)
        val item = merged.single()
        assertEquals(3, item.sourceCount)
        assertEquals(3, item.routes.size)
        assertEquals(3, item.altSourceRefs.size)
        assertEquals("http://img.test/endgame.jpg", item.posterUrl)
        assertEquals("2019", item.year)
        assertEquals("终局之战完整剧情简介", item.synopsis)
    }

    @Test
    fun `keeps same title from different release years separate`() {
        val oldVer = makeVideo("s1", "源一", "1", "沙丘", "1984", "http://img.test/1984.jpg")
        val newVer = makeVideo("s2", "源二", "2", "沙丘", "2021", "http://img.test/2021.jpg")

        val merged = VideoAggregator.merge(listOf(oldVer, newVer))
        assertEquals(2, merged.size)
        assertTrue(merged.any { it.year == "1984" })
        assertTrue(merged.any { it.year == "2021" })
    }

    @Test
    fun `sorts multi-source results with posters before single-source results`() {
        val singleNoPoster = makeVideo("s1", "源1", "1", "冷门片", "2025", null)
        val multiA = makeVideo("s1", "源1", "2", "热门剧", "2026", "http://img.test/hot.jpg")
        val multiB = makeVideo("s2", "源2", "3", "熱門劇", "2026", null)

        val merged = VideoAggregator.merge(listOf(singleNoPoster, multiA, multiB))
        assertEquals(2, merged.size)
        assertEquals("热门剧", merged.first().title)
        assertEquals(2, merged.first().sourceCount)
    }

    @Test
    fun `buildApiUrl preserves existing query parameters and http scheme`() {
        val json = Json { ignoreUnknownKeys = true }
        val remote = MacCmsRemoteDataSource(OkHttpClient(), MacCmsJsonParser(json), MacCmsXmlParser())

        val u1 = remote.buildApiUrl(
            "http://vod.test/api.php/provide/vod/",
            listOf("ac" to "detail", "ids" to "123")
        )
        assertEquals("http://vod.test/api.php/provide/vod/?ac=detail&ids=123", u1)

        val u2 = remote.buildApiUrl(
            "http://vod.test/api.php?token=xyz",
            listOf("ac" to "list", "pg" to "2")
        )
        assertEquals("http://vod.test/api.php?token=xyz&ac=list&pg=2", u2)
    }
}

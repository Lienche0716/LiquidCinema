package com.liquidcinema.data.parser

import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import com.liquidcinema.domain.util.ChineseConverter
import com.liquidcinema.domain.util.TitleNormalizer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive unit test suite (20 boundary cases) covering TVBox config parsing,
 * MacCMS JSON/XML parsing, episode URL edge cases, relative poster resolution,
 * and Traditional-to-Simplified title normalization.
 */
class ParsersBoundaryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
    private val tvBoxParser = TvBoxConfigParser(json)
    private val macCmsJsonParser = MacCmsJsonParser(json)
    private val macCmsXmlParser = MacCmsXmlParser()

    private val sampleHttpSource = SourceConfig(
        id = "cms_http",
        name = "测试源A",
        type = SourceType.JSON,
        api = "http://vod.example.test:8080/api.php/provide/vod/"
    )

    // --- 1. TVBox Config Parser boundary cases ---

    @Test
    fun `01 tvbox parses types 0 1 and 4 and skips type 3 jar spiders`() {
        val payload = """
            {
              "sites": [
                {"key": "xml_site", "name": "XML站", "type": 0, "api": "http://xml.example.test/api.php/provide/vod/at/xml/", "searchable": 1},
                {"key": "json_site", "name": "JSON站", "type": 1, "api": "https://json.example.test/api.php/provide/vod/", "searchable": 1},
                {"key": "remote_site", "name": "远端站", "type": 4, "api": "https://remote.example.test/vod", "ext": {"token": "abc"}, "searchable": 0},
                {"key": "jar_spider", "name": "本地爬虫", "type": 3, "api": "csp_Demo", "jar": "https://cdn.example.test/spider.jar"}
              ]
            }
        """.trimIndent()

        val result = tvBoxParser.parseTvBoxJson(payload, subscriptionUrl = "https://cfg.example.test/tvbox.json")
        assertEquals(4, result.stats.totalRaw)
        assertEquals(3, result.sources.size)
        assertEquals(1, result.stats.skippedUnsupported)
        assertEquals(SourceType.XML, result.sources[0].type)
        assertEquals(SourceType.JSON, result.sources[1].type)
        assertEquals(SourceType.REMOTE, result.sources[2].type)
        assertFalse(result.sources[2].searchable)
        assertTrue(result.sources[2].ext.contains("token"))
    }

    @Test
    fun `02 tvbox tolerates comments BOM and trailing commas without corrupting http urls`() {
        val payload = "\uFEFF" + """
            // Top level comment
            {
              /* Block comment */
              "sites": [
                {
                  "key": "s1",
                  "name": "站点1", // inline comment
                  "type": 1,
                  "api": "http://media.example.test/api.php/provide/vod/",
                },
              ],
            }
        """.trimIndent()

        val result = tvBoxParser.parseTvBoxJson(payload)
        assertEquals(1, result.sources.size)
        assertEquals("http://media.example.test/api.php/provide/vod/", result.sources.first().api)
    }

    @Test
    fun `03 tvbox handles missing optional fields duplicates and disabled sites`() {
        val payload = """
            {
              "sites": [
                {"api": "https://noname.example.test/api.php/provide/vod/"},
                {"key": "dup_key", "name": "正常1", "type": 1, "api": "https://one.example.test/vod"},
                {"key": "dup_key", "name": "重复key", "type": 1, "api": "https://two.example.test/vod"},
                {"key": "dup_api", "name": "重复api", "type": 1, "api": "https://one.example.test/vod/"},
                {"key": "off1", "name": "禁用1", "type": 1, "api": "https://off1.example.test/vod", "enabled": false},
                {"key": "off2", "name": "隐藏2", "type": 1, "api": "https://off2.example.test/vod", "hide": 1},
                {"key": "bad_url", "name": "无协议", "type": 1, "api": "ftp://invalid.example.test/vod"}
              ]
            }
        """.trimIndent()

        val result = tvBoxParser.parseTvBoxJson(payload)
        assertEquals(2, result.sources.size)
        assertEquals("noname.example.test", result.sources[0].name)
        assertTrue(result.sources[0].id.startsWith("src_"))
        assertEquals(2, result.stats.skippedDuplicate)
        assertEquals(2, result.stats.skippedDisabled)
        assertEquals(1, result.stats.skippedInvalid)
    }

    @Test
    fun `04 single api url auto detects xml vs json`() {
        val xmlRes = tvBoxParser.parseSingleApiUrl("http://a.example.test/api.php/provide/vod/at/xml/")
        val jsonRes = tvBoxParser.parseSingleApiUrl("https://b.example.test/api.php/provide/vod/", customName = "自建源")
        assertEquals(SourceType.XML, xmlRes.sources.single().type)
        assertEquals(SourceType.JSON, jsonRes.sources.single().type)
        assertEquals("自建源", jsonRes.sources.single().name)
    }

    @Test
    fun `05 clipboard candidate detection matches config url and raw json only`() {
        assertNotNull(tvBoxParser.detectClipboardConfigCandidate("https://demo.example.test/tvbox/config.json"))
        assertNotNull(tvBoxParser.detectClipboardConfigCandidate("http://demo.example.test/api.php/provide/vod/"))
        assertNotNull(tvBoxParser.detectClipboardConfigCandidate("""{"sites":[{"key":"a","api":"http://a.test/vod"}]}"""))
        assertNull(tvBoxParser.detectClipboardConfigCandidate("今天天气不错"))
        assertNull(tvBoxParser.detectClipboardConfigCandidate("https://example.com/article/123"))
    }

    // --- 2. Episode & Route URL Parser boundary cases ---

    @Test
    fun `06 multi route separated by triple dollar parses all routes and episodes`() {
        val routes = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "m3u8主线$$\$mp4备线",
            vodPlayUrl = "第1集\$https://a.test/1.m3u8#第2集\$https://a.test/2.m3u8$$\$HD\$https://b.test/1.mp4"
        )
        assertEquals(2, routes.size)
        assertEquals("m3u8主线", routes[0].routeName)
        assertEquals(2, routes[0].episodes.size)
        assertEquals("第2集", routes[0].episodes[1].title)
        assertEquals("https://a.test/2.m3u8", routes[0].episodes[1].url)
        assertEquals("mp4备线", routes[1].routeName)
        assertEquals(1, routes[1].episodes.size)
    }

    @Test
    fun `07 comma separated vod_play_from aligns with multi routes`() {
        val routes = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "蓝光线路,高速线路",
            vodPlayUrl = "EP1\$http://a.test/1.m3u8#EP2\$http://a.test/2.m3u8,EP1\$http://b.test/1.m3u8"
        )
        assertEquals(2, routes.size)
        assertEquals("蓝光线路", routes[0].routeName)
        assertEquals(2, routes[0].episodes.size)
        assertEquals("高速线路", routes[1].routeName)
        assertEquals("http://b.test/1.m3u8", routes[1].episodes[0].url)
    }

    @Test
    fun `08 yen delimiter mixed with dollar delimiter and trailing flag`() {
        val routes = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "主线路",
            vodPlayUrl = "第01集¥https://a.test/01.m3u8#第02集\$https://a.test/02.m3u8\$m3u8"
        )
        assertEquals(1, routes.size)
        assertEquals(2, routes[0].episodes.size)
        assertEquals("第01集", routes[0].episodes[0].title)
        assertEquals("https://a.test/01.m3u8", routes[0].episodes[0].url)
        assertEquals("https://a.test/02.m3u8", routes[0].episodes[1].url)
    }

    @Test
    fun `09 missing episode titles receive automatic numbering or 正片 for single movie`() {
        val multi = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "线路A",
            vodPlayUrl = "https://a.test/e1.m3u8#\$https://a.test/e2.m3u8"
        )
        assertEquals("第1集", multi[0].episodes[0].title)
        assertEquals("第2集", multi[0].episodes[1].title)

        val single = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "",
            vodPlayUrl = "https://a.test/movie.mp4"
        )
        assertEquals("线路 1", single[0].routeName)
        assertEquals("正片", single[0].episodes[0].title)
    }

    @Test
    fun `10 url containing hash fragment is preserved without splitting`() {
        val routes = EpisodeUrlParser.parseRoutes(
            sourceId = "s1",
            sourceName = "源1",
            vodPlayFrom = "加密线路",
            vodPlayUrl = "第1集\$https://cdn.test/v1.m3u8#token=abc123&sig=9#第2集\$https://cdn.test/v2.m3u8#t=30"
        )
        assertEquals(1, routes.size)
        assertEquals(2, routes[0].episodes.size)
        assertEquals("https://cdn.test/v1.m3u8#token=abc123&sig=9", routes[0].episodes[0].url)
        assertEquals("https://cdn.test/v2.m3u8#t=30", routes[0].episodes[1].url)
    }

    // --- 3. Relative Poster URL Resolver boundary cases ---

    @Test
    fun `11 relative poster paths resolve against origin without forcing https`() {
        assertEquals(
            "http://vod.example.test:8080/upload/vod/1.jpg",
            UrlResolver.resolvePosterUrl("/upload/vod/1.jpg", sampleHttpSource.api)
        )
        assertEquals(
            "http://vod.example.test:8080/upload/vod/2.jpg",
            UrlResolver.resolvePosterUrl("upload/vod/2.jpg", sampleHttpSource.api)
        )
        assertEquals(
            "http://cdn.example.test/3.jpg",
            UrlResolver.resolvePosterUrl("//cdn.example.test/3.jpg", sampleHttpSource.api)
        )
        // Explicit HTTP URL must remain HTTP.
        assertEquals(
            "http://img.other.test/4.jpg",
            UrlResolver.resolvePosterUrl("http://img.other.test/4.jpg", "https://vod.example.test/api.php")
        )
        assertNull(UrlResolver.resolvePosterUrl("   ", sampleHttpSource.api))
    }

    // --- 4. MacCMS JSON & XML Parser boundary cases ---

    @Test
    fun `12 maccms json parses detail fields cleans html and resolves relative cover`() {
        val raw = """
            {
              "code": 1,
              "page": "1",
              "pagecount": 5,
              "total": 100,
              "class": [{"type_id": 1, "type_name": "电影"}, {"type_id": 2, "type_name": "连续剧"}],
              "list": [
                {
                  "vod_id": 42,
                  "vod_name": "流浪地球2",
                  "vod_pic": "/upload/vod/earth2.jpg",
                  "vod_year": "2023年",
                  "vod_area": "中国大陆",
                  "vod_actor": "吴京,刘德华",
                  "vod_director": "郭帆",
                  "vod_douban_score": "8.3",
                  "vod_content": "<p>太阳即将毁灭&nbsp;<br/>人类开启&quot;流浪地球&quot;计划。</p>",
                  "vod_play_from": "主线路${'$'}${'$'}${'$'}备用线路",
                  "vod_play_url": "HD${'$'}http://stream.test/e2.m3u8${'$'}${'$'}${'$'}4K${'$'}http://stream.test/e2_4k.m3u8"
                }
              ]
            }
        """.trimIndent()

        val page = macCmsJsonParser.parse(raw, sampleHttpSource)
        assertEquals(2, page.categories.size)
        assertEquals(1, page.videos.size)
        val v = page.videos.single()
        assertEquals("http://vod.example.test:8080/upload/vod/earth2.jpg", v.posterUrl)
        assertEquals("2023", v.year)
        assertEquals("8.3", v.rating)
        assertEquals("太阳即将毁灭 人类开启\"流浪地球\"计划。", v.synopsis)
        assertEquals(2, v.routes.size)
    }

    @Test
    fun `13 maccms xml parses type 0 xml feed with CDATA and multiple dd routes`() {
        val rawXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <rss version="5.1">
              <list page="1" pagecount="3" recordcount="48">
                <video>
                  <id>99</id>
                  <name><![CDATA[星際穿越]]></name>
                  <type>科幻片</type>
                  <pic>upload/interstellar.jpg</pic>
                  <year>2014</year>
                  <area>美国</area>
                  <des><![CDATA[<p>穿越虫洞寻找新家园</p>]]></des>
                  <dl>
                    <dd flag="m3u8"><![CDATA[正片${'$'}http://xml.test/interstellar.m3u8]]></dd>
                    <dd flag="mp4"><![CDATA[正片¥http://xml.test/interstellar.mp4]]></dd>
                  </dl>
                </video>
              </list>
              <class>
                <ty id="1">电影</ty>
                <ty id="2">动漫</ty>
              </class>
            </rss>
        """.trimIndent()

        val page = macCmsXmlParser.parse(rawXml, sampleHttpSource.copy(type = SourceType.XML))
        assertEquals(2, page.categories.size)
        assertEquals(1, page.videos.size)
        val v = page.videos.single()
        assertEquals("星際穿越", v.title)
        assertEquals("星际穿越", v.normalizedTitle)
        assertEquals("http://vod.example.test:8080/upload/interstellar.jpg", v.posterUrl)
        assertEquals(2, v.routes.size)
        assertEquals("http://xml.test/interstellar.mp4", v.routes[1].episodes[0].url)
    }

    @Test
    fun `14 maccms parsers gracefully return empty on malformed payload`() {
        val badJson = macCmsJsonParser.parse("{not valid json", sampleHttpSource)
        val badXml = macCmsXmlParser.parse("<broken><xml", sampleHttpSource)
        assertTrue(badJson.videos.isEmpty())
        assertTrue(badXml.videos.isEmpty())
    }

    // --- 5. Traditional-to-Simplified & Title Deduplication boundary cases ---

    @Test
    fun `15 traditional chinese converts to simplified for deduplication`() {
        assertEquals("复仇者联盟", ChineseConverter.toSimplified("復仇者聯盟"))
        assertEquals("进击的巨人", ChineseConverter.toSimplified("進擊的巨人"))
        assertEquals("间谍过家家", ChineseConverter.toSimplified("間諜過家家"))
        assertEquals("重庆森林", ChineseConverter.toSimplified("重慶森林"))
    }

    @Test
    fun `16 title normalizer produces identical key across punctuation spaces case and trad-simp`() {
        val k1 = TitleNormalizer.aggregationKey("復仇者聯盟：終局之戰 (2019)", "2019")
        val k2 = TitleNormalizer.aggregationKey("复仇者联盟: 终局之战（2019）", "2019年")
        assertEquals(k1, k2)

        val en1 = TitleNormalizer.aggregationKey("Dune: Part Two", "2024")
        val en2 = TitleNormalizer.aggregationKey("  dune  part   two ", "2024")
        assertEquals(en1, en2)
    }
}

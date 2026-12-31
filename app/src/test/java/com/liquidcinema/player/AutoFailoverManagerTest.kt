package com.liquidcinema.player

import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoFailoverManagerTest {

    private fun route(sourceId: String, routeName: String, vararg urls: String) = PlayRoute(
        id = "$sourceId|$routeName",
        sourceId = sourceId,
        sourceName = "Source-$sourceId",
        routeName = routeName,
        episodes = urls.mapIndexed { idx, url ->
            Episode(index = idx, title = "第${idx + 1}集", url = url, routeName = routeName, sourceId = sourceId)
        }
    )

    @Test
    fun selectsNextRouteContainingSameEpisodeIndex() {
        val manager = AutoFailoverManager()
        val routes = listOf(
            route("s1", "主线路", "http://bad/1.m3u8", "http://bad/2.m3u8"),
            route("s2", "备用A", "http://only-one/1.m3u8"),
            route("s3", "备用B", "http://ok/1.m3u8", "http://ok/2.m3u8")
        )

        // Episode index 1 fails on route 0 -> prefers route 2 which carries episode index 1
        assertEquals(2, manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 0, episodeIndex = 1))
        // If route 2 also fails -> falls back to route 1 which still has a playable stream
        assertEquals(1, manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 2, episodeIndex = 1))
        // Once all routes are exhausted -> returns null
        assertNull(manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 1, episodeIndex = 1))
    }

    @Test
    fun skipsRoutesWithBlankUrlsAndSupportsReset() {
        val manager = AutoFailoverManager()
        val routes = listOf(
            route("s1", "主线路", "http://bad/1.mp4"),
            route("s2", "空线路", ""),
            route("s3", "正常线路", "http://good/1.mp4")
        )

        assertEquals(2, manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 0, episodeIndex = 0))
        assertNull(manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 2, episodeIndex = 0))

        manager.reset()
        assertEquals(2, manager.findNextCandidateRouteIndex(routes, currentRouteIndex = 0, episodeIndex = 0))
    }
}

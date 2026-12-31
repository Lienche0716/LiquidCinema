package com.liquidcinema.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.liquidcinema.domain.model.Episode
import com.liquidcinema.domain.model.PlayRoute
import com.liquidcinema.domain.model.Video
import com.liquidcinema.domain.model.VideoCategory
import com.liquidcinema.domain.model.VideoSourceRef
import com.liquidcinema.domain.repository.AggregatedSearchUpdate
import com.liquidcinema.domain.repository.VideoCatalogRepository
import com.liquidcinema.domain.util.TitleNormalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * M2 offline visual-verification catalog using procedural artwork and zero hardcoded external URLs.
 * Replaced by RealCatalogRepositoryImpl in M3.
 */
@Singleton
class MockCatalogRepositoryImpl @Inject constructor() : VideoCatalogRepository {

    private val defaultCategories = listOf(
        VideoCategory("all", "推荐"),
        VideoCategory("movie", "电影"),
        VideoCategory("series", "剧集"),
        VideoCategory("variety", "综艺"),
        VideoCategory("anime", "动漫"),
        VideoCategory("doc", "纪录片")
    )

    private val mockVideos: List<Video> = listOf(
        createMockVideo(
            id = "mock:101",
            title = "深海回响",
            year = "2026",
            area = "中国大陆",
            rating = "9.1",
            category = "电影",
            director = "林深",
            actor = "周砚 / 沈知遥 / 顾远",
            remarks = "4K 蓝光",
            sourceCount = 5,
            episodeCount = 1,
            synopsis = "一艘深潜科考艇在马里亚纳海沟底部捕获到来自半世纪前的声呐电波。随着潜航员逐步逼近海底光斑，时间与记忆在深海高压下发生折射，一段尘封的航行日志被迫重启。"
        ),
        createMockVideo(
            id = "mock:102",
            title = "星尘档案馆",
            year = "2026",
            area = "日本 / 中国",
            rating = "9.3",
            category = "剧集",
            director = "松井岚",
            actor = "陈星河 / 白露 / 陆明",
            remarks = "更新至18集",
            sourceCount = 6,
            episodeCount = 18,
            synopsis = "在近未来轨道空间站，一群专职修复遗失影像的档案员意外发掘出一份标注为“零号底片”的全息录像。每一集围绕一段被抹去的文明记忆展开，层层揭开星际迁徙背后的真相。"
        ),
        createMockVideo(
            id = "mock:103",
            title = "暮色航线",
            year = "2025",
            area = "中国香港",
            rating = "8.7",
            category = "电影",
            director = "许昭",
            actor = "梁澄 / 苏晚 / 郑南",
            remarks = "HDR 1080P",
            sourceCount = 4,
            episodeCount = 1,
            synopsis = "台风过境前的最后一班跨海夜渡轮，六位互不相识的乘客因一份遗失的胶片提单被困甲板，在长达七小时的停航夜里各自交织出真假难辨的往事。"
        ),
        createMockVideo(
            id = "mock:104",
            title = "霓虹潮汐",
            year = "2026",
            area = "日本",
            rating = "9.0",
            category = "动漫",
            director = "高桥悠",
            actor = "配音：早见沙织 / 内山昂辉",
            remarks = "全12集",
            sourceCount = 5,
            episodeCount = 12,
            synopsis = "涨潮时会浮现倒影都市的滨海小镇，少年与能听见玻璃共振的少女搭档，在每次退潮前的三十分钟里回收散落在潮汐中的声音碎片。"
        ),
        createMockVideo(
            id = "mock:105",
            title = "极昼来信",
            year = "2024",
            area = "挪威 / 法国",
            rating = "8.6",
            category = "电影",
            director = "安娜·索尔",
            actor = "伊芙·林德 / 卢卡斯·博格",
            remarks = "蓝光中字",
            sourceCount = 3,
            episodeCount = 1,
            synopsis = "北极圈气象站迎来连续三个月的极昼，一位等待返航破冰船的年轻观测员在旧铁皮邮筒中翻出三十年前寄往斯瓦尔巴群岛的十二封手写信。"
        ),
        createMockVideo(
            id = "mock:106",
            title = "玻璃海湾",
            year = "2025",
            area = "中国台湾",
            rating = "8.9",
            category = "剧集",
            director = "吴青岚",
            actor = "张海宁 / 许晴空",
            remarks = "全24集",
            sourceCount = 4,
            episodeCount = 24,
            synopsis = "靠海而建的老放映厅濒临拆迁，三代放映员与返乡青年决定用整个夏天的露天放映，为整座渔港留存最后一部城市声音纪录片。"
        ),
        createMockVideo(
            id = "mock:107",
            title = "夜航船长",
            year = "2025",
            area = "英国",
            rating = "8.8",
            category = "剧集",
            director = "大卫·格雷",
            actor = "汤姆·沃克 / 艾米丽·肖",
            remarks = "全8集",
            sourceCount = 5,
            episodeCount = 8,
            synopsis = "北海气象骤变之夜，一艘货运补给船在失联海域接收到神秘灯塔信号，船长必须在燃料耗尽前解开自动化导航系统被篡改的真正意图。"
        ),
        createMockVideo(
            id = "mock:108",
            title = "声浪实验室",
            year = "2026",
            area = "中国大陆",
            rating = "8.5",
            category = "综艺",
            director = "陈然",
            actor = "独立音乐人 / 电子制作团队",
            remarks = "第10期",
            sourceCount = 3,
            episodeCount = 10,
            synopsis = "每期邀请不同领域的声音设计师与乐队在海边玻璃录音棚内限时 48 小时采集自然声景并完成现场沉浸式演出。"
        ),
        createMockVideo(
            id = "mock:109",
            title = "零度地平线",
            year = "2026",
            area = "英国 / 美国",
            rating = "9.2",
            category = "纪录片",
            director = "克莱尔·休斯",
            actor = "旁白：李立宏",
            remarks = "全6集 4K",
            sourceCount = 2,
            episodeCount = 6,
            synopsis = "历时三年跟拍全球六座高纬度天文与冰川科考站，以超高清摄影记录极光、冰架崩解与人类观测宇宙边缘的静谧瞬间。"
        ),
        createMockVideo(
            id = "mock:110",
            title = "琥珀纪元",
            year = "2024",
            area = "日本",
            rating = "8.7",
            category = "动漫",
            director = "佐藤诚",
            actor = "配音：花泽香菜 / 梶裕贵",
            remarks = "全16集",
            sourceCount = 4,
            episodeCount = 16,
            synopsis = "被金色树脂封存的远古森林遗迹中，炼金制图师与机械人偶踏上寻找“永不褪色之光”的飞艇航程。"
        ),
        createMockVideo(
            id = "mock:111",
            title = "潮汐天文台",
            year = "2026",
            area = "中国大陆",
            rating = "9.0",
            category = "电影",
            director = "周启明",
            actor = "陈泽 / 林微",
            remarks = "IMAX 1080P",
            sourceCount = 6,
            episodeCount = 1,
            synopsis = "偏远海岛上的老式射电望远镜即将退役，在最后一次例行巡天扫描中，两位年轻天文学家捕获到节奏与海浪潮汐完全同步的深空脉冲信号。"
        ),
        createMockVideo(
            id = "mock:112",
            title = "风起群岛",
            year = "2025",
            area = "韩国",
            rating = "8.6",
            category = "剧集",
            director = "朴敏俊",
            actor = "金宥真 / 李道贤",
            remarks = "全12集",
            sourceCount = 3,
            episodeCount = 12,
            synopsis = "跨岛风电工程师在南海岸群岛调查异常停机事故时，与岛上气象画师共同揭开十年前一场失踪风暴的隐藏线索。"
        )
    )

    override fun observeHomeVideos(categoryName: String?): Flow<PagingData<Video>> {
        val filtered = if (categoryName.isNullOrBlank() || categoryName == "推荐") {
            mockVideos
        } else {
            mockVideos.filter { it.category == categoryName }
        }
        return Pager(
            config = PagingConfig(pageSize = 20, enablePlaceholders = false),
            pagingSourceFactory = { StaticListPagingSource(filtered) }
        ).flow
    }

    override suspend fun getHomeCategories(): Result<List<VideoCategory>> =
        Result.success(defaultCategories)

    override fun searchAggregated(query: String): Flow<AggregatedSearchUpdate> = flow {
        val normQuery = TitleNormalizer.normalize(query)
        emit(
            AggregatedSearchUpdate(
                query = query,
                results = emptyList(),
                totalSources = 4,
                completedSources = 1,
                failedSources = 0,
                isFinished = false
            )
        )
        delay(220)
        val matched = mockVideos.filter {
            normQuery.isEmpty() ||
                it.normalizedTitle.contains(normQuery) ||
                it.category.contains(query, ignoreCase = true) ||
                it.actor.contains(query, ignoreCase = true)
        }
        emit(
            AggregatedSearchUpdate(
                query = query,
                results = matched,
                totalSources = 4,
                completedSources = 4,
                failedSources = 0,
                isFinished = true
            )
        )
    }

    override suspend fun getVideoDetail(
        sourceId: String,
        vodId: String,
        seedVideo: Video?
    ): Result<Video> {
        val found = mockVideos.firstOrNull { it.vodId == vodId || it.id == "$sourceId:$vodId" }
            ?: seedVideo
            ?: mockVideos.first()
        return Result.success(found)
    }

    override suspend fun clearCaches() = Unit

    private fun createMockVideo(
        id: String,
        title: String,
        year: String,
        area: String,
        rating: String,
        category: String,
        director: String,
        actor: String,
        remarks: String,
        sourceCount: Int,
        episodeCount: Int,
        synopsis: String
    ): Video {
        val vodId = id.substringAfter(":")
        val routes = listOf(
            PlayRoute(
                id = "${id}_r0",
                sourceId = "mock_src_1",
                sourceName = "演示片源 A",
                routeName = "极速 HLS 线路",
                episodes = (1..episodeCount).map { ep ->
                    Episode(
                        index = ep - 1,
                        title = if (episodeCount == 1) "4K 正片" else "第${ep}集",
                        url = "",
                        routeName = "极速 HLS 线路",
                        sourceId = "mock_src_1"
                    )
                }
            ),
            PlayRoute(
                id = "${id}_r1",
                sourceId = "mock_src_2",
                sourceName = "演示片源 B",
                routeName = "高清备用线路",
                episodes = (1..episodeCount).map { ep ->
                    Episode(
                        index = ep - 1,
                        title = if (episodeCount == 1) "1080P 正片" else "第${ep}集",
                        url = "",
                        routeName = "高清备用线路",
                        sourceId = "mock_src_2"
                    )
                }
            )
        )
        return Video(
            id = id,
            sourceId = "mock_src_1",
            sourceName = "演示片源 A",
            vodId = vodId,
            title = title,
            normalizedTitle = TitleNormalizer.normalize(title),
            year = year,
            area = area,
            posterUrl = null,
            synopsis = synopsis,
            rating = rating,
            category = category,
            actor = actor,
            director = director,
            remarks = remarks,
            routes = routes,
            sourceCount = sourceCount,
            altSourceRefs = listOf(
                VideoSourceRef("mock_src_1", "演示片源 A", vodId),
                VideoSourceRef("mock_src_2", "演示片源 B", vodId)
            )
        )
    }

    private class StaticListPagingSource(
        private val items: List<Video>
    ) : PagingSource<Int, Video>() {
        override fun getRefreshKey(state: PagingState<Int, Video>): Int? = null
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Video> =
            LoadResult.Page(data = items, prevKey = null, nextKey = null)
    }
}

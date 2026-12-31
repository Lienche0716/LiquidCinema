package com.liquidcinema.data.remote

import com.liquidcinema.data.parser.MacCmsJsonParser
import com.liquidcinema.data.parser.MacCmsPageResult
import com.liquidcinema.data.parser.MacCmsXmlParser
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real MacCMS v10 (AppleCMS) protocol client supporting both JSON (type=1, 4) and XML (type=0).
 *
 * Protocol rules:
 * - List / Search: `{api}?ac=videolist&wd={kw}&pg={pg}&pagesize=20` with `ac=list` compatibility.
 * - Detail: `{api}?ac=detail&ids={vodId}`.
 * - Never forces HTTP -> HTTPS.
 * - Automatically retries once on transient I/O failure.
 */
@Singleton
class MacCmsRemoteDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val jsonParser: MacCmsJsonParser,
    private val xmlParser: MacCmsXmlParser
) {

    private val searchClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchList(
        source: SourceConfig,
        page: Int = 1,
        typeId: String? = null,
        pageSize: Int = 20
    ): MacCmsPageResult {
        val params = buildList {
            add("ac" to "videolist")
            add("pg" to page.toString())
            add("pagesize" to pageSize.toString())
            if (!typeId.isNullOrBlank()) add("t" to typeId)
        }
        val primary = executeAndParse(source, buildApiUrl(source.api, params), okHttpClient)
        if (primary.videos.isNotEmpty()) return primary

        // Compatibility fallback: some MacCMS endpoints only serve `ac=list`.
        val fallbackParams = buildList {
            add("ac" to "list")
            add("pg" to page.toString())
            add("pagesize" to pageSize.toString())
            if (!typeId.isNullOrBlank()) add("t" to typeId)
        }
        return executeAndParse(source, buildApiUrl(source.api, fallbackParams), okHttpClient)
    }

    suspend fun fetchCategories(source: SourceConfig): MacCmsPageResult {
        val url = buildApiUrl(source.api, listOf("ac" to "list", "pg" to "1", "pagesize" to "1"))
        return executeAndParse(source, url, okHttpClient)
    }

    suspend fun search(
        source: SourceConfig,
        keyword: String,
        page: Int = 1,
        pageSize: Int = 20
    ): MacCmsPageResult {
        val encoded = URLEncoder.encode(keyword.trim(), StandardCharsets.UTF_8.name())
        // Prefer ac=videolist so posters and routes arrive in one round trip; fall back to ac=list.
        val videoListUrl = buildApiUrl(
            source.api,
            listOf(
                "ac" to "videolist",
                "wd" to encoded,
                "pg" to page.toString(),
                "pagesize" to pageSize.toString()
            ),
            alreadyEncodedValues = setOf("wd")
        )
        val firstAttempt = executeAndParse(source, videoListUrl, searchClient)
        if (firstAttempt.videos.isNotEmpty()) {
            return firstAttempt
        }

        // Only fall back to ac=list if ac=videolist succeeded with empty videos.
        val listUrl = buildApiUrl(
            source.api,
            listOf(
                "ac" to "list",
                "wd" to encoded,
                "pg" to page.toString(),
                "pagesize" to pageSize.toString()
            ),
            alreadyEncodedValues = setOf("wd")
        )
        return executeAndParse(source, listUrl, searchClient)
    }

    suspend fun fetchDetail(
        source: SourceConfig,
        vodId: String
    ): MacCmsPageResult {
        val url = buildApiUrl(
            source.api,
            listOf("ac" to "detail", "ids" to vodId.trim())
        )
        return executeAndParse(source, url, okHttpClient)
    }

    private suspend fun executeAndParse(
        source: SourceConfig,
        url: String,
        client: OkHttpClient
    ): MacCmsPageResult {
        val rawBody = executeWithSingleRetry(url, client)
        return parsePayload(rawBody, source)
    }

    private fun parsePayload(rawBody: String, source: SourceConfig): MacCmsPageResult {
        val trimmed = rawBody.trimStart()
        return if (source.type == SourceType.XML || trimmed.startsWith("<")) {
            xmlParser.parse(rawBody, source)
        } else {
            jsonParser.parse(rawBody, source)
        }
    }

    private suspend fun executeWithSingleRetry(
        url: String,
        client: OkHttpClient
    ): String = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ConfigUrlFetcher.USER_AGENT)
                    .header("Accept", "application/json, application/xml, text/xml, */*")
                    .build()
                return@withContext awaitBody(req, client)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                if (attempt == 1) throw t
            }
        }
        throw lastError ?: IOException("Request failed: $url")
    }

    private suspend fun awaitBody(req: Request, client: OkHttpClient): String =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(req)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use { resp ->
                            if (!resp.isSuccessful) {
                                if (cont.isActive) {
                                    cont.resumeWithException(IOException("HTTP ${resp.code}"))
                                }
                                return
                            }
                            val body = resp.body.string()
                            if (cont.isActive) cont.resume(body)
                        }
                    } catch (t: Throwable) {
                        if (cont.isActive) cont.resumeWithException(t)
                    }
                }
            })
        }

    internal fun buildApiUrl(
        baseApi: String,
        params: List<Pair<String, String>>,
        alreadyEncodedValues: Set<String> = emptySet()
    ): String {
        val trimmed = baseApi.trim()
        val sep = if (trimmed.contains("?")) "&" else "?"
        val query = params.joinToString("&") { (k, v) ->
            val encodedVal = if (k in alreadyEncodedValues) {
                v
            } else {
                URLEncoder.encode(v, StandardCharsets.UTF_8.name())
            }
            "$k=$encodedVal"
        }
        return "$trimmed$sep$query"
    }
}

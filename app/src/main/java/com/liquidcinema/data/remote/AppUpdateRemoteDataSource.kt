package com.liquidcinema.data.remote

import com.liquidcinema.domain.model.AppUpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

/**
 * Queries the official GitHub Releases API for [GITHUB_OWNER]/[GITHUB_REPO] to detect newer
 * published releases without blocking app startup or throwing uncaught errors offline.
 */
@Singleton
class AppUpdateRemoteDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val updateClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLatestRelease(): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "LiquidCinema-Android")
                .build()
            val rawBody = awaitBody(req, updateClient)
            val dto = json.decodeFromString<GitHubReleaseDto>(rawBody)
            if (dto.tagName.isBlank()) {
                return@withContext Result.failure(IOException("GitHub Release 缺少版本号标签"))
            }

            // Prefer an APK asset containing "release" in its name; fall back to any .apk asset.
            val apkAssets = dto.assets.filter {
                it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            }
            val chosenApk = apkAssets.firstOrNull {
                it.name.contains("release", ignoreCase = true)
            } ?: apkAssets.firstOrNull()

            Result.success(
                AppUpdateInfo(
                    tagName = dto.tagName.trim(),
                    title = dto.name.ifBlank { dto.tagName }.trim(),
                    releaseNotes = dto.body.trim(),
                    htmlUrl = dto.htmlUrl.ifBlank { RELEASES_PAGE_URL },
                    apkDownloadUrl = chosenApk?.browserDownloadUrl,
                    apkFileName = chosenApk?.name,
                    apkSizeBytes = chosenApk?.size ?: 0L,
                    publishedAt = dto.publishedAt
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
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

    companion object {
        const val GITHUB_OWNER = "Lienche0716"
        const val GITHUB_REPO = "LiquidCinema"
        const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val RELEASES_PAGE_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    }
}

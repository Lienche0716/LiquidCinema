package com.liquidcinema.domain.model

/**
 * Metadata for an available GitHub Release discovered by the in-app update checker.
 */
data class AppUpdateInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String
)

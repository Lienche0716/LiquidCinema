package com.liquidcinema.ui.feature.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.BuildConfig
import com.liquidcinema.domain.util.AppVersionComparator
import com.liquidcinema.ui.components.glass.LiquidButton
import com.liquidcinema.ui.components.glass.LiquidDialogOverlay
import com.liquidcinema.ui.theme.LocalLiquidPalette
import java.util.Locale

/**
 * Liquid Glass modal dialog notifying users when a newer GitHub Release is available,
 * supporting direct streaming APK download with progress, browser fallback, or version ignore.
 */
@Composable
fun LiquidUpdateDialog(
    state: AppUpdateUiState,
    backdrop: Backdrop,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit,
    onIgnoreVersion: () -> Unit
) {
    val info = state.availableUpdate ?: return
    val palette = LocalLiquidPalette.current
    val currentNormalized = AppVersionComparator.normalize(BuildConfig.VERSION_NAME)

    LiquidDialogOverlay(
        backdrop = backdrop,
        onDismiss = onDismiss
    ) { dialogBackdrop ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(Capsule())
                    .background(palette.accentPrimary.copy(alpha = 0.2f))
                    .border(0.8.dp, palette.accentPrimary.copy(alpha = 0.7f), Capsule()),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "发现新版本",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = "v$currentNormalized  →  ${info.tagName}" +
                        if (info.apkSizeBytes > 0L) " · ${formatBytes(info.apkSizeBytes)}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentPrimary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Scrollable release notes panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = 200.dp)
                .clip(RoundedRectangle(16.dp))
                .background(palette.canvasBase.copy(alpha = 0.56f))
                .border(0.75.dp, palette.glassBorderSubtle, RoundedRectangle(16.dp))
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = info.releaseNotes.ifBlank { "包含体验优化与问题修复，欢迎更新体验最新版本。" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        // Live download progress bar
        if (state.isDownloading) {
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "正在下载安装包…",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    val pct = (state.downloadProgress * 100f).toInt().coerceIn(0, 100)
                    val detail = if (state.totalBytes > 0L) {
                        "${formatBytes(state.downloadedBytes)} / ${formatBytes(state.totalBytes)} ($pct%)"
                    } else {
                        formatBytes(state.downloadedBytes)
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(Capsule())
                        .background(palette.textPrimary.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(state.downloadProgress.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(Capsule())
                            .background(palette.accentPrimary)
                    )
                }
            }
        }

        // Permission hint after download on Android 8+ when unknown-sources install isn't enabled yet
        if (state.needsInstallPermission && state.downloadedFile != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedRectangle(14.dp))
                    .background(palette.statusWarning.copy(alpha = 0.16f))
                    .border(0.75.dp, palette.statusWarning.copy(alpha = 0.55f), RoundedRectangle(14.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "安装包已下载完成。请先在系统设置中开启「允许来自此来源的应用」，返回后点击立即安装。",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
            }
        }

        // Error feedback
        state.downloadError?.let { err ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.labelMedium,
                color = palette.statusError
            )
        }

        Spacer(Modifier.height(18.dp))

        // Action Buttons
        when {
            state.isDownloading -> {
                LiquidButton(
                    onClick = onCancelDownload,
                    backdrop = dialogBackdrop,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("取消下载", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                }
            }

            state.downloadedFile != null && state.needsInstallPermission -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidButton(
                        onClick = onOpenInstallPermission,
                        backdrop = dialogBackdrop,
                        tint = palette.accentPrimary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("去授权", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
                    }
                    LiquidButton(
                        onClick = onInstallApk,
                        backdrop = dialogBackdrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("立即安装", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            state.downloadedFile != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidButton(
                        onClick = onDismiss,
                        backdrop = dialogBackdrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("稍后安装", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    LiquidButton(
                        onClick = onInstallApk,
                        backdrop = dialogBackdrop,
                        tint = palette.accentPrimary,
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            tint = palette.accentOnColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("立即安装", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
                    }
                }
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidButton(
                        onClick = onOpenInBrowser,
                        backdrop = dialogBackdrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text("浏览器查看", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    LiquidButton(
                        onClick = onStartDownload,
                        backdrop = dialogBackdrop,
                        tint = palette.accentPrimary,
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = palette.accentOnColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (info.apkDownloadUrl != null) "立即下载" else "前往更新",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentOnColor
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "忽略此版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textTertiary,
                        modifier = Modifier
                            .clickable(onClick = onIgnoreVersion)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "暂不更新",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.2f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

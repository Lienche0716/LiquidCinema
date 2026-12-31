package com.liquidcinema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.ui.theme.LocalLiquidPalette

/**
 * Reusable readable dark-scrim state card for offline, empty-sources, single-source timeout,
 * and all-sources-unavailable conditions. Never crashes and always offers a clear action.
 */
@Composable
fun CinemaStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val palette = LocalLiquidPalette.current
    val resolvedAccent = accentColor ?: palette.accentPrimary
    val shape = RoundedRectangle(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.contentScrim)
            .border(0.85.dp, resolvedAccent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedAccent,
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        if (primaryActionLabel != null && onPrimaryAction != null) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(Capsule())
                        .background(resolvedAccent)
                        .clickable(onClick = onPrimaryAction)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentOnColor
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    Box(
                        modifier = Modifier
                            .clip(Capsule())
                            .background(palette.canvasElevated)
                            .border(0.8.dp, palette.glassBorderSubtle, Capsule())
                            .clickable(onClick = onSecondaryAction)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineStateCard(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLiquidPalette.current
    CinemaStateCard(
        icon = Icons.Rounded.CloudOff,
        title = "网络连接不可用",
        description = "当前设备已断网，已自动优先展示本地缓存内容。恢复网络后点击重试即可刷新片源。",
        accentColor = palette.statusError,
        primaryActionLabel = "重试加载",
        onPrimaryAction = onRetry,
        modifier = modifier
    )
}

@Composable
fun EmptySourcesStateCard(onImportSources: () -> Unit, modifier: Modifier = Modifier) {
    CinemaStateCard(
        icon = Icons.Rounded.MovieFilter,
        title = "还没有配置任何片源",
        description = "液态影院不内置任何影视站点。导入您的 TVBox JSON 配置链接或苹果 CMS 采集站接口，即可开启海报墙与多源聚合搜索。",
        primaryActionLabel = "去导入片源",
        onPrimaryAction = onImportSources,
        modifier = modifier
    )
}

@Composable
fun AllSourcesFailedCard(
    failedCount: Int,
    onRetry: () -> Unit,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    CinemaStateCard(
        icon = Icons.Rounded.WarningAmber,
        title = "全部片源暂时不可用（$failedCount 个源失败）",
        description = "已启用的采集站均返回超时或错误，系统已对连续故障域名标记异常。请检查网络或在片源管理中刷新/切换源。",
        accentColor = palette.statusWarning,
        primaryActionLabel = "重新尝试",
        onPrimaryAction = onRetry,
        secondaryActionLabel = "片源管理",
        onSecondaryAction = onManageSources,
        modifier = modifier
    )
}

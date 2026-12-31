package com.liquidcinema.ui.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.BuildConfig
import com.liquidcinema.domain.model.AppThemeMode
import com.liquidcinema.ui.components.DynamicCinemaBackground
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.feature.update.AppUpdateViewModel
import com.liquidcinema.ui.theme.LocalLiquidGlassPolicy
import com.liquidcinema.ui.theme.LocalLiquidPalette

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
    updateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val policy = LocalLiquidGlassPolicy.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

    var tmdbInput by remember(settings.tmdbApiKey) { mutableStateOf(settings.tmdbApiKey) }

    val backdrop = rememberLayerBackdrop {
        drawRect(palette.canvasBase)
        drawContent()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBase)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            DynamicCinemaBackground(posterUrl = null, titleSeed = "设置")

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 104.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (toast != null) {
                    item(key = "toast") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedRectangle(16.dp))
                                .background(palette.statusSuccess.copy(alpha = 0.16f))
                                .border(0.8.dp, palette.statusSuccess.copy(alpha = 0.55f), RoundedRectangle(16.dp))
                                .clickable { viewModel.clearToast() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(toast.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("知道了", style = MaterialTheme.typography.labelMedium, color = palette.statusSuccess)
                        }
                    }
                }

                // 1. Theme & Liquid Glass Accessibility
                item(key = "appearance") {
                    SettingsGroupCard("主题与液态玻璃无障碍") {
                        Text("界面主题", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(Capsule())
                                        .background(if (selected) palette.accentPrimary else palette.canvasElevated)
                                        .border(0.8.dp, palette.glassBorderSubtle, Capsule())
                                        .clickable { viewModel.setThemeMode(mode) }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${mode.displayName}主题",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.accentOnColor else palette.textPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("强制高对比不透明降级", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(
                                    text = "当前渲染档位：${policy.tierLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = settings.forceOpaqueFallback,
                                onCheckedChange = viewModel::setForceOpaqueFallback
                            )
                        }
                    }
                }

                // 2. Playback preferences
                item(key = "playback") {
                    SettingsGroupCard("播放器设置") {
                        Text("默认倍速", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                val selected = settings.defaultPlaybackSpeed == spd
                                Box(
                                    modifier = Modifier
                                        .clip(Capsule())
                                        .background(if (selected) palette.accentPrimary else palette.canvasElevated)
                                        .border(0.75.dp, palette.glassBorderSubtle, Capsule())
                                        .clickable { viewModel.setDefaultPlaybackSpeed(spd) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "${spd}x",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.accentOnColor else palette.textPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("卡顿/失败自动切换同片其他源", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text("切源时自动保留当前播放进度续播", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            }
                            Switch(
                                checked = settings.autoFailoverEnabled,
                                onCheckedChange = viewModel::setAutoFailover
                            )
                        }
                    }
                }

                // 3. Auto-refresh & Optional TMDB metadata enrichment
                item(key = "sources_tmdb") {
                    SettingsGroupCard("片源刷新与可选 TMDB 补全") {
                        Text("订阅配置定时刷新间隔", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 12, 24).forEach { hours ->
                                val selected = settings.autoRefreshHours == hours
                                Box(
                                    modifier = Modifier
                                        .clip(Capsule())
                                        .background(if (selected) palette.accentPrimary else palette.canvasElevated)
                                        .border(0.75.dp, palette.glassBorderSubtle, Capsule())
                                        .clickable { viewModel.setAutoRefreshHours(hours) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "每 ${hours}h",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.accentOnColor else palette.textPrimary
                                    )
                                }
                            }
                        }

                        Text("TMDB API Key（可选，留空不启用）", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        OutlinedTextField(
                            value = tmdbInput,
                            onValueChange = { tmdbInput = it },
                            placeholder = { Text("留空则不请求 TMDB，失败永不阻塞", color = palette.textTertiary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedBorderColor = palette.accentPrimary,
                                unfocusedBorderColor = palette.glassBorderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(Capsule())
                                    .background(palette.accentPrimary)
                                    .clickable { viewModel.setTmdbApiKey(tmdbInput) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("保存 Key", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(Capsule())
                                    .background(palette.canvasElevated)
                                    .border(0.75.dp, palette.glassBorderSubtle, Capsule())
                                    .clickable { viewModel.clearCaches() }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("清理本地缓存", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            }
                        }
                    }
                }

                // 4. About & GitHub Release Update Checker
                item(key = "about") {
                    SettingsGroupCard("关于与版本更新") {
                        Text(
                            text = "液态影院 / LiquidCinema v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        updateState.statusMessage?.let { statusMsg ->
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (updateState.availableUpdate != null) palette.accentPrimary else palette.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(Capsule())
                                    .background(palette.accentPrimary)
                                    .clickable(enabled = !updateState.isChecking) {
                                        if (updateState.availableUpdate != null) {
                                            updateViewModel.openUpdateDialogIfAvailable()
                                        } else {
                                            updateViewModel.checkManually()
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (updateState.isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accentOnColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = palette.accentOnColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        updateState.isChecking -> "检查中…"
                                        updateState.availableUpdate != null -> "立即更新 ${updateState.availableUpdate?.tagName}"
                                        else -> "检查新版本"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accentOnColor
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(Capsule())
                                    .background(palette.canvasElevated)
                                    .border(0.75.dp, palette.glassBorderSubtle, Capsule())
                                    .clickable { updateViewModel.openReleaseInBrowser(context) }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "GitHub Releases",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                        Text(
                            text = "启动时自动静默检查 GitHub 最新 Release，发现新版本时弹出液态玻璃更新提示，支持应用内直链下载安装或浏览器查看。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "本应用不内置、不硬编码任何第三方影视站点地址，所有片源均由用户自行导入；播放器仅解析直链（HLS m3u8 / MP4），不进行任何 DRM 破解。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "液态玻璃引擎：io.github.kyant0:backdrop:1.0.6 + shapes:1.2.0",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentPrimary
                        )
                    }
                }
            }
        }

        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 96.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .liquidGlassSurface(
                        backdrop = backdrop,
                        shape = Capsule(),
                        blurRadius = 8.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp
                    )
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = palette.textPrimary
                )
            }
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedRectangle(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.contentScrim)
            .border(0.8.dp, palette.glassBorderSubtle, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.accentPrimary
        )
        content()
    }
}

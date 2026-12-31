package com.liquidcinema.ui.feature.sources

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import com.liquidcinema.ui.components.glass.LiquidButton
import com.liquidcinema.ui.components.glass.LiquidChip
import com.liquidcinema.ui.components.glass.LiquidDialogOverlay
import com.liquidcinema.ui.components.glass.LiquidToggle
import com.liquidcinema.ui.components.glass.ProgressiveBlurEdge
import com.liquidcinema.ui.components.glass.ProgressiveEdgeBlur
import com.liquidcinema.ui.components.glass.liquidGlassSurface
import com.liquidcinema.ui.theme.LocalLiquidPalette

@Composable
fun SourcesScreen(
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit,
    viewModel: SourcesViewModel = hiltViewModel()
) {
    val palette = LocalLiquidPalette.current
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showConfigImportDialog by rememberSaveable { mutableStateOf(false) }
    var showSingleApiDialog by rememberSaveable { mutableStateOf(false) }

    val backdrop = rememberLayerBackdrop {
        drawRect(palette.canvasBase)
        drawContent()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBase)
    ) {
        // Scrollable background content layer sampled by top/modal Liquid Glass chrome
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            SourcesAmbientBackdrop()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 156.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.clipboardCandidate != null) {
                    item(key = "clipboard_banner") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedRectangle(20.dp))
                                .background(palette.accentPrimary.copy(alpha = 0.16f))
                                .border(0.9.dp, palette.accentPrimary.copy(alpha = 0.7f), RoundedRectangle(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "检测到剪贴板片源配置",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = uiState.clipboardCandidate.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(Capsule())
                                        .background(palette.accentPrimary)
                                        .clickable { viewModel.importFromClipboard() }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "解析导入",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.accentOnColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(Capsule())
                                        .background(palette.canvasElevated)
                                        .border(0.75.dp, palette.glassBorderSubtle, Capsule())
                                        .clickable { viewModel.dismissClipboardCandidate() }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "忽略",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.feedbackMessage != null || uiState.errorMessage != null) {
                    item(key = "status_msg") {
                        val isError = uiState.errorMessage != null
                        val tint = if (isError) palette.statusError else palette.statusSuccess
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedRectangle(16.dp))
                                .background(tint.copy(alpha = 0.14f))
                                .border(0.8.dp, tint.copy(alpha = 0.6f), RoundedRectangle(16.dp))
                                .clickable { viewModel.clearMessages() }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = uiState.errorMessage ?: uiState.feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "知道了",
                                style = MaterialTheme.typography.labelMedium,
                                color = tint
                            )
                        }
                    }
                }

                if (sources.isEmpty()) {
                    item(key = "empty_sources") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedRectangle(24.dp))
                                .background(palette.contentScrim)
                                .border(0.8.dp, palette.glassBorderSubtle, RoundedRectangle(24.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddLink,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "尚未导入任何片源",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "液态影院不内置任何站点地址。您可通过上方粘贴 TVBox JSON 配置链接、添加单条苹果 CMS 接口或扫描二维码导入自己的片源。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                } else {
                    item(key = "source_summary_header") {
                        val enabledCount = sources.count { it.enabled }
                        val brokenCount = sources.count { it.isUnavailable }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "已管理 ${sources.size} 个片源 · 启用 $enabledCount",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            if (brokenCount > 0) {
                                Text(
                                    text = "$brokenCount 个异常",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.statusWarning
                                )
                            }
                        }
                    }

                    itemsIndexed(sources, key = { _, item -> item.id }) { index, source ->
                        SourceManageCard(
                            source = source,
                            index = index,
                            totalCount = sources.size,
                            onToggleEnabled = { viewModel.toggleSourceEnabled(source, it) },
                            onMoveUp = { viewModel.moveSource(index, index - 1) },
                            onMoveDown = { viewModel.moveSource(index, index + 1) },
                            onResetHealth = { viewModel.resetSourceHealth(source.id) },
                            onDelete = { viewModel.deleteSource(source.id) }
                        )
                    }
                }
            }
        }

        // Top progressive blur + floating Liquid Glass header and 3 import entry pills
        ProgressiveEdgeBlur(
            backdrop = backdrop,
            edge = ProgressiveBlurEdge.TOP,
            height = 160.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                        text = "片源管理",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                }

                LiquidButton(
                    onClick = { viewModel.refreshAllSubscriptions() },
                    backdrop = backdrop,
                    enabled = !uiState.isRefreshing,
                    minHeight = 40.dp
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.accentPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新订阅",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "刷新订阅",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }

            // Three import entry pills: Paste TVBox URL/JSON, Add Single API, QR Scan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidButton(
                    onClick = { showConfigImportDialog = true },
                    backdrop = backdrop,
                    tint = palette.accentPrimary,
                    minHeight = 42.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = palette.accentOnColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "粘贴配置",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentOnColor
                    )
                }
                LiquidButton(
                    onClick = { showSingleApiDialog = true },
                    backdrop = backdrop,
                    minHeight = 42.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLink,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "添加单站",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
                LiquidButton(
                    onClick = onOpenQrScanner,
                    backdrop = backdrop,
                    minHeight = 42.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "扫码导入",
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Loading indicator overlay while fetching remote config
        if (uiState.isImporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvasBase.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .liquidGlassSurface(backdrop = backdrop, shape = Capsule())
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.accentPrimary
                    )
                    Text(
                        text = "正在拉取并解析片源配置…",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }
            }
        }

        // Dialog 1: Paste TVBox config URL or raw JSON
        if (showConfigImportDialog) {
            PasteConfigDialog(
                backdrop = backdrop,
                onDismiss = { showConfigImportDialog = false },
                onSubmit = { input ->
                    showConfigImportDialog = false
                    viewModel.previewConfigInput(input)
                }
            )
        }

        // Dialog 2: Add Single MacCMS API
        if (showSingleApiDialog) {
            AddSingleApiDialog(
                backdrop = backdrop,
                onDismiss = { showSingleApiDialog = false },
                onSubmit = { url, name, type ->
                    showSingleApiDialog = false
                    viewModel.previewSingleApi(url, name, type)
                }
            )
        }

        // Dialog 3: Import Preview with checkboxes and stats
        uiState.preview?.let { preview ->
            ImportPreviewDialog(
                backdrop = backdrop,
                preview = preview,
                onToggleItem = viewModel::togglePreviewSelection,
                onSelectAll = viewModel::selectAllPreview,
                onDismiss = viewModel::dismissPreview,
                onConfirm = viewModel::confirmPreviewImport
            )
        }
    }
}

@Composable
private fun SourceManageCard(
    source: SourceConfig,
    index: Int,
    totalCount: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onResetHealth: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedRectangle(20.dp)
    val borderColor = if (source.isUnavailable) {
        palette.statusWarning.copy(alpha = 0.65f)
    } else {
        palette.glassBorderSubtle
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.contentScrim)
            .border(0.8.dp, borderColor, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "#${index + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary
                    )
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${source.type.label} · ${source.api}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Use an empty/fallback-safe toggle inside the scrollable content layer (no backdrop cycle!)
            androidx.compose.material3.Switch(
                checked = source.enabled,
                onCheckedChange = onToggleEnabled
            )
        }

        if (source.isUnavailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedRectangle(12.dp))
                    .background(palette.statusWarning.copy(alpha = 0.14f))
                    .clickable(onClick = onResetHealth)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.statusWarning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "连续失败 ${source.consecutiveFailures} 次（标记不可用，点此重置）",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.statusWarning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (source.searchable) "参与聚合搜索" else "仅浏览不参与搜索",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textTertiary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "上移优先级",
                        tint = if (index > 0) palette.textSecondary else palette.textTertiary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "下移优先级",
                        tint = if (index < totalCount - 1) palette.textSecondary else palette.textTertiary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除片源",
                        tint = palette.statusError,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PasteConfigDialog(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val palette = LocalLiquidPalette.current
    var text by rememberSaveable { mutableStateOf("") }

    LiquidDialogOverlay(backdrop = backdrop, onDismiss = onDismiss) { dialogBackdrop ->
        Text(
            text = "导入 TVBox 配置或 JSON",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "粘贴配置 URL（支持定时刷新）、直接粘贴 TVBox JSON 文本，或苹果 CMS 接口链接。",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("https://... 或 {\"sites\":[...]}", color = palette.textTertiary) },
            minLines = 3,
            maxLines = 6,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = palette.accentPrimary,
                unfocusedBorderColor = palette.glassBorderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidButton(
                onClick = onDismiss,
                backdrop = dialogBackdrop,
                modifier = Modifier.weight(1f)
            ) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
            LiquidButton(
                onClick = { onSubmit(text) },
                backdrop = dialogBackdrop,
                enabled = text.isNotBlank(),
                tint = palette.accentPrimary,
                modifier = Modifier.weight(1f)
            ) {
                Text("解析预览", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
            }
        }
    }
}

@Composable
private fun AddSingleApiDialog(
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSubmit: (url: String, name: String, type: SourceType?) -> Unit
) {
    val palette = LocalLiquidPalette.current
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(SourceType.JSON) }

    LiquidDialogOverlay(backdrop = backdrop, onDismiss = onDismiss) { dialogBackdrop ->
        Text(
            text = "添加单条采集站 API",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("站点名称（可选）") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = palette.accentPrimary,
                unfocusedBorderColor = palette.glassBorderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("采集站接口 URL") },
            placeholder = { Text("http(s)://.../api.php/provide/vod/") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedBorderColor = palette.accentPrimary,
                unfocusedBorderColor = palette.glassBorderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceType.entries.forEach { t ->
                LiquidChip(
                    label = t.label,
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    backdrop = dialogBackdrop
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidButton(
                onClick = onDismiss,
                backdrop = dialogBackdrop,
                modifier = Modifier.weight(1f)
            ) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
            LiquidButton(
                onClick = { onSubmit(url, name, selectedType) },
                backdrop = dialogBackdrop,
                enabled = url.isNotBlank(),
                tint = palette.accentPrimary,
                modifier = Modifier.weight(1f)
            ) {
                Text("添加", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
            }
        }
    }
}

@Composable
private fun ImportPreviewDialog(
    backdrop: Backdrop,
    preview: ImportPreviewState,
    onToggleItem: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val stats = preview.parsed.stats
    val allSelected = preview.selectedIds.size == preview.parsed.sources.size && preview.parsed.sources.isNotEmpty()

    LiquidDialogOverlay(backdrop = backdrop, onDismiss = onDismiss) { dialogBackdrop ->
        Text(
            text = "导入预览（已选 ${preview.selectedIds.size}/${preview.parsed.sources.size}）",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "原始 ${stats.totalRaw} 条 · 重复跳过 ${stats.skippedDuplicate} · 禁用 ${stats.skippedDisabled} · 不支持 ${stats.skippedUnsupported} · 无效 ${stats.skippedInvalid}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = if (allSelected) "取消全选" else "全选全部",
                style = MaterialTheme.typography.labelLarge,
                color = palette.accentPrimary,
                modifier = Modifier.clickable { onSelectAll(!allSelected) }
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(preview.parsed.sources, key = { _, s -> s.id }) { _, src ->
                val checked = src.id in preview.selectedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedRectangle(14.dp))
                        .background(palette.canvasElevated.copy(alpha = 0.72f))
                        .clickable { onToggleItem(src.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (checked) palette.accentPrimary else palette.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = src.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${src.type.label} · ${src.api}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidButton(
                onClick = onDismiss,
                backdrop = dialogBackdrop,
                modifier = Modifier.weight(1f)
            ) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
            LiquidButton(
                onClick = onConfirm,
                backdrop = dialogBackdrop,
                enabled = preview.selectedIds.isNotEmpty(),
                tint = palette.accentPrimary,
                modifier = Modifier.weight(1f)
            ) {
                Text("确认导入", style = MaterialTheme.typography.labelLarge, color = palette.accentOnColor)
            }
        }
    }
}

@Composable
private fun SourcesAmbientBackdrop() {
    val palette = LocalLiquidPalette.current
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(palette.canvasBase)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.ambientGlowTop.copy(alpha = 0.7f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.15f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.18f, size.height * 0.15f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.accentPrimary.copy(alpha = 0.2f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.72f),
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = Offset(size.width * 0.85f, size.height * 0.72f)
        )
    }
}

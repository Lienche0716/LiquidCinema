package com.liquidcinema.ui.feature.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.data.parser.TvBoxConfigParser
import com.liquidcinema.domain.model.ImportStats
import com.liquidcinema.domain.model.ParsedConfigResult
import com.liquidcinema.domain.model.SourceConfig
import com.liquidcinema.domain.model.SourceType
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.repository.SourceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.MessageDigest
import javax.inject.Inject

data class ImportPreviewState(
    val parsed: ParsedConfigResult,
    val selectedIds: Set<String>
)

data class SourcesUiState(
    val isImporting: Boolean = false,
    val isRefreshing: Boolean = false,
    val preview: ImportPreviewState? = null,
    val clipboardCandidate: String? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class SourcesViewModel @Inject constructor(
    private val sourceRepository: SourceRepository,
    private val settingsRepository: SettingsRepository,
    private val configParser: TvBoxConfigParser
) : ViewModel() {

    val sources: StateFlow<List<SourceConfig>> = sourceRepository.observeAllSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(SourcesUiState())
    val uiState: StateFlow<SourcesUiState> = _uiState.asStateFlow()

    fun checkClipboardText(rawText: String?) {
        val candidate = configParser.detectClipboardConfigCandidate(rawText) ?: return
        viewModelScope.launch {
            val hash = sha256Short(candidate)
            val dismissed = settingsRepository.getCurrent().dismissedClipboardHash
            if (hash != dismissed) {
                _uiState.update { it.copy(clipboardCandidate = candidate) }
            }
        }
    }

    fun dismissClipboardCandidate() {
        val candidate = _uiState.value.clipboardCandidate ?: return
        _uiState.update { it.copy(clipboardCandidate = null) }
        viewModelScope.launch {
            settingsRepository.setDismissedClipboardHash(sha256Short(candidate))
        }
    }

    fun importFromClipboard() {
        val candidate = _uiState.value.clipboardCandidate ?: return
        dismissClipboardCandidate()
        previewConfigInput(candidate)
    }

    fun previewConfigInput(input: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null, feedbackMessage = null) }
            val result = sourceRepository.previewImportFromInput(input)
            result.fold(
                onSuccess = { parsed ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            preview = ImportPreviewState(
                                parsed = parsed,
                                selectedIds = parsed.sources.map { src -> src.id }.toSet()
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            errorMessage = err.message ?: "配置解析失败，请检查链接或网络状态"
                        )
                    }
                }
            )
        }
    }

    fun previewSingleApi(url: String, name: String, type: SourceType?) {
        val parsed = sourceRepository.previewSingleApi(url, name.ifBlank { null }, type)
        if (parsed.sources.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请输入有效的 HTTP/HTTPS 采集站接口地址") }
            return
        }
        _uiState.update {
            it.copy(
                errorMessage = null,
                preview = ImportPreviewState(
                    parsed = parsed,
                    selectedIds = parsed.sources.map { s -> s.id }.toSet()
                )
            )
        }
    }

    fun togglePreviewSelection(sourceId: String) {
        _uiState.update { state ->
            val current = state.preview ?: return@update state
            val updated = if (sourceId in current.selectedIds) {
                current.selectedIds - sourceId
            } else {
                current.selectedIds + sourceId
            }
            state.copy(preview = current.copy(selectedIds = updated))
        }
    }

    fun selectAllPreview(selectAll: Boolean) {
        _uiState.update { state ->
            val current = state.preview ?: return@update state
            val updated = if (selectAll) current.parsed.sources.map { it.id }.toSet() else emptySet()
            state.copy(preview = current.copy(selectedIds = updated))
        }
    }

    fun dismissPreview() {
        _uiState.update { it.copy(preview = null) }
    }

    fun confirmPreviewImport() {
        val preview = _uiState.value.preview ?: return
        val chosen = preview.parsed.sources.filter { it.id in preview.selectedIds }
        val stats = preview.parsed.stats
        viewModelScope.launch {
            val savedCount = sourceRepository.commitImportedSources(chosen)
            val summary = buildImportSummaryText(savedCount, stats)
            _uiState.update {
                it.copy(
                    preview = null,
                    feedbackMessage = summary
                )
            }
        }
    }

    fun toggleSourceEnabled(source: SourceConfig, enabled: Boolean) {
        viewModelScope.launch {
            sourceRepository.setSourceEnabled(source.id, enabled)
        }
    }

    fun moveSource(fromIndex: Int, toIndex: Int) {
        val list = sources.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        viewModelScope.launch {
            sourceRepository.reorderSources(list.map { it.id })
        }
    }

    fun deleteSource(sourceId: String) {
        viewModelScope.launch {
            sourceRepository.deleteSource(sourceId)
            _uiState.update { it.copy(feedbackMessage = "已删除片源") }
        }
    }

    fun resetSourceHealth(sourceId: String) {
        viewModelScope.launch {
            sourceRepository.markSourceSuccess(sourceId)
            _uiState.update { it.copy(feedbackMessage = "已重置片源健康状态") }
        }
    }

    fun refreshAllSubscriptions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            runCatching { sourceRepository.refreshSubscriptions() }
                .onSuccess { stats ->
                    val msg = if (stats.totalRaw == 0) {
                        "当前没有可刷新的远程订阅配置"
                    } else {
                        "订阅刷新完成：同步 ${stats.parsedCount} 条（保留原有启停与排序）"
                    }
                    _uiState.update { it.copy(isRefreshing = false, feedbackMessage = msg) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = "刷新失败：${err.message ?: "请检查网络"}"
                        )
                    }
                }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    private fun buildImportSummaryText(saved: Int, stats: ImportStats): String {
        val skipped = stats.skippedDisabled + stats.skippedDuplicate +
            stats.skippedUnsupported + stats.skippedInvalid
        return if (skipped > 0) {
            "已导入 $saved 个片源（跳过 $skipped 项：重复 ${stats.skippedDuplicate} / 禁用 ${stats.skippedDisabled} / 不支持 ${stats.skippedUnsupported} / 无效 ${stats.skippedInvalid}）"
        } else {
            "成功导入 $saved 个片源"
        }
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}

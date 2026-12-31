package com.liquidcinema.ui.feature.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidcinema.BuildConfig
import com.liquidcinema.data.remote.AppUpdateRemoteDataSource
import com.liquidcinema.data.update.AppUpdateManager
import com.liquidcinema.domain.model.AppUpdateInfo
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.domain.util.AppVersionComparator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val statusMessage: String? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val downloadError: String? = null
)

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val remoteDataSource: AppUpdateRemoteDataSource,
    private val updateManager: AppUpdateManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var hasAutoChecked = false
    private var downloadJob: Job? = null

    fun checkOnStartup() {
        if (hasAutoChecked) return
        hasAutoChecked = true
        viewModelScope.launch {
            // Defer silently after first frame so cold start stays under 2 seconds.
            delay(2_200L)
            checkForUpdateInternal(manual = false)
        }
    }

    fun checkManually() {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            checkForUpdateInternal(manual = true)
        }
    }

    private suspend fun checkForUpdateInternal(manual: Boolean) {
        _uiState.update {
            it.copy(
                isChecking = true,
                statusMessage = if (manual) "正在检查 GitHub 最新版本…" else it.statusMessage
            )
        }

        val result = remoteDataSource.fetchLatestRelease()
        result.onSuccess { latest ->
            val current = BuildConfig.VERSION_NAME
            val hasUpdate = AppVersionComparator.isNewer(latest.tagName, current)
            if (hasUpdate) {
                val ignored = settingsRepository.getCurrent().ignoredUpdateTag
                val shouldPop = manual || !ignored.equals(latest.tagName, ignoreCase = true)
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        availableUpdate = latest,
                        showDialog = shouldPop,
                        statusMessage = "发现新版本 ${latest.tagName}（当前 v${AppVersionComparator.normalize(current)}）",
                        downloadError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        availableUpdate = null,
                        showDialog = false,
                        statusMessage = if (manual) {
                            "当前已是最新版本（v${AppVersionComparator.normalize(current)}）"
                        } else {
                            it.statusMessage
                        }
                    )
                }
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isChecking = false,
                    statusMessage = if (manual) {
                        "检查更新失败：${err.message ?: "请检查网络连接"}"
                    } else {
                        it.statusMessage
                    }
                )
            }
        }
    }

    fun openUpdateDialogIfAvailable() {
        if (_uiState.value.availableUpdate != null) {
            _uiState.update { it.copy(showDialog = true) }
        } else {
            checkManually()
        }
    }

    fun startDownload(context: Context) {
        val info = _uiState.value.availableUpdate ?: return
        val downloadUrl = info.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            updateManager.openUrlInBrowser(context, info.htmlUrl)
            return
        }
        if (_uiState.value.isDownloading) return

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = info.apkSizeBytes,
                    downloadedFile = null,
                    downloadError = null,
                    needsInstallPermission = false
                )
            }

            val fileName = info.apkFileName ?: "LiquidCinema-${info.tagName}.apk"
            val result = updateManager.downloadApk(
                url = downloadUrl,
                fileName = fileName,
                expectedSizeBytes = info.apkSizeBytes
            ) { downloaded, total ->
                val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _uiState.update {
                    it.copy(
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        downloadProgress = frac
                    )
                }
            }

            result.onSuccess { file ->
                val canInstall = updateManager.canInstallPackages()
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        downloadedFile = file,
                        needsInstallPermission = !canInstall,
                        downloadError = null
                    )
                }
                if (canInstall) {
                    launchInstall(context, file)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadError = err.message ?: "下载失败，可尝试使用浏览器直接下载"
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                isDownloading = false,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                downloadError = null
            )
        }
    }

    fun installDownloadedApk(context: Context) {
        val file = _uiState.value.downloadedFile ?: return
        if (!file.exists()) {
            _uiState.update { it.copy(downloadedFile = null, downloadError = "安装包缓存已失效，请重新下载") }
            return
        }
        if (!updateManager.canInstallPackages()) {
            _uiState.update { it.copy(needsInstallPermission = true) }
            updateManager.openInstallPermissionSettings(context)
            return
        }
        _uiState.update { it.copy(needsInstallPermission = false) }
        launchInstall(context, file)
    }

    fun openInstallPermissionSettings(context: Context) {
        updateManager.openInstallPermissionSettings(context)
    }

    fun openReleaseInBrowser(context: Context) {
        val url = _uiState.value.availableUpdate?.htmlUrl ?: AppUpdateRemoteDataSource.RELEASES_PAGE_URL
        updateManager.openUrlInBrowser(context, url)
    }

    fun dismissDialog() {
        if (!_uiState.value.isDownloading) {
            _uiState.update { it.copy(showDialog = false) }
        }
    }

    fun ignoreThisVersion() {
        val tag = _uiState.value.availableUpdate?.tagName ?: return
        cancelDownload()
        viewModelScope.launch {
            settingsRepository.setIgnoredUpdateTag(tag)
            _uiState.update { it.copy(showDialog = false) }
        }
    }

    private fun launchInstall(context: Context, file: File) {
        updateManager.launchApkInstaller(context, file).onFailure { err ->
            _uiState.update {
                it.copy(downloadError = "无法拉起系统安装器：${err.message ?: "请通过浏览器下载安装"}")
            }
        }
    }
}

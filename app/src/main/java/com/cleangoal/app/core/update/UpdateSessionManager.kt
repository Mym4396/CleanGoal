package com.cleangoal.app.core.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateDialogState {
    data object UpToDate : UpdateDialogState

    data class NewVersion(val release: ReleaseInfo) : UpdateDialogState

    data class Downloading(
        val release: ReleaseInfo,
        val progress: ApkDownloadProgress,
    ) : UpdateDialogState

    data class Downloaded(
        val release: ReleaseInfo,
        val apk: DownloadedApk,
    ) : UpdateDialogState

    data class DownloadFailure(
        val release: ReleaseInfo,
        val message: String,
    ) : UpdateDialogState

    data object CheckFailure : UpdateDialogState
}

data class UpdateSessionUiState(
    val isChecking: Boolean = false,
    val dialog: UpdateDialogState? = null,
)

/**
 * Holds check-update and in-app download state independently of any Activity or Composable
 * lifetime. Survives screen rotation (Activity recreation) and navigating away from About,
 * so an in-flight download is never silently cancelled by leaving the page. One shared instance
 * lives on `CleanGoalApp` with a shared OkHttpClient.
 */
class UpdateSessionManager(
    private val updateChecker: UpdateChecker,
    private val downloader: ApkDownloader,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

    private val _uiState = MutableStateFlow(UpdateSessionUiState())
    val uiState: StateFlow<UpdateSessionUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    fun startCheck(currentVersion: String) {
        if (_uiState.value.isChecking) return
        checkJob?.cancel()
        checkJob = scope.launch {
            _uiState.update { it.copy(isChecking = true) }
            val outcome = try {
                updateChecker.check(currentVersion).fold(
                    onSuccess = { result ->
                        when (result) {
                            is UpdateCheckResult.UpToDate -> UpdateDialogState.UpToDate
                            is UpdateCheckResult.UpdateAvailable -> UpdateDialogState.NewVersion(result.release)
                        }
                    },
                    onFailure = { UpdateDialogState.CheckFailure },
                )
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isChecking = false) }
                throw ce
            } catch (_: Throwable) {
                UpdateDialogState.CheckFailure
            }
            _uiState.update { it.copy(isChecking = false, dialog = outcome) }
        }
    }

    fun startDownload(release: ReleaseInfo) {
        val apkUrl = release.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: return
        downloadJob?.cancel()
        _uiState.update {
            it.copy(
                dialog = UpdateDialogState.Downloading(
                    release = release,
                    progress = ApkDownloadProgress(0L, release.apkSizeBytes),
                ),
            )
        }
        downloadJob = scope.launch {
            val result = downloader.downloadApk(
                apkUrl = apkUrl,
                expectedFileName = release.apkFileName,
                sha256SumsUrl = release.sha256SumsUrl,
                onProgress = { progress ->
                    _uiState.update { state ->
                        val current = state.dialog
                        if (current is UpdateDialogState.Downloading && current.release.tagName == release.tagName) {
                            state.copy(dialog = UpdateDialogState.Downloading(release, progress))
                        } else {
                            state
                        }
                    }
                },
            )
            result.fold(
                onSuccess = { apk ->
                    _uiState.update { state ->
                        val current = state.dialog
                        if (current is UpdateDialogState.Downloading && current.release.tagName == release.tagName) {
                            state.copy(dialog = UpdateDialogState.Downloaded(release, apk))
                        } else {
                            state
                        }
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update { state ->
                        val current = state.dialog
                        if (current is UpdateDialogState.Downloading && current.release.tagName == release.tagName) {
                            state.copy(
                                dialog = UpdateDialogState.DownloadFailure(
                                    release = release,
                                    message = error.message?.takeIf { m -> m.isNotBlank() } ?: "安装包下载失败，请稍后重试",
                                ),
                            )
                        } else {
                            state
                        }
                    }
                },
            )
        }
    }

    fun cancelDownload() {
        val current = _uiState.value.dialog as? UpdateDialogState.Downloading ?: return
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(dialog = UpdateDialogState.NewVersion(current.release)) }
    }

    fun retryDownload() {
        when (val current = _uiState.value.dialog) {
            is UpdateDialogState.NewVersion -> startDownload(current.release)
            is UpdateDialogState.DownloadFailure -> startDownload(current.release)
            else -> Unit
        }
    }

    fun dismissDialog() {
        val dialog = _uiState.value.dialog ?: return
        if (dialog is UpdateDialogState.Downloading) return // Downloads require explicit cancelDownload.
        checkJob?.cancel()
        checkJob = null
        _uiState.update { it.copy(dialog = null, isChecking = false) }
    }

    fun close() {
        checkJob?.cancel()
        downloadJob?.cancel()
        scope.cancel()
    }
}

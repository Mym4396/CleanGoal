package com.cleangoal.app.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.core.network.NetworkFactory
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private sealed interface UpdateDialogUiState {
    data object UpToDate : UpdateDialogUiState

    data class NewVersion(
        val release: ReleaseInfo,
        val currentVersionLabel: String,
    ) : UpdateDialogUiState

    data class Downloading(
        val release: ReleaseInfo,
        val progress: ApkDownloadProgress,
    ) : UpdateDialogUiState

    data class Downloaded(
        val release: ReleaseInfo,
        val apk: DownloadedApk,
    ) : UpdateDialogUiState

    data class DownloadFailure(
        val release: ReleaseInfo,
        val message: String,
    ) : UpdateDialogUiState

    data object Failure : UpdateDialogUiState
}

/**
 * Self-contained "检查更新" row shared by Mine and About pages.
 *
 * Checks release metadata and presents an AlertDialog with the outcome. When the release carries
 * an APK asset, the user can download it in-app (with progress and SHA-256 verification against
 * SHA256SUMS when published) and launch the system installer via FileProvider. External browser
 * opening of the release page remains available as a fallback.
 */
@Composable
fun UpdateCheckRow(
    modifier: Modifier = Modifier,
    updateChecker: UpdateChecker = remember { UpdateChecker() },
    currentVersion: String = BuildConfig.VERSION_NAME,
    icon: ImageVector = Icons.Rounded.Refresh,
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloader = remember(context) {
        ApkDownloader(
            client = NetworkFactory.createOkHttpClient(),
            destDir = File(context.filesDir, "updates"),
        )
    }

    var isChecking by remember { mutableStateOf(false) }
    var dialogState by remember { mutableStateOf<UpdateDialogUiState?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var waitingForInstallPermission by remember { mutableStateOf(false) }
    var permissionHint by remember { mutableStateOf(false) }
    var installLaunchError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }

    val startCheck: () -> Unit = {
        if (!isChecking) {
            isChecking = true
            scope.launch {
                try {
                    dialogState = updateChecker.check(currentVersion).fold(
                        onSuccess = { outcome ->
                            when (outcome) {
                                is UpdateCheckResult.UpToDate -> UpdateDialogUiState.UpToDate
                                is UpdateCheckResult.UpdateAvailable -> UpdateDialogUiState.NewVersion(
                                    release = outcome.release,
                                    currentVersionLabel = currentVersion,
                                )
                            }
                        },
                        onFailure = { UpdateDialogUiState.Failure },
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    dialogState = UpdateDialogUiState.Failure
                } finally {
                    isChecking = false
                }
            }
        }
    }

    val startDownload: (ReleaseInfo) -> Unit = { release ->
        val apkUrl = release.apkDownloadUrl
        if (!apkUrl.isNullOrBlank()) {
            downloadJob?.cancel()
            waitingForInstallPermission = false
            permissionHint = false
            installLaunchError = null
            dialogState = UpdateDialogUiState.Downloading(
                release = release,
                progress = ApkDownloadProgress(0L, release.apkSizeBytes),
            )
            downloadJob = scope.launch {
                val result = downloader.downloadApk(
                    apkUrl = apkUrl,
                    expectedFileName = release.apkFileName,
                    sha256SumsUrl = release.sha256SumsUrl,
                    onProgress = { progress ->
                        dialogState = UpdateDialogUiState.Downloading(release, progress)
                    },
                )
                dialogState = result.fold(
                    onSuccess = { apk -> UpdateDialogUiState.Downloaded(release, apk) },
                    onFailure = { error ->
                        UpdateDialogUiState.DownloadFailure(
                            release = release,
                            message = error.message?.takeIf { it.isNotBlank() } ?: "安装包下载失败，请稍后重试",
                        )
                    },
                )
            }
        }
    }

    val attemptInstall: (DownloadedApk) -> Unit = { apk ->
        installLaunchError = null
        if (!ApkInstaller.canInstallPackages(context)) {
            waitingForInstallPermission = true
            permissionHint = true
            ApkInstaller.openInstallPermissionSettings(context)
        } else {
            waitingForInstallPermission = false
            permissionHint = false
            ApkInstaller.launchInstaller(context, apk.file).onFailure { error ->
                installLaunchError = error.message ?: "无法打开系统安装器，请重试或用浏览器下载安装"
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isChecking, onClick = startCheck)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "检查更新",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isChecking) {
                    "当前版本 $currentVersion · 正在检查…"
                } else {
                    "当前版本 $currentVersion"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isChecking) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = colorScheme.primary,
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    when (val state = dialogState) {
        null -> Unit

        UpdateDialogUiState.UpToDate -> AlertDialog(
            onDismissRequest = { dialogState = null },
            title = { Text(text = "检查更新") },
            text = { Text(text = "当前已是最新版本") },
            confirmButton = {
                TextButton(onClick = { dialogState = null }) {
                    Text(text = "知道了")
                }
            },
        )

        is UpdateDialogUiState.NewVersion -> {
            val release = state.release
            val label = formatVersionLabel(release.tagName)
            val summary = formatReleaseNotesSummary(release.body)
            val hasApkAsset = !release.apkDownloadUrl.isNullOrBlank()

            AlertDialog(
                onDismissRequest = { dialogState = null },
                title = { Text(text = "发现新版本") },
                text = {
                    Column {
                        Text(
                            text = "远端版本：$label",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        if (summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        if (hasApkAsset) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "可在应用内直接下载安装包（自动核对 SHA-256 后调起安装），也可选择浏览器下载。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (hasApkAsset) {
                        TextButton(onClick = { startDownload(release) }) {
                            Text(text = "立即下载安装")
                        }
                    } else {
                        TextButton(
                            onClick = {
                                dialogState = null
                                openReleaseInBrowser(context, release.htmlUrl)
                            },
                        ) {
                            Text(text = "查看发布页")
                        }
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (hasApkAsset) {
                            TextButton(
                                onClick = { openReleaseInBrowser(context, release.htmlUrl) },
                            ) {
                                Text(text = "浏览器下载")
                            }
                        }
                        TextButton(onClick = { dialogState = null }) {
                            Text(text = "暂不")
                        }
                    }
                },
            )
        }

        is UpdateDialogUiState.Downloading -> AlertDialog(
            onDismissRequest = { /* Use explicit cancel button so state stays consistent. */ },
            title = { Text(text = "正在下载安装包") },
            text = {
                Column {
                    Text(
                        text = formatVersionLabel(state.release.tagName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = formatDownloadStatus(state.progress),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val fraction = state.progress.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "下载完成后自动核对 SHA-256 完整性。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        downloadJob?.cancel()
                        downloadJob = null
                        dialogState = UpdateDialogUiState.NewVersion(
                            release = state.release,
                            currentVersionLabel = currentVersion,
                        )
                    },
                ) {
                    Text(text = "取消下载")
                }
            },
        )

        is UpdateDialogUiState.Downloaded -> {
            val apk = state.apk
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                if (waitingForInstallPermission && ApkInstaller.canInstallPackages(context)) {
                    waitingForInstallPermission = false
                    permissionHint = false
                    installLaunchError = null
                    ApkInstaller.launchInstaller(context, apk.file).onFailure { error ->
                        installLaunchError = error.message ?: "无法打开系统安装器"
                    }
                }
            }

            AlertDialog(
                onDismissRequest = { dialogState = null },
                title = { Text(text = "安装包已下载完成") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${formatVersionLabel(state.release.tagName)} · ${formatByteSize(apk.sizeBytes)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = if (apk.sha256Verified) {
                                "SHA-256 完整性校验通过，可放心安装"
                            } else {
                                "未附带校验清单，安装时将由系统验证应用签名"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.primary,
                        )
                        if (permissionHint) {
                            Text(
                                text = "系统尚未允许本应用安装未知来源应用。请在刚打开的权限页中开启开关，返回后自动继续安装；若返回后未自动弹出，再点下方「立即安装」。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        if (installLaunchError != null) {
                            Text(
                                text = installLaunchError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { attemptInstall(apk) }) {
                        Text(text = "立即安装")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialogState = null }) {
                        Text(text = "稍后安装")
                    }
                },
            )
        }

        is UpdateDialogUiState.DownloadFailure -> AlertDialog(
            onDismissRequest = { dialogState = null },
            title = { Text(text = "下载失败") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "可重试应用内下载，或改用浏览器打开发布页手动下载。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { startDownload(state.release) }) {
                    Text(text = "重试下载")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { openReleaseInBrowser(context, state.release.htmlUrl) },
                    ) {
                        Text(text = "浏览器下载")
                    }
                    TextButton(onClick = { dialogState = null }) {
                        Text(text = "关闭")
                    }
                }
            },
        )

        UpdateDialogUiState.Failure -> AlertDialog(
            onDismissRequest = { dialogState = null },
            title = { Text(text = "检查更新") },
            text = { Text(text = "检查更新失败，请稍后重试") },
            confirmButton = {
                TextButton(onClick = { dialogState = null }) {
                    Text(text = "知道了")
                }
            },
        )
    }
}

private fun formatVersionLabel(tagName: String): String {
    val trimmed = tagName.trim()
    return if (trimmed.startsWith("v", ignoreCase = true)) trimmed else "v$trimmed"
}

private fun openReleaseInBrowser(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

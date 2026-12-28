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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.CleanGoalApp

/**
 * Self-contained "检查更新" row (single entry in About page).
 *
 * State lives in [UpdateSessionManager] (owned by `CleanGoalApp`), so rotating the screen or
 * navigating away does not cancel an in-flight download or lose a ready-to-install result.
 * Supports in-app APK download with SHA-256 verification + system installer, and browser fallback.
 */
@Composable
fun UpdateCheckRow(
    modifier: Modifier = Modifier,
    sessionManager: UpdateSessionManager? = null,
    currentVersion: String = BuildConfig.VERSION_NAME,
    icon: ImageVector = Icons.Rounded.Refresh,
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val manager = sessionManager
        ?: (context.applicationContext as CleanGoalApp).updateSessionManager
    val session by manager.uiState.collectAsStateWithLifecycle()

    var waitingForInstallPermission by rememberSaveable { mutableStateOf(false) }
    var permissionHint by rememberSaveable { mutableStateOf(false) }
    var installLaunchError by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(session.dialog) {
        if (session.dialog !is UpdateDialogState.Downloaded) {
            waitingForInstallPermission = false
            permissionHint = false
            installLaunchError = null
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

    // Auto-continue into the system installer once the user returns from granting unknown-source permission.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val downloaded = session.dialog as? UpdateDialogState.Downloaded
        if (waitingForInstallPermission && downloaded != null && ApkInstaller.canInstallPackages(context)) {
            waitingForInstallPermission = false
            permissionHint = false
            installLaunchError = null
            ApkInstaller.launchInstaller(context, downloaded.apk.file).onFailure { error ->
                installLaunchError = error.message ?: "无法打开系统安装器"
            }
        }
    }

    val isChecking = session.isChecking

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isChecking, onClick = { manager.startCheck(currentVersion) })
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

    when (val state = session.dialog) {
        null -> Unit

        UpdateDialogState.UpToDate -> AlertDialog(
            onDismissRequest = manager::dismissDialog,
            title = { Text(text = "检查更新") },
            text = { Text(text = "当前已是最新版本") },
            confirmButton = {
                TextButton(onClick = manager::dismissDialog) {
                    Text(text = "知道了")
                }
            },
        )

        is UpdateDialogState.NewVersion -> {
            val release = state.release
            val label = formatVersionLabel(release.tagName)
            val summary = formatReleaseNotesSummary(release.body)
            val hasApkAsset = !release.apkDownloadUrl.isNullOrBlank()

            AlertDialog(
                onDismissRequest = manager::dismissDialog,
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
                        TextButton(onClick = { manager.startDownload(release) }) {
                            Text(text = "立即下载安装")
                        }
                    } else {
                        TextButton(
                            onClick = {
                                manager.dismissDialog()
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
                            TextButton(onClick = { openReleaseInBrowser(context, release.htmlUrl) }) {
                                Text(text = "浏览器下载")
                            }
                        }
                        TextButton(onClick = manager::dismissDialog) {
                            Text(text = "暂不")
                        }
                    }
                },
            )
        }

        is UpdateDialogState.Downloading -> AlertDialog(
            onDismissRequest = { /* Downloads close only via explicit cancel. */ },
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
                        text = "下载完成后自动核对 SHA-256 完整性，离开或旋转屏幕不会中断下载。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = manager::cancelDownload) {
                    Text(text = "取消下载")
                }
            },
        )

        is UpdateDialogState.Downloaded -> {
            val apk = state.apk
            AlertDialog(
                onDismissRequest = manager::dismissDialog,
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
                    TextButton(onClick = manager::dismissDialog) {
                        Text(text = "稍后安装")
                    }
                },
            )
        }

        is UpdateDialogState.DownloadFailure -> AlertDialog(
            onDismissRequest = manager::dismissDialog,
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
                TextButton(onClick = manager::retryDownload) {
                    Text(text = "重试下载")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { openReleaseInBrowser(context, state.release.htmlUrl) }) {
                        Text(text = "浏览器下载")
                    }
                    TextButton(onClick = manager::dismissDialog) {
                        Text(text = "关闭")
                    }
                }
            },
        )

        UpdateDialogState.CheckFailure -> AlertDialog(
            onDismissRequest = manager::dismissDialog,
            title = { Text(text = "检查更新") },
            text = { Text(text = "检查更新失败，请稍后重试") },
            confirmButton = {
                TextButton(onClick = manager::dismissDialog) {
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
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

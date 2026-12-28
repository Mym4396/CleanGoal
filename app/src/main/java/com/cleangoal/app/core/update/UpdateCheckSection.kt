package com.cleangoal.app.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.CleanGoalApp

/**
 * Self-contained "检查更新" row inside the About screen.
 * Queries GitHub Releases metadata only on manual tap and opens the release page in the user's
 * external browser (no in-app APK downloader or REQUEST_INSTALL_PACKAGES permission).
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
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "可在浏览器打开发布页查看更新说明、源码快照或手动下载（附 SHA-256 校验值）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            manager.dismissDialog()
                            openReleaseInBrowser(context, release.htmlUrl)
                        },
                    ) {
                        Text(text = "浏览器打开")
                    }
                },
                dismissButton = {
                    TextButton(onClick = manager::dismissDialog) {
                        Text(text = "暂不")
                    }
                },
            )
        }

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

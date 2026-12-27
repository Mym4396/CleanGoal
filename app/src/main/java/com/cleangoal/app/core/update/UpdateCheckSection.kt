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
import com.cleangoal.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface UpdateDialogUiState {
    data object UpToDate : UpdateDialogUiState

    data class NewVersion(
        val remoteVersionLabel: String,
        val summary: String,
        val htmlUrl: String,
    ) : UpdateDialogUiState

    data object Failure : UpdateDialogUiState
}

/**
 * Self-contained "检查更新" row that can be dropped into any settings/about card.
 *
 * Clicking starts a coroutine check, shows a progress indicator while running, and presents an
 * AlertDialog with the outcome. New versions are only opened in an external browser; the app never
 * downloads or installs APK files itself.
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

    var isChecking by remember { mutableStateOf(false) }
    var dialogState by remember { mutableStateOf<UpdateDialogUiState?>(null) }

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
                                    remoteVersionLabel = formatVersionLabel(outcome.release.tagName),
                                    summary = formatReleaseNotesSummary(outcome.release.body),
                                    htmlUrl = outcome.release.htmlUrl,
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

        is UpdateDialogUiState.NewVersion -> AlertDialog(
            onDismissRequest = { dialogState = null },
            title = { Text(text = "发现新版本") },
            text = {
                Column {
                    Text(
                        text = "远端版本：${state.remoteVersionLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    if (state.summary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogState = null
                        openReleaseInBrowser(context, state.htmlUrl)
                    },
                ) {
                    Text(text = "查看发布页")
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogState = null }) {
                    Text(text = "暂不")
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

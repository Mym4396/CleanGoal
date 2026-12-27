package com.cleangoal.app.feature.article

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.UiState
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentRepliesSheet(
    sheetState: RepliesSheetState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectSort: (ReplySortMode) -> Unit,
    onOpenImages: (images: List<String>, index: Int) -> Unit,
) {
    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalCount = (sheetState.repliesState as? UiState.Success)?.data?.totalReplies
        ?: sheetState.rootComment.replyCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = 280.dp, max = 560.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "评论回复 ($totalCount)",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭回复弹窗",
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (val repliesState = sheetState.repliesState) {
                is UiState.Loading -> {
                    LoadingView(
                        message = "正在加载回复…",
                        modifier = Modifier.heightIn(min = 220.dp),
                    )
                }
                is UiState.Error -> {
                    ErrorRetryView(
                        message = repliesState.message,
                        onRetry = onRetry,
                        modifier = Modifier.heightIn(min = 220.dp),
                    )
                }
                is UiState.Empty -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "暂无更多回复",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is UiState.Success -> {
                    val page = repliesState.data
                    val listState = rememberLazyListState()
                    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
                    LaunchedEffect(listState, page.parentComment.id, sheetState.sortMode) {
                        snapshotFlow {
                            val info = listState.layoutInfo
                            val total = info.totalItemsCount
                            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            total > 4 && lastVisible >= total - 2
                        }
                            .distinctUntilChanged()
                            .collect { atBottom ->
                                if (atBottom) currentOnLoadMore()
                            }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        item(key = "parent_comment_${page.parentComment.id}") {
                            CommentItemCard(
                                comment = page.parentComment,
                                onOpenReplies = null,
                                onImageClick = { idx ->
                                    onOpenImages(page.parentComment.attachmentImageUrls, idx)
                                },
                                showReplyTrigger = false,
                                onOpenImageUrls = { images, idx ->
                                    onOpenImages(images, idx)
                                },
                            )
                            HorizontalDivider(
                                thickness = 6.dp,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "全部 ${page.totalReplies} 条回复",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReplySortMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = sheetState.sortMode == mode,
                                            onClick = { onSelectSort(mode) },
                                            label = {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        items(
                            items = page.replies,
                            key = { "reply_${it.id}" },
                        ) { reply ->
                            CommentItemCard(
                                comment = reply,
                                onOpenReplies = null,
                                onImageClick = { idx ->
                                    onOpenImages(reply.attachmentImageUrls, idx)
                                },
                                showReplyTrigger = false,
                                onOpenImageUrls = { images, idx ->
                                    onOpenImages(images, idx)
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }

                        item(key = "replies_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    sheetState.isLoadingMore -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text = "正在加载更多回复…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    sheetState.loadMoreError != null -> {
                                        TextButton(onClick = onLoadMore) {
                                            Text(sheetState.loadMoreError)
                                        }
                                    }
                                    page.nextPageUrl != null -> {
                                        OutlinedButton(onClick = onLoadMore) {
                                            Text("加载更多回复")
                                        }
                                    }
                                    else -> {
                                        Text(
                                            text = "— 已显示全部回复 —",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

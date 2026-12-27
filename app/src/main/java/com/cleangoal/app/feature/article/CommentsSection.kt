package com.cleangoal.app.feature.article

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.theme.LocalArticleFontScale
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.ShimmerBox
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.filter.CommentBodyParser
import com.cleangoal.app.domain.filter.CommentBodySegment
import com.cleangoal.app.domain.model.Comment
import com.cleangoal.app.feature.news.formatArticleTime
import com.cleangoal.app.feature.news.formatCompactCount

fun LazyListScope.commentsSectionItems(
    commentSection: CommentSectionState,
    onSelectSort: (CommentSortMode) -> Unit,
    onRetryComments: () -> Unit,
    onLoadMoreComments: () -> Unit,
    onOpenReplies: (Comment) -> Unit,
    onOpenCommentImage: (images: List<String>, index: Int) -> Unit,
) {
    item(key = "comments_section_header") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            HorizontalDivider(
                thickness = 6.dp,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = commentSection.totalCommentCount?.takeIf { it > 0 }
                        ?.let { "评论区 ${formatCompactCount(it)}" }
                        ?: "评论区",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommentSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = commentSection.sortMode == mode,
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
    }

    when (val state = commentSection.activeCommentsState) {
        is UiState.Loading -> {
            items(3, key = { "comment_shimmer_$it" }) {
                CommentItemShimmer()
            }
        }
        is UiState.Error -> {
            item(key = "comments_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onRetryComments) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重新加载评论")
                    }
                }
            }
        }
        is UiState.Empty -> {
            item(key = "comments_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = state.message ?: "暂无评论",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        is UiState.Success -> {
            val page = state.data
            items(
                items = page.comments,
                key = { "comment_${commentSection.sortMode.name}_${it.id}" },
            ) { comment ->
                CommentItemCard(
                    comment = comment,
                    onOpenReplies = if (comment.replyCount > 0) {
                        { onOpenReplies(comment) }
                    } else {
                        null
                    },
                    onImageClick = { idx ->
                        onOpenCommentImage(comment.attachmentImageUrls, idx)
                    },
                    onOpenImageUrls = { images, idx ->
                        onOpenCommentImage(images, idx)
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }

            item(key = "comments_footer_${commentSection.sortMode.name}") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        commentSection.isLoadingMoreActive -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "正在加载更多评论…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        commentSection.loadMoreError != null -> {
                            TextButton(onClick = onLoadMoreComments) {
                                Text(commentSection.loadMoreError)
                            }
                        }
                        page.nextPageUrl != null -> {
                            OutlinedButton(onClick = onLoadMoreComments) {
                                Text("加载更多评论")
                            }
                        }
                        else -> {
                            Text(
                                text = "— 已显示全部评论 —",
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

@Composable
fun CommentItemCard(
    comment: Comment,
    onOpenReplies: (() -> Unit)?,
    onImageClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showReplyTrigger: Boolean = true,
    onOpenImageUrls: ((images: List<String>, index: Int) -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val fontScale = LocalArticleFontScale.current.coerceIn(0.9f, 1.25f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (showReplyTrigger && onOpenReplies != null) {
                    Modifier.clickable(onClick = onOpenReplies)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Author header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CommentUserAvatar(
                avatarUrl = comment.userAvatarUrl,
                username = comment.username,
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = comment.username.ifBlank { "球迷" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!comment.userTeamIconUrl.isNullOrBlank()) {
                        SafeAsyncImage(
                            url = comment.userTeamIconUrl,
                            contentDescription = "主队队徽",
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (comment.isGodComment) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = pureColors.yellowCard.copy(alpha = 0.22f),
                            border = BorderStroke(0.5.dp, pureColors.yellowCard.copy(alpha = 0.7f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = "神评",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val timeLabel = formatArticleTime(comment.createdAtEpochSec, comment.createdAtDisplay)
                    if (timeLabel.isNotBlank()) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    val region = comment.region?.trim()?.takeIf { it.isNotEmpty() }
                    if (region != null) {
                        Text(
                            text = "IP属地 $region",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Read-only upvote indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ThumbUp,
                    contentDescription = "点赞数",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = formatCompactCount(comment.upCount),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        // Comment body indented to align with username
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val cleanQuote = remember(comment.quotedContent) {
                comment.quotedContent?.let { CommentBodyParser.toReadableText(it) }.orEmpty()
            }
            if (cleanQuote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(colorScheme.primary.copy(alpha = 0.6f)),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val quotePrefix = comment.quotedAuthor?.takeIf { it.isNotBlank() }?.let { "@$it: " }.orEmpty()
                        Text(
                            text = quotePrefix + cleanQuote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (comment.content.isNotBlank()) {
                CommentBodyContent(
                    rawContent = comment.content,
                    fontScale = fontScale,
                    onOpenImageUrls = { images, idx ->
                        if (onOpenImageUrls != null) {
                            onOpenImageUrls(images, idx)
                        } else {
                            onImageClick(idx)
                        }
                    },
                )
            }

            if (comment.attachmentImageUrls.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(comment.attachmentImageUrls) { index, imageUrl ->
                        SafeAsyncImage(
                            url = imageUrl,
                            contentDescription = "评论配图",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onImageClick(index) },
                        )
                    }
                }
            }

            if (showReplyTrigger && comment.replyCount > 0 && onOpenReplies != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, colorScheme.outlineVariant),
                    modifier = Modifier.clickable(onClick = onOpenReplies),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "查看全部 ${comment.replyCount} 条回复",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders a comment body with inline emojis (`<img class="face">` or known `[短代码]`) mixed into
 * text via [InlineTextContent], and standalone `<img>` block images in a row below.
 * Small inline emojis bypass data-saver mode so they always render like team crests.
 */
@Composable
private fun CommentBodyContent(
    rawContent: String,
    fontScale: Float,
    onOpenImageUrls: (images: List<String>, index: Int) -> Unit,
) {
    val segments = remember(rawContent) { CommentBodyParser.parse(rawContent) }
    if (segments.isEmpty()) return

    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = (14.5f * fontScale).sp,
        lineHeight = (22f * fontScale).sp,
    )
    val bodyColor = MaterialTheme.colorScheme.onSurface
    val hasInlineEmojis = remember(segments) {
        segments.any { it is CommentBodySegment.Image && it.isEmoji }
    }

    if (hasInlineEmojis) {
        val annotated = remember(segments) {
            buildAnnotatedString {
                segments.forEachIndexed { index, seg ->
                    when (seg) {
                        is CommentBodySegment.Text -> append(seg.text)
                        is CommentBodySegment.Image -> {
                            if (seg.isEmoji) {
                                appendInlineContent("emoji_$index", seg.code ?: seg.alt.ifBlank { "[表情]" })
                            }
                        }
                    }
                }
            }
        }
        val emojiSize = (23f * fontScale).sp
        val inlineContent = remember(segments, emojiSize) {
            val map = mutableMapOf<String, InlineTextContent>()
            val placeholder = Placeholder(
                width = emojiSize,
                height = emojiSize,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
            )
            segments.forEachIndexed { index, seg ->
                if (seg is CommentBodySegment.Image && seg.isEmoji) {
                    map["emoji_$index"] = InlineTextContent(placeholder = placeholder) {
                        SafeAsyncImage(
                            url = seg.url,
                            contentDescription = seg.code ?: seg.alt.ifBlank { "表情" },
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            map
        }
        Text(
            text = annotated,
            style = bodyStyle,
            color = bodyColor,
            inlineContent = inlineContent,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        val plainText = remember(segments) {
            segments.filterIsInstance<CommentBodySegment.Text>().joinToString("") { it.text }
        }
        if (plainText.isNotBlank()) {
            Text(
                text = plainText,
                style = bodyStyle,
                color = bodyColor,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val blockImages = remember(segments) {
        segments.filterIsInstance<CommentBodySegment.Image>().filter { !it.isEmoji }
    }
    if (blockImages.isNotEmpty()) {
        val blockUrls = remember(blockImages) { blockImages.map { it.url } }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(blockUrls) { index, imageUrl ->
                SafeAsyncImage(
                    url = imageUrl,
                    contentDescription = "评论内嵌图片",
                    contentScale = ContentScale.Fit,
                    bypassDataSaver = false,
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { onOpenImageUrls(blockUrls, index) },
                )
            }
        }
    }
}

@Composable
private fun CommentUserAvatar(
    avatarUrl: String?,
    username: String,
) {
    if (!avatarUrl.isNullOrBlank()) {
        SafeAsyncImage(
            url = avatarUrl,
            contentDescription = "$username 头像",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape),
        )
    } else {
        val initial = username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "球"
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun CommentItemShimmer() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShimmerBox(modifier = Modifier.size(34.dp), shape = CircleShape)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShimmerBox(modifier = Modifier.width(110.dp).height(13.dp))
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(14.dp))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
        }
    }
}

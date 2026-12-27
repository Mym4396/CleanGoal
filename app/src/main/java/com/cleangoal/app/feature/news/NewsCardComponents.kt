package com.cleangoal.app.feature.news

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.theme.LocalFeedCardStyle
import com.cleangoal.app.core.theme.LocalListDensity
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.LocalDataSaverMode
import com.cleangoal.app.core.ui.NewsItemShimmerPlaceholder
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.ShimmerBox
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.model.NewsArticle
import kotlinx.coroutines.delay
import java.util.Locale

private val CardShape = RoundedCornerShape(14.dp)
private val ThumbShape = RoundedCornerShape(10.dp)
private val BadgeShape = RoundedCornerShape(6.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeaturedBannerCarousel(
    banners: List<NewsArticle>,
    onArticleClick: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    onArticleLongClick: ((NewsArticle) -> Unit)? = null,
) {
    if (banners.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { banners.size })
    val isDataSaver = LocalDataSaverMode.current

    if (banners.size > 1) {
        LaunchedEffect(pagerState.settledPage, banners.size) {
            delay(5_500L)
            if (!pagerState.isScrollInProgress && banners.size > 1) {
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape),
        ) { pageIndex ->
            val article = banners[pageIndex]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isDataSaver) {
                            Modifier.height(144.dp)
                        } else {
                            Modifier.aspectRatio(16f / 9f)
                        },
                    )
                    .clip(CardShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        ),
                    )
                    .combinedClickable(
                        role = Role.Button,
                        onClick = { onArticleClick(article) },
                        onLongClick = { onArticleLongClick?.invoke(article) },
                    ),
            ) {
                if (!isDataSaver && !article.thumbUrl.isNullOrBlank()) {
                    SafeAsyncImage(
                        url = article.thumbUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.42f to Color.Black.copy(alpha = 0.12f),
                                    1.0f to Color.Black.copy(alpha = 0.84f),
                                ),
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0A3D24),
                                        Color(0xFF10281E),
                                    ),
                                ),
                            ),
                    )
                }

                // Top badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = BadgeShape,
                    ) {
                        Text(
                            text = article.label?.takeIf { it.isNotBlank() } ?: "焦点",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    if (article.isVideo) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.56f),
                            shape = BadgeShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "视频",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "视频",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // Bottom headline & metadata
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = 14.dp,
                            end = if (banners.size > 1) 72.dp else 14.dp,
                            bottom = 12.dp,
                            top = 12.dp,
                        ),
                ) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildBannerMeta(article)
                    if (meta.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Animated indicator dots
        if (banners.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(banners.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 16.dp else 5.dp,
                        label = "banner_dot_width",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.55f)
                        },
                        label = "banner_dot_color",
                    )
                    Box(
                        modifier = Modifier
                            .width(dotWidth)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewsArticleCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val isDataSaver = LocalDataSaverMode.current
    val cardStyle = LocalFeedCardStyle.current
    val density = LocalListDensity.current
    val showThumb = !article.thumbUrl.isNullOrBlank() && !isDataSaver
    val verticalPad = if (compact) {
        (density.itemVerticalPaddingDp - 2).coerceAtLeast(8).dp
    } else {
        density.itemVerticalPaddingDp.dp
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = verticalPad),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (compact) 15.sp else 16.sp,
                        lineHeight = if (compact) 21.sp else 22.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(if (compact) 7.dp else 9.dp))

                NewsMetadataRow(article = article)
            }

            if (showThumb) {
                Box(
                    modifier = Modifier
                        .size(
                            width = if (compact) 92.dp else 104.dp,
                            height = if (compact) 64.dp else 72.dp,
                        )
                        .clip(ThumbShape),
                ) {
                    SafeAsyncImage(
                        url = article.thumbUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (article.isVideo) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "视频",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    when (cardStyle) {
        FeedCardStyle.SEAMLESS -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
            ) {
                rowContent()
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.50f else 0.65f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        FeedCardStyle.GROUPED -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                border = null,
            ) {
                rowContent()
            }
        }
        FeedCardStyle.FLOATING -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                border = if (isDark) null else BorderStroke(0.5.dp, colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                rowContent()
            }
        }
    }
}

@Composable
private fun NewsMetadataRow(
    article: NewsArticle,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cleanLabel = article.label?.trim()?.takeIf { it.isNotEmpty() && it != "置顶" }
    val timeText = formatArticleTime(article.publishedAtEpochSec, article.displayTime)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (article.isTop) {
            EditorialBadge(
                text = "置顶",
                containerColor = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer,
            )
        }
        if (cleanLabel != null) {
            EditorialBadge(
                text = cleanLabel,
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
            )
        }
        if (article.isVideo) {
            Surface(
                color = colorScheme.tertiaryContainer,
                shape = BadgeShape,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = "视频",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
        if (timeText.isNotEmpty()) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (article.showComments) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "评论数",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = formatCompactCount(article.commentsCount),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EditorialBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        color = containerColor,
        shape = BadgeShape,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun NewsListShimmer(
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        item(key = "banner_shimmer") {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(16f / 9f),
                shape = CardShape,
            )
        }
        items(6, key = { "news_shimmer_$it" }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                NewsItemShimmerPlaceholder()
            }
        }
    }
}

@Composable
fun PaginationFooter(
    isLoadingMore: Boolean,
    errorMessage: String?,
    hasMore: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "正在加载更多资讯…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            errorMessage != null -> {
                TextButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = errorMessage)
                }
            }
            !hasMore -> {
                Text(
                    text = "— 已显示全部纯净资讯 —",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}

private fun buildBannerMeta(article: NewsArticle): String {
    val parts = mutableListOf<String>()
    val time = formatArticleTime(article.publishedAtEpochSec, article.displayTime)
    if (time.isNotEmpty()) parts += time
    if (article.commentsCount > 0) parts += "${formatCompactCount(article.commentsCount)} 评论"
    return parts.joinToString(" · ")
}

internal fun formatArticleTime(publishedAtEpochSec: Long, displayTime: String): String {
    if (publishedAtEpochSec > 0L) {
        val relative = DateTimeUtils.formatRelativeTime(publishedAtEpochSec)
        if (relative.isNotBlank()) return relative
    }
    return displayTime.trim()
}

internal fun formatCompactCount(count: Int): String =
    when {
        count >= 10_000 -> String.format(Locale.US, "%.1f万", count / 10_000f)
        else -> count.toString()
    }

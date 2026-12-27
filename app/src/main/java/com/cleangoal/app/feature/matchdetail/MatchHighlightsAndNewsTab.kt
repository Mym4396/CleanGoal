package com.cleangoal.app.feature.matchdetail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.NewsArticle

@Composable
fun MatchHighlightsAndNewsTab(
    highlightsState: UiState<MatchHighlights>,
    relatedNewsState: UiState<List<NewsArticle>>,
    onArticleClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val highlights = (highlightsState as? UiState.Success)?.data
    val news = (relatedNewsState as? UiState.Success)?.data.orEmpty()

    if (highlightsState is UiState.Loading && relatedNewsState is UiState.Loading) {
        LoadingView(message = "正在加载集锦与相关资讯…", modifier = modifier)
        return
    }

    if (highlights == null && news.isEmpty()) {
        val newsErr = relatedNewsState as? UiState.Error
        if (newsErr != null) {
            ErrorRetryView(message = newsErr.message, onRetry = onRetry, modifier = modifier)
        } else {
            EmptyStateView(
                title = "暂无集锦与战报",
                subtitle = "精彩视频与双方球队资讯将在赛前赛后陆续更新",
                icon = Icons.Rounded.VideoLibrary,
                modifier = modifier,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (highlights != null) {
            if (!highlights.videoUrl.isNullOrBlank()) {
                item(key = "highlight_video_title") {
                    Text(
                        text = "比赛集锦视频",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                item(key = "highlight_video_player") {
                    HighlightVideoPlayerCard(
                        videoUrl = highlights.videoUrl,
                        summaryText = highlights.summaryText,
                        isDark = isDark,
                    )
                }
            } else if (!highlights.summaryText.isNullOrBlank()) {
                item(key = "highlight_summary_only") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = highlights.summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            if (highlights.gifUrls.isNotEmpty()) {
                item(key = "highlight_gifs_title") {
                    Text(
                        text = "关键进球动图",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                itemsIndexed(
                    items = highlights.gifUrls,
                    key = { idx, gifUrl -> "gif_${idx}_$gifUrl" },
                ) { _, gifUrl ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
                    ) {
                        SafeAsyncImage(
                            url = gifUrl,
                            contentDescription = "进球动图",
                            contentScale = ContentScale.Crop,
                            showDataSaverLabel = true,
                            isGif = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                    }
                }
            }
        }

        if (news.isNotEmpty()) {
            item(key = "related_news_title") {
                Text(
                    text = "双方球队相关资讯",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            itemsIndexed(
                items = news,
                key = { idx, article -> "match_news_${idx}_${article.id}" },
            ) { _, article ->
                CompactArticleCard(
                    article = article,
                    isDark = isDark,
                    onClick = {
                        if (article.id.isNotBlank()) onArticleClick(article.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun HighlightVideoPlayerCard(
    videoUrl: String,
    summaryText: String?,
    isDark: Boolean,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    var isInlinePlaying by remember(videoUrl) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isInlinePlaying) {
                val exoPlayer = remember(videoUrl) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(videoUrl))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(lifecycleOwner, exoPlayer) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                            exoPlayer.pause()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        exoPlayer.release()
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF0E1713))
                        .clickable { isInlinePlaying = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "播放集锦",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = "点击播放高清集锦",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summaryText?.takeIf { it.isNotBlank() } ?: "纯净直连 MP4 视频源 · 无片头广告",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl))
                        runCatching { context.startActivity(intent) }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "外部播放", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun CompactArticleCard(
    article: NewsArticle,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!article.label.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = article.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (article.displayTime.isNotBlank()) {
                        Text(
                            text = article.displayTime,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    if (article.commentsCount > 0) {
                        Text(
                            text = "${article.commentsCount} 评",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!article.thumbUrl.isNullOrBlank()) {
                SafeAsyncImage(
                    url = article.thumbUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 96.dp, height = 66.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
        }
    }
}

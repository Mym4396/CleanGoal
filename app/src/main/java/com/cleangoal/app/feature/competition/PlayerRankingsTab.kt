package com.cleangoal.app.feature.competition

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.PlayerRankingRow

private val GOLD_MEDAL = Color(0xFFE5A91A)
private val SILVER_MEDAL = Color(0xFF8FA0AE)
private val BRONZE_MEDAL = Color(0xFFC47F45)

@Composable
fun PlayerRankingsTab(
    rankingState: UiState<List<PlayerRankingRow>>,
    metricLabel: String,
    bottomContentPadding: Dp,
    onPlayerClick: (String) -> Unit,
    onTeamClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    when (rankingState) {
        is UiState.Loading -> LoadingView(message = "正在加载$metricLabel…", modifier = modifier)
        is UiState.Error -> ErrorRetryView(
            message = rankingState.message,
            onRetry = onRetry,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Empty -> EmptyStateView(
            title = rankingState.message ?: "暂无${metricLabel}数据",
            icon = Icons.Rounded.EmojiEvents,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Success -> {
            val rows = rankingState.data
            val colorScheme = MaterialTheme.colorScheme
            val isDark = colorScheme.background.luminance() < 0.25f

            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 10.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = rows,
                    key = { idx, row -> "${idx}_${row.playerId}_${row.rank}" },
                ) { _, row ->
                    PlayerRankingCard(
                        row = row,
                        metricLabel = metricLabel,
                        isDark = isDark,
                        onPlayerClick = {
                            if (row.playerId.isNotBlank()) onPlayerClick(row.playerId)
                        },
                        onTeamClick = {
                            if (row.teamId.isNotBlank()) onTeamClick(row.teamId)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerRankingCard(
    row: PlayerRankingRow,
    metricLabel: String,
    isDark: Boolean,
    onPlayerClick: () -> Unit,
    onTeamClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val medalColor = when (row.rank) {
        1 -> GOLD_MEDAL
        2 -> SILVER_MEDAL
        3 -> BRONZE_MEDAL
        else -> null
    }

    Surface(
        onClick = onPlayerClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Rank badge
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(medalColor ?: Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = row.rank.toString(),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = if (medalColor != null) Color.White else colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Player avatar
            SafeAsyncImage(
                url = row.playerAvatar,
                contentDescription = row.playerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Player Name & Clickable Team info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = row.playerName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = row.teamId.isNotBlank(), onClick = onTeamClick)
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SafeAsyncImage(
                        url = row.teamLogo,
                        contentDescription = row.teamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = row.teamName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Stat count pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = row.valueDisplay,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = metricLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

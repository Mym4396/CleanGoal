package com.cleangoal.app.feature.matchdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchEvent
import com.cleangoal.app.domain.model.MatchEventType

@Composable
fun EventsTimelineTab(
    header: MatchDetailHeader,
    events: List<MatchEvent>,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (events.isEmpty()) {
        EmptyStateView(
            title = "暂无比赛事件",
            subtitle = "进球、红黄牌与换人动态将在比赛开始后实时更新",
            icon = Icons.Rounded.Timeline,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Team axis legend header
        item(key = "timeline_legend") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = header.homeTeamName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SafeAsyncImage(
                        url = header.homeTeamLogo,
                        contentDescription = header.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Text(
                    text = "时间轴",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(64.dp),
                )

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafeAsyncImage(
                        url = header.awayTeamLogo,
                        contentDescription = header.awayTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = header.awayTeamName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        itemsIndexed(
            items = events,
            key = { index, event -> "${index}_${event.minute}_${event.playerId}_${event.type}" },
        ) { index, event ->
            TimelineEventRow(
                event = event,
                showTopLine = index > 0,
                showBottomLine = index < events.lastIndex,
                onPlayerClick = onPlayerClick,
            )
        }
    }
}

@Composable
private fun TimelineEventRow(
    event: MatchEvent,
    showTopLine: Boolean,
    showBottomLine: Boolean,
    onPlayerClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Home side (Left)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (event.isHomeTeam) {
                EventBubbleCard(
                    event = event,
                    alignEnd = true,
                    isDark = isDark,
                    onClick = {
                        if (event.playerId.isNotBlank()) onPlayerClick(event.playerId)
                    },
                )
            }
        }

        // Central spine & minute pill
        Column(
            modifier = Modifier
                .width(64.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (showTopLine) colorScheme.outlineVariant else Color.Transparent),
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.surfaceContainerHigh,
                border = BorderStroke(0.5.dp, colorScheme.outlineVariant),
            ) {
                val formattedMin = if (event.minute.endsWith("'")) event.minute else "${event.minute}'"
                Text(
                    text = formattedMin,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (showBottomLine) colorScheme.outlineVariant else Color.Transparent),
            )
        }

        // Away side (Right)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!event.isHomeTeam) {
                EventBubbleCard(
                    event = event,
                    alignEnd = false,
                    isDark = isDark,
                    onClick = {
                        if (event.playerId.isNotBlank()) onPlayerClick(event.playerId)
                    },
                )
            }
        }
    }
}

@Composable
private fun EventBubbleCard(
    event: MatchEvent,
    alignEnd: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = event.playerId.isNotBlank(), onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!alignEnd) {
                EventTypeIcon(type = event.type)
            }
            Column(
                horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            ) {
                Text(
                    text = event.playerName.ifBlank { "未知球员" },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = eventTypeLabel(event.type),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (alignEnd) {
                EventTypeIcon(type = event.type)
            }
        }
    }
}

@Composable
fun EventTypeIcon(
    type: MatchEventType,
    modifier: Modifier = Modifier,
) {
    val pureColors = LocalCleanGoalColors.current
    val colorScheme = MaterialTheme.colorScheme

    when (type) {
        MatchEventType.GOAL, MatchEventType.PENALTY_GOAL -> {
            Icon(
                imageVector = Icons.Rounded.SportsSoccer,
                contentDescription = eventTypeLabel(type),
                tint = colorScheme.primary,
                modifier = modifier.size(18.dp),
            )
        }
        MatchEventType.OWN_GOAL -> {
            Icon(
                imageVector = Icons.Rounded.SportsSoccer,
                contentDescription = "乌龙球",
                tint = pureColors.relegationRed,
                modifier = modifier.size(18.dp),
            )
        }
        MatchEventType.ASSIST -> {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "助攻",
                tint = colorScheme.tertiary,
                modifier = modifier.size(16.dp),
            )
        }
        MatchEventType.YELLOW_CARD -> {
            Box(
                modifier = modifier
                    .size(width = 11.dp, height = 15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(pureColors.yellowCard),
            )
        }
        MatchEventType.RED_CARD -> {
            Box(
                modifier = modifier
                    .size(width = 11.dp, height = 15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(pureColors.relegationRed),
            )
        }
        MatchEventType.SECOND_YELLOW -> {
            Box(modifier = modifier.size(width = 16.dp, height = 16.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 9.dp, height = 13.dp)
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(2.dp))
                        .background(pureColors.yellowCard),
                )
                Box(
                    modifier = Modifier
                        .size(width = 9.dp, height = 13.dp)
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(2.dp))
                        .background(pureColors.relegationRed),
                )
            }
        }
        MatchEventType.SUB_IN -> {
            Box(
                modifier = modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(pureColors.winBadge.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "替补登场",
                    tint = pureColors.winBadge,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        MatchEventType.SUB_OUT -> {
            Box(
                modifier = modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(pureColors.lossBadge.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "被换下",
                    tint = pureColors.lossBadge,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        MatchEventType.OTHER -> {
            Box(
                modifier = modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colorScheme.onSurfaceVariant),
            )
        }
    }
}

fun eventTypeLabel(type: MatchEventType): String = when (type) {
    MatchEventType.GOAL -> "进球"
    MatchEventType.PENALTY_GOAL -> "点球破门"
    MatchEventType.OWN_GOAL -> "乌龙球"
    MatchEventType.ASSIST -> "助攻"
    MatchEventType.YELLOW_CARD -> "黄牌"
    MatchEventType.RED_CARD -> "红牌"
    MatchEventType.SECOND_YELLOW -> "两黄变一红"
    MatchEventType.SUB_IN -> "替补上场"
    MatchEventType.SUB_OUT -> "被换下"
    MatchEventType.OTHER -> "事件"
}

package com.cleangoal.app.feature.matchdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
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
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchStatRow

@Composable
fun MatchStatsTab(
    header: MatchDetailHeader,
    stats: List<MatchStatRow>,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    if (stats.isEmpty()) {
        EmptyStateView(
            title = "暂无技术统计",
            subtitle = "控球率、射门、角球等数据将在开赛后统计展示",
            icon = Icons.Rounded.BarChart,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "stats_header_teams") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SafeAsyncImage(
                        url = header.homeTeamLogo,
                        contentDescription = header.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = header.homeTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = header.awayTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                    )
                    SafeAsyncImage(
                        url = header.awayTeamLogo,
                        contentDescription = header.awayTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        item(key = "stats_card") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    stats.forEach { row ->
                        MirroredStatBarRow(row = row)
                    }
                }
            }
        }
    }
}

@Composable
private fun MirroredStatBarRow(
    row: MatchStatRow,
) {
    val colorScheme = MaterialTheme.colorScheme
    val homeFrac = row.homePercent.coerceIn(0f, 1f)
    val awayFrac = row.awayPercent.coerceIn(0f, 1f)
    val homeLeads = homeFrac > awayFrac
    val awayLeads = awayFrac > homeFrac

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = row.homeDisplay,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = if (homeLeads) FontWeight.Bold else FontWeight.Medium,
                color = if (homeLeads) colorScheme.primary else colorScheme.onSurface,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.Start,
            )
            Text(
                text = row.label,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = row.awayDisplay,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = if (awayLeads) FontWeight.Bold else FontWeight.Medium,
                color = if (awayLeads) colorScheme.tertiary else colorScheme.onSurface,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.End,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Home bar fills right-to-left from center divider
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp, topEnd = 2.dp, bottomEnd = 2.dp))
                    .background(colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (homeFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(homeFrac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp, topEnd = 2.dp, bottomEnd = 2.dp))
                            .background(
                                if (homeLeads) colorScheme.primary else colorScheme.primary.copy(alpha = 0.55f),
                            ),
                    )
                }
            }

            // Away bar fills left-to-right from center divider
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 999.dp, bottomEnd = 999.dp))
                    .background(colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (awayFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(awayFrac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 999.dp, bottomEnd = 999.dp))
                            .background(
                                if (awayLeads) colorScheme.tertiary else colorScheme.tertiary.copy(alpha = 0.55f),
                            ),
                    )
                }
            }
        }
    }
}

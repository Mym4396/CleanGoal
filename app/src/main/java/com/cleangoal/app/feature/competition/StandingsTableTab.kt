package com.cleangoal.app.feature.competition

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.StandingsNumberStyle
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.StandingGroup
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.model.StandingZoneType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandingsTableTab(
    standingsState: UiState<CompetitionStandings>,
    bottomContentPadding: Dp,
    onTeamClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    when (standingsState) {
        is UiState.Loading -> LoadingView(message = "正在加载积分榜…", modifier = modifier)
        is UiState.Error -> ErrorRetryView(
            message = standingsState.message,
            onRetry = onRetry,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Empty -> EmptyStateView(
            title = standingsState.message ?: "暂无积分榜数据",
            icon = Icons.Rounded.Leaderboard,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Success -> {
            val standings = standingsState.data
            val colorScheme = MaterialTheme.colorScheme
            val isDark = colorScheme.background.luminance() < 0.25f

            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                standings.groups.forEachIndexed { groupIdx, group ->
                    item(key = "group_${groupIdx}_${group.groupName}") {
                        StandingGroupCard(
                            group = group,
                            showGroupTitle = standings.groups.size > 1 || group.groupName.isNotBlank(),
                            isDark = isDark,
                            onTeamClick = onTeamClick,
                        )
                    }
                }

                if (!standings.rulesDescription.isNullOrBlank()) {
                    item(key = "rules_description") {
                        RulesDescriptionCard(
                            rulesText = standings.rulesDescription,
                            isDark = isDark,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandingGroupCard(
    group: StandingGroup,
    showGroupTitle: Boolean,
    isDark: Boolean,
    onTeamClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showGroupTitle && group.groupName.isNotBlank()) {
                Text(
                    text = group.groupName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                )
            }

            // Table Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(6.dp))
                HeaderCell("#", Modifier.width(26.dp), TextAlign.Center)
                HeaderCell("球队", Modifier.weight(1f), TextAlign.Start)
                HeaderCell("赛", Modifier.width(28.dp), TextAlign.Center)
                HeaderCell("胜/平/负", Modifier.width(62.dp), TextAlign.Center)
                HeaderCell("进/失", Modifier.width(46.dp), TextAlign.Center)
                HeaderCell("积分", Modifier.width(36.dp), TextAlign.End)
            }

            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

            // Rows
            group.rows.forEachIndexed { index, row ->
                val resolvedZoneColor = resolveZoneColor(
                    zoneType = row.zoneType,
                    customHex = group.zones
                        .firstOrNull { index in it.fromIndex..it.toIndex }
                        ?.colorHex,
                )
                StandingRowItem(
                    row = row,
                    zoneColor = resolvedZoneColor,
                    onClick = { onTeamClick(row.teamId) },
                )
                if (!row.deductionNote.isNullOrBlank()) {
                    Text(
                        text = "注：${row.deductionNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalCleanGoalColors.current.relegationRed,
                        modifier = Modifier.padding(start = 16.dp, end = 12.dp, bottom = 6.dp),
                    )
                }
                if (index < group.rows.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }

            // Zone legend pills
            if (group.zones.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    group.zones
                        .distinctBy { it.label }
                        .forEach { zone ->
                            val swatchColor = resolveZoneColor(zone.zoneType, zone.colorHex)
                                ?: colorScheme.secondary
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 8.dp, height = 8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(swatchColor),
                                )
                                Text(
                                    text = zone.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    modifier: Modifier,
    textAlign: TextAlign,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        textAlign = textAlign,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun StandingRowItem(
    row: StandingRow,
    zoneColor: Color?,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (highlight) colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
            )
            .clickable(enabled = row.teamId.isNotBlank(), onClick = onClick)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left color-coded qualification / relegation zone edge bar
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(44.dp)
                .background(zoneColor ?: Color.Transparent),
        )
        Spacer(modifier = Modifier.width(6.dp))

        // Rank
        Text(
            text = row.rank.toString(),
            style = StandingsNumberStyle,
            fontWeight = FontWeight.Bold,
            color = zoneColor ?: colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(26.dp),
        )

        // Crest + Team Name
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SafeAsyncImage(
                url = row.teamLogo,
                contentDescription = row.teamName,
                contentScale = ContentScale.Fit,
                bypassDataSaver = true,
                placeholderColor = Color.Transparent,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = row.teamName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                color = if (highlight) colorScheme.primary else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Played
        Text(
            text = row.played.toString(),
            style = StandingsNumberStyle,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp),
        )

        // W/D/L
        Text(
            text = "${row.won}/${row.drawn}/${row.lost}",
            style = StandingsNumberStyle,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(62.dp),
        )

        // GF/GA
        Text(
            text = "${row.goalsFor}/${row.goalsAgainst}",
            style = StandingsNumberStyle,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(46.dp),
        )

        // Points
        Text(
            text = row.points.toString(),
            style = StandingsNumberStyle,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )
    }
}

@Composable
private fun RulesDescriptionCard(
    rulesText: String,
    isDark: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "赛事名次与晋降级规则说明",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurface,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起规则" else "展开规则",
                    tint = colorScheme.onSurfaceVariant,
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = rulesText.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun resolveZoneColor(
    zoneType: StandingZoneType?,
    customHex: String? = null,
): Color? {
    val pureColors = LocalCleanGoalColors.current
    val colorScheme = MaterialTheme.colorScheme
    return when (zoneType) {
        StandingZoneType.UCL -> pureColors.uclBlue
        StandingZoneType.UEL -> pureColors.uelOrange
        StandingZoneType.UECL_OR_PLAYOFF -> colorScheme.tertiary
        StandingZoneType.RELEGATION -> pureColors.relegationRed
        StandingZoneType.CUSTOM -> parseHexColorOrNull(customHex) ?: colorScheme.secondary
        null -> null
    }
}

private fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val cleaned = hex.trim().removePrefix("#")
    return runCatching {
        val colorInt = when (cleaned.length) {
            6 -> 0xFF000000L or cleaned.toLong(16)
            8 -> cleaned.toLong(16)
            else -> return null
        }
        Color(colorInt)
    }.getOrNull()
}

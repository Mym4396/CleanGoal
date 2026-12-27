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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.LocalHospital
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.H2HSummary
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.SidelinePlayer
import com.cleangoal.app.feature.matches.MatchCard

/**
 * Strictly clean sports-only match analysis tab (H2H, Recent 5-Match Form, Injuries/Suspensions).
 * ZERO betting odds, ZERO predictions, ZERO expert tips!
 */
@Composable
fun MatchAnalysisTab(
    header: MatchDetailHeader,
    analysisState: UiState<MatchAnalysis>,
    onMatchClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (analysisState) {
        is UiState.Loading -> LoadingView(message = "正在加载对赛与战绩数据…", modifier = modifier)
        is UiState.Error -> ErrorRetryView(message = analysisState.message, onRetry = onRetry, modifier = modifier)
        is UiState.Empty -> EmptyStateView(
            title = analysisState.message ?: "暂无赛事分析数据",
            icon = Icons.Rounded.Analytics,
            modifier = modifier,
        )
        is UiState.Success -> {
            AnalysisContent(
                header = header,
                analysis = analysisState.data,
                onMatchClick = onMatchClick,
                onPlayerClick = onPlayerClick,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun AnalysisContent(
    header: MatchDetailHeader,
    analysis: MatchAnalysis,
    onMatchClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Section 1: H2H summary & recent head-to-head matches
        if (analysis.h2hSummary != null || analysis.h2hMatches.isNotEmpty()) {
            item(key = "h2h_title") {
                Text(
                    text = "历史交锋",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (analysis.h2hSummary != null) {
                item(key = "h2h_summary_bar") {
                    H2HSummaryCard(
                        homeName = header.homeTeamName,
                        awayName = header.awayTeamName,
                        summary = analysis.h2hSummary,
                        isDark = isDark,
                    )
                }
            }
            itemsIndexed(
                items = analysis.h2hMatches.take(5),
                key = { idx, match -> "h2h_${idx}_${match.matchId}" },
            ) { _, match ->
                MatchCard(
                    match = match,
                    showDatePrefix = true,
                    onClick = {
                        if (match.matchId.isNotBlank()) onMatchClick(match.matchId)
                    },
                )
            }
        }

        // Section 2: Recent Form (Home & Away)
        if (analysis.homeRecentMatches.isNotEmpty() || analysis.awayRecentMatches.isNotEmpty()) {
            item(key = "recent_form_title") {
                Text(
                    text = "近期战绩（近 5 场）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (analysis.homeRecentMatches.isNotEmpty()) {
                item(key = "home_recent_form") {
                    TeamRecentFormCard(
                        teamId = header.homeTeamId,
                        teamName = header.homeTeamName,
                        matches = analysis.homeRecentMatches.take(5),
                        isDark = isDark,
                        onMatchClick = onMatchClick,
                    )
                }
            }

            if (analysis.awayRecentMatches.isNotEmpty()) {
                item(key = "away_recent_form") {
                    TeamRecentFormCard(
                        teamId = header.awayTeamId,
                        teamName = header.awayTeamName,
                        matches = analysis.awayRecentMatches.take(5),
                        isDark = isDark,
                        onMatchClick = onMatchClick,
                    )
                }
            }
        }

        // Section 3: Sidelines (Injuries / Suspensions)
        if (analysis.homeSidelines.isNotEmpty() || analysis.awaySidelines.isNotEmpty()) {
            item(key = "sidelines_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalHospital,
                        contentDescription = null,
                        tint = LocalCleanGoalColors.current.relegationRed,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "伤停缺阵",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (analysis.homeSidelines.isNotEmpty()) {
                item(key = "home_sidelines") {
                    SidelinesCard(
                        teamName = header.homeTeamName,
                        players = analysis.homeSidelines,
                        isDark = isDark,
                        onPlayerClick = onPlayerClick,
                    )
                }
            }

            if (analysis.awaySidelines.isNotEmpty()) {
                item(key = "away_sidelines") {
                    SidelinesCard(
                        teamName = header.awayTeamName,
                        players = analysis.awaySidelines,
                        isDark = isDark,
                        onPlayerClick = onPlayerClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun H2HSummaryCard(
    homeName: String,
    awayName: String,
    summary: H2HSummary,
    isDark: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val total = (summary.homeWins + summary.draws + summary.awayWins).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$homeName ${summary.homeWins}胜",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = pureColors.winBadge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${summary.draws}平",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = pureColors.drawBadge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${summary.awayWins}胜 $awayName",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = pureColors.lossBadge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(999.dp)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (summary.homeWins > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.homeWins.toFloat() / total)
                            .fillMaxHeight()
                            .background(pureColors.winBadge),
                    )
                }
                if (summary.draws > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.draws.toFloat() / total)
                            .fillMaxHeight()
                            .background(pureColors.drawBadge),
                    )
                }
                if (summary.awayWins > 0) {
                    Box(
                        modifier = Modifier
                            .weight(summary.awayWins.toFloat() / total)
                            .fillMaxHeight()
                            .background(pureColors.lossBadge),
                    )
                }
            }
        }
    }
}

enum class FormOutcome(val label: String) {
    WIN("胜"),
    DRAW("平"),
    LOSS("负"),
}

fun resolveTeamOutcome(match: MatchSummary, teamId: String): FormOutcome? {
    val homeScore = match.homeScore ?: return null
    val awayScore = match.awayScore ?: return null
    val isHome = match.homeTeamId == teamId
    val isAway = match.awayTeamId == teamId
    if (!isHome && !isAway) return null

    val teamGoals = if (isHome) homeScore else awayScore
    val oppGoals = if (isHome) awayScore else homeScore
    return when {
        teamGoals > oppGoals -> FormOutcome.WIN
        teamGoals < oppGoals -> FormOutcome.LOSS
        else -> FormOutcome.DRAW
    }
}

@Composable
fun FormOutcomePill(
    outcome: FormOutcome,
    modifier: Modifier = Modifier,
) {
    val pureColors = LocalCleanGoalColors.current
    val bgColor = when (outcome) {
        FormOutcome.WIN -> pureColors.winBadge
        FormOutcome.DRAW -> pureColors.drawBadge
        FormOutcome.LOSS -> pureColors.lossBadge
    }
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = outcome.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun TeamRecentFormCard(
    teamId: String,
    teamName: String,
    matches: List<MatchSummary>,
    isDark: Boolean,
    onMatchClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = teamName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    matches.forEach { m ->
                        resolveTeamOutcome(m, teamId)?.let { outcome ->
                            FormOutcomePill(outcome = outcome)
                        }
                    }
                }
            }

            matches.forEach { match ->
                val outcome = resolveTeamOutcome(match, teamId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = match.matchId.isNotBlank()) { onMatchClick(match.matchId) }
                        .padding(vertical = 5.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = match.competitionName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(64.dp),
                    )
                    Text(
                        text = "${match.homeTeamName} ${match.homeScore ?: "-"}-${match.awayScore ?: "-"} ${match.awayTeamName}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (outcome != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        FormOutcomePill(outcome = outcome)
                    }
                }
            }
        }
    }
}

@Composable
private fun SidelinesCard(
    teamName: String,
    players: List<SidelinePlayer>,
    isDark: Boolean,
    onPlayerClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = teamName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            players.forEach { player ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !player.playerId.isNullOrBlank()) {
                            player.playerId?.let(onPlayerClick)
                        }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = player.playerName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = player.reason.ifBlank { "缺阵" },
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

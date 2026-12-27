package com.cleangoal.app.feature.matchdetail

import com.cleangoal.app.core.network.DataSourceConfig

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sports
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.ScoreDisplayStyle
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.CapsuleTabItem
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.PureCapsuleTabStrip
import com.cleangoal.app.core.ui.PureFloatingIconButton
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.feature.matches.MatchStatusBadge
import com.cleangoal.app.feature.matches.formatMatchKickoff
import kotlinx.coroutines.launch

private val MATCH_DETAIL_TABS = listOf("赛况", "阵容", "统计", "分析", "集锦资讯")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    viewModel: MatchDetailViewModel,
    onBackClick: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onCompetitionClick: (String, String) -> Unit,
    onMatchClick: (String) -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { MATCH_DETAIL_TABS.size })
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResumed(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecycleResumed(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onLifecycleResumed(false)
        }
    }

    val header = uiState.situation?.header
    val lineupsData = (uiState.lineupsState as? UiState.Success)?.data
    val capsuleTabs = remember {
        MATCH_DETAIL_TABS.mapIndexed { idx, label -> CapsuleTabItem(id = "md_$idx", label = label) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopAppBar(
            navigationIcon = {
                PureFloatingIconButton(
                    onClick = onBackClick,
                    contentDescription = "返回",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    modifier = Modifier.padding(start = 12.dp),
                )
            },
            title = {
                if (header != null) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = header.competitionId.isNotBlank()) {
                                onCompetitionClick(header.competitionId, header.competitionName)
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = buildString {
                                append(header.competitionName)
                                if (header.roundLabel.isNotBlank()) {
                                    append(" · ")
                                    append(header.roundLabel)
                                }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatMatchKickoff(header.startTimeEpochMillis, includeDate = true),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = "比赛详情",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            },
            actions = {
                PureFloatingIconButton(
                    onClick = viewModel::refresh,
                    contentDescription = "刷新赛况",
                    icon = Icons.Rounded.Refresh,
                )
                Spacer(modifier = Modifier.width(8.dp))
                PureFloatingIconButton(
                    onClick = {
                        val shareText = if (header != null) {
                            "${header.competitionName} ${header.homeTeamName} vs ${header.awayTeamName}\n${DataSourceConfig.matchShareUrl(header.matchId)}"
                        } else {
                            DataSourceConfig.matchShareUrl(uiState.matchId)
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "分享比赛"))
                        }
                    },
                    contentDescription = "分享比赛",
                    icon = Icons.Rounded.Share,
                )
                Spacer(modifier = Modifier.width(12.dp))
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colorScheme.background,
            ),
        )

        when (val situationState = uiState.situationState) {
            is UiState.Loading -> {
                LoadingView(message = "正在加载比赛赛况…")
            }
            is UiState.Error -> {
                ErrorRetryView(
                    message = situationState.message,
                    onRetry = viewModel::retrySituation,
                )
            }
            is UiState.Empty -> {
                ErrorRetryView(
                    message = situationState.message ?: "未找到该比赛信息",
                    onRetry = viewModel::retrySituation,
                )
            }
            is UiState.Success -> {
                val situation = situationState.data

                MatchHeroScoreboard(
                    header = situation.header,
                    lineups = lineupsData,
                    onTeamClick = onTeamClick,
                )

                // 5 clean sports-only capsule sub-tabs (ZERO odds/prediction/betting tabs!)
                PureCapsuleTabStrip(
                    items = capsuleTabs,
                    selectedIndex = pagerState.currentPage,
                    onSelect = { index ->
                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                )

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.weight(1f),
                ) { page ->
                    when (page) {
                        0 -> EventsTimelineTab(
                            header = situation.header,
                            events = situation.events,
                            onPlayerClick = onPlayerClick,
                        )
                        1 -> TacticalPitchLineupTab(
                            header = situation.header,
                            lineupsState = uiState.lineupsState,
                            onPlayerClick = onPlayerClick,
                            onRetry = viewModel::retryLineups,
                        )
                        2 -> MatchStatsTab(
                            header = situation.header,
                            stats = situation.stats,
                        )
                        3 -> MatchAnalysisTab(
                            header = situation.header,
                            analysisState = uiState.analysisState,
                            onMatchClick = onMatchClick,
                            onPlayerClick = onPlayerClick,
                            onRetry = viewModel::retryAnalysis,
                        )
                        4 -> MatchHighlightsAndNewsTab(
                            highlightsState = uiState.highlightsState,
                            relatedNewsState = uiState.relatedNewsState,
                            onArticleClick = onArticleClick,
                            onRetry = viewModel::retryHighlightsAndNews,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchHeroScoreboard(
    header: MatchDetailHeader,
    lineups: MatchLineups?,
    onTeamClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f
    val isLive = header.status == MatchStatus.PLAYING

    val venue = header.venueName?.takeIf { it.isNotBlank() } ?: lineups?.venueName
    val referee = header.referee?.takeIf { it.isNotBlank() } ?: lineups?.referee
    val weather = buildString {
        val w = header.weather?.takeIf { it.isNotBlank() } ?: lineups?.weather
        if (!w.isNullOrBlank()) append(w)
        if (!header.temperature.isNullOrBlank()) {
            if (isNotEmpty()) append(" · ")
            append(header.temperature)
        }
    }.takeIf { it.isNotBlank() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(
            width = if (isLive || isDark) 1.dp else 0.5.dp,
            color = if (isLive) pureColors.liveRed.copy(alpha = 0.5f) else colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Home team column
                HeroTeamColumn(
                    name = header.homeTeamName,
                    logoUrl = header.homeTeamLogo,
                    rank = header.homeRank,
                    onClick = { onTeamClick(header.homeTeamId) },
                    modifier = Modifier.weight(1f),
                )

                // Center scoreboard
                Column(
                    modifier = Modifier.width(116.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MatchStatusBadge(
                        status = header.status,
                        minuteDisplay = header.minuteDisplay,
                        kickoffDisplay = formatMatchKickoff(header.startTimeEpochMillis, includeDate = false),
                    )

                    val hasScore = header.homeScore != null && header.awayScore != null
                    if (header.status == MatchStatus.FIXTURE || header.status == MatchStatus.POSTPONED || !hasScore) {
                        Text(
                            text = "VS",
                            style = ScoreDisplayStyle,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            text = "${header.homeScore} - ${header.awayScore}",
                            style = ScoreDisplayStyle,
                            color = if (isLive) pureColors.liveRed else colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }

                    val subScore = buildList {
                        if (header.homeHalftimeScore != null && header.awayHalftimeScore != null) {
                            add("半场 ${header.homeHalftimeScore}-${header.awayHalftimeScore}")
                        }
                        if (header.homePenaltyScore != null && header.awayPenaltyScore != null) {
                            add("点球 ${header.homePenaltyScore}-${header.awayPenaltyScore}")
                        }
                    }.joinToString(" · ")

                    if (subScore.isNotEmpty()) {
                        Text(
                            text = subScore,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Away team column
                HeroTeamColumn(
                    name = header.awayTeamName,
                    logoUrl = header.awayTeamLogo,
                    rank = header.awayRank,
                    onClick = { onTeamClick(header.awayTeamId) },
                    modifier = Modifier.weight(1f),
                )
            }

            if (venue != null || weather != null || referee != null) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (venue != null) {
                        MetaInfoChip(icon = Icons.Rounded.LocationOn, text = venue)
                    }
                    if (weather != null) {
                        MetaInfoChip(icon = Icons.Rounded.WbSunny, text = weather)
                    }
                    if (referee != null) {
                        MetaInfoChip(icon = Icons.Rounded.Sports, text = "裁判 $referee")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTeamColumn(
    name: String,
    logoUrl: String?,
    rank: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SafeAsyncImage(
            url = logoUrl,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            bypassDataSaver = true,
            placeholderColor = Color.Transparent,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (rank != null && rank > 0) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = "排名第 $rank",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaInfoChip(
    icon: ImageVector,
    text: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

package com.cleangoal.app.feature.entity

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.TeamLeaderItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamSquadMember
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.model.TeamTrophy
import com.cleangoal.app.feature.competition.StandingRowItem
import com.cleangoal.app.feature.competition.resolveZoneColor
import com.cleangoal.app.feature.matchdetail.CompactArticleCard
import com.cleangoal.app.feature.matchdetail.FormOutcomePill
import com.cleangoal.app.feature.matchdetail.resolveTeamOutcome
import com.cleangoal.app.feature.matches.MatchCard
import kotlinx.coroutines.launch

private val TEAM_DETAIL_TABS = listOf("概览", "赛程", "阵容", "资讯", "荣誉")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    viewModel: TeamDetailViewModel,
    onBackClick: () -> Unit,
    onMatchClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onTeamClick: (String) -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colorScheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { TEAM_DETAIL_TABS.size })
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                    )
                }
            },
            title = {
                Text(
                    text = uiState.profile?.name?.ifBlank { "球队详情" } ?: "球队详情",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colorScheme.background,
            ),
        )

        when (val profileState = uiState.profileState) {
            is UiState.Loading -> {
                LoadingView(message = "正在加载球队档案…")
            }
            is UiState.Error -> {
                ErrorRetryView(
                    message = profileState.message,
                    onRetry = viewModel::retryProfile,
                )
            }
            is UiState.Empty -> {
                ErrorRetryView(
                    message = profileState.message ?: "未找到球队资料",
                    onRetry = viewModel::retryProfile,
                )
            }
            is UiState.Success -> {
                val profile = profileState.data

                TeamHeroHeader(
                    profile = profile,
                    isPrimaryTeam = uiState.isPrimaryTeam,
                    isFavorite = uiState.isFavorite,
                    onTogglePrimaryTeam = viewModel::togglePrimaryTeam,
                    onToggleFavorite = viewModel::toggleFavorite,
                )

                ScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = colorScheme.background,
                    contentColor = colorScheme.primary,
                    edgePadding = 12.dp,
                    indicator = { tabPositions ->
                        if (pagerState.currentPage < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                                color = colorScheme.primary,
                            )
                        }
                    },
                    divider = {
                        HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                    },
                ) {
                    TEAM_DETAIL_TABS.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                            },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (pagerState.currentPage == index) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    },
                                )
                            },
                            selectedContentColor = colorScheme.primary,
                            unselectedContentColor = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.weight(1f),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (page) {
                            0 -> TeamOverviewTab(
                                teamId = uiState.teamId,
                                statsState = uiState.statsState,
                                onTeamClick = onTeamClick,
                                onPlayerClick = onPlayerClick,
                                onRetry = viewModel::retryStats,
                            )
                            1 -> TeamScheduleTab(
                                teamId = uiState.teamId,
                                scheduleState = uiState.scheduleState,
                                onMatchClick = onMatchClick,
                                onRetry = viewModel::retrySchedule,
                            )
                            2 -> TeamSquadTab(
                                squadState = uiState.squadState,
                                onPlayerClick = onPlayerClick,
                                onRetry = viewModel::retrySquad,
                            )
                            3 -> TeamNewsTab(
                                newsState = uiState.newsState,
                                hasMore = !uiState.nextNewsPageUrl.isNullOrBlank(),
                                isLoadingMore = uiState.isLoadingMoreNews,
                                onLoadMore = viewModel::loadMoreNews,
                                onArticleClick = onArticleClick,
                                onRetry = viewModel::retryNews,
                            )
                            4 -> TeamHonorsTab(trophies = profile.trophies)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamHeroHeader(
    profile: TeamProfile,
    isPrimaryTeam: Boolean,
    isFavorite: Boolean,
    onTogglePrimaryTeam: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SafeAsyncImage(
                    url = profile.logoUrl,
                    contentDescription = profile.name,
                    contentScale = ContentScale.Fit,
                    bypassDataSaver = true,
                    placeholderColor = Color.Transparent,
                    modifier = Modifier.size(62.dp),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (profile.englishName.isNotBlank()) {
                        Text(
                            text = profile.englishName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val metaItems = buildList {
                        val location = listOf(profile.country, profile.city)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        if (location.isNotBlank()) add(location)
                        if (profile.founded.isNotBlank()) add("成立于 ${profile.founded}")
                        if (profile.venueName.isNotBlank()) {
                            val cap = profile.venueCapacity.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            add("${profile.venueName}$cap")
                        }
                    }

                    if (metaItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            metaItems.forEach { info ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = colorScheme.surfaceContainer,
                                ) {
                                    Text(
                                        text = info,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Team & Favorite Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onTogglePrimaryTeam,
                    modifier = Modifier.weight(1f),
                    colors = if (isPrimaryTeam) {
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.onPrimaryContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = if (isPrimaryTeam) Icons.Rounded.Shield else Icons.Outlined.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPrimaryTeam) "已是我的主队" else "设为我的主队",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onToggleFavorite,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (isFavorite) pureColors.yellowCard else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isFavorite) "已关注" else "关注",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamOverviewTab(
    teamId: String,
    statsState: UiState<TeamStatisticSummary>,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    when (statsState) {
        is UiState.Loading -> LoadingView(message = "正在加载球队数据概览…")
        is UiState.Error -> ErrorRetryView(message = statsState.message, onRetry = onRetry)
        is UiState.Empty -> EmptyStateView(
            title = statsState.message ?: "暂无统计数据",
            icon = Icons.Rounded.Leaderboard,
        )
        is UiState.Success -> {
            val stats = statsState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Season summary KPI strip
                item(key = "team_kpi_card") {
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
                            Text(
                                text = if (stats.seasonName.isNotBlank()) {
                                    "${stats.seasonName} 赛季表现"
                                } else {
                                    "本赛季表现"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                KpiStatItem(
                                    label = "排名",
                                    value = stats.leagueRank?.let { "第$it" } ?: "-",
                                    highlight = true,
                                )
                                KpiStatItem(
                                    label = "积分",
                                    value = stats.points?.toString() ?: "-",
                                    highlight = true,
                                )
                                KpiStatItem(
                                    label = "胜/平/负",
                                    value = "${stats.won}/${stats.drawn}/${stats.lost}",
                                )
                                KpiStatItem(
                                    label = "进/失球",
                                    value = "${stats.goalsFor ?: "-"}/${stats.goalsAgainst ?: "-"}",
                                )
                            }
                        }
                    }
                }

                // Nearby standings mini-table
                if (stats.nearbyStandings.isNotEmpty()) {
                    item(key = "nearby_standings_title") {
                        Text(
                            text = "联赛积分榜位置",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    item(key = "nearby_standings_table") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                            border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                stats.nearbyStandings.forEachIndexed { idx, row ->
                                    StandingRowItem(
                                        row = row,
                                        zoneColor = resolveZoneColor(row.zoneType),
                                        highlight = row.teamId == teamId,
                                        onClick = { onTeamClick(row.teamId) },
                                    )
                                    if (idx < stats.nearbyStandings.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Squad leaders
                if (stats.leaders.isNotEmpty()) {
                    item(key = "team_leaders_title") {
                        Text(
                            text = "队内核心数据王",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    itemsIndexed(
                        items = stats.leaders,
                        key = { idx, leader -> "leader_${idx}_${leader.statLabel}_${leader.playerId}" },
                    ) { _, leader ->
                        TeamLeaderCard(
                            leader = leader,
                            isDark = isDark,
                            onClick = {
                                if (leader.playerId.isNotBlank()) onPlayerClick(leader.playerId)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiStatItem(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.Bold,
            color = if (highlight) colorScheme.primary else colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TeamLeaderCard(
    leader: TeamLeaderItem,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SafeAsyncImage(
                url = leader.playerAvatar,
                contentDescription = leader.playerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = leader.playerName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = leader.statLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.7f),
            ) {
                Text(
                    text = leader.value,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun TeamScheduleTab(
    teamId: String,
    scheduleState: UiState<List<MatchSummary>>,
    onMatchClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (scheduleState) {
        is UiState.Loading -> LoadingView(message = "正在加载球队赛程…")
        is UiState.Error -> ErrorRetryView(message = scheduleState.message, onRetry = onRetry)
        is UiState.Empty -> EmptyStateView(
            title = scheduleState.message ?: "暂无赛程安排",
            icon = Icons.Rounded.CalendarMonth,
        )
        is UiState.Success -> {
            val matches = scheduleState.data
            val recentPlayed = matches
                .filter { it.status == MatchStatus.PLAYED }
                .sortedByDescending { it.startTimeEpochMillis }
                .take(5)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (recentPlayed.isNotEmpty()) {
                    item(key = "team_recent_form_strip") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "近期走势",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                recentPlayed.forEach { m ->
                                    resolveTeamOutcome(m, teamId)?.let { outcome ->
                                        FormOutcomePill(outcome = outcome)
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = matches,
                    key = { idx, match -> "team_match_${idx}_${match.matchId}" },
                ) { _, match ->
                    MatchCard(
                        match = match,
                        highlightTeamId = teamId,
                        showDatePrefix = true,
                        onClick = {
                            if (match.matchId.isNotBlank()) onMatchClick(match.matchId)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamSquadTab(
    squadState: UiState<List<TeamSquadGroup>>,
    onPlayerClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    when (squadState) {
        is UiState.Loading -> LoadingView(message = "正在加载一线队阵容…")
        is UiState.Error -> ErrorRetryView(message = squadState.message, onRetry = onRetry)
        is UiState.Empty -> EmptyStateView(
            title = squadState.message ?: "暂无阵容信息",
            icon = Icons.Rounded.Groups,
        )
        is UiState.Success -> {
            val groups = squadState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                groups.forEachIndexed { groupIdx, group ->
                    item(key = "squad_group_${groupIdx}_${group.groupTitle}") {
                        Text(
                            text = "${group.groupTitle} (${group.members.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    item(key = "squad_card_${groupIdx}_${group.groupTitle}") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                            border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                group.members.forEachIndexed { idx, member ->
                                    SquadMemberRow(
                                        member = member,
                                        onClick = { onPlayerClick(member.playerId) },
                                    )
                                    if (idx < group.members.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colorScheme.outlineVariant.copy(alpha = 0.6f),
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

@Composable
private fun SquadMemberRow(
    member: TeamSquadMember,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = member.playerId.isNotBlank(), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SafeAsyncImage(
            url = member.avatarUrl,
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = member.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOf(member.nationality, member.age)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (member.shirtNumber.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = "#${member.shirtNumber}",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TeamNewsTab(
    newsState: UiState<List<NewsArticle>>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onArticleClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f

    when (newsState) {
        is UiState.Loading -> LoadingView(message = "正在加载球队资讯…")
        is UiState.Error -> ErrorRetryView(message = newsState.message, onRetry = onRetry)
        is UiState.Empty -> EmptyStateView(
            title = newsState.message ?: "暂无相关资讯",
            icon = Icons.Rounded.Newspaper,
        )
        is UiState.Success -> {
            val articles = newsState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = articles,
                    key = { idx, item -> "team_news_${idx}_${item.id}" },
                ) { idx, article ->
                    if (hasMore && idx >= articles.lastIndex - 3) {
                        LaunchedEffect(articles.size) { onLoadMore() }
                    }
                    CompactArticleCard(
                        article = article,
                        isDark = isDark,
                        onClick = {
                            if (article.id.isNotBlank()) onArticleClick(article.id)
                        },
                    )
                }

                if (isLoadingMore) {
                    item(key = "loading_more_team_news") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamHonorsTab(
    trophies: List<TeamTrophy>,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    if (trophies.isEmpty()) {
        EmptyStateView(
            title = "暂无荣誉记录",
            icon = Icons.Rounded.EmojiEvents,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            items = trophies,
            key = { idx, trophy -> "trophy_${idx}_${trophy.competitionName}_${trophy.count}" },
        ) { _, trophy ->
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = pureColors.yellowCard,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = trophy.competitionName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${trophy.count} 冠",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (trophy.seasons.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            trophy.seasons.forEach { season ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = colorScheme.surfaceContainer,
                                ) {
                                    Text(
                                        text = season,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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

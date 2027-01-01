package com.cleangoal.app.feature.myteam

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.LocalFeedCardStyle
import com.cleangoal.app.core.theme.MatchRowScoreStyle
import com.cleangoal.app.core.theme.StandingsNumberStyle
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.LocalDataSaverMode
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.MatchRowShimmerPlaceholder
import com.cleangoal.app.core.ui.NewsItemShimmerPlaceholder
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.CleanGoalMotion
import com.cleangoal.app.core.ui.PureSegmentedPillBar
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.ShimmerBox
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.model.TeamLeaderItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamSquadMember
import com.cleangoal.app.domain.model.TeamStatisticSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTeamScreen(
    viewModel: MyTeamViewModel,
    onOpenTeamDetail: (teamId: String) -> Unit,
    onOpenMatchDetail: (matchId: String) -> Unit,
    onOpenArticleDetail: (articleId: String) -> Unit,
    onOpenPlayerDetail: (playerId: String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomPadding = LocalFloatingNavBarBottomPadding.current
    val colorScheme = MaterialTheme.colorScheme
    val activeHubListState = rememberLazyListState()
    val pickerListState = rememberLazyListState()
    val autoScrollController = rememberTabAutoScrollController()

    LaunchedEffect(state.hasPrimaryTeam) {
        autoScrollController.cancel()
    }

    ObserveTabReselect(route = Routes.MyTeam) {
        if (state.isLoadingPreferences || state.isSwitcherOpen) return@ObserveTabReselect
        if (state.hasPrimaryTeam) {
            val action = decideTabReselectAction(
                firstVisibleItemIndex = activeHubListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = activeHubListState.firstVisibleItemScrollOffset,
                canScrollBackward = activeHubListState.canScrollBackward,
                canScrollForward = activeHubListState.canScrollForward,
                targetTopIndex = 0,
                topBarHeightOffset = 0f,
                isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
                isRefreshing = state.isRefreshing || state.isInitialLoading,
                hasScrollableItems = true,
            )
            when (action) {
                TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                    listState = activeHubListState,
                    targetIndex = 0,
                )
                TabReselectAction.REFRESH -> viewModel.refresh()
                TabReselectAction.IGNORE -> Unit
            }
        } else {
            val action = decideTabReselectAction(
                firstVisibleItemIndex = pickerListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = pickerListState.firstVisibleItemScrollOffset,
                canScrollBackward = pickerListState.canScrollBackward,
                canScrollForward = pickerListState.canScrollForward,
                targetTopIndex = 0,
                topBarHeightOffset = 0f,
                isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
                isRefreshing = state.isSearchingTeams,
                hasScrollableItems = true,
            )
            when (action) {
                TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                    listState = pickerListState,
                    targetIndex = 0,
                )
                TabReselectAction.REFRESH -> {
                    if (!state.searchError.isNullOrBlank()) {
                        viewModel.retrySearch()
                    }
                }
                TabReselectAction.IGNORE -> Unit
            }
        }
    }

    val dataSourceRevision by DataSourceConfig.revision.collectAsStateWithLifecycle()
    var lastHandledRevision by remember { mutableLongStateOf(dataSourceRevision) }
    LaunchedEffect(dataSourceRevision) {
        if (dataSourceRevision != lastHandledRevision) {
            lastHandledRevision = dataSourceRevision
            if (DataSourceConfig.isConfigured) {
                viewModel.refresh()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        AnimatedContent(
            targetState = when {
                state.isLoadingPreferences -> 0
                !state.hasPrimaryTeam -> 1
                else -> 2
            },
            transitionSpec = {
                (fadeIn(animationSpec = CleanGoalMotion.effectsEnter(260)) +
                    scaleIn(
                        initialScale = 0.98f,
                        animationSpec = CleanGoalMotion.effectsEnter(260),
                    )) togetherWith fadeOut(animationSpec = CleanGoalMotion.effectsExit(180))
            },
            label = "my_team_mode_transition",
            modifier = Modifier.fillMaxSize(),
        ) { mode ->
            when (mode) {
                0 -> LoadingView(message = "正在载入主队信息…")

                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "选择主队",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colorScheme.background,
                            ),
                        )
                        TeamPickerContent(
                            searchQuery = state.searchQuery,
                            isSearching = state.isSearchingTeams,
                            searchResults = state.searchResults,
                            searchError = state.searchError,
                            selectedLeague = state.selectedLeagueFilter,
                            popularClubs = state.popularClubs,
                            selectedTeamId = state.primaryTeamId,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onRetrySearch = viewModel::retrySearch,
                            onSelectLeague = viewModel::selectLeagueFilter,
                            onSelectTeam = viewModel::selectPrimaryTeam,
                            bottomPadding = bottomPadding,
                            showWelcomeHeader = true,
                            listState = pickerListState,
                        )
                    }
                }

                else -> {
                    ActiveMyTeamHub(
                        state = state,
                        bottomPadding = bottomPadding,
                        listState = activeHubListState,
                        onRefresh = viewModel::refresh,
                        onRetryHub = viewModel::retryHub,
                        onOpenSwitcher = viewModel::openSwitcher,
                        onSelectSubTab = viewModel::selectSubTab,
                        onLoadMoreNews = viewModel::loadMoreNews,
                        onOpenTeamDetail = onOpenTeamDetail,
                        onOpenMatchDetail = onOpenMatchDetail,
                        onOpenArticleDetail = onOpenArticleDetail,
                        onOpenPlayerDetail = onOpenPlayerDetail,
                    )
                }
            }
        }
    }

    if (state.isSwitcherOpen) {
        TeamSwitcherSheet(
            primaryTeamId = state.primaryTeamId,
            followedTeams = state.followedTeams,
            popularClubs = state.popularClubs,
            selectedLeague = state.selectedLeagueFilter,
            searchQuery = state.searchQuery,
            isSearching = state.isSearchingTeams,
            searchResults = state.searchResults,
            searchError = state.searchError,
            onDismiss = viewModel::closeSwitcher,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onRetrySearch = viewModel::retrySearch,
            onSelectLeague = viewModel::selectLeagueFilter,
            onSelectPrimaryTeam = viewModel::selectPrimaryTeam,
            onToggleFollowTeam = viewModel::toggleFollowTeam,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveMyTeamHub(
    state: MyTeamUiState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onRetryHub: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onSelectSubTab: (MyTeamSubTab) -> Unit,
    onLoadMoreNews: () -> Unit,
    onOpenTeamDetail: (teamId: String) -> Unit,
    onOpenMatchDetail: (matchId: String) -> Unit,
    onOpenArticleDetail: (articleId: String) -> Unit,
    onOpenPlayerDetail: (playerId: String) -> Unit,
) {
    val teamId = state.primaryTeamId ?: return
    val teamName = state.primaryTeamName.orEmpty()

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = bottomPadding + 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "team_hero_card") {
                MyTeamHeroCard(
                    teamName = teamName,
                    teamLogoUrl = state.primaryTeamLogoUrl,
                    profile = state.teamProfile,
                    stats = state.statisticSummary,
                    onSwitchTeam = onOpenSwitcher,
                    onOpenFullTeamPage = { onOpenTeamDetail(teamId) },
                )
            }

            if (state.isInitialLoading) {
                item(key = "hub_loading_skeleton") {
                    MyTeamHubSkeleton()
                }
            } else if (!state.hubError.isNullOrBlank()) {
                item(key = "hub_error") {
                    ErrorRetryView(
                        message = state.hubError,
                        onRetry = onRetryHub,
                        modifier = Modifier.height(280.dp),
                    )
                }
            } else {
                state.nextOrLiveMatch?.let { spotlightMatch ->
                    item(key = "next_or_live_match") {
                        NextMatchSpotlightCard(
                            match = spotlightMatch,
                            showMatchScores = state.showMatchScores,
                            onClick = { onOpenMatchDetail(spotlightMatch.matchId) },
                        )
                    }
                }

                if (state.recentForm.isNotEmpty()) {
                    item(key = "recent_form_strip") {
                        RecentFormSection(
                            recentForm = state.recentForm,
                            showMatchScores = state.showMatchScores,
                            onMatchClick = onOpenMatchDetail,
                        )
                    }
                }

                item(key = "sub_section_switcher") {
                    SubSectionSegmentedBar(
                        selectedTab = state.selectedSubTab,
                        onSelectTab = onSelectSubTab,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                when (state.selectedSubTab) {
                    MyTeamSubTab.NEWS -> {
                        myTeamNewsSection(
                            articles = state.newsArticles,
                            hasMore = !state.newsNextPageUrl.isNullOrBlank(),
                            isLoadingMore = state.isLoadingMoreNews,
                            newsError = state.newsError,
                            onLoadMore = onLoadMoreNews,
                            onRetry = onRefresh,
                            onOpenArticle = onOpenArticleDetail,
                        )
                    }

                    MyTeamSubTab.SCHEDULE -> {
                        myTeamScheduleSection(
                            primaryTeamId = teamId,
                            upcomingMatches = state.upcomingMatches,
                            recentMatches = state.recentMatches,
                            showMatchScores = state.showMatchScores,
                            onOpenMatch = onOpenMatchDetail,
                        )
                    }

                    MyTeamSubTab.DATA_SQUAD -> {
                        myTeamDataAndSquadSection(
                            primaryTeamId = teamId,
                            stats = state.statisticSummary,
                            squadGroups = state.squadGroups,
                            onOpenTeamDetail = onOpenTeamDetail,
                            onOpenPlayerDetail = onOpenPlayerDetail,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyTeamHeroCard(
    teamName: String,
    teamLogoUrl: String?,
    profile: TeamProfile?,
    stats: TeamStatisticSummary?,
    onSwitchTeam: () -> Unit,
    onOpenFullTeamPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(horizontal = spec.contentHorizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colorScheme.surfaceContainer)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!teamLogoUrl.isNullOrBlank()) {
                        SafeAsyncImage(
                            url = teamLogoUrl,
                            contentDescription = teamName,
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            placeholderColor = Color.Transparent,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = teamName,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = teamName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "主队",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    val subtitle = buildList {
                        profile?.englishName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        profile?.venueName?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }.joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (stats != null && (stats.leagueRank != null || stats.points != null || stats.won + stats.drawn + stats.lost > 0)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TeamSeasonPill(stats = stats)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onSwitchTeam,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "切换主队",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }

                OutlinedButton(
                    onClick = onOpenFullTeamPage,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = "查看完整球队页",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamSeasonPill(
    stats: TeamStatisticSummary,
) {
    val colorScheme = MaterialTheme.colorScheme
    val parts = buildList {
        stats.leagueRank?.let { add("第${it}名") }
        if (stats.won > 0 || stats.drawn > 0 || stats.lost > 0) {
            add("${stats.won}胜${stats.drawn}平${stats.lost}负")
        }
        stats.points?.let { add("${it}分") }
    }
    if (parts.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colorScheme.secondaryContainer,
    ) {
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun NextMatchSpotlightCard(
    match: MatchSummary,
    showMatchScores: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f
    val isLive = match.status == MatchStatus.PLAYING

    val livePulseAlpha = if (isLive) {
        val transition = rememberInfiniteTransition(label = "live_pulse")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "live_dot_alpha",
        )
        alpha
    } else {
        1f
    }

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val metaText = buildList {
                    add(if (isLive) "正在进行" else "下一场比赛")
                    if (match.competitionName.isNotBlank()) add(match.competitionName)
                    if (match.roundLabel.isNotBlank()) add(match.roundLabel)
                }.joinToString(" · ")
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (isLive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = pureColors.liveRed.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(livePulseAlpha)
                                    .clip(CircleShape)
                                    .background(pureColors.liveRed),
                            )
                            Text(
                                text = match.minuteDisplay?.takeIf { it.isNotBlank() } ?: "进行中",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = pureColors.liveRed,
                            )
                        }
                    }
                } else {
                    Text(
                        text = DateTimeUtils.formatLocalKickoff(match.startTimeEpochMillis),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SafeAsyncImage(
                        url = match.homeTeamLogo,
                        contentDescription = match.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = match.homeTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(
                    modifier = Modifier.width(88.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val centerText = when {
                        match.status == MatchStatus.FIXTURE -> "VS"
                        !showMatchScores -> "• - •"
                        match.homeScore != null && match.awayScore != null -> "${match.homeScore} - ${match.awayScore}"
                        else -> "VS"
                    }
                    Text(
                        text = centerText,
                        style = MatchRowScoreStyle,
                        color = if (isLive) pureColors.liveRed else colorScheme.onSurface,
                    )
                    if (isLive && showMatchScores && match.homeHalftimeScore != null && match.awayHalftimeScore != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "半场 ${match.homeHalftimeScore}-${match.awayHalftimeScore}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SafeAsyncImage(
                        url = match.awayTeamLogo,
                        contentDescription = match.awayTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = match.awayTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentFormSection(
    recentForm: List<RecentFormItem>,
    showMatchScores: Boolean,
    onMatchClick: (matchId: String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "近 ${recentForm.size} 场战绩",
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                recentForm.forEach { item ->
                    val badgeColor = formResultColor(item.result, pureColors)
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.result.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                        )
                    }
                }
            }
        }

        val formTileSpec = MyTeamCardStyle.styleSpec(
            style = LocalFeedCardStyle.current,
            isDark = isDark,
            variant = MyTeamCardStyle.Variant.GRID_TILE,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = recentForm,
                key = { "form_${it.match.matchId}" },
            ) { item ->
                val badgeColor = formResultColor(item.result, pureColors)
                MyTeamCardContainer(
                    spec = formTileSpec,
                    modifier = Modifier.width(136.dp),
                    onClick = { onMatchClick(item.match.matchId) },
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = badgeColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = if (showMatchScores) {
                                        "${item.result.label} ${item.scoreDisplay}"
                                    } else {
                                        "${item.result.label} •-•"
                                    },
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = if (item.isHome) "主" else "客",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SafeAsyncImage(
                                url = item.opponentLogo,
                                contentDescription = item.opponentName,
                                contentScale = ContentScale.Fit,
                                bypassDataSaver = true,
                                placeholderColor = Color.Transparent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "vs ${item.opponentName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = item.match.competitionName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubSectionSegmentedBar(
    selectedTab: MyTeamSubTab,
    onSelectTab: (MyTeamSubTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = MyTeamSubTab.entries
    val labels = tabs.map { it.label }
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    PureSegmentedPillBar(
        labels = labels,
        selectedIndex = selectedIndex,
        onSelect = { index -> onSelectTab(tabs[index]) },
        modifier = modifier.fillMaxWidth(),
    )
}

private fun LazyListScope.myTeamNewsSection(
    articles: List<NewsArticle>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    newsError: String?,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenArticle: (articleId: String) -> Unit,
) {
    if (articles.isEmpty()) {
        item(key = "news_empty_or_error") {
            if (!newsError.isNullOrBlank()) {
                ErrorRetryView(
                    message = newsError,
                    onRetry = onRetry,
                    modifier = Modifier.height(220.dp),
                )
            } else {
                EmptyStateView(
                    title = "暂无主队资讯",
                    subtitle = "当前暂无符合筛选条件的主队资讯",
                    modifier = Modifier.height(220.dp),
                )
            }
        }
        return
    }

    itemsIndexed(
        items = articles,
        key = { _, article -> "myteam_news_${article.id}" },
    ) { index, article ->
        if (hasMore && !isLoadingMore && index >= articles.lastIndex - 3) {
            LaunchedEffect(articles.size) {
                onLoadMore()
            }
        }
        MyTeamNewsCard(
            article = article,
            onClick = { onOpenArticle(article.id) },
        )
    }

    if (isLoadingMore) {
        item(key = "news_loading_more") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
    } else if (hasMore) {
        item(key = "news_load_more_btn") {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(onClick = onLoadMore) {
                    Text(text = "加载更多主队资讯")
                }
            }
        }
    }
}

@Composable
private fun MyTeamNewsCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )
    val isDataSaver = LocalDataSaverMode.current
    val showThumb = !article.thumbUrl.isNullOrBlank() && !isDataSaver

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spec.contentHorizontalPadding, vertical = spec.contentVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (article.isTop) {
                        MetaBadge(
                            text = "置顶",
                            containerColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.onPrimaryContainer,
                            icon = Icons.Rounded.PushPin,
                        )
                    } else if (!article.label.isNullOrBlank()) {
                        MetaBadge(
                            text = article.label,
                            containerColor = colorScheme.secondaryContainer,
                            contentColor = colorScheme.onSecondaryContainer,
                        )
                    }
                    if (article.isVideo) {
                        MetaBadge(
                            text = "视频",
                            containerColor = colorScheme.tertiaryContainer,
                            contentColor = colorScheme.onTertiaryContainer,
                            icon = Icons.Rounded.PlayCircleOutline,
                        )
                    }

                    val timeLabel = when {
                        article.publishedAtEpochSec > 0L -> DateTimeUtils.formatRelativeTime(article.publishedAtEpochSec)
                        article.displayTime.isNotBlank() -> article.displayTime
                        else -> ""
                    }
                    if (timeLabel.isNotBlank()) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    if (article.showComments) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = article.commentsCount.toString(),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (showThumb) {
                SafeAsyncImage(
                    url = article.thumbUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 102.dp, height = 72.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(11.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

private fun LazyListScope.myTeamScheduleSection(
    primaryTeamId: String,
    upcomingMatches: List<MatchSummary>,
    recentMatches: List<MatchSummary>,
    showMatchScores: Boolean,
    onOpenMatch: (matchId: String) -> Unit,
) {
    if (upcomingMatches.isEmpty() && recentMatches.isEmpty()) {
        item(key = "schedule_empty") {
            EmptyStateView(
                title = "暂无主队赛程信息",
                icon = Icons.Rounded.SportsSoccer,
                modifier = Modifier.height(220.dp),
            )
        }
        return
    }

    if (upcomingMatches.isNotEmpty()) {
        item(key = "schedule_upcoming_header") {
            SectionHeaderLabel(
                title = "即将开赛 (${upcomingMatches.size})",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        items(
            items = upcomingMatches,
            key = { "upcoming_${it.matchId}" },
        ) { match ->
            TeamScheduleMatchRow(
                primaryTeamId = primaryTeamId,
                match = match,
                showMatchScores = showMatchScores,
                onClick = { onOpenMatch(match.matchId) },
            )
        }
    }

    if (recentMatches.isNotEmpty()) {
        item(key = "schedule_recent_header") {
            SectionHeaderLabel(
                title = "已结束赛果 (${recentMatches.size})",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        items(
            items = recentMatches,
            key = { "recent_${it.matchId}" },
        ) { match ->
            TeamScheduleMatchRow(
                primaryTeamId = primaryTeamId,
                match = match,
                showMatchScores = showMatchScores,
                onClick = { onOpenMatch(match.matchId) },
            )
        }
    }
}

@Composable
private fun TeamScheduleMatchRow(
    primaryTeamId: String,
    match: MatchSummary,
    showMatchScores: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f
    val formItem = if (match.status == MatchStatus.PLAYED) {
        MyTeamViewModel.toRecentFormItem(primaryTeamId, match)
    } else {
        null
    }

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spec.contentHorizontalPadding, vertical = spec.contentVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = listOf(match.competitionName, match.roundLabel)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (formItem != null) {
                        val badgeColor = formResultColor(formItem.result, pureColors)
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = badgeColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = formItem.result.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    val statusLabel = when (match.status) {
                        MatchStatus.PLAYING -> match.minuteDisplay?.takeIf { it.isNotBlank() } ?: "进行中"
                        MatchStatus.PLAYED -> DateTimeUtils.formatLocalKickoff(match.startTimeEpochMillis)
                        MatchStatus.FIXTURE -> DateTimeUtils.formatLocalKickoff(match.startTimeEpochMillis)
                        MatchStatus.POSTPONED -> "推迟"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (match.status == MatchStatus.PLAYING) pureColors.liveRed else colorScheme.onSurfaceVariant,
                        fontWeight = if (match.status == MatchStatus.PLAYING) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = match.homeTeamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (match.homeTeamId == primaryTeamId) FontWeight.Bold else FontWeight.Normal,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SafeAsyncImage(
                        url = match.homeTeamLogo,
                        contentDescription = match.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(24.dp),
                    )
                }

                val scoreText = when {
                    match.status == MatchStatus.FIXTURE -> "VS"
                    match.status == MatchStatus.POSTPONED -> "--"
                    !showMatchScores -> "• - •"
                    match.homeScore != null && match.awayScore != null -> "${match.homeScore} - ${match.awayScore}"
                    else -> "VS"
                }
                Text(
                    text = scoreText,
                    style = MatchRowScoreStyle,
                    color = if (match.status == MatchStatus.PLAYING) pureColors.liveRed else colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(74.dp),
                )

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    SafeAsyncImage(
                        url = match.awayTeamLogo,
                        contentDescription = match.awayTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = match.awayTeamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (match.awayTeamId == primaryTeamId) FontWeight.Bold else FontWeight.Normal,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.myTeamDataAndSquadSection(
    primaryTeamId: String,
    stats: TeamStatisticSummary?,
    squadGroups: List<TeamSquadGroup>,
    onOpenTeamDetail: (teamId: String) -> Unit,
    onOpenPlayerDetail: (playerId: String) -> Unit,
) {
    if (stats == null && squadGroups.isEmpty()) {
        item(key = "data_squad_empty") {
            EmptyStateView(
                title = "暂无球队统计与阵容数据",
                actionLabel = "前往完整球队页",
                onAction = { onOpenTeamDetail(primaryTeamId) },
                icon = Icons.Rounded.Leaderboard,
                modifier = Modifier.height(220.dp),
            )
        }
        return
    }

    if (stats != null) {
        item(key = "team_core_stats_card") {
            TeamCoreStatsCard(
                stats = stats,
            )
        }

        if (stats.leaders.isNotEmpty()) {
            item(key = "team_leaders_card") {
                TeamLeadersCard(
                    leaders = stats.leaders,
                    onPlayerClick = onOpenPlayerDetail,
                )
            }
        }

        if (stats.nearbyStandings.isNotEmpty()) {
            item(key = "team_nearby_standings") {
                NearbyStandingsCard(
                    primaryTeamId = primaryTeamId,
                    rows = stats.nearbyStandings,
                    onTeamClick = onOpenTeamDetail,
                )
            }
        }
    }

    if (squadGroups.isNotEmpty()) {
        item(key = "squad_section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeaderLabel(title = "一线队阵容")
                TextButton(onClick = { onOpenTeamDetail(primaryTeamId) }) {
                    Text(text = "完整档案")
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        items(
            items = squadGroups,
            key = { "squad_group_${it.groupTitle}" },
        ) { group ->
            SquadGroupCard(
                group = group,
                onPlayerClick = onOpenPlayerDetail,
            )
        }
    } else {
        item(key = "full_team_cta") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                OutlinedButton(
                    onClick = { onOpenTeamDetail(primaryTeamId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "前往完整球队页查看阵容与荣誉")
                }
            }
        }
    }
}

@Composable
private fun TeamCoreStatsCard(
    stats: TeamStatisticSummary,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spec.contentHorizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "赛季核心数据",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
                if (stats.seasonName.isNotBlank()) {
                    Text(
                        text = stats.seasonName,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                StatMetricItem(label = "排名", value = stats.leagueRank?.toString() ?: "-")
                StatMetricItem(label = "积分", value = stats.points?.toString() ?: "-")
                StatMetricItem(label = "胜/平/负", value = "${stats.won}/${stats.drawn}/${stats.lost}")
                val gfGa = if (stats.goalsFor != null && stats.goalsAgainst != null) {
                    "${stats.goalsFor}/${stats.goalsAgainst}"
                } else {
                    "-"
                }
                StatMetricItem(label = "进/失球", value = gfGa)
            }
        }
    }
}

@Composable
private fun StatMetricItem(
    label: String,
    value: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TeamLeadersCard(
    leaders: List<TeamLeaderItem>,
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = spec.contentHorizontalPadding, vertical = 16.dp)) {
            Text(
                text = "队内数据领跑",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            leaders.forEachIndexed { index, leader ->
                if (index > 0) {
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPlayerClick(leader.playerId) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafeAsyncImage(
                        url = leader.playerAvatar,
                        contentDescription = leader.playerName,
                        contentScale = ContentScale.Crop,
                        bypassDataSaver = true,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = leader.playerName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = leader.statLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = leader.value,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyStandingsCard(
    primaryTeamId: String,
    rows: List<StandingRow>,
    onTeamClick: (teamId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = spec.contentHorizontalPadding, vertical = 16.dp)) {
            Text(
                text = "积分榜位置",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("#", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp))
                Text("球队", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("赛", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                Text("胜/平/负", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(62.dp))
                Text("积分", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
            }

            rows.forEach { row ->
                val isPrimary = row.teamId == primaryTeamId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isPrimary) colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                        )
                        .clickable { onTeamClick(row.teamId) }
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.rank.toString(),
                        style = StandingsNumberStyle,
                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPrimary) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(24.dp),
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SafeAsyncImage(
                            url = row.teamLogo,
                            contentDescription = row.teamName,
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            placeholderColor = Color.Transparent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = row.teamName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Normal,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = row.played.toString(),
                        style = StandingsNumberStyle,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(30.dp),
                    )
                    Text(
                        text = "${row.won}/${row.drawn}/${row.lost}",
                        style = StandingsNumberStyle,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(62.dp),
                    )
                    Text(
                        text = row.points.toString(),
                        style = StandingsNumberStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (isPrimary) colorScheme.primary else colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(36.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SquadGroupCard(
    group: TeamSquadGroup,
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val spec = MyTeamCardStyle.styleSpec(
        style = LocalFeedCardStyle.current,
        isDark = isDark,
        variant = MyTeamCardStyle.Variant.SECTION,
    )

    MyTeamCardContainer(
        spec = spec,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = spec.contentHorizontalPadding, vertical = 12.dp)) {
            Text(
                text = "${group.groupTitle} (${group.members.size})",
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            group.members.forEachIndexed { index, member ->
                if (index > 0) {
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                SquadMemberRow(
                    member = member,
                    onClick = { onPlayerClick(member.playerId) },
                )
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
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (member.shirtNumber.isNotBlank()) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorScheme.surfaceContainer)
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = member.shirtNumber,
                    style = StandingsNumberStyle,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        SafeAsyncImage(
            url = member.avatarUrl,
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            bypassDataSaver = true,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(member.nationality, member.age.takeIf { it.isNotBlank() }?.let { "${it}岁" })
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SectionHeaderLabel(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.tabular(),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun MyTeamHubSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MatchRowShimmerPlaceholder()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(3) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        }
        repeat(4) {
            NewsItemShimmerPlaceholder()
        }
    }
}

private fun formResultColor(
    result: FormResult,
    pureColors: com.cleangoal.app.core.theme.CleanGoalColors,
): Color = when (result) {
    FormResult.WIN -> pureColors.winBadge
    FormResult.DRAW -> pureColors.drawBadge
    FormResult.LOSS -> pureColors.lossBadge
}

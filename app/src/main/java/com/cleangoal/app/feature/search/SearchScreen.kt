package com.cleangoal.app.feature.search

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.MatchRowScoreStyle
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.feature.news.NewsArticleCard

private val ResultCardShape = RoundedCornerShape(14.dp)

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigateBack: () -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenPlayer: (String) -> Unit,
    onOpenMatch: (String) -> Unit,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SearchTopBar(
                query = uiState.query,
                focusRequester = focusRequester,
                onQueryChange = viewModel::onQueryChange,
                onSubmit = {
                    keyboardController?.hide()
                    viewModel.submitSearch()
                },
                onClear = viewModel::clearQuery,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val resultState = uiState.resultState) {
                null -> {
                    SearchIdleContent(
                        recentSearches = uiState.recentSearches,
                        onSelectQuery = { term ->
                            keyboardController?.hide()
                            viewModel.submitSearch(term)
                        },
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearAllRecent = viewModel::clearRecentSearches,
                    )
                }
                is UiState.Loading -> {
                    LoadingView(message = "正在检索纯净足球数据…")
                }
                is UiState.Error -> {
                    ErrorRetryView(
                        message = resultState.message,
                        onRetry = viewModel::retrySearch,
                    )
                }
                is UiState.Empty -> {
                    EmptyStateView(
                        title = resultState.message ?: "未找到相关足球结果",
                        subtitle = "试试搜索球队全称、球员姓名或联赛名称",
                        icon = Icons.Outlined.SearchOff,
                    )
                }
                is UiState.Success -> {
                    SearchResultsContent(
                        result = resultState.data,
                        selectedTab = uiState.selectedTab,
                        hideMatchScores = uiState.hideMatchScores,
                        onSelectTab = viewModel::selectCategory,
                        onOpenTeam = onOpenTeam,
                        onOpenPlayer = onOpenPlayer,
                        onOpenMatch = onOpenMatch,
                        onOpenArticle = onOpenArticle,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTopBar(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "搜索球队、球员、比赛、资讯…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清空搜索词",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchIdleContent(
    recentSearches: List<String>,
    onSelectQuery: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearAllRecent: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (recentSearches.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "最近搜索",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    TextButton(onClick = onClearAllRecent) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("清空")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    recentSearches.forEach { term ->
                        InputChip(
                            selected = false,
                            onClick = { onSelectQuery(term) },
                            label = { Text(term) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "删除 $term",
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable { onRemoveRecent(term) },
                                )
                            },
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "热门球队与球星",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SearchViewModel.CURATED_SHORTCUTS.forEach { term ->
                    SuggestionChip(
                        onClick = { onSelectQuery(term) },
                        label = { Text(term) },
                    )
                }
            }
            Text(
                text = "净球已永久屏蔽商城商品、圈子推广、预测方案与游戏广告结果。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun SearchResultsContent(
    result: SearchResult,
    selectedTab: SearchCategoryTab,
    hideMatchScores: Boolean,
    onSelectTab: (SearchCategoryTab) -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenPlayer: (String) -> Unit,
    onOpenMatch: (String) -> Unit,
    onOpenArticle: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SearchCategoryTab.entries) { tab ->
                val count = when (tab) {
                    SearchCategoryTab.ALL ->
                        result.teams.size + result.players.size + result.matches.size + result.articles.size
                    SearchCategoryTab.TEAMS -> result.teams.size
                    SearchCategoryTab.PLAYERS -> result.players.size
                    SearchCategoryTab.MATCHES -> result.matches.size
                    SearchCategoryTab.ARTICLES -> result.articles.size
                }
                val labelText = if (tab == SearchCategoryTab.ALL || count == 0) {
                    tab.label
                } else {
                    "${tab.label} $count"
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    label = {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                        )
                    },
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        val showTeams = selectedTab == SearchCategoryTab.ALL || selectedTab == SearchCategoryTab.TEAMS
        val showPlayers = selectedTab == SearchCategoryTab.ALL || selectedTab == SearchCategoryTab.PLAYERS
        val showMatches = selectedTab == SearchCategoryTab.ALL || selectedTab == SearchCategoryTab.MATCHES
        val showArticles = selectedTab == SearchCategoryTab.ALL || selectedTab == SearchCategoryTab.ARTICLES

        val isSelectedCategoryEmpty = when (selectedTab) {
            SearchCategoryTab.ALL -> false
            SearchCategoryTab.TEAMS -> result.teams.isEmpty()
            SearchCategoryTab.PLAYERS -> result.players.isEmpty()
            SearchCategoryTab.MATCHES -> result.matches.isEmpty()
            SearchCategoryTab.ARTICLES -> result.articles.isEmpty()
        }

        if (isSelectedCategoryEmpty) {
            EmptyStateView(
                title = "暂无相关${selectedTab.label}",
                subtitle = "可切换上方分类查看其他匹配结果",
                icon = Icons.Outlined.SearchOff,
            )
            return
        }

        val maxPreview = if (selectedTab == SearchCategoryTab.ALL) 4 else Int.MAX_VALUE

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 球队
            if (showTeams && result.teams.isNotEmpty()) {
                item(key = "header_teams") {
                    SearchSectionHeader(
                        title = "球队",
                        totalCount = result.teams.size,
                        showViewAll = selectedTab == SearchCategoryTab.ALL && result.teams.size > maxPreview,
                        onViewAll = { onSelectTab(SearchCategoryTab.TEAMS) },
                    )
                }
                items(
                    items = result.teams.take(maxPreview),
                    key = { "team_${it.teamId}" },
                ) { team ->
                    SearchTeamCard(
                        team = team,
                        onClick = { onOpenTeam(team.teamId) },
                    )
                }
            }

            // 球员
            if (showPlayers && result.players.isNotEmpty()) {
                item(key = "header_players") {
                    SearchSectionHeader(
                        title = "球员",
                        totalCount = result.players.size,
                        showViewAll = selectedTab == SearchCategoryTab.ALL && result.players.size > maxPreview,
                        onViewAll = { onSelectTab(SearchCategoryTab.PLAYERS) },
                    )
                }
                items(
                    items = result.players.take(maxPreview),
                    key = { "player_${it.playerId}" },
                ) { player ->
                    SearchPlayerCard(
                        player = player,
                        onClick = { onOpenPlayer(player.playerId) },
                    )
                }
            }

            // 比赛
            if (showMatches && result.matches.isNotEmpty()) {
                item(key = "header_matches") {
                    SearchSectionHeader(
                        title = "比赛",
                        totalCount = result.matches.size,
                        showViewAll = selectedTab == SearchCategoryTab.ALL && result.matches.size > maxPreview,
                        onViewAll = { onSelectTab(SearchCategoryTab.MATCHES) },
                    )
                }
                items(
                    items = result.matches.take(maxPreview),
                    key = { "match_${it.matchId}" },
                ) { match ->
                    SearchMatchCard(
                        match = match,
                        hideScores = hideMatchScores,
                        onClick = { onOpenMatch(match.matchId) },
                    )
                }
            }

            // 相关资讯
            if (showArticles && result.articles.isNotEmpty()) {
                item(key = "header_articles") {
                    SearchSectionHeader(
                        title = "相关资讯",
                        totalCount = result.articles.size,
                        showViewAll = selectedTab == SearchCategoryTab.ALL && result.articles.size > maxPreview,
                        onViewAll = { onSelectTab(SearchCategoryTab.ARTICLES) },
                    )
                }
                items(
                    items = result.articles.take(maxPreview),
                    key = { "article_${it.id}" },
                ) { article ->
                    NewsArticleCard(
                        article = article,
                        onClick = { onOpenArticle(article.id) },
                        compact = true,
                    )
                }
            }

            item(key = "search_nav_bar_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    totalCount: Int,
    showViewAll: Boolean,
    onViewAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "$title ($totalCount)",
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (showViewAll) {
            TextButton(onClick = onViewAll) {
                Text("查看全部")
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchTeamCard(
    team: SearchTeamItem,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = ResultCardShape,
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!team.logoUrl.isNullOrBlank()) {
                SafeAsyncImage(
                    url = team.logoUrl,
                    contentDescription = team.name,
                    contentScale = ContentScale.Fit,
                    bypassDataSaver = true,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (team.country.isNotBlank()) {
                    Text(
                        text = team.country,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchPlayerCard(
    player: SearchPlayerItem,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = ResultCardShape,
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!player.avatarUrl.isNullOrBlank()) {
                SafeAsyncImage(
                    url = player.avatarUrl,
                    contentDescription = player.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOf(player.teamName, player.position)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchMatchCard(
    match: MatchSummary,
    hideScores: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    val statusText = when (match.status) {
        MatchStatus.PLAYING -> match.minuteDisplay?.takeIf { it.isNotBlank() } ?: "进行中"
        MatchStatus.PLAYED -> "已结束"
        MatchStatus.POSTPONED -> "推迟"
        MatchStatus.FIXTURE -> DateTimeUtils.formatLocalKickoff(match.startTimeEpochMillis).ifBlank { "未开始" }
    }
    val scoreText = when {
        match.status == MatchStatus.FIXTURE || match.status == MatchStatus.POSTPONED -> "VS"
        hideScores -> "• - •"
        match.homeScore != null && match.awayScore != null -> "${match.homeScore} - ${match.awayScore}"
        else -> "VS"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = ResultCardShape,
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val leagueMeta = listOf(match.competitionName, match.roundLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = leagueMeta,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = if (match.status == MatchStatus.PLAYING) FontWeight.Bold else FontWeight.Medium,
                    color = if (match.status == MatchStatus.PLAYING) {
                        pureColors.liveRed
                    } else {
                        colorScheme.onSurfaceVariant
                    },
                )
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
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SafeAsyncImage(
                        url = match.homeTeamLogo,
                        contentDescription = match.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Text(
                    text = scoreText,
                    style = MatchRowScoreStyle.copy(fontSize = 16.sp),
                    color = if (match.status == MatchStatus.PLAYING) {
                        pureColors.liveRed
                    } else {
                        colorScheme.onSurface
                    },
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
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = match.awayTeamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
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

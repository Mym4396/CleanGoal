package com.cleangoal.app.feature.entity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.cleangoal.app.core.theme.StandingsNumberStyle
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.feature.matchdetail.CompactArticleCard
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period

private val PLAYER_DETAIL_TABS = listOf("数据与档案", "球员资讯")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDetailScreen(
    viewModel: PlayerDetailViewModel,
    onBackClick: () -> Unit,
    onTeamClick: (String) -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { PLAYER_DETAIL_TABS.size })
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
                    text = uiState.profile?.name?.ifBlank { "球员详情" } ?: "球员详情",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            actions = {
                IconButton(onClick = viewModel::toggleFavorite) {
                    Icon(
                        imageVector = if (uiState.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (uiState.isFavorite) "取消关注球员" else "关注球员",
                        tint = if (uiState.isFavorite) pureColors.yellowCard else colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colorScheme.background,
            ),
        )

        when (val profileState = uiState.profileState) {
            is UiState.Loading -> LoadingView(message = "正在加载球员档案…")
            is UiState.Error -> ErrorRetryView(
                message = profileState.message,
                onRetry = viewModel::retryProfile,
            )
            is UiState.Empty -> ErrorRetryView(
                message = profileState.message ?: "未找到球员资料",
                onRetry = viewModel::retryProfile,
            )
            is UiState.Success -> {
                val profile = profileState.data

                PlayerHeroHeader(
                    profile = profile,
                    onTeamClick = onTeamClick,
                )

                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = colorScheme.background,
                    contentColor = colorScheme.primary,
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
                    PLAYER_DETAIL_TABS.forEachIndexed { index, title ->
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
                            0 -> PlayerStatsAndBioTab(
                                profile = profile,
                                seasonStatsState = uiState.seasonStatsState,
                                onTeamClick = onTeamClick,
                                onRetryStats = viewModel::retrySeasonStats,
                            )
                            1 -> PlayerNewsTab(
                                newsState = uiState.newsState,
                                hasMore = !uiState.nextNewsPageUrl.isNullOrBlank(),
                                isLoadingMore = uiState.isLoadingMoreNews,
                                onLoadMore = viewModel::loadMoreNews,
                                onArticleClick = onArticleClick,
                                onRetry = viewModel::retryNews,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerHeroHeader(
    profile: PlayerProfile,
    onTeamClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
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
                    url = profile.avatarUrl,
                    contentDescription = profile.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (profile.shirtNumber.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "#${profile.shirtNumber}",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    if (profile.englishName.isNotBlank()) {
                        Text(
                            text = profile.englishName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Clickable current club pill
                    if (!profile.currentTeamName.isNullOrBlank()) {
                        Surface(
                            onClick = {
                                profile.currentTeamId?.takeIf { it.isNotBlank() }?.let(onTeamClick)
                            },
                            enabled = !profile.currentTeamId.isNullOrBlank(),
                            shape = RoundedCornerShape(999.dp),
                            color = colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (!profile.currentTeamLogo.isNullOrBlank()) {
                                    SafeAsyncImage(
                                        url = profile.currentTeamLogo,
                                        contentDescription = profile.currentTeamName,
                                        contentScale = ContentScale.Fit,
                                        bypassDataSaver = true,
                                        placeholderColor = Color.Transparent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(profile.currentTeamName)
                                        if (profile.position.isNotBlank()) {
                                            append(" · ")
                                            append(profile.position)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Physical / bio attributes row
            val ageText = computeAgeText(profile.birthDate)
            val attrs = buildList {
                if (profile.nationality.isNotBlank()) add("国籍" to profile.nationality)
                if (ageText != null) add("年龄" to ageText)
                if (profile.height.isNotBlank()) add("身高" to formatUnit(profile.height, "cm"))
                if (profile.weight.isNotBlank()) add("体重" to formatUnit(profile.weight, "kg"))
                if (profile.preferredFoot.isNotBlank()) add("惯用脚" to profile.preferredFoot)
            }

            if (attrs.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    attrs.forEach { (label, value) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = label,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerStatsAndBioTab(
    profile: PlayerProfile,
    seasonStatsState: UiState<List<PlayerSeasonStat>>,
    onTeamClick: (String) -> Unit,
    onRetryStats: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Technical style / strengths / weaknesses tags
        val hasTechProfile = profile.styles.isNotEmpty() ||
            profile.strengths.isNotEmpty() ||
            profile.weaknesses.isNotEmpty()
        if (hasTechProfile) {
            item(key = "player_tech_tags") {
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
                            text = "技术特点",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )

                        if (profile.styles.isNotEmpty()) {
                            TagGroupRow(
                                groupLabel = "风格",
                                tags = profile.styles,
                                containerColor = colorScheme.surfaceContainerHigh,
                                contentColor = colorScheme.onSurface,
                            )
                        }
                        if (profile.strengths.isNotEmpty()) {
                            TagGroupRow(
                                groupLabel = "强项",
                                tags = profile.strengths,
                                containerColor = pureColors.winBadge.copy(alpha = 0.16f),
                                contentColor = pureColors.winBadge,
                            )
                        }
                        if (profile.weaknesses.isNotEmpty()) {
                            TagGroupRow(
                                groupLabel = "弱项",
                                tags = profile.weaknesses,
                                containerColor = pureColors.lossBadge.copy(alpha = 0.16f),
                                contentColor = pureColors.lossBadge,
                            )
                        }
                    }
                }
            }
        }

        // Player Honors
        if (profile.honors.isNotEmpty()) {
            item(key = "player_honors") {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = pureColors.yellowCard,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "个人与团队荣誉",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            profile.honors.forEach { honor ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colorScheme.surfaceContainer,
                                ) {
                                    Text(
                                        text = honor,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Season Stats Table
        item(key = "player_season_stats_title") {
            Text(
                text = "生涯赛季数据",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        item(key = "player_season_stats_table") {
            when (seasonStatsState) {
                is UiState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
                is UiState.Error -> ErrorRetryView(
                    message = seasonStatsState.message,
                    onRetry = onRetryStats,
                    modifier = Modifier.height(180.dp),
                )
                is UiState.Empty -> EmptyStateView(
                    title = seasonStatsState.message ?: "暂无赛季统计",
                    icon = Icons.Rounded.BarChart,
                    modifier = Modifier.height(180.dp),
                )
                is UiState.Success -> {
                    SeasonStatsTableCard(
                        stats = seasonStatsState.data,
                        isDark = isDark,
                        onTeamClick = onTeamClick,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagGroupRow(
    groupLabel: String,
    tags: List<String>,
    containerColor: Color,
    contentColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = groupLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tags.forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = containerColor,
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonStatsTableCard(
    stats: List<PlayerSeasonStat>,
    isDark: Boolean,
    onTeamClick: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .background(colorScheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatTableHeader("赛季", 66.dp, TextAlign.Start)
                StatTableHeader("球队", 104.dp, TextAlign.Start)
                StatTableHeader("出场", 42.dp, TextAlign.Center)
                StatTableHeader("首发", 42.dp, TextAlign.Center)
                StatTableHeader("进球", 42.dp, TextAlign.Center)
                StatTableHeader("助攻", 42.dp, TextAlign.Center)
                StatTableHeader("黄/红", 52.dp, TextAlign.End)
            }
            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

            stats.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .clickable(enabled = row.teamId.isNotBlank()) { onTeamClick(row.teamId) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.seasonName,
                        style = StandingsNumberStyle,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.width(66.dp),
                    )
                    Text(
                        text = row.teamName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(104.dp),
                    )
                    StatNumberCell(row.appearances.toString(), 42.dp)
                    StatNumberCell(row.lineups.toString(), 42.dp)
                    StatNumberCell(row.goals.toString(), 42.dp, bold = row.goals > 0)
                    StatNumberCell(row.assists.toString(), 42.dp, bold = row.assists > 0)
                    Text(
                        text = "${row.yellowCards}/${row.redCards}",
                        style = StandingsNumberStyle,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(52.dp),
                    )
                }
                if (idx < stats.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTableHeader(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = Modifier.width(width),
    )
}

@Composable
private fun StatNumberCell(
    value: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
) {
    Text(
        text = value,
        style = StandingsNumberStyle,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(width),
    )
}

@Composable
private fun PlayerNewsTab(
    newsState: UiState<List<NewsArticle>>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onArticleClick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f

    when (newsState) {
        is UiState.Loading -> LoadingView(message = "正在加载球员资讯…")
        is UiState.Error -> ErrorRetryView(message = newsState.message, onRetry = onRetry)
        is UiState.Empty -> EmptyStateView(
            title = newsState.message ?: "暂无球员相关资讯",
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
                    key = { idx, item -> "player_news_${idx}_${item.id}" },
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
                    item(key = "loading_more_player_news") {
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

private fun computeAgeText(birthDate: String): String? {
    if (birthDate.isBlank()) return null
    val cleaned = birthDate.trim().take(10)
    return runCatching {
        val dob = LocalDate.parse(cleaned)
        val years = Period.between(dob, LocalDate.now()).years
        if (years in 10..80) "${years}岁" else null
    }.getOrNull()
}

private fun formatUnit(raw: String, unit: String): String {
    val trimmed = raw.trim()
    return if (trimmed.endsWith(unit, ignoreCase = true)) trimmed else "$trimmed$unit"
}

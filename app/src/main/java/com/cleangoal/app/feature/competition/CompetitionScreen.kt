package com.cleangoal.app.feature.competition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.CapsuleTabItem
import com.cleangoal.app.core.ui.LocalAutoHideTopBarOnScroll
import com.cleangoal.app.core.ui.LocalCurrentDestination
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.PureCapsuleTabStrip
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.TopBarCollapseMath
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.core.ui.collapsibleTopBarContainerHeight
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController
import com.cleangoal.app.core.ui.PureFloatingIconButton
import com.cleangoal.app.core.ui.PureSegmentedPillBar
import com.cleangoal.app.domain.model.CompetitionSchedule
import kotlinx.coroutines.launch

private val COMPETITION_SUB_TABS = listOf("积分榜", "射手榜", "助攻榜", "赛程")
private val CompetitionTitleBarHeight = 64.dp
private val CompetitionCapsuleStripHeight = 42.dp // 34.dp pill + 4.dp * 2 vertical padding

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionScreen(
    viewModel: CompetitionViewModel,
    isTopLevelTab: Boolean,
    onBackClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val coroutineScope = rememberCoroutineScope()
    val autoScrollController = rememberTabAutoScrollController()
    val listStates = remember { mutableStateMapOf<String, LazyListState>() }
    var showSeasonMenu by remember { mutableStateOf(false) }
    val autoHideTopBarEnabled = LocalAutoHideTopBarOnScroll.current
    val currentDestination = LocalCurrentDestination.current
    val autoHideEnabledState = rememberUpdatedState(autoHideTopBarEnabled)
    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(
        canScroll = { autoHideEnabledState.value },
    )

    // Reset to fully visible on first composition, when returning to this tab, or when toggle changes.
    LaunchedEffect(currentDestination, autoHideTopBarEnabled) {
        topBarScrollBehavior.state.contentOffset = 0f
        topBarScrollBehavior.state.heightOffset = 0f
    }

    val dataSourceRevision by DataSourceConfig.revision.collectAsStateWithLifecycle()
    var lastHandledRevision by remember { mutableLongStateOf(dataSourceRevision) }
    LaunchedEffect(dataSourceRevision) {
        if (dataSourceRevision != lastHandledRevision) {
            lastHandledRevision = dataSourceRevision
            if (DataSourceConfig.isConfigured) {
                viewModel.reloadForDataSourceChange()
            }
        }
    }

    // Mandatory clearance for FrostedFloatingNavBar when serving top-level 「数据」 tab
    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = if (isTopLevelTab) {
        LocalFloatingNavBarBottomPadding.current + 12.dp
    } else {
        navBarInsetBottom + 16.dp
    }

    val useChainedPager = isTopLevelTab && uiState.competitions.isNotEmpty()
    val competitionIds = remember(uiState.competitions) {
        uiState.competitions.map { it.competitionId }
    }
    val capsuleItems = remember(uiState.competitions) {
        uiState.competitions.map { comp ->
            CapsuleTabItem(
                id = comp.competitionId,
                label = comp.name,
                logoUrl = comp.logoUrl,
            )
        }
    }
    val density = LocalDensity.current
    val collapsibleHeightPx = TopBarCollapseMath.collapsibleHeaderHeightPx(
        brandRowHeightPx = with(density) { CompetitionTitleBarHeight.roundToPx().toFloat() },
        capsuleStripHeightPx = with(density) { CompetitionCapsuleStripHeight.roundToPx().toFloat() },
        showCapsuleStrip = useChainedPager,
    )

    // Outer Column already reserves statusBarsPadding(); collapse title + league strip to 0 below it.
    SideEffect {
        val limit = TopBarCollapseMath.heightOffsetLimitPx(collapsibleHeightPx)
        if (topBarScrollBehavior.state.heightOffsetLimit != limit) {
            topBarScrollBehavior.state.heightOffsetLimit = limit
        }
        val clamped = TopBarCollapseMath.clampHeightOffset(
            heightOffsetPx = topBarScrollBehavior.state.heightOffset,
            heightOffsetLimitPx = limit,
        )
        if (topBarScrollBehavior.state.heightOffset != clamped) {
            topBarScrollBehavior.state.heightOffset = clamped
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = {
            if (useChainedPager) {
                CompetitionPagerMath.totalPages(uiState.competitions.size)
            } else {
                COMPETITION_SUB_TABS.size
            }
        },
    )

    LaunchedEffect(pagerState.currentPage) {
        autoScrollController.cancel()
    }

    // Keep pager anchored to the active league when favorite pinning reorders competitions.
    var lastCompOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(competitionIds) {
        if (useChainedPager && competitionIds.isNotEmpty() && lastCompOrder != competitionIds) {
            val prevOrder = lastCompOrder
            lastCompOrder = competitionIds
            if (prevOrder.isNotEmpty()) {
                val targetCompIdx = competitionIds.indexOf(uiState.selectedCompetitionId)
                if (targetCompIdx >= 0) {
                    val curSub = CompetitionPagerMath.subTabIndex(pagerState.currentPage)
                    val targetFlat = CompetitionPagerMath.flatPageFor(targetCompIdx, curSub)
                    if (pagerState.currentPage != targetFlat) {
                        pagerState.scrollToPage(targetFlat)
                    }
                }
            } else {
                val initIdx = competitionIds.indexOf(uiState.selectedCompetitionId)
                if (initIdx > 0) {
                    pagerState.scrollToPage(CompetitionPagerMath.flatPageFor(initIdx, 0))
                }
            }
        }
    }

    val currentCompIndex = if (useChainedPager) {
        CompetitionPagerMath.competitionIndex(pagerState.currentPage, uiState.competitions.size)
    } else {
        0
    }
    val currentSubTabIndex = if (useChainedPager) {
        CompetitionPagerMath.subTabIndex(pagerState.currentPage)
    } else {
        pagerState.currentPage.coerceIn(0, COMPETITION_SUB_TABS.lastIndex)
    }

    // One-way sync: swiping across league boundaries updates active competition & preloads neighbors.
    LaunchedEffect(useChainedPager, pagerState.currentPage, competitionIds) {
        if (!useChainedPager || competitionIds.isEmpty()) return@LaunchedEffect
        val compIdx = CompetitionPagerMath.competitionIndex(pagerState.currentPage, competitionIds.size)
        val subIdx = CompetitionPagerMath.subTabIndex(pagerState.currentPage)
        val activeCompId = competitionIds[compIdx]
        if (activeCompId != uiState.selectedCompetitionId) {
            viewModel.selectCompetition(activeCompId)
        }
        // Preload neighboring league as user approaches edge sub-tabs for seamless drag transitions.
        if (subIdx == COMPETITION_SUB_TABS.lastIndex && compIdx + 1 < competitionIds.size) {
            viewModel.ensureCompetitionLoaded(competitionIds[compIdx + 1])
        }
        if (subIdx == 0 && compIdx - 1 >= 0) {
            viewModel.ensureCompetitionLoaded(competitionIds[compIdx - 1])
        }
    }

    // Continuous 1:1 sliding capsule position inside the active league's 4 sub-tabs.
    val subTabFloatPosition = if (useChainedPager) {
        val rawFlatPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
        val minFlat = CompetitionPagerMath.flatPageFor(currentCompIndex, 0).toFloat()
        val maxFlat = CompetitionPagerMath.flatPageFor(
            currentCompIndex,
            COMPETITION_SUB_TABS.lastIndex,
        ).toFloat()
        (rawFlatPos - minFlat).coerceIn(0f, maxFlat - minFlat)
    } else {
        (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, COMPETITION_SUB_TABS.lastIndex.toFloat())
    }

    val handleActivePageReselect: () -> Unit = {
        val activeCompId = if (useChainedPager) {
            uiState.competitions.getOrNull(currentCompIndex)?.competitionId ?: uiState.selectedCompetitionId
        } else {
            uiState.selectedCompetitionId
        }
        val activePageKey = "${activeCompId}_$currentSubTabIndex"
        val activeListState = listStates[activePageKey]
        val activePageData = uiState.competitionPages[activeCompId]
        val activeSubState: UiState<*> = when (currentSubTabIndex) {
            0 -> activePageData?.standingsState ?: uiState.standingsState.takeIf { !useChainedPager } ?: UiState.Loading
            1 -> activePageData?.goalsRankingState ?: uiState.goalsRankingState.takeIf { !useChainedPager } ?: UiState.Loading
            2 -> activePageData?.assistsRankingState ?: uiState.assistsRankingState.takeIf { !useChainedPager } ?: UiState.Loading
            else -> activePageData?.scheduleState ?: uiState.scheduleState.takeIf { !useChainedPager } ?: UiState.Loading
        }
        val hasScrollableItems = when (activeSubState) {
            is UiState.Success -> {
                val data = activeSubState.data
                val nonEmpty = when (data) {
                    is CompetitionSchedule -> data.matches.isNotEmpty()
                    else -> true
                }
                nonEmpty && activeListState != null
            }
            else -> false
        }
        val isSubLoading = activeSubState is UiState.Loading ||
            (currentSubTabIndex == 3 && activePageData?.isSwitchingRound == true)
        val topBarOffset = if (autoHideTopBarEnabled) topBarScrollBehavior.state.heightOffset else 0f
        val action = decideTabReselectAction(
            firstVisibleItemIndex = activeListState?.firstVisibleItemIndex ?: 0,
            firstVisibleItemScrollOffset = activeListState?.firstVisibleItemScrollOffset ?: 0,
            canScrollBackward = activeListState?.canScrollBackward ?: false,
            canScrollForward = activeListState?.canScrollForward ?: false,
            targetTopIndex = 0,
            topBarHeightOffset = topBarOffset,
            isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
            isRefreshing = uiState.isRefreshing || isSubLoading,
            hasScrollableItems = hasScrollableItems,
        )
        when (action) {
            TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                listState = activeListState.takeIf { hasScrollableItems },
                targetIndex = 0,
                topBarState = topBarScrollBehavior.state,
            )
            TabReselectAction.REFRESH -> viewModel.refresh()
            TabReselectAction.IGNORE -> Unit
        }
    }

    ObserveTabReselect(
        route = Routes.DataHub,
        enabled = isTopLevelTab,
    ) {
        handleActivePageReselect()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .then(
                if (autoHideTopBarEnabled) {
                    Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection)
                } else {
                    Modifier
                }
            )
            .statusBarsPadding(),
    ) {
        // Title bar and league capsule strip collapse together inside one container.
        Surface(
            modifier = Modifier.collapsibleTopBarContainerHeight(
                heightOffsetPx = if (autoHideTopBarEnabled) topBarScrollBehavior.state.heightOffset else 0f,
                minVisibleHeightPx = 0,
            ),
            color = colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    navigationIcon = {
                        if (!isTopLevelTab && onBackClick != null) {
                            PureFloatingIconButton(
                                onClick = onBackClick,
                                contentDescription = "返回",
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (isTopLevelTab) {
                                "数据"
                            } else {
                                uiState.selectedCompetitionName.ifBlank { "赛事数据" }
                            },
                            style = if (isTopLevelTab) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (!isTopLevelTab) Modifier.padding(start = 6.dp) else Modifier,
                        )
                    },
                    actions = {
                        // Capsule season dropdown selector
                        if (uiState.seasons.isNotEmpty()) {
                            Box {
                                Surface(
                                    onClick = { showSeasonMenu = true },
                                    shape = RoundedCornerShape(999.dp),
                                    color = colorScheme.surfaceContainerLow,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = uiState.selectedSeasonName.ifBlank { "赛季" },
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = "选择赛季",
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showSeasonMenu,
                                    onDismissRequest = { showSeasonMenu = false },
                                ) {
                                    uiState.seasons.forEach { season ->
                                        val selected = season.seasonId == uiState.selectedSeasonId
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = season.seasonName,
                                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selected) colorScheme.primary else colorScheme.onSurface,
                                                )
                                            },
                                            trailingIcon = if (selected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                showSeasonMenu = false
                                                viewModel.selectSeason(season.seasonId)
                                            },
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        // Favorite competition star toggle
                        if (uiState.selectedCompetitionId.isNotBlank()) {
                            PureFloatingIconButton(
                                onClick = viewModel::toggleFavoriteCurrentCompetition,
                                contentDescription = if (uiState.isCurrentFavorite) "取消关注赛事" else "关注赛事",
                                icon = if (uiState.isCurrentFavorite) {
                                    Icons.Rounded.Star
                                } else {
                                    Icons.Rounded.StarBorder
                                },
                                tint = if (uiState.isCurrentFavorite) {
                                    pureColors.yellowCard
                                } else {
                                    colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (isTopLevelTab) {
                            PureFloatingIconButton(
                                onClick = onSearchClick,
                                contentDescription = "搜索赛事与球队",
                                icon = Icons.Rounded.Search,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colorScheme.background,
                    ),
                    scrollBehavior = null,
                )

                // Unified capsule league selector strip (mirrors FrostedFloatingNavBar)
                if (useChainedPager) {
                    PureCapsuleTabStrip(
                        items = capsuleItems,
                        selectedIndex = currentCompIndex,
                        onSelect = { targetCompIdx ->
                            if (targetCompIdx == currentCompIndex) {
                                handleActivePageReselect()
                            } else {
                                val targetFlat = CompetitionPagerMath.flatPageFor(targetCompIdx, currentSubTabIndex)
                                val targetComp = uiState.competitions.getOrNull(targetCompIdx)
                                if (targetComp != null) {
                                    viewModel.ensureCompetitionLoaded(targetComp.competitionId)
                                }
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(targetFlat)
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Liquid sliding pill bar for the 4 clean sub-tabs (1:1 finger tracking)
        PureSegmentedPillBar(
            labels = COMPETITION_SUB_TABS,
            selectedIndex = currentSubTabIndex,
            pagePosition = subTabFloatPosition,
            onSelect = { targetSubIdx ->
                if (targetSubIdx == currentSubTabIndex) {
                    handleActivePageReselect()
                } else {
                    val targetFlat = if (useChainedPager) {
                        CompetitionPagerMath.flatPageFor(currentCompIndex, targetSubIdx)
                    } else {
                        targetSubIdx
                    }
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetFlat)
                    }
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.weight(1f),
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { flatPage ->
                    if (useChainedPager) {
                        val compIdx = CompetitionPagerMath.competitionIndex(flatPage, uiState.competitions.size)
                        val subIdx = CompetitionPagerMath.subTabIndex(flatPage)
                        "${uiState.competitions[compIdx].competitionId}_$subIdx"
                    } else {
                        "detail_$flatPage"
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) { flatPage ->
                val compId = if (useChainedPager) {
                    val compIdx = CompetitionPagerMath.competitionIndex(flatPage, uiState.competitions.size)
                    uiState.competitions[compIdx].competitionId
                } else {
                    uiState.selectedCompetitionId
                }
                val subIdx = if (useChainedPager) {
                    CompetitionPagerMath.subTabIndex(flatPage)
                } else {
                    flatPage
                }
                val pageData = uiState.competitionPages[compId]
                val pageListState = listStates.getOrPut("${compId}_$subIdx") { LazyListState() }

                when (subIdx) {
                    0 -> StandingsTableTab(
                        standingsState = pageData?.standingsState ?: uiState.standingsState.takeIf { !useChainedPager } ?: UiState.Loading,
                        bottomContentPadding = bottomContentPadding,
                        onTeamClick = onTeamClick,
                        onRetry = { viewModel.retryStandingsFor(compId) },
                        listState = pageListState,
                    )
                    1 -> PlayerRankingsTab(
                        rankingState = pageData?.goalsRankingState ?: uiState.goalsRankingState.takeIf { !useChainedPager } ?: UiState.Loading,
                        metricLabel = "进球",
                        bottomContentPadding = bottomContentPadding,
                        onPlayerClick = onPlayerClick,
                        onTeamClick = onTeamClick,
                        onRetry = { viewModel.retryGoalsRankingFor(compId) },
                        listState = pageListState,
                    )
                    2 -> PlayerRankingsTab(
                        rankingState = pageData?.assistsRankingState ?: uiState.assistsRankingState.takeIf { !useChainedPager } ?: UiState.Loading,
                        metricLabel = "助攻",
                        bottomContentPadding = bottomContentPadding,
                        onPlayerClick = onPlayerClick,
                        onTeamClick = onTeamClick,
                        onRetry = { viewModel.retryAssistsRankingFor(compId) },
                        listState = pageListState,
                    )
                    3 -> ScheduleFixturesTab(
                        scheduleState = pageData?.scheduleState ?: uiState.scheduleState.takeIf { !useChainedPager } ?: UiState.Loading,
                        isSwitchingRound = pageData?.isSwitchingRound ?: false,
                        bottomContentPadding = bottomContentPadding,
                        onSelectRound = { roundIdx -> viewModel.selectScheduleRoundFor(compId, roundIdx) },
                        onMatchClick = onMatchClick,
                        onRetry = { viewModel.retryScheduleFor(compId) },
                        listState = pageListState,
                    )
                }
            }
        }
    }
}

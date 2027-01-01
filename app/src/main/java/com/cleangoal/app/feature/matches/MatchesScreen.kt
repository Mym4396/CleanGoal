package com.cleangoal.app.feature.matches

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.theme.LocalFeedCardStyle
import com.cleangoal.app.core.theme.LocalListDensity
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.CapsuleTabItem
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LocalAutoHideTopBarOnScroll
import com.cleangoal.app.core.ui.LocalCurrentDestination
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.MatchRowShimmerPlaceholder
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.PureCapsuleTabStrip
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.TopBarCollapseMath
import com.cleangoal.app.core.ui.collapsibleTopBarContainerHeight
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController
import com.cleangoal.app.core.ui.CleanGoalMotion
import com.cleangoal.app.core.ui.PureFloatingIconButton
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

private sealed interface MatchTimelineItem {
    val key: String

    data class DateHeader(override val key: String, val group: MatchDateGroup) : MatchTimelineItem
    data class MatchRow(
        override val key: String,
        val match: MatchSummary,
        val positionInGroup: MatchCardGroupPosition,
    ) : MatchTimelineItem
    data class BottomLoader(override val key: String) : MatchTimelineItem
}

private val MatchesTitleBarHeight = 64.dp
private val MatchesCapsuleStripHeight = 42.dp // 34.dp pill + 4.dp * 2 vertical padding

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
    viewModel: MatchesViewModel,
    onMatchClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val floatingNavBottomPadding = LocalFloatingNavBarBottomPadding.current
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val coroutineScope = rememberCoroutineScope()
    val autoScrollController = rememberTabAutoScrollController()
    val listStates = remember { mutableStateMapOf<String, LazyListState>() }
    val today = remember { LocalDate.now() }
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

    val tabIds = remember(uiState.tabs) { uiState.tabs.map { it.id } }
    val capsuleItems = remember(uiState.tabs) {
        uiState.tabs.map { tab -> CapsuleTabItem(id = tab.id, label = tab.label) }
    }
    val density = LocalDensity.current
    val collapsibleHeightPx = TopBarCollapseMath.collapsibleHeaderHeightPx(
        brandRowHeightPx = with(density) { MatchesTitleBarHeight.roundToPx().toFloat() },
        capsuleStripHeightPx = with(density) { MatchesCapsuleStripHeight.roundToPx().toFloat() },
        showCapsuleStrip = capsuleItems.isNotEmpty(),
    )

    // Outer Column already reserves statusBarsPadding(); collapse the whole title+capsule block to 0 below it.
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
        pageCount = { uiState.tabs.size.coerceAtLeast(1) },
    )

    LaunchedEffect(pagerState.currentPage) {
        autoScrollController.cancel()
    }

    // Align pager once tabs finish loading if the default tab ("足球") isn't at index 0.
    var initializedTabOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(tabIds) {
        if (tabIds.isNotEmpty() && initializedTabOrder != tabIds) {
            initializedTabOrder = tabIds
            val activeIdx = tabIds.indexOf(uiState.selectedTabId)
            if (activeIdx >= 0 && pagerState.currentPage != activeIdx) {
                pagerState.scrollToPage(activeIdx)
            }
        }
    }

    // One-way sync: swiping between league tabs selects active tab & preloads immediate neighbors.
    LaunchedEffect(pagerState.currentPage, tabIds) {
        if (tabIds.isEmpty()) return@LaunchedEffect
        val safeIdx = pagerState.currentPage.coerceIn(0, tabIds.lastIndex)
        val activeId = tabIds[safeIdx]
        if (activeId != uiState.selectedTabId) {
            viewModel.selectTab(activeId)
        }
        if (safeIdx - 1 >= 0) viewModel.ensureTabLoaded(tabIds[safeIdx - 1])
        if (safeIdx + 1 < tabIds.size) viewModel.ensureTabLoaded(tabIds[safeIdx + 1])
    }

    val selectedTabIndex = tabIds.indexOf(uiState.selectedTabId)
        .takeIf { it >= 0 }
        ?: pagerState.currentPage.coerceIn(0, (tabIds.size - 1).coerceAtLeast(0))

    val activeTabId = tabIds.getOrNull(selectedTabIndex) ?: uiState.selectedTabId
    val activePageState = uiState.tabStates[activeTabId]
    // Look up without creating at index 0 so UiState.Success initializes LazyListState straight at Today.
    val activeListState = listStates[activeTabId]
    val activeGroups = (activePageState?.matchesState as? UiState.Success)?.data.orEmpty()
    val activeTodayIndex = remember(activeGroups, today) {
        computeTodayItemIndex(activeGroups, today)
    }
    val showJumpTodayPill by remember(activeListState, activeTodayIndex, activeGroups) {
        derivedStateOf {
            activeListState != null &&
                activeGroups.isNotEmpty() &&
                abs(activeListState.firstVisibleItemIndex - activeTodayIndex) > 3
        }
    }

    val handleActiveMatchesTabReselect: () -> Unit = {
        val activeMatchesState = activePageState?.matchesState ?: uiState.matchesState
        val hasScrollableItems = activeGroups.isNotEmpty() && activeListState != null
        val isLoadingInitial = uiState.tabs.isEmpty() || activeMatchesState is UiState.Loading
        val topBarOffset = if (autoHideTopBarEnabled) topBarScrollBehavior.state.heightOffset else 0f
        val action = decideTabReselectAction(
            firstVisibleItemIndex = activeListState?.firstVisibleItemIndex ?: 0,
            firstVisibleItemScrollOffset = activeListState?.firstVisibleItemScrollOffset ?: 0,
            canScrollBackward = activeListState?.canScrollBackward ?: false,
            canScrollForward = activeListState?.canScrollForward ?: false,
            targetTopIndex = if (hasScrollableItems) activeTodayIndex else 0,
            topBarHeightOffset = topBarOffset,
            isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
            isRefreshing = uiState.isRefreshing || isLoadingInitial,
            hasScrollableItems = hasScrollableItems,
        )
        when (action) {
            TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                listState = activeListState.takeIf { hasScrollableItems },
                targetIndex = activeTodayIndex,
                topBarState = topBarScrollBehavior.state,
            )
            TabReselectAction.REFRESH -> viewModel.refresh()
            TabReselectAction.IGNORE -> Unit
        }
    }

    ObserveTabReselect(route = Routes.Matches) {
        handleActiveMatchesTabReselect()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "比赛",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (uiState.hasLiveMatches && uiState.liveAutoRefreshSeconds > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = pureColors.liveRed.copy(alpha = 0.12f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(pureColors.liveRed),
                                            )
                                            Text(
                                                text = "${uiState.liveAutoRefreshSeconds}s 实时",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = pureColors.liveRed,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            PureFloatingIconButton(
                                onClick = { viewModel.refresh() },
                                contentDescription = "刷新比赛",
                                icon = Icons.Rounded.Refresh,
                                enabled = !uiState.isRefreshing,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            PureFloatingIconButton(
                                onClick = viewModel::toggleSpoilerFree,
                                contentDescription = if (uiState.showMatchScores) "开启防剧透隐藏比分" else "显示比分",
                                icon = if (uiState.showMatchScores) {
                                    Icons.Outlined.Visibility
                                } else {
                                    Icons.Outlined.VisibilityOff
                                },
                                tint = if (uiState.showMatchScores) {
                                    colorScheme.onSurfaceVariant
                                } else {
                                    colorScheme.primary
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            PureFloatingIconButton(
                                onClick = onSearchClick,
                                contentDescription = "搜索比赛与球队",
                                icon = Icons.Rounded.Search,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colorScheme.background,
                        ),
                        scrollBehavior = null,
                    )

                    // Unified capsule league selector strip (zero betting / lottery / games)
                    if (capsuleItems.isNotEmpty()) {
                        PureCapsuleTabStrip(
                            items = capsuleItems,
                            selectedIndex = selectedTabIndex,
                            onSelect = { idx ->
                                val targetId = tabIds.getOrNull(idx) ?: return@PureCapsuleTabStrip
                                if (idx == selectedTabIndex) {
                                    handleActiveMatchesTabReselect()
                                } else {
                                    viewModel.ensureTabLoaded(targetId)
                                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Spoiler-free subtle banner when enabled
            if (!uiState.showMatchScores) {
                Surface(
                    color = colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "已开启防剧透模式 · 点击单场比分可临时查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (uiState.tabs.isEmpty()) {
                Box(modifier = Modifier.weight(1f)) {
                    MatchesLoadingSkeleton(bottomPadding = floatingNavBottomPadding + 12.dp)
                }
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { idx -> uiState.tabs.getOrNull(idx)?.id ?: idx },
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIndex ->
                    val tab = uiState.tabs.getOrNull(pageIndex) ?: return@HorizontalPager
                    val pageState = uiState.tabStates[tab.id]
                    val resolvedMatchesState = pageState?.matchesState
                        ?: if (tab.id == uiState.selectedTabId) uiState.matchesState else UiState.Loading
                    val isLoadingEarlier = pageState?.isLoadingEarlier == true
                    val isLoadingLater = pageState?.isLoadingLater == true
                    val prevParam = pageState?.prevStartParam
                    val nextParam = pageState?.nextStartParam

                    when (resolvedMatchesState) {
                        is UiState.Loading -> {
                            MatchesLoadingSkeleton(bottomPadding = floatingNavBottomPadding + 12.dp)
                        }
                        is UiState.Error -> {
                            ErrorRetryView(
                                message = resolvedMatchesState.message,
                                onRetry = { viewModel.refresh() },
                                modifier = Modifier.padding(bottom = floatingNavBottomPadding),
                            )
                        }
                        is UiState.Empty -> {
                            EmptyStateView(
                                title = resolvedMatchesState.message ?: "当前暂无比赛",
                                subtitle = "可向上查看更早赛果，或点击刷新",
                                icon = Icons.Outlined.SportsSoccer,
                                actionLabel = "加载更早赛果",
                                onAction = { viewModel.loadEarlierMatches(tab.id) },
                                modifier = Modifier.padding(bottom = floatingNavBottomPadding),
                            )
                        }
                        is UiState.Success -> {
                            val groups = resolvedMatchesState.data
                            val bottomLoaderKey = "bottom_later_loader_${tab.id}"
                            val cardStyle = LocalFeedCardStyle.current
                            val listDensity = LocalListDensity.current
                            val itemGap = if (cardStyle == FeedCardStyle.FLOATING) {
                                (listDensity.groupGapDp - 4).coerceAtLeast(6).dp
                            } else {
                                0.dp
                            }

                            // Index 0 is ALWAYS a real immutably-keyed DateHeader so Compose's native
                            // synchronous key-anchoring keeps visible cards frozen during prepends.
                            val flatItems = remember(tab.id, groups, isLoadingLater) {
                                buildList {
                                    groups.forEach { group ->
                                        add(
                                            MatchTimelineItem.DateHeader(
                                                key = "header_${tab.id}_${group.date}",
                                                group = group,
                                            ),
                                        )
                                        val lastIdx = group.matches.lastIndex
                                        group.matches.forEachIndexed { idx, match ->
                                            val position = when {
                                                group.matches.size == 1 -> MatchCardGroupPosition.SINGLE
                                                idx == 0 -> MatchCardGroupPosition.FIRST
                                                idx == lastIdx -> MatchCardGroupPosition.LAST
                                                else -> MatchCardGroupPosition.MIDDLE
                                            }
                                            add(
                                                MatchTimelineItem.MatchRow(
                                                    key = "row_${tab.id}_${match.matchId}",
                                                    match = match,
                                                    positionInGroup = position,
                                                ),
                                            )
                                        }
                                    }
                                    if (isLoadingLater) {
                                        add(MatchTimelineItem.BottomLoader(bottomLoaderKey))
                                    }
                                }
                            }
                            val flatKeys = remember(flatItems) { flatItems.map { it.key } }
                            val todayIndex = remember(groups, today) {
                                computeTodayItemIndex(groups, today)
                            }
                            // Frame 0 opens directly on TODAY with zero initial jump/flash.
                            val listState = listStates.getOrPut(tab.id) {
                                LazyListState(firstVisibleItemIndex = todayIndex)
                            }
                            var prevKeys by remember(tab.id) { mutableStateOf(flatKeys) }

                            // Native Compose key-tracking handles normal prepends synchronously in the same
                            // measure pass with zero flash and intact fling momentum. Only fall back to
                            // requestScrollToItem for huge (>110-item) prepends exceeding Compose's key window.
                            SideEffect {
                                if (prevKeys.isNotEmpty() && prevKeys != flatKeys) {
                                    val oldFirst = prevKeys.firstOrNull { it != bottomLoaderKey }
                                    val newFirst = flatKeys.firstOrNull { it != bottomLoaderKey }
                                    if (oldFirst != null && newFirst != null && oldFirst != newFirst) {
                                        val addedPrefixCount = flatKeys.indexOf(oldFirst)
                                        if (addedPrefixCount > 110) {
                                            val anchor = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                val k = info.key as? String
                                                k != null && k != bottomLoaderKey && flatKeys.contains(k)
                                            }
                                            if (anchor != null) {
                                                val newIdx = flatKeys.indexOf(anchor.key as String)
                                                if (newIdx >= 0) {
                                                    listState.requestScrollToItem(
                                                        index = newIdx,
                                                        scrollOffset = (-anchor.offset).coerceAtLeast(0),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    prevKeys = flatKeys
                                }
                            }

                            // Preload earlier history silently while scrolling up (well before reaching index 0).
                            LaunchedEffect(listState, prevParam, isLoadingEarlier) {
                                if (prevParam.isNullOrBlank()) return@LaunchedEffect
                                snapshotFlow {
                                    listState.isScrollInProgress && listState.firstVisibleItemIndex <= 8
                                }
                                    .distinctUntilChanged()
                                    .collect { nearTopWhileScrolling ->
                                        if (nearTopWhileScrolling && !isLoadingEarlier) {
                                            viewModel.loadEarlierMatches(tab.id)
                                        }
                                    }
                            }

                            // Silently append upcoming fixtures as user scrolls toward the bottom.
                            LaunchedEffect(listState, nextParam, isLoadingLater) {
                                if (nextParam.isNullOrBlank()) return@LaunchedEffect
                                snapshotFlow {
                                    val info = listState.layoutInfo
                                    val total = info.totalItemsCount
                                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    total > 0 && lastVisible >= total - 3
                                }
                                    .distinctUntilChanged()
                                    .collect { nearBottom ->
                                        if (nearBottom && !isLoadingLater) {
                                            viewModel.loadLaterMatches(tab.id)
                                        }
                                    }
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 2.dp,
                                        bottom = floatingNavBottomPadding + 16.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(itemGap),
                                ) {
                                    items(
                                        items = flatItems,
                                        key = { it.key },
                                        contentType = { item ->
                                            when (item) {
                                                is MatchTimelineItem.DateHeader -> "date_header"
                                                is MatchTimelineItem.MatchRow -> "match_row"
                                                is MatchTimelineItem.BottomLoader -> "bottom_loader"
                                            }
                                        },
                                    ) { item ->
                                        when (item) {
                                            is MatchTimelineItem.DateHeader -> {
                                                val hasLiveInGroup = item.group.matches.any {
                                                    it.status == MatchStatus.PLAYING
                                                }
                                                MatchDateGroupHeader(
                                                    label = item.group.headerLabel,
                                                    hasLive = hasLiveInGroup,
                                                )
                                            }
                                            is MatchTimelineItem.MatchRow -> {
                                                val showThisScore = uiState.showMatchScores ||
                                                    (item.match.matchId in uiState.revealedMatchIds)
                                                MatchCard(
                                                    match = item.match,
                                                    showScores = showThisScore,
                                                    positionInGroup = item.positionInGroup,
                                                    onRevealScore = {
                                                        viewModel.revealMatchScoreLocally(item.match.matchId)
                                                    },
                                                    onClick = {
                                                        if (item.match.matchId.isNotBlank()) {
                                                            onMatchClick(item.match.matchId)
                                                        }
                                                    },
                                                )
                                            }
                                            is MatchTimelineItem.BottomLoader -> {
                                                TimelineBottomLoader()
                                            }
                                        }
                                    }
                                }

                                // Non-layout-shifting floating top micro-pill (never displaces list items!).
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isLoadingEarlier,
                                    enter = fadeIn(CleanGoalMotion.effectsEnter(150)) +
                                        slideInVertically(CleanGoalMotion.effectsEnter(180)) { -it },
                                    exit = fadeOut(CleanGoalMotion.effectsExit(140)) +
                                        slideOutVertically(CleanGoalMotion.effectsExit(150)) { -it },
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                                        shadowElevation = 3.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.8.dp,
                                                color = colorScheme.primary,
                                            )
                                            Text(
                                                text = "正在衔接更早赛果…",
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

                    // Non-layout-shifting floating refresh micro-pill so bottom-bar & top-bar
                    // refreshes give clear feedback without interfering with upward history preload.
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isRefreshing && activePageState?.isLoadingEarlier != true,
                        enter = fadeIn(CleanGoalMotion.effectsEnter(150)) +
                            slideInVertically(CleanGoalMotion.effectsEnter(180)) { -it },
                        exit = fadeOut(CleanGoalMotion.effectsExit(140)) +
                            slideOutVertically(CleanGoalMotion.effectsExit(150)) { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            shadowElevation = 3.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = colorScheme.primary,
                                )
                                Text(
                                    text = "正在刷新赛程…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart floating "回到今天" capsule pill when user scrolls away from Today in either direction.
        AnimatedVisibility(
            visible = showJumpTodayPill,
            enter = fadeIn(CleanGoalMotion.effectsEnter(180)) +
                scaleIn(initialScale = 0.90f, animationSpec = CleanGoalMotion.effectsEnter(200)),
            exit = fadeOut(CleanGoalMotion.effectsExit(140)) +
                scaleOut(targetScale = 0.90f, animationSpec = CleanGoalMotion.effectsExit(140)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = floatingNavBottomPadding + 8.dp),
        ) {
            Surface(
                onClick = {
                    val currentState = listStates[activeTabId] ?: return@Surface
                    autoScrollController.scrollToTop(
                        listState = currentState,
                        targetIndex = activeTodayIndex,
                        topBarState = topBarScrollBehavior.state,
                    )
                },
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.primaryContainer,
                border = BorderStroke(0.6.dp, colorScheme.primary.copy(alpha = 0.28f)),
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = "回到今天",
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "回到今天",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

private fun computeTodayItemIndex(
    groups: List<MatchDateGroup>,
    today: LocalDate,
): Int {
    if (groups.isEmpty()) return 0
    var cursor = 0
    for (group in groups) {
        if (!group.date.isBefore(today)) {
            return cursor
        }
        cursor += 1 + group.matches.size
    }
    return (cursor - 1).coerceAtLeast(0)
}

@Composable
private fun TimelineBottomLoader() {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.8.dp,
            color = colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "正在加载后续赛程…",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MatchesLoadingSkeleton(
    bottomPadding: Dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
    ) {
        items(7) {
            MatchRowShimmerPlaceholder()
            HorizontalDivider(
                thickness = 0.5.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun MatchDateGroupHeader(
    label: String,
    hasLive: Boolean,
) {
    val pureColors = LocalCleanGoalColors.current
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasLive) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(pureColors.liveRed),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (hasLive) colorScheme.onSurface else colorScheme.onSurfaceVariant,
        )
    }
}

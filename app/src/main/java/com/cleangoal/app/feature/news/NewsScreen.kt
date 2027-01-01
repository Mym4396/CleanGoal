package com.cleangoal.app.feature.news

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.theme.LocalFeedCardStyle
import com.cleangoal.app.core.theme.LocalListDensity
import com.cleangoal.app.core.ui.CapsuleTabItem
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LocalAutoHideTopBarOnScroll
import com.cleangoal.app.core.ui.LocalCurrentDestination
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.PureCapsuleTabStrip
import com.cleangoal.app.core.ui.CleanGoalBrandLogo
import com.cleangoal.app.core.ui.PureFloatingIconButton
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.TopBarCollapseMath
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.core.ui.collapsibleTopBarContainerHeight
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController
import com.cleangoal.app.core.ui.resetTopBarState
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsTab
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val NewsTopBarContentHeight = 58.dp

// PureCapsuleTabPill (34.dp) + vertical contentPadding 6.dp * 2 in NewsScreen's strip.
private val NewsCapsuleStripHeight = 46.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    viewModel: NewsViewModel,
    onOpenArticle: (String) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val floatingBottomPadding = LocalFloatingNavBarBottomPadding.current
    val context = LocalContext.current
    val autoHideTopBarEnabled = LocalAutoHideTopBarOnScroll.current
    val currentDestination = LocalCurrentDestination.current
    val autoHideEnabledState = rememberUpdatedState(autoHideTopBarEnabled)
    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(
        canScroll = { autoHideEnabledState.value },
    )
    val density = LocalDensity.current
    val topBarContentHeightPx = with(density) { NewsTopBarContentHeight.roundToPx().toFloat() }
    val capsuleStripHeightPx = with(density) { NewsCapsuleStripHeight.roundToPx().toFloat() }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)

    val newsTabs = (uiState.tabsState as? UiState.Success)?.data.orEmpty()
    val pagerState = rememberPagerState(pageCount = { newsTabs.size.coerceAtLeast(1) })
    val listStates = remember { mutableStateMapOf<String, LazyListState>() }
    val scope = rememberCoroutineScope()
    val autoScrollController = rememberTabAutoScrollController()

    LaunchedEffect(pagerState.currentPage) {
        autoScrollController.cancel()
    }
    val capsuleItems = remember(newsTabs) {
        newsTabs.map { CapsuleTabItem(id = it.id, label = it.label) }
    }
    val collapsibleHeightPx = TopBarCollapseMath.collapsibleHeaderHeightPx(
        brandRowHeightPx = topBarContentHeightPx,
        capsuleStripHeightPx = capsuleStripHeightPx,
        showCapsuleStrip = capsuleItems.isNotEmpty(),
    )

    // Custom NewsTopBar (brand row + channel capsule strip) collapses as one unit below the status bar.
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

    // Reset to fully visible on first composition, when returning to this tab, or when toggle changes.
    LaunchedEffect(currentDestination, autoHideTopBarEnabled) {
        topBarScrollBehavior.state.contentOffset = 0f
        topBarScrollBehavior.state.heightOffset = 0f
    }

    var actionMenuArticle by remember { mutableStateOf<NewsArticle?>(null) }
    var muteDialogArticle by remember { mutableStateOf<NewsArticle?>(null) }

    val dataSourceRevision by DataSourceConfig.revision.collectAsStateWithLifecycle()
    var lastHandledRevision by remember { mutableLongStateOf(dataSourceRevision) }
    LaunchedEffect(dataSourceRevision) {
        if (dataSourceRevision != lastHandledRevision) {
            lastHandledRevision = dataSourceRevision
            if (DataSourceConfig.isConfigured) {
                viewModel.loadTabs()
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val handleActiveChannelReselect: (NewsTab?) -> Unit = { tab ->
        val topBarOffset = if (autoHideTopBarEnabled) topBarScrollBehavior.state.heightOffset else 0f
        if (tab == null) {
            val action = decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = false,
                targetTopIndex = 0,
                topBarHeightOffset = topBarOffset,
                isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
                isRefreshing = uiState.tabsState is UiState.Loading,
                hasScrollableItems = false,
            )
            when (action) {
                TabReselectAction.SCROLL_TO_TOP -> resetTopBarState(topBarScrollBehavior.state)
                TabReselectAction.REFRESH -> viewModel.loadTabs()
                TabReselectAction.IGNORE -> Unit
            }
        } else {
            val feedState = uiState.tabFeeds[tab.id]
            val listState = listStates[tab.id]
            val hasScrollableItems = feedState?.status is UiState.Success && listState != null
            val action = decideTabReselectAction(
                firstVisibleItemIndex = listState?.firstVisibleItemIndex ?: 0,
                firstVisibleItemScrollOffset = listState?.firstVisibleItemScrollOffset ?: 0,
                canScrollBackward = listState?.canScrollBackward ?: false,
                canScrollForward = listState?.canScrollForward ?: false,
                targetTopIndex = 0,
                topBarHeightOffset = topBarOffset,
                isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
                isRefreshing = feedState?.isRefreshing == true || feedState?.status is UiState.Loading,
                hasScrollableItems = hasScrollableItems,
            )
            when (action) {
                TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                    listState = listState.takeIf { hasScrollableItems },
                    targetIndex = 0,
                    topBarState = topBarScrollBehavior.state,
                )
                TabReselectAction.REFRESH -> viewModel.refreshTab(tab)
                TabReselectAction.IGNORE -> Unit
            }
        }
    }

    ObserveTabReselect(route = Routes.News) {
        val activeIndex = pagerState.currentPage.coerceIn(0, (newsTabs.size - 1).coerceAtLeast(0))
        handleActiveChannelReselect(newsTabs.getOrNull(activeIndex))
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (autoHideTopBarEnabled) {
                    Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection)
                } else {
                    Modifier
                }
            ),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = floatingBottomPadding),
            )
        },
        topBar = {
            val selectedIndex = pagerState.currentPage.coerceIn(0, (newsTabs.size - 1).coerceAtLeast(0))
            NewsTopBar(
                onSearchClick = onOpenSearch,
                onChannelManagerClick = viewModel::openChannelManager,
                heightOffsetPx = if (autoHideTopBarEnabled) topBarScrollBehavior.state.heightOffset else 0f,
                statusBarTopPx = statusBarTopPx,
                capsuleItems = capsuleItems,
                selectedCapsuleIndex = selectedIndex,
                onSelectCapsule = { index ->
                    val tab = newsTabs.getOrNull(index) ?: return@NewsTopBar
                    if (index == selectedIndex) {
                        handleActiveChannelReselect(tab)
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val tabsState = uiState.tabsState) {
                is UiState.Loading -> {
                    NewsListShimmer(bottomPadding = floatingBottomPadding + 12.dp)
                }
                is UiState.Error -> {
                    ErrorRetryView(
                        message = tabsState.message,
                        onRetry = viewModel::loadTabs,
                        modifier = Modifier.padding(bottom = floatingBottomPadding),
                    )
                }
                is UiState.Empty -> {
                    EmptyStateView(
                        title = tabsState.message ?: "暂无资讯频道",
                        icon = Icons.Outlined.Newspaper,
                        actionLabel = "重新加载",
                        onAction = viewModel::loadTabs,
                        modifier = Modifier.padding(bottom = floatingBottomPadding),
                    )
                }
                is UiState.Success -> {
                    NewsTabsPagerContent(
                        tabs = tabsState.data,
                        tabFeeds = uiState.tabFeeds,
                        pagerState = pagerState,
                        listStates = listStates,
                        onTabVisible = viewModel::ensureTabLoaded,
                        onRefreshTab = viewModel::refreshTab,
                        onRetryTab = viewModel::retryTab,
                        onLoadMore = viewModel::loadMore,
                        onOpenArticle = onOpenArticle,
                        onArticleLongClick = { actionMenuArticle = it },
                    )
                }
            }
        }
    }

    if (uiState.isChannelSheetVisible && uiState.allAvailableTabs.isNotEmpty()) {
        ChannelManagerSheet(
            allAvailableTabs = uiState.allAvailableTabs,
            enabledTabs = uiState.enabledTabs,
            onDismiss = viewModel::dismissChannelManager,
            onSave = viewModel::saveChannelConfiguration,
            onResetDefault = viewModel::resetDefaultChannels,
        )
    }

    actionMenuArticle?.let { article ->
        ArticleQuickActionSheet(
            article = article,
            onDismiss = { actionMenuArticle = null },
            onBookmark = {
                viewModel.toggleBookmark(article)
                actionMenuArticle = null
            },
            onMuteKeyword = {
                muteDialogArticle = article
                actionMenuArticle = null
            },
            onShare = {
                shareArticleLink(context, article.title, article.shareUrl)
                actionMenuArticle = null
            },
        )
    }

    muteDialogArticle?.let { article ->
        QuickMuteKeywordDialog(
            suggestedText = article.title,
            onDismiss = { muteDialogArticle = null },
            onConfirm = { keyword ->
                viewModel.addMutedKeyword(keyword)
                muteDialogArticle = null
            },
        )
    }
}

@Composable
private fun NewsTopBar(
    onSearchClick: () -> Unit,
    onChannelManagerClick: () -> Unit,
    modifier: Modifier = Modifier,
    heightOffsetPx: Float = 0f,
    statusBarTopPx: Int = 0,
    capsuleItems: List<CapsuleTabItem> = emptyList(),
    selectedCapsuleIndex: Int = 0,
    onSelectCapsule: (Int) -> Unit = {},
) {
    Surface(
        modifier = modifier.collapsibleTopBarContainerHeight(
            heightOffsetPx = heightOffsetPx,
            minVisibleHeightPx = statusBarTopPx,
        ),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(NewsTopBarContentHeight)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    CleanGoalBrandLogo(size = 28.dp)
                    Text(
                        text = "净球",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = "CleanGoal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PureFloatingIconButton(
                        onClick = onSearchClick,
                        contentDescription = "搜索资讯、球队、球员",
                        icon = Icons.Rounded.Search,
                    )
                    PureFloatingIconButton(
                        onClick = onChannelManagerClick,
                        contentDescription = "频道管理",
                        icon = Icons.Rounded.Tune,
                    )
                }
            }

            if (capsuleItems.isNotEmpty()) {
                PureCapsuleTabStrip(
                    items = capsuleItems,
                    selectedIndex = selectedCapsuleIndex,
                    onSelect = onSelectCapsule,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun NewsTabsPagerContent(
    tabs: List<NewsTab>,
    tabFeeds: Map<String, TabFeedState>,
    pagerState: PagerState,
    listStates: SnapshotStateMap<String, LazyListState>,
    onTabVisible: (NewsTab) -> Unit,
    onRefreshTab: (NewsTab) -> Unit,
    onRetryTab: (NewsTab) -> Unit,
    onLoadMore: (NewsTab) -> Unit,
    onOpenArticle: (String) -> Unit,
    onArticleLongClick: (NewsArticle) -> Unit,
) {
    LaunchedEffect(tabs, pagerState.currentPage) {
        val safeIdx = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
        tabs.getOrNull(safeIdx)?.let(onTabVisible)
    }

    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        key = { index -> tabs.getOrNull(index)?.id ?: index },
        modifier = Modifier.fillMaxSize(),
    ) { pageIndex ->
        val tab = tabs.getOrNull(pageIndex) ?: return@HorizontalPager
        val feedState = tabFeeds[tab.id] ?: TabFeedState(tab = tab)
        val listState = listStates.getOrPut(tab.id) { LazyListState() }

        NewsTabFeedPage(
            tab = tab,
            feedState = feedState,
            listState = listState,
            onRefresh = { onRefreshTab(tab) },
            onRetry = { onRetryTab(tab) },
            onLoadMore = { onLoadMore(tab) },
            onOpenArticle = onOpenArticle,
            onArticleLongClick = onArticleLongClick,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewsTabFeedPage(
    tab: NewsTab,
    feedState: TabFeedState,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onArticleLongClick: (NewsArticle) -> Unit,
) {
    val floatingBottomPadding = LocalFloatingNavBarBottomPadding.current

    PullToRefreshBox(
        isRefreshing = feedState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        when (val status = feedState.status) {
            is UiState.Loading -> {
                NewsListShimmer(bottomPadding = floatingBottomPadding + 12.dp)
            }
            is UiState.Error -> {
                ErrorRetryView(
                    message = status.message,
                    onRetry = onRetry,
                    modifier = Modifier.padding(bottom = floatingBottomPadding),
                )
            }
            is UiState.Empty -> {
                EmptyStateView(
                    title = status.message ?: "暂无资讯内容",
                    subtitle = "下拉或点击下方按钮刷新「${tab.label}」",
                    icon = Icons.Outlined.Newspaper,
                    actionLabel = "刷新试试",
                    onAction = onRefresh,
                    modifier = Modifier.padding(bottom = floatingBottomPadding),
                )
            }
            is UiState.Success -> {
                val content = status.data
                LaunchedEffect(listState, content.articles.size, content.nextPageUrl, feedState.isLoadingMore) {
                    snapshotFlow {
                        val layoutInfo = listState.layoutInfo
                        val total = layoutInfo.totalItemsCount
                        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        total > 0 && lastVisible >= total - 4
                    }
                        .distinctUntilChanged()
                        .collect { nearEnd ->
                            if (nearEnd && content.nextPageUrl != null && !feedState.isLoadingMore) {
                                onLoadMore()
                            }
                        }
                }

                val cardStyle = LocalFeedCardStyle.current
                val density = LocalListDensity.current
                val itemGap = when (cardStyle) {
                    FeedCardStyle.SEAMLESS -> 0.dp
                    FeedCardStyle.GROUPED -> 3.dp
                    FeedCardStyle.FLOATING -> (density.groupGapDp - 2).coerceAtLeast(6).dp
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 6.dp,
                        bottom = floatingBottomPadding + 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(itemGap),
                ) {
                    if (content.featuredBanners.isNotEmpty()) {
                        item(key = "featured_banner_${tab.id}") {
                            FeaturedBannerCarousel(
                                banners = content.featuredBanners,
                                onArticleClick = { onOpenArticle(it.id) },
                                onArticleLongClick = onArticleLongClick,
                                modifier = Modifier.padding(bottom = if (cardStyle == FeedCardStyle.SEAMLESS) 6.dp else 0.dp),
                            )
                        }
                    }

                    items(
                        items = content.articles,
                        key = { "${tab.id}_${it.id}" },
                    ) { article ->
                        NewsArticleCard(
                            article = article,
                            onClick = { onOpenArticle(article.id) },
                            onLongClick = { onArticleLongClick(article) },
                        )
                    }

                    item(key = "pagination_footer_${tab.id}") {
                        PaginationFooter(
                            isLoadingMore = feedState.isLoadingMore,
                            errorMessage = feedState.loadMoreError,
                            hasMore = content.nextPageUrl != null,
                            onRetry = onLoadMore,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticleQuickActionSheet(
    article: NewsArticle,
    onDismiss: () -> Unit,
    onBookmark: () -> Unit,
    onMuteKeyword: () -> Unit,
    onShare: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ListItem(
                headlineContent = { Text("收藏 / 取消收藏") },
                leadingContent = {
                    Icon(imageVector = Icons.Outlined.BookmarkAdd, contentDescription = null)
                },
                colors = androidx.compose.material3.ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBookmark),
            )
            ListItem(
                headlineContent = { Text("屏蔽关键词…") },
                supportingContent = { Text("隐藏包含指定词语的资讯") },
                leadingContent = {
                    Icon(imageVector = Icons.Outlined.VisibilityOff, contentDescription = null)
                },
                colors = androidx.compose.material3.ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onMuteKeyword),
            )
            ListItem(
                headlineContent = { Text("分享文章链接") },
                leadingContent = {
                    Icon(imageVector = Icons.Outlined.Share, contentDescription = null)
                },
                colors = androidx.compose.material3.ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onShare),
            )
        }
    }
}

@Composable
private fun QuickMuteKeywordDialog(
    suggestedText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var keyword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加屏蔽关键词") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "包含该关键词的资讯将立即在所有频道中隐藏，随时可在「我的 → 屏蔽词管理」恢复。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    placeholder = { Text("例如：花边、转会流言…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suggestedText.isNotBlank()) {
                    Text(
                        text = "原文标题：$suggestedText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(keyword) },
                enabled = keyword.trim().isNotEmpty(),
            ) {
                Text("确认屏蔽")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

private fun shareArticleLink(context: Context, title: String, shareUrl: String) {
    val shareText = if (shareUrl.startsWith("https://", ignoreCase = true)) {
        "$title\n$shareUrl"
    } else {
        title
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "分享资讯"))
    }
}

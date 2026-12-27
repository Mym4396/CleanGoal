package com.cleangoal.app.feature.news

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.NewsTab
import com.cleangoal.app.domain.repository.NewsRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewsFeedContent(
    val featuredBanners: List<NewsArticle>,
    val articles: List<NewsArticle>,
    val nextPageUrl: String?,
    val filteredOutCount: Int = 0,
)

data class TabFeedState(
    val tab: NewsTab,
    val status: UiState<NewsFeedContent> = UiState.Loading,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
)

data class NewsScreenUiState(
    val tabsState: UiState<List<NewsTab>> = UiState.Loading,
    val allAvailableTabs: List<NewsTab> = emptyList(),
    val enabledTabs: List<NewsTab> = emptyList(),
    val tabFeeds: Map<String, TabFeedState> = emptyMap(),
    val mutedKeywords: Set<String> = emptySet(),
    val isChannelSheetVisible: Boolean = false,
    val snackbarMessage: String? = null,
)

private data class RawTabFeedState(
    val tab: NewsTab,
    val isLoadingInitial: Boolean = true,
    val initialError: String? = null,
    val featuredBanners: List<NewsArticle> = emptyList(),
    val articles: List<NewsArticle> = emptyList(),
    val nextPageUrl: String? = null,
    val serverFilteredCount: Int = 0,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
)

private data class NewsUiControls(
    val isChannelSheetVisible: Boolean = false,
    val snackbarMessage: String? = null,
)

class NewsViewModel(
    private val newsRepository: NewsRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val preferencesFlow: Flow<UserPreferences>,
    private val saveEnabledTabIds: suspend (List<String>) -> Unit,
) : ViewModel() {

    constructor(
        newsRepository: NewsRepository,
        userLibraryRepository: UserLibraryRepository,
        preferencesRepository: UserPreferencesRepository,
    ) : this(
        newsRepository = newsRepository,
        userLibraryRepository = userLibraryRepository,
        preferencesFlow = preferencesRepository.preferences,
        saveEnabledTabIds = preferencesRepository::setEnabledNewsTabIds,
    )

    private val rawTabsState = MutableStateFlow<UiState<List<NewsTab>>>(UiState.Loading)
    private val rawFeeds = MutableStateFlow<Map<String, RawTabFeedState>>(emptyMap())
    private val uiControls = MutableStateFlow(NewsUiControls())

    private val tabLoadJobs = mutableMapOf<String, Job>()
    private val tabLoadMoreJobs = mutableMapOf<String, Job>()

    private val mutedKeywordsFlow: Flow<Set<String>> = userLibraryRepository
        .observeMutedKeywords()
        .map { entities ->
            entities
                .map { it.keyword.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }

    val uiState: StateFlow<NewsScreenUiState> = combine(
        rawTabsState,
        preferencesFlow.map { it.enabledNewsTabIds },
        rawFeeds,
        mutedKeywordsFlow,
        uiControls,
    ) { tabsUiState, savedTabIds, feedsMap, mutedKeywords, controls ->
        val allTabs = (tabsUiState as? UiState.Success)?.data.orEmpty()
        val enabledTabs = resolveEnabledTabs(allTabs = allTabs, savedTabIds = savedTabIds)

        val resolvedTabsState: UiState<List<NewsTab>> = when (tabsUiState) {
            is UiState.Success -> {
                if (enabledTabs.isEmpty()) {
                    UiState.Empty("暂无可用的足球资讯频道")
                } else {
                    UiState.Success(enabledTabs)
                }
            }
            is UiState.Loading -> UiState.Loading
            is UiState.Empty -> tabsUiState
            is UiState.Error -> tabsUiState
        }

        val resolvedFeeds = enabledTabs.associate { tab ->
            val raw = feedsMap[tab.id]
            tab.id to if (raw == null) {
                TabFeedState(tab = tab, status = UiState.Loading)
            } else {
                toTabFeedState(raw = raw, mutedKeywords = mutedKeywords)
            }
        }

        NewsScreenUiState(
            tabsState = resolvedTabsState,
            allAvailableTabs = allTabs,
            enabledTabs = enabledTabs,
            tabFeeds = resolvedFeeds,
            mutedKeywords = mutedKeywords,
            isChannelSheetVisible = controls.isChannelSheetVisible,
            snackbarMessage = controls.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NewsScreenUiState(),
    )

    init {
        loadTabs()
    }

    fun loadTabs() {
        viewModelScope.launch {
            rawTabsState.value = UiState.Loading
            val result = newsRepository.getCleanNewsTabs()
            result.fold(
                onSuccess = { tabs ->
                    if (tabs.isEmpty()) {
                        rawTabsState.value = UiState.Empty("暂无可用的足球资讯频道")
                    } else {
                        rawTabsState.value = UiState.Success(tabs)
                        val savedIds = preferencesFlow.firstOrNull()?.enabledNewsTabIds.orEmpty()
                        val resolvedEnabled = resolveEnabledTabs(allTabs = tabs, savedTabIds = savedIds)
                        resolvedEnabled.firstOrNull()?.let { ensureTabLoaded(it) }
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    rawTabsState.value = UiState.Error(
                        message = throwable.localizedMessage ?: "无法加载资讯频道，请检查网络",
                        throwable = throwable,
                    )
                },
            )
        }
    }

    fun ensureTabLoaded(tab: NewsTab) {
        val current = rawFeeds.value[tab.id]
        if (current != null && !current.isLoadingInitial && current.initialError == null) {
            return
        }
        if (tabLoadJobs[tab.id]?.isActive == true) {
            return
        }
        fetchTabPage(tab = tab, isRefresh = false)
    }

    fun refreshTab(tab: NewsTab) {
        tabLoadMoreJobs.remove(tab.id)?.cancel()
        tabLoadJobs.remove(tab.id)?.cancel()
        fetchTabPage(tab = tab, isRefresh = true)
    }

    fun retryTab(tab: NewsTab) {
        tabLoadJobs.remove(tab.id)?.cancel()
        fetchTabPage(tab = tab, isRefresh = false)
    }

    private fun fetchTabPage(tab: NewsTab, isRefresh: Boolean) {
        val job = viewModelScope.launch {
            rawFeeds.update { currentMap ->
                val existing = currentMap[tab.id]
                val updated = if (isRefresh && existing != null && !existing.isLoadingInitial) {
                    existing.copy(
                        isRefreshing = true,
                        loadMoreError = null,
                    )
                } else {
                    RawTabFeedState(
                        tab = tab,
                        isLoadingInitial = true,
                        initialError = null,
                        isRefreshing = isRefresh,
                    )
                }
                currentMap + (tab.id to updated)
            }

            val result = newsRepository.getNewsFeed(tab = tab, pageUrl = null)
            result.fold(
                onSuccess = { page ->
                    rawFeeds.update { currentMap ->
                        currentMap + (tab.id to page.toRawState(tab))
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    val errorMsg = throwable.localizedMessage ?: "资讯加载失败，请稍后重试"
                    rawFeeds.update { currentMap ->
                        val existing = currentMap[tab.id]
                        if (existing != null && existing.articles.isNotEmpty()) {
                            showSnackbar("刷新失败：$errorMsg")
                            currentMap + (tab.id to existing.copy(isRefreshing = false))
                        } else {
                            currentMap + (
                                tab.id to RawTabFeedState(
                                    tab = tab,
                                    isLoadingInitial = false,
                                    initialError = errorMsg,
                                    isRefreshing = false,
                                )
                            )
                        }
                    }
                },
            )
        }
        tabLoadJobs[tab.id] = job
    }

    fun loadMore(tab: NewsTab) {
        val current = rawFeeds.value[tab.id] ?: return
        val nextUrl = current.nextPageUrl ?: return
        if (current.isLoadingInitial || current.isRefreshing || current.isLoadingMore) return
        if (tabLoadMoreJobs[tab.id]?.isActive == true) return

        val job = viewModelScope.launch {
            rawFeeds.update { map ->
                val existing = map[tab.id] ?: return@update map
                map + (tab.id to existing.copy(isLoadingMore = true, loadMoreError = null))
            }

            val result = newsRepository.getNewsFeed(tab = tab, pageUrl = nextUrl)
            result.fold(
                onSuccess = { nextPage ->
                    rawFeeds.update { map ->
                        val existing = map[tab.id] ?: return@update map
                        val existingIds = existing.articles.mapTo(HashSet()) { it.id }
                        val appended = nextPage.articles.filter { it.id !in existingIds }
                        val updatedNextUrl = nextPage.nextPageUrl?.takeIf { it != nextUrl }
                        map + (
                            tab.id to existing.copy(
                                articles = existing.articles + appended,
                                nextPageUrl = updatedNextUrl,
                                serverFilteredCount = existing.serverFilteredCount + nextPage.filteredOutCount,
                                isLoadingMore = false,
                                loadMoreError = null,
                            )
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    rawFeeds.update { map ->
                        val existing = map[tab.id] ?: return@update map
                        map + (
                            tab.id to existing.copy(
                                isLoadingMore = false,
                                loadMoreError = throwable.localizedMessage ?: "加载更多失败，点击重试",
                            )
                        )
                    }
                },
            )
        }
        tabLoadMoreJobs[tab.id] = job
    }

    fun openChannelManager() {
        uiControls.update { it.copy(isChannelSheetVisible = true) }
    }

    fun dismissChannelManager() {
        uiControls.update { it.copy(isChannelSheetVisible = false) }
    }

    fun saveChannelConfiguration(enabledTabIds: List<String>) {
        val allTabs = (rawTabsState.value as? UiState.Success)?.data.orEmpty()
        val validIds = allTabs.mapTo(HashSet()) { it.id }
        val sanitized = enabledTabIds.filter { it in validIds }.distinct()
        val finalIds = sanitized.ifEmpty { allTabs.take(1).map { it.id } }
        viewModelScope.launch {
            saveEnabledTabIds(finalIds)
            uiControls.update {
                it.copy(
                    isChannelSheetVisible = false,
                    snackbarMessage = "频道设置已更新",
                )
            }
        }
    }

    fun resetDefaultChannels() {
        val allTabs = (rawTabsState.value as? UiState.Success)?.data.orEmpty()
        val defaults = allTabs.filter { it.isDefaultEnabled }.ifEmpty { allTabs }.map { it.id }
        viewModelScope.launch {
            saveEnabledTabIds(defaults)
            uiControls.update {
                it.copy(
                    isChannelSheetVisible = false,
                    snackbarMessage = "已恢复默认足球频道",
                )
            }
        }
    }

    fun toggleBookmark(article: NewsArticle) {
        viewModelScope.launch {
            val saved = userLibraryRepository.toggleBookmark(article)
            showSnackbar(if (saved) "已收藏《${article.title.take(14)}》" else "已取消收藏")
        }
    }

    fun addMutedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            userLibraryRepository.addMutedKeyword(trimmed)
            showSnackbar("已屏蔽关键词「$trimmed」")
        }
    }

    fun clearSnackbar() {
        uiControls.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        uiControls.update { it.copy(snackbarMessage = message) }
    }

    private fun NewsFeedPage.toRawState(tab: NewsTab): RawTabFeedState =
        RawTabFeedState(
            tab = tab,
            isLoadingInitial = false,
            initialError = null,
            featuredBanners = featuredBanners.distinctBy { it.id },
            articles = articles.distinctBy { it.id },
            nextPageUrl = nextPageUrl,
            serverFilteredCount = filteredOutCount,
            isRefreshing = false,
            isLoadingMore = false,
            loadMoreError = null,
        )

    private fun toTabFeedState(
        raw: RawTabFeedState,
        mutedKeywords: Set<String>,
    ): TabFeedState {
        if (raw.isLoadingInitial) {
            return TabFeedState(
                tab = raw.tab,
                status = UiState.Loading,
                isRefreshing = raw.isRefreshing,
            )
        }
        if (raw.initialError != null) {
            return TabFeedState(
                tab = raw.tab,
                status = UiState.Error(raw.initialError),
                isRefreshing = false,
            )
        }

        val filteredBanners = raw.featuredBanners.filterNot { it.matchesMutedKeywords(mutedKeywords) }
        val filteredArticles = raw.articles.filterNot { it.matchesMutedKeywords(mutedKeywords) }
        val mutedCount = (raw.featuredBanners.size - filteredBanners.size) +
            (raw.articles.size - filteredArticles.size)

        val status = if (filteredBanners.isEmpty() && filteredArticles.isEmpty()) {
            val emptyMessage = if (mutedCount > 0) {
                "当前频道资讯已被屏蔽词隐藏"
            } else {
                "暂无最新足球资讯"
            }
            UiState.Empty(emptyMessage)
        } else {
            UiState.Success(
                NewsFeedContent(
                    featuredBanners = filteredBanners,
                    articles = filteredArticles,
                    nextPageUrl = raw.nextPageUrl,
                    filteredOutCount = raw.serverFilteredCount + mutedCount,
                ),
            )
        }

        return TabFeedState(
            tab = raw.tab,
            status = status,
            isRefreshing = raw.isRefreshing,
            isLoadingMore = raw.isLoadingMore,
            loadMoreError = raw.loadMoreError,
        )
    }

    companion object {
        fun resolveEnabledTabs(
            allTabs: List<NewsTab>,
            savedTabIds: List<String>,
        ): List<NewsTab> {
            if (allTabs.isEmpty()) return emptyList()
            if (savedTabIds.isEmpty()) {
                return allTabs.filter { it.isDefaultEnabled }.ifEmpty { allTabs }
            }
            val byId = allTabs.associateBy { it.id }
            val ordered = savedTabIds.mapNotNull { byId[it] }.distinctBy { it.id }
            return ordered.ifEmpty { allTabs.filter { it.isDefaultEnabled }.ifEmpty { allTabs.take(1) } }
        }

        fun NewsArticle.matchesMutedKeywords(keywords: Set<String>): Boolean {
            if (keywords.isEmpty()) return false
            return keywords.any { kw ->
                title.contains(kw, ignoreCase = true) ||
                    description.contains(kw, ignoreCase = true) ||
                    (authorName?.contains(kw, ignoreCase = true) == true)
            }
        }

        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NewsViewModel(
                        newsRepository = dataContainer.newsRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                    ) as T
                }
            }
    }
}

package com.cleangoal.app.feature.news

import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.NewsTab
import com.cleangoal.app.domain.repository.NewsRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NewsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeNewsRepository: FakeNewsRepository
    private lateinit var fakeLibraryRepository: FakeUserLibraryRepository
    private lateinit var preferencesFlow: MutableStateFlow<UserPreferences>

    private val sampleTabs = listOf(
        NewsTab(id = "1", label = "头条", apiUrl = "https://example.invalid/v3/archive/app/tabs/getlists?id=1", isDefaultEnabled = true),
        NewsTab(id = "3", label = "英超", apiUrl = "https://example.invalid/v3/archive/app/tabs/getlists?id=3", isDefaultEnabled = true),
        NewsTab(id = "56", label = "中超", apiUrl = "https://example.invalid/v3/archive/app/tabs/getlists?id=56", isDefaultEnabled = false),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeNewsRepository = FakeNewsRepository(tabs = sampleTabs)
        fakeLibraryRepository = FakeUserLibraryRepository()
        preferencesFlow = MutableStateFlow(UserPreferences())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): NewsViewModel = NewsViewModel(
        newsRepository = fakeNewsRepository,
        userLibraryRepository = fakeLibraryRepository,
        preferencesFlow = preferencesFlow,
        saveEnabledTabIds = { ids ->
            preferencesFlow.update { it.copy(enabledNewsTabIds = ids) }
        },
    )

    @Test
    fun loadTabs_resolvesDefaultTabsAndLoadsFirstTabFeed() = runTest(testDispatcher) {
        val banner = NewsArticle(id = "b1", title = "欧冠焦点战：阿森纳主场大胜", isTop = true)
        val a1 = NewsArticle(id = "101", title = "萨卡梅开二度助枪手领跑")
        val a2 = NewsArticle(id = "102", title = "皇马公布国家德比大名单")
        fakeNewsRepository.feedPages["1" to null] = Result.success(
            NewsFeedPage(
                tabId = "1",
                featuredBanners = listOf(banner),
                articles = listOf(a1, a2),
                nextPageUrl = "https://example.invalid/next?page=2",
            ),
        )

        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertEquals(listOf("1", "3"), state.enabledTabs.map { it.id })
            val feedStatus = state.tabFeeds["1"]?.status as UiState.Success
            assertEquals(listOf("b1"), feedStatus.data.featuredBanners.map { it.id })
            assertEquals(listOf("101", "102"), feedStatus.data.articles.map { it.id })
            assertEquals("https://example.invalid/next?page=2", feedStatus.data.nextPageUrl)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun loadTabs_respectsSavedEnabledNewsTabIdsOrder() = runTest(testDispatcher) {
        preferencesFlow.value = UserPreferences(enabledNewsTabIds = listOf("56", "1"))
        fakeNewsRepository.feedPages["56" to null] = Result.success(
            NewsFeedPage(
                tabId = "56",
                articles = listOf(NewsArticle(id = "5601", title = "上海申花客场取胜")),
            ),
        )

        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertEquals(listOf("56", "1"), state.enabledTabs.map { it.id })
            val feed = state.tabFeeds["56"]?.status as UiState.Success
            assertEquals("上海申花客场取胜", feed.data.articles.single().title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun loadMore_appendsDeduplicatedArticlesAndHandlesEndOfList() = runTest(testDispatcher) {
        val nextUrl = "https://example.invalid/next?page=2"
        fakeNewsRepository.feedPages["1" to null] = Result.success(
            NewsFeedPage(
                tabId = "1",
                articles = listOf(
                    NewsArticle(id = "101", title = "第一条新闻"),
                    NewsArticle(id = "102", title = "第二条新闻"),
                ),
                nextPageUrl = nextUrl,
            ),
        )
        fakeNewsRepository.feedPages["1" to nextUrl] = Result.success(
            NewsFeedPage(
                tabId = "1",
                articles = listOf(
                    NewsArticle(id = "102", title = "重复的第二条新闻"),
                    NewsArticle(id = "103", title = "第三条新闻"),
                ),
                nextPageUrl = null,
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            vm.loadMore(sampleTabs[0])
            advanceUntilIdle()

            val state = expectMostRecentItem()
            val feed = state.tabFeeds["1"]?.status as UiState.Success
            assertEquals(listOf("101", "102", "103"), feed.data.articles.map { it.id })
            assertNull(feed.data.nextPageUrl)
            assertFalse(state.tabFeeds["1"]!!.isLoadingMore)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun mutedKeywords_reactivelyFilterArticlesAndBannersWithoutRefetch() = runTest(testDispatcher) {
        fakeNewsRepository.feedPages["1" to null] = Result.success(
            NewsFeedPage(
                tabId = "1",
                featuredBanners = listOf(
                    NewsArticle(id = "b1", title = "阿森纳欧冠大胜"),
                    NewsArticle(id = "b2", title = "某球星转会流言汇总"),
                ),
                articles = listOf(
                    NewsArticle(id = "101", title = "英超争冠形势分析"),
                    NewsArticle(id = "102", title = "最新转会流言：中场核心去向"),
                ),
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            val initialFeed = (expectMostRecentItem().tabFeeds["1"]?.status as UiState.Success).data
            assertEquals(2, initialFeed.featuredBanners.size)
            assertEquals(2, initialFeed.articles.size)

            vm.addMutedKeyword("转会流言")
            advanceUntilIdle()

            val afterMute = (expectMostRecentItem().tabFeeds["1"]?.status as UiState.Success).data
            assertEquals(listOf("b1"), afterMute.featuredBanners.map { it.id })
            assertEquals(listOf("101"), afterMute.articles.map { it.id })
            assertEquals(1, fakeNewsRepository.feedFetchCount)

            fakeLibraryRepository.removeMutedKeyword("转会流言")
            advanceUntilIdle()

            val afterUnmute = (expectMostRecentItem().tabFeeds["1"]?.status as UiState.Success).data
            assertEquals(2, afterUnmute.featuredBanners.size)
            assertEquals(2, afterUnmute.articles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveChannelConfiguration_persistsOrderAndPreventsEmptySelection() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()

            vm.saveChannelConfiguration(listOf("56", "3"))
            advanceUntilIdle()
            assertEquals(listOf("56", "3"), expectMostRecentItem().enabledTabs.map { it.id })

            // Empty list must safely fall back to keeping at least 1 tab
            vm.saveChannelConfiguration(emptyList())
            advanceUntilIdle()
            assertEquals(listOf("1"), expectMostRecentItem().enabledTabs.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refreshTab_onFailurePreservesExistingArticlesAndShowsSnackbar() = runTest(testDispatcher) {
        fakeNewsRepository.feedPages["1" to null] = Result.success(
            NewsFeedPage(
                tabId = "1",
                articles = listOf(NewsArticle(id = "101", title = "已加载的干净资讯")),
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            fakeNewsRepository.feedPages["1" to null] = Result.failure(RuntimeException("网络超时"))

            vm.refreshTab(sampleTabs[0])
            advanceUntilIdle()

            val state = expectMostRecentItem()
            val feed = state.tabFeeds["1"]?.status as UiState.Success
            assertEquals(listOf("101"), feed.data.articles.map { it.id })
            assertFalse(state.tabFeeds["1"]!!.isRefreshing)
            assertTrue(state.snackbarMessage?.contains("刷新失败") == true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeNewsRepository(
        private val tabs: List<NewsTab>,
    ) : NewsRepository {
        val feedPages = mutableMapOf<Pair<String, String?>, Result<NewsFeedPage>>()
        var feedFetchCount = 0

        override suspend fun getCleanNewsTabs(): Result<List<NewsTab>> = Result.success(tabs)

        override suspend fun getNewsFeed(tab: NewsTab, pageUrl: String?): Result<NewsFeedPage> {
            feedFetchCount++
            return feedPages[tab.id to pageUrl] ?: Result.success(
                NewsFeedPage(tabId = tab.id, articles = emptyList()),
            )
        }

        override suspend fun getArticleDetail(articleId: String): Result<ArticleDetail> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getRelatedArticles(articleId: String): Result<List<NewsArticle>> =
            Result.success(emptyList())

        override suspend fun getArticleComments(
            articleId: String,
            hot: Boolean,
            nextPageUrl: String?,
        ): Result<CommentPage> = Result.success(CommentPage(emptyList()))

        override suspend fun getCommentReplies(
            commentId: String,
            nextPageUrl: String?,
            sort: String,
        ): Result<CommentRepliesPage> = Result.failure(UnsupportedOperationException())

        override fun getCachedRecentArticles(): List<NewsArticle> = emptyList()
    }

    private class FakeUserLibraryRepository : UserLibraryRepository {
        private val bookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())
        private val mutedKeywords = MutableStateFlow<List<MutedKeywordEntity>>(emptyList())
        private val history = MutableStateFlow<List<ReadHistoryEntity>>(emptyList())
        private val favorites = MutableStateFlow<List<FavoriteEntity>>(emptyList())

        override fun observeBookmarks(): Flow<List<BookmarkEntity>> = bookmarks

        override fun observeIsBookmarked(articleId: String): Flow<Boolean> =
            bookmarks.map { list -> list.any { it.articleId == articleId } }

        override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false

        override suspend fun toggleBookmark(article: NewsArticle): Boolean {
            val exists = bookmarks.value.any { it.articleId == article.id }
            bookmarks.update { current ->
                if (exists) {
                    current.filterNot { it.articleId == article.id }
                } else {
                    current + BookmarkEntity(
                        articleId = article.id,
                        title = article.title,
                        coverUrl = article.thumbUrl,
                        savedAt = 1L,
                    )
                }
            }
            return !exists
        }

        override suspend fun removeBookmark(articleId: String) {
            bookmarks.update { it.filterNot { item -> item.articleId == articleId } }
        }

        override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = history

        override suspend fun recordReadHistory(
            articleId: String,
            title: String,
            coverUrl: String?,
            source: String,
        ) {
            history.update { it + ReadHistoryEntity(articleId, title, coverUrl, source, 1L) }
        }

        override suspend fun clearReadHistory() {
            history.value = emptyList()
        }

        override fun observeFavorites(): Flow<List<FavoriteEntity>> = favorites

        override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
            favorites.map { list -> list.filter { it.entityType == type } }

        override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> =
            favorites.map { list -> list.any { it.entityType == type && it.entityId == entityId } }

        override suspend fun toggleFavorite(
            type: String,
            entityId: String,
            name: String,
            logoUrl: String?,
        ): Boolean = false

        override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = mutedKeywords

        override suspend fun addMutedKeyword(keyword: String) {
            val trimmed = keyword.trim()
            if (trimmed.isEmpty()) return
            mutedKeywords.update { list ->
                if (list.any { it.keyword == trimmed }) list else list + MutedKeywordEntity(trimmed, 1L)
            }
        }

        override suspend fun removeMutedKeyword(keyword: String) {
            mutedKeywords.update { list -> list.filterNot { it.keyword == keyword } }
        }

        override suspend fun computeCacheSizeBytes(): Long = 0L

        override suspend fun clearCaches() = Unit
    }
}

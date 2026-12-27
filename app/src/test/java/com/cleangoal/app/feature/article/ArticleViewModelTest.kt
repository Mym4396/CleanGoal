package com.cleangoal.app.feature.article

import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.ArticleBlock
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.Comment
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.EntityTag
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArticleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeNewsRepository: FakeArticleNewsRepository
    private lateinit var fakeLibraryRepository: FakeArticleLibraryRepository
    private lateinit var preferencesFlow: MutableStateFlow<UserPreferences>

    private val sampleArticle = ArticleDetail(
        id = "9001",
        title = "战术复盘：阿森纳高位逼抢如何瓦解对手中场",
        author = "战术观察室",
        displayTime = "2026-12-26 21:30",
        publishedAtEpochSec = 1_798_320_600L,
        thumbUrl = "https://img.example.com/cover.jpg",
        blocks = listOf(
            ArticleBlock.Heading("上半场中路压迫", level = 2),
            ArticleBlock.Paragraph("厄德高与赖斯的联防切断了对手出球路线。"),
            ArticleBlock.Image(url = "https://img.example.com/tactics.jpg", galleryIndex = 0),
        ),
        galleryImages = listOf("https://img.example.com/tactics.jpg"),
        relatedEntities = listOf(
            EntityTag(id = "50000518", entityType = "TEAM", name = "阿森纳"),
        ),
        isBlockedPaidContent = false,
    )

    private val hotComment = Comment(
        id = "c1",
        articleId = "9001",
        userId = "u1",
        username = "北伦敦枪迷",
        region = "北京",
        content = "赖斯这场覆盖面积太夸张了！",
        upCount = 288,
        replyCount = 2,
        createdAtDisplay = "10分钟前",
        createdAtEpochSec = 1_798_321_000L,
        isGodComment = true,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeNewsRepository = FakeArticleNewsRepository(
            articleDetailResult = Result.success(sampleArticle),
            relatedResult = Result.success(
                listOf(
                    NewsArticle(id = "9002", title = "阿尔特塔赛后发布会实录"),
                    NewsArticle(id = "9001", title = "自身文章应被过滤掉"),
                ),
            ),
            hotCommentsPages = mutableMapOf(
                null to Result.success(CommentPage(comments = listOf(hotComment), nextPageUrl = null)),
            ),
        )
        fakeLibraryRepository = FakeArticleLibraryRepository()
        preferencesFlow = MutableStateFlow(UserPreferences(articleFontScale = 1.0f))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(articleId: String = "9001"): ArticleViewModel = ArticleViewModel(
        articleId = articleId,
        newsRepository = fakeNewsRepository,
        userLibraryRepository = fakeLibraryRepository,
        preferencesFlow = preferencesFlow,
        saveFontScale = { scale ->
            preferencesFlow.update { it.copy(articleFontScale = scale) }
        },
    )

    @Test
    fun init_loadsArticleRelatedCommentsAndRecordsReadHistory() = runTest(testDispatcher) {
        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            val detail = (state.detailState as UiState.Success).data
            assertEquals("9001", detail.id)
            assertEquals(listOf("9002"), state.relatedArticles.map { it.id })

            val hotState = state.commentSection.hotComments as UiState.Success
            assertEquals(listOf("c1"), hotState.data.comments.map { it.id })

            assertEquals(listOf("9001"), fakeLibraryRepository.recordedHistoryIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun blockedPaidContent_doesNotRecordReadHistory() = runTest(testDispatcher) {
        fakeNewsRepository.articleDetailResult = Result.success(
            sampleArticle.copy(isBlockedPaidContent = true, blocks = emptyList()),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            val detail = (state.detailState as UiState.Success).data
            assertTrue(detail.isBlockedPaidContent)
            assertTrue(fakeLibraryRepository.recordedHistoryIds.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun toggleBookmark_updatesReactiveBookmarkFlag() = runTest(testDispatcher) {
        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            assertFalse(expectMostRecentItem().isBookmarked)

            vm.toggleBookmark()
            advanceUntilIdle()
            val afterSave = expectMostRecentItem()
            assertTrue(afterSave.isBookmarked)
            assertEquals("已加入我的收藏", afterSave.snackbarMessage)

            vm.toggleBookmark()
            advanceUntilIdle()
            assertFalse(expectMostRecentItem().isBookmarked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectCommentSort_lazyLoadsLatestCommentsAndPaginates() = runTest(testDispatcher) {
        val page2Url = "https://example.invalid/v2/article/9001/comment?page=2"
        fakeNewsRepository.latestCommentsPages[null] = Result.success(
            CommentPage(
                comments = listOf(hotComment.copy(id = "l1", content = "最新评论1")),
                nextPageUrl = page2Url,
            ),
        )
        fakeNewsRepository.latestCommentsPages[page2Url] = Result.success(
            CommentPage(
                comments = listOf(hotComment.copy(id = "l2", content = "最新评论2")),
                nextPageUrl = null,
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            assertEquals(0, fakeNewsRepository.latestCommentCalls)

            vm.selectCommentSort(CommentSortMode.LATEST)
            advanceUntilIdle()
            val firstLatest = (expectMostRecentItem().commentSection.activeCommentsState as UiState.Success).data
            assertEquals(listOf("l1"), firstLatest.comments.map { it.id })
            assertEquals(1, fakeNewsRepository.latestCommentCalls)

            vm.loadMoreComments()
            advanceUntilIdle()
            val mergedLatest = (expectMostRecentItem().commentSection.activeCommentsState as UiState.Success).data
            assertEquals(listOf("l1", "l2"), mergedLatest.comments.map { it.id })
            assertNull(mergedLatest.nextPageUrl)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openReplies_loadsRepliesAndSupportsPaginationAndDismiss() = runTest(testDispatcher) {
        val nextRepliesUrl = "https://example.invalid/v2/comment/c1?page=2"
        fakeNewsRepository.repliesPages["c1" to null] = Result.success(
            CommentRepliesPage(
                parentComment = hotComment,
                totalReplies = 2,
                replies = listOf(hotComment.copy(id = "r1", content = "确实太强了")),
                nextPageUrl = nextRepliesUrl,
            ),
        )
        fakeNewsRepository.repliesPages["c1" to nextRepliesUrl] = Result.success(
            CommentRepliesPage(
                parentComment = hotComment,
                totalReplies = 2,
                replies = listOf(hotComment.copy(id = "r2", content = "实至名归MVP")),
                nextPageUrl = null,
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            vm.openReplies(hotComment)
            advanceUntilIdle()

            val sheet = expectMostRecentItem().activeRepliesSheet
            assertNotNull(sheet)
            assertEquals(listOf("r1"), (sheet!!.repliesState as UiState.Success).data.replies.map { it.id })

            vm.loadMoreReplies()
            advanceUntilIdle()
            val updatedSheet = expectMostRecentItem().activeRepliesSheet!!
            assertEquals(
                listOf("r1", "r2"),
                (updatedSheet.repliesState as UiState.Success).data.replies.map { it.id },
            )

            vm.dismissReplies()
            advanceUntilIdle()
            assertNull(expectMostRecentItem().activeRepliesSheet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun commentTotal_prefersServerTotalOverLoadedSizeAndKeepsCachedHint() = runTest(testDispatcher) {
        val hotPage2Url = "https://example.invalid/v2/article/9001/comment?sort=hot&pn=2"
        fakeNewsRepository.cachedArticles = listOf(
            NewsArticle(id = "9001", title = sampleArticle.title, commentsCount = 5750),
        )
        fakeNewsRepository.hotCommentsPages[null] = Result.success(
            CommentPage(
                comments = listOf(hotComment, hotComment.copy(id = "h2")),
                nextPageUrl = hotPage2Url,
                totalCount = 5750,
            ),
        )
        fakeNewsRepository.hotCommentsPages[hotPage2Url] = Result.success(
            CommentPage(
                comments = listOf(hotComment.copy(id = "h3")),
                nextPageUrl = null,
                totalCount = null,
            ),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            val firstState = expectMostRecentItem()
            assertEquals(5750, firstState.commentSection.totalCommentCount)
            assertEquals(
                2,
                ((firstState.commentSection.hotComments as UiState.Success).data.comments.size),
            )

            vm.loadMoreComments()
            advanceUntilIdle()
            val afterMore = expectMostRecentItem()
            assertEquals(5750, afterMore.commentSection.totalCommentCount)
            assertEquals(3, ((afterMore.commentSection.hotComments as UiState.Success).data.comments.size))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun commentTotal_updatesFromServerWhenCachedHintWasHigherOrLower() = runTest(testDispatcher) {
        fakeNewsRepository.cachedArticles = listOf(
            NewsArticle(id = "9001", title = sampleArticle.title, commentsCount = 500),
        )
        fakeNewsRepository.hotCommentsPages[null] = Result.success(
            CommentPage(comments = listOf(hotComment), nextPageUrl = null, totalCount = 5321),
        )

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            assertEquals(5321, expectMostRecentItem().commentSection.totalCommentCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectReplySort_switchesSortReloadsAndRetryKeepsSort() = runTest(testDispatcher) {
        fun pageWith(replyId: String, total: Int) = Result.success(
            CommentRepliesPage(
                parentComment = hotComment,
                totalReplies = total,
                replies = listOf(hotComment.copy(id = replyId)),
                nextPageUrl = null,
            ),
        )
        fakeNewsRepository.repliesBySort[Triple("c1", null, "up")] = pageWith("r_up", 47)
        fakeNewsRepository.repliesBySort[Triple("c1", null, "hot")] = pageWith("r_hot", 47)
        fakeNewsRepository.repliesBySort[Triple("c1", null, "down")] = pageWith("r_down", 47)

        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            vm.openReplies(hotComment)
            advanceUntilIdle()
            val defaultSheet = expectMostRecentItem().activeRepliesSheet!!
            assertEquals(ReplySortMode.DEFAULT, defaultSheet.sortMode)
            assertEquals(listOf("r_up"), (defaultSheet.repliesState as UiState.Success).data.replies.map { it.id })

            vm.selectReplySort(ReplySortMode.HOTTEST)
            advanceUntilIdle()
            val hotSheet = expectMostRecentItem().activeRepliesSheet!!
            assertEquals(ReplySortMode.HOTTEST, hotSheet.sortMode)
            assertEquals(listOf("r_hot"), (hotSheet.repliesState as UiState.Success).data.replies.map { it.id })

            val callsBeforeRetry = fakeNewsRepository.replySortRequests.size
            vm.retryReplies()
            advanceUntilIdle()
            assertEquals(callsBeforeRetry + 1, fakeNewsRepository.replySortRequests.size)
            assertEquals("hot", fakeNewsRepository.replySortRequests.last())

            // Selecting the already-active sort is a no-op.
            vm.selectReplySort(ReplySortMode.HOTTEST)
            advanceUntilIdle()
            assertEquals(callsBeforeRetry + 1, fakeNewsRepository.replySortRequests.size)

            vm.selectReplySort(ReplySortMode.LATEST)
            advanceUntilIdle()
            val latestSheet = expectMostRecentItem().activeRepliesSheet!!
            assertEquals(ReplySortMode.LATEST, latestSheet.sortMode)
            assertEquals(listOf("r_down"), (latestSheet.repliesState as UiState.Success).data.replies.map { it.id })
            assertEquals("down", fakeNewsRepository.replySortRequests.last())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun updateFontScale_clampsWithinValidBounds() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.uiState.test {
            advanceUntilIdle()
            vm.updateFontScale(2.0f)
            advanceUntilIdle()
            assertEquals(UserPreferences.MAX_FONT_SCALE, expectMostRecentItem().fontScale, 0.001f)

            vm.updateFontScale(0.2f)
            advanceUntilIdle()
            assertEquals(UserPreferences.MIN_FONT_SCALE, expectMostRecentItem().fontScale, 0.001f)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeArticleNewsRepository(
        var articleDetailResult: Result<ArticleDetail>,
        var relatedResult: Result<List<NewsArticle>>,
        val hotCommentsPages: MutableMap<String?, Result<CommentPage>> = mutableMapOf(),
        val latestCommentsPages: MutableMap<String?, Result<CommentPage>> = mutableMapOf(),
        val repliesPages: MutableMap<Pair<String, String?>, Result<CommentRepliesPage>> = mutableMapOf(),
    ) : NewsRepository {
        var latestCommentCalls = 0

        override suspend fun getCleanNewsTabs(): Result<List<NewsTab>> = Result.success(emptyList())

        override suspend fun getNewsFeed(tab: NewsTab, pageUrl: String?): Result<NewsFeedPage> =
            Result.success(NewsFeedPage(tab.id, articles = emptyList()))

        override suspend fun getArticleDetail(articleId: String): Result<ArticleDetail> =
            articleDetailResult

        override suspend fun getRelatedArticles(articleId: String): Result<List<NewsArticle>> =
            relatedResult

        override suspend fun getArticleComments(
            articleId: String,
            hot: Boolean,
            nextPageUrl: String?,
        ): Result<CommentPage> {
            return if (hot) {
                hotCommentsPages[nextPageUrl] ?: Result.success(CommentPage(emptyList()))
            } else {
                latestCommentCalls++
                latestCommentsPages[nextPageUrl] ?: Result.success(CommentPage(emptyList()))
            }
        }

        val repliesBySort: MutableMap<Triple<String, String?, String>, Result<CommentRepliesPage>> = mutableMapOf()
        val replySortRequests = mutableListOf<String>()
        var cachedArticles: List<NewsArticle> = emptyList()

        override suspend fun getCommentReplies(
            commentId: String,
            nextPageUrl: String?,
            sort: String,
        ): Result<CommentRepliesPage> {
            replySortRequests += sort
            return repliesBySort[Triple(commentId, nextPageUrl, sort)]
                ?: repliesPages[commentId to nextPageUrl]
                ?: Result.failure(IllegalStateException("Missing fake"))
        }

        override fun getCachedRecentArticles(): List<NewsArticle> = cachedArticles
    }

    private class FakeArticleLibraryRepository : UserLibraryRepository {
        private val bookmarkedIds = MutableStateFlow<Set<String>>(emptySet())
        private val muted = MutableStateFlow<List<MutedKeywordEntity>>(emptyList())
        val recordedHistoryIds = mutableListOf<String>()

        override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())

        override fun observeIsBookmarked(articleId: String): Flow<Boolean> =
            bookmarkedIds.map { articleId in it }

        override suspend fun toggleBookmark(article: ArticleDetail): Boolean {
            val added = article.id !in bookmarkedIds.value
            bookmarkedIds.update { current ->
                if (added) current + article.id else current - article.id
            }
            return added
        }

        override suspend fun toggleBookmark(article: NewsArticle): Boolean = false

        override suspend fun removeBookmark(articleId: String) {
            bookmarkedIds.update { it - articleId }
        }

        override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())

        override suspend fun recordReadHistory(
            articleId: String,
            title: String,
            coverUrl: String?,
            source: String,
        ) {
            recordedHistoryIds += articleId
        }

        override suspend fun clearReadHistory() {
            recordedHistoryIds.clear()
        }

        override fun observeFavorites(): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())

        override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())

        override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> = MutableStateFlow(false)

        override suspend fun toggleFavorite(
            type: String,
            entityId: String,
            name: String,
            logoUrl: String?,
        ): Boolean = false

        override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = muted

        override suspend fun addMutedKeyword(keyword: String) {
            muted.update { it + MutedKeywordEntity(keyword, 1L) }
        }

        override suspend fun removeMutedKeyword(keyword: String) {
            muted.update { it.filterNot { item -> item.keyword == keyword } }
        }

        override suspend fun computeCacheSizeBytes(): Long = 0L

        override suspend fun clearCaches() = Unit
    }
}

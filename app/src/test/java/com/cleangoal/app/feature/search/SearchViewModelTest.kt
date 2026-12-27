package com.cleangoal.app.feature.search

import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeSearchRepository: FakeSearchRepository
    private lateinit var fakeLibraryRepository: FakeSearchLibraryRepository
    private lateinit var preferencesFlow: MutableStateFlow<UserPreferences>
    private lateinit var recentStore: InMemoryRecentSearchStore

    private val sampleResult = SearchResult(
        query = "阿森纳",
        teams = listOf(SearchTeamItem(teamId = "50000518", name = "阿森纳", country = "英格兰")),
        players = listOf(SearchPlayerItem(playerId = "50123456", name = "萨卡", teamName = "阿森纳", position = "前锋")),
        matches = listOf(
            MatchSummary(
                matchId = "54483791",
                competitionId = "4",
                competitionName = "英超",
                homeTeamId = "50000518",
                homeTeamName = "阿森纳",
                awayTeamId = "50000520",
                awayTeamName = "切尔西",
                status = MatchStatus.PLAYED,
                homeScore = 2,
                awayScore = 1,
                startTimeEpochMillis = 1_798_320_000_000L,
            ),
        ),
        articles = listOf(
            NewsArticle(id = "a1", title = "阿森纳联赛主场连胜"),
            NewsArticle(id = "a2", title = "阿森纳夏窗花边传闻"),
        ),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSearchRepository = FakeSearchRepository(
            resultsByQuery = mutableMapOf("阿森纳" to Result.success(sampleResult)),
        )
        fakeLibraryRepository = FakeSearchLibraryRepository()
        preferencesFlow = MutableStateFlow(UserPreferences(showMatchScores = true))
        recentStore = InMemoryRecentSearchStore(initial = listOf("皇马"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SearchViewModel = SearchViewModel(
        searchRepository = fakeSearchRepository,
        userLibraryRepository = fakeLibraryRepository,
        preferencesFlow = preferencesFlow,
        recentSearchStore = recentStore,
        debounceMillis = 300L,
    )

    @Test
    fun onQueryChange_debouncesRapidInputAndSearchesOnlyFinalQuery() = runTest(testDispatcher) {
        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            vm.onQueryChange("阿")
            advanceTimeBy(100L)
            vm.onQueryChange("阿森")
            advanceTimeBy(100L)
            vm.onQueryChange("阿森纳")
            advanceTimeBy(250L)

            // Still inside debounce window -> no repository call yet
            assertTrue(fakeSearchRepository.searchedQueries.isEmpty())

            advanceTimeBy(100L)
            advanceUntilIdle()

            assertEquals(listOf("阿森纳"), fakeSearchRepository.searchedQueries)
            val state = expectMostRecentItem()
            val result = (state.resultState as UiState.Success).data
            assertEquals(1, result.teams.size)
            assertEquals(1, result.players.size)
            assertEquals(1, result.matches.size)
            assertEquals(2, result.articles.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun submitSearch_updatesRecentHistoryAndSupportsRemoveAndClear() = runTest(testDispatcher) {
        val vm = createViewModel()

        vm.uiState.test {
            advanceUntilIdle()
            assertEquals(listOf("皇马"), expectMostRecentItem().recentSearches)

            vm.submitSearch("阿森纳")
            advanceUntilIdle()
            assertEquals(listOf("阿森纳", "皇马"), expectMostRecentItem().recentSearches)
            assertEquals(listOf("阿森纳", "皇马"), recentStore.load())

            vm.removeRecentSearch("皇马")
            advanceUntilIdle()
            assertEquals(listOf("阿森纳"), expectMostRecentItem().recentSearches)

            vm.clearRecentSearches()
            advanceUntilIdle()
            assertTrue(expectMostRecentItem().recentSearches.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun mutedKeywords_reactivelyFilterArticlesInSearchResults() = runTest(testDispatcher) {
        val vm = createViewModel()

        vm.uiState.test {
            vm.submitSearch("阿森纳")
            advanceUntilIdle()
            val initial = (expectMostRecentItem().resultState as UiState.Success).data
            assertEquals(listOf("a1", "a2"), initial.articles.map { it.id })

            fakeLibraryRepository.addMutedKeyword("花边")
            advanceUntilIdle()
            val filtered = (expectMostRecentItem().resultState as UiState.Success).data
            assertEquals(listOf("a1"), filtered.articles.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clearQuery_resetsToIdleStateAndReflectsSpoilerFreePreference() = runTest(testDispatcher) {
        preferencesFlow.value = UserPreferences(showMatchScores = false)
        val vm = createViewModel()

        vm.uiState.test {
            vm.submitSearch("阿森纳")
            advanceUntilIdle()
            val loaded = expectMostRecentItem()
            assertTrue(loaded.hideMatchScores)
            assertTrue(loaded.resultState is UiState.Success)

            vm.clearQuery()
            advanceUntilIdle()
            val cleared = expectMostRecentItem()
            assertEquals("", cleared.query)
            assertNull(cleared.resultState)
            assertEquals(SearchCategoryTab.ALL, cleared.selectedTab)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun searchError_exposesErrorAndRetryRecovers() = runTest(testDispatcher) {
        fakeSearchRepository.resultsByQuery["阿森纳"] = Result.failure(RuntimeException("服务暂不可用"))
        val vm = createViewModel()

        vm.uiState.test {
            vm.submitSearch("阿森纳")
            advanceUntilIdle()
            assertTrue(expectMostRecentItem().resultState is UiState.Error)

            fakeSearchRepository.resultsByQuery["阿森纳"] = Result.success(sampleResult)
            vm.retrySearch()
            advanceUntilIdle()
            assertTrue(expectMostRecentItem().resultState is UiState.Success)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeSearchRepository(
        val resultsByQuery: MutableMap<String, Result<SearchResult>> = mutableMapOf(),
    ) : SearchRepository {
        val searchedQueries = mutableListOf<String>()

        override suspend fun searchAll(query: String): Result<SearchResult> {
            searchedQueries += query
            return resultsByQuery[query] ?: Result.success(SearchResult(query = query))
        }

        override suspend fun searchTeams(query: String, page: Int): Result<List<SearchTeamItem>> =
            Result.success(emptyList())

        override suspend fun searchPlayers(query: String, page: Int): Result<List<SearchPlayerItem>> =
            Result.success(emptyList())
    }

    private class FakeSearchLibraryRepository : UserLibraryRepository {
        private val muted = MutableStateFlow<List<MutedKeywordEntity>>(emptyList())

        override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())
        override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
        override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
        override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
        override suspend fun removeBookmark(articleId: String) = Unit
        override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun recordReadHistory(articleId: String, title: String, coverUrl: String?, source: String) = Unit
        override suspend fun clearReadHistory() = Unit
        override fun observeFavorites(): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
        override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
        override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> = MutableStateFlow(false)
        override suspend fun toggleFavorite(type: String, entityId: String, name: String, logoUrl: String?): Boolean = false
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

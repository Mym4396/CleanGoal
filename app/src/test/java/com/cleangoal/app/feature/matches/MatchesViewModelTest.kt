package com.cleangoal.app.feature.matches

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.MatchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class MatchesViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createPrefsRepo(scope: kotlinx.coroutines.CoroutineScope): UserPreferencesRepository {
        val file = tempFolder.newFile("matches_vm_${System.nanoTime()}.preferences_pb")
        return UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }

    @Test
    fun initialLoad_defaultsToSoccerTab_andAppendsFollowingTab() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val library = FakeMatchesUserLibraryRepository()
        val matchRepo = FakeMatchRepository()

        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = library,
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        vm.uiState.test {
            runCurrent()
            val state = expectMostRecentItem()
            assertEquals("soccer", state.selectedTabId)
            assertTrue(state.tabs.any { it.isLocalFollowing && it.label == "关注" })
            assertTrue(state.matchesState is UiState.Success)
            val groups = (state.matchesState as UiState.Success).data
            assertEquals(2, groups.sumOf { it.matches.size })
            assertEquals("2026-12-25 00:00:00", state.prevStartParam)
            assertEquals("2026-12-27 00:00:00", state.nextStartParam)
            cancelAndIgnoreRemainingEvents()
        }
        vm.onLifecycleResumed(false)
    }

    @Test
    fun spoilerFreeToggle_persistsPreference_andAllowsPerMatchReveal() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val vm = MatchesViewModel(
            matchRepository = FakeMatchRepository(),
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        assertTrue(vm.uiState.value.showMatchScores)

        vm.toggleSpoilerFree()
        runCurrent()
        assertFalse(vm.uiState.value.showMatchScores)

        vm.revealMatchScoreLocally("50001")
        runCurrent()
        assertTrue("50001" in vm.uiState.value.revealedMatchIds)

        vm.toggleSpoilerFree()
        runCurrent()
        assertTrue(vm.uiState.value.showMatchScores)
        assertTrue(vm.uiState.value.revealedMatchIds.isEmpty())
        vm.onLifecycleResumed(false)
    }

    @Test
    fun followingTab_filtersByPrimaryAndFollowedTeams() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        prefs.setPrimaryTeam(teamId = "50000513", teamName = "阿森纳")
        val library = FakeMatchesUserLibraryRepository()
        val matchRepo = FakeMatchRepository()

        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = library,
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        vm.selectTab(MatchesUiState.LOCAL_FOLLOWING_TAB_ID)
        runCurrent()

        val state = vm.uiState.value
        assertEquals(MatchesUiState.LOCAL_FOLLOWING_TAB_ID, state.selectedTabId)
        assertTrue(state.matchesState is UiState.Success)
        val filteredMatches = (state.matchesState as UiState.Success).data.flatMap { it.matches }
        assertEquals(1, filteredMatches.size)
        assertEquals("50001", filteredMatches.first().matchId)
        vm.onLifecycleResumed(false)
    }

    @Test
    fun dateNavigation_usesPrevNextParamsAndJumpToToday() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val matchRepo = FakeMatchRepository()
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        assertTrue(vm.uiState.value.isTodayView)

        vm.loadPreviousDate()
        runCurrent()
        assertEquals("2026-12-25 00:00:00", matchRepo.lastStartParam)
        assertFalse(vm.uiState.value.isTodayView)

        vm.loadNextDate()
        runCurrent()
        assertEquals("2026-12-27 00:00:00", matchRepo.lastStartParam)

        vm.jumpToToday()
        runCurrent()
        assertEquals(null, matchRepo.lastStartParam)
        assertTrue(vm.uiState.value.isTodayView)
        vm.onLifecycleResumed(false)
    }

    @Test
    fun livePolling_mergesLiveScoreAndRedCards_whenResumed() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(15)
        val matchRepo = FakeMatchRepository().apply {
            liveScoreUpdates = listOf(
                sampleLiveMatch.copy(
                    homeScore = 2,
                    awayScore = 1,
                    awayRedCards = 1,
                    minuteDisplay = "78'",
                ),
            )
        }
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        advanceTimeBy(15_001L)
        runCurrent()

        val updated = (vm.uiState.value.matchesState as UiState.Success)
            .data.flatMap { it.matches }
            .first { it.matchId == "50001" }
        assertEquals(2, updated.homeScore)
        assertEquals(1, updated.awayRedCards)
        assertEquals("78'", updated.minuteDisplay)

        // Stop polling before test exits
        vm.onLifecycleResumed(false)
    }

    @Test
    fun ensureTabLoaded_cachesPerTabStateForInstantSwiping() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val matchRepo = FakeMatchRepository()
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        assertEquals("soccer", vm.uiState.value.selectedTabId)
        assertTrue(vm.uiState.value.tabStates["soccer"]?.matchesState is UiState.Success)

        // Preload EPL tab without changing selectedTabId
        vm.ensureTabLoaded("league_4")
        runCurrent()
        assertEquals("soccer", vm.uiState.value.selectedTabId)
        assertTrue(vm.uiState.value.tabStates["league_4"]?.matchesState is UiState.Success)
        val callCountAfterPreload = matchRepo.getMatchesCallCount

        // Switching to preloaded tab serves cached data immediately
        vm.selectTab("league_4")
        assertEquals("league_4", vm.uiState.value.selectedTabId)
        assertTrue(vm.uiState.value.matchesState is UiState.Success)
        assertEquals(callCountAfterPreload, matchRepo.getMatchesCallCount)

        // Switching back to soccer keeps its cached state too
        vm.selectTab("soccer")
        assertTrue(vm.uiState.value.matchesState is UiState.Success)
        assertEquals(callCountAfterPreload, matchRepo.getMatchesCallCount)
        vm.onLifecycleResumed(false)
    }

    @Test
    fun loadEarlierMatches_prependsAndDeduplicatesWithoutDroppingToday() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val matchRepo = FakeMatchRepository().apply {
            pageByStartParam["2026-12-25 00:00:00"] = MatchPage(
                matches = listOf(sampleEarlierMatch, sampleLiveMatch), // Includes overlap to verify dedup
                prevStartParam = "2026-12-24 00:00:00",
                nextStartParam = "2026-12-26 00:00:00",
            )
        }
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        vm.loadEarlierMatches("soccer")
        runCurrent()

        val page = vm.uiState.value.tabStates["soccer"]!!
        assertTrue(page.hasLoadedEarlier)
        assertFalse(page.isLoadingEarlier)
        assertEquals("2026-12-24 00:00:00", page.prevStartParam)
        assertEquals("2026-12-27 00:00:00", page.nextStartParam) // Preserved!

        val groups = (vm.uiState.value.matchesState as UiState.Success).data
        assertTrue(groups.none { it.isLiveGroup }) // Strict chronological order once earlier history loads
        val allIds = groups.flatMap { it.matches }.map { it.matchId }
        assertEquals(listOf("50000", "50001", "50002"), allIds)
        vm.onLifecycleResumed(false)
    }

    @Test
    fun loadLaterMatches_appendsAndDeduplicatesSeamlessly() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val matchRepo = FakeMatchRepository().apply {
            pageByStartParam["2026-12-27 00:00:00"] = MatchPage(
                matches = listOf(sampleOtherMatch, sampleLaterMatch), // Includes overlap to verify dedup
                prevStartParam = "2026-12-26 00:00:00",
                nextStartParam = "2026-12-28 00:00:00",
            )
        }
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        vm.loadLaterMatches("soccer")
        runCurrent()

        val page = vm.uiState.value.tabStates["soccer"]!!
        assertFalse(page.isLoadingLater)
        assertEquals("2026-12-25 00:00:00", page.prevStartParam) // Preserved!
        assertEquals("2026-12-28 00:00:00", page.nextStartParam)

        val allIds = (vm.uiState.value.matchesState as UiState.Success).data
            .flatMap { it.matches }
            .map { it.matchId }
        assertEquals(listOf("50001", "50002", "50003"), allIds)
        vm.onLifecycleResumed(false)
    }

    @Test
    fun loadEarlierMatches_clearsPrevCursorWhenNoNewMatchesReturned() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val matchRepo = FakeMatchRepository().apply {
            pageByStartParam["2026-12-25 00:00:00"] = MatchPage(
                matches = emptyList(),
                prevStartParam = "2026-12-24 00:00:00",
                nextStartParam = "",
            )
        }
        val vm = MatchesViewModel(
            matchRepository = matchRepo,
            userLibraryRepository = FakeMatchesUserLibraryRepository(),
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
            zoneId = ZoneOffset.UTC,
        )

        runCurrent()
        vm.loadEarlierMatches("soccer")
        runCurrent()

        val page = vm.uiState.value.tabStates["soccer"]!!
        assertFalse(page.isLoadingEarlier)
        assertEquals(null, page.prevStartParam)
        assertEquals("2026-12-27 00:00:00", page.nextStartParam)
        vm.onLifecycleResumed(false)
    }

    companion object {
        private val sampleEarlierMatch = MatchSummary(
            matchId = "50000",
            competitionId = "4",
            competitionName = "英超",
            roundLabel = "第17轮",
            homeTeamId = "50000518",
            homeTeamName = "阿斯顿维拉",
            awayTeamId = "50000519",
            awayTeamName = "纽卡斯尔联",
            status = MatchStatus.PLAYED,
            homeScore = 2,
            awayScore = 0,
            startTimeEpochMillis = Instant.parse("2026-12-25T19:00:00Z").toEpochMilli(),
        )

        private val sampleLaterMatch = MatchSummary(
            matchId = "50003",
            competitionId = "3",
            competitionName = "西甲",
            roundLabel = "第19轮",
            homeTeamId = "50000521",
            homeTeamName = "马德里竞技",
            awayTeamId = "50000522",
            awayTeamName = "塞维利亚",
            status = MatchStatus.FIXTURE,
            startTimeEpochMillis = Instant.parse("2026-12-27T20:00:00Z").toEpochMilli(),
        )
        private val sampleLiveMatch = MatchSummary(
            matchId = "50001",
            competitionId = "4",
            competitionName = "英超",
            roundLabel = "第18轮",
            homeTeamId = "50000513",
            homeTeamName = "阿森纳",
            awayTeamId = "50000516",
            awayTeamName = "利物浦",
            status = MatchStatus.PLAYING,
            homeScore = 1,
            awayScore = 1,
            minuteDisplay = "63'",
            startTimeEpochMillis = Instant.parse("2026-12-26T15:00:00Z").toEpochMilli(),
        )

        private val sampleOtherMatch = MatchSummary(
            matchId = "50002",
            competitionId = "3",
            competitionName = "西甲",
            roundLabel = "第18轮",
            homeTeamId = "50000515",
            homeTeamName = "皇家马德里",
            awayTeamId = "50000520",
            awayTeamName = "巴塞罗那",
            status = MatchStatus.FIXTURE,
            startTimeEpochMillis = Instant.parse("2026-12-26T20:00:00Z").toEpochMilli(),
        )
    }

    private class FakeMatchRepository : MatchRepository {
        var lastStartParam: String? = null
        var getMatchesCallCount: Int = 0
        var liveScoreUpdates: List<MatchSummary> = emptyList()
        val pageByStartParam: MutableMap<String, MatchPage> = mutableMapOf()

        override suspend fun getCleanMatchTabs(): Result<List<MatchTab>> = Result.success(
            listOf(
                MatchTab(id = "important", label = "重要", apiPath = "data/tab/new/important?init=1"),
                MatchTab(id = "soccer", label = "足球", apiPath = "data/tab/new/soccer?init=1"),
                MatchTab(id = "league_4", label = "英超", leagueId = "4"),
            ),
        )

        override suspend fun getMatches(tab: MatchTab, startParam: String?): Result<MatchPage> {
            getMatchesCallCount += 1
            lastStartParam = startParam
            pageByStartParam[startParam]?.let { return Result.success(it) }
            return Result.success(
                MatchPage(
                    matches = listOf(sampleLiveMatch, sampleOtherMatch),
                    prevStartParam = "2026-12-25 00:00:00",
                    nextStartParam = "2026-12-27 00:00:00",
                ),
            )
        }

        override suspend fun getLiveSoccerScores(): Result<List<MatchSummary>> =
            Result.success(liveScoreUpdates)

        override suspend fun getMatchSituation(matchId: String): Result<MatchSituation> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getMatchLineups(matchId: String): Result<MatchLineups> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getMatchAnalysis(matchId: String): Result<MatchAnalysis> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getMatchHighlights(matchId: String): Result<MatchHighlights> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getMatchRelatedNews(
            homeTeamId: String,
            awayTeamId: String,
        ): Result<List<NewsArticle>> = Result.success(emptyList())
    }
}

internal class FakeMatchesUserLibraryRepository : UserLibraryRepository {
    val favoritesFlow = MutableStateFlow<List<FavoriteEntity>>(emptyList())
    val mutedKeywordsFlow = MutableStateFlow<List<MutedKeywordEntity>>(emptyList())

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())
    override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
    override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
    override suspend fun removeBookmark(articleId: String) = Unit
    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun recordReadHistory(articleId: String, title: String, coverUrl: String?, source: String) = Unit
    override suspend fun clearReadHistory() = Unit

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favoritesFlow
    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
        favoritesFlow.map { list -> list.filter { it.entityType.equals(type, ignoreCase = true) } }

    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> =
        favoritesFlow.map { list ->
            list.any { it.entityType.equals(type, ignoreCase = true) && it.entityId == entityId }
        }

    override suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean {
        val key = FavoriteEntity.buildKey(type, entityId)
        val exists = favoritesFlow.value.any { it.entityKey == key }
        return if (exists) {
            favoritesFlow.value = favoritesFlow.value.filterNot { it.entityKey == key }
            false
        } else {
            favoritesFlow.value = favoritesFlow.value + FavoriteEntity(
                entityKey = key,
                entityType = type.uppercase(),
                entityId = entityId,
                name = name,
                logoUrl = logoUrl,
                addedAt = System.currentTimeMillis(),
            )
            true
        }
    }

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = mutedKeywordsFlow
    override suspend fun addMutedKeyword(keyword: String) {
        mutedKeywordsFlow.value = mutedKeywordsFlow.value + MutedKeywordEntity(keyword, System.currentTimeMillis())
    }

    override suspend fun removeMutedKeyword(keyword: String) {
        mutedKeywordsFlow.value = mutedKeywordsFlow.value.filterNot { it.keyword == keyword }
    }

    override suspend fun computeCacheSizeBytes(): Long = 0L
    override suspend fun clearCaches() = Unit
}

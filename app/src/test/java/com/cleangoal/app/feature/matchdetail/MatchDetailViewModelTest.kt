package com.cleangoal.app.feature.matchdetail

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.H2HSummary
import com.cleangoal.app.domain.model.LineupPlayer
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchEvent
import com.cleangoal.app.domain.model.MatchEventType
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchStatRow
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.MatchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MatchDetailViewModelTest {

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
        val file = tempFolder.newFile("match_detail_${System.nanoTime()}.preferences_pb")
        return UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }

    @Test
    fun loadAll_populatesSituationLineupsAnalysisHighlightsAndRelatedNews() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(0)
        val repo = FakeDetailMatchRepository()

        val vm = MatchDetailViewModel(
            matchId = "54483791",
            matchRepository = repo,
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
        )

        vm.uiState.test {
            runCurrent()
            val state = expectMostRecentItem()
            assertTrue(state.situationState is UiState.Success)
            assertTrue(state.lineupsState is UiState.Success)
            assertTrue(state.analysisState is UiState.Success)
            assertTrue(state.highlightsState is UiState.Success)
            assertTrue(state.relatedNewsState is UiState.Success)
            assertEquals("50000518" to "50000534", repo.relatedNewsTeamPair)
            assertEquals(1, (state.relatedNewsState as UiState.Success).data.size)
            cancelAndIgnoreRemainingEvents()
        }
        vm.onLifecycleResumed(false)
    }

    @Test
    fun livePolling_updatesScoreWhilePlaying_andStopsWhenPlayed() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        prefs.setLiveAutoRefreshSeconds(15)
        val repo = FakeDetailMatchRepository(initialStatus = MatchStatus.PLAYING)

        val vm = MatchDetailViewModel(
            matchId = "54483791",
            matchRepository = repo,
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher,
        )

        runCurrent()
        assertEquals(1, repo.situationCalls)

        // Update score on next poll and finish match
        repo.nextHomeScore = 3
        repo.nextStatus = MatchStatus.PLAYED
        advanceTimeBy(15_001L)
        runCurrent()

        val updatedHeader = vm.uiState.value.situation?.header
        assertEquals(3, updatedHeader?.homeScore)
        assertEquals(MatchStatus.PLAYED, updatedHeader?.status)
        assertEquals(2, repo.situationCalls)

        // Ensure polling stops once status is PLAYED
        advanceTimeBy(45_000L)
        runCurrent()
        assertEquals(2, repo.situationCalls)
        vm.onLifecycleResumed(false)
    }

    private class FakeDetailMatchRepository(
        initialStatus: MatchStatus = MatchStatus.PLAYED,
    ) : MatchRepository {
        var situationCalls = 0
        var nextStatus: MatchStatus = initialStatus
        var nextHomeScore: Int = 2
        var relatedNewsTeamPair: Pair<String, String>? = null

        override suspend fun getCleanMatchTabs(): Result<List<MatchTab>> = Result.success(emptyList())
        override suspend fun getMatches(tab: MatchTab, startParam: String?): Result<MatchPage> =
            Result.success(MatchPage(emptyList()))

        override suspend fun getLiveSoccerScores(): Result<List<MatchSummary>> = Result.success(emptyList())

        override suspend fun getMatchSituation(matchId: String): Result<MatchSituation> {
            situationCalls++
            return Result.success(
                MatchSituation(
                    header = MatchDetailHeader(
                        matchId = matchId,
                        competitionId = "4",
                        competitionName = "英超",
                        roundLabel = "第17轮",
                        status = nextStatus,
                        minuteDisplay = if (nextStatus == MatchStatus.PLAYING) "70'" else "FT",
                        startTimeEpochMillis = 1798288200000L,
                        homeTeamId = "50000518",
                        homeTeamName = "阿斯顿维拉",
                        homeScore = nextHomeScore,
                        awayTeamId = "50000534",
                        awayTeamName = "利兹联",
                        awayScore = 0,
                        venueName = "维拉公园球场",
                    ),
                    events = listOf(
                        MatchEvent("23", true, MatchEventType.GOAL, "50164895", "麦金"),
                    ),
                    stats = listOf(
                        MatchStatRow("控球率", "58%", "42%", 0.58f, 0.42f),
                    ),
                ),
            )
        }

        override suspend fun getMatchLineups(matchId: String): Result<MatchLineups> = Result.success(
            MatchLineups(
                venueName = "维拉公园球场",
                homeStarters = listOf(
                    LineupPlayer("50164895", "麦金", "7", isCaptain = true, positionX = "AM", positionY = "C"),
                ),
                awayStarters = listOf(
                    LineupPlayer("50208585", "勒温", "9", isCaptain = true, positionX = "A", positionY = "C"),
                ),
                homeSubs = emptyList(),
                awaySubs = emptyList(),
            ),
        )

        override suspend fun getMatchAnalysis(matchId: String): Result<MatchAnalysis> = Result.success(
            MatchAnalysis(h2hSummary = H2HSummary(homeWins = 4, draws = 2, awayWins = 1)),
        )

        override suspend fun getMatchHighlights(matchId: String): Result<MatchHighlights> = Result.success(
            MatchHighlights(videoUrl = "https://cdn.example.com/highlight.mp4", summaryText = "维拉主场完胜"),
        )

        override suspend fun getMatchRelatedNews(
            homeTeamId: String,
            awayTeamId: String,
        ): Result<List<NewsArticle>> {
            relatedNewsTeamPair = homeTeamId to awayTeamId
            return Result.success(
                listOf(NewsArticle(id = "6785313", title = "赛后战报：维拉2-0利兹联")),
            )
        }
    }
}

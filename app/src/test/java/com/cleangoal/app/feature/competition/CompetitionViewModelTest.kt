package com.cleangoal.app.feature.competition

import app.cash.turbine.test
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.ScheduleRound
import com.cleangoal.app.domain.model.SeasonItem
import com.cleangoal.app.domain.model.StandingGroup
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.model.StandingZoneType
import com.cleangoal.app.domain.repository.CompetitionRepository
import com.cleangoal.app.feature.matches.FakeMatchesUserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CompetitionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun dataHub_loadsStandingsRankingsSchedule_andSwitchesRoundsAndSeasons() = runTest(testDispatcher) {
        val repo = FakeCompetitionRepository()
        val library = FakeMatchesUserLibraryRepository()

        val vm = CompetitionViewModel(
            initialCompetitionId = null,
            initialCompetitionName = null,
            competitionRepository = repo,
            userLibraryRepository = library,
        )

        vm.uiState.test {
            advanceUntilIdle()
            val loaded = expectMostRecentItem()
            assertEquals("4", loaded.selectedCompetitionId)
            assertEquals("27502", loaded.selectedSeasonId)
            assertTrue(loaded.standingsState is UiState.Success)
            assertTrue(loaded.goalsRankingState is UiState.Success)
            assertTrue(loaded.assistsRankingState is UiState.Success)
            assertTrue(loaded.scheduleState is UiState.Success)

            // Switch round in schedule
            vm.selectScheduleRound(1)
            advanceUntilIdle()
            val afterRound = expectMostRecentItem()
            assertEquals("18", repo.lastRequestedGameweek)
            assertEquals(1, (afterRound.scheduleState as UiState.Success).data.selectedRoundIndex)

            // Switch season
            vm.selectSeason("24001")
            advanceUntilIdle()
            val afterSeason = expectMostRecentItem()
            assertEquals("24001", afterSeason.selectedSeasonId)
            assertEquals("24001", repo.lastStandingsSeasonId)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun toggleFavorite_updatesStateAndPinsLeagueInDataHub() = runTest(testDispatcher) {
        val repo = FakeCompetitionRepository()
        val library = FakeMatchesUserLibraryRepository()

        val vm = CompetitionViewModel(
            initialCompetitionId = null,
            initialCompetitionName = null,
            competitionRepository = repo,
            userLibraryRepository = library,
        )

        advanceUntilIdle()
        vm.selectCompetition("3")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCurrentFavorite)

        vm.toggleFavoriteCurrentCompetition()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isCurrentFavorite)
        // Favorited league ("3" 西甲) should now be pinned first
        assertEquals("3", vm.uiState.value.competitions.first().competitionId)
        assertTrue(
            library.favoritesFlow.value.any {
                it.entityType == FavoriteEntity.TYPE_COMPETITION && it.entityId == "3"
            },
        )
    }

    @Test
    fun ensureCompetitionLoaded_cachesPagesForInstantChainedSwitching() = runTest(testDispatcher) {
        val repo = FakeCompetitionRepository()
        val library = FakeMatchesUserLibraryRepository()

        val vm = CompetitionViewModel(
            initialCompetitionId = null,
            initialCompetitionName = null,
            competitionRepository = repo,
            userLibraryRepository = library,
        )

        advanceUntilIdle()
        assertEquals("4", vm.uiState.value.selectedCompetitionId)
        assertTrue(vm.uiState.value.competitionPages["4"]?.standingsState is UiState.Success)

        // Preload second league while still viewing first league
        vm.ensureCompetitionLoaded("3")
        advanceUntilIdle()
        assertEquals("4", vm.uiState.value.selectedCompetitionId)
        assertTrue(vm.uiState.value.competitionPages["3"]?.standingsState is UiState.Success)
        val initialCalls = repo.standingsCallCount

        // Switching to preloaded league serves cached data immediately without re-fetching
        vm.selectCompetition("3")
        assertEquals("3", vm.uiState.value.selectedCompetitionId)
        assertEquals("27503", vm.uiState.value.selectedSeasonId)
        assertTrue(vm.uiState.value.standingsState is UiState.Success)
        assertEquals(initialCalls, repo.standingsCallCount)

        // Switching back preserves league 4 data as well
        vm.selectCompetition("4")
        assertEquals("27502", vm.uiState.value.selectedSeasonId)
        assertTrue(vm.uiState.value.standingsState is UiState.Success)
        assertEquals(initialCalls, repo.standingsCallCount)
    }

    private class FakeCompetitionRepository : CompetitionRepository {
        var lastStandingsSeasonId: String? = null
        var lastRequestedGameweek: String? = null
        var standingsCallCount: Int = 0

        override suspend fun getCleanCompetitions(): Result<List<CompetitionMenuItem>> = Result.success(
            listOf(
                CompetitionMenuItem(competitionId = "4", name = "英超", currentSeasonId = "27502"),
                CompetitionMenuItem(competitionId = "3", name = "西甲", currentSeasonId = "27503"),
            ),
        )

        override suspend fun getSeasons(competitionId: String): Result<List<SeasonItem>> = Result.success(
            listOf(
                SeasonItem(seasonId = if (competitionId == "4") "27502" else "27503", seasonName = "26/27"),
                SeasonItem(seasonId = "24001", seasonName = "25/26"),
            ),
        )

        override suspend fun getStandings(
            competitionId: String,
            seasonId: String,
        ): Result<CompetitionStandings> {
            standingsCallCount += 1
            lastStandingsSeasonId = seasonId
            return Result.success(
                CompetitionStandings(
                    competitionId = competitionId,
                    seasonId = seasonId,
                    groups = listOf(
                        StandingGroup(
                            groupName = "联赛",
                            rows = listOf(
                                StandingRow(
                                    rank = 1,
                                    teamId = "50000513",
                                    teamName = "阿森纳",
                                    played = 16,
                                    won = 11,
                                    drawn = 4,
                                    lost = 1,
                                    goalsFor = 28,
                                    goalsAgainst = 14,
                                    points = 37,
                                    zoneType = StandingZoneType.UCL,
                                ),
                            ),
                            zones = emptyList(),
                        ),
                    ),
                ),
            )
        }

        override suspend fun getPlayerRankings(
            seasonId: String,
            type: String,
        ): Result<List<PlayerRankingRow>> = Result.success(
            listOf(
                PlayerRankingRow(
                    rank = 1,
                    playerId = "50000116",
                    playerName = if (type == "goals") "哈兰德" else "萨卡",
                    teamId = "50000513",
                    teamName = "阿森纳",
                    valueDisplay = if (type == "goals") "16(2)" else "9",
                ),
            ),
        )

        override suspend fun getSchedule(
            seasonId: String,
            roundId: String?,
            gameweek: String?,
        ): Result<CompetitionSchedule> {
            lastRequestedGameweek = gameweek
            val rounds = listOf(
                ScheduleRound("第17轮", "527785", "17"),
                ScheduleRound("第18轮", "527786", "18"),
            )
            return Result.success(
                CompetitionSchedule(
                    rounds = rounds,
                    selectedRoundIndex = if (gameweek == "18") 1 else 0,
                    matches = listOf(
                        MatchSummary(
                            matchId = "54483791",
                            competitionId = "4",
                            competitionName = "英超",
                            roundLabel = if (gameweek == "18") "第18轮" else "第17轮",
                            homeTeamId = "50000518",
                            homeTeamName = "阿斯顿维拉",
                            awayTeamId = "50000534",
                            awayTeamName = "利兹联",
                            status = MatchStatus.PLAYED,
                            homeScore = 2,
                            awayScore = 0,
                            startTimeEpochMillis = 1798288200000L,
                        ),
                    ),
                ),
            )
        }
    }
}

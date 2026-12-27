package com.cleangoal.app.feature.entity

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.TeamLeaderItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamSquadMember
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.model.TeamTrophy
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.feature.matches.FakeMatchesUserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class EntityViewModelsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createPrefsRepo(scope: kotlinx.coroutines.CoroutineScope): UserPreferencesRepository {
        val file = tempFolder.newFile("entity_vm_${System.nanoTime()}.preferences_pb")
        return UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }

    @Test
    fun teamDetailViewModel_setsPrimaryTeam_andFiltersNewsByMutedKeywords() = runTest(testDispatcher) {
        val prefs = createPrefsRepo(backgroundScope)
        val library = FakeMatchesUserLibraryRepository()
        val entityRepo = FakeEntityRepository()

        val vm = TeamDetailViewModel(
            teamId = "50000513",
            entityRepository = entityRepo,
            userLibraryRepository = library,
            preferencesRepository = prefs,
        )

        vm.uiState.test {
            var loaded = awaitItem()
            while (
                loaded.profileState !is UiState.Success ||
                loaded.statsState !is UiState.Success ||
                loaded.scheduleState !is UiState.Success ||
                loaded.squadState !is UiState.Success ||
                loaded.newsState !is UiState.Success
            ) {
                loaded = awaitItem()
            }
            assertEquals(2, (loaded.newsState as UiState.Success).data.size)
            assertFalse(loaded.isPrimaryTeam)

            // Set as primary team -> persists to DataStore (IO) and favorites team in Room
            vm.togglePrimaryTeam()
            var afterPrimary = loaded
            while (!afterPrimary.isPrimaryTeam || !afterPrimary.isFavorite) {
                afterPrimary = awaitItem()
            }
            assertEquals("50000513", prefs.preferences.first().primaryTeamId)
            assertEquals("阿森纳", prefs.preferences.first().primaryTeamName)

            // Reactive muted keyword filtering on team news
            library.addMutedKeyword("传闻")
            var afterMute = afterPrimary
            while ((afterMute.newsState as? UiState.Success)?.data?.size != 1) {
                afterMute = awaitItem()
            }
            assertEquals("n1", (afterMute.newsState as UiState.Success).data.first().id)

            // Pagination loads page 2
            vm.loadMoreNews()
            var afterMore = afterMute
            while ((afterMore.newsState as? UiState.Success)?.data?.size != 2) {
                afterMore = awaitItem()
            }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun playerDetailViewModel_loadsProfileStatsNews_andTogglesFavorite() = runTest(testDispatcher) {
        val library = FakeMatchesUserLibraryRepository()
        val entityRepo = FakeEntityRepository()

        val vm = PlayerDetailViewModel(
            playerId = "50000116",
            entityRepository = entityRepo,
            userLibraryRepository = library,
        )

        advanceUntilIdle()
        val state = vm.uiState.value
        assertTrue(state.profileState is UiState.Success)
        assertEquals("梅西", state.profile?.name)
        assertEquals(1, (state.seasonStatsState as UiState.Success).data.size)
        assertEquals(1, (state.newsState as UiState.Success).data.size)
        assertFalse(state.isFavorite)

        vm.toggleFavorite()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isFavorite)
        assertTrue(
            library.favoritesFlow.value.any {
                it.entityType == FavoriteEntity.TYPE_PLAYER && it.entityId == "50000116"
            },
        )
    }

    private class FakeEntityRepository : EntityRepository {
        override fun getPopularClubs(): List<PopularClubPreset> = emptyList()

        override suspend fun getTeamProfile(teamId: String): Result<TeamProfile> = Result.success(
            TeamProfile(
                teamId = teamId,
                name = "阿森纳",
                englishName = "Arsenal",
                logoUrl = "https://example.invalid/arsenal.png",
                country = "英格兰",
                city = "伦敦",
                founded = "1886",
                venueName = "酋长球场",
                trophies = listOf(TeamTrophy("英格兰顶级联赛", 13, listOf("2003/04"))),
            ),
        )

        override suspend fun getTeamStatisticSummary(teamId: String): Result<TeamStatisticSummary> = Result.success(
            TeamStatisticSummary(
                seasonName = "26/27",
                leagueRank = 1,
                won = 11,
                drawn = 4,
                lost = 1,
                points = 37,
                goalsFor = 28,
                goalsAgainst = 14,
                leaders = listOf(TeamLeaderItem("进球", "50001001", "萨卡", value = "10")),
            ),
        )

        override suspend fun getTeamSchedule(teamId: String): Result<List<MatchSummary>> = Result.success(
            listOf(
                MatchSummary(
                    matchId = "50011",
                    competitionId = "4",
                    competitionName = "英超",
                    homeTeamId = teamId,
                    homeTeamName = "阿森纳",
                    awayTeamId = "50000516",
                    awayTeamName = "利物浦",
                    status = MatchStatus.PLAYED,
                    homeScore = 2,
                    awayScore = 1,
                    startTimeEpochMillis = 1798288200000L,
                ),
            ),
        )

        override suspend fun getTeamSquad(teamId: String): Result<List<TeamSquadGroup>> = Result.success(
            listOf(
                TeamSquadGroup(
                    groupTitle = "前锋",
                    members = listOf(
                        TeamSquadMember("50001001", "萨卡", shirtNumber = "7", roleGroup = "前锋"),
                    ),
                ),
            ),
        )

        override suspend fun getTeamNews(teamId: String, nextPageUrl: String?): Result<NewsFeedPage> {
            return if (nextPageUrl == null) {
                Result.success(
                    NewsFeedPage(
                        tabId = teamId,
                        articles = listOf(
                            NewsArticle(id = "n1", title = "阿尔特塔赛前发布会：球队状态出色"),
                            NewsArticle(id = "n2", title = "转会传闻：夏窗引援目标曝光"),
                        ),
                        nextPageUrl = "https://example.invalid/page2",
                    ),
                )
            } else {
                Result.success(
                    NewsFeedPage(
                        tabId = teamId,
                        articles = listOf(NewsArticle(id = "n3", title = "酋长球场备战欧冠训练图集")),
                        nextPageUrl = null,
                    ),
                )
            }
        }

        override suspend fun getPlayerProfile(playerId: String): Result<PlayerProfile> = Result.success(
            PlayerProfile(
                playerId = playerId,
                name = "梅西",
                englishName = "Lionel Messi",
                nationality = "阿根廷",
                birthDate = "1987-06-24",
                height = "170",
                weight = "72",
                preferredFoot = "左脚",
                currentTeamId = "50079983",
                currentTeamName = "迈阿密国际",
                position = "前锋",
                shirtNumber = "10",
                styles = listOf("喜欢内切"),
                strengths = listOf("终结能力", "直塞球"),
                weaknesses = listOf("高空球争顶"),
                honors = listOf("金球奖 ×8"),
            ),
        )

        override suspend fun getPlayerSeasonStats(playerId: String): Result<List<PlayerSeasonStat>> = Result.success(
            listOf(
                PlayerSeasonStat(
                    seasonName = "2026",
                    teamId = "50079983",
                    teamName = "迈阿密国际",
                    appearances = 22,
                    lineups = 20,
                    goals = 19,
                    assists = 12,
                    yellowCards = 1,
                    redCards = 0,
                ),
            ),
        )

        override suspend fun getPlayerNews(playerId: String, nextPageUrl: String?): Result<NewsFeedPage> =
            Result.success(
                NewsFeedPage(
                    tabId = playerId,
                    articles = listOf(NewsArticle(id = "p1", title = "梅西梅开二度助迈阿密国际取胜")),
                    nextPageUrl = null,
                ),
            )
    }
}

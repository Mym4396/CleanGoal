package com.cleangoal.app.feature.myteam

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.PopularClubs
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.domain.model.TeamLeaderItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamSquadMember
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MyTeamViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_withNoPrimaryTeam_showsPickerAndFiltersLeaguesIncludingOther() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "picker.preferences_pb")
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = FakeEntityRepository(),
            searchRepository = FakeSearchRepository(),
            userLibraryRepository = FakeUserLibraryRepository(),
            clockMillis = { 1_766_750_000_000L },
            searchDebounceMs = 0L,
        )

        viewModel.uiState.test {
            val loaded = awaitMatching { !it.isLoadingPreferences }
            assertFalse(loaded.hasPrimaryTeam)
            assertEquals(PopularClubs.all.size, loaded.popularClubs.size)
            assertEquals(PopularClubs.all.size, loaded.filteredPopularClubs.size)

            viewModel.selectLeagueFilter("英超")
            val epl = awaitMatching { it.selectedLeagueFilter == "英超" }
            assertTrue(epl.filteredPopularClubs.isNotEmpty())
            assertTrue(epl.filteredPopularClubs.all { it.league == "英超" })

            viewModel.selectLeagueFilter("其他")
            val other = awaitMatching { it.selectedLeagueFilter == "其他" }
            val otherNames = other.filteredPopularClubs.map { it.name }
            assertTrue("迈阿密国际" in otherNames)
            assertTrue("利雅得胜利" in otherNames)
            assertTrue("中国男足" in otherNames)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectPrimaryTeam_persistsNormalizesIdAutoFollowsAndComputesSpotlightAndForm() = runTest {
        val nowMillis = 1_766_750_000_000L
        val prefsRepo = createPrefsRepo(backgroundScope, "select_team.preferences_pb")
        val libraryRepo = FakeUserLibraryRepository()
        val entityRepo = FakeEntityRepository(
            scheduleMatches = listOf(
                sampleMatch("m_live", "50000513", "阿森纳", "50000516", "利物浦", MatchStatus.PLAYING, 2, 1, nowMillis - 1_800_000L),
                sampleMatch("m_next", "50000514", "切尔西", "50000513", "阿森纳", MatchStatus.FIXTURE, null, null, nowMillis + 86_400_000L),
                sampleMatch("m_p1", "50000513", "阿森纳", "50000529", "曼城", MatchStatus.PLAYED, 3, 1, nowMillis - 100_000_000L),
                sampleMatch("m_p2", "50000515", "曼联", "50000513", "阿森纳", MatchStatus.PLAYED, 1, 1, nowMillis - 200_000_000L),
                sampleMatch("m_p3", "50000518", "阿斯顿维拉", "50000513", "阿森纳", MatchStatus.PLAYED, 2, 0, nowMillis - 300_000_000L),
            ),
        )
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = FakeSearchRepository(),
            userLibraryRepository = libraryRepo,
            clockMillis = { nowMillis },
            searchDebounceMs = 0L,
        )

        viewModel.uiState.test {
            awaitMatching { !it.isLoadingPreferences }

            // Passing raw unprefixed ID "513" verifies normalization to "50000513"
            viewModel.selectPrimaryTeam(
                teamId = "513",
                teamName = "阿森纳",
                logoUrl = "https://example.com/arsenal.png",
            )

            val active = awaitMatching {
                it.hasPrimaryTeam &&
                    !it.isInitialLoading &&
                    it.teamProfile != null &&
                    it.nextOrLiveMatch != null &&
                    it.recentForm.size == 3
            }

            assertEquals("50000513", active.primaryTeamId)
            assertEquals("阿森纳", active.primaryTeamName)
            assertEquals(1, active.statisticSummary?.leagueRank)
            assertEquals("m_live", active.nextOrLiveMatch?.matchId)
            assertEquals(
                listOf(FormResult.WIN, FormResult.DRAW, FormResult.LOSS),
                active.recentForm.map { it.result },
            )
            assertEquals(2, active.upcomingMatches.size)
            assertEquals(1, active.squadGroups.size)

            // Persisted in DataStore and auto-followed in Room
            val persisted = prefsRepo.preferences.first()
            assertEquals("50000513", persisted.primaryTeamId)
            assertTrue(libraryRepo.observeIsFavorite(FavoriteEntity.TYPE_TEAM, "50000513").first())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun mutedKeywords_reactivelyFilterAndRestoreTeamNews() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "muted_news.preferences_pb")
        prefsRepo.setPrimaryTeam("50000513", "阿森纳", null)
        val libraryRepo = FakeUserLibraryRepository()
        val entityRepo = FakeEntityRepository(
            newsPages = mapOf(
                null to NewsFeedPage(
                    tabId = "team_50000513",
                    articles = listOf(
                        NewsArticle(id = "a1", title = "阿尔特塔赛前发布会：萨卡恢复合练"),
                        NewsArticle(id = "a2", title = "重磅转会传闻：阿森纳关注新中锋"),
                        NewsArticle(id = "a3", title = "战术复盘：阿森纳定位球设计解析"),
                    ),
                    nextPageUrl = "https://example.invalid/next_page_2",
                ),
                "https://example.invalid/next_page_2" to NewsFeedPage(
                    tabId = "team_50000513",
                    articles = listOf(
                        NewsArticle(id = "a3", title = "战术复盘：阿森纳定位球设计解析"),
                        NewsArticle(id = "a4", title = "酋长球场赛后球迷评分"),
                    ),
                    nextPageUrl = null,
                ),
            ),
        )
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = FakeSearchRepository(),
            userLibraryRepository = libraryRepo,
            clockMillis = { 1_766_750_000_000L },
            searchDebounceMs = 0L,
        )

        viewModel.uiState.test {
            val loaded = awaitMatching { it.newsArticles.size == 3 }
            assertEquals(listOf("a1", "a2", "a3"), loaded.newsArticles.map { it.id })

            libraryRepo.addMutedKeyword("转会传闻")
            val filtered = awaitMatching { it.newsArticles.size == 2 }
            assertEquals(listOf("a1", "a3"), filtered.newsArticles.map { it.id })

            viewModel.loadMoreNews()
            val paginated = awaitMatching { it.newsArticles.size == 3 && it.newsNextPageUrl == null }
            assertEquals(listOf("a1", "a3", "a4"), paginated.newsArticles.map { it.id })

            libraryRepo.removeMutedKeyword("转会传闻")
            val restored = awaitMatching { it.newsArticles.size == 4 }
            assertEquals(listOf("a1", "a2", "a3", "a4"), restored.newsArticles.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun searchTeams_populatesResultsAndClearsWhenBlank() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "search_teams.preferences_pb")
        val searchRepo = FakeSearchRepository(
            results = listOf(
                SearchTeamItem(teamId = "50001755", name = "皇家马德里", country = "西班牙"),
            ),
        )
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = FakeEntityRepository(),
            searchRepository = searchRepo,
            userLibraryRepository = FakeUserLibraryRepository(),
            searchDebounceMs = 0L,
        )

        viewModel.uiState.test {
            awaitMatching { !it.isLoadingPreferences }

            viewModel.onSearchQueryChange("皇马")
            val found = awaitMatching { !it.isSearchingTeams && it.searchResults.size == 1 }
            assertEquals("50001755", found.searchResults.first().teamId)
            assertEquals("皇家马德里", found.searchResults.first().name)

            viewModel.onSearchQueryChange("")
            val cleared = awaitMatching { it.searchQuery.isEmpty() && it.searchResults.isEmpty() }
            assertNull(cleared.searchError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun allEndpointsFail_setsHubErrorAndRetryRecovers() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "error_retry.preferences_pb")
        prefsRepo.setPrimaryTeam("50000513", "阿森纳", null)
        val entityRepo = FakeEntityRepository(shouldFailAll = true)
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = FakeSearchRepository(),
            userLibraryRepository = FakeUserLibraryRepository(),
            searchDebounceMs = 0L,
        )

        viewModel.uiState.test {
            val failed = awaitMatching { !it.isInitialLoading && it.hubError != null }
            assertNotNull(failed.hubError)

            entityRepo.shouldFailAll = false
            viewModel.retryHub()

            val recovered = awaitMatching { !it.isInitialLoading && it.hubError == null && it.teamProfile != null }
            assertEquals("阿森纳", recovered.teamProfile?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createPrefsRepo(
        scope: kotlinx.coroutines.CoroutineScope,
        fileName: String,
    ): UserPreferencesRepository {
        val storeFile = tempFolder.newFile(fileName)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { storeFile },
        )
        return UserPreferencesRepository(dataStore)
    }

    private suspend fun <T> ReceiveTurbine<T>.awaitMatching(
        predicate: (T) -> Boolean,
    ): T {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    private fun sampleMatch(
        matchId: String,
        homeId: String,
        homeName: String,
        awayId: String,
        awayName: String,
        status: MatchStatus,
        homeScore: Int?,
        awayScore: Int?,
        startMillis: Long,
    ): MatchSummary = MatchSummary(
        matchId = matchId,
        competitionId = "4",
        competitionName = "英超",
        roundLabel = "第18轮",
        homeTeamId = homeId,
        homeTeamName = homeName,
        awayTeamId = awayId,
        awayTeamName = awayName,
        status = status,
        homeScore = homeScore,
        awayScore = awayScore,
        minuteDisplay = if (status == MatchStatus.PLAYING) "64'" else null,
        startTimeEpochMillis = startMillis,
    )
}

private class FakeEntityRepository(
    var shouldFailAll: Boolean = false,
    private val scheduleMatches: List<MatchSummary> = emptyList(),
    private val newsPages: Map<String?, NewsFeedPage> = mapOf(
        null to NewsFeedPage(tabId = "team", articles = emptyList()),
    ),
) : EntityRepository {
    override fun getPopularClubs(): List<PopularClubPreset> = PopularClubs.all

    override suspend fun getTeamProfile(teamId: String): Result<TeamProfile> {
        if (shouldFailAll) return Result.failure(IllegalStateException("network error"))
        return Result.success(
            TeamProfile(
                teamId = teamId,
                name = "阿森纳",
                englishName = "Arsenal",
                logoUrl = "https://example.com/arsenal.png",
                venueName = "酋长球场",
            ),
        )
    }

    override suspend fun getTeamStatisticSummary(teamId: String): Result<TeamStatisticSummary> {
        if (shouldFailAll) return Result.failure(IllegalStateException("network error"))
        return Result.success(
            TeamStatisticSummary(
                seasonName = "26/27",
                leagueRank = 1,
                won = 13,
                drawn = 3,
                lost = 2,
                points = 42,
                goalsFor = 39,
                goalsAgainst = 14,
                leaders = listOf(
                    TeamLeaderItem(
                        statLabel = "进球",
                        playerId = "50012345",
                        playerName = "萨卡",
                        value = "12",
                    ),
                ),
            ),
        )
    }

    override suspend fun getTeamSchedule(teamId: String): Result<List<MatchSummary>> {
        if (shouldFailAll) return Result.failure(IllegalStateException("network error"))
        return Result.success(scheduleMatches)
    }

    override suspend fun getTeamSquad(teamId: String): Result<List<TeamSquadGroup>> {
        if (shouldFailAll) return Result.failure(IllegalStateException("network error"))
        return Result.success(
            listOf(
                TeamSquadGroup(
                    groupTitle = "前锋",
                    members = listOf(
                        TeamSquadMember(
                            playerId = "50012345",
                            name = "萨卡",
                            shirtNumber = "7",
                            roleGroup = "前锋",
                        ),
                    ),
                ),
            ),
        )
    }

    override suspend fun getTeamNews(teamId: String, nextPageUrl: String?): Result<NewsFeedPage> {
        if (shouldFailAll) return Result.failure(IllegalStateException("network error"))
        return Result.success(newsPages[nextPageUrl] ?: NewsFeedPage(tabId = teamId, articles = emptyList()))
    }

    override suspend fun getPlayerProfile(playerId: String): Result<PlayerProfile> =
        Result.failure(UnsupportedOperationException())

    override suspend fun getPlayerSeasonStats(playerId: String): Result<List<PlayerSeasonStat>> =
        Result.failure(UnsupportedOperationException())

    override suspend fun getPlayerNews(playerId: String, nextPageUrl: String?): Result<NewsFeedPage> =
        Result.failure(UnsupportedOperationException())
}

private class FakeSearchRepository(
    private val results: List<SearchTeamItem> = emptyList(),
) : SearchRepository {
    override suspend fun searchAll(query: String): Result<SearchResult> =
        Result.success(SearchResult(query = query, teams = results))

    override suspend fun searchTeams(query: String, page: Int): Result<List<SearchTeamItem>> =
        Result.success(results)

    override suspend fun searchPlayers(query: String, page: Int): Result<List<SearchPlayerItem>> =
        Result.success(emptyList())
}

private class FakeUserLibraryRepository : UserLibraryRepository {
    private val bookmarksFlow = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    private val historyFlow = MutableStateFlow<List<ReadHistoryEntity>>(emptyList())
    private val favoritesFlow = MutableStateFlow<List<FavoriteEntity>>(emptyList())
    private val mutedFlow = MutableStateFlow<List<MutedKeywordEntity>>(emptyList())

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = bookmarksFlow

    override fun observeIsBookmarked(articleId: String): Flow<Boolean> =
        bookmarksFlow.map { list -> list.any { it.articleId == articleId } }

    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false

    override suspend fun toggleBookmark(article: NewsArticle): Boolean {
        var added = false
        bookmarksFlow.update { current ->
            if (current.any { it.articleId == article.id }) {
                current.filterNot { it.articleId == article.id }
            } else {
                added = true
                listOf(
                    BookmarkEntity(
                        articleId = article.id,
                        title = article.title,
                        coverUrl = article.thumbUrl,
                        source = article.authorName.orEmpty(),
                        publishedAt = article.displayTime,
                        webUrl = article.shareUrl,
                        savedAt = System.currentTimeMillis(),
                    ),
                ) + current
            }
        }
        return added
    }

    override suspend fun removeBookmark(articleId: String) {
        bookmarksFlow.update { list -> list.filterNot { it.articleId == articleId } }
    }

    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> =
        historyFlow.map { it.take(limit) }

    override suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    ) {
        historyFlow.update { current ->
            listOf(
                ReadHistoryEntity(
                    articleId = articleId,
                    title = title,
                    coverUrl = coverUrl,
                    source = source,
                    readAt = System.currentTimeMillis(),
                ),
            ) + current.filterNot { it.articleId == articleId }
        }
    }

    override suspend fun clearReadHistory() {
        historyFlow.value = emptyList()
    }

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favoritesFlow

    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
        favoritesFlow.map { list -> list.filter { it.entityType == type } }

    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> {
        val key = FavoriteEntity.buildKey(type, entityId)
        return favoritesFlow.map { list -> list.any { it.entityKey == key } }
    }

    override suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean {
        val key = FavoriteEntity.buildKey(type, entityId)
        var added = false
        favoritesFlow.update { current ->
            if (current.any { it.entityKey == key }) {
                current.filterNot { it.entityKey == key }
            } else {
                added = true
                listOf(
                    FavoriteEntity(
                        entityKey = key,
                        entityType = type.uppercase(),
                        entityId = entityId,
                        name = name,
                        logoUrl = logoUrl,
                        addedAt = System.currentTimeMillis(),
                    ),
                ) + current
            }
        }
        return added
    }

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = mutedFlow

    override suspend fun addMutedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        mutedFlow.update { current ->
            if (current.any { it.keyword == trimmed }) {
                current
            } else {
                listOf(MutedKeywordEntity(keyword = trimmed, createdAt = System.currentTimeMillis())) + current
            }
        }
    }

    override suspend fun removeMutedKeyword(keyword: String) {
        mutedFlow.update { list -> list.filterNot { it.keyword == keyword } }
    }

    override suspend fun computeCacheSizeBytes(): Long = 0L

    override suspend fun clearCaches() = Unit
}

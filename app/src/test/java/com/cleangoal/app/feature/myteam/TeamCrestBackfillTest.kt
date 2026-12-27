package com.cleangoal.app.feature.myteam

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import com.cleangoal.app.feature.favorites.MineViewModel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class TeamCrestResolverCrestFixTest {

    @Test
    fun resolveLogos_loadsInParallelWithSemaphoreCapNotSequentially() = runTest {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val ids = (1..26).map { index -> "5091${index.toString().padStart(4, '0')}" }
        val resolver = TeamCrestResolver(
            fetchLogoUrl = { teamId ->
                val nowActive = active.incrementAndGet()
                maxActive.updateAndGet { current -> maxOf(current, nowActive) }
                try {
                    delay(100L)
                    Result.success("https://example.invalid/crests/$teamId.png")
                } finally {
                    active.decrementAndGet()
                }
            },
            maxConcurrency = 6,
        )

        val startMillis = currentTime
        val result = resolver.resolveLogos(ids)
        val elapsed = currentTime - startMillis

        assertEquals(26, result.size)
        assertEquals(6, maxActive.get())
        // Serial execution would need 26 * 100ms = 2600ms; 6 permits finish in 5 waves (~500ms).
        assertTrue("expected parallel completion but elapsed=${elapsed}ms", elapsed < 26L * 100L)
        assertTrue("expected at most 5 waves of 100ms but elapsed=${elapsed}ms", elapsed <= 1_000L)
        ids.forEach { id ->
            assertEquals("https://example.invalid/crests/$id.png", result[id])
        }
    }

    @Test
    fun resolveLogos_respectsLowerSemaphoreLimit() = runTest {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val ids = (1..12).map { index -> "5092${index.toString().padStart(4, '0')}" }
        val resolver = TeamCrestResolver(
            fetchLogoUrl = { teamId ->
                val nowActive = active.incrementAndGet()
                maxActive.updateAndGet { current -> maxOf(current, nowActive) }
                try {
                    delay(50L)
                    Result.success("https://example.invalid/small/$teamId.png")
                } finally {
                    active.decrementAndGet()
                }
            },
            maxConcurrency = 3,
        )

        val result = resolver.resolveLogos(ids)
        assertEquals(12, result.size)
        assertEquals(3, maxActive.get())
        assertEquals(200L, currentTime)
    }

    @Test
    fun resolveLogos_cachesSuccessfulUrlsAndAvoidsRepeatFetches() = runTest {
        val calls = ConcurrentHashMap<String, AtomicInteger>()
        val resolver = TeamCrestResolver(
            fetchLogoUrl = { teamId ->
                calls.computeIfAbsent(teamId) { AtomicInteger(0) }.incrementAndGet()
                delay(20L)
                Result.success("https://example.invalid/cache/$teamId.png")
            },
        )

        val first = resolver.resolveLogos(listOf("50900001", "50900002"))
        val second = resolver.resolveLogos(listOf("50900001", "50900002", "50900003"))
        val single = resolver.resolveLogo("50900001")

        assertEquals("https://example.invalid/cache/50900001.png", first["50900001"])
        assertEquals("https://example.invalid/cache/50900001.png", single)
        assertEquals("https://example.invalid/cache/50900003.png", second["50900003"])
        assertEquals(1, calls["50900001"]?.get())
        assertEquals(1, calls["50900002"]?.get())
        assertEquals(1, calls["50900003"]?.get())
    }

    @Test
    fun resolveLogos_failuresAreIsolatedAndOmittedWithoutThrowing() = runTest {
        val resolver = TeamCrestResolver(
            fetchLogoUrl = { teamId ->
                delay(30L)
                when (teamId) {
                    "50900011" -> Result.failure(IllegalStateException("http 500"))
                    "50900012" -> throw RuntimeException("socket closed")
                    "50900013" -> Result.success(null)
                    "50900014" -> Result.success("   ")
                    else -> Result.success("https://example.invalid/ok/$teamId.png")
                }
            },
            maxConcurrency = 6,
        )

        val result = resolver.resolveLogos(
            listOf("50900011", "50900012", "50900013", "50900014", "50900015", "50900016"),
        )

        assertEquals(
            mapOf(
                "50900015" to "https://example.invalid/ok/50900015.png",
                "50900016" to "https://example.invalid/ok/50900016.png",
            ),
            result,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TeamCrestBackfillViewModelTest {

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
    fun myTeamViewModel_popularClubsNullLogosFilledExistingNonNullKeptFailuresLeftBlank() = runTest {
        val presets = listOf(
            PopularClubPreset(teamId = "50900101", name = "北城联", league = "测试联", logoUrl = null),
            PopularClubPreset(
                teamId = "50900102",
                name = "蓝湾FC",
                league = "测试联",
                logoUrl = "https://example.invalid/preset-existing.png",
            ),
            PopularClubPreset(teamId = "50900103", name = "赤岭竞技", league = "测试联", logoUrl = null),
        )
        val entityRepo = CrestFakeEntityRepository(
            popularClubs = presets,
            failingTeamIds = setOf("50900103"),
            profileDelayMs = 40L,
        )
        val prefsRepo = createPrefsRepo(backgroundScope, "presets.preferences_pb")
        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = CrestFakeSearchRepository(),
            userLibraryRepository = CrestFakeLibraryRepository(),
            searchDebounceMs = 0L,
        )

        val state = withTimeoutCompat {
            viewModel.uiState.first { current ->
                val firstLogo = current.popularClubs.firstOrNull { it.teamId == "50900101" }?.logoUrl
                firstLogo == "https://example.invalid/crests/50900101.png" &&
                    entityRepo.completedTeamIds.contains("50900103")
            }
        }

        assertEquals("https://example.invalid/crests/50900101.png", state.popularClubs[0].logoUrl)
        assertEquals("https://example.invalid/preset-existing.png", state.popularClubs[1].logoUrl)
        assertNull(state.popularClubs[2].logoUrl)
        assertFalse("50900102" in entityRepo.profileRequests)
        assertEquals(1, entityRepo.profileCallCount("50900103"))
    }

    @Test
    fun myTeamViewModel_persistsFollowedAndPrimaryLogosAndReusesCacheOnSelect() = runTest {
        val expectedPrimaryLogo = "https://example.invalid/crests/50900101.png"
        val expectedSecondLogo = "https://example.invalid/crests/50900102.png"
        val presets = listOf(
            PopularClubPreset(teamId = "50900101", name = "北城联", league = "测试联", logoUrl = null),
            PopularClubPreset(teamId = "50900102", name = "蓝湾FC", league = "测试联", logoUrl = null),
            PopularClubPreset(teamId = "50900103", name = "云杉联", league = "测试联", logoUrl = null),
        )
        val entityRepo = CrestFakeEntityRepository(
            popularClubs = presets,
            profileDelayMs = 30L,
            profileNames = mapOf("50900101" to "北城联", "50900102" to "蓝湾FC", "50900103" to "云杉联"),
        )
        val libraryRepo = CrestFakeLibraryRepository(
            initialFavorites = listOf(
                teamFavorite("50900101", "北城联", logoUrl = null),
                teamFavorite("50900102", "蓝湾FC", logoUrl = "https://example.invalid/already-50900102.png"),
            ),
        )
        val prefsRepo = createPrefsRepo(backgroundScope, "followed_pre_primary.preferences_pb")
        prefsRepo.setPrimaryTeam("50900101", "北城联", null)

        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = CrestFakeSearchRepository(),
            userLibraryRepository = libraryRepo,
            searchDebounceMs = 0L,
        )

        val state = withTimeoutCompat {
            viewModel.uiState.first { current ->
                current.primaryTeamLogoUrl == expectedPrimaryLogo &&
                    current.followedTeams.firstOrNull { it.entityId == "50900101" }?.logoUrl == expectedPrimaryLogo
            }
        }

        // Verify persistence to DataStore and Room (via updateFavoriteLogo)
        val persistedPrefs = withTimeoutCompat {
            prefsRepo.preferences.filter { it.primaryTeamLogoUrl == expectedPrimaryLogo }.first()
        }
        assertEquals("北城联", persistedPrefs.primaryTeamName)
        val persistedFavs = withTimeoutCompat {
            libraryRepo.observeFavoritesByType(FavoriteEntity.TYPE_TEAM)
                .filter { list -> list.firstOrNull { it.entityId == "50900101" }?.logoUrl == expectedPrimaryLogo }
                .first()
        }
        assertEquals("https://example.invalid/already-50900102.png", persistedFavs.first { it.entityId == "50900102" }.logoUrl)
        assertTrue(libraryRepo.logoUpdates.any { it.second == "50900101" && it.third == expectedPrimaryLogo })
        assertFalse(libraryRepo.logoUpdates.any { it.second == "50900102" })

        advanceUntilIdle()
        // Preset + favorite overlap resolved once for non-hub team.
        assertEquals(1, entityRepo.profileCallCount("50900102"))

        // Selecting primary with null logo uses in-memory crest cache without an extra crest fetch.
        viewModel.selectPrimaryTeam(teamId = "50900102", teamName = "蓝湾FC", logoUrl = null)
        val afterSelect = withTimeoutCompat {
            prefsRepo.preferences.filter { it.primaryTeamId == "50900102" }.first()
        }
        assertEquals(expectedSecondLogo, afterSelect.primaryTeamLogoUrl)

        // Following from grid with null logoUrl immediately persists cached crest (no network refetch).
        viewModel.toggleFollowTeam(teamId = "50900103", teamName = "云杉联", logoUrl = null)
        val afterToggle = withTimeoutCompat {
            libraryRepo.observeFavoritesByType(FavoriteEntity.TYPE_TEAM)
                .filter { list -> list.any { it.entityId == "50900103" && it.logoUrl != null } }
                .first()
        }
        assertEquals(
            "https://example.invalid/crests/50900103.png",
            afterToggle.first { it.entityId == "50900103" }.logoUrl,
        )
        assertEquals(1, entityRepo.profileCallCount("50900103"))
        assertEquals(2, state.followedTeams.size)
    }

    @Test
    fun mineViewModel_backfillsFollowedTeamsAndPrimaryLogoAndPersists() = runTest {
        val expectedLogo = "https://example.invalid/crests/50900301.png"
        val entityRepo = CrestFakeEntityRepository(profileDelayMs = 25L)
        val libraryRepo = CrestFakeLibraryRepository(
            initialFavorites = listOf(
                teamFavorite("50900301", "青松FC", logoUrl = null),
                teamFavorite("50900302", "赤岭竞技", logoUrl = "https://example.invalid/already-02.png"),
            ),
        )
        val prefsRepo = createPrefsRepo(backgroundScope, "mine_crest.preferences_pb")
        prefsRepo.setPrimaryTeam("50900301", "青松FC", null)

        val viewModel = MineViewModel(
            preferencesRepository = prefsRepo,
            userLibraryRepository = libraryRepo,
            purifiedCountFlow = MutableStateFlow(0),
            entityRepository = entityRepo,
        )

        val state = withTimeoutCompat {
            viewModel.uiState.first { current ->
                current.primaryTeamLogoUrl == expectedLogo &&
                    current.followedTeams.size == 2 &&
                    current.followedTeams.all { !it.logoUrl.isNullOrBlank() }
            }
        }

        withTimeoutCompat {
            prefsRepo.preferences.filter { it.primaryTeamLogoUrl == expectedLogo }.first()
        }
        withTimeoutCompat {
            libraryRepo.observeFavoritesByType(FavoriteEntity.TYPE_TEAM)
                .filter { list -> list.firstOrNull { it.entityId == "50900301" }?.logoUrl == expectedLogo }
                .first()
        }
        assertEquals(expectedLogo, state.followedTeams.first { it.entityId == "50900301" }.logoUrl)
        assertEquals("https://example.invalid/already-02.png", state.followedTeams.first { it.entityId == "50900302" }.logoUrl)
        assertTrue(libraryRepo.logoUpdates.any { it.second == "50900301" && it.third == expectedLogo })
        assertFalse(libraryRepo.logoUpdates.any { it.second == "50900302" })
        advanceUntilIdle()
        assertEquals(1, entityRepo.profileCallCount("50900301"))
    }

    @Test
    fun myTeamViewModel_withDefaultNoOpUpdateFavoriteLogo_stillShowsCrestAndDoesNotLoop() = runTest {
        val expectedLogo = "https://example.invalid/crests/50900501.png"
        val entityRepo = CrestFakeEntityRepository(popularClubs = emptyList(), profileDelayMs = 10L)
        val libraryRepo = CrestNoOpUpdateLibraryRepository(
            initialFavorites = listOf(teamFavorite("50900501", "云杉联", logoUrl = null)),
        )
        val prefsRepo = createPrefsRepo(backgroundScope, "noop_update.preferences_pb")

        val viewModel = MyTeamViewModel(
            preferencesRepository = prefsRepo,
            entityRepository = entityRepo,
            searchRepository = CrestFakeSearchRepository(),
            userLibraryRepository = libraryRepo,
            searchDebounceMs = 0L,
        )

        val state = withTimeoutCompat {
            viewModel.uiState.first { current ->
                current.followedTeams.firstOrNull()?.logoUrl == expectedLogo
            }
        }
        assertEquals(expectedLogo, state.followedTeams.first().logoUrl)

        advanceUntilIdle()
        val callsAfterSettle = entityRepo.profileCallCount("50900501")
        advanceUntilIdle()
        assertEquals(1, callsAfterSettle)
        assertEquals(callsAfterSettle, entityRepo.profileCallCount("50900501"))
    }

    private suspend fun <T> withTimeoutCompat(block: suspend () -> T): T =
        kotlinx.coroutines.withTimeout(10_000L) { block() }

    private fun teamFavorite(teamId: String, name: String, logoUrl: String?): FavoriteEntity = FavoriteEntity(
        entityKey = FavoriteEntity.buildKey(FavoriteEntity.TYPE_TEAM, teamId),
        entityType = FavoriteEntity.TYPE_TEAM,
        entityId = teamId,
        name = name,
        logoUrl = logoUrl,
        addedAt = 1_000L,
    )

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
}

private class CrestFakeEntityRepository(
    private val popularClubs: List<PopularClubPreset> = emptyList(),
    private val failingTeamIds: Set<String> = emptySet(),
    private val profileDelayMs: Long = 0L,
    private val profileNames: Map<String, String> = emptyMap(),
) : EntityRepository {
    val profileRequests = mutableListOf<String>()
    val completedTeamIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val profileCalls = ConcurrentHashMap<String, AtomicInteger>()

    fun profileCallCount(teamId: String): Int = profileCalls[teamId]?.get() ?: 0

    override fun getPopularClubs(): List<PopularClubPreset> = popularClubs

    override suspend fun getTeamProfile(teamId: String): Result<TeamProfile> {
        profileRequests.add(teamId)
        profileCalls.computeIfAbsent(teamId) { AtomicInteger(0) }.incrementAndGet()
        if (profileDelayMs > 0L) delay(profileDelayMs)
        completedTeamIds.add(teamId)
        if (teamId in failingTeamIds) {
            return Result.failure(IllegalStateException("simulated profile failure"))
        }
        val resolvedName = profileNames[teamId]
            ?: popularClubs.firstOrNull { it.teamId == teamId }?.name
            ?: "虚构球队$teamId"
        return Result.success(
            TeamProfile(
                teamId = teamId,
                name = resolvedName,
                logoUrl = "https://example.invalid/crests/$teamId.png",
            ),
        )
    }

    override suspend fun getTeamStatisticSummary(teamId: String): Result<TeamStatisticSummary> =
        Result.success(TeamStatisticSummary())

    override suspend fun getTeamSchedule(teamId: String): Result<List<MatchSummary>> =
        Result.success(emptyList())

    override suspend fun getTeamSquad(teamId: String): Result<List<TeamSquadGroup>> =
        Result.success(emptyList())

    override suspend fun getTeamNews(teamId: String, nextPageUrl: String?): Result<NewsFeedPage> =
        Result.success(NewsFeedPage(tabId = teamId, articles = emptyList()))

    override suspend fun getPlayerProfile(playerId: String): Result<PlayerProfile> =
        Result.failure(UnsupportedOperationException())

    override suspend fun getPlayerSeasonStats(playerId: String): Result<List<PlayerSeasonStat>> =
        Result.failure(UnsupportedOperationException())

    override suspend fun getPlayerNews(playerId: String, nextPageUrl: String?): Result<NewsFeedPage> =
        Result.failure(UnsupportedOperationException())
}

private class CrestFakeSearchRepository : SearchRepository {
    override suspend fun searchAll(query: String): Result<SearchResult> =
        Result.success(SearchResult(query = query, teams = emptyList()))

    override suspend fun searchTeams(query: String, page: Int): Result<List<SearchTeamItem>> =
        Result.success(emptyList())

    override suspend fun searchPlayers(query: String, page: Int): Result<List<SearchPlayerItem>> =
        Result.success(emptyList())
}

private class CrestFakeLibraryRepository(
    initialFavorites: List<FavoriteEntity> = emptyList(),
) : UserLibraryRepository {
    private val favoritesFlow = MutableStateFlow(initialFavorites)
    val logoUpdates = mutableListOf<Triple<String, String, String>>()

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())
    override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
    override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
    override suspend fun removeBookmark(articleId: String) = Unit

    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    ) = Unit
    override suspend fun clearReadHistory() = Unit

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
                current + FavoriteEntity(
                    entityKey = key,
                    entityType = type.uppercase(),
                    entityId = entityId,
                    name = name,
                    logoUrl = logoUrl,
                    addedAt = System.currentTimeMillis(),
                )
            }
        }
        return added
    }

    override suspend fun updateFavoriteLogo(type: String, entityId: String, logoUrl: String) {
        logoUpdates.add(Triple(type, entityId, logoUrl))
        favoritesFlow.update { current ->
            current.map { fav ->
                if (fav.entityType == type.uppercase() && fav.entityId == entityId) {
                    fav.copy(logoUrl = logoUrl)
                } else {
                    fav
                }
            }
        }
    }

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = MutableStateFlow(emptyList())
    override suspend fun addMutedKeyword(keyword: String) = Unit
    override suspend fun removeMutedKeyword(keyword: String) = Unit
    override suspend fun computeCacheSizeBytes(): Long = 0L
    override suspend fun clearCaches() = Unit
}

/** Fake that intentionally keeps the interface default empty implementation of updateFavoriteLogo. */
private class CrestNoOpUpdateLibraryRepository(
    initialFavorites: List<FavoriteEntity> = emptyList(),
) : UserLibraryRepository {
    private val favoritesFlow = MutableStateFlow(initialFavorites)

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())
    override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
    override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
    override suspend fun removeBookmark(articleId: String) = Unit

    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    ) = Unit
    override suspend fun clearReadHistory() = Unit

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favoritesFlow
    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
        favoritesFlow.map { list -> list.filter { it.entityType == type } }

    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> =
        favoritesFlow.map { list -> list.any { it.entityType == type && it.entityId == entityId } }

    override suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean = false

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = MutableStateFlow(emptyList())
    override suspend fun addMutedKeyword(keyword: String) = Unit
    override suspend fun removeMutedKeyword(keyword: String) = Unit
    override suspend fun computeCacheSizeBytes(): Long = 0L
    override suspend fun clearCaches() = Unit
}

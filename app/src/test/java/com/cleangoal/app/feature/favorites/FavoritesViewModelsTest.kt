package com.cleangoal.app.feature.favorites

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class FavoritesViewModelsTest {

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
    fun mineViewModel_reactivelyReflectsPurifiedCountPrimaryTeamAndLibraryCounts() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "mine.preferences_pb")
        val libraryRepo = InMemoryLibraryRepository()
        val purifiedCount = MutableStateFlow(3)

        val viewModel = MineViewModel(
            preferencesRepository = prefsRepo,
            userLibraryRepository = libraryRepo,
            purifiedCountFlow = purifiedCount,
        )

        viewModel.uiState.test {
            val initial = awaitMatching { it.sessionPurifiedCount == 3 && !it.hasPrimaryTeam }
            assertEquals(0, initial.bookmarkCount)
            assertEquals(0, initial.followedTeams.size)

            prefsRepo.setPrimaryTeam("50001755", "皇家马德里", "https://example.com/rm.png")
            purifiedCount.value = 17
            libraryRepo.toggleFavorite(FavoriteEntity.TYPE_TEAM, "50001755", "皇家马德里", null)
            libraryRepo.toggleFavorite(FavoriteEntity.TYPE_TEAM, "50000513", "阿森纳", null)
            libraryRepo.toggleBookmark(NewsArticle(id = "art1", title = "欧冠战报"))
            libraryRepo.recordReadHistory("art2", "英超深度复盘", null, "懂球号")
            libraryRepo.addMutedKeyword("花边")

            val updated = awaitMatching {
                it.hasPrimaryTeam &&
                    it.sessionPurifiedCount == 17 &&
                    it.followedTeams.size == 2 &&
                    it.bookmarkCount == 1 &&
                    it.historyCount == 1 &&
                    it.mutedKeywordCount == 1
            }

            assertEquals("50001755", updated.primaryTeamId)
            assertEquals("皇家马德里", updated.primaryTeamName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun bookmarksViewModel_searchesRemovesAndRestoresBookmark() = runTest {
        val libraryRepo = InMemoryLibraryRepository(
            initialBookmarks = listOf(
                BookmarkEntity(
                    articleId = "101",
                    title = "阿森纳定位球战术全解析",
                    source = "战术室",
                    savedAt = 2_000L,
                ),
                BookmarkEntity(
                    articleId = "102",
                    title = "皇马欧冠客场逆转复盘",
                    source = "西甲观察",
                    savedAt = 1_000L,
                ),
            ),
        )
        val viewModel = BookmarksViewModel(libraryRepo)

        viewModel.uiState.test {
            val loaded = awaitMatching { it.totalCount == 2 }
            assertEquals(2, loaded.bookmarks.size)

            viewModel.onSearchQueryChange("定位球")
            val searched = awaitMatching { it.searchQuery == "定位球" && it.bookmarks.size == 1 }
            assertEquals("101", searched.bookmarks.first().articleId)

            viewModel.onSearchQueryChange("")
            val cleared = awaitMatching { it.searchQuery.isEmpty() && it.bookmarks.size == 2 }

            val removedTarget = cleared.bookmarks.first { it.articleId == "101" }
            viewModel.removeBookmark("101")
            val afterRemove = awaitMatching { it.totalCount == 1 }
            assertEquals(listOf("102"), afterRemove.bookmarks.map { it.articleId })

            viewModel.restoreBookmark(removedTarget)
            val restored = awaitMatching { it.totalCount == 2 }
            assertTrue(restored.bookmarks.any { it.articleId == "101" })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun historyViewModel_ordersNewestFirstAndClearsAll() = runTest {
        val libraryRepo = InMemoryLibraryRepository(
            initialHistory = listOf(
                ReadHistoryEntity(articleId = "old", title = "旧文章", readAt = 1_000L),
                ReadHistoryEntity(articleId = "new", title = "最新文章", readAt = 5_000L),
                ReadHistoryEntity(articleId = "mid", title = "中间文章", readAt = 3_000L),
            ),
        )
        val viewModel = HistoryViewModel(libraryRepo)

        viewModel.uiState.test {
            val loaded = awaitMatching { it.items.size == 3 }
            assertEquals(listOf("new", "mid", "old"), loaded.items.map { it.articleId })

            viewModel.clearAllHistory()
            val cleared = awaitMatching { it.items.isEmpty() }
            assertTrue(cleared.items.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun mutedKeywordsViewModel_addsTrimsRemovesUpdatesPresetsAndStrictToggle() = runTest {
        val prefsRepo = createPrefsRepo(backgroundScope, "muted.preferences_pb")
        val libraryRepo = InMemoryLibraryRepository()
        val viewModel = MutedKeywordsViewModel(libraryRepo, prefsRepo)

        viewModel.uiState.test {
            val initial = awaitMatching { it.strictAntiBettingFilter && it.keywords.isEmpty() }
            assertTrue("转会传闻" in initial.suggestedPresets)

            viewModel.addKeyword("  转会传闻  ")
            val added = awaitMatching { it.keywords.size == 1 }
            assertEquals("转会传闻", added.keywords.first().keyword)
            assertFalse("转会传闻" in added.suggestedPresets)

            viewModel.setStrictAntiBettingFilter(false)
            val strictOff = awaitMatching { !it.strictAntiBettingFilter }
            assertFalse(strictOff.strictAntiBettingFilter)

            viewModel.removeKeyword("转会传闻")
            val removed = awaitMatching { it.keywords.isEmpty() }
            assertTrue("转会传闻" in removed.suggestedPresets)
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
}

private class InMemoryLibraryRepository(
    initialBookmarks: List<BookmarkEntity> = emptyList(),
    initialHistory: List<ReadHistoryEntity> = emptyList(),
    initialFavorites: List<FavoriteEntity> = emptyList(),
    initialMuted: List<MutedKeywordEntity> = emptyList(),
) : UserLibraryRepository {
    private val bookmarks = MutableStateFlow(initialBookmarks)
    private val history = MutableStateFlow(initialHistory)
    private val favorites = MutableStateFlow(initialFavorites)
    private val muted = MutableStateFlow(initialMuted)

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = bookmarks

    override fun observeIsBookmarked(articleId: String): Flow<Boolean> =
        bookmarks.map { list -> list.any { it.articleId == articleId } }

    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false

    override suspend fun toggleBookmark(article: NewsArticle): Boolean {
        var added = false
        bookmarks.update { current ->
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
        bookmarks.update { list -> list.filterNot { it.articleId == articleId } }
    }

    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> =
        history.map { it.take(limit) }

    override suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    ) {
        history.update { current ->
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
        history.value = emptyList()
    }

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favorites

    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
        favorites.map { list -> list.filter { it.entityType == type } }

    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> {
        val key = FavoriteEntity.buildKey(type, entityId)
        return favorites.map { list -> list.any { it.entityKey == key } }
    }

    override suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean {
        val key = FavoriteEntity.buildKey(type, entityId)
        var added = false
        favorites.update { current ->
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

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = muted

    override suspend fun addMutedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        muted.update { current ->
            if (current.any { it.keyword == trimmed }) {
                current
            } else {
                listOf(MutedKeywordEntity(keyword = trimmed, createdAt = System.currentTimeMillis())) + current
            }
        }
    }

    override suspend fun removeMutedKeyword(keyword: String) {
        muted.update { list -> list.filterNot { it.keyword == keyword } }
    }

    override suspend fun computeCacheSizeBytes(): Long = 0L

    override suspend fun clearCaches() = Unit
}

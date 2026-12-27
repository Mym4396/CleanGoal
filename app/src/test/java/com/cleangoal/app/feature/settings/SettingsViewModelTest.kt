package com.cleangoal.app.feature.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.preferences.ListDensity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class SettingsViewModelTest {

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
    fun settingsViewModel_updatesAllUserPreferencesCorrectly() = runTest {
        val storeFile = tempFolder.newFile("settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { storeFile },
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val cacheRepo = FakeCacheLibraryRepository(cacheBytes = 3_500_000L)

        val viewModel = SettingsViewModel(
            preferencesRepository = prefsRepo,
            userLibraryRepository = cacheRepo,
        )

        viewModel.uiState.test {
            val initial = awaitMatching { !it.isLoadingCacheSize }
            assertEquals(ThemeMode.SYSTEM, initial.preferences.themeMode)
            assertTrue(initial.preferences.dynamicColor)
            assertEquals(AppColorPalette.CLAUDE_WARM, initial.preferences.colorPalette)
            assertEquals(AppIconStyle.SLATE, initial.preferences.appIconStyle)
            assertTrue(initial.preferences.autoSyncIconWithTheme)
            assertFalse(initial.preferences.oledPureBlack)
            assertEquals(FeedCardStyle.SEAMLESS, initial.preferences.feedCardStyle)
            assertEquals(ListDensity.STANDARD, initial.preferences.listDensity)
            assertEquals(DockBackdropStyle.FROSTED, initial.preferences.dockBackdropStyle)
            assertTrue(initial.preferences.showNavBarLabels)
            assertTrue(initial.preferences.highRefreshRate)
            assertTrue(initial.preferences.autoHideBottomBarOnScroll)
            assertTrue(initial.preferences.strictAntiBettingFilter)
            assertFalse(initial.spoilerFreeMode)
            assertEquals("3.3 MB", initial.formattedCacheSize)

            viewModel.setThemeMode(ThemeMode.OLED_DARK)
            viewModel.setDynamicColor(false)
            viewModel.setColorPalette(AppColorPalette.CRIMSON_RED)
            viewModel.setAppIconStyle(AppIconStyle.GOAL_CRIMSON)
            viewModel.setAutoSyncIconWithTheme(false)
            viewModel.setOledPureBlack(true)
            viewModel.setFeedCardStyle(FeedCardStyle.GROUPED)
            viewModel.setListDensity(ListDensity.COMPACT)
            viewModel.setDockBackdropStyle(DockBackdropStyle.SOLID_TRANSLUCENT)
            viewModel.setShowNavBarLabels(false)
            viewModel.setHighRefreshRate(false)
            viewModel.setAutoHideBottomBarOnScroll(false)
            viewModel.setArticleFontScale(1.50f) // Clamped to 1.35f
            viewModel.setStrictAntiBettingFilter(false)
            viewModel.setLiveAutoRefreshSeconds(15)
            viewModel.setSpoilerFreeMode(true)
            viewModel.setDataSaverNoImages(true)

            val updated = awaitMatching {
                it.preferences.themeMode == ThemeMode.OLED_DARK &&
                    !it.preferences.dynamicColor &&
                    it.preferences.colorPalette == AppColorPalette.CRIMSON_RED &&
                    it.preferences.appIconStyle == AppIconStyle.GOAL_CRIMSON &&
                    !it.preferences.autoSyncIconWithTheme &&
                    it.preferences.oledPureBlack &&
                    it.preferences.feedCardStyle == FeedCardStyle.GROUPED &&
                    it.preferences.listDensity == ListDensity.COMPACT &&
                    it.preferences.dockBackdropStyle == DockBackdropStyle.SOLID_TRANSLUCENT &&
                    !it.preferences.showNavBarLabels &&
                    !it.preferences.highRefreshRate &&
                    !it.preferences.autoHideBottomBarOnScroll &&
                    it.preferences.articleFontScale == SettingsUiState.MAX_SLIDER_FONT_SCALE &&
                    !it.preferences.strictAntiBettingFilter &&
                    it.preferences.liveAutoRefreshSeconds == 15 &&
                    it.spoilerFreeMode &&
                    !it.preferences.showMatchScores &&
                    it.preferences.dataSaverNoImages
            }

            assertEquals(1.35f, updated.preferences.articleFontScale, 0.001f)
            assertTrue(updated.spoilerFreeMode)
            assertFalse(updated.preferences.showMatchScores)

            viewModel.clearCaches()
            val cleared = awaitMatching {
                !it.isClearingCache && it.cacheSizeBytes == 0L && it.cacheClearedMessage != null
            }
            assertEquals("0 B", cleared.formattedCacheSize)
            assertEquals("缓存已清理", cleared.cacheClearedMessage)

            viewModel.consumeCacheClearedMessage()
            val consumed = awaitMatching { it.cacheClearedMessage == null }
            assertNull(consumed.cacheClearedMessage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun formatByteSize_formatsUnitsAccurately() {
        assertEquals("0 B", SettingsUiState.formatByteSize(0L))
        assertEquals("512 B", SettingsUiState.formatByteSize(512L))
        assertEquals("2.0 KB", SettingsUiState.formatByteSize(2_048L))
        assertEquals("1.5 MB", SettingsUiState.formatByteSize(1_572_864L))
        assertEquals("1.25 GB", SettingsUiState.formatByteSize(1_342_177_280L))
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

private class FakeCacheLibraryRepository(
    private var cacheBytes: Long,
) : UserLibraryRepository {
    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = flowOf(emptyList())
    override fun observeIsBookmarked(articleId: String): Flow<Boolean> = flowOf(false)
    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
    override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
    override suspend fun removeBookmark(articleId: String) = Unit
    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = flowOf(emptyList())
    override suspend fun recordReadHistory(articleId: String, title: String, coverUrl: String?, source: String) = Unit
    override suspend fun clearReadHistory() = Unit
    override fun observeFavorites(): Flow<List<FavoriteEntity>> = flowOf(emptyList())
    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> = flowOf(emptyList())
    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> = flowOf(false)
    override suspend fun toggleFavorite(type: String, entityId: String, name: String, logoUrl: String?): Boolean = false
    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = flowOf(emptyList())
    override suspend fun addMutedKeyword(keyword: String) = Unit
    override suspend fun removeMutedKeyword(keyword: String) = Unit
    override suspend fun computeCacheSizeBytes(): Long = cacheBytes
    override suspend fun clearCaches() {
        cacheBytes = 0L
    }
}

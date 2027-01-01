package com.cleangoal.app.core.preferences

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.DataSourceEndpoints
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.UserLibraryRepository
import com.cleangoal.app.feature.settings.SettingsViewModel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
class DataSourcePersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val mainDispatcher = UnconfinedTestDispatcher()

    private val sampleEndpoints = DataSourceEndpoints(
        feedBaseUrl = "https://feed.example.test/",
        statsBaseUrl = "https://stats.example.test/v2/",
        webBaseUrl = "https://www.example.test",
    )

    @Before
    fun setUp() {
        DataSourceConfig.clearEndpoints()
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        DataSourceConfig.clearEndpoints()
        Dispatchers.resetMain()
    }

    private suspend fun <T> withFreshDataStoreProcess(
        storeFile: File,
        mirrorStore: DataSourceBackupStore?,
        block: suspend (UserPreferencesRepository) -> T,
    ): T {
        val processScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = processScope,
                produceFile = { storeFile },
            )
            block(UserPreferencesRepository(dataStore, mirrorStore))
        } finally {
            processScope.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    @Test
    fun upgradeFromV120_existingDataStoreWithoutMirror_preservesEndpointsAndBackfillsMirror() = runBlocking {
        val storeFile = File(tempFolder.root, "upgrade_v120.preferences_pb")
        val mirrorFile = File(tempFolder.root, "upgrade_v120_mirror.json")

        // Phase 1 (v1.2.0): DataStore only, no mirror file exists yet.
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = null) { legacyRepo ->
            legacyRepo.setDataSourceEndpoints(sampleEndpoints)
            assertEquals(sampleEndpoints, legacyRepo.preferences.first().dataSourceEndpoints)
        }
        assertFalse(mirrorFile.exists())

        // Phase 2 (new version): mirror store attached, startup reconciliation runs.
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { upgradedRepo ->
            val restored = upgradedRepo.restoreOrSyncDataSourceEndpoints()
            assertEquals(sampleEndpoints, restored)
            assertEquals(sampleEndpoints, upgradedRepo.preferences.first().dataSourceEndpoints)
        }
        assertTrue(mirrorFile.exists())
        assertEquals(sampleEndpoints, mirrorStore.read())
    }

    @Test
    fun dataStoreCorrupted_restoresEndpointsFromMirrorAndWritesBackToDataStore() = runBlocking {
        val storeFile = File(tempFolder.root, "corrupt_recovery.preferences_pb")
        val mirrorFile = File(tempFolder.root, "corrupt_recovery_mirror.json")
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)

        // Phase 1: persist normally to both DataStore and backup mirror.
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { repo ->
            repo.setDataSourceEndpoints(sampleEndpoints)
        }
        assertTrue(storeFile.exists())
        assertTrue(mirrorFile.exists())

        // Simulate corrupted DataStore protobuf file (illegal protobuf wire types 6/7 + truncated varint).
        storeFile.writeBytes(
            byteArrayOf(0x06, 0x07, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
        )

        // Phase 2: restart with ReplaceFileCorruptionHandler + mirror -> restores from mirror and heals DataStore.
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { recoveredRepo ->
            val restored = recoveredRepo.restoreOrSyncDataSourceEndpoints()
            assertEquals(sampleEndpoints, restored)
            assertEquals(sampleEndpoints, recoveredRepo.preferences.first().dataSourceEndpoints)
        }

        // Phase 3: verify DataStore itself was healed even without the mirror file present.
        assertTrue(mirrorFile.delete())
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = null) { verifyRepo ->
            assertEquals(sampleEndpoints, verifyRepo.preferences.first().dataSourceEndpoints)
        }
    }

    @Test
    fun dataStoreDeleted_restoresEndpointsFromMirror() = runBlocking {
        val storeFile = File(tempFolder.root, "deleted_recovery.preferences_pb")
        val mirrorFile = File(tempFolder.root, "deleted_recovery_mirror.json")
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)

        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { repo ->
            repo.setDataSourceEndpoints(sampleEndpoints)
        }
        assertTrue(storeFile.delete())

        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { recoveredRepo ->
            val restored = recoveredRepo.restoreOrSyncDataSourceEndpoints()
            assertEquals(sampleEndpoints, restored)
            assertEquals(sampleEndpoints, recoveredRepo.preferences.first().dataSourceEndpoints)
        }
    }

    @Test
    fun coldProcessRestart_afterSettingsViewModelSave_retainsEndpoints() = runBlocking {
        val storeFile = File(tempFolder.root, "cold_restart.preferences_pb")
        val mirrorFile = File(tempFolder.root, "cold_restart_mirror.json")
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)

        // Process 1: configure via SettingsViewModel and terminate process (clear in-memory singleton).
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { repo ->
            val vm = SettingsViewModel(
                preferencesRepository = repo,
                userLibraryRepository = NoOpLibraryRepository,
            )
            val saved = vm.saveDataSourceEndpoints(
                feedRaw = "https://feed.example.test",
                statsRaw = "https://stats.example.test/v2",
                webRaw = "https://www.example.test/",
            ).getOrThrow()
            assertEquals(sampleEndpoints, saved)
        }
        DataSourceConfig.clearEndpoints()
        assertFalse(DataSourceConfig.isConfigured)

        // Process 2: cold start reconciles and hydrates DataSourceConfig.
        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { freshRepo ->
            val restored = freshRepo.restoreOrSyncDataSourceEndpoints()
            DataSourceConfig.updateEndpoints(restored)
            assertTrue(DataSourceConfig.isConfigured)
            assertEquals(sampleEndpoints, DataSourceConfig.currentEndpoints())
            assertEquals(sampleEndpoints, freshRepo.preferences.first().dataSourceEndpoints)
        }
    }

    @Test
    fun explicitClear_clearsBothDataStoreAndMirror_andDoesNotResurrectOnRestart() = runBlocking {
        val storeFile = File(tempFolder.root, "explicit_clear.preferences_pb")
        val mirrorFile = File(tempFolder.root, "explicit_clear_mirror.json")
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)

        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { repo ->
            repo.setDataSourceEndpoints(sampleEndpoints)
            assertTrue(mirrorFile.exists())
            repo.clearDataSourceEndpoints()
            assertFalse(repo.preferences.first().isDataSourceConfigured)
            assertFalse(mirrorFile.exists())
        }

        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { restartedRepo ->
            val restored = restartedRepo.restoreOrSyncDataSourceEndpoints()
            assertFalse(restored.isConfigured)
            assertFalse(restartedRepo.preferences.first().isDataSourceConfigured)
            assertNull(mirrorStore.read())
        }
    }

    @Test
    fun resetToDefaults_preservesConfiguredDataSourceByDefault_andClearsWhenRequested() = runBlocking {
        val storeFile = File(tempFolder.root, "reset_defaults.preferences_pb")
        val mirrorFile = File(tempFolder.root, "reset_defaults_mirror.json")
        val mirrorStore = FileDataSourceBackupStore(mirrorFile)

        withFreshDataStoreProcess(storeFile = storeFile, mirrorStore = mirrorStore) { repo ->
            repo.setThemeMode(ThemeMode.OLED_DARK)
            repo.setArticleFontScale(1.3f)
            repo.setDataSourceEndpoints(sampleEndpoints)

            // Default reset resets UI prefs but keeps configured data sources intact.
            repo.resetToDefaults()
            val afterDefaultReset = repo.preferences.first()
            assertEquals(ThemeMode.SYSTEM, afterDefaultReset.themeMode)
            assertEquals(1.0f, afterDefaultReset.articleFontScale, 0.001f)
            assertEquals(sampleEndpoints, afterDefaultReset.dataSourceEndpoints)
            assertEquals(sampleEndpoints, mirrorStore.read())

            // Opting out of preservation clears both DataStore and backup mirror.
            repo.resetToDefaults(preserveDataSource = false)
            val afterFullReset = repo.preferences.first()
            assertFalse(afterFullReset.isDataSourceConfigured)
            assertNull(mirrorStore.read())
            assertFalse(mirrorFile.exists())
        }
    }

    @Test
    fun fileDataSourceBackupStore_handlesMissingCorruptAndRepeatedAtomicOverwrites() {
        val mirrorFile = File(tempFolder.root, "atomic_mirror.json")
        val tmpFile = File(tempFolder.root, "atomic_mirror.json.tmp")
        val store = FileDataSourceBackupStore(mirrorFile)

        // Missing file returns null cleanly.
        assertNull(store.read())

        // Corrupt JSON and non-HTTPS payloads return null without throwing.
        mirrorFile.writeText("{broken-json")
        assertNull(store.read())
        mirrorFile.writeText("""{"feedBaseUrl":"http://plain.example.test/","statsBaseUrl":"https://stats.example.test/"}""")
        assertNull(store.read())

        // Valid write creates schema-versioned JSON cleanly with no leftover .tmp file.
        store.write(sampleEndpoints)
        assertTrue(mirrorFile.exists())
        assertFalse(tmpFile.exists())
        assertTrue(mirrorFile.readText(Charsets.UTF_8).contains("\"schemaVersion\""))
        assertEquals(sampleEndpoints, store.read())

        // Repeated atomic overwrites succeed cleanly on Windows & POSIX.
        for (i in 1..5) {
            val next = DataSourceEndpoints(
                feedBaseUrl = "https://feed$i.example.test/",
                statsBaseUrl = "https://stats$i.example.test/",
                webBaseUrl = "https://web$i.example.test",
            )
            store.write(next)
            assertEquals(next, store.read())
            assertFalse(tmpFile.exists())
        }

        // Clear removes both target and any leftover temp file.
        tmpFile.writeText("stale-temp")
        store.clear()
        assertNull(store.read())
        assertFalse(mirrorFile.exists())
        assertFalse(tmpFile.exists())
    }
}

private object NoOpLibraryRepository : UserLibraryRepository {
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
    override suspend fun computeCacheSizeBytes(): Long = 0L
    override suspend fun clearCaches() = Unit
}

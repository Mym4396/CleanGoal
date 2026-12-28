package com.cleangoal.app.core

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.network.DataSourceEndpoints
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.preferences.ListDensity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoreInfrastructureTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Serializable
    private data class SamplePayload(
        val id: String = "",
        val count: Int = 0,
    )

    @Test
    fun networkFactory_jsonIsLenientAndIgnoresUnknownKeys() {
        val json = NetworkFactory.createJson()
        val parsed = json.decodeFromString<SamplePayload>(
            """{"id":"123","count":7,"unknown_ad_field":"banner","extra":{"nested":true}}""",
        )
        assertEquals("123", parsed.id)
        assertEquals(7, parsed.count)
    }

    @Test
    fun networkFactory_okHttpInjectsCleanMobileUserAgentWithoutTrackingHeaders() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""{"ok":true}""").setResponseCode(200))
        server.start()
        try {
            val client = NetworkFactory.createOkHttpClient(cacheDir = tempFolder.newFolder("cache"))
            val request = Request.Builder().url(server.url("/test")).build()
            client.newCall(request).execute().use { response ->
                assertEquals(200, response.code)
            }
            val recorded = server.takeRequest()
            assertEquals(NetworkFactory.DEFAULT_MOBILE_USER_AGENT, recorded.getHeader("User-Agent"))
            assertTrue(recorded.getHeader("Accept-Language")?.contains("zh-CN") == true)
            assertEquals(null, recorded.getHeader("X-Device-Id"))
            assertEquals(null, recorded.getHeader("UUID"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun userPreferencesRepository_persistsAndClampsSettings() = runTest {
        val storeFile = tempFolder.newFile("test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { storeFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        // Defaults
        assertEquals(UserPreferences(), repo.preferences.first())

        // Mutate & verify clamping
        repo.setThemeMode(ThemeMode.OLED_DARK)
        repo.setDynamicColor(false)
        repo.setColorPalette(AppColorPalette.OCEAN_BLUE)
        repo.setAppIconStyle(AppIconStyle.GOAL_WARM_LIGHT)
        repo.setAutoSyncIconWithTheme(false)
        repo.setOledPureBlack(true)
        repo.setFeedCardStyle(FeedCardStyle.FLOATING)
        repo.setListDensity(ListDensity.COMFORTABLE)
        repo.setDockBackdropStyle(DockBackdropStyle.SOLID_TRANSLUCENT)
        repo.setShowNavBarLabels(false)
        repo.setHighRefreshRate(false)
        repo.setAutoHideBottomBarOnScroll(false)
        repo.setArticleFontScale(3.5f)
        repo.setEnabledNewsTabIds(listOf("1", " 2 ", "", "1", "5"))
        repo.setDataSaverNoImages(true)
        repo.setLiveAutoRefreshSeconds(15)
        repo.setShowMatchScores(false)
        repo.setStrictAntiBettingFilter(true)
        repo.setPrimaryTeam(
            teamId = "50000515",
            teamName = "皇家马德里",
            teamLogoUrl = "https://example.invalid/teams/rm.png",
        )

        val updated = repo.preferences.first()
        assertEquals(ThemeMode.OLED_DARK, updated.themeMode)
        assertFalse(updated.dynamicColor)
        assertEquals(AppColorPalette.OCEAN_BLUE, updated.colorPalette)
        assertEquals(AppIconStyle.GOAL_WARM_LIGHT, updated.appIconStyle)
        assertFalse(updated.autoSyncIconWithTheme)
        assertTrue(updated.oledPureBlack)
        assertEquals(FeedCardStyle.FLOATING, updated.feedCardStyle)
        assertEquals(ListDensity.COMFORTABLE, updated.listDensity)
        assertEquals(DockBackdropStyle.SOLID_TRANSLUCENT, updated.dockBackdropStyle)
        assertFalse(updated.showNavBarLabels)
        assertFalse(updated.highRefreshRate)
        assertFalse(updated.autoHideBottomBarOnScroll)
        assertEquals(UserPreferences.MAX_FONT_SCALE, updated.articleFontScale, 0.001f)
        assertEquals(listOf("1", "2", "5"), updated.enabledNewsTabIds)
        assertTrue(updated.dataSaverNoImages)
        assertEquals(15, updated.liveAutoRefreshSeconds)
        assertFalse(updated.showMatchScores)
        assertTrue(updated.strictAntiBettingFilter)
        assertTrue(updated.hasPrimaryTeam)
        assertEquals("50000515", updated.primaryTeamId)
        assertEquals("皇家马德里", updated.primaryTeamName)
        assertEquals("https://example.invalid/teams/rm.png", updated.primaryTeamLogoUrl)

        repo.clearPrimaryTeam()
        val cleared = repo.preferences.first()
        assertFalse(cleared.hasPrimaryTeam)
        assertEquals(null, cleared.primaryTeamId)
        assertEquals(null, cleared.primaryTeamName)
        assertEquals(null, cleared.primaryTeamLogoUrl)

        repo.setDataSourceEndpoints(
            DataSourceEndpoints(
                feedBaseUrl = "https://feed.example.test/",
                statsBaseUrl = "https://stats.example.test/",
                webBaseUrl = "https://www.example.test",
            ),
        )
        val withDs = repo.preferences.first()
        assertTrue(withDs.isDataSourceConfigured)
        assertEquals("https://feed.example.test/", withDs.dataSourceFeedBaseUrl)
        assertEquals("https://stats.example.test/", withDs.dataSourceStatsBaseUrl)
        assertEquals("https://www.example.test", withDs.dataSourceWebBaseUrl)

        repo.clearDataSourceEndpoints()
        val clearedDs = repo.preferences.first()
        assertFalse(clearedDs.isDataSourceConfigured)
        assertEquals("", clearedDs.dataSourceFeedBaseUrl)
        assertEquals("", clearedDs.dataSourceStatsBaseUrl)
        assertEquals("", clearedDs.dataSourceWebBaseUrl)
    }

    @Test
    fun favoriteEntity_buildKeyNormalizesType() {
        assertEquals("TEAM:50001", FavoriteEntity.buildKey("team", "50001"))
        assertEquals("COMPETITION:8", FavoriteEntity.buildKey(FavoriteEntity.TYPE_COMPETITION, "8"))
        assertEquals("PLAYER:99", FavoriteEntity.buildKey("Player", "99"))
    }
}

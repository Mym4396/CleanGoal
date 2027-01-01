package com.cleangoal.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cleangoal.app.core.network.DataSourceEndpoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.cleanGoalPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cleangoal_user_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val dataSourceBackupStore: DataSourceBackupStore? = null,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
        val AUTO_SYNC_ICON_WITH_THEME = booleanPreferencesKey("auto_sync_icon_with_theme")
        val OLED_PURE_BLACK = booleanPreferencesKey("oled_pure_black")
        val FEED_CARD_STYLE = stringPreferencesKey("feed_card_style")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val DOCK_BACKDROP_STYLE = stringPreferencesKey("dock_backdrop_style")
        val SHOW_NAV_BAR_LABELS = booleanPreferencesKey("show_nav_bar_labels")
        val HIGH_REFRESH_RATE = booleanPreferencesKey("high_refresh_rate")
        val AUTO_HIDE_BOTTOM_BAR_ON_SCROLL = booleanPreferencesKey("auto_hide_bottom_bar_on_scroll")
        val AUTO_HIDE_TOP_BAR_ON_SCROLL = booleanPreferencesKey("auto_hide_top_bar_on_scroll")
        val ARTICLE_FONT_SCALE = floatPreferencesKey("article_font_scale")
        val ENABLED_NEWS_TAB_IDS = stringPreferencesKey("enabled_news_tab_ids")
        val DATA_SAVER_NO_IMAGES = booleanPreferencesKey("data_saver_no_images")
        val LIVE_AUTO_REFRESH_SECONDS = intPreferencesKey("live_auto_refresh_seconds")
        val SHOW_MATCH_SCORES = booleanPreferencesKey("show_match_scores")
        val STRICT_ANTI_BETTING_FILTER = booleanPreferencesKey("strict_anti_betting_filter")
        val PRIMARY_TEAM_ID = stringPreferencesKey("primary_team_id")
        val PRIMARY_TEAM_NAME = stringPreferencesKey("primary_team_name")
        val PRIMARY_TEAM_LOGO_URL = stringPreferencesKey("primary_team_logo_url")
        val DATA_SOURCE_FEED_BASE_URL = stringPreferencesKey("data_source_feed_base_url")
        val DATA_SOURCE_STATS_BASE_URL = stringPreferencesKey("data_source_stats_base_url")
        val DATA_SOURCE_WEB_BASE_URL = stringPreferencesKey("data_source_web_base_url")
    }

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM

            val colorPalette = prefs[Keys.COLOR_PALETTE]
                ?.let { raw -> runCatching { AppColorPalette.valueOf(raw) }.getOrNull() }
                ?: AppColorPalette.CLAUDE_WARM

            val appIconStyle = prefs[Keys.APP_ICON_STYLE]
                ?.let { raw -> runCatching { AppIconStyle.valueOf(raw) }.getOrNull() }
                ?: AppIconStyle.SLATE

            val feedCardStyle = prefs[Keys.FEED_CARD_STYLE]
                ?.let { raw -> runCatching { FeedCardStyle.valueOf(raw) }.getOrNull() }
                ?: FeedCardStyle.SEAMLESS

            val listDensity = prefs[Keys.LIST_DENSITY]
                ?.let { raw -> runCatching { ListDensity.valueOf(raw) }.getOrNull() }
                ?: ListDensity.STANDARD

            val dockBackdropStyle = prefs[Keys.DOCK_BACKDROP_STYLE]
                ?.let { raw -> runCatching { DockBackdropStyle.valueOf(raw) }.getOrNull() }
                ?: DockBackdropStyle.FROSTED

            val fontScale = (prefs[Keys.ARTICLE_FONT_SCALE] ?: 1.0f)
                .coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)

            val enabledTabIds = prefs[Keys.ENABLED_NEWS_TAB_IDS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

            val rawDataSource = extractDataSourceEndpoints(prefs)
            val effectiveDataSource = if (rawDataSource.isConfigured) {
                rawDataSource
            } else {
                runCatching { dataSourceBackupStore?.read() }
                    .getOrNull()
                    ?.takeIf { it.isConfigured }
                    ?: rawDataSource
            }

            UserPreferences(
                themeMode = themeMode,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                colorPalette = colorPalette,
                appIconStyle = appIconStyle,
                autoSyncIconWithTheme = prefs[Keys.AUTO_SYNC_ICON_WITH_THEME] ?: true,
                oledPureBlack = prefs[Keys.OLED_PURE_BLACK] ?: false,
                feedCardStyle = feedCardStyle,
                listDensity = listDensity,
                dockBackdropStyle = dockBackdropStyle,
                showNavBarLabels = prefs[Keys.SHOW_NAV_BAR_LABELS] ?: true,
                highRefreshRate = prefs[Keys.HIGH_REFRESH_RATE] ?: true,
                autoHideBottomBarOnScroll = prefs[Keys.AUTO_HIDE_BOTTOM_BAR_ON_SCROLL] ?: true,
                articleFontScale = fontScale,
                enabledNewsTabIds = enabledTabIds,
                dataSaverNoImages = prefs[Keys.DATA_SAVER_NO_IMAGES] ?: false,
                liveAutoRefreshSeconds = (prefs[Keys.LIVE_AUTO_REFRESH_SECONDS] ?: 30).coerceIn(0, 300),
                showMatchScores = prefs[Keys.SHOW_MATCH_SCORES] ?: true,
                strictAntiBettingFilter = prefs[Keys.STRICT_ANTI_BETTING_FILTER] ?: true,
                primaryTeamId = prefs[Keys.PRIMARY_TEAM_ID]?.takeIf { it.isNotBlank() },
                primaryTeamName = prefs[Keys.PRIMARY_TEAM_NAME]?.takeIf { it.isNotBlank() },
                primaryTeamLogoUrl = prefs[Keys.PRIMARY_TEAM_LOGO_URL]?.takeIf { it.isNotBlank() },
                autoHideTopBarOnScroll = prefs[Keys.AUTO_HIDE_TOP_BAR_ON_SCROLL] ?: true,
                dataSourceFeedBaseUrl = effectiveDataSource.feedBaseUrl,
                dataSourceStatsBaseUrl = effectiveDataSource.statsBaseUrl,
                dataSourceWebBaseUrl = effectiveDataSource.webBaseUrl,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        dataStore.edit { it[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        dataStore.edit { it[Keys.APP_ICON_STYLE] = style.name }
    }

    suspend fun setAutoSyncIconWithTheme(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SYNC_ICON_WITH_THEME] = enabled }
    }

    suspend fun setOledPureBlack(enabled: Boolean) {
        dataStore.edit { it[Keys.OLED_PURE_BLACK] = enabled }
    }

    suspend fun setFeedCardStyle(style: FeedCardStyle) {
        dataStore.edit { it[Keys.FEED_CARD_STYLE] = style.name }
    }

    suspend fun setListDensity(density: ListDensity) {
        dataStore.edit { it[Keys.LIST_DENSITY] = density.name }
    }

    suspend fun setDockBackdropStyle(style: DockBackdropStyle) {
        dataStore.edit { it[Keys.DOCK_BACKDROP_STYLE] = style.name }
    }

    suspend fun setShowNavBarLabels(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_NAV_BAR_LABELS] = show }
    }

    suspend fun setHighRefreshRate(enabled: Boolean) {
        dataStore.edit { it[Keys.HIGH_REFRESH_RATE] = enabled }
    }

    suspend fun setAutoHideBottomBarOnScroll(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_HIDE_BOTTOM_BAR_ON_SCROLL] = enabled }
    }

    suspend fun setAutoHideTopBarOnScroll(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_HIDE_TOP_BAR_ON_SCROLL] = enabled }
    }

    suspend fun setArticleFontScale(scale: Float) {
        val clamped = scale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
        dataStore.edit { it[Keys.ARTICLE_FONT_SCALE] = clamped }
    }

    suspend fun setEnabledNewsTabIds(tabIds: List<String>) {
        val serialized = tabIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        dataStore.edit { it[Keys.ENABLED_NEWS_TAB_IDS] = serialized }
    }

    suspend fun setDataSaverNoImages(enabled: Boolean) {
        dataStore.edit { it[Keys.DATA_SAVER_NO_IMAGES] = enabled }
    }

    suspend fun setLiveAutoRefreshSeconds(seconds: Int) {
        dataStore.edit { it[Keys.LIVE_AUTO_REFRESH_SECONDS] = seconds.coerceIn(0, 300) }
    }

    suspend fun setShowMatchScores(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_MATCH_SCORES] = show }
    }

    suspend fun setStrictAntiBettingFilter(enabled: Boolean) {
        dataStore.edit { it[Keys.STRICT_ANTI_BETTING_FILTER] = enabled }
    }

    suspend fun setPrimaryTeam(
        teamId: String,
        teamName: String,
        teamLogoUrl: String? = null,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.PRIMARY_TEAM_ID] = teamId.trim()
            prefs[Keys.PRIMARY_TEAM_NAME] = teamName.trim()
            if (teamLogoUrl.isNullOrBlank()) {
                prefs.remove(Keys.PRIMARY_TEAM_LOGO_URL)
            } else {
                prefs[Keys.PRIMARY_TEAM_LOGO_URL] = teamLogoUrl.trim()
            }
        }
    }

    suspend fun clearPrimaryTeam() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.PRIMARY_TEAM_ID)
            prefs.remove(Keys.PRIMARY_TEAM_NAME)
            prefs.remove(Keys.PRIMARY_TEAM_LOGO_URL)
        }
    }

    suspend fun setDataSourceEndpoints(endpoints: DataSourceEndpoints) {
        val normalized = DataSourceEndpoints(
            feedBaseUrl = endpoints.feedBaseUrl.trim(),
            statsBaseUrl = endpoints.statsBaseUrl.trim(),
            webBaseUrl = endpoints.webBaseUrl.trim(),
        )
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                prefs[Keys.DATA_SOURCE_FEED_BASE_URL] = normalized.feedBaseUrl
                prefs[Keys.DATA_SOURCE_STATS_BASE_URL] = normalized.statsBaseUrl
                prefs[Keys.DATA_SOURCE_WEB_BASE_URL] = normalized.webBaseUrl
            }
            withContext(Dispatchers.IO) {
                runCatching {
                    if (normalized.isConfigured) {
                        dataSourceBackupStore?.write(normalized)
                    } else {
                        dataSourceBackupStore?.clear()
                    }
                }
            }
        }
    }

    suspend fun clearDataSourceEndpoints() {
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) {
                runCatching { dataSourceBackupStore?.clear() }
            }
            dataStore.edit { prefs ->
                prefs.remove(Keys.DATA_SOURCE_FEED_BASE_URL)
                prefs.remove(Keys.DATA_SOURCE_STATS_BASE_URL)
                prefs.remove(Keys.DATA_SOURCE_WEB_BASE_URL)
            }
        }
    }

    /**
     * Reconciles DataStore and [dataSourceBackupStore] during cold start / version upgrade:
     * - If DataStore has valid endpoints (e.g. upgraded from v1.2.0), backfills the backup mirror.
     * - If DataStore is empty/corrupted while the mirror has valid endpoints, restores them into DataStore.
     */
    suspend fun restoreOrSyncDataSourceEndpoints(): DataSourceEndpoints {
        val rawPrefs = runCatching {
            dataStore.data
                .catch { exception ->
                    if (exception is IOException) {
                        emit(emptyPreferences())
                    } else {
                        throw exception
                    }
                }
                .first()
        }.getOrDefault(emptyPreferences())

        val fromDataStore = extractDataSourceEndpoints(rawPrefs)
        val fromMirror = withContext(Dispatchers.IO) {
            runCatching { dataSourceBackupStore?.read() }.getOrNull()
        }

        return when {
            fromDataStore.isConfigured -> {
                if (fromMirror != fromDataStore) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { dataSourceBackupStore?.write(fromDataStore) }
                    }
                }
                fromDataStore
            }
            fromMirror != null && fromMirror.isConfigured -> {
                withContext(NonCancellable) {
                    runCatching {
                        dataStore.edit { prefs ->
                            prefs[Keys.DATA_SOURCE_FEED_BASE_URL] = fromMirror.feedBaseUrl
                            prefs[Keys.DATA_SOURCE_STATS_BASE_URL] = fromMirror.statsBaseUrl
                            prefs[Keys.DATA_SOURCE_WEB_BASE_URL] = fromMirror.webBaseUrl
                        }
                    }
                }
                fromMirror
            }
            else -> DataSourceEndpoints()
        }
    }

    suspend fun resetToDefaults(preserveDataSource: Boolean = true) {
        withContext(NonCancellable) {
            if (preserveDataSource) {
                dataStore.edit { prefs ->
                    val savedFeed = prefs[Keys.DATA_SOURCE_FEED_BASE_URL]
                    val savedStats = prefs[Keys.DATA_SOURCE_STATS_BASE_URL]
                    val savedWeb = prefs[Keys.DATA_SOURCE_WEB_BASE_URL]
                    prefs.clear()
                    if (!savedFeed.isNullOrBlank()) {
                        prefs[Keys.DATA_SOURCE_FEED_BASE_URL] = savedFeed
                    }
                    if (!savedStats.isNullOrBlank()) {
                        prefs[Keys.DATA_SOURCE_STATS_BASE_URL] = savedStats
                    }
                    if (!savedWeb.isNullOrBlank()) {
                        prefs[Keys.DATA_SOURCE_WEB_BASE_URL] = savedWeb
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { dataSourceBackupStore?.clear() }
                }
                dataStore.edit { it.clear() }
            }
        }
    }

    private fun extractDataSourceEndpoints(prefs: Preferences): DataSourceEndpoints =
        DataSourceEndpoints(
            feedBaseUrl = prefs[Keys.DATA_SOURCE_FEED_BASE_URL].orEmpty().trim(),
            statsBaseUrl = prefs[Keys.DATA_SOURCE_STATS_BASE_URL].orEmpty().trim(),
            webBaseUrl = prefs[Keys.DATA_SOURCE_WEB_BASE_URL].orEmpty().trim(),
        )

    companion object {
        fun create(context: Context): UserPreferencesRepository {
            val appContext = context.applicationContext
            return UserPreferencesRepository(
                dataStore = appContext.cleanGoalPreferencesDataStore,
                dataSourceBackupStore = FileDataSourceBackupStore.create(appContext),
            )
        }
    }
}

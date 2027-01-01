package com.cleangoal.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.DataSourceEndpoints
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.preferences.ListDensity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val cacheSizeBytes: Long = 0L,
    val isLoadingCacheSize: Boolean = true,
    val isClearingCache: Boolean = false,
    val cacheClearedMessage: String? = null,
    val statusMessage: String? = null,
) {
    val spoilerFreeMode: Boolean
        get() = !preferences.showMatchScores

    val formattedCacheSize: String
        get() = formatByteSize(cacheSizeBytes)

    companion object {
        const val MIN_SLIDER_FONT_SCALE = 0.85f
        const val MAX_SLIDER_FONT_SCALE = 1.35f
        val REFRESH_INTERVAL_OPTIONS = listOf(0, 15, 30, 60)

        fun formatByteSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            if (kb < 1.0) return "$bytes B"
            val mb = kb / 1024.0
            if (mb < 1.0) return String.format(Locale.US, "%.1f KB", kb)
            val gb = mb / 1024.0
            if (gb < 1.0) return String.format(Locale.US, "%.1f MB", mb)
            return String.format(Locale.US, "%.2f GB", gb)
        }
    }
}

private data class CacheState(
    val cacheSizeBytes: Long = 0L,
    val isLoadingCacheSize: Boolean = true,
    val isClearingCache: Boolean = false,
    val cacheClearedMessage: String? = null,
    val statusMessage: String? = null,
)

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val onEvictHttpCache: () -> Unit = {},
) : ViewModel() {

    private val cacheState = MutableStateFlow(CacheState())

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        cacheState,
    ) { prefs, cache ->
        SettingsUiState(
            preferences = prefs,
            cacheSizeBytes = cache.cacheSizeBytes,
            isLoadingCacheSize = cache.isLoadingCacheSize,
            isClearingCache = cache.isClearingCache,
            cacheClearedMessage = cache.cacheClearedMessage,
            statusMessage = cache.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    init {
        refreshCacheSize()
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColor(enabled)
        }
    }

    fun setColorPalette(palette: AppColorPalette) {
        viewModelScope.launch {
            preferencesRepository.setColorPalette(palette)
        }
    }

    fun setAppIconStyle(style: AppIconStyle) {
        viewModelScope.launch {
            preferencesRepository.setAppIconStyle(style)
            cacheState.update { it.copy(statusMessage = "桌面图标已设为「${style.displayName}」，离开应用后自动生效") }
        }
    }

    fun setAutoSyncIconWithTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSyncIconWithTheme(enabled)
        }
    }

    fun setFeedCardStyle(style: FeedCardStyle) {
        viewModelScope.launch {
            preferencesRepository.setFeedCardStyle(style)
        }
    }

    fun setListDensity(density: ListDensity) {
        viewModelScope.launch {
            preferencesRepository.setListDensity(density)
        }
    }

    fun setDockBackdropStyle(style: DockBackdropStyle) {
        viewModelScope.launch {
            preferencesRepository.setDockBackdropStyle(style)
        }
    }

    fun setShowNavBarLabels(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowNavBarLabels(show)
        }
    }

    fun consumeStatusMessage() {
        cacheState.update { it.copy(statusMessage = null) }
    }

    fun setOledPureBlack(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setOledPureBlack(enabled)
        }
    }

    fun setHighRefreshRate(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHighRefreshRate(enabled)
        }
    }

    fun setAutoHideBottomBarOnScroll(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoHideBottomBarOnScroll(enabled)
        }
    }

    fun setAutoHideTopBarOnScroll(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoHideTopBarOnScroll(enabled)
        }
    }

    fun setArticleFontScale(scale: Float) {
        val clamped = scale.coerceIn(
            SettingsUiState.MIN_SLIDER_FONT_SCALE,
            SettingsUiState.MAX_SLIDER_FONT_SCALE,
        )
        viewModelScope.launch {
            preferencesRepository.setArticleFontScale(clamped)
        }
    }

    fun setStrictAntiBettingFilter(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStrictAntiBettingFilter(enabled)
        }
    }

    suspend fun saveDataSourceEndpoints(
        feedRaw: String,
        statsRaw: String,
        webRaw: String,
    ): Result<DataSourceEndpoints> {
        val validated = DataSourceConfig.validateAndBuildEndpoints(
            feedRaw = feedRaw,
            statsRaw = statsRaw,
            webRaw = webRaw,
        )
        val endpoints = validated.getOrElse { return Result.failure(it) }

        return try {
            withContext(NonCancellable) {
                preferencesRepository.setDataSourceEndpoints(endpoints)
                DataSourceConfig.updateEndpoints(endpoints)
                withContext(Dispatchers.IO) {
                    runCatching { onEvictHttpCache() }
                }
                cacheState.update { it.copy(statusMessage = "数据源已保存并生效") }
            }
            Result.success(endpoints)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val detail = t.message?.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
            Result.failure(IllegalStateException("保存数据源配置失败，请重试$detail", t))
        }
    }

    suspend fun clearDataSourceEndpoints(): Result<Unit> {
        return try {
            withContext(NonCancellable) {
                preferencesRepository.clearDataSourceEndpoints()
                DataSourceConfig.clearEndpoints()
                withContext(Dispatchers.IO) {
                    runCatching { onEvictHttpCache() }
                }
                cacheState.update { it.copy(statusMessage = "已清空数据源配置") }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val detail = t.message?.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
            Result.failure(IllegalStateException("清空数据源配置失败，请重试$detail", t))
        }
    }

    fun setLiveAutoRefreshSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setLiveAutoRefreshSeconds(seconds)
        }
    }

    /**
     * Toggles default spoiler-free mode. When [enabled] is true, match scores are hidden by default.
     */
    fun setSpoilerFreeMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowMatchScores(!enabled)
        }
    }

    fun setDataSaverNoImages(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDataSaverNoImages(enabled)
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            cacheState.update { it.copy(isLoadingCacheSize = true) }
            val bytes = runCatching { userLibraryRepository.computeCacheSizeBytes() }.getOrDefault(0L)
            cacheState.update {
                it.copy(
                    cacheSizeBytes = bytes,
                    isLoadingCacheSize = false,
                )
            }
        }
    }

    fun clearCaches() {
        if (cacheState.value.isClearingCache) return
        viewModelScope.launch {
            cacheState.update { it.copy(isClearingCache = true) }
            runCatching { userLibraryRepository.clearCaches() }
            val updatedBytes = runCatching { userLibraryRepository.computeCacheSizeBytes() }.getOrDefault(0L)
            cacheState.update {
                it.copy(
                    cacheSizeBytes = updatedBytes,
                    isLoadingCacheSize = false,
                    isClearingCache = false,
                    cacheClearedMessage = "缓存已清理",
                )
            }
        }
    }

    fun consumeCacheClearedMessage() {
        cacheState.update { it.copy(cacheClearedMessage = null) }
    }

    companion object {
        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        onEvictHttpCache = {
                            runCatching { dataContainer.coreContainer.okHttpClient.cache?.evictAll() }
                        },
                    ) as T
                }
            }
    }
}

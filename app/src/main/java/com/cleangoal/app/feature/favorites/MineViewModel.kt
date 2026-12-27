package com.cleangoal.app.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class MineUiState(
    val primaryTeamId: String? = null,
    val primaryTeamName: String? = null,
    val primaryTeamLogoUrl: String? = null,
    val sessionPurifiedCount: Int = 0,
    val followedTeams: List<FavoriteEntity> = emptyList(),
    val bookmarkCount: Int = 0,
    val historyCount: Int = 0,
    val mutedKeywordCount: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val strictAntiBettingFilter: Boolean = true,
) {
    val hasPrimaryTeam: Boolean
        get() = !primaryTeamId.isNullOrBlank() && !primaryTeamName.isNullOrBlank()
}

private data class LibraryCounts(
    val followedTeams: List<FavoriteEntity> = emptyList(),
    val bookmarkCount: Int = 0,
    val historyCount: Int = 0,
    val mutedKeywordCount: Int = 0,
)

class MineViewModel(
    preferencesRepository: UserPreferencesRepository,
    userLibraryRepository: UserLibraryRepository,
    purifiedCountFlow: StateFlow<Int>,
) : ViewModel() {

    private val librarySummaryFlow = combine(
        userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_TEAM),
        userLibraryRepository.observeBookmarks(),
        userLibraryRepository.observeReadHistory(),
        userLibraryRepository.observeMutedKeywords(),
    ) { followedTeams, bookmarks, history, mutedKeywords ->
        LibraryCounts(
            followedTeams = followedTeams,
            bookmarkCount = bookmarks.size,
            historyCount = history.size,
            mutedKeywordCount = mutedKeywords.size,
        )
    }

    val uiState: StateFlow<MineUiState> = combine(
        preferencesRepository.preferences,
        purifiedCountFlow,
        librarySummaryFlow,
    ) { prefs, purifiedCount, counts ->
        MineUiState(
            primaryTeamId = prefs.primaryTeamId,
            primaryTeamName = prefs.primaryTeamName,
            primaryTeamLogoUrl = prefs.primaryTeamLogoUrl,
            sessionPurifiedCount = purifiedCount,
            followedTeams = counts.followedTeams,
            bookmarkCount = counts.bookmarkCount,
            historyCount = counts.historyCount,
            mutedKeywordCount = counts.mutedKeywordCount,
            themeMode = prefs.themeMode,
            strictAntiBettingFilter = prefs.strictAntiBettingFilter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MineUiState(sessionPurifiedCount = purifiedCountFlow.value),
    )

    companion object {
        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MineViewModel(
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        purifiedCountFlow = dataContainer.contentFilterEngine.sessionPurifiedCount,
                    ) as T
                }
            }
    }
}

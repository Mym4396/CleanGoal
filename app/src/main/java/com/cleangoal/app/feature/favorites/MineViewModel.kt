package com.cleangoal.app.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import com.cleangoal.app.feature.myteam.TeamCrestResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    private val preferencesRepository: UserPreferencesRepository,
    private val userLibraryRepository: UserLibraryRepository,
    purifiedCountFlow: StateFlow<Int>,
    entityRepository: EntityRepository? = null,
    private val crestResolver: TeamCrestResolver? = entityRepository?.let { TeamCrestResolver(it) },
) : ViewModel() {

    private val resolvedCrests = MutableStateFlow<Map<String, String>>(emptyMap())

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
        resolvedCrests,
    ) { prefs, purifiedCount, counts, crests ->
        MineUiState(
            primaryTeamId = prefs.primaryTeamId,
            primaryTeamName = prefs.primaryTeamName,
            primaryTeamLogoUrl = prefs.primaryTeamLogoUrl ?: prefs.primaryTeamId?.let { pid ->
                crests[pid] ?: crests[IdNormalizer.toPrefixedEntityId(pid)]
            },
            sessionPurifiedCount = purifiedCount,
            followedTeams = counts.followedTeams.map { fav ->
                if (fav.logoUrl.isNullOrBlank()) {
                    val logo = crests[fav.entityId] ?: crests[IdNormalizer.toPrefixedEntityId(fav.entityId)]
                    if (!logo.isNullOrBlank()) fav.copy(logoUrl = logo) else fav
                } else {
                    fav
                }
            },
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

    init {
        if (crestResolver != null) {
            startFollowedTeamCrestBackfill(crestResolver)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun startFollowedTeamCrestBackfill(resolver: TeamCrestResolver) {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_TEAM),
            ) { prefs, favorites ->
                val missingPrimaryId = prefs.primaryTeamId?.takeIf { prefs.primaryTeamLogoUrl.isNullOrBlank() }
                val missingPrimaryKey = missingPrimaryId?.let { it to prefs.primaryTeamName.orEmpty() }
                val missingFavKey = favorites
                    .filter { it.logoUrl.isNullOrBlank() }
                    .map { it.entityId to it.name }
                    .distinct()
                    .sortedBy { it.first }
                Triple(missingPrimaryKey to missingFavKey, prefs, favorites)
            }
                .distinctUntilChanged { old, new -> old.first == new.first }
                .collect { (_, prefs, favorites) ->
                    val missingFavs = favorites.filter { it.logoUrl.isNullOrBlank() }
                    val missingPrimaryId = prefs.primaryTeamId?.takeIf { prefs.primaryTeamLogoUrl.isNullOrBlank() }
                    val idsToResolve = (missingFavs.map { it.entityId } + listOfNotNull(missingPrimaryId)).distinct()
                    if (idsToResolve.isEmpty()) return@collect

                    val resolved = resolver.resolveLogos(idsToResolve)
                    if (resolved.isNotEmpty()) {
                        resolvedCrests.update { current -> current + resolved }
                    }

                    missingFavs.forEach { fav ->
                        val logo = resolved[fav.entityId]
                            ?: resolved[IdNormalizer.toPrefixedEntityId(fav.entityId)]
                        if (!logo.isNullOrBlank()) {
                            try {
                                userLibraryRepository.updateFavoriteLogo(
                                    type = FavoriteEntity.TYPE_TEAM,
                                    entityId = fav.entityId,
                                    logoUrl = logo,
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Throwable) {
                                // In-memory crests still apply when local persistence fails.
                            }
                        }
                    }

                    if (!missingPrimaryId.isNullOrBlank()) {
                        val primaryLogo = resolved[missingPrimaryId]
                            ?: resolved[IdNormalizer.toPrefixedEntityId(missingPrimaryId)]
                            ?: resolver.cachedLogo(missingPrimaryId)
                        if (!primaryLogo.isNullOrBlank()) {
                            val normalizedPrimaryId = IdNormalizer.toPrefixedEntityId(missingPrimaryId)
                            val primaryTeamName = prefs.primaryTeamName?.takeIf { it.isNotBlank() }
                                ?: favorites.firstOrNull { fav ->
                                    IdNormalizer.toPrefixedEntityId(fav.entityId) == normalizedPrimaryId
                                }?.name
                                ?: ""
                            try {
                                preferencesRepository.setPrimaryTeam(
                                    teamId = missingPrimaryId,
                                    teamName = primaryTeamName,
                                    teamLogoUrl = primaryLogo,
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Throwable) {
                                // Preference persistence failure should not break the screen.
                            }
                        }
                    }
                }
        }
    }

    companion object {
        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MineViewModel(
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        purifiedCountFlow = dataContainer.contentFilterEngine.sessionPurifiedCount,
                        entityRepository = dataContainer.entityRepository,
                    ) as T
                }
            }
    }
}

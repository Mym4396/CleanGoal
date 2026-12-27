package com.cleangoal.app.feature.entity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeamDetailUiState(
    val teamId: String,
    val profileState: UiState<TeamProfile> = UiState.Loading,
    val statsState: UiState<TeamStatisticSummary> = UiState.Loading,
    val scheduleState: UiState<List<MatchSummary>> = UiState.Loading,
    val squadState: UiState<List<TeamSquadGroup>> = UiState.Loading,
    val newsState: UiState<List<NewsArticle>> = UiState.Loading,
    val nextNewsPageUrl: String? = null,
    val isLoadingMoreNews: Boolean = false,
    val isPrimaryTeam: Boolean = false,
    val isFavorite: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    val profile: TeamProfile?
        get() = (profileState as? UiState.Success)?.data
}

class TeamDetailViewModel(
    private val teamId: String,
    private val entityRepository: EntityRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeamDetailUiState(teamId = teamId))
    val uiState: StateFlow<TeamDetailUiState> = _uiState.asStateFlow()

    private var rawNewsArticles: List<NewsArticle> = emptyList()
    private var mutedKeywords: Set<String> = emptySet()

    init {
        observePreferencesAndFavorites()
        loadAll(isRefresh = false)
    }

    private fun observePreferencesAndFavorites() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(isPrimaryTeam = prefs.primaryTeamId == teamId) }
            }
        }
        viewModelScope.launch {
            userLibraryRepository.observeIsFavorite(FavoriteEntity.TYPE_TEAM, teamId).collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }
        viewModelScope.launch {
            userLibraryRepository.observeMutedKeywords().collect { entities ->
                mutedKeywords = entities.mapTo(mutableSetOf()) { it.keyword.trim().lowercase() }
                if (rawNewsArticles.isNotEmpty()) {
                    applyMutedKeywordsToNews()
                }
            }
        }
    }

    fun togglePrimaryTeam() {
        val state = _uiState.value
        val profile = state.profile
        val teamName = profile?.name?.takeIf { it.isNotBlank() } ?: teamId
        val logoUrl = profile?.logoUrl
        viewModelScope.launch {
            if (state.isPrimaryTeam) {
                preferencesRepository.clearPrimaryTeam()
            } else {
                preferencesRepository.setPrimaryTeam(
                    teamId = teamId,
                    teamName = teamName,
                    teamLogoUrl = logoUrl,
                )
                if (!state.isFavorite) {
                    userLibraryRepository.toggleFavorite(
                        type = FavoriteEntity.TYPE_TEAM,
                        entityId = teamId,
                        name = teamName,
                        logoUrl = logoUrl,
                    )
                }
            }
        }
    }

    fun toggleFavorite() {
        val profile = _uiState.value.profile
        val teamName = profile?.name?.takeIf { it.isNotBlank() } ?: teamId
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                type = FavoriteEntity.TYPE_TEAM,
                entityId = teamId,
                name = teamName,
                logoUrl = profile?.logoUrl,
            )
        }
    }

    fun refresh() {
        loadAll(isRefresh = true)
    }

    fun retryProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(profileState = UiState.Loading) }
            fetchProfile()
        }
    }

    fun retryStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(statsState = UiState.Loading) }
            fetchStats()
        }
    }

    fun retrySchedule() {
        viewModelScope.launch {
            _uiState.update { it.copy(scheduleState = UiState.Loading) }
            fetchSchedule()
        }
    }

    fun retrySquad() {
        viewModelScope.launch {
            _uiState.update { it.copy(squadState = UiState.Loading) }
            fetchSquad()
        }
    }

    fun retryNews() {
        viewModelScope.launch {
            _uiState.update { it.copy(newsState = UiState.Loading) }
            fetchNews(nextPageUrl = null, append = false)
        }
    }

    fun loadMoreNews() {
        val state = _uiState.value
        val nextUrl = state.nextNewsPageUrl
        if (nextUrl.isNullOrBlank() || state.isLoadingMoreNews) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreNews = true) }
            fetchNews(nextPageUrl = nextUrl, append = true)
            _uiState.update { it.copy(isLoadingMoreNews = false) }
        }
    }

    private fun loadAll(isRefresh: Boolean) {
        viewModelScope.launch {
            if (isRefresh) {
                _uiState.update { it.copy(isRefreshing = true) }
            } else {
                _uiState.update {
                    it.copy(
                        profileState = UiState.Loading,
                        statsState = UiState.Loading,
                        scheduleState = UiState.Loading,
                        squadState = UiState.Loading,
                        newsState = UiState.Loading,
                    )
                }
            }

            val profileJob = async { fetchProfile(keepExistingOnError = isRefresh) }
            val statsJob = async { fetchStats(keepExistingOnError = isRefresh) }
            val scheduleJob = async { fetchSchedule(keepExistingOnError = isRefresh) }
            val squadJob = async { fetchSquad(keepExistingOnError = isRefresh) }
            val newsJob = async { fetchNews(nextPageUrl = null, append = false, keepExistingOnError = isRefresh) }

            profileJob.await()
            statsJob.await()
            scheduleJob.await()
            squadJob.await()
            newsJob.await()

            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun fetchProfile(keepExistingOnError: Boolean = false) {
        entityRepository.getTeamProfile(teamId).fold(
            onSuccess = { profile ->
                _uiState.update { it.copy(profileState = UiState.Success(profile)) }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.profileState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            profileState = UiState.Error(
                                message = error.localizedMessage ?: "加载球队信息失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchStats(keepExistingOnError: Boolean = false) {
        entityRepository.getTeamStatisticSummary(teamId).fold(
            onSuccess = { stats ->
                val hasData = stats.leagueRank != null ||
                    stats.points != null ||
                    stats.nearbyStandings.isNotEmpty() ||
                    stats.leaders.isNotEmpty()
                _uiState.update {
                    it.copy(
                        statsState = if (hasData) {
                            UiState.Success(stats)
                        } else {
                            UiState.Empty("暂无本赛季球队统计数据")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.statsState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            statsState = UiState.Error(
                                message = error.localizedMessage ?: "加载球队数据概览失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchSchedule(keepExistingOnError: Boolean = false) {
        entityRepository.getTeamSchedule(teamId).fold(
            onSuccess = { matches ->
                _uiState.update {
                    it.copy(
                        scheduleState = if (matches.isNotEmpty()) {
                            UiState.Success(matches)
                        } else {
                            UiState.Empty("暂无球队赛程")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.scheduleState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            scheduleState = UiState.Error(
                                message = error.localizedMessage ?: "加载球队赛程失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchSquad(keepExistingOnError: Boolean = false) {
        entityRepository.getTeamSquad(teamId).fold(
            onSuccess = { groups ->
                val nonEmpty = groups.filter { it.members.isNotEmpty() }
                _uiState.update {
                    it.copy(
                        squadState = if (nonEmpty.isNotEmpty()) {
                            UiState.Success(nonEmpty)
                        } else {
                            UiState.Empty("暂无一线队阵容数据")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.squadState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            squadState = UiState.Error(
                                message = error.localizedMessage ?: "加载球队阵容失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchNews(
        nextPageUrl: String?,
        append: Boolean,
        keepExistingOnError: Boolean = false,
    ) {
        entityRepository.getTeamNews(teamId, nextPageUrl).fold(
            onSuccess = { page ->
                rawNewsArticles = if (append) {
                    (rawNewsArticles + page.articles).distinctBy { it.id }
                } else {
                    page.articles.distinctBy { it.id }
                }
                _uiState.update { it.copy(nextNewsPageUrl = page.nextPageUrl) }
                applyMutedKeywordsToNews()
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!append) {
                    _uiState.update { state ->
                        if (keepExistingOnError && state.newsState is UiState.Success) {
                            state
                        } else {
                            state.copy(
                                newsState = UiState.Error(
                                    message = error.localizedMessage ?: "加载球队资讯失败",
                                    throwable = error,
                                ),
                            )
                        }
                    }
                }
            },
        )
    }

    private fun applyMutedKeywordsToNews() {
        val filtered = if (mutedKeywords.isEmpty()) {
            rawNewsArticles
        } else {
            rawNewsArticles.filterNot { article ->
                val text = "${article.title} ${article.description}".lowercase()
                mutedKeywords.any { kw -> kw.isNotEmpty() && text.contains(kw) }
            }
        }
        _uiState.update {
            it.copy(
                newsState = if (filtered.isNotEmpty()) {
                    UiState.Success(filtered)
                } else {
                    UiState.Empty("暂无球队资讯")
                },
            )
        }
    }
}

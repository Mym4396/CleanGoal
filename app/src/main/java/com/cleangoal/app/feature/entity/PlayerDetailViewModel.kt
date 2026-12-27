package com.cleangoal.app.feature.entity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerDetailUiState(
    val playerId: String,
    val profileState: UiState<PlayerProfile> = UiState.Loading,
    val seasonStatsState: UiState<List<PlayerSeasonStat>> = UiState.Loading,
    val newsState: UiState<List<NewsArticle>> = UiState.Loading,
    val nextNewsPageUrl: String? = null,
    val isLoadingMoreNews: Boolean = false,
    val isFavorite: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    val profile: PlayerProfile?
        get() = (profileState as? UiState.Success)?.data
}

class PlayerDetailViewModel(
    private val playerId: String,
    private val entityRepository: EntityRepository,
    private val userLibraryRepository: UserLibraryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerDetailUiState(playerId = playerId))
    val uiState: StateFlow<PlayerDetailUiState> = _uiState.asStateFlow()

    private var rawNewsArticles: List<NewsArticle> = emptyList()
    private var mutedKeywords: Set<String> = emptySet()

    init {
        observeFavoritesAndMutes()
        loadAll(isRefresh = false)
    }

    private fun observeFavoritesAndMutes() {
        viewModelScope.launch {
            userLibraryRepository.observeIsFavorite(FavoriteEntity.TYPE_PLAYER, playerId).collect { fav ->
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

    fun toggleFavorite() {
        val profile = _uiState.value.profile
        val name = profile?.name?.takeIf { it.isNotBlank() } ?: playerId
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                type = FavoriteEntity.TYPE_PLAYER,
                entityId = playerId,
                name = name,
                logoUrl = profile?.avatarUrl,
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

    fun retrySeasonStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(seasonStatsState = UiState.Loading) }
            fetchSeasonStats()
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
                        seasonStatsState = UiState.Loading,
                        newsState = UiState.Loading,
                    )
                }
            }

            val profileJob = async { fetchProfile(keepExistingOnError = isRefresh) }
            val statsJob = async { fetchSeasonStats(keepExistingOnError = isRefresh) }
            val newsJob = async { fetchNews(nextPageUrl = null, append = false, keepExistingOnError = isRefresh) }

            profileJob.await()
            statsJob.await()
            newsJob.await()

            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun fetchProfile(keepExistingOnError: Boolean = false) {
        entityRepository.getPlayerProfile(playerId).fold(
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
                                message = error.localizedMessage ?: "加载球员档案失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchSeasonStats(keepExistingOnError: Boolean = false) {
        entityRepository.getPlayerSeasonStats(playerId).fold(
            onSuccess = { stats ->
                _uiState.update {
                    it.copy(
                        seasonStatsState = if (stats.isNotEmpty()) {
                            UiState.Success(stats)
                        } else {
                            UiState.Empty("暂无生涯赛季数据")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.seasonStatsState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            seasonStatsState = UiState.Error(
                                message = error.localizedMessage ?: "加载赛季统计失败",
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
        entityRepository.getPlayerNews(playerId, nextPageUrl).fold(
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
                                    message = error.localizedMessage ?: "加载球员资讯失败",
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
                    UiState.Empty("暂无球员相关资讯")
                },
            )
        }
    }
}

package com.cleangoal.app.feature.matchdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.MatchRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MatchDetailUiState(
    val matchId: String,
    val situationState: UiState<MatchSituation> = UiState.Loading,
    val lineupsState: UiState<MatchLineups> = UiState.Loading,
    val analysisState: UiState<MatchAnalysis> = UiState.Loading,
    val highlightsState: UiState<MatchHighlights> = UiState.Loading,
    val relatedNewsState: UiState<List<NewsArticle>> = UiState.Loading,
    val isRefreshing: Boolean = false,
    val liveAutoRefreshSeconds: Int = 30,
) {
    val situation: MatchSituation?
        get() = (situationState as? UiState.Success)?.data
}

class MatchDetailViewModel(
    private val matchId: String,
    private val matchRepository: MatchRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchDetailUiState(matchId = matchId))
    val uiState: StateFlow<MatchDetailUiState> = _uiState.asStateFlow()

    private var isForegroundResumed: Boolean = true
    private var livePollJob: Job? = null
    private var relatedNewsLoadedForPair: Pair<String, String>? = null

    init {
        observePreferences()
        loadAll(isRefresh = false)
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                val changed = _uiState.value.liveAutoRefreshSeconds != prefs.liveAutoRefreshSeconds
                _uiState.update { it.copy(liveAutoRefreshSeconds = prefs.liveAutoRefreshSeconds) }
                if (changed) {
                    restartLivePollingIfNeeded()
                }
            }
        }
    }

    fun refresh() {
        loadAll(isRefresh = true)
    }

    fun retrySituation() {
        viewModelScope.launch {
            _uiState.update { it.copy(situationState = UiState.Loading) }
            fetchSituation()
            restartLivePollingIfNeeded()
        }
    }

    fun retryLineups() {
        viewModelScope.launch {
            _uiState.update { it.copy(lineupsState = UiState.Loading) }
            fetchLineups()
        }
    }

    fun retryAnalysis() {
        viewModelScope.launch {
            _uiState.update { it.copy(analysisState = UiState.Loading) }
            fetchAnalysis()
        }
    }

    fun retryHighlightsAndNews() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    highlightsState = UiState.Loading,
                    relatedNewsState = UiState.Loading,
                )
            }
            val highlightsDeferred = async { fetchHighlights() }
            val header = _uiState.value.situation?.header
            if (header != null) {
                relatedNewsLoadedForPair = null
                fetchRelatedNews(header.homeTeamId, header.awayTeamId)
            } else {
                _uiState.update { it.copy(relatedNewsState = UiState.Empty("暂无相关资讯")) }
            }
            highlightsDeferred.await()
        }
    }

    fun onLifecycleResumed(resumed: Boolean) {
        isForegroundResumed = resumed
        if (resumed) {
            restartLivePollingIfNeeded()
        } else {
            livePollJob?.cancel()
            livePollJob = null
        }
    }

    private fun loadAll(isRefresh: Boolean) {
        viewModelScope.launch {
            if (isRefresh) {
                _uiState.update { it.copy(isRefreshing = true) }
            } else {
                _uiState.update {
                    it.copy(
                        situationState = UiState.Loading,
                        lineupsState = UiState.Loading,
                        analysisState = UiState.Loading,
                        highlightsState = UiState.Loading,
                        relatedNewsState = UiState.Loading,
                    )
                }
            }

            val situationJob = async { fetchSituation(keepExistingOnError = isRefresh) }
            val lineupsJob = async { fetchLineups(keepExistingOnError = isRefresh) }
            val analysisJob = async { fetchAnalysis(keepExistingOnError = isRefresh) }
            val highlightsJob = async { fetchHighlights(keepExistingOnError = isRefresh) }

            situationJob.await()
            val header = _uiState.value.situation?.header
            if (header != null) {
                if (isRefresh) {
                    relatedNewsLoadedForPair = null
                }
                fetchRelatedNews(header.homeTeamId, header.awayTeamId)
            } else if (!isRefresh) {
                _uiState.update { it.copy(relatedNewsState = UiState.Empty("暂无相关资讯")) }
            }

            lineupsJob.await()
            analysisJob.await()
            highlightsJob.await()

            _uiState.update { it.copy(isRefreshing = false) }
            restartLivePollingIfNeeded()
        }
    }

    private suspend fun fetchSituation(keepExistingOnError: Boolean = false) {
        matchRepository.getMatchSituation(matchId).fold(
            onSuccess = { situation ->
                _uiState.update { it.copy(situationState = UiState.Success(situation)) }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.situationState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            situationState = UiState.Error(
                                message = error.localizedMessage ?: "加载比赛赛况失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchLineups(keepExistingOnError: Boolean = false) {
        matchRepository.getMatchLineups(matchId).fold(
            onSuccess = { lineups ->
                val hasAny = lineups.homeStarters.isNotEmpty() ||
                    lineups.awayStarters.isNotEmpty() ||
                    lineups.homeSubs.isNotEmpty() ||
                    lineups.awaySubs.isNotEmpty()
                _uiState.update {
                    it.copy(
                        lineupsState = if (hasAny) {
                            UiState.Success(lineups)
                        } else {
                            UiState.Empty("首发阵容通常于赛前 1 小时公布")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.lineupsState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            lineupsState = UiState.Error(
                                message = error.localizedMessage ?: "加载阵容失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchAnalysis(keepExistingOnError: Boolean = false) {
        matchRepository.getMatchAnalysis(matchId).fold(
            onSuccess = { analysis ->
                val hasData = analysis.h2hSummary != null ||
                    analysis.h2hMatches.isNotEmpty() ||
                    analysis.homeRecentMatches.isNotEmpty() ||
                    analysis.awayRecentMatches.isNotEmpty() ||
                    analysis.homeSidelines.isNotEmpty() ||
                    analysis.awaySidelines.isNotEmpty()
                _uiState.update {
                    it.copy(
                        analysisState = if (hasData) {
                            UiState.Success(analysis)
                        } else {
                            UiState.Empty("暂无对赛与伤停数据")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.analysisState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            analysisState = UiState.Error(
                                message = error.localizedMessage ?: "加载赛事分析失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchHighlights(keepExistingOnError: Boolean = false) {
        matchRepository.getMatchHighlights(matchId).fold(
            onSuccess = { highlights ->
                val hasMedia = !highlights.videoUrl.isNullOrBlank() ||
                    !highlights.summaryText.isNullOrBlank() ||
                    highlights.gifUrls.isNotEmpty()
                _uiState.update {
                    it.copy(
                        highlightsState = if (hasMedia) {
                            UiState.Success(highlights)
                        } else {
                            UiState.Empty("暂无比赛集锦")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { state ->
                    if (keepExistingOnError && state.highlightsState is UiState.Success) {
                        state
                    } else {
                        state.copy(
                            highlightsState = UiState.Empty("暂无比赛集锦"),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchRelatedNews(homeTeamId: String, awayTeamId: String) {
        val pair = homeTeamId to awayTeamId
        if (pair == relatedNewsLoadedForPair && _uiState.value.relatedNewsState is UiState.Success) {
            return
        }
        relatedNewsLoadedForPair = pair
        matchRepository.getMatchRelatedNews(homeTeamId, awayTeamId).fold(
            onSuccess = { articles ->
                _uiState.update {
                    it.copy(
                        relatedNewsState = if (articles.isNotEmpty()) {
                            UiState.Success(articles)
                        } else {
                            UiState.Empty("暂无相关球队资讯")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update {
                    it.copy(
                        relatedNewsState = UiState.Error(
                            message = error.localizedMessage ?: "加载相关资讯失败",
                            throwable = error,
                        ),
                    )
                }
            },
        )
    }

    private fun restartLivePollingIfNeeded() {
        livePollJob?.cancel()
        livePollJob = null

        val state = _uiState.value
        val status = state.situation?.header?.status
        val intervalSec = state.liveAutoRefreshSeconds
        if (!isForegroundResumed || status != MatchStatus.PLAYING || intervalSec <= 0) {
            return
        }

        livePollJob = viewModelScope.launch(ioDispatcher) {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (!isForegroundResumed) break
                fetchSituation(keepExistingOnError = true)
                val updatedStatus = _uiState.value.situation?.header?.status
                if (updatedStatus != MatchStatus.PLAYING) {
                    break
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        livePollJob?.cancel()
    }
}

package com.cleangoal.app.feature.competition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.SeasonItem
import com.cleangoal.app.domain.repository.CompetitionRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pure page-index math for flattened (competitions × 4 sub-tabs) chained HorizontalPager. */
object CompetitionPagerMath {
    const val SUB_TAB_COUNT = 4

    fun totalPages(competitionCount: Int): Int = competitionCount.coerceAtLeast(1) * SUB_TAB_COUNT

    fun competitionIndex(flatPage: Int, competitionCount: Int): Int {
        if (competitionCount <= 0) return 0
        return (flatPage / SUB_TAB_COUNT).coerceIn(0, competitionCount - 1)
    }

    fun subTabIndex(flatPage: Int): Int =
        ((flatPage % SUB_TAB_COUNT) + SUB_TAB_COUNT) % SUB_TAB_COUNT

    fun flatPageFor(competitionIndex: Int, subTabIndex: Int): Int =
        competitionIndex.coerceAtLeast(0) * SUB_TAB_COUNT + subTabIndex.coerceIn(0, SUB_TAB_COUNT - 1)
}

data class CompetitionPageData(
    val competitionId: String,
    val seasons: List<SeasonItem> = emptyList(),
    val selectedSeasonId: String = "",
    val standingsState: UiState<CompetitionStandings> = UiState.Loading,
    val goalsRankingState: UiState<List<PlayerRankingRow>> = UiState.Loading,
    val assistsRankingState: UiState<List<PlayerRankingRow>> = UiState.Loading,
    val scheduleState: UiState<CompetitionSchedule> = UiState.Loading,
    val isSwitchingRound: Boolean = false,
)

data class CompetitionUiState(
    val competitions: List<CompetitionMenuItem> = emptyList(),
    val selectedCompetitionId: String = "",
    val selectedCompetitionName: String = "",
    val selectedCompetitionLogo: String? = null,
    val seasons: List<SeasonItem> = emptyList(),
    val selectedSeasonId: String = "",
    val isCurrentFavorite: Boolean = false,
    val favoriteCompetitionIds: Set<String> = emptySet(),
    val standingsState: UiState<CompetitionStandings> = UiState.Loading,
    val goalsRankingState: UiState<List<PlayerRankingRow>> = UiState.Loading,
    val assistsRankingState: UiState<List<PlayerRankingRow>> = UiState.Loading,
    val scheduleState: UiState<CompetitionSchedule> = UiState.Loading,
    val isSwitchingRound: Boolean = false,
    val isRefreshing: Boolean = false,
    val competitionPages: Map<String, CompetitionPageData> = emptyMap(),
) {
    val selectedSeasonName: String
        get() = seasons.firstOrNull { it.seasonId == selectedSeasonId }?.seasonName.orEmpty()
}

class CompetitionViewModel(
    private val initialCompetitionId: String?,
    private val initialCompetitionName: String?,
    private val competitionRepository: CompetitionRepository,
    private val userLibraryRepository: UserLibraryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CompetitionUiState(
            selectedCompetitionId = initialCompetitionId.orEmpty(),
            selectedCompetitionName = initialCompetitionName.orEmpty(),
        ),
    )
    val uiState: StateFlow<CompetitionUiState> = _uiState.asStateFlow()

    private var rawCompetitions: List<CompetitionMenuItem> = emptyList()
    private val competitionJobs = mutableMapOf<String, Job>()
    private val roundJobs = mutableMapOf<String, Job>()

    init {
        observeFavoriteCompetitions()
        loadCompetitionsAndInitialData()
    }

    private fun observeFavoriteCompetitions() {
        viewModelScope.launch {
            userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_COMPETITION)
                .collect { favorites ->
                    val favIds = favorites.mapTo(mutableSetOf()) { it.entityId }
                    _uiState.update { state ->
                        val sortedComps = sortCompetitionsWithFavoritesFirst(rawCompetitions, favIds)
                        state.copy(
                            competitions = sortedComps,
                            favoriteCompetitionIds = favIds,
                            isCurrentFavorite = state.selectedCompetitionId in favIds,
                        )
                    }
                }
        }
    }

    private fun loadCompetitionsAndInitialData() {
        viewModelScope.launch {
            val fetched = competitionRepository.getCleanCompetitions()
                .getOrElse { fallbackCompetitions() }
                .ifEmpty { fallbackCompetitions() }

            rawCompetitions = fetched
            val favIds = _uiState.value.favoriteCompetitionIds
            val sorted = sortCompetitionsWithFavoritesFirst(fetched, favIds)

            val initialItem = if (!initialCompetitionId.isNullOrBlank()) {
                sorted.firstOrNull { it.competitionId == initialCompetitionId }
                    ?: CompetitionMenuItem(
                        competitionId = initialCompetitionId,
                        name = initialCompetitionName?.takeIf { it.isNotBlank() } ?: "赛事数据",
                        currentSeasonId = "",
                    )
            } else {
                sorted.first()
            }

            _uiState.update {
                it.copy(
                    competitions = sorted,
                    selectedCompetitionId = initialItem.competitionId,
                    selectedCompetitionName = initialItem.name,
                    selectedCompetitionLogo = initialItem.logoUrl,
                    isCurrentFavorite = initialItem.competitionId in favIds,
                )
            }

            loadCompetitionSeasonsAndContent(
                competitionId = initialItem.competitionId,
                preferredSeasonId = initialItem.currentSeasonId,
                isRefresh = false,
            )
        }
    }

    /**
     * Preloads a competition into [CompetitionUiState.competitionPages] if it hasn't been fetched
     * yet or isn't currently loading, enabling instant flicker-free chained swiping.
     */
    fun ensureCompetitionLoaded(competitionId: String) {
        if (competitionId.isBlank()) return
        val existingJob = competitionJobs[competitionId]
        if (existingJob?.isActive == true) return
        val existingPage = _uiState.value.competitionPages[competitionId]
        if (existingPage != null && existingPage.selectedSeasonId.isNotBlank()) return

        val preferredSeasonId = _uiState.value.competitions
            .firstOrNull { it.competitionId == competitionId }
            ?.currentSeasonId
            .orEmpty()
        loadCompetitionSeasonsAndContent(
            competitionId = competitionId,
            preferredSeasonId = preferredSeasonId,
            isRefresh = false,
        )
    }

    fun selectCompetition(competitionId: String) {
        if (competitionId == _uiState.value.selectedCompetitionId) return
        val item = _uiState.value.competitions.firstOrNull { it.competitionId == competitionId } ?: return
        val cached = _uiState.value.competitionPages[competitionId]

        _uiState.update { state ->
            val base = state.copy(
                selectedCompetitionId = item.competitionId,
                selectedCompetitionName = item.name,
                selectedCompetitionLogo = item.logoUrl,
                isCurrentFavorite = item.competitionId in state.favoriteCompetitionIds,
            )
            if (cached != null) {
                base.mirrorPage(cached)
            } else {
                base.copy(
                    seasons = emptyList(),
                    selectedSeasonId = "",
                    standingsState = UiState.Loading,
                    goalsRankingState = UiState.Loading,
                    assistsRankingState = UiState.Loading,
                    scheduleState = UiState.Loading,
                    isSwitchingRound = false,
                )
            }
        }

        val hasActiveJob = competitionJobs[competitionId]?.isActive == true
        val needsLoad = cached == null || (cached.selectedSeasonId.isBlank() && !hasActiveJob)
        if (needsLoad) {
            loadCompetitionSeasonsAndContent(
                competitionId = item.competitionId,
                preferredSeasonId = item.currentSeasonId,
                isRefresh = false,
            )
        }
    }

    fun selectSeason(seasonId: String) {
        if (seasonId == _uiState.value.selectedSeasonId || seasonId.isBlank()) return
        val compId = _uiState.value.selectedCompetitionId
        updateCompetitionPage(compId) { it.copy(selectedSeasonId = seasonId) }
        loadAllTabsForSeason(compId, seasonId, isRefresh = false)
    }

    fun selectScheduleRound(roundIndex: Int) {
        selectScheduleRoundFor(_uiState.value.selectedCompetitionId, roundIndex)
    }

    fun selectScheduleRoundFor(competitionId: String, roundIndex: Int) {
        val page = _uiState.value.competitionPages[competitionId] ?: return
        val currentSchedule = (page.scheduleState as? UiState.Success)?.data ?: return
        val targetRound = currentSchedule.rounds.getOrNull(roundIndex) ?: return
        val seasonId = page.selectedSeasonId
        if (seasonId.isBlank()) return

        roundJobs[competitionId]?.cancel()
        roundJobs[competitionId] = viewModelScope.launch {
            updateCompetitionPage(competitionId) { it.copy(isSwitchingRound = true) }
            competitionRepository.getSchedule(
                seasonId = seasonId,
                roundId = targetRound.roundId,
                gameweek = targetRound.gameweek,
            ).fold(
                onSuccess = { schedule ->
                    val normalized = schedule.copy(
                        rounds = schedule.rounds.ifEmpty { currentSchedule.rounds },
                        selectedRoundIndex = roundIndex,
                    )
                    updateCompetitionPage(competitionId) {
                        it.copy(
                            isSwitchingRound = false,
                            scheduleState = UiState.Success(normalized),
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    updateCompetitionPage(competitionId) { it.copy(isSwitchingRound = false) }
                },
            )
        }
    }

    fun toggleFavoriteCurrentCompetition() {
        val state = _uiState.value
        if (state.selectedCompetitionId.isBlank()) return
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                type = FavoriteEntity.TYPE_COMPETITION,
                entityId = state.selectedCompetitionId,
                name = state.selectedCompetitionName.ifBlank { state.selectedCompetitionId },
                logoUrl = state.selectedCompetitionLogo,
            )
        }
    }

    fun refresh() {
        val state = _uiState.value
        if (state.selectedCompetitionId.isBlank()) {
            loadCompetitionsAndInitialData()
            return
        }
        if (state.selectedSeasonId.isBlank()) {
            loadCompetitionSeasonsAndContent(
                competitionId = state.selectedCompetitionId,
                preferredSeasonId = "",
                isRefresh = true,
            )
        } else {
            loadAllTabsForSeason(
                competitionId = state.selectedCompetitionId,
                seasonId = state.selectedSeasonId,
                isRefresh = true,
            )
        }
    }

    fun reloadForDataSourceChange() {
        competitionJobs.values.forEach { it.cancel() }
        competitionJobs.clear()
        roundJobs.values.forEach { it.cancel() }
        roundJobs.clear()
        _uiState.update {
            it.copy(
                competitionPages = emptyMap(),
                seasons = emptyList(),
                selectedSeasonId = "",
                standingsState = UiState.Loading,
                goalsRankingState = UiState.Loading,
                assistsRankingState = UiState.Loading,
                scheduleState = UiState.Loading,
                isSwitchingRound = false,
            )
        }
        loadCompetitionsAndInitialData()
    }

    fun retryStandings() = retryStandingsFor(_uiState.value.selectedCompetitionId)

    fun retryStandingsFor(competitionId: String) {
        val page = _uiState.value.competitionPages[competitionId]
        val seasonId = page?.selectedSeasonId.orEmpty()
        if (competitionId.isBlank() || seasonId.isBlank()) {
            if (competitionId == _uiState.value.selectedCompetitionId) refresh()
            else ensureCompetitionLoaded(competitionId)
            return
        }
        viewModelScope.launch {
            updateCompetitionPage(competitionId) { it.copy(standingsState = UiState.Loading) }
            fetchStandings(competitionId, seasonId)
        }
    }

    fun retryGoalsRanking() = retryGoalsRankingFor(_uiState.value.selectedCompetitionId)

    fun retryGoalsRankingFor(competitionId: String) {
        val seasonId = _uiState.value.competitionPages[competitionId]?.selectedSeasonId.orEmpty()
        if (seasonId.isBlank()) {
            if (competitionId == _uiState.value.selectedCompetitionId) refresh()
            else ensureCompetitionLoaded(competitionId)
            return
        }
        viewModelScope.launch {
            updateCompetitionPage(competitionId) { it.copy(goalsRankingState = UiState.Loading) }
            fetchPlayerRanking(competitionId, seasonId, type = "goals")
        }
    }

    fun retryAssistsRanking() = retryAssistsRankingFor(_uiState.value.selectedCompetitionId)

    fun retryAssistsRankingFor(competitionId: String) {
        val seasonId = _uiState.value.competitionPages[competitionId]?.selectedSeasonId.orEmpty()
        if (seasonId.isBlank()) {
            if (competitionId == _uiState.value.selectedCompetitionId) refresh()
            else ensureCompetitionLoaded(competitionId)
            return
        }
        viewModelScope.launch {
            updateCompetitionPage(competitionId) { it.copy(assistsRankingState = UiState.Loading) }
            fetchPlayerRanking(competitionId, seasonId, type = "assists")
        }
    }

    fun retrySchedule() = retryScheduleFor(_uiState.value.selectedCompetitionId)

    fun retryScheduleFor(competitionId: String) {
        val seasonId = _uiState.value.competitionPages[competitionId]?.selectedSeasonId.orEmpty()
        if (seasonId.isBlank()) {
            if (competitionId == _uiState.value.selectedCompetitionId) refresh()
            else ensureCompetitionLoaded(competitionId)
            return
        }
        viewModelScope.launch {
            updateCompetitionPage(competitionId) { it.copy(scheduleState = UiState.Loading) }
            fetchSchedule(competitionId, seasonId)
        }
    }

    private fun loadCompetitionSeasonsAndContent(
        competitionId: String,
        preferredSeasonId: String,
        isRefresh: Boolean,
    ) {
        competitionJobs[competitionId]?.cancel()
        competitionJobs[competitionId] = viewModelScope.launch {
            if (isRefresh && competitionId == _uiState.value.selectedCompetitionId) {
                _uiState.update { it.copy(isRefreshing = true) }
            } else {
                updateCompetitionPage(competitionId) {
                    it.copy(
                        standingsState = UiState.Loading,
                        goalsRankingState = UiState.Loading,
                        assistsRankingState = UiState.Loading,
                        scheduleState = UiState.Loading,
                    )
                }
            }

            val seasons = competitionRepository.getSeasons(competitionId)
                .getOrElse { emptyList() }

            val resolvedSeasonId = when {
                preferredSeasonId.isNotBlank() && (seasons.isEmpty() || seasons.any { it.seasonId == preferredSeasonId }) ->
                    preferredSeasonId
                seasons.isNotEmpty() -> seasons.first().seasonId
                else -> preferredSeasonId
            }

            updateCompetitionPage(competitionId) {
                it.copy(
                    seasons = seasons,
                    selectedSeasonId = resolvedSeasonId,
                )
            }

            if (resolvedSeasonId.isBlank()) {
                updateCompetitionPage(competitionId) {
                    it.copy(
                        standingsState = UiState.Error("获取赛季信息失败，请重试"),
                        goalsRankingState = UiState.Empty("暂无射手榜数据"),
                        assistsRankingState = UiState.Empty("暂无助攻榜数据"),
                        scheduleState = UiState.Empty("暂无赛程数据"),
                    )
                }
                if (competitionId == _uiState.value.selectedCompetitionId) {
                    _uiState.update { it.copy(isRefreshing = false) }
                }
                return@launch
            }

            fetchAllSeasonTabs(competitionId, resolvedSeasonId, keepExistingOnError = isRefresh)
            if (competitionId == _uiState.value.selectedCompetitionId) {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun loadAllTabsForSeason(
        competitionId: String,
        seasonId: String,
        isRefresh: Boolean,
    ) {
        competitionJobs[competitionId]?.cancel()
        competitionJobs[competitionId] = viewModelScope.launch {
            if (isRefresh && competitionId == _uiState.value.selectedCompetitionId) {
                _uiState.update { it.copy(isRefreshing = true) }
            } else {
                updateCompetitionPage(competitionId) {
                    it.copy(
                        standingsState = UiState.Loading,
                        goalsRankingState = UiState.Loading,
                        assistsRankingState = UiState.Loading,
                        scheduleState = UiState.Loading,
                    )
                }
            }
            fetchAllSeasonTabs(competitionId, seasonId, keepExistingOnError = isRefresh)
            if (competitionId == _uiState.value.selectedCompetitionId) {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun fetchAllSeasonTabs(
        competitionId: String,
        seasonId: String,
        keepExistingOnError: Boolean,
    ) = coroutineScope {
        val standingsDeferred = async { fetchStandings(competitionId, seasonId, keepExistingOnError) }
        val goalsDeferred = async { fetchPlayerRanking(competitionId, seasonId, "goals", keepExistingOnError) }
        val assistsDeferred = async { fetchPlayerRanking(competitionId, seasonId, "assists", keepExistingOnError) }
        val scheduleDeferred = async { fetchSchedule(competitionId, seasonId, keepExistingOnError) }
        standingsDeferred.await()
        goalsDeferred.await()
        assistsDeferred.await()
        scheduleDeferred.await()
    }

    private suspend fun fetchStandings(
        competitionId: String,
        seasonId: String,
        keepExistingOnError: Boolean = false,
    ) {
        competitionRepository.getStandings(competitionId, seasonId).fold(
            onSuccess = { standings ->
                val hasRows = standings.groups.any { it.rows.isNotEmpty() }
                updateCompetitionPage(competitionId) {
                    it.copy(
                        standingsState = if (hasRows) {
                            UiState.Success(standings)
                        } else {
                            UiState.Empty("当前赛季暂无积分榜数据")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                updateCompetitionPage(competitionId) { page ->
                    if (keepExistingOnError && page.standingsState is UiState.Success) {
                        page
                    } else {
                        page.copy(
                            standingsState = UiState.Error(
                                message = error.localizedMessage ?: "加载积分榜失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchPlayerRanking(
        competitionId: String,
        seasonId: String,
        type: String,
        keepExistingOnError: Boolean = false,
    ) {
        competitionRepository.getPlayerRankings(seasonId, type).fold(
            onSuccess = { rows ->
                val newState: UiState<List<PlayerRankingRow>> = if (rows.isNotEmpty()) {
                    UiState.Success(rows)
                } else {
                    UiState.Empty(if (type == "goals") "当前赛季暂无射手榜数据" else "当前赛季暂无助攻榜数据")
                }
                updateCompetitionPage(competitionId) { page ->
                    if (type == "goals") {
                        page.copy(goalsRankingState = newState)
                    } else {
                        page.copy(assistsRankingState = newState)
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                val errState = UiState.Error(
                    message = error.localizedMessage ?: "加载球员榜失败",
                    throwable = error,
                )
                updateCompetitionPage(competitionId) { page ->
                    if (type == "goals") {
                        if (keepExistingOnError && page.goalsRankingState is UiState.Success) page
                        else page.copy(goalsRankingState = errState)
                    } else {
                        if (keepExistingOnError && page.assistsRankingState is UiState.Success) page
                        else page.copy(assistsRankingState = errState)
                    }
                }
            },
        )
    }

    private suspend fun fetchSchedule(
        competitionId: String,
        seasonId: String,
        keepExistingOnError: Boolean = false,
    ) {
        competitionRepository.getSchedule(seasonId).fold(
            onSuccess = { schedule ->
                val hasData = schedule.rounds.isNotEmpty() || schedule.matches.isNotEmpty()
                updateCompetitionPage(competitionId) {
                    it.copy(
                        scheduleState = if (hasData) {
                            UiState.Success(schedule)
                        } else {
                            UiState.Empty("当前赛季暂无赛程安排")
                        },
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                updateCompetitionPage(competitionId) { page ->
                    if (keepExistingOnError && page.scheduleState is UiState.Success) {
                        page
                    } else {
                        page.copy(
                            scheduleState = UiState.Error(
                                message = error.localizedMessage ?: "加载赛程失败",
                                throwable = error,
                            ),
                        )
                    }
                }
            },
        )
    }

    private fun updateCompetitionPage(
        competitionId: String,
        transform: (CompetitionPageData) -> CompetitionPageData,
    ) {
        if (competitionId.isBlank()) return
        _uiState.update { state ->
            val current = state.competitionPages[competitionId]
                ?: CompetitionPageData(competitionId = competitionId)
            val updated = transform(current)
            val newMap = state.competitionPages + (competitionId to updated)
            val withMap = state.copy(competitionPages = newMap)
            if (competitionId == state.selectedCompetitionId) {
                withMap.mirrorPage(updated)
            } else {
                withMap
            }
        }
    }

    private fun CompetitionUiState.mirrorPage(page: CompetitionPageData): CompetitionUiState = copy(
        seasons = page.seasons,
        selectedSeasonId = page.selectedSeasonId,
        standingsState = page.standingsState,
        goalsRankingState = page.goalsRankingState,
        assistsRankingState = page.assistsRankingState,
        scheduleState = page.scheduleState,
        isSwitchingRound = page.isSwitchingRound,
    )

    companion object {
        fun sortCompetitionsWithFavoritesFirst(
            competitions: List<CompetitionMenuItem>,
            favoriteIds: Set<String>,
        ): List<CompetitionMenuItem> {
            if (favoriteIds.isEmpty()) return competitions
            val (favs, rest) = competitions.partition { it.competitionId in favoriteIds }
            return favs + rest
        }

        fun fallbackCompetitions(): List<CompetitionMenuItem> = listOf(
            CompetitionMenuItem(competitionId = "4", name = "英超", currentSeasonId = "27502"),
            CompetitionMenuItem(competitionId = "3", name = "西甲", currentSeasonId = ""),
            CompetitionMenuItem(competitionId = "9", name = "意甲", currentSeasonId = ""),
            CompetitionMenuItem(competitionId = "5", name = "德甲", currentSeasonId = ""),
            CompetitionMenuItem(competitionId = "12", name = "法甲", currentSeasonId = ""),
            CompetitionMenuItem(competitionId = "6", name = "欧冠", currentSeasonId = ""),
            CompetitionMenuItem(competitionId = "43", name = "中超", currentSeasonId = ""),
        )
    }
}

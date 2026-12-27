package com.cleangoal.app.feature.myteam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

enum class MyTeamSubTab(val label: String) {
    NEWS("主队资讯"),
    SCHEDULE("主队赛程"),
    DATA_SQUAD("数据与阵容"),
}

enum class FormResult(val label: String) {
    WIN("胜"),
    DRAW("平"),
    LOSS("负"),
}

data class RecentFormItem(
    val match: MatchSummary,
    val result: FormResult,
    val opponentName: String,
    val opponentLogo: String?,
    val scoreDisplay: String,
    val isHome: Boolean,
)

data class MyTeamUiState(
    val isLoadingPreferences: Boolean = true,
    val primaryTeamId: String? = null,
    val primaryTeamName: String? = null,
    val primaryTeamLogoUrl: String? = null,
    val showMatchScores: Boolean = true,
    val followedTeams: List<FavoriteEntity> = emptyList(),
    val popularClubs: List<PopularClubPreset> = emptyList(),
    val selectedLeagueFilter: String = LEAGUE_FILTER_ALL,
    val searchQuery: String = "",
    val isSearchingTeams: Boolean = false,
    val searchResults: List<SearchTeamItem> = emptyList(),
    val searchError: String? = null,
    val isSwitcherOpen: Boolean = false,
    val selectedSubTab: MyTeamSubTab = MyTeamSubTab.NEWS,
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hubError: String? = null,
    val teamProfile: TeamProfile? = null,
    val statisticSummary: TeamStatisticSummary? = null,
    val nextOrLiveMatch: MatchSummary? = null,
    val recentForm: List<RecentFormItem> = emptyList(),
    val upcomingMatches: List<MatchSummary> = emptyList(),
    val recentMatches: List<MatchSummary> = emptyList(),
    val squadGroups: List<TeamSquadGroup> = emptyList(),
    val newsArticles: List<NewsArticle> = emptyList(),
    val newsNextPageUrl: String? = null,
    val isLoadingMoreNews: Boolean = false,
    val newsError: String? = null,
) {
    val hasPrimaryTeam: Boolean
        get() = !primaryTeamId.isNullOrBlank() && !primaryTeamName.isNullOrBlank()

    val filteredPopularClubs: List<PopularClubPreset>
        get() = filterClubsByLeague(popularClubs, selectedLeagueFilter)

    companion object {
        const val LEAGUE_FILTER_ALL = "热门"
        const val LEAGUE_FILTER_OTHER = "其他"
        val MAJOR_LEAGUES = setOf("英超", "西甲", "德甲", "意甲", "法甲", "中超")
        val LEAGUE_FILTERS = listOf("热门", "英超", "西甲", "德甲", "意甲", "法甲", "中超", "其他")

        fun filterClubsByLeague(
            clubs: List<PopularClubPreset>,
            selectedLeague: String,
        ): List<PopularClubPreset> = when (selectedLeague) {
            LEAGUE_FILTER_ALL -> clubs
            LEAGUE_FILTER_OTHER -> clubs.filter { it.league !in MAJOR_LEAGUES }
            else -> clubs.filter { it.league == selectedLeague }
        }
    }
}

private data class HubContentState(
    val loadedTeamId: String? = null,
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hubError: String? = null,
    val teamProfile: TeamProfile? = null,
    val statisticSummary: TeamStatisticSummary? = null,
    val nextOrLiveMatch: MatchSummary? = null,
    val recentForm: List<RecentFormItem> = emptyList(),
    val upcomingMatches: List<MatchSummary> = emptyList(),
    val recentMatches: List<MatchSummary> = emptyList(),
    val squadGroups: List<TeamSquadGroup> = emptyList(),
    val rawNewsArticles: List<NewsArticle> = emptyList(),
    val newsNextPageUrl: String? = null,
    val isLoadingMoreNews: Boolean = false,
    val newsError: String? = null,
)

private data class PickerInteractionState(
    val selectedLeagueFilter: String = MyTeamUiState.LEAGUE_FILTER_ALL,
    val searchQuery: String = "",
    val isSearchingTeams: Boolean = false,
    val searchResults: List<SearchTeamItem> = emptyList(),
    val searchError: String? = null,
    val isSwitcherOpen: Boolean = false,
    val selectedSubTab: MyTeamSubTab = MyTeamSubTab.NEWS,
)

private data class MutedKeywordsAndCrests(
    val mutedKeywords: List<MutedKeywordEntity>,
    val resolvedLogos: Map<String, String>,
)

class MyTeamViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val entityRepository: EntityRepository,
    private val searchRepository: SearchRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val searchDebounceMs: Long = 300L,
    private val crestResolver: TeamCrestResolver = TeamCrestResolver(entityRepository),
) : ViewModel() {

    private val popularClubs: List<PopularClubPreset> = entityRepository.getPopularClubs()
    private val hubState = MutableStateFlow(HubContentState())
    private val pickerState = MutableStateFlow(PickerInteractionState())
    private val resolvedCrests = MutableStateFlow<Map<String, String>>(emptyMap())

    private var loadTeamJob: Job? = null
    private var searchJob: Job? = null
    private var loadMoreNewsJob: Job? = null

    val uiState: StateFlow<MyTeamUiState> = combine(
        preferencesRepository.preferences,
        userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_TEAM),
        combine(userLibraryRepository.observeMutedKeywords(), resolvedCrests) { muted, crests ->
            MutedKeywordsAndCrests(muted, crests)
        },
        hubState,
        pickerState,
    ) { prefs, followedTeams, mutedAndCrests, hub, picker ->
        val mutedKeywords = mutedAndCrests.mutedKeywords
        val crests = mutedAndCrests.resolvedLogos
        val keywords = mutedKeywords
            .map { it.keyword.trim() }
            .filter { it.isNotEmpty() }

        val filteredNews = if (keywords.isEmpty()) {
            hub.rawNewsArticles
        } else {
            hub.rawNewsArticles.filterNot { article ->
                keywords.any { keyword ->
                    article.title.contains(keyword, ignoreCase = true) ||
                        article.description.contains(keyword, ignoreCase = true)
                }
            }
        }

        val resolvedName = prefs.primaryTeamName ?: hub.teamProfile?.name
        val resolvedLogo = prefs.primaryTeamLogoUrl
            ?: hub.teamProfile?.logoUrl
            ?: prefs.primaryTeamId?.let { pid -> crests[pid] ?: crests[IdNormalizer.toPrefixedEntityId(pid)] }

        val mergedFollowedTeams = followedTeams.map { fav ->
            if (fav.logoUrl.isNullOrBlank()) {
                val logo = crests[fav.entityId] ?: crests[IdNormalizer.toPrefixedEntityId(fav.entityId)]
                if (!logo.isNullOrBlank()) fav.copy(logoUrl = logo) else fav
            } else {
                fav
            }
        }

        MyTeamUiState(
            isLoadingPreferences = false,
            primaryTeamId = prefs.primaryTeamId,
            primaryTeamName = resolvedName,
            primaryTeamLogoUrl = resolvedLogo,
            showMatchScores = prefs.showMatchScores,
            followedTeams = mergedFollowedTeams,
            popularClubs = popularClubs.map { club ->
                club.copy(logoUrl = crests[club.teamId] ?: club.logoUrl)
            },
            selectedLeagueFilter = picker.selectedLeagueFilter,
            searchQuery = picker.searchQuery,
            isSearchingTeams = picker.isSearchingTeams,
            searchResults = picker.searchResults,
            searchError = picker.searchError,
            isSwitcherOpen = picker.isSwitcherOpen,
            selectedSubTab = picker.selectedSubTab,
            isInitialLoading = hub.isInitialLoading,
            isRefreshing = hub.isRefreshing,
            hubError = hub.hubError,
            teamProfile = hub.teamProfile,
            statisticSummary = hub.statisticSummary,
            nextOrLiveMatch = hub.nextOrLiveMatch,
            recentForm = hub.recentForm,
            upcomingMatches = hub.upcomingMatches,
            recentMatches = hub.recentMatches,
            squadGroups = hub.squadGroups,
            newsArticles = filteredNews,
            newsNextPageUrl = hub.newsNextPageUrl,
            isLoadingMoreNews = hub.isLoadingMoreNews,
            newsError = hub.newsError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MyTeamUiState(popularClubs = popularClubs),
    )

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.primaryTeamId }
                .distinctUntilChanged()
                .collect { teamId ->
                    if (teamId.isNullOrBlank()) {
                        loadTeamJob?.cancel()
                        loadMoreNewsJob?.cancel()
                        hubState.value = HubContentState()
                    } else {
                        loadTeamData(teamId = teamId, isRefresh = false)
                    }
                }
        }
        startTeamCrestBackfill()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun startTeamCrestBackfill() {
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
                    val missingPresetIds = popularClubs
                        .filter { it.logoUrl.isNullOrBlank() }
                        .map { it.teamId }
                    val missingFavs = favorites.filter { it.logoUrl.isNullOrBlank() }
                    val missingPrimaryId = prefs.primaryTeamId?.takeIf { prefs.primaryTeamLogoUrl.isNullOrBlank() }
                    val idsToResolve = (
                        missingPresetIds +
                            missingFavs.map { it.entityId } +
                            listOfNotNull(missingPrimaryId)
                        ).distinct()

                    val resolved = crestResolver.resolveLogos(idsToResolve)
                    mergeResolvedCrests(resolved)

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
                            ?: crestResolver.cachedLogo(missingPrimaryId)
                        if (!primaryLogo.isNullOrBlank()) {
                            val normalizedPrimaryId = IdNormalizer.toPrefixedEntityId(missingPrimaryId)
                            val primaryTeamName = prefs.primaryTeamName?.takeIf { it.isNotBlank() }
                                ?: favorites.firstOrNull { fav ->
                                    IdNormalizer.toPrefixedEntityId(fav.entityId) == normalizedPrimaryId
                                }?.name
                                ?: popularClubs.firstOrNull { club ->
                                    IdNormalizer.toPrefixedEntityId(club.teamId) == normalizedPrimaryId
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
                                // Preference persistence failure should not break the picker.
                            }
                        }
                    }
                }
        }
    }

    private fun mergeResolvedCrests(resolved: Map<String, String>) {
        if (resolved.isEmpty()) return
        resolvedCrests.update { current ->
            val next = current.toMutableMap()
            resolved.forEach { (teamId, logo) ->
                if (logo.isNotBlank()) {
                    next[teamId] = logo
                    next[IdNormalizer.toPrefixedEntityId(teamId)] = logo
                }
            }
            next
        }
    }

    fun selectLeagueFilter(league: String) {
        pickerState.update { it.copy(selectedLeagueFilter = league) }
    }

    fun selectSubTab(tab: MyTeamSubTab) {
        pickerState.update { it.copy(selectedSubTab = tab) }
    }

    fun openSwitcher() {
        pickerState.update { it.copy(isSwitcherOpen = true) }
    }

    fun closeSwitcher() {
        searchJob?.cancel()
        pickerState.update {
            it.copy(
                isSwitcherOpen = false,
                searchQuery = "",
                isSearchingTeams = false,
                searchResults = emptyList(),
                searchError = null,
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        pickerState.update {
            it.copy(
                searchQuery = query,
                searchError = null,
            )
        }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            pickerState.update {
                it.copy(
                    isSearchingTeams = false,
                    searchResults = emptyList(),
                    searchError = null,
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            pickerState.update { it.copy(isSearchingTeams = true, searchError = null) }
            if (searchDebounceMs > 0L) {
                delay(searchDebounceMs)
            }
            val result = searchRepository.searchTeams(trimmed)
            result.fold(
                onSuccess = { teams ->
                    pickerState.update {
                        it.copy(
                            isSearchingTeams = false,
                            searchResults = teams,
                            searchError = null,
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    pickerState.update {
                        it.copy(
                            isSearchingTeams = false,
                            searchResults = emptyList(),
                            searchError = throwable.message ?: "搜索球队失败，请稍后重试",
                        )
                    }
                },
            )
        }
    }

    fun retrySearch() {
        val current = pickerState.value.searchQuery
        if (current.isNotBlank()) {
            onSearchQueryChange(current)
        }
    }

    fun selectPrimaryTeam(
        teamId: String,
        teamName: String,
        logoUrl: String?,
    ) {
        val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
        val normalizedName = teamName.trim()
        if (normalizedId.isEmpty() || normalizedName.isEmpty()) return

        searchJob?.cancel()
        pickerState.update {
            it.copy(
                isSwitcherOpen = false,
                searchQuery = "",
                isSearchingTeams = false,
                searchResults = emptyList(),
                searchError = null,
                selectedSubTab = MyTeamSubTab.NEWS,
            )
        }

        val effectiveLogoUrl = logoUrl?.takeIf { it.isNotBlank() } ?: crestResolver.cachedLogo(normalizedId)
        viewModelScope.launch {
            preferencesRepository.setPrimaryTeam(
                teamId = normalizedId,
                teamName = normalizedName,
                teamLogoUrl = effectiveLogoUrl,
            )
            // Automatically ensure the primary club is in the user's followed teams list.
            val alreadyFollowed = userLibraryRepository
                .observeIsFavorite(FavoriteEntity.TYPE_TEAM, normalizedId)
                .first()
            if (!alreadyFollowed) {
                userLibraryRepository.toggleFavorite(
                    type = FavoriteEntity.TYPE_TEAM,
                    entityId = normalizedId,
                    name = normalizedName,
                    logoUrl = effectiveLogoUrl,
                )
            }
        }
    }

    fun toggleFollowTeam(
        teamId: String,
        teamName: String,
        logoUrl: String?,
    ) {
        val effectiveLogoUrl = logoUrl?.takeIf { it.isNotBlank() } ?: crestResolver.cachedLogo(teamId)
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                type = FavoriteEntity.TYPE_TEAM,
                entityId = teamId,
                name = teamName,
                logoUrl = effectiveLogoUrl,
            )
        }
    }

    fun clearPrimaryTeam() {
        viewModelScope.launch {
            preferencesRepository.clearPrimaryTeam()
        }
    }

    fun refresh() {
        val teamId = uiState.value.primaryTeamId ?: return
        loadTeamData(teamId = teamId, isRefresh = true)
    }

    fun retryHub() {
        val teamId = uiState.value.primaryTeamId ?: return
        loadTeamData(teamId = teamId, isRefresh = false)
    }

    fun loadMoreNews() {
        val current = hubState.value
        val teamId = current.loadedTeamId ?: uiState.value.primaryTeamId ?: return
        val nextUrl = current.newsNextPageUrl ?: return
        if (current.isLoadingMoreNews) return

        loadMoreNewsJob?.cancel()
        loadMoreNewsJob = viewModelScope.launch {
            hubState.update { it.copy(isLoadingMoreNews = true, newsError = null) }
            val result = entityRepository.getTeamNews(teamId = teamId, nextPageUrl = nextUrl)
            result.fold(
                onSuccess = { page ->
                    hubState.update { state ->
                        if (state.loadedTeamId != teamId) return@update state
                        val existingIds = state.rawNewsArticles.mapTo(HashSet()) { it.id }
                        val appended = page.articles.filter { existingIds.add(it.id) }
                        state.copy(
                            rawNewsArticles = state.rawNewsArticles + appended,
                            newsNextPageUrl = page.nextPageUrl,
                            isLoadingMoreNews = false,
                            newsError = null,
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    hubState.update {
                        it.copy(
                            isLoadingMoreNews = false,
                            newsError = throwable.message ?: "加载更多资讯失败",
                        )
                    }
                },
            )
        }
    }

    private fun loadTeamData(teamId: String, isRefresh: Boolean) {
        loadTeamJob?.cancel()
        loadMoreNewsJob?.cancel()

        val switchingTeam = hubState.value.loadedTeamId != teamId
        hubState.update { current ->
            if (switchingTeam) {
                HubContentState(
                    loadedTeamId = teamId,
                    isInitialLoading = true,
                    isRefreshing = false,
                )
            } else {
                current.copy(
                    isInitialLoading = !isRefresh && current.teamProfile == null && current.rawNewsArticles.isEmpty(),
                    isRefreshing = isRefresh,
                    hubError = null,
                )
            }
        }

        loadTeamJob = viewModelScope.launch {
            supervisorScope {
                val profileDeferred = async { entityRepository.getTeamProfile(teamId) }
                val statsDeferred = async { entityRepository.getTeamStatisticSummary(teamId) }
                val scheduleDeferred = async { entityRepository.getTeamSchedule(teamId) }
                val newsDeferred = async { entityRepository.getTeamNews(teamId, nextPageUrl = null) }
                val squadDeferred = async { entityRepository.getTeamSquad(teamId) }

                val profileRes = profileDeferred.await()
                val statsRes = statsDeferred.await()
                val scheduleRes = scheduleDeferred.await()
                val newsRes = newsDeferred.await()
                val squadRes = squadDeferred.await()

                val allFailed = profileRes.isFailure &&
                    statsRes.isFailure &&
                    scheduleRes.isFailure &&
                    newsRes.isFailure &&
                    squadRes.isFailure

                val schedule = scheduleRes.getOrNull()
                val now = clockMillis()
                val computedSchedule = schedule?.let { computeScheduleBreakdown(teamId, it, now) }

                val profile = profileRes.getOrNull()
                if (profile != null && !profile.logoUrl.isNullOrBlank()) {
                    val currentPrefs = preferencesRepository.preferences.first()
                    if (currentPrefs.primaryTeamId == teamId && currentPrefs.primaryTeamLogoUrl.isNullOrBlank()) {
                        preferencesRepository.setPrimaryTeam(
                            teamId = teamId,
                            teamName = profile.name.ifBlank { currentPrefs.primaryTeamName.orEmpty() },
                            teamLogoUrl = profile.logoUrl,
                        )
                    }
                }

                hubState.update { current ->
                    if (current.loadedTeamId != teamId) return@update current
                    val newsPage = newsRes.getOrNull()
                    val hasExistingContent = current.teamProfile != null ||
                        current.rawNewsArticles.isNotEmpty() ||
                        current.upcomingMatches.isNotEmpty() ||
                        current.recentMatches.isNotEmpty()

                    current.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        hubError = if (allFailed && !hasExistingContent) {
                            scheduleRes.exceptionOrNull()?.message
                                ?: newsRes.exceptionOrNull()?.message
                                ?: profileRes.exceptionOrNull()?.message
                                ?: "加载主队数据失败，请稍后重试"
                        } else {
                            null
                        },
                        teamProfile = profile ?: current.teamProfile,
                        statisticSummary = statsRes.getOrNull() ?: current.statisticSummary,
                        nextOrLiveMatch = computedSchedule?.nextOrLiveMatch ?: current.nextOrLiveMatch,
                        recentForm = computedSchedule?.recentForm ?: current.recentForm,
                        upcomingMatches = computedSchedule?.upcomingMatches ?: current.upcomingMatches,
                        recentMatches = computedSchedule?.recentMatches ?: current.recentMatches,
                        squadGroups = squadRes.getOrNull() ?: current.squadGroups,
                        rawNewsArticles = newsPage?.articles ?: current.rawNewsArticles,
                        newsNextPageUrl = if (newsPage != null) newsPage.nextPageUrl else current.newsNextPageUrl,
                        newsError = if (newsRes.isFailure && current.rawNewsArticles.isEmpty()) {
                            newsRes.exceptionOrNull()?.message ?: "暂无主队资讯"
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    companion object {
        internal data class ScheduleBreakdown(
            val nextOrLiveMatch: MatchSummary?,
            val recentForm: List<RecentFormItem>,
            val upcomingMatches: List<MatchSummary>,
            val recentMatches: List<MatchSummary>,
        )

        internal fun computeScheduleBreakdown(
            teamId: String,
            matches: List<MatchSummary>,
            nowMillis: Long,
        ): ScheduleBreakdown {
            val liveMatches = matches
                .filter { it.status == MatchStatus.PLAYING }
                .sortedBy { it.startTimeEpochMillis }

            val fixtures = matches
                .filter { it.status == MatchStatus.FIXTURE }
                .sortedBy { it.startTimeEpochMillis }

            val futureFixtures = fixtures.filter { it.startTimeEpochMillis >= nowMillis - 3L * 3_600_000L }
            val orderedUpcoming = liveMatches + (futureFixtures.ifEmpty { fixtures })

            val nextOrLive = liveMatches.firstOrNull()
                ?: futureFixtures.firstOrNull()
                ?: fixtures.firstOrNull()

            val playedMatches = matches
                .filter { it.status == MatchStatus.PLAYED }
                .sortedByDescending { it.startTimeEpochMillis }

            val recentForm = playedMatches
                .take(5)
                .mapNotNull { match -> toRecentFormItem(teamId, match) }

            return ScheduleBreakdown(
                nextOrLiveMatch = nextOrLive,
                recentForm = recentForm,
                upcomingMatches = orderedUpcoming,
                recentMatches = playedMatches,
            )
        }

        internal fun toRecentFormItem(
            teamId: String,
            match: MatchSummary,
        ): RecentFormItem? {
            val homeScore = match.homeScore ?: return null
            val awayScore = match.awayScore ?: return null
            val normalizedTeamId = IdNormalizer.toPrefixedEntityId(teamId)
            val isHome = IdNormalizer.toPrefixedEntityId(match.homeTeamId) == normalizedTeamId
            val isAway = IdNormalizer.toPrefixedEntityId(match.awayTeamId) == normalizedTeamId
            if (!isHome && !isAway) return null

            val teamGoals = if (isHome) homeScore else awayScore
            val oppGoals = if (isHome) awayScore else homeScore
            val result = when {
                teamGoals > oppGoals -> FormResult.WIN
                teamGoals < oppGoals -> FormResult.LOSS
                else -> FormResult.DRAW
            }
            return RecentFormItem(
                match = match,
                result = result,
                opponentName = if (isHome) match.awayTeamName else match.homeTeamName,
                opponentLogo = if (isHome) match.awayTeamLogo else match.homeTeamLogo,
                scoreDisplay = "$homeScore-$awayScore",
                isHome = isHome,
            )
        }

        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MyTeamViewModel(
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                        entityRepository = dataContainer.entityRepository,
                        searchRepository = dataContainer.searchRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                    ) as T
                }
            }
    }
}

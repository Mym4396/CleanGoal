package com.cleangoal.app.feature.matches

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.repository.MatchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MatchDateGroup(
    val date: LocalDate,
    val headerLabel: String,
    val isLiveGroup: Boolean = false,
    val matches: List<MatchSummary>,
)

data class MatchTabPageState(
    val matchesState: UiState<List<MatchDateGroup>> = UiState.Loading,
    val currentStartParam: String? = null,
    val selectedQuickDate: LocalDate? = null,
    val prevStartParam: String? = null,
    val nextStartParam: String? = null,
    val hasLiveMatches: Boolean = false,
    val isLoadingEarlier: Boolean = false,
    val isLoadingLater: Boolean = false,
    val hasLoadedEarlier: Boolean = false,
)

data class MatchesUiState(
    val tabs: List<MatchTab> = emptyList(),
    val selectedTabId: String = DEFAULT_SOCCER_TAB_ID,
    val matchesState: UiState<List<MatchDateGroup>> = UiState.Loading,
    val isRefreshing: Boolean = false,
    val currentStartParam: String? = null,
    val selectedQuickDate: LocalDate? = null,
    val prevStartParam: String? = null,
    val nextStartParam: String? = null,
    val showMatchScores: Boolean = true,
    val revealedMatchIds: Set<String> = emptySet(),
    val liveAutoRefreshSeconds: Int = 30,
    val hasLiveMatches: Boolean = false,
    val hasFollowingTargets: Boolean = false,
    val lastSyncedEpochMillis: Long? = null,
    val tabStates: Map<String, MatchTabPageState> = emptyMap(),
) {
    val selectedTab: MatchTab?
        get() = tabs.firstOrNull { it.id == selectedTabId } ?: tabs.firstOrNull()

    val isTodayView: Boolean
        get() = currentStartParam == null && (selectedQuickDate == null || selectedQuickDate == LocalDate.now())

    companion object {
        const val DEFAULT_SOCCER_TAB_ID = "soccer"
        const val LOCAL_FOLLOWING_TAB_ID = "following"
    }
}

class MatchesViewModel(
    private val matchRepository: MatchRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchesUiState())
    val uiState: StateFlow<MatchesUiState> = _uiState.asStateFlow()

    private val rawMatchesByTab = mutableMapOf<String, List<MatchSummary>>()
    private val tabLoadJobs = mutableMapOf<String, Job>()
    private val earlierLoadJobs = mutableMapOf<String, Job>()
    private val laterLoadJobs = mutableMapOf<String, Job>()
    private var followedTeamIds: Set<String> = emptySet()
    private var followedCompetitionIds: Set<String> = emptySet()
    private var primaryTeamId: String? = null
    private var isForegroundResumed: Boolean = true

    private var livePollJob: Job? = null

    init {
        observeUserSettingsAndFollows()
        loadInitialTabsAndMatches()
    }

    private fun observeUserSettingsAndFollows() {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_TEAM),
                userLibraryRepository.observeFavoritesByType(FavoriteEntity.TYPE_COMPETITION),
            ) { prefs, teamFavs, compFavs ->
                Triple(prefs, teamFavs, compFavs)
            }.collect { (prefs, teamFavs, compFavs) ->
                primaryTeamId = prefs.primaryTeamId
                followedTeamIds = buildSet {
                    prefs.primaryTeamId?.takeIf { it.isNotBlank() }?.let { add(it) }
                    teamFavs.forEach { add(it.entityId) }
                }
                followedCompetitionIds = compFavs.mapTo(mutableSetOf()) { it.entityId }

                val hasTargets = followedTeamIds.isNotEmpty() || followedCompetitionIds.isNotEmpty()
                val previousInterval = _uiState.value.liveAutoRefreshSeconds

                _uiState.update { state ->
                    state.copy(
                        showMatchScores = prefs.showMatchScores,
                        liveAutoRefreshSeconds = prefs.liveAutoRefreshSeconds,
                        hasFollowingTargets = hasTargets,
                    )
                }

                // Re-filter local 关注 tab immediately whenever follows change
                val followingTab = _uiState.value.tabs.firstOrNull { it.isLocalFollowing }
                val followingRaw = followingTab?.let { rawMatchesByTab[it.id] }
                if (followingTab != null && followingRaw != null) {
                    applyMatchesToTab(followingTab, followingRaw)
                }

                if (previousInterval != prefs.liveAutoRefreshSeconds) {
                    restartLivePollingIfNeeded()
                }
            }
        }
    }

    private fun loadInitialTabsAndMatches() {
        viewModelScope.launch {
            _uiState.update { it.copy(matchesState = UiState.Loading) }
            val fetchedTabs = matchRepository.getCleanMatchTabs()
                .getOrElse { fallbackCleanTabs() }
                .ifEmpty { fallbackCleanTabs() }

            val normalizedTabs = ensureFollowingTab(fetchedTabs)
            val defaultTab = normalizedTabs.firstOrNull {
                it.id.equals(MatchesUiState.DEFAULT_SOCCER_TAB_ID, ignoreCase = true) ||
                    it.label == "足球"
            } ?: normalizedTabs.first()

            _uiState.update {
                it.copy(
                    tabs = normalizedTabs,
                    selectedTabId = defaultTab.id,
                )
            }
            loadTabMatches(tab = defaultTab, startParam = null, isPullToRefresh = false)
        }
    }

    /**
     * Preloads a match league tab into [MatchesUiState.tabStates] so horizontal paging across
     * tabs feels instant without blank loading flashes.
     */
    fun ensureTabLoaded(tabId: String) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        val existingJob = tabLoadJobs[tabId]
        if (existingJob?.isActive == true) return
        val cached = state.tabStates[tabId]
        if (cached != null && cached.matchesState !is UiState.Loading) return

        loadTabMatches(tab = tab, startParam = cached?.currentStartParam, isPullToRefresh = false)
    }

    fun selectTab(tabId: String) {
        val state = _uiState.value
        if (tabId == state.selectedTabId) return
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        val cached = state.tabStates[tabId]

        _uiState.update { cur ->
            val base = cur.copy(
                selectedTabId = tabId,
                revealedMatchIds = emptySet(),
            )
            if (cached != null) {
                base.mirrorTab(cached)
            } else {
                base.copy(
                    currentStartParam = null,
                    selectedQuickDate = null,
                    prevStartParam = null,
                    nextStartParam = null,
                    hasLiveMatches = false,
                    matchesState = UiState.Loading,
                )
            }
        }

        if (tab.isLocalFollowing) {
            val raw = rawMatchesByTab[tabId]
            if (raw != null) {
                applyMatchesToTab(tab, raw)
                restartLivePollingIfNeeded()
                return
            }
        }

        val hasActiveJob = tabLoadJobs[tabId]?.isActive == true
        if (cached == null || (cached.matchesState is UiState.Loading && !hasActiveJob)) {
            loadTabMatches(tab = tab, startParam = null, isPullToRefresh = false)
        } else {
            restartLivePollingIfNeeded()
        }
    }

    fun refresh() {
        val tab = _uiState.value.selectedTab ?: return
        earlierLoadJobs[tab.id]?.cancel()
        laterLoadJobs[tab.id]?.cancel()
        updateTabState(tab.id) {
            it.copy(
                currentStartParam = null,
                selectedQuickDate = null,
                isLoadingEarlier = false,
                isLoadingLater = false,
                hasLoadedEarlier = false,
            )
        }
        loadTabMatches(
            tab = tab,
            startParam = null,
            isPullToRefresh = true,
        )
    }

    fun reloadForDataSourceChange() {
        tabLoadJobs.values.forEach { it.cancel() }
        tabLoadJobs.clear()
        earlierLoadJobs.values.forEach { it.cancel() }
        earlierLoadJobs.clear()
        laterLoadJobs.values.forEach { it.cancel() }
        laterLoadJobs.clear()
        livePollJob?.cancel()
        rawMatchesByTab.clear()
        _uiState.update {
            it.copy(
                tabStates = emptyMap(),
                matchesState = UiState.Loading,
                currentStartParam = null,
                prevStartParam = null,
                nextStartParam = null,
                hasLiveMatches = false,
            )
        }
        loadInitialTabsAndMatches()
    }

    /**
     * Pull-down continuous timeline loader: fetches earlier finished matches and prepends/merges
     * them into the existing timeline without discarding today's or upcoming games.
     */
    fun loadEarlierMatches(tabId: String = _uiState.value.selectedTabId) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isLocalFollowing && !state.hasFollowingTargets) return
        val page = state.tabStates[tabId] ?: return
        if (page.isLoadingEarlier || earlierLoadJobs[tabId]?.isActive == true) return

        val existingRaw = rawMatchesByTab[tabId].orEmpty()
        val targetParam = page.prevStartParam?.takeIf { it.isNotBlank() } ?: run {
            val earliestDate = existingRaw.minOfOrNull { it.startTimeEpochMillis }
                ?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
                ?: LocalDate.now(zoneId)
            "${formatDateStartParam(earliestDate)}prev"
        }

        val requestTab = resolveSourceTab(tab, state.tabs)
        earlierLoadJobs[tabId] = viewModelScope.launch {
            updateTabState(tabId) { it.copy(isLoadingEarlier = true) }
            matchRepository.getMatches(
                tab = requestTab,
                startParam = targetParam,
            ).fold(
                onSuccess = { fetchedPage ->
                    val prevRaw = rawMatchesByTab[tabId].orEmpty()
                    val merged = (fetchedPage.matches + prevRaw)
                        .distinctBy { it.matchId }
                    val addedNewMatches = merged.size > prevRaw.size
                    val nextPrevCursor = if (
                        !addedNewMatches ||
                        fetchedPage.prevStartParam.isNullOrBlank() ||
                        fetchedPage.prevStartParam == targetParam
                    ) {
                        null
                    } else {
                        fetchedPage.prevStartParam
                    }
                    rawMatchesByTab[tabId] = merged
                    updateTabState(tabId) { cur ->
                        cur.copy(
                            prevStartParam = nextPrevCursor,
                            isLoadingEarlier = false,
                            hasLoadedEarlier = cur.hasLoadedEarlier || addedNewMatches,
                        )
                    }
                    if (addedNewMatches) {
                        applyMatchesToTab(tab, merged)
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    updateTabState(tabId) { it.copy(isLoadingEarlier = false) }
                },
            )
        }
    }

    /**
     * Scroll-bottom continuous timeline loader: appends upcoming fixtures seamlessly.
     */
    fun loadLaterMatches(tabId: String = _uiState.value.selectedTabId) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isLocalFollowing && !state.hasFollowingTargets) return
        val page = state.tabStates[tabId] ?: return
        if (page.isLoadingLater || laterLoadJobs[tabId]?.isActive == true) return
        val targetParam = page.nextStartParam?.takeIf { it.isNotBlank() } ?: return

        val requestTab = resolveSourceTab(tab, state.tabs)
        laterLoadJobs[tabId] = viewModelScope.launch {
            updateTabState(tabId) { it.copy(isLoadingLater = true) }
            matchRepository.getMatches(
                tab = requestTab,
                startParam = targetParam,
            ).fold(
                onSuccess = { fetchedPage ->
                    val prevRaw = rawMatchesByTab[tabId].orEmpty()
                    val merged = (prevRaw + fetchedPage.matches)
                        .distinctBy { it.matchId }
                    val addedNewMatches = merged.size > prevRaw.size
                    val nextCursor = if (
                        !addedNewMatches ||
                        fetchedPage.nextStartParam.isNullOrBlank() ||
                        fetchedPage.nextStartParam == targetParam
                    ) {
                        null
                    } else {
                        fetchedPage.nextStartParam
                    }
                    rawMatchesByTab[tabId] = merged
                    updateTabState(tabId) { cur ->
                        cur.copy(
                            nextStartParam = nextCursor,
                            isLoadingLater = false,
                        )
                    }
                    if (addedNewMatches) {
                        applyMatchesToTab(tab, merged)
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    updateTabState(tabId) { it.copy(isLoadingLater = false) }
                },
            )
        }
    }

    fun loadPreviousDate() {
        val state = _uiState.value
        val tab = state.selectedTab ?: return
        val prev = state.prevStartParam
        val targetParam = prev ?: run {
            val baseDate = state.selectedQuickDate ?: LocalDate.now(zoneId)
            formatDateStartParam(baseDate.minusDays(1))
        }
        val targetDate = parseDateFromStartParam(targetParam)
        updateTabState(tab.id) {
            it.copy(
                currentStartParam = targetParam,
                selectedQuickDate = targetDate,
                hasLoadedEarlier = false,
            )
        }
        loadTabMatches(tab = tab, startParam = targetParam, isPullToRefresh = false)
    }

    fun loadNextDate() {
        val state = _uiState.value
        val tab = state.selectedTab ?: return
        val next = state.nextStartParam
        val targetParam = next ?: run {
            val baseDate = state.selectedQuickDate ?: LocalDate.now(zoneId)
            formatDateStartParam(baseDate.plusDays(1))
        }
        val targetDate = parseDateFromStartParam(targetParam)
        updateTabState(tab.id) {
            it.copy(
                currentStartParam = targetParam,
                selectedQuickDate = targetDate,
                hasLoadedEarlier = false,
            )
        }
        loadTabMatches(tab = tab, startParam = targetParam, isPullToRefresh = false)
    }

    fun selectQuickDate(date: LocalDate) {
        val tab = _uiState.value.selectedTab ?: return
        val today = LocalDate.now(zoneId)
        val startParam = if (date == today) null else formatDateStartParam(date)
        updateTabState(tab.id) {
            it.copy(
                currentStartParam = startParam,
                selectedQuickDate = if (date == today) null else date,
                hasLoadedEarlier = false,
            )
        }
        loadTabMatches(tab = tab, startParam = startParam, isPullToRefresh = false)
    }

    fun jumpToToday() {
        val state = _uiState.value
        val tab = state.selectedTab ?: return
        val page = state.tabStates[tab.id]
        if (state.isTodayView && page?.hasLoadedEarlier != true && state.matchesState is UiState.Success) {
            refresh()
            return
        }
        earlierLoadJobs[tab.id]?.cancel()
        laterLoadJobs[tab.id]?.cancel()
        updateTabState(tab.id) {
            it.copy(
                currentStartParam = null,
                selectedQuickDate = null,
                isLoadingEarlier = false,
                isLoadingLater = false,
                hasLoadedEarlier = false,
            )
        }
        loadTabMatches(tab = tab, startParam = null, isPullToRefresh = false)
    }

    fun toggleSpoilerFree() {
        val nextShowScores = !_uiState.value.showMatchScores
        _uiState.update {
            it.copy(
                showMatchScores = nextShowScores,
                revealedMatchIds = if (nextShowScores) emptySet() else it.revealedMatchIds,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setShowMatchScores(nextShowScores)
        }
    }

    fun revealMatchScoreLocally(matchId: String) {
        _uiState.update { state ->
            state.copy(revealedMatchIds = state.revealedMatchIds + matchId)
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

    private fun resolveSourceTab(tab: MatchTab, tabs: List<MatchTab>): MatchTab =
        if (tab.isLocalFollowing) {
            tabs.firstOrNull {
                !it.isLocalFollowing && (it.id == MatchesUiState.DEFAULT_SOCCER_TAB_ID || it.label == "足球")
            } ?: tabs.firstOrNull { !it.isLocalFollowing } ?: tab
        } else {
            tab
        }

    private fun loadTabMatches(
        tab: MatchTab,
        startParam: String?,
        isPullToRefresh: Boolean,
    ) {
        tabLoadJobs[tab.id]?.cancel()
        tabLoadJobs[tab.id] = viewModelScope.launch {
            val state = _uiState.value
            val isActiveTab = tab.id == state.selectedTabId

            if (tab.isLocalFollowing && !state.hasFollowingTargets) {
                rawMatchesByTab[tab.id] = emptyList()
                updateTabState(tab.id) {
                    it.copy(
                        hasLiveMatches = false,
                        matchesState = UiState.Empty(
                            "还没有关注球队或联赛，去「主队」或球队主页点关注后即可追踪专属赛程",
                        ),
                    )
                }
                if (isActiveTab) {
                    _uiState.update { it.copy(isRefreshing = false) }
                    livePollJob?.cancel()
                }
                return@launch
            }

            if (isPullToRefresh && isActiveTab) {
                _uiState.update { it.copy(isRefreshing = true) }
            } else {
                updateTabState(tab.id) { it.copy(matchesState = UiState.Loading) }
            }

            val requestTab = resolveSourceTab(tab, state.tabs)
            val result: Result<MatchPage> = matchRepository.getMatches(
                tab = requestTab,
                startParam = startParam,
            )

            result.fold(
                onSuccess = { page ->
                    rawMatchesByTab[tab.id] = page.matches
                    updateTabState(tab.id) {
                        it.copy(
                            prevStartParam = page.prevStartParam,
                            nextStartParam = page.nextStartParam,
                        )
                    }
                    if (tab.id == _uiState.value.selectedTabId) {
                        _uiState.update {
                            it.copy(
                                isRefreshing = false,
                                lastSyncedEpochMillis = System.currentTimeMillis(),
                            )
                        }
                    }
                    applyMatchesToTab(tab, page.matches)
                    if (tab.id == _uiState.value.selectedTabId) {
                        restartLivePollingIfNeeded()
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    updateTabState(tab.id) { cur ->
                        if (isPullToRefresh && cur.matchesState is UiState.Success) {
                            cur
                        } else {
                            cur.copy(
                                matchesState = UiState.Error(
                                    message = error.localizedMessage ?: "加载比赛列表失败，请重试",
                                    throwable = error,
                                ),
                            )
                        }
                    }
                    if (tab.id == _uiState.value.selectedTabId) {
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                },
            )
        }
    }

    private fun applyMatchesToTab(
        tab: MatchTab,
        sourceMatches: List<MatchSummary>,
    ) {
        val state = _uiState.value
        val pageState = state.tabStates[tab.id] ?: MatchTabPageState()
        val isTodayForTab = pageState.currentStartParam == null &&
            (pageState.selectedQuickDate == null || pageState.selectedQuickDate == LocalDate.now(zoneId))

        val filtered = if (tab.isLocalFollowing) {
            sourceMatches.filter { match ->
                match.homeTeamId in followedTeamIds ||
                    match.awayTeamId in followedTeamIds ||
                    match.competitionId in followedCompetitionIds
            }
        } else {
            sourceMatches
        }

        val hasLive = filtered.any { it.status == MatchStatus.PLAYING }
        if (filtered.isEmpty()) {
            val emptyMsg = if (tab.isLocalFollowing) {
                if (state.hasFollowingTargets) {
                    "当前日期暂无关注球队或联赛的比赛"
                } else {
                    "还没有关注球队或联赛，去「主队」或球队主页点关注吧"
                }
            } else {
                "当前日期暂无比赛安排"
            }
            updateTabState(tab.id) {
                it.copy(
                    hasLiveMatches = false,
                    matchesState = UiState.Empty(emptyMsg),
                )
            }
            return
        }

        // Always keep strict chronological order so earlier matches sit naturally above Today
        // and prepending history never reshuffles visible live/today matches.
        val grouped = groupMatchesByLocalDate(
            matches = filtered,
            zoneId = zoneId,
            includeLiveSection = false,
        )
        updateTabState(tab.id) {
            it.copy(
                hasLiveMatches = hasLive,
                matchesState = UiState.Success(grouped),
            )
        }
    }

    private fun restartLivePollingIfNeeded() {
        livePollJob?.cancel()
        livePollJob = null

        val state = _uiState.value
        val activeTab = state.selectedTab ?: return
        val intervalSec = state.liveAutoRefreshSeconds
        val activeRaw = rawMatchesByTab[activeTab.id].orEmpty()
        val shouldPoll = isForegroundResumed &&
            intervalSec > 0 &&
            (state.hasLiveMatches || state.isTodayView) &&
            activeRaw.isNotEmpty()

        if (!shouldPoll) return

        livePollJob = viewModelScope.launch(ioDispatcher) {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (!isForegroundResumed) break
                val liveResult = matchRepository.getLiveSoccerScores()
                val liveList = liveResult.getOrNull().orEmpty()
                if (liveList.isNotEmpty()) {
                    val liveById = liveList.associateBy { it.matchId }
                    val currentTab = _uiState.value.selectedTab ?: continue
                    val existingRaw = rawMatchesByTab[currentTab.id].orEmpty()
                    if (existingRaw.isEmpty()) continue
                    val merged = existingRaw.map { existing ->
                        val live = liveById[existing.matchId]
                        if (live != null) {
                            existing.copy(
                                status = live.status,
                                homeScore = live.homeScore ?: existing.homeScore,
                                awayScore = live.awayScore ?: existing.awayScore,
                                homeHalftimeScore = live.homeHalftimeScore ?: existing.homeHalftimeScore,
                                awayHalftimeScore = live.awayHalftimeScore ?: existing.awayHalftimeScore,
                                homePenaltyScore = live.homePenaltyScore ?: existing.homePenaltyScore,
                                awayPenaltyScore = live.awayPenaltyScore ?: existing.awayPenaltyScore,
                                homeRedCards = live.homeRedCards,
                                awayRedCards = live.awayRedCards,
                                minuteDisplay = live.minuteDisplay ?: existing.minuteDisplay,
                            )
                        } else {
                            existing
                        }
                    }
                    rawMatchesByTab[currentTab.id] = merged
                    _uiState.update { it.copy(lastSyncedEpochMillis = System.currentTimeMillis()) }
                    applyMatchesToTab(currentTab, merged)
                }
            }
        }
    }

    private fun updateTabState(
        tabId: String,
        transform: (MatchTabPageState) -> MatchTabPageState,
    ) {
        _uiState.update { state ->
            val current = state.tabStates[tabId] ?: MatchTabPageState()
            val updated = transform(current)
            val withMap = state.copy(tabStates = state.tabStates + (tabId to updated))
            if (tabId == state.selectedTabId) {
                withMap.mirrorTab(updated)
            } else {
                withMap
            }
        }
    }

    private fun MatchesUiState.mirrorTab(page: MatchTabPageState): MatchesUiState = copy(
        matchesState = page.matchesState,
        currentStartParam = page.currentStartParam,
        selectedQuickDate = page.selectedQuickDate,
        prevStartParam = page.prevStartParam,
        nextStartParam = page.nextStartParam,
        hasLiveMatches = page.hasLiveMatches,
    )

    override fun onCleared() {
        super.onCleared()
        tabLoadJobs.values.forEach { it.cancel() }
        earlierLoadJobs.values.forEach { it.cancel() }
        laterLoadJobs.values.forEach { it.cancel() }
        livePollJob?.cancel()
    }

    companion object {
        private val DAY_OF_WEEK_ZH = mapOf(
            java.time.DayOfWeek.MONDAY to "周一",
            java.time.DayOfWeek.TUESDAY to "周二",
            java.time.DayOfWeek.WEDNESDAY to "周三",
            java.time.DayOfWeek.THURSDAY to "周四",
            java.time.DayOfWeek.FRIDAY to "周五",
            java.time.DayOfWeek.SATURDAY to "周六",
            java.time.DayOfWeek.SUNDAY to "周日",
        )
        private val HEADER_DATE_FMT = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
        private val START_PARAM_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

        fun ensureFollowingTab(tabs: List<MatchTab>): List<MatchTab> {
            if (tabs.any { it.isLocalFollowing }) return tabs
            return tabs + MatchTab(
                id = MatchesUiState.LOCAL_FOLLOWING_TAB_ID,
                label = "关注",
                leagueId = null,
                apiPath = null,
                isLocalFollowing = true,
            )
        }

        fun fallbackCleanTabs(): List<MatchTab> = listOf(
            MatchTab(id = "soccer", label = "足球", apiPath = "data/tab/new/soccer?init=1"),
            MatchTab(id = "important", label = "重要", apiPath = "data/tab/new/important?init=1"),
            MatchTab(id = "league_4", label = "英超", leagueId = "4"),
            MatchTab(id = "league_3", label = "西甲", leagueId = "3"),
            MatchTab(id = "league_9", label = "意甲", leagueId = "9"),
            MatchTab(id = "league_5", label = "德甲", leagueId = "5"),
            MatchTab(id = "league_12", label = "法甲", leagueId = "12"),
            MatchTab(id = "league_6", label = "欧冠", leagueId = "6"),
            MatchTab(id = "league_43", label = "中超", leagueId = "43"),
            MatchTab(id = "following", label = "关注", isLocalFollowing = true),
        )

        fun formatDateStartParam(date: LocalDate): String = "${date.format(START_PARAM_DATE_FMT)} 00:00:00"

        fun parseDateFromStartParam(param: String?): LocalDate? {
            if (param.isNullOrBlank()) return null
            val datePart = param.trim().take(10)
            return runCatching { LocalDate.parse(datePart, START_PARAM_DATE_FMT) }.getOrNull()
        }

        fun groupMatchesByLocalDate(
            matches: List<MatchSummary>,
            zoneId: ZoneId = ZoneId.systemDefault(),
            includeLiveSection: Boolean = true,
            today: LocalDate = LocalDate.now(zoneId),
        ): List<MatchDateGroup> {
            val result = mutableListOf<MatchDateGroup>()
            val liveMatches = if (includeLiveSection) {
                matches.filter { it.status == MatchStatus.PLAYING }
                    .sortedBy { it.startTimeEpochMillis }
            } else {
                emptyList()
            }
            if (liveMatches.isNotEmpty()) {
                result += MatchDateGroup(
                    date = today,
                    headerLabel = "进行中 (${liveMatches.size})",
                    isLiveGroup = true,
                    matches = liveMatches,
                )
            }

            val liveIds = liveMatches.mapTo(mutableSetOf()) { it.matchId }
            val remaining = matches
                .filterNot { it.matchId in liveIds }
                .sortedBy { it.startTimeEpochMillis }

            val byDate = remaining.groupBy { match ->
                Instant.ofEpochMilli(match.startTimeEpochMillis)
                    .atZone(zoneId)
                    .toLocalDate()
            }

            byDate.entries
                .sortedBy { it.key }
                .forEach { (date, list) ->
                    result += MatchDateGroup(
                        date = date,
                        headerLabel = formatDateHeader(date, today),
                        isLiveGroup = false,
                        matches = list,
                    )
                }
            return result
        }

        fun formatDateHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
            val prefix = when (date) {
                today -> "今天 · "
                today.minusDays(1) -> "昨天 · "
                today.plusDays(1) -> "明天 · "
                else -> ""
            }
            val dow = DAY_OF_WEEK_ZH[date.dayOfWeek].orEmpty()
            return "$prefix${date.format(HEADER_DATE_FMT)} $dow"
        }
    }
}

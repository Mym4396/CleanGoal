package com.cleangoal.app.feature.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchCategoryTab(val label: String) {
    ALL("全部"),
    TEAMS("球队"),
    PLAYERS("球员"),
    MATCHES("比赛"),
    ARTICLES("资讯"),
}

interface RecentSearchStore {
    fun load(): List<String>
    fun save(queries: List<String>)
}

class InMemoryRecentSearchStore(
    initial: List<String> = emptyList(),
) : RecentSearchStore {
    private var stored: List<String> = initial

    override fun load(): List<String> = stored

    override fun save(queries: List<String>) {
        stored = queries
    }
}

class SharedPrefsRecentSearchStore(
    context: Context,
) : RecentSearchStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    override fun load(): List<String> {
        val raw = prefs.getString(KEY_RECENT, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(DELIMITER).map { it.trim() }.filter { it.isNotEmpty() }
    }

    override fun save(queries: List<String>) {
        prefs.edit()
            .putString(KEY_RECENT, queries.joinToString(DELIMITER))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "cleangoal_recent_searches"
        const val KEY_RECENT = "recent_queries"
        const val DELIMITER = "\u001F"
    }
}

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val selectedTab: SearchCategoryTab = SearchCategoryTab.ALL,
    val recentSearches: List<String> = emptyList(),
    val resultState: UiState<SearchResult>? = null,
    val hideMatchScores: Boolean = false,
)

private data class RawSearchState(
    val query: String = "",
    val submittedQuery: String = "",
    val selectedTab: SearchCategoryTab = SearchCategoryTab.ALL,
    val recentSearches: List<String> = emptyList(),
    val resultState: UiState<SearchResult>? = null,
)

class SearchViewModel(
    private val searchRepository: SearchRepository,
    private val userLibraryRepository: UserLibraryRepository,
    preferencesFlow: Flow<UserPreferences>,
    private val recentSearchStore: RecentSearchStore = InMemoryRecentSearchStore(),
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
) : ViewModel() {

    private val rawState = MutableStateFlow(
        RawSearchState(recentSearches = recentSearchStore.load().take(MAX_RECENT_SEARCHES)),
    )
    private var searchJob: Job? = null

    private val mutedKeywordsFlow: Flow<Set<String>> = userLibraryRepository
        .observeMutedKeywords()
        .map { entities -> entities.map { it.keyword.trim() }.filter { it.isNotEmpty() }.toSet() }

    val uiState: StateFlow<SearchUiState> = combine(
        rawState,
        mutedKeywordsFlow,
        preferencesFlow.map { !it.showMatchScores },
    ) { state, mutedKeywords, hideScores ->
        val resolvedResultState = when (val current = state.resultState) {
            is UiState.Success -> {
                val filteredArticles = if (mutedKeywords.isEmpty()) {
                    current.data.articles
                } else {
                    current.data.articles.filterNot { article ->
                        mutedKeywords.any { kw ->
                            article.title.contains(kw, ignoreCase = true) ||
                                article.description.contains(kw, ignoreCase = true)
                        }
                    }
                }
                val filtered = current.data.copy(articles = filteredArticles)
                if (filtered.isEmpty()) {
                    UiState.Empty("未找到与「${filtered.query}」相关的足球内容")
                } else {
                    UiState.Success(filtered)
                }
            }
            else -> current
        }

        SearchUiState(
            query = state.query,
            submittedQuery = state.submittedQuery,
            selectedTab = state.selectedTab,
            recentSearches = state.recentSearches,
            resultState = resolvedResultState,
            hideMatchScores = hideScores,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchUiState(recentSearches = recentSearchStore.load().take(MAX_RECENT_SEARCHES)),
    )

    fun onQueryChange(newQuery: String) {
        rawState.update { it.copy(query = newQuery) }
        searchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            rawState.update {
                it.copy(
                    submittedQuery = "",
                    selectedTab = SearchCategoryTab.ALL,
                    resultState = null,
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(debounceMillis)
            executeSearch(query = trimmed, recordHistory = false)
        }
    }

    fun submitSearch(overrideQuery: String? = null) {
        val target = (overrideQuery ?: rawState.value.query).trim()
        searchJob?.cancel()

        if (target.isEmpty()) {
            rawState.update {
                it.copy(
                    query = "",
                    submittedQuery = "",
                    selectedTab = SearchCategoryTab.ALL,
                    resultState = null,
                )
            }
            return
        }

        if (overrideQuery != null) {
            rawState.update { it.copy(query = target) }
        }
        recordRecentSearch(target)

        searchJob = viewModelScope.launch {
            executeSearch(query = target, recordHistory = false)
        }
    }

    fun retrySearch() {
        val query = rawState.value.submittedQuery.ifBlank { rawState.value.query }.trim()
        if (query.isEmpty()) return
        submitSearch(query)
    }

    fun clearQuery() {
        searchJob?.cancel()
        rawState.update {
            it.copy(
                query = "",
                submittedQuery = "",
                selectedTab = SearchCategoryTab.ALL,
                resultState = null,
            )
        }
    }

    fun selectCategory(tab: SearchCategoryTab) {
        rawState.update { it.copy(selectedTab = tab) }
    }

    fun removeRecentSearch(term: String) {
        rawState.update { state ->
            val updated = state.recentSearches.filterNot { it.equals(term, ignoreCase = true) }
            recentSearchStore.save(updated)
            state.copy(recentSearches = updated)
        }
    }

    fun clearRecentSearches() {
        recentSearchStore.save(emptyList())
        rawState.update { it.copy(recentSearches = emptyList()) }
    }

    private fun recordRecentSearch(term: String) {
        rawState.update { state ->
            val updated = buildList {
                add(term)
                state.recentSearches.forEach { existing ->
                    if (!existing.equals(term, ignoreCase = true) && size < MAX_RECENT_SEARCHES) {
                        add(existing)
                    }
                }
            }
            recentSearchStore.save(updated)
            state.copy(recentSearches = updated)
        }
    }

    private suspend fun executeSearch(
        query: String,
        recordHistory: Boolean,
    ) {
        if (recordHistory) {
            recordRecentSearch(query)
        }
        rawState.update {
            it.copy(
                submittedQuery = query,
                resultState = UiState.Loading,
            )
        }

        val result = searchRepository.searchAll(query)
        result.fold(
            onSuccess = { data ->
                if (!recordHistory && !data.isEmpty()) {
                    recordRecentSearch(query)
                }
                rawState.update {
                    it.copy(
                        submittedQuery = query,
                        resultState = if (data.isEmpty()) {
                            UiState.Empty("未找到与「$query」相关的足球内容")
                        } else {
                            UiState.Success(data)
                        },
                    )
                }
            },
            onFailure = { throwable ->
                if (throwable is CancellationException) throw throwable
                rawState.update {
                    it.copy(
                        submittedQuery = query,
                        resultState = UiState.Error(
                            message = throwable.localizedMessage ?: "搜索失败，请稍后重试",
                            throwable = throwable,
                        ),
                    )
                }
            },
        )
    }

    private fun SearchResult.isEmpty(): Boolean =
        teams.isEmpty() && players.isEmpty() && matches.isEmpty() && articles.isEmpty()

    companion object {
        const val DEFAULT_DEBOUNCE_MILLIS = 350L
        const val MAX_RECENT_SEARCHES = 12

        val CURATED_SHORTCUTS: List<String> = listOf(
            "阿森纳",
            "皇马",
            "巴萨",
            "利物浦",
            "曼城",
            "拜仁",
            "国米",
            "申花",
            "梅西",
            "C罗",
            "哈兰德",
            "姆巴佩",
        )

        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SearchViewModel(
                        searchRepository = dataContainer.searchRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        preferencesFlow = dataContainer.coreContainer.preferencesRepository.preferences,
                        recentSearchStore = SharedPrefsRecentSearchStore(
                            dataContainer.coreContainer.appContext,
                        ),
                    ) as T
                }
            }
    }
}

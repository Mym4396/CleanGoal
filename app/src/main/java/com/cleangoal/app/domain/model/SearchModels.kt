package com.cleangoal.app.domain.model

data class SearchTeamItem(
    val teamId: String,
    val name: String,
    val logoUrl: String? = null,
    val country: String = "",
)

data class SearchPlayerItem(
    val playerId: String,
    val name: String,
    val avatarUrl: String? = null,
    val teamName: String = "",
    val position: String = "",
)

data class SearchResult(
    val query: String,
    val teams: List<SearchTeamItem> = emptyList(),
    val players: List<SearchPlayerItem> = emptyList(),
    val matches: List<MatchSummary> = emptyList(),
    val articles: List<NewsArticle> = emptyList(),
)

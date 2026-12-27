package com.cleangoal.app.data.repository

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.mapper.SearchMapper
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.NewsRepository
import com.cleangoal.app.domain.repository.SearchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class SearchRepositoryImpl(
    private val feedApi: FeedApiService,
    private val entityRepository: EntityRepository,
    private val newsRepository: NewsRepository,
    private val contentFilterEngine: ContentFilterEngine,
    private val json: Json = NetworkFactory.createJson(),
    private val strictAntiBettingProvider: suspend () -> Boolean = { true },
    private val mutedKeywordsProvider: suspend () -> Set<String> = { emptySet() },
) : SearchRepository {

    /**
     * Verified anonymous search strategy:
     * 1. Call `/search?keywords={q}&type=all&page=1` for teams, players, and polymorphic team matches.
     * 2. Entity-powered news search: if a top team or player matched, fetch live channel/feeds articles.
     * 3. Local cached news search fallback: match query against in-memory recent clean articles.
     */
    override suspend fun searchAll(query: String): Result<SearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.success(SearchResult(query = ""))
            }
            suspendRunCatching {
                val dto = feedApi.search(keywords = trimmed, type = "all", page = 1)
                val teams = SearchMapper.mapSearchTeams(dto.teams)
                val players = SearchMapper.mapSearchPlayers(dto.players)

                val extraArticles = mutableListOf<NewsArticle>()

                // Fallback 1: Live entity channel/feeds when a club or player matched
                val topTeam = teams.firstOrNull()
                val topPlayer = players.firstOrNull()
                if (topTeam != null) {
                    entityRepository.getTeamNews(topTeam.teamId).getOrNull()?.articles?.let {
                        extraArticles += it
                    }
                } else if (topPlayer != null) {
                    entityRepository.getPlayerNews(topPlayer.playerId).getOrNull()?.articles?.let {
                        extraArticles += it
                    }
                }

                // Fallback 2: Client-side match against locally cached recent clean articles
                val cachedMatches = newsRepository.getCachedRecentArticles().filter { article ->
                    article.title.contains(trimmed, ignoreCase = true) ||
                        article.description.contains(trimmed, ignoreCase = true)
                }
                extraArticles += cachedMatches

                SearchMapper.mapSearchResult(
                    query = trimmed,
                    dto = dto,
                    extraArticles = extraArticles,
                    filterEngine = contentFilterEngine,
                    json = json,
                    strictAntiBettingFilter = strictAntiBettingProvider(),
                    mutedKeywords = mutedKeywordsProvider(),
                )
            }
        }

    override suspend fun searchTeams(query: String, page: Int): Result<List<SearchTeamItem>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
            suspendRunCatching {
                val dto = feedApi.search(keywords = trimmed, type = "team", page = page)
                SearchMapper.mapSearchTeams(dto.teams)
            }
        }

    override suspend fun searchPlayers(query: String, page: Int): Result<List<SearchPlayerItem>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
            suspendRunCatching {
                val dto = feedApi.search(keywords = trimmed, type = "player", page = page)
                SearchMapper.mapSearchPlayers(dto.players)
            }
        }
}

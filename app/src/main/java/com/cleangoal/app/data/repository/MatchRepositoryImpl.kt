package com.cleangoal.app.data.repository

import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.mapper.MatchMapper
import com.cleangoal.app.data.mapper.NewsMapper
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.MatchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.URLEncoder

class MatchRepositoryImpl(
    private val feedApi: FeedApiService,
    private val statsApi: StatsApiService,
    private val contentFilterEngine: ContentFilterEngine,
    private val json: Json = NetworkFactory.createJson(),
    private val strictAntiBettingProvider: suspend () -> Boolean = { true },
    private val mutedKeywordsProvider: suspend () -> Set<String> = { emptySet() },
) : MatchRepository {

    override suspend fun getCleanMatchTabs(): Result<List<MatchTab>> = withContext(Dispatchers.IO) {
        val remoteResult = suspendRunCatching {
            val dto = feedApi.getMatchMenu()
            MatchMapper.mapCleanMatchTabs(dto, contentFilterEngine)
        }
        remoteResult.recover { MatchMapper.DEFAULT_CLEAN_MATCH_TABS }
    }

    override suspend fun getMatches(tab: MatchTab, startParam: String?): Result<MatchPage> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedStart = startParam?.trim()?.takeIf { it.isNotEmpty() }
                val isDirectionalCursor = normalizedStart != null &&
                    (normalizedStart.endsWith("prev", ignoreCase = true) ||
                        normalizedStart.endsWith("next", ignoreCase = true))
                // Upstream pagination requires omitting `init` when passing a directional `prev`/`next` cursor;
                // sending `init=1` resets pagination forward from `start` and traps history at Dec 23.
                val initParam: Int? = if (isDirectionalCursor) null else 1
                val encodedStart = normalizedStart?.let {
                    URLEncoder.encode(it, Charsets.UTF_8.name()).replace("+", "%20")
                }

                val dto = when {
                    tab.isLocalFollowing || tab.id == "soccer" ->
                        feedApi.getSoccerMatches(start = encodedStart, init = initParam)
                    tab.id == "important" ->
                        feedApi.getImportantMatches(start = encodedStart, init = initParam)
                    !tab.leagueId.isNullOrBlank() ->
                        feedApi.getLeagueMatches(
                            leagueId = IdNormalizer.toRawCompetitionId(tab.leagueId),
                            start = encodedStart,
                            init = initParam,
                        )
                    !tab.apiPath.isNullOrBlank() -> {
                        val path = tab.apiPath.trim()
                        require(!contentFilterEngine.isBlockedUrlOrScheme(path)) {
                            "Blocked match tab URL rejected"
                        }
                        val fullUrl = buildMatchTabUrl(path, encodedStart, initParam)
                        feedApi.getMatchesByUrl(fullUrl)
                    }
                    else -> feedApi.getSoccerMatches(start = encodedStart, init = initParam)
                }
                MatchMapper.mapMatchPage(dto, contentFilterEngine, footballOnly = true)
            }
        }

    override suspend fun getLiveSoccerScores(): Result<List<MatchSummary>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val dto = statsApi.getLiveRealtimeScores()
                MatchMapper.mapLiveRealtimeMatches(dto.data?.matches.orEmpty())
            }
        }

    override suspend fun getMatchSituation(matchId: String): Result<MatchSituation> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedMatchId(matchId)
                val dto = feedApi.getMatchSituation(normalizedId)
                MatchMapper.mapMatchSituation(normalizedId, dto, json)
            }
        }

    override suspend fun getMatchLineups(matchId: String): Result<MatchLineups> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedMatchId(matchId)
                val dto = feedApi.getMatchLineup(normalizedId)
                MatchMapper.mapMatchLineups(dto)
            }
        }

    override suspend fun getMatchAnalysis(matchId: String): Result<MatchAnalysis> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedMatchId(matchId)
                val dto = feedApi.getMatchAnalysis(normalizedId)
                MatchMapper.mapMatchAnalysis(dto)
            }
        }

    override suspend fun getMatchHighlights(matchId: String): Result<MatchHighlights> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedMatchId(matchId)
                val dto = feedApi.getMatchHighlights(normalizedId)
                MatchMapper.mapMatchHighlights(dto)
            }
        }

    /**
     * Verified clean fallback for match related news (since legacy `/match/news/{id}` returns HTTP 403):
     * concurrently fetches page 1 of channel/feeds for both teams, filters, deduplicates, and sorts newest first.
     */
    override suspend fun getMatchRelatedNews(
        homeTeamId: String,
        awayTeamId: String,
    ): Result<List<NewsArticle>> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val normalizedHome = IdNormalizer.toPrefixedEntityId(homeTeamId)
            val normalizedAway = IdNormalizer.toPrefixedEntityId(awayTeamId)
            val strict = strictAntiBettingProvider()
            val muted = mutedKeywordsProvider()

            coroutineScope {
                val homeDeferred = async {
                    if (normalizedHome.isNotEmpty()) {
                        suspendRunCatching { feedApi.getChannelFeeds(normalizedHome, "team") }.getOrNull()
                    } else {
                        null
                    }
                }
                val awayDeferred = async {
                    if (normalizedAway.isNotEmpty() && normalizedAway != normalizedHome) {
                        suspendRunCatching { feedApi.getChannelFeeds(normalizedAway, "team") }.getOrNull()
                    } else {
                        null
                    }
                }

                val rawItems = buildList {
                    homeDeferred.await()?.data?.articles?.let(::addAll)
                    awayDeferred.await()?.data?.articles?.let(::addAll)
                }

                val (clean, dropped) = NewsMapper.filterAndMapArticles(
                    items = rawItems,
                    filterEngine = contentFilterEngine,
                    strictAntiBettingFilter = strict,
                    mutedKeywords = muted,
                    footballOnly = true,
                )
                contentFilterEngine.recordPurified(dropped)
                clean.sortedByDescending { it.publishedAtEpochSec }
            }
        }
    }

    private fun buildMatchTabUrl(
        apiPath: String,
        encodedStartParam: String?,
        initParam: Int?,
    ): String {
        val rawBase = if (apiPath.startsWith("http://") || apiPath.startsWith("https://")) {
            apiPath
        } else {
            DataSourceConfig.feedUrl(apiPath)
        }
        val base = if (initParam == null) {
            rawBase
                .replace(Regex("([?&])init=[^&]*&?"), "$1")
                .trimEnd('?', '&')
        } else {
            rawBase
        }
        val params = buildList {
            if (encodedStartParam != null) add("start=$encodedStartParam")
            if (initParam != null && !base.contains("init=")) add("init=$initParam")
        }
        if (params.isEmpty()) return base
        val sep = if (base.contains("?")) "&" else "?"
        return "$base$sep${params.joinToString("&")}"
    }
}

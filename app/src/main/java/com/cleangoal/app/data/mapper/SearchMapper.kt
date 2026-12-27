package com.cleangoal.app.data.mapper

import com.cleangoal.app.data.remote.dto.SearchMatchesBlockDto
import com.cleangoal.app.data.remote.dto.SearchPlayerDto
import com.cleangoal.app.data.remote.dto.SearchResponseDto
import com.cleangoal.app.data.remote.dto.SearchTeamDto
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.data.remote.dto.asStringOrNull
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

object SearchMapper {

    fun mapSearchTeams(dtos: List<SearchTeamDto>): List<SearchTeamItem> = dtos.mapNotNull { item ->
        val rawId = item.teamId.asStringOrNull()?.takeIf { it.isNotBlank() }
            ?: item.rawId.asStringOrEmpty()
        val teamId = IdNormalizer.toPrefixedEntityId(rawId)
        val cleanName = IdNormalizer.stripHtmlTags(item.teamName)
        if (teamId.isEmpty() || cleanName.isEmpty()) return@mapNotNull null
        SearchTeamItem(
            teamId = teamId,
            name = cleanName,
            logoUrl = item.teamImg?.trim()?.takeIf { it.isNotEmpty() },
            country = item.country?.trim().orEmpty(),
        )
    }

    fun mapSearchPlayers(dtos: List<SearchPlayerDto>): List<SearchPlayerItem> = dtos.mapNotNull { item ->
        val rawId = item.personId.asStringOrNull()?.takeIf { it.isNotBlank() }
            ?: item.rawId.asStringOrEmpty()
        val playerId = IdNormalizer.toPrefixedEntityId(rawId)
        val cleanName = IdNormalizer.stripHtmlTags(item.personName)
        if (playerId.isEmpty() || cleanName.isEmpty()) return@mapNotNull null
        SearchPlayerItem(
            playerId = playerId,
            name = cleanName,
            avatarUrl = item.personImg?.trim()?.takeIf { it.isNotEmpty() },
            teamName = IdNormalizer.stripHtmlTags(item.team.orEmpty()),
            position = item.position?.trim().orEmpty(),
        )
    }

    /**
     * Parses polymorphic `matches`: JsonObject `{"title":"赛程","data":[...]}` OR empty JsonArray `[]`.
     */
    fun mapSearchMatches(
        matchesElement: JsonElement?,
        filterEngine: ContentFilterEngine,
        json: Json,
    ): List<MatchSummary> {
        if (matchesElement !is JsonObject) return emptyList()
        val block = runCatching {
            json.decodeFromJsonElement<SearchMatchesBlockDto>(matchesElement)
        }.getOrNull() ?: return emptyList()

        return block.data.mapNotNull { item ->
            val cmpType = item.cmpType?.trim()?.lowercase()
            if (!cmpType.isNullOrEmpty() && cmpType != "soccer") return@mapNotNull null
            if (!filterEngine.isFootballCompetition(item.competitionName, item.competitionId.asStringOrNull())) {
                return@mapNotNull null
            }
            MatchMapper.mapMatchListItem(item)
        }
    }

    fun mapSearchResult(
        query: String,
        dto: SearchResponseDto,
        extraArticles: List<NewsArticle>,
        filterEngine: ContentFilterEngine,
        json: Json,
        strictAntiBettingFilter: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
    ): SearchResult {
        val teams = mapSearchTeams(dto.teams)
        val players = mapSearchPlayers(dto.players)
        val matches = mapSearchMatches(dto.matches, filterEngine, json)
        val (apiNews, droppedNews) = NewsMapper.filterAndMapArticles(
            items = dto.news,
            filterEngine = filterEngine,
            strictAntiBettingFilter = strictAntiBettingFilter,
            mutedKeywords = mutedKeywords,
            footballOnly = true,
        )
        filterEngine.recordPurified(droppedNews)

        val mergedArticles = (apiNews + extraArticles)
            .filterNot {
                filterEngine.shouldFilterNewsArticle(
                    article = it,
                    strictAntiBettingFilter = strictAntiBettingFilter,
                    footballOnly = true,
                    mutedKeywords = mutedKeywords,
                )
            }
            .distinctBy { it.id }

        return SearchResult(
            query = query,
            teams = teams,
            players = players,
            matches = matches,
            articles = mergedArticles,
        )
    }
}

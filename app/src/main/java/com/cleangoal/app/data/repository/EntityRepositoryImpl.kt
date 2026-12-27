package com.cleangoal.app.data.repository

import com.cleangoal.app.data.mapper.EntityMapper
import com.cleangoal.app.data.mapper.NewsMapper
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.PopularClubs
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.repository.EntityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EntityRepositoryImpl(
    private val feedApi: FeedApiService,
    private val statsApi: StatsApiService,
    private val contentFilterEngine: ContentFilterEngine,
    private val strictAntiBettingProvider: suspend () -> Boolean = { true },
    private val mutedKeywordsProvider: suspend () -> Set<String> = { emptySet() },
) : EntityRepository {

    override fun getPopularClubs(): List<PopularClubPreset> = PopularClubs.all

    override suspend fun getTeamProfile(teamId: String): Result<TeamProfile> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
                val dto = statsApi.getTeamDetail(normalizedId)
                EntityMapper.mapTeamProfile(normalizedId, dto)
            }
        }

    override suspend fun getTeamStatisticSummary(teamId: String): Result<TeamStatisticSummary> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
                val dto = statsApi.getTeamStatistic(normalizedId)
                EntityMapper.mapTeamStatisticSummary(normalizedId, dto)
            }
        }

    override suspend fun getTeamSchedule(teamId: String): Result<List<MatchSummary>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
                val dto = statsApi.getTeamSchedule(normalizedId)
                EntityMapper.mapTeamSchedule(dto)
            }
        }

    override suspend fun getTeamSquad(teamId: String): Result<List<TeamSquadGroup>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
                val dto = statsApi.getTeamMembers(normalizedId)
                EntityMapper.mapTeamSquad(dto)
            }
        }

    override suspend fun getTeamNews(teamId: String, nextPageUrl: String?): Result<NewsFeedPage> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(teamId)
                val dto = if (!nextPageUrl.isNullOrBlank()) {
                    require(!contentFilterEngine.isBlockedUrlOrScheme(nextPageUrl)) {
                        "Blocked team news URL rejected"
                    }
                    feedApi.getChannelFeedsByUrl(nextPageUrl.trim())
                } else {
                    feedApi.getChannelFeeds(entityId = normalizedId, type = "team")
                }
                NewsMapper.mapChannelFeedPage(
                    entityId = normalizedId,
                    dto = dto,
                    filterEngine = contentFilterEngine,
                    strictAntiBettingFilter = strictAntiBettingProvider(),
                    mutedKeywords = mutedKeywordsProvider(),
                )
            }
        }

    override suspend fun getPlayerProfile(playerId: String): Result<PlayerProfile> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(playerId)
                val dto = statsApi.getPersonDetail(normalizedId)
                EntityMapper.mapPlayerProfile(normalizedId, dto)
            }
        }

    override suspend fun getPlayerSeasonStats(playerId: String): Result<List<PlayerSeasonStat>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(playerId)
                val dtos = statsApi.getPersonStatistic(normalizedId)
                EntityMapper.mapPlayerSeasonStats(dtos)
            }
        }

    override suspend fun getPlayerNews(playerId: String, nextPageUrl: String?): Result<NewsFeedPage> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val normalizedId = IdNormalizer.toPrefixedEntityId(playerId)
                val dto = if (!nextPageUrl.isNullOrBlank()) {
                    require(!contentFilterEngine.isBlockedUrlOrScheme(nextPageUrl)) {
                        "Blocked player news URL rejected"
                    }
                    feedApi.getChannelFeedsByUrl(nextPageUrl.trim())
                } else {
                    feedApi.getChannelFeeds(entityId = normalizedId, type = "person")
                }
                NewsMapper.mapChannelFeedPage(
                    entityId = normalizedId,
                    dto = dto,
                    filterEngine = contentFilterEngine,
                    strictAntiBettingFilter = strictAntiBettingProvider(),
                    mutedKeywords = mutedKeywordsProvider(),
                )
            }
        }
}

package com.cleangoal.app.data.repository

import com.cleangoal.app.data.mapper.CompetitionMapper
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.SeasonItem
import com.cleangoal.app.domain.repository.CompetitionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CompetitionRepositoryImpl(
    private val feedApi: FeedApiService,
    private val statsApi: StatsApiService,
    private val contentFilterEngine: ContentFilterEngine = ContentFilterEngine(),
) : CompetitionRepository {

    override suspend fun getCleanCompetitions(): Result<List<CompetitionMenuItem>> =
        withContext(Dispatchers.IO) {
            val remoteResult = suspendRunCatching {
                val dto = feedApi.getDataMenu()
                CompetitionMapper.mapCleanCompetitions(dto, contentFilterEngine)
            }
            remoteResult.recover { CompetitionMapper.DEFAULT_MAJOR_COMPETITIONS }
        }

    override suspend fun getSeasons(competitionId: String): Result<List<SeasonItem>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val rawCompId = IdNormalizer.toRawCompetitionId(competitionId)
                val dtos = statsApi.getSeasons(competitionId = rawCompId)
                CompetitionMapper.mapSeasons(dtos)
            }
        }

    override suspend fun getStandings(
        competitionId: String,
        seasonId: String,
    ): Result<CompetitionStandings> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val dto = statsApi.getStandings(seasonId = seasonId.trim())
            CompetitionMapper.mapStandings(
                competitionId = competitionId,
                seasonId = seasonId.trim(),
                dto = dto,
            )
        }
    }

    override suspend fun getPlayerRankings(
        seasonId: String,
        type: String,
    ): Result<List<PlayerRankingRow>> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val dto = statsApi.getPlayerRankings(
                seasonId = seasonId.trim(),
                type = type.trim(),
            )
            CompetitionMapper.mapPlayerRankings(dto)
        }
    }

    override suspend fun getSchedule(
        seasonId: String,
        roundId: String?,
        gameweek: String?,
    ): Result<CompetitionSchedule> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val dto = statsApi.getSchedule(
                seasonId = seasonId.trim(),
                roundId = roundId?.trim()?.takeIf { it.isNotEmpty() },
                gameweek = gameweek?.trim()?.takeIf { it.isNotEmpty() },
            )
            CompetitionMapper.mapSchedule(
                dto = dto,
                requestedRoundId = roundId,
                requestedGameweek = gameweek,
            )
        }
    }
}

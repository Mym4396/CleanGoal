package com.cleangoal.app.domain.repository

import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.SeasonItem

interface CompetitionRepository {
    suspend fun getCleanCompetitions(): Result<List<CompetitionMenuItem>>
    suspend fun getSeasons(competitionId: String): Result<List<SeasonItem>>
    suspend fun getStandings(competitionId: String, seasonId: String): Result<CompetitionStandings>
    suspend fun getPlayerRankings(seasonId: String, type: String): Result<List<PlayerRankingRow>>
    suspend fun getSchedule(
        seasonId: String,
        roundId: String? = null,
        gameweek: String? = null,
    ): Result<CompetitionSchedule>
}

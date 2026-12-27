package com.cleangoal.app.domain.repository

import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamStatisticSummary

interface EntityRepository {
    fun getPopularClubs(): List<PopularClubPreset>
    suspend fun getTeamProfile(teamId: String): Result<TeamProfile>
    suspend fun getTeamStatisticSummary(teamId: String): Result<TeamStatisticSummary>
    suspend fun getTeamSchedule(teamId: String): Result<List<MatchSummary>>
    suspend fun getTeamSquad(teamId: String): Result<List<TeamSquadGroup>>
    suspend fun getTeamNews(teamId: String, nextPageUrl: String? = null): Result<NewsFeedPage>
    suspend fun getPlayerProfile(playerId: String): Result<PlayerProfile>
    suspend fun getPlayerSeasonStats(playerId: String): Result<List<PlayerSeasonStat>>
    suspend fun getPlayerNews(playerId: String, nextPageUrl: String? = null): Result<NewsFeedPage>
}

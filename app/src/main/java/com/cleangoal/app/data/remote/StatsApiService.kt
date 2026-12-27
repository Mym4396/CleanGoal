package com.cleangoal.app.data.remote

import com.cleangoal.app.data.remote.dto.LiveRealtimeResponseDto
import com.cleangoal.app.data.remote.dto.PersonDetailResponseDto
import com.cleangoal.app.data.remote.dto.PersonRankingResponseDto
import com.cleangoal.app.data.remote.dto.PersonSeasonStatDto
import com.cleangoal.app.data.remote.dto.ScheduleResponseDto
import com.cleangoal.app.data.remote.dto.SeasonDto
import com.cleangoal.app.data.remote.dto.StandingResponseDto
import com.cleangoal.app.data.remote.dto.TeamDetailResponseDto
import com.cleangoal.app.data.remote.dto.TeamMemberResponseDto
import com.cleangoal.app.data.remote.dto.TeamScheduleResponseDto
import com.cleangoal.app.data.remote.dto.TeamStatisticResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit service for the configured stats base URL (`DataSourceConfig.STATS_BASE_URL`).
 * Strictly football statistics only.
 */
interface StatsApiService {
    @GET("soccer/biz/zc/live/realtime")
    suspend fun getLiveRealtimeScores(): LiveRealtimeResponseDto

    @GET("soccer/biz/data/seasons")
    suspend fun getSeasons(
        @Query("competition_id") competitionId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 714,
        @Query("platform") platform: String = "ios",
        @Query("language") language: String = "zh-cn",
    ): List<SeasonDto>

    @GET("soccer/biz/data/standing")
    suspend fun getStandings(
        @Query("season_id") seasonId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 714,
        @Query("platform") platform: String = "ios",
        @Query("language") language: String = "zh-cn",
    ): StandingResponseDto

    @GET("soccer/biz/data/person_ranking")
    suspend fun getPlayerRankings(
        @Query("season_id") seasonId: String,
        @Query("type") type: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 714,
        @Query("platform") platform: String = "ios",
    ): PersonRankingResponseDto

    @GET("soccer/biz/data/schedule")
    suspend fun getSchedule(
        @Query("season_id") seasonId: String,
        @Query("round_id") roundId: String? = null,
        @Query("gameweek") gameweek: String? = null,
        @Query("app") app: String = "dqd",
        @Query("platform") platform: String = "ios",
        @Query("version") version: Int = 714,
    ): ScheduleResponseDto

    @GET("soccer/biz/dqd/team/detail/{teamId}")
    suspend fun getTeamDetail(
        @Path("teamId") teamId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
        @Query("platform") platform: String = "android",
    ): TeamDetailResponseDto

    @GET("soccer/biz/dqd/team/statistic/{teamId}")
    suspend fun getTeamStatistic(
        @Path("teamId") teamId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
        @Query("platform") platform: String = "android",
    ): TeamStatisticResponseDto

    @GET("soccer/biz/dqd/team/schedule/{teamId}")
    suspend fun getTeamSchedule(
        @Path("teamId") teamId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
        @Query("platform") platform: String = "android",
    ): TeamScheduleResponseDto

    @GET("soccer/biz/dqd/v1/team/member/{teamId}")
    suspend fun getTeamMembers(
        @Path("teamId") teamId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
    ): TeamMemberResponseDto

    @GET("soccer/biz/dqd/person/detail/{personId}")
    suspend fun getPersonDetail(
        @Path("personId") personId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
        @Query("platform") platform: String = "android",
    ): PersonDetailResponseDto

    @GET("soccer/biz/dqd/person/statistic/{personId}")
    suspend fun getPersonStatistic(
        @Path("personId") personId: String,
        @Query("app") app: String = "dqd",
        @Query("version") version: Int = 830,
        @Query("platform") platform: String = "android",
    ): List<PersonSeasonStatDto>
}

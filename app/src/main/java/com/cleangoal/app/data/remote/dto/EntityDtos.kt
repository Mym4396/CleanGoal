package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

// Team Detail: sport-data .../soccer/biz/dqd/team/detail/{teamId}
@Serializable
data class TeamDetailResponseDto(
    @SerialName("base_info") val baseInfo: TeamBaseInfoDto? = null,
    @SerialName("trophy_info") val trophyInfo: List<TeamTrophyDto> = emptyList(),
)

@Serializable
data class TeamBaseInfoDto(
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String = "",
    @SerialName("team_en_name") val teamEnName: String? = null,
    @SerialName("team_logo") val teamLogo: String? = null,
    val country: String? = null,
    val city: String? = null,
    val founded: JsonPrimitive? = null,
    @SerialName("venue_name") val venueName: String? = null,
    @SerialName("venue_capacity") val venueCapacity: JsonPrimitive? = null,
)

@Serializable
data class TeamTrophyDto(
    @SerialName("competition_name") val competitionName: String = "",
    val times: JsonPrimitive? = null,
    val lists: List<TeamTrophySeasonDto> = emptyList(),
)

@Serializable
data class TeamTrophySeasonDto(
    @SerialName("season_name") val seasonName: String = "",
)

// Team Statistic: sport-data .../soccer/biz/dqd/team/statistic/{teamId}
@Serializable
data class TeamStatisticResponseDto(
    @SerialName("season_list") val seasonList: List<TeamStatSeasonDto> = emptyList(),
    val season: TeamSeasonOverviewDto? = null,
    @SerialName("score_board") val scoreBoard: TeamScoreBoardDto? = null,
    val person: List<TeamLeaderDto> = emptyList(),
)

@Serializable
data class TeamStatSeasonDto(
    val id: JsonPrimitive? = null,
    val name: String = "",
    val current: Boolean = false,
)

@Serializable
data class TeamSeasonOverviewDto(
    val rank: JsonPrimitive? = null,
    val matches: TeamRecordMatchesDto? = null,
)

@Serializable
data class TeamRecordMatchesDto(
    val win: JsonPrimitive? = null,
    val draw: JsonPrimitive? = null,
    val lose: JsonPrimitive? = null,
)

@Serializable
data class TeamScoreBoardDto(
    val name: String? = null,
    val teams: List<TeamScoreBoardRowDto> = emptyList(),
)

@Serializable
data class TeamScoreBoardRowDto(
    val rank: JsonPrimitive? = null,
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("club_name") val clubName: String? = null,
    @SerialName("team_name") val teamName: String? = null,
    @SerialName("team_logo") val teamLogo: String? = null,
    @SerialName("matches_total") val matchesTotal: JsonPrimitive? = null,
    @SerialName("matches_won") val matchesWon: JsonPrimitive? = null,
    @SerialName("matches_draw") val matchesDraw: JsonPrimitive? = null,
    @SerialName("matches_lost") val matchesLost: JsonPrimitive? = null,
    @SerialName("goals_pro") val goalsPro: JsonPrimitive? = null,
    @SerialName("goals_against") val goalsAgainst: JsonPrimitive? = null,
    val points: JsonPrimitive? = null,
    @SerialName("cur_team") val curTeam: Int = 0,
)

@Serializable
data class TeamLeaderDto(
    val type: String = "",
    val person: TeamLeaderPersonDto? = null,
    val number: JsonPrimitive? = null,
)

@Serializable
data class TeamLeaderPersonDto(
    val id: JsonPrimitive? = null,
    val name: String = "",
    val logo: String? = null,
)

// Team Schedule: sport-data .../soccer/biz/dqd/team/schedule/{teamId}
@Serializable
data class TeamScheduleResponseDto(
    val data: List<MatchListItemDto> = emptyList(),
)

// Team Members: sport-data .../soccer/biz/dqd/v1/team/member/{teamId}
@Serializable
data class TeamMemberResponseDto(
    val code: Int = 0,
    val data: TeamMemberDataDto? = null,
)

@Serializable
data class TeamMemberDataDto(
    val list: List<TeamMemberGroupDto> = emptyList(),
)

@Serializable
data class TeamMemberGroupDto(
    val title: String = "",
    val type: String = "",
    val data: List<TeamMemberDto> = emptyList(),
)

@Serializable
data class TeamMemberDto(
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    @SerialName("person_name") val personName: String = "",
    @SerialName("person_en_name") val personEnName: String? = null,
    @SerialName("person_logo") val personLogo: String? = null,
    val shirtnumber: JsonPrimitive? = null,
    val age: JsonPrimitive? = null,
    @SerialName("nationality_name") val nationalityName: String? = null,
    val type: String? = null,
)

// Player Detail: sport-data .../soccer/biz/dqd/person/detail/{personId}
@Serializable
data class PersonDetailResponseDto(
    @SerialName("base_info") val baseInfo: PersonBaseInfoDto? = null,
    @SerialName("honor_info") val honorInfo: List<PersonHonorDto> = emptyList(),
    @SerialName("trophy_info") val trophyInfo: List<TeamTrophyDto> = emptyList(),
    // Polymorphic: JsonObject with styles/strength/weakness OR null / empty JsonArray []
    @SerialName("character_info") val characterInfo: JsonElement? = null,
)

@Serializable
data class PersonBaseInfoDto(
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    @SerialName("person_name") val personName: String = "",
    @SerialName("person_en_name") val personEnName: String? = null,
    @SerialName("person_logo") val personLogo: String? = null,
    val nationality: String? = null,
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    val height: JsonPrimitive? = null,
    val weight: JsonPrimitive? = null,
    val foot: String? = null,
    val position: String? = null,
    @SerialName("team_info") val teamInfo: PersonTeamInfoDto? = null,
)

@Serializable
data class PersonTeamInfoDto(
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String? = null,
    @SerialName("team_logo") val teamLogo: String? = null,
    val shirtnumber: JsonPrimitive? = null,
    val role: String? = null,
)

@Serializable
data class PersonHonorDto(
    val name: String = "",
    val times: JsonPrimitive? = null,
)

// Player Season Stats: sport-data .../soccer/biz/dqd/person/statistic/{personId}
@Serializable
data class PersonSeasonStatDto(
    @SerialName("season_name") val seasonName: String = "",
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String = "",
    val appearances: JsonPrimitive? = null,
    val lineups: JsonPrimitive? = null,
    val goals: JsonPrimitive? = null,
    val assists: JsonPrimitive? = null,
    @SerialName("yellow_cards") val yellowCards: JsonPrimitive? = null,
    @SerialName("red_cards") val redCards: JsonPrimitive? = null,
)

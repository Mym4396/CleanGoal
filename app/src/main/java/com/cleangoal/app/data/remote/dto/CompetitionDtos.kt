package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class DataMenuResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    val data: DataMenuDataDto? = null,
)

@Serializable
data class DataMenuDataDto(
    val list: List<DataMenuCategoryDto> = emptyList(),
)

@Serializable
data class DataMenuCategoryDto(
    val title: String = "",
    val data: List<DataMenuCompetitionDto> = emptyList(),
)

@Serializable
data class DataMenuCompetitionDto(
    val id: JsonPrimitive? = null,
    val label: String = "",
    val logo: String? = null,
    @SerialName("competition_id") val competitionId: JsonPrimitive? = null,
    @SerialName("season_id") val seasonId: JsonPrimitive? = null,
)

@Serializable
data class SeasonDto(
    @SerialName("season_id") val seasonId: JsonPrimitive? = null,
    @SerialName("season_name") val seasonName: String = "",
)

@Serializable
data class StandingResponseDto(
    val template: String? = null,
    val content: StandingContentDto? = null,
)

@Serializable
data class StandingContentDto(
    val description: String? = null,
    val rounds: List<StandingRoundWrapperDto> = emptyList(),
)

@Serializable
data class StandingRoundWrapperDto(
    val content: StandingRoundContentDto? = null,
)

@Serializable
data class StandingRoundContentDto(
    val name: String = "",
    val data: List<StandingRowDto> = emptyList(),
    val desc: List<StandingZoneDto> = emptyList(),
)

@Serializable
data class StandingZoneDto(
    val from: JsonPrimitive? = null,
    val to: JsonPrimitive? = null,
    val color: String? = null,
    val text: String = "",
)

@Serializable
data class StandingRowDto(
    val rank: JsonPrimitive? = null,
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String = "",
    @SerialName("team_logo") val teamLogo: String? = null,
    @SerialName("matches_total") val matchesTotal: JsonPrimitive? = null,
    @SerialName("matches_won") val matchesWon: JsonPrimitive? = null,
    @SerialName("matches_draw") val matchesDraw: JsonPrimitive? = null,
    @SerialName("matches_lost") val matchesLost: JsonPrimitive? = null,
    @SerialName("goals_pro") val goalsPro: JsonPrimitive? = null,
    @SerialName("goals_against") val goalsAgainst: JsonPrimitive? = null,
    val points: JsonPrimitive? = null,
    val instruction: JsonElement? = null,
)

@Serializable
data class PersonRankingResponseDto(
    val template: String? = null,
    val content: PersonRankingContentDto? = null,
)

@Serializable
data class PersonRankingContentDto(
    val data: List<PersonRankingRowDto> = emptyList(),
)

@Serializable
data class PersonRankingRowDto(
    val rank: JsonPrimitive? = null,
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    @SerialName("person_name") val personName: String = "",
    @SerialName("person_logo") val personLogo: String? = null,
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String? = null,
    @SerialName("row_1") val row1: String? = null,
    @SerialName("team_logo") val teamLogo: String? = null,
    val count: JsonPrimitive? = null,
    @SerialName("row_2") val row2: JsonPrimitive? = null,
)

@Serializable
data class ScheduleResponseDto(
    val template: String? = null,
    val content: ScheduleContentDto? = null,
)

@Serializable
data class ScheduleContentDto(
    val rounds: List<ScheduleRoundDto> = emptyList(),
    val matches: List<ScheduleMatchDto> = emptyList(),
)

@Serializable
data class ScheduleRoundDto(
    val name: String = "",
    val url: String? = null,
    val params: ScheduleRoundParamsDto? = null,
)

@Serializable
data class ScheduleRoundParamsDto(
    @SerialName("season_id") val seasonId: JsonPrimitive? = null,
    @SerialName("round_id") val roundId: JsonPrimitive? = null,
    val gameweek: JsonPrimitive? = null,
)

@Serializable
data class ScheduleMatchDto(
    @SerialName("match_id") val matchId: JsonPrimitive? = null,
    @SerialName("competition_id") val competitionId: JsonPrimitive? = null,
    @SerialName("competition_name") val competitionName: String? = null,
    @SerialName("team_A_id") val teamAId: JsonPrimitive? = null,
    @SerialName("team_A_name") val teamAName: String = "",
    @SerialName("team_A_logo") val teamALogo: String? = null,
    @SerialName("team_B_id") val teamBId: JsonPrimitive? = null,
    @SerialName("team_B_name") val teamBName: String = "",
    @SerialName("team_B_logo") val teamBLogo: String? = null,
    @SerialName("fs_A") val fsA: JsonPrimitive? = null,
    @SerialName("fs_B") val fsB: JsonPrimitive? = null,
    @SerialName("ps_A") val psA: JsonPrimitive? = null,
    @SerialName("ps_B") val psB: JsonPrimitive? = null,
    @SerialName("start_play") val startPlay: String? = null,
    val status: String? = null,
    val minute: JsonPrimitive? = null,
    @SerialName("minute_extra") val minuteExtra: JsonPrimitive? = null,
)

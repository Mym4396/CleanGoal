package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class MatchMenuResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    val data: MatchMenuDataDto? = null,
)

@Serializable
data class MatchMenuDataDto(
    val list: List<MatchMenuTabDto> = emptyList(),
)

@Serializable
data class MatchMenuTabDto(
    val id: JsonPrimitive? = null,
    val label: String = "",
    val type: String? = null,
    val api: String? = null,
    @SerialName("league_id") val leagueId: JsonPrimitive? = null,
)

@Serializable
data class MatchListResponseDto(
    val list: List<MatchListItemDto> = emptyList(),
    val prevDate: String? = null,
    val nextDate: String? = null,
)

@Serializable
data class MatchListItemDto(
    @SerialName("match_id") val matchId: JsonPrimitive? = null,
    @SerialName("relate_type") val relateType: String? = null,
    @SerialName("competition_id") val competitionId: JsonPrimitive? = null,
    @SerialName("competition_name") val competitionName: String? = null,
    @SerialName("round_name") val roundName: String? = null,
    val gameweek: String? = null,
    @SerialName("match_title") val matchTitle: String? = null,
    @SerialName("team_A_id") val teamAId: JsonPrimitive? = null,
    @SerialName("team_A_name") val teamAName: String = "",
    @SerialName("team_A_logo") val teamALogo: String? = null,
    @SerialName("team_B_id") val teamBId: JsonPrimitive? = null,
    @SerialName("team_B_name") val teamBName: String = "",
    @SerialName("team_B_logo") val teamBLogo: String? = null,
    val status: String? = null,
    @SerialName("fs_A") val fsA: JsonPrimitive? = null,
    @SerialName("fs_B") val fsB: JsonPrimitive? = null,
    @SerialName("hts_A") val htsA: JsonPrimitive? = null,
    @SerialName("hts_B") val htsB: JsonPrimitive? = null,
    @SerialName("ps_A") val psA: JsonPrimitive? = null,
    @SerialName("ps_B") val psB: JsonPrimitive? = null,
    @SerialName("rc_A") val rcA: JsonPrimitive? = null,
    @SerialName("rc_B") val rcB: JsonPrimitive? = null,
    val minute: JsonPrimitive? = null,
    @SerialName("minute_extra") val minuteExtra: JsonPrimitive? = null,
    @SerialName("minute_period") val minutePeriod: String? = null,
    @SerialName("start_play") val startPlay: String? = null,
    @SerialName("sort_timestamp") val sortTimestamp: JsonPrimitive? = null,
    @SerialName("cmp_type") val cmpType: String? = null,
)

// Live realtime scores from stats endpoint soccer/biz/zc/live/realtime
@Serializable
data class LiveRealtimeResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    val data: LiveRealtimeDataDto? = null,
)

@Serializable
data class LiveRealtimeDataDto(
    val matches: List<LiveRealtimeMatchDto> = emptyList(),
)

@Serializable
data class LiveRealtimeMatchDto(
    @SerialName("match_id") val matchId: JsonPrimitive? = null,
    val id: JsonPrimitive? = null,
    val competition: LiveRealtimeCompetitionDto? = null,
    @SerialName("team_A") val teamA: LiveRealtimeTeamDto? = null,
    @SerialName("team_B") val teamB: LiveRealtimeTeamDto? = null,
    val status: String? = null,
    val period: String? = null,
    val minute: JsonPrimitive? = null,
    @SerialName("minute_extra") val minuteExtra: JsonPrimitive? = null,
    @SerialName("start_play") val startPlay: String? = null,
    val round: MatchRoundDto? = null,
)

@Serializable
data class LiveRealtimeCompetitionDto(
    val id: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("short_name") val shortName: String? = null,
    @SerialName("cmp_type") val cmpType: String? = null,
    val type: String? = null,
)

@Serializable
data class LiveRealtimeTeamDto(
    val id: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("short_name") val shortName: String? = null,
    val logo: String? = null,
    val fs: JsonPrimitive? = null,
    val hts: JsonPrimitive? = null,
    val ps: JsonPrimitive? = null,
    val rc: JsonPrimitive? = null,
)

// Shared mobile/match/* header
@Serializable
data class MatchHeaderDto(
    val id: JsonPrimitive? = null,
    val competition: MatchCompetitionDto? = null,
    val season: MatchSeasonDto? = null,
    val round: MatchRoundDto? = null,
    @SerialName("team_A") val teamA: MatchTeamDto? = null,
    @SerialName("team_B") val teamB: MatchTeamDto? = null,
    val venue: MatchVenueDto? = null,
    @SerialName("start_play") val startPlay: String? = null,
    val status: String? = null,
    val period: String? = null,
    val minute: JsonPrimitive? = null,
    @SerialName("minute_extra") val minuteExtra: JsonPrimitive? = null,
    val weather: String? = null,
    val temperature: String? = null,
)

@Serializable
data class MatchCompetitionDto(
    val id: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("short_name") val shortName: String? = null,
)

@Serializable
data class MatchSeasonDto(
    val id: JsonPrimitive? = null,
    @SerialName("season_id") val seasonId: JsonPrimitive? = null,
    val name: String? = null,
)

@Serializable
data class MatchRoundDto(
    val id: JsonPrimitive? = null,
    val name: String? = null,
    val gameweek: JsonPrimitive? = null,
)

@Serializable
data class MatchTeamDto(
    val id: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("short_name") val shortName: String? = null,
    val logo: String? = null,
    val fs: JsonPrimitive? = null,
    val hts: JsonPrimitive? = null,
    val ps: JsonPrimitive? = null,
    val rank: JsonElement? = null,
)

@Serializable
data class MatchVenueDto(
    val name: String? = null,
    val city: String? = null,
    val capacity: JsonPrimitive? = null,
)

// 5.1 mobile/match/situation/{matchId}
@Serializable
data class MatchSituationResponseDto(
    val match: MatchHeaderDto? = null,
    val info: MatchSituationInfoDto? = null,
    val matchid: JsonPrimitive? = null,
)

@Serializable
data class MatchSituationInfoDto(
    val status: String? = null,
    // Polymorphic: JsonObject (Map<minute, MinuteEventsDto>) OR empty JsonArray [].
    val events: JsonElement? = null,
    val statistics: MatchStatisticsBlockDto? = null,
)

@Serializable
data class MinuteEventsDto(
    val minute: String? = null,
    val teamAEvents: List<MatchEventItemDto> = emptyList(),
    val teamBEvents: List<MatchEventItemDto> = emptyList(),
)

@Serializable
data class MatchEventItemDto(
    @SerialName("event_pic") val eventPic: String? = null,
    val person: String = "",
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    @SerialName("person_href") val personHref: String? = null,
)

@Serializable
data class MatchStatisticsBlockDto(
    val list: List<MatchStatRowDto> = emptyList(),
)

@Serializable
data class MatchStatRowDto(
    val type: String = "",
    @SerialName("team_A") val teamA: MatchStatSideDto? = null,
    @SerialName("team_B") val teamB: MatchStatSideDto? = null,
)

@Serializable
data class MatchStatSideDto(
    val value: JsonPrimitive? = null,
    val per: JsonPrimitive? = null,
)

// 5.2 mobile/match/lineup/{matchId}
@Serializable
data class MatchLineupResponseDto(
    val match: MatchHeaderDto? = null,
    val info: MatchLineupInfoDto? = null,
    val matchid: JsonPrimitive? = null,
)

@Serializable
data class MatchLineupInfoDto(
    val base: MatchLineupBaseDto? = null,
    val lineup: List<LineupPairDto> = emptyList(),
    val sub: List<LineupPairDto> = emptyList(),
)

@Serializable
data class MatchLineupBaseDto(
    val field: String? = null,
    val referee: String? = null,
    val weather: String? = null,
    val temperature: String? = null,
)

@Serializable
data class LineupPairDto(
    @SerialName("team_A") val teamA: LineupPlayerDto? = null,
    @SerialName("team_B") val teamB: LineupPlayerDto? = null,
)

@Serializable
data class LineupPlayerDto(
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    val person: String = "",
    val captain: Int = 0,
    val shirtnumber: JsonPrimitive? = null,
    @SerialName("position_x") val positionX: String? = null,
    @SerialName("position_y") val positionY: String? = null,
    @SerialName("formation_place") val formationPlace: Int = 0,
    @SerialName("person_logo") val personLogo: String? = null,
    val position: String? = null,
    val events: List<LineupPlayerEventDto> = emptyList(),
)

@Serializable
data class LineupPlayerEventDto(
    val type: String? = null,
    val minute: JsonPrimitive? = null,
    @SerialName("event_pic") val eventPic: String? = null,
)

// 5.3 mobile/match/analysis/{matchId}
// LAYER 4 ODDS STRIPPING: has_odds, asia_companys, euro_companys are INTENTIONALLY OMITTED.
@Serializable
data class MatchAnalysisResponseDto(
    val match: MatchHeaderDto? = null,
    val info: MatchAnalysisInfoDto? = null,
    val matchid: JsonPrimitive? = null,
)

@Serializable
data class MatchAnalysisInfoDto(
    @SerialName("battle_history") val battleHistory: BattleHistoryDto? = null,
    @SerialName("recent_record") val recentRecord: RecentRecordDto? = null,
    val sideline: SidelineDto? = null,
)

@Serializable
data class BattleHistoryDto(
    val name: String? = null,
    @SerialName("team_A") val teamA: WinDrawLoseDto? = null,
    @SerialName("team_B") val teamB: WinDrawLoseDto? = null,
    val list: List<AnalysisMatchRecordDto> = emptyList(),
)

@Serializable
data class WinDrawLoseDto(
    val win: Int = 0,
    val draw: Int = 0,
    val lose: Int = 0,
)

@Serializable
data class RecentRecordDto(
    val name: String? = null,
    @SerialName("team_A") val teamA: List<AnalysisMatchRecordDto> = emptyList(),
    @SerialName("team_B") val teamB: List<AnalysisMatchRecordDto> = emptyList(),
)

@Serializable
data class AnalysisMatchRecordDto(
    val date: String? = null,
    val year: String? = null,
    val competition: String? = null,
    @SerialName("team_A_name") val teamAName: String = "",
    @SerialName("team_A_logo") val teamALogo: String? = null,
    @SerialName("team_A_href") val teamAHref: String? = null,
    @SerialName("team_B_name") val teamBName: String = "",
    @SerialName("team_B_logo") val teamBLogo: String? = null,
    @SerialName("team_B_href") val teamBHref: String? = null,
    @SerialName("match_href") val matchHref: String? = null,
    val score: String? = null,
)

@Serializable
data class SidelineDto(
    val name: String? = null,
    @SerialName("team_A") val teamA: JsonElement? = null,
    @SerialName("team_B") val teamB: JsonElement? = null,
)

// 5.4 mobile/match/highlights/{matchId}
@Serializable
data class MatchHighlightsResponseDto(
    val match: MatchHeaderDto? = null,
    val info: MatchHighlightsInfoDto? = null,
    val matchid: JsonPrimitive? = null,
)

@Serializable
data class MatchHighlightsInfoDto(
    val status: String? = null,
    val gifCollection: JsonElement? = null,
    val article: String? = null,
    val content: String? = null,
)

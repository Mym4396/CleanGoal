package com.cleangoal.app.domain.model

data class CompetitionMenuItem(
    val competitionId: String,
    val name: String,
    val logoUrl: String? = null,
    val currentSeasonId: String,
    val categoryName: String = "热门",
)

data class SeasonItem(
    val seasonId: String,
    val seasonName: String,
)

enum class StandingZoneType {
    UCL,
    UEL,
    UECL_OR_PLAYOFF,
    RELEGATION,
    CUSTOM,
}

data class StandingZone(
    val fromIndex: Int,
    val toIndex: Int,
    val label: String,
    val colorHex: String? = null,
    val zoneType: StandingZoneType,
)

data class StandingRow(
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogo: String? = null,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val zoneType: StandingZoneType? = null,
    val deductionNote: String? = null,
)

data class StandingGroup(
    val groupName: String,
    val rows: List<StandingRow>,
    val zones: List<StandingZone>,
)

data class CompetitionStandings(
    val competitionId: String,
    val seasonId: String,
    val groups: List<StandingGroup>,
    val rulesDescription: String? = null,
)

data class PlayerRankingRow(
    val rank: Int,
    val playerId: String,
    val playerName: String,
    val playerAvatar: String? = null,
    val teamId: String,
    val teamName: String,
    val teamLogo: String? = null,
    val valueDisplay: String,
)

data class TeamRankingRow(
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogo: String? = null,
    val valueDisplay: String,
)

data class ScheduleRound(
    val name: String,
    val roundId: String,
    val gameweek: String,
    val url: String? = null,
)

data class CompetitionSchedule(
    val rounds: List<ScheduleRound>,
    val selectedRoundIndex: Int,
    val matches: List<MatchSummary>,
)

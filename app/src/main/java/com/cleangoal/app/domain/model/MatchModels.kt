package com.cleangoal.app.domain.model

enum class MatchStatus {
    FIXTURE,
    PLAYING,
    PLAYED,
    POSTPONED,
}

data class MatchTab(
    val id: String,
    val label: String,
    val leagueId: String? = null,
    val apiPath: String? = null,
    val isLocalFollowing: Boolean = false,
)

data class MatchSummary(
    val matchId: String,
    val competitionId: String,
    val competitionName: String,
    val roundLabel: String = "",
    val homeTeamId: String,
    val homeTeamName: String,
    val homeTeamLogo: String? = null,
    val awayTeamId: String,
    val awayTeamName: String,
    val awayTeamLogo: String? = null,
    val status: MatchStatus,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val homeHalftimeScore: Int? = null,
    val awayHalftimeScore: Int? = null,
    val homePenaltyScore: Int? = null,
    val awayPenaltyScore: Int? = null,
    val homeRedCards: Int = 0,
    val awayRedCards: Int = 0,
    val minuteDisplay: String? = null,
    val startTimeEpochMillis: Long,
)

data class MatchPage(
    val matches: List<MatchSummary>,
    val prevStartParam: String? = null,
    val nextStartParam: String? = null,
)

data class MatchDetailHeader(
    val matchId: String,
    val competitionId: String,
    val competitionName: String,
    val seasonId: String = "",
    val roundLabel: String = "",
    val status: MatchStatus,
    val minuteDisplay: String? = null,
    val startTimeEpochMillis: Long,
    val homeTeamId: String,
    val homeTeamName: String,
    val homeTeamLogo: String? = null,
    val homeRank: Int? = null,
    val homeScore: Int? = null,
    val homeHalftimeScore: Int? = null,
    val homePenaltyScore: Int? = null,
    val awayTeamId: String,
    val awayTeamName: String,
    val awayTeamLogo: String? = null,
    val awayRank: Int? = null,
    val awayScore: Int? = null,
    val awayHalftimeScore: Int? = null,
    val awayPenaltyScore: Int? = null,
    val venueName: String? = null,
    val referee: String? = null,
    val weather: String? = null,
    val temperature: String? = null,
)

enum class MatchEventType {
    GOAL,
    PENALTY_GOAL,
    OWN_GOAL,
    ASSIST,
    YELLOW_CARD,
    RED_CARD,
    SECOND_YELLOW,
    SUB_IN,
    SUB_OUT,
    OTHER,
}

data class MatchEvent(
    val minute: String,
    val isHomeTeam: Boolean,
    val type: MatchEventType,
    val playerId: String,
    val playerName: String,
    val iconUrl: String? = null,
)

data class MatchStatRow(
    val label: String,
    val homeDisplay: String,
    val awayDisplay: String,
    val homePercent: Float,
    val awayPercent: Float,
)

data class MatchSituation(
    val header: MatchDetailHeader,
    val events: List<MatchEvent>,
    val stats: List<MatchStatRow>,
)

data class LineupPlayerEvent(
    val type: MatchEventType,
    val minute: String,
)

data class LineupPlayer(
    val playerId: String,
    val name: String,
    val shirtNumber: String,
    val avatarUrl: String? = null,
    val isCaptain: Boolean = false,
    val positionLabel: String = "",
    val positionX: String? = null,
    val positionY: String? = null,
    val formationPlace: Int = 0,
    val events: List<LineupPlayerEvent> = emptyList(),
)

data class MatchLineups(
    val venueName: String? = null,
    val referee: String? = null,
    val weather: String? = null,
    val homeStarters: List<LineupPlayer>,
    val awayStarters: List<LineupPlayer>,
    val homeSubs: List<LineupPlayer>,
    val awaySubs: List<LineupPlayer>,
)

// Clean sports analysis ONLY — asia_companys, euro_companys, has_odds are NEVER present.
data class MatchAnalysis(
    val h2hSummary: H2HSummary? = null,
    val h2hMatches: List<MatchSummary> = emptyList(),
    val homeRecentMatches: List<MatchSummary> = emptyList(),
    val awayRecentMatches: List<MatchSummary> = emptyList(),
    val homeSidelines: List<SidelinePlayer> = emptyList(),
    val awaySidelines: List<SidelinePlayer> = emptyList(),
)

data class H2HSummary(
    val homeWins: Int,
    val draws: Int,
    val awayWins: Int,
)

data class SidelinePlayer(
    val playerId: String?,
    val playerName: String,
    val reason: String,
)

data class MatchHighlights(
    val videoUrl: String? = null,
    val summaryText: String? = null,
    val gifUrls: List<String> = emptyList(),
)

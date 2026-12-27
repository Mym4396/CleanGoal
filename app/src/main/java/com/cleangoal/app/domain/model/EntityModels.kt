package com.cleangoal.app.domain.model

data class PopularClubPreset(
    val teamId: String,
    val name: String,
    val league: String,
    val logoUrl: String? = null,
)

data class TeamProfile(
    val teamId: String,
    val name: String,
    val englishName: String = "",
    val logoUrl: String? = null,
    val country: String = "",
    val city: String = "",
    val founded: String = "",
    val venueName: String = "",
    val venueCapacity: String = "",
    val trophies: List<TeamTrophy> = emptyList(),
)

data class TeamTrophy(
    val competitionName: String,
    val count: Int,
    val seasons: List<String> = emptyList(),
)

data class TeamLeaderItem(
    val statLabel: String,
    val playerId: String,
    val playerName: String,
    val playerAvatar: String? = null,
    val value: String,
)

data class TeamStatisticSummary(
    val seasonName: String = "",
    val leagueRank: Int? = null,
    val won: Int = 0,
    val drawn: Int = 0,
    val lost: Int = 0,
    val points: Int? = null,
    val goalsFor: Int? = null,
    val goalsAgainst: Int? = null,
    val nearbyStandings: List<StandingRow> = emptyList(),
    val leaders: List<TeamLeaderItem> = emptyList(),
)

data class TeamSquadMember(
    val playerId: String,
    val name: String,
    val englishName: String = "",
    val avatarUrl: String? = null,
    val shirtNumber: String = "",
    val age: String = "",
    val nationality: String = "",
    val roleGroup: String,
)

data class TeamSquadGroup(
    val groupTitle: String,
    val members: List<TeamSquadMember>,
)

data class PlayerProfile(
    val playerId: String,
    val name: String,
    val englishName: String = "",
    val avatarUrl: String? = null,
    val nationality: String = "",
    val birthDate: String = "",
    val height: String = "",
    val weight: String = "",
    val preferredFoot: String = "",
    val currentTeamId: String? = null,
    val currentTeamName: String? = null,
    val currentTeamLogo: String? = null,
    val position: String = "",
    val shirtNumber: String = "",
    val styles: List<String> = emptyList(),
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val honors: List<String> = emptyList(),
)

data class PlayerSeasonStat(
    val seasonName: String,
    val teamId: String,
    val teamName: String,
    val appearances: Int,
    val lineups: Int,
    val goals: Int,
    val assists: Int,
    val yellowCards: Int,
    val redCards: Int,
)

data class PlayerMatchLogItem(
    val matchId: String,
    val competitionName: String,
    val opponentName: String,
    val scoreDisplay: String,
    val minutesPlayed: Int = 0,
    val goals: Int = 0,
    val assists: Int = 0,
    val startTimeEpochMillis: Long = 0L,
)

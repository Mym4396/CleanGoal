package com.cleangoal.app.data.mapper

import com.cleangoal.app.data.remote.dto.PersonDetailResponseDto
import com.cleangoal.app.data.remote.dto.PersonSeasonStatDto
import com.cleangoal.app.data.remote.dto.TeamDetailResponseDto
import com.cleangoal.app.data.remote.dto.TeamMemberResponseDto
import com.cleangoal.app.data.remote.dto.TeamScheduleResponseDto
import com.cleangoal.app.data.remote.dto.TeamStatisticResponseDto
import com.cleangoal.app.data.remote.dto.asIntOrNull
import com.cleangoal.app.data.remote.dto.asIntOrZero
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.data.remote.dto.asStringOrNull
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.PlayerProfile
import com.cleangoal.app.domain.model.PlayerSeasonStat
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.model.TeamLeaderItem
import com.cleangoal.app.domain.model.TeamProfile
import com.cleangoal.app.domain.model.TeamSquadGroup
import com.cleangoal.app.domain.model.TeamSquadMember
import com.cleangoal.app.domain.model.TeamStatisticSummary
import com.cleangoal.app.domain.model.TeamTrophy
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

object EntityMapper {

    fun mapTeamProfile(
        fallbackTeamId: String,
        dto: TeamDetailResponseDto,
    ): TeamProfile {
        val base = dto.baseInfo
        val teamId = IdNormalizer.toPrefixedEntityId(
            base?.teamId.asStringOrNull()?.takeIf { it.isNotBlank() } ?: fallbackTeamId,
        )
        val trophies = dto.trophyInfo.mapNotNull { t ->
            val name = t.competitionName.trim()
            if (name.isEmpty()) return@mapNotNull null
            TeamTrophy(
                competitionName = name,
                count = t.times.asIntOrNull() ?: t.lists.size,
                seasons = t.lists.mapNotNull { it.seasonName.trim().takeIf { s -> s.isNotEmpty() } },
            )
        }
        return TeamProfile(
            teamId = teamId,
            name = base?.teamName?.trim().orEmpty(),
            englishName = base?.teamEnName?.trim().orEmpty(),
            logoUrl = base?.teamLogo?.trim()?.takeIf { it.isNotEmpty() },
            country = base?.country?.trim().orEmpty(),
            city = base?.city?.trim().orEmpty(),
            founded = base?.founded.asStringOrEmpty().trim(),
            venueName = base?.venueName?.trim().orEmpty(),
            venueCapacity = base?.venueCapacity.asStringOrEmpty().trim(),
            trophies = trophies,
        )
    }

    fun mapTeamStatisticSummary(
        teamId: String,
        dto: TeamStatisticResponseDto,
    ): TeamStatisticSummary {
        val normalizedTeamId = IdNormalizer.toPrefixedEntityId(teamId)
        val seasonName = dto.seasonList.firstOrNull { it.current }?.name
            ?: dto.seasonList.firstOrNull()?.name.orEmpty()

        val boardTeams = dto.scoreBoard?.teams.orEmpty()
        val nearbyStandings = boardTeams.mapIndexed { idx, row ->
            StandingRow(
                rank = row.rank.asIntOrNull() ?: (idx + 1),
                teamId = IdNormalizer.toPrefixedEntityId(row.teamId.asStringOrEmpty()),
                teamName = row.clubName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: row.teamName?.trim().orEmpty(),
                teamLogo = row.teamLogo?.trim()?.takeIf { it.isNotEmpty() },
                played = row.matchesTotal.asIntOrZero(),
                won = row.matchesWon.asIntOrZero(),
                drawn = row.matchesDraw.asIntOrZero(),
                lost = row.matchesLost.asIntOrZero(),
                goalsFor = row.goalsPro.asIntOrZero(),
                goalsAgainst = row.goalsAgainst.asIntOrZero(),
                points = row.points.asIntOrZero(),
            )
        }

        val currentRow = boardTeams.firstOrNull { it.curTeam == 1 }
            ?: boardTeams.firstOrNull { IdNormalizer.toPrefixedEntityId(it.teamId.asStringOrEmpty()) == normalizedTeamId }

        val leaders = dto.person.mapNotNull { item ->
            val person = item.person ?: return@mapNotNull null
            val personId = IdNormalizer.toPrefixedEntityId(person.id.asStringOrEmpty())
            val personName = person.name.trim()
            if (personId.isEmpty() || personName.isEmpty()) return@mapNotNull null
            TeamLeaderItem(
                statLabel = item.type.trim(),
                playerId = personId,
                playerName = personName,
                playerAvatar = person.logo?.trim()?.takeIf { it.isNotEmpty() },
                value = item.number.asStringOrEmpty().trim(),
            )
        }

        return TeamStatisticSummary(
            seasonName = seasonName.trim(),
            leagueRank = currentRow?.rank.asIntOrNull() ?: dto.season?.rank.asIntOrNull(),
            won = currentRow?.matchesWon.asIntOrNull() ?: dto.season?.matches?.win.asIntOrZero(),
            drawn = currentRow?.matchesDraw.asIntOrNull() ?: dto.season?.matches?.draw.asIntOrZero(),
            lost = currentRow?.matchesLost.asIntOrNull() ?: dto.season?.matches?.lose.asIntOrZero(),
            points = currentRow?.points.asIntOrNull(),
            goalsFor = currentRow?.goalsPro.asIntOrNull(),
            goalsAgainst = currentRow?.goalsAgainst.asIntOrNull(),
            nearbyStandings = nearbyStandings,
            leaders = leaders,
        )
    }

    fun mapTeamSchedule(dto: TeamScheduleResponseDto): List<MatchSummary> =
        dto.data.mapNotNull { MatchMapper.mapMatchListItem(it) }

    fun mapTeamSquad(dto: TeamMemberResponseDto): List<TeamSquadGroup> {
        return dto.data?.list.orEmpty().mapNotNull { group ->
            val groupTitle = group.title.trim().ifEmpty { mapRoleGroupTitle(group.type) }
            val members = group.data.mapNotNull { m ->
                val playerId = IdNormalizer.toPrefixedEntityId(m.personId.asStringOrEmpty())
                val name = m.personName.trim()
                if (playerId.isEmpty() || name.isEmpty()) return@mapNotNull null
                val roleGroup = m.type?.trim()?.takeIf { it.isNotEmpty() }?.let { rawType ->
                    when (rawType.lowercase()) {
                        "attacker" -> "前锋"
                        "midfielder" -> "中场"
                        "defender" -> "后卫"
                        "goalkeeper" -> "门将"
                        else -> rawType
                    }
                } ?: groupTitle
                TeamSquadMember(
                    playerId = playerId,
                    name = name,
                    englishName = m.personEnName?.trim().orEmpty(),
                    avatarUrl = m.personLogo?.trim()?.takeIf { it.isNotEmpty() },
                    shirtNumber = m.shirtnumber.asStringOrEmpty().trim(),
                    age = m.age.asStringOrEmpty().trim(),
                    nationality = m.nationalityName?.trim().orEmpty(),
                    roleGroup = roleGroup,
                )
            }
            if (members.isEmpty()) null else TeamSquadGroup(groupTitle = groupTitle, members = members)
        }
    }

    fun mapPlayerProfile(
        fallbackPlayerId: String,
        dto: PersonDetailResponseDto,
    ): PlayerProfile {
        val base = dto.baseInfo
        val playerId = IdNormalizer.toPrefixedEntityId(
            base?.personId.asStringOrNull()?.takeIf { it.isNotBlank() } ?: fallbackPlayerId,
        )
        val teamInfo = base?.teamInfo
        val currentTeamId = teamInfo?.teamId.asStringOrNull()?.takeIf { it.isNotBlank() }
            ?.let(IdNormalizer::toPrefixedEntityId)

        val (styles, strengths, weaknesses) = parseCharacteristics(dto.characterInfo)

        val honors = if (dto.honorInfo.isNotEmpty()) {
            dto.honorInfo.mapNotNull { h ->
                val name = h.name.trim()
                if (name.isEmpty()) return@mapNotNull null
                val times = h.times.asIntOrNull() ?: 1
                if (times > 1) "${name}×$times" else name
            }
        } else {
            dto.trophyInfo.mapNotNull { t ->
                val name = t.competitionName.trim()
                if (name.isEmpty()) return@mapNotNull null
                val times = t.times.asIntOrNull() ?: t.lists.size.coerceAtLeast(1)
                if (times > 1) "${name}×$times" else name
            }
        }

        val positionLabel = teamInfo?.role?.trim()?.takeIf { it.isNotEmpty() }
            ?: mapPositionLabel(base?.position)

        return PlayerProfile(
            playerId = playerId,
            name = base?.personName?.trim().orEmpty(),
            englishName = base?.personEnName?.trim().orEmpty(),
            avatarUrl = base?.personLogo?.trim()?.takeIf { it.isNotEmpty() },
            nationality = base?.nationality?.trim().orEmpty(),
            birthDate = base?.dateOfBirth?.trim().orEmpty(),
            height = base?.height.asStringOrEmpty().trim(),
            weight = base?.weight.asStringOrEmpty().trim(),
            preferredFoot = base?.foot?.trim().orEmpty(),
            currentTeamId = currentTeamId,
            currentTeamName = teamInfo?.teamName?.trim()?.takeIf { it.isNotEmpty() },
            currentTeamLogo = teamInfo?.teamLogo?.trim()?.takeIf { it.isNotEmpty() },
            position = positionLabel,
            shirtNumber = teamInfo?.shirtnumber.asStringOrEmpty().trim(),
            styles = styles,
            strengths = strengths,
            weaknesses = weaknesses,
            honors = honors,
        )
    }

    fun mapPlayerSeasonStats(dtos: List<PersonSeasonStatDto>): List<PlayerSeasonStat> {
        return dtos.mapNotNull { row ->
            val seasonName = row.seasonName.trim()
            if (seasonName.isEmpty()) return@mapNotNull null
            PlayerSeasonStat(
                seasonName = seasonName,
                teamId = IdNormalizer.toPrefixedEntityId(row.teamId.asStringOrEmpty()),
                teamName = row.teamName.trim(),
                appearances = row.appearances.asIntOrZero(),
                lineups = row.lineups.asIntOrZero(),
                goals = row.goals.asIntOrZero(),
                assists = row.assists.asIntOrZero(),
                yellowCards = row.yellowCards.asIntOrZero(),
                redCards = row.redCards.asIntOrZero(),
            )
        }
    }

    private fun parseCharacteristics(element: JsonElement?): Triple<List<String>, List<String>, List<String>> {
        if (element !is JsonObject) return Triple(emptyList(), emptyList(), emptyList())
        val styles = extractStringList(element["styles"])
        val strengthObj = element["strength"] as? JsonObject
        val strengths = buildList {
            if (strengthObj != null) {
                addAll(extractStringList(strengthObj["very_strong"]))
                addAll(extractStringList(strengthObj["strong"]))
            } else {
                addAll(extractStringList(element["strength"]))
            }
        }.distinct()

        val weaknessObj = element["weakness"] as? JsonObject
        val weaknesses = buildList {
            if (weaknessObj != null) {
                addAll(extractStringList(weaknessObj["very_weak"]))
                addAll(extractStringList(weaknessObj["weak"]))
            } else {
                addAll(extractStringList(element["weakness"]))
            }
        }.distinct()

        return Triple(styles, strengths, weaknesses)
    }

    private fun extractStringList(element: JsonElement?): List<String> {
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { it.asStringOrNull()?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    private fun mapRoleGroupTitle(type: String): String = when (type.trim().lowercase()) {
        "coach" -> "主教练"
        "manager" -> "工作人员"
        "attacker" -> "前锋"
        "midfielder" -> "中场"
        "defender" -> "后卫"
        "goalkeeper" -> "门将"
        else -> type.trim()
    }

    private fun mapPositionLabel(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "attacker", "forward" -> "前锋"
        "midfielder" -> "中场"
        "defender" -> "后卫"
        "goalkeeper" -> "门将"
        else -> raw?.trim().orEmpty()
    }
}

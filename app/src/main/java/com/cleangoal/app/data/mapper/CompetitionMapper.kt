package com.cleangoal.app.data.mapper

import com.cleangoal.app.data.remote.dto.DataMenuResponseDto
import com.cleangoal.app.data.remote.dto.PersonRankingResponseDto
import com.cleangoal.app.data.remote.dto.ScheduleMatchDto
import com.cleangoal.app.data.remote.dto.ScheduleResponseDto
import com.cleangoal.app.data.remote.dto.SeasonDto
import com.cleangoal.app.data.remote.dto.StandingResponseDto
import com.cleangoal.app.data.remote.dto.asIntOrNull
import com.cleangoal.app.data.remote.dto.asIntOrZero
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.data.remote.dto.asStringOrNull
import com.cleangoal.app.data.remote.dto.stringField
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.ScheduleRound
import com.cleangoal.app.domain.model.SeasonItem
import com.cleangoal.app.domain.model.StandingGroup
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.model.StandingZone
import com.cleangoal.app.domain.model.StandingZoneType
import kotlinx.serialization.json.JsonObject

object CompetitionMapper {

    val DEFAULT_MAJOR_COMPETITIONS: List<CompetitionMenuItem> = listOf(
        CompetitionMenuItem("4", "英超", null, "27502", "热门"),
        CompetitionMenuItem("3", "西甲", null, "27616", "热门"),
        CompetitionMenuItem("9", "意甲", null, "27361", "热门"),
        CompetitionMenuItem("5", "德甲", null, "27622", "热门"),
        CompetitionMenuItem("12", "法甲", null, "27400", "热门"),
        CompetitionMenuItem("43", "中超", null, "26322", "热门"),
        CompetitionMenuItem("6", "欧冠", null, "27456", "热门"),
        CompetitionMenuItem("14", "欧联", null, "27454", "热门"),
        CompetitionMenuItem("3904", "欧协联", null, "27458", "热门"),
        CompetitionMenuItem("226", "亚冠精英", null, "27462", "热门"),
        CompetitionMenuItem("197", "沙特联", null, "27850", "热门"),
    )

    fun mapCleanCompetitions(
        dto: DataMenuResponseDto,
        filterEngine: ContentFilterEngine,
    ): List<CompetitionMenuItem> {
        val seenIds = HashSet<String>()
        val result = mutableListOf<CompetitionMenuItem>()

        dto.data?.list.orEmpty().forEach { category ->
            if (!filterEngine.isAllowedDataCategory(category.title)) return@forEach
            category.data.forEach { comp ->
                val rawCompId = IdNormalizer.toRawCompetitionId(comp.competitionId.asStringOrEmpty())
                val seasonId = comp.seasonId.asStringOrEmpty().trim()
                val label = comp.label.trim()
                if (rawCompId.isEmpty() || label.isEmpty() || !seenIds.add(rawCompId)) return@forEach
                result += CompetitionMenuItem(
                    competitionId = rawCompId,
                    name = label,
                    logoUrl = comp.logo?.trim()?.takeIf { it.isNotEmpty() },
                    currentSeasonId = seasonId,
                    categoryName = category.title.trim(),
                )
            }
        }
        return result.ifEmpty { DEFAULT_MAJOR_COMPETITIONS }
    }

    fun mapSeasons(dtos: List<SeasonDto>): List<SeasonItem> = dtos.mapNotNull { item ->
        val id = item.seasonId.asStringOrEmpty().trim()
        val name = item.seasonName.trim()
        if (id.isEmpty() || name.isEmpty()) null else SeasonItem(seasonId = id, seasonName = name)
    }

    fun mapStandings(
        competitionId: String,
        seasonId: String,
        dto: StandingResponseDto,
    ): CompetitionStandings {
        val content = dto.content
        val groups = content?.rounds.orEmpty().mapNotNull { wrapper ->
            val roundContent = wrapper.content ?: return@mapNotNull null
            val zones = roundContent.desc.mapNotNull { z ->
                val from = z.from.asIntOrNull() ?: return@mapNotNull null
                val to = z.to.asIntOrNull() ?: return@mapNotNull null
                StandingZone(
                    fromIndex = from,
                    toIndex = to,
                    label = z.text.trim(),
                    colorHex = z.color?.trim()?.takeIf { it.isNotEmpty() },
                    zoneType = inferStandingZoneType(z.text),
                )
            }
            val rows = roundContent.data.mapIndexed { index, row ->
                val matchingZone = zones.firstOrNull { index in it.fromIndex..it.toIndex }
                val deductionNote = (row.instruction as? JsonObject)?.let { inst ->
                    inst.stringField("description") ?: inst.stringField("title")
                }
                StandingRow(
                    rank = row.rank.asIntOrNull() ?: (index + 1),
                    teamId = IdNormalizer.toPrefixedEntityId(row.teamId.asStringOrEmpty()),
                    teamName = row.teamName.trim(),
                    teamLogo = row.teamLogo?.trim()?.takeIf { it.isNotEmpty() },
                    played = row.matchesTotal.asIntOrZero(),
                    won = row.matchesWon.asIntOrZero(),
                    drawn = row.matchesDraw.asIntOrZero(),
                    lost = row.matchesLost.asIntOrZero(),
                    goalsFor = row.goalsPro.asIntOrZero(),
                    goalsAgainst = row.goalsAgainst.asIntOrZero(),
                    points = row.points.asIntOrZero(),
                    zoneType = matchingZone?.zoneType,
                    deductionNote = deductionNote,
                )
            }
            StandingGroup(
                groupName = roundContent.name.trim().ifEmpty { "积分榜" },
                rows = rows,
                zones = zones,
            )
        }

        return CompetitionStandings(
            competitionId = IdNormalizer.toRawCompetitionId(competitionId),
            seasonId = seasonId,
            groups = groups,
            rulesDescription = content?.description?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    fun mapPlayerRankings(dto: PersonRankingResponseDto): List<PlayerRankingRow> {
        return dto.content?.data.orEmpty().mapIndexedNotNull { index, row ->
            val playerId = IdNormalizer.toPrefixedEntityId(row.personId.asStringOrEmpty())
            val playerName = row.personName.trim()
            if (playerId.isEmpty() || playerName.isEmpty()) return@mapIndexedNotNull null
            PlayerRankingRow(
                rank = row.rank.asIntOrNull() ?: (index + 1),
                playerId = playerId,
                playerName = playerName,
                playerAvatar = row.personLogo?.trim()?.takeIf { it.isNotEmpty() },
                teamId = IdNormalizer.toPrefixedEntityId(row.teamId.asStringOrEmpty()),
                teamName = row.teamName?.trim()?.takeIf { it.isNotEmpty() } ?: row.row1?.trim().orEmpty(),
                teamLogo = row.teamLogo?.trim()?.takeIf { it.isNotEmpty() },
                valueDisplay = row.count.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: row.row2.asStringOrNull()?.trim().orEmpty(),
            )
        }
    }

    fun mapSchedule(
        dto: ScheduleResponseDto,
        requestedRoundId: String?,
        requestedGameweek: String?,
    ): CompetitionSchedule {
        val rounds = dto.content?.rounds.orEmpty().map { r ->
            ScheduleRound(
                name = r.name.trim(),
                roundId = r.params?.roundId.asStringOrEmpty(),
                gameweek = r.params?.gameweek.asStringOrEmpty(),
                url = r.url?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
        val selectedIndex = when {
            !requestedGameweek.isNullOrBlank() -> rounds.indexOfFirst {
                it.gameweek == requestedGameweek &&
                    (requestedRoundId.isNullOrBlank() || it.roundId == requestedRoundId)
            }.takeIf { it >= 0 } ?: 0
            !requestedRoundId.isNullOrBlank() -> rounds.indexOfFirst {
                it.roundId == requestedRoundId
            }.takeIf { it >= 0 } ?: 0
            else -> 0
        }
        val selectedRoundName = rounds.getOrNull(selectedIndex)?.name.orEmpty()
        val matches = dto.content?.matches.orEmpty().mapNotNull { match ->
            mapScheduleMatch(match, selectedRoundName)
        }
        return CompetitionSchedule(
            rounds = rounds,
            selectedRoundIndex = selectedIndex,
            matches = matches,
        )
    }

    private fun mapScheduleMatch(
        dto: ScheduleMatchDto,
        roundLabel: String,
    ): MatchSummary? {
        val matchId = IdNormalizer.toPrefixedMatchId(dto.matchId.asStringOrEmpty())
        if (matchId.isEmpty()) return null
        val status = MatchMapper.parseMatchStatus(dto.status)
        return MatchSummary(
            matchId = matchId,
            competitionId = IdNormalizer.toRawCompetitionId(dto.competitionId.asStringOrEmpty()),
            competitionName = dto.competitionName?.trim().orEmpty(),
            roundLabel = roundLabel,
            homeTeamId = IdNormalizer.toPrefixedEntityId(dto.teamAId.asStringOrEmpty()),
            homeTeamName = dto.teamAName.trim(),
            homeTeamLogo = dto.teamALogo?.trim()?.takeIf { it.isNotEmpty() },
            awayTeamId = IdNormalizer.toPrefixedEntityId(dto.teamBId.asStringOrEmpty()),
            awayTeamName = dto.teamBName.trim(),
            awayTeamLogo = dto.teamBLogo?.trim()?.takeIf { it.isNotEmpty() },
            status = status,
            homeScore = if (status == MatchStatus.FIXTURE) null else dto.fsA.asIntOrNull(),
            awayScore = if (status == MatchStatus.FIXTURE) null else dto.fsB.asIntOrNull(),
            homePenaltyScore = dto.psA.asIntOrNull(),
            awayPenaltyScore = dto.psB.asIntOrNull(),
            startTimeEpochMillis = DateTimeUtils.parseUtcDateTime(dto.startPlay),
        )
    }

    private fun inferStandingZoneType(label: String): StandingZoneType {
        val text = label.trim()
        return when {
            text.contains("降级") -> StandingZoneType.RELEGATION
            text.contains("附加赛") || text.contains("欧协") -> StandingZoneType.UECL_OR_PLAYOFF
            text.contains("欧联") || text.contains("亚冠二级") -> StandingZoneType.UEL
            text.contains("欧冠") || text.contains("亚冠精英") || text.contains("淘汰赛") ||
                text.contains("升级") || text.contains("冠军") -> StandingZoneType.UCL
            else -> StandingZoneType.CUSTOM
        }
    }
}

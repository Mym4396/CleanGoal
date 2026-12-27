package com.cleangoal.app.data.mapper

import com.cleangoal.app.core.network.DataSourceConfig

import com.cleangoal.app.data.remote.dto.AnalysisMatchRecordDto
import com.cleangoal.app.data.remote.dto.LineupPlayerDto
import com.cleangoal.app.data.remote.dto.LiveRealtimeMatchDto
import com.cleangoal.app.data.remote.dto.MatchAnalysisResponseDto
import com.cleangoal.app.data.remote.dto.MatchHeaderDto
import com.cleangoal.app.data.remote.dto.MatchHighlightsResponseDto
import com.cleangoal.app.data.remote.dto.MatchLineupResponseDto
import com.cleangoal.app.data.remote.dto.MatchListItemDto
import com.cleangoal.app.data.remote.dto.MatchListResponseDto
import com.cleangoal.app.data.remote.dto.MatchMenuResponseDto
import com.cleangoal.app.data.remote.dto.MatchSituationResponseDto
import com.cleangoal.app.data.remote.dto.MinuteEventsDto
import com.cleangoal.app.data.remote.dto.asIntOrNull
import com.cleangoal.app.data.remote.dto.asIntOrZero
import com.cleangoal.app.data.remote.dto.asLongOrZero
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.data.remote.dto.asStringOrNull
import com.cleangoal.app.data.remote.dto.stringField
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.H2HSummary
import com.cleangoal.app.domain.model.LineupPlayer
import com.cleangoal.app.domain.model.LineupPlayerEvent
import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchEvent
import com.cleangoal.app.domain.model.MatchEventType
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchStatRow
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.model.SidelinePlayer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

object MatchMapper {

    private val HREF_ID_REGEX = Regex("(\\d+)$")

    val LOCAL_FOLLOWING_TAB = MatchTab(
        id = "following",
        label = "关注",
        leagueId = null,
        apiPath = null,
        isLocalFollowing = true,
    )

    val DEFAULT_CLEAN_MATCH_TABS: List<MatchTab> = listOf(
        MatchTab("soccer", "足球", null, "data/tab/new/soccer", false),
        MatchTab("important", "重要", null, "data/tab/new/important", false),
        MatchTab("league_4", "英超", "4", "data/tab/league/new/4", false),
        MatchTab("league_3", "西甲", "3", "data/tab/league/new/3", false),
        MatchTab("league_5", "德甲", "5", "data/tab/league/new/5", false),
        MatchTab("league_9", "意甲", "9", "data/tab/league/new/9", false),
        MatchTab("league_12", "法甲", "12", "data/tab/league/new/12", false),
        MatchTab("league_6", "欧冠", "6", "data/tab/league/new/6", false),
        MatchTab("league_14", "欧联", "14", "data/tab/league/new/14", false),
        MatchTab("league_3904", "欧协联", "3904", "data/tab/league/new/3904", false),
        MatchTab("league_43", "中超", "43", "data/tab/league/new/43", false),
        MatchTab("league_226", "亚冠精英", "226", "data/tab/league/new/226", false),
        MatchTab("league_197", "沙特联", "197", "data/tab/league/new/197", false),
        MatchTab("league_26", "美职联", "26", "data/tab/league/new/26", false),
        MatchTab("league_129", "中甲", "129", "data/tab/league/new/129", false),
        LOCAL_FOLLOWING_TAB,
    )

    fun mapCleanMatchTabs(
        dto: MatchMenuResponseDto,
        filterEngine: ContentFilterEngine,
    ): List<MatchTab> {
        val raw = dto.data?.list.orEmpty()
        val mapped = raw.mapNotNull { item ->
            val rawId = item.id.asStringOrEmpty().trim()
            val leagueId = item.leagueId.asStringOrNull()?.takeIf { it.isNotBlank() }
                ?.let(IdNormalizer::toRawCompetitionId)
            if (!filterEngine.isAllowedMatchTab(rawId, item.type, item.api, item.label, leagueId)) {
                return@mapNotNull null
            }
            val apiPath = item.api?.trim()?.removePrefix(DataSourceConfig.FEED_BASE_URL)?.removePrefix("/")
            val tabId = when {
                apiPath?.contains("data/tab/new/soccer") == true -> "soccer"
                apiPath?.contains("data/tab/new/important") == true -> "important"
                leagueId != null -> "league_$leagueId"
                else -> rawId
            }
            MatchTab(
                id = tabId,
                label = item.label.trim(),
                leagueId = leagueId,
                apiPath = apiPath,
                isLocalFollowing = false,
            )
        }.distinctBy { it.id }

        if (mapped.isEmpty()) return DEFAULT_CLEAN_MATCH_TABS

        // Prioritize 足球 (soccer) as the default first tab, followed by 重要 and leagues, then local 关注
        val soccerFirst = mapped.sortedBy { tab ->
            when (tab.id) {
                "soccer" -> 0
                "important" -> 1
                else -> 2
            }
        }
        return soccerFirst + LOCAL_FOLLOWING_TAB
    }

    fun mapMatchPage(
        dto: MatchListResponseDto,
        filterEngine: ContentFilterEngine,
        footballOnly: Boolean = true,
    ): MatchPage {
        val matches = dto.list.mapNotNull { item ->
            if (footballOnly) {
                val cmpType = item.cmpType?.trim()?.lowercase()
                if (!cmpType.isNullOrEmpty() && cmpType != "soccer") return@mapNotNull null
                if (!filterEngine.isFootballCompetition(item.competitionName, item.competitionId.asStringOrNull())) {
                    return@mapNotNull null
                }
            }
            mapMatchListItem(item)
        }
        return MatchPage(
            matches = matches,
            prevStartParam = IdNormalizer.preserveMatchCursorParam(dto.prevDate),
            nextStartParam = IdNormalizer.preserveMatchCursorParam(dto.nextDate),
        )
    }

    fun mapMatchListItem(dto: MatchListItemDto): MatchSummary? {
        val matchId = IdNormalizer.toPrefixedMatchId(dto.matchId.asStringOrEmpty())
        if (matchId.isEmpty()) return null

        val status = parseMatchStatus(dto.status)
        val homeScore = if (status == MatchStatus.FIXTURE) null else dto.fsA.asIntOrNull()
        val awayScore = if (status == MatchStatus.FIXTURE) null else dto.fsB.asIntOrNull()
        val startMillis = DateTimeUtils.parseUtcDateTime(dto.startPlay).takeIf { it > 0L }
            ?: (dto.sortTimestamp.asLongOrZero() * 1000L)

        val roundLabel = buildRoundLabel(dto.roundName, dto.gameweek, dto.matchTitle, dto.competitionName)
        val minuteDisplay = formatMinuteDisplay(status, dto.minutePeriod, dto.minute.asStringOrNull(), dto.minuteExtra.asStringOrNull())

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
            homeScore = homeScore,
            awayScore = awayScore,
            homeHalftimeScore = dto.htsA.asIntOrNull(),
            awayHalftimeScore = dto.htsB.asIntOrNull(),
            homePenaltyScore = dto.psA.asIntOrNull(),
            awayPenaltyScore = dto.psB.asIntOrNull(),
            homeRedCards = dto.rcA.asIntOrZero(),
            awayRedCards = dto.rcB.asIntOrZero(),
            minuteDisplay = minuteDisplay,
            startTimeEpochMillis = startMillis,
        )
    }

    fun mapLiveRealtimeMatches(matches: List<LiveRealtimeMatchDto>): List<MatchSummary> {
        return matches.mapNotNull { item ->
            val cmpType = (item.competition?.cmpType ?: item.competition?.type)?.trim()?.lowercase()
            if (cmpType != "soccer") return@mapNotNull null

            val rawId = item.matchId.asStringOrNull() ?: item.id.asStringOrEmpty()
            val matchId = IdNormalizer.toPrefixedMatchId(rawId)
            if (matchId.isEmpty()) return@mapNotNull null

            val status = parseMatchStatus(item.status)
            val compName = item.competition?.shortName?.takeIf { it.isNotBlank() }
                ?: item.competition?.name.orEmpty()
            val minuteDisplay = formatMinuteDisplay(
                status = status,
                period = item.period,
                minute = item.minute.asStringOrNull(),
                minuteExtra = item.minuteExtra.asStringOrNull(),
            )
            MatchSummary(
                matchId = matchId,
                competitionId = IdNormalizer.toRawCompetitionId(item.competition?.id.asStringOrEmpty()),
                competitionName = compName,
                roundLabel = buildRoundLabel(item.round?.name, item.round?.gameweek.asStringOrNull(), null, compName),
                homeTeamId = IdNormalizer.toPrefixedEntityId(item.teamA?.id.asStringOrEmpty()),
                homeTeamName = item.teamA?.shortName?.takeIf { it.isNotBlank() } ?: item.teamA?.name.orEmpty(),
                homeTeamLogo = item.teamA?.logo?.trim()?.takeIf { it.isNotEmpty() },
                awayTeamId = IdNormalizer.toPrefixedEntityId(item.teamB?.id.asStringOrEmpty()),
                awayTeamName = item.teamB?.shortName?.takeIf { it.isNotBlank() } ?: item.teamB?.name.orEmpty(),
                awayTeamLogo = item.teamB?.logo?.trim()?.takeIf { it.isNotEmpty() },
                status = status,
                homeScore = if (status == MatchStatus.FIXTURE) null else item.teamA?.fs.asIntOrNull(),
                awayScore = if (status == MatchStatus.FIXTURE) null else item.teamB?.fs.asIntOrNull(),
                homeHalftimeScore = item.teamA?.hts.asIntOrNull(),
                awayHalftimeScore = item.teamB?.hts.asIntOrNull(),
                homePenaltyScore = item.teamA?.ps.asIntOrNull(),
                awayPenaltyScore = item.teamB?.ps.asIntOrNull(),
                homeRedCards = item.teamA?.rc.asIntOrZero(),
                awayRedCards = item.teamB?.rc.asIntOrZero(),
                minuteDisplay = minuteDisplay,
                startTimeEpochMillis = DateTimeUtils.parseUtcDateTime(item.startPlay),
            )
        }
    }

    fun mapMatchSituation(
        fallbackMatchId: String,
        dto: MatchSituationResponseDto,
        json: Json,
    ): MatchSituation {
        val header = mapHeader(fallbackMatchId, dto.match, dto.matchid.asStringOrNull(), dto.info?.status)
        val events = parseSituationEvents(dto.info?.events, json)
        val stats = dto.info?.statistics?.list.orEmpty()
            .filter { it.type.isNotBlank() && it.type != "开球" }
            .map { row ->
                val isPercentStat = row.type.contains("率")
                val homeValStr = formatStatValue(row.teamA?.value, isPercentStat)
                val awayValStr = formatStatValue(row.teamB?.value, isPercentStat)
                val homePer = (row.teamA?.per.asIntOrZero() / 100f).coerceIn(0f, 1f)
                val awayPer = (row.teamB?.per.asIntOrZero() / 100f).coerceIn(0f, 1f)
                MatchStatRow(
                    label = row.type.trim(),
                    homeDisplay = homeValStr,
                    awayDisplay = awayValStr,
                    homePercent = homePer,
                    awayPercent = awayPer,
                )
            }
        return MatchSituation(
            header = header,
            events = events,
            stats = stats,
        )
    }

    fun mapMatchLineups(dto: MatchLineupResponseDto): MatchLineups {
        val base = dto.info?.base
        val homeStarters = dto.info?.lineup.orEmpty()
            .mapNotNull { it.teamA?.let(::mapLineupPlayer) }
            .sortedBy { it.formationPlace }
        val awayStarters = dto.info?.lineup.orEmpty()
            .mapNotNull { it.teamB?.let(::mapLineupPlayer) }
            .sortedBy { it.formationPlace }
        val homeSubs = dto.info?.sub.orEmpty()
            .mapNotNull { it.teamA?.let(::mapLineupPlayer) }
        val awaySubs = dto.info?.sub.orEmpty()
            .mapNotNull { it.teamB?.let(::mapLineupPlayer) }

        return MatchLineups(
            venueName = base?.field?.trim()?.takeIf { it.isNotEmpty() }
                ?: dto.match?.venue?.name?.trim()?.takeIf { it.isNotEmpty() },
            referee = base?.referee?.trim()?.takeIf { it.isNotEmpty() },
            weather = base?.weather?.trim()?.takeIf { it.isNotEmpty() }
                ?: dto.match?.weather?.trim()?.takeIf { it.isNotEmpty() },
            homeStarters = homeStarters,
            awayStarters = awayStarters,
            homeSubs = homeSubs,
            awaySubs = awaySubs,
        )
    }

    /**
     * Layer 4 Odds Stripping: asia_companys, euro_companys, and has_odds are omitted at DTO level
     * and never enter the domain model.
     */
    fun mapMatchAnalysis(dto: MatchAnalysisResponseDto): MatchAnalysis {
        val info = dto.info ?: return MatchAnalysis()
        val h2hSummary = info.battleHistory?.teamA?.let { stats ->
            H2HSummary(
                homeWins = stats.win,
                draws = stats.draw,
                awayWins = stats.lose,
            )
        }
        val h2hMatches = info.battleHistory?.list.orEmpty().mapNotNull(::mapAnalysisMatchRecord)
        val homeRecent = info.recentRecord?.teamA.orEmpty().mapNotNull(::mapAnalysisMatchRecord)
        val awayRecent = info.recentRecord?.teamB.orEmpty().mapNotNull(::mapAnalysisMatchRecord)
        val homeSidelines = parseSidelines(info.sideline?.teamA)
        val awaySidelines = parseSidelines(info.sideline?.teamB)

        return MatchAnalysis(
            h2hSummary = h2hSummary,
            h2hMatches = h2hMatches,
            homeRecentMatches = homeRecent,
            awayRecentMatches = awayRecent,
            homeSidelines = homeSidelines,
            awaySidelines = awaySidelines,
        )
    }

    fun mapMatchHighlights(dto: MatchHighlightsResponseDto): MatchHighlights {
        val info = dto.info ?: return MatchHighlights()
        val videoUrl = info.article?.trim()?.takeIf { it.isNotEmpty() }
        val summaryText = info.content?.trim()?.takeIf { it.isNotEmpty() }
        val gifUrls = parseGifUrls(info.gifCollection)
        return MatchHighlights(
            videoUrl = videoUrl,
            summaryText = summaryText,
            gifUrls = gifUrls,
        )
    }

    fun parseMatchStatus(rawStatus: String?): MatchStatus = when (rawStatus?.trim()?.lowercase()) {
        "fixture" -> MatchStatus.FIXTURE
        "playing" -> MatchStatus.PLAYING
        "played" -> MatchStatus.PLAYED
        "postponed", "cancelled", "canceled", "suspended" -> MatchStatus.POSTPONED
        else -> MatchStatus.FIXTURE
    }

    private fun mapHeader(
        fallbackMatchId: String,
        match: MatchHeaderDto?,
        topMatchId: String?,
        infoStatus: String?,
    ): MatchDetailHeader {
        val rawId = match?.id.asStringOrNull() ?: topMatchId ?: fallbackMatchId
        val matchId = IdNormalizer.toPrefixedMatchId(rawId)
        val status = parseMatchStatus(match?.status ?: infoStatus)
        val compName = match?.competition?.shortName?.takeIf { it.isNotBlank() }
            ?: match?.competition?.name.orEmpty()
        val roundLabel = buildRoundLabel(match?.round?.name, match?.round?.gameweek.asStringOrNull(), null, compName)
        val minuteDisplay = formatMinuteDisplay(
            status = status,
            period = match?.period,
            minute = match?.minute.asStringOrNull(),
            minuteExtra = match?.minuteExtra.asStringOrNull(),
        )

        return MatchDetailHeader(
            matchId = matchId,
            competitionId = IdNormalizer.toRawCompetitionId(match?.competition?.id.asStringOrEmpty()),
            competitionName = compName,
            seasonId = match?.season?.seasonId.asStringOrNull() ?: match?.season?.id.asStringOrEmpty(),
            roundLabel = roundLabel,
            status = status,
            minuteDisplay = minuteDisplay,
            startTimeEpochMillis = DateTimeUtils.parseUtcDateTime(match?.startPlay),
            homeTeamId = IdNormalizer.toPrefixedEntityId(match?.teamA?.id.asStringOrEmpty()),
            homeTeamName = match?.teamA?.shortName?.takeIf { it.isNotBlank() } ?: match?.teamA?.name.orEmpty(),
            homeTeamLogo = match?.teamA?.logo?.trim()?.takeIf { it.isNotEmpty() },
            homeRank = extractTeamRank(match?.teamA?.rank),
            homeScore = if (status == MatchStatus.FIXTURE) null else match?.teamA?.fs.asIntOrNull(),
            homeHalftimeScore = match?.teamA?.hts.asIntOrNull(),
            homePenaltyScore = match?.teamA?.ps.asIntOrNull(),
            awayTeamId = IdNormalizer.toPrefixedEntityId(match?.teamB?.id.asStringOrEmpty()),
            awayTeamName = match?.teamB?.shortName?.takeIf { it.isNotBlank() } ?: match?.teamB?.name.orEmpty(),
            awayTeamLogo = match?.teamB?.logo?.trim()?.takeIf { it.isNotEmpty() },
            awayRank = extractTeamRank(match?.teamB?.rank),
            awayScore = if (status == MatchStatus.FIXTURE) null else match?.teamB?.fs.asIntOrNull(),
            awayHalftimeScore = match?.teamB?.hts.asIntOrNull(),
            awayPenaltyScore = match?.teamB?.ps.asIntOrNull(),
            venueName = match?.venue?.name?.trim()?.takeIf { it.isNotEmpty() },
            referee = null,
            weather = match?.weather?.trim()?.takeIf { it.isNotEmpty() },
            temperature = match?.temperature?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun extractTeamRank(rankElement: JsonElement?): Int? = when (rankElement) {
        is JsonObject -> rankElement["rank"].asIntOrNull()
        is JsonPrimitive -> rankElement.asIntOrNull()
        else -> null
    }

    private fun parseSituationEvents(
        eventsElement: JsonElement?,
        json: Json,
    ): List<MatchEvent> {
        if (eventsElement !is JsonObject) return emptyList()
        val parsed = mutableListOf<Pair<Int, MatchEvent>>()

        for ((minuteKey, value) in eventsElement) {
            if (value !is JsonObject) continue
            val minuteBlock = runCatching {
                json.decodeFromJsonElement<MinuteEventsDto>(value)
            }.getOrNull() ?: continue
            val minuteLabel = minuteBlock.minute?.trim()?.takeIf { it.isNotEmpty() } ?: minuteKey
            val sortKey = parseMinuteSortKey(minuteLabel)

            minuteBlock.teamAEvents.forEach { ev ->
                parsed += sortKey to MatchEvent(
                    minute = minuteLabel,
                    isHomeTeam = true,
                    type = inferEventTypeFromIcon(ev.eventPic),
                    playerId = IdNormalizer.toPrefixedEntityId(ev.personId.asStringOrEmpty()),
                    playerName = ev.person.trim(),
                    iconUrl = ev.eventPic?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
            minuteBlock.teamBEvents.forEach { ev ->
                parsed += sortKey to MatchEvent(
                    minute = minuteLabel,
                    isHomeTeam = false,
                    type = inferEventTypeFromIcon(ev.eventPic),
                    playerId = IdNormalizer.toPrefixedEntityId(ev.personId.asStringOrEmpty()),
                    playerName = ev.person.trim(),
                    iconUrl = ev.eventPic?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
        }
        return parsed.sortedBy { it.first }.map { it.second }
    }

    private fun mapLineupPlayer(dto: LineupPlayerDto): LineupPlayer {
        val events = dto.events.map { ev ->
            LineupPlayerEvent(
                type = mapLineupEventType(ev.type, ev.eventPic),
                minute = ev.minute.asStringOrEmpty().trim(),
            )
        }
        return LineupPlayer(
            playerId = IdNormalizer.toPrefixedEntityId(dto.personId.asStringOrEmpty()),
            name = dto.person.trim(),
            shirtNumber = dto.shirtnumber.asStringOrEmpty().trim(),
            avatarUrl = dto.personLogo?.trim()?.takeIf { it.isNotEmpty() },
            isCaptain = dto.captain == 1,
            positionLabel = dto.position?.trim().orEmpty(),
            positionX = dto.positionX?.trim()?.takeIf { it.isNotEmpty() },
            positionY = dto.positionY?.trim()?.takeIf { it.isNotEmpty() },
            formationPlace = dto.formationPlace,
            events = events,
        )
    }

    private fun mapAnalysisMatchRecord(dto: AnalysisMatchRecordDto): MatchSummary? {
        val rawMatchId = dto.matchHref?.let { HREF_ID_REGEX.find(it)?.groupValues?.get(1) }.orEmpty()
        val matchId = if (rawMatchId.isNotEmpty()) IdNormalizer.toPrefixedMatchId(rawMatchId) else ""
        val scoreParts = dto.score?.trim()?.split("-", ":")?.map { it.trim().toIntOrNull() }
        val homeScore = scoreParts?.getOrNull(0)
        val awayScore = scoreParts?.getOrNull(1)
        val dateString = if (!dto.year.isNullOrBlank() && !dto.date.isNullOrBlank()) {
            "${dto.year.trim()}-${dto.date.trim()} 00:00:00"
        } else {
            null
        }
        val homeId = dto.teamAHref?.let { IdNormalizer.extractEntityFromHref(it)?.second }.orEmpty()
        val awayId = dto.teamBHref?.let { IdNormalizer.extractEntityFromHref(it)?.second }.orEmpty()

        return MatchSummary(
            matchId = matchId,
            competitionId = "",
            competitionName = dto.competition?.trim().orEmpty(),
            homeTeamId = homeId,
            homeTeamName = dto.teamAName.trim(),
            homeTeamLogo = dto.teamALogo?.trim()?.takeIf { it.isNotEmpty() },
            awayTeamId = awayId,
            awayTeamName = dto.teamBName.trim(),
            awayTeamLogo = dto.teamBLogo?.trim()?.takeIf { it.isNotEmpty() },
            status = MatchStatus.PLAYED,
            homeScore = homeScore,
            awayScore = awayScore,
            startTimeEpochMillis = DateTimeUtils.parseUtcDateTime(dateString),
        )
    }

    private fun parseSidelines(element: JsonElement?): List<SidelinePlayer> {
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { item ->
            if (item !is JsonObject) return@mapNotNull null
            val name = item.stringField("person")
                ?: item.stringField("name")
                ?: item.stringField("person_name")
                ?: return@mapNotNull null
            val rawId = item.stringField("person_id") ?: item.stringField("id")
            val reason = item.stringField("reason")
                ?: item.stringField("description")
                ?: item.stringField("type")
                ?: "缺阵"
            SidelinePlayer(
                playerId = rawId?.let(IdNormalizer::toPrefixedEntityId),
                playerName = name,
                reason = reason,
            )
        }
    }

    private fun parseGifUrls(element: JsonElement?): List<String> {
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.asStringOrNull()?.takeIf { it.isNotBlank() }
                is JsonObject -> item.stringField("url")
                    ?: item.stringField("gif_url")
                    ?: item.stringField("gif")
                    ?: item.stringField("pic")
                    ?: item.stringField("src")
                else -> null
            }
        }
    }

    private fun inferEventTypeFromIcon(iconUrl: String?): MatchEventType {
        val url = iconUrl.orEmpty()
        return when {
            url.contains("rBUC6GcM116AdCl0AAALvuQV48E236") -> MatchEventType.GOAL
            url.contains("ChMf8FxtCcuAJuluAAAIPutkzyw449") -> MatchEventType.ASSIST
            url.contains("rBUC6GcM2UqAW_S_AAAMTXJsJF4987") -> MatchEventType.OWN_GOAL
            url.contains("ChOxM1xGg02AL8TeAAAE1p6R8m4139") -> MatchEventType.YELLOW_CARD
            url.contains("rBUBsmcM2P2ARq6KAAAKs2dynu4257") -> MatchEventType.SUB_IN
            url.contains("rBUBsmcM2ROAah4qAAAK1pvVCc4786") -> MatchEventType.SUB_OUT
            else -> MatchEventType.OTHER
        }
    }

    private fun mapLineupEventType(code: String?, iconUrl: String?): MatchEventType =
        when (code?.trim()?.uppercase()) {
            "G" -> MatchEventType.GOAL
            "PG" -> MatchEventType.PENALTY_GOAL
            "OG" -> MatchEventType.OWN_GOAL
            "AS" -> MatchEventType.ASSIST
            "YC" -> MatchEventType.YELLOW_CARD
            "RC" -> MatchEventType.RED_CARD
            "Y2C" -> MatchEventType.SECOND_YELLOW
            "SI" -> MatchEventType.SUB_IN
            "SO" -> MatchEventType.SUB_OUT
            else -> inferEventTypeFromIcon(iconUrl)
        }

    private fun parseMinuteSortKey(minuteLabel: String): Int {
        val clean = minuteLabel.replace("'", "").trim()
        val parts = clean.split("+")
        val base = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val extra = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return base * 100 + extra
    }

    private fun buildRoundLabel(
        roundName: String?,
        gameweek: String?,
        matchTitle: String?,
        competitionName: String?,
    ): String {
        val gw = gameweek?.trim().orEmpty()
        val rn = roundName?.trim().orEmpty()
        if (gw.isNotEmpty() && gw != "0") {
            return "第${gw}轮"
        }
        if (rn.isNotEmpty() && rn != "联赛") {
            return rn
        }
        val title = matchTitle?.trim().orEmpty()
        if (title.isNotEmpty() && !competitionName.isNullOrBlank()) {
            val stripped = title.removePrefix(competitionName.trim()).trim()
            if (stripped.isNotEmpty()) return stripped
        }
        return rn
    }

    private fun formatMinuteDisplay(
        status: MatchStatus,
        period: String?,
        minute: String?,
        minuteExtra: String?,
    ): String? {
        if (status != MatchStatus.PLAYING) return null
        val p = period?.trim()?.uppercase().orEmpty()
        if (p == "HT") return "HT"
        val min = minute?.trim().orEmpty()
        if (min.isEmpty()) return p.ifEmpty { null }
        val extra = minuteExtra?.trim().orEmpty()
        return if (extra.isNotEmpty() && extra != "0") "$min+$extra'" else "$min'"
    }

    private fun formatStatValue(value: JsonPrimitive?, isPercent: Boolean): String {
        val raw = value.asStringOrEmpty().trim()
        if (raw.isEmpty()) return "0"
        return if (isPercent && !raw.endsWith("%")) "$raw%" else raw
    }
}

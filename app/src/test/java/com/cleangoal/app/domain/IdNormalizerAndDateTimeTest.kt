package com.cleangoal.app.domain

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.SampleFixtures
import com.cleangoal.app.data.mapper.MatchMapper
import com.cleangoal.app.data.mapper.SearchMapper
import com.cleangoal.app.data.remote.dto.MatchListResponseDto
import com.cleangoal.app.data.remote.dto.MatchSituationResponseDto
import com.cleangoal.app.data.remote.dto.SearchResponseDto
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.PopularClubs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class IdNormalizerAndDateTimeTest {

    private val json = NetworkFactory.createJson()

    @Test
    fun idNormalizer_applies50MillionOffsetCorrectlyAcrossFixtures() {
        assertEquals("50000518", IdNormalizer.toPrefixedEntityId("518"))
        assertEquals("50000518", IdNormalizer.toPrefixedEntityId("50000518"))
        assertEquals("50574562", IdNormalizer.toPrefixedEntityId("574562"))
        assertEquals("54483791", IdNormalizer.toPrefixedMatchId("4483791"))
        assertEquals("54483791", IdNormalizer.toPrefixedMatchId("54483791"))
        assertEquals("4", IdNormalizer.toRawCompetitionId("50000004"))
        assertEquals("4", IdNormalizer.toRawCompetitionId("4"))

        val situationDto = json.decodeFromString<MatchSituationResponseDto>(SampleFixtures.load("match_situation.json"))
        val situation = MatchMapper.mapMatchSituation("54483791", situationDto, json)
        assertEquals("54483791", situation.header.matchId)
        assertEquals("50000518", situation.header.homeTeamId)
        assertEquals("50000534", situation.header.awayTeamId)
        assertEquals("4", situation.header.competitionId)
        assertEquals("50574562", situation.events.first().playerId)
    }

    @Test
    fun idNormalizer_stripsSearchHighlightFontTagsAndPreservesDateCursors() {
        val searchDto = json.decodeFromString<SearchResponseDto>(SampleFixtures.load("search_team_all.json"))
        val teams = SearchMapper.mapSearchTeams(searchDto.teams)
        assertEquals("星海竞技", teams[0].name)
        assertEquals("星海女足", teams[1].name)

        val listDto = json.decodeFromString<MatchListResponseDto>(SampleFixtures.load("match_list_soccer.json"))
        val page = MatchMapper.mapMatchPage(listDto, ContentFilterEngine())
        assertEquals("2026-12-22 00:00:00prev", page.prevStartParam)
        assertEquals("2027-01-03 00:00:00next", page.nextStartParam)
        assertEquals("2026-12-2200:00:00", IdNormalizer.normalizeMatchCursorParam("2026-12-22 00:00:00prev"))
    }

    @Test
    fun dateTimeUtils_convertsUtcStartPlayWithout8HourDrift() {
        val expectedMillis = Instant.parse("2026-12-26T12:30:00Z").toEpochMilli()
        val parsedMillis = DateTimeUtils.parseUtcDateTime("2026-12-26 12:30:00")
        assertEquals(expectedMillis, parsedMillis)

        val shanghaiZone = ZoneId.of("Asia/Shanghai")
        val sameDayNow = Instant.parse("2026-12-26T04:00:00Z").toEpochMilli()
        assertEquals("20:30", DateTimeUtils.formatLocalTimeOnly(parsedMillis, shanghaiZone))
        assertEquals("20:30", DateTimeUtils.formatLocalKickoff(parsedMillis, shanghaiZone, sameDayNow))

        val prevDayNow = Instant.parse("2026-12-25T10:00:00Z").toEpochMilli()
        assertEquals("明天 20:30", DateTimeUtils.formatLocalKickoff(parsedMillis, shanghaiZone, prevDayNow))

        val baseSec = 1_798_295_000L
        assertEquals("刚刚", DateTimeUtils.formatRelativeTime(baseSec - 30, baseSec, shanghaiZone))
        assertEquals("12分钟前", DateTimeUtils.formatRelativeTime(baseSec - 720, baseSec, shanghaiZone))
        assertEquals("3小时前", DateTimeUtils.formatRelativeTime(baseSec - 10_800, baseSec, shanghaiZone))
    }

    @Test
    fun popularClubs_containsAll26PresetsWithoutHardcodedExternalCdnUrls() {
        assertEquals(26, PopularClubs.all.size)
        assertEquals(26, PopularClubs.all.map { it.teamId }.distinct().size)
        assertTrue(PopularClubs.all.all { it.teamId.startsWith("50") && it.logoUrl == null })
        assertEquals("阿森纳", PopularClubs.findById("50000513")?.name)
        assertEquals("中国男足", PopularClubs.findById("50000344")?.name)
    }
}

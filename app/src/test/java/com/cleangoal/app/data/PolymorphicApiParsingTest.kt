package com.cleangoal.app.data

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.data.repository.CompetitionRepositoryImpl
import com.cleangoal.app.data.repository.EntityRepositoryImpl
import com.cleangoal.app.data.repository.MatchRepositoryImpl
import com.cleangoal.app.data.repository.NewsRepositoryImpl
import com.cleangoal.app.data.repository.SearchRepositoryImpl
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.ArticleBlock
import com.cleangoal.app.domain.model.MatchEventType
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.NewsTab
import com.cleangoal.app.domain.model.StandingZoneType
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PolymorphicApiParsingTest {

    private lateinit var server: MockWebServer
    private lateinit var feedApi: FeedApiService
    private lateinit var statsApi: StatsApiService
    private lateinit var filterEngine: ContentFilterEngine
    private lateinit var newsRepo: NewsRepositoryImpl
    private lateinit var matchRepo: MatchRepositoryImpl
    private lateinit var competitionRepo: CompetitionRepositoryImpl
    private lateinit var entityRepo: EntityRepositoryImpl
    private lateinit var searchRepo: SearchRepositoryImpl

    private val json = NetworkFactory.createJson()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = when {
                    path.startsWith("/search") && path.contains("type=all") && path.contains("team_query") ->
                        SampleFixtures.load("search_team_all.json")
                    path.startsWith("/search") && path.contains("type=all") && path.contains("player_query") ->
                        SampleFixtures.load("search_player_all.json")
                    path.startsWith("/search") ->
                        """{"players":[],"teams":[],"matches":[],"news":[]}"""
                    path.startsWith("/v3/archive/app/channel/feeds") && path.contains("type=team") ->
                        SampleFixtures.load("team_news.json")
                    path.startsWith("/v3/archive/app/channel/feeds") && path.contains("type=person") ->
                        SampleFixtures.load("person_news.json")
                    path.startsWith("/v3/archive/app/tabs/getlists") && path.contains("id=104") ->
                        """
                        {
                          "id": 104,
                          "label": "热门",
                          "next": "${server.url("/v3/archive/app/tabs/getlists?id=104&page=2")}",
                          "contents": [
                            {
                              "day": "2026-12-26",
                              "articles": [
                                {
                                  "id": 7001,
                                  "title": "星海竞技强势登顶联赛榜首",
                                  "comments_total": 128,
                                  "has_video": 1,
                                  "new_video_detail": {"duration": 95},
                                  "show_time": 1798295000,
                                  "category": "足球"
                                }
                              ]
                            }
                          ]
                        }
                        """.trimIndent()
                    path.startsWith("/v3/archive/app/tabs/getlists") && path.contains("id=999") ->
                        """
                        {
                          "id": 999,
                          "label": "头条",
                          "articles": [
                            {
                              "id": 30001,
                              "title": "北城联 vs 蓝湾FC 比赛动态",
                              "comments_total": 45,
                              "thumb": "https://example.invalid/img/cover.jpg",
                              "show_time": 1798296000,
                              "published_at": "2026-12-26 23:10:00",
                              "category": "足球",
                              "collection_type": "gif",
                              "sub_items": {
                                "archives": [
                                  {
                                    "id": 30002,
                                    "title": "林远弧顶兜射破门！",
                                    "time": "23'",
                                    "score": "1-0",
                                    "thumb": "https://example.invalid/img/thumb1.jpg",
                                    "litpic": "https://example.invalid/img/goal1.gif?watermark/1/test"
                                  },
                                  {
                                    "id": 30003,
                                    "title": "陈默头球扩大比分！",
                                    "time": "58'",
                                    "score": "2-0",
                                    "thumb": "https://example.invalid/img/goal2.gif"
                                  }
                                ]
                              }
                            }
                          ]
                        }
                        """.trimIndent()
                    path.startsWith("/v2/article/detail/30001") ->
                        """{"code":0,"message":"do not find archive-addon","data":[]}"""
                    path.startsWith("/v2/article/detail/30099") ->
                        """{"code":0,"message":"do not find archive-addon","data":[]}"""
                    path.startsWith("/v2/article/30001/comment") ->
                        """{"errCode":0,"data":[]}"""
                    path.startsWith("/v3/archive/app/tabs/getlists") ->
                        SampleFixtures.load("news_feed_tab1.json")
                    path.startsWith("/v2/article/10001/comment") && path.contains("sort=hot") ->
                        SampleFixtures.load("article_comments_hot.json")
                    path.startsWith("/v2/article/10001/comment") ->
                        SampleFixtures.load("article_comments.json")
                    path.startsWith("/v2/comment/5001") ->
                        SampleFixtures.load("comment_replies.json")
                    path.startsWith("/v2/config/data_menu") ->
                        SampleFixtures.load("data_menu.json")
                    path.startsWith("/soccer/biz/data/standing") ->
                        SampleFixtures.load("standing_epl.json")
                    path.startsWith("/soccer/biz/data/person_ranking") && path.contains("type=goals") ->
                        SampleFixtures.load("person_ranking_goals.json")
                    path.startsWith("/soccer/biz/data/person_ranking") && path.contains("type=assists") ->
                        SampleFixtures.load("person_ranking_assists.json")
                    path.startsWith("/soccer/biz/data/schedule") ->
                        SampleFixtures.load("schedule_epl.json")
                    path.startsWith("/data/tab/new/soccer") ->
                        SampleFixtures.load("match_list_soccer.json")
                    path.startsWith("/mobile/match/situation/54483791") ->
                        SampleFixtures.load("match_situation.json")
                    path.startsWith("/mobile/match/situation/54483931") ->
                        """
                        {
                          "match": {
                            "id": "4483931",
                            "competition": {"id": "4", "short_name": "超级联赛"},
                            "team_A": {"id": "520", "name": "云顶队"},
                            "team_B": {"id": "556", "name": "河谷FC"},
                            "start_play": "2026-12-26 15:00:00",
                            "status": "Fixture"
                          },
                          "info": {
                            "status": "Fixture",
                            "events": [],
                            "statistics": {"list": []}
                          },
                          "matchid": 54483931
                        }
                        """.trimIndent()
                    path.startsWith("/mobile/match/lineup/54483791") ->
                        SampleFixtures.load("match_lineup.json")
                    path.startsWith("/mobile/match/highlights/54618587") ->
                        SampleFixtures.load("match_highlights.json")
                    path.startsWith("/soccer/biz/dqd/team/detail/50000518") ->
                        SampleFixtures.load("team_detail.json")
                    path.startsWith("/soccer/biz/dqd/team/statistic/50000518") ->
                        SampleFixtures.load("team_statistic.json")
                    path.startsWith("/soccer/biz/dqd/team/schedule/50000518") ->
                        SampleFixtures.load("team_schedule.json")
                    path.startsWith("/soccer/biz/dqd/v1/team/member/50000518") ->
                        SampleFixtures.load("team_member.json")
                    path.startsWith("/soccer/biz/dqd/person/detail/50000116") ->
                        SampleFixtures.load("person_detail.json")
                    path.startsWith("/soccer/biz/dqd/person/statistic/50000116") ->
                        SampleFixtures.load("person_statistic.json")
                    else -> return MockResponse().setResponseCode(404).setBody("""{"error":"not found: $path"}""")
                }
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        server.start()

        val client = NetworkFactory.createOkHttpClient()
        val baseUrl = server.url("/").toString()
        feedApi = NetworkFactory.createRetrofit(baseUrl, client, json).create(FeedApiService::class.java)
        statsApi = NetworkFactory.createRetrofit(baseUrl, client, json).create(StatsApiService::class.java)
        filterEngine = ContentFilterEngine()
        newsRepo = NewsRepositoryImpl(feedApi, filterEngine, ArticleHtmlCleaner(filterEngine), json)
        matchRepo = MatchRepositoryImpl(feedApi, statsApi, filterEngine, json)
        competitionRepo = CompetitionRepositoryImpl(feedApi, statsApi, filterEngine)
        entityRepo = EntityRepositoryImpl(feedApi, statsApi, filterEngine)
        searchRepo = SearchRepositoryImpl(feedApi, entityRepo, newsRepo, filterEngine, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun search_handlesPolymorphicMatchesObjectVsEmptyArrayAndNewsFallbacks() = runTest {
        val teamResult = searchRepo.searchAll("team_query").getOrThrow()
        assertEquals(2, teamResult.teams.size)
        assertEquals("50000513", teamResult.teams.first().teamId)
        assertEquals("星海竞技", teamResult.teams.first().name)
        assertEquals(1, teamResult.matches.size)
        assertEquals("54483754", teamResult.matches.first().matchId)
        assertTrue(teamResult.articles.isNotEmpty())
        assertFalse(teamResult.articles.any { it.id == "20002" })

        val playerResult = searchRepo.searchAll("player_query").getOrThrow()
        assertEquals(1, playerResult.players.size)
        assertEquals("50000116", playerResult.players.first().playerId)
        assertEquals("陈默", playerResult.players.first().name)
        assertTrue(playerResult.matches.isEmpty())
        assertTrue(playerResult.articles.isNotEmpty())

        val tab1 = NewsTab("1", "头条", server.url("/v3/archive/app/tabs/getlists?id=1").toString())
        newsRepo.getNewsFeed(tab1).getOrThrow()
        val keywordResult = searchRepo.searchAll("林远").getOrThrow()
        assertTrue(keywordResult.articles.any { it.id == "10001" })
    }

    @Test
    fun hotNewsTab104_flattensGroupedContentsAndHandlesPolymorphicVideoFields() = runTest {
        val hotTab = NewsTab(
            id = "104",
            label = "热门",
            apiUrl = server.url("/v3/archive/app/tabs/getlists?id=104").toString(),
            isHotGrouped = true,
        )
        val page = newsRepo.getNewsFeed(hotTab).getOrThrow()
        assertEquals(1, page.articles.size)
        assertEquals("7001", page.articles.first().id)
        assertTrue(page.articles.first().isVideo)
    }

    @Test
    fun commentsAndReplies_joinNormalizedUserListCorrectly() = runTest {
        val latest = newsRepo.getArticleComments("10001", hot = false).getOrThrow()
        assertEquals(2, latest.comments.size)
        assertEquals(2, latest.totalCount)
        assertNotNull(latest.nextPageUrl)
        assertEquals("球迷甲", latest.comments[0].username)
        assertEquals(2, latest.comments[0].attachmentImageUrls.size)
        assertEquals("球迷乙", latest.comments[1].username)
        assertEquals("北京", latest.comments[1].region)

        val hot = newsRepo.getArticleComments("10001", hot = true).getOrThrow()
        assertEquals(1, hot.comments.size)
        assertEquals(1, hot.totalCount)
        assertEquals("球迷甲", hot.comments.first().username)
        assertEquals(42, hot.comments.first().upCount)
        assertTrue(hot.comments.first().isGodComment)

        val replies = newsRepo.getCommentReplies("5001").getOrThrow()
        assertEquals("球迷甲", replies.parentComment.username)
        assertEquals(1, replies.totalReplies)
        assertEquals("球迷丙", replies.replies.single().username)
    }

    @Test
    fun standingsRankingsAndSchedule_mapZeroIndexedZonesAndNormalizedIds() = runTest {
        val competitions = competitionRepo.getCleanCompetitions().getOrThrow()
        assertTrue(competitions.any { it.competitionId == "4" && it.name == "超级联赛" && it.currentSeasonId == "27502" })
        assertFalse(competitions.any { it.competitionId == "3010" })

        val standings = competitionRepo.getStandings("50000004", "27502").getOrThrow()
        assertEquals("4", standings.competitionId)
        val group = standings.groups.single()
        assertEquals(20, group.rows.size)
        assertEquals(StandingZoneType.UCL, group.rows[0].zoneType)
        assertEquals("星海竞技", group.rows[0].teamName)
        assertEquals(StandingZoneType.UCL, group.rows[3].zoneType)
        assertEquals(StandingZoneType.UEL, group.rows[4].zoneType)
        assertEquals(null, group.rows[5].zoneType)
        assertEquals(StandingZoneType.RELEGATION, group.rows[17].zoneType)
        assertEquals(StandingZoneType.RELEGATION, group.rows[19].zoneType)

        val scorers = competitionRepo.getPlayerRankings("27502", "goals").getOrThrow()
        assertEquals("林远", scorers.first().playerName)
        assertEquals("15(1)", scorers.first().valueDisplay)

        val assists = competitionRepo.getPlayerRankings("27502", "assists").getOrThrow()
        assertEquals("陈默", assists.first().playerName)
        assertEquals("8", assists.first().valueDisplay)

        val schedule = competitionRepo.getSchedule("27502", roundId = "527785", gameweek = "1").getOrThrow()
        assertEquals(2, schedule.rounds.size)
        assertEquals("54483791", schedule.matches.first().matchId)
    }

    @Test
    fun matchSituationLineupHighlightsAndRelatedNews_parsePolymorphicPayloads() = runTest {
        val situation = matchRepo.getMatchSituation("54483791").getOrThrow()
        assertEquals(MatchStatus.PLAYED, situation.header.status)
        assertEquals(2, situation.header.homeScore)
        assertEquals(0, situation.header.awayScore)
        assertEquals(5, situation.header.homeRank)
        assertEquals(6, situation.header.awayRank)
        assertEquals(MatchEventType.GOAL, situation.events.first().type)
        assertEquals("50574562", situation.events.first().playerId)
        assertTrue(situation.stats.any { it.label == "控球率" && it.homeDisplay == "59%" })
        assertTrue(situation.stats.any { it.label == "预期进球(xG)" && it.homeDisplay == "1.66" })

        val upcoming = matchRepo.getMatchSituation("54483931").getOrThrow()
        assertEquals(MatchStatus.FIXTURE, upcoming.header.status)
        assertTrue(upcoming.events.isEmpty())

        val lineups = matchRepo.getMatchLineups("54483791").getOrThrow()
        assertEquals("北城体育场", lineups.venueName)
        assertEquals("裁判甲", lineups.referee)
        assertTrue(lineups.homeStarters.any { it.name == "林远" && it.isCaptain })
        assertTrue(lineups.homeSubs.isNotEmpty())

        val highlights = matchRepo.getMatchHighlights("54618587").getOrThrow()
        assertEquals("https://example.invalid/video/match_highlights.mp4", highlights.videoUrl)

        val relatedNews = matchRepo.getMatchRelatedNews("518", "534").getOrThrow()
        assertTrue(relatedNews.isNotEmpty())
        assertFalse(relatedNews.any { it.id == "20002" })
    }

    @Test
    fun teamAndPlayerEndpoints_parseProfileStatsSquadScheduleAndNews() = runTest {
        val teamProfile = entityRepo.getTeamProfile("518").getOrThrow()
        assertEquals("50000518", teamProfile.teamId)
        assertEquals("北城联", teamProfile.name)
        assertEquals("North City United", teamProfile.englishName)
        assertTrue(teamProfile.trophies.isNotEmpty())

        val teamStats = entityRepo.getTeamStatisticSummary("50000518").getOrThrow()
        assertEquals("2026/2027", teamStats.seasonName)
        assertEquals(5, teamStats.leagueRank)
        assertEquals(28, teamStats.points)
        assertTrue(teamStats.leaders.any { it.statLabel == "进球" && it.playerName == "林远" && it.value == "9" })

        val teamSchedule = entityRepo.getTeamSchedule("50000518").getOrThrow()
        assertEquals(2, teamSchedule.size)
        assertTrue(teamSchedule.any { it.status == MatchStatus.PLAYED })
        assertTrue(teamSchedule.any { it.status == MatchStatus.FIXTURE })

        val squad = entityRepo.getTeamSquad("50000518").getOrThrow()
        assertTrue(squad.any { it.groupTitle == "教练" && it.members.any { m -> m.name == "主帅甲" } })
        assertTrue(squad.any { it.groupTitle == "前锋" && it.members.any { m -> m.name == "林远" } })

        val playerProfile = entityRepo.getPlayerProfile("116").getOrThrow()
        assertEquals("50000116", playerProfile.playerId)
        assertEquals("陈默", playerProfile.name)
        assertEquals("星海竞技", playerProfile.currentTeamName)
        assertTrue(playerProfile.styles.contains("喜欢内切"))
        assertTrue(playerProfile.strengths.contains("直接任意球"))
        assertTrue(playerProfile.weaknesses.contains("防守贡献"))

        val playerStats = entityRepo.getPlayerSeasonStats("50000116").getOrThrow()
        assertEquals(1, playerStats.size)
        assertEquals(31, playerStats.first().goals)
        assertEquals(17, playerStats.first().assists)
    }

    @Test
    fun articleDetailAndComments_handlePolymorphicEmptyArrayDataAndGifCollectionCache() = runTest {
        val uncachedResult = newsRepo.getArticleDetail("30099")
        assertTrue(uncachedResult.isFailure)
        assertFalse(uncachedResult.exceptionOrNull()?.message.orEmpty().contains("Expected start of the object"))

        val emptyComments = newsRepo.getArticleComments("30001", hot = false).getOrThrow()
        assertTrue(emptyComments.comments.isEmpty())
        assertEquals(null, emptyComments.nextPageUrl)

        val gifTab = NewsTab("999", "头条", server.url("/v3/archive/app/tabs/getlists?id=999").toString())
        val feedPage = newsRepo.getNewsFeed(gifTab).getOrThrow()
        assertEquals(1, feedPage.articles.size)

        val detail = newsRepo.getArticleDetail("30001").getOrThrow()
        assertEquals("30001", detail.id)
        val headings = detail.blocks.filterIsInstance<ArticleBlock.Heading>()
        val images = detail.blocks.filterIsInstance<ArticleBlock.Image>()
        assertEquals(2, headings.size)
        assertTrue(headings[0].text.contains("林远弧顶兜射破门"))
        assertEquals(2, images.size)
        assertTrue(images.all { it.isGif })
        assertEquals("https://example.invalid/img/goal1.gif", images[0].url)
        assertEquals("https://example.invalid/img/goal2.gif", images[1].url)
    }
}

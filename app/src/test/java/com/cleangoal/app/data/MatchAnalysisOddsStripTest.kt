package com.cleangoal.app.data

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.data.remote.dto.MatchAnalysisInfoDto
import com.cleangoal.app.data.repository.MatchRepositoryImpl
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.MatchAnalysis
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.GET

class MatchAnalysisOddsStripTest {

    @Test
    fun matchAnalysis_parsesCleanSportsStatsAndStripsAllBettingOdds() = runTest {
        val rawJson = SampleFixtures.load("match_analysis.json")
        assertTrue(rawJson.contains("asia_companys"))
        assertTrue(rawJson.contains("euro_companys"))
        assertTrue(rawJson.contains("竞彩官方"))

        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(rawJson).setResponseCode(200))
        server.start()
        try {
            val client = NetworkFactory.createOkHttpClient()
            val json = NetworkFactory.createJson()
            val feedApi = NetworkFactory.createRetrofit(server.url("/").toString(), client, json)
                .create(FeedApiService::class.java)
            val sportApi = NetworkFactory.createRetrofit(server.url("/").toString(), client, json)
                .create(StatsApiService::class.java)
            val repo = MatchRepositoryImpl(feedApi, sportApi, ContentFilterEngine(), json)

            val analysis = repo.getMatchAnalysis("54483791").getOrThrow()

            assertNotNull(analysis.h2hSummary)
            assertEquals(3, analysis.h2hSummary?.homeWins)
            assertEquals(2, analysis.h2hSummary?.draws)
            assertEquals(0, analysis.h2hSummary?.awayWins)
            assertEquals(1, analysis.h2hMatches.size)
            assertEquals(1, analysis.homeRecentMatches.size)
            assertEquals(1, analysis.awayRecentMatches.size)
            assertEquals("54154552", analysis.h2hMatches.first().matchId)
            assertEquals(1, analysis.h2hMatches.first().homeScore)
            assertEquals(1, analysis.h2hMatches.first().awayScore)

            val dtoFieldNames = MatchAnalysisInfoDto::class.java.declaredFields.map { it.name.lowercase() }
            val domainFieldNames = MatchAnalysis::class.java.declaredFields.map { it.name.lowercase() }
            val allFields = dtoFieldNames + domainFieldNames
            assertFalse(allFields.any { it.contains("odds") || it.contains("asia") || it.contains("euro") })

            val serialized = analysis.toString()
            assertFalse(serialized.contains("竞彩"))
            assertFalse(serialized.contains("示例盘口公司"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun retrofitServices_neverDeclareBlockedOddsOrLotteryEndpoints() {
        val feedPaths = FeedApiService::class.java.declaredMethods
            .mapNotNull { it.getAnnotation(GET::class.java)?.value?.lowercase() }
        val statsPaths = StatsApiService::class.java.declaredMethods
            .mapNotNull { it.getAnnotation(GET::class.java)?.value?.lowercase() }
        val allPaths = feedPaths + statsPaths

        assertTrue(allPaths.isNotEmpty())
        for (path in allPaths) {
            assertFalse("Blocked odds path found: $path", path.contains("odds"))
            assertFalse("Blocked lottery path found: $path", path.contains("lottery"))
            assertFalse("Blocked lotzc path found: $path", path.contains("lotzc"))
            assertFalse("Blocked zhuanjia path found: $path", path.contains("zhuanjia"))
        }
    }
}

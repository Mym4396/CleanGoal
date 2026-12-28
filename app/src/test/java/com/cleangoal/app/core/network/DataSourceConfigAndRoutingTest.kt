package com.cleangoal.app.core.network

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DataSourceConfigAndRoutingTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        DataSourceConfig.clearEndpoints()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        DataSourceConfig.clearEndpoints()
        server.shutdown()
    }

    @Test
    fun defaults_areUnconfiguredWithoutCommercialDomains() {
        val current = DataSourceConfig.currentEndpoints()
        assertFalse(current.isConfigured)
        assertEquals("", current.feedBaseUrl)
        assertEquals("", current.statsBaseUrl)
        assertEquals("", current.webBaseUrl)
        assertEquals("未配置", current.displayHostSummary)
        assertEquals("", DataSourceConfig.articleShareUrl("123"))
        assertEquals("", DataSourceConfig.matchShareUrl("456"))
    }

    @Test
    fun validateAndBuildEndpoints_normalizesHttpsAndRejectsInvalidInputs() {
        val ok = DataSourceConfig.validateAndBuildEndpoints(
            feedRaw = "https://feed.example.test",
            statsRaw = "https://stats.example.test/api///",
            webRaw = "https://www.example.test/",
        ).getOrThrow()

        assertEquals("https://feed.example.test/", ok.feedBaseUrl)
        assertEquals("https://stats.example.test/api/", ok.statsBaseUrl)
        assertEquals("https://www.example.test", ok.webBaseUrl)
        assertEquals("feed.example.test", ok.displayHostSummary)
        assertTrue(ok.isConfigured)

        assertTrue(DataSourceConfig.validateAndBuildEndpoints("", "https://stats.example.test/", "").isFailure)
        assertTrue(DataSourceConfig.validateAndBuildEndpoints("https://feed.example.test/", "", "").isFailure)
        assertTrue(DataSourceConfig.validateAndBuildEndpoints("http://feed.example.test/", "https://stats.example.test/", "").isFailure)
        assertTrue(DataSourceConfig.validateAndBuildEndpoints("https://${DataSourceConfig.FEED_PLACEHOLDER_HOST}/", "https://stats.example.test/", "").isFailure)
        assertTrue(DataSourceConfig.validateAndBuildEndpoints("https://feed.example.test/", "https://${DataSourceConfig.STATS_PLACEHOLDER_HOST}/", "").isFailure)
        assertTrue(DataSourceConfig.validateAndBuildEndpoints("https://feed.example.test/", "https://stats.example.test/", "http://www.example.test").isFailure)
    }

    @Test
    fun parseAndExportEndpointsJson_supportsCamelCaseAndSnakeCaseAndRejectsMalformedJson() {
        val exported = DataSourceConfig.exportEndpointsJson(
            DataSourceEndpoints(
                feedBaseUrl = "https://feed.example.test/",
                statsBaseUrl = "https://stats.example.test/",
                webBaseUrl = "https://www.example.test",
            ),
        )
        val roundTripped = DataSourceConfig.parseEndpointsJson(exported).getOrThrow()
        assertEquals("https://feed.example.test/", roundTripped.feedBaseUrl)
        assertEquals("https://stats.example.test/", roundTripped.statsBaseUrl)
        assertEquals("https://www.example.test", roundTripped.webBaseUrl)

        val snake = DataSourceConfig.parseEndpointsJson(
            """{"feed_base_url":"https://f.example.test","stats_base_url":"https://s.example.test","web_base_url":"https://w.example.test/"}""",
        ).getOrThrow()
        assertEquals("https://f.example.test/", snake.feedBaseUrl)
        assertEquals("https://s.example.test/", snake.statsBaseUrl)
        assertEquals("https://w.example.test", snake.webBaseUrl)

        assertTrue(DataSourceConfig.parseEndpointsJson("not-json").isFailure)
        assertTrue(DataSourceConfig.parseEndpointsJson("{}").isFailure)
    }

    @Test
    fun routingInterceptor_throwsWhenUnconfiguredAndMakesZeroNetworkCalls() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor(DataSourceRoutingInterceptor { DataSourceEndpoints() })
            .build()

        val result = runCatching {
            client.newCall(Request.Builder().url("https://${DataSourceConfig.FEED_PLACEHOLDER_HOST}/v2/config/index_menu").build())
                .execute()
                .use { it.body?.string() }
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is DataSourceNotConfiguredException)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun routingInterceptor_rewritesPlaceholderHostsPreservingPrefixPathAndQueryAndPassesOthersThrough() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("feed-ok"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("stats-ok"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("direct-ok"))

        val base = server.url("/proxy/").toString()
        val client = OkHttpClient.Builder()
            .addInterceptor(
                DataSourceRoutingInterceptor {
                    DataSourceEndpoints(
                        feedBaseUrl = base,
                        statsBaseUrl = base,
                        webBaseUrl = "",
                    )
                },
            )
            .build()

        val feedBody = client.newCall(
            Request.Builder()
                .url("https://${DataSourceConfig.FEED_PLACEHOLDER_HOST}/v2/config/index_menu?platform=android&version=830")
                .build(),
        ).execute().use { it.body?.string() }
        assertEquals("feed-ok", feedBody)
        val req1 = server.takeRequest()
        assertEquals("/proxy/v2/config/index_menu?platform=android&version=830", req1.path)

        val statsBody = client.newCall(
            Request.Builder()
                .url("https://${DataSourceConfig.STATS_PLACEHOLDER_HOST}/soccer/biz/data/standing?season_id=9")
                .build(),
        ).execute().use { it.body?.string() }
        assertEquals("stats-ok", statsBody)
        val req2 = server.takeRequest()
        assertEquals("/proxy/soccer/biz/data/standing?season_id=9", req2.path)

        val directBody = client.newCall(
            Request.Builder().url(server.url("/direct?x=1")).build(),
        ).execute().use { it.body?.string() }
        assertEquals("direct-ok", directBody)
        val req3 = server.takeRequest()
        assertEquals("/direct?x=1", req3.path)
    }

    @Test
    fun stripFeedBasePrefix_stripsConfiguredAndPlaceholderBases() {
        DataSourceConfig.updateEndpoints(
            DataSourceEndpoints(
                feedBaseUrl = "https://feed.example.test/",
                statsBaseUrl = "https://stats.example.test/",
            ),
        )
        assertEquals(
            "data/tab/new/soccer",
            DataSourceConfig.stripFeedBasePrefix("https://feed.example.test/data/tab/new/soccer"),
        )
        assertEquals(
            "data/tab/new/important",
            DataSourceConfig.stripFeedBasePrefix("https://${DataSourceConfig.FEED_PLACEHOLDER_HOST}/data/tab/new/important"),
        )
        assertEquals(
            "https://other.example.test/data/tab/x",
            DataSourceConfig.stripFeedBasePrefix("https://other.example.test/data/tab/x"),
        )
        assertEquals("https://www.example.test/article/10", DataSourceConfig.articleShareUrl("10").ifEmpty {
            DataSourceConfig.updateEndpoints(
                DataSourceEndpoints("https://feed.example.test/", "https://stats.example.test/", "https://www.example.test"),
            )
            DataSourceConfig.articleShareUrl("10")
        })
    }
}

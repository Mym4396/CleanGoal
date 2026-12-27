package com.cleangoal.app.data

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.data.repository.MatchRepositoryImpl
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.MatchTab
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class MatchPaginationCursorTest {

    private lateinit var server: MockWebServer
    private lateinit var matchRepo: MatchRepositoryImpl

    private val emptyMatchPageJson = """
        {"list":[],"prevDate":"2026-12-19 00:00:00prev","nextDate":"2027-01-08 00:00:00next"}
    """.trimIndent()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json: Json = NetworkFactory.createJson()
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        matchRepo = MatchRepositoryImpl(
            feedApi = retrofit.create(FeedApiService::class.java),
            statsApi = retrofit.create(StatsApiService::class.java),
            contentFilterEngine = ContentFilterEngine(),
            json = json,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun getMatches_sendsInitOnlyOnInitialLoad_andOmitsInitOnDirectionalPrevNextCursors() = runTest {
        val soccerTab = MatchTab(id = "soccer", label = "足球", apiPath = "data/tab/new/soccer")

        // 1. Initial load: includes init=1, no start param
        server.enqueue(MockResponse().setBody(emptyMatchPageJson).setResponseCode(200))
        val initialPage = matchRepo.getMatches(soccerTab, startParam = null).getOrThrow()
        assertEquals("2026-12-19 00:00:00prev", initialPage.prevStartParam)
        assertEquals("2027-01-08 00:00:00next", initialPage.nextStartParam)
        val req1 = server.takeRequest()
        assertEquals("1", req1.requestUrl?.queryParameter("init"))
        assertNull(req1.requestUrl?.queryParameter("start"))

        // 2. Prev directional cursor: preserves space & "prev" suffix, encodes space as %20, OMITS init
        server.enqueue(MockResponse().setBody(emptyMatchPageJson).setResponseCode(200))
        matchRepo.getMatches(soccerTab, startParam = "2026-12-23 00:00:00prev").getOrThrow()
        val req2 = server.takeRequest()
        assertNull(req2.requestUrl?.queryParameter("init"))
        assertEquals("2026-12-23 00:00:00prev", req2.requestUrl?.queryParameter("start"))
        assertTrue(req2.path.orEmpty().contains("2026-12-23%2000%3A00%3A00prev"))

        // 3. Next directional cursor: preserves "next" suffix and OMITS init
        server.enqueue(MockResponse().setBody(emptyMatchPageJson).setResponseCode(200))
        matchRepo.getMatches(soccerTab, startParam = "2027-01-03 00:00:00next").getOrThrow()
        val req3 = server.takeRequest()
        assertNull(req3.requestUrl?.queryParameter("init"))
        assertEquals("2027-01-03 00:00:00next", req3.requestUrl?.queryParameter("start"))

        // 4. Custom apiPath carrying stale init=1 strips init=1 on directional cursor
        val customTab = MatchTab(
            id = "custom_1",
            label = "自定义",
            apiPath = server.url("/data/tab/custom?init=1&foo=bar").toString(),
        )
        server.enqueue(MockResponse().setBody(emptyMatchPageJson).setResponseCode(200))
        matchRepo.getMatches(customTab, startParam = "2026-12-23 00:00:00prev").getOrThrow()
        val req4 = server.takeRequest()
        assertFalse(req4.path.orEmpty().contains("init="))
        assertEquals("bar", req4.requestUrl?.queryParameter("foo"))
        assertEquals("2026-12-23 00:00:00prev", req4.requestUrl?.queryParameter("start"))
    }
}

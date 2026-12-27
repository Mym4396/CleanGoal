package com.cleangoal.app.data

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.repository.NewsRepositoryImpl
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ArticleCommentEndpointsTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: NewsRepositoryImpl
    private val json = NetworkFactory.createJson()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val retrofit = NetworkFactory.createRetrofit(
            server.url("/").toString(),
            OkHttpClient(),
            json,
        )
        val api = retrofit.create(FeedApiService::class.java)
        val filter = ContentFilterEngine()
        repo = NewsRepositoryImpl(api, filter, ArticleHtmlCleaner(filter), json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun commentsBody(total: Int, nextUrl: String?, commentId: String = "c1"): String {
        val nextJson = if (nextUrl != null) "\"$nextUrl\"" else "null"
        return """
            {
              "errCode": 0,
              "data": {
                "next": $nextJson,
                "comment_total": $total,
                "comment_list": [
                  {"id": "$commentId", "user_id": "u1", "content": "精彩比赛", "up_count": 5, "reply_total": 2}
                ],
                "user_list": [{"id": "u1", "username": "测试球迷A"}]
              }
            }
        """.trimIndent()
    }

    private fun repliesBody(total: Int, nextUrl: String?, replyId: String = "r1"): String {
        val nextJson = if (nextUrl != null) "\"$nextUrl\"" else "null"
        return """
            {
              "errCode": 0,
              "data": {
                "next": $nextJson,
                "comment_total": $total,
                "comment_info": {"id": "5001", "user_id": "u1", "content": "主评论", "up_count": 10, "reply_total": "$total"},
                "reply_list": [
                  {"id": "$replyId", "user_id": "u2", "content": "子评论", "up_count": 3}
                ],
                "user_list": [{"id": "u1", "username": "测试球迷A"}, {"id": "u2", "username": "测试球迷B"}]
              }
            }
        """.trimIndent()
    }

    @Test
    fun hotComments_hitCommentEndpointWithSortHotAndExposeTotal() = runTest {
        val base = server.url("/").toString().trimEnd('/')
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                commentsBody(
                    total = 5750,
                    nextUrl = "$base/v2/article/7001/comment?sort=hot&next=abc&pn=1&platform=h5",
                    commentId = "hot1",
                ),
            ),
        )

        val page = repo.getArticleComments("7001", hot = true).getOrThrow()
        val req = server.takeRequest()

        assertEquals("/v2/article/7001/comment", req.requestUrl?.encodedPath)
        assertEquals("hot", req.requestUrl?.queryParameter("sort"))
        assertEquals("20", req.requestUrl?.queryParameter("size"))
        assertEquals("web", req.requestUrl?.queryParameter("platform"))
        assertEquals(listOf("hot1"), page.comments.map { it.id })
        assertEquals(5750, page.totalCount)
        assertNotNull(page.nextPageUrl)
    }

    @Test
    fun latestPagination_preservesSortAndRewritesPlatformToWeb() = runTest {
        val base = server.url("/").toString().trimEnd('/')
        val serverNext = "$base/v2/article/7001/comment?sort=down&next=xyz&pn=1&platform=h5"
        server.enqueue(MockResponse().setResponseCode(200).setBody(commentsBody(900, serverNext, "l1")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(commentsBody(900, null, "l2")))

        val first = repo.getArticleComments("7001", hot = false).getOrThrow()
        val req1 = server.takeRequest()
        assertEquals("down", req1.requestUrl?.queryParameter("sort"))

        val second = repo.getArticleComments("7001", hot = false, nextPageUrl = first.nextPageUrl).getOrThrow()
        val req2 = server.takeRequest()
        assertEquals("/v2/article/7001/comment", req2.requestUrl?.encodedPath)
        assertEquals("down", req2.requestUrl?.queryParameter("sort"))
        assertEquals("web", req2.requestUrl?.queryParameter("platform"))
        assertEquals("xyz", req2.requestUrl?.queryParameter("next"))
        assertEquals(listOf("l2"), second.comments.map { it.id })
        assertEquals(900, second.totalCount)
    }

    @Test
    fun replies_passSortOnFirstPageAndKeepNextUrlSortWhileAddingPlatform() = runTest {
        val base = server.url("/").toString().trimEnd('/')
        val serverNext = "$base/v2/comment/5001?size=20&sort=hot&next=cur&pn=1"
        server.enqueue(MockResponse().setResponseCode(200).setBody(repliesBody(47, serverNext, "r_down1")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(repliesBody(47, null, "r_hot2")))

        val first = repo.getCommentReplies("5001", sort = "down").getOrThrow()
        val req1 = server.takeRequest()
        assertEquals("/v2/comment/5001", req1.requestUrl?.encodedPath)
        assertEquals("down", req1.requestUrl?.queryParameter("sort"))
        assertEquals("web", req1.requestUrl?.queryParameter("platform"))
        assertEquals(47, first.totalReplies)

        val second = repo.getCommentReplies("5001", nextPageUrl = first.nextPageUrl, sort = "down").getOrThrow()
        val req2 = server.takeRequest()
        assertEquals("/v2/comment/5001", req2.requestUrl?.encodedPath)
        assertEquals("hot", req2.requestUrl?.queryParameter("sort"))
        assertEquals("web", req2.requestUrl?.queryParameter("platform"))
        assertTrue(second.replies.single().username == "测试球迷B")
    }
}

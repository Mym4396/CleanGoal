package com.cleangoal.app.data

import com.cleangoal.app.data.mapper.NewsMapper
import com.cleangoal.app.data.remote.dto.ChannelFeedsResponseDto
import com.cleangoal.app.data.remote.dto.NewsArticleDto
import com.cleangoal.app.data.remote.dto.NewsFeedResponseDto
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.NewsArticle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowCommentsVisibilityMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    @Test
    fun feedDto_mapsZeroCommentsAndShowCommentsFlagFromSyntheticJson() {
        val raw = """
            {
              "id": 1,
              "label": "头条",
              "page": 1,
              "next": "https://example.invalid/feed?page=2",
              "articles": [
                {
                  "id": 900001,
                  "title": "北城联与蓝湾FC热身赛互交白卷",
                  "category": "足球",
                  "author_name": "林远",
                  "url": "https://example.invalid/news/900001",
                  "share": "https://example.invalid/share/900001",
                  "time": "2026-12-27 10:00",
                  "comments_total": 0,
                  "show_comments": true,
                  "tab_ids": [1]
                },
                {
                  "id": 900002,
                  "title": "蓝湾FC小将林远完成帽子戏法",
                  "category": "足球",
                  "author_name": "球迷甲",
                  "url": "https://example.invalid/news/900002",
                  "time": "2026-12-27 11:00",
                  "comments_total": 37,
                  "show_comments": true,
                  "tab_ids": [3]
                },
                {
                  "id": 900003,
                  "title": "球队频道官方公告：北城联青训开放日安排",
                  "category": "足球",
                  "author_name": "林远",
                  "url": "https://example.invalid/news/900003",
                  "time": "2026-12-27 12:00",
                  "comments_total": 0,
                  "show_comments": false,
                  "tab_ids": [1]
                }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<NewsFeedResponseDto>(raw)
        assertEquals(3, dto.articles?.size)
        assertTrue(dto.articles!![0].showComments)
        assertTrue(dto.articles!![1].showComments)
        assertFalse(dto.articles!![2].showComments)

        val page = NewsMapper.mapFeedPage(
            tabId = "1",
            dto = dto,
            filterEngine = ContentFilterEngine(),
        )

        assertEquals(0, page.filteredOutCount)
        assertEquals(3, page.articles.size)

        val zeroComment = page.articles[0]
        assertEquals(0, zeroComment.commentsCount)
        assertTrue(zeroComment.showComments)
        assertEquals("https://example.invalid/share/900001", zeroComment.shareUrl)

        val popular = page.articles[1]
        assertEquals(37, popular.commentsCount)
        assertTrue(popular.showComments)

        val closed = page.articles[2]
        assertEquals(0, closed.commentsCount)
        assertFalse(closed.showComments)
    }

    @Test
    fun articleDto_missingShowCommentsDefaultsToTrueAndHandlesStringCount() {
        val raw = """
            {
              "id": "900010",
              "title": "林远赛后采访谈北城联防守表现",
              "comments_total": "12",
              "url": "https://example.invalid/news/900010"
            }
        """.trimIndent()

        val dto = json.decodeFromString<NewsArticleDto>(raw)
        assertTrue(dto.showComments)

        val mapped = NewsMapper.mapArticle(dto, ContentFilterEngine())
        requireNotNull(mapped)
        assertTrue(mapped.showComments)
        assertEquals(12, mapped.commentsCount)
    }

    @Test
    fun channelFeedPage_propagatesShowCommentsFalseEvenWhenCommentsExist() {
        val raw = """
            {
              "code": 0,
              "data": {
                "page": 1,
                "next": null,
                "articles": [
                  {
                    "id": 900020,
                    "title": "蓝湾FC官方训练图集",
                    "category": "足球",
                    "url": "https://example.invalid/news/900020",
                    "comments_total": 58,
                    "show_comments": false
                  }
                ]
              }
            }
        """.trimIndent()

        val dto = json.decodeFromString<ChannelFeedsResponseDto>(raw)
        val page = NewsMapper.mapChannelFeedPage(
            entityId = "50009999",
            dto = dto,
            filterEngine = ContentFilterEngine(),
        )

        assertEquals(1, page.articles.size)
        assertEquals(58, page.articles[0].commentsCount)
        assertFalse(page.articles[0].showComments)
    }

    @Test
    fun domainModel_showCommentsDefaultsToTrueAtConstructorEnd() {
        val article = NewsArticle(
            id = "900030",
            title = "北城联青年队战胜蓝湾FC",
        )
        assertTrue(article.showComments)
        assertEquals(0, article.commentsCount)

        val copied = article.copy(showComments = false, commentsCount = 7)
        assertFalse(copied.showComments)
        assertEquals(7, copied.commentsCount)
    }
}

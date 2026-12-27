package com.cleangoal.app.domain

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.SampleFixtures
import com.cleangoal.app.data.mapper.MatchMapper
import com.cleangoal.app.data.mapper.NewsMapper
import com.cleangoal.app.data.remote.dto.ChannelFeedsResponseDto
import com.cleangoal.app.data.remote.dto.IndexMenuResponseDto
import com.cleangoal.app.data.remote.dto.MatchMenuResponseDto
import com.cleangoal.app.data.remote.dto.NewsFeedResponseDto
import com.cleangoal.app.domain.filter.ArticleFilterInput
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.NewsArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentFilterEngineTest {

    private val json = NetworkFactory.createJson()

    @Test
    fun indexMenu_stripsBettingGameDramaAndNonFootballTabs() {
        val engine = ContentFilterEngine()
        val dto = json.decodeFromString<IndexMenuResponseDto>(SampleFixtures.load("index_menu.json"))
        val cleanTabs = NewsMapper.mapCleanTabs(dto, engine)
        val tabIds = cleanTabs.map { it.id }.toSet()
        val tabLabels = cleanTabs.map { it.label }.toSet()

        assertFalse(tabIds.contains("58"))
        assertFalse(tabIds.contains("355"))
        assertFalse(tabIds.contains("257"))
        assertFalse(tabIds.contains("353"))
        assertFalse(tabIds.contains("101"))
        assertFalse(tabIds.contains("288"))
        assertFalse(tabIds.contains("219"))
        assertFalse(tabIds.contains("100043"))
        assertFalse(tabIds.contains("247"))
        assertFalse(tabIds.contains("338"))
        assertFalse(tabIds.contains("249"))
        assertFalse(tabIds.contains("248"))
        assertFalse(tabLabels.contains("彩经"))
        assertFalse(tabLabels.contains("晒单"))
        assertFalse(tabLabels.contains("游戏"))
        assertFalse(tabLabels.contains("剧情"))

        assertTrue(tabIds.containsAll(listOf("1", "104", "284", "253", "55", "3", "5", "4", "6", "12", "57", "56", "241", "11")))
        assertTrue(cleanTabs.first { it.id == "104" }.isHotGrouped)
    }

    @Test
    fun newsFeedTab1_stripsFeedComponentsAndTipsterBotsWhileKeepingCleanFootball() {
        val engine = ContentFilterEngine()
        val dto = json.decodeFromString<NewsFeedResponseDto>(SampleFixtures.load("news_feed_tab1.json"))
        val page = NewsMapper.mapFeedPage(
            tabId = "1",
            dto = dto,
            filterEngine = engine,
            strictAntiBettingFilter = true,
            mutedKeywords = emptySet(),
        )

        val keptIds = page.articles.map { it.id }
        assertEquals(listOf("10001", "10006", "10007"), keptIds)
        assertEquals(listOf("10001", "10002"), page.featuredBanners.map { it.id })
        assertFalse(keptIds.contains("10003"))
        assertFalse(keptIds.contains("10004"))
        assertFalse(keptIds.contains("10005"))
        // 3 filtered betting articles + 2 dropped feed_components = 5 purified items
        assertEquals(5, page.filteredOutCount)
        assertEquals(5, engine.sessionPurifiedCount.value)
        // Pinned article uses real 2026 show_time instead of 2029 sort_timestamp
        val pinned = page.articles.first { it.id == "10001" }
        assertTrue(pinned.isTop)
        assertEquals(1798292818L, pinned.publishedAtEpochSec)
        assertTrue(pinned.displayTime.startsWith("2026-12-26"))
    }

    @Test
    fun teamNews_stripsBrandRedirectPromoWhileKeepingClubNews() {
        val engine = ContentFilterEngine()
        val dto = json.decodeFromString<ChannelFeedsResponseDto>(SampleFixtures.load("team_news.json"))
        val page = NewsMapper.mapChannelFeedPage("50000518", dto, engine)

        val keptIds = page.articles.map { it.id }
        assertFalse(keptIds.contains("20002"))
        assertTrue(keptIds.contains("20001"))
        assertTrue(page.filteredOutCount >= 1)
    }

    @Test
    fun matchMenu_stripsLotteryTipsterAndNonFootballTabs() {
        val engine = ContentFilterEngine()
        val dto = json.decodeFromString<MatchMenuResponseDto>(SampleFixtures.load("match_menu.json"))
        val tabs = MatchMapper.mapCleanMatchTabs(dto, engine)
        val labels = tabs.map { it.label }

        assertEquals("soccer", tabs.first().id)
        assertEquals("足球", tabs.first().label)
        assertTrue(tabs.last().isLocalFollowing)
        assertFalse(labels.contains("全部"))
        assertFalse(labels.contains("竞北"))
        assertFalse(labels.contains("专家"))
        assertFalse(labels.contains("NBA"))
        assertFalse(labels.contains("CBA"))
        assertFalse(labels.contains("篮球"))
        assertFalse(labels.contains("网球"))
        assertFalse(labels.contains("电竞"))
        assertTrue(labels.containsAll(listOf("足球", "重要", "英超", "西甲", "德甲", "意甲", "法甲", "欧冠", "中超")))
    }

    @Test
    fun itemFilter_blocksLotteryRegexGamePromosBlockedUrlsAndMutedKeywords() {
        val engine = ContentFilterEngine()

        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "周六015 虚拟联赛前瞻分析")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "赛前伤停速递", authorName = "#测试球探")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "赛前伤停速递", authorName = "走势分析官")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "传奇手游今日开服领礼包码")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "扫码下载游戏送首充福利版")))
        assertTrue(
            engine.shouldFilterArticle(
                ArticleFilterInput(
                    title = "热门榜单",
                    scheme = "app://ad/url?url=https%3A%2F%2Fcc.example.invalid%2Fboard",
                ),
            ),
        )
        assertTrue(engine.isBlockedUrlOrScheme("https://fun.example.invalid/?version=1"))
        assertTrue(engine.isBlockedUrlOrScheme("https://lottery.example.invalid/expert"))
        assertTrue(engine.isBlockedUrlOrScheme("https://zcsd.example.invalid/?from=feed"))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "赛事聚焦", label = "彩经")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "赛事聚焦", label = "手游")))
        assertTrue(engine.shouldFilterArticle(ArticleFilterInput(title = "季后赛集锦", category = "篮球")))
        assertFalse(
            engine.shouldFilterArticle(
                ArticleFilterInput(
                    title = "北城联主场2-0击败蓝湾FC，林远传射建功",
                    authorName = "绿茵记者",
                    category = "足球",
                    label = "深度",
                ),
            ),
        )
        assertTrue(
            engine.shouldFilterArticle(
                candidate = ArticleFilterInput(title = "转会传闻：北城联有意引进新门将", category = "足球"),
                mutedKeywords = setOf("转会传闻"),
            ),
        )
        val reactiveFiltered = engine.filterMutedArticles(
            articles = listOf(
                NewsArticle(id = "1", title = "北城联绝杀蓝湾FC"),
                NewsArticle(id = "2", title = "Here we go! 确认新援加盟"),
            ),
            mutedKeywords = setOf("here we go"),
        )
        assertEquals(listOf("1"), reactiveFiltered.map { it.id })
    }
}

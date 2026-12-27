package com.cleangoal.app.domain

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.SampleFixtures
import com.cleangoal.app.data.mapper.ArticleMapper
import com.cleangoal.app.data.remote.dto.ArticleDetailDataDto
import com.cleangoal.app.data.remote.dto.ArticleDetailResponseDto
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.ArticleBlock
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleHtmlCleanerTest {

    private val json = NetworkFactory.createJson()
    private val filterEngine = ContentFilterEngine()
    private val cleaner = ArticleHtmlCleaner(filterEngine)

    @Test
    fun syntheticArticleDetail_extractsOrigSrcImagesBoldSpansAndRelatedEntities() {
        val dto = json.decodeFromString<ArticleDetailResponseDto>(SampleFixtures.load("article_detail.json"))
        val detail = ArticleMapper.mapArticleDetail("10001", dto, cleaner, json)

        assertEquals("10001", detail.id)
        assertEquals("示例作者A", detail.author)
        assertFalse(detail.isBlockedPaidContent)
        assertFalse(detail.isVideo)

        val images = detail.blocks.filterIsInstance<ArticleBlock.Image>()
        assertEquals(3, images.size)
        assertEquals(3, detail.galleryImages.size)
        assertEquals("https://example.invalid/img/pic1.jpg", images[0].url)
        assertFalse(images[0].url.contains("watermark"))
        assertEquals(750, images[0].width)
        assertEquals(300, images[0].height)
        assertEquals(0, images[0].galleryIndex)
        assertEquals(1, images[1].galleryIndex)
        assertEquals(2, images[2].galleryIndex)

        val paragraphs = detail.blocks.filterIsInstance<ArticleBlock.Paragraph>()
        assertTrue(paragraphs.size >= 3)
        val lineup = paragraphs.first { it.text.startsWith("主队首发：") }
        assertTrue(lineup.spans.any { it.isBold && lineup.text.substring(it.start, it.end) == "主队首发：" })

        assertEquals(2, detail.relatedEntities.size)
        assertEquals("50000518", detail.relatedEntities[0].id)
        assertEquals("TEAM", detail.relatedEntities[0].entityType)
        assertEquals("北城联", detail.relatedEntities[0].name)
        assertEquals("50000534", detail.relatedEntities[1].id)
    }

    @Test
    fun videoArticleDetail_extractsMp4VideoBlockAndPoster() {
        val dto = json.decodeFromString<ArticleDetailResponseDto>(SampleFixtures.load("article_detail_video.json"))
        val detail = ArticleMapper.mapArticleDetail("10099", dto, cleaner, json)

        assertTrue(detail.isVideo)
        val videos = detail.blocks.filterIsInstance<ArticleBlock.Video>()
        assertEquals(1, videos.size)
        assertEquals("https://example.invalid/video/highlights.mp4", videos.first().videoUrl)
        assertNotNull(videos.first().posterUrl)
        assertTrue(videos.first().posterUrl!!.contains("vframe/jpg"))
    }

    @Test
    fun syntheticAdGameDownloadHtml_stripsAllJunkWhilePreservingCleanBlocks() {
        val html = """
            <h2>赛后复盘</h2>
            <script>alert('tracker')</script>
            <style>.x{color:red}</style>
            <iframe src="https://cc.example.invalid/embed"></iframe>
            <div class="ad-banner"><p>立即投注赢大奖</p></div>
            <div id="promo_card"><a href="https://lottery.example.invalid/plan/99">专家红单</a></div>
            <div class="app-download"><p>点击下载App客户端</p></div>
            <div class="game-promo"><p>足球手游开服礼包</p></div>
            <p>北城联在主场完成了精彩逆转，<a href="https://cc.example.invalid/buy">点此购买</a><strong>林远</strong>打进关键球。</p>
            <p><img data-src="https://example.invalid/img/goal_celebration.gif" data-width="480" data-height="270" /></p>
            <blockquote>主教练赛后表示球队配得上三分。</blockquote>
            <table>
              <thead><tr><th>球队</th><th>射门</th></tr></thead>
              <tbody><tr><td>北城联</td><td>18</td></tr></tbody>
            </table>
            <p>下载App，查看更多比赛资讯！</p>
            <p>扫码玩游戏，首充双倍福利！</p>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val allText = cleaned.blocks.joinToString("\n") { block ->
            when (block) {
                is ArticleBlock.Heading -> block.text
                is ArticleBlock.Paragraph -> block.text
                is ArticleBlock.Quote -> block.text
                is ArticleBlock.Table -> (block.headers + block.rows.flatten()).joinToString(" ")
                is ArticleBlock.Image -> block.url
                is ArticleBlock.Video -> block.videoUrl
            }
        }

        assertFalse(allText.contains("tracker"))
        assertFalse(allText.contains("立即投注"))
        assertFalse(allText.contains("专家红单"))
        assertFalse(allText.contains("点此购买"))
        assertFalse(allText.contains("下载App"))
        assertFalse(allText.contains("扫码玩游戏"))
        assertFalse(allText.contains("足球手游"))

        val heading = cleaned.blocks.filterIsInstance<ArticleBlock.Heading>().single()
        assertEquals("赛后复盘", heading.text)
        assertEquals(2, heading.level)

        val gif = cleaned.blocks.filterIsInstance<ArticleBlock.Image>().single()
        assertTrue(gif.isGif)
        assertEquals("https://example.invalid/img/goal_celebration.gif", gif.url)

        val quote = cleaned.blocks.filterIsInstance<ArticleBlock.Quote>().single()
        assertEquals("主教练赛后表示球队配得上三分。", quote.text)

        val table = cleaned.blocks.filterIsInstance<ArticleBlock.Table>().single()
        assertEquals(listOf("球队", "射门"), table.headers)
        assertEquals(listOf(listOf("北城联", "18")), table.rows)
    }

    @Test
    fun paidContentArticle_marksBlockedAndEmitsNoBlocks() {
        val paidDto = ArticleDetailResponseDto(
            code = 0,
            data = json.encodeToJsonElement(
                ArticleDetailDataDto(
                    articleId = JsonPrimitive("999001"),
                    title = "付费方案示例",
                    body = "<p>付费内容正文</p>",
                    isPayShow = 1,
                ),
            ),
        )
        val detail = ArticleMapper.mapArticleDetail("999001", paidDto, cleaner, json)
        assertTrue(detail.isBlockedPaidContent)
        assertTrue(detail.blocks.isEmpty())
        assertTrue(detail.galleryImages.isEmpty())
    }
}

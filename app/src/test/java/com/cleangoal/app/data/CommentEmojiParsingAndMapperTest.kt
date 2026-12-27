package com.cleangoal.app.data

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.mapper.ArticleMapper
import com.cleangoal.app.data.remote.dto.CommentRepliesResponseDto
import com.cleangoal.app.data.remote.dto.CommentsResponseDto
import com.cleangoal.app.domain.filter.CommentBodyParser
import com.cleangoal.app.domain.filter.CommentBodySegment
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentEmojiParsingAndMapperTest {

    private val json = NetworkFactory.createJson()

    private fun loadFixture(name: String): String {
        val stream = javaClass.getResourceAsStream("/fixtures/$name")
            ?: error("Fixture not found: /fixtures/$name")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun latestCommentsFixture_deserializesAndMapsWithEmojisAttachmentsAndQuotes() {
        val dto = json.decodeFromString<CommentsResponseDto>(loadFixture("comment_emoji_samples.json"))
        val page = ArticleMapper.mapCommentPage(dto, json)

        assertNotNull(page.nextPageUrl)
        // 6 raw comments minus 1 ad_dplus promotional account = 5.
        assertEquals(5, page.comments.size)
        assertFalse(page.comments.any { it.username == "推广号" })

        // 1. Plain text comment: unchanged content, no emojis in parser, metadata intact.
        val plain = page.comments[0]
        assertEquals("球迷甲", plain.username)
        assertEquals("下半场边路打得真不错", plain.content)
        assertEquals("北京", plain.region)
        assertEquals(18, plain.upCount)
        assertNull(plain.quotedContent)
        assertEquals(
            listOf(CommentBodySegment.Text("下半场边路打得真不错")),
            CommentBodyParser.parse(plain.content),
        )

        // 2. Plain bracket text without caller map stays text (no bundled third-party asset URLs);
        //    server responses using <img class="face"> resolve directly via parser.
        val shortcodeComment = page.comments[1]
        assertEquals("球迷乙", shortcodeComment.username)
        assertTrue(shortcodeComment.isGodComment)
        assertEquals(42, shortcodeComment.upCount)
        assertEquals(3, shortcodeComment.replyCount)
        assertEquals(
            listOf(CommentBodySegment.Text(shortcodeComment.content)),
            CommentBodyParser.parse(shortcodeComment.content),
        )

        // 3. Inline HTML <img class="face"> + <br/><br/> comment: ordered Text + Image + Text segments.
        val htmlEmoji = page.comments[2]
        val htmlSegments = CommentBodyParser.parse(htmlEmoji.content)
        assertEquals(3, htmlSegments.size)
        assertEquals(
            CommentBodySegment.Text("今晚热刺牛逼\n\n健康的麦迪逊就是强"),
            htmlSegments[0],
        )
        val faceImg1 = htmlSegments[1] as CommentBodySegment.Image
        assertEquals("https://example.invalid/emoji/sticker_face.png", faceImg1.url)
        assertTrue(faceImg1.isEmoji)
        assertEquals(
            "https://example.invalid/emoji/sticker_face.png",
            (htmlSegments[2] as CommentBodySegment.Image).url,
        )
        // Both <img> tags merged cleanly; plain-text join contains zero raw HTML tags.
        val plainJoined = htmlSegments.filterIsInstance<CommentBodySegment.Text>().joinToString("") { it.text }
        assertFalse(plainJoined.contains("<img"))
        assertFalse(plainJoined.contains("<br"))

        // 4. Quote with <img> and [短代码] is cleaned to readable text without bare HTML tags,
        //    and image attachments still map to attachmentImageUrls with watermark stripped.
        val quoted = page.comments[3]
        assertEquals("球迷丙", quoted.username)
        assertEquals("球迷甲", quoted.quotedAuthor)
        val qc = quoted.quotedContent.orEmpty()
        assertFalse(qc.contains("<img"))
        assertFalse(qc.contains("<br"))
        assertTrue(qc.contains("上半场踢得太闷了"))
        assertTrue(qc.contains("[狗头]"))
        assertEquals(2, quoted.attachmentImageUrls.size)
        assertEquals("https://example.invalid/photo/p1.jpg", quoted.attachmentImageUrls[0])
        assertEquals("https://example.invalid/photo/p2.png", quoted.attachmentImageUrls[1])
        assertEquals(quoted.content, CommentBodyParser.toReadableText(quoted.content))

        // 5. Unknown/ad shortcodes stay plain text in body.
        val unknownCode = page.comments[4]
        assertEquals(listOf(CommentBodySegment.Text("[年度最佳][普通符号]")), CommentBodyParser.parse(unknownCode.content))
    }

    @Test
    fun repliesFixture_deserializesAndMapsParentAndRepliesConsistently() {
        val dto = json.decodeFromString<CommentRepliesResponseDto>(loadFixture("comment_emoji_replies.json"))
        val page = ArticleMapper.mapCommentRepliesPage(dto, json)

        assertEquals(12, page.totalReplies)
        assertEquals(2, page.replies.size)
        assertNotNull(page.nextPageUrl)

        // Parent comment uses the same parser contract as list comments.
        assertEquals("球迷乙", page.parentComment.username)
        assertEquals(
            listOf(CommentBodySegment.Text(page.parentComment.content)),
            CommentBodyParser.parse(page.parentComment.content),
        )

        // Reply 1: inline HTML stickers separated by <br/>.
        val reply1 = page.replies[0]
        val r1Segments = CommentBodyParser.parse(reply1.content)
        val r1Images = r1Segments.filterIsInstance<CommentBodySegment.Image>()
        assertEquals(2, r1Images.size)
        assertEquals("https://example.invalid/emoji/reply_sticker.png", r1Images[0].url)
        assertEquals("https://example.invalid/emoji/reply_sticker2.png", r1Images[1].url)
        assertTrue(r1Images.all { it.isEmoji })

        // Reply 2: plain text body + quote containing HTML <img class="face">.
        val reply2 = page.replies[1]
        assertEquals(
            listOf(CommentBodySegment.Text("确实[神扑]")),
            CommentBodyParser.parse(reply2.content),
        )
        val r2Quote = reply2.quotedContent.orEmpty()
        assertEquals("球迷甲", reply2.quotedAuthor)
        assertFalse(r2Quote.contains("<img"))
        assertEquals("兄弟看破不说破[表情]", r2Quote)
    }

    @Test
    fun existingPlainFixtures_stillSatisfyExistingPolymorphicAssertions() {
        val dto = json.decodeFromString<CommentsResponseDto>(loadFixture("article_comments.json"))
        val latest = ArticleMapper.mapCommentPage(dto, json)
        assertEquals(2, latest.comments.size)
        assertEquals("球迷甲", latest.comments[0].username)
        assertEquals(2, latest.comments[0].attachmentImageUrls.size)
        assertEquals("球迷乙", latest.comments[1].username)
        assertEquals("北京", latest.comments[1].region)

        val hotDto = json.decodeFromString<CommentsResponseDto>(loadFixture("article_comments_hot.json"))
        val hot = ArticleMapper.mapCommentPage(hotDto, json)
        assertEquals(1, hot.comments.size)
        assertEquals("球迷甲", hot.comments.first().username)
        assertEquals(42, hot.comments.first().upCount)
        assertTrue(hot.comments.first().isGodComment)
    }
}

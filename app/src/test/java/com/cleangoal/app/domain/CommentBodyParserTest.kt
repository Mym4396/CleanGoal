package com.cleangoal.app.domain

import com.cleangoal.app.domain.filter.CommentBodyParser
import com.cleangoal.app.domain.filter.CommentBodySegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentBodyParserTest {

    private val testEmojiMap = mapOf(
        "[狗头]" to "https://example.invalid/emoji/doge.png",
        "[捂脸]" to "https://example.invalid/emoji/facepalm.png",
        "[神扑]" to "https://example.invalid/emoji/save.png",
        "[RIP]" to "https://example.invalid/emoji/rip.png",
    )

    @Test
    fun pureText_staysSingleTextSegment() {
        val segments = CommentBodyParser.parse("下半场边路配合真流畅！", testEmojiMap)
        assertEquals(listOf(CommentBodySegment.Text("下半场边路配合真流畅！")), segments)
    }

    @Test
    fun inlineFaceImg_mixesTextAndEmojiInOrder() {
        val raw = """今晚热刺牛逼<img src="https://example.invalid/emoji/face_a.png" class="face" />继续加油"""
        val segments = CommentBodyParser.parse(raw, testEmojiMap)

        assertEquals(
            listOf(
                CommentBodySegment.Text("今晚热刺牛逼"),
                CommentBodySegment.Image(
                    url = "https://example.invalid/emoji/face_a.png",
                    isEmoji = true,
                    code = null,
                    alt = "",
                ),
                CommentBodySegment.Text("继续加油"),
            ),
            segments,
        )
    }

    @Test
    fun multipleEmojis_shortcodesAndHtmlTagsPreserveOrder() {
        val raw = """[捂脸]前面<img src="https://example.invalid/e/1.png" class="face"/>[狗头][狗头]"""
        val segments = CommentBodyParser.parse(raw, testEmojiMap)

        assertEquals(5, segments.size)
        assertEquals(CommentBodySegment.Image("https://example.invalid/emoji/facepalm.png", true, "[捂脸]", "[捂脸]"), segments[0])
        assertEquals(CommentBodySegment.Text("前面"), segments[1])
        assertEquals("https://example.invalid/e/1.png", (segments[2] as CommentBodySegment.Image).url)
        assertTrue((segments[2] as CommentBodySegment.Image).isEmoji)
        assertEquals("https://example.invalid/emoji/doge.png", (segments[3] as CommentBodySegment.Image).url)
        assertEquals("https://example.invalid/emoji/doge.png", (segments[4] as CommentBodySegment.Image).url)
        assertEquals("[狗头]", (segments[4] as CommentBodySegment.Image).code)
    }

    @Test
    fun defaultEmojiMap_bundlesNoExternalUrlsAndUsesExplicitMapOrServerImgTags() {
        assertTrue(CommentBodyParser.DEFAULT_EMOJI_MAP.isEmpty())

        // Without a caller-supplied map, bracket text stays readable plain text.
        val raw = "这后卫转身像航母掉头[捂脸][狗头]"
        assertEquals(
            listOf(CommentBodySegment.Text(raw)),
            CommentBodyParser.parse(raw),
        )

        // Server-supplied <img> tags always resolve without any bundled URL map.
        val fromTag = CommentBodyParser.parse("""<img src="https://example.invalid/e/face.png" class="face" />""")
        assertEquals(
            listOf(CommentBodySegment.Image("https://example.invalid/e/face.png", true, null, "")),
            fromTag,
        )

        // Explicit caller map resolves shortcodes to the caller-provided URLs.
        val explicit = CommentBodyParser.parse("这后卫转身像航母掉头[捂脸][狗头]", testEmojiMap)
        val images = explicit.filterIsInstance<CommentBodySegment.Image>()
        assertEquals(listOf("[捂脸]", "[狗头]"), images.map { it.code })
        assertTrue(images.all { it.url.startsWith("https://example.invalid/") })

        // Non-emoji literal brackets and ad shortcodes must stay readable plain text.
        val unknown = CommentBodyParser.parse("[年度最佳][普通符号]不是表情[捂脸]", testEmojiMap)
        assertEquals(
            listOf(
                CommentBodySegment.Text("[年度最佳][普通符号]不是表情"),
                CommentBodySegment.Image("https://example.invalid/emoji/facepalm.png", true, "[捂脸]", "[捂脸]"),
            ),
            unknown,
        )
    }

    @Test
    fun imgSrcDataSrcAndOrigSrc_areRecognizedWithProperPriority() {
        val dataSrc = CommentBodyParser.parse("""<img data-src="https://example.invalid/d.png" src="https://example.invalid/s.png" class="face" />""")
        assertEquals("https://example.invalid/d.png", (dataSrc.single() as CommentBodySegment.Image).url)

        val origSrc = CommentBodyParser.parse("""<img orig-src='https://example.invalid/o.png' data-src="https://example.invalid/d.png" src="https://example.invalid/s.png" class="face" />""")
        assertEquals("https://example.invalid/o.png", (origSrc.single() as CommentBodySegment.Image).url)

        val srcOnly = CommentBodyParser.parse("""<img src="https://example.invalid/only.png" class="face">""")
        assertEquals("https://example.invalid/only.png", (srcOnly.single() as CommentBodySegment.Image).url)

        // Placeholder data: URI in src is skipped in favor of real data-src.
        val placeholder = CommentBodyParser.parse("""<img src="data:image/gif;base64,R0lGOD" data-src="https://example.invalid/real.png" class="face" />""")
        assertEquals("https://example.invalid/real.png", (placeholder.single() as CommentBodySegment.Image).url)
    }

    @Test
    fun imageUrl_normalizesHttpSchemeAndDecodesAmpersandEntity() {
        val raw = """<img src="http://example.invalid/face.png?a=1&amp;b=2" class="face" />"""
        val seg = CommentBodyParser.parse(raw).single() as CommentBodySegment.Image
        assertEquals("https://example.invalid/face.png?a=1&b=2", seg.url)
    }

    @Test
    fun nonFaceOrLargeImages_areMarkedStandaloneWhileFaceClassIsInlineEmoji() {
        val large = CommentBodyParser.parse("""<img src="https://example.invalid/big.jpg" width="600" height="400" />""")
        assertFalse((large.single() as CommentBodySegment.Image).isEmoji)

        val plainImgNoClass = CommentBodyParser.parse("""<img src="https://example.invalid/photo.jpg" />""")
        assertFalse((plainImgNoClass.single() as CommentBodySegment.Image).isEmoji)

        val faceImg = CommentBodyParser.parse("""<img src="https://example.invalid/face.png" class="face" />""")
        assertTrue((faceImg.single() as CommentBodySegment.Image).isEmoji)
    }

    @Test
    fun htmlEntitiesAndLineBreaks_areDecodedOnceAndNormalized() {
        val raw = "第一行 &amp; A&amp;B &lt;3 &gt; &quot;引号&quot; &#39;单&#x27; &nbsp;<br/>第二行<br><br />第三行\r\n第四行"
        val seg = CommentBodyParser.parse(raw, testEmojiMap).single() as CommentBodySegment.Text
        assertEquals("第一行 & A&B <3 > \"引号\" '单' \u00A0\n第二行\n\n第三行\n第四行", seg.text)
        assertTrue(seg.text.contains("\u00A0"))

        // HTML-escaped tag-like text must decode to literal text, NOT become a parsed image tag.
        val escaped = CommentBodyParser.parse("""&lt;img src="https://example.invalid/x.png" class="face" /&gt;""", testEmojiMap)
        assertEquals(listOf(CommentBodySegment.Text("""<img src="https://example.invalid/x.png" class="face" />""")), escaped)

        // Bare less-than in math/comparisons is never eaten as HTML.
        val bareLt = CommentBodyParser.parse("比分 2 < 3，时间 <5 分钟")
        assertEquals(listOf(CommentBodySegment.Text("比分 2 < 3，时间 <5 分钟")), bareLt)
    }

    @Test
    fun toReadableText_cleansHtmlTagsAndConvertsFaceImagesToReadableCodes() {
        val realFaceUrl = "https://example.invalid/emoji/facepalm.png"
        val raw = """今晚热刺牛逼<img src="$realFaceUrl" class="face" /><br/>健康的麦迪逊<img src="https://example.invalid/unknown_sticker.png" class="face" />[狗头]"""
        val cleaned = CommentBodyParser.toReadableText(raw, testEmojiMap)

        assertFalse(cleaned.contains("<img"))
        assertFalse(cleaned.contains("<br"))
        assertEquals("今晚热刺牛逼[捂脸]\n健康的麦迪逊[表情][狗头]", cleaned)
        // Idempotent on its own output.
        assertEquals(cleaned, CommentBodyParser.toReadableText(cleaned))

        // Unknown sticker with alt text uses alt text.
        assertEquals(
            "看[滑稽表情]",
            CommentBodyParser.toReadableText("""看<img src="https://example.invalid/x.png" class="face" alt="[滑稽表情]" />"""),
        )
    }

    @Test
    fun nullOrBlankInput_producesEmptySegmentsOrEmptyText() {
        assertTrue(CommentBodyParser.parse(null).isEmpty())
        assertTrue(CommentBodyParser.parse("").isEmpty())
        assertEquals("", CommentBodyParser.toReadableText(null))
        assertEquals("", CommentBodyParser.toReadableText("   <br/>  "))
    }
}

package com.cleangoal.app.domain

import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.ArticleBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the preview URL contract on [ArticleBlock.Image]:
 * - `url` and `galleryImages` keep the original (`orig-src` > `data-src` > `src`) cleaned URL so
 *   tapping a photo still opens the full-resolution original.
 * - `previewUrl` is the sanitized `data-src` (server-precompressed 200x GIF or 720px static image),
 *   used only while the original is loading.
 * - `previewUrl` is null when `data-src` is missing/blank/blocked or equals the main `url`, so the
 *   loading placeholder never fetches a duplicate of the URL already being loaded.
 */
class GifSpeedupArticlePreviewUrlTest {

    private val cleaner = ArticleHtmlCleaner(ContentFilterEngine())

    @Test
    fun gifWithOrigSrcAndDataSrc_usesOrigForUrlAnd200xDataSrcForPreviewWithoutWatermark() {
        val html = """
            <p>北城联前场反击，林远推射破门！</p>
            <p><img data-src="https://example.invalid/img/200x-/-/-/beichen_goal.gif?watermark/1/brand" data-width="440" data-height="248" data-gif-src="https://example.invalid/img/orig/beichen_goal.gif" orig-src="https://example.invalid/img/orig/beichen_goal.gif?watermark/1/brand" /></p>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val image = cleaned.blocks.filterIsInstance<ArticleBlock.Image>().single()

        assertEquals("https://example.invalid/img/orig/beichen_goal.gif", image.url)
        assertEquals("https://example.invalid/img/200x-/-/-/beichen_goal.gif", image.previewUrl)
        assertTrue(image.isGif)
        assertEquals(440, image.width)
        assertEquals(248, image.height)

        assertFalse(image.url.contains("watermark"))
        assertFalse(image.previewUrl!!.contains("watermark"))
        assertFalse(image.previewUrl!!.contains("imageMogr2"))
        assertFalse(image.url.contains("imageMogr2"))

        // Gallery / tap-to-zoom keeps the original image URL, not the preview.
        assertEquals(listOf(image.url), cleaned.galleryImages)
        assertFalse(cleaned.galleryImages.contains(image.previewUrl))
        assertEquals(0, image.galleryIndex)
    }

    @Test
    fun staticImageWithOrigSrcAndDataSrc_usesOrigForUrlAnd720StaticDataSrcForPreview() {
        val html = """
            <figure>
              <img data-src="https://example.invalid/img/720x-/bluebay_save.jpg?watermark/1/brand" data-width="720" data-height="405" orig-src="https://example.invalid/img/full/bluebay_save.jpg?watermark/1/brand" />
              <figcaption>蓝湾FC门将扑救瞬间</figcaption>
            </figure>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val image = cleaned.blocks.filterIsInstance<ArticleBlock.Image>().single()

        assertEquals("https://example.invalid/img/full/bluebay_save.jpg", image.url)
        assertEquals("https://example.invalid/img/720x-/bluebay_save.jpg", image.previewUrl)
        assertFalse(image.isGif)
        assertEquals("蓝湾FC门将扑救瞬间", image.caption)
        assertEquals(listOf(image.url), cleaned.galleryImages)
    }

    @Test
    fun multipleImages_galleryImagesAlwaysMatchBlockUrlsNotPreviews() {
        val html = """
            <p><img orig-src="https://example.invalid/orig/a.gif" data-src="https://example.invalid/img/200x-/-/-/a.gif" data-width="440" data-height="248" /></p>
            <p><img orig-src="https://example.invalid/orig/b.jpg" data-src="https://example.invalid/img/720x-/b.jpg" data-width="720" data-height="480" /></p>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val images = cleaned.blocks.filterIsInstance<ArticleBlock.Image>()

        assertEquals(2, images.size)
        assertEquals(
            listOf("https://example.invalid/orig/a.gif", "https://example.invalid/orig/b.jpg"),
            images.map { it.url },
        )
        assertEquals(
            listOf("https://example.invalid/img/200x-/-/-/a.gif", "https://example.invalid/img/720x-/b.jpg"),
            images.map { it.previewUrl },
        )
        assertEquals(images.map { it.url }, cleaned.galleryImages)
        assertEquals(listOf(0, 1), images.map { it.galleryIndex })
    }

    @Test
    fun imageWithoutDataSrc_previewUrlIsNullAndUrlKeepsOriginalPriority() {
        val html = """
            <p><img orig-src="https://example.invalid/orig/only_orig.jpg?watermark/1/x" src="https://example.invalid/src/ignored.jpg" data-width="600" data-height="400" /></p>
            <p><img src="https://example.invalid/src/only_src.png?watermark/1/x" data-width="300" data-height="200" /></p>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val images = cleaned.blocks.filterIsInstance<ArticleBlock.Image>()

        assertEquals(2, images.size)
        assertEquals("https://example.invalid/orig/only_orig.jpg", images[0].url)
        assertNull(images[0].previewUrl)
        assertEquals("https://example.invalid/src/only_src.png", images[1].url)
        assertNull(images[1].previewUrl)
        assertEquals(images.map { it.url }, cleaned.galleryImages)
    }

    @Test
    fun dataSrcMissingBlankBlockedOrSameAsUrl_previewUrlIsNull() {
        val html = """
            <p><img data-src="https://example.invalid/same/pic.jpg?watermark/1/x" orig-src="https://example.invalid/same/pic.jpg" /></p>
            <p><img data-src="https://example.invalid/img/200x-/-/-/only_ds.gif" data-width="200" data-height="120" /></p>
            <p><img data-src="   " orig-src="https://example.invalid/orig/blank_ds.jpg" /></p>
            <p><img data-src="https://stat.example.invalid/collect/pixel.gif" orig-src="https://example.invalid/orig/blocked_ds.jpg" /></p>
            <p><img data-src="ad://open" orig-src="https://example.invalid/orig/scheme_ds.jpg" /></p>
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html)
        val images = cleaned.blocks.filterIsInstance<ArticleBlock.Image>()

        assertEquals(5, images.size)
        // data-src == cleanUrl (after watermark strip) -> null preview avoids duplicate request
        assertEquals("https://example.invalid/same/pic.jpg", images[0].url)
        assertNull(images[0].previewUrl)
        // orig-src absent so main url already falls back to data-src -> null preview
        assertEquals("https://example.invalid/img/200x-/-/-/only_ds.gif", images[1].url)
        assertNull(images[1].previewUrl)
        assertEquals("https://example.invalid/orig/blank_ds.jpg", images[2].url)
        assertNull(images[2].previewUrl)
        // blocked data-src is rejected by sanitizeImageUrl instead of leaking into previewUrl
        assertEquals("https://example.invalid/orig/blocked_ds.jpg", images[3].url)
        assertNull(images[3].previewUrl)
        assertEquals("https://example.invalid/orig/scheme_ds.jpg", images[4].url)
        assertNull(images[4].previewUrl)
        assertEquals(images.map { it.url }, cleaned.galleryImages)
    }

    @Test
    fun stripImageWatermarkFalse_preservesWatermarkQueryOnBothUrlAndPreview() {
        val html = """
            <img orig-src="https://example.invalid/orig/keep.gif?watermark/1/brand" data-src="https://example.invalid/img/200x-/-/-/keep.gif?watermark/1/brand" />
        """.trimIndent()

        val cleaned = cleaner.parseAndClean(html, stripImageWatermark = false)
        val image = cleaned.blocks.filterIsInstance<ArticleBlock.Image>().single()

        assertEquals("https://example.invalid/orig/keep.gif?watermark/1/brand", image.url)
        assertEquals("https://example.invalid/img/200x-/-/-/keep.gif?watermark/1/brand", image.previewUrl)
        assertEquals(listOf(image.url), cleaned.galleryImages)
    }

    @Test
    fun imageConstructorWithoutPreviewUrl_defaultsToNullAndStaysCompatible() {
        val named = ArticleBlock.Image(url = "https://example.invalid/compat/named.jpg", galleryIndex = 2)
        val positional = ArticleBlock.Image("https://example.invalid/compat/pos.jpg", 640, 360, false, "球迷甲拍摄", 3)

        assertNull(named.previewUrl)
        assertEquals(2, named.galleryIndex)
        assertNull(positional.previewUrl)
        assertEquals("球迷甲拍摄", positional.caption)
        assertEquals(3, positional.galleryIndex)
    }
}

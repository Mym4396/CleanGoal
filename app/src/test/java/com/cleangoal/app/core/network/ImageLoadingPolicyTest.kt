package com.cleangoal.app.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageLoadingPolicyTest {

    @Test
    fun normalizeImageUrl_upgradesHttpCaseInsensitivelyWithoutCorruptingMixedCaseUrls() {
        assertEquals(
            "https://example.invalid/gif/a.gif",
            ImageLoadingPolicy.normalizeImageUrl("http://example.invalid/gif/a.gif"),
        )
        // Regression: previous inline code produced "https://Http://example.invalid/gif/a.gif"
        // because startsWith(ignoreCase=true) matched but removePrefix was case-sensitive.
        assertEquals(
            "https://example.invalid/gif/a.gif",
            ImageLoadingPolicy.normalizeImageUrl("Http://example.invalid/gif/a.gif"),
        )
        assertEquals(
            "https://example.invalid/gif/a.gif",
            ImageLoadingPolicy.normalizeImageUrl("hTtP://example.invalid/gif/a.gif"),
        )
        assertEquals(
            "https://example.invalid/gif/a.gif",
            ImageLoadingPolicy.normalizeImageUrl("HTTP://example.invalid/gif/a.gif"),
        )
        assertEquals(
            "https://example.invalid/gif/a.gif",
            ImageLoadingPolicy.normalizeImageUrl("  \nhttp://example.invalid/gif/a.gif\t "),
        )
    }

    @Test
    fun normalizeImageUrl_preservesHttpsPathCaseAndQueryParameters() {
        val alreadyHttps = "https://example.invalid/Media/Clip.GIF?imageMogr2/w/640&sig=abc123"
        assertEquals(alreadyHttps, ImageLoadingPolicy.normalizeImageUrl(alreadyHttps))

        assertEquals(
            "https://example.invalid/pic.jpg",
            ImageLoadingPolicy.normalizeImageUrl("  https://example.invalid/pic.jpg  "),
        )
        assertEquals("", ImageLoadingPolicy.normalizeImageUrl("   "))
    }

    @Test
    fun isLikelyGifUrl_matchesGifExtensionCaseInsensitivelyAcrossSuffixes() {
        val positives = listOf(
            "https://example.invalid/gif/goal.gif",
            "https://example.invalid/gif/goal.GIF",
            "https://example.invalid/gif/goal.GiF",
            "https://example.invalid/gif/goal.gif?watermark/2/text/test",
            "https://example.invalid/gif/goal.gif?imageMogr2/thumbnail/600x",
            "https://example.invalid/gif/goal.gif#preview",
            "https://example.invalid/gif/goal.gif?x=1#preview",
            "https://example.invalid/gif/goal.gif!thumb",
            "https://example.invalid/gif/goal.gif!large?foo=bar",
            "http://example.invalid/gif/goal.gif",
            "https://example.invalid/media/image/abc123.gif",
        )
        for (url in positives) {
            assertTrue("Expected GIF URL to match: $url", ImageLoadingPolicy.isLikelyGifUrl(url))
        }
    }

    @Test
    fun isLikelyGifUrl_matchesExplicitGifFormatQueryDirectives() {
        val positives = listOf(
            "https://example.invalid/media/abc123?format=gif",
            "https://example.invalid/media/abc123?w=300&FORMAT=GIF",
            "https://example.invalid/media/abc123?format = gif",
            "https://example.invalid/media/abc123?imageMogr2/format/gif",
            "https://example.invalid/media/abc123?imageView2/2/w/400/format,gif",
        )
        for (url in positives) {
            assertTrue("Expected format directive to match: $url", ImageLoadingPolicy.isLikelyGifUrl(url))
        }
    }

    @Test
    fun isLikelyGifUrl_rejectsStaticImagesVideosAndLookalikes() {
        val negatives = listOf(
            "",
            "   ",
            "https://example.invalid/img/photo.jpg",
            "https://example.invalid/img/photo.jpeg",
            "https://example.invalid/img/photo.png",
            "https://example.invalid/img/photo.webp",
            "https://example.invalid/img/photo.avif",
            "https://example.invalid/img/clip.mp4",
            "https://example.invalid/img/clip.gifv",
            "https://example.invalid/img/photo.gifx",
            "https://example.invalid/img/gif.jpg",
            "https://example.invalid/gif/photo.jpg",
            "https://example.invalid/gif/",
            "https://example.invalid/gif",
            "https://example.invalid/media/abc123",
            "https://example.invalid/img/photo.jpg?notformat=gif",
            "https://example.invalid/img/photo.jpg?format=gifv",
            "https://example.invalid/img/photo.jpg?watermark/2/text/gif",
            "https://example.invalid/img/photo.jpg?url=https://other.invalid/a.gif",
        )
        for (url in negatives) {
            assertFalse("Expected non-GIF URL not to match: $url", ImageLoadingPolicy.isLikelyGifUrl(url))
        }
        assertFalse(ImageLoadingPolicy.isLikelyGifUrl(null))
    }

    @Test
    fun shouldOptimizeAsGif_combinesExplicitHintAndUrlHeuristic() {
        // Explicit hint covers extensionless CDN URLs from match highlight gif_collection.
        assertTrue(
            ImageLoadingPolicy.shouldOptimizeAsGif(
                url = "https://example.invalid/media/abc123",
                explicitIsGif = true,
            ),
        )
        // URL heuristic covers callers that do not pass the explicit flag.
        assertTrue(
            ImageLoadingPolicy.shouldOptimizeAsGif(
                url = "https://example.invalid/media/abc.gif",
                explicitIsGif = false,
            ),
        )
        assertFalse(
            ImageLoadingPolicy.shouldOptimizeAsGif(
                url = "https://example.invalid/media/abc.jpg",
                explicitIsGif = false,
            ),
        )
        assertFalse(ImageLoadingPolicy.shouldOptimizeAsGif(null, explicitIsGif = false))
    }

    @Test
    fun resolveGifDecodeBounds_keepsSmallThumbnailSizesUnchanged() {
        // 88 dp @3x = 264 px square comment thumbnail: must NOT inflate decode size to 1440 px.
        assertEquals(
            264 to 264,
            ImageLoadingPolicy.resolveGifDecodeBounds(widthPx = 264, heightPx = 264),
        )
        // Screen-width 16:9 goal GIF on a 1080 px wide phone.
        assertEquals(
            1080 to 608,
            ImageLoadingPolicy.resolveGifDecodeBounds(widthPx = 1080, heightPx = 608),
        )
    }

    @Test
    fun resolveGifDecodeBounds_boundsUnboundedAndOversizedDimensionsToPositivePixels() {
        val cap = ImageLoadingPolicy.GIF_MAX_DECODE_DIMENSION_PX
        assertTrue(cap >= 1080)

        assertEquals(cap to cap, ImageLoadingPolicy.resolveGifDecodeBounds(null, null))
        assertEquals(cap to 600, ImageLoadingPolicy.resolveGifDecodeBounds(null, 600))
        assertEquals(1080 to cap, ImageLoadingPolicy.resolveGifDecodeBounds(1080, null))
        assertEquals(cap to cap, ImageLoadingPolicy.resolveGifDecodeBounds(3840, 2160))
        assertEquals(cap to 1200, ImageLoadingPolicy.resolveGifDecodeBounds(1920, 1200))
        assertEquals(cap to cap, ImageLoadingPolicy.resolveGifDecodeBounds(0, -10))
    }

    @Test
    fun resolveGifDecodeBounds_respectsCustomCapAndNeverReturnsNonPositiveDimensions() {
        assertEquals(800 to 800, ImageLoadingPolicy.resolveGifDecodeBounds(1600, 900, maxDimensionPx = 800))
        assertEquals(500 to 800, ImageLoadingPolicy.resolveGifDecodeBounds(500, 1600, maxDimensionPx = 800))
        assertEquals(1 to 1, ImageLoadingPolicy.resolveGifDecodeBounds(500, 500, maxDimensionPx = 0))
        assertEquals(1 to 1, ImageLoadingPolicy.resolveGifDecodeBounds(null, -5, maxDimensionPx = -100))
    }

    @Test
    fun cacheBudgetConstants_increaseImageDiskBudgetWithoutChangingApiCache() {
        assertEquals(20L * 1024L * 1024L, ImageLoadingPolicy.HTTP_API_CACHE_MAX_BYTES)
        // Raised from 60 MB into the 120–150 MB target band.
        assertEquals(144L * 1024L * 1024L, ImageLoadingPolicy.IMAGE_DISK_CACHE_MAX_BYTES)
        assertTrue(ImageLoadingPolicy.IMAGE_DISK_CACHE_MAX_BYTES in (120L * 1024 * 1024)..(150L * 1024 * 1024))
        assertTrue(ImageLoadingPolicy.IMAGE_DISK_CACHE_MAX_BYTES > 60L * 1024 * 1024)
    }
}

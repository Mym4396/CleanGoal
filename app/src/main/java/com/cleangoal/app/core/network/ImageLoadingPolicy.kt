package com.cleangoal.app.core.network

/**
 * Pure, Android-independent policies for image and animated GIF loading.
 *
 * Kept free of Android, Compose, and Coil imports so the rules can be unit-tested on the JVM
 * without Robolectric (the project intentionally does not depend on Robolectric).
 */
object ImageLoadingPolicy {

    /** Retrofit/API OkHttp HTTP disk cache budget (kept at 20 MB, unchanged). */
    const val HTTP_API_CACHE_MAX_BYTES: Long = 20L * 1024L * 1024L

    /**
     * Coil image disk cache budget (raised from 60 MB to 144 MB).
     * Football GIFs and comment GIF stickers are typically 2–15 MB each; a 60 MB cache only holds
     * a handful of large GIFs alongside thumbnails and evicts them quickly during scrolling.
     */
    const val IMAGE_DISK_CACHE_MAX_BYTES: Long = 144L * 1024L * 1024L

    /**
     * Upper bound (in physical pixels) for each target decode dimension of animated GIFs.
     * Covers QHD phone screens (1440 px wide) while preventing multi-thousand-pixel source GIFs from
     * being decoded at full resolution when layout constraints are unbounded or oversized.
     */
    const val GIF_MAX_DECODE_DIMENSION_PX: Int = 1440

    /**
     * Normalizes an image URL consistently for network fetch and Coil disk cache keys.
     *
     * Upgrades `http://` (case-insensitive, including mixed-case `Http://`) to `https://`.
     * Unlike the previous inline implementation in SafeAsyncImage (which only stripped lowercase
     * or all-uppercase prefixes), this strips exactly the matched scheme prefix and never produces
     * malformed strings like `https://Http://host/a.gif`. Path case and query parameters (which may
     * carry CDN size/processing or signature parameters) are intentionally preserved.
     */
    fun normalizeImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(HTTP_SCHEME_PREFIX_LENGTH)
        } else {
            trimmed
        }
    }

    /**
     * Lightweight URL-based GIF hint so shared callers (article blocks, comment attachments, etc.)
     * do not have to pass an explicit flag. Uses only string parsing (no android.net.Uri).
     *
     * Recognizes:
     *  - `.gif` path extension (case-insensitive), ignoring query (`?`), fragment (`#`), and
     *    image-processing bang suffix (`!`) such as `a.gif?x=1`, `a.gif!thumb`, `a.GIF#p`.
     *  - `format=gif` query parameter (exact key `format`, case-insensitive).
     *  - Common CDN format conversion directives `/format/gif` (Qiniu imageMogr2) and `format,gif`.
     *
     * Does NOT match static formats (`.jpg`, `.png`, `.webp`), `.gifv` video wrappers, directories
     * merely named `/gif/`, or unrelated query keys such as `notformat=gif`.
     */
    fun isLikelyGifUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()

        val withoutFragment = trimmed.substringBefore('#')
        val query = withoutFragment.substringAfter('?', missingDelimiterValue = "")
        val rawPath = withoutFragment.substringBefore('?')

        val pathPart = if (rawPath.contains("://")) {
            rawPath.substringAfter("://").substringAfter('/', missingDelimiterValue = "")
        } else {
            rawPath
        }
        val cleanPath = pathPart.substringBefore('!')
        if (cleanPath.endsWith(".gif", ignoreCase = true)) {
            return true
        }

        if (query.isNotEmpty()) {
            for (entry in query.split('&')) {
                if (entry.isEmpty()) continue
                val key = entry.substringBefore('=').trim()
                val value = entry.substringAfter('=', missingDelimiterValue = "").trim()
                if (key.equals("format", ignoreCase = true) && value.equals("gif", ignoreCase = true)) {
                    return true
                }
            }
            if (query.contains("/format/gif", ignoreCase = true) ||
                query.contains("format,gif", ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Combines an explicit caller-provided GIF hint with the URL heuristic.
     */
    fun shouldOptimizeAsGif(url: String?, explicitIsGif: Boolean): Boolean =
        explicitIsGif || isLikelyGifUrl(url)

    /**
     * Computes bounded, positive pixel dimensions for GIF decoding given the layout-resolved target
     * pixel dimensions (or null / non-positive when a dimension is unbounded).
     *
     * Why this matters in Coil 2.7 with ImageDecoderDecoder:
     * - Unbounded dimensions arrive as `Dimension.Undefined`. Coil's `toPx(Dimension, Scale)` maps
     *   `Undefined` to `Integer.MAX_VALUE` for `Scale.FIT` and `Integer.MIN_VALUE` for `Scale.FILL`.
     *   When both dimensions are unbounded that either skips `ImageDecoder.setTargetSize` entirely
     *   (decoding the GIF at full source resolution) or yields non-positive target dimensions for FILL.
     * - Supplying bounded positive pixels keeps `setTargetSize` inputs well-formed. Coil's
     *   `ImageDecoderDecoder` multiplies BOTH source width and source height by the same
     *   `computeSizeMultiplier(...)` factor before calling `setTargetSize`, so aspect ratio is always
     *   preserved (GIFs are never stretched or squashed).
     * - Bounded layout sizes that are already smaller than [maxDimensionPx] are kept as-is so small
     *   thumbnails (e.g. 88 dp comment images) are not decoded larger than needed.
     */
    fun resolveGifDecodeBounds(
        widthPx: Int?,
        heightPx: Int?,
        maxDimensionPx: Int = GIF_MAX_DECODE_DIMENSION_PX,
    ): Pair<Int, Int> {
        val cap = maxDimensionPx.coerceAtLeast(1)
        val targetW = widthPx?.takeIf { it > 0 }?.coerceAtMost(cap) ?: cap
        val targetH = heightPx?.takeIf { it > 0 }?.coerceAtMost(cap) ?: cap
        return targetW to targetH
    }

    private const val HTTP_SCHEME_PREFIX_LENGTH = 7
}

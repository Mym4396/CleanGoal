package com.cleangoal.app.domain.filter

object IdNormalizer {
    const val ENTITY_ID_OFFSET: Long = 50_000_000L

    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val HREF_ENTITY_REGEX = Regex("^[a-z0-9+.-]+:///([^/]+)/(\\d+)", RegexOption.IGNORE_CASE)
    private val TRAILING_CURSOR_SUFFIX_REGEX = Regex("(prev|next)$", RegexOption.IGNORE_CASE)

    /**
     * Normalizes team or player IDs to the 8-digit 50xxxxxx format expected by sport-data and channel feeds.
     * Example: "518" -> "50000518", "50000518" -> "50000518".
     */
    fun toPrefixedEntityId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val numeric = trimmed.toLongOrNull() ?: return trimmed
        return if (numeric in 1L until ENTITY_ID_OFFSET) {
            (numeric + ENTITY_ID_OFFSET).toString()
        } else {
            numeric.toString()
        }
    }

    /**
     * Normalizes match IDs to the 8-digit 5xxxxxxx format used across mobile match endpoints and match lists.
     * Example: "4483791" -> "54483791", "54483791" -> "54483791".
     */
    fun toPrefixedMatchId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val numeric = trimmed.toLongOrNull() ?: return trimmed
        return if (numeric in 1L until ENTITY_ID_OFFSET) {
            (numeric + ENTITY_ID_OFFSET).toString()
        } else {
            numeric.toString()
        }
    }

    /**
     * Normalizes competition IDs to raw unprefixed IDs expected by league match tabs and seasons endpoints.
     * Example: "50000004" -> "4", "4" -> "4".
     */
    fun toRawCompetitionId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val numeric = trimmed.toLongOrNull() ?: return trimmed
        return if (numeric >= ENTITY_ID_OFFSET) {
            (numeric - ENTITY_ID_OFFSET).toString()
        } else {
            numeric.toString()
        }
    }

    /**
     * Strips inline HTML highlight tags such as `<font color=#16ac3a>阿森纳</font>` from search results.
     */
    fun stripHtmlTags(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace(HTML_TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .trim()
    }

    /**
     * Parses generic entity deep links like `app:///team/50000528` into `(entityType, normalizedId)`.
     */
    fun extractEntityFromHref(href: String?): Pair<String, String>? {
        if (href.isNullOrBlank()) return null
        val match = HREF_ENTITY_REGEX.find(href.trim()) ?: return null
        val rawType = match.groupValues[1].lowercase()
        val rawId = match.groupValues[2]
        val entityType = when (rawType) {
            "team" -> "TEAM"
            "player", "person" -> "PLAYER"
            else -> "UNKNOWN"
        }
        return entityType to toPrefixedEntityId(rawId)
    }

    /**
     * Normalizes match list `prevDate` / `nextDate` cursors for the `start` query param.
     * Example: "2026-12-22 00:00:00prev" -> "2026-12-2200:00:00".
     */
    fun normalizeMatchCursorParam(rawDate: String?): String? {
        if (rawDate.isNullOrBlank()) return null
        val cleaned = rawDate
            .trim()
            .replace(TRAILING_CURSOR_SUFFIX_REGEX, "")
            .replace(" ", "")
            .trim()
        return cleaned.ifEmpty { null }
    }

    /**
     * Preserves directional cursor suffix (`prev` / `next`) and space separator verbatim
     * (e.g. `"2026-12-23 00:00:00prev"`), required when `init` is omitted for match pagination.
     */
    fun preserveMatchCursorParam(rawDate: String?): String? =
        rawDate?.trim()?.takeIf { it.isNotEmpty() }
}

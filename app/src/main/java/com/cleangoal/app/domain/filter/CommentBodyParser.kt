package com.cleangoal.app.domain.filter

/**
 * Ordered segment of a parsed comment body: plain text or an inline/block image.
 */
sealed interface CommentBodySegment {
    data class Text(val text: String) : CommentBodySegment

    data class Image(
        val url: String,
        val isEmoji: Boolean,
        val code: String? = null,
        val alt: String = "",
    ) : CommentBodySegment
}

/**
 * Pure Kotlin parser for Dongqiudi comment bodies and quotes.
 *
 * - Inline emoji and line breaks arrive in `content` as HTML fragments:
 *   `<img src="https://..." class="face" />` and `<br/>` (sometimes `<br><br/>`), with the
 *   image URLs supplied by the network response itself.
 * - Bracket-like text (`[...]`) stays plain text unless the caller supplies an explicit [emojiMap];
 *   non-emoji brackets (e.g. scores or user text) are always kept as plain text.
 *
 * Pure Kotlin: safe to run in JVM unit tests without Android dependencies.
 */
object CommentBodyParser {

    /**
     * Intentionally empty: this client bundles no third-party image/CDN URLs. Emoji images are
     * resolved from server-supplied `<img>` tags. Callers may pass an explicit [emojiMap] when needed.
     */
    val DEFAULT_EMOJI_MAP: Map<String, String> = emptyMap()

    private val scannerRegex = Regex(
        """<img\b[^>]*>|<br\s*/?>|</?(?:p|div|span|b|strong|i|em|u|font)\b[^>]*>|&(?:amp|lt|gt|quot|apos|nbsp);|&#[0-9]{1,7};|&#[xX][0-9a-fA-F]{1,6};""",
        RegexOption.IGNORE_CASE,
    )

    private val bracketCodeRegex = Regex("""\[[^\[\]\r\n]{1,30}\]""")
    private val entityRegex = Regex(
        """&(?:amp|lt|gt|quot|apos|nbsp);|&#[0-9]{1,7};|&#[xX][0-9a-fA-F]{1,6};""",
        RegexOption.IGNORE_CASE,
    )

    private val namedEntities = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to "\u00A0",
    )

    /**
     * Parses [raw] comment text into an ordered list of [CommentBodySegment.Text] and
     * [CommentBodySegment.Image] segments.
     *
     * - Recognizes `<img>` `orig-src` / `data-src` / `src` (first non-blank non-data URL wins).
     * - `<img class="face">` (and known emoji URLs / tiny dimension icons) become inline emojis
     *   (`isEmoji = true`); other images become standalone images (`isEmoji = false`).
     * - Bracket text matching entries in [emojiMap] becomes inline emojis; unmapped brackets stay text.
     * - `<br>` / `<br/>` and `\r\n` become `\n`; HTML entities are decoded once (never re-parsed as tags).
     * - Leading/trailing whitespace of the overall result is trimmed.
     */
    fun parse(
        raw: String?,
        emojiMap: Map<String, String> = DEFAULT_EMOJI_MAP,
    ): List<CommentBodySegment> {
        if (raw.isNullOrEmpty()) return emptyList()

        val reverseEmojiUrls = emojiMap.entries.associate { (code, url) -> url to code }
        val segments = mutableListOf<CommentBodySegment>()
        val textBuffer = StringBuilder()

        fun emitTextBuffer() {
            if (textBuffer.isEmpty()) return
            val normalized = textBuffer.toString().replace("\r\n", "\n").replace('\r', '\n')
            textBuffer.clear()
            if (normalized.isEmpty()) return
            appendTextWithShortcodes(segments, normalized, emojiMap)
        }

        var lastEnd = 0
        for (match in scannerRegex.findAll(raw)) {
            if (match.range.first > lastEnd) {
                textBuffer.append(raw.substring(lastEnd, match.range.first))
            }
            lastEnd = match.range.last + 1
            val token = match.value

            when {
                token.startsWith("<img", ignoreCase = true) -> {
                    emitTextBuffer()
                    val img = parseImgTag(token, emojiMap, reverseEmojiUrls) ?: continue
                    segments += img
                }
                token.startsWith("<br", ignoreCase = true) -> {
                    textBuffer.append('\n')
                }
                token.startsWith("<") -> {
                    // Formatting-only tag (p/div/span/b/...): drop tag itself, keep inner text.
                }
                token.startsWith("&") -> {
                    textBuffer.append(decodeEntity(token))
                }
            }
        }
        if (lastEnd < raw.length) {
            textBuffer.append(raw.substring(lastEnd))
        }
        emitTextBuffer()

        return trimSegmentEdges(mergeAdjacentText(segments))
    }

    /**
     * Converts [raw] into clean, readable plain text (no HTML tags) suitable for quote previews.
     * Inline emojis become their `[短代码]` when known (or `alt` / `[表情]` otherwise); `<br>` becomes a newline.
     * Idempotent: running [toReadableText] on its own output returns the same string.
     */
    fun toReadableText(
        raw: String?,
        emojiMap: Map<String, String> = DEFAULT_EMOJI_MAP,
    ): String {
        if (raw.isNullOrBlank()) return ""
        val segments = parse(raw, emojiMap)
        val sb = StringBuilder()
        for (seg in segments) {
            when (seg) {
                is CommentBodySegment.Text -> sb.append(seg.text)
                is CommentBodySegment.Image -> sb.append(
                    seg.code?.takeIf { it.isNotBlank() }
                        ?: seg.alt.trim().takeIf { it.isNotEmpty() }
                        ?: "[表情]"
                )
            }
        }
        return sb.toString()
            .replace(Regex("""[ \t\u00A0]+\n"""), "\n")
            .replace(Regex("""\n{2,}"""), "\n")
            .trim()
    }

    private fun appendTextWithShortcodes(
        out: MutableList<CommentBodySegment>,
        text: String,
        emojiMap: Map<String, String>,
    ) {
        var lastEnd = 0
        for (m in bracketCodeRegex.findAll(text)) {
            val code = m.value
            val url = emojiMap[code] ?: continue
            if (m.range.first > lastEnd) {
                out += CommentBodySegment.Text(text.substring(lastEnd, m.range.first))
            }
            out += CommentBodySegment.Image(
                url = url,
                isEmoji = true,
                code = code,
                alt = code,
            )
            lastEnd = m.range.last + 1
        }
        if (lastEnd < text.length) {
            out += CommentBodySegment.Text(text.substring(lastEnd))
        }
    }

    private fun mergeAdjacentText(segments: List<CommentBodySegment>): List<CommentBodySegment> {
        if (segments.isEmpty()) return emptyList()
        val merged = mutableListOf<CommentBodySegment>()
        for (seg in segments) {
            val prev = merged.lastOrNull()
            if (seg is CommentBodySegment.Text && prev is CommentBodySegment.Text) {
                merged[merged.lastIndex] = CommentBodySegment.Text(prev.text + seg.text)
            } else if (seg is CommentBodySegment.Text && seg.text.isEmpty()) {
                continue
            } else {
                merged += seg
            }
        }
        return merged
    }

    private fun trimSegmentEdges(segments: List<CommentBodySegment>): List<CommentBodySegment> {
        val result = segments.toMutableList()
        while (result.isNotEmpty()) {
            val first = result.first()
            if (first is CommentBodySegment.Text) {
                val trimmed = first.text.trimStart()
                if (trimmed.isEmpty()) {
                    result.removeAt(0)
                    continue
                }
                result[0] = CommentBodySegment.Text(trimmed)
            }
            break
        }
        while (result.isNotEmpty()) {
            val last = result.last()
            if (last is CommentBodySegment.Text) {
                val trimmed = last.text.trimEnd()
                if (trimmed.isEmpty()) {
                    result.removeAt(result.lastIndex)
                    continue
                }
                result[result.lastIndex] = CommentBodySegment.Text(trimmed)
            }
            break
        }
        return result
    }

    private fun parseImgTag(
        tag: String,
        emojiMap: Map<String, String>,
        reverseEmojiUrls: Map<String, String>,
    ): CommentBodySegment.Image? {
        val rawUrl = listOf("orig-src", "data-src", "src")
            .asSequence()
            .mapNotNull { attrValue(tag, it) }
            .map { decodeEntitiesInValue(it).trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("data:", ignoreCase = true) }
            ?: return null

        if (!rawUrl.startsWith("https://", ignoreCase = true) &&
            !rawUrl.startsWith("http://", ignoreCase = true)
        ) {
            return null
        }
        val url = if (rawUrl.startsWith("http://", ignoreCase = true)) {
            "https://" + rawUrl.substring("http://".length)
        } else {
            rawUrl
        }

        val classAttr = attrValue(tag, "class")?.lowercase().orEmpty()
        val classTokens = classAttr.split(Regex("""\s+""")).filter { it.isNotEmpty() }.toSet()
        val alt = attrValue(tag, "alt")?.let { decodeEntitiesInValue(it).trim() }.orEmpty()
        val width = (attrValue(tag, "data-width") ?: attrValue(tag, "width"))?.let(::leadingInt)
        val height = (attrValue(tag, "data-height") ?: attrValue(tag, "height"))?.let(::leadingInt)

        val isFaceClass = "face" in classTokens || "emoji" in classTokens
        val knownEmojiCode = reverseEmojiUrls[url]
            ?: alt.takeIf { it.isNotEmpty() && emojiMap.containsKey(it) }

        val isEmoji = when {
            isFaceClass -> true
            knownEmojiCode != null -> true
            (width != null && width in 1..99) || (height != null && height in 1..99) -> true
            (width != null && width >= 200) || (height != null && height >= 200) -> false
            else -> false
        }

        return CommentBodySegment.Image(
            url = url,
            isEmoji = isEmoji,
            code = knownEmojiCode,
            alt = alt,
        )
    }

    private fun attrValue(tag: String, name: String): String? {
        val regex = Regex(
            """\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""",
            RegexOption.IGNORE_CASE,
        )
        val m = regex.find(tag) ?: return null
        return m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
    }

    private fun leadingInt(raw: String): Int? {
        val digits = raw.trim().takeWhile { it.isDigit() }
        return digits.toIntOrNull()
    }

    private fun decodeEntitiesInValue(value: String): String {
        if ('&' !in value) return value
        return entityRegex.replace(value) { m -> decodeEntity(m.value) }
    }

    private fun decodeEntity(entity: String): String {
        if (entity.length < 3 || entity.first() != '&' || entity.last() != ';') return entity
        val body = entity.substring(1, entity.length - 1)
        namedEntities[body.lowercase()]?.let { return it }
        return when {
            body.startsWith("#x", ignoreCase = true) -> {
                val cp = body.substring(2).toIntOrNull(16)
                codePointToString(cp) ?: entity
            }
            body.startsWith("#") -> {
                val cp = body.substring(1).toIntOrNull(10)
                codePointToString(cp) ?: entity
            }
            else -> entity
        }
    }

    private fun codePointToString(cp: Int?): String? {
        if (cp == null || cp <= 0 || cp > Character.MAX_CODE_POINT || cp in 0xD800..0xDFFF) return null
        return runCatching { String(Character.toChars(cp)) }.getOrNull()
    }
}

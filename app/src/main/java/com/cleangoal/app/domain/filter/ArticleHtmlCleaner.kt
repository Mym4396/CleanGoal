package com.cleangoal.app.domain.filter

import com.cleangoal.app.domain.model.ArticleBlock
import com.cleangoal.app.domain.model.InlineSpan
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

data class CleanedArticleContent(
    val blocks: List<ArticleBlock>,
    val galleryImages: List<String>,
)

/**
 * Layer 5 Article HTML Cleaner and native Compose [ArticleBlock] parser backed by Jsoup.
 */
class ArticleHtmlCleaner(
    private val filterEngine: ContentFilterEngine,
) {
    private val tokenSplitRegex = Regex("[\\s_\\-]+")
    private val whitespaceCollapseRegex = Regex("[ \\t\\r\\n\\u00A0]+")

    fun parseAndClean(
        rawHtml: String,
        stripImageWatermark: Boolean = true,
    ): CleanedArticleContent {
        if (rawHtml.isBlank()) {
            return CleanedArticleContent(emptyList(), emptyList())
        }

        val doc = Jsoup.parseBodyFragment(rawHtml)
        val body = doc.body()

        // 1. Strip dangerous / noisy elements
        body.select("script, style, iframe, ins, form, button, noscript").remove()

        // 2. Strip ad / betting / game / download DOM containers (preserve media video containers)
        val toRemove = mutableListOf<Element>()
        for (el in body.allElements) {
            if (el === body) continue
            if (isVideoElement(el)) continue
            if (isBlockedElement(el)) {
                toRemove += el
            }
        }
        toRemove.forEach { it.remove() }

        // 3. Strip links pointing to blocked hosts or ad schemes
        body.select("a[href]").forEach { anchor ->
            val href = anchor.attr("href")
            if (filterEngine.isBlockedUrlOrScheme(href)) {
                anchor.remove()
            }
        }

        // 4. Walk remaining clean DOM into ordered ArticleBlock list
        val blocks = mutableListOf<ArticleBlock>()
        val galleryImages = mutableListOf<String>()
        collectBlocks(body, blocks, galleryImages, stripImageWatermark)

        return CleanedArticleContent(
            blocks = blocks,
            galleryImages = galleryImages,
        )
    }

    fun sanitizeImageUrl(rawUrl: String?, stripWatermark: Boolean = true): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        if (filterEngine.isBlockedUrlOrScheme(trimmed)) return null
        return if (stripWatermark) {
            val watermarkIndex = trimmed.indexOf("?watermark/")
            if (watermarkIndex >= 0) trimmed.substring(0, watermarkIndex) else trimmed
        } else {
            trimmed
        }
    }

    private fun isVideoElement(el: Element): Boolean {
        val tag = el.tagName().lowercase()
        if (tag == "video") return true
        return tag == "div" && el.hasClass("video") && el.attr("src").isNotBlank()
    }

    private fun isBlockedElement(el: Element): Boolean {
        val classAttr = el.className().lowercase()
        val idAttr = el.id().lowercase()
        val combined = "$classAttr $idAttr".trim()
        if (combined.isEmpty()) return false

        if (ContentFilterRules.BLOCKED_HTML_CLASS_SUBSTRINGS.any { combined.contains(it) }) {
            return true
        }
        val tokens = combined.split(tokenSplitRegex).filter { it.isNotEmpty() }
        return tokens.any { it in ContentFilterRules.BLOCKED_HTML_CLASS_TOKENS }
    }

    private fun collectBlocks(
        container: Element,
        blocks: MutableList<ArticleBlock>,
        galleryImages: MutableList<String>,
        stripImageWatermark: Boolean,
    ) {
        for (child in container.childNodes()) {
            when (child) {
                is TextNode -> {
                    val text = normalizeText(child.wholeText)
                    if (text.isNotEmpty() && !isBoilerplateText(text)) {
                        blocks += ArticleBlock.Paragraph(text = text)
                    }
                }
                is Element -> processElement(child, blocks, galleryImages, stripImageWatermark)
            }
        }
    }

    private fun processElement(
        el: Element,
        blocks: MutableList<ArticleBlock>,
        galleryImages: MutableList<String>,
        stripImageWatermark: Boolean,
    ) {
        val tag = el.tagName().lowercase()
        when {
            isVideoElement(el) -> emitVideoBlock(el, blocks, stripImageWatermark)
            tag == "img" -> emitImageBlock(el, caption = null, blocks, galleryImages, stripImageWatermark)
            tag in setOf("h1", "h2", "h3", "h4") -> {
                val text = normalizeText(el.text())
                if (text.isNotEmpty() && !isBoilerplateText(text)) {
                    val level = tag.removePrefix("h").toIntOrNull() ?: 2
                    blocks += ArticleBlock.Heading(text = text, level = level)
                }
            }
            tag == "blockquote" -> {
                val text = normalizeText(el.text())
                if (text.isNotEmpty() && !isBoilerplateText(text)) {
                    blocks += ArticleBlock.Quote(text = text)
                }
            }
            tag == "table" -> emitTableBlock(el, blocks)
            tag == "figure" -> {
                val caption = normalizeText(el.selectFirst("figcaption")?.text().orEmpty()).ifEmpty { null }
                val img = el.selectFirst("img")
                if (img != null) {
                    emitImageBlock(img, caption, blocks, galleryImages, stripImageWatermark)
                } else {
                    collectBlocks(el, blocks, galleryImages, stripImageWatermark)
                }
            }
            tag == "p" || tag == "li" -> processParagraphContainer(el, blocks, galleryImages, stripImageWatermark)
            tag in setOf("ul", "ol", "div", "section", "article") -> {
                // If this block contains nested structural/media children, recurse; otherwise treat as paragraph
                val hasBlockOrMediaChildren = el.children().any { child ->
                    val ct = child.tagName().lowercase()
                    ct in setOf("p", "div", "section", "article", "h1", "h2", "h3", "h4", "blockquote", "table", "ul", "ol", "li", "figure", "img", "video")
                }
                if (hasBlockOrMediaChildren) {
                    collectBlocks(el, blocks, galleryImages, stripImageWatermark)
                } else {
                    processParagraphContainer(el, blocks, galleryImages, stripImageWatermark)
                }
            }
            else -> processParagraphContainer(el, blocks, galleryImages, stripImageWatermark)
        }
    }

    private fun processParagraphContainer(
        el: Element,
        blocks: MutableList<ArticleBlock>,
        galleryImages: MutableList<String>,
        stripImageWatermark: Boolean,
    ) {
        val textBuilder = StringBuilder()
        val spans = mutableListOf<InlineSpan>()

        fun flushParagraph() {
            val raw = textBuilder.toString()
            val trimmedStart = raw.indexOfFirst { !it.isWhitespace() }
            if (trimmedStart < 0) {
                textBuilder.clear()
                spans.clear()
                return
            }
            val trimmedEnd = raw.indexOfLast { !it.isWhitespace() } + 1
            val finalText = raw.substring(trimmedStart, trimmedEnd)
            if (finalText.isNotEmpty() && !isBoilerplateText(finalText)) {
                val adjustedSpans = spans.mapNotNull { span ->
                    val s = (span.start - trimmedStart).coerceIn(0, finalText.length)
                    val e = (span.end - trimmedStart).coerceIn(0, finalText.length)
                    if (e > s) span.copy(start = s, end = e) else null
                }
                blocks += ArticleBlock.Paragraph(text = finalText, spans = adjustedSpans)
            }
            textBuilder.clear()
            spans.clear()
        }

        fun walkInline(
            node: Node,
            isBold: Boolean,
            isItalic: Boolean,
            linkUrl: String?,
        ) {
            when (node) {
                is TextNode -> {
                    val normalized = node.wholeText.replace(whitespaceCollapseRegex, " ")
                    if (normalized.isEmpty()) return
                    val start = textBuilder.length
                    textBuilder.append(normalized)
                    val end = textBuilder.length
                    if (end > start && (isBold || isItalic || linkUrl != null)) {
                        spans += InlineSpan(
                            start = start,
                            end = end,
                            isBold = isBold,
                            isItalic = isItalic,
                            linkUrl = linkUrl,
                        )
                    }
                }
                is Element -> {
                    val tag = node.tagName().lowercase()
                    when {
                        isVideoElement(node) -> {
                            flushParagraph()
                            emitVideoBlock(node, blocks, stripImageWatermark)
                        }
                        tag == "img" -> {
                            flushParagraph()
                            emitImageBlock(node, caption = null, blocks, galleryImages, stripImageWatermark)
                        }
                        tag == "br" -> {
                            if (textBuilder.isNotEmpty() && !textBuilder.endsWith("\n")) {
                                textBuilder.append('\n')
                            }
                        }
                        else -> {
                            val nextBold = isBold || tag == "strong" || tag == "b"
                            val nextItalic = isItalic || tag == "em" || tag == "i"
                            val nextLink = if (tag == "a") {
                                val href = node.attr("href").trim()
                                if (href.isNotEmpty() && !filterEngine.isBlockedUrlOrScheme(href)) href else linkUrl
                            } else {
                                linkUrl
                            }
                            for (child in node.childNodes()) {
                                walkInline(child, nextBold, nextItalic, nextLink)
                            }
                        }
                    }
                }
            }
        }

        for (child in el.childNodes()) {
            walkInline(child, isBold = false, isItalic = false, linkUrl = null)
        }
        flushParagraph()
    }

    private fun emitImageBlock(
        img: Element,
        caption: String?,
        blocks: MutableList<ArticleBlock>,
        galleryImages: MutableList<String>,
        stripImageWatermark: Boolean,
    ) {
        val rawUrl = img.attr("orig-src").ifBlank {
            img.attr("data-src").ifBlank {
                img.attr("src")
            }
        }
        val cleanUrl = sanitizeImageUrl(rawUrl, stripImageWatermark) ?: return
        // Contract: previewUrl comes only from `data-src` sanitized the same way as `url`.
        // It is null when `data-src` is missing/blank/blocked or resolves to the same URL as `url`,
        // so the loading placeholder never issues a duplicate request for the main image itself.
        val previewUrl = sanitizeImageUrl(img.attr("data-src"), stripImageWatermark)
            ?.takeIf { it != cleanUrl }
        val width = img.attr("data-width").toIntOrNull() ?: img.attr("width").toIntOrNull()
        val height = img.attr("data-height").toIntOrNull() ?: img.attr("height").toIntOrNull()
        val isGif = cleanUrl.substringBefore('?').endsWith(".gif", ignoreCase = true)

        val galleryIndex = galleryImages.size
        galleryImages += cleanUrl
        blocks += ArticleBlock.Image(
            url = cleanUrl,
            width = width,
            height = height,
            isGif = isGif,
            caption = caption ?: img.attr("alt").trim().ifEmpty { null },
            galleryIndex = galleryIndex,
            previewUrl = previewUrl,
        )
    }

    private fun emitVideoBlock(
        el: Element,
        blocks: MutableList<ArticleBlock>,
        stripImageWatermark: Boolean,
    ) {
        val rawVideoUrl = el.attr("src").ifBlank {
            el.selectFirst("source")?.attr("src").orEmpty()
        }.trim()
        if (rawVideoUrl.isEmpty() || filterEngine.isBlockedUrlOrScheme(rawVideoUrl)) return

        val posterUrl = sanitizeImageUrl(
            el.attr("thumb").ifBlank { el.attr("poster") },
            stripWatermark = stripImageWatermark,
        )
        val title = el.attr("title").trim().ifEmpty { null }
        blocks += ArticleBlock.Video(
            videoUrl = rawVideoUrl,
            posterUrl = posterUrl,
            title = title,
        )
    }

    private fun emitTableBlock(
        table: Element,
        blocks: MutableList<ArticleBlock>,
    ) {
        val headerCells = table.select("thead tr th").map { normalizeText(it.text()) }
            .ifEmpty {
                val firstRowTh = table.selectFirst("tr")?.select("th")?.map { normalizeText(it.text()) }
                firstRowTh.orEmpty()
            }
        val bodyRows = table.select("tr").mapNotNull { row ->
            val cells = row.select("td").map { normalizeText(it.text()) }
            if (cells.isNotEmpty()) cells else null
        }
        if (headerCells.isNotEmpty() || bodyRows.isNotEmpty()) {
            blocks += ArticleBlock.Table(headers = headerCells, rows = bodyRows)
        }
    }

    private fun isBoilerplateText(text: String): Boolean {
        return ContentFilterRules.BOILERPLATE_PARAGRAPH_PHRASES.any { phrase ->
            text.contains(phrase, ignoreCase = true)
        }
    }

    private fun normalizeText(raw: String): String =
        raw.replace(whitespaceCollapseRegex, " ").trim()
}

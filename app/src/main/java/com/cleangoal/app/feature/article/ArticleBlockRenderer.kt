package com.cleangoal.app.feature.article

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.theme.LocalArticleFontScale
import com.cleangoal.app.core.theme.TabularNumericStyle
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.ArticleBlock

@Composable
fun ArticleBlockRenderer(
    block: ArticleBlock,
    onImageClick: (galleryIndex: Int, url: String) -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalArticleFontScale.current

    when (block) {
        is ArticleBlock.Heading -> HeadingBlockView(
            block = block,
            fontScale = fontScale,
            modifier = modifier,
        )
        is ArticleBlock.Paragraph -> ParagraphBlockView(
            block = block,
            fontScale = fontScale,
            onLinkClick = onLinkClick,
            modifier = modifier,
        )
        is ArticleBlock.Image -> ImageBlockView(
            block = block,
            onClick = { onImageClick(block.galleryIndex, block.url) },
            modifier = modifier,
        )
        is ArticleBlock.Video -> InlineVideoPlayer(
            videoUrl = block.videoUrl,
            posterUrl = block.posterUrl,
            title = block.title,
            onOpenExternalUrl = onLinkClick,
            modifier = modifier,
        )
        is ArticleBlock.Quote -> QuoteBlockView(
            block = block,
            fontScale = fontScale,
            modifier = modifier,
        )
        is ArticleBlock.Table -> TableBlockView(
            block = block,
            fontScale = fontScale,
            modifier = modifier,
        )
    }
}

@Composable
private fun HeadingBlockView(
    block: ArticleBlock.Heading,
    fontScale: Float,
    modifier: Modifier = Modifier,
) {
    val baseSize = when {
        block.level <= 1 -> 20f
        block.level == 2 -> 18f
        else -> 16.5f
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = block.text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = (baseSize * fontScale).sp,
                lineHeight = (baseSize * 1.44f * fontScale).sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ParagraphBlockView(
    block: ArticleBlock.Paragraph,
    fontScale: Float,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (block.text.isBlank()) return
    val linkColor = MaterialTheme.colorScheme.primary

    val annotatedText = remember(block, linkColor) {
        buildAnnotatedString {
            append(block.text)
            val maxLen = block.text.length
            block.spans.forEach { span ->
                val safeStart = span.start.coerceIn(0, maxLen)
                val safeEnd = span.end.coerceIn(safeStart, maxLen)
                if (safeStart >= safeEnd) return@forEach

                if (span.isBold || span.isItalic) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = if (span.isBold) FontWeight.Bold else null,
                            fontStyle = if (span.isItalic) FontStyle.Italic else null,
                        ),
                        start = safeStart,
                        end = safeEnd,
                    )
                }

                val url = span.linkUrl?.trim()?.takeIf { it.isNotEmpty() }
                if (url != null) {
                    addLink(
                        clickable = LinkAnnotation.Clickable(
                            tag = url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = if (span.isBold) FontWeight.Bold else FontWeight.Medium,
                                ),
                            ),
                            linkInteractionListener = { onLinkClick(url) },
                        ),
                        start = safeStart,
                        end = safeEnd,
                    )
                }
            }
        }
    }

    SelectionContainer(modifier = modifier.fillMaxWidth()) {
        Text(
            text = annotatedText,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = (16f * fontScale).sp,
                lineHeight = (27f * fontScale).sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ImageBlockView(
    block: ArticleBlock.Image,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val computedRatio = remember(block.width, block.height) {
        val w = block.width
        val h = block.height
        if (w != null && h != null && w > 0 && h > 0) {
            (w.toFloat() / h.toFloat()).coerceIn(0.48f, 2.4f)
        } else {
            null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
        ) {
            SafeAsyncImage(
                url = block.url,
                contentDescription = block.caption ?: "文章配图",
                isGif = block.isGif,
                placeholderUrl = block.previewUrl,
                contentScale = if (computedRatio != null) ContentScale.Crop else ContentScale.FillWidth,
                showDataSaverLabel = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (computedRatio != null) {
                            Modifier.aspectRatio(computedRatio)
                        } else {
                            Modifier.heightIn(min = 170.dp, max = 440.dp)
                        },
                    ),
            )

            if (block.isGif) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = "GIF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }

        if (!block.caption.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = block.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun QuoteBlockView(
    block: ArticleBlock.Quote,
    fontScale: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)),
            )
            Spacer(modifier = Modifier.width(10.dp))
            SelectionContainer {
                Text(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (14.5f * fontScale).sp,
                        lineHeight = (23f * fontScale).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TableBlockView(
    block: ArticleBlock.Table,
    fontScale: Float,
    modifier: Modifier = Modifier,
) {
    if (block.headers.isEmpty() && block.rows.isEmpty()) return
    val columnCount = maxOf(
        block.headers.size,
        block.rows.maxOfOrNull { it.size } ?: 0,
    ).coerceAtLeast(1)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            if (block.headers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(columnCount) { colIdx ->
                        Text(
                            text = block.headers.getOrElse(colIdx) { "" },
                            style = TabularNumericStyle.copy(
                                fontSize = (13f * fontScale.coerceAtMost(1.2f)).sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .widthIn(min = 76.dp, max = 160.dp)
                                .padding(horizontal = 10.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            block.rows.forEachIndexed { rowIdx, rowCells ->
                Row(
                    modifier = Modifier
                        .background(
                            if (rowIdx % 2 == 1) {
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(columnCount) { colIdx ->
                        Text(
                            text = rowCells.getOrElse(colIdx) { "" },
                            style = TabularNumericStyle.copy(
                                fontSize = (13f * fontScale.coerceAtMost(1.2f)).sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .widthIn(min = 76.dp, max = 160.dp)
                                .padding(horizontal = 10.dp),
                        )
                    }
                }
                if (rowIdx < block.rows.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

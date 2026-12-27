package com.cleangoal.app.domain.model

import com.cleangoal.app.core.network.DataSourceConfig

data class ArticleDetail(
    val id: String,
    val title: String,
    val author: String,
    val displayTime: String,
    val publishedAtEpochSec: Long,
    val thumbUrl: String? = null,
    val shareUrl: String = DataSourceConfig.articleShareUrl(id),
    val isVideo: Boolean = false,
    val blocks: List<ArticleBlock>,
    val galleryImages: List<String>,
    val relatedEntities: List<EntityTag> = emptyList(),
    val isBlockedPaidContent: Boolean = false,
)

sealed interface ArticleBlock {
    data class Heading(
        val text: String,
        val level: Int = 2,
    ) : ArticleBlock

    data class Paragraph(
        val text: String,
        val spans: List<InlineSpan> = emptyList(),
    ) : ArticleBlock

    data class Image(
        val url: String,
        val width: Int? = null,
        val height: Int? = null,
        val isGif: Boolean = false,
        val caption: String? = null,
        val galleryIndex: Int = 0,
        // Lightweight preview from `data-src` shown while [url] loads; null when absent or same as [url].
        val previewUrl: String? = null,
    ) : ArticleBlock

    data class Video(
        val videoUrl: String,
        val posterUrl: String? = null,
        val title: String? = null,
    ) : ArticleBlock

    data class Quote(
        val text: String,
    ) : ArticleBlock

    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>,
    ) : ArticleBlock
}

data class InlineSpan(
    val start: Int,
    val end: Int,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val linkUrl: String? = null,
)

data class Comment(
    val id: String,
    val articleId: String,
    val userId: String,
    val username: String,
    val userAvatarUrl: String? = null,
    val userTeamIconUrl: String? = null,
    val region: String? = null,
    val content: String,
    val upCount: Int,
    val replyCount: Int,
    val createdAtDisplay: String,
    val createdAtEpochSec: Long,
    val isGodComment: Boolean = false,
    val quotedAuthor: String? = null,
    val quotedContent: String? = null,
    val attachmentImageUrls: List<String> = emptyList(),
)

data class CommentPage(
    val comments: List<Comment>,
    val nextPageUrl: String? = null,
    val totalCount: Int? = null,
)

data class CommentRepliesPage(
    val parentComment: Comment,
    val totalReplies: Int,
    val replies: List<Comment>,
    val nextPageUrl: String? = null,
)

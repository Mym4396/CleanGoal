package com.cleangoal.app.data.mapper

import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.data.remote.dto.ArticleDetailDataDto
import com.cleangoal.app.data.remote.dto.ArticleDetailResponseDto
import com.cleangoal.app.data.remote.dto.ArticleInfosDto
import com.cleangoal.app.data.remote.dto.CommentDto
import com.cleangoal.app.data.remote.dto.CommentRepliesDataDto
import com.cleangoal.app.data.remote.dto.CommentRepliesResponseDto
import com.cleangoal.app.data.remote.dto.CommentUserDto
import com.cleangoal.app.data.remote.dto.CommentsDataDto
import com.cleangoal.app.data.remote.dto.CommentsResponseDto
import com.cleangoal.app.data.remote.dto.GifArchiveItemDto
import com.cleangoal.app.data.remote.dto.GifSubItemsDto
import com.cleangoal.app.data.remote.dto.NewsArticleDto
import com.cleangoal.app.data.remote.dto.asBooleanOrFalse
import com.cleangoal.app.data.remote.dto.asIntOrNull
import com.cleangoal.app.data.remote.dto.asIntOrZero
import com.cleangoal.app.data.remote.dto.asLongOrNull
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.data.remote.dto.asStringOrNull
import com.cleangoal.app.data.remote.dto.stringField
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.CommentBodyParser
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.ArticleBlock
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.Comment
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.EntityTag
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

object ArticleMapper {

    fun mapArticleDetail(
        fallbackArticleId: String,
        dto: ArticleDetailResponseDto,
        htmlCleaner: ArticleHtmlCleaner,
        json: Json,
        cachedGifFallback: ArticleDetail? = null,
    ): ArticleDetail {
        val dataElement = dto.data
        val data = if (dataElement is JsonObject) {
            runCatching { json.decodeFromJsonElement<ArticleDetailDataDto>(dataElement) }.getOrNull()
        } else {
            null
        }

        if (data == null) {
            if (cachedGifFallback != null) {
                return cachedGifFallback
            }
            throw IllegalStateException("该动态暂不支持正文详情，请在比赛页查看实时事件")
        }

        val id = data.articleId.asStringOrEmpty().trim().ifEmpty { fallbackArticleId }
        val isBlockedPaid = data.isPayShow != 0

        val cleaned = if (isBlockedPaid) {
            com.cleangoal.app.domain.filter.CleanedArticleContent(emptyList(), emptyList())
        } else {
            htmlCleaner.parseAndClean(data.body)
        }

        val relatedEntities = extractEntityTags(data.infos, json)
        val displayTime = data.time?.trim().orEmpty()
        val epochSec = data.showTime.asLongOrNull()?.takeIf { it > 0L }
            ?: DateTimeUtils.parseShanghaiDateTimeSec(displayTime)
        val isVideo = data.isVideo ||
            data.newVideoDetail.asBooleanOrFalse() ||
            cleaned.blocks.any { it is ArticleBlock.Video }

        return ArticleDetail(
            id = id,
            title = data.title.trim(),
            author = data.writer?.trim().orEmpty(),
            displayTime = displayTime,
            publishedAtEpochSec = epochSec,
            thumbUrl = data.thumb?.trim()?.takeIf { it.isNotEmpty() },
            shareUrl = DataSourceConfig.articleShareUrl(id),
            isVideo = isVideo,
            blocks = cleaned.blocks,
            galleryImages = cleaned.galleryImages,
            relatedEntities = relatedEntities,
            isBlockedPaidContent = isBlockedPaid,
        )
    }

    /**
     * Converts a live GIF-timeline feed card (`collection_type == "gif"` with `sub_items.archives[]`)
     * into a native [ArticleDetail] so tapping it renders cleanly even when `v2/article/detail/{id}`
     * returns `"data": []`.
     */
    fun mapGifCollectionArticleDetail(
        dto: NewsArticleDto,
        htmlCleaner: ArticleHtmlCleaner,
        json: Json,
    ): ArticleDetail? {
        val collectionType = dto.collectionType.asStringOrNull()?.trim()
        if (!collectionType.equals("gif", ignoreCase = true)) return null
        val id = dto.id.asStringOrEmpty().trim()
        val title = dto.title.trim()
        if (id.isEmpty() || title.isEmpty()) return null

        val archives: List<GifArchiveItemDto> = when (val sub = dto.subItems) {
            is JsonObject -> runCatching {
                json.decodeFromJsonElement<GifSubItemsDto>(sub).archives
            }.getOrDefault(emptyList())
            is JsonArray -> runCatching {
                json.decodeFromJsonElement<List<GifArchiveItemDto>>(sub)
            }.getOrDefault(emptyList())
            else -> emptyList()
        }

        val blocks = mutableListOf<ArticleBlock>()
        val galleryImages = mutableListOf<String>()

        dto.description?.trim()?.takeIf { it.isNotEmpty() }?.let { desc ->
            blocks += ArticleBlock.Paragraph(text = desc)
        }

        for (item in archives) {
            val itemTitle = item.title.trim()
            val metaPrefix = listOfNotNull(
                item.time?.trim()?.takeIf { it.isNotEmpty() },
                item.score?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            val headingText = when {
                metaPrefix.isNotEmpty() && itemTitle.isNotEmpty() && !itemTitle.contains(metaPrefix) ->
                    "$metaPrefix  $itemTitle"
                itemTitle.isNotEmpty() -> itemTitle
                else -> metaPrefix
            }
            if (headingText.isNotEmpty()) {
                blocks += ArticleBlock.Heading(text = headingText, level = 3)
            }

            val rawImageUrl = item.litpic?.trim()?.takeIf { it.isNotEmpty() }
                ?: item.thumb?.trim()?.takeIf { it.isNotEmpty() }
                ?: item.url?.trim()?.takeIf { it.isNotEmpty() }
            val cleanImageUrl = htmlCleaner.sanitizeImageUrl(rawImageUrl, stripWatermark = true)
            if (cleanImageUrl != null) {
                val galleryIndex = galleryImages.size
                galleryImages += cleanImageUrl
                blocks += ArticleBlock.Image(
                    url = cleanImageUrl,
                    isGif = true,
                    caption = itemTitle.ifEmpty { null },
                    galleryIndex = galleryIndex,
                )
            }
        }

        if (blocks.isEmpty()) {
            val cover = htmlCleaner.sanitizeImageUrl(dto.thumb, stripWatermark = true)
            if (cover != null) {
                galleryImages += cover
                blocks += ArticleBlock.Image(
                    url = cover,
                    isGif = true,
                    caption = title,
                    galleryIndex = 0,
                )
            }
        }

        val author = dto.authorName?.trim()?.takeIf { it.isNotEmpty() }
            ?: dto.author?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: "比赛动态"
        val displayTime = when {
            dto.top && !dto.createdAt.isNullOrBlank() -> dto.createdAt.trim()
            !dto.time.isNullOrBlank() -> dto.time.trim()
            !dto.publishedAt.isNullOrBlank() -> dto.publishedAt.trim()
            !dto.createdAt.isNullOrBlank() -> dto.createdAt.trim()
            else -> ""
        }
        val epochSec = dto.showTime.asLongOrNull()?.takeIf { it > 0L }
            ?: DateTimeUtils.parseShanghaiDateTimeSec(displayTime)

        return ArticleDetail(
            id = id,
            title = title,
            author = author,
            displayTime = displayTime,
            publishedAtEpochSec = epochSec,
            thumbUrl = dto.thumb?.trim()?.takeIf { it.isNotEmpty() },
            shareUrl = dto.share?.trim()?.takeIf { it.isNotEmpty() }
                ?: DataSourceConfig.articleShareUrl(id),
            isVideo = false,
            blocks = blocks,
            galleryImages = galleryImages,
            relatedEntities = emptyList(),
            isBlockedPaidContent = false,
        )
    }

    fun mapCommentPage(
        dto: CommentsResponseDto,
        json: Json = NetworkFactory.createJson(),
    ): CommentPage {
        val dataElement = dto.data
        val data = if (dataElement is JsonObject) {
            runCatching { json.decodeFromJsonElement<CommentsDataDto>(dataElement) }.getOrNull()
        } else {
            null
        } ?: return CommentPage(emptyList(), null)

        val userMap = data.userList.associateBy { it.id.asStringOrEmpty().trim() }
        val comments = data.commentList.mapNotNull { mapComment(it, userMap) }
        return CommentPage(
            comments = comments,
            nextPageUrl = data.next?.trim()?.takeIf { it.isNotEmpty() },
            totalCount = data.commentTotal.asIntOrNull(),
        )
    }

    fun mapCommentRepliesPage(
        dto: CommentRepliesResponseDto,
        json: Json = NetworkFactory.createJson(),
    ): CommentRepliesPage {
        val dataElement = dto.data
        val data = if (dataElement is JsonObject) {
            runCatching { json.decodeFromJsonElement<CommentRepliesDataDto>(dataElement) }.getOrNull()
        } else {
            null
        } ?: throw IllegalStateException("暂无评论回复")

        val userMap = data.userList.associateBy { it.id.asStringOrEmpty().trim() }
        val parentDto = data.commentInfo ?: throw IllegalStateException("暂无评论回复")
        val parent = mapComment(parentDto, userMap)
            ?: throw IllegalStateException("暂无评论回复")
        val replies = data.replyList.mapNotNull { mapComment(it, userMap) }
        return CommentRepliesPage(
            parentComment = parent,
            totalReplies = data.commentTotal,
            replies = replies,
            nextPageUrl = data.next?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun extractEntityTags(
        infosElement: kotlinx.serialization.json.JsonElement?,
        json: Json,
    ): List<EntityTag> {
        if (infosElement !is JsonObject) return emptyList()
        val infos = runCatching {
            json.decodeFromJsonElement<ArticleInfosDto>(infosElement)
        }.getOrNull() ?: return emptyList()

        return infos.channels.mapNotNull { channel ->
            val name = channel.tag.trim()
            if (name.isEmpty()) return@mapNotNull null
            val parsed = IdNormalizer.extractEntityFromHref(channel.href)
            val entityType = parsed?.first ?: "UNKNOWN"
            val entityId = parsed?.second ?: IdNormalizer.toPrefixedEntityId(channel.id.asStringOrEmpty())
            if (entityId.isEmpty()) return@mapNotNull null
            EntityTag(
                id = entityId,
                entityType = entityType,
                name = name,
                logoUrl = channel.thumb?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
    }

    private fun mapComment(
        dto: CommentDto,
        userMap: Map<String, CommentUserDto>,
    ): Comment? {
        val id = dto.id.asStringOrEmpty().trim()
        if (id.isEmpty()) return null

        val userId = dto.userId.asStringOrEmpty().trim()
        val user = userMap[userId]
        // Drop injected ad assistant comments if present
        if (user?.role.equals("ad_dplus", ignoreCase = true)) return null

        val username = user?.username?.trim()?.takeIf { it.isNotEmpty() } ?: "匿名球迷"
        val avatar = user?.avatar?.trim()?.takeIf { it.isNotEmpty() }
        val teamIcon = user?.teamIcon?.trim()?.takeIf { it.isNotEmpty() }
        val region = dto.iptext?.trim()?.takeIf { it.isNotEmpty() }

        val upCount = dto.upCount.asIntOrNull() ?: dto.up.asIntOrZero()
        val replyCount = dto.replyTotal.asIntOrZero()
        val createdAtDisplay = dto.createdAt?.trim().orEmpty()
        val epochSec = dto.showTime.asLongOrNull()?.takeIf { it > 0L }
            ?: DateTimeUtils.parseShanghaiDateTimeSec(createdAtDisplay)

        val (quotedAuthor, quotedContent) = extractQuote(dto.quote, userMap)
        val attachmentUrls = dto.attachments.orEmpty().mapNotNull { attachment ->
            val raw = attachment.url?.trim()?.takeIf { it.isNotEmpty() }
                ?: attachment.thumb?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val watermarkIdx = raw.indexOf("?watermark/")
            if (watermarkIdx >= 0) raw.substring(0, watermarkIdx) else raw
        }

        return Comment(
            id = id,
            articleId = dto.articleId.asStringOrEmpty().trim(),
            userId = userId,
            username = username,
            userAvatarUrl = avatar,
            userTeamIconUrl = teamIcon,
            region = region,
            content = dto.content.trim(),
            upCount = upCount,
            replyCount = replyCount,
            createdAtDisplay = createdAtDisplay,
            createdAtEpochSec = epochSec,
            isGodComment = dto.godComment != 0 || dto.recommend,
            quotedAuthor = quotedAuthor,
            quotedContent = quotedContent,
            attachmentImageUrls = attachmentUrls,
        )
    }

    private fun extractQuote(
        quoteElement: kotlinx.serialization.json.JsonElement?,
        userMap: Map<String, CommentUserDto>,
    ): Pair<String?, String?> {
        if (quoteElement !is JsonObject) return null to null
        val content = quoteElement.stringField("content")
            ?.let { CommentBodyParser.toReadableText(it) }
            ?.takeIf { it.isNotEmpty() }
        val directAuthor = quoteElement.stringField("username")
            ?: quoteElement.stringField("author")
            ?: quoteElement.stringField("user_name")
        val author = directAuthor ?: quoteElement.stringField("user_id")?.let { userMap[it]?.username }
        return author to content
    }
}

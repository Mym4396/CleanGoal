package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ArticleDetailResponseDto(
    val code: Int = 0,
    val message: String? = null,
    // Polymorphic: JsonObject (ArticleDetailDataDto) OR empty JsonArray [] on GIF-timeline cards.
    val data: JsonElement? = null,
)

@Serializable
data class ArticleDetailDataDto(
    @SerialName("article_id") val articleId: JsonPrimitive? = null,
    val title: String = "",
    val time: String? = null,
    @SerialName("show_time") val showTime: JsonPrimitive? = null,
    val writer: String? = null,
    val body: String = "",
    val thumb: String? = null,
    @SerialName("is_video") val isVideo: Boolean = false,
    @SerialName("new_video_detail") val newVideoDetail: JsonElement? = null,
    @SerialName("is_pay_show") val isPayShow: Int = 0,
    val infos: JsonElement? = null,
    // Explicitly ignored: dqd_ads, redirect_url are never exposed to domain.
)

@Serializable
data class ArticleInfosDto(
    val channels: List<EntityChannelTagDto> = emptyList(),
)

@Serializable
data class EntityChannelTagDto(
    val id: JsonPrimitive? = null,
    val href: String? = null,
    val tag: String = "",
    val thumb: String? = null,
)

@Serializable
data class CommentsResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    // Polymorphic: JsonObject (CommentsDataDto) OR empty JsonArray [].
    val data: JsonElement? = null,
)

@Serializable
data class CommentsDataDto(
    val prev: String? = null,
    val next: String? = null,
    @SerialName("comment_list") val commentList: List<CommentDto> = emptyList(),
    @SerialName("user_list") val userList: List<CommentUserDto> = emptyList(),
    @SerialName("comment_total") val commentTotal: JsonPrimitive? = null,
)

@Serializable
data class CommentRepliesResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    // Polymorphic: JsonObject (CommentRepliesDataDto) OR empty JsonArray [].
    val data: JsonElement? = null,
)

@Serializable
data class CommentRepliesDataDto(
    val prev: String? = null,
    val next: String? = null,
    @SerialName("comment_info") val commentInfo: CommentDto? = null,
    @SerialName("comment_total") val commentTotal: Int = 0,
    @SerialName("reply_list") val replyList: List<CommentDto> = emptyList(),
    @SerialName("user_list") val userList: List<CommentUserDto> = emptyList(),
)

@Serializable
data class CommentDto(
    val id: JsonPrimitive? = null,
    @SerialName("user_id") val userId: JsonPrimitive? = null,
    @SerialName("article_id") val articleId: JsonPrimitive? = null,
    val content: String = "",
    val up: JsonPrimitive? = null,
    @SerialName("up_count") val upCount: JsonPrimitive? = null,
    @SerialName("reply_total") val replyTotal: JsonPrimitive? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("show_time") val showTime: JsonPrimitive? = null,
    val iptext: String? = null,
    val recommend: Boolean = false,
    @SerialName("god_comment") val godComment: Int = 0,
    val quote: JsonElement? = null,
    val attachments: List<CommentAttachmentDto>? = null,
)

@Serializable
data class CommentAttachmentDto(
    val url: String? = null,
    val thumb: String? = null,
)

@Serializable
data class CommentUserDto(
    val id: JsonPrimitive? = null,
    val username: String = "",
    val avatar: String? = null,
    @SerialName("team_icon") val teamIcon: String? = null,
    val role: String? = null,
)

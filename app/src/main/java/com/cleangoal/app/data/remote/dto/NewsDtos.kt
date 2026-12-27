package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class IndexMenuResponseDto(
    @SerialName("errCode") val errCode: Int = 0,
    val message: String? = null,
    val data: IndexMenuDataDto? = null,
)

@Serializable
data class IndexMenuDataDto(
    @SerialName("default_index") val defaultIndex: Int = 1,
    val list: List<IndexMenuTabDto> = emptyList(),
)

@Serializable
data class IndexMenuTabDto(
    val id: JsonPrimitive? = null,
    val label: String = "",
    val type: String? = null,
    val api: String? = null,
    val recommend: Boolean = false,
    val editable: Boolean = true,
    val sort: JsonPrimitive? = null,
)

@Serializable
data class NewsFeedResponseDto(
    val id: JsonPrimitive? = null,
    val label: String? = null,
    val page: Int = 1,
    val prev: String? = null,
    val next: String? = null,
    val fresh: String? = null,
    val hotwords: String? = null,
    val recommend: List<NewsArticleDto>? = null,
    val articles: List<NewsArticleDto>? = null,
    val contents: List<HotDayGroupDto>? = null,
    // Always ignored during mapping; tracked only to increment local sessionPurifiedCount.
    @SerialName("feed_components") val feedComponents: JsonElement? = null,
)

@Serializable
data class HotDayGroupDto(
    val day: String? = null,
    val articles: List<NewsArticleDto> = emptyList(),
)

@Serializable
data class ChannelFeedsResponseDto(
    val code: Int = 0,
    val message: String? = null,
    val data: ChannelFeedsDataDto? = null,
)

@Serializable
data class ChannelFeedsDataDto(
    val next: String? = null,
    val page: Int = 1,
    val size: Int = 20,
    val articles: List<NewsArticleDto> = emptyList(),
)

@Serializable
data class NewsAuthorDto(
    val name: String? = null,
)

@Serializable
data class GifSubItemsDto(
    val archives: List<GifArchiveItemDto> = emptyList(),
)

@Serializable
data class GifArchiveItemDto(
    val id: JsonPrimitive? = null,
    val title: String = "",
    val time: String? = null,
    val score: String? = null,
    val thumb: String? = null,
    val litpic: String? = null,
    val url: String? = null,
)

@Serializable
data class NewsArticleDto(
    val id: JsonPrimitive? = null,
    val title: String = "",
    val description: String? = null,
    @SerialName("comments_total") val commentsTotal: JsonPrimitive? = null,
    @SerialName("show_comments") val showComments: Boolean = true,
    val thumb: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("sort_timestamp") val sortTimestamp: JsonPrimitive? = null,
    @SerialName("show_time") val showTime: JsonPrimitive? = null,
    val time: String? = null,
    val top: Boolean = false,
    @SerialName("is_video") val isVideo: Boolean = false,
    @SerialName("has_video") val hasVideo: JsonElement? = null,
    @SerialName("new_video_detail") val newVideoDetail: JsonElement? = null,
    val channel: String? = null,
    val category: String? = null,
    @SerialName("author_name") val authorName: String? = null,
    val author: NewsAuthorDto? = null,
    val share: String? = null,
    val url: String? = null,
    val scheme: String? = null,
    val schema: String? = null,
    val label: String? = null,
    val showcontent: String? = null,
    @SerialName("is_business_ad") val isBusinessAd: Int = 0,
    @SerialName("is_brand") val isBrand: Int = 0,
    @SerialName("is_pay_show") val isPayShow: Int = 0,
    @SerialName("is_redirect_h5") val isRedirectH5: Boolean = false,
    @SerialName("tab_ids") val tabIds: List<Int> = emptyList(),
    @SerialName("collection_type") val collectionType: JsonElement? = null,
    @SerialName("sub_items") val subItems: JsonElement? = null,
)

@Serializable
data class RelativeArticlesResponseDto(
    val code: Int = 0,
    val message: String? = null,
    val relative: List<NewsArticleDto> = emptyList(),
)

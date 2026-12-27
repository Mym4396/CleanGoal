package com.cleangoal.app.domain.model

import com.cleangoal.app.core.network.DataSourceConfig

data class NewsTab(
    val id: String,
    val label: String,
    val apiUrl: String,
    val isHotGrouped: Boolean = false,
    val isDefaultEnabled: Boolean = true,
)

data class NewsArticle(
    val id: String,
    val title: String,
    val description: String = "",
    val thumbUrl: String? = null,
    val publishedAtEpochSec: Long = 0L,
    val displayTime: String = "",
    val commentsCount: Int = 0,
    val isTop: Boolean = false,
    val isVideo: Boolean = false,
    val label: String? = null,
    val authorName: String? = null,
    val category: String? = null,
    val shareUrl: String = DataSourceConfig.articleShareUrl(id),
    val showComments: Boolean = true,
)

data class NewsFeedPage(
    val tabId: String,
    val featuredBanners: List<NewsArticle> = emptyList(),
    val articles: List<NewsArticle>,
    val nextPageUrl: String? = null,
    val filteredOutCount: Int = 0,
)

data class EntityTag(
    val id: String,
    val entityType: String,
    val name: String,
    val logoUrl: String? = null,
)

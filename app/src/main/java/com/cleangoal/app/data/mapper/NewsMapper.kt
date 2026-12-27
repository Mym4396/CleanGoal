package com.cleangoal.app.data.mapper

import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.data.remote.dto.ChannelFeedsResponseDto
import com.cleangoal.app.data.remote.dto.IndexMenuResponseDto
import com.cleangoal.app.data.remote.dto.NewsArticleDto
import com.cleangoal.app.data.remote.dto.NewsFeedResponseDto
import com.cleangoal.app.data.remote.dto.asBooleanOrFalse
import com.cleangoal.app.data.remote.dto.asIntOrZero
import com.cleangoal.app.data.remote.dto.asLongOrNull
import com.cleangoal.app.data.remote.dto.asStringOrEmpty
import com.cleangoal.app.domain.filter.ArticleFilterInput
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.filter.DateTimeUtils
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.NewsTab
import kotlinx.serialization.json.JsonArray

object NewsMapper {

    private val DEFAULT_ENABLED_TAB_IDS = setOf("1", "104", "284", "3", "5", "4", "6", "12", "56", "11")

    val HIGHLIGHTS_TAB = NewsTab(
        id = "11",
        label = "集锦",
        apiUrl = DataSourceConfig.feedUrl("app/tabs/android/11.json"),
        isHotGrouped = false,
        isDefaultEnabled = true,
    )

    val DEFAULT_CLEAN_NEWS_TABS: List<NewsTab> = listOf(
        NewsTab("1", "头条", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=1&platform=android&version=830"), false, true),
        NewsTab("104", "热门", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=104&platform=android&version=830"), true, true),
        NewsTab("284", "快讯", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=284&platform=android&version=830"), false, true),
        NewsTab("253", "足球", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=253&platform=android&version=830"), false, false),
        NewsTab("55", "深度", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=55&platform=android&version=830"), false, false),
        NewsTab("3", "英超", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=3&platform=android&version=830"), false, true),
        NewsTab("5", "西甲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=5&platform=android&version=830"), false, true),
        NewsTab("4", "意甲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=4&platform=android&version=830"), false, true),
        NewsTab("6", "德甲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=6&platform=android&version=830"), false, true),
        NewsTab("12", "法甲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=12&platform=android&version=830"), false, true),
        NewsTab("57", "五洲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=57&platform=android&version=830"), false, false),
        NewsTab("56", "中超", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=56&platform=android&version=830"), false, true),
        NewsTab("241", "中甲", DataSourceConfig.feedUrl("v3/archive/app/tabs/getlists?id=241&platform=android&version=830"), false, false),
        HIGHLIGHTS_TAB,
    )

    fun mapCleanTabs(
        dto: IndexMenuResponseDto,
        filterEngine: ContentFilterEngine,
    ): List<NewsTab> {
        val rawList = dto.data?.list.orEmpty()
        val mapped = rawList.mapNotNull { item ->
            val id = item.id.asStringOrEmpty().trim()
            val apiUrl = item.api?.trim().orEmpty()
            if (id.isEmpty() || apiUrl.isEmpty()) return@mapNotNull null
            if (!filterEngine.isAllowedNewsTab(id, item.type, apiUrl, item.label)) {
                return@mapNotNull null
            }
            NewsTab(
                id = id,
                label = item.label.trim(),
                apiUrl = apiUrl,
                isHotGrouped = id == "104" || item.type.equals("hot", ignoreCase = true),
                isDefaultEnabled = id in DEFAULT_ENABLED_TAB_IDS,
            )
        }.distinctBy { it.id }

        if (mapped.isEmpty()) return DEFAULT_CLEAN_NEWS_TABS
        return if (mapped.none { it.id == HIGHLIGHTS_TAB.id }) {
            mapped + HIGHLIGHTS_TAB
        } else {
            mapped
        }
    }

    fun mapFeedPage(
        tabId: String,
        dto: NewsFeedResponseDto,
        filterEngine: ContentFilterEngine,
        strictAntiBettingFilter: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
        footballOnly: Boolean = true,
    ): NewsFeedPage {
        val feedComponentsDropped = (dto.feedComponents as? JsonArray)?.size ?: 0

        val rawBanners = dto.recommend.orEmpty()
        val (cleanBanners, droppedBanners) = filterAndMapArticles(
            items = rawBanners,
            filterEngine = filterEngine,
            strictAntiBettingFilter = strictAntiBettingFilter,
            mutedKeywords = mutedKeywords,
            footballOnly = footballOnly,
        )

        // Tab 104 (热门) uses contents[].articles[] when top-level articles is empty
        val rawArticles = dto.articles?.takeIf { it.isNotEmpty() }
            ?: dto.contents?.flatMap { it.articles }.orEmpty()
        val (cleanArticles, droppedArticles) = filterAndMapArticles(
            items = rawArticles,
            filterEngine = filterEngine,
            strictAntiBettingFilter = strictAntiBettingFilter,
            mutedKeywords = mutedKeywords,
            footballOnly = footballOnly,
        )

        val totalDropped = feedComponentsDropped + droppedBanners + droppedArticles
        filterEngine.recordPurified(totalDropped)

        return NewsFeedPage(
            tabId = tabId,
            featuredBanners = cleanBanners,
            articles = cleanArticles,
            nextPageUrl = dto.next?.trim()?.takeIf { it.isNotEmpty() && !filterEngine.isBlockedUrlOrScheme(it) },
            filteredOutCount = totalDropped,
        )
    }

    fun mapChannelFeedPage(
        entityId: String,
        dto: ChannelFeedsResponseDto,
        filterEngine: ContentFilterEngine,
        strictAntiBettingFilter: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
    ): NewsFeedPage {
        val rawArticles = dto.data?.articles.orEmpty()
        val (cleanArticles, droppedCount) = filterAndMapArticles(
            items = rawArticles,
            filterEngine = filterEngine,
            strictAntiBettingFilter = strictAntiBettingFilter,
            mutedKeywords = mutedKeywords,
            footballOnly = true,
        )
        filterEngine.recordPurified(droppedCount)
        return NewsFeedPage(
            tabId = entityId,
            featuredBanners = emptyList(),
            articles = cleanArticles,
            nextPageUrl = dto.data?.next?.trim()?.takeIf { it.isNotEmpty() && !filterEngine.isBlockedUrlOrScheme(it) },
            filteredOutCount = droppedCount,
        )
    }

    fun filterAndMapArticles(
        items: List<NewsArticleDto>,
        filterEngine: ContentFilterEngine,
        strictAntiBettingFilter: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
        footballOnly: Boolean = true,
    ): Pair<List<NewsArticle>, Int> {
        var dropped = 0
        val seenIds = HashSet<String>(items.size)
        val result = ArrayList<NewsArticle>(items.size)

        for (item in items) {
            val input = toFilterInput(item)
            if (filterEngine.shouldFilterArticle(
                    candidate = input,
                    strictAntiBettingFilter = strictAntiBettingFilter,
                    footballOnly = footballOnly,
                    mutedKeywords = mutedKeywords,
                )
            ) {
                dropped++
                continue
            }
            val mapped = mapArticle(item, filterEngine)
            if (mapped != null && seenIds.add(mapped.id)) {
                result += mapped
            }
        }
        return result to dropped
    }

    fun toFilterInput(dto: NewsArticleDto): ArticleFilterInput = ArticleFilterInput(
        title = dto.title,
        description = dto.description.orEmpty(),
        label = dto.label,
        authorName = dto.authorName?.takeIf { it.isNotBlank() } ?: dto.author?.name,
        scheme = dto.scheme ?: dto.schema,
        url = dto.url,
        category = dto.category,
        isBusinessAd = dto.isBusinessAd,
        isBrand = dto.isBrand,
        isPayShow = dto.isPayShow,
        isRedirectH5 = dto.isRedirectH5,
        tabIds = dto.tabIds,
    )

    fun mapArticle(
        dto: NewsArticleDto,
        filterEngine: ContentFilterEngine,
    ): NewsArticle? {
        val id = dto.id.asStringOrEmpty().trim()
        val title = dto.title.trim()
        if (id.isEmpty() || title.isEmpty()) return null

        val author = dto.authorName?.trim()?.takeIf { it.isNotEmpty() }
            ?: dto.author?.name?.trim()?.takeIf { it.isNotEmpty() }

        val epochSec = dto.showTime.asLongOrNull()?.takeIf { it > 0L }
            ?: dto.sortTimestamp.asLongOrNull()?.takeIf { it > 0L && !dto.top }
            ?: DateTimeUtils.parseShanghaiDateTimeSec(dto.createdAt ?: dto.publishedAt ?: dto.time)
                .takeIf { it > 0L }
            ?: dto.sortTimestamp.asLongOrNull()?.takeIf { it > 0L }
            ?: 0L

        val displayTime = when {
            dto.top && !dto.createdAt.isNullOrBlank() -> dto.createdAt.trim()
            !dto.time.isNullOrBlank() -> dto.time.trim()
            !dto.publishedAt.isNullOrBlank() -> dto.publishedAt.trim()
            !dto.createdAt.isNullOrBlank() -> dto.createdAt.trim()
            else -> ""
        }

        val isVideo = dto.isVideo || dto.hasVideo.asBooleanOrFalse() || dto.newVideoDetail.asBooleanOrFalse()
        val cleanLabel = filterEngine.sanitizeEditorialLabel(dto.label ?: dto.showcontent)
        val shareUrl = dto.share?.trim()?.takeIf { it.isNotEmpty() }
            ?: DataSourceConfig.articleShareUrl(id)

        return NewsArticle(
            id = id,
            title = title,
            description = dto.description?.trim().orEmpty(),
            thumbUrl = dto.thumb?.trim()?.takeIf { it.isNotEmpty() },
            publishedAtEpochSec = epochSec,
            displayTime = displayTime,
            commentsCount = dto.commentsTotal.asIntOrZero(),
            isTop = dto.top,
            isVideo = isVideo,
            label = cleanLabel,
            authorName = author,
            category = dto.category?.trim()?.takeIf { it.isNotEmpty() },
            shareUrl = shareUrl,
            showComments = dto.showComments,
        )
    }
}

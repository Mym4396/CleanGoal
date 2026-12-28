package com.cleangoal.app.data.repository

import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.core.network.DataSourceNotConfiguredException
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.data.mapper.ArticleMapper
import com.cleangoal.app.data.mapper.NewsMapper
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.NewsTab
import com.cleangoal.app.domain.repository.NewsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

class NewsRepositoryImpl(
    private val feedApi: FeedApiService,
    private val contentFilterEngine: ContentFilterEngine,
    private val articleHtmlCleaner: ArticleHtmlCleaner,
    private val json: Json = NetworkFactory.createJson(),
    private val strictAntiBettingProvider: suspend () -> Boolean = { true },
    private val mutedKeywordsProvider: suspend () -> Set<String> = { emptySet() },
) : NewsRepository {

    constructor(
        feedApi: FeedApiService,
        contentFilterEngine: ContentFilterEngine,
        articleHtmlCleaner: ArticleHtmlCleaner,
        coreContainer: CoreContainer,
    ) : this(
        feedApi = feedApi,
        contentFilterEngine = contentFilterEngine,
        articleHtmlCleaner = articleHtmlCleaner,
        json = coreContainer.json,
        strictAntiBettingProvider = {
            suspendRunCatching {
                coreContainer.preferencesRepository.preferences.first().strictAntiBettingFilter
            }.getOrDefault(true)
        },
        mutedKeywordsProvider = {
            suspendRunCatching {
                coreContainer.database.mutedKeywordDao().getAll().map { it.keyword }.toSet()
            }.getOrDefault(emptySet())
        },
    )

    private val recentArticleCache = ConcurrentHashMap<String, NewsArticle>()
    private val gifCollectionDetailCache = ConcurrentHashMap<String, ArticleDetail>()

    override suspend fun getCleanNewsTabs(): Result<List<NewsTab>> = withContext(Dispatchers.IO) {
        val remoteResult = suspendRunCatching {
            val response = feedApi.getIndexMenu()
            NewsMapper.mapCleanTabs(response, contentFilterEngine)
        }
        if (remoteResult.exceptionOrNull() is DataSourceNotConfiguredException) {
            return@withContext remoteResult
        }
        remoteResult.recover { NewsMapper.DEFAULT_CLEAN_NEWS_TABS }
    }

    override suspend fun getNewsFeed(tab: NewsTab, pageUrl: String?): Result<NewsFeedPage> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val targetUrl = pageUrl?.trim()?.takeIf { it.isNotEmpty() } ?: tab.apiUrl
                require(!contentFilterEngine.isBlockedUrlOrScheme(targetUrl)) {
                    "Blocked feed URL rejected by ContentFilterEngine"
                }
                val dto = feedApi.getNewsFeedByUrl(targetUrl)
                val strict = strictAntiBettingProvider()
                val muted = mutedKeywordsProvider()
                cacheGifCollections(
                    items = dto.recommend.orEmpty() +
                        (dto.articles?.takeIf { it.isNotEmpty() }
                            ?: dto.contents?.flatMap { it.articles }.orEmpty()),
                    strictAntiBettingFilter = strict,
                    mutedKeywords = muted,
                )
                val page = NewsMapper.mapFeedPage(
                    tabId = tab.id,
                    dto = dto,
                    filterEngine = contentFilterEngine,
                    strictAntiBettingFilter = strict,
                    mutedKeywords = muted,
                    footballOnly = true,
                )
                cacheArticles(page.featuredBanners)
                cacheArticles(page.articles)
                page
            }
        }

    override suspend fun getArticleDetail(articleId: String): Result<ArticleDetail> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val cleanId = articleId.trim()
                val dto = feedApi.getArticleDetail(cleanId)
                ArticleMapper.mapArticleDetail(
                    fallbackArticleId = cleanId,
                    dto = dto,
                    htmlCleaner = articleHtmlCleaner,
                    json = json,
                    cachedGifFallback = gifCollectionDetailCache[cleanId],
                )
            }
        }

    override suspend fun getRelatedArticles(articleId: String): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val dto = feedApi.getRelatedArticles(articleId.trim())
                val strict = strictAntiBettingProvider()
                val muted = mutedKeywordsProvider()
                val (clean, dropped) = NewsMapper.filterAndMapArticles(
                    items = dto.relative,
                    filterEngine = contentFilterEngine,
                    strictAntiBettingFilter = strict,
                    mutedKeywords = muted,
                    footballOnly = true,
                )
                contentFilterEngine.recordPurified(dropped)
                cacheArticles(clean)
                clean
            }
        }

    override suspend fun getArticleComments(
        articleId: String,
        hot: Boolean,
        nextPageUrl: String?,
    ): Result<CommentPage> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val dto = when {
                !nextPageUrl.isNullOrBlank() -> feedApi.getCommentsByUrl(com.cleangoal.app.data.remote.CommentRequestUrls.withWebPlatform(nextPageUrl.trim()))
                hot -> feedApi.getArticleComments(articleId.trim(), size = 20, sort = "hot", platform = "web")
                else -> feedApi.getArticleComments(articleId.trim(), size = 20, sort = "down", platform = "web")
            }
            ArticleMapper.mapCommentPage(dto, json)
        }
    }

    override suspend fun getCommentReplies(
        commentId: String,
        nextPageUrl: String?,
        sort: String,
    ): Result<CommentRepliesPage> = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val dto = if (!nextPageUrl.isNullOrBlank()) {
                feedApi.getCommentRepliesByUrl(com.cleangoal.app.data.remote.CommentRequestUrls.withWebPlatform(nextPageUrl.trim()))
            } else {
                feedApi.getCommentReplies(commentId.trim(), sort = sort, platform = "web")
            }
            ArticleMapper.mapCommentRepliesPage(dto, json)
        }
    }

    override fun getCachedRecentArticles(): List<NewsArticle> =
        recentArticleCache.values.sortedByDescending { it.publishedAtEpochSec }

    private fun cacheGifCollections(
        items: List<com.cleangoal.app.data.remote.dto.NewsArticleDto>,
        strictAntiBettingFilter: Boolean,
        mutedKeywords: Set<String>,
    ) {
        for (item in items) {
            if (contentFilterEngine.shouldFilterArticle(
                    candidate = NewsMapper.toFilterInput(item),
                    strictAntiBettingFilter = strictAntiBettingFilter,
                    footballOnly = true,
                    mutedKeywords = mutedKeywords,
                )
            ) {
                continue
            }
            val gifDetail = ArticleMapper.mapGifCollectionArticleDetail(
                dto = item,
                htmlCleaner = articleHtmlCleaner,
                json = json,
            ) ?: continue
            gifCollectionDetailCache[gifDetail.id] = gifDetail
        }
        if (gifCollectionDetailCache.size > MAX_GIF_CACHE_ENTRIES) {
            val toEvict = gifCollectionDetailCache.values
                .sortedBy { it.publishedAtEpochSec }
                .take(gifCollectionDetailCache.size - MAX_GIF_CACHE_ENTRIES)
            toEvict.forEach { gifCollectionDetailCache.remove(it.id) }
        }
    }

    private fun cacheArticles(articles: List<NewsArticle>) {
        articles.forEach { article ->
            recentArticleCache[article.id] = article
        }
        if (recentArticleCache.size > MAX_CACHED_ARTICLES) {
            val toEvict = recentArticleCache.values
                .sortedBy { it.publishedAtEpochSec }
                .take(recentArticleCache.size - MAX_CACHED_ARTICLES)
            toEvict.forEach { recentArticleCache.remove(it.id) }
        }
    }

    private companion object {
        const val MAX_CACHED_ARTICLES = 300
        const val MAX_GIF_CACHE_ENTRIES = 60
    }
}

package com.cleangoal.app.domain.repository

import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.NewsFeedPage
import com.cleangoal.app.domain.model.NewsTab

interface NewsRepository {
    suspend fun getCleanNewsTabs(): Result<List<NewsTab>>
    suspend fun getNewsFeed(tab: NewsTab, pageUrl: String? = null): Result<NewsFeedPage>
    suspend fun getArticleDetail(articleId: String): Result<ArticleDetail>
    suspend fun getRelatedArticles(articleId: String): Result<List<NewsArticle>>
    suspend fun getArticleComments(
        articleId: String,
        hot: Boolean,
        nextPageUrl: String? = null,
    ): Result<CommentPage>
    suspend fun getCommentReplies(
        commentId: String,
        nextPageUrl: String? = null,
        sort: String = "up",
    ): Result<CommentRepliesPage>
    fun getCachedRecentArticles(): List<NewsArticle>
}

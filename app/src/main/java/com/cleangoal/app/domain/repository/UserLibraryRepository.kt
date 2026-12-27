package com.cleangoal.app.domain.repository

import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.NewsArticle
import kotlinx.coroutines.flow.Flow

interface UserLibraryRepository {
    fun observeBookmarks(): Flow<List<BookmarkEntity>>
    fun observeIsBookmarked(articleId: String): Flow<Boolean>
    suspend fun toggleBookmark(article: ArticleDetail): Boolean
    suspend fun toggleBookmark(article: NewsArticle): Boolean
    suspend fun removeBookmark(articleId: String)

    fun observeReadHistory(limit: Int = 200): Flow<List<ReadHistoryEntity>>
    suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    )
    suspend fun clearReadHistory()

    fun observeFavorites(): Flow<List<FavoriteEntity>>
    fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>>
    fun observeIsFavorite(type: String, entityId: String): Flow<Boolean>
    suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean

    suspend fun updateFavoriteLogo(
        type: String,
        entityId: String,
        logoUrl: String,
    ) {
    }

    fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>>
    suspend fun addMutedKeyword(keyword: String)
    suspend fun removeMutedKeyword(keyword: String)

    suspend fun computeCacheSizeBytes(): Long
    suspend fun clearCaches()
}

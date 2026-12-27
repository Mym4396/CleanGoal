package com.cleangoal.app.data.repository

import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class UserLibraryRepositoryImpl(
    private val coreContainer: CoreContainer,
) : UserLibraryRepository {

    private val bookmarkDao get() = coreContainer.database.bookmarkDao()
    private val readHistoryDao get() = coreContainer.database.readHistoryDao()
    private val favoriteDao get() = coreContainer.database.favoriteDao()
    private val mutedKeywordDao get() = coreContainer.database.mutedKeywordDao()

    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()

    override fun observeIsBookmarked(articleId: String): Flow<Boolean> =
        bookmarkDao.observeIsBookmarked(articleId)

    override suspend fun toggleBookmark(article: ArticleDetail): Boolean =
        withContext(Dispatchers.IO) {
            if (bookmarkDao.isBookmarked(article.id)) {
                bookmarkDao.deleteById(article.id)
                false
            } else {
                bookmarkDao.upsert(
                    BookmarkEntity(
                        articleId = article.id,
                        title = article.title,
                        coverUrl = article.thumbUrl,
                        source = article.author,
                        publishedAt = article.displayTime,
                        webUrl = article.shareUrl,
                        savedAt = System.currentTimeMillis(),
                    ),
                )
                true
            }
        }

    override suspend fun toggleBookmark(article: NewsArticle): Boolean =
        withContext(Dispatchers.IO) {
            if (bookmarkDao.isBookmarked(article.id)) {
                bookmarkDao.deleteById(article.id)
                false
            } else {
                bookmarkDao.upsert(
                    BookmarkEntity(
                        articleId = article.id,
                        title = article.title,
                        coverUrl = article.thumbUrl,
                        source = article.authorName.orEmpty(),
                        publishedAt = article.displayTime,
                        webUrl = article.shareUrl,
                        savedAt = System.currentTimeMillis(),
                    ),
                )
                true
            }
        }

    override suspend fun removeBookmark(articleId: String) {
        withContext(Dispatchers.IO) {
            bookmarkDao.deleteById(articleId)
        }
    }

    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> =
        readHistoryDao.observeRecent(limit)

    override suspend fun recordReadHistory(
        articleId: String,
        title: String,
        coverUrl: String?,
        source: String,
    ) {
        withContext(Dispatchers.IO) {
            readHistoryDao.upsert(
                ReadHistoryEntity(
                    articleId = articleId,
                    title = title,
                    coverUrl = coverUrl,
                    source = source,
                    readAt = System.currentTimeMillis(),
                ),
            )
            readHistoryDao.trimToLimit(300)
        }
    }

    override suspend fun clearReadHistory() {
        withContext(Dispatchers.IO) {
            readHistoryDao.clearAll()
        }
    }

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favoriteDao.observeAll()

    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> =
        favoriteDao.observeByType(type.uppercase())

    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(FavoriteEntity.buildKey(type, entityId))

    override suspend fun toggleFavorite(
        type: String,
        entityId: String,
        name: String,
        logoUrl: String?,
    ): Boolean = withContext(Dispatchers.IO) {
        val normalizedType = type.uppercase()
        val key = FavoriteEntity.buildKey(normalizedType, entityId)
        if (favoriteDao.isFavorite(key)) {
            favoriteDao.deleteByKey(key)
            false
        } else {
            favoriteDao.upsert(
                FavoriteEntity(
                    entityKey = key,
                    entityType = normalizedType,
                    entityId = entityId,
                    name = name,
                    logoUrl = logoUrl,
                    addedAt = System.currentTimeMillis(),
                ),
            )
            true
        }
    }

    override suspend fun updateFavoriteLogo(
        type: String,
        entityId: String,
        logoUrl: String,
    ) {
        val cleanedLogo = logoUrl.trim()
        if (cleanedLogo.isEmpty()) return
        withContext(Dispatchers.IO) {
            favoriteDao.updateLogoUrl(FavoriteEntity.buildKey(type, entityId), cleanedLogo)
        }
    }

    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = mutedKeywordDao.observeAll()

    override suspend fun addMutedKeyword(keyword: String) {
        val cleaned = keyword.trim()
        if (cleaned.isEmpty()) return
        withContext(Dispatchers.IO) {
            mutedKeywordDao.upsert(
                MutedKeywordEntity(
                    keyword = cleaned,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override suspend fun removeMutedKeyword(keyword: String) {
        val cleaned = keyword.trim()
        if (cleaned.isEmpty()) return
        withContext(Dispatchers.IO) {
            mutedKeywordDao.delete(cleaned)
        }
    }

    override suspend fun computeCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val cacheRoot = coreContainer.appContext.cacheDir
        directorySize(File(cacheRoot, "http_cache")) + directorySize(File(cacheRoot, "image_cache"))
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    override suspend fun clearCaches() {
        withContext(Dispatchers.IO) {
            runCatching { coreContainer.okHttpClient.cache?.evictAll() }
            runCatching { coreContainer.imageLoader.memoryCache?.clear() }
            runCatching { coreContainer.imageLoader.diskCache?.clear() }
            val cacheRoot = coreContainer.appContext.cacheDir
            clearDirectoryContents(File(cacheRoot, "http_cache"))
            clearDirectoryContents(File(cacheRoot, "image_cache"))
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

    private fun clearDirectoryContents(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }
}

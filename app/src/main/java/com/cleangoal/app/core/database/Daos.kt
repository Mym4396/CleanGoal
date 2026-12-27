package com.cleangoal.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE articleId = :articleId)")
    fun observeIsBookmarked(articleId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE articleId = :articleId)")
    suspend fun isBookmarked(articleId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE articleId = :articleId")
    suspend fun deleteById(articleId: String)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()
}

@Dao
interface ReadHistoryDao {
    @Query("SELECT * FROM read_history ORDER BY readAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<ReadHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReadHistoryEntity)

    @Query("DELETE FROM read_history WHERE articleId = :articleId")
    suspend fun deleteById(articleId: String)

    @Query("DELETE FROM read_history")
    suspend fun clearAll()

    @Query(
        "DELETE FROM read_history WHERE articleId NOT IN " +
            "(SELECT articleId FROM read_history ORDER BY readAt DESC LIMIT :keepCount)",
    )
    suspend fun trimToLimit(keepCount: Int = 300)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE entityType = :entityType ORDER BY addedAt DESC")
    fun observeByType(entityType: String): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE entityKey = :entityKey)")
    fun observeIsFavorite(entityKey: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE entityKey = :entityKey)")
    suspend fun isFavorite(entityKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("UPDATE favorites SET logoUrl = :logoUrl WHERE entityKey = :entityKey")
    suspend fun updateLogoUrl(entityKey: String, logoUrl: String)

    @Query("DELETE FROM favorites WHERE entityKey = :entityKey")
    suspend fun deleteByKey(entityKey: String)

    @Query("DELETE FROM favorites")
    suspend fun clearAll()
}

@Dao
interface MutedKeywordDao {
    @Query("SELECT * FROM muted_keywords ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MutedKeywordEntity>>

    @Query("SELECT * FROM muted_keywords ORDER BY createdAt DESC")
    suspend fun getAll(): List<MutedKeywordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MutedKeywordEntity)

    @Query("DELETE FROM muted_keywords WHERE keyword = :keyword")
    suspend fun delete(keyword: String)

    @Query("DELETE FROM muted_keywords")
    suspend fun clearAll()
}

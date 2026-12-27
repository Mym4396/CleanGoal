package com.cleangoal.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val articleId: String,
    val title: String,
    val coverUrl: String? = null,
    val source: String = "",
    val publishedAt: String = "",
    val webUrl: String = "",
    val savedAt: Long,
)

@Entity(tableName = "read_history")
data class ReadHistoryEntity(
    @PrimaryKey val articleId: String,
    val title: String,
    val coverUrl: String? = null,
    val source: String = "",
    val readAt: Long,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val entityKey: String,
    val entityType: String,
    val entityId: String,
    val name: String,
    val logoUrl: String? = null,
    val extraJson: String = "{}",
    val addedAt: Long,
) {
    companion object {
        const val TYPE_TEAM = "TEAM"
        const val TYPE_COMPETITION = "COMPETITION"
        const val TYPE_PLAYER = "PLAYER"

        fun buildKey(entityType: String, entityId: String): String =
            "${entityType.uppercase()}:$entityId"
    }
}

@Entity(tableName = "muted_keywords")
data class MutedKeywordEntity(
    @PrimaryKey val keyword: String,
    val createdAt: Long,
)

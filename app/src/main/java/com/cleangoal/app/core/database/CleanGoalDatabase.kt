package com.cleangoal.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        ReadHistoryEntity::class,
        FavoriteEntity::class,
        MutedKeywordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CleanGoalDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun readHistoryDao(): ReadHistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun mutedKeywordDao(): MutedKeywordDao

    companion object {
        private const val DATABASE_NAME = "cleangoal.db"

        fun create(context: Context): CleanGoalDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CleanGoalDatabase::class.java,
                DATABASE_NAME,
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MutedUserEntity::class,
        MutedTagEntity::class,
        ViewingHistoryEntity::class,
        LocalBookmarkEntity::class,
        SearchHistoryEntity::class,
        MutedIllustEntity::class,
        UserFrequencyWeightEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun muteDao(): MuteDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `muted_illusts` (
                        `illustId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `authorId` INTEGER NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `mutedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`illustId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_frequency_weights` (
                        `userId` INTEGER NOT NULL,
                        `userName` TEXT NOT NULL,
                        `userAccount` TEXT NOT NULL,
                        `avatarUrl` TEXT NOT NULL,
                        `weightPercent` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "esora_database.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

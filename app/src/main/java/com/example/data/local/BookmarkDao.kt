package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM local_bookmarks ORDER BY bookmarkedAt DESC")
    fun getAllBookmarks(): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT * FROM local_bookmarks WHERE collectionTag = :tag ORDER BY bookmarkedAt DESC")
    fun getBookmarksByTag(tag: String): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT DISTINCT collectionTag FROM local_bookmarks")
    fun getCollectionTags(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM local_bookmarks WHERE illustId = :illustId)")
    fun isBookmarked(illustId: Long): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: LocalBookmarkEntity)

    @Query("DELETE FROM local_bookmarks WHERE illustId = :illustId")
    suspend fun removeBookmark(illustId: Long)

    @Query("DELETE FROM local_bookmarks")
    suspend fun clearAllBookmarks()

    @Query("SELECT COUNT(*) FROM local_bookmarks")
    fun getBookmarksCount(): Flow<Int>
}

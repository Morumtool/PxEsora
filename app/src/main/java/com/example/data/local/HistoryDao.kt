package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM viewing_history ORDER BY viewedAt DESC LIMIT 200")
    fun getViewingHistory(): Flow<List<ViewingHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateHistory(item: ViewingHistoryEntity)

    @Query("DELETE FROM viewing_history WHERE illustId = :illustId")
    suspend fun deleteHistoryItem(illustId: Long)

    @Query("DELETE FROM viewing_history")
    suspend fun clearAllHistory()

    @Query("SELECT COUNT(*) FROM viewing_history")
    fun getHistoryCount(): Flow<Int>
}

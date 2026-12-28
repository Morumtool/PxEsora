package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MuteDao {
    // --- Muted Users ---
    @Query("SELECT * FROM muted_users ORDER BY mutedAt DESC")
    fun getAllMutedUsers(): Flow<List<MutedUserEntity>>

    @Query("SELECT userId FROM muted_users")
    suspend fun getMutedUserIds(): List<Long>

    @Query("SELECT userId FROM muted_users")
    fun observeMutedUserIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMutedUser(user: MutedUserEntity)

    @Query("DELETE FROM muted_users WHERE userId = :userId")
    suspend fun deleteMutedUser(userId: Long)

    @Query("SELECT COUNT(*) FROM muted_users")
    fun getMutedUsersCount(): Flow<Int>

    // --- Muted Tags ---
    @Query("SELECT * FROM muted_tags ORDER BY mutedAt DESC")
    fun getAllMutedTags(): Flow<List<MutedTagEntity>>

    @Query("SELECT tagName FROM muted_tags")
    suspend fun getMutedTagNames(): List<String>

    @Query("SELECT tagName FROM muted_tags")
    fun observeMutedTagNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMutedTag(tag: MutedTagEntity)

    @Query("DELETE FROM muted_tags WHERE tagName = :tagName")
    suspend fun deleteMutedTag(tagName: String)

    @Query("SELECT COUNT(*) FROM muted_tags")
    fun getMutedTagsCount(): Flow<Int>

    @Query("DELETE FROM muted_users")
    suspend fun clearAllMutedUsers()

    @Query("DELETE FROM muted_tags")
    suspend fun clearAllMutedTags()

    // --- Muted Illusts ---
    @Query("SELECT * FROM muted_illusts ORDER BY mutedAt DESC")
    fun getAllMutedIllusts(): Flow<List<MutedIllustEntity>>

    @Query("SELECT illustId FROM muted_illusts")
    suspend fun getMutedIllustIds(): List<Long>

    @Query("SELECT illustId FROM muted_illusts")
    fun observeMutedIllustIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMutedIllust(illust: MutedIllustEntity)

    @Query("DELETE FROM muted_illusts WHERE illustId = :illustId")
    suspend fun deleteMutedIllust(illustId: Long)

    @Query("DELETE FROM muted_illusts")
    suspend fun clearAllMutedIllusts()

    // --- User Appearance Frequency Weights ---
    @Query("SELECT * FROM user_frequency_weights ORDER BY updatedAt DESC")
    fun getAllUserFrequencyWeights(): Flow<List<UserFrequencyWeightEntity>>

    @Query("SELECT * FROM user_frequency_weights")
    suspend fun getUserFrequencyWeightsOnce(): List<UserFrequencyWeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserFrequencyWeight(weight: UserFrequencyWeightEntity)

    @Query("DELETE FROM user_frequency_weights WHERE userId = :userId")
    suspend fun deleteUserFrequencyWeight(userId: Long)

    @Query("DELETE FROM user_frequency_weights")
    suspend fun clearAllUserFrequencyWeights()
}

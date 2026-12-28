package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity for unlimited muted Pixiv users
 */
@Entity(tableName = "muted_users")
data class MutedUserEntity(
    @PrimaryKey
    val userId: Long,
    val userName: String,
    val userAccount: String = "",
    val avatarUrl: String = "",
    val mutedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for unlimited muted tags
 */
@Entity(tableName = "muted_tags")
data class MutedTagEntity(
    @PrimaryKey
    val tagName: String,
    val mutedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for artwork viewing history
 */
@Entity(tableName = "viewing_history")
data class ViewingHistoryEntity(
    @PrimaryKey
    val illustId: Long,
    val title: String,
    val authorId: Long,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val thumbnailUrl: String,
    val totalBookmarks: Int = 0,
    val totalViews: Int = 0,
    val pageCount: Int = 1,
    val viewedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for local bookmarks & favorite collections
 */
@Entity(tableName = "local_bookmarks")
data class LocalBookmarkEntity(
    @PrimaryKey
    val illustId: Long,
    val title: String,
    val authorId: Long,
    val authorName: String,
    val thumbnailUrl: String,
    val totalBookmarks: Int = 0,
    val collectionTag: String = "お気に入り",
    val isPrivate: Boolean = false,
    val bookmarkedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for persistent search history displayed as a visual grid
 */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey
    val keyword: String,
    val previewImageUrl: String = "",
    val resultCount: Int = 0,
    val searchTarget: String = "partial_match_for_tags",
    val searchedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for per-artwork muted items
 */
@Entity(tableName = "muted_illusts")
data class MutedIllustEntity(
    @PrimaryKey
    val illustId: Long,
    val title: String,
    val authorId: Long,
    val authorName: String,
    val thumbnailUrl: String = "",
    val mutedAt: Long = System.currentTimeMillis()
)

/**
 * Entity for probabilistic appearance frequency reduction per author (10..100%)
 */
@Entity(tableName = "user_frequency_weights")
data class UserFrequencyWeightEntity(
    @PrimaryKey
    val userId: Long,
    val userName: String,
    val userAccount: String = "",
    val avatarUrl: String = "",
    val weightPercent: Int = 50,
    val updatedAt: Long = System.currentTimeMillis()
)

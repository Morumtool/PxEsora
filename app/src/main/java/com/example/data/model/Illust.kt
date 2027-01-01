package com.example.data.model

/**
 * Domain representation of a Pixiv artwork item
 */
data class Illust(
    val id: Long,
    val title: String,
    val type: String = "illust", // "illust", "manga", "ugoira"
    val caption: String = "",
    val author: Author,
    val squareMediumUrl: String,
    val mediumUrl: String,
    val largeUrl: String,
    val originalUrl: String,
    val pageCount: Int = 1,
    val width: Int = 1200,
    val height: Int = 1200,
    val tags: List<TagItem> = emptyList(),
    val createDate: String = "",
    val totalBookmarks: Int = 0,
    val totalViews: Int = 0,
    val totalLikes: Int = 0,
    val isBookmarked: Boolean = false,
    val isAi: Boolean = false,
    val isR18: Boolean = false,
    val pages: List<PageImage> = emptyList()
) {
    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height.toFloat() else 1f

    val bookmarkRatePercent: Float
        get() = if (totalViews > 0) (totalBookmarks.toFloat() / totalViews.toFloat()) * 100f else 0f
}

data class Author(
    val id: Long,
    val name: String,
    val account: String = "",
    val avatarUrl: String = "",
    val isFollowed: Boolean = false,
    val totalFollowers: Int = 0
)

data class TagItem(
    val name: String,
    val translatedName: String? = null
)

data class PageImage(
    val pageIndex: Int,
    val mediumUrl: String,
    val largeUrl: String,
    val originalUrl: String
)

data class PixivUser(
    val id: Long,
    val name: String,
    val account: String,
    val avatarUrl: String,
    val isPremium: Boolean = false,
    val mail: String = "",
    val isGuest: Boolean = false
)

data class SavedAccountSummary(
    val user: PixivUser,
    val lastUsedAt: Long = 0L,
    val isActive: Boolean = false
)

data class PagedResult(
    val illusts: List<Illust>,
    val nextUrl: String? = null,
    val isDemo: Boolean = false
)

data class IllustComment(
    val id: Long,
    val comment: String,
    val date: String,
    val author: Author,
    val stampUrl: String? = null,
    val hasReplies: Boolean = false
)

data class PagedCommentsResult(
    val comments: List<IllustComment>,
    val nextUrl: String? = null
)

enum class RankingMode(val key: String, val displayName: String, val isR18Mode: Boolean = false) {
    DAY("day", "デイリー"),
    WEEK("week", "ウィークリー"),
    MONTH("month", "マンスリー"),
    ROOKIE("week_rookie", "ルーキー"),
    ORIGINAL("week_original", "オリジナル"),
    DAY_MALE("day_male", "男子に人気"),
    DAY_FEMALE("day_female", "女子に人気"),
    DAY_MANGA("day_manga", "マンガ"),
    DAY_R18("day_r18", "R-18 デイリー", isR18Mode = true),
    WEEK_R18("week_r18", "R-18 ウィークリー", isR18Mode = true),
    DAY_R18_MANGA("day_r18_manga", "R-18 マンガ", isR18Mode = true)
}

enum class SearchTarget(val key: String, val label: String) {
    PARTIAL_TAGS("partial_match_for_tags", "タグ（部分一致）"),
    EXACT_TAGS("exact_match_for_tags", "タグ（完全一致）"),
    TITLE_CAPTION("title_and_caption", "タイトル・キャプション")
}

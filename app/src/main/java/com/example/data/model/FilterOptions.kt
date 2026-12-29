package com.example.data.model

enum class SortOrder(val label: String, val shortLabel: String) {
    POPULARITY_BOOKMARKS("人気順 (ブックマーク数)", "人気順"),
    POPULARITY_LIKES("いいね数順", "いいね順"),
    NEWEST("投稿日時が新しい順", "最新順"),
    OLDEST("投稿日時が古い順", "古い順"),
    BOOKMARK_RATE("ブクマ率順 (高評価率)", "ブクマ率")
}

enum class AspectRatioFilter(val label: String) {
    ALL("すべて"),
    LANDSCAPE("横長 (Landscape)"),
    PORTRAIT("縦長 (Portrait)"),
    SQUARE("正方形 (Square)")
}

enum class IllustTypeFilter(val label: String) {
    ALL("すべて"),
    ILLUST("イラストのみ"),
    MANGA("マンガのみ"),
    UGOIRA("うごイラのみ")
}

enum class PageFilter(val label: String) {
    ALL("すべて"),
    SINGLE_PAGE("1枚のみ (単体作品)"),
    MULTI_PAGE("2枚以上 (まとめ・複数枚)")
}

enum class AiFilter(val label: String) {
    ALL("すべて表示 (AI作品を含む)"),
    HIDE_AI("AI生成作品を除外"),
    AI_ONLY("AI生成作品のみ")
}

enum class TimeRangeFilter(val label: String) {
    ALL("全期間"),
    DAY("24時間以内"),
    WEEK("1週間以内"),
    MONTH("1ヶ月以内"),
    YEAR("1年以内")
}

enum class BookmarkStatusFilter(val label: String) {
    ALL("すべて"),
    UNBOOKMARKED("未ブクマ作品のみ"),
    BOOKMARKED("ブクマ済み作品のみ")
}

data class FilterOptions(
    val sortOrder: SortOrder = SortOrder.POPULARITY_BOOKMARKS,
    val minBookmarks: Int = 0,
    val minViews: Int = 0,
    val aspectRatio: AspectRatioFilter = AspectRatioFilter.ALL,
    val illustType: IllustTypeFilter = IllustTypeFilter.ALL,
    val pageFilter: PageFilter = PageFilter.ALL,
    val aiFilter: AiFilter = AiFilter.HIDE_AI, // Pixiv users overwhelmingly want AI filtered out by default!
    val timeRange: TimeRangeFilter = TimeRangeFilter.ALL,
    val bookmarkStatus: BookmarkStatusFilter = BookmarkStatusFilter.ALL,
    val negativeTags: Set<String> = emptySet(),
    val exactTagMatch: Boolean = false,
    val safeModeOnly: Boolean = true // Creator program compliance / Safe browsing
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (sortOrder != SortOrder.POPULARITY_BOOKMARKS) count++
            if (minBookmarks > 0) count++
            if (minViews > 0) count++
            if (aspectRatio != AspectRatioFilter.ALL) count++
            if (illustType != IllustTypeFilter.ALL) count++
            if (pageFilter != PageFilter.ALL) count++
            if (aiFilter != AiFilter.HIDE_AI) count++
            if (timeRange != TimeRangeFilter.ALL) count++
            if (bookmarkStatus != BookmarkStatusFilter.ALL) count++
            if (negativeTags.isNotEmpty()) count++
            if (exactTagMatch) count++
            return count
        }
}

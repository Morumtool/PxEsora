package com.example.data.model

enum class ImageQuality(val label: String, val subtitle: String) {
    MEDIUM("標準 (省データ)", "Medium画質で高速・低通信量"),
    LARGE("高画質 (おすすめ)", "Large画質で鮮明に表示"),
    ORIGINAL("最高画質 (原寸)", "詳細表示時にOriginal画質を使用")
}

enum class BookmarkToastMode(val label: String) {
    LATEST_ONLY("最新のみ表示（重なり防止）"),
    ERRORS_ONLY("エラー時のみ表示"),
    OFF("表示しない")
}

enum class SaveFilenameFormat(val label: String, val example: String) {
    ID_TITLE_AUTHOR("作品ID_タイトル_絵師名", "PxEsora_12345_p0_空_by_絵師.jpg"),
    ID_ONLY("作品IDのみ (シンプル)", "PxEsora_12345_p0.jpg"),
    AUTHOR_ID("絵師名_作品ID", "絵師_12345_p0.jpg")
}

enum class StartTabOption(val label: String, val key: String) {
    HOME("ホーム", "home"),
    FOLLOWING("フォロー新着", "following"),
    RANKING("ランキング", "ranking"),
    MANGA("マンガ", "manga"),
    SEARCH("検索", "search"),
    BOOKMARKS("ブックマーク", "bookmarks")
}

enum class SearchMode(val label: String) {
    ILLUST("イラスト"),
    MANGA("マンガ"),
    TITLE("タイトル"),
    USER("ユーザー"),
    ID("ID")
}

enum class BookmarkSortOrder(val label: String) {
    ADDED_ORDER("追加順"),
    POPULARITY("人気順"),
    NEWEST("新着順"),
    MANGA_ONLY("マンガのみ"),
    UGOIRA_ONLY("うごイラのみ")
}

data class AppSettings(
    val imageQuality: ImageQuality = ImageQuality.LARGE,
    val bookmarkToastMode: BookmarkToastMode = BookmarkToastMode.LATEST_ONLY,
    val bookmarkRateLimitProtection: Boolean = true,
    val defaultPrivateBookmark: Boolean = false,
    val showCardMetadata: Boolean = true,
    val hapticFeedback: Boolean = true,
    val saveFilenameFormat: SaveFilenameFormat = SaveFilenameFormat.ID_TITLE_AUTHOR,
    val startTab: StartTabOption = StartTabOption.HOME,
    val defaultSearchTarget: SearchTarget = SearchTarget.PARTIAL_TAGS,
    val defaultSearchMode: SearchMode = SearchMode.ILLUST,
    val deepSearchPages: Int = 3,
    val autoHideMutedInBookmarks: Boolean = false,
    val gridColumns: Int = 2,
    val preferMangaOriginalOrder: Boolean = false,
    val confirmBeforeMute: Boolean = true,
    val githubRepo: String = "morumtool/PxEsora",
    val autoUpdateCheckEnabled: Boolean = true,
    val updateCheckIntervalHours: Int = 24,
    val lastUpdateCheckAt: Long = 0L,
    val dismissedVersionTag: String = "",
    val showVisitedBadge: Boolean = true,
    val autoBackupEnabled: Boolean = true,
    val lastAutoBackupAt: Long = 0L
)

data class TrendingTag(
    val tag: String,
    val translatedName: String?,
    val illust: Illust?
)

data class TagSuggestion(
    val name: String,
    val translatedName: String?
)

data class UserSearchResult(
    val author: Author,
    val previewIllusts: List<Illust>,
    val comment: String = ""
)

data class PagedUserResult(
    val users: List<UserSearchResult>,
    val nextUrl: String? = null,
    val isDemo: Boolean = false
)

data class BookmarkTagItem(
    val name: String,
    val count: Int
)

data class AccountProfileStats(
    val totalIllusts: Int = 0,
    val totalManga: Int = 0,
    val totalFollowUsers: Int = 0,
    val totalPublicBookmarks: Int = 0,
    val comment: String = ""
)


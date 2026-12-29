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

enum class RegionFilter(val label: String, val shortLabel: String) {
    ALL("すべて (全地域)", "全地域"),
    JAPAN("日本のみ (JP)", "日本のみ"),
    OVERSEAS("海外のみ (日本以外)", "海外"),
    CHINA_TAIWAN("中華圏 (中国・台湾など)", "中華圏"),
    KOREA("韓国 (KR)", "韓国"),
    ENGLISH("英語圏 (EN)", "英語圏")
}

enum class IllustRegion(val label: String) {
    JAPAN("日本"),
    CHINA_TAIWAN("中華圏"),
    KOREA("韓国"),
    ENGLISH("英語圏"),
    OTHER_OVERSEAS("海外")
}

object IllustRegionClassifier {
    private val simplifiedCnExclusiveChars: Set<Char> = (
        "个们这吗么图设风发时见车门马鸟龙书电飞开关对为产乐亲仅传创动单历变听团头奖专导层岁广应张录怀总战拟无杂东极构标欢气没测满热现异种稳线组经绘绝统继维网罗练联脑脸节萝观觉计记许试话该详语说请读课调谢资赞赛跃转轮软轻载较边达过运还进远连选钟铁长问间队阳阴际陆难韩页顶顺领题颜饭饰骑鸣鱼"
        ).toSet()

    private val japaneseShinjitaiChars: Set<Char> = (
        "絵図気発駅広桜専変関対単団総戦雑構歓満熱経絶統継網練脳顔観覚訳読転輪軽辺達遅鉄黒"
        ).toSet()

    fun classify(illust: Illust): IllustRegion {
        val primaryText = "${illust.title} ${illust.caption} ${illust.author.name}"
        val rawTagsText = illust.tags.joinToString(" ") { it.name }
        val combinedText = "$primaryText $rawTagsText"

        val primaryHasHangul = primaryText.any(::isHangul)
        val primaryHasKana = primaryText.any(::isJapaneseKana)
        val primaryHasSimplifiedCn = primaryText.any { it in simplifiedCnExclusiveChars }

        if (primaryHasHangul && !primaryHasKana) {
            return IllustRegion.KOREA
        }
        if (primaryHasSimplifiedCn && !primaryHasKana) {
            return IllustRegion.CHINA_TAIWAN
        }
        if (primaryHasKana) {
            return IllustRegion.JAPAN
        }

        val tagsHaveHangul = rawTagsText.any(::isHangul)
        val tagsHaveKana = rawTagsText.any(::isJapaneseKana)
        val hasUsersIri = illust.tags.any { it.name.contains("users入り", ignoreCase = true) }

        if (tagsHaveHangul && !tagsHaveKana) {
            return IllustRegion.KOREA
        }
        if (tagsHaveKana || hasUsersIri) {
            return IllustRegion.JAPAN
        }

        val anySimplifiedCn = combinedText.any { it in simplifiedCnExclusiveChars }
        if (anySimplifiedCn) {
            return IllustRegion.CHINA_TAIWAN
        }

        val anyJpShinjitai = combinedText.any { it in japaneseShinjitaiChars }
        if (anyJpShinjitai) {
            return IllustRegion.JAPAN
        }

        if (combinedText.any(::isCjkIdeograph)) {
            return IllustRegion.CHINA_TAIWAN
        }

        if (combinedText.any { it in 'A'..'Z' || it in 'a'..'z' }) {
            return IllustRegion.ENGLISH
        }

        return IllustRegion.OTHER_OVERSEAS
    }

    fun matches(illust: Illust, filter: RegionFilter): Boolean {
        if (filter == RegionFilter.ALL) return true
        val region = classify(illust)
        return when (filter) {
            RegionFilter.ALL -> true
            RegionFilter.JAPAN -> region == IllustRegion.JAPAN
            RegionFilter.OVERSEAS -> region != IllustRegion.JAPAN
            RegionFilter.CHINA_TAIWAN -> region == IllustRegion.CHINA_TAIWAN
            RegionFilter.KOREA -> region == IllustRegion.KOREA
            RegionFilter.ENGLISH -> region == IllustRegion.ENGLISH
        }
    }

    private fun isJapaneseKana(ch: Char): Boolean {
        return ch in '\u3040'..'\u309F' ||
            ch in '\u30A0'..'\u30FF' ||
            ch in '\uFF66'..'\uFF9F'
    }

    private fun isHangul(ch: Char): Boolean {
        return ch in '\uAC00'..'\uD7AF' ||
            ch in '\u1100'..'\u11FF' ||
            ch in '\u3130'..'\u318F'
    }

    private fun isCjkIdeograph(ch: Char): Boolean {
        return ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF'
    }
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
    val safeModeOnly: Boolean = true, // Creator program compliance / Safe browsing
    val regionFilter: RegionFilter = RegionFilter.ALL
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
            if (regionFilter != RegionFilter.ALL) count++
            return count
        }
}

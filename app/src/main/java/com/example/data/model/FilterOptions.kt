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
        "们这吗么图设风发时见车门马鸟龙书电飞开关对为产乐亲仅传创动单历变听团头奖专导层岁广应张录怀总战拟无杂东极构标欢气没测满热现异种稳线组经绘绝统继维网罗练联脑脸节萝观觉计记许试话该详语说请读课调谢资赞赛跃转轮软轻载较边达过运还进远连选钟铁长问间队阳阴际陆难韩页顶顺领题颜饭饰骑鸣鱼梦师约爱给让样谁啥很"
        ).toSet()

    private val traditionalCnExclusiveChars: Set<Char> = (
        "圖畫繪發關對產樂傳單歷變聽團專廣應錄懷總戰雜歡沒滿穩經絕繼腦臉觀覺說讀贊轉輕遲臺灣這們嗎麼喔齁欸從裝裡區將帶條處號觸證讓賣貓誰給樣約很啥"
        ).toSet()

    private val japaneseShinjitaiChars: Set<Char> = (
        "絵図気発駅広桜専変関対単団総戦雑歓満経絶継脳顔観覚訳読転軽辺遅鉄黒"
        ).toSet()

    private val chinesePlatformHints = listOf(
        "weibo", "bilibili", "lofter", "xiaohongshu", "afdian", "miyoushe",
        "bahamut", "plurk", "微博", "小红书", "爱发电", "米游社", "米遊社",
        "哔哩哔哩", "嗶哩嗶哩", "巴哈", "噗浪", "謝謝", "谢谢", "约稿", "約稿",
        "摸鱼", "摸魚", "无水印", "無浮水印"
    )

    private val koreanPlatformHints = listOf(
        "postype", "crepe.cm", "naver", "kakao"
    )

    private val japaneseCreatorDomainHints = listOf(
        "skeb.jp", "fanbox.cc", "fantia.jp", "booth.pm", "dlsite.com",
        "melonbooks.co.jp", "toranoana.jp", "xfolio.jp", "marshmallow-qa.com",
        "odaibako.net", "seiga.nicovideo.jp", "ci-en.dlsite.com", "pixivision.net"
    )

    private val englishOverseasHints = listOf(
        "commissions open", "commission info", "dm for commission",
        "patreon.com", "ko-fi.com", "vgen.co", "deviantart.com",
        "artstation.com", "thank you for", "hope you like", "follow me on"
    )

    private val japaneseCreatorOnlyTags = setOf(
        "うちの子", "オリキャラ", "一次創作", "二次創作", "創作男女",
        "創作BL", "創作GL", "創作漫画", "創作マンガ", "描いてみた",
        "ワンドロ", "深夜の真剣お絵描き60分一本勝負", "厚塗り",
        "透明水彩", "メイキング", "pixiv今日の一枚", "フリー素材"
    )

    fun classify(illust: Illust, strictJapan: Boolean = false): IllustRegion {
        val primaryText = "${illust.title} ${illust.caption} ${illust.author.name}"
        val primaryLower = primaryText.lowercase()
        val rawTagsText = illust.tags.joinToString(" ") { it.name }

        val primaryHangulCount = primaryText.count(::isHangul)
        val primarySimplifiedCnCount = primaryText.count { it in simplifiedCnExclusiveChars }
        val primaryTraditionalCnCount = primaryText.count { it in traditionalCnExclusiveChars }
        val primaryKanaCount = primaryText.count(::isStrictJapaneseKana)
        val primaryNonNoKanaCount = primaryText.count { isStrictJapaneseKana(it) && it != 'の' }
        val primaryJpShinjitaiCount = primaryText.count { it in japaneseShinjitaiChars || it == '々' }

        val hasKoreanHint = koreanPlatformHints.any { primaryLower.contains(it) }
        val hasChineseHint = chinesePlatformHints.any { primaryLower.contains(it) }
        val hasJapaneseCreatorHint = japaneseCreatorDomainHints.any { primaryLower.contains(it) }
        val hasEnglishOverseasHint = englishOverseasHints.any { primaryLower.contains(it) }

        // 1. Creator-authored Hangul -> KOREA unless overwhelmingly Japanese bilingual caption
        if (primaryHangulCount > 0) {
            val overwhelminglyJapanese = primaryKanaCount >= 15 && primaryKanaCount > primaryHangulCount * 3
            if (!overwhelminglyJapanese || hasKoreanHint) {
                return IllustRegion.KOREA
            }
        }
        if (hasKoreanHint && primaryNonNoKanaCount <= 4) {
            return IllustRegion.KOREA
        }

        // 2. Creator-authored Simplified / Traditional Chinese -> CHINA_TAIWAN
        val primaryCnExclusiveCount = primarySimplifiedCnCount + primaryTraditionalCnCount
        if (primaryCnExclusiveCount > 0) {
            val overwhelminglyJapanese = primaryKanaCount >= 15 && primaryKanaCount > primaryCnExclusiveCount * 3
            if (!overwhelminglyJapanese || hasChineseHint) {
                return IllustRegion.CHINA_TAIWAN
            }
        }
        if (hasChineseHint && primaryNonNoKanaCount <= 6) {
            return IllustRegion.CHINA_TAIWAN
        }

        // 3. Creator-authored Japanese Kana, JP Shinjitai, or Japanese creator platform URL -> JAPAN
        val onlySingleKaomojiTsu = primaryNonNoKanaCount == 1 &&
            primaryKanaCount == 1 &&
            primaryText.contains('っ') &&
            primaryText.any { it in 'A'..'Z' || it in 'a'..'z' }
        if (primaryNonNoKanaCount > 0 && !onlySingleKaomojiTsu) {
            return IllustRegion.JAPAN
        }
        if ((primaryKanaCount > 0 && !onlySingleKaomojiTsu) || primaryJpShinjitaiCount > 0 || hasJapaneseCreatorHint) {
            return IllustRegion.JAPAN
        }

        // 4. Explicit overseas tag signals (Hangul / Simplified / Traditional CN)
        if (rawTagsText.any(::isHangul)) {
            return IllustRegion.KOREA
        }
        if (rawTagsText.any { it in simplifiedCnExclusiveChars || it in traditionalCnExclusiveChars }) {
            return IllustRegion.CHINA_TAIWAN
        }

        // 5. Balanced mode (default): avoid falsely excluding Japanese creators who use
        //    an English/Kanji-only title with empty/link-only caption and Japanese creator tags.
        if (!strictJapan && !hasEnglishOverseasHint) {
            val hasAuthorJapaneseTag = illust.tags.any { it.name in japaneseCreatorOnlyTags }
            val hasEnglishProse = hasEnglishProseInCaption(illust.caption)
            if (hasAuthorJapaneseTag && !hasEnglishProse) {
                return IllustRegion.JAPAN
            }

            val nonUsersIriKanaTags = illust.tags.count { tag ->
                !tag.name.contains("users入り", ignoreCase = true) &&
                    tag.name.any(::isStrictJapaneseKana)
            }
            val hasNonAcronymEnglishTag = illust.tags.any { tag ->
                tag.name.length >= 4 &&
                    tag.name.any { it in 'a'..'z' } &&
                    tag.name.all { it in 'A'..'Z' || it in 'a'..'z' || it == ' ' || it == '_' }
            }
            if (nonUsersIriKanaTags >= 3 && !hasNonAcronymEnglishTag && !hasEnglishProse) {
                return IllustRegion.JAPAN
            }
        }

        // 6. Fallback when no Japanese signal matched
        if (primaryText.any(::isCjkIdeograph)) {
            return IllustRegion.CHINA_TAIWAN
        }
        if (primaryText.any { it in 'A'..'Z' || it in 'a'..'z' }) {
            return IllustRegion.ENGLISH
        }

        return IllustRegion.OTHER_OVERSEAS
    }

    fun matches(illust: Illust, filter: RegionFilter, strictJapan: Boolean = false): Boolean {
        if (filter == RegionFilter.ALL) return true
        val region = classify(illust, strictJapan = strictJapan)
        return when (filter) {
            RegionFilter.ALL -> true
            RegionFilter.JAPAN -> region == IllustRegion.JAPAN
            RegionFilter.OVERSEAS -> region != IllustRegion.JAPAN
            RegionFilter.CHINA_TAIWAN -> region == IllustRegion.CHINA_TAIWAN
            RegionFilter.KOREA -> region == IllustRegion.KOREA
            RegionFilter.ENGLISH -> region == IllustRegion.ENGLISH
        }
    }

    private fun hasEnglishProseInCaption(caption: String): Boolean {
        if (caption.isBlank()) return false
        val cleaned = caption
            .replace(Regex("""<[^>]+>"""), " ")
            .replace(Regex("""https?://\S+"""), " ")
            .replace(Regex("""@\S+"""), " ")
        val words = Regex("""[A-Za-z]{2,}""").findAll(cleaned).count()
        return words >= 3
    }

    private fun isStrictJapaneseKana(ch: Char): Boolean {
        return ch in '\u3041'..'\u3096' || ch in '\u30A1'..'\u30FA'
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
    val regionFilter: RegionFilter = RegionFilter.ALL,
    val strictRegionFilter: Boolean = false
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
            if (regionFilter != RegionFilter.ALL && strictRegionFilter) count++
            return count
        }
}

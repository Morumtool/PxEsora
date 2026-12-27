package com.example.data.network

import com.example.data.model.Author
import com.example.data.model.Illust
import com.example.data.model.PageImage
import com.example.data.model.TagItem

object MockIllustData {
    val sampleIllusts = listOf(
        Illust(
            id = 11489201L,
            title = "星空の下の秘密基地",
            type = "illust",
            caption = "静かな夜、星たちが降り注ぐ丘の上で。\n使用ツール：CLIP STUDIO PAINT\n#星空 #女の子 #オリジナル",
            author = Author(
                id = 101L,
                name = "夜凪 (Yonagi)",
                account = "yonagi_art",
                avatarUrl = "https://picsum.photos/seed/author101/200/200",
                isFollowed = true,
                totalFollowers = 184500
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489201/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489201/800/1200",
            largeUrl = "https://picsum.photos/seed/pixiv11489201/1200/1800",
            originalUrl = "https://picsum.photos/seed/pixiv11489201/1600/2400",
            pageCount = 3,
            width = 1200,
            height = 1800, // Portrait
            tags = listOf(
                TagItem("オリジナル", "Original"),
                TagItem("星空", "Starry Sky"),
                TagItem("女の子", "Girl"),
                TagItem("オリジナル10000users入り", "Original 10000+ users"),
                TagItem("背景美", "Beautiful Background")
            ),
            createDate = "2026-12-25 21:00:00",
            totalBookmarks = 68420,
            totalViews = 389200,
            totalLikes = 52310,
            isBookmarked = true,
            isAi = false,
            isR18 = false,
            pages = listOf(
                PageImage(0, "https://picsum.photos/seed/pixiv11489201/800/1200", "https://picsum.photos/seed/pixiv11489201/1200/1800", "https://picsum.photos/seed/pixiv11489201/1600/2400"),
                PageImage(1, "https://picsum.photos/seed/pixiv11489201_p1/800/1200", "https://picsum.photos/seed/pixiv11489201_p1/1200/1800", "https://picsum.photos/seed/pixiv11489201_p1/1600/2400"),
                PageImage(2, "https://picsum.photos/seed/pixiv11489201_p2/800/1200", "https://picsum.photos/seed/pixiv11489201_p2/1200/1800", "https://picsum.photos/seed/pixiv11489201_p2/1600/2400")
            )
        ),
        Illust(
            id = 11489202L,
            title = "サイバーシティー・ラストトレイン",
            type = "illust",
            caption = "最終列車に乗り遅れたアンドロイド少女。ネオンの雨が街を染める。",
            author = Author(
                id = 102L,
                name = "Kurogane",
                account = "kurogane_works",
                avatarUrl = "https://picsum.photos/seed/author102/200/200",
                isFollowed = false,
                totalFollowers = 92400
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489202/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489202/1200/800",
            largeUrl = "https://picsum.photos/seed/pixiv11489202/1800/1200",
            originalUrl = "https://picsum.photos/seed/pixiv11489202/2400/1600",
            pageCount = 1,
            width = 1800,
            height = 1200, // Landscape
            tags = listOf(
                TagItem("サイバーパンク", "Cyberpunk"),
                TagItem("SF", "Sci-Fi"),
                TagItem("雨", "Rain"),
                TagItem("風景", "Scenery"),
                TagItem("pixivision", "Pixivision Featured")
            ),
            createDate = "2026-12-24 18:30:00",
            totalBookmarks = 42150,
            totalViews = 241000,
            totalLikes = 36200,
            isBookmarked = false,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489203L,
            title = "冬の木漏れ日カフェ",
            type = "illust",
            caption = "あったかいココアをどうぞ☕",
            author = Author(
                id = 103L,
                name = "みるくここあ",
                account = "milk_cocoa",
                avatarUrl = "https://picsum.photos/seed/author103/200/200",
                isFollowed = true,
                totalFollowers = 312000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489203/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489203/1000/1000",
            largeUrl = "https://picsum.photos/seed/pixiv11489203/1400/1400",
            originalUrl = "https://picsum.photos/seed/pixiv11489203/2000/2000",
            pageCount = 1,
            width = 1200,
            height = 1200, // Square
            tags = listOf(
                TagItem("オリジナル", "Original"),
                TagItem("カフェ", "Cafe"),
                TagItem("マフラー", "Muffler"),
                TagItem("女の子", "Girl"),
                TagItem("癒やし", "Soothing")
            ),
            createDate = "2026-12-26 10:15:00",
            totalBookmarks = 89300,
            totalViews = 512000,
            totalLikes = 78400,
            isBookmarked = true,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489204L,
            title = "魔法図書館の司書見習い",
            type = "manga",
            caption = "魔法本が勝手に飛び回る困った日常まんが（全8ページ）",
            author = Author(
                id = 104L,
                name = "アオイロ書店",
                account = "aoiro_books",
                avatarUrl = "https://picsum.photos/seed/author104/200/200",
                isFollowed = false,
                totalFollowers = 45000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489204/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489204/800/1150",
            largeUrl = "https://picsum.photos/seed/pixiv11489204/1200/1725",
            originalUrl = "https://picsum.photos/seed/pixiv11489204/1600/2300",
            pageCount = 8,
            width = 1200,
            height = 1725,
            tags = listOf(
                TagItem("マンガ", "Manga"),
                TagItem("ファンタジー", "Fantasy"),
                TagItem("魔法使い", "Wizard"),
                TagItem("創作マンガ", "Original Manga"),
                TagItem("オリジナル5000users入り", "Original 5000+ users")
            ),
            createDate = "2026-12-23 12:00:00",
            totalBookmarks = 15400,
            totalViews = 98000,
            totalLikes = 11200,
            isBookmarked = false,
            isAi = false,
            isR18 = false,
            pages = (0..7).map { index ->
                PageImage(
                    pageIndex = index,
                    mediumUrl = "https://picsum.photos/seed/pixiv11489204_p$index/800/1150",
                    largeUrl = "https://picsum.photos/seed/pixiv11489204_p$index/1200/1725",
                    originalUrl = "https://picsum.photos/seed/pixiv11489204_p$index/1600/2300"
                )
            }
        ),
        Illust(
            id = 11489205L,
            title = "新春・桜舞う神社にて",
            type = "illust",
            caption = "初詣の巫女さん。今年もよろしくお願いします！",
            author = Author(
                id = 105L,
                name = "SakuraChiyo",
                account = "sakura_chiyo",
                avatarUrl = "https://picsum.photos/seed/author105/200/200",
                isFollowed = true,
                totalFollowers = 540000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489205/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489205/900/1200",
            largeUrl = "https://picsum.photos/seed/pixiv11489205/1350/1800",
            originalUrl = "https://picsum.photos/seed/pixiv11489205/1800/2400",
            pageCount = 2,
            width = 1350,
            height = 1800,
            tags = listOf(
                TagItem("巫女", "Shrine Maiden"),
                TagItem("和風", "Japanese Style"),
                TagItem("桜", "Cherry Blossom"),
                TagItem("着物", "Kimono"),
                TagItem("pixiv今日の一枚", "Pixiv Pick of the Day")
            ),
            createDate = "2026-12-26 08:00:00",
            totalBookmarks = 98500,
            totalViews = 620000,
            totalLikes = 88200,
            isBookmarked = true,
            isAi = false,
            isR18 = false,
            pages = listOf(
                PageImage(0, "https://picsum.photos/seed/pixiv11489205/900/1200", "https://picsum.photos/seed/pixiv11489205/1350/1800", "https://picsum.photos/seed/pixiv11489205/1800/2400"),
                PageImage(1, "https://picsum.photos/seed/pixiv11489205_p1/900/1200", "https://picsum.photos/seed/pixiv11489205_p1/1350/1800", "https://picsum.photos/seed/pixiv11489205_p1/1800/2400")
            )
        ),
        Illust(
            id = 11489206L,
            title = "【AI】水晶宮殿の守護精霊",
            type = "illust",
            caption = "AI生成モデルによる実験作品です。プロンプト：Crystal fantasy palace guardian angel.",
            author = Author(
                id = 106L,
                name = "AI-Laboratory-Neo",
                account = "ai_neo_lab",
                avatarUrl = "https://picsum.photos/seed/author106/200/200",
                isFollowed = false,
                totalFollowers = 8300
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489206/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489206/1000/1000",
            largeUrl = "https://picsum.photos/seed/pixiv11489206/1400/1400",
            originalUrl = "https://picsum.photos/seed/pixiv11489206/2000/2000",
            pageCount = 1,
            width = 1200,
            height = 1200,
            tags = listOf(
                TagItem("AI生成", "AI Generated"),
                TagItem("AIイラスト", "AI Illustration"),
                TagItem("ファンタジー", "Fantasy"),
                TagItem("クリスタル", "Crystal")
            ),
            createDate = "2026-12-26 03:00:00",
            totalBookmarks = 1250,
            totalViews = 18400,
            totalLikes = 890,
            isBookmarked = false,
            isAi = true, // AI Generated
            isR18 = false
        ),
        Illust(
            id = 11489207L,
            title = "深海アクアリウム・サンクチュアリ",
            type = "illust",
            caption = "海月と鯨が漂う巨大水槽。深い青の世界。",
            author = Author(
                id = 107L,
                name = "CyanAqua",
                account = "cyan_aqua_deep",
                avatarUrl = "https://picsum.photos/seed/author107/200/200",
                isFollowed = false,
                totalFollowers = 67000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489207/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489207/1200/800",
            largeUrl = "https://picsum.photos/seed/pixiv11489207/1800/1200",
            originalUrl = "https://picsum.photos/seed/pixiv11489207/2400/1600",
            pageCount = 1,
            width = 1800,
            height = 1200, // Landscape
            tags = listOf(
                TagItem("水族館", "Aquarium"),
                TagItem("深海", "Deep Sea"),
                TagItem("青", "Blue"),
                TagItem("風景", "Landscape"),
                TagItem("海", "Sea")
            ),
            createDate = "2026-12-21 15:40:00",
            totalBookmarks = 34800,
            totalViews = 192000,
            totalLikes = 28900,
            isBookmarked = false,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489208L,
            title = "放課後アコースティックセッション",
            type = "illust",
            caption = "夕暮れの音楽室、ギターの弦を張り替えて。",
            author = Author(
                id = 108L,
                name = "ハルカゼ",
                account = "harukaze_tone",
                avatarUrl = "https://picsum.photos/seed/author108/200/200",
                isFollowed = true,
                totalFollowers = 148000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489208/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489208/800/1200",
            largeUrl = "https://picsum.photos/seed/pixiv11489208/1200/1800",
            originalUrl = "https://picsum.photos/seed/pixiv11489208/1600/2400",
            pageCount = 4,
            width = 1200,
            height = 1800, // Portrait
            tags = listOf(
                TagItem("オリジナル", "Original"),
                TagItem("放課後", "After School"),
                TagItem("ギター", "Guitar"),
                TagItem("制服", "School Uniform"),
                TagItem("夕焼け", "Sunset")
            ),
            createDate = "2026-12-20 17:20:00",
            totalBookmarks = 54200,
            totalViews = 310000,
            totalLikes = 44100,
            isBookmarked = true,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489209L,
            title = "【AI】未来都市のドローン配達員",
            type = "illust",
            caption = "AI作画：ネオトーキョーの空を駆ける配達員",
            author = Author(
                id = 109L,
                name = "CyberAiCreations",
                account = "cyber_ai_pix",
                avatarUrl = "https://picsum.photos/seed/author109/200/200",
                isFollowed = false,
                totalFollowers = 4300
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489209/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489209/1200/800",
            largeUrl = "https://picsum.photos/seed/pixiv11489209/1800/1200",
            originalUrl = "https://picsum.photos/seed/pixiv11489209/2400/1600",
            pageCount = 1,
            width = 1800,
            height = 1200,
            tags = listOf(
                TagItem("AI生成", "AI Generated"),
                TagItem("SF", "Sci-Fi"),
                TagItem("サイバーパンク", "Cyberpunk")
            ),
            createDate = "2026-12-25 09:10:00",
            totalBookmarks = 620,
            totalViews = 9100,
            totalLikes = 410,
            isBookmarked = false,
            isAi = true,
            isR18 = false
        ),
        Illust(
            id = 11489210L,
            title = "雨上がりの虹と水たまりステップ",
            type = "illust",
            caption = "長靴を履いて水たまりをパシャパシャ！虹がかかったよ！",
            author = Author(
                id = 110L,
                name = "Nanashi",
                account = "nanashi_color",
                avatarUrl = "https://picsum.photos/seed/author110/200/200",
                isFollowed = false,
                totalFollowers = 88000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489210/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489210/850/1200",
            largeUrl = "https://picsum.photos/seed/pixiv11489210/1275/1800",
            originalUrl = "https://picsum.photos/seed/pixiv11489210/1700/2400",
            pageCount = 1,
            width = 1275,
            height = 1800,
            tags = listOf(
                TagItem("雨上がり", "After Rain"),
                TagItem("虹", "Rainbow"),
                TagItem("傘", "Umbrella"),
                TagItem("女の子", "Girl"),
                TagItem("オリジナル3000users入り", "Original 3000+ users")
            ),
            createDate = "2026-12-19 14:00:00",
            totalBookmarks = 23900,
            totalViews = 135000,
            totalLikes = 18700,
            isBookmarked = false,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489211L,
            title = "黒猫と時計塔の魔女",
            type = "illust",
            caption = "午前0時、時計塔の鐘が鳴ると魔法の時間。",
            author = Author(
                id = 101L, // Same author as 11489201 to test multi-work author view!
                name = "夜凪 (Yonagi)",
                account = "yonagi_art",
                avatarUrl = "https://picsum.photos/seed/author101/200/200",
                isFollowed = true,
                totalFollowers = 184500
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489211/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489211/800/1200",
            largeUrl = "https://picsum.photos/seed/pixiv11489211/1200/1800",
            originalUrl = "https://picsum.photos/seed/pixiv11489211/1600/2400",
            pageCount = 2,
            width = 1200,
            height = 1800,
            tags = listOf(
                TagItem("魔女", "Witch"),
                TagItem("黒猫", "Black Cat"),
                TagItem("ファンタジー", "Fantasy"),
                TagItem("オリジナル", "Original"),
                TagItem("夜空", "Night Sky")
            ),
            createDate = "2026-12-18 23:59:00",
            totalBookmarks = 76100,
            totalViews = 450000,
            totalLikes = 63200,
            isBookmarked = true,
            isAi = false,
            isR18 = false
        ),
        Illust(
            id = 11489212L,
            title = "銀河鉄道の駅長さん",
            type = "illust",
            caption = "星屑切符を拝見いたします。",
            author = Author(
                id = 112L,
                name = "星野ステラ",
                account = "stella_star",
                avatarUrl = "https://picsum.photos/seed/author112/200/200",
                isFollowed = false,
                totalFollowers = 210000
            ),
            squareMediumUrl = "https://picsum.photos/seed/pixiv11489212/360/360",
            mediumUrl = "https://picsum.photos/seed/pixiv11489212/1200/800",
            largeUrl = "https://picsum.photos/seed/pixiv11489212/1800/1200",
            originalUrl = "https://picsum.photos/seed/pixiv11489212/2400/1600",
            pageCount = 1,
            width = 1800,
            height = 1200, // Landscape
            tags = listOf(
                TagItem("銀河鉄道", "Galaxy Express"),
                TagItem("星空", "Starry Sky"),
                TagItem("スチームパンク", "Steampunk"),
                TagItem("風景", "Scenery")
            ),
            createDate = "2026-12-15 19:30:00",
            totalBookmarks = 61200,
            totalViews = 398000,
            totalLikes = 49800,
            isBookmarked = false,
            isAi = false,
            isR18 = false
        )
    )

    val trendingTags = listOf(
        "オリジナル",
        "女の子",
        "風景",
        "ファンタジー",
        "サイバーパンク",
        "星空",
        "マンガ",
        "雨",
        "カフェ",
        "猫",
        "巫女",
        "着物"
    )

    val bookmarkPresets = listOf(
        100 to "100+",
        500 to "500+",
        1000 to "1,000+",
        5000 to "5,000+",
        10000 to "10,000+",
        30000 to "30,000+",
        50000 to "50,000+"
    )
}

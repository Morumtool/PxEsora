package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.AiFilter
import com.example.data.model.AspectRatioFilter
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.SortOrder
import com.example.data.network.MockIllustData
import com.example.data.network.PixivAuthManager
import com.example.data.repository.PixivRepository
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PxEsora", appName)
    }

    @Test
    fun `popularity sorting orders artworks by bookmark count descending`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        val filter = FilterOptions(
            sortOrder = SortOrder.POPULARITY_BOOKMARKS,
            minBookmarks = 0
        )

        val result = repository.filterAndSort(
            list = MockIllustData.sampleIllusts,
            filter = filter,
            mutedIds = emptySet(),
            mutedTags = emptySet()
        )

        assertTrue(result.isNotEmpty())
        // Verify list is sorted in strictly descending order of totalBookmarks
        for (i in 0 until result.size - 1) {
            assertTrue(
                "Expected ${result[i].totalBookmarks} >= ${result[i + 1].totalBookmarks}",
                result[i].totalBookmarks >= result[i + 1].totalBookmarks
            )
        }
    }

    @Test
    fun `unlimited user muting removes blocked authors from results`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        val blockedAuthorId = 101L // Yonagi
        val filter = FilterOptions()

        val filtered = repository.filterAndSort(
            list = MockIllustData.sampleIllusts,
            filter = filter,
            mutedIds = setOf(blockedAuthorId),
            mutedTags = emptySet()
        )

        assertFalse(
            "Blocked author 101 should not appear in results",
            filtered.any { it.author.id == blockedAuthorId }
        )
    }

    @Test
    fun `bookmark threshold and aspect ratio filters work accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        val filter = FilterOptions(
            minBookmarks = 50000,
            aspectRatio = AspectRatioFilter.PORTRAIT
        )

        val result = repository.filterAndSort(
            list = MockIllustData.sampleIllusts,
            filter = filter,
            mutedIds = emptySet(),
            mutedTags = emptySet()
        )

        assertTrue("Should have matching works", result.isNotEmpty())
        result.forEach { illust ->
            assertTrue("Bookmarks must be >= 50000", illust.totalBookmarks >= 50000)
            assertTrue("Aspect ratio must be portrait (< 0.85)", illust.aspectRatio < 0.85f)
        }
    }

    @Test
    fun `AI filter excludes AI works`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        val filter = FilterOptions(aiFilter = AiFilter.HIDE_AI)

        val result = repository.filterAndSort(
            list = MockIllustData.sampleIllusts,
            filter = filter,
            mutedIds = emptySet(),
            mutedTags = emptySet()
        )

        assertFalse("AI works must be excluded", result.any { it.isAi })
    }

    @Test
    fun `pixiv oauth interceptor adds valid UTC time and md5 hash for oauth endpoint`() {
        val interceptor = com.example.data.network.PixivRefererInterceptor()
        var capturedRequest: okhttp3.Request? = null
        val chain = object : okhttp3.Interceptor.Chain {
            private val req = okhttp3.Request.Builder()
                .url("https://oauth.secure.pixiv.net/auth/token")
                .build()
            override fun request(): okhttp3.Request = req
            override fun proceed(request: okhttp3.Request): okhttp3.Response {
                capturedRequest = request
                return okhttp3.Response.Builder()
                    .request(request)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .build()
            }
            override fun connection(): okhttp3.Connection? = null
            override fun call(): okhttp3.Call = throw UnsupportedOperationException()
            override fun connectTimeoutMillis(): Int = 1000
            override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun readTimeoutMillis(): Int = 1000
            override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun writeTimeoutMillis(): Int = 1000
            override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        }

        interceptor.intercept(chain)

        val time = capturedRequest?.header("X-Client-Time") ?: ""
        val hash = capturedRequest?.header("X-Client-Hash") ?: ""
        assertTrue("Expected ISO UTC +00:00 format, got $time", time.endsWith("+00:00"))
        assertTrue("Expected 32-char lowercase md5 hex, got $hash", hash.matches(Regex("^[0-9a-f]{32}$")))
        assertEquals("ja_JP", capturedRequest?.header("Accept-Language"))
        assertEquals(
            "Expected official client_id",
            "MOBrBDS8blbauoSck0ZfDbtuzpyT",
            com.example.data.network.PixivNetworkClient.CLIENT_ID
        )
        assertEquals(
            "Expected official client_secret",
            "lsACyCD94FhDUtGTXi3QzcFE2uU1hqtDaKeqrdwj",
            com.example.data.network.PixivNetworkClient.CLIENT_SECRET
        )
    }

    @Test
    fun `pkce generates valid url-safe verifier and challenge`() {
        val verifier = com.example.data.network.PkceUtil.generateCodeVerifier()
        val challenge = com.example.data.network.PkceUtil.generateCodeChallenge(verifier)
        assertTrue("Verifier length >= 43", verifier.length in 43..128)
        assertTrue("Challenge length == 43", challenge.length == 43)
        assertFalse(verifier.contains("="))
        assertFalse(challenge.contains("="))
    }

    @Test
    fun `ranking rookie mode uses valid week_rookie key`() {
        assertEquals("week_rookie", com.example.data.model.RankingMode.ROOKIE.key)
        assertEquals("ルーキー", com.example.data.model.RankingMode.ROOKIE.displayName)
    }

    @Test
    fun `search target keys match official pixiv API values`() {
        assertEquals("partial_match_for_tags", com.example.data.model.SearchTarget.PARTIAL_TAGS.key)
        assertEquals("exact_match_for_tags", com.example.data.model.SearchTarget.EXACT_TAGS.key)
        assertEquals("title_and_caption", com.example.data.model.SearchTarget.TITLE_CAPTION.key)
    }

    @Test
    fun `app preferences manager persists safe mode and app settings across reloads`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.AppPreferencesManager(context)
        val updatedFilter = FilterOptions(
            safeModeOnly = false,
            aiFilter = AiFilter.ALL,
            sortOrder = SortOrder.BOOKMARK_RATE,
            minBookmarks = 5000
        )
        val updatedSettings = com.example.data.model.AppSettings(
            imageQuality = com.example.data.model.ImageQuality.ORIGINAL,
            bookmarkToastMode = com.example.data.model.BookmarkToastMode.ERRORS_ONLY,
            bookmarkRateLimitProtection = true,
            gridColumns = 3,
            startTab = com.example.data.model.StartTabOption.MANGA,
            deepSearchPages = 5
        )
        prefs.saveFilterOptions(updatedFilter)
        prefs.saveAppSettings(updatedSettings)

        val reloadedFilter = prefs.loadFilterOptions()
        val reloadedSettings = prefs.loadAppSettings()

        assertFalse(reloadedFilter.safeModeOnly)
        assertEquals(AiFilter.ALL, reloadedFilter.aiFilter)
        assertEquals(SortOrder.BOOKMARK_RATE, reloadedFilter.sortOrder)
        assertEquals(5000, reloadedFilter.minBookmarks)
        assertEquals(com.example.data.model.ImageQuality.ORIGINAL, reloadedSettings.imageQuality)
        assertEquals(com.example.data.model.BookmarkToastMode.ERRORS_ONLY, reloadedSettings.bookmarkToastMode)
        assertEquals(3, reloadedSettings.gridColumns)
        assertEquals(com.example.data.model.StartTabOption.MANGA, reloadedSettings.startTab)
        assertEquals(5, reloadedSettings.deepSearchPages)

        // Reset clean
        prefs.resetAll()
    }

    @Test
    fun `adaptive launcher icons inflate cleanly as AdaptiveIconDrawable`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val icon = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val roundIcon = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        assertTrue("ic_launcher should be AdaptiveIconDrawable", icon is android.graphics.drawable.AdaptiveIconDrawable)
        assertTrue("ic_launcher_round should be AdaptiveIconDrawable", roundIcon is android.graphics.drawable.AdaptiveIconDrawable)
        val adaptive = icon as android.graphics.drawable.AdaptiveIconDrawable
        assertTrue("background drawable must be non-null", adaptive.background != null)
        assertTrue("foreground drawable must be non-null", adaptive.foreground != null)
    }

    @Test
    fun `default filter active count is zero and r18 ranking modes have expected keys`() {
        val defaultFilter = FilterOptions()
        assertEquals(0, defaultFilter.activeFilterCount)
        assertTrue(defaultFilter.safeModeOnly)

        assertFalse(com.example.data.model.RankingMode.DAY.isR18Mode)
        assertTrue(com.example.data.model.RankingMode.DAY_R18.isR18Mode)
        assertEquals("day_r18", com.example.data.model.RankingMode.DAY_R18.key)
        assertEquals("week_r18", com.example.data.model.RankingMode.WEEK_R18.key)
        assertEquals("day_r18_manga", com.example.data.model.RankingMode.DAY_R18_MANGA.key)
    }

    @Test
    fun `auto backup is enabled by default and restores settings filters mutes and theme`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.AppPreferencesManager(context)
        val database = AppDatabase.getInstance(context)
        prefs.resetAll()
        database.muteDao().clearAllMutedUsers()
        database.muteDao().clearAllMutedTags()
        database.muteDao().clearAllMutedIllusts()

        val defaultSettings = prefs.loadAppSettings()
        assertTrue("autoBackupEnabled must default to true", defaultSettings.autoBackupEnabled)

        val author = Author(id = 777L, name = "BackupArtist", account = "backup_artist")
        database.muteDao().insertMutedUser(
            com.example.data.local.MutedUserEntity(
                userId = author.id,
                userName = author.name,
                userAccount = author.account,
                avatarUrl = ""
            )
        )
        database.muteDao().insertMutedTag(com.example.data.local.MutedTagEntity(tagName = "TestMutedTag"))

        val savedFilter = FilterOptions(
            safeModeOnly = false,
            minBookmarks = 1234,
            regionFilter = com.example.data.model.RegionFilter.JAPAN
        )
        val savedSettings = defaultSettings.copy(gridColumns = 3, autoBackupEnabled = true)
        val savedTheme = com.example.data.model.ThemeConfig(
            themeMode = com.example.data.model.ThemeMode.DARK,
            cardCornerRadiusDp = 20
        )

        val backupResult = com.example.data.backup.BackupManager.performAutoBackup(
            context = context,
            filterOptions = savedFilter,
            appSettings = savedSettings,
            database = database,
            themeConfig = savedTheme
        )
        assertTrue("performAutoBackup should succeed", backupResult.isSuccess)

        val info = com.example.data.backup.BackupManager.getLatestAutoBackupInfo(context)
        assertTrue("AutoBackupInfo should be readable", info != null && info.snapshotCount >= 1)

        // Wipe state then restore from latest auto-backup
        prefs.resetAll()
        database.muteDao().clearAllMutedUsers()
        database.muteDao().clearAllMutedTags()

        val restoredResult = com.example.data.backup.BackupManager.restoreLatestAutoBackup(
            context = context,
            database = database,
            preferencesManager = prefs,
            currentFilter = FilterOptions(),
            currentSettings = com.example.data.model.AppSettings()
        )
        assertTrue("restoreLatestAutoBackup should succeed", restoredResult.isSuccess)
        val summary = restoredResult.getOrThrow()
        assertFalse(summary.filterOptions.safeModeOnly)
        assertEquals(1234, summary.filterOptions.minBookmarks)
        assertEquals(com.example.data.model.RegionFilter.JAPAN, summary.filterOptions.regionFilter)
        assertEquals(3, summary.appSettings.gridColumns)
        assertEquals(com.example.data.model.ThemeMode.DARK, summary.themeConfig.themeMode)
        assertEquals(20, summary.themeConfig.cardCornerRadiusDp)
        assertEquals(1, summary.mutedUsersCount)
        assertEquals(1, summary.mutedTagsCount)

        prefs.resetAll()
        database.muteDao().clearAllMutedUsers()
        database.muteDao().clearAllMutedTags()
    }

    @Test
    fun `region classifier distinguishes Japan, ChinaTaiwan, Korea, English, and Overseas accurately`() {
        fun makeIllust(
            id: Long,
            title: String,
            caption: String = "",
            authorName: String = "Artist",
            tags: List<com.example.data.model.TagItem> = emptyList(),
            createDate: String = "2026-04-01T12:00:00+09:00",
            totalViews: Int = 5000
        ) = com.example.data.model.Illust(
            id = id,
            title = title,
            caption = caption,
            author = Author(id = id, name = authorName),
            squareMediumUrl = "",
            mediumUrl = "",
            largeUrl = "",
            originalUrl = "",
            tags = tags,
            createDate = createDate,
            totalBookmarks = 500,
            totalViews = totalViews
        )

        val jpKana = makeIllust(1L, "春の風景", tags = listOf(com.example.data.model.TagItem("オリジナル")))
        val jpShinjitai = makeIllust(2L, "桜駅風景", tags = listOf(com.example.data.model.TagItem("landscape", "風景")))
        val cnSimplified = makeIllust(3L, "明日方舟同人", caption = "谢谢大家喜欢这个设计", tags = listOf(com.example.data.model.TagItem("少女", "女の子")))
        val cnTraditional = makeIllust(4L, "藍天白雲", authorName = "台灣繪師", tags = listOf(com.example.data.model.TagItem("原創", "オリジナル")))
        val krWork = makeIllust(5L, "봄날의 소녀", tags = listOf(com.example.data.model.TagItem("창작", "オリジナル")))
        val enWork = makeIllust(6L, "Cyberpunk City", caption = "Thanks for viewing!", tags = listOf(com.example.data.model.TagItem("original", "オリジナル")))

        assertEquals(com.example.data.model.IllustRegion.JAPAN, com.example.data.model.IllustRegionClassifier.classify(jpKana))
        assertEquals(com.example.data.model.IllustRegion.JAPAN, com.example.data.model.IllustRegionClassifier.classify(jpShinjitai))
        assertEquals(com.example.data.model.IllustRegion.CHINA_TAIWAN, com.example.data.model.IllustRegionClassifier.classify(cnSimplified))
        assertEquals(com.example.data.model.IllustRegion.CHINA_TAIWAN, com.example.data.model.IllustRegionClassifier.classify(cnTraditional))
        assertEquals(com.example.data.model.IllustRegion.KOREA, com.example.data.model.IllustRegionClassifier.classify(krWork))
        assertEquals(com.example.data.model.IllustRegion.ENGLISH, com.example.data.model.IllustRegionClassifier.classify(enWork))

        assertTrue(com.example.data.model.IllustRegionClassifier.matches(jpKana, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(cnSimplified, com.example.data.model.RegionFilter.JAPAN))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(cnSimplified, com.example.data.model.RegionFilter.OVERSEAS))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(krWork, com.example.data.model.RegionFilter.OVERSEAS))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(enWork, com.example.data.model.RegionFilter.ENGLISH))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(jpKana, com.example.data.model.RegionFilter.OVERSEAS))
    }

    @Test
    fun `repository filterAndSort applies region, time range, and min views filters`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        val prefs = com.example.data.local.AppPreferencesManager(context)
        val savedRegion = FilterOptions(
            regionFilter = com.example.data.model.RegionFilter.KOREA,
            timeRange = com.example.data.model.TimeRangeFilter.WEEK,
            minViews = 10000
        )
        prefs.saveFilterOptions(savedRegion)
        val reloaded = prefs.loadFilterOptions()
        assertEquals(com.example.data.model.RegionFilter.KOREA, reloaded.regionFilter)
        assertEquals(com.example.data.model.TimeRangeFilter.WEEK, reloaded.timeRange)
        assertEquals(10000, reloaded.minViews)
        prefs.resetAll()

        val recentJp = com.example.data.model.Illust(
            id = 10L,
            title = "新作イラスト",
            author = Author(id = 10L, name = "絵師A"),
            squareMediumUrl = "",
            mediumUrl = "",
            largeUrl = "",
            originalUrl = "",
            createDate = "2026-04-10T10:00:00+09:00",
            totalBookmarks = 800,
            totalViews = 20000
        )
        val oldJp = recentJp.copy(
            id = 11L,
            title = "昔のイラスト",
            createDate = "2026-03-01T10:00:00+09:00",
            totalViews = 25000
        )
        val lowViewKr = recentJp.copy(
            id = 12L,
            title = "한국 일러스트",
            author = Author(id = 12L, name = "작가B"),
            totalViews = 3000
        )
        val recentEn = recentJp.copy(
            id = 13L,
            title = "Skyline",
            author = Author(id = 13L, name = "ArtistEN"),
            totalViews = 18000
        )

        val nowMillis = 1775822400000L // ~2026-04-10T12:00:00Z
        val filtered = repository.filterAndSort(
            list = listOf(recentJp, oldJp, lowViewKr, recentEn),
            filter = FilterOptions(
                regionFilter = com.example.data.model.RegionFilter.JAPAN,
                timeRange = com.example.data.model.TimeRangeFilter.DAY,
                minViews = 10000
            ),
            mutedIds = emptySet(),
            mutedTags = emptySet(),
            nowMillis = nowMillis
        )
        assertEquals(listOf(10L), filtered.map { it.id })
    }

    @Test
    fun `japan region filter excludes overseas artworks even when crowd-sourced Japanese tags are present`() {
        fun makeWork(
            id: Long,
            title: String,
            caption: String = "",
            authorName: String = "Artist",
            tags: List<String> = listOf("女の子", "オリジナル", "10000users入り")
        ) = com.example.data.model.Illust(
            id = id,
            title = title,
            caption = caption,
            author = Author(id = id, name = authorName),
            squareMediumUrl = "",
            mediumUrl = "",
            largeUrl = "",
            originalUrl = "",
            tags = tags.map { com.example.data.model.TagItem(it) },
            totalBookmarks = 1000,
            totalViews = 10000
        )

        val enWithJpTags = makeWork(1L, "Blue Archive", "Twitter @kuro", "Kuro")
        val cnWithKatakanaTitle = makeWork(2L, "ブルーアーカイブ ユウカ", "摸鱼！", "Lia")
        val twWithJpTags = makeWork(3L, "藍天白雲", "繪圖練習中", "小夜")
        val krMixedKana = makeWork(4L, "스즈미 / ブルアカ", "그림 연습", "작가")
        val enKaomojiTsu = makeWork(5L, "Morning sketch", "Hope you like it (っ´ω`c)", "Alex")
        val sharedKanjiOnly = makeWork(6L, "少女", "", "白夜")
        val realJpByAuthor = makeWork(7L, "Miku", "", "ねこ")
        val realJpByCaption = makeWork(8L, "Untitled", "お久しぶりです！よろしくお願いします。", "Takashi")

        assertFalse(com.example.data.model.IllustRegionClassifier.matches(enWithJpTags, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(cnWithKatakanaTitle, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(twWithJpTags, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(krMixedKana, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(enKaomojiTsu, com.example.data.model.RegionFilter.JAPAN))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(sharedKanjiOnly, com.example.data.model.RegionFilter.JAPAN))

        assertEquals(com.example.data.model.IllustRegion.ENGLISH, com.example.data.model.IllustRegionClassifier.classify(enWithJpTags))
        assertEquals(com.example.data.model.IllustRegion.CHINA_TAIWAN, com.example.data.model.IllustRegionClassifier.classify(cnWithKatakanaTitle))
        assertEquals(com.example.data.model.IllustRegion.CHINA_TAIWAN, com.example.data.model.IllustRegionClassifier.classify(twWithJpTags))
        assertEquals(com.example.data.model.IllustRegion.KOREA, com.example.data.model.IllustRegionClassifier.classify(krMixedKana))
        assertEquals(com.example.data.model.IllustRegion.ENGLISH, com.example.data.model.IllustRegionClassifier.classify(enKaomojiTsu))

        assertTrue(com.example.data.model.IllustRegionClassifier.matches(realJpByAuthor, com.example.data.model.RegionFilter.JAPAN))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(realJpByCaption, com.example.data.model.RegionFilter.JAPAN))
    }

    @Test
    fun `balanced mode rescues legitimate Japanese creators while strict mode enforces author-text signals`() {
        fun makeWork(
            id: Long,
            title: String,
            caption: String = "",
            authorName: String = "Artist",
            tags: List<String> = emptyList()
        ) = com.example.data.model.Illust(
            id = id,
            title = title,
            caption = caption,
            author = Author(id = id, name = authorName),
            squareMediumUrl = "",
            mediumUrl = "",
            largeUrl = "",
            originalUrl = "",
            tags = tags.map { com.example.data.model.TagItem(it) },
            totalBookmarks = 500,
            totalViews = 5000
        )

        val jpWithSkeb = makeWork(
            id = 101L,
            title = "Miku",
            caption = "https://skeb.jp/@artist_jp",
            authorName = "Kuro",
            tags = listOf("初音ミク")
        )
        val jpEnglishTitleUchinoko = makeWork(
            id = 102L,
            title = "Summer Dress",
            caption = "",
            authorName = "Aoi",
            tags = listOf("うちの子", "オリジナル")
        )
        val jpSharedKanjiRichTags = makeWork(
            id = 103L,
            title = "無題",
            caption = "",
            authorName = "佐藤",
            tags = listOf("オリジナル", "女の子", "制服", "夕焼け")
        )
        val overseasCommission = makeWork(
            id = 104L,
            title = "OC Commission",
            caption = "Commissions open! Hope you like this piece!",
            authorName = "Alex",
            tags = listOf("うちの子", "女の子", "オリジナル", "背景")
        )

        // Skeb/FANBOX URLs identify Japanese creators in both balanced and strict modes
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(jpWithSkeb, com.example.data.model.RegionFilter.JAPAN, strictJapan = false))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(jpWithSkeb, com.example.data.model.RegionFilter.JAPAN, strictJapan = true))

        // Balanced mode avoids false exclusion of Japanese creators using EN/Kanji titles
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(jpEnglishTitleUchinoko, com.example.data.model.RegionFilter.JAPAN, strictJapan = false))
        assertTrue(com.example.data.model.IllustRegionClassifier.matches(jpSharedKanjiRichTags, com.example.data.model.RegionFilter.JAPAN, strictJapan = false))

        // Strict mode falls back to requiring creator-text Japanese signals
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(jpEnglishTitleUchinoko, com.example.data.model.RegionFilter.JAPAN, strictJapan = true))
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(jpSharedKanjiRichTags, com.example.data.model.RegionFilter.JAPAN, strictJapan = true))

        // English prose / overseas commission hints stay excluded even in balanced mode
        assertFalse(com.example.data.model.IllustRegionClassifier.matches(overseasCommission, com.example.data.model.RegionFilter.JAPAN, strictJapan = false))
    }

    @Test
    fun `strictRegionFilter persists in AppPreferencesManager and BackupManager`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.AppPreferencesManager(context)
        val database = AppDatabase.getInstance(context)
        prefs.resetAll()

        val savedFilter = FilterOptions(
            regionFilter = com.example.data.model.RegionFilter.JAPAN,
            strictRegionFilter = true
        )
        assertEquals(2, savedFilter.activeFilterCount)

        prefs.saveFilterOptions(savedFilter)
        val reloaded = prefs.loadFilterOptions()
        assertEquals(com.example.data.model.RegionFilter.JAPAN, reloaded.regionFilter)
        assertTrue(reloaded.strictRegionFilter)

        val backupResult = com.example.data.backup.BackupManager.performAutoBackup(
            context = context,
            filterOptions = savedFilter,
            appSettings = com.example.data.model.AppSettings(),
            database = database,
            themeConfig = com.example.data.model.ThemeConfig()
        )
        assertTrue(backupResult.isSuccess)

        prefs.resetAll()
        val restored = com.example.data.backup.BackupManager.restoreLatestAutoBackup(
            context = context,
            database = database,
            preferencesManager = prefs,
            currentFilter = FilterOptions(),
            currentSettings = com.example.data.model.AppSettings()
        )
        assertTrue(restored.isSuccess)
        assertTrue(restored.getOrThrow().filterOptions.strictRegionFilter)

        prefs.resetAll()
    }

    @Test
    fun `auth manager supports multi-account switching, per-account removal, and full logout`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        authManager.isSessionLoaded.first { it }
        authManager.logout()

        val accountA = com.example.data.model.PixivUser(
            id = 1001L,
            name = "MainCreator",
            account = "main_creator",
            avatarUrl = ""
        )
        val accountB = com.example.data.model.PixivUser(
            id = 2002L,
            name = "SubAccount",
            account = "sub_acc",
            avatarUrl = "",
            isPremium = true
        )

        authManager.saveAuthSession("token_a", "refresh_a", accountA, bumpAuthVersion = true)
        assertEquals(1001L, authManager.getCurrentUserId())
        assertEquals(1, authManager.savedAccounts.value.size)

        authManager.saveAuthSession("token_b", "refresh_b", accountB, bumpAuthVersion = true)
        assertEquals(2002L, authManager.getCurrentUserId())
        assertEquals("Bearer token_b", authManager.getAuthHeader())
        assertEquals(2, authManager.savedAccounts.value.size)
        assertTrue(authManager.savedAccounts.value.first().isActive)
        assertEquals(2002L, authManager.savedAccounts.value.first().user.id)

        // Switch back to Account A
        val switchRes = authManager.switchAccount(1001L, skipNetworkRefresh = true)
        assertTrue(switchRes.isSuccess)
        assertEquals(1001L, authManager.getCurrentUserId())
        assertEquals("Bearer token_a", authManager.getAuthHeader())
        assertEquals(1001L, authManager.savedAccounts.value.first { it.isActive }.user.id)

        // Remove active Account A -> automatically falls back to Account B
        val removeRes = authManager.removeAccount(1001L, skipNetworkRefresh = true)
        assertTrue(removeRes.isSuccess)
        assertEquals(2002L, removeRes.getOrNull()?.id)
        assertEquals(2002L, authManager.getCurrentUserId())
        assertEquals(1, authManager.savedAccounts.value.size)

        // Remove remaining Account B -> logs out completely
        val removeLastRes = authManager.removeAccount(2002L, skipNetworkRefresh = true)
        assertTrue(removeLastRes.isSuccess)
        assertEquals(null, removeLastRes.getOrNull())
        assertFalse(authManager.isUserLoggedIn())
        assertTrue(authManager.savedAccounts.value.isEmpty())
    }

    @Test
    fun `start tab FOLLOWING and bookmark UGOIRA_ONLY options persist and work`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.AppPreferencesManager(context)
        prefs.resetAll()

        val settings = com.example.data.model.AppSettings(
            startTab = com.example.data.model.StartTabOption.FOLLOWING
        )
        prefs.saveAppSettings(settings)
        val reloaded = prefs.loadAppSettings()
        assertEquals(com.example.data.model.StartTabOption.FOLLOWING, reloaded.startTab)
        assertEquals("うごイラのみ", com.example.data.model.BookmarkSortOrder.UGOIRA_ONLY.label)

        prefs.resetAll()
    }

    @Test
    fun `clearLocalBookmarks removes previous account bookmark cache cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        val database = AppDatabase.getInstance(context)
        val repository = PixivRepository(context, authManager, database)

        repository.clearLocalBookmarks()
        val sampleIllust = MockIllustData.sampleIllusts.first()
        repository.toggleBookmark(sampleIllust.copy(isBookmarked = false))
        assertTrue(database.bookmarkDao().getAllBookmarks().first().isNotEmpty())

        repository.clearLocalBookmarks()
        val remaining = database.bookmarkDao().getAllBookmarks().first()
        assertTrue(remaining.isEmpty())
    }

    @Test
    fun `auth manager skips network refresh when current token already differs from failed token`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authManager = PixivAuthManager(context)
        authManager.isSessionLoaded.first { it }

        val user = com.example.data.model.PixivUser(
            id = 3003L,
            name = "TokenTester",
            account = "token_tester",
            avatarUrl = ""
        )
        authManager.saveAuthSession("fresh_token_123", "", user, bumpAuthVersion = false)

        // Already rotated token short-circuits without hitting OAuth network
        val resolved = authManager.refreshCurrentSessionIfStale("Bearer stale_old_token")
        assertEquals("Bearer fresh_token_123", resolved)

        // Empty refresh token fails gracefully without crashing
        val missingRefresh = authManager.refreshCurrentSessionIfStale("Bearer fresh_token_123")
        assertEquals(null, missingRefresh)

        authManager.logout()
    }
}



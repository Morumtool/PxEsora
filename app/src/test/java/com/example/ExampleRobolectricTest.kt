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
}

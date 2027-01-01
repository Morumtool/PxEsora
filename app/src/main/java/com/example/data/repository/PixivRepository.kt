package com.example.data.repository

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.AppDatabase
import com.example.data.local.LocalBookmarkEntity
import com.example.data.local.MutedIllustEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserFrequencyWeightEntity
import com.example.data.local.ViewingHistoryEntity
import com.example.data.model.AccountProfileStats
import com.example.data.model.AiFilter
import com.example.data.model.AspectRatioFilter
import com.example.data.model.Author
import com.example.data.model.BookmarkStatusFilter
import com.example.data.model.BookmarkTagItem
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.IllustComment
import com.example.data.model.IllustRegionClassifier
import com.example.data.model.IllustTypeFilter
import com.example.data.model.PageFilter
import com.example.data.model.PagedCommentsResult
import com.example.data.model.PagedResult
import com.example.data.model.PagedUserResult
import com.example.data.model.RankingMode
import com.example.data.model.RegionFilter
import com.example.data.model.SaveFilenameFormat
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.TagSuggestion
import com.example.data.model.TimeRangeFilter
import com.example.data.model.TrendingTag
import com.example.data.model.UserSearchResult
import com.example.data.network.MockIllustData
import com.example.data.network.PixivAuthManager
import com.example.data.network.PixivNetworkClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

private data class PendingBookmarkOp(
    val illustId: Long,
    val add: Boolean,
    val restrict: String,
    val tags: List<String> = emptyList(),
    val attempts: Int = 0
)

class PixivRepository(
    private val context: Context,
    private val authManager: PixivAuthManager,
    private val database: AppDatabase
) {
    private val muteDao = database.muteDao()
    private val historyDao = database.historyDao()
    private val bookmarkDao = database.bookmarkDao()
    private val searchHistoryDao = database.searchHistoryDao()

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingBookmarks = ConcurrentHashMap<Long, PendingBookmarkOp>()
    private val bookmarkTrigger = Channel<Unit>(Channel.CONFLATED)

    private val _bookmarkQueueCount = MutableStateFlow(0)
    val bookmarkQueueCount: StateFlow<Int> = _bookmarkQueueCount.asStateFlow()

    private val _bookmarkCooldownActive = MutableStateFlow(false)
    val bookmarkCooldownActive: StateFlow<Boolean> = _bookmarkCooldownActive.asStateFlow()

    @Volatile
    var rateLimitProtectionEnabled: Boolean = true

    @Volatile
    var saveFilenameFormat: SaveFilenameFormat = SaveFilenameFormat.ID_TITLE_AUTHOR

    val okHttpClient: OkHttpClient = PixivNetworkClient.okHttpClient

    // Observable mute states
    val mutedUsers: Flow<List<MutedUserEntity>> = muteDao.getAllMutedUsers()
    val mutedTags: Flow<List<MutedTagEntity>> = muteDao.getAllMutedTags()
    val mutedIllusts: Flow<List<MutedIllustEntity>> = muteDao.getAllMutedIllusts()
    val userFrequencyWeights: Flow<List<UserFrequencyWeightEntity>> = muteDao.getAllUserFrequencyWeights()
    val mutedUserIds: Flow<Set<Long>> = muteDao.observeMutedUserIds().map { it.toSet() }
    val mutedTagNames: Flow<Set<String>> = muteDao.observeMutedTagNames().map { it.toSet() }
    val mutedIllustIds: Flow<Set<Long>> = muteDao.observeMutedIllustIds().map { it.toSet() }
    val userFrequencyWeightMap: Flow<Map<Long, Int>> = muteDao.getAllUserFrequencyWeights()
        .map { list -> list.associate { it.userId to it.weightPercent.coerceIn(10, 100) } }

    // Viewing history, search history, and bookmarks
    val viewingHistory: Flow<List<ViewingHistoryEntity>> = historyDao.getViewingHistory()
    val searchHistory: Flow<List<SearchHistoryEntity>> = searchHistoryDao.getSearchHistory()
    val localBookmarks: Flow<List<LocalBookmarkEntity>> = bookmarkDao.getAllBookmarks()

    init {
        startBookmarkSyncWorker()
    }

    /**
     * Serialized, coalescing bookmark queue with spacing and 429/403 exponential backoff.
     * Prevents temporary Pixiv rate-limit blocks when users bookmark rapidly.
     */
    private fun startBookmarkSyncWorker() {
        syncScope.launch {
            var lastCallAt = 0L
            for (ignored in bookmarkTrigger) {
                while (pendingBookmarks.isNotEmpty()) {
                    val entry = pendingBookmarks.entries.firstOrNull() ?: break
                    val key = entry.key
                    val op = pendingBookmarks.remove(key) ?: continue
                    _bookmarkQueueCount.value = pendingBookmarks.size

                    if (!authManager.isUserLoggedIn()) {
                        continue
                    }

                    val minSpacingMs = if (rateLimitProtectionEnabled) 850L else 200L
                    val elapsed = System.currentTimeMillis() - lastCallAt
                    if (elapsed < minSpacingMs) {
                        delay(minSpacingMs - elapsed)
                    }

                    // If user toggled again while waiting, skip stale op
                    if (pendingBookmarks.containsKey(key)) continue

                    try {
                        val authHeader = authManager.getAuthHeader()
                        val response = if (op.add) {
                            PixivNetworkClient.apiService.addBookmark(
                                authHeader = authHeader,
                                illustId = op.illustId,
                                restrict = op.restrict,
                                tags = op.tags.takeIf { it.isNotEmpty() }
                            )
                        } else {
                            PixivNetworkClient.apiService.deleteBookmark(
                                authHeader = authHeader,
                                illustId = op.illustId
                            )
                        }
                        lastCallAt = System.currentTimeMillis()

                        if (response.code() == 429 || response.code() == 403) {
                            if (op.attempts < 3) {
                                _bookmarkCooldownActive.value = true
                                val backoffMs = when (op.attempts) {
                                    0 -> 2500L
                                    1 -> 5500L
                                    else -> 10000L
                                }
                                delay(backoffMs)
                                // Re-queue only if user hasn't superseded it
                                pendingBookmarks.putIfAbsent(key, op.copy(attempts = op.attempts + 1))
                                _bookmarkQueueCount.value = pendingBookmarks.size
                            }
                        } else {
                            _bookmarkCooldownActive.value = false
                        }
                    } catch (_: Exception) {
                        if (op.attempts < 2) {
                            delay(2000L)
                            pendingBookmarks.putIfAbsent(key, op.copy(attempts = op.attempts + 1))
                            _bookmarkQueueCount.value = pendingBookmarks.size
                        }
                    }
                }
                _bookmarkQueueCount.value = 0
                _bookmarkCooldownActive.value = false
            }
        }
    }

    private fun enqueueBookmarkSync(
        illustId: Long,
        add: Boolean,
        restrict: String,
        tags: List<String> = emptyList()
    ) {
        if (!authManager.isUserLoggedIn()) return
        pendingBookmarks[illustId] = PendingBookmarkOp(
            illustId = illustId,
            add = add,
            restrict = restrict,
            tags = tags
        )
        _bookmarkQueueCount.value = pendingBookmarks.size
        bookmarkTrigger.trySend(Unit)
    }

    fun clearPendingBookmarks() {
        pendingBookmarks.clear()
        _bookmarkQueueCount.value = 0
        _bookmarkCooldownActive.value = false
    }

    /**
     * Deterministic per-refresh-seed appearance probability check.
     * Prevents UI flickering while still lowering the author's appearance rate across refreshes.
     */
    fun shouldPassFrequencyWeight(
        illustId: Long,
        authorId: Long,
        userWeights: Map<Long, Int>,
        frequencySeed: Long
    ): Boolean {
        val weight = userWeights[authorId] ?: return true
        if (weight >= 100) return true
        if (weight <= 0) return false
        var hash = illustId xor (frequencySeed * 0x9E3779B97F4A7C15UL.toLong())
        hash = (hash xor (hash ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        hash = (hash xor (hash ushr 27)) * 0x94D049BB133111EBUL.toLong()
        hash = hash xor (hash ushr 31)
        val bucket = ((hash and Long.MAX_VALUE) % 100L).toInt()
        return bucket < weight
    }

    fun parsePixivDateMillis(createDate: String): Long? {
        val raw = createDate.trim()
        if (raw.isEmpty()) return null
        val normalizedIso = raw
            .replace(Regex("""Z$"""), "+0000")
            .replace(Regex("""([+-]\d{2}):(\d{2})$"""), "$1$2")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (!pattern.endsWith("Z")) {
                        timeZone = TimeZone.getTimeZone("Asia/Tokyo")
                    }
                }.parse(normalizedIso)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun matchesTimeRange(
        createDate: String,
        range: TimeRangeFilter,
        nowMillis: Long
    ): Boolean {
        if (range == TimeRangeFilter.ALL) return true
        val createdAt = parsePixivDateMillis(createDate) ?: return true
        val maxAgeMs = when (range) {
            TimeRangeFilter.ALL -> return true
            TimeRangeFilter.DAY -> 24L * 60L * 60L * 1000L
            TimeRangeFilter.WEEK -> 7L * 24L * 60L * 60L * 1000L
            TimeRangeFilter.MONTH -> 30L * 24L * 60L * 60L * 1000L
            TimeRangeFilter.YEAR -> 365L * 24L * 60L * 60L * 1000L
        }
        return (nowMillis - createdAt) <= maxAgeMs
    }

    /**
     * Core popularity sorting and multi-parameter filtering engine.
     */
    fun filterAndSort(
        list: List<Illust>,
        filter: FilterOptions,
        mutedIds: Set<Long>,
        mutedTags: Set<String>,
        bookmarkedIds: Set<Long> = emptySet(),
        preserveOriginalOrder: Boolean = false,
        mutedIllustIds: Set<Long> = emptySet(),
        userWeights: Map<Long, Int> = emptyMap(),
        applyUserFrequency: Boolean = true,
        frequencySeed: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Illust> {
        val filtered = list.filter { illust ->
            if (mutedIllustIds.contains(illust.id)) return@filter false
            if (mutedIds.contains(illust.author.id)) return@filter false
            if (applyUserFrequency && !shouldPassFrequencyWeight(illust.id, illust.author.id, userWeights, frequencySeed)) {
                return@filter false
            }
            if (illust.tags.any { tag -> mutedTags.contains(tag.name) }) return@filter false
            if (filter.negativeTags.any { negTag ->
                    illust.tags.any { it.name.contains(negTag, ignoreCase = true) }
                }) return@filter false
            if (illust.totalBookmarks < filter.minBookmarks) return@filter false
            if (illust.totalViews < filter.minViews) return@filter false

            when (filter.aspectRatio) {
                AspectRatioFilter.LANDSCAPE -> if (illust.aspectRatio <= 1.15f) return@filter false
                AspectRatioFilter.PORTRAIT -> if (illust.aspectRatio >= 0.85f) return@filter false
                AspectRatioFilter.SQUARE -> if (illust.aspectRatio < 0.85f || illust.aspectRatio > 1.15f) return@filter false
                AspectRatioFilter.ALL -> Unit
            }

            when (filter.illustType) {
                IllustTypeFilter.ILLUST -> if (illust.type != "illust") return@filter false
                IllustTypeFilter.MANGA -> if (illust.type != "manga") return@filter false
                IllustTypeFilter.UGOIRA -> if (illust.type != "ugoira") return@filter false
                IllustTypeFilter.ALL -> Unit
            }

            when (filter.pageFilter) {
                PageFilter.SINGLE_PAGE -> if (illust.pageCount > 1) return@filter false
                PageFilter.MULTI_PAGE -> if (illust.pageCount <= 1) return@filter false
                PageFilter.ALL -> Unit
            }

            when (filter.aiFilter) {
                AiFilter.HIDE_AI -> if (illust.isAi) return@filter false
                AiFilter.AI_ONLY -> if (!illust.isAi) return@filter false
                AiFilter.ALL -> Unit
            }

            if (filter.safeModeOnly && illust.isR18) return@filter false
            if (!IllustRegionClassifier.matches(illust, filter.regionFilter, filter.strictRegionFilter)) return@filter false
            if (!matchesTimeRange(illust.createDate, filter.timeRange, nowMillis)) return@filter false

            val isBookmarked = illust.isBookmarked || bookmarkedIds.contains(illust.id)
            when (filter.bookmarkStatus) {
                BookmarkStatusFilter.UNBOOKMARKED -> if (isBookmarked) return@filter false
                BookmarkStatusFilter.BOOKMARKED -> if (!isBookmarked) return@filter false
                BookmarkStatusFilter.ALL -> Unit
            }

            true
        }

        val withBookmarkFlags = filtered.map { illust ->
            if (!illust.isBookmarked && bookmarkedIds.contains(illust.id)) {
                illust.copy(isBookmarked = true)
            } else {
                illust
            }
        }

        if (preserveOriginalOrder) {
            return withBookmarkFlags
        }

        return when (filter.sortOrder) {
            SortOrder.POPULARITY_BOOKMARKS -> withBookmarkFlags.sortedByDescending { it.totalBookmarks }
            SortOrder.POPULARITY_LIKES -> withBookmarkFlags.sortedByDescending { it.totalLikes }
            SortOrder.NEWEST -> withBookmarkFlags.sortedByDescending { it.createDate }
            SortOrder.OLDEST -> withBookmarkFlags.sortedBy { it.createDate }
            SortOrder.BOOKMARK_RATE -> withBookmarkFlags.sortedByDescending { it.bookmarkRatePercent }
        }
    }

    private suspend fun collectWithRegionSupplement(
        initialRaw: List<Illust>,
        initialNextUrl: String?,
        authHeader: String,
        filter: FilterOptions,
        mutedIds: Set<Long>,
        mutedTags: Set<String>,
        bookmarkedIds: Set<Long>,
        mutedWorks: Set<Long>,
        weights: Map<Long, Int>,
        frequencySeed: Long,
        preserveOriginalOrder: Boolean = false,
        allowExtraPages: Boolean = true,
        minDesiredCount: Int = 10,
        maxExtraPages: Int = 2
    ): Pair<List<Illust>, String?> {
        val combinedRaw = initialRaw.toMutableList()
        val seenIds = initialRaw.map { it.id }.toMutableSet()
        var cursor = initialNextUrl

        var processed = filterAndSort(
            combinedRaw, filter, mutedIds, mutedTags, bookmarkedIds,
            preserveOriginalOrder = preserveOriginalOrder,
            mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
        )

        if (allowExtraPages && filter.regionFilter != RegionFilter.ALL && authHeader.isNotEmpty()) {
            var pagesFetched = 0
            while (processed.size < minDesiredCount && !cursor.isNullOrEmpty() && pagesFetched < maxExtraPages) {
                pagesFetched++
                val nextResp = runCatching {
                    PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = cursor!!)
                }.getOrNull() ?: break
                if (!nextResp.isSuccessful || nextResp.body() == null) break
                val nextBody = nextResp.body()!!
                nextBody.illusts.map { it.toDomain() }.forEach { item ->
                    if (seenIds.add(item.id)) {
                        combinedRaw.add(item)
                    }
                }
                cursor = nextBody.nextUrl
                processed = filterAndSort(
                    combinedRaw, filter, mutedIds, mutedTags, bookmarkedIds,
                    preserveOriginalOrder = preserveOriginalOrder,
                    mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
                )
            }
        }
        return processed to cursor
    }

    private suspend fun fetchR18Supplement(
        authHeader: String,
        mangaOnly: Boolean,
        preferWeekly: Boolean
    ): List<Illust> {
        if (authHeader.isEmpty()) return emptyList()
        val collected = mutableListOf<Illust>()
        val mode = when {
            mangaOnly && preferWeekly -> "week_r18_manga"
            mangaOnly -> "day_r18_manga"
            preferWeekly -> "week_r18"
            else -> "day_r18"
        }
        try {
            val rankRes = PixivNetworkClient.apiService.getRanking(
                authHeader = authHeader,
                mode = mode
            )
            if (rankRes.isSuccessful && rankRes.body() != null) {
                collected.addAll(rankRes.body()!!.illusts.map { it.toDomain() }.filter { it.isR18 })
            }
        } catch (_: Exception) {
        }

        if (collected.size < 6) {
            try {
                val query = if (mangaOnly) "R-18 漫画" else "R-18"
                val searchRes = PixivNetworkClient.apiService.searchIllust(
                    authHeader = authHeader,
                    word = query,
                    searchTarget = if (mangaOnly) "partial_match_for_tags" else "exact_match_for_tags",
                    sort = "date_desc",
                    offset = if (preferWeekly) 30 else null
                )
                if (searchRes.isSuccessful && searchRes.body() != null) {
                    val extra = searchRes.body()!!.illusts.map { it.toDomain() }.filter { it.isR18 }
                    val seen = collected.map { it.id }.toSet()
                    collected.addAll(extra.filterNot { seen.contains(it.id) })
                }
            } catch (_: Exception) {
            }
        }
        return collected
    }

    private fun interleaveR18Works(base: List<Illust>, r18Pool: List<Illust>): List<Illust> {
        if (r18Pool.isEmpty()) return base
        val seen = base.map { it.id }.toMutableSet()
        val extraR18 = r18Pool.filter { seen.add(it.id) }
        if (extraR18.isEmpty()) return base

        val merged = mutableListOf<Illust>()
        var rIdx = 0
        base.forEachIndexed { index, item ->
            merged.add(item)
            if ((index + 1) % 2 == 0 && rIdx < extraR18.size) {
                merged.add(extraR18[rIdx++])
            }
        }
        while (rIdx < extraR18.size) {
            merged.add(extraR18[rIdx++])
        }
        return merged
    }

    suspend fun getRecommendedIllusts(
        filter: FilterOptions,
        nextUrl: String? = null,
        frequencySeed: Long = 0L
    ): PagedResult = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        try {
            val (response, r18Extra) = coroutineScope {
                val r18Deferred = if (!filter.safeModeOnly && authHeader.isNotEmpty()) {
                    async {
                        fetchR18Supplement(
                            authHeader = authHeader,
                            mangaOnly = false,
                            preferWeekly = !nextUrl.isNullOrEmpty()
                        )
                    }
                } else {
                    null
                }
                val mainResp = when {
                    !nextUrl.isNullOrEmpty() && authHeader.isNotEmpty() -> {
                        PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
                    }
                    authHeader.isNotEmpty() -> {
                        PixivNetworkClient.apiService.getRecommended(authHeader = authHeader)
                    }
                    else -> {
                        PixivNetworkClient.apiService.getRanking(authHeader = "", mode = RankingMode.DAY.key)
                    }
                }
                mainResp to (r18Deferred?.await() ?: emptyList())
            }

            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val baseList = body.illusts.map { it.toDomain() }
                val rawList = if (!filter.safeModeOnly && baseList.count { it.isR18 } < 5) {
                    interleaveR18Works(baseList, r18Extra)
                } else {
                    baseList
                }
                val (processed, effectiveNextUrl) = collectWithRegionSupplement(
                    initialRaw = rawList,
                    initialNextUrl = body.nextUrl,
                    authHeader = authHeader,
                    filter = filter,
                    mutedIds = mutedIds,
                    mutedTags = mutedTags,
                    bookmarkedIds = bookmarkedIds,
                    mutedWorks = mutedWorks,
                    weights = weights,
                    frequencySeed = frequencySeed,
                    allowExtraPages = true,
                    minDesiredCount = if (nextUrl == null) 12 else 4,
                    maxExtraPages = if (nextUrl == null) 3 else 2
                )
                return@withContext PagedResult(processed, effectiveNextUrl, isDemo = false)
            } else if (r18Extra.isNotEmpty()) {
                val processed = filterAndSort(
                    r18Extra, filter, mutedIds, mutedTags, bookmarkedIds,
                    mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
                )
                return@withContext PagedResult(processed, null, isDemo = false)
            }
        } catch (_: Exception) {
        }

        val fallback = if (nextUrl == null) {
            filterAndSort(
                MockIllustData.sampleIllusts, filter, mutedIds, mutedTags, bookmarkedIds,
                mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
            )
        } else {
            emptyList()
        }
        PagedResult(fallback, null, isDemo = true)
    }

    /**
     * Get Recommended Manga (マンガタブ) from real Pixiv API
     */
    suspend fun getMangaRecommended(
        filter: FilterOptions,
        nextUrl: String? = null,
        frequencySeed: Long = 0L
    ): PagedResult = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        try {
            val (response, r18Extra) = coroutineScope {
                val r18Deferred = if (!filter.safeModeOnly && authHeader.isNotEmpty()) {
                    async {
                        fetchR18Supplement(
                            authHeader = authHeader,
                            mangaOnly = true,
                            preferWeekly = !nextUrl.isNullOrEmpty()
                        )
                    }
                } else {
                    null
                }
                val mainResp = when {
                    !nextUrl.isNullOrEmpty() && authHeader.isNotEmpty() -> {
                        PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
                    }
                    authHeader.isNotEmpty() -> {
                        PixivNetworkClient.apiService.getMangaRecommended(authHeader = authHeader)
                    }
                    else -> {
                        PixivNetworkClient.apiService.getRanking(authHeader = "", mode = RankingMode.DAY_MANGA.key)
                    }
                }
                mainResp to (r18Deferred?.await() ?: emptyList())
            }

            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val baseList = body.illusts.map { it.toDomain() }
                val rawList = if (!filter.safeModeOnly && baseList.count { it.isR18 } < 5) {
                    interleaveR18Works(baseList, r18Extra)
                } else {
                    baseList
                }
                val (processed, effectiveNextUrl) = collectWithRegionSupplement(
                    initialRaw = rawList,
                    initialNextUrl = body.nextUrl,
                    authHeader = authHeader,
                    filter = filter.copy(illustType = IllustTypeFilter.ALL),
                    mutedIds = mutedIds,
                    mutedTags = mutedTags,
                    bookmarkedIds = bookmarkedIds,
                    mutedWorks = mutedWorks,
                    weights = weights,
                    frequencySeed = frequencySeed,
                    allowExtraPages = true,
                    minDesiredCount = if (nextUrl == null) 12 else 4,
                    maxExtraPages = if (nextUrl == null) 3 else 2
                )
                return@withContext PagedResult(processed, effectiveNextUrl, isDemo = false)
            } else if (r18Extra.isNotEmpty()) {
                val processed = filterAndSort(
                    r18Extra,
                    filter.copy(illustType = IllustTypeFilter.ALL),
                    mutedIds,
                    mutedTags,
                    bookmarkedIds,
                    mutedIllustIds = mutedWorks,
                    userWeights = weights,
                    frequencySeed = frequencySeed
                )
                return@withContext PagedResult(processed, null, isDemo = false)
            }
        } catch (_: Exception) {
        }

        val fallback = if (nextUrl == null) {
            val mangaOrMulti = MockIllustData.sampleIllusts.filter { it.type == "manga" || it.pageCount > 1 }
            filterAndSort(
                mangaOrMulti.ifEmpty { MockIllustData.sampleIllusts },
                filter.copy(illustType = IllustTypeFilter.ALL),
                mutedIds,
                mutedTags,
                bookmarkedIds,
                mutedIllustIds = mutedWorks,
                userWeights = weights,
                frequencySeed = frequencySeed
            )
        } else {
            emptyList()
        }
        PagedResult(fallback, null, isDemo = true)
    }

    suspend fun getFollowIllusts(
        filter: FilterOptions,
        restrict: String = "all",
        nextUrl: String? = null,
        frequencySeed: Long = 0L
    ): PagedResult = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isEmpty()) {
            return@withContext PagedResult(emptyList(), null, isDemo = true)
        }

        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()

        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getFollowIllusts(authHeader = authHeader, restrict = restrict)
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val rawList = body.illusts.map { it.toDomain() }
                val (processed, effectiveNextUrl) = collectWithRegionSupplement(
                    initialRaw = rawList,
                    initialNextUrl = body.nextUrl,
                    authHeader = authHeader,
                    filter = filter,
                    mutedIds = mutedIds,
                    mutedTags = mutedTags,
                    bookmarkedIds = bookmarkedIds,
                    mutedWorks = mutedWorks,
                    weights = weights,
                    frequencySeed = frequencySeed,
                    allowExtraPages = true,
                    minDesiredCount = if (nextUrl == null) 12 else 4,
                    maxExtraPages = if (nextUrl == null) 3 else 2
                )
                return@withContext PagedResult(processed, effectiveNextUrl, isDemo = false)
            }
        } catch (_: Exception) {
        }
        PagedResult(emptyList(), null, isDemo = true)
    }

    suspend fun getRankings(
        mode: RankingMode,
        filter: FilterOptions,
        date: String? = null,
        nextUrl: String? = null,
        frequencySeed: Long = 0L
    ): PagedResult = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getRanking(
                    authHeader = authHeader,
                    mode = mode.key,
                    date = date?.takeIf { it.isNotBlank() }
                )
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val rawList = body.illusts.map { it.toDomain() }
                val (processed, effectiveNextUrl) = collectWithRegionSupplement(
                    initialRaw = rawList,
                    initialNextUrl = body.nextUrl,
                    authHeader = authHeader,
                    filter = filter,
                    mutedIds = mutedIds,
                    mutedTags = mutedTags,
                    bookmarkedIds = bookmarkedIds,
                    mutedWorks = mutedWorks,
                    weights = weights,
                    frequencySeed = frequencySeed,
                    preserveOriginalOrder = true,
                    allowExtraPages = true,
                    minDesiredCount = if (nextUrl == null) 12 else 4,
                    maxExtraPages = if (nextUrl == null) 3 else 2
                )
                return@withContext PagedResult(processed, effectiveNextUrl, isDemo = false)
            }
        } catch (_: Exception) {
        }

        val fallback = if (nextUrl == null) {
            filterAndSort(
                MockIllustData.sampleIllusts, filter, mutedIds, mutedTags, bookmarkedIds,
                mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
            )
        } else {
            emptyList()
        }
        PagedResult(fallback, null, isDemo = true)
    }

    /**
     * Fetch Trending Tags (注目のタグ) from Pixiv API
     */
    suspend fun getTrendingTags(): List<TrendingTag> = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isNotEmpty()) {
            try {
                val response = PixivNetworkClient.apiService.getTrendingTags(authHeader = authHeader)
                if (response.isSuccessful && response.body() != null) {
                    val tags = response.body()!!.trendTags.map { dto ->
                        TrendingTag(
                            tag = dto.tag,
                            translatedName = dto.translatedName,
                            illust = dto.illust?.toDomain()
                        )
                    }
                    if (tags.isNotEmpty()) return@withContext tags
                }
            } catch (_: Exception) {
            }
        }

        // Local fallback derived from sample works when offline / guest
        MockIllustData.sampleIllusts
            .flatMap { illust -> illust.tags.map { it.name to illust } }
            .groupBy { it.first }
            .entries
            .sortedByDescending { it.value.size }
            .take(12)
            .map { (tagName, pairs) ->
                TrendingTag(tag = tagName, translatedName = null, illust = pairs.first().second)
            }
    }

    /**
     * Fetch Tag Autocomplete suggestions (タグ補完) from Pixiv API
     */
    suspend fun getTagSuggestions(word: String): List<TagSuggestion> = withContext(Dispatchers.IO) {
        val clean = word.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val authHeader = authManager.getAuthHeader()

        if (authHeader.isNotEmpty()) {
            try {
                val response = PixivNetworkClient.apiService.getSearchAutocomplete(
                    authHeader = authHeader,
                    word = clean
                )
                if (response.isSuccessful && response.body() != null) {
                    return@withContext response.body()!!.tags.map {
                        TagSuggestion(name = it.name, translatedName = it.translatedName)
                    }.take(12)
                }
            } catch (_: Exception) {
            }
        }

        MockIllustData.sampleIllusts
            .flatMap { it.tags }
            .distinctBy { it.name }
            .filter { it.name.contains(clean, ignoreCase = true) }
            .map { TagSuggestion(name = it.name, translatedName = it.translatedName) }
            .take(8)
    }

    /**
     * Fetch a single artwork by numeric Pixiv ID (ID検索)
     */
    suspend fun getIllustById(illustId: Long): Illust? = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()

        if (authHeader.isNotEmpty()) {
            try {
                val response = PixivNetworkClient.apiService.getIllustDetail(
                    authHeader = authHeader,
                    illustId = illustId
                )
                if (response.isSuccessful && response.body()?.illust != null) {
                    val item = response.body()!!.illust!!.toDomain()
                    return@withContext if (bookmarkedIds.contains(item.id)) item.copy(isBookmarked = true) else item
                }
            } catch (_: Exception) {
            }
        }

        MockIllustData.sampleIllusts.find { it.id == illustId }
    }

    /**
     * Fetch user profile info by numeric Pixiv user ID
     */
    suspend fun getUserById(userId: Long): Author? = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isNotEmpty()) {
            try {
                val response = PixivNetworkClient.apiService.getUserDetail(
                    authHeader = authHeader,
                    userId = userId
                )
                val userDto = response.body()?.user
                if (response.isSuccessful && userDto != null) {
                    return@withContext Author(
                        id = userDto.id,
                        name = userDto.name,
                        account = userDto.account,
                        avatarUrl = userDto.profileImageUrls?.medium
                            ?: userDto.profileImageUrls?.squareMedium
                            ?: "https://s.pximg.net/common/images/no_profile.png",
                        isFollowed = userDto.isFollowed
                    )
                }
            } catch (_: Exception) {
            }
        }
        MockIllustData.sampleIllusts.map { it.author }.find { it.id == userId }
    }

    /**
     * Search Pixiv Users (ユーザー検索)
     */
    suspend fun searchUsers(
        query: String,
        nextUrl: String? = null
    ): PagedUserResult = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val authHeader = authManager.getAuthHeader()
        val cleanQuery = query.trim()

        if (authHeader.isNotEmpty()) {
            try {
                val response = if (!nextUrl.isNullOrEmpty()) {
                    PixivNetworkClient.apiService.getNextUserPage(authHeader = authHeader, nextUrl = nextUrl)
                } else {
                    PixivNetworkClient.apiService.searchUsers(authHeader = authHeader, word = cleanQuery)
                }
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    val users = body.userPreviews
                        .filterNot { mutedIds.contains(it.user.id) }
                        .map { preview ->
                            val u = preview.user
                            UserSearchResult(
                                author = Author(
                                    id = u.id,
                                    name = u.name,
                                    account = u.account,
                                    avatarUrl = u.profileImageUrls?.medium
                                        ?: u.profileImageUrls?.squareMedium
                                        ?: "https://s.pximg.net/common/images/no_profile.png",
                                    isFollowed = u.isFollowed
                                ),
                                previewIllusts = preview.illusts.map { it.toDomain() }.take(3)
                            )
                        }
                    if (nextUrl == null && cleanQuery.isNotEmpty()) {
                        searchHistoryDao.insertOrUpdate(
                            SearchHistoryEntity(
                                keyword = cleanQuery,
                                previewImageUrl = users.firstOrNull()?.previewIllusts?.firstOrNull()?.mediumUrl
                                    ?: users.firstOrNull()?.author?.avatarUrl ?: "",
                                resultCount = users.size,
                                searchTarget = "user",
                                searchedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    return@withContext PagedUserResult(users, body.nextUrl, isDemo = false)
                }
            } catch (_: Exception) {
            }
        }

        // Local fallback when guest/offline
        val fallbackUsers = MockIllustData.sampleIllusts
            .groupBy { it.author.id }
            .filter { (_, works) ->
                val a = works.first().author
                !mutedIds.contains(a.id) && (cleanQuery.isEmpty() ||
                    a.name.contains(cleanQuery, ignoreCase = true) ||
                    a.account.contains(cleanQuery, ignoreCase = true))
            }
            .map { (_, works) ->
                UserSearchResult(
                    author = works.first().author,
                    previewIllusts = works.take(3)
                )
            }
        PagedUserResult(fallbackUsers, null, isDemo = true)
    }

    /**
     * Real multi-page popularity sort search. Supports manga-only and title-only prioritization.
     */
    suspend fun searchIllusts(
        query: String,
        filter: FilterOptions,
        searchTarget: SearchTarget = SearchTarget.PARTIAL_TAGS,
        mangaOnly: Boolean = false,
        titlePriority: Boolean = false,
        pageBatchLimit: Int = 3,
        nextUrl: String? = null,
        frequencySeed: Long = 0L,
        onProgress: suspend (currentCount: Int, totalEstimated: Int) -> Unit = { _, _ -> }
    ): PagedResult = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        val cleanQuery = query.trim()
        val effectiveWord = when {
            cleanQuery.isNotEmpty() -> cleanQuery
            mangaOnly -> "漫画"
            else -> "オリジナル"
        }

        val effectiveFilter = if (mangaOnly) {
            filter.copy(illustType = IllustTypeFilter.MANGA)
        } else {
            filter
        }

        val collectedWorks = mutableListOf<Illust>()
        val seenIds = mutableSetOf<Long>()
        var lastNextUrl: String? = null
        var isDemo = false

        try {
            if (!nextUrl.isNullOrEmpty()) {
                val response = PixivNetworkClient.apiService.getNextIllustPage(
                    authHeader = authHeader,
                    nextUrl = nextUrl
                )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    collectedWorks.addAll(body.illusts.map { it.toDomain() })
                    lastNextUrl = body.nextUrl
                }
            } else {
                var cursorUrl: String? = null
                for (page in 0 until pageBatchLimit) {
                    val response = if (page == 0) {
                        PixivNetworkClient.apiService.searchIllust(
                            authHeader = authHeader,
                            word = effectiveWord,
                            searchTarget = searchTarget.key,
                            sort = "date_desc",
                            offset = 0
                        )
                    } else if (!cursorUrl.isNullOrEmpty()) {
                        PixivNetworkClient.apiService.getNextIllustPage(
                            authHeader = authHeader,
                            nextUrl = cursorUrl
                        )
                    } else {
                        break
                    }

                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        val batch = body.illusts.map { it.toDomain() }
                        for (item in batch) {
                            if (seenIds.add(item.id)) {
                                collectedWorks.add(item)
                            }
                        }
                        cursorUrl = body.nextUrl
                        lastNextUrl = body.nextUrl
                        onProgress(collectedWorks.size, (page + 1) * 30)
                        if (cursorUrl.isNullOrEmpty()) break
                    } else {
                        break
                    }
                }
            }
        } catch (_: Exception) {
        }

        if (collectedWorks.isEmpty() && nextUrl == null) {
            isDemo = true
            val matching = MockIllustData.sampleIllusts.filter { illust ->
                cleanQuery.isEmpty() ||
                    illust.title.contains(cleanQuery, ignoreCase = true) ||
                    illust.tags.any { it.name.contains(cleanQuery, ignoreCase = true) } ||
                    illust.author.name.contains(cleanQuery, ignoreCase = true)
            }
            collectedWorks.addAll(matching)
        }

        val titleFiltered = if (titlePriority && cleanQuery.isNotEmpty()) {
            val exactMatches = collectedWorks.filter { it.title.contains(cleanQuery, ignoreCase = true) }
            if (exactMatches.isNotEmpty()) exactMatches else collectedWorks
        } else {
            collectedWorks
        }

        val sorted = filterAndSort(
            titleFiltered, effectiveFilter, mutedIds, mutedTags, bookmarkedIds,
            mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
        )

        if (nextUrl == null && cleanQuery.isNotEmpty()) {
            searchHistoryDao.insertOrUpdate(
                SearchHistoryEntity(
                    keyword = cleanQuery,
                    previewImageUrl = sorted.firstOrNull()?.mediumUrl ?: "",
                    resultCount = sorted.size,
                    searchTarget = if (mangaOnly) "manga" else if (titlePriority) "title" else searchTarget.key,
                    searchedAt = System.currentTimeMillis()
                )
            )
        }

        PagedResult(sorted, lastNextUrl, isDemo = isDemo)
    }

    /**
     * Fetches raw paged user works (illust or manga) so the Author Detail screen can
     * search tags, filter, sort, and paginate across the creator's entire portfolio locally.
     */
    suspend fun getUserIllustsPaged(
        userId: Long,
        type: String = "illust",
        nextUrl: String? = null
    ): PagedResult = withContext(Dispatchers.IO) {
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        if (authHeader.isNotEmpty()) {
            try {
                val response = if (!nextUrl.isNullOrEmpty()) {
                    PixivNetworkClient.apiService.getNextIllustPage(
                        authHeader = authHeader,
                        nextUrl = nextUrl
                    )
                } else {
                    PixivNetworkClient.apiService.getUserIllusts(
                        authHeader = authHeader,
                        userId = userId,
                        type = type
                    )
                }
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    val items = body.illusts.map { dto ->
                        val item = dto.toDomain()
                        if (bookmarkedIds.contains(item.id)) item.copy(isBookmarked = true) else item
                    }
                    return@withContext PagedResult(items, body.nextUrl, isDemo = false)
                }
            } catch (_: Exception) {
            }
        }

        val fallback = if (nextUrl == null) {
            MockIllustData.sampleIllusts.filter {
                it.author.id == userId && (type == "all" || (type == "manga" && it.type == "manga") || (type == "illust" && it.type != "manga"))
            }
        } else {
            emptyList()
        }
        PagedResult(fallback, null, isDemo = true)
    }

    suspend fun getUserIllusts(userId: Long, filter: FilterOptions): List<Illust> = withContext(Dispatchers.IO) {
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val page = getUserIllustsPaged(userId, "illust", null)
        // Intentionally ignore author mute & frequency weight when viewing that author directly
        filterAndSort(
            page.illusts, filter, emptySet(), mutedTags, bookmarkedIds,
            mutedIllustIds = mutedWorks, applyUserFrequency = false
        )
    }

    suspend fun getRelatedIllusts(
        illustId: Long,
        filter: FilterOptions,
        frequencySeed: Long = 0L
    ): List<Illust> = withContext(Dispatchers.IO) {
        val mutedIds = mutedUserIds.first()
        val mutedTags = mutedTagNames.first()
        val mutedWorks = mutedIllustIds.first()
        val weights = userFrequencyWeightMap.first()
        val bookmarkedIds = bookmarkDao.getAllBookmarks().first().map { it.illustId }.toSet()
        val authHeader = authManager.getAuthHeader()

        if (authHeader.isNotEmpty()) {
            try {
                val response = PixivNetworkClient.apiService.getRelatedIllusts(
                    authHeader = authHeader,
                    illustId = illustId
                )
                if (response.isSuccessful && response.body() != null) {
                    val raw = response.body()!!.illusts.map { it.toDomain() }
                    return@withContext filterAndSort(
                        raw, filter, mutedIds, mutedTags, bookmarkedIds,
                        mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
                    ).take(12)
                }
            } catch (_: Exception) {
            }
        }

        val fallback = MockIllustData.sampleIllusts.filter { it.id != illustId }
        filterAndSort(
            fallback, filter, mutedIds, mutedTags, bookmarkedIds,
            mutedIllustIds = mutedWorks, userWeights = weights, frequencySeed = frequencySeed
        ).take(6)
    }

    suspend fun getIllustComments(
        illustId: Long,
        nextUrl: String? = null
    ): PagedCommentsResult = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isEmpty()) {
            return@withContext PagedCommentsResult(emptyList(), null)
        }
        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextCommentsPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getIllustComments(authHeader = authHeader, illustId = illustId)
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val list = body.comments.map { dto ->
                    IllustComment(
                        id = dto.id,
                        comment = dto.comment,
                        date = dto.date,
                        author = Author(
                            id = dto.user.id,
                            name = dto.user.name,
                            account = dto.user.account,
                            avatarUrl = dto.user.profileImageUrls?.medium
                                ?: dto.user.profileImageUrls?.squareMedium
                                ?: "https://s.pximg.net/common/images/no_profile.png",
                            isFollowed = dto.user.isFollowed
                        ),
                        stampUrl = dto.stamp?.stampUrl,
                        hasReplies = dto.hasReplies
                    )
                }
                return@withContext PagedCommentsResult(list, body.nextUrl)
            }
        } catch (_: Exception) {
        }
        PagedCommentsResult(emptyList(), null)
    }

    suspend fun getUserBookmarks(
        restrict: String = "public",
        tag: String? = null,
        nextUrl: String? = null
    ): PagedResult = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        val userId = authManager.getCurrentUserId()
        if (authHeader.isEmpty() || userId <= 0L) {
            return@withContext PagedResult(emptyList(), null, isDemo = true)
        }

        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getUserBookmarks(
                    authHeader = authHeader,
                    userId = userId,
                    restrict = restrict,
                    tag = tag?.takeIf { it.isNotBlank() }
                )
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val items = body.illusts.map { it.toDomain().copy(isBookmarked = true) }
                // Cache into local Room bookmark table so feeds & offline view reflect account bookmarks
                if (nextUrl == null && tag.isNullOrBlank()) {
                    val isPrivate = restrict == "private"
                    items.forEach { illust ->
                        bookmarkDao.insertBookmark(
                            LocalBookmarkEntity(
                                illustId = illust.id,
                                title = illust.title,
                                authorId = illust.author.id,
                                authorName = illust.author.name,
                                thumbnailUrl = illust.mediumUrl,
                                totalBookmarks = illust.totalBookmarks,
                                collectionTag = if (isPrivate) "非公開" else "pixiv同期",
                                isPrivate = isPrivate
                            )
                        )
                    }
                }
                return@withContext PagedResult(items, body.nextUrl, isDemo = false)
            }
        } catch (_: Exception) {
        }
        PagedResult(emptyList(), null, isDemo = true)
    }

    /**
     * Fetch user's custom bookmark tags from logged-in Pixiv account
     */
    suspend fun getAccountBookmarkTags(restrict: String = "public"): List<BookmarkTagItem> = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        val userId = authManager.getCurrentUserId()
        if (authHeader.isEmpty() || userId <= 0L) return@withContext emptyList()
        try {
            val response = PixivNetworkClient.apiService.getUserBookmarkTags(
                authHeader = authHeader,
                userId = userId,
                restrict = restrict
            )
            if (response.isSuccessful && response.body() != null) {
                return@withContext response.body()!!.bookmarkTags.map {
                    BookmarkTagItem(name = it.name, count = it.count)
                }
            }
        } catch (_: Exception) {
        }
        emptyList()
    }

    /**
     * Fetch browsing history from logged-in Pixiv account (v1/user/browsing-history/illusts)
     */
    suspend fun getAccountBrowsingHistory(nextUrl: String? = null): PagedResult = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isEmpty()) return@withContext PagedResult(emptyList(), null, isDemo = true)
        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextIllustPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getBrowsingHistory(authHeader = authHeader)
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val items = body.illusts.map { it.toDomain() }
                return@withContext PagedResult(items, body.nextUrl, isDemo = false)
            }
        } catch (_: Exception) {
        }
        PagedResult(emptyList(), null, isDemo = true)
    }

    /**
     * Fetch following creators from logged-in Pixiv account (public / private)
     */
    suspend fun getUserFollowing(restrict: String = "public", nextUrl: String? = null): PagedUserResult = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        val userId = authManager.getCurrentUserId()
        if (authHeader.isEmpty() || userId <= 0L) return@withContext PagedUserResult(emptyList(), null, isDemo = true)
        try {
            val response = if (!nextUrl.isNullOrEmpty()) {
                PixivNetworkClient.apiService.getNextUserPage(authHeader = authHeader, nextUrl = nextUrl)
            } else {
                PixivNetworkClient.apiService.getUserFollowing(
                    authHeader = authHeader,
                    userId = userId,
                    restrict = restrict
                )
            }
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val users = body.userPreviews.map { preview ->
                    val u = preview.user
                    UserSearchResult(
                        author = Author(
                            id = u.id,
                            name = u.name,
                            account = u.account,
                            avatarUrl = u.profileImageUrls?.medium
                                ?: u.profileImageUrls?.squareMedium
                                ?: "https://s.pximg.net/common/images/no_profile.png",
                            isFollowed = true
                        ),
                        previewIllusts = preview.illusts.map { it.toDomain() }.take(3)
                    )
                }
                return@withContext PagedUserResult(users, body.nextUrl, isDemo = false)
            }
        } catch (_: Exception) {
        }
        PagedUserResult(emptyList(), null, isDemo = true)
    }

    /**
     * Fetch profile stats for the logged-in account (illusts, manga, following, public bookmarks)
     */
    suspend fun getAccountProfileStats(userId: Long): AccountProfileStats? = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isEmpty() || userId <= 0L) return@withContext null
        try {
            val response = PixivNetworkClient.apiService.getUserDetail(authHeader = authHeader, userId = userId)
            val profile = response.body()?.profile
            if (response.isSuccessful && profile != null) {
                return@withContext AccountProfileStats(
                    totalIllusts = profile.totalIllusts,
                    totalManga = profile.totalManga,
                    totalFollowUsers = profile.totalFollowUsers,
                    totalPublicBookmarks = profile.totalIllustBookmarksPublic,
                    comment = profile.comment ?: ""
                )
            }
        } catch (_: Exception) {
        }
        null
    }

    /**
     * Pull muted users and tags from the logged-in Pixiv account and merge into local unlimited mute DB
     */
    suspend fun syncAccountMuteList(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authHeader.isEmpty()) return@withContext 0 to 0
        try {
            val response = PixivNetworkClient.apiService.getMuteList(authHeader = authHeader)
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val users = (body.mutedUsers + body.muteUsers).mapNotNull { it.user }.distinctBy { it.id }
                val tags = (body.mutedTags + body.muteTags).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                users.forEach { u ->
                    muteDao.insertMutedUser(
                        MutedUserEntity(
                            userId = u.id,
                            userName = u.name,
                            userAccount = u.account,
                            avatarUrl = u.profileImageUrls?.medium
                                ?: u.profileImageUrls?.squareMedium
                                ?: "https://s.pximg.net/common/images/no_profile.png"
                        )
                    )
                }
                tags.forEach { tag ->
                    muteDao.insertMutedTag(MutedTagEntity(tagName = tag))
                }
                return@withContext users.size to tags.size
            }
        } catch (_: Exception) {
        }
        0 to 0
    }

    // --- Follow / Unfollow API ---
    suspend fun setFollowAuthor(authorId: Long, follow: Boolean): Boolean = withContext(Dispatchers.IO) {
        val authHeader = authManager.getAuthHeader()
        if (authManager.isUserLoggedIn()) {
            try {
                if (follow) {
                    PixivNetworkClient.apiService.followUser(authHeader, authorId)
                } else {
                    PixivNetworkClient.apiService.unfollowUser(authHeader, authorId)
                }
            } catch (_: Exception) {
            }
        }
        follow
    }

    // --- Unlimited Mute Actions ---
    suspend fun muteUser(author: Author) = withContext(Dispatchers.IO) {
        muteDao.insertMutedUser(
            MutedUserEntity(
                userId = author.id,
                userName = author.name,
                userAccount = author.account,
                avatarUrl = author.avatarUrl
            )
        )
    }

    suspend fun unmuteUser(userId: Long) = withContext(Dispatchers.IO) {
        muteDao.deleteMutedUser(userId)
    }

    suspend fun muteTag(tagName: String) = withContext(Dispatchers.IO) {
        muteDao.insertMutedTag(MutedTagEntity(tagName = tagName.trim()))
    }

    suspend fun unmuteTag(tagName: String) = withContext(Dispatchers.IO) {
        muteDao.deleteMutedTag(tagName.trim())
    }

    suspend fun clearAllMutes() = withContext(Dispatchers.IO) {
        muteDao.clearAllMutedUsers()
        muteDao.clearAllMutedTags()
        muteDao.clearAllMutedIllusts()
        muteDao.clearAllUserFrequencyWeights()
    }

    // --- Per-Illust Mute ---
    suspend fun muteIllust(illust: Illust) = withContext(Dispatchers.IO) {
        muteDao.insertMutedIllust(
            MutedIllustEntity(
                illustId = illust.id,
                title = illust.title,
                authorId = illust.author.id,
                authorName = illust.author.name,
                thumbnailUrl = illust.mediumUrl
            )
        )
    }

    suspend fun unmuteIllust(illustId: Long) = withContext(Dispatchers.IO) {
        muteDao.deleteMutedIllust(illustId)
    }

    suspend fun clearAllMutedIllusts() = withContext(Dispatchers.IO) {
        muteDao.clearAllMutedIllusts()
    }

    // --- Per-Author Frequency Reduction (10..100%) ---
    suspend fun setUserFrequencyWeight(author: Author, weightPercent: Int) = withContext(Dispatchers.IO) {
        val clamped = weightPercent.coerceIn(10, 100)
        if (clamped >= 100) {
            muteDao.deleteUserFrequencyWeight(author.id)
        } else {
            muteDao.insertUserFrequencyWeight(
                UserFrequencyWeightEntity(
                    userId = author.id,
                    userName = author.name,
                    userAccount = author.account,
                    avatarUrl = author.avatarUrl,
                    weightPercent = clamped,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeUserFrequencyWeight(userId: Long) = withContext(Dispatchers.IO) {
        muteDao.deleteUserFrequencyWeight(userId)
    }

    suspend fun clearAllUserFrequencyWeights() = withContext(Dispatchers.IO) {
        muteDao.clearAllUserFrequencyWeights()
    }

    // --- Bookmarking Actions (Optimistic local + Rate-limit-protected sync queue) ---
    suspend fun toggleBookmark(
        illust: Illust,
        collectionTag: String = "お気に入り",
        isPrivate: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        val currentBookmarked = illust.isBookmarked || bookmarkDao.isBookmarked(illust.id).first()

        if (currentBookmarked) {
            bookmarkDao.removeBookmark(illust.id)
            enqueueBookmarkSync(illust.id, add = false, restrict = "public")
            false
        } else {
            bookmarkDao.insertBookmark(
                LocalBookmarkEntity(
                    illustId = illust.id,
                    title = illust.title,
                    authorId = illust.author.id,
                    authorName = illust.author.name,
                    thumbnailUrl = illust.mediumUrl,
                    totalBookmarks = illust.totalBookmarks,
                    collectionTag = if (isPrivate) "非公開" else collectionTag,
                    isPrivate = isPrivate
                )
            )
            enqueueBookmarkSync(illust.id, add = true, restrict = if (isPrivate) "private" else "public")
            true
        }
    }

    suspend fun addPrivateBookmark(illust: Illust): Boolean = withContext(Dispatchers.IO) {
        bookmarkDao.insertBookmark(
            LocalBookmarkEntity(
                illustId = illust.id,
                title = illust.title,
                authorId = illust.author.id,
                authorName = illust.author.name,
                thumbnailUrl = illust.mediumUrl,
                totalBookmarks = illust.totalBookmarks,
                collectionTag = "非公開",
                isPrivate = true
            )
        )
        enqueueBookmarkSync(illust.id, add = true, restrict = "private")
        true
    }

    suspend fun addBookmarkWithTags(
        illust: Illust,
        isPrivate: Boolean,
        tags: List<String>
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
        val primaryTag = cleanTags.firstOrNull() ?: if (isPrivate) "非公開" else "お気に入り"
        bookmarkDao.insertBookmark(
            LocalBookmarkEntity(
                illustId = illust.id,
                title = illust.title,
                authorId = illust.author.id,
                authorName = illust.author.name,
                thumbnailUrl = illust.mediumUrl,
                totalBookmarks = illust.totalBookmarks,
                collectionTag = primaryTag,
                isPrivate = isPrivate
            )
        )
        enqueueBookmarkSync(
            illustId = illust.id,
            add = true,
            restrict = if (isPrivate) "private" else "public",
            tags = cleanTags
        )
        true
    }

    suspend fun removeBookmark(illust: Illust): Boolean = withContext(Dispatchers.IO) {
        bookmarkDao.removeBookmark(illust.id)
        enqueueBookmarkSync(illust.id, add = false, restrict = "public")
        false
    }

    suspend fun clearLocalBookmarks() = withContext(Dispatchers.IO) {
        bookmarkDao.clearAllBookmarks()
    }

    // --- Search History ---
    suspend fun deleteSearchHistory(keyword: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.deleteByKeyword(keyword)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
    }

    // --- Viewing History ---
    suspend fun recordHistory(illust: Illust) = withContext(Dispatchers.IO) {
        historyDao.insertOrUpdateHistory(
            ViewingHistoryEntity(
                illustId = illust.id,
                title = illust.title,
                authorId = illust.author.id,
                authorName = illust.author.name,
                authorAvatarUrl = illust.author.avatarUrl,
                thumbnailUrl = illust.mediumUrl,
                totalBookmarks = illust.totalBookmarks,
                totalViews = illust.totalViews,
                pageCount = illust.pageCount,
                viewedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        historyDao.clearAllHistory()
    }

    suspend fun deleteHistoryItem(illustId: Long) = withContext(Dispatchers.IO) {
        historyDao.deleteHistoryItem(illustId)
    }

    // --- Image Download & Batch Download & Wallpaper ---
    suspend fun downloadOriginalImage(illust: Illust, pageIndex: Int = 0): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val targetUrl = if (illust.pages.isNotEmpty() && pageIndex < illust.pages.size) {
                illust.pages[pageIndex].originalUrl.ifEmpty { illust.pages[pageIndex].largeUrl }
            } else {
                illust.originalUrl.ifEmpty { illust.largeUrl }
            }

            val request = Request.Builder().url(targetUrl).build()
            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("画像ダウンロードに失敗しました: HTTP ${response.code}"))
            }

            val bytes = response.body?.bytes() ?: return@withContext Result.failure(Exception("画像データが空です"))
            val cleanTitle = illust.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
            val cleanAuthor = illust.author.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(24)
            val filename = when (saveFilenameFormat) {
                SaveFilenameFormat.ID_ONLY -> "PxEsora_${illust.id}_p${pageIndex}.jpg"
                SaveFilenameFormat.AUTHOR_ID -> "${cleanAuthor}_${illust.id}_p${pageIndex}.jpg"
                SaveFilenameFormat.ID_TITLE_AUTHOR -> "PxEsora_${illust.id}_p${pageIndex}_${cleanTitle}_by_${cleanAuthor}.jpg"
            }

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PxEsora")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: return@withContext Result.failure(Exception("MediaStore登録に失敗しました"))

            resolver.openOutputStream(uri)?.use { outputStream: OutputStream ->
                outputStream.write(bytes)
                outputStream.flush()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }

            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadAllPages(illust: Illust): Result<Int> = withContext(Dispatchers.IO) {
        val total = if (illust.pages.isNotEmpty()) illust.pages.size else 1
        var savedCount = 0
        for (idx in 0 until total) {
            val res = downloadOriginalImage(illust, idx)
            if (res.isSuccess) savedCount++
        }
        if (savedCount > 0) Result.success(savedCount) else Result.failure(Exception("保存できませんでした"))
    }

    suspend fun setAsWallpaper(illust: Illust, pageIndex: Int = 0): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val url = if (illust.pages.isNotEmpty() && pageIndex < illust.pages.size) {
                illust.pages[pageIndex].largeUrl.ifEmpty { illust.pages[pageIndex].originalUrl }
            } else {
                illust.largeUrl.ifEmpty { illust.mediumUrl }
            }
            val request = Request.Builder().url(url).build()
            val response = okHttpClient.newCall(request).execute()
            val bytes = response.body?.bytes() ?: return@withContext Result.failure(Exception("画像データの取得に失敗しました"))
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(Exception("ビットマップ生成に失敗しました"))

            val wallpaperManager = WallpaperManager.getInstance(context)
            wallpaperManager.setBitmap(bitmap)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

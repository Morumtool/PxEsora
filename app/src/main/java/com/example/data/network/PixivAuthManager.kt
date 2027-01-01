package com.example.data.network

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PixivUser
import com.example.data.model.SavedAccountSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "pxview_auth_prefs")

class PixivAuthManager(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val accountMutex = Mutex()
    private val refreshMutex = Mutex()

    private data class StoredAccountRecord(
        val user: PixivUser,
        val accessToken: String,
        val refreshToken: String,
        val lastUsedAt: Long
    )

    private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
    private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    private val KEY_USER_ID = longPreferencesKey("user_id")
    private val KEY_USER_NAME = stringPreferencesKey("user_name")
    private val KEY_USER_ACCOUNT = stringPreferencesKey("user_account")
    private val KEY_USER_AVATAR = stringPreferencesKey("user_avatar")
    private val KEY_IS_PREMIUM = booleanPreferencesKey("is_premium")
    private val KEY_IS_GUEST = booleanPreferencesKey("is_guest")
    private val KEY_PENDING_CODE_VERIFIER = stringPreferencesKey("pending_code_verifier")
    private val KEY_SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")

    private val accountRecords = LinkedHashMap<Long, StoredAccountRecord>()

    private val _currentUser = MutableStateFlow<PixivUser?>(null)
    val currentUser: StateFlow<PixivUser?> = _currentUser.asStateFlow()

    private val _accessToken = MutableStateFlow<String?>(null)
    val accessToken: StateFlow<String?> = _accessToken.asStateFlow()

    private val _savedAccounts = MutableStateFlow<List<SavedAccountSummary>>(emptyList())
    val savedAccounts: StateFlow<List<SavedAccountSummary>> = _savedAccounts.asStateFlow()

    // Signals when initial DataStore load completes so ViewModel can fetch with valid token!
    private val _isSessionLoaded = MutableStateFlow(false)
    val isSessionLoaded: StateFlow<Boolean> = _isSessionLoaded.asStateFlow()

    // Incremented whenever a fresh login / refresh / account switch completes
    private val _authVersion = MutableStateFlow(0)
    val authVersion: StateFlow<Int> = _authVersion.asStateFlow()

    private var currentRefreshToken: String? = null

    init {
        PixivNetworkClient.attachAuthManager(this)
        scope.launch {
            loadSavedSession()
        }
    }

    private suspend fun loadSavedSession() {
        try {
            val prefs = context.dataStore.data.first()
            val rawSavedAccounts = prefs[KEY_SAVED_ACCOUNTS_JSON]
            val parsedAccounts = deserializeAccountsFromJson(rawSavedAccounts)

            val rawToken = prefs[KEY_ACCESS_TOKEN]
            val rawRefreshToken = prefs[KEY_REFRESH_TOKEN]
            val userId = prefs[KEY_USER_ID] ?: 0L
            val userName = prefs[KEY_USER_NAME] ?: ""
            val userAccount = prefs[KEY_USER_ACCOUNT] ?: ""
            val userAvatar = prefs[KEY_USER_AVATAR] ?: ""
            val isPremium = prefs[KEY_IS_PREMIUM] ?: false
            val isGuest = prefs[KEY_IS_GUEST] ?: false

            val token = decodeStoredToken(rawToken)
            val refreshToken = decodeStoredToken(rawRefreshToken)

            accountMutex.withLock {
                accountRecords.clear()
                parsedAccounts.forEach { rec ->
                    accountRecords[rec.user.id] = rec
                }

                if (!token.isNullOrEmpty() && userId > 0 && !isGuest) {
                    val user = PixivUser(
                        id = userId,
                        name = userName,
                        account = userAccount,
                        avatarUrl = userAvatar,
                        isPremium = isPremium,
                        isGuest = false
                    )
                    val existing = accountRecords[userId]
                    val mergedRefresh = refreshToken?.takeIf { it.isNotEmpty() } ?: existing?.refreshToken.orEmpty()
                    val needsMigration =
                        (rawToken != null && !rawToken.startsWith(TokenCipher.PREFIX)) ||
                            (!rawRefreshToken.isNullOrEmpty() && !rawRefreshToken.startsWith(TokenCipher.PREFIX)) ||
                            existing == null

                    accountRecords[userId] = StoredAccountRecord(
                        user = user,
                        accessToken = token,
                        refreshToken = mergedRefresh,
                        lastUsedAt = existing?.lastUsedAt ?: System.currentTimeMillis()
                    )

                    if (needsMigration) {
                        persistAuthStateLocked(token, mergedRefresh, user)
                    } else {
                        currentRefreshToken = mergedRefresh
                        _accessToken.value = token
                        _currentUser.value = user
                        publishSavedAccountsLocked(user.id)
                    }
                } else if (accountRecords.isNotEmpty()) {
                    val fallback = accountRecords.values.maxByOrNull { it.lastUsedAt }!!
                    persistAuthStateLocked(fallback.accessToken, fallback.refreshToken, fallback.user)
                } else {
                    currentRefreshToken = null
                    _currentUser.value = null
                    _accessToken.value = null
                    publishSavedAccountsLocked(null)
                }
            }
        } finally {
            _isSessionLoaded.value = true
            _authVersion.value += 1
        }

        // Perform silent background refresh without blocking app startup UI
        val activeUserId = _currentUser.value?.id
        val activeRefresh = currentRefreshToken
        if (activeUserId != null && !activeRefresh.isNullOrEmpty()) {
            scope.launch {
                refreshMutex.withLock {
                    if (_currentUser.value?.id == activeUserId) {
                        refreshAccessTokenInternal(
                            refreshToken = activeRefresh,
                            expectedUserId = activeUserId,
                            bumpAuthVersion = false
                        )
                    }
                }
            }
        }
    }

    suspend fun savePendingCodeVerifier(verifier: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PENDING_CODE_VERIFIER] = verifier
        }
    }

    suspend fun consumePendingCodeVerifier(): String? {
        val prefs = context.dataStore.data.first()
        val verifier = prefs[KEY_PENDING_CODE_VERIFIER]
        if (!verifier.isNullOrEmpty()) {
            context.dataStore.edit { it.remove(KEY_PENDING_CODE_VERIFIER) }
        }
        return verifier
    }

    /**
     * Real OAuth PKCE authorization_code exchange
     */
    suspend fun loginWithCode(code: String, codeVerifier: String): Result<PixivUser> = withContext(Dispatchers.IO) {
        try {
            val response = PixivNetworkClient.oauthService.exchangeCode(
                clientId = PixivNetworkClient.CLIENT_ID,
                clientSecret = PixivNetworkClient.CLIENT_SECRET,
                grantType = "authorization_code",
                code = code,
                codeVerifier = codeVerifier
            )

            if (!response.isSuccessful || response.body() == null) {
                val errorMsg = response.errorBody()?.string() ?: "HTTP ${response.code()}"
                return@withContext Result.failure(Exception("Pixivログイン認証に失敗しました: $errorMsg"))
            }

            val body = response.body()!!
            val newAccess = body.getEffectiveAccessToken()
                ?: return@withContext Result.failure(Exception("Access Tokenの取得に失敗しました"))
            val newRefresh = body.getEffectiveRefreshToken() ?: ""
            val authUser = body.getEffectiveUser()
                ?: return@withContext Result.failure(Exception("ユーザープロフィールの取得に失敗しました"))

            val user = authUser.toDomainUser(isGuest = false)
            saveAuthSession(newAccess, newRefresh, user, bumpAuthVersion = true)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Real OAuth Refresh Token login
     */
    suspend fun loginWithRefreshToken(token: String): Result<PixivUser> = withContext(Dispatchers.IO) {
        try {
            val response = PixivNetworkClient.oauthService.refreshToken(
                clientId = PixivNetworkClient.CLIENT_ID,
                clientSecret = PixivNetworkClient.CLIENT_SECRET,
                grantType = "refresh_token",
                refreshToken = token.trim()
            )

            if (!response.isSuccessful || response.body() == null) {
                val errorMsg = response.errorBody()?.string() ?: "HTTP ${response.code()}"
                return@withContext Result.failure(Exception("トークン連携に失敗しました: $errorMsg"))
            }

            val body = response.body()!!
            val newAccess = body.getEffectiveAccessToken()
                ?: return@withContext Result.failure(Exception("Access Tokenの取得に失敗しました"))
            val newRefresh = body.getEffectiveRefreshToken() ?: token.trim()
            val authUser = body.getEffectiveUser()
                ?: return@withContext Result.failure(Exception("ユーザープロフィールの取得に失敗しました"))

            val user = authUser.toDomainUser(isGuest = false)
            saveAuthSession(newAccess, newRefresh, user, bumpAuthVersion = true)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Switch active session to another saved account on device.
     */
    suspend fun switchAccount(
        userId: Long,
        skipNetworkRefresh: Boolean = false
    ): Result<PixivUser> = withContext(Dispatchers.IO) {
        val targetRecord = accountMutex.withLock {
            accountRecords[userId]
        } ?: return@withContext Result.failure(Exception("保存されたアカウントが見つかりません"))

        var effectiveAccess = targetRecord.accessToken
        var effectiveRefresh = targetRecord.refreshToken
        var effectiveUser = targetRecord.user

        if (!skipNetworkRefresh && targetRecord.refreshToken.isNotBlank()) {
            try {
                val response = PixivNetworkClient.oauthService.refreshToken(
                    clientId = PixivNetworkClient.CLIENT_ID,
                    clientSecret = PixivNetworkClient.CLIENT_SECRET,
                    grantType = "refresh_token",
                    refreshToken = targetRecord.refreshToken
                )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    effectiveAccess = body.getEffectiveAccessToken() ?: effectiveAccess
                    effectiveRefresh = body.getEffectiveRefreshToken() ?: effectiveRefresh
                    effectiveUser = body.getEffectiveUser()?.toDomainUser(isGuest = false) ?: effectiveUser
                } else if (response.code() == 400 || response.code() == 401) {
                    return@withContext Result.failure(
                        Exception("「${targetRecord.user.name}」のログイン期限が切れています。再ログインしてください。")
                    )
                }
            } catch (_: Exception) {
                // Offline or transient network hiccup: fall back to stored token
            }
        }

        saveAuthSession(effectiveAccess, effectiveRefresh, effectiveUser, bumpAuthVersion = true)
        Result.success(effectiveUser)
    }

    /**
     * Remove a specific account from saved accounts.
     * If the active account was removed and another account remains, switches to the next most recent account.
     * Returns the new active user (or null if no accounts remain).
     */
    suspend fun removeAccount(
        userId: Long,
        skipNetworkRefresh: Boolean = false
    ): Result<PixivUser?> = withContext(Dispatchers.IO) {
        val (wasActive, nextCandidate) = accountMutex.withLock {
            val activeId = _currentUser.value?.id
            accountRecords.remove(userId)
            val removingActive = activeId == userId
            if (!removingActive) {
                persistSavedAccountsOnlyLocked(activeId)
                false to null
            } else {
                val next = accountRecords.values.maxByOrNull { it.lastUsedAt }
                true to next
            }
        }

        if (!wasActive) {
            return@withContext Result.success(_currentUser.value)
        }

        if (nextCandidate != null) {
            val switchRes = switchAccount(nextCandidate.user.id, skipNetworkRefresh = skipNetworkRefresh)
            return@withContext if (switchRes.isSuccess) {
                Result.success(switchRes.getOrNull())
            } else {
                // Fallback even if refresh returned an error so user isn't stuck
                saveAuthSession(
                    nextCandidate.accessToken,
                    nextCandidate.refreshToken,
                    nextCandidate.user,
                    bumpAuthVersion = true
                )
                Result.success(nextCandidate.user)
            }
        }

        logout()
        Result.success(null)
    }

    fun refreshAuthHeaderBlocking(failedAuthHeader: String?): String? {
        return runBlocking(Dispatchers.IO) {
            refreshCurrentSessionIfStale(failedAuthHeader)
        }
    }

    suspend fun refreshCurrentSessionIfStale(failedAuthHeader: String?): String? = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val activeUserId = _currentUser.value?.id ?: return@withContext null
            val currentToken = _accessToken.value
            val failedToken = failedAuthHeader?.removePrefix("Bearer ")?.trim()
            if (!currentToken.isNullOrEmpty() && currentToken != failedToken) {
                return@withContext "Bearer $currentToken"
            }

            val refreshToken = currentRefreshToken?.takeIf { it.isNotBlank() }
                ?: accountMutex.withLock { accountRecords[activeUserId]?.refreshToken }
                ?: return@withContext null
            if (refreshToken.isBlank()) return@withContext null

            val newAccess = refreshAccessTokenInternal(
                refreshToken = refreshToken,
                expectedUserId = activeUserId,
                bumpAuthVersion = false
            )
            if (!newAccess.isNullOrEmpty()) "Bearer $newAccess" else null
        }
    }

    private suspend fun refreshAccessTokenInternal(
        refreshToken: String,
        expectedUserId: Long,
        bumpAuthVersion: Boolean
    ): String? {
        try {
            val response = PixivNetworkClient.oauthService.refreshToken(
                clientId = PixivNetworkClient.CLIENT_ID,
                clientSecret = PixivNetworkClient.CLIENT_SECRET,
                grantType = "refresh_token",
                refreshToken = refreshToken
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val newAccess = body.getEffectiveAccessToken()
                val newRefresh = body.getEffectiveRefreshToken() ?: refreshToken
                val authUser = body.getEffectiveUser()
                if (newAccess != null && authUser != null) {
                    val user = authUser.toDomainUser(isGuest = false)
                    // Ensure user hasn't switched to a different account mid-refresh
                    if (user.id == expectedUserId && _currentUser.value?.id == expectedUserId) {
                        saveAuthSession(newAccess, newRefresh, user, bumpAuthVersion = bumpAuthVersion)
                        return newAccess
                    }
                }
            }
        } catch (_: Exception) {
            // Keep using cached access token
        }
        return null
    }

    internal suspend fun saveAuthSession(
        accessToken: String,
        refreshToken: String,
        user: PixivUser,
        bumpAuthVersion: Boolean = true
    ) {
        accountMutex.withLock {
            accountRecords[user.id] = StoredAccountRecord(
                user = user,
                accessToken = accessToken,
                refreshToken = refreshToken,
                lastUsedAt = System.currentTimeMillis()
            )
            persistAuthStateLocked(accessToken, refreshToken, user)
        }
        if (bumpAuthVersion) {
            _authVersion.value += 1
        }
    }

    private suspend fun persistAuthStateLocked(
        accessToken: String,
        refreshToken: String,
        user: PixivUser
    ) {
        val storedAccess = runCatching { TokenCipher.encrypt(accessToken) }.getOrNull()
        val storedRefresh = runCatching { TokenCipher.encrypt(refreshToken) }.getOrNull()
        val serializedAccounts = serializeAccountsToJson(accountRecords.values)
        context.dataStore.edit { prefs ->
            if (storedAccess != null && storedRefresh != null) {
                prefs[KEY_ACCESS_TOKEN] = storedAccess
                prefs[KEY_REFRESH_TOKEN] = storedRefresh
            } else {
                // Do not persist plaintext tokens if Keystore encryption is unavailable
                prefs.remove(KEY_ACCESS_TOKEN)
                prefs.remove(KEY_REFRESH_TOKEN)
            }
            prefs[KEY_USER_ID] = user.id
            prefs[KEY_USER_NAME] = user.name
            prefs[KEY_USER_ACCOUNT] = user.account
            prefs[KEY_USER_AVATAR] = user.avatarUrl
            prefs[KEY_IS_PREMIUM] = user.isPremium
            prefs[KEY_IS_GUEST] = false
            prefs[KEY_SAVED_ACCOUNTS_JSON] = serializedAccounts
        }
        currentRefreshToken = refreshToken
        _accessToken.value = accessToken
        _currentUser.value = user
        publishSavedAccountsLocked(user.id)
    }

    private suspend fun persistSavedAccountsOnlyLocked(activeUserId: Long?) {
        val serializedAccounts = serializeAccountsToJson(accountRecords.values)
        context.dataStore.edit { prefs ->
            prefs[KEY_SAVED_ACCOUNTS_JSON] = serializedAccounts
        }
        publishSavedAccountsLocked(activeUserId)
    }

    private fun publishSavedAccountsLocked(activeUserId: Long?) {
        _savedAccounts.value = accountRecords.values
            .map { rec ->
                SavedAccountSummary(
                    user = rec.user,
                    lastUsedAt = rec.lastUsedAt,
                    isActive = rec.user.id == activeUserId
                )
            }
            .sortedWith(
                compareByDescending<SavedAccountSummary> { it.isActive }
                    .thenByDescending { it.lastUsedAt }
            )
    }

    private fun serializeAccountsToJson(records: Collection<StoredAccountRecord>): String {
        val array = JSONArray()
        records.forEach { rec ->
            val encAccess = runCatching { TokenCipher.encrypt(rec.accessToken) }.getOrNull()
            val encRefresh = runCatching { TokenCipher.encrypt(rec.refreshToken) }.getOrNull()
            if (encAccess != null) {
                array.put(
                    JSONObject().apply {
                        put("userId", rec.user.id)
                        put("userName", rec.user.name)
                        put("userAccount", rec.user.account)
                        put("userAvatar", rec.user.avatarUrl)
                        put("isPremium", rec.user.isPremium)
                        put("lastUsedAt", rec.lastUsedAt)
                        put("encAccess", encAccess)
                        put("encRefresh", encRefresh ?: "")
                    }
                )
            }
        }
        return array.toString()
    }

    private fun deserializeAccountsFromJson(raw: String?): List<StoredAccountRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val userId = obj.optLong("userId", 0L)
                    if (userId <= 0L) continue
                    val encAccess = obj.optString("encAccess", "")
                    val encRefresh = obj.optString("encRefresh", "")
                    val accessToken = decodeStoredToken(encAccess)
                    if (accessToken.isNullOrEmpty()) continue
                    val refreshToken = decodeStoredToken(encRefresh).orEmpty()
                    val user = PixivUser(
                        id = userId,
                        name = obj.optString("userName", ""),
                        account = obj.optString("userAccount", ""),
                        avatarUrl = obj.optString("userAvatar", ""),
                        isPremium = obj.optBoolean("isPremium", false),
                        isGuest = false
                    )
                    add(
                        StoredAccountRecord(
                            user = user,
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            lastUsedAt = obj.optLong("lastUsedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeStoredToken(raw: String?): String? {
        if (raw.isNullOrEmpty()) return null
        return if (raw.startsWith(TokenCipher.PREFIX)) {
            TokenCipher.decrypt(raw)
        } else {
            raw
        }
    }

    suspend fun logout() {
        accountMutex.withLock {
            accountRecords.clear()
            context.dataStore.edit { prefs ->
                prefs.clear()
            }
            publishSavedAccountsLocked(null)
        }
        Handler(Looper.getMainLooper()).post {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
        }
        currentRefreshToken = null
        _accessToken.value = null
        _currentUser.value = null
        _authVersion.value += 1
    }

    fun getAuthHeader(): String {
        val token = _accessToken.value
        return if (!token.isNullOrEmpty()) {
            "Bearer $token"
        } else {
            ""
        }
    }

    fun getCurrentUserId(): Long = _currentUser.value?.id ?: 0L

    fun isUserLoggedIn(): Boolean {
        return !_accessToken.value.isNullOrEmpty() && _currentUser.value != null
    }
}

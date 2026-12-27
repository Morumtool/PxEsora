package com.example.data.network

import android.content.Context
import android.webkit.CookieManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PixivUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Context.dataStore by preferencesDataStore(name = "pxview_auth_prefs")

class PixivAuthManager(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.IO)

    private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
    private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    private val KEY_USER_ID = longPreferencesKey("user_id")
    private val KEY_USER_NAME = stringPreferencesKey("user_name")
    private val KEY_USER_ACCOUNT = stringPreferencesKey("user_account")
    private val KEY_USER_AVATAR = stringPreferencesKey("user_avatar")
    private val KEY_IS_PREMIUM = booleanPreferencesKey("is_premium")
    private val KEY_IS_GUEST = booleanPreferencesKey("is_guest")
    private val KEY_PENDING_CODE_VERIFIER = stringPreferencesKey("pending_code_verifier")

    private val _currentUser = MutableStateFlow<PixivUser?>(null)
    val currentUser: StateFlow<PixivUser?> = _currentUser.asStateFlow()

    private val _accessToken = MutableStateFlow<String?>(null)
    val accessToken: StateFlow<String?> = _accessToken.asStateFlow()

    // Signals when initial DataStore load completes so ViewModel can fetch with valid token!
    private val _isSessionLoaded = MutableStateFlow(false)
    val isSessionLoaded: StateFlow<Boolean> = _isSessionLoaded.asStateFlow()

    // Incremented whenever a fresh login / refresh completes
    private val _authVersion = MutableStateFlow(0)
    val authVersion: StateFlow<Int> = _authVersion.asStateFlow()

    private var currentRefreshToken: String? = null

    init {
        scope.launch {
            loadSavedSession()
        }
    }

    private suspend fun loadSavedSession() {
        try {
            val prefs = context.dataStore.data.first()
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
            currentRefreshToken = refreshToken

            if (!token.isNullOrEmpty() && userId > 0 && !isGuest) {
                val user = PixivUser(
                    id = userId,
                    name = userName,
                    account = userAccount,
                    avatarUrl = userAvatar,
                    isPremium = isPremium,
                    isGuest = false
                )
                // Seamlessly migrate legacy plaintext tokens to AndroidKeyStore-encrypted storage
                val needsMigration =
                    (rawToken != null && !rawToken.startsWith(TokenCipher.PREFIX)) ||
                        (!rawRefreshToken.isNullOrEmpty() && !rawRefreshToken.startsWith(TokenCipher.PREFIX))
                if (needsMigration) {
                    saveAuthSession(token, refreshToken.orEmpty(), user)
                } else {
                    _accessToken.value = token
                    _currentUser.value = user
                }
                // Attempt silent background refresh before signaling loaded
                if (!refreshToken.isNullOrEmpty()) {
                    refreshAccessToken(refreshToken)
                }
            } else {
                setGuestMode()
            }
        } finally {
            _isSessionLoaded.value = true
            _authVersion.value += 1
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

    fun setGuestMode() {
        val guestUser = PixivUser(
            id = 0L,
            name = "未ログイン（ゲスト）",
            account = "guest",
            avatarUrl = "https://s.pximg.net/common/images/no_profile.png",
            isPremium = false,
            isGuest = true
        )
        _currentUser.value = guestUser
        _accessToken.value = null
        _authVersion.value += 1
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
            saveAuthSession(newAccess, newRefresh, user)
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
            val newRefresh = body.getEffectiveRefreshToken() ?: token
            val authUser = body.getEffectiveUser()
                ?: return@withContext Result.failure(Exception("ユーザープロフィールの取得に失敗しました"))

            val user = authUser.toDomainUser(isGuest = false)
            saveAuthSession(newAccess, newRefresh, user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun refreshAccessToken(refreshToken: String) {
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
                    saveAuthSession(newAccess, newRefresh, user)
                }
            }
        } catch (_: Exception) {
            // Keep using cached access token
        }
    }

    private suspend fun saveAuthSession(
        accessToken: String,
        refreshToken: String,
        user: PixivUser
    ) {
        val storedAccess = runCatching { TokenCipher.encrypt(accessToken) }.getOrNull()
        val storedRefresh = runCatching { TokenCipher.encrypt(refreshToken) }.getOrNull()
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
        }
        currentRefreshToken = refreshToken
        _accessToken.value = accessToken
        _currentUser.value = user
        _authVersion.value += 1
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
        context.dataStore.edit { prefs ->
            prefs.clear()
        }
        withContext(Dispatchers.Main) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
        }
        currentRefreshToken = null
        setGuestMode()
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
        return _accessToken.value != null && _currentUser.value?.isGuest == false
    }
}

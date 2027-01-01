package com.example.data.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit

object PixivNetworkClient {
    const val CLIENT_ID = "MOBrBDS8blbauoSck0ZfDbtuzpyT"
    const val CLIENT_SECRET = "lsACyCD94FhDUtGTXi3QzcFE2uU1hqtDaKeqrdwj"

    @Volatile
    private var authManagerRef: WeakReference<PixivAuthManager>? = null

    fun attachAuthManager(manager: PixivAuthManager) {
        authManagerRef = WeakReference(manager)
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private val pixivAuthenticator = Authenticator { _, response ->
        if (response.request.url.host != "app-api.pixiv.net") return@Authenticator null
        if (responseCount(response) >= 2) return@Authenticator null
        val failedAuth = response.request.header("Authorization") ?: return@Authenticator null
        if (!failedAuth.startsWith("Bearer ", ignoreCase = true)) return@Authenticator null

        val refreshedAuth = authManagerRef?.get()?.refreshAuthHeaderBlocking(failedAuth)
            ?: return@Authenticator null
        if (refreshedAuth == failedAuth) return@Authenticator null

        response.request.newBuilder()
            .header("Authorization", refreshedAuth)
            .build()
    }

    private val oauthOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(PixivRefererInterceptor())
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(PixivRefererInterceptor())
        .authenticator(pixivAuthenticator)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    val apiService: PixivApiService = Retrofit.Builder()
        .baseUrl("https://app-api.pixiv.net/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PixivApiService::class.java)

    val oauthService: PixivOAuthService = Retrofit.Builder()
        .baseUrl("https://oauth.secure.pixiv.net/")
        .client(oauthOkHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PixivOAuthService::class.java)
}

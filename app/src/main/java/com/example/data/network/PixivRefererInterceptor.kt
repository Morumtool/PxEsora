package com.example.data.network

import okhttp3.Interceptor
import okhttp3.Response
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Interceptor that injects required headers for Pixiv API, OAuth, and pximg CDN.
 * 1. Pixiv images (i.pximg.net) return HTTP 403 Forbidden unless Referer is provided.
 * 2. Pixiv App API and OAuth API require X-Client-Time (ISO 8601 with +00:00)
 *    and X-Client-Hash (MD5 of X-Client-Time + full 64-char hash salt).
 */
class PixivRefererInterceptor : Interceptor {
    companion object {
        private const val HASH_SALT =
            "28c1fdd170a5204386cb1313c7077b34f83e4aaf4aa829ce78c231e05b0bae2c"
        private const val USER_AGENT =
            "PixivAndroidApp/5.0.234 (Android 14; Pixel 8)"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val host = originalRequest.url.host.lowercase(Locale.US)

        val requestBuilder = originalRequest.newBuilder()

        when {
            host == "pximg.net" || host.endsWith(".pximg.net") -> {
                requestBuilder
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", "https://app-api.pixiv.net/")
            }
            host == "oauth.secure.pixiv.net" -> {
                val isoTime = formatUtcIsoTime(Date())
                val hash = md5(isoTime + HASH_SALT)
                requestBuilder
                    .header("User-Agent", USER_AGENT)
                    .header("App-OS", "android")
                    .header("App-OS-Version", "14")
                    .header("App-Version", "5.0.234")
                    .header("Accept-Language", "ja_JP")
                    .header("X-Client-Time", isoTime)
                    .header("X-Client-Hash", hash)
            }
            host == "pixiv.net" || host.endsWith(".pixiv.net") -> {
                val isoTime = formatUtcIsoTime(Date())
                val hash = md5(isoTime + HASH_SALT)
                requestBuilder
                    .header("User-Agent", USER_AGENT)
                    .header("App-OS", "android")
                    .header("App-OS-Version", "14")
                    .header("App-Version", "5.0.234")
                    .header("Accept-Language", "ja_JP")
                    .header("X-Client-Time", isoTime)
                    .header("X-Client-Hash", hash)
                    .header("Referer", "https://app-api.pixiv.net/")
            }
        }

        return chain.proceed(requestBuilder.build())
    }

    private fun formatUtcIsoTime(date: Date): String {
        val timeFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'+00:00'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return timeFormat.format(date)
    }

    private fun md5(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

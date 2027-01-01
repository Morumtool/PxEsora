package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.network.PkceUtil
import com.example.ui.theme.PixivBlue

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PixivOAuthWebViewDialog(
    clearCookiesOnStart: Boolean = false,
    onDismiss: () -> Unit,
    onSuccess: (code: String, codeVerifier: String) -> Unit,
    onError: (String) -> Unit
) {
    val codeVerifier = remember { PkceUtil.generateCodeVerifier() }
    val codeChallenge = remember { PkceUtil.generateCodeChallenge(codeVerifier) }
    val loginUrl = remember {
        "https://app-api.pixiv.net/web/v1/login?code_challenge=$codeChallenge&code_challenge_method=S256&client=pixiv-android"
    }
    val extraHeaders = remember {
        mapOf("Accept-Language" to "ja-JP,ja;q=0.9")
    }

    var isLoading by remember { mutableStateOf(true) }
    var codeHandled by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("pixiv_oauth_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = PixivBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pixiv公式ログイン",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "app-api.pixiv.net (OAuth 2.0 PKCE)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }

                    // Clear stale cookies & WebStorage if login returns invalid_request or adding another account
                    IconButton(
                        onClick = {
                            codeHandled = false
                            val cm = CookieManager.getInstance()
                            cm.removeAllCookies {
                                cm.flush()
                                runCatching { WebStorage.getInstance().deleteAllData() }
                                webViewRef?.clearCache(true)
                                webViewRef?.clearFormData()
                                webViewRef?.clearHistory()
                                webViewRef?.loadUrl(loginUrl, extraHeaders)
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = "Cookieを削除してやり直す"
                        )
                    }

                    IconButton(onClick = {
                        codeHandled = false
                        webViewRef?.reload()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "再読み込み")
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "閉じる")
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        color = PixivBlue,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // In-app WebView executing the real Pixiv OAuth PKCE flow
                Box(modifier = Modifier.weight(1f)) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewRef = this
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                // Use standard mobile Chrome User-Agent without breaking WebView compatibility
                                settings.userAgentString = settings.userAgentString
                                    .replace("; wv", "")

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        isLoading = true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        isLoading = false
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url?.toString() ?: return false
                                        return handleRedirectUrl(url)
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                        if (url == null) return false
                                        return handleRedirectUrl(url)
                                    }

                                    private fun handleRedirectUrl(url: String): Boolean {
                                        val uri = Uri.parse(url)
                                        val scheme = uri.scheme?.lowercase()
                                        val host = uri.host?.lowercase()
                                        val path = uri.path ?: ""
                                        val isOAuthCallback =
                                            (scheme == "pixiv" && host == "account" && path.startsWith("/login")) ||
                                                (scheme == "https" && host == "app-api.pixiv.net" && path == "/web/v1/users/auth/pixiv/callback")
                                        if (isOAuthCallback) {
                                            if (codeHandled) return true
                                            val code = uri.getQueryParameter("code")
                                            if (!code.isNullOrEmpty()) {
                                                codeHandled = true
                                                onSuccess(code, codeVerifier)
                                                return true
                                            }
                                            val error = uri.getQueryParameter("error")
                                            if (!error.isNullOrEmpty()) {
                                                codeHandled = true
                                                onError(error)
                                                return true
                                            }
                                        }
                                        return false
                                    }
                                }

                                if (clearCookiesOnStart) {
                                    cookieManager.removeAllCookies {
                                        cookieManager.flush()
                                        runCatching { WebStorage.getInstance().deleteAllData() }
                                        clearCache(true)
                                        clearFormData()
                                        clearHistory()
                                        loadUrl(loginUrl, extraHeaders)
                                    }
                                } else {
                                    loadUrl(loginUrl, extraHeaders)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isLoading) {
                        CircularProgressIndicator(
                            color = PixivBlue,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

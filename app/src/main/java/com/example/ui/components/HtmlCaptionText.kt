package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.text.Html
import android.text.Spanned
import android.text.style.URLSpan
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PixivBlue

/**
 * Renders Pixiv HTML caption cleanly with decoded entities, line breaks, and clickable links.
 */
@Composable
fun HtmlCaptionText(
    html: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val linkColor = PixivBlue
    val textColor = MaterialTheme.colorScheme.onSurface

    val annotatedText: AnnotatedString = remember(html, linkColor) {
        val normalized = html
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        val spanned: Spanned = Html.fromHtml(normalized, Html.FROM_HTML_MODE_LEGACY)
        val rawText = spanned.toString().trimEnd()
        val urlSpans = spanned.getSpans(0, spanned.length, URLSpan::class.java)

        buildAnnotatedString {
            append(rawText)
            urlSpans.forEach { span ->
                val start = spanned.getSpanStart(span).coerceIn(0, rawText.length)
                val end = spanned.getSpanEnd(span).coerceIn(start, rawText.length)
                val cleanUrl = unwrapPixivJumpUrl(span.url)
                if (start < end && isSafeHttpUrl(cleanUrl)) {
                    addStyle(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = start,
                        end = end
                    )
                    addStringAnnotation(
                        tag = "URL",
                        annotation = cleanUrl,
                        start = start,
                        end = end
                    )
                }
            }
            // Also detect bare https:// URLs in plain text captions
            val urlRegex = Regex("https?://[^\\s<>\"]+")
            urlRegex.findAll(rawText).forEach { match ->
                val hasAnnotation = urlSpans.any { span ->
                    spanned.getSpanStart(span) <= match.range.first &&
                        spanned.getSpanEnd(span) >= match.range.last
                }
                if (!hasAnnotation) {
                    addStyle(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = match.range.first,
                        end = match.range.last + 1
                    )
                    addStringAnnotation(
                        tag = "URL",
                        annotation = match.value,
                        start = match.range.first,
                        end = match.range.last + 1
                    )
                }
            }
        }
    }

    ClickableText(
        text = annotatedText,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = textColor,
            lineHeight = 22.sp
        ),
        modifier = modifier,
        onClick = { offset ->
            annotatedText.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()?.let { annotation ->
                    if (!isSafeHttpUrl(annotation.item)) return@let
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(annotation.item))
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                }
        }
    )
}

private fun isSafeHttpUrl(url: String): Boolean {
    if (url.isBlank()) return false
    return try {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase()
        (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

private fun unwrapPixivJumpUrl(url: String): String {
    return try {
        val uri = Uri.parse(url)
        if (uri.path?.contains("/jump.php") == true) {
            uri.getQueryParameter("url") ?: uri.query ?: url
        } else {
            url
        }
    } catch (_: Exception) {
        url
    }
}

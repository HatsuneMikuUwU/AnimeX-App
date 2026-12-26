package com.uwu.animex.data.nekopoi

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.media3.common.MimeTypes
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class ExtractedStream(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val mimeType: String? = null,
)

object NekopoiStreamExtractor {
    const val BROWSER_UA: String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val SNIFF_TIMEOUT_MS = 10_000L

    private val BLOCKED_HOST_TOKENS =
        listOf(
            "doubleclick",
            "googlesyndication",
            "google-analytics",
            "googletagmanager",
            "adservice",
            "popads",
            "propeller",
            "histats",
            "facebook.net",
        )

    private val NON_MEDIA_EXTENSIONS =
        listOf(
            ".js",
            ".css",
            ".png",
            ".jpg",
            ".jpeg",
            ".gif",
            ".webp",
            ".svg",
            ".ico",
            ".woff",
            ".woff2",
            ".ttf",
            ".vtt",
            ".srt",
            ".ts",
            ".m4s",
            ".json",
        )

    private val HTML_MEDIA_PATTERNS =
        listOf(
            Regex("""https?://[^\s"'<>\\]+\.m3u8(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE),
            Regex("""https?://[^\s"'<>\\]+\.mpd(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE),
            Regex("""https?://[^\s"'<>\\]+\.mp4(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE),
            Regex("""https?://[^\s"'<>\\]+\.webm(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE),
        )

    suspend fun extract(
        context: Context,
        embedUrl: String,
    ): ExtractedStream? {
        val trimmed = embedUrl.trim()
        if (trimmed.isEmpty()) return null

        // Stage 0: Already a direct playable media URL
        if (isDirectMediaUrl(trimmed)) {
            return ExtractedStream(
                url = trimmed,
                headers = defaultHeaders(referer = trimmed),
                mimeType = guessMimeType(trimmed),
            )
        }

        // Stage 1: Fast HTTP HTML scan (avoids spinning up WebView when source is in HTML/JS)
        extractFromHtml(trimmed)?.let { return it }

        // Stage 2: Headless WebView network sniffer for JS-obfuscated embed hosts
        return sniffWithHeadlessWebView(context.applicationContext, trimmed)
    }

    fun isDirectMediaUrl(rawUrl: String): Boolean {
        val lower = rawUrl.lowercase(Locale.ROOT)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (BLOCKED_HOST_TOKENS.any { it in lower }) return false
        val path = runCatching { Uri.parse(rawUrl).path.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        if (NON_MEDIA_EXTENSIONS.any { path.endsWith(it) }) return false
        return path.endsWith(".m3u8") ||
            path.endsWith(".mp4") ||
            path.endsWith(".mkv") ||
            path.endsWith(".webm") ||
            path.endsWith(".mpd") ||
            ".m3u8?" in lower ||
            ".mp4?" in lower ||
            ".mpd?" in lower ||
            "mime=video" in lower ||
            "videoplayback" in lower ||
            "get_video?" in lower
    }

    fun guessMimeType(url: String): String? {
        val lower = url.lowercase(Locale.ROOT)
        return when {
            ".m3u8" in lower -> MimeTypes.APPLICATION_M3U8
            ".mpd" in lower -> MimeTypes.APPLICATION_MPD
            ".webm" in lower -> MimeTypes.VIDEO_WEBM
            ".mkv" in lower -> MimeTypes.VIDEO_MATROSKA
            ".mp4" in lower -> MimeTypes.VIDEO_MP4
            else -> null
        }
    }

    private fun defaultHeaders(
        referer: String,
        cookie: String? = null,
    ): Map<String, String> =
        buildMap {
            put("User-Agent", BROWSER_UA)
            if (referer.isNotBlank()) {
                put("Referer", referer)
                runCatching {
                    val u = Uri.parse(referer)
                    if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) {
                        put("Origin", "${u.scheme}://${u.host}")
                    }
                }
            }
            if (!cookie.isNullOrBlank()) {
                put("Cookie", cookie)
            }
        }

    private suspend fun extractFromHtml(embedUrl: String): ExtractedStream? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url(embedUrl)
                        .header("User-Agent", BROWSER_UA)
                        .header("Referer", embedUrl)
                        .get()
                        .build()
                NetworkModule.streamClient.newCall(request).execute().use { resp ->
                    val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                    if (contentType.startsWith("video/") || "mpegurl" in contentType) {
                        val finalUrl = resp.request.url.toString()
                        return@use ExtractedStream(
                            url = finalUrl,
                            headers = defaultHeaders(referer = embedUrl),
                            mimeType =
                                when {
                                    "mpegurl" in contentType -> MimeTypes.APPLICATION_M3U8
                                    "mp4" in contentType -> MimeTypes.VIDEO_MP4
                                    "webm" in contentType -> MimeTypes.VIDEO_WEBM
                                    else -> guessMimeType(finalUrl)
                                },
                        )
                    }
                    if (!resp.isSuccessful || !contentType.contains("html")) return@use null
                    val body = resp.body.string().take(256_000)
                    val unescaped = body.replace("\\/", "/")
                    for (pattern in HTML_MEDIA_PATTERNS) {
                        val match =
                            pattern
                                .findAll(unescaped)
                                .map { it.value.trimEnd('\\', '"', '\'', ';') }
                                .firstOrNull { isDirectMediaUrl(it) }
                        if (match != null) {
                            return@use ExtractedStream(
                                url = match,
                                headers = defaultHeaders(referer = resp.request.url.toString()),
                                mimeType = guessMimeType(match),
                            )
                        }
                    }
                    null
                }
            }.getOrNull()
        }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffWithHeadlessWebView(
        appContext: Context,
        embedUrl: String,
    ): ExtractedStream? =
        withTimeoutOrNull(SNIFF_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val resolved = AtomicBoolean(false)
                    val mainHandler = Handler(Looper.getMainLooper())
                    var webView: WebView? = null

                    fun finish(result: ExtractedStream?) {
                        if (!resolved.compareAndSet(false, true)) return
                        mainHandler.post {
                            webView?.let { wv ->
                                val _ =
                                    runCatching {
                                        wv.stopLoading()
                                        wv.loadUrl("about:blank")
                                        wv.destroy()
                                    }
                            }
                            webView = null
                        }
                        if (cont.isActive) cont.resume(result)
                    }

                    cont.invokeOnCancellation {
                        finish(null)
                    }

                    val wv =
                        runCatching { WebView(appContext) }.getOrNull()
                            ?: run {
                                finish(null)
                                return@suspendCancellableCoroutine
                            }
                    webView = wv

                    wv.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadsImagesAutomatically = false
                        blockNetworkImage = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        userAgentString = BROWSER_UA
                    }

                    wv.webViewClient =
                        object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString().orEmpty()
                                if (isDirectMediaUrl(reqUrl)) {
                                    val reqHeaders = request?.requestHeaders.orEmpty()
                                    val referer = reqHeaders["Referer"] ?: reqHeaders["referer"] ?: embedUrl
                                    val cookie =
                                        runCatching { CookieManager.getInstance().getCookie(reqUrl) }
                                            .getOrNull()
                                    val mergedHeaders =
                                        defaultHeaders(referer = referer, cookie = cookie).toMutableMap()
                                    reqHeaders.forEach { (k, v) ->
                                        if (k.equals("Authorization", true) || k.equals("Origin", true)) {
                                            mergedHeaders[k] = v
                                        }
                                    }
                                    finish(
                                        ExtractedStream(
                                            url = reqUrl,
                                            headers = mergedHeaders,
                                            mimeType = guessMimeType(reqUrl),
                                        ),
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(
                                view: WebView?,
                                url: String?,
                            ) {
                                super.onPageFinished(view, url)
                                if (resolved.get()) return
                                val js =
                                    """
                                    (function() {
                                      var v = document.querySelector('video');
                                      if (v) {
                                        if (v.currentSrc) return v.currentSrc;
                                        if (v.src) return v.src;
                                        var s = v.querySelector('source');
                                        if (s && s.src) return s.src;
                                        try { v.play(); } catch(e) {}
                                      }
                                      var btn = document.querySelector('.play-button, .vjs-big-play-button, .plyr__control--overlaid, [aria-label="Play"]');
                                      if (btn) { try { btn.click(); } catch(e) {} }
                                      return '';
                                    })();
                                    """.trimIndent()
                                view?.evaluateJavascript(js) { raw ->
                                    val cleaned = raw?.trim('"')?.replace("\\/", "/").orEmpty()
                                    if (isDirectMediaUrl(cleaned)) {
                                        val cookie =
                                            runCatching { CookieManager.getInstance().getCookie(cleaned) }
                                                .getOrNull()
                                        finish(
                                            ExtractedStream(
                                                url = cleaned,
                                                headers = defaultHeaders(referer = url ?: embedUrl, cookie = cookie),
                                                mimeType = guessMimeType(cleaned),
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                    wv.loadUrl(embedUrl)
                }
            }
        }
}

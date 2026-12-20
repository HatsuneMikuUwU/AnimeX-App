package com.uwu.animex.core.network

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object NetworkModule {
    private val tlsOnly = listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS)
    private val maintenanceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val POOL_MAX_IDLE = 16
    private const val POOL_KEEP_ALIVE_MIN = 5L

    private const val IMAGE_MAX_AGE_S = 30L * 24 * 60 * 60
    private const val IMAGE_CALL_TIMEOUT_S = 40L

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val ANIMEIN_UA =
        "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Mobile Safari/537.36 ANIMEIN/5.3.1"

    private const val ANIMEIN_CLIENT = "android"

    private val redactedQueryKeys = setOf("token", "key", "api_key", "apikey", "secret", "auth", "code", "password")

    private fun sanitizeUrl(request: Request): String {
        val url = request.url
        val path = url.encodedPath.ifBlank { "/" }
        val queryNames = url.queryParameterNames
        if (queryNames.isEmpty()) return "${url.host}$path"
        val query =
            queryNames.joinToString("&") { name ->
                val lower = name.lowercase()
                if (redactedQueryKeys.any { lower.contains(it) }) {
                    "$name=***"
                } else {
                    "$name=${url.queryParameter(name).orEmpty().take(32)}"
                }
            }
        return "${url.host}$path?$query"
    }

    private fun liveLogInterceptor(tag: String) =
        Interceptor { chain ->
            val req = chain.request()
            val target = sanitizeUrl(req)
            val startNs = System.nanoTime()
            try {
                val res = chain.proceed(req)
                val ms = (System.nanoTime() - startNs) / 1_000_000L
                val line = "[$tag] ${req.method} ${res.code} (${ms}ms) $target"
                when {
                    res.code >= 500 -> Log.e("Network", line)
                    res.code >= 400 -> Log.w("Network", line)
                    else -> Log.i("Network", line)
                }
                res
            } catch (e: Exception) {
                val ms = (System.nanoTime() - startNs) / 1_000_000L
                Log.e(
                    "Network",
                    "[$tag] ${req.method} FAILED (${ms}ms) $target — ${e.javaClass.simpleName}: ${e.message.orEmpty()}",
                )
                throw e
            }
        }

    private fun withBrowserUa(request: Request): Request.Builder {
        val builder = request.newBuilder()
        val ua = request.header("User-Agent")
        if (ua.isNullOrBlank() || ua.contains("okhttp", ignoreCase = true)) {
            builder.header("User-Agent", BROWSER_UA)
        }
        return builder
    }

    private val rateLimiter = HostRateLimiterInterceptor()

    val client: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .connectionSpecs(tlsOnly)
            .dns(DohDns)
            .connectionPool(ConnectionPool(POOL_MAX_IDLE, POOL_KEEP_ALIVE_MIN, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(RetryInterceptor(rateLimiter = rateLimiter))
            .addInterceptor(rateLimiter)
            .build()
    }

    private fun dispatcher(
        maxRequests: Int,
        perHost: Int,
    ) = Dispatcher().apply {
        this.maxRequests = maxRequests
        this.maxRequestsPerHost = perHost
    }

    val apiClient: OkHttpClient by lazy {
        client
            .newBuilder()
            .dispatcher(dispatcher(maxRequests = 32, perHost = 12))
            .connectTimeout(20, TimeUnit.SECONDS)
            .callTimeout(75, TimeUnit.SECONDS)
            .addInterceptor(liveLogInterceptor("API"))
            .addInterceptor { chain ->
                val req = chain.request()
                val builder = req.newBuilder()
                val ua = req.header("User-Agent")
                if (ua.isNullOrBlank() || ua.contains("okhttp", ignoreCase = true)) {
                    builder.header("User-Agent", ANIMEIN_UA)
                }
                if (req.header("X-Animein-Client").isNullOrBlank()) {
                    builder.header("X-Animein-Client", ANIMEIN_CLIENT)
                }
                if (req.header("Accept").isNullOrBlank()) {
                    builder.header("Accept", "application/json")
                }
                chain.proceed(builder.build())
            }.build()
    }

    val streamClient: OkHttpClient by lazy {
        client
            .newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .addInterceptor(liveLogInterceptor("STREAM"))
            .addInterceptor { chain ->
                val builder = withBrowserUa(chain.request())
                chain.proceed(builder.build())
            }.build()
    }

    fun evictConnectionsForDnsChange() {
        maintenanceScope.launch { client.connectionPool.evictAll() }
    }

    val imageClient: OkHttpClient by lazy {
        client
            .newBuilder()
            .dispatcher(dispatcher(maxRequests = 64, perHost = 16))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(IMAGE_CALL_TIMEOUT_S, TimeUnit.SECONDS)
            .apply {
                interceptors().removeAll { it is RetryInterceptor }
                addInterceptor(RetryInterceptor(maxRetries = 1, baseDelayMs = 300L, maxRetryAfterMs = 3_000L))
            }.addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                if (!response.isSuccessful) {
                    response
                } else {
                    response
                        .newBuilder()
                        .removeHeader("Pragma")
                        .removeHeader("Expires")
                        .header("Cache-Control", "public, max-age=$IMAGE_MAX_AGE_S")
                        .build()
                }
            }.build()
    }
}

package com.uwu.animex.core.network

import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.UnknownServiceException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class RetryInterceptor(
    private val maxRetries: Int = 3,
    private val baseDelayMs: Long = 500L,
    private val maxRetryAfterMs: Long = 15_000L,
    private val maxIoRetries: Int = 1,
    private val rateLimiter: HostRateLimiterInterceptor? = null,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var attempt = 0
        var ioAttempt = 0
        while (true) {
            var retryAfterMs = 0L
            var deferToRateLimiter = false
            try {
                val response = chain.proceed(request)
                if (!request.isRetrySafe() || !response.shouldRetry()) return response
                if (attempt >= maxRetries) return response
                if (response.code == 429) {
                    val hostCooldownMs = rateLimiter?.cooldownRemainingMs(request.url.host) ?: 0L
                    if (hostCooldownMs > HostRateLimiterInterceptor.MAX_QUEUE_WAIT_MS) {
                        return response
                    }
                    if (hostCooldownMs > 0L) {
                        deferToRateLimiter = true
                    }
                }
                retryAfterMs = if (deferToRateLimiter) 0L else parseRetryAfterMs(response)
                response.close()
            } catch (e: IOException) {
                val giveUp =
                    e is ApiException ||
                        !request.isRetrySafe() ||
                        attempt >= maxRetries ||
                        ioAttempt >= maxIoRetries ||
                        chain.call().isCanceled() ||
                        e is UnknownServiceException ||
                        !ConnectivityMonitor.isOnline()
                if (giveUp) throw e
                ioAttempt++
            }

            attempt++
            if (!deferToRateLimiter) {
                val backoff = baseDelayMs shl (attempt - 1).coerceAtMost(4)
                val jitter = (0..(backoff / 4).coerceAtLeast(1).toInt()).random()
                try {
                    chain.call().sleepCancellable(maxOf(retryAfterMs, backoff + jitter))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw IOException(AppStrings.get(R.string.str_retry_cancelled))
                }
            }
            if (chain.call().isCanceled()) throw IOException(AppStrings.get(R.string.str_request_cancelled))
        }
    }

    private fun Request.isRetrySafe(): Boolean {
        if (body?.isOneShot() == true) return false
        return method == "GET" || method == "HEAD" || !header("Idempotency-Key").isNullOrBlank()
    }

    private fun Response.shouldRetry(): Boolean = code == 429 || code in TRANSIENT_SERVER

    private fun parseRetryAfterMs(response: Response): Long {
        val raw = response.header("Retry-After")?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        val deltaSeconds = raw.toLongOrNull()
        val requestedMs =
            if (deltaSeconds != null) {
                if (deltaSeconds <= 0L) {
                    0L
                } else {
                    (deltaSeconds.coerceAtMost(maxRetryAfterMs / 1_000L + 1L) * 1_000L)
                }
            } else {
                val dateMs = runCatching {
                    SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
                        .apply {
                            isLenient = false
                            timeZone = TimeZone.getTimeZone("GMT")
                        }.parse(raw)
                        ?.time
                }.getOrNull() ?: return 0L
                (dateMs - System.currentTimeMillis()).coerceAtLeast(0L)
            }
        return requestedMs.coerceAtMost(maxRetryAfterMs)
    }

    companion object {
        private val TRANSIENT_SERVER = setOf(408, 502, 503, 504)
    }
}

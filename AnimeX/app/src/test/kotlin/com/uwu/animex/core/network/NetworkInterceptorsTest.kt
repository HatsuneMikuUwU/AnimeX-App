package com.uwu.animex.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class NetworkInterceptorsTest {
    private fun reply(
        chain: Interceptor.Chain,
        code: Int,
        headers: Map<String, String> = emptyMap(),
    ): Response =
        Response
            .Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .body("".toResponseBody())
            .build()

    private fun client(
        first: Interceptor,
        terminal: Interceptor,
    ) = OkHttpClient
        .Builder()
        .addInterceptor(first)
        .addInterceptor(terminal)
        .build()

    private fun get(url: String = "http://example.test/") = Request.Builder().url(url).build()

    @Test
    fun retriesTransientStatusThenSucceeds() {
        val calls = AtomicInteger()
        val c =
            client(
                RetryInterceptor(maxRetries = 3, baseDelayMs = 1L),
                Interceptor { chain ->
                    reply(chain, if (calls.incrementAndGet() == 1) 503 else 200)
                },
            )
        c.newCall(get()).execute().use { assertEquals(200, it.code) }
        assertEquals(2, calls.get())
    }

    @Test
    fun stopsAfterMaxRetries() {
        val calls = AtomicInteger()
        val c =
            client(
                RetryInterceptor(maxRetries = 2, baseDelayMs = 1L),
                Interceptor { chain ->
                    calls.incrementAndGet()
                    reply(chain, 503)
                },
            )
        c.newCall(get()).execute().use { assertEquals(503, it.code) }
        assertEquals(3, calls.get())
    }

    @Test
    fun doesNotRetryPostOrClientErrors() {
        val calls = AtomicInteger()
        val c =
            client(
                RetryInterceptor(baseDelayMs = 1L),
                Interceptor { chain ->
                    calls.incrementAndGet()
                    reply(chain, if (chain.request().method == "POST") 503 else 404)
                },
            )
        val post = Request
            .Builder()
            .url("http://example.test/")
            .post("x".toRequestBody())
            .build()
        c.newCall(post).execute().use { assertEquals(503, it.code) }
        c.newCall(get()).execute().use { assertEquals(404, it.code) }
        assertEquals(2, calls.get())
    }

    @Test
    fun apiExceptionIsRethrownWithoutRetry() {
        val calls = AtomicInteger()
        val c =
            client(
                RetryInterceptor(baseDelayMs = 1L),
                Interceptor {
                    calls.incrementAndGet()
                    throw ApiException.Http(429)
                },
            )
        assertThrows(ApiException.Http::class.java) { c.newCall(get()).execute() }
        assertEquals(1, calls.get())
    }

    @Test
    fun honoursRetryAfterHeader() {
        val calls = AtomicInteger()
        val c =
            client(
                RetryInterceptor(baseDelayMs = 1L),
                Interceptor { chain ->
                    if (calls.incrementAndGet() ==
                        1
                    ) {
                        reply(chain, 503, mapOf("Retry-After" to "1"))
                    } else {
                        reply(chain, 200)
                    }
                },
            )
        val start = System.nanoTime()
        c.newCall(get()).execute().use { assertEquals(200, it.code) }
        assertTrue((System.nanoTime() - start) / 1_000_000L >= 900L)
    }

    @Test
    fun rateLimiterFailsFastOnLongCooldown() {
        val c =
            client(
                HostRateLimiterInterceptor(),
                Interceptor { chain ->
                    reply(chain, 429, mapOf("Retry-After" to "30"))
                },
            )
        val url = "https://api.tenrai.org/x"
        c.newCall(get(url)).execute().use { assertEquals(429, it.code) }
        val start = System.nanoTime()
        val ex = assertThrows(ApiException.Http::class.java) { c.newCall(get(url)).execute() }
        assertEquals(429, ex.code)
        assertTrue((System.nanoTime() - start) / 1_000_000L < 1_000L)
    }

    @Test
    fun sleepCancellableReturnsImmediatelyWhenCanceled() {
        val call = OkHttpClient().newCall(get())
        call.cancel()
        val start = System.nanoTime()
        call.sleepCancellable(10_000L)
        assertTrue((System.nanoTime() - start) / 1_000_000L < 1_000L)
    }

    @Test
    fun sleepCancellableWaitsWhenNotCanceled() {
        val call = OkHttpClient().newCall(get())
        val start = System.nanoTime()
        call.sleepCancellable(300L)
        assertTrue((System.nanoTime() - start) / 1_000_000L >= 250L)
    }
}

package com.uwu.animex.core.network

import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/**
 * Host-level rate-limit gate with AniSync-style stale-aware headroom tracking,
 * burst spacing, and jitter so parallel callers never overshoot shared per-minute
 * windows (especially AniList's 30 req/min degraded limit).
 */
class HostRateLimiterInterceptor : Interceptor {
    private class HostPolicy(
        val minIntervalMs: Long,
        val maxCooldownMs: Long,
        val trackHeadroom: Boolean = false,
    )

    private class HostState(
        val policy: HostPolicy,
        var nextAllowedMs: Long = 0L,
        var blockedUntilMs: Long = 0L,
        var currentIntervalMs: Long = policy.minIntervalMs,
        var lastRemaining: Int? = null,
        var resetAtMs: Long = 0L,
        var inFlight: Int = 0,
    )

    private val states =
        mapOf(
            "graphql.anilist.co" to
                HostState(
                    HostPolicy(
                        minIntervalMs = 250L,
                        maxCooldownMs = 60_000L,
                        trackHeadroom = true,
                    ),
                ),
            "api.myanimelist.net" to HostState(HostPolicy(minIntervalMs = 350L, maxCooldownMs = 30_000L)),
            "api.aniskip.com" to HostState(HostPolicy(minIntervalMs = 150L, maxCooldownMs = 15_000L)),
            "api.tenrai.org" to HostState(HostPolicy(minIntervalMs = 300L, maxCooldownMs = 30_000L)),
        )

    // Host ANIMEIN: tanpa jeda proaktif (minInterval 0), hanya bereaksi pada 429 / header X-RateLimit.
    private val suffixStates =
        listOf(
            ".animein.net" to HostState(HostPolicy(minIntervalMs = 0L, maxCooldownMs = 20_000L)),
        )

    private fun stateFor(host: String): HostState? =
        states[host] ?: suffixStates.firstOrNull { host.endsWith(it.first) }?.second

    fun cooldownRemainingMs(host: String): Long {
        val state = stateFor(host.lowercase()) ?: return 0L
        return synchronized(state) {
            (state.blockedUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host.lowercase()
        val state = stateFor(host) ?: return chain.proceed(request)

        acquireSlot(state, chain)
        return try {
            val response = chain.proceed(request)
            updateFromResponse(state, response)
            response
        } finally {
            synchronized(state) {
                state.inFlight = (state.inFlight - 1).coerceAtLeast(0)
            }
        }
    }

    private fun acquireSlot(
        state: HostState,
        chain: Interceptor.Chain,
    ) {
        val priority = AmbientRequestPriority.currentForThread()
        val waitMs =
            synchronized(state) {
                val now = System.currentTimeMillis()
                if (state.resetAtMs > 0L && now >= state.resetAtMs) {
                    state.lastRemaining = null
                    state.resetAtMs = 0L
                    state.currentIntervalMs = state.policy.minIntervalMs
                }

                val reserve =
                    when (priority) {
                        RequestPriority.Interactive -> 1
                        RequestPriority.Prefetch -> PREFETCH_RESERVE
                        RequestPriority.Background -> BACKGROUND_RESERVE
                    }

                // Background & prefetch yield immediately when cooldown is active or headroom is reserved for the UI.
                if (priority != RequestPriority.Interactive) {
                    val rem = state.lastRemaining
                    val lowHeadroom =
                        state.policy.trackHeadroom &&
                            rem != null &&
                            rem - state.inFlight <= reserve &&
                            state.resetAtMs > now
                    if (state.blockedUntilMs > now || lowHeadroom) {
                        return@synchronized -1L
                    }
                }

                // Stale-aware headroom: subtract currently in-flight requests from the last
                // server-reported remaining count so parallel callers do not overshoot together.
                val headroomBlockUntil =
                    if (state.policy.trackHeadroom) {
                        val rem = state.lastRemaining
                        if (rem != null && rem - state.inFlight <= reserve && state.resetAtMs > now) {
                            state.resetAtMs
                        } else {
                            0L
                        }
                    } else {
                        0L
                    }

                val slotAt = maxOf(now, state.nextAllowedMs, state.blockedUntilMs, headroomBlockUntil)
                val baseWait = (slotAt - now).coerceAtLeast(0L)
                if (baseWait > MAX_QUEUE_WAIT_MS) {
                    -1L
                } else {
                    val jitter = if (baseWait > 0L) Random.nextLong(0L, JITTER_MS + 1L) else 0L
                    state.nextAllowedMs = slotAt + state.currentIntervalMs
                    state.inFlight++
                    baseWait + jitter
                }
            }
        // Cooldown terlalu lama: gagal cepat (UI menampilkan "server sibuk") daripada menahan thread.
        if (waitMs < 0L) throw ApiException.Http(429)
        if (waitMs == 0L) return
        if (chain.call().isCanceled()) {
            synchronized(state) { state.inFlight = (state.inFlight - 1).coerceAtLeast(0) }
            throw IOException(AppStrings.get(R.string.str_request_cancelled))
        }
        try {
            chain.call().sleepCancellable(waitMs)
        } catch (_: InterruptedException) {
            synchronized(state) { state.inFlight = (state.inFlight - 1).coerceAtLeast(0) }
            Thread.currentThread().interrupt()
            throw IOException(AppStrings.get(R.string.str_request_cancelled))
        }
        if (chain.call().isCanceled()) {
            synchronized(state) { state.inFlight = (state.inFlight - 1).coerceAtLeast(0) }
            throw IOException(AppStrings.get(R.string.str_request_cancelled))
        }
    }

    private fun updateFromResponse(
        state: HostState,
        response: Response,
    ) {
        val now = System.currentTimeMillis()
        val remaining = response.header("X-RateLimit-Remaining")?.trim()?.toIntOrNull()
        val resetEpochSec = response.header("X-RateLimit-Reset")?.trim()?.toLongOrNull()
        val resetAtMs = resetEpochSec?.let { it * 1_000L } ?: 0L
        val resetMs = if (resetAtMs > now) resetAtMs - now else null
        val retryAfterMs = parseRetryAfterMs(response, state.policy.maxCooldownMs)

        synchronized(state) {
            if (resetAtMs > now) {
                state.resetAtMs = resetAtMs
            }
            if (remaining != null) {
                state.lastRemaining = remaining
            }

            if (response.code == 429) {
                val cooldownMs =
                    when {
                        retryAfterMs > 0L -> retryAfterMs
                        resetMs != null && resetMs > 0L -> resetMs
                        else -> DEFAULT_429_COOLDOWN_MS
                    }.coerceIn(1_000L, state.policy.maxCooldownMs)
                state.blockedUntilMs = maxOf(state.blockedUntilMs, now + cooldownMs)
                state.lastRemaining = 0
                state.currentIntervalMs = (state.currentIntervalMs * 2L).coerceAtMost(MAX_ADAPTIVE_INTERVAL_MS)
                return
            }

            if (remaining != null) {
                when {
                    remaining <= 0 -> {
                        val cooldownMs =
                            (resetMs ?: DEFAULT_EMPTY_BUCKET_COOLDOWN_MS)
                                .coerceIn(1_000L, state.policy.maxCooldownMs)
                        state.blockedUntilMs = maxOf(state.blockedUntilMs, now + cooldownMs)
                    }
                    remaining <= LOW_BUDGET_THRESHOLD -> {
                        val paced =
                            if (resetMs != null && resetMs > 0L) {
                                resetMs / (remaining + 1)
                            } else {
                                state.policy.minIntervalMs * 2L
                            }
                        state.currentIntervalMs =
                            paced.coerceIn(state.policy.minIntervalMs, MAX_ADAPTIVE_INTERVAL_MS)
                    }
                    else -> {
                        state.currentIntervalMs = state.policy.minIntervalMs
                    }
                }
            } else if (response.isSuccessful) {
                state.currentIntervalMs = state.policy.minIntervalMs
            }
        }
    }

    private fun parseRetryAfterMs(
        response: Response,
        maxMs: Long,
    ): Long {
        val raw = response.header("Retry-After")?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        val deltaSeconds = raw.toLongOrNull()
        val requestedMs =
            if (deltaSeconds != null) {
                if (deltaSeconds <= 0L) 0L else deltaSeconds.coerceAtMost(maxMs / 1_000L + 1L) * 1_000L
            } else {
                val dateMs =
                    runCatching {
                        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
                            .apply {
                                isLenient = false
                                timeZone = TimeZone.getTimeZone("GMT")
                            }.parse(raw)
                            ?.time
                    }.getOrNull() ?: return 0L
                (dateMs - System.currentTimeMillis()).coerceAtLeast(0L)
            }
        return requestedMs.coerceAtMost(maxMs)
    }

    companion object {
        internal const val MAX_QUEUE_WAIT_MS = 20_000L
        private const val LOW_BUDGET_THRESHOLD = 8
        private const val PREFETCH_RESERVE = 3
        private const val BACKGROUND_RESERVE = 6
        private const val DEFAULT_429_COOLDOWN_MS = 5_000L
        private const val DEFAULT_EMPTY_BUCKET_COOLDOWN_MS = 2_000L
        private const val MAX_ADAPTIVE_INTERVAL_MS = 3_000L
        private const val JITTER_MS = 80L
    }
}

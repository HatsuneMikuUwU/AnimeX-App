package com.uwu.animex.core.network

import okhttp3.Response
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun parseRetryAfterMs(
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

package com.uwu.animex.core.cache

private const val MINUTE_MS = 60 * 1000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

enum class RefreshMode {
    AUTOMATIC,
    DATA_SAVER,
    MANUAL,
}

sealed interface CacheStrategy {
    data object CacheOnly : CacheStrategy

    data object NetworkOnly : CacheStrategy

    data object CacheFirst : CacheStrategy

    data object CacheAndNetwork : CacheStrategy

    data class CacheAndNetworkIfStale(
        val staleAfterMs: Long,
    ) : CacheStrategy
}

enum class CacheKind(
    val ttlMs: Long,
) {
    HOME(15 * MINUTE_MS),
    SEARCH(10 * MINUTE_MS),
    LIST(6 * HOUR_MS),
    EPISODES(30 * MINUTE_MS),
    DETAIL(DAY_MS),
    STABLE(7 * DAY_MS),
}

object CachePolicy {
    const val PULL_COOLDOWN_MS = 10 * 1000L

    @Volatile
    var mode: RefreshMode = RefreshMode.AUTOMATIC

    val prefetchEnabled: Boolean
        get() = mode == RefreshMode.AUTOMATIC

    fun ttlMs(kind: CacheKind): Long =
        when (mode) {
            RefreshMode.AUTOMATIC -> kind.ttlMs
            RefreshMode.DATA_SAVER -> kind.ttlMs * 3L
            RefreshMode.MANUAL -> Long.MAX_VALUE
        }

    /**
     * Berapa lama data yang sudah kedaluwarsa boleh langsung ditampilkan sambil
     * diperbarui di latar belakang. 0 = jangan pernah tampilkan data basi
     * (pencarian dan daftar episode harus terasa segar).
     */
    fun staleWhileRevalidateMs(kind: CacheKind): Long =
        when (kind) {
            CacheKind.SEARCH, CacheKind.EPISODES -> 0L
            else -> {
                val base = ttlMs(kind)
                if (base == Long.MAX_VALUE) Long.MAX_VALUE else base * 2L
            }
        }
}

package com.uwu.animex.core.cache

private const val MINUTE_MS = 60 * 1000L
private const val HOUR_MS = 60 * MINUTE_MS

enum class CacheKind(
    val ttlMs: Long,
) {
    HOME(HOUR_MS),
    SEARCH(30 * MINUTE_MS),
    LIST(6 * HOUR_MS),
    EPISODES(3 * HOUR_MS),
    DETAIL(12 * HOUR_MS),
    STABLE(24 * HOUR_MS),
}

object CachePolicy {
    fun ttlMs(kind: CacheKind): Long = kind.ttlMs

    /**
     * Berapa lama data yang sudah kedaluwarsa boleh langsung ditampilkan sambil
     * diperbarui di latar belakang. 0 = jangan pernah tampilkan data basi
     * (pencarian dan daftar episode harus terasa segar).
     */
    fun staleWhileRevalidateMs(kind: CacheKind): Long =
        when (kind) {
            CacheKind.SEARCH, CacheKind.EPISODES -> 0L
            else -> kind.ttlMs * 2
        }
}

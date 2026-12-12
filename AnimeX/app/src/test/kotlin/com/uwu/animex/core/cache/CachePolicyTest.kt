package com.uwu.animex.core.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CachePolicyTest {
    @Test
    fun searchAndEpisodesNeverServeStale() {
        assertEquals(0L, CachePolicy.staleWhileRevalidateMs(CacheKind.SEARCH))
        assertEquals(0L, CachePolicy.staleWhileRevalidateMs(CacheKind.EPISODES))
    }

    @Test
    fun otherKindsAllowTwiceTheTtl() {
        for (kind in CacheKind.entries) {
            if (kind == CacheKind.SEARCH || kind == CacheKind.EPISODES) continue
            val swr = CachePolicy.staleWhileRevalidateMs(kind)
            assertEquals(kind.ttlMs * 2, swr)
            assertTrue(swr > CachePolicy.ttlMs(kind))
        }
    }
}

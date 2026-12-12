package com.uwu.animex.core.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TtlCacheTest {
    private var now = 0L

    private fun cache(
        maxEntries: Int = 2,
        ttl: Long = 1_000L,
    ) = TtlCache<String, String>(maxEntries, { ttl }, { now })

    @Test
    fun returnsValueUntilTtlElapses() {
        val c = cache()
        c.put("a", "v")
        now = 999L
        assertEquals("v", c.get("a"))
        now = 1_000L
        assertNull(c.get("a"))
        assertEquals(0, c.size)
    }

    @Test
    fun evictsLeastRecentlyUsedWhenFull() {
        val c = cache(maxEntries = 2)
        c.put("a", "1")
        c.put("b", "2")
        c.get("a")
        c.put("c", "3")
        assertNull(c.get("b"))
        assertEquals("1", c.get("a"))
        assertEquals("3", c.get("c"))
    }

    @Test
    fun zeroTtlDisablesCaching() {
        val c = cache(ttl = 0L)
        c.put("a", "v")
        assertNull(c.get("a"))
    }

    @Test
    fun purgeExpiredReturnsRemovedCount() {
        val c = cache(maxEntries = 5)
        c.put("a", "1")
        now = 500L
        c.put("b", "2")
        now = 1_200L
        assertEquals(1, c.purgeExpired())
        assertEquals("2", c.get("b"))
    }
}

package com.uwu.animex.core.cache

import kotlin.time.Duration

/**
 * Tracks whether a revisited screen or pull-to-refresh gesture is due for a fresh network call.
 */
class RevisitCooldown(
    private val lifetime: () -> Duration,
    private val wallClock: () -> Long = System::currentTimeMillis,
) {
    constructor(lifetime: Duration, wallClock: () -> Long = System::currentTimeMillis) : this({ lifetime }, wallClock)

    @Volatile
    private var fetchedAt: Long? = null

    fun due(within: Duration = lifetime()): Boolean {
        val at = fetchedAt ?: return true
        val age = wallClock() - at
        return age !in 0 until within.inWholeMilliseconds
    }

    fun fetched() {
        fetchedAt = wallClock()
    }

    fun forget() {
        fetchedAt = null
    }
}

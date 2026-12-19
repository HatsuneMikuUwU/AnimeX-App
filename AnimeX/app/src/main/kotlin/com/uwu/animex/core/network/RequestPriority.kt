package com.uwu.animex.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ThreadContextElement
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Request budget priority inspired by AniSync's RequestPriority:
 * - [Interactive]: direct user action, spends rate-limit headroom down to the last request.
 * - [Prefetch]: speculative preloading, yields when headroom gets tight.
 * - [Background]: periodic workers, yields early so background polling never starves the UI.
 */
enum class RequestPriority {
    Interactive,
    Prefetch,
    Background,
    ;

    fun isAtLeast(other: RequestPriority): Boolean = ordinal <= other.ordinal
}

class AmbientRequestPriority(
    val priority: RequestPriority,
) : AbstractCoroutineContextElement(Key),
    ThreadContextElement<RequestPriority?> {
    override fun updateThreadContext(context: CoroutineContext): RequestPriority? {
        val previous = threadLocal.get()
        threadLocal.set(priority)
        return previous
    }

    override fun restoreThreadContext(
        context: CoroutineContext,
        oldState: RequestPriority?,
    ) {
        if (oldState == null) {
            threadLocal.remove()
        } else {
            threadLocal.set(oldState)
        }
    }

    companion object Key : CoroutineContext.Key<AmbientRequestPriority> {
        private val threadLocal = ThreadLocal<RequestPriority?>()

        fun currentForThread(): RequestPriority = threadLocal.get() ?: RequestPriority.Interactive
    }
}

suspend fun <T> withRequestPriority(
    priority: RequestPriority,
    block: suspend CoroutineScope.() -> T,
): T = withContext(AmbientRequestPriority(priority), block)

suspend fun resolveRequestPriority(): RequestPriority =
    currentCoroutineContext()[AmbientRequestPriority]?.priority ?: RequestPriority.Interactive

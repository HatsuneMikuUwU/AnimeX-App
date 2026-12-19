package com.uwu.animex.core.notification

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.TimeUnit

/**
 * Adaptive polling cadence with dormancy slowdown (inspired by AniSync's NotificationCadence).
 *
 * - Stops polling when the toggle is off, system notification permission is revoked, or the app
 *   has not been opened for 30+ days.
 * - Gradually slows polling after 3 days and 14 days of inactivity, and restores the normal
 *   interval as soon as the user opens the app again.
 */
object NotificationCadence {
    enum class Action {
        CANCEL,
        KEEP,
        UPDATE,
    }

    private const val PREF_FILE = "notification_cadence"
    private const val KEY_LAST_OPENED = "last_opened_at"
    private const val KEY_PREFIX_SCHEDULED = "scheduled_"

    private val SLOW_AFTER_MS = TimeUnit.DAYS.toMillis(3)
    private val SLOWER_AFTER_MS = TimeUnit.DAYS.toMillis(14)
    private val PAUSE_AFTER_MS = TimeUnit.DAYS.toMillis(30)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)

    fun sinceOpenedMs(context: Context): Long {
        val p = prefs(context)
        val openedAt = p.getLong(KEY_LAST_OPENED, 0L)
        if (openedAt == 0L) {
            p.edit().putLong(KEY_LAST_OPENED, System.currentTimeMillis()).apply()
            return 0L
        }
        return (System.currentTimeMillis() - openedAt).coerceAtLeast(0L)
    }

    /**
     * Marks the app as opened now. Returns true if the app was previously in dormancy
     * (>= 3 days idle) so background workers can restore their normal polling cadence.
     */
    fun markOpened(context: Context): Boolean {
        val p = prefs(context)
        val prev = p.getLong(KEY_LAST_OPENED, 0L)
        val now = System.currentTimeMillis()
        p.edit().putLong(KEY_LAST_OPENED, now).apply()
        return prev > 0L && (now - prev) >= SLOW_AFTER_MS
    }

    fun effectiveMinutes(
        context: Context,
        enabled: Boolean,
        baseMinutes: Long,
        slowMinutes: Long,
        slowerMinutes: Long,
    ): Long? {
        if (!enabled || !AppNotifier.canPost(context)) return null
        val idleMs = sinceOpenedMs(context)
        return when {
            idleMs < SLOW_AFTER_MS -> baseMinutes
            idleMs < SLOWER_AFTER_MS -> maxOf(baseMinutes, slowMinutes)
            idleMs < PAUSE_AFTER_MS -> maxOf(baseMinutes, slowerMinutes)
            else -> null
        }
    }

    fun scheduledMinutes(
        context: Context,
        workerKey: String,
    ): Long = prefs(context).getLong(KEY_PREFIX_SCHEDULED + workerKey, 0L)

    fun setScheduledMinutes(
        context: Context,
        workerKey: String,
        minutes: Long,
    ) {
        prefs(context).edit().putLong(KEY_PREFIX_SCHEDULED + workerKey, minutes).apply()
    }

    fun action(
        effectiveMinutes: Long?,
        scheduledMinutes: Long,
    ): Action =
        when {
            effectiveMinutes == null -> Action.CANCEL
            effectiveMinutes == scheduledMinutes -> Action.KEEP
            else -> Action.UPDATE
        }
}

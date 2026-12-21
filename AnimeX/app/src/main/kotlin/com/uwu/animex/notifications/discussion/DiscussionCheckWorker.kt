package com.uwu.animex.notifications.discussion

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.uwu.animex.core.network.RequestPriority
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.withRequestPriority
import com.uwu.animex.core.notification.NotificationCadence
import com.uwu.animex.core.notification.NotificationPrefs
import java.util.concurrent.TimeUnit

class DiscussionCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        NotificationPrefs.init(app)
        val prefs = NotificationPrefs.state.value
        val enabled = prefs.enabled && prefs.discussions
        if (!adjust(app, enabled)) return Result.success()
        return runSuspendCatching {
            withRequestPriority(RequestPriority.Background) { DiscussionNotificationService.checkAll(app) }
        }.fold({ Result.success() }, { Result.retry() })
    }

    companion object {
        private const val UNIQUE_NAME = "discussion_check"
        private const val BASE_INTERVAL_MINUTES = 15L
        private const val SLOW_INTERVAL_MINUTES = 60L
        private const val SLOWER_INTERVAL_MINUTES = 180L
        private const val BACKOFF_MINUTES = 10L

        fun sync(
            context: Context,
            enabled: Boolean,
        ) {
            val _ = runCatching {
                val app = context.applicationContext
                val manager = WorkManager.getInstance(app)
                val target =
                    NotificationCadence.effectiveMinutes(
                        context = app,
                        enabled = enabled,
                        baseMinutes = BASE_INTERVAL_MINUTES,
                        slowMinutes = SLOW_INTERVAL_MINUTES,
                        slowerMinutes = SLOWER_INTERVAL_MINUTES,
                    )
                val scheduled = NotificationCadence.scheduledMinutes(app, UNIQUE_NAME)
                when (NotificationCadence.action(target, scheduled)) {
                    NotificationCadence.Action.CANCEL -> {
                        manager.cancelUniqueWork(UNIQUE_NAME)
                        NotificationCadence.setScheduledMinutes(app, UNIQUE_NAME, 0L)
                    }
                    NotificationCadence.Action.KEEP -> enqueue(app, manager, target!!, ExistingPeriodicWorkPolicy.KEEP)
                    NotificationCadence.Action.UPDATE -> enqueue(
                        app,
                        manager,
                        target!!,
                        ExistingPeriodicWorkPolicy.UPDATE,
                    )
                }
            }
        }

        private fun adjust(
            app: Context,
            enabled: Boolean,
        ): Boolean {
            val target =
                NotificationCadence.effectiveMinutes(
                    context = app,
                    enabled = enabled,
                    baseMinutes = BASE_INTERVAL_MINUTES,
                    slowMinutes = SLOW_INTERVAL_MINUTES,
                    slowerMinutes = SLOWER_INTERVAL_MINUTES,
                )
            val scheduled = NotificationCadence.scheduledMinutes(app, UNIQUE_NAME)
            if (NotificationCadence.action(target, scheduled) != NotificationCadence.Action.KEEP) {
                sync(app, enabled)
            }
            return target != null
        }

        private fun enqueue(
            app: Context,
            manager: WorkManager,
            minutes: Long,
            policy: ExistingPeriodicWorkPolicy,
        ) {
            val request =
                PeriodicWorkRequestBuilder<DiscussionCheckWorker>(minutes, TimeUnit.MINUTES)
                    .setInitialDelay(minutes, TimeUnit.MINUTES)
                    .setConstraints(
                        Constraints
                            .Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build(),
                    ).setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF_MINUTES, TimeUnit.MINUTES)
                    .build()
            manager.enqueueUniquePeriodicWork(UNIQUE_NAME, policy, request)
            NotificationCadence.setScheduledMinutes(app, UNIQUE_NAME, minutes)
        }
    }
}

package com.uwu.animex

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.core.cache.CacheMaintenanceWorker
import com.uwu.animex.core.crash.AppLogManager
import com.uwu.animex.core.crash.CrashLogManager
import com.uwu.animex.core.image.AnimeXImageLoader
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.DohSettings
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.notification.BackgroundNotifications
import com.uwu.animex.core.notification.NotificationPrefs
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.discord.DiscordRpcPrefs
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.CuplixSaved
import com.uwu.animex.data.local.CuplixWatched
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.local.NekopoiPrefs
import com.uwu.animex.data.local.Onboarding
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.local.SearchHistory
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.tracker.TrackerOutbox
import com.uwu.animex.data.update.AppUpdate
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.discussion.DiscussionNotificationService
import com.uwu.animex.notifications.schedule.EpisodeNotificationService
import com.uwu.animex.notifications.subscription.NotificationHistory
import com.uwu.animex.sync.AccountManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AnimeXApp :
    Application(),
    SingletonImageLoader.Factory {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguagePrefs.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()

        AppLanguagePrefs.init(this)
        if (CrashLogManager.isCrashProcess(this)) return
        CrashLogManager.install(this)
        AppLogManager.start(this)

        // Core & network
        DohSettings.init(this)
        ConnectivityMonitor.init(this)
        UserSession.init(this)
        AppCache.init(this)
        CacheMaintenanceWorker.schedule(this)

        // Preferences & UI settings
        Appearance.init(this)
        Onboarding.init(this)
        SyncSourcePref.init(this)
        AnimeinAccountPrefs.init(this)
        CuplixPrefs.init(this)
        NekopoiPrefs.init(this)
        HomeSectionPrefs.init(this)
        PlayerPrefs.init(this)
        DiscordRpcPrefs.init(this)

        // Accounts, trackers & local stores
        AccountManager.init(this)
        Mal.init(this)
        AniList.init(this)
        ArtworkOverrides.init(this)
        Bookmarks.init(this)
        History.init(this)
        Progress.init(this)
        SearchHistory.init(this)
        CuplixSaved.init(this)
        CuplixWatched.init(this)
        Downloads.init(this)
        TrackerOutbox.init(this)

        // Notifications & updates
        NotificationPrefs.init(this)
        NotificationHistory.init(this)
        AppNotifier.createChannels(this)
        EpisodeAlerts.init(this)
        BackgroundNotifications.sync(this)
        EpisodeNotificationService.init(this)
        DiscussionNotificationService.init(this)
        AppUpdate.init(this)

        AppScope.io.launch {
            delay(MAINTENANCE_DELAY_MS)
            AppCache.maintain(this@AnimeXApp)
        }
    }

    private companion object {
        const val MAINTENANCE_DELAY_MS = 5_000L
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        AppCache.trimMemory(this, level)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = AnimeXImageLoader.create(context)
}

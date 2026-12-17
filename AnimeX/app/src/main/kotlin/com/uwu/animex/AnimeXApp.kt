package com.uwu.animex

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.core.crash.AppLogManager
import com.uwu.animex.core.crash.CrashLogManager
import com.uwu.animex.core.image.AnimeXImageLoader
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.DohSettings
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.notification.BackgroundNotifications
import com.uwu.animex.core.notification.NotificationPrefs
import com.uwu.animex.data.api.AniSkip
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.CharacterRepo
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.SimilarRepo
import com.uwu.animex.ui.viewmodel.AnimeScoreCache
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.tracker.TrackerOutbox
import com.uwu.animex.data.user.AnimeinProfileCache
import com.uwu.animex.data.user.ArtworkGalleryCache
import com.uwu.animex.data.user.UserDiskCache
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

        DohSettings.init(this)
        ConnectivityMonitor.init(this)
        Api.init(this)
        AccountManager.init(this)
        UserSession.init(this)
        SyncSourcePref.init(this)
        AnimeinAccountPrefs.init(this)
        CuplixPrefs.init(this)
        PlayerPrefs.init(this)
        MalIdLookup.init(this)
        AniZip.init(this)
        AniSkip.init(this)
        TenraiApi.init(this)
        CharacterRepo.init(this)
        SimilarRepo.init(this)
        AnimeScoreCache.init(this)
        ArtworkGalleryCache.init(this)
        AnimeinProfileCache.init(this)
        UserDiskCache.init(this)
        Translator.init(this)

        NotificationPrefs.init(this)
        NotificationHistory.init(this)
        AppNotifier.createChannels(this)
        ArtworkOverrides.init(this)
        Bookmarks.init(this)
        History.init(this)
        Progress.init(this)
        EpisodeAlerts.init(this)
        TrackerOutbox.init(this)
        BackgroundNotifications.sync(this)
        EpisodeNotificationService.init(this)
        DiscussionNotificationService.init(this)

        AppScope.io.launch {
            delay(MAINTENANCE_DELAY_MS)
            AppCache.maintain(this@AnimeXApp)
        }
    }

    private companion object {
        const val MAINTENANCE_DELAY_MS = 5_000L
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = AnimeXImageLoader.create(context)
}

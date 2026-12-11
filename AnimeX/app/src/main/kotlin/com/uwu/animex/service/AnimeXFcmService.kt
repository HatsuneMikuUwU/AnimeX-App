package com.uwu.animex.service

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.notification.NotificationPrefs
import com.uwu.animex.data.update.AppUpdate

class AnimeXFcmService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data.isEmpty()) {
            Log.w(TAG, "empty data payload, ignoring")
            return
        }
        NotificationPrefs.init(applicationContext)
        Log.d(TAG, "type=${data[KEY_TYPE]} from=${message.from}")

        when (data[KEY_TYPE]) {
            TYPE_APP_UPDATE -> handleAppUpdate(data[KEY_VERSION])
            TYPE_DEV_ANNOUNCEMENT -> handleDevAnnouncement(data[KEY_TITLE], data[KEY_BODY], data[KEY_URL])
            else -> Log.d(TAG, "unknown type '${data[KEY_TYPE]}', ignoring")
        }
    }

    private fun handleAppUpdate(version: String?) {
        if (!version.isNullOrBlank() && !AppUpdate.isNewer(version)) return
        AppNotifier.showAppUpdate(applicationContext, version)
    }

    private fun handleDevAnnouncement(
        title: String?,
        body: String?,
        url: String?,
    ) {
        if (body.isNullOrBlank()) return
        AppNotifier.showDevAnnouncement(applicationContext, title, body, url)
    }

    companion object {
        private const val TAG = "AnimeXFcm"
        private const val KEY_TYPE = "type"
        private const val KEY_VERSION = "version"
        private const val KEY_TITLE = "title"
        private const val KEY_BODY = "body"
        private const val KEY_URL = "url"
        private const val TYPE_APP_UPDATE = "app_update"
        private const val TYPE_DEV_ANNOUNCEMENT = "dev_announcement"
    }
}

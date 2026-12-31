package com.uwu.animex.notifications.subscription

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SubscriptionStore(
    val title: String = "",
    val content: String = "",
    val mediaId: String = "",
    val episode: Int = 0,
    val image: String? = null,
    val time: Long = System.currentTimeMillis(),
)

object NotificationHistory {
    private const val MAX_ITEMS = 100

    private val gson = Gson()
    private var sp: SharedPreferences? = null
    private val _items = MutableStateFlow<List<SubscriptionStore>>(emptyList())

    val items: StateFlow<List<SubscriptionStore>> = _items.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (sp != null) return
        val prefs =
            context.applicationContext.getSharedPreferences(PrefKeys.NotificationHistory.FILE, Context.MODE_PRIVATE)
        sp = prefs
        _items.value =
            runCatching {
                gson.fromJson<List<SubscriptionStore>>(
                    prefs.getString(PrefKeys.NotificationHistory.ITEMS, null),
                    object : TypeToken<List<SubscriptionStore>>() {}.type,
                )
            }.getOrNull().orEmpty().filter { it.mediaId.isNotBlank() }
    }

    @Synchronized
    fun add(entry: SubscriptionStore) {
        val current = _items.value
        if (current.any { it.mediaId == entry.mediaId && it.content == entry.content }) return
        _items.value = (listOf(entry) + current).sortedByDescending { it.time }.take(MAX_ITEMS)
        persist()
    }

    @Synchronized
    fun remove(entry: SubscriptionStore) {
        _items.value = _items.value.filterNot { it.time == entry.time && it.mediaId == entry.mediaId }
        persist()
    }

    @Synchronized
    fun clear() {
        _items.value = emptyList()
        persist()
    }

    private fun persist() {
        sp
            ?.edit()
            ?.putString(PrefKeys.NotificationHistory.ITEMS, gson.toJson(_items.value))
            ?.apply()
    }
}

object AnimeinInboxBadge {
    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    fun updateFrom(items: List<AnimeinNotification>) {
        _unreadCount.value = items.count { it.flag_read != "1" }
    }

    fun clear() {
        _unreadCount.value = 0
    }

    suspend fun refreshIfLoggedIn() {
        if (!AnimeinAccountPrefs.enabled.value || !UserSession.isLoggedIn()) {
            _unreadCount.value = 0
            return
        }
        val uid = UserSession.userId()
        UserDiskCache.peekNotifications(uid, page = 1)?.let(::updateFrom)
        val fresh = runSuspendCatching { UserApi.userNotifications(page = 1, force = false) }.getOrNull()
        if (fresh != null) {
            updateFrom(fresh)
        }
    }
}

package com.uwu.animex.data.user

import android.content.Context
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.Movie
import java.util.concurrent.TimeUnit

internal data class OtherFavoritesDiskEnvelope(
    val items: List<Movie> = emptyList(),
)

internal data class OtherWaifuDiskEnvelope(
    val items: List<WaifuItem> = emptyList(),
)

internal data class DiscussionListDiskEnvelope(
    val items: List<UserApi.Discussion> = emptyList(),
)

internal data class NotificationListDiskEnvelope(
    val items: List<AnimeinNotification> = emptyList(),
)

object UserDiskCache {
    private val PROFILE_TTL_MS = TimeUnit.MINUTES.toMillis(5)
    private val DISCUSSION_TTL_MS = TimeUnit.MINUTES.toMillis(3)
    private val NOTIFICATION_TTL_MS = TimeUnit.MINUTES.toMillis(5)
    private val STALE_PEEK_MS = TimeUnit.HOURS.toMillis(24)
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(7)

    private val otherProfileMem = TtlCache<String, OtherUserProfile>(maxEntries = 64, ttlMs = PROFILE_TTL_MS)
    private val otherFavoritesMem = TtlCache<String, List<Movie>>(maxEntries = 64, ttlMs = PROFILE_TTL_MS)
    private val userWaifuMem = TtlCache<String, WaifuCollection>(maxEntries = 8, ttlMs = PROFILE_TTL_MS)
    private val otherWaifuMem = TtlCache<String, List<WaifuItem>>(maxEntries = 64, ttlMs = PROFILE_TTL_MS)
    private val discussionMem = TtlCache<String, List<UserApi.Discussion>>(maxEntries = 100, ttlMs = DISCUSSION_TTL_MS)
    private val notificationMem =
        TtlCache<String, List<AnimeinNotification>>(maxEntries = 32, ttlMs = NOTIFICATION_TTL_MS)

    private val otherProfileDisk = JsonDiskCache("user_other_profile_cache", maxFiles = 512)
    private val otherFavoritesDisk = JsonDiskCache("user_other_favorites_cache", maxFiles = 512)
    private val userWaifuDisk = JsonDiskCache("user_waifu_cache", maxFiles = 32)
    private val otherWaifuDisk = JsonDiskCache("user_other_waifu_cache", maxFiles = 512)
    private val discussionDisk = JsonDiskCache("user_discussion_cache", maxFiles = 512)
    private val notificationDisk = JsonDiskCache("user_notifications_cache", maxFiles = 256)

    fun init(context: Context) {
        otherProfileDisk.init(context)
        otherFavoritesDisk.init(context)
        userWaifuDisk.init(context)
        otherWaifuDisk.init(context)
        discussionDisk.init(context)
        notificationDisk.init(context)
    }

    suspend fun getOtherProfile(key: String): OtherUserProfile? {
        otherProfileMem.get(key)?.let { return it }
        val fromDisk =
            otherProfileDisk.read<OtherUserProfile>(
                key = key,
                type = OtherUserProfile::class.java,
                ttlMs = PROFILE_TTL_MS,
            ) ?: return null
        otherProfileMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putOtherProfile(
        key: String,
        profile: OtherUserProfile,
    ) {
        otherProfileMem.put(key, profile)
        otherProfileDisk.write(key, profile)
    }

    fun removeOtherProfile(key: String) {
        otherProfileMem.remove(key)
        otherProfileDisk.remove(key)
    }

    suspend fun getOtherFavorites(key: String): List<Movie>? {
        otherFavoritesMem.get(key)?.let { return it }
        val fromDisk =
            otherFavoritesDisk
                .read<OtherFavoritesDiskEnvelope>(
                    key = key,
                    type = OtherFavoritesDiskEnvelope::class.java,
                    ttlMs = PROFILE_TTL_MS,
                )?.items ?: return null
        otherFavoritesMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putOtherFavorites(
        key: String,
        items: List<Movie>,
    ) {
        otherFavoritesMem.put(key, items)
        otherFavoritesDisk.write(key, OtherFavoritesDiskEnvelope(items))
    }

    fun peekUserWaifu(userId: String?): WaifuCollection? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return userWaifuMem.get(key)
    }

    suspend fun readStaleUserWaifu(userId: String?): WaifuCollection? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        userWaifuMem.get(key)?.let { return it }
        return userWaifuDisk.read(
            key = key,
            type = WaifuCollection::class.java,
            ttlMs = STALE_PEEK_MS,
        )
    }

    suspend fun getUserWaifu(key: String): WaifuCollection? {
        userWaifuMem.get(key)?.let { return it }
        val fromDisk =
            userWaifuDisk.read<WaifuCollection>(
                key = key,
                type = WaifuCollection::class.java,
                ttlMs = PROFILE_TTL_MS,
            ) ?: return null
        userWaifuMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putUserWaifu(
        key: String,
        collection: WaifuCollection,
    ) {
        userWaifuMem.put(key, collection)
        userWaifuDisk.write(key, collection)
    }

    fun peekOtherWaifu(key: String): List<WaifuItem>? = otherWaifuMem.get(key)

    suspend fun readStaleOtherWaifu(key: String): List<WaifuItem>? {
        otherWaifuMem.get(key)?.let { return it }
        return otherWaifuDisk
            .read<OtherWaifuDiskEnvelope>(
                key = key,
                type = OtherWaifuDiskEnvelope::class.java,
                ttlMs = STALE_PEEK_MS,
            )?.items
    }

    suspend fun getOtherWaifu(key: String): List<WaifuItem>? {
        otherWaifuMem.get(key)?.let { return it }
        val fromDisk =
            otherWaifuDisk
                .read<OtherWaifuDiskEnvelope>(
                    key = key,
                    type = OtherWaifuDiskEnvelope::class.java,
                    ttlMs = PROFILE_TTL_MS,
                )?.items ?: return null
        otherWaifuMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putOtherWaifu(
        key: String,
        items: List<WaifuItem>,
    ) {
        otherWaifuMem.put(key, items)
        otherWaifuDisk.write(key, OtherWaifuDiskEnvelope(items))
    }

    suspend fun getDiscussions(key: String): List<UserApi.Discussion>? {
        discussionMem.get(key)?.let { return it }
        val fromDisk =
            discussionDisk
                .read<DiscussionListDiskEnvelope>(
                    key = key,
                    type = DiscussionListDiskEnvelope::class.java,
                    ttlMs = DISCUSSION_TTL_MS,
                )?.items ?: return null
        discussionMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putDiscussions(
        key: String,
        items: List<UserApi.Discussion>,
    ) {
        discussionMem.put(key, items)
        discussionDisk.write(key, DiscussionListDiskEnvelope(items))
    }

    fun clearDiscussions() {
        discussionMem.clear()
        discussionDisk.clear()
    }

    fun clearNotifications() {
        notificationMem.clear()
        notificationDisk.clear()
    }

    fun peekNotifications(
        userId: String?,
        page: Int = 1,
    ): List<AnimeinNotification>? {
        val key = "${userId ?: "0"}:$page"
        return notificationMem.get(key)
    }

    suspend fun readStaleNotifications(
        userId: String?,
        page: Int = 1,
    ): List<AnimeinNotification>? {
        val key = "${userId ?: "0"}:$page"
        notificationMem.get(key)?.let { return it }
        return notificationDisk
            .read<NotificationListDiskEnvelope>(
                key = key,
                type = NotificationListDiskEnvelope::class.java,
                ttlMs = STALE_PEEK_MS,
            )?.items
    }

    suspend fun getNotifications(key: String): List<AnimeinNotification>? {
        notificationMem.get(key)?.let { return it }
        val fromDisk =
            notificationDisk
                .read<NotificationListDiskEnvelope>(
                    key = key,
                    type = NotificationListDiskEnvelope::class.java,
                    ttlMs = NOTIFICATION_TTL_MS,
                )?.items ?: return null
        notificationMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putNotifications(
        key: String,
        items: List<AnimeinNotification>,
    ) {
        notificationMem.put(key, items)
        notificationDisk.write(key, NotificationListDiskEnvelope(items))
    }

    fun clearProfileCaches() {
        otherProfileMem.clear()
        otherFavoritesMem.clear()
        userWaifuMem.clear()
        otherWaifuMem.clear()
        otherProfileDisk.clear()
        otherFavoritesDisk.clear()
        userWaifuDisk.clear()
        otherWaifuDisk.clear()
    }

    fun clearAll() {
        clearProfileCaches()
        clearDiscussions()
        notificationMem.clear()
        notificationDisk.clear()
    }

    fun trimMemory() {
        otherProfileMem.clear()
        otherFavoritesMem.clear()
        userWaifuMem.clear()
        otherWaifuMem.clear()
        discussionMem.clear()
        notificationMem.clear()
    }

    fun trim() {
        otherProfileDisk.trim(MAX_DISK_AGE_MS)
        otherFavoritesDisk.trim(MAX_DISK_AGE_MS)
        userWaifuDisk.trim(MAX_DISK_AGE_MS)
        otherWaifuDisk.trim(MAX_DISK_AGE_MS)
        discussionDisk.trim(MAX_DISK_AGE_MS)
        notificationDisk.trim(MAX_DISK_AGE_MS)
    }
}

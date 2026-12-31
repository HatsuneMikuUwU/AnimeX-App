package com.uwu.animex.data.user

import android.content.Context
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.model.Movie
import java.util.concurrent.TimeUnit

internal data class OtherFavoritesDiskEnvelope(
    val items: List<Movie> = emptyList(),
)

internal data class OtherWaifuDiskEnvelope(
    val items: List<WaifuItem> = emptyList(),
)

internal data class ProfileGalleryDiskEnvelope(
    val items: List<AnimeinProfileGalleryItem> = emptyList(),
)

internal data class MedalsDiskEnvelope(
    val items: List<AnimeinMedal> = emptyList(),
)

internal data class LoveUsersDiskEnvelope(
    val items: List<AnimeinLoveUser> = emptyList(),
)

internal data class DiscussionListDiskEnvelope(
    val items: List<UserApi.Discussion> = emptyList(),
)

internal data class NotificationListDiskEnvelope(
    val items: List<AnimeinNotification> = emptyList(),
)

object UserDiskCache {
    private val DISCUSSION_TTL_MS = TimeUnit.MINUTES.toMillis(3)
    private val NOTIFICATION_TTL_MS = TimeUnit.MINUTES.toMillis(5)
    private val NOTIFICATION_STALE_PEEK_MS = TimeUnit.HOURS.toMillis(24)
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(21)

    private fun stableTtlMs(): Long = CachePolicy.ttlMs(CacheKind.STABLE)

    private fun stableStalePeekMs(): Long = CachePolicy.staleWhileRevalidateMs(CacheKind.STABLE)

    private val otherProfileMem = TtlCache<String, OtherUserProfile>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val otherFavoritesMem = TtlCache<String, List<Movie>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val userWaifuMem = TtlCache<String, WaifuCollection>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val otherWaifuMem = TtlCache<String, List<WaifuItem>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val pokemonBagMem = TtlCache<String, PokemonBagData>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val profileGalleryMem =
        TtlCache<String, List<AnimeinProfileGalleryItem>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val medalsMem = TtlCache<String, List<AnimeinMedal>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val loveUsersMem = TtlCache<String, List<AnimeinLoveUser>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val discussionMem = TtlCache<String, List<UserApi.Discussion>>(maxEntries = 100, ttlMs = DISCUSSION_TTL_MS)
    private val notificationMem =
        TtlCache<String, List<AnimeinNotification>>(maxEntries = 32, ttlMs = NOTIFICATION_TTL_MS)

    private val otherProfileDisk = JsonDiskCache("user_other_profile_cache", maxFiles = 512)
    private val otherFavoritesDisk = JsonDiskCache("user_other_favorites_cache", maxFiles = 512)
    private val userWaifuDisk = JsonDiskCache("user_waifu_cache", maxFiles = 32)
    private val otherWaifuDisk = JsonDiskCache("user_other_waifu_cache", maxFiles = 512)
    private val pokemonBagDisk = JsonDiskCache("user_pokemon_bag_cache", maxFiles = 16)
    private val profileGalleryDisk = JsonDiskCache("user_profile_gallery_cache", maxFiles = 256)
    private val medalsDisk = JsonDiskCache("user_medals_cache", maxFiles = 256)
    private val loveUsersDisk = JsonDiskCache("user_love_users_cache", maxFiles = 256)
    private val discussionDisk = JsonDiskCache("user_discussion_cache", maxFiles = 512)
    private val notificationDisk = JsonDiskCache("user_notifications_cache", maxFiles = 256)

    fun init(context: Context) {
        otherProfileDisk.init(context)
        otherFavoritesDisk.init(context)
        userWaifuDisk.init(context)
        otherWaifuDisk.init(context)
        pokemonBagDisk.init(context)
        profileGalleryDisk.init(context)
        medalsDisk.init(context)
        loveUsersDisk.init(context)
        discussionDisk.init(context)
        notificationDisk.init(context)
    }

    suspend fun getOtherProfile(key: String): OtherUserProfile? {
        otherProfileMem.get(key)?.let { return it }
        val fromDisk =
            otherProfileDisk.read<OtherUserProfile>(
                key = key,
                type = OtherUserProfile::class.java,
                ttlMs = stableTtlMs(),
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
                    ttlMs = stableTtlMs(),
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
            ttlMs = stableStalePeekMs(),
        )
    }

    suspend fun getUserWaifu(key: String): WaifuCollection? {
        userWaifuMem.get(key)?.let { return it }
        val fromDisk =
            userWaifuDisk.read<WaifuCollection>(
                key = key,
                type = WaifuCollection::class.java,
                ttlMs = stableTtlMs(),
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
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getOtherWaifu(key: String): List<WaifuItem>? {
        otherWaifuMem.get(key)?.let { return it }
        val fromDisk =
            otherWaifuDisk
                .read<OtherWaifuDiskEnvelope>(
                    key = key,
                    type = OtherWaifuDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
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

    fun peekPokemonBag(userId: String?): PokemonBagData? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return pokemonBagMem.get(key)
    }

    suspend fun readStalePokemonBag(userId: String?): PokemonBagData? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        pokemonBagMem.get(key)?.let { return it }
        return pokemonBagDisk.read(
            key = key,
            type = PokemonBagData::class.java,
            ttlMs = stableStalePeekMs(),
        )
    }

    suspend fun getPokemonBag(key: String): PokemonBagData? {
        pokemonBagMem.get(key)?.let { return it }
        val fromDisk =
            pokemonBagDisk.read<PokemonBagData>(
                key = key,
                type = PokemonBagData::class.java,
                ttlMs = stableTtlMs(),
            ) ?: return null
        pokemonBagMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putPokemonBag(
        key: String,
        bag: PokemonBagData,
    ) {
        pokemonBagMem.put(key, bag)
        pokemonBagDisk.write(key, bag)
    }

    fun clearPokemonBag() {
        pokemonBagMem.clear()
        pokemonBagDisk.clear()
    }

    fun peekProfileGallery(key: String): List<AnimeinProfileGalleryItem>? = profileGalleryMem.get(key)

    suspend fun readStaleProfileGallery(key: String): List<AnimeinProfileGalleryItem>? {
        profileGalleryMem.get(key)?.let { return it }
        return profileGalleryDisk
            .read<ProfileGalleryDiskEnvelope>(
                key = key,
                type = ProfileGalleryDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getProfileGallery(key: String): List<AnimeinProfileGalleryItem>? {
        profileGalleryMem.get(key)?.let { return it }
        val fromDisk =
            profileGalleryDisk
                .read<ProfileGalleryDiskEnvelope>(
                    key = key,
                    type = ProfileGalleryDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        profileGalleryMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putProfileGallery(
        key: String,
        items: List<AnimeinProfileGalleryItem>,
    ) {
        profileGalleryMem.put(key, items)
        profileGalleryDisk.write(key, ProfileGalleryDiskEnvelope(items))
    }

    fun peekMedals(key: String): List<AnimeinMedal>? = medalsMem.get(key)

    suspend fun readStaleMedals(key: String): List<AnimeinMedal>? {
        medalsMem.get(key)?.let { return it }
        return medalsDisk
            .read<MedalsDiskEnvelope>(
                key = key,
                type = MedalsDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getMedals(key: String): List<AnimeinMedal>? {
        medalsMem.get(key)?.let { return it }
        val fromDisk =
            medalsDisk
                .read<MedalsDiskEnvelope>(
                    key = key,
                    type = MedalsDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        medalsMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putMedals(
        key: String,
        items: List<AnimeinMedal>,
    ) {
        medalsMem.put(key, items)
        medalsDisk.write(key, MedalsDiskEnvelope(items))
    }

    fun peekLoveUsers(key: String): List<AnimeinLoveUser>? = loveUsersMem.get(key)

    suspend fun readStaleLoveUsers(key: String): List<AnimeinLoveUser>? {
        loveUsersMem.get(key)?.let { return it }
        return loveUsersDisk
            .read<LoveUsersDiskEnvelope>(
                key = key,
                type = LoveUsersDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getLoveUsers(key: String): List<AnimeinLoveUser>? {
        loveUsersMem.get(key)?.let { return it }
        val fromDisk =
            loveUsersDisk
                .read<LoveUsersDiskEnvelope>(
                    key = key,
                    type = LoveUsersDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        loveUsersMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putLoveUsers(
        key: String,
        items: List<AnimeinLoveUser>,
    ) {
        loveUsersMem.put(key, items)
        loveUsersDisk.write(key, LoveUsersDiskEnvelope(items))
    }

    fun clearLoveUsers() {
        loveUsersMem.clear()
        loveUsersDisk.clear()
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
                ttlMs = NOTIFICATION_STALE_PEEK_MS,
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
        pokemonBagMem.clear()
        profileGalleryMem.clear()
        medalsMem.clear()
        loveUsersMem.clear()
        otherProfileDisk.clear()
        otherFavoritesDisk.clear()
        userWaifuDisk.clear()
        otherWaifuDisk.clear()
        pokemonBagDisk.clear()
        profileGalleryDisk.clear()
        medalsDisk.clear()
        loveUsersDisk.clear()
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
        pokemonBagMem.clear()
        profileGalleryMem.clear()
        medalsMem.clear()
        loveUsersMem.clear()
        discussionMem.clear()
        notificationMem.clear()
    }

    fun trim() {
        otherProfileDisk.trim(MAX_DISK_AGE_MS)
        otherFavoritesDisk.trim(MAX_DISK_AGE_MS)
        userWaifuDisk.trim(MAX_DISK_AGE_MS)
        otherWaifuDisk.trim(MAX_DISK_AGE_MS)
        pokemonBagDisk.trim(MAX_DISK_AGE_MS)
        profileGalleryDisk.trim(MAX_DISK_AGE_MS)
        medalsDisk.trim(MAX_DISK_AGE_MS)
        loveUsersDisk.trim(MAX_DISK_AGE_MS)
        discussionDisk.trim(MAX_DISK_AGE_MS)
        notificationDisk.trim(MAX_DISK_AGE_MS)
    }
}

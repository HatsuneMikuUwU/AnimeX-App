package com.uwu.animex.data.user

import android.content.Context
import com.uwu.animex.core.cache.AppCache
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

internal data class BattlePokemonListDiskEnvelope(
    val items: List<BattlePokemon> = emptyList(),
)

internal data class BattleRankListDiskEnvelope(
    val items: List<BattleRankEntry> = emptyList(),
)

internal data class BattleHistoryListDiskEnvelope(
    val items: List<BattleHistoryEntry> = emptyList(),
)

internal data class BattleSliderListDiskEnvelope(
    val items: List<BattleSliderItem> = emptyList(),
)

internal data class BattleBannedListDiskEnvelope(
    val items: List<BattleBannedPokemon> = emptyList(),
)

internal data class DiscussionListDiskEnvelope(
    val items: List<UserApi.Discussion> = emptyList(),
)

internal data class NotificationListDiskEnvelope(
    val items: List<AnimeinNotification> = emptyList(),
)

internal data class CoinPackageListDiskEnvelope(
    val items: List<CoinPackage> = emptyList(),
)

internal data class OtherPokemonDiskEnvelope(
    val items: List<BattlePokemon> = emptyList(),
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
    private val otherPokemonMem = TtlCache<String, List<BattlePokemon>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val pokemonBagMem = TtlCache<String, PokemonBagData>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val pokemonShopMem = TtlCache<String, PokemonShopData>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val coinPackagesMem = TtlCache<String, List<CoinPackage>>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val profileGalleryMem =
        TtlCache<String, List<AnimeinProfileGalleryItem>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val medalsMem = TtlCache<String, List<AnimeinMedal>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val loveUsersMem = TtlCache<String, List<AnimeinLoveUser>>(maxEntries = 64, ttlMs = ::stableTtlMs)
    private val battleInfoMem = TtlCache<String, BattleInfo>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val battlePokemonListMem = TtlCache<String, List<BattlePokemon>>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val battleRankListMem = TtlCache<String, List<BattleRankEntry>>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val battleHistoryMem = TtlCache<String, List<BattleHistoryEntry>>(maxEntries = 8, ttlMs = ::stableTtlMs)
    private val battleSlidersMem = TtlCache<String, List<BattleSliderItem>>(maxEntries = 4, ttlMs = ::stableTtlMs)
    private val battleBannedMem = TtlCache<String, List<BattleBannedPokemon>>(maxEntries = 16, ttlMs = ::stableTtlMs)
    private val discussionMem = TtlCache<String, List<UserApi.Discussion>>(maxEntries = 100, ttlMs = DISCUSSION_TTL_MS)
    private val notificationMem =
        TtlCache<String, List<AnimeinNotification>>(maxEntries = 32, ttlMs = NOTIFICATION_TTL_MS)

    private val otherProfileDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/other_profile", maxFiles = 512)
    private val otherFavoritesDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/other_favorites", maxFiles = 512)
    private val userWaifuDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/waifu", maxFiles = 32)
    private val otherWaifuDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/other_waifu", maxFiles = 512)
    private val otherPokemonDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/other_pokemon", maxFiles = 512)
    private val pokemonBagDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/pokemon_bag", maxFiles = 16)
    private val pokemonShopDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/pokemon_shop", maxFiles = 16)
    private val coinPackagesDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/coin_packages", maxFiles = 16)
    private val profileGalleryDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/profile_gallery", maxFiles = 256)
    private val medalsDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/medals", maxFiles = 256)
    private val loveUsersDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/love_users", maxFiles = 256)
    private val battleInfoDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_info", maxFiles = 16)
    private val battlePokemonListDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_pokemon", maxFiles = 16)
    private val battleRankListDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_rank", maxFiles = 16)
    private val battleHistoryDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_history", maxFiles = 16)
    private val battleSlidersDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_sliders", maxFiles = 8)
    private val battleBannedDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/battle_banned", maxFiles = 16)
    private val discussionDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/discussions", maxFiles = 512)
    private val notificationDisk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/notifications", maxFiles = 256)

    fun init(context: Context) {
        otherProfileDisk.init(context)
        otherFavoritesDisk.init(context)
        userWaifuDisk.init(context)
        otherWaifuDisk.init(context)
        otherPokemonDisk.init(context)
        pokemonBagDisk.init(context)
        pokemonShopDisk.init(context)
        coinPackagesDisk.init(context)
        profileGalleryDisk.init(context)
        medalsDisk.init(context)
        loveUsersDisk.init(context)
        battleInfoDisk.init(context)
        battlePokemonListDisk.init(context)
        battleRankListDisk.init(context)
        battleHistoryDisk.init(context)
        battleSlidersDisk.init(context)
        battleBannedDisk.init(context)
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

    fun peekPokemonShop(userId: String?): PokemonShopData? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return pokemonShopMem.get(key)
    }

    suspend fun readStalePokemonShop(userId: String?): PokemonShopData? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        pokemonShopMem.get(key)?.let { return it }
        return pokemonShopDisk.read(
            key = key,
            type = PokemonShopData::class.java,
            ttlMs = stableStalePeekMs(),
        )
    }

    suspend fun getPokemonShop(key: String): PokemonShopData? {
        pokemonShopMem.get(key)?.let { return it }
        val fromDisk =
            pokemonShopDisk.read<PokemonShopData>(
                key = key,
                type = PokemonShopData::class.java,
                ttlMs = stableTtlMs(),
            ) ?: return null
        pokemonShopMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putPokemonShop(
        key: String,
        shop: PokemonShopData,
    ) {
        pokemonShopMem.put(key, shop)
        pokemonShopDisk.write(key, shop)
    }

    fun clearPokemonShop() {
        pokemonShopMem.clear()
        pokemonShopDisk.clear()
    }

    fun peekCoinPackages(countryCode: String): List<CoinPackage>? {
        val key = countryCode.trim().uppercase().ifBlank { "ID" }
        return coinPackagesMem.get(key)
    }

    suspend fun readStaleCoinPackages(countryCode: String): List<CoinPackage>? {
        val key = countryCode.trim().uppercase().ifBlank { "ID" }
        coinPackagesMem.get(key)?.let { return it }
        return coinPackagesDisk
            .read<CoinPackageListDiskEnvelope>(
                key = key,
                type = CoinPackageListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getCoinPackages(key: String): List<CoinPackage>? {
        coinPackagesMem.get(key)?.let { return it }
        val fromDisk =
            coinPackagesDisk
                .read<CoinPackageListDiskEnvelope>(
                    key = key,
                    type = CoinPackageListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        coinPackagesMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putCoinPackages(
        key: String,
        items: List<CoinPackage>,
    ) {
        coinPackagesMem.put(key, items)
        coinPackagesDisk.write(key, CoinPackageListDiskEnvelope(items))
    }

    fun clearCoinPackages() {
        coinPackagesMem.clear()
        coinPackagesDisk.clear()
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

    fun clearMedals() {
        medalsMem.clear()
        medalsDisk.clear()
    }

    fun peekOtherPokemon(key: String): List<BattlePokemon>? = otherPokemonMem.get(key)

    suspend fun readStaleOtherPokemon(key: String): List<BattlePokemon>? {
        otherPokemonMem.get(key)?.let { return it }
        return otherPokemonDisk
            .read<OtherPokemonDiskEnvelope>(
                key = key,
                type = OtherPokemonDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getOtherPokemon(key: String): List<BattlePokemon>? {
        otherPokemonMem.get(key)?.let { return it }
        val fromDisk =
            otherPokemonDisk
                .read<OtherPokemonDiskEnvelope>(
                    key = key,
                    type = OtherPokemonDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        otherPokemonMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putOtherPokemon(
        key: String,
        items: List<BattlePokemon>,
    ) {
        otherPokemonMem.put(key, items)
        otherPokemonDisk.write(key, OtherPokemonDiskEnvelope(items))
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
        clearBattleCaches()
    }

    fun peekBattleInfo(userId: String?): BattleInfo? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return battleInfoMem.get(key)
    }

    suspend fun readStaleBattleInfo(userId: String?): BattleInfo? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        battleInfoMem.get(key)?.let { return it }
        return battleInfoDisk.read(
            key = key,
            type = BattleInfo::class.java,
            ttlMs = stableStalePeekMs(),
        )
    }

    suspend fun getBattleInfo(key: String): BattleInfo? {
        battleInfoMem.get(key)?.let { return it }
        val fromDisk =
            battleInfoDisk.read<BattleInfo>(
                key = key,
                type = BattleInfo::class.java,
                ttlMs = stableTtlMs(),
            ) ?: return null
        battleInfoMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putBattleInfo(
        key: String,
        info: BattleInfo,
    ) {
        battleInfoMem.put(key, info)
        battleInfoDisk.write(key, info)
    }

    fun peekBattlePokemonList(userId: String?): List<BattlePokemon>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return battlePokemonListMem.get(key)
    }

    suspend fun readStaleBattlePokemonList(userId: String?): List<BattlePokemon>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        battlePokemonListMem.get(key)?.let { return it }
        return battlePokemonListDisk
            .read<BattlePokemonListDiskEnvelope>(
                key = key,
                type = BattlePokemonListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getBattlePokemonList(key: String): List<BattlePokemon>? {
        battlePokemonListMem.get(key)?.let { return it }
        val fromDisk =
            battlePokemonListDisk
                .read<BattlePokemonListDiskEnvelope>(
                    key = key,
                    type = BattlePokemonListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        battlePokemonListMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putBattlePokemonList(
        key: String,
        items: List<BattlePokemon>,
    ) {
        battlePokemonListMem.put(key, items)
        battlePokemonListDisk.write(key, BattlePokemonListDiskEnvelope(items))
    }

    fun peekBattleRankList(userId: String?): List<BattleRankEntry>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return battleRankListMem.get(key)
    }

    suspend fun readStaleBattleRankList(userId: String?): List<BattleRankEntry>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        battleRankListMem.get(key)?.let { return it }
        return battleRankListDisk
            .read<BattleRankListDiskEnvelope>(
                key = key,
                type = BattleRankListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getBattleRankList(key: String): List<BattleRankEntry>? {
        battleRankListMem.get(key)?.let { return it }
        val fromDisk =
            battleRankListDisk
                .read<BattleRankListDiskEnvelope>(
                    key = key,
                    type = BattleRankListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        battleRankListMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putBattleRankList(
        key: String,
        items: List<BattleRankEntry>,
    ) {
        battleRankListMem.put(key, items)
        battleRankListDisk.write(key, BattleRankListDiskEnvelope(items))
    }

    fun peekBattleHistory(userId: String?): List<BattleHistoryEntry>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        return battleHistoryMem.get(key)
    }

    suspend fun readStaleBattleHistory(userId: String?): List<BattleHistoryEntry>? {
        val key = userId?.takeIf { it.isNotBlank() } ?: "0"
        battleHistoryMem.get(key)?.let { return it }
        return battleHistoryDisk
            .read<BattleHistoryListDiskEnvelope>(
                key = key,
                type = BattleHistoryListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getBattleHistory(key: String): List<BattleHistoryEntry>? {
        battleHistoryMem.get(key)?.let { return it }
        val fromDisk =
            battleHistoryDisk
                .read<BattleHistoryListDiskEnvelope>(
                    key = key,
                    type = BattleHistoryListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        battleHistoryMem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun putBattleHistory(
        key: String,
        items: List<BattleHistoryEntry>,
    ) {
        battleHistoryMem.put(key, items)
        battleHistoryDisk.write(key, BattleHistoryListDiskEnvelope(items))
    }

    fun peekBattleSliders(): List<BattleSliderItem>? = battleSlidersMem.get("battle_sliders")

    suspend fun readStaleBattleSliders(): List<BattleSliderItem>? {
        battleSlidersMem.get("battle_sliders")?.let { return it }
        return battleSlidersDisk
            .read<BattleSliderListDiskEnvelope>(
                key = "battle_sliders",
                type = BattleSliderListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getBattleSliders(): List<BattleSliderItem>? {
        battleSlidersMem.get("battle_sliders")?.let { return it }
        val fromDisk =
            battleSlidersDisk
                .read<BattleSliderListDiskEnvelope>(
                    key = "battle_sliders",
                    type = BattleSliderListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        battleSlidersMem.put("battle_sliders", fromDisk)
        return fromDisk
    }

    suspend fun putBattleSliders(items: List<BattleSliderItem>) {
        battleSlidersMem.put("battle_sliders", items)
        battleSlidersDisk.write("battle_sliders", BattleSliderListDiskEnvelope(items))
    }

    fun peekBattleBanned(section: String): List<BattleBannedPokemon>? = battleBannedMem.get(section)

    suspend fun readStaleBattleBanned(section: String): List<BattleBannedPokemon>? {
        battleBannedMem.get(section)?.let { return it }
        return battleBannedDisk
            .read<BattleBannedListDiskEnvelope>(
                key = section,
                type = BattleBannedListDiskEnvelope::class.java,
                ttlMs = stableStalePeekMs(),
            )?.items
    }

    suspend fun getBattleBanned(section: String): List<BattleBannedPokemon>? {
        battleBannedMem.get(section)?.let { return it }
        val fromDisk =
            battleBannedDisk
                .read<BattleBannedListDiskEnvelope>(
                    key = section,
                    type = BattleBannedListDiskEnvelope::class.java,
                    ttlMs = stableTtlMs(),
                )?.items ?: return null
        battleBannedMem.put(section, fromDisk)
        return fromDisk
    }

    suspend fun putBattleBanned(
        section: String,
        items: List<BattleBannedPokemon>,
    ) {
        battleBannedMem.put(section, items)
        battleBannedDisk.write(section, BattleBannedListDiskEnvelope(items))
    }

    fun clearBattleCaches() {
        battleInfoMem.clear()
        battlePokemonListMem.clear()
        battleRankListMem.clear()
        battleHistoryMem.clear()
        battleSlidersMem.clear()
        battleBannedMem.clear()
        battleInfoDisk.clear()
        battlePokemonListDisk.clear()
        battleRankListDisk.clear()
        battleHistoryDisk.clear()
        battleSlidersDisk.clear()
        battleBannedDisk.clear()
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
        otherPokemonMem.clear()
        pokemonBagMem.clear()
        pokemonShopMem.clear()
        coinPackagesMem.clear()
        profileGalleryMem.clear()
        medalsMem.clear()
        loveUsersMem.clear()
        otherProfileDisk.clear()
        otherFavoritesDisk.clear()
        userWaifuDisk.clear()
        otherWaifuDisk.clear()
        otherPokemonDisk.clear()
        pokemonBagDisk.clear()
        pokemonShopDisk.clear()
        coinPackagesDisk.clear()
        profileGalleryDisk.clear()
        medalsDisk.clear()
        loveUsersDisk.clear()
    }

    fun clearAll() {
        clearProfileCaches()
        clearBattleCaches()
        clearDiscussions()
        notificationMem.clear()
        notificationDisk.clear()
    }

    fun trimMemory() {
        otherProfileMem.clear()
        otherFavoritesMem.clear()
        userWaifuMem.clear()
        otherWaifuMem.clear()
        otherPokemonMem.clear()
        pokemonBagMem.clear()
        pokemonShopMem.clear()
        coinPackagesMem.clear()
        profileGalleryMem.clear()
        medalsMem.clear()
        loveUsersMem.clear()
        battleInfoMem.clear()
        battlePokemonListMem.clear()
        battleRankListMem.clear()
        battleHistoryMem.clear()
        battleSlidersMem.clear()
        battleBannedMem.clear()
        discussionMem.clear()
        notificationMem.clear()
    }

    fun trim() {
        otherProfileDisk.trim(MAX_DISK_AGE_MS)
        otherFavoritesDisk.trim(MAX_DISK_AGE_MS)
        userWaifuDisk.trim(MAX_DISK_AGE_MS)
        otherWaifuDisk.trim(MAX_DISK_AGE_MS)
        otherPokemonDisk.trim(MAX_DISK_AGE_MS)
        pokemonBagDisk.trim(MAX_DISK_AGE_MS)
        pokemonShopDisk.trim(MAX_DISK_AGE_MS)
        coinPackagesDisk.trim(MAX_DISK_AGE_MS)
        profileGalleryDisk.trim(MAX_DISK_AGE_MS)
        medalsDisk.trim(MAX_DISK_AGE_MS)
        loveUsersDisk.trim(MAX_DISK_AGE_MS)
        battleInfoDisk.trim(MAX_DISK_AGE_MS)
        battlePokemonListDisk.trim(MAX_DISK_AGE_MS)
        battleRankListDisk.trim(MAX_DISK_AGE_MS)
        battleHistoryDisk.trim(MAX_DISK_AGE_MS)
        battleSlidersDisk.trim(MAX_DISK_AGE_MS)
        battleBannedDisk.trim(MAX_DISK_AGE_MS)
        discussionDisk.trim(MAX_DISK_AGE_MS)
        notificationDisk.trim(MAX_DISK_AGE_MS)
    }
}

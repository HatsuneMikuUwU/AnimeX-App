package com.uwu.animex.core.cache

import android.content.Context
import com.google.gson.Gson
import com.uwu.animex.core.AppScope
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.manra.ManraCastGalleryPage
import com.uwu.animex.data.manra.ManraCastPanel
import com.uwu.animex.data.manra.ManraDetail
import com.uwu.animex.data.manra.ManraPlayData
import com.uwu.animex.data.manra.ManraSummary
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.MovieArtworkPage
import com.uwu.animex.data.user.AnimeinHistoryItem
import com.uwu.animex.data.user.BattleBannedPokemon
import com.uwu.animex.data.user.BattleHistoryEntry
import com.uwu.animex.data.user.BattleInfo
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.BattleRankEntry
import com.uwu.animex.data.user.BattleSliderItem
import com.uwu.animex.data.user.CoinPackage
import com.uwu.animex.data.user.OtherUserProfile
import com.uwu.animex.data.user.PokemonBagData
import com.uwu.animex.data.user.PokemonShopData
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.data.user.WaifuCollection
import com.uwu.animex.data.user.WaifuItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

private data class ListEnvelope<T>(
    val items: List<T> = emptyList(),
)

private class DiskStore<T : Any>(
    subDir: String,
    private val type: Class<T>,
    maxMem: Int,
    maxFiles: Int,
    private val ttlMs: () -> Long,
    private val stalePeekMs: () -> Long,
) {
    private val mem = TtlCache<String, T>(maxEntries = maxMem, ttlMs = ttlMs)
    private val disk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/$subDir", maxFiles = maxFiles)

    fun init(context: Context) = disk.init(context)

    fun peek(key: String): T? = mem.get(key)

    suspend fun readStale(key: String): T? {
        mem.get(key)?.let { return it }
        return disk.read(key = key, type = type, ttlMs = stalePeekMs())
    }

    suspend fun get(key: String): T? {
        mem.get(key)?.let { return it }
        val fromDisk = disk.read<T>(key = key, type = type, ttlMs = ttlMs()) ?: return null
        mem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun put(
        key: String,
        value: T,
    ) {
        mem.put(key, value)
        disk.write(key, value)
    }

    fun remove(key: String) {
        mem.remove(key)
        disk.remove(key)
    }

    fun clear() {
        mem.clear()
        disk.clear()
    }

    fun trim(maxAgeMs: Long) = disk.trim(maxAgeMs)
}

private class ListDiskStore<T : Any>(
    subDir: String,
    itemClass: Class<T>,
    maxMem: Int,
    maxFiles: Int,
    private val ttlMs: () -> Long,
    private val stalePeekMs: () -> Long,
) {
    private val listType = com.google.gson.reflect.TypeToken
        .getParameterized(ListEnvelope::class.java, itemClass)
        .type
    private val mem = TtlCache<String, List<T>>(maxEntries = maxMem, ttlMs = ttlMs)
    private val disk = JsonDiskCache("${AppCache.ANIMEIN_CACHE_DIR}/$subDir", maxFiles = maxFiles)

    fun init(context: Context) = disk.init(context)

    fun peek(key: String): List<T>? = mem.get(key)

    suspend fun readStale(key: String): List<T>? {
        mem.get(key)?.let { return it }
        return disk.read<ListEnvelope<T>>(key = key, type = listType, ttlMs = stalePeekMs())?.items
    }

    suspend fun get(key: String): List<T>? {
        mem.get(key)?.let { return it }
        val fromDisk = disk.read<ListEnvelope<T>>(key = key, type = listType, ttlMs = ttlMs())?.items ?: return null
        mem.put(key, fromDisk)
        return fromDisk
    }

    suspend fun put(
        key: String,
        items: List<T>,
    ) {
        mem.put(key, items)
        disk.write(key, ListEnvelope(items))
    }

    fun clear() {
        mem.clear()
        disk.clear()
    }

    fun trim(maxAgeMs: Long) = disk.trim(maxAgeMs)
}

object UserDiskCache {
    private val DISCUSSION_TTL_MS = TimeUnit.MINUTES.toMillis(3)
    private val NOTIFICATION_TTL_MS = TimeUnit.MINUTES.toMillis(5)
    private val NOTIFICATION_STALE_PEEK_MS = TimeUnit.HOURS.toMillis(24)
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(21)

    private fun stableTtlMs(): Long = CachePolicy.ttlMs(CacheKind.STABLE)

    private fun stableStalePeekMs(): Long = CachePolicy.staleWhileRevalidateMs(CacheKind.STABLE)

    private fun uidKey(userId: String?): String = userId?.takeIf { it.isNotBlank() } ?: "0"

    private val otherProfile =
        DiskStore("other_profile", OtherUserProfile::class.java, 64, 512, ::stableTtlMs, ::stableStalePeekMs)
    private val otherFavorites =
        ListDiskStore("other_favorites", Movie::class.java, 64, 512, ::stableTtlMs, ::stableStalePeekMs)
    private val userWaifu =
        DiskStore("waifu", WaifuCollection::class.java, 8, 32, ::stableTtlMs, ::stableStalePeekMs)
    private val otherWaifu =
        ListDiskStore("other_waifu", WaifuItem::class.java, 64, 512, ::stableTtlMs, ::stableStalePeekMs)
    private val otherPokemon =
        ListDiskStore("other_pokemon", BattlePokemon::class.java, 64, 512, ::stableTtlMs, ::stableStalePeekMs)
    private val pokemonBag =
        DiskStore("pokemon_bag", PokemonBagData::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val pokemonShop =
        DiskStore("pokemon_shop", PokemonShopData::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val coinPackages =
        ListDiskStore("coin_packages", CoinPackage::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val profileGallery =
        ListDiskStore(
            "profile_gallery",
            AnimeinProfileGalleryItem::class.java,
            64,
            256,
            ::stableTtlMs,
            ::stableStalePeekMs,
        )
    private val medals =
        ListDiskStore("medals", AnimeinMedal::class.java, 64, 256, ::stableTtlMs, ::stableStalePeekMs)
    private val loveUsers =
        ListDiskStore("love_users", AnimeinLoveUser::class.java, 64, 256, ::stableTtlMs, ::stableStalePeekMs)
    private val battleInfo =
        DiskStore("battle_info", BattleInfo::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val battlePokemonList =
        ListDiskStore("battle_pokemon", BattlePokemon::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val battleRankList =
        ListDiskStore("battle_rank", BattleRankEntry::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val battleHistory =
        ListDiskStore("battle_history", BattleHistoryEntry::class.java, 8, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val battleSliders =
        ListDiskStore("battle_sliders", BattleSliderItem::class.java, 4, 8, ::stableTtlMs, ::stableStalePeekMs)
    private val battleBanned =
        ListDiskStore("battle_banned", BattleBannedPokemon::class.java, 16, 16, ::stableTtlMs, ::stableStalePeekMs)
    private val discussion =
        ListDiskStore(
            "discussions",
            UserApi.Discussion::class.java,
            100,
            512,
            { DISCUSSION_TTL_MS },
            { DISCUSSION_TTL_MS },
        )
    private val notification =
        ListDiskStore("notifications", AnimeinNotification::class.java, 32, 256, {
            NOTIFICATION_TTL_MS
        }, { NOTIFICATION_STALE_PEEK_MS })

    private val profileDiskStores = listOf(otherProfile, userWaifu, pokemonBag, pokemonShop)
    private val profileListStores =
        listOf(otherFavorites, otherWaifu, otherPokemon, coinPackages, profileGallery, medals, loveUsers)
    private val battleListStores =
        listOf(battlePokemonList, battleRankList, battleHistory, battleSliders, battleBanned)
    private val allDiskStores = profileDiskStores + battleInfo
    private val allListStores = profileListStores + battleListStores + listOf(discussion, notification)

    fun init(context: Context) {
        allDiskStores.forEach { it.init(context) }
        allListStores.forEach { it.init(context) }
    }

    suspend fun getOtherProfile(key: String): OtherUserProfile? = otherProfile.get(key)

    suspend fun putOtherProfile(
        key: String,
        profile: OtherUserProfile,
    ) = otherProfile.put(key, profile)

    fun removeOtherProfile(key: String) = otherProfile.remove(key)

    suspend fun getOtherFavorites(key: String): List<Movie>? = otherFavorites.get(key)

    suspend fun putOtherFavorites(
        key: String,
        items: List<Movie>,
    ) = otherFavorites.put(key, items)

    fun peekUserWaifu(userId: String?): WaifuCollection? = userWaifu.peek(uidKey(userId))

    suspend fun readStaleUserWaifu(userId: String?): WaifuCollection? = userWaifu.readStale(uidKey(userId))

    suspend fun getUserWaifu(key: String): WaifuCollection? = userWaifu.get(key)

    suspend fun putUserWaifu(
        key: String,
        collection: WaifuCollection,
    ) = userWaifu.put(key, collection)

    fun peekOtherWaifu(key: String): List<WaifuItem>? = otherWaifu.peek(key)

    suspend fun readStaleOtherWaifu(key: String): List<WaifuItem>? = otherWaifu.readStale(key)

    suspend fun getOtherWaifu(key: String): List<WaifuItem>? = otherWaifu.get(key)

    suspend fun putOtherWaifu(
        key: String,
        items: List<WaifuItem>,
    ) = otherWaifu.put(key, items)

    fun peekPokemonBag(userId: String?): PokemonBagData? = pokemonBag.peek(uidKey(userId))

    suspend fun readStalePokemonBag(userId: String?): PokemonBagData? = pokemonBag.readStale(uidKey(userId))

    suspend fun getPokemonBag(key: String): PokemonBagData? = pokemonBag.get(key)

    suspend fun putPokemonBag(
        key: String,
        bag: PokemonBagData,
    ) = pokemonBag.put(key, bag)

    fun clearPokemonBag() = pokemonBag.clear()

    fun peekPokemonShop(userId: String?): PokemonShopData? = pokemonShop.peek(uidKey(userId))

    suspend fun readStalePokemonShop(userId: String?): PokemonShopData? = pokemonShop.readStale(uidKey(userId))

    suspend fun getPokemonShop(key: String): PokemonShopData? = pokemonShop.get(key)

    suspend fun putPokemonShop(
        key: String,
        shop: PokemonShopData,
    ) = pokemonShop.put(key, shop)

    fun clearPokemonShop() = pokemonShop.clear()

    fun peekCoinPackages(countryCode: String): List<CoinPackage>? =
        coinPackages.peek(countryCode.trim().uppercase().ifBlank { "ID" })

    suspend fun readStaleCoinPackages(countryCode: String): List<CoinPackage>? =
        coinPackages.readStale(countryCode.trim().uppercase().ifBlank { "ID" })

    suspend fun getCoinPackages(key: String): List<CoinPackage>? = coinPackages.get(key)

    suspend fun putCoinPackages(
        key: String,
        items: List<CoinPackage>,
    ) = coinPackages.put(key, items)

    fun peekProfileGallery(key: String): List<AnimeinProfileGalleryItem>? = profileGallery.peek(key)

    suspend fun readStaleProfileGallery(key: String): List<AnimeinProfileGalleryItem>? = profileGallery.readStale(key)

    suspend fun getProfileGallery(key: String): List<AnimeinProfileGalleryItem>? = profileGallery.get(key)

    suspend fun putProfileGallery(
        key: String,
        items: List<AnimeinProfileGalleryItem>,
    ) = profileGallery.put(key, items)

    fun peekMedals(key: String): List<AnimeinMedal>? = medals.peek(key)

    suspend fun readStaleMedals(key: String): List<AnimeinMedal>? = medals.readStale(key)

    suspend fun getMedals(key: String): List<AnimeinMedal>? = medals.get(key)

    suspend fun putMedals(
        key: String,
        items: List<AnimeinMedal>,
    ) = medals.put(key, items)

    fun clearMedals() = medals.clear()

    fun peekOtherPokemon(key: String): List<BattlePokemon>? = otherPokemon.peek(key)

    suspend fun readStaleOtherPokemon(key: String): List<BattlePokemon>? = otherPokemon.readStale(key)

    suspend fun getOtherPokemon(key: String): List<BattlePokemon>? = otherPokemon.get(key)

    suspend fun putOtherPokemon(
        key: String,
        items: List<BattlePokemon>,
    ) = otherPokemon.put(key, items)

    fun peekLoveUsers(key: String): List<AnimeinLoveUser>? = loveUsers.peek(key)

    suspend fun readStaleLoveUsers(key: String): List<AnimeinLoveUser>? = loveUsers.readStale(key)

    suspend fun getLoveUsers(key: String): List<AnimeinLoveUser>? = loveUsers.get(key)

    suspend fun putLoveUsers(
        key: String,
        items: List<AnimeinLoveUser>,
    ) = loveUsers.put(key, items)

    fun clearLoveUsers() {
        loveUsers.clear()
        clearBattleCaches()
    }

    fun peekBattleInfo(userId: String?): BattleInfo? = battleInfo.peek(uidKey(userId))

    suspend fun readStaleBattleInfo(userId: String?): BattleInfo? = battleInfo.readStale(uidKey(userId))

    suspend fun getBattleInfo(key: String): BattleInfo? = battleInfo.get(key)

    suspend fun putBattleInfo(
        key: String,
        info: BattleInfo,
    ) = battleInfo.put(key, info)

    fun peekBattlePokemonList(userId: String?): List<BattlePokemon>? = battlePokemonList.peek(uidKey(userId))

    suspend fun readStaleBattlePokemonList(userId: String?): List<BattlePokemon>? =
        battlePokemonList.readStale(uidKey(userId))

    suspend fun getBattlePokemonList(key: String): List<BattlePokemon>? = battlePokemonList.get(key)

    suspend fun putBattlePokemonList(
        key: String,
        items: List<BattlePokemon>,
    ) = battlePokemonList.put(key, items)

    fun peekBattleRankList(userId: String?): List<BattleRankEntry>? = battleRankList.peek(uidKey(userId))

    suspend fun readStaleBattleRankList(userId: String?): List<BattleRankEntry>? =
        battleRankList.readStale(uidKey(userId))

    suspend fun getBattleRankList(key: String): List<BattleRankEntry>? = battleRankList.get(key)

    suspend fun putBattleRankList(
        key: String,
        items: List<BattleRankEntry>,
    ) = battleRankList.put(key, items)

    fun peekBattleHistory(userId: String?): List<BattleHistoryEntry>? = battleHistory.peek(uidKey(userId))

    suspend fun readStaleBattleHistory(userId: String?): List<BattleHistoryEntry>? =
        battleHistory.readStale(uidKey(userId))

    suspend fun getBattleHistory(key: String): List<BattleHistoryEntry>? = battleHistory.get(key)

    suspend fun putBattleHistory(
        key: String,
        items: List<BattleHistoryEntry>,
    ) = battleHistory.put(key, items)

    fun peekBattleSliders(): List<BattleSliderItem>? = battleSliders.peek("battle_sliders")

    suspend fun readStaleBattleSliders(): List<BattleSliderItem>? = battleSliders.readStale("battle_sliders")

    suspend fun getBattleSliders(): List<BattleSliderItem>? = battleSliders.get("battle_sliders")

    suspend fun putBattleSliders(items: List<BattleSliderItem>) = battleSliders.put("battle_sliders", items)

    fun peekBattleBanned(section: String): List<BattleBannedPokemon>? = battleBanned.peek(section)

    suspend fun readStaleBattleBanned(section: String): List<BattleBannedPokemon>? = battleBanned.readStale(section)

    suspend fun getBattleBanned(section: String): List<BattleBannedPokemon>? = battleBanned.get(section)

    suspend fun putBattleBanned(
        section: String,
        items: List<BattleBannedPokemon>,
    ) = battleBanned.put(section, items)

    fun clearBattleCaches() {
        battleInfo.clear()
        battleListStores.forEach { it.clear() }
    }

    suspend fun getDiscussions(key: String): List<UserApi.Discussion>? = discussion.get(key)

    suspend fun putDiscussions(
        key: String,
        items: List<UserApi.Discussion>,
    ) = discussion.put(key, items)

    fun clearDiscussions() = discussion.clear()

    fun clearNotifications() = notification.clear()

    fun peekNotifications(
        userId: String?,
        page: Int = 1,
    ): List<AnimeinNotification>? = notification.peek("${userId ?: "0"}:$page")

    suspend fun readStaleNotifications(
        userId: String?,
        page: Int = 1,
    ): List<AnimeinNotification>? = notification.readStale("${userId ?: "0"}:$page")

    suspend fun getNotifications(key: String): List<AnimeinNotification>? = notification.get(key)

    suspend fun putNotifications(
        key: String,
        items: List<AnimeinNotification>,
    ) = notification.put(key, items)

    fun clearProfileCaches() {
        profileDiskStores.forEach { it.clear() }
        profileListStores.forEach { it.clear() }
    }

    fun clearAll() {
        clearProfileCaches()
        clearBattleCaches()
        clearDiscussions()
        clearNotifications()
    }

    fun trim() {
        allDiskStores.forEach { it.trim(MAX_DISK_AGE_MS) }
        allListStores.forEach { it.trim(MAX_DISK_AGE_MS) }
    }
}

data class AnimeinProfileSnapshot(
    val userId: String? = null,
    val favorites: List<Movie> = emptyList(),
    val favLoaded: Boolean = false,
    val favHasMore: Boolean = false,
    val favPage: Int = 0,
    val history: List<AnimeinHistoryItem> = emptyList(),
    val historyMovies: List<Movie> = emptyList(),
    val histLoaded: Boolean = false,
)

object AnimeinProfileCache {
    private const val MAX_DISK_AGE_MS = 7L * 24 * 60 * 60 * 1000
    private val gson = Gson()
    private val ioExecutor =
        Executors.newSingleThreadExecutor { r ->
            Thread(r, "animein-profile-cache-io").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
    private val writeGen = AtomicLong()
    private val tmpSeq = AtomicLong()

    @Volatile
    private var cacheFile: File? = null

    @Volatile
    private var snapshot: AnimeinProfileSnapshot = AnimeinProfileSnapshot()

    @Synchronized
    fun init(context: Context) {
        if (cacheFile != null) return
        val root = File(context.applicationContext.cacheDir, AppCache.ANIMEIN_CACHE_DIR).also { it.mkdirs() }
        val f = File(root, "profile_snapshot.json")
        cacheFile = f
        val gen = writeGen.get()
        ioExecutor.execute {
            if (writeGen.get() != gen) return@execute
            val activeUserId = UserSession.userId()
            if (activeUserId.isNullOrBlank() || !f.isFile) return@execute
            val parsed = runCatching { gson.fromJson(f.readText(), AnimeinProfileSnapshot::class.java) }.getOrNull()
            if (parsed != null && parsed.userId == activeUserId && UserSession.userId() == activeUserId) {
                val applied =
                    synchronized(this@AnimeinProfileCache) {
                        if (writeGen.get() != gen) {
                            false
                        } else {
                            snapshot = parsed
                            true
                        }
                    }
                if (applied) {
                    parsed.favorites.forEach { m ->
                        val id = m.id?.takeIf { it.isNotBlank() } ?: return@forEach
                        UserApi.rememberFavorite(id, true)
                    }
                }
            } else if (writeGen.get() == gen) {
                val _ = runCatching { f.delete() }
            }
        }
    }

    fun peek(userId: String?): AnimeinProfileSnapshot {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return AnimeinProfileSnapshot()
        val cur = snapshot
        return if (cur.userId == uid) cur else AnimeinProfileSnapshot(userId = uid)
    }

    @Synchronized
    fun saveFavorites(
        userId: String?,
        items: List<Movie>,
        page: Int,
        hasMore: Boolean,
    ) {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return
        val base = if (snapshot.userId == uid) snapshot else AnimeinProfileSnapshot(userId = uid)
        val next =
            base.copy(
                userId = uid,
                favorites = items,
                favLoaded = true,
                favPage = page,
                favHasMore = hasMore,
            )
        snapshot = next
        persistAsync(next)
    }

    @Synchronized
    fun saveHistory(
        userId: String?,
        items: List<AnimeinHistoryItem>,
        movies: List<Movie>? = null,
    ) {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return
        val base = if (snapshot.userId == uid) snapshot else AnimeinProfileSnapshot(userId = uid)
        val next =
            base.copy(
                userId = uid,
                history = items,
                historyMovies = movies ?: base.historyMovies,
                histLoaded = true,
            )
        snapshot = next
        persistAsync(next)
    }

    @Synchronized
    fun onFavoriteChanged(
        movieId: String,
        favorite: Boolean,
    ) {
        if (movieId.isBlank()) return
        val cur = snapshot
        if (!cur.favLoaded || cur.userId.isNullOrBlank()) return
        if (!favorite && cur.favorites.any { it.id == movieId }) {
            val next = cur.copy(favorites = cur.favorites.filterNot { it.id == movieId })
            snapshot = next
            persistAsync(next)
        }
    }

    @Synchronized
    fun trim() {
        val f = cacheFile ?: return
        if (UserSession.userId().isNullOrBlank()) {
            clear()
            return
        }
        if (f.isFile && System.currentTimeMillis() - f.lastModified() > MAX_DISK_AGE_MS) {
            clear()
        }
    }

    @Synchronized
    fun clear() {
        val gen = writeGen.incrementAndGet()
        snapshot = AnimeinProfileSnapshot()
        val f = cacheFile ?: return
        ioExecutor.execute {
            if (writeGen.get() != gen) return@execute
            val _ = runCatching { f.delete() }
        }
    }

    private fun persistAsync(value: AnimeinProfileSnapshot) {
        val gen = writeGen.incrementAndGet()
        val f = cacheFile ?: return
        ioExecutor.execute {
            if (writeGen.get() != gen) return@execute
            val json = runCatching { gson.toJson(value) }.getOrNull() ?: return@execute
            if (writeGen.get() != gen) return@execute
            val _ = runCatching {
                val parent = f.parentFile
                if (parent != null && !parent.exists()) parent.mkdirs()
                val tmp = File(parent, "${f.name}.${tmpSeq.incrementAndGet()}.tmp")
                tmp.writeText(json)
                if (writeGen.get() != gen) {
                    tmp.delete()
                    return@execute
                }
                if (!tmp.renameTo(f)) {
                    f.delete()
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            }
        }
    }
}

object ArtworkGalleryCache {
    private val gson = Gson()
    private val tmpSeq = AtomicLong()

    private const val MAX_MEM_ENTRIES = 60
    private const val MAX_DISK_FILES = 300
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(30)

    private class Entry(
        val value: MovieArtworkPage,
        val savedAt: Long,
    ) {
        val fresh: Boolean
            get() = System.currentTimeMillis() - savedAt < CachePolicy.ttlMs(CacheKind.STABLE)
    }

    private val mem =
        object : LinkedHashMap<String, Entry>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > MAX_MEM_ENTRIES
        }

    @Volatile
    private var dir: File? = null

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        dir =
            File(
                context.applicationContext.cacheDir,
                "${AppCache.ANIMEIN_CACHE_DIR}/artwork_gallery",
            ).also { it.mkdirs() }
    }

    fun key(
        listKey: String,
        movieId: String,
        sort: String,
        page: Int,
        userId: String?,
    ): String {
        val uid = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "${listKey}_${movieId}_${sort}_${page.coerceAtLeast(0)}_$uid"
    }

    private fun fileFor(cacheKey: String): File? {
        val d = dir ?: return null
        if (!d.exists()) d.mkdirs()
        val safe = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(140)
        return File(d, "$safe.json")
    }

    suspend fun get(cacheKey: String): MovieArtworkPage? {
        synchronized(mem) {
            val e = mem[cacheKey]
            if (e != null) {
                if (e.fresh) return e.value
                mem.remove(cacheKey)
            }
        }
        return withContext(Dispatchers.IO) {
            val f = fileFor(cacheKey)?.takeIf { it.isFile } ?: return@withContext null
            val age = System.currentTimeMillis() - f.lastModified()
            if (age >= CachePolicy.ttlMs(CacheKind.STABLE)) return@withContext null
            val parsed = runCatching { gson.fromJson(f.readText(), MovieArtworkPage::class.java) }.getOrNull()
            if (parsed == null) {
                f.delete()
                return@withContext null
            }
            synchronized(mem) { mem[cacheKey] = Entry(parsed, f.lastModified()) }
            parsed
        }
    }

    suspend fun put(
        cacheKey: String,
        page: MovieArtworkPage,
    ) {
        val now = System.currentTimeMillis()
        synchronized(mem) { mem[cacheKey] = Entry(page, now) }
        withContext(Dispatchers.IO) {
            val f = fileFor(cacheKey) ?: return@withContext
            runCatching {
                f.parentFile?.mkdirs()
                val tmp = File(f.parentFile, "${f.name}.${tmpSeq.incrementAndGet()}.tmp")
                tmp.writeText(gson.toJson(page))
                if (!tmp.renameTo(f)) {
                    f.delete()
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            }
        }
    }

    fun invalidateMovie(
        listKey: String,
        movieId: String,
    ) {
        val prefix = "${listKey}_${movieId}_"
        synchronized(mem) {
            mem.keys.removeAll { it.startsWith(prefix) }
        }
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { f ->
                if (f.name.startsWith(safePrefix)) f.delete()
            }
        }
    }

    fun invalidateKind(listKey: String) {
        val prefix = "${listKey}_"
        synchronized(mem) {
            mem.keys.removeAll { it.startsWith(prefix) }
        }
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { f ->
                if (f.name.startsWith(safePrefix)) f.delete()
            }
        }
    }

    fun clearCache() {
        synchronized(mem) { mem.clear() }
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { it.delete() }
        }
    }

    fun trim() {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        val now = System.currentTimeMillis()
        val alive = ArrayList<File>(files.size)
        for (f in files) {
            if (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_DISK_AGE_MS) {
                f.delete()
            } else {
                alive += f
            }
        }
        if (alive.size <= MAX_DISK_FILES) return
        alive.sortBy { it.lastModified() }
        alive.take(alive.size - MAX_DISK_FILES).forEach { it.delete() }
    }
}

object ManraCache {
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(21)

    private fun listTtlMs(): Long = CachePolicy.ttlMs(CacheKind.LIST)

    private fun listStaleMs(): Long = CachePolicy.staleWhileRevalidateMs(CacheKind.LIST)

    private fun detailTtlMs(): Long = CachePolicy.ttlMs(CacheKind.DETAIL)

    private fun detailStaleMs(): Long = CachePolicy.staleWhileRevalidateMs(CacheKind.DETAIL)

    private fun playTtlMs(): Long = CachePolicy.ttlMs(CacheKind.EPISODES)

    private fun playStaleMs(): Long = CachePolicy.staleWhileRevalidateMs(CacheKind.EPISODES)

    private val list =
        ListDiskStore("manra_list", ManraSummary::class.java, 32, 128, ::listTtlMs, ::listStaleMs)
    private val detail =
        DiskStore("manra_detail", ManraDetail::class.java, 64, 256, ::detailTtlMs, ::detailStaleMs)
    private val play =
        DiskStore("manra_play", ManraPlayData::class.java, 24, 128, ::playTtlMs, ::playStaleMs)
    private val castPanel =
        DiskStore("manra_cast_panel", ManraCastPanel::class.java, 64, 256, ::detailTtlMs, ::detailStaleMs)
    private val castGallery =
        DiskStore("manra_cast_gallery", ManraCastGalleryPage::class.java, 48, 256, ::listTtlMs, ::listStaleMs)

    fun init(context: Context) {
        val app = context.applicationContext
        list.init(app)
        detail.init(app)
        play.init(app)
        castPanel.init(app)
        castGallery.init(app)
    }

    fun peekList(key: String): List<ManraSummary>? = list.peek(key)

    suspend fun getList(key: String): List<ManraSummary>? = list.get(key)

    suspend fun putList(
        key: String,
        items: List<ManraSummary>,
    ) = list.put(key, items)

    fun clearList() = list.clear()

    fun peekDetail(key: String): ManraDetail? = detail.peek(key)

    suspend fun getDetail(key: String): ManraDetail? = detail.get(key)

    suspend fun putDetail(
        key: String,
        value: ManraDetail,
    ) = detail.put(key, value)

    fun removeDetail(key: String) = detail.remove(key)

    suspend fun getPlay(key: String): ManraPlayData? = play.get(key)

    suspend fun putPlay(
        key: String,
        value: ManraPlayData,
    ) = play.put(key, value)

    fun removePlay(key: String) = play.remove(key)

    fun peekCastPanel(key: String): ManraCastPanel? = castPanel.peek(key)

    suspend fun getCastPanel(key: String): ManraCastPanel? = castPanel.get(key)

    suspend fun putCastPanel(
        key: String,
        value: ManraCastPanel,
    ) = castPanel.put(key, value)

    fun clearCastPanel() = castPanel.clear()

    suspend fun getCastGallery(key: String): ManraCastGalleryPage? = castGallery.get(key)

    suspend fun putCastGallery(
        key: String,
        value: ManraCastGalleryPage,
    ) = castGallery.put(key, value)

    fun clearCastGallery() = castGallery.clear()

    fun trim(maxAgeMs: Long = MAX_DISK_AGE_MS) {
        list.trim(maxAgeMs)
        detail.trim(maxAgeMs)
        play.trim(maxAgeMs)
        castPanel.trim(maxAgeMs)
        castGallery.trim(maxAgeMs)
    }

    fun clear() {
        list.clear()
        detail.clear()
        play.clear()
        castPanel.clear()
        castGallery.clear()
    }
}

object AnimeinApiCache {
    private const val MAX_OLDEST_FILES = 64
    private const val MAX_OLDEST_AGE_MS = 30L * 24 * 60 * 60 * 1000L

    private val gson = Gson()
    private val unsafeFileChars = Regex("[^A-Za-z0-9_-]")
    val responses = ResponseCache()
    private val oldestCache = TtlCache<String, Api.OldestEpisodes>(maxEntries = 16, ttlMs = Long.MAX_VALUE)

    @Volatile
    private var oldestDir: File? = null

    fun init(context: Context) {
        val app = context.applicationContext
        responses.init(File(app.cacheDir, "${AppCache.ANIMEIN_CACHE_DIR}/api"))
        oldestDir = File(app.cacheDir, "${AppCache.ANIMEIN_CACHE_DIR}/oldest_episodes").also { it.mkdirs() }
    }

    private fun oldestFile(id: String): File? {
        val dir = oldestDir ?: return null
        return File(dir, id.replace(unsafeFileChars, "_") + ".json")
    }

    fun cachedOldestEpisodes(id: String): Api.OldestEpisodes? {
        oldestCache.get(id)?.let { return it }
        val file = oldestFile(id)?.takeIf { it.exists() } ?: return null
        val loaded =
            runCatching { gson.fromJson(file.readText(), Api.OldestEpisodes::class.java) }
                .getOrNull()
        if (loaded == null) {
            file.delete()
            return null
        }
        oldestCache.put(id, loaded)
        return loaded
    }

    fun cacheOldestEpisodes(
        id: String,
        state: Api.OldestEpisodes,
    ) {
        oldestCache.put(id, state)
        val file = oldestFile(id) ?: return
        val json = gson.toJson(state)
        AppScope.io.launch {
            val _ = runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(json)
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                }
            }
        }
    }

    fun clear() {
        responses.clear()
        oldestCache.clear()
        oldestDir?.listFiles()?.forEach { it.delete() }
    }

    fun trim() {
        responses.trim()
        val dir = oldestDir ?: return
        val files = dir.listFiles() ?: return
        val now = System.currentTimeMillis()
        val jsonFiles = ArrayList<File>(files.size)
        for (f in files) {
            if (!f.isFile) continue
            if (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_OLDEST_AGE_MS) {
                f.delete()
            } else {
                jsonFiles += f
            }
        }
        if (jsonFiles.size > MAX_OLDEST_FILES) {
            jsonFiles
                .sortedByDescending { it.lastModified() }
                .drop(MAX_OLDEST_FILES)
                .forEach { it.delete() }
        }
    }
}

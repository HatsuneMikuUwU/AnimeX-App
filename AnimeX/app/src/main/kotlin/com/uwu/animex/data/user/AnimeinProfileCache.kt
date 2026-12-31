package com.uwu.animex.data.user

import android.content.Context
import com.google.gson.Gson
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.data.model.Movie
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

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
                try {
                    f.delete()
                } catch (_: Exception) {
                }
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
    fun trimMemory() {
        snapshot = AnimeinProfileSnapshot()
    }

    @Synchronized
    fun clear() {
        val gen = writeGen.incrementAndGet()
        snapshot = AnimeinProfileSnapshot()
        val f = cacheFile ?: return
        ioExecutor.execute {
            if (writeGen.get() != gen) return@execute
            try {
                f.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun persistAsync(value: AnimeinProfileSnapshot) {
        val gen = writeGen.incrementAndGet()
        val f = cacheFile ?: return
        ioExecutor.execute {
            if (writeGen.get() != gen) return@execute
            val json = runCatching { gson.toJson(value) }.getOrNull() ?: return@execute
            if (writeGen.get() != gen) return@execute
            try {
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
            } catch (_: Exception) {
            }
        }
    }
}

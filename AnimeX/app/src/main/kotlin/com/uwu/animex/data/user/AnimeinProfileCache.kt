package com.uwu.animex.data.user

import android.content.Context
import com.google.gson.Gson
import com.uwu.animex.data.model.Movie
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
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
    private val gson = Gson()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tmpSeq = AtomicLong()

    @Volatile
    private var cacheFile: File? = null

    @Volatile
    private var snapshot: AnimeinProfileSnapshot = AnimeinProfileSnapshot()

    @Synchronized
    fun init(context: Context) {
        if (cacheFile != null) return
        val f = File(context.applicationContext.cacheDir, "animein_profile_cache.json")
        cacheFile = f
        val activeUserId = UserSession.userId()
        if (activeUserId.isNullOrBlank()) return
        if (!f.isFile) return
        val parsed = runCatching { gson.fromJson(f.readText(), AnimeinProfileSnapshot::class.java) }.getOrNull()
        if (parsed != null && parsed.userId == activeUserId) {
            snapshot = parsed
            parsed.favorites.forEach { m ->
                val id = m.id?.takeIf { it.isNotBlank() } ?: return@forEach
                UserApi.rememberFavorite(id, true)
            }
        } else {
            try {
                f.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun peek(userId: String?): AnimeinProfileSnapshot {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return AnimeinProfileSnapshot()
        val cur = snapshot
        return if (cur.userId == uid) cur else AnimeinProfileSnapshot(userId = uid)
    }

    fun knownNotFavorite(
        userId: String?,
        movieId: String,
    ): Boolean {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return false
        if (movieId.isBlank()) return false
        val cur = snapshot
        return cur.userId == uid &&
            cur.favLoaded &&
            !cur.favHasMore &&
            cur.favorites.none { it.id == movieId }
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
        movies: List<Movie> = snapshot.historyMovies,
    ) {
        val uid = userId?.takeIf { it.isNotBlank() } ?: return
        val base = if (snapshot.userId == uid) snapshot else AnimeinProfileSnapshot(userId = uid)
        val next =
            base.copy(
                userId = uid,
                history = items,
                historyMovies = movies,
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
    fun clear() {
        snapshot = AnimeinProfileSnapshot()
        val f = cacheFile ?: return
        ioScope.launch {
            try {
                f.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun persistAsync(value: AnimeinProfileSnapshot) {
        val f = cacheFile ?: return
        val json = runCatching { gson.toJson(value) }.getOrNull() ?: return
        ioScope.launch {
            try {
                val parent = f.parentFile
                val tmp = File(parent, "${f.name}.${tmpSeq.incrementAndGet()}.tmp")
                tmp.writeText(json)
                if (!tmp.renameTo(f)) {
                    f.delete()
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            } catch (_: Exception) {
            }
        }
    }
}

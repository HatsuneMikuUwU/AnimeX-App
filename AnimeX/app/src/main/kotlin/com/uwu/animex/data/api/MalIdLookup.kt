package com.uwu.animex.data.api

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.model.Movie
import com.uwu.animex.sync.mal.MALApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object MalIdLookup {
    data class Ids(
        val malId: Int? = null,
        val aniId: Int? = null,
    )

    private data class AltTitles(
        val en: String? = null,
        val ja: String? = null,
        val synonyms: List<String>? = null,
    )

    private data class StartSeason(
        val year: Int? = null,
    )

    private data class MalNode(
        val id: Int? = null,
        val title: String? = null,
        @SerializedName("alternative_titles") val alternativeTitles: AltTitles? = null,
        @SerializedName("media_type") val mediaType: String? = null,
        @SerializedName("num_episodes") val numEpisodes: Int? = null,
        @SerializedName("start_date") val startDate: String? = null,
        @SerializedName("start_season") val startSeason: StartSeason? = null,
    ) {
        val year: Int?
            get() =
                startSeason?.year?.takeIf { it > 0 }
                    ?: startDate
                        ?.take(4)
                        ?.toIntOrNull()
                        ?.takeIf { it > 0 }
    }

    private data class MalItem(
        val node: MalNode? = null,
    )

    private data class MalSearchResponse(
        val data: List<MalItem>? = null,
    )

    private const val PREF_NAME = "animex_id_map_cache"
    private const val ENDPOINT = "https://api.myanimelist.net/v2/anime"
    private const val FIELDS = "alternative_titles,media_type,num_episodes,start_date,start_season"
    private const val SEARCH_LIMIT = "10"
    private const val MIN_QUERY_LEN = 3
    private const val MAX_QUERY_LEN = 64
    private const val MAX_SEARCH_ATTEMPTS = 3
    private const val MAX_DISK_ENTRIES = 1_000

    private val gson = Gson()
    private val idsCache = TtlCache<String, Ids>(maxEntries = 512, ttlMs = { Long.MAX_VALUE })
    private val missCache = TtlCache<String, Boolean>(maxEntries = 128, ttlMs = { CachePolicy.ttlMs(CacheKind.DETAIL) })
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Ids?>>()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun trim() {
        missCache.clear()
        val p = prefs ?: return
        val all = p.all
        if (all.size <= MAX_DISK_ENTRIES) return
        val excess = all.keys.take(all.size - MAX_DISK_ENTRIES)
        val editor = p.edit()
        for (k in excess) {
            editor.remove(k)
        }
        editor.apply()
    }

    private fun readDisk(movieId: String): Ids? {
        val raw = prefs?.getString(movieId, null) ?: return null
        val parts = raw.split(':')
        if (parts.size < 2) return null
        val mal = parts[0].toIntOrNull()?.takeIf { it > 0 }
        val ani = parts[1].toIntOrNull()?.takeIf { it > 0 }
        if (mal == null && ani == null) return null
        return Ids(malId = mal, aniId = ani)
    }

    private fun writeDisk(
        movieId: String,
        malId: Int?,
        aniId: Int?,
    ) {
        if (malId == null && aniId == null) return
        prefs?.edit()?.putString(movieId, "${malId ?: 0}:${aniId ?: 0}")?.apply()
    }

    fun cachedIds(movieId: String?): Ids? {
        if (movieId.isNullOrBlank()) return null
        idsCache.get(movieId)?.let { cached ->
            if (cached.malId != null || cached.aniId != null) return cached
        }
        val disk = readDisk(movieId) ?: return null
        idsCache.put(movieId, disk)
        return disk
    }

    fun rememberIds(
        movieId: String?,
        malId: Int? = null,
        aniId: Int? = null,
    ) {
        if (movieId.isNullOrBlank()) return
        val newMal = malId?.takeIf { it > 0 }
        val newAni = aniId?.takeIf { it > 0 }
        if (newMal == null && newAni == null) return

        val existing = idsCache.get(movieId) ?: readDisk(movieId)
        val mergedMal = newMal ?: existing?.malId
        val mergedAni = newAni ?: existing?.aniId
        val merged = Ids(malId = mergedMal, aniId = mergedAni)
        missCache.remove(movieId)
        idsCache.put(movieId, merged)
        writeDisk(movieId, mergedMal, mergedAni)
    }

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private suspend fun search(query: String): List<MalNode> =
        withContext(Dispatchers.IO) {
            val cleaned = query.trim().take(MAX_QUERY_LEN).trim()
            if (cleaned.length < MIN_QUERY_LEN) return@withContext emptyList()
            val clientId = MALApi.CLIENT_ID.trim()
            if (clientId.isEmpty()) return@withContext emptyList()

            val url =
                ENDPOINT
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("q", cleaned)
                    .addQueryParameter("limit", SEARCH_LIMIT)
                    .addQueryParameter("fields", FIELDS)
                    .addQueryParameter("nsfw", "true")
                    .build()
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("X-MAL-CLIENT-ID", clientId)
                    .get()
                    .build()

            for (attempt in 1..MAX_SEARCH_ATTEMPTS) {
                var retryAfterMs = 0L
                var retryable = false
                val result =
                    http.newCall(req).execute().use { r ->
                        when {
                            r.code == 400 || r.code == 404 -> emptyList()
                            r.code == 429 -> {
                                retryable = true
                                retryAfterMs = r.header("Retry-After")?.toLongOrNull()?.times(1000L) ?: 0L
                                null
                            }
                            r.code >= 500 -> {
                                retryable = true
                                null
                            }
                            !r.isSuccessful -> error("MAL HTTP ${r.code}")
                            else ->
                                gson
                                    .fromJson(r.body.string(), MalSearchResponse::class.java)
                                    ?.data
                                    ?.mapNotNull { it.node }
                                    .orEmpty()
                        }
                    }
                if (result != null) return@withContext result
                if (!retryable || attempt == MAX_SEARCH_ATTEMPTS) error("MAL search failed")
                delay(if (retryAfterMs > 0L) retryAfterMs.coerceAtMost(5_000L) else 400L * attempt)
            }
            emptyList()
        }

    private suspend fun lookupMedia(movie: Movie): MalNode? {
        val knownEps = TitleMatcher.knownEpisodes(movie.id)
        return TitleMatcher
            .match(
                titles = TitleMatcher.titlesOf(movie),
                fetch = { q -> search(q) },
                idOf = { it.id?.toString() },
                titlesOf = { m -> listOfNotNull(m.title, m.alternativeTitles?.en, m.alternativeTitles?.ja) },
                synonymsOf = { it.alternativeTitles?.synonyms.orEmpty() },
                typeOf = { it.mediaType },
                yearOf = { it.year },
                episodesOf = { it.numEpisodes?.takeIf { ep -> ep > 0 } },
                wantedType = movie.type,
                wantedYear = TitleMatcher.yearOf(movie),
                wantedEpisodes = knownEps,
            ).guess
    }

    fun clearCache() {
        idsCache.clear()
        missCache.clear()
        prefs?.edit()?.clear()?.apply()
    }

    suspend fun findIds(movieId: String?): Ids? {
        if (movieId.isNullOrBlank()) return null
        idsCache.get(movieId)?.let { return it.takeIf { ids -> ids.malId != null || ids.aniId != null } }
        readDisk(movieId)?.let {
            idsCache.put(movieId, it)
            return it
        }
        if (missCache.get(movieId) == true) return null

        val fresh = CompletableDeferred<Ids?>()
        val existing = inFlight.putIfAbsent(movieId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val resolved =
                run {
                    readDisk(movieId)?.let {
                        idsCache.put(movieId, it)
                        return@run it
                    }
                    val movie =
                        Api.peekDetail(movieId)?.movie
                            ?: runSuspendCatching { Api.detail(movieId) }.getOrNull()
                            ?: return@run null
                    val media =
                        try {
                            lookupMedia(movie)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            return@run null
                        }
                    val mediaMalId = media?.id?.takeIf { it > 0 }
                    if (mediaMalId != null) {
                        rememberIds(movieId, malId = mediaMalId)
                        cachedIds(movieId) ?: Ids(malId = mediaMalId)
                    } else {
                        missCache.put(movieId, true)
                        null
                    }
                }
            fresh.complete(resolved)
            resolved
        } catch (t: Throwable) {
            fresh.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(movieId, fresh)
        }
    }

    suspend fun find(movieId: String?): Int? = findIds(movieId)?.malId
}

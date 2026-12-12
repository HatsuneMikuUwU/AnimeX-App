package com.uwu.animex.data.api

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.JsonObject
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object MalIdLookup {
    private data class Titles(
        val romaji: String? = null,
        val english: String? = null,
        val native: String? = null,
    )

    data class Ids(
        val malId: Int? = null,
        val aniId: Int? = null,
        val aniScore: Int? = null,
    )

    private data class StartDate(
        val year: Int? = null,
    )

    private data class Media(
        val id: Int? = null,
        val idMal: Int? = null,
        val format: String? = null,
        val episodes: Int? = null,
        val seasonYear: Int? = null,
        val startDate: StartDate? = null,
        val title: Titles? = null,
        val synonyms: List<String>? = null,
        val averageScore: Int? = null,
        val meanScore: Int? = null,
    ) {
        val score: Int? get() = averageScore?.takeIf { it > 0 } ?: meanScore?.takeIf { it > 0 }
        val year: Int? get() = seasonYear?.takeIf { it > 0 } ?: startDate?.year?.takeIf { it > 0 }
    }

    private data class PageData(
        val media: List<Media>? = null,
    )

    private data class DataNode(
        @SerializedName("Page") val page: PageData? = null,
        @SerializedName("Media") val media: Media? = null,
    )

    private data class Envelope(
        val data: DataNode? = null,
    )

    private data class MalScoreResponse(
        val mean: Double? = null,
    )

    private const val PREF_NAME = "animex_id_map_cache"
    private const val ENDPOINT = "https://graphql.anilist.co"
    private const val MAL_API = "https://api.myanimelist.net/v2"
    private const val QUERY =
        "query(${'$'}s: String) { Page(page: 1, perPage: 10) { " +
            "media(search: ${'$'}s, type: ANIME, sort: [SEARCH_MATCH]) " +
            "{ id idMal format episodes seasonYear startDate { year } title { romaji english native } synonyms averageScore meanScore } } }"
    private const val SCORE_QUERY =
        "query(${'$'}id: Int) { Media(id: ${'$'}id, type: ANIME) { id averageScore meanScore } }"
    private const val MAX_SEARCH_ATTEMPTS = 3

    private val JSON = "application/json".toMediaType()
    private val gson = Gson()
    private val idsCache = TtlCache<String, Ids>(maxEntries = 512, ttlMs = { CachePolicy.ttlMs(CacheKind.DETAIL) })
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Ids?>>()
    private val aniScoreCache = TtlCache<Int, Int>(maxEntries = 128, ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) })
    private val aniScoreInFlight = ConcurrentHashMap<Int, CompletableDeferred<Int?>>()
    private val malScoreCache = TtlCache<Int, Double>(maxEntries = 128, ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) })
    private val malScoreInFlight = ConcurrentHashMap<Int, CompletableDeferred<Double?>>()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private fun readDisk(movieId: String): Ids? {
        val raw = prefs?.getString(movieId, null) ?: return null
        val parts = raw.split(':')
        if (parts.size < 2) return null
        val mal = parts[0].toIntOrNull()?.takeIf { it > 0 }
        val ani = parts[1].toIntOrNull()?.takeIf { it > 0 }
        if (mal == null && ani == null) return null
        return Ids(malId = mal, aniId = ani, aniScore = ani?.let { aniScoreCache.get(it) })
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
        aniScore: Int? = null,
    ) {
        if (movieId.isNullOrBlank()) return
        val newMal = malId?.takeIf { it > 0 }
        val newAni = aniId?.takeIf { it > 0 }
        val newScore = aniScore?.takeIf { it > 0 }
        if (newMal == null && newAni == null) return

        val existing = idsCache.get(movieId) ?: readDisk(movieId)
        val mergedMal = newMal ?: existing?.malId
        val mergedAni = newAni ?: existing?.aniId
        val mergedScore = newScore ?: existing?.aniScore ?: mergedAni?.let { aniScoreCache.get(it) }

        if (mergedAni != null && mergedScore != null) {
            aniScoreCache.put(mergedAni, mergedScore)
        }
        val merged = Ids(malId = mergedMal, aniId = mergedAni, aniScore = mergedScore)
        idsCache.put(movieId, merged)
        writeDisk(movieId, mergedMal, mergedAni)
    }

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private suspend fun search(query: String): List<Media> =
        withContext(Dispatchers.IO) {
            val payload =
                JsonObject()
                    .apply {
                        addProperty("query", QUERY)
                        add("variables", JsonObject().apply { addProperty("s", query) })
                    }.toString()
            val req =
                Request
                    .Builder()
                    .url(ENDPOINT)
                    .header("Accept", "application/json")
                    .post(payload.toRequestBody(JSON))
                    .build()
            for (attempt in 1..MAX_SEARCH_ATTEMPTS) {
                var retryAfterMs = 0L
                var retryable = false
                val result =
                    http.newCall(req).execute().use { r ->
                        when {
                            r.code == 404 -> emptyList()
                            r.code == 429 -> {
                                retryable = true
                                retryAfterMs = r.header("Retry-After")?.toLongOrNull()?.times(1000L) ?: 0L
                                null
                            }
                            r.code >= 500 -> {
                                retryable = true
                                null
                            }
                            !r.isSuccessful -> error("AniList HTTP ${r.code}")
                            else ->
                                gson
                                    .fromJson(r.body.string(), Envelope::class.java)
                                    ?.data
                                    ?.page
                                    ?.media
                                    .orEmpty()
                        }
                    }
                if (result != null) return@withContext result
                if (!retryable || attempt == MAX_SEARCH_ATTEMPTS) error("AniList search failed")
                delay(if (retryAfterMs > 0L) retryAfterMs.coerceAtMost(5_000L) else 400L * attempt)
            }
            emptyList()
        }

    private suspend fun lookupMedia(movie: Movie): Media? {
        val knownEps = TitleMatcher.knownEpisodes(movie.id)
        return TitleMatcher
            .match(
                titles = TitleMatcher.titlesOf(movie),
                fetch = { q -> search(q) },
                idOf = { (it.id ?: it.idMal)?.toString() },
                titlesOf = { m -> listOfNotNull(m.title?.romaji, m.title?.english, m.title?.native) },
                synonymsOf = { it.synonyms.orEmpty() },
                typeOf = { it.format },
                yearOf = { it.year },
                episodesOf = { it.episodes },
                wantedType = movie.type,
                wantedYear = TitleMatcher.yearOf(movie),
                wantedEpisodes = knownEps,
            ).guess
    }

    fun clearCache() {
        idsCache.clear()
        aniScoreCache.clear()
        malScoreCache.clear()
        prefs?.edit()?.clear()?.apply()
    }

    suspend fun findIds(movieId: String?): Ids? {
        if (movieId.isNullOrBlank()) return null
        idsCache.get(movieId)?.let { return it.takeIf { ids -> ids.malId != null || ids.aniId != null } }
        readDisk(movieId)?.let {
            idsCache.put(movieId, it)
            return it
        }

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
                    val mediaMalId = media?.idMal?.takeIf { it > 0 }
                    val mediaAniId = media?.id?.takeIf { it > 0 }
                    val mediaScore = media?.score
                    val ids = Ids(mediaMalId, mediaAniId, mediaScore)
                    if (mediaMalId != null || mediaAniId != null) {
                        rememberIds(movieId, mediaMalId, mediaAniId, mediaScore)
                        ids
                    } else {
                        idsCache.put(movieId, ids)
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

    fun cachedMalScore(malId: Int): Double? = if (malId <= 0) null else malScoreCache.get(malId)

    suspend fun malScore(
        malId: Int,
        forceRefresh: Boolean = false,
    ): Double? {
        if (malId <= 0) return null
        if (!forceRefresh) {
            malScoreCache.get(malId)?.let { return it }
        }

        val fresh = CompletableDeferred<Double?>()
        val existing = malScoreInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val score = fetchMalScore(malId)
            fresh.complete(score)
            score
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(null)
            null
        } finally {
            malScoreInFlight.remove(malId, fresh)
        }
    }

    private suspend fun fetchMalScore(malId: Int): Double? =
        withContext(Dispatchers.IO) {
            val clientId = MALApi.CLIENT_ID
            if (clientId.isBlank()) return@withContext null
            val req =
                Request
                    .Builder()
                    .url("$MAL_API/anime/$malId?fields=mean")
                    .header("X-MAL-CLIENT-ID", clientId)
                    .header("Accept", "application/json")
                    .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val score =
                    gson
                        .fromJson(r.body.string(), MalScoreResponse::class.java)
                        ?.mean
                        ?.takeIf { it > 0.0 }
                if (score != null) {
                    malScoreCache.put(malId, score)
                }
                score
            }
        }

    fun cachedAniListScore(aniId: Int): Int? = if (aniId <= 0) null else aniScoreCache.get(aniId)

    suspend fun aniListScore(
        aniId: Int,
        forceRefresh: Boolean = false,
    ): Int? {
        if (aniId <= 0) return null
        if (!forceRefresh) {
            aniScoreCache.get(aniId)?.let { return it }
        }

        val fresh = CompletableDeferred<Int?>()
        val existing = aniScoreInFlight.putIfAbsent(aniId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val score = fetchAniListScore(aniId)
            fresh.complete(score)
            score
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(null)
            null
        } finally {
            aniScoreInFlight.remove(aniId, fresh)
        }
    }

    private suspend fun fetchAniListScore(aniId: Int): Int? =
        withContext(Dispatchers.IO) {
            val payload =
                JsonObject()
                    .apply {
                        addProperty("query", SCORE_QUERY)
                        add("variables", JsonObject().apply { addProperty("id", aniId) })
                    }.toString()
            val req =
                Request
                    .Builder()
                    .url(ENDPOINT)
                    .header("Accept", "application/json")
                    .post(payload.toRequestBody(JSON))
                    .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val score =
                    gson
                        .fromJson(r.body.string(), Envelope::class.java)
                        ?.data
                        ?.media
                        ?.score
                if (score != null) {
                    aniScoreCache.put(aniId, score)
                }
                score
            }
        }
}

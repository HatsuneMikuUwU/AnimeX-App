package com.uwu.animex.data.api

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.sync.mal.MALApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class AnimeScoreInfo(
    val malScore: Double? = null,
    val aniListScore: Int? = null,
)

object AnimeScores {
    private const val MAL_BASE = "https://api.myanimelist.net/v2/anime/"
    private const val ANILIST_ENDPOINT = "https://graphql.anilist.co"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private val mem = TtlCache<String, AnimeScoreInfo>(maxEntries = 256, ttlMs = { CachePolicy.ttlMs(CacheKind.DETAIL) })
    private val disk = JsonDiskCache(dirName = "anime_scores_cache", maxFiles = 256)

    fun init(context: Context) {
        disk.init(context)
        disk.trim(CachePolicy.ttlMs(CacheKind.DETAIL))
    }

    fun clearCache() {
        mem.clear()
        disk.clear()
    }

    fun peek(movieId: String?): AnimeScoreInfo? {
        if (movieId.isNullOrBlank()) return null
        val cached = mem.get(movieId)
        val preloadedMal = Mal.preloaded(movieId)?.publicScore?.takeIf { it > 0.0 }
        val preloadedAni = AniList.preloaded(movieId)?.publicScore?.roundToInt()?.takeIf { it > 0 }
        if (cached == null && preloadedMal == null && preloadedAni == null) return null
        return AnimeScoreInfo(
            malScore = preloadedMal ?: cached?.malScore,
            aniListScore = preloadedAni ?: cached?.aniListScore,
        )
    }

    suspend fun load(
        movieId: String,
        source: SyncSource,
        malIdHint: Int? = null,
        aniListIdHint: Int? = null,
        force: Boolean = false,
    ): AnimeScoreInfo {
        if (movieId.isBlank()) return AnimeScoreInfo()

        val needMal = source == SyncSource.MAL || source == SyncSource.LOCAL
        val needAni = source == SyncSource.ANILIST || source == SyncSource.LOCAL

        val ttl = CachePolicy.ttlMs(CacheKind.DETAIL)
        val cached =
            if (force) {
                null
            } else {
                mem.get(movieId)
                    ?: disk.read<AnimeScoreInfo>(movieId, AnimeScoreInfo::class.java, ttl)?.also {
                        mem.put(movieId, it)
                    }
            }

        var malScore =
            (if (force) null else Mal.preloaded(movieId)?.publicScore?.takeIf { it > 0.0 })
                ?: cached?.malScore
        var aniScore =
            (if (force) null else AniList.preloaded(movieId)?.publicScore?.roundToInt()?.takeIf { it > 0 })
                ?: cached?.aniListScore

        val fetchMal = needMal && malScore == null
        val fetchAni = needAni && aniScore == null
        if (!fetchMal && !fetchAni) {
            return AnimeScoreInfo(malScore = malScore, aniListScore = aniScore)
        }

        val cachedIds = MalIdLookup.cachedIds(movieId)
        val initialMalId =
            malIdHint?.takeIf { it > 0 }
                ?: Mal.malIdFor(movieId)
                ?: cachedIds?.malId
                ?: if (fetchMal || (fetchAni && aniListIdHint?.takeIf { it > 0 } == null && AniList.aniListIdFor(movieId) == null && cachedIds?.aniId == null)) {
                    MalIdLookup.find(movieId)
                } else {
                    null
                }
        val initialAniId = aniListIdHint?.takeIf { it > 0 } ?: AniList.aniListIdFor(movieId) ?: cachedIds?.aniId
        var resolvedMalId = initialMalId

        coroutineScope {
            val malDeferred =
                if (fetchMal && initialMalId != null) {
                    async { fetchMalScore(initialMalId) }
                } else {
                    null
                }
            val aniDeferred =
                if (fetchAni && (initialAniId != null || initialMalId != null)) {
                    async { fetchAniListScore(aniId = initialAniId, malId = initialMalId) }
                } else {
                    null
                }

            val aniResult = aniDeferred?.await()
            if (aniResult != null) {
                if (aniResult.score != null) aniScore = aniResult.score
                if (aniResult.aniId != null || aniResult.malId != null) {
                    MalIdLookup.rememberIds(movieId, malId = aniResult.malId, aniId = aniResult.aniId)
                }
                if (resolvedMalId == null && aniResult.malId != null) {
                    resolvedMalId = aniResult.malId
                }
            }

            malScore = malDeferred?.await() ?: malScore
            val fallbackMalId = resolvedMalId
            if (fetchMal && malScore == null && fallbackMalId != null && malDeferred == null) {
                malScore = fetchMalScore(fallbackMalId)
            }
        }

        val merged =
            AnimeScoreInfo(
                malScore = malScore ?: cached?.malScore,
                aniListScore = aniScore ?: cached?.aniListScore,
            )
        if (merged.malScore != null || merged.aniListScore != null) {
            mem.put(movieId, merged)
            disk.write(movieId, merged)
        }
        return merged
    }

    private data class AniListFetchResult(
        val aniId: Int?,
        val malId: Int?,
        val score: Int?,
    )

    private suspend fun fetchMalScore(malId: Int): Double? =
        withContext(Dispatchers.IO) {
            val clientId = MALApi.CLIENT_ID.trim()
            if (clientId.isEmpty() || malId <= 0) return@withContext null
            try {
                val req =
                    Request
                        .Builder()
                        .url("$MAL_BASE$malId?fields=mean")
                        .header("Accept", "application/json")
                        .header("X-MAL-CLIENT-ID", clientId)
                        .get()
                        .build()
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@withContext null
                    val body = r.body.string()
                    val obj = JsonParser.parseString(body).asJsonObject
                    val meanEl = obj.get("mean")
                    if (meanEl == null || meanEl.isJsonNull) null else meanEl.asDouble.takeIf { it > 0.0 }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    private suspend fun fetchAniListScore(
        aniId: Int?,
        malId: Int?,
    ): AniListFetchResult? =
        withContext(Dispatchers.IO) {
            if ((aniId == null || aniId <= 0) && (malId == null || malId <= 0)) return@withContext null
            try {
                val query =
                    if (aniId != null && aniId > 0) {
                        "query(\$id: Int) { Media(id: \$id, type: ANIME) { id idMal averageScore meanScore } }"
                    } else {
                        "query(\$idMal: Int) { Media(idMal: \$idMal, type: ANIME) { id idMal averageScore meanScore } }"
                    }
                val vars = JsonObject()
                if (aniId != null && aniId > 0) {
                    vars.addProperty("id", aniId)
                } else if (malId != null && malId > 0) {
                    vars.addProperty("idMal", malId)
                }
                val payload =
                    JsonObject().apply {
                        addProperty("query", query)
                        add("variables", vars)
                    }
                val req =
                    Request
                        .Builder()
                        .url(ANILIST_ENDPOINT)
                        .header("Accept", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                        .build()
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@withContext null
                    val body = r.body.string()
                    val rootEl = JsonParser.parseString(body)
                    val dataEl = if (rootEl.isJsonObject) rootEl.asJsonObject.get("data") else null
                    val mediaEl = if (dataEl != null && dataEl.isJsonObject) dataEl.asJsonObject.get("Media") else null
                    val media =
                        if (mediaEl != null && mediaEl.isJsonObject) {
                            mediaEl.asJsonObject
                        } else {
                            return@withContext null
                        }
                    val resolvedAni = media.get("id")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                    val resolvedMal = media.get("idMal")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                    val avg = media.get("averageScore")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                    val mean = media.get("meanScore")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                    AniListFetchResult(
                        aniId = resolvedAni,
                        malId = resolvedMal,
                        score = avg ?: mean,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
}

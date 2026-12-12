package com.uwu.animex.data.api

import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TenraiRecommendation(
    val malId: Int,
    val title: String,
    val votes: Int,
)

data class TenraiEpisodeFlags(
    val filler: Set<Int> = emptySet(),
    val recap: Set<Int> = emptySet(),
) {
    val hasAny: Boolean get() = filler.isNotEmpty() || recap.isNotEmpty()

    fun isFiller(episodeNumber: Int?): Boolean = episodeNumber != null && episodeNumber in filler

    fun isRecap(episodeNumber: Int?): Boolean = episodeNumber != null && episodeNumber in recap
}

data class TenraiEpisodes(
    val episodes: Map<Int, AniZipEpisode> = emptyMap(),
    val flags: TenraiEpisodeFlags = TenraiEpisodeFlags(),
    val complete: Boolean = false,
)

fun AniZipInfo?.mergeWithTenrai(tenrai: Map<Int, AniZipEpisode>): AniZipInfo? {
    if (tenrai.isEmpty()) return this
    if (this == null) return AniZipInfo(episodes = tenrai)
    val merged = LinkedHashMap<Int, AniZipEpisode>(episodes.size + tenrai.size)
    for ((num, ep) in episodes) {
        val fb = tenrai[num]
        merged[num] =
            if (fb == null) {
                ep
            } else {
                AniZipEpisode(
                    title = ep.title?.takeIf { it.isNotBlank() } ?: fb.title,
                    overview = ep.overview?.takeIf { it.isNotBlank() } ?: fb.overview,
                    image = ep.image?.takeIf { it.isNotBlank() } ?: fb.image,
                    rating = ep.rating?.takeIf { it.isNotBlank() } ?: fb.rating,
                    runtime = ep.runtime?.takeIf { it > 0 } ?: fb.runtime,
                    airDate = ep.airDate?.takeIf { it.isNotBlank() } ?: fb.airDate,
                )
            }
    }
    for ((num, fb) in tenrai) {
        if (num !in merged) {
            merged[num] = fb
        }
    }
    return copy(episodes = merged)
}

object TenraiApi {
    private const val BASE_URL = "https://api.tenrai.org/v1"
    private const val MAX_ETAG_ENTRIES = 128
    private const val MAX_EPISODE_FLAG_PAGES = 6

    private data class EtagEntry(
        val etag: String,
        val items: List<TenraiRecommendation>,
    )

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private val recCache =
        TtlCache<Int, List<TenraiRecommendation>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val flagsCache =
        TtlCache<Int, TenraiEpisodeFlags>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val picturesCache =
        TtlCache<Int, List<String>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val episodesCache =
        TtlCache<Int, TenraiEpisodes>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val scoreCache =
        TtlCache<Int, Double>(
            maxEntries = 128,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val etagCache = ConcurrentHashMap<Int, EtagEntry>()
    private val inFlight = ConcurrentHashMap<Int, CompletableDeferred<List<TenraiRecommendation>>>()
    private val flagsInFlight = ConcurrentHashMap<Int, CompletableDeferred<TenraiEpisodeFlags>>()
    private val picturesInFlight = ConcurrentHashMap<Int, CompletableDeferred<List<String>>>()
    private val episodesInFlight = ConcurrentHashMap<Int, CompletableDeferred<TenraiEpisodes>>()
    private val scoreInFlight = ConcurrentHashMap<Int, CompletableDeferred<Double?>>()

    fun clearCache() {
        recCache.clear()
        flagsCache.clear()
        picturesCache.clear()
        episodesCache.clear()
        scoreCache.clear()
        etagCache.clear()
    }

    suspend fun recommendations(malId: Int): List<TenraiRecommendation> {
        if (malId <= 0) return emptyList()
        recCache.get(malId)?.let { return it }

        val fresh = CompletableDeferred<List<TenraiRecommendation>>()
        val existing = inFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchRecommendations(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            inFlight.remove(malId, fresh)
        }
    }

    suspend fun episodeFlags(malId: Int): TenraiEpisodeFlags {
        if (malId <= 0) return TenraiEpisodeFlags()
        flagsCache.get(malId)?.let { return it }

        val fresh = CompletableDeferred<TenraiEpisodeFlags>()
        val existing = flagsInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchEpisodeFlags(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            val empty = TenraiEpisodeFlags()
            fresh.complete(empty)
            empty
        } finally {
            flagsInFlight.remove(malId, fresh)
        }
    }

    fun cachedAnimeScore(malId: Int): Double? = if (malId <= 0) null else scoreCache.get(malId)

    suspend fun animeScore(
        malId: Int,
        forceRefresh: Boolean = false,
    ): Double? {
        if (malId <= 0) return null
        if (!forceRefresh) {
            scoreCache.get(malId)?.let { return it }
        }

        val fresh = CompletableDeferred<Double?>()
        val existing = scoreInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchAnimeScore(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(null)
            null
        } finally {
            scoreInFlight.remove(malId, fresh)
        }
    }

    private suspend fun fetchAnimeScore(malId: Int): Double? =
        withContext(Dispatchers.IO) {
            val req =
                Request
                    .Builder()
                    .url("$BASE_URL/anime/$malId")
                    .header("Accept", "application/json")
                    .build()

            http.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return@withContext null
                val score = parseAnimeScore(resp.body.string())
                if (score != null) {
                    scoreCache.put(malId, score)
                }
                score
            }
        }

    internal fun parseAnimeScore(json: String): Double? {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return null
        if (!root.isJsonObject) return null
        return root.asJsonObject
            .get("data")
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("score")
            ?.takeIf { it.isJsonPrimitive }
            ?.asJsonPrimitive
            ?.let { runCatching { it.asDouble }.getOrNull() }
            ?.takeIf { it > 0.0 }
    }

    suspend fun episodes(
        malId: Int,
        forceRefresh: Boolean = false,
    ): TenraiEpisodes {
        if (malId <= 0) return TenraiEpisodes()
        if (!forceRefresh) {
            episodesCache.get(malId)?.let { return it }
        }

        val fresh = CompletableDeferred<TenraiEpisodes>()
        val existing = episodesInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchEpisodes(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            val empty = TenraiEpisodes()
            fresh.complete(empty)
            empty
        } finally {
            episodesInFlight.remove(malId, fresh)
        }
    }

    private suspend fun fetchEpisodes(malId: Int): TenraiEpisodes =
        withContext(Dispatchers.IO) {
            val episodes = LinkedHashMap<Int, AniZipEpisode>()
            val filler = LinkedHashSet<Int>()
            val recap = LinkedHashSet<Int>()
            var page = 1
            var complete = false

            while (page <= MAX_EPISODE_FLAG_PAGES) {
                val req =
                    Request
                        .Builder()
                        .url("$BASE_URL/anime/$malId/episodes?page=$page")
                        .header("Accept", "application/json")
                        .build()

                val pageResult =
                    http.newCall(req).execute().use { resp ->
                        when (resp.code) {
                            404 -> {
                                complete = true
                                null
                            }
                            in 200..299 -> parseEpisodesPage(resp.body.string())
                            else -> return@withContext TenraiEpisodes()
                        }
                    } ?: break

                episodes.putAll(pageResult.episodes)
                filler.addAll(pageResult.filler)
                recap.addAll(pageResult.recap)
                if (!pageResult.hasNext || pageResult.episodes.isEmpty()) {
                    complete = true
                    break
                }
                page++
            }

            val flags = TenraiEpisodeFlags(filler = filler, recap = recap)
            val result = TenraiEpisodes(episodes = episodes, flags = flags, complete = complete)
            episodesCache.put(malId, result)
            if (complete) {
                flagsCache.put(malId, flags)
            }
            result
        }

    internal data class ParsedEpisodesPage(
        val episodes: Map<Int, AniZipEpisode>,
        val filler: Set<Int>,
        val recap: Set<Int>,
        val hasNext: Boolean,
    )

    internal fun parseEpisodesPage(json: String): ParsedEpisodesPage {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull()
            ?: return ParsedEpisodesPage(emptyMap(), emptySet(), emptySet(), false)
        if (!root.isJsonObject) return ParsedEpisodesPage(emptyMap(), emptySet(), emptySet(), false)
        val obj = root.asJsonObject
        val hasNext =
            obj
                .get("pagination")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("has_next_page")
                ?.takeIf { it.isJsonPrimitive }
                ?.asJsonPrimitive
                ?.let { runCatching { it.asBoolean }.getOrNull() }
                ?: false
        val data =
            obj.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return ParsedEpisodesPage(emptyMap(), emptySet(), emptySet(), false)

        val episodes = LinkedHashMap<Int, AniZipEpisode>(data.size())
        val filler = LinkedHashSet<Int>()
        val recap = LinkedHashSet<Int>()

        for (el in data) {
            if (!el.isJsonObject) continue
            val item = el.asJsonObject
            val epNum =
                item
                    .get("mal_id")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asInt }.getOrNull() }
                    ?.takeIf { it > 0 }
                    ?: continue

            fun str(key: String): String? =
                item
                    .get(key)
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

            val title = str("title") ?: str("title_romanji") ?: str("title_japanese")
            val overview = str("synopsis")
            val image =
                item
                    .get("images")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.get("jpg")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.get("image_url")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            val rawScore =
                item
                    .get("score")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asDouble }.getOrNull() }
                    ?.takeIf { it > 0.0 }
            val rating =
                rawScore?.let { s ->
                    val scaled = if (s <= 5.0) s * 2.0 else s
                    String.format(Locale.US, "%.2f", scaled)
                }
            val durationSec =
                item
                    .get("duration")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asInt }.getOrNull() }
                    ?.takeIf { it > 0 }
            val runtime = durationSec?.let { ((it + 30) / 60).coerceAtLeast(1) }
            val airDate = str("aired")?.take(10)?.takeIf { it.length == 10 }

            val isFiller =
                item
                    .get("filler")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asBoolean }.getOrNull() }
                    ?: false
            val isRecap =
                item
                    .get("recap")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asBoolean }.getOrNull() }
                    ?: false
            if (isFiller) filler.add(epNum)
            if (isRecap) recap.add(epNum)

            episodes[epNum] =
                AniZipEpisode(
                    title = title,
                    overview = overview,
                    image = image,
                    rating = rating,
                    runtime = runtime,
                    airDate = airDate,
                )
        }

        return ParsedEpisodesPage(episodes = episodes, filler = filler, recap = recap, hasNext = hasNext)
    }

    suspend fun pictures(
        malId: Int,
        forceRefresh: Boolean = false,
    ): List<String> {
        if (malId <= 0) return emptyList()
        if (!forceRefresh) {
            picturesCache.get(malId)?.let { return it }
        }

        val fresh = CompletableDeferred<List<String>>()
        val existing = picturesInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchPictures(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            picturesInFlight.remove(malId, fresh)
        }
    }

    private suspend fun fetchPictures(malId: Int): List<String> =
        withContext(Dispatchers.IO) {
            val req =
                Request
                    .Builder()
                    .url("$BASE_URL/anime/$malId/pictures")
                    .header("Accept", "application/json")
                    .build()

            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    404 -> {
                        picturesCache.put(malId, emptyList())
                        emptyList()
                    }
                    in 200..299 -> {
                        val urls = parsePictures(resp.body.string())
                        picturesCache.put(malId, urls)
                        urls
                    }
                    else -> emptyList()
                }
            }
        }

    private suspend fun fetchRecommendations(malId: Int): List<TenraiRecommendation> =
        withContext(Dispatchers.IO) {
            val previous = etagCache[malId]
            val req =
                Request
                    .Builder()
                    .url("$BASE_URL/anime/$malId/recommendations?sfw=true")
                    .header("Accept", "application/json")
                    .apply {
                        previous?.etag?.let { header("If-None-Match", it) }
                    }.build()

            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    304 -> {
                        val reused = previous?.items.orEmpty()
                        recCache.put(malId, reused)
                        reused
                    }
                    404 -> {
                        recCache.put(malId, emptyList())
                        emptyList()
                    }
                    in 200..299 -> {
                        val items = parseRecommendations(resp.body.string())
                        recCache.put(malId, items)
                        resp.header("ETag")?.trim()?.takeIf { it.isNotEmpty() }?.let { etag ->
                            if (etagCache.size >= MAX_ETAG_ENTRIES) {
                                etagCache.clear()
                            }
                            etagCache[malId] = EtagEntry(etag, items)
                        }
                        items
                    }
                    else -> emptyList()
                }
            }
        }

    private suspend fun fetchEpisodeFlags(malId: Int): TenraiEpisodeFlags =
        coroutineScope {
            val fillerJob = async { fetchFlaggedEpisodeNumbers(malId, "filler") }
            val recapJob = async { fetchFlaggedEpisodeNumbers(malId, "recap") }
            val filler = fillerJob.await()
            val recap = recapJob.await()
            if (filler == null && recap == null) {
                return@coroutineScope TenraiEpisodeFlags()
            }
            val flags = TenraiEpisodeFlags(filler = filler.orEmpty(), recap = recap.orEmpty())
            if (filler != null && recap != null) {
                flagsCache.put(malId, flags)
            }
            flags
        }

    private suspend fun fetchFlaggedEpisodeNumbers(
        malId: Int,
        flagParam: String,
    ): Set<Int>? =
        withContext(Dispatchers.IO) {
            val numbers = HashSet<Int>()
            var page = 1
            while (page <= MAX_EPISODE_FLAG_PAGES) {
                val req =
                    Request
                        .Builder()
                        .url("$BASE_URL/anime/$malId/episodes?$flagParam=true&page=$page")
                        .header("Accept", "application/json")
                        .build()

                val pageResult =
                    http.newCall(req).execute().use { resp ->
                        when (resp.code) {
                            404 -> emptySet<Int>() to false
                            in 200..299 -> parseEpisodeNumbersPage(resp.body.string())
                            else -> return@withContext null
                        }
                    }
                numbers.addAll(pageResult.first)
                if (!pageResult.second || pageResult.first.isEmpty()) break
                page++
            }
            numbers
        }

    internal fun parseRecommendations(json: String): List<TenraiRecommendation> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val data = root.asJsonObject
            .get("data")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray ?: return emptyList()

        val byId = LinkedHashMap<Int, TenraiRecommendation>()
        for (el in data) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val entry = obj.get("entry")?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val malId =
                entry
                    .get("mal_id")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asInt }.getOrNull() }
                    ?.takeIf { it > 0 }
                    ?: continue
            val title =
                entry
                    .get("title")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: continue
            val votes =
                obj
                    .get("votes")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asInt }.getOrNull() }
                    ?.coerceAtLeast(0)
                    ?: 0

            val existing = byId[malId]
            if (existing == null || votes > existing.votes) {
                byId[malId] = TenraiRecommendation(malId = malId, title = title, votes = votes)
            }
        }
        return byId.values.sortedByDescending { it.votes }
    }

    internal fun parseEpisodeNumbersPage(json: String): Pair<Set<Int>, Boolean> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptySet<Int>() to false
        if (!root.isJsonObject) return emptySet<Int>() to false
        val obj = root.asJsonObject
        val hasNext =
            obj
                .get("pagination")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("has_next_page")
                ?.takeIf { it.isJsonPrimitive }
                ?.asJsonPrimitive
                ?.let { runCatching { it.asBoolean }.getOrNull() }
                ?: false
        val data = obj.get("data")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptySet<Int>() to false

        val numbers = LinkedHashSet<Int>()
        for (el in data) {
            if (!el.isJsonObject) continue
            val epNum =
                el.asJsonObject
                    .get("mal_id")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asJsonPrimitive
                    ?.let { runCatching { it.asInt }.getOrNull() }
                    ?.takeIf { it > 0 }
                    ?: continue
            numbers.add(epNum)
        }
        return numbers to hasNext
    }

    internal fun parsePictures(json: String): List<String> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val data =
            root.asJsonObject
                .get("data")
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray ?: return emptyList()

        val seen = HashSet<String>()
        val result = ArrayList<String>(data.size())
        for (el in data) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val jpg = obj.get("jpg")?.takeIf { it.isJsonObject }?.asJsonObject
            val webp = obj.get("webp")?.takeIf { it.isJsonObject }?.asJsonObject
            val url =
                listOf(
                    jpg?.get("large_image_url"),
                    webp?.get("large_image_url"),
                    jpg?.get("image_url"),
                    webp?.get("image_url"),
                ).firstNotNullOfOrNull { candidate ->
                    candidate
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asString
                        ?.trim()
                        ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                } ?: continue
            if (seen.add(url.lowercase())) {
                result.add(url)
            }
        }
        return result
    }
}

package com.uwu.animex.data.api

import android.content.Context
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Movie
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.ln
import kotlin.math.roundToInt

data class SimilarMovie(
    val movie: Movie,
    val percent: Int,
)

object SimilarRepo {
    private const val MAX_GENRES = 3
    private const val MAX_RESULTS = 16
    private const val MAX_TENRAI_CANDIDATES = 18
    private const val MIN_COMMUNITY_RESULTS = 6
    private const val MATCH_CONCURRENCY = 4

    private val listType = object : TypeToken<List<SimilarMovie>>() {}.type
    private val disk = JsonDiskCache(dirName = "similar_cache", maxFiles = 512)
    private val cache =
        TtlCache<String, List<SimilarMovie>>(maxEntries = 40, ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) })

    fun init(context: Context) {
        disk.init(context)
    }

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.STABLE))
    }

    fun cached(id: String): List<SimilarMovie>? = cache.get(id)

    fun clearCache() {
        cache.clear()
        disk.clear()
    }

    suspend fun load(
        movie: Movie,
        seasons: List<Movie> = emptyList(),
    ): List<SimilarMovie> {
        val id = movie.id ?: return emptyList()
        cached(id)?.let { return it }
        disk.read<List<SimilarMovie>>(id, listType, CachePolicy.ttlMs(CacheKind.STABLE))?.let {
            cache.put(id, it)
            return it
        }
        val result = runSuspendCatching { fetch(movie, seasons) }.getOrNull() ?: return emptyList()
        if (result.isNotEmpty()) {
            cache.put(id, result)
            disk.write(id, result)
        }
        return result
    }

    suspend fun loadById(id: String): List<SimilarMovie> {
        cached(id)?.let { return it }
        val full = runSuspendCatching { Api.detailFull(id) }.getOrNull() ?: return emptyList()
        val movie = full.movie ?: return emptyList()
        return load(movie.copy(id = movie.id ?: id), full.seasons)
    }

    private suspend fun fetch(
        movie: Movie,
        seasons: List<Movie>,
    ): List<SimilarMovie> {
        val excluded =
            buildSet {
                movie.id?.takeIf { it.isNotBlank() }?.let(::add)
                seasons.forEach { s -> s.id?.takeIf { it.isNotBlank() }?.let(::add) }
            }

        val community = fetchFromTenrai(movie, excluded)
        if (community.size >= MIN_COMMUNITY_RESULTS) {
            return community.take(MAX_RESULTS)
        }

        val combinedExcluded =
            buildSet {
                addAll(excluded)
                community.forEach { sm -> sm.movie.id?.let(::add) }
            }
        val fallback = fetchByGenre(movie, combinedExcluded, MAX_RESULTS - community.size)
        return (community + fallback).take(MAX_RESULTS)
    }

    private suspend fun fetchFromTenrai(
        movie: Movie,
        excluded: Set<String>,
    ): List<SimilarMovie> =
        coroutineScope {
            val malId =
                Mal.malIdFor(movie.id)
                    ?: runSuspendCatching { MalIdLookup.find(movie.id) }.getOrNull()
                    ?: return@coroutineScope emptyList()

            val recs =
                runSuspendCatching { TenraiApi.recommendations(malId) }
                    .getOrNull()
                    .orEmpty()
                    .take(MAX_TENRAI_CANDIDATES)
            if (recs.isEmpty()) return@coroutineScope emptyList()

            val topVotes = recs.first().votes
            val gate = Semaphore(MATCH_CONCURRENCY)
            val matched =
                recs
                    .map { rec ->
                        async {
                            gate.withPermit {
                                val res =
                                    runSuspendCatching { TitleMatcher.find(listOf(rec.title)) }.getOrNull()
                                val found = res?.best ?: res?.guess
                                rec to found
                            }
                        }
                    }.awaitAll()

            val seen = HashSet<String>(excluded)
            val results = ArrayList<SimilarMovie>(MAX_RESULTS)
            for ((rec, found) in matched) {
                if (results.size >= MAX_RESULTS) break
                val mid = found?.id?.takeIf { it.isNotBlank() } ?: continue
                if (found.title.isNullOrBlank() || !seen.add(mid)) continue
                results.add(SimilarMovie(found, communityMatchPercent(rec.votes, topVotes)))
            }
            results
        }

    private suspend fun fetchByGenre(
        movie: Movie,
        excluded: Set<String>,
        limit: Int,
    ): List<SimilarMovie> =
        coroutineScope {
            if (limit <= 0) return@coroutineScope emptyList()
            val ownGenres = movie.genre.splitGenres()
            if (ownGenres.isEmpty()) return@coroutineScope emptyList()

            val catalog = Api.exploreGenres()
            val wanted =
                ownGenres
                    .mapNotNull { name ->
                        catalog.firstOrNull { it.displayName.trim().equals(name, ignoreCase = true) }
                    }.filter { !it.id.isNullOrBlank() }
                    .distinctBy { it.id }
                    .take(MAX_GENRES)
            if (wanted.isEmpty()) return@coroutineScope emptyList()

            val lists =
                wanted
                    .map { g ->
                        async {
                            runSuspendCatching { Api.exploreMovies("genre", g.id.orEmpty(), sort = "views") }
                                .getOrNull()
                                .orEmpty()
                        }
                    }.awaitAll()

            val ownLower = ownGenres.map { it.lowercase() }.toSet()
            val byId = LinkedHashMap<String, Movie>()
            val hits = HashMap<String, Int>()
            for (list in lists) {
                for (m in list) {
                    val mid = m.id?.takeIf { it.isNotBlank() } ?: continue
                    if (mid in excluded || m.title.isNullOrBlank()) continue
                    byId.putIfAbsent(mid, m)
                    hits[mid] = (hits[mid] ?: 0) + 1
                }
            }
            if (byId.isEmpty()) return@coroutineScope emptyList()

            fun overlap(m: Movie) = m.genre.splitGenres().count { it.lowercase() in ownLower }

            byId.values
                .sortedWith(
                    compareByDescending<Movie> { overlap(it) }
                        .thenByDescending { hits[it.id] ?: 0 }
                        .thenByDescending { it.favorites?.toDoubleOrNull() ?: 0.0 },
                ).take(limit)
                .map { SimilarMovie(it, (overlap(it) * 100 / ownGenres.size).coerceIn(0, 100)) }
        }

    internal fun communityMatchPercent(
        votes: Int,
        topVotes: Int,
    ): Int {
        val safeVotes = votes.coerceAtLeast(0)
        val safeTop = topVotes.coerceAtLeast(safeVotes)
        if (safeTop <= 1) return 85
        if (safeVotes >= 3 && safeVotes == safeTop) return 100
        if (safeVotes >= 10 && safeVotes * 2 >= safeTop) return 100
        val ratio = ln(safeVotes + 1.0) / ln(safeTop + 1.0)
        return (70 + (ratio * 29.0).roundToInt()).coerceIn(70, 99)
    }

    private fun String?.splitGenres(): List<String> =
        orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

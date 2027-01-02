package com.uwu.animex.data.api

import android.content.Context
import android.os.SystemClock
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.UrlSecurity
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionPrefs
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraSummary
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.CuplixListData
import com.uwu.animex.data.model.CuplixNext
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.EpisodeListData
import com.uwu.animex.data.model.ExploreData
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.data.model.HomeData
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.MovieContributor
import com.uwu.animex.data.model.MovieContributorListData
import com.uwu.animex.data.model.MovieDetailData
import com.uwu.animex.data.model.MovieListData
import com.uwu.animex.data.model.Server
import com.uwu.animex.data.model.Slider
import com.uwu.animex.data.model.StreamData
import com.uwu.animex.data.model.Trailer
import com.uwu.animex.data.model.TrailerListData
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.data.news.AnimeNewsHomeFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.reflect.Type
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong

object Api {
    const val API_LIMIT = 30

    private val CUPLIX_CURSOR_KEYS =
        listOf(
            "cursor_new_time",
            "cursor_new_id",
            "cursor_likes_count",
            "cursor_likes_id",
            "cursor_old_time",
            "cursor_old_id",
            "cursor_views_count",
            "cursor_views_id",
            "cursor_episode_time_start",
            "cursor_episode_id",
            "cursor_episode_index",
        )

    private const val MAX_EPISODE_PAGES = 100
    private const val MAX_NEIGHBOR_PAGES = 6

    private val homeCuplixPath: String by lazy { NativeCore.path(NativeCore.HOME_CUPLIX) }
    private val cuplixScrollPath: String by lazy { NativeCore.path(NativeCore.FYP_SCROLL) }
    internal val cuplixServerPath: String by lazy { NativeCore.path(NativeCore.FYP_SERVER) }
    private val gson: Gson get() = ApiTransport.gson

    val activeDomain: String get() = ApiTransport.activeDomain
    val remoteConfig: RemoteConfig get() = ApiTransport.remoteConfig
    val domainChannel: StateFlow<ApiDomainChannel> get() = ApiTransport.domainChannel

    fun setDomainChannel(channel: ApiDomainChannel) = ApiTransport.setDomainChannel(channel)

    fun domainHostFor(channel: ApiDomainChannel): String? = ApiTransport.domainHostFor(channel)

    private class NextHit(
        val episode: Episode?,
    )

    private val nextCache =
        TtlCache<String, NextHit>(maxEntries = 64, ttlMs = { CachePolicy.ttlMs(CacheKind.EPISODES) })
    private val lastPageCache =
        TtlCache<String, Int>(maxEntries = 64, ttlMs = { CachePolicy.ttlMs(CacheKind.EPISODES) })

    class OldestEpisodes(
        val episodes: List<Episode>,
        val nextPage: Int,
        val hasMore: Boolean,
        val latest: Int,
    )

    fun cachedOldestEpisodes(id: String): OldestEpisodes? = ApiTransport.cachedOldestEpisodes(id)

    fun cacheOldestEpisodes(
        id: String,
        state: OldestEpisodes,
    ) = ApiTransport.cacheOldestEpisodes(id, state)

    private const val HOME_CUPLIX_SORT = "scroll_likes"
    private const val HOME_CUPLIX_TIMEOUT_MS = 4_000L
    private val cuplixTokenSeq = AtomicLong(0L)
    private val newsTokenSeq = AtomicLong(0L)

    private class HomeCuplixPage(
        val clips: List<Cuplix>,
        val next: CuplixNext,
    )

    private class HomeFetchBundle(
        val list: Result<JsonObject?>,
        val cuplix: HomeCuplixPage?,
        val manra: List<ManraSummary>,
        val news: List<AnimeNewsArticle>?,
    )

    @Volatile
    private var homeMem: HomeData? = null

    @Volatile
    private var homeMemAt = 0L

    fun init(context: Context) = ApiTransport.init(context)

    fun clearCache() {
        ApiTransport.clearTransportCache()
        nextCache.clear()
        lastPageCache.clear()
        homeMem = null
        homeMemAt = 0L
        CuplixFeed.clear()
        CuplixHomeFeed.clear()
        CuplixAllFeed.clear()
        AnimeNewsHomeFeed.clear()
        ManraApi.clearCache()
    }

    fun fetchedThisSession(pathPart: String): Boolean = ApiTransport.fetchedThisSession(pathPart)

    private fun <T> peek(
        path: String,
        type: Type,
        params: Map<String, String> = emptyMap(),
    ): T? = ApiTransport.peek(path, type, params)

    fun peekDetail(id: String): DetailResult? {
        val data =
            peek<MovieDetailData>(NativeCore.path(NativeCore.DETAIL, id), MovieDetailData::class.java) ?: return null
        val movie = data.movie ?: return null
        return DetailResult(
            movie = movie,
            seasons = data.season.orEmpty(),
            episode = data.episode,
            isFav = data.isFavorited,
        )
    }

    fun peekEpisodes(id: String): List<Episode>? =
        peek<EpisodeListData>(NativeCore.path(NativeCore.EPISODE_LIST, id), EpisodeListData::class.java)?.episode

    fun peekTrailers(movieId: String): List<Trailer>? =
        peek<TrailerListData>(
            NativeCore.path(NativeCore.TRAILER_MOVIE),
            TrailerListData::class.java,
            mapOf("id_movie" to movieId),
        )?.trailer

    fun trimCache() = ApiTransport.trimCache()

    suspend fun ensureReady() = ApiTransport.ensureReady()

    suspend fun <T> withFallback(block: suspend (domain: String) -> T): T = ApiTransport.withFallback(block)

    private suspend fun <T> firstNonEmpty(attempts: List<suspend () -> List<T>>): List<T> =
        ApiTransport.firstNonEmpty(attempts)

    private suspend fun <T> firstNonEmpty(vararg attempts: suspend () -> List<T>): List<T> =
        ApiTransport.firstNonEmpty(*attempts)

    private suspend fun <T> get(
        path: String,
        type: Type,
        params: Map<String, String> = emptyMap(),
        force: Boolean = false,
    ): T? = ApiTransport.get(path, type, params, force)

    private suspend fun getData(
        path: String,
        params: Map<String, String> = emptyMap(),
        force: Boolean = false,
    ): JsonObject? = ApiTransport.getData(path, params, force)

    private suspend fun invalidateCachedResponse(
        path: String,
        params: Map<String, String>,
    ) = ApiTransport.invalidateCachedResponse(path, params)

    private fun JsonObject.movies(key: String): List<Movie> =
        runCatching { gson.fromJson(get(key), Array<Movie>::class.java)?.toList() }.getOrNull().orEmpty()

    fun absUrl(path: String?): String? = ApiTransport.absUrl(path)

    suspend fun home(force: Boolean = false): HomeData {
        val cached = homeMem
        if (cached != null && !force && SystemClock.elapsedRealtime() - homeMemAt < CachePolicy.ttlMs(CacheKind.HOME)) {
            return cached
        }
        val fetched =
            coroutineScope {
                val cuplixJob = async { fetchHomeCuplix(force) }
                val manraJob = async { fetchHomeManra(force) }
                val newsJob = async { fetchHomeNews(force) }
                val list =
                    runSuspendCatching {
                        getData(
                            NativeCore.path(NativeCore.HOME_LIST),
                            mapOf(
                                "limit" to "$API_LIMIT",
                                "day" to todayScheduleDay(),
                            ),
                            force,
                        )
                    }
                if (list.getOrNull() != null) {
                    HomeFetchBundle(list, cuplixJob.await(), manraJob.await(), newsJob.await())
                } else {
                    cuplixJob.cancel()
                    manraJob.cancel()
                    newsJob.cancel()
                    HomeFetchBundle(list, null, emptyList(), null)
                }
            }
        val listResult = fetched.list
        val cuplixPage = fetched.cuplix
        val manraItems = fetched.manra
        val newsItems = fetched.news
        val d =
            listResult.getOrElse { e ->
                if (cached != null) return cached
                throw e
            } ?: return cached ?: HomeData()
        val h =
            withContext(Dispatchers.Default) {
                val sliders =
                    runCatching { gson.fromJson(d.get("slider"), Array<Slider>::class.java)?.toList() }
                        .getOrNull()
                        .orEmpty()
                        .filter { !it.image.isNullOrBlank() }
                        .take(10)
                HomeData(
                    slider = sliders,
                    update = d.movies("update"),
                    hot = d.movies("hot"),
                    new = d.movies("new"),
                    today = d.movies("today"),
                    random = d.movies("random"),
                    waiting = d.movies("waiting"),
                    popular = d.movies("popular"),
                    cuplix = cuplixPage?.clips ?: cached?.cuplix.orEmpty(),
                    cuplixNext = if (cuplixPage != null) cuplixPage.next else cached?.cuplixNext,
                    cuplixToken =
                        if (cuplixPage != null) {
                            cuplixTokenSeq.incrementAndGet()
                        } else {
                            cached?.cuplixToken ?: 0L
                        },
                    manra =
                        manraItems
                            .ifEmpty {
                                ManraApi.parseHomeManraList(
                                    d.get("manra")?.takeIf { it.isJsonArray }?.asJsonArray,
                                )
                            }.ifEmpty {
                                cached?.manra.orEmpty()
                            },
                    news = newsItems ?: cached?.news.orEmpty(),
                    newsToken =
                        if (newsItems != null) {
                            newsTokenSeq.incrementAndGet()
                        } else {
                            cached?.newsToken ?: 0L
                        },
                )
            }
        homeMem = h
        homeMemAt = SystemClock.elapsedRealtime()
        return h
    }

    private suspend fun fetchHomeCuplix(force: Boolean): HomeCuplixPage? {
        if (!HomeSectionPrefs.isVisible(HomeSection.Cuplix)) return null
        return withTimeoutOrNull(HOME_CUPLIX_TIMEOUT_MS) {
            val scroll = runSuspendCatching { cuplixScroll(sort = HOME_CUPLIX_SORT, force = force) }.getOrNull()
            if (scroll != null && scroll.clips.isNotEmpty()) {
                return@withTimeoutOrNull HomeCuplixPage(scroll.clips, CuplixNext(scroll.cursor, scroll.idFyp))
            }
            val legacy = runSuspendCatching { homeCuplix(force = force) }.getOrNull().orEmpty()
            if (legacy.isNotEmpty()) HomeCuplixPage(legacy, CuplixNext(legacy = true)) else null
        }
    }

    private suspend fun fetchHomeManra(force: Boolean): List<ManraSummary> {
        if (!AnimeinAccountPrefs.enabled.value || !HomeSectionPrefs.isVisible(HomeSection.Manra)) return emptyList()
        return withTimeoutOrNull(HOME_CUPLIX_TIMEOUT_MS) {
            runSuspendCatching { ManraApi.list(page = 1, force = force) }.getOrNull()
        }.orEmpty()
    }

    private suspend fun fetchHomeNews(force: Boolean): List<AnimeNewsArticle>? {
        if (!HomeSectionPrefs.isVisible(HomeSection.News)) return null
        return withTimeoutOrNull(HOME_CUPLIX_TIMEOUT_MS) {
            runSuspendCatching { AnimeNewsApi.load(force = force) }.getOrNull()?.takeIf { it.isNotEmpty() }
        } ?: AnimeNewsApi.peek()?.takeIf { it.isNotEmpty() }
    }

    suspend fun homeMovies(
        section: String,
        page: Int = 0,
        force: Boolean = false,
    ): List<Movie> {
        val path = NativeCore.path(NativeCore.HOME_SECTION, section)
        val params = homeListParams(page)
        return firstNonEmpty(
            { get<MovieListData>(path, MovieListData::class.java, params, force)?.movie.orEmpty() },
            { getData(path, params, force)?.movieArray().orEmpty() },
        )
    }

    suspend fun newEpisodes(
        page: Int = 0,
        force: Boolean = false,
    ): List<Movie> {
        val path = NativeCore.path(NativeCore.HOME_NEW_EPISODE)
        val params = homeListParams(page)
        return firstNonEmpty(
            { get<MovieListData>(path, MovieListData::class.java, params, force)?.movie.orEmpty() },
            { getData(path, params, force)?.movieArray().orEmpty() },
        )
    }

    suspend fun homeCuplix(
        force: Boolean = false,
        page: Int = 1,
    ): List<Cuplix> {
        val params =
            buildMap {
                put("limit", "$API_LIMIT")
                if (page > 1) put("page", page.toString())
            }
        val data =
            get<CuplixListData>(
                homeCuplixPath,
                CuplixListData::class.java,
                params,
                force,
            )
        return data?.fyp.orEmpty()
    }

    suspend fun movieCuplix(
        movieId: String,
        page: Int = 1,
        type: String = "NEW",
        force: Boolean = false,
    ): List<Cuplix> {
        val cleanId = movieId.trim()
        if (cleanId.isEmpty()) return emptyList()
        val data =
            get<CuplixListData>(
                NativeCore.path(NativeCore.MOVIE_FYP_LIST),
                CuplixListData::class.java,
                mapOf(
                    "id_movie" to cleanId,
                    "page" to page.coerceAtLeast(1).toString(),
                    "type" to type,
                ),
                force,
            )
        return data?.fyp.orEmpty()
    }

    suspend fun movieContributors(
        movieId: String,
        page: Int = 1,
        force: Boolean = false,
    ): List<MovieContributor> {
        val cleanId = movieId.trim()
        if (cleanId.isEmpty()) return emptyList()
        val data =
            get<MovieContributorListData>(
                NativeCore.path(NativeCore.MOVIE_CONTRIBUTOR_LIST),
                MovieContributorListData::class.java,
                mapOf(
                    "id_movie" to cleanId,
                    "page" to page.coerceAtLeast(1).toString(),
                ),
                force,
            )
        return data?.contributor.orEmpty()
    }

    data class CuplixPage(
        val clips: List<Cuplix>,
        val cursor: Map<String, String>,
        val idFyp: String = "",
    )

    suspend fun cuplixScroll(
        sort: String,
        cursor: Map<String, String> = emptyMap(),
        keyIdFyp: String = "",
        idUserFyp: String = "",
        movieIds: String = "",
        force: Boolean = true,
        limit: Int = API_LIMIT,
    ): CuplixPage {
        val params =
            buildMap {
                put("limit", limit.coerceAtLeast(1).toString())
                put("sort", sort)
                put("key_id_fyp", keyIdFyp)
                put("id_user_fyp", idUserFyp)
                put("movie_ids", movieIds)
                CUPLIX_CURSOR_KEYS.forEach { key -> put(key, cursor[key].orEmpty()) }
            }
        val json = ApiTransport.fetchCached(cuplixScrollPath, params, force)
        return withContext(Dispatchers.Default) {
            val root =
                try {
                    JsonParser.parseString(json).asJsonObject
                } catch (e: JsonParseException) {
                    invalidateCachedResponse(cuplixScrollPath, params)
                    throw ApiException.Parse(e)
                } catch (e: IllegalStateException) {
                    invalidateCachedResponse(cuplixScrollPath, params)
                    throw ApiException.Parse(e)
                }
            val err = root.get("error")
            val isError =
                err != null &&
                    err.isJsonPrimitive &&
                    (
                        (err.asJsonPrimitive.isBoolean && err.asBoolean) ||
                            err.asJsonPrimitive.isString &&
                            err.asString.equals("true", ignoreCase = true)
                    )
            if (isError) {
                invalidateCachedResponse(cuplixScrollPath, params)
                throw ApiException.Remote(root.get("message")?.takeIf { it.isJsonPrimitive }?.asString ?: "API error")
            }
            val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            val array = data?.get("fyp")?.takeIf { it.isJsonArray }?.asJsonArray
            val clips =
                if (array == null) {
                    emptyList()
                } else {
                    val parsed =
                        try {
                            gson.fromJson(array, Array<Cuplix>::class.java)?.toList().orEmpty()
                        } catch (e: JsonParseException) {
                            invalidateCachedResponse(cuplixScrollPath, params)
                            throw ApiException.Parse(e)
                        }
                    parsed
                }
            val nextCursor =
                buildMap {
                    data?.get("cursor")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (k, v) ->
                        put(
                            k,
                            v
                                .takeIf { it.isJsonPrimitive }
                                ?.asString
                                ?.trim()
                                .orEmpty(),
                        )
                    }
                }
            val idFyp = data
                ?.get("id_fyp")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                .orEmpty()
            CuplixPage(clips, nextCursor, idFyp)
        }
    }

    suspend fun cuplixServers(clipId: String): List<Server> =
        get<StreamData>(
            cuplixServerPath,
            StreamData::class.java,
            mapOf("id_fyp" to clipId),
            force = true,
        )?.server
            .orEmpty()
            .filter { !it.link.isNullOrBlank() }
            .mapNotNull { server ->
                UrlSecurity.secureOrNull(server.link)?.let { secureLink -> server.copy(link = secureLink) }
            }

    private fun homeListParams(page: Int): Map<String, String> =
        buildMap {
            put("limit", "$API_LIMIT")
            if (page > 0) put("page", "$page")
        }

    private val SCHEDULE_DAYS: List<String> by lazy { NativeCore.scheduleDays().toList() }

    private fun todayScheduleDay(): String {
        val index =
            when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                Calendar.SUNDAY -> 6
                else -> 0
            }
        return SCHEDULE_DAYS.getOrElse(index) {
            listOf("SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "SABTU", "MINGGU")[index]
        }
    }

    private fun JsonObject.movieArray(): List<Movie> {
        val arr =
            listOf("movie", "movies", "list", "items", "results")
                .firstNotNullOfOrNull { key -> get(key)?.takeIf { it.isJsonArray }?.asJsonArray }
                ?: return emptyList()
        return runCatching { gson.fromJson(arr, Array<Movie>::class.java)?.toList() }.getOrNull().orEmpty()
    }

    private suspend fun scheduleForDay(
        day: String,
        force: Boolean = false,
    ): List<Movie> {
        val path = NativeCore.path(NativeCore.SCHEDULE)
        val params = mapOf("day" to day, "page" to "1", "limit" to "$API_LIMIT")
        val json = ApiTransport.fetchCached(path, params, force)
        val parsed: List<Movie>? =
            withContext(Dispatchers.Default) {
                runCatching {
                    val root = JsonParser.parseString(json).asJsonObject
                    val err = root.get("error")
                    val isErr =
                        err != null &&
                            err.isJsonPrimitive &&
                            (
                                (err.asJsonPrimitive.isBoolean && err.asBoolean) ||
                                    (err.asJsonPrimitive.isString && err.asString.equals("true", ignoreCase = true))
                            )
                    if (isErr) {
                        return@runCatching null
                    }
                    val data =
                        root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                            ?: return@runCatching emptyList<Movie>()
                    data.movieArray().map { it.copy(day = day) }
                }.getOrNull()
            }
        if (parsed == null) invalidateCachedResponse(path, params)
        return parsed.orEmpty()
    }

    suspend fun schedule(force: Boolean = false): List<Movie> =
        coroutineScope {
            val results =
                SCHEDULE_DAYS
                    .map { day ->
                        async {
                            val fresh = runSuspendCatching { scheduleForDay(day, force) }
                            if (force && fresh.isFailure) {
                                runSuspendCatching { scheduleForDay(day, false) }
                            } else {
                                fresh
                            }
                        }
                    }.awaitAll()
            val list = results.mapNotNull { it.getOrNull() }.flatten().distinctBy { it.id to it.day }
            if (list.isEmpty()) {
                results.firstNotNullOfOrNull { it.exceptionOrNull() }?.let { throw it }
                throw ApiException.Remote("Jadwal kosong di semua hari (cek endpoint 3/2/schedule/data)")
            }
            list
        }

    suspend fun search(
        q: String,
        page: Int = 0,
        force: Boolean = false,
    ): List<Movie> {
        val query = q.trim()
        if (query.isBlank()) return emptyList()
        val p = page.coerceAtLeast(0)

        val attempts =
            buildList<suspend () -> List<Movie>> {
                for (entry in NativeCore.searchPlan()) {
                    val (searchPath, key, sortFlag) = entry.split('|')
                    add {
                        val params = linkedMapOf(key to query, "page" to "$p")
                        if (sortFlag == "1") params["sort"] = "views"
                        getData(searchPath, params, force)?.movieArray().orEmpty()
                    }
                }
            }
        return firstNonEmpty(attempts).distinctBy { it.id }
    }

    suspend fun suggest(
        q: String,
        limit: Int = 6,
    ): List<Movie> {
        val query = q.trim()
        if (query.length < 2) return emptyList()
        return runSuspendCatching {
            getData(
                NativeCore.path(NativeCore.EXPLORE_MOVIE),
                mapOf("keyword" to query, "page" to "0", "sort" to "views"),
            )?.movieArray().orEmpty()
        }.getOrNull()
            .orEmpty()
            .filter { !it.id.isNullOrBlank() && !it.title.isNullOrBlank() }
            .distinctBy {
                it.title
                    .orEmpty()
                    .trim()
                    .lowercase()
            }.take(limit)
    }

    suspend fun detail(id: String): Movie? = detailFull(id).movie

    data class DetailResult(
        val movie: Movie?,
        val seasons: List<Movie> = emptyList(),
        val episode: Episode? = null,
        val isFav: Boolean = false,
    )

    suspend fun invalidateDetail(id: String) {
        invalidateCachedResponse(NativeCore.path(NativeCore.DETAIL, id), emptyMap())
    }

    suspend fun detailFull(
        id: String,
        force: Boolean = false,
    ): DetailResult {
        val data =
            get<MovieDetailData>(NativeCore.path(NativeCore.DETAIL, id), MovieDetailData::class.java, force = force)
        return DetailResult(
            movie = data?.movie,
            seasons = data?.season.orEmpty(),
            episode = data?.episode,
            isFav = data?.isFavorited == true,
        )
    }

    suspend fun episodes(
        id: String,
        page: Int? = null,
        force: Boolean = false,
    ): List<Episode> {
        val params = if (page != null && page > 0) mapOf("page" to "$page") else emptyMap()
        return get<EpisodeListData>(
            NativeCore.path(NativeCore.EPISODE_LIST, id),
            EpisodeListData::class.java,
            params,
            force,
        )?.episode.orEmpty()
    }

    suspend fun trailers(
        movieId: String,
        force: Boolean = false,
    ): List<Trailer> {
        val params = mapOf("id_movie" to movieId)
        return firstNonEmpty(
            {
                get<TrailerListData>(
                    NativeCore.path(NativeCore.TRAILER_MOVIE),
                    TrailerListData::class.java,
                    params,
                    force,
                )?.trailer
                    .orEmpty()
            },
            {
                getData(NativeCore.path(NativeCore.TRAILER_MOVIE), params, force)?.trailerArray().orEmpty()
            },
            {
                get<TrailerListData>(
                    NativeCore.path(NativeCore.TRAILER_GLOBAL),
                    TrailerListData::class.java,
                    params,
                    force,
                )?.trailer
                    .orEmpty()
            },
            {
                getData(NativeCore.path(NativeCore.TRAILER_GLOBAL), params, force)?.trailerArray().orEmpty()
            },
        )
    }

    private fun JsonObject.trailerArray(): List<Trailer> {
        val arr =
            listOf("trailer", "trailers", "list", "items", "results", "data")
                .firstNotNullOfOrNull { key -> get(key)?.takeIf { it.isJsonArray }?.asJsonArray }
                ?: return emptyList()
        return runCatching { gson.fromJson(arr, Array<Trailer>::class.java)?.toList() }.getOrNull().orEmpty()
    }

    suspend fun hasServers(episodeId: String?): Boolean =
        episodeId != null && runSuspendCatching { servers(episodeId) }.getOrNull()?.isNotEmpty() == true

    sealed class NextEpisodeLookup {
        data class Exists(
            val episode: Episode,
        ) : NextEpisodeLookup()

        data object NoNext : NextEpisodeLookup()

        data object Unknown : NextEpisodeLookup()
    }

    private fun Episode.number(): Double? = index.toEpisodeIndex()?.toDoubleOrNull()

    private fun Episode.matches(target: String): Boolean {
        val own = index?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        if (own == target) return true
        val ownNum = own.toDoubleOrNull() ?: return false
        return ownNum == target.toDoubleOrNull()
    }

    private suspend fun neighborEpisode(
        movieId: String,
        current: Double,
        forward: Boolean,
        newest: List<Episode>,
    ): Episode? {
        val newestMax = newest.mapNotNull { it.number() }.maxOrNull() ?: return null
        val start = ((newestMax - current) / API_LIMIT).toInt().coerceAtLeast(0)
        val pool = LinkedHashMap<String, Episode>()

        suspend fun load(page: Int): Boolean {
            val batch = if (page == 0) newest else episodesPage(movieId, page)
            if (batch.isEmpty()) return false
            for (ep in batch) {
                val key = ep.id ?: continue
                pool.putIfAbsent(key, ep)
            }
            return true
        }

        var low = start
        var high = start
        if (!load(start)) return null
        var attempts = 0
        while (attempts < MAX_NEIGHBOR_PAGES) {
            attempts++
            val numbers = pool.values.mapNotNull { it.number() }
            val needOlder =
                if (forward) numbers.none { it <= current } else numbers.none { it < current }
            val needNewer =
                if (forward) numbers.none { it > current } else numbers.none { it >= current }
            when {
                needOlder -> if (load(high + 1)) high++ else break
                needNewer -> if (low > 0 && load(low - 1)) low-- else break
                else -> break
            }
        }
        val numbered = pool.values.mapNotNull { ep -> ep.number()?.let { ep to it } }
        return if (forward) {
            numbered.filter { it.second > current }.minByOrNull { it.second }?.first
        } else {
            numbered.filter { it.second < current }.maxByOrNull { it.second }?.first
        }
    }

    suspend fun lookupNextEpisode(
        movieId: String,
        index: String?,
        requireServers: Boolean = false,
    ): NextEpisodeLookup {
        val current = index.toEpisodeIndex()?.toDoubleOrNull() ?: return NextEpisodeLookup.Unknown
        val key = "$movieId:$current:${if (requireServers) "s" else "c"}"
        nextCache.get(key)?.let { hit ->
            if (hit.episode != null) return NextEpisodeLookup.Exists(hit.episode)
        }

        var newest =
            runSuspendCatching { episodes(movieId) }.getOrElse {
                return NextEpisodeLookup.Unknown
            }
        var newestNum = newest.mapNotNull { it.number() }.maxOrNull() ?: return NextEpisodeLookup.Unknown
        if (current >= newestNum) {
            val fresh = runSuspendCatching { episodes(movieId, force = true) }.getOrNull().orEmpty()
            val freshNum = fresh.mapNotNull { it.number() }.maxOrNull()
            if (freshNum != null) {
                newest = fresh
                newestNum = freshNum
            }
        }
        if (current >= newestNum) return NextEpisodeLookup.NoNext

        val found =
            runSuspendCatching { neighborEpisode(movieId, current, forward = true, newest = newest) }.getOrNull()
                ?: return NextEpisodeLookup.Unknown
        if (requireServers && !hasServers(found.id)) {
            return NextEpisodeLookup.Unknown
        }

        nextCache.put(key, NextHit(found))
        return NextEpisodeLookup.Exists(found)
    }

    suspend fun nextEpisode(
        movieId: String,
        index: String?,
    ): Episode? =
        when (val r = lookupNextEpisode(movieId, index, requireServers = true)) {
            is NextEpisodeLookup.Exists -> r.episode
            else -> null
        }

    suspend fun previousEpisode(
        movieId: String,
        index: String?,
    ): Episode? {
        val current = index.toEpisodeIndex()?.toDoubleOrNull() ?: return null
        val newest = runSuspendCatching { episodes(movieId) }.getOrNull() ?: return null
        return runSuspendCatching { neighborEpisode(movieId, current, forward = false, newest = newest) }.getOrNull()
    }

    suspend fun findEpisode(
        movieId: String,
        index: String,
    ): Episode? {
        val target = index.trim()
        if (target.isBlank()) return null

        fun inList(list: List<Episode>) = list.firstOrNull { it.matches(target) }

        val newest = episodes(movieId)
        inList(newest)?.let { return it }

        val targetNum = target.toDoubleOrNull()
        val newestNum = newest.mapNotNull { it.number() }.maxOrNull()
        if (targetNum != null && newestNum != null && newestNum > 0) {
            val approxPage = ((newestNum - targetNum) / API_LIMIT).toInt().coerceAtLeast(1)
            val triedPages = HashSet<Int>()
            var hitPositiveEnd = false
            for (delta in listOf(0, -1, 1, -2, 2, -3, 3)) {
                if (delta > 0 && hitPositiveEnd) continue
                val page = (approxPage + delta).coerceAtLeast(1)
                if (!triedPages.add(page)) continue
                val batch = episodes(movieId, page = page)
                inList(batch)?.let { return it }
                if (batch.isEmpty() && delta > 0) hitPositiveEnd = true
            }
        }

        var lo = 1
        var hi = 80
        var lastNonEmpty = 1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val page = episodes(movieId, page = mid)
            if (page.isEmpty()) {
                hi = mid - 1
            } else {
                lastNonEmpty = mid
                inList(page)?.let { return it }
                lo = mid + 1
            }
        }
        for (p in 1..lastNonEmpty) {
            inList(episodes(movieId, page = p))?.let { return it }
        }
        return null
    }

    suspend fun allEpisodes(id: String): List<Episode> {
        val seen = LinkedHashMap<String, Episode>()
        var page = 0
        var stale = 0
        while (page <= MAX_EPISODE_PAGES && stale < 2) {
            val batch = episodesPage(id, page)
            if (batch.isEmpty()) break
            var added = 0
            for (ep in batch) {
                val key = ep.id ?: continue
                if (seen.putIfAbsent(key, ep) == null) added++
            }
            stale = if (added == 0) stale + 1 else 0
            page++
        }
        return seen.values.toList()
    }

    suspend fun episodesPage(
        id: String,
        page: Int,
    ): List<Episode> = if (page <= 0) episodes(id) else episodes(id, page = page)

    suspend fun lastEpisodePage(id: String): Int {
        lastPageCache.get(id)?.let { return it }
        if (episodes(id).isEmpty()) return 0
        var lo = 0
        var hi = 1
        while (hi <= 1024 && episodesPage(id, hi).isNotEmpty()) {
            lo = hi
            hi *= 2
        }
        while (hi - lo > 1) {
            val mid = (lo + hi) / 2
            if (episodesPage(id, mid).isEmpty()) hi = mid else lo = mid
        }
        lastPageCache.put(id, lo)
        return lo
    }

    suspend fun servers(
        episodeId: String,
        force: Boolean = false,
    ): List<Server> {
        return get<StreamData>(NativeCore.path(NativeCore.STREAM, episodeId), StreamData::class.java, force = force)
            ?.server
            .orEmpty()
            .filter { !it.link.isNullOrBlank() }
            .mapNotNull { server ->
                UrlSecurity.secureOrNull(server.link)?.let { secureLink -> server.copy(link = secureLink) }
            }
    }

    private fun JsonObject.exploreItems(vararg keys: String): List<ExploreItem> {
        for (key in keys) {
            val el = get(key) ?: continue
            val list =
                when {
                    el.isJsonArray ->
                        runCatching {
                            gson.fromJson(el, Array<ExploreItem>::class.java)?.toList()
                        }.getOrNull()
                    el.isJsonObject -> {
                        el.asJsonObject.entrySet().mapNotNull { (k, v) ->
                            runCatching {
                                val item = gson.fromJson(v, ExploreItem::class.java)
                                if (item.displayName.isBlank()) item.copy(name = k) else item
                            }.getOrNull()
                        }
                    }
                    else -> null
                }
            if (!list.isNullOrEmpty()) return list.filter { it.displayName.isNotBlank() }
        }
        return emptyList()
    }

    suspend fun explore(
        force: Boolean = false,
        preview: Boolean = true,
    ): ExploreData {
        val params = if (preview) mapOf("limit" to "3") else mapOf("limit" to "$API_LIMIT")
        val primary = runSuspendCatching { getData(NativeCore.path(NativeCore.EXPLORE_DATA), params, force) }
        val d = primary.getOrNull()
        if (d != null) {
            return ExploreData(
                type = d.exploreItems("tipe", "type", "types", "movie_type"),
                genre = d.exploreItems("genre", "genres", "kategori"),
                studio = d.exploreItems("studio", "studios"),
                year = d.exploreItems("year", "years", "tahun"),
                character = d.exploreItems("character", "characters", "manra_npc", "karakter"),
            )
        }

        primary.exceptionOrNull()?.let { if (it is ApiException.Offline) throw it }

        val genres =
            runSuspendCatching {
                getData(
                    NativeCore.path(NativeCore.EXPLORE_GENRE),
                    force = force,
                )?.exploreItems("genre", "genres", "list", "data")
            }
        val years =
            runSuspendCatching {
                getData(
                    NativeCore.path(NativeCore.EXPLORE_YEAR),
                    force = force,
                )?.exploreItems("year", "years", "list", "data")
            }
        if (genres.isFailure && years.isFailure) {
            throw primary.exceptionOrNull() ?: genres.exceptionOrNull() ?: ApiException.Parse()
        }
        return ExploreData(
            type = emptyList(),
            genre = genres.getOrNull().orEmpty(),
            studio = emptyList(),
            year = years.getOrNull().orEmpty(),
        )
    }

    suspend fun exploreGenres(force: Boolean = false): List<ExploreItem> =
        firstNonEmpty(
            {
                getData(
                    NativeCore.path(NativeCore.EXPLORE_GENRE),
                    force = force,
                )?.exploreItems("genre", "genres", "list", "data").orEmpty()
            },
            { explore(force = force, preview = false).genre },
        )

    suspend fun exploreYears(force: Boolean = false): List<ExploreItem> =
        firstNonEmpty(
            {
                getData(
                    NativeCore.path(NativeCore.EXPLORE_YEAR),
                    force = force,
                )?.exploreItems("year", "years", "list", "data").orEmpty()
            },
            { explore(force = force, preview = false).year },
        )

    suspend fun exploreStudios(force: Boolean = false): List<ExploreItem> =
        explore(force = force, preview = false).studio

    private fun JsonObject.exploreCharacterItems(): List<ExploreItem> {
        val arr =
            listOf("character", "characters", "manra_npc", "karakter")
                .firstNotNullOfOrNull { key -> get(key)?.takeIf { it.isJsonArray }?.asJsonArray }
                ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue

                fun str(key: String): String? =
                    obj
                        .get(key)
                        ?.takeIf { it.isJsonPrimitive && !it.isJsonNull }
                        ?.asString
                        ?.trim()
                val id = str("id").orEmpty()
                if (id.isBlank()) continue
                val displayName = str("name_full")?.takeIf { it.isNotEmpty() } ?: str("name").orEmpty()
                if (displayName.isBlank()) continue
                val rawImg = str("image")?.takeIf { it.isNotEmpty() }
                add(
                    ExploreItem(
                        id = id,
                        name = displayName,
                        image = rawImg?.let { absUrl(it) ?: it },
                        type = str("description")?.takeIf { it.isNotEmpty() },
                    ),
                )
            }
        }
    }

    suspend fun exploreCharacters(
        force: Boolean = false,
        page: Int = 0,
    ): List<ExploreItem> =
        firstNonEmpty(
            {
                val params = if (page > 0) mapOf("page" to "$page") else emptyMap()
                getData(
                    NativeCore.path(NativeCore.EXPLORE_MANRA_NPC),
                    params = params,
                    force = force,
                )?.exploreCharacterItems().orEmpty()
            },
            { explore(force = force, preview = false).character },
        )

    suspend fun exploreMovies(
        kind: String,
        idOrName: String,
        title: String = "",
        page: Int = 0,
        force: Boolean = false,
        sort: String = "views",
        season: String = "",
        genreIn: String = "",
    ): List<Movie> {
        val value = idOrName.trim()
        if (value.isBlank()) return emptyList()
        val p = page.coerceAtLeast(0)
        val (path, filterKey, yearFlag) = NativeCore.exploreTarget(kind)

        val params =
            linkedMapOf(
                filterKey to value,
                "page" to "$p",
                "sort" to sort.lowercase(),
                "genre_in" to genreIn.trim(),
                "limit" to "$API_LIMIT",
            )
        if (yearFlag == "1") {
            params["season"] = season.lowercase().trim()
        }

        return getData(path, params, force)?.movieArray().orEmpty()
    }
}

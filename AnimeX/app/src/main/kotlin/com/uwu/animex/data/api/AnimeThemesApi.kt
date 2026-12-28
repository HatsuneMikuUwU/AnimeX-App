package com.uwu.animex.data.api

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.network.okHttpClient
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.RetryInterceptor
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Movie
import com.uwu.animex.graphql.animethemes.FindAnimeThemesBySiteQuery
import com.uwu.animex.graphql.animethemes.SearchAnimeThemesQuery
import com.uwu.animex.graphql.animethemes.fragment.AnimeThemeFields
import com.uwu.animex.graphql.animethemes.type.ResourceSite
import com.uwu.animex.graphql.animethemes.type.ThemeType
import com.uwu.animex.graphql.animethemes.type.VideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Keep
@Immutable
data class AnimeThemeEntry(
    val id: String,
    val slug: String,
    val type: String,
    val sequence: Int = 1,
    val songTitle: String,
    val artists: String = "",
    val episodes: String = "",
    val tags: String = "",
    val videoUrl: String? = null,
    val audioUrl: String? = null,
    val resolution: Int = 0,
)

object AnimeThemesApi {
    private const val GRAPHQL_URL = "https://graphql.animethemes.moe/"
    private const val USER_AGENT = "AnimeX/Android"

    private val gson = Gson()
    private val listType = object : TypeToken<List<AnimeThemeEntry>>() {}.type
    private val ram =
        TtlCache<String, List<AnimeThemeEntry>>(
            maxEntries = 128,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )
    private val disk = JsonDiskCache(dirName = "animethemes_gql", maxFiles = 256, gson = gson)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<List<AnimeThemeEntry>>>()

    private val okHttp by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()
    }

    private val apollo by lazy {
        ApolloClient
            .Builder()
            .serverUrl(GRAPHQL_URL)
            .okHttpClient(okHttp)
            .addHttpHeader("User-Agent", USER_AGENT)
            .build()
    }

    fun init(context: Context) {
        disk.init(context)
    }

    fun peek(movieId: String?): List<AnimeThemeEntry>? {
        val key = movieId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        ram.get(key)?.let { return it }
        val ttl = CachePolicy.ttlMs(CacheKind.STABLE)
        val cached = disk.peek<List<AnimeThemeEntry>>(key, listType, ttl) ?: return null
        ram.put(key, cached)
        return cached
    }

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.STABLE))
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
    }

    suspend fun load(
        movie: Movie,
        force: Boolean = false,
    ): List<AnimeThemeEntry> {
        val key = movie.id?.trim()?.takeIf { it.isNotEmpty() } ?: movie.title?.trim().orEmpty()
        if (key.isEmpty()) return emptyList()

        val ttl = CachePolicy.ttlMs(CacheKind.STABLE)
        if (!force) {
            ram.get(key)?.let { return it }
            disk.read<List<AnimeThemeEntry>>(key, listType, ttl)?.let { cached ->
                ram.put(key, cached)
                return cached
            }
        }

        val fresh = CompletableDeferred<List<AnimeThemeEntry>>()
        val existing = inFlight.putIfAbsent(key, fresh)
        if (existing != null) return existing.await()

        return try {
            val resolved = fetchThemes(movie)
            if (resolved.isNotEmpty()) {
                ram.put(key, resolved)
                disk.write(key, resolved)
            }
            fresh.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            val _ = inFlight.remove(key, fresh)
        }
    }

    private suspend fun fetchThemes(movie: Movie): List<AnimeThemeEntry> {
        val movieId = movie.id?.trim()?.takeIf { it.isNotEmpty() }
        val cachedIds = movieId?.let { MalIdLookup.cachedIds(it) }
        val malId =
            movieId?.let { id ->
                Mal.malIdFor(id)
                    ?: cachedIds?.malId
                    ?: MalIdLookup.find(id)
            }

        if (malId != null && malId > 0) {
            val byMal = fetchByExternalSite(ResourceSite.MAL, malId)
            if (byMal.isNotEmpty()) return byMal
        }

        val aniId = cachedIds?.aniId ?: movieId?.let { MalIdLookup.cachedIds(it)?.aniId }
        if (aniId != null && aniId > 0) {
            val byAni = fetchByExternalSite(ResourceSite.ANILIST, aniId)
            if (byAni.isNotEmpty()) return byAni
        }

        val queryTitle =
            TitleMatcher
                .titlesOf(movie)
                .firstOrNull { it.length >= 2 }
                ?: movie.title?.trim()?.takeIf { it.length >= 2 }
                ?: return emptyList()

        return fetchByTitle(queryTitle)
    }

    private suspend fun fetchByExternalSite(
        site: ResourceSite,
        externalId: Int,
    ): List<AnimeThemeEntry> =
        withContext(Dispatchers.IO) {
            val response =
                runSuspendCatching {
                    apollo
                        .query(
                            FindAnimeThemesBySiteQuery(
                                site = site,
                                ids = Optional.present(listOf(externalId)),
                            ),
                        ).execute()
                }.getOrNull() ?: return@withContext emptyList()
            val node =
                response.data
                    ?.findAnimeByExternalSite
                    ?.firstOrNull()
                    ?.animeThemeFields
                    ?: return@withContext emptyList()
            mapThemes(node)
        }

    private suspend fun fetchByTitle(title: String): List<AnimeThemeEntry> =
        withContext(Dispatchers.IO) {
            val response =
                runSuspendCatching {
                    apollo.query(SearchAnimeThemesQuery(q = title)).execute()
                }.getOrNull() ?: return@withContext emptyList()
            val candidates =
                response.data
                    ?.animePagination
                    ?.data
                    .orEmpty()
                    .mapNotNull { it?.animeThemeFields }
            if (candidates.isEmpty()) return@withContext emptyList()

            val normTarget = normalize(title)
            val best =
                candidates.firstOrNull { node ->
                    val titles = listOfNotNull(node.title?.romaji, node.title?.english)
                    titles.any { normalize(it) == normTarget }
                } ?: candidates.firstOrNull { node ->
                    val titles = listOfNotNull(node.title?.romaji, node.title?.english)
                    titles.any {
                        val n = normalize(it)
                        n.isNotEmpty() && (n.contains(normTarget) || normTarget.contains(n))
                    }
                } ?: candidates.first()
            mapThemes(best)
        }

    private fun mapThemes(anime: AnimeThemeFields): List<AnimeThemeEntry> {
        val themes = anime.animethemes.orEmpty().filterNotNull()
        if (themes.isEmpty()) return emptyList()

        val mapped =
            themes.mapNotNull { theme ->
                val type =
                    when (theme.type) {
                        ThemeType.OP -> "OP"
                        ThemeType.ED -> "ED"
                        else -> return@mapNotNull null
                    }
                val seq = (theme.sequence ?: 1).coerceAtLeast(1)
                val slug = theme.slug?.trim()?.takeIf { it.isNotEmpty() } ?: "$type$seq"
                val entries = theme.animethemeentries.orEmpty().filterNotNull()
                val bestEntry = selectBestEntry(entries)
                val bestVideo =
                    selectBestVideo(
                        bestEntry
                            ?.videos
                            ?.nodes
                            .orEmpty()
                            .filterNotNull(),
                    )
                        ?: return@mapNotNull null
                val videoUrl = bestVideo.link?.trim()?.takeIf { it.startsWith("http") }
                val audioUrl = bestVideo.audio
                    ?.link
                    ?.trim()
                    ?.takeIf { it.startsWith("http") }
                if (videoUrl == null && audioUrl == null) return@mapNotNull null

                val songTitle =
                    theme.song
                        ?.title
                        ?.romaji
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: theme.song
                            ?.title
                            ?.native
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        ?: slug
                val artists =
                    theme.song
                        ?.performances
                        .orEmpty()
                        .filterNotNull()
                        .mapNotNull { perf ->
                            perf.alias?.trim()?.takeIf { it.isNotEmpty() }
                                ?: perf.artist
                                    ?.name
                                    ?.main
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() }
                        }.distinct()
                        .joinToString(", ")
                val episodes = bestEntry?.episodes?.trim().orEmpty()
                val resolution = bestVideo.resolution ?: 0
                val sourceLabel =
                    when (bestVideo.source) {
                        null, VideoSource.UNKNOWN__ -> null
                        else -> bestVideo.source.rawValue
                    }
                val tagParts =
                    buildList {
                        if (bestVideo.nc == true) add("NC")
                        sourceLabel?.takeIf { it.isNotEmpty() }?.let { add(it) }
                        if (resolution > 0) add("${resolution}p")
                    }

                AnimeThemeEntry(
                    id = "animetheme:${anime.id ?: 0}:${theme.id ?: slug}",
                    slug = slug,
                    type = type,
                    sequence = seq,
                    songTitle = songTitle,
                    artists = artists,
                    episodes = episodes,
                    tags = tagParts.joinToString(" · "),
                    videoUrl = videoUrl,
                    audioUrl = audioUrl,
                    resolution = resolution,
                )
            }

        return mapped.sortedWith(
            compareBy<AnimeThemeEntry>(
                { if (it.type == "OP") 0 else 1 },
                { it.sequence },
                { it.slug },
            ),
        )
    }

    private fun selectBestEntry(entries: List<AnimeThemeFields.Animethemeentry>): AnimeThemeFields.Animethemeentry? {
        if (entries.isEmpty()) return null
        return entries.maxByOrNull { entry ->
            val vids = entry.videos
                ?.nodes
                .orEmpty()
                .filterNotNull()
            val hasPlayable = vids.any { !it.link.isNullOrBlank() || !it.audio?.link.isNullOrBlank() }
            val hasNc = vids.any { it.nc == true }
            val notSpoiler = entry.spoiler != true
            val ver = entry.version ?: 1
            (if (hasPlayable) 10_000 else 0) +
                (if (notSpoiler) 1_000 else 0) +
                (if (hasNc) 500 else 0) -
                ver
        }
    }

    private fun selectBestVideo(videos: List<AnimeThemeFields.Node>): AnimeThemeFields.Node? {
        if (videos.isEmpty()) return null
        return videos.maxByOrNull { video ->
            val hasLink = !video.link.isNullOrBlank()
            val hasAudio = !video.audio?.link.isNullOrBlank()
            val isNc = video.nc == true
            val isBd = video.source == VideoSource.BD
            val isWeb = video.source == VideoSource.WEB
            val res = (video.resolution ?: 0).coerceIn(0, 2160)
            (if (hasLink) 100_000 else 0) +
                (if (hasAudio) 20_000 else 0) +
                (if (isNc) 10_000 else 0) +
                (
                    if (isBd) {
                        5_000
                    } else if (isWeb) {
                        2_500
                    } else {
                        0
                    }
                ) +
                res
        }
    }

    private fun normalize(value: String): String =
        value
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
}

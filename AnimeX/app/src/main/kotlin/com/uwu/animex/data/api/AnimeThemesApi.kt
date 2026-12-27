package com.uwu.animex.data.api

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.RetryInterceptor
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Movie
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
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
    private const val BASE_URL = "https://api.animethemes.moe/anime"
    private const val INCLUDE_PARAM =
        "animethemes.animethemeentries.videos.audio,animethemes.song.artists"
    private const val USER_AGENT = "AnimeX/Android"

    private data class ResponsePayload(
        val anime: List<AnimeNode>? = null,
    )

    private data class AnimeNode(
        val id: Int? = null,
        val name: String? = null,
        val slug: String? = null,
        val animethemes: List<ThemeNode>? = null,
    )

    private data class ThemeNode(
        val id: Int? = null,
        val type: String? = null,
        val sequence: Int? = null,
        val slug: String? = null,
        val song: SongNode? = null,
        val animethemeentries: List<EntryNode>? = null,
    )

    private data class SongNode(
        val title: String? = null,
        val artists: List<ArtistNode>? = null,
    )

    private data class ArtistNode(
        val name: String? = null,
    )

    private data class EntryNode(
        val version: Int? = null,
        val episodes: String? = null,
        val nsfw: Boolean? = null,
        val spoiler: Boolean? = null,
        val videos: List<VideoNode>? = null,
    )

    private data class VideoNode(
        val id: Int? = null,
        val resolution: Int? = null,
        val nc: Boolean? = null,
        val subbed: Boolean? = null,
        val lyrics: Boolean? = null,
        val source: String? = null,
        val link: String? = null,
        val audio: AudioNode? = null,
        @SerializedName("tags") val tags: String? = null,
    )

    private data class AudioNode(
        val link: String? = null,
    )

    private val gson = Gson()
    private val listType = object : TypeToken<List<AnimeThemeEntry>>() {}.type
    private val ram =
        TtlCache<String, List<AnimeThemeEntry>>(
            maxEntries = 128,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )
    private val disk = JsonDiskCache(dirName = "animethemes", maxFiles = 256, gson = gson)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<List<AnimeThemeEntry>>>()

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()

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
            ram.put(key, resolved)
            if (resolved.isNotEmpty()) {
                disk.write(key, resolved)
            }
            fresh.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (t: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            val _ = inFlight.remove(key, fresh)
        }
    }

    private suspend fun fetchThemes(movie: Movie): List<AnimeThemeEntry> {
        val movieId = movie.id?.trim()?.takeIf { it.isNotEmpty() }
        val malId =
            movieId?.let { id ->
                Mal.malIdFor(id)
                    ?: MalIdLookup.cachedIds(id)?.malId
                    ?: MalIdLookup.find(id)
            }

        if (malId != null && malId > 0) {
            val byMal = fetchByMalId(malId)
            if (byMal.isNotEmpty()) return byMal
        }

        val queryTitle =
            TitleMatcher
                .titlesOf(movie)
                .firstOrNull { it.length >= 2 }
                ?: movie.title?.trim()?.takeIf { it.length >= 2 }
                ?: return emptyList()

        return fetchByTitle(queryTitle)
    }

    private suspend fun fetchByMalId(malId: Int): List<AnimeThemeEntry> =
        withContext(Dispatchers.IO) {
            val url =
                BASE_URL
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("filter[has]", "resources")
                    .addQueryParameter("filter[site]", "MyAnimeList")
                    .addQueryParameter("filter[external_id]", malId.toString())
                    .addQueryParameter("include", INCLUDE_PARAM)
                    .build()
            val node = executeQuery(url)?.firstOrNull() ?: return@withContext emptyList()
            mapThemes(node)
        }

    private suspend fun fetchByTitle(title: String): List<AnimeThemeEntry> =
        withContext(Dispatchers.IO) {
            val url =
                BASE_URL
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("q", title)
                    .addQueryParameter("page[size]", "5")
                    .addQueryParameter("include", INCLUDE_PARAM)
                    .build()
            val candidates = executeQuery(url).orEmpty()
            if (candidates.isEmpty()) return@withContext emptyList()

            val normTarget = normalize(title)
            val best =
                candidates.firstOrNull { normalize(it.name.orEmpty()) == normTarget }
                    ?: candidates.firstOrNull {
                        val n = normalize(it.name.orEmpty())
                        n.isNotEmpty() && (n.contains(normTarget) || normTarget.contains(n))
                    }
                    ?: candidates.first()
            mapThemes(best)
        }

    private fun executeQuery(url: okhttp3.HttpUrl): List<AnimeNode>? {
        val req =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                gson.fromJson(res.body.string(), ResponsePayload::class.java)?.anime
            }
        }.getOrNull()
    }

    private fun mapThemes(anime: AnimeNode): List<AnimeThemeEntry> {
        val themes = anime.animethemes.orEmpty()
        if (themes.isEmpty()) return emptyList()

        val mapped =
            themes.mapNotNull { theme ->
                val type = theme.type?.trim()?.uppercase()?.takeIf { it == "OP" || it == "ED" } ?: return@mapNotNull null
                val seq = (theme.sequence ?: 1).coerceAtLeast(1)
                val slug = theme.slug?.trim()?.takeIf { it.isNotEmpty() } ?: "$type$seq"
                val entries = theme.animethemeentries.orEmpty()
                val bestEntry = selectBestEntry(entries)
                val bestVideo = selectBestVideo(bestEntry?.videos.orEmpty())
                val videoUrl = bestVideo?.link?.trim()?.takeIf { it.startsWith("http") }
                val audioUrl = bestVideo?.audio?.link?.trim()?.takeIf { it.startsWith("http") }
                if (videoUrl == null && audioUrl == null) return@mapNotNull null

                val songTitle = theme.song?.title?.trim()?.takeIf { it.isNotEmpty() } ?: slug
                val artists =
                    theme.song
                        ?.artists
                        .orEmpty()
                        .mapNotNull { it.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
                        .distinct()
                        .joinToString(", ")
                val episodes = bestEntry?.episodes?.trim().orEmpty()
                val resolution = bestVideo?.resolution ?: 0
                val tagParts =
                    buildList {
                        if (bestVideo?.nc == true) add("NC")
                        bestVideo?.source?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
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

    private fun selectBestEntry(entries: List<EntryNode>): EntryNode? {
        if (entries.isEmpty()) return null
        return entries.maxByOrNull { entry ->
            val hasPlayable = entry.videos.orEmpty().any { !it.link.isNullOrBlank() || !it.audio?.link.isNullOrBlank() }
            val hasNc = entry.videos.orEmpty().any { it.nc == true }
            val notSpoiler = entry.spoiler != true
            val ver = entry.version ?: 1
            (if (hasPlayable) 10_000 else 0) +
                (if (notSpoiler) 1_000 else 0) +
                (if (hasNc) 500 else 0) -
                ver
        }
    }

    private fun selectBestVideo(videos: List<VideoNode>): VideoNode? {
        if (videos.isEmpty()) return null
        return videos.maxByOrNull { video ->
            val hasLink = !video.link.isNullOrBlank()
            val hasAudio = !video.audio?.link.isNullOrBlank()
            val isNc = video.nc == true
            val isBd = video.source.equals("BD", ignoreCase = true)
            val isWeb = video.source.equals("WEB", ignoreCase = true)
            val res = (video.resolution ?: 0).coerceIn(0, 2160)
            (if (hasLink) 100_000 else 0) +
                (if (hasAudio) 20_000 else 0) +
                (if (isNc) 10_000 else 0) +
                (if (isBd) 5_000 else if (isWeb) 2_500 else 0) +
                res
        }
    }

    private fun normalize(value: String): String =
        value
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
}

package com.uwu.animex.data.api

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class EpisodeCanonType {
    FILLER,
    RECAP,
}

data class FillerInfo(
    val fillerEpisodes: Set<Int> = emptySet(),
    val recapEpisodes: Set<Int> = emptySet(),
) {
    val hasMarkers: Boolean
        get() = fillerEpisodes.isNotEmpty() || recapEpisodes.isNotEmpty()

    val fillerCount: Int
        get() = fillerEpisodes.size

    fun isFiller(episodeNumber: Int?): Boolean =
        episodeNumber != null && episodeNumber in fillerEpisodes

    fun typeOf(episodeNumber: Int?): EpisodeCanonType? =
        when {
            episodeNumber == null -> null
            episodeNumber in fillerEpisodes -> EpisodeCanonType.FILLER
            episodeNumber in recapEpisodes -> EpisodeCanonType.RECAP
            else -> null
        }
}

internal data class JikanEpisodesPage(
    val fillerEpisodes: Set<Int>,
    val recapEpisodes: Set<Int>,
    val hasNextPage: Boolean,
)

internal fun parseJikanEpisodesPage(json: String): JikanEpisodesPage? {
    val root = runCatching { JsonParser.parseString(json).takeIf { it.isJsonObject }?.asJsonObject }.getOrNull()
        ?: return null
    val data = root.get("data")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
    val fillers = LinkedHashSet<Int>()
    val recaps = LinkedHashSet<Int>()
    for (el in data) {
        val obj = el?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        val epNum =
            obj.get("mal_id")?.takeIf { it.isJsonPrimitive }?.let { prim ->
                runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
            } ?: continue
        if (epNum <= 0) continue
        val isFiller = obj.get("filler")?.takeIf { it.isJsonPrimitive }?.let {
            runCatching { it.asBoolean }.getOrDefault(false)
        } == true
        val isRecap = obj.get("recap")?.takeIf { it.isJsonPrimitive }?.let {
            runCatching { it.asBoolean }.getOrDefault(false)
        } == true
        if (isFiller) fillers += epNum
        if (isRecap) recaps += epNum
    }
    val hasNext =
        root
            .get("pagination")
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("has_next_page")
            ?.takeIf { it.isJsonPrimitive }
            ?.let { runCatching { it.asBoolean }.getOrDefault(false) } == true
    return JikanEpisodesPage(
        fillerEpisodes = fillers,
        recapEpisodes = recaps,
        hasNextPage = hasNext,
    )
}

/**
 * Fetches and caches episode Filler / Recap markers via Jikan API v4 (MyAnimeList episode data).
 */
object EpisodeFiller {
    private const val JIKAN_BASE = "https://api.jikan.moe/v4/anime"
    private const val MAX_PAGES = 25
    private const val PAGE_PACING_MS = 380L
    private const val DISK_VERSION = 1
    private const val MAX_DISK_FILES = 300
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(30)
    private val MISS_TTL_MS = TimeUnit.MINUTES.toMillis(30)

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private val gate = Semaphore(2)

    private class Box(
        val value: FillerInfo?,
        val ttlMs: Long,
    ) {
        val at: Long = System.currentTimeMillis()
        val fresh: Boolean get() = System.currentTimeMillis() - at <= ttlMs
    }

    private val cache =
        object : LinkedHashMap<String, Box>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Box>?) = size > 60
        }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<FillerInfo?>>()

    @Volatile
    private var dir: File? = null

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        dir = File(context.applicationContext.cacheDir, "filler_cache").also { it.mkdirs() }
    }

    fun clearCache() {
        synchronized(cache) { cache.clear() }
        dir?.listFiles()?.forEach { it.delete() }
    }

    fun trim() {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        val now = System.currentTimeMillis()
        val alive = ArrayList<File>(files.size)
        for (f in files) {
            if (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_DISK_AGE_MS) f.delete() else alive += f
        }
        if (alive.size <= MAX_DISK_FILES) return
        alive.sortBy { it.lastModified() }
        alive.take(alive.size - MAX_DISK_FILES).forEach { it.delete() }
    }

    private fun fileFor(movieId: String): File? {
        val d = dir ?: return null
        val safe = movieId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(120)
        return File(d, "$safe.json")
    }

    private fun readDisk(movieId: String): FillerInfo? {
        val file = fileFor(movieId)?.takeIf { it.isFile } ?: return null
        if (System.currentTimeMillis() - file.lastModified() > MAX_DISK_AGE_MS) {
            file.delete()
            return null
        }
        return runCatching {
            val root = JsonParser.parseString(file.readText()).asJsonObject
            if (root.get("v")?.asInt != DISK_VERSION) return@runCatching null
            val fillers =
                root
                    .getAsJsonArray("fillers")
                    ?.mapNotNull { runCatching { it.asInt }.getOrNull() }
                    ?.toSet()
                    .orEmpty()
            val recaps =
                root
                    .getAsJsonArray("recaps")
                    ?.mapNotNull { runCatching { it.asInt }.getOrNull() }
                    ?.toSet()
                    .orEmpty()
            FillerInfo(fillerEpisodes = fillers, recapEpisodes = recaps)
        }.getOrNull()
    }

    private fun writeDisk(
        movieId: String,
        info: FillerInfo,
    ) {
        val file = fileFor(movieId) ?: return
        runCatching {
            val root =
                JsonObject().apply {
                    addProperty("v", DISK_VERSION)
                    add("fillers", JsonArray().apply { info.fillerEpisodes.sorted().forEach(::add) })
                    add("recaps", JsonArray().apply { info.recapEpisodes.sorted().forEach(::add) })
                }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }

    suspend fun load(
        movieId: String,
        force: Boolean = false,
    ): FillerInfo? {
        val key = movieId.trim()
        if (key.isBlank()) return null

        if (!force) {
            synchronized(cache) {
                cache[key]?.takeIf { it.fresh }?.let { return it.value }
            }
            val fromDisk = withContext(Dispatchers.IO) { readDisk(key) }
            if (fromDisk != null) {
                synchronized(cache) { cache[key] = Box(fromDisk, Long.MAX_VALUE) }
                return fromDisk
            }
        }

        val created = CompletableDeferred<FillerInfo?>()
        val existing = inFlight.putIfAbsent(key, created)
        if (existing != null) return existing.await()

        return try {
            val result = fetchForMovie(key)
            if (result != null) {
                synchronized(cache) { cache[key] = Box(result, Long.MAX_VALUE) }
                withContext(Dispatchers.IO) { writeDisk(key, result) }
            } else {
                synchronized(cache) { cache[key] = Box(null, MISS_TTL_MS) }
            }
            created.complete(result)
            result
        } catch (e: CancellationException) {
            created.cancel(e)
            throw e
        } catch (_: Exception) {
            created.complete(null)
            null
        } finally {
            inFlight.remove(key, created)
        }
    }

    private suspend fun fetchForMovie(movieId: String): FillerInfo? {
        val malId =
            runSuspendCatching { AniZip.load(movieId)?.mappings?.malId }.getOrNull()
                ?: runSuspendCatching { MalIdLookup.resolve(movieId) }.getOrNull()
                ?: return null
        if (malId <= 0) return null

        val fillers = LinkedHashSet<Int>()
        val recaps = LinkedHashSet<Int>()
        var page = 1
        var fetchedAny = false

        while (page <= MAX_PAGES) {
            val pageData = fetchJikanPage(malId, page) ?: break
            fetchedAny = true
            fillers += pageData.fillerEpisodes
            recaps += pageData.recapEpisodes
            if (!pageData.hasNextPage) break
            page++
            delay(PAGE_PACING_MS)
        }

        if (!fetchedAny) return null
        return FillerInfo(fillerEpisodes = fillers, recapEpisodes = recaps)
    }

    private suspend fun fetchJikanPage(
        malId: Int,
        page: Int,
    ): JikanEpisodesPage? =
        gate.withPermit {
            withContext(Dispatchers.IO) {
                val req =
                    Request
                        .Builder()
                        .url("$JIKAN_BASE/$malId/episodes?page=$page")
                        .header("Accept", "application/json")
                        .build()
                runCatching {
                    http.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        parseJikanEpisodesPage(resp.body.string())
                    }
                }.getOrNull()
            }
        }
}

package com.uwu.animex.data.api

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.RetryInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object TmdbLogoApi {
    private const val TMDB_API = "https://api.themoviedb.org/3"
    private const val TMDB_API_KEY = "98ae14df2b8d8f8f8136499daf79f0e0"
    private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
    private const val MISS_SENTINEL = ""

    private val okHttp by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()
    }

    private val ram =
        TtlCache<String, String>(
            maxEntries = 128,
            ttlMs = { CachePolicy.ttlMs(CacheKind.DETAIL) },
        )
    private val disk = JsonDiskCache(dirName = "tmdb_logos", maxFiles = 256)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    fun init(context: Context) {
        disk.init(context)
    }

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.DETAIL))
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
    }

    private fun cacheKey(
        tmdbId: Int,
        isMovie: Boolean,
        appLangCode: String,
    ): String = "${if (isMovie) "movie" else "tv"}_${tmdbId}_${appLangCode.lowercase(Locale.ROOT)}"

    fun peek(
        tmdbId: String?,
        isMovie: Boolean,
        appLangCode: String = "ja",
    ): String? {
        val numericId = tmdbId?.trim()?.toIntOrNull() ?: return null
        val key = cacheKey(numericId, isMovie, appLangCode)
        ram.get(key)?.let { return it.ifEmpty { null } }
        val ttl = CachePolicy.ttlMs(CacheKind.DETAIL)
        val cached = disk.peek<String>(key, String::class.java, ttl) ?: return null
        ram.put(key, cached)
        return cached.ifEmpty { null }
    }

    suspend fun load(
        tmdbId: String?,
        isMovie: Boolean,
        appLangCode: String = "ja",
    ): String? {
        val numericId = tmdbId?.trim()?.toIntOrNull() ?: return null
        val lang = appLangCode.trim().lowercase(Locale.ROOT)
        val key = cacheKey(numericId, isMovie, lang)
        val ttl = CachePolicy.ttlMs(CacheKind.DETAIL)

        ram.get(key)?.let { return it.ifEmpty { null } }
        disk.read<String>(key, String::class.java, ttl)?.let { cached ->
            ram.put(key, cached)
            return cached.ifEmpty { null }
        }

        val fresh = CompletableDeferred<String?>()
        val existing = inFlight.putIfAbsent(key, fresh)
        if (existing != null) return existing.await()

        return try {
            val fetched = withContext(Dispatchers.IO) { fetchLogoUrl(numericId, isMovie, lang) }
            val resolved =
                when (fetched) {
                    is FetchResult.Hit -> {
                        ram.put(key, fetched.url)
                        disk.write(key, fetched.url)
                        fetched.url
                    }
                    FetchResult.Empty -> {
                        ram.put(key, MISS_SENTINEL)
                        disk.write(key, MISS_SENTINEL)
                        null
                    }
                    FetchResult.Error -> null
                }
            fresh.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(null)
            null
        } finally {
            val _ = inFlight.remove(key, fresh)
        }
    }

    private sealed interface FetchResult {
        data class Hit(
            val url: String,
        ) : FetchResult

        data object Empty : FetchResult

        data object Error : FetchResult
    }

    private fun fetchLogoUrl(
        tmdbId: Int,
        isMovie: Boolean,
        lang: String,
    ): FetchResult {
        val media = if (isMovie) "movie" else "tv"
        val url = "$TMDB_API/$media/$tmdbId/images?api_key=$TMDB_API_KEY"
        val req =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        val body =
            runCatching {
                okHttp.newCall(req).execute().use { res ->
                    if (res.code == 404) return FetchResult.Empty
                    if (!res.isSuccessful) return FetchResult.Error
                    res.body.string()
                }
            }.getOrNull() ?: return FetchResult.Error

        val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull() ?: return FetchResult.Error
        val logos = root.getAsJsonArray("logos") ?: return FetchResult.Empty
        if (logos.size() == 0) return FetchResult.Empty

        fun path(o: JsonObject): String =
            o
                .get("file_path")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.trim()
                .orEmpty()

        fun isSvg(p: String): Boolean = p.endsWith(".svg", ignoreCase = true)

        fun urlOf(p: String): String = "$IMAGE_BASE$p"

        // 1. Prefer logo matching target language (non-SVG first, SVG fallback)
        var svgFallbackPath: String? = null
        for (elem in logos) {
            val logo = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val p = path(logo)
            if (p.isEmpty()) continue
            val l =
                logo
                    .get("iso_639_1")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                    .orEmpty()
            if (l == lang) {
                if (!isSvg(p)) return FetchResult.Hit(urlOf(p))
                if (svgFallbackPath == null) svgFallbackPath = p
            }
        }
        svgFallbackPath?.let { return FetchResult.Hit(urlOf(it)) }

        // 2. Fallback: highest-voted logo (non-SVG preferred over SVG)
        var bestPath: String? = null
        var bestAvg = 0.0
        var bestCount = 0
        var bestSvgPath: String? = null
        var bestSvgAvg = 0.0
        var bestSvgCount = 0

        for (elem in logos) {
            val logo = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val p = path(logo)
            if (p.isEmpty()) continue
            val avg = logo.get("vote_average")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
            val cnt = logo.get("vote_count")?.takeIf { !it.isJsonNull }?.asInt ?: 0
            if (avg <= 0.0 || cnt <= 0) continue
            if (isSvg(p)) {
                if (bestSvgPath == null || avg > bestSvgAvg || (avg == bestSvgAvg && cnt > bestSvgCount)) {
                    bestSvgPath = p
                    bestSvgAvg = avg
                    bestSvgCount = cnt
                }
            } else {
                if (bestPath == null || avg > bestAvg || (avg == bestAvg && cnt > bestCount)) {
                    bestPath = p
                    bestAvg = avg
                    bestCount = cnt
                }
            }
        }

        (bestPath ?: bestSvgPath)?.let { return FetchResult.Hit(urlOf(it)) }

        // 3. Secondary language fallback (for unvoted logos)
        val fallbackLang = if (lang == "ja") "en" else "ja"
        var fallbackSvgPath: String? = null
        for (elem in logos) {
            val logo = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val p = path(logo)
            if (p.isEmpty()) continue
            val l =
                logo
                    .get("iso_639_1")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                    .orEmpty()
            if (l == fallbackLang) {
                if (!isSvg(p)) return FetchResult.Hit(urlOf(p))
                if (fallbackSvgPath == null) fallbackSvgPath = p
            }
        }
        return fallbackSvgPath?.let { FetchResult.Hit(urlOf(it)) } ?: FetchResult.Empty
    }
}

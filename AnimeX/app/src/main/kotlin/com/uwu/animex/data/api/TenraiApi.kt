package com.uwu.animex.data.api

import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TenraiRecommendation(
    val malId: Int,
    val title: String,
    val votes: Int,
)

object TenraiApi {
    private const val BASE_URL = "https://api.tenrai.org/v1"
    private const val MAX_ETAG_ENTRIES = 128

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

    private val etagCache = ConcurrentHashMap<Int, EtagEntry>()
    private val inFlight = ConcurrentHashMap<Int, CompletableDeferred<List<TenraiRecommendation>>>()

    fun clearCache() {
        recCache.clear()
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
        } catch (t: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            inFlight.remove(malId, fresh)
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

    internal fun parseRecommendations(json: String): List<TenraiRecommendation> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val data = root.asJsonObject.get("data")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()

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
}

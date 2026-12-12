package com.uwu.animex.data.api

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class AnimeQuote(
    val content: String,
    val animeName: String,
    val animeAltName: String?,
    val characterName: String,
)

object AnimechanApi {
    private const val BASE_URL = "https://api.animechan.io/v1"
    private val CACHE_TTL_MS = TimeUnit.HOURS.toMillis(1)

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    @Volatile
    private var cachedAt: Long = 0L

    @Volatile
    private var cachedQuote: AnimeQuote? = null

    private val lock = Any()
    private var inFlight: CompletableDeferred<AnimeQuote?>? = null

    fun cachedRandomQuote(): AnimeQuote? = cachedQuote

    fun clearCache() {
        cachedAt = 0L
        cachedQuote = null
    }

    suspend fun randomQuote(forceRefresh: Boolean = false): AnimeQuote? {
        val current = cachedQuote
        if (!forceRefresh && current != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) {
            return current
        }

        val deferred: CompletableDeferred<AnimeQuote?>
        val shouldFetch: Boolean
        synchronized(lock) {
            val existing = inFlight
            if (existing != null) {
                deferred = existing
                shouldFetch = false
            } else {
                val fresh = CompletableDeferred<AnimeQuote?>()
                inFlight = fresh
                deferred = fresh
                shouldFetch = true
            }
        }

        if (!shouldFetch) {
            return deferred.await()
        }

        return try {
            val fetched = fetchRandomQuote()
            val resolved =
                if (fetched != null) {
                    cachedQuote = fetched
                    cachedAt = System.currentTimeMillis()
                    fetched
                } else {
                    cachedQuote
                }
            deferred.complete(resolved)
            resolved
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (_: Throwable) {
            val fallback = cachedQuote
            deferred.complete(fallback)
            fallback
        } finally {
            synchronized(lock) {
                if (inFlight === deferred) {
                    inFlight = null
                }
            }
        }
    }

    suspend fun quotes(
        anime: String? = null,
        character: String? = null,
        page: Int = 1,
    ): List<AnimeQuote> =
        withContext(Dispatchers.IO) {
            val animeQuery = anime?.trim()?.takeIf { it.isNotEmpty() }
            val charQuery = character?.trim()?.takeIf { it.isNotEmpty() }
            val urlBuilder = "$BASE_URL/quotes".toHttpUrl().newBuilder()
            if (animeQuery != null) {
                urlBuilder.addQueryParameter("anime", animeQuery)
                urlBuilder.addQueryParameter("page", page.coerceAtLeast(1).toString())
            } else if (charQuery != null) {
                urlBuilder.addQueryParameter("character", charQuery)
                urlBuilder.addQueryParameter("page", page.coerceAtLeast(1).toString())
            }
            val req =
                Request
                    .Builder()
                    .url(urlBuilder.build())
                    .header("Accept", "application/json")
                    .build()

            http.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return@withContext emptyList()
                parseQuoteList(resp.body.string())
            }
        }

    private suspend fun fetchRandomQuote(): AnimeQuote? =
        withContext(Dispatchers.IO) {
            val req =
                Request
                    .Builder()
                    .url("$BASE_URL/quotes/random")
                    .header("Accept", "application/json")
                    .build()

            http.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return@withContext null
                parseQuote(resp.body.string())
            }
        }

    internal fun parseQuote(json: String): AnimeQuote? {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return null
        if (!root.isJsonObject) return null
        val data =
            root.asJsonObject
                .get("data")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: return null
        return parseQuoteObject(data)
    }

    internal fun parseQuoteList(json: String): List<AnimeQuote> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val data =
            root.asJsonObject
                .get("data")
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?: return emptyList()
        val out = ArrayList<AnimeQuote>(data.size())
        for (el in data) {
            if (!el.isJsonObject) continue
            parseQuoteObject(el.asJsonObject)?.let(out::add)
        }
        return out
    }

    private fun parseQuoteObject(data: JsonObject): AnimeQuote? {
        val content =
            data
                .get("content")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null

        val animeObj = data.get("anime")?.takeIf { it.isJsonObject }?.asJsonObject
        val animeName =
            animeObj
                ?.get("name")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
        val animeAltName =
            animeObj
                .get("altName")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals(animeName, ignoreCase = true) }

        val characterName =
            data
                .get("character")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("name")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null

        return AnimeQuote(
            content = content,
            animeName = animeName,
            animeAltName = animeAltName,
            characterName = characterName,
        )
    }
}

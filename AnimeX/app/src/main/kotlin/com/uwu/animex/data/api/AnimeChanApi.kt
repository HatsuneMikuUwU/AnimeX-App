package com.uwu.animex.data.api

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Keep
@Immutable
data class AnimeQuote(
    val content: String,
    val character: String,
    val anime: String,
)

object AnimeChanApi {
    private const val CACHE_KEY = "random_quote_v1"
    private const val ENDPOINT = "https://api.animechan.io/v1/quotes/random"

    private val whitespaceRegex = Regex("""\s+""")
    private val gson = Gson()
    private val ram =
        TtlCache<String, AnimeQuote>(
            maxEntries = 2,
            ttlMs = { CachePolicy.ttlMs(CacheKind.HOME) },
        )
    private val disk = JsonDiskCache(dirName = "anime_quote", maxFiles = 2, gson = gson)

    @Volatile
    private var fetchedThisSession: Boolean = false

    @Volatile
    private var inFlight: CompletableDeferred<AnimeQuote?>? = null
    private val flightLock = Any()

    private val _quote = MutableStateFlow<AnimeQuote?>(null)
    val quote: StateFlow<AnimeQuote?> = _quote.asStateFlow()

    private val okHttp by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .apply { interceptors().removeAll { it is RetryInterceptor } }
            .build()
    }

    fun init(context: Context) {
        disk.init(context)
    }

    fun peek(): AnimeQuote? {
        ram.get(CACHE_KEY)?.let {
            if (_quote.value == null) _quote.value = it
            return it
        }
        val ttl = CachePolicy.ttlMs(CacheKind.HOME)
        val cached = disk.peek<AnimeQuote>(CACHE_KEY, AnimeQuote::class.java, ttl) ?: return null
        ram.put(CACHE_KEY, cached)
        if (_quote.value == null) _quote.value = cached
        return cached
    }

    fun trim() {
        disk.trim(CachePolicy.ttlMs(CacheKind.HOME))
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
        fetchedThisSession = false
        _quote.value = null
    }

    suspend fun load(force: Boolean = false): AnimeQuote? {
        if (!force && fetchedThisSession) {
            _quote.value?.let { return it }
            peek()?.let { return it }
        }
        if (!force && _quote.value == null) {
            val ttl = CachePolicy.ttlMs(CacheKind.HOME)
            disk.read<AnimeQuote>(CACHE_KEY, AnimeQuote::class.java, ttl)?.let { cached ->
                ram.put(CACHE_KEY, cached)
                _quote.value = cached
            }
        }

        val deferred: CompletableDeferred<AnimeQuote?>
        val owner: Boolean
        synchronized(flightLock) {
            val active = inFlight
            if (active != null && !force) {
                deferred = active
                owner = false
            } else {
                deferred = CompletableDeferred()
                inFlight = deferred
                owner = true
            }
        }
        if (!owner) return deferred.await()

        return try {
            val fresh = fetchRandomQuote()
            if (fresh != null) {
                fetchedThisSession = true
                ram.put(CACHE_KEY, fresh)
                disk.write(CACHE_KEY, fresh)
                _quote.value = fresh
                val _ = deferred.complete(fresh)
                fresh
            } else {
                val fallback = _quote.value ?: peek()
                val _ = deferred.complete(fallback)
                fallback
            }
        } catch (e: CancellationException) {
            val _ = deferred.cancel(e)
            throw e
        } catch (t: Throwable) {
            val fallback = _quote.value ?: peek()
            val _ = deferred.complete(fallback)
            fallback
        } finally {
            synchronized(flightLock) {
                if (inFlight === deferred) inFlight = null
            }
        }
    }

    private suspend fun fetchRandomQuote(): AnimeQuote? =
        withContext(Dispatchers.IO) {
            val req =
                Request
                    .Builder()
                    .url(ENDPOINT)
                    .header("Accept", "application/json")
                    .build()
            okHttp.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val body = res.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                parseQuote(body)
            }
        }

    private fun parseQuote(body: String): AnimeQuote? {
        val root =
            runCatching { JsonParser.parseString(body).asJsonObject }
                .getOrNull()
                ?: return null
        val data =
            root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: root
        val content =
            data
                .get("content")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.replace(whitespaceRegex, " ")
                ?.trim()
                .orEmpty()
        if (content.isBlank()) return null

        val animeObj = data.get("anime")?.takeIf { it.isJsonObject }?.asJsonObject
        val animeName =
            animeObj
                ?.get("name")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.trim()
                .orEmpty()

        val charObj = data.get("character")?.takeIf { it.isJsonObject }?.asJsonObject
        val charName =
            charObj
                ?.get("name")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.trim()
                .orEmpty()

        if (charName.isBlank() || animeName.isBlank()) return null
        return AnimeQuote(
            content = content,
            character = charName,
            anime = animeName,
        )
    }
}

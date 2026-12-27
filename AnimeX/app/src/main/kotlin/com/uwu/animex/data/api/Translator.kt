package com.uwu.animex.data.api

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.uwu.animex.R
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object Translator {
    private const val TARGET = "id"
    private const val CACHE_FILE = "translations/$TARGET.json"
    private const val REQUEST_CHARS = 4000
    private const val MAX_CACHE = 2500
    private const val BATCH_WINDOW_MS = 150L
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(14)
    private val SAVE_DELAY_MS = 2_000L
    private val ENDPOINT_REST_MS = TimeUnit.MINUTES.toMillis(30)
    private val FAILURE_COOLDOWN_MS = TimeUnit.MINUTES.toMillis(5)

    private enum class Endpoint(
        val url: String,
    ) {
        DICTIONARY("https://clients5.google.com/translate_a/t"),
        GTX("https://translate.googleapis.com/translate_a/single"),
    }

    private class RateLimited : IOException("translate HTTP 429")

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private val gson = Gson()
    private val restingUntil = ConcurrentHashMap<Endpoint, Long>()
    private val failedUntil = ConcurrentHashMap<String, Long>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    private val pendingLock = Any()
    private val pendingTexts = LinkedHashSet<String>()
    private var flushImmediate = false
    private var flushJob: Job? = null

    private val cache =
        object : LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > MAX_CACHE
        }

    private var file: File? = null
    private var saving: Job? = null
    private var cacheGeneration = 0L

    @Volatile
    private var cacheLoaded: CompletableDeferred<Unit>? = null

    fun init(context: Context) {
        val (f, generation, loaded) =
            synchronized(cache) {
                if (file != null) return
                val newFile = File(context.applicationContext.cacheDir, CACHE_FILE)
                file = newFile
                val deferred = CompletableDeferred<Unit>()
                cacheLoaded = deferred
                Triple(newFile, cacheGeneration, deferred)
            }
        val _ =
            AppScope.io.launch {
                try {
                    val saved =
                        runCatching {
                            gson.fromJson<Map<String, String>>(
                                f.readText(),
                                object : TypeToken<Map<String, String>>() {}.type,
                            )
                        }.getOrNull() ?: return@launch
                    synchronized(cache) {
                        if (generation == cacheGeneration) {
                            saved.forEach { (k, v) ->
                                val key = k.trim()
                                if (key.isNotEmpty()) {
                                    val _ = cache.putIfAbsent(key, v)
                                }
                            }
                        }
                    }
                } finally {
                    val _ = loaded.complete(Unit)
                }
            }
    }

    fun trim() {
        val f = synchronized(cache) { file } ?: return
        f.parentFile?.listFiles()?.forEach {
            if (it.isFile && it.name.endsWith(".tmp")) {
                val _ = it.delete()
            }
        }
        val now = System.currentTimeMillis()
        if (f.isFile && now - f.lastModified() > MAX_DISK_AGE_MS) {
            clearCache()
            return
        }
        val needSave =
            synchronized(cache) {
                if (cache.size > MAX_CACHE) {
                    val it = cache.entries.iterator()
                    while (cache.size > MAX_CACHE && it.hasNext()) {
                        val _ = it.next()
                        it.remove()
                    }
                    true
                } else {
                    false
                }
            }
        if (needSave) scheduleSave()
    }

    fun clearCache() {
        saving?.cancel()
        saving = null
        failedUntil.clear()
        synchronized(cache) {
            cacheGeneration++
            cache.clear()
            val _ = file?.parentFile?.deleteRecursively()
        }
    }

    fun cached(text: String): String? {
        val key = text.trim()
        if (key.isEmpty()) return null
        return synchronized(cache) { cache[key] }
    }

    suspend fun toIndonesian(
        text: String,
        skipRecentlyFailed: Boolean = false,
    ): String? = toIndonesian(listOf(text), skipRecentlyFailed = skipRecentlyFailed).first()

    suspend fun toIndonesian(
        texts: List<String>,
        skipRecentlyFailed: Boolean = false,
    ): List<String?> {
        cacheLoaded?.await()
        val sources = texts.map { it.trim() }
        val now = SystemClock.elapsedRealtime()
        val missing =
            sources
                .asSequence()
                .filter { it.isNotEmpty() && cached(it) == null }
                .distinct()
                .toList()

        if (missing.isNotEmpty()) {
            val toRequest = mutableListOf<String>()
            var cachedNonLetter = false
            for (src in missing) {
                if (!src.any(Char::isLetter)) {
                    synchronized(cache) { cache[src] = src }
                    cachedNonLetter = true
                    continue
                }
                if (skipRecentlyFailed) {
                    if (allEndpointsResting(now) || isCoolingDown(src, now)) continue
                } else {
                    val _ = failedUntil.remove(src)
                }
                toRequest += src
            }
            if (cachedNonLetter) scheduleSave()

            if (toRequest.isNotEmpty()) {
                val deferreds = ArrayList<CompletableDeferred<String?>>(toRequest.size)
                val newlyQueued = ArrayList<String>()
                for (src in toRequest) {
                    val created = CompletableDeferred<String?>()
                    val existing = inFlight.putIfAbsent(src, created)
                    if (existing == null) {
                        deferreds += created
                        newlyQueued += src
                    } else {
                        deferreds += existing
                    }
                }
                if (newlyQueued.isNotEmpty()) {
                    enqueueBatch(newlyQueued, immediate = !skipRecentlyFailed)
                }
                val _ = deferreds.awaitAll()
            }
        }
        return sources.map { if (it.isEmpty()) null else cached(it) }
    }

    private fun isCoolingDown(
        text: String,
        now: Long,
    ): Boolean = (failedUntil[text] ?: 0L) > now

    private fun allEndpointsResting(now: Long): Boolean =
        Endpoint.entries.all { (restingUntil[it] ?: 0L) > now }

    private fun enqueueBatch(
        items: List<String>,
        immediate: Boolean,
    ) {
        synchronized(pendingLock) {
            val _ = pendingTexts.addAll(items)
            if (immediate) flushImmediate = true
            if (flushJob?.isActive != true) {
                flushJob = AppScope.io.launch { drainPendingBatches() }
            }
        }
    }

    private suspend fun drainPendingBatches() {
        var activeBatch: List<String> = emptyList()
        try {
            while (true) {
                val waitForCoalesce = synchronized(pendingLock) { !flushImmediate }
                if (waitForCoalesce) {
                    delay(BATCH_WINDOW_MS)
                }
                val batch =
                    synchronized(pendingLock) {
                        if (pendingTexts.isEmpty()) {
                            flushImmediate = false
                            flushJob = null
                            return
                        }
                        val drained = pendingTexts.toList()
                        pendingTexts.clear()
                        flushImmediate = false
                        drained
                    }
                activeBatch = batch

                val generation = synchronized(cache) { cacheGeneration }
                val results =
                    runSuspendCatching { withContext(Dispatchers.IO) { translate(batch) } }
                        .onFailure { Log.w("Translator", "Translate failed", it) }
                        .getOrNull()

                val now = SystemClock.elapsedRealtime()
                val cooldownMs = if (allEndpointsResting(now)) ENDPOINT_REST_MS else FAILURE_COOLDOWN_MS
                var savedAny = false

                if (results != null) {
                    synchronized(cache) {
                        if (generation == cacheGeneration) {
                            batch.forEachIndexed { i, src ->
                                val translated = results.getOrNull(i)
                                if (translated != null) {
                                    cache[src] = translated
                                    val _ = failedUntil.remove(src)
                                    savedAny = true
                                } else {
                                    failedUntil[src] = now + cooldownMs
                                }
                            }
                        }
                    }
                    if (savedAny) scheduleSave()
                    batch.forEachIndexed { i, src ->
                        val _ = inFlight.remove(src)?.complete(results.getOrNull(i))
                    }
                } else {
                    batch.forEach { src ->
                        failedUntil[src] = now + cooldownMs
                        val _ = inFlight.remove(src)?.complete(null)
                    }
                }
                activeBatch = emptyList()
            }
        } finally {
            activeBatch.forEach { src ->
                val _ = inFlight.remove(src)?.complete(null)
            }
            synchronized(pendingLock) {
                if (pendingTexts.isEmpty()) {
                    flushImmediate = false
                    flushJob = null
                }
            }
        }
    }

    private fun translate(texts: List<String>): List<String?> {
        val phrases =
            texts
                .flatMap { t -> t.split('\n').map { it.trim() } }
                .filter { p -> p.any(Char::isLetter) }
                .distinct()
        if (phrases.isEmpty()) return texts.map { null }

        val translations = HashMap<String, String>()
        for (chunk in chunked(phrases)) {
            val out = request(chunk)
            chunk.forEachIndexed { i, p -> translations[p] = out[i] }
        }
        return texts.map { text ->
            text
                .split('\n')
                .joinToString("\n") { line ->
                    translations[line.trim()]?.let { line.takeWhile(Char::isWhitespace) + it } ?: line
                }.trim()
                .takeIf { it.isNotEmpty() }
        }
    }

    private fun chunked(items: List<String>): List<List<String>> {
        val chunks = mutableListOf<MutableList<String>>()
        var size = 0
        for (item in items) {
            if (chunks.isEmpty() || size + item.length > REQUEST_CHARS) {
                chunks += mutableListOf<String>()
                size = 0
            }
            chunks.last() += item
            size += item.length + 1
        }
        return chunks
    }

    private fun request(phrases: List<String>): List<String> {
        var lastError: Exception? = null
        for (endpoint in Endpoint.entries) {
            if (SystemClock.elapsedRealtime() < (restingUntil[endpoint] ?: 0L)) continue
            try {
                return when (endpoint) {
                    Endpoint.DICTIONARY -> requestFromDictionary(phrases)
                    Endpoint.GTX -> requestFromGtx(phrases)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is RateLimited) {
                    restingUntil[endpoint] = SystemClock.elapsedRealtime() + ENDPOINT_REST_MS
                }
                Log.w("Translator", "Endpoint $endpoint failed", e)
                lastError = e
            }
        }
        throw lastError ?: IOException(AppStrings.get(R.string.str_all_translation_endpoints_are_rate_limited))
    }

    private fun execute(req: Request): String =
        http.newCall(req).execute().use { r ->
            if (r.code == 429) throw RateLimited()
            if (!r.isSuccessful) throw IOException("translate HTTP ${r.code}")
            r.body.string()
        }

    private fun requestFromDictionary(phrases: List<String>): List<String> {
        val url =
            Endpoint.DICTIONARY.url
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("client", "dict-chrome-ex")
                .addQueryParameter("sl", "auto")
                .addQueryParameter("tl", TARGET)
                .build()
        val form = FormBody.Builder().also { b -> phrases.forEach { b.add("q", it) } }.build()
        val body = execute(
            Request
                .Builder()
                .url(url)
                .post(form)
                .header("Accept", "application/json")
                .build(),
        )

        val arr = JsonParser.parseString(body).asJsonArray
        val out =
            arr.map { el ->
                val prim =
                    if (el.isJsonArray) el.asJsonArray.firstOrNull() else el
                prim?.takeIf { it.isJsonPrimitive }?.asString?.trim() ?: throw IOException("Bad translate response")
            }
        if (out.size != phrases.size) throw IOException("Got ${out.size} translations for ${phrases.size} phrases")
        return out
    }

    private fun requestFromGtx(phrases: List<String>): List<String> {
        val url =
            Endpoint.GTX.url
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("client", "gtx")
                .addQueryParameter("sl", "auto")
                .addQueryParameter("tl", TARGET)
                .addQueryParameter("dt", "t")
                .build()
        val form = FormBody.Builder().add("q", phrases.joinToString("\n")).build()
        val body = execute(
            Request
                .Builder()
                .url(url)
                .post(form)
                .header("Accept", "application/json")
                .build(),
        )

        val segments: JsonArray =
            JsonParser
                .parseString(body)
                .takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.firstOrNull()
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?: throw IOException("Bad translate response")
        val translated =
            buildString {
                for (seg in segments) {
                    seg
                        .takeIf { it.isJsonArray }
                        ?.asJsonArray
                        ?.firstOrNull()
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asString
                        ?.let(::append)
                }
            }
        if (phrases.size == 1) return listOf(translated.trim())

        return translated.split('\n').map(String::trim).takeIf { it.size == phrases.size }
            ?: phrases.flatMap { requestFromGtx(listOf(it)) }
    }

    private fun scheduleSave() {
        val f = file ?: return
        val generation = synchronized(cache) { cacheGeneration }
        saving?.cancel()
        saving =
            AppScope.io.launch {
                delay(SAVE_DELAY_MS)
                val snapshot =
                    synchronized(cache) {
                        if (generation == cacheGeneration) cache.toMap() else null
                    } ?: return@launch
                val _ =
                    runCatching {
                        synchronized(cache) {
                            if (generation == cacheGeneration) {
                                val _ = f.parentFile?.mkdirs()
                                val tmp = File(f.path + ".tmp")
                                tmp.writeText(gson.toJson(snapshot))
                                if (!tmp.renameTo(f)) throw IOException("Could not replace $f")
                            }
                        }
                    }.onFailure { Log.w("Translator", "Failed to save translations", it) }
            }
    }
}

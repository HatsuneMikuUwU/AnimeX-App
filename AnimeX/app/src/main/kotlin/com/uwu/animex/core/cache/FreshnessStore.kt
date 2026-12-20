package com.uwu.animex.core.cache

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.AppScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Per-account freshness timestamps stored inside Android's cacheDir so Clear Cache
 * resets freshness alongside cached payloads instead of leaving stale markers behind.
 */
object FreshnessStore {
    private const val CACHE_FILE = "freshness_store.json"
    private const val DEFAULT_OWNER = "0"
    private const val SAVE_DELAY_MS = 1_500L
    private val MAX_AGE_MS = TimeUnit.DAYS.toMillis(30)

    private val gson = Gson()
    private val timestamps = ConcurrentHashMap<String, Long>()
    private val saveLock = Any()

    @Volatile
    private var file: File? = null

    private var saving: Job? = null
    private var generation = 0L

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val app = context.applicationContext
        val target = File(app.cacheDir, CACHE_FILE)
        file = target
        val gen = synchronized(saveLock) { generation }

        AppScope.io.launch {
            if (!target.isFile) return@launch
            val loaded =
                runCatching {
                    gson.fromJson<Map<String, Long>>(
                        target.readText(),
                        object : TypeToken<Map<String, Long>>() {}.type,
                    )
                }.getOrNull() ?: return@launch
            val stillValid = synchronized(saveLock) { gen == generation }
            if (!stillValid) return@launch
            var added = false
            loaded.forEach { (k, v) ->
                if (v > 0L && timestamps.putIfAbsent(k, v) == null) {
                    added = true
                }
            }
            if (added) _version.update { it + 1 }
        }
    }

    fun fetchedAt(
        key: String,
        owner: String = DEFAULT_OWNER,
    ): Long? {
        val at = timestamps[storageKey(owner, key)] ?: return null
        if (at <= 0L || at > System.currentTimeMillis()) return null
        return at
    }

    fun ageMs(
        key: String,
        owner: String = DEFAULT_OWNER,
    ): Long? {
        val at = fetchedAt(key, owner) ?: return null
        return (System.currentTimeMillis() - at).takeIf { it >= 0L }
    }

    fun isFresh(
        key: String,
        ttlMs: Long,
        owner: String = DEFAULT_OWNER,
    ): Boolean {
        val age = ageMs(key, owner) ?: return false
        return ttlMs == Long.MAX_VALUE || age < ttlMs
    }

    fun markFetched(
        key: String,
        owner: String = DEFAULT_OWNER,
    ) {
        timestamps[storageKey(owner, key)] = System.currentTimeMillis()
        scheduleSave()
        _version.update { it + 1 }
    }

    fun forget(
        key: String,
        owner: String = DEFAULT_OWNER,
    ) {
        if (timestamps.remove(storageKey(owner, key)) != null) {
            scheduleSave()
        }
        _version.update { it + 1 }
    }

    fun forgetPrefix(
        prefix: String,
        owner: String = DEFAULT_OWNER,
    ) {
        val fullPrefix = storageKey(owner, prefix)
        var changed = false
        for (k in timestamps.keys) {
            if (k.startsWith(fullPrefix) && timestamps.remove(k) != null) {
                changed = true
            }
        }
        if (changed) {
            scheduleSave()
            _version.update { it + 1 }
        }
    }

    fun forgetOwner(owner: String) {
        forgetPrefix("", owner)
    }

    fun trim() {
        val f = file
        f?.parentFile?.listFiles()?.forEach {
            if (it.isFile && it.name.startsWith(CACHE_FILE) && it.name.endsWith(".tmp")) it.delete()
        }
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        var changed = false
        for ((k, v) in timestamps) {
            if (v <= 0L || v < cutoff) {
                if (timestamps.remove(k) != null) changed = true
            }
        }
        if (changed) scheduleSave()
    }

    fun forgetAll() {
        synchronized(saveLock) {
            saving?.cancel()
            saving = null
            generation++
            timestamps.clear()
            file?.delete()
        }
        _version.update { it + 1 }
    }

    private fun scheduleSave() {
        val f = file ?: return
        val gen =
            synchronized(saveLock) {
                saving?.cancel()
                generation
            }
        val job =
            AppScope.io.launch {
                delay(SAVE_DELAY_MS)
                val snapshot = HashMap(timestamps)
                val _ = runCatching {
                    synchronized(saveLock) {
                        if (gen != generation) return@synchronized
                        f.parentFile?.mkdirs()
                        val tmp = File(f.parentFile, "$CACHE_FILE.tmp")
                        tmp.writeText(gson.toJson(snapshot))
                        if (!tmp.renameTo(f)) {
                            f.delete()
                            if (!tmp.renameTo(f)) {
                                tmp.delete()
                                throw IOException("Could not replace $f")
                            }
                        }
                    }
                }
            }
        synchronized(saveLock) {
            if (gen == generation) saving = job else job.cancel()
        }
    }

    private fun storageKey(
        owner: String,
        key: String,
    ): String = "$owner/$key"
}

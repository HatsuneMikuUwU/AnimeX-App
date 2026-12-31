package com.uwu.animex.data.user

import android.content.Context
import com.google.gson.Gson
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.data.model.MovieArtworkPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

object ArtworkGalleryCache {
    private val gson = Gson()
    private val tmpSeq = AtomicLong()

    private const val MAX_MEM_ENTRIES = 60
    private const val MAX_DISK_FILES = 300
    private val MAX_DISK_AGE_MS = TimeUnit.DAYS.toMillis(30)

    private class Entry(
        val value: MovieArtworkPage,
        val savedAt: Long,
    ) {
        val fresh: Boolean
            get() = System.currentTimeMillis() - savedAt < CachePolicy.ttlMs(CacheKind.STABLE)
    }

    private val mem =
        object : LinkedHashMap<String, Entry>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > MAX_MEM_ENTRIES
        }

    @Volatile
    private var dir: File? = null

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        dir = File(context.applicationContext.cacheDir, "${AppCache.ANIMEIN_CACHE_DIR}/artwork_gallery").also { it.mkdirs() }
    }

    fun key(
        listKey: String,
        movieId: String,
        sort: String,
        page: Int,
        userId: String?,
    ): String {
        val uid = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "${listKey}_${movieId}_${sort}_${page.coerceAtLeast(0)}_$uid"
    }

    private fun fileFor(cacheKey: String): File? {
        val d = dir ?: return null
        if (!d.exists()) d.mkdirs()
        val safe = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(140)
        return File(d, "$safe.json")
    }

    suspend fun get(cacheKey: String): MovieArtworkPage? {
        synchronized(mem) {
            val e = mem[cacheKey]
            if (e != null) {
                if (e.fresh) return e.value
                mem.remove(cacheKey)
            }
        }
        return withContext(Dispatchers.IO) {
            val f = fileFor(cacheKey)?.takeIf { it.isFile } ?: return@withContext null
            val age = System.currentTimeMillis() - f.lastModified()
            if (age >= CachePolicy.ttlMs(CacheKind.STABLE)) return@withContext null
            val parsed = runCatching { gson.fromJson(f.readText(), MovieArtworkPage::class.java) }.getOrNull()
            if (parsed == null) {
                f.delete()
                return@withContext null
            }
            synchronized(mem) { mem[cacheKey] = Entry(parsed, f.lastModified()) }
            parsed
        }
    }

    suspend fun put(
        cacheKey: String,
        page: MovieArtworkPage,
    ) {
        val now = System.currentTimeMillis()
        synchronized(mem) { mem[cacheKey] = Entry(page, now) }
        withContext(Dispatchers.IO) {
            val f = fileFor(cacheKey) ?: return@withContext
            runCatching {
                f.parentFile?.mkdirs()
                val tmp = File(f.parentFile, "${f.name}.${tmpSeq.incrementAndGet()}.tmp")
                tmp.writeText(gson.toJson(page))
                if (!tmp.renameTo(f)) {
                    f.delete()
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            }
        }
    }

    fun invalidateMovie(
        listKey: String,
        movieId: String,
    ) {
        val prefix = "${listKey}_${movieId}_"
        synchronized(mem) {
            mem.keys.removeAll { it.startsWith(prefix) }
        }
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { f ->
                if (f.name.startsWith(safePrefix)) f.delete()
            }
        }
    }

    fun invalidateKind(listKey: String) {
        val prefix = "${listKey}_"
        synchronized(mem) {
            mem.keys.removeAll { it.startsWith(prefix) }
        }
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { f ->
                if (f.name.startsWith(safePrefix)) f.delete()
            }
        }
    }

    fun trimMemory() {
        synchronized(mem) { mem.clear() }
    }

    fun clearCache() {
        synchronized(mem) { mem.clear() }
        val d = dir ?: return
        AppScope.io.launch {
            d.listFiles()?.forEach { it.delete() }
        }
    }

    fun trim() {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        val now = System.currentTimeMillis()
        val alive = ArrayList<File>(files.size)
        for (f in files) {
            if (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_DISK_AGE_MS) {
                f.delete()
            } else {
                alive += f
            }
        }
        if (alive.size <= MAX_DISK_FILES) return
        alive.sortBy { it.lastModified() }
        alive.take(alive.size - MAX_DISK_FILES).forEach { it.delete() }
    }
}

package com.uwu.animex.core.cache

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
object ClipMediaCache {
    const val DIR = "cuplix_media"
    const val INDEX_DB = "cuplix_media_index.db"
    private const val LEGACY_INDEX_DB = "exoplayer_internal.db"
    private const val MAX_BYTES = 256L * 1024 * 1024
    private const val MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000
    private val SQLITE_SUFFIXES = listOf("", "-journal", "-wal", "-shm")

    @Volatile
    private var cache: SimpleCache? = null

    fun get(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: create(context.applicationContext).also { cache = it }
        }

    fun trim(context: Context) {
        val dir = File(context.applicationContext.cacheDir, DIR)
        if (!dir.exists()) return
        val c = get(context)
        val now = System.currentTimeMillis()
        val entries =
            c.keys.toList().map { key ->
                val spans = runCatching { c.getCachedSpans(key) }.getOrNull().orEmpty()
                val lastTouch = spans.maxOfOrNull { it.lastTouchTimestamp } ?: 0L
                val bytes = spans.sumOf { it.length.coerceAtLeast(0L) }
                Triple(key, lastTouch, bytes)
            }
        var total = entries.sumOf { it.third }
        for ((key, lastTouch, bytes) in entries.sortedBy { it.second }) {
            val expired = lastTouch > 0L && now - lastTouch > MAX_AGE_MS
            if (expired || total > MAX_BYTES) {
                val _ = runCatching { c.removeResource(key) }
                total = (total - bytes).coerceAtLeast(0L)
            }
        }
    }

    fun clear(context: Context) {
        val c = get(context)
        c.keys.toList().forEach { key -> val _ = runCatching { c.removeResource(key) } }
    }

    private fun create(app: Context): SimpleCache {
        discardLegacyIndex(app)
        val index = IndexDatabase(app, File(app.cacheDir, INDEX_DB))
        return SimpleCache(
            File(app.cacheDir, DIR),
            LeastRecentlyUsedCacheEvictor(MAX_BYTES),
            index,
        )
    }

    private fun discardLegacyIndex(app: Context) {
        val legacy = app.getDatabasePath(LEGACY_INDEX_DB)
        SQLITE_SUFFIXES.forEach { suffix ->
            runCatching { File(legacy.parentFile, legacy.name + suffix).delete() }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class IndexDatabase(
    context: Context,
    file: File,
) : SQLiteOpenHelper(context.applicationContext, file.path, null, 1),
    DatabaseProvider {
    override fun onCreate(db: SQLiteDatabase) = Unit

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) = Unit
}

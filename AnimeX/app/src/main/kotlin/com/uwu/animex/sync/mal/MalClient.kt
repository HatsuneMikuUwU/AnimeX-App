package com.uwu.animex.sync.mal

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import android.util.LruCache
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.sync.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class MalFetchPolicy {
    CACHE_FIRST,
    NETWORK_FIRST,
    NETWORK_ONLY,
    CACHE_ONLY,
}

/**
 * Shared MAL API v2 client mirroring [com.uwu.animex.sync.anilist.AniListApolloClient]:
 * 1. Memory LRU cache (10 MB)
 * 2. SQLite disk cache (`mal_cache.db`, trimmed to 64 MB in maintenance)
 * 3. Single-flight request coalescing for identical concurrent GET calls
 * 4. Automatic 429 Retry-After backoff (up to 2 retries)
 *
 * All network calls flow through [NetworkModule.client] (inheriting DoH, connection pooling,
 * and [com.uwu.animex.core.network.HostRateLimiterInterceptor]).
 */
object MalClient {
    private const val TAG = "MalClient"
    private const val MEMORY_CACHE_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_DISK_CACHE_BYTES = 16L * 1024 * 1024 // 16 MB
    private const val TRIM_FACTOR = 0.1f
    const val CACHE_DB_NAME = "mal_cache.db"
    private val SQLITE_SUFFIXES = listOf("", "-journal", "-wal", "-shm")
    const val DEFAULT_MAX_AGE_MS = 24L * 60 * 60 * 1000 // 1 day
    const val PUBLIC_INFO_MAX_AGE_MS = 30L * 60 * 1000 // 30 min

    private data class CacheEntry(
        val body: String,
        val savedAt: Long,
    )

    private val memoryCache =
        object : LruCache<String, CacheEntry>(MEMORY_CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: CacheEntry,
            ): Int = (value.body.length.toLong() * 2L + 64L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }

    private val coalescer = MalRequestCoalescer()
    private val dbLock = Any()

    @Volatile
    private var dbHelper: MalCacheDbHelper? = null

    val http by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun init(context: Context) {
        if (dbHelper != null) return
        synchronized(dbLock) {
            if (dbHelper != null) return
            val app = context.applicationContext
            discardLegacyCache(app)
            dbHelper = MalCacheDbHelper(app)
        }
    }

    suspend fun get(
        url: String,
        token: String? = null,
        clientId: String? = null,
        fetchPolicy: MalFetchPolicy = MalFetchPolicy.NETWORK_FIRST,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
    ): String =
        withContext(Dispatchers.IO) {
            val cacheKey = buildCacheKey(url, token, clientId)
            val isAuthenticated = !token.isNullOrBlank()

            if (fetchPolicy == MalFetchPolicy.CACHE_FIRST || fetchPolicy == MalFetchPolicy.CACHE_ONLY) {
                readFresh(cacheKey, maxAgeMs)?.let { return@withContext it }
                if (fetchPolicy == MalFetchPolicy.CACHE_ONLY) {
                    throw IllegalStateException(AppStrings.get(R.string.str_mal_profile_not_loaded_yet))
                }
            }

            try {
                val body =
                    coalescer.coalesce(cacheKey) {
                        executeGetWithRetry(url, token, clientId)
                    }
                writeCache(cacheKey, body, isAuthenticated)
                body
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (fetchPolicy == MalFetchPolicy.NETWORK_FIRST || fetchPolicy == MalFetchPolicy.CACHE_FIRST) {
                    if (e !is HttpException || (e.code != 401 && e.code != 403 && e.code != 404)) {
                        readAny(cacheKey)?.let { return@withContext it }
                    }
                }
                throw e
            }
        }

    suspend fun getOrNull(
        url: String,
        token: String? = null,
        clientId: String? = null,
        fetchPolicy: MalFetchPolicy = MalFetchPolicy.CACHE_FIRST,
        maxAgeMs: Long = PUBLIC_INFO_MAX_AGE_MS,
    ): String? =
        try {
            get(url, token = token, clientId = clientId, fetchPolicy = fetchPolicy, maxAgeMs = maxAgeMs)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun mutate(
        url: String,
        method: String,
        token: String?,
        body: RequestBody? = null,
        invalidateSubstrings: List<String> = emptyList(),
    ) {
        withContext(Dispatchers.IO) {
            val bearer =
                token?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException(AppStrings.get(R.string.str_you_are_not_logged_in))
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer $bearer")
                    .method(method, body)
                    .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw HttpException(r.code)
            }
            if (invalidateSubstrings.isNotEmpty()) {
                invalidateMatching(invalidateSubstrings)
            }
        }
    }

    suspend fun maintain() {
        withContext(Dispatchers.IO) {
            try {
                val db = writableDb() ?: return@withContext
                val cutoff = System.currentTimeMillis() - DEFAULT_MAX_AGE_MS
                val expired = db.delete(TABLE, "$COL_SAVED_AT < ?", arrayOf(cutoff.toString()))
                val totalBytes = queryTotalBytes(db)
                if (totalBytes > MAX_DISK_CACHE_BYTES) {
                    val targetBytes = (MAX_DISK_CACHE_BYTES * (1f - TRIM_FACTOR)).toLong()
                    var current = totalBytes
                    val toDelete = ArrayList<String>()
                    db
                        .query(
                            TABLE,
                            arrayOf(COL_KEY, COL_SIZE),
                            null,
                            null,
                            null,
                            null,
                            "$COL_SAVED_AT ASC",
                        ).use { cursor ->
                            while (cursor.moveToNext() && current > targetBytes) {
                                toDelete.add(cursor.getString(0))
                                current -= cursor.getLong(1)
                            }
                        }
                    if (toDelete.isNotEmpty()) {
                        db.beginTransaction()
                        try {
                            for (k in toDelete) {
                                db.delete(TABLE, "$COL_KEY = ?", arrayOf(k))
                                memoryCache.remove(k)
                            }
                            db.setTransactionSuccessful()
                        } finally {
                            db.endTransaction()
                        }
                    }
                }
                Log.d(TAG, "MAL cache GC expired=$expired remainingBytes=${queryTotalBytes(db)}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "MAL cache maintenance failed", e)
            }
        }
    }

    suspend fun clearCache() {
        withContext(Dispatchers.IO) {
            memoryCache.evictAll()
            try {
                writableDb()?.delete(TABLE, null, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "MAL cache clear failed", e)
            }
        }
    }

    suspend fun clearAuthenticatedCache() {
        withContext(Dispatchers.IO) {
            val snap = memoryCache.snapshot()
            for (k in snap.keys) {
                if (k.startsWith("auth:")) memoryCache.remove(k)
            }
            try {
                writableDb()?.delete(TABLE, "$COL_IS_AUTH = 1", null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "MAL auth cache clear failed", e)
            }
        }
    }

    private suspend fun executeGetWithRetry(
        url: String,
        token: String?,
        clientId: String?,
    ): String {
        val builder =
            Request
                .Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        } else if (!clientId.isNullOrBlank()) {
            builder.header("X-MAL-CLIENT-ID", clientId)
        } else {
            throw IllegalStateException(AppStrings.get(R.string.str_you_are_not_logged_in))
        }
        val request = builder.build()

        for (attempt in 0..2) {
            var retryAfterSec: Long? = null
            val result =
                http.newCall(request).execute().use { r ->
                    val text = r.body.string()
                    if (r.code == 429 && attempt < 2) {
                        retryAfterSec = (r.header("Retry-After")?.trim()?.toLongOrNull() ?: 2L).coerceIn(1L, 15L)
                        null
                    } else if (!r.isSuccessful) {
                        throw HttpException(r.code)
                    } else {
                        text
                    }
                }
            if (result != null) return result
            delay((retryAfterSec ?: 2L) * 1_000L)
        }
        throw HttpException(429)
    }

    private fun buildCacheKey(
        url: String,
        token: String?,
        clientId: String?,
    ): String =
        when {
            !token.isNullOrBlank() -> "auth:${token.hashCode()}:$url"
            !clientId.isNullOrBlank() -> "pub:$url"
            else -> "anon:$url"
        }

    private fun readFresh(
        key: String,
        maxAgeMs: Long,
    ): String? {
        val now = System.currentTimeMillis()
        memoryCache.get(key)?.let { entry ->
            if (now - entry.savedAt <= maxAgeMs) return entry.body
        }
        val diskEntry = readDisk(key) ?: return null
        memoryCache.put(key, diskEntry)
        return if (now - diskEntry.savedAt <= maxAgeMs) diskEntry.body else null
    }

    private fun readAny(key: String): String? {
        memoryCache.get(key)?.let { return it.body }
        val diskEntry = readDisk(key) ?: return null
        memoryCache.put(key, diskEntry)
        return diskEntry.body
    }

    private fun readDisk(key: String): CacheEntry? =
        try {
            val db = readableDb() ?: return null
            db
                .query(
                    TABLE,
                    arrayOf(COL_BODY, COL_SAVED_AT),
                    "$COL_KEY = ?",
                    arrayOf(key),
                    null,
                    null,
                    null,
                    "1",
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        CacheEntry(body = cursor.getString(0), savedAt = cursor.getLong(1))
                    } else {
                        null
                    }
                }
        } catch (_: Exception) {
            null
        }

    private fun writeCache(
        key: String,
        body: String,
        isAuthenticated: Boolean,
    ) {
        val now = System.currentTimeMillis()
        memoryCache.put(key, CacheEntry(body, now))
        try {
            val db = writableDb() ?: return
            val values =
                ContentValues().apply {
                    put(COL_KEY, key)
                    put(COL_BODY, body)
                    put(COL_SAVED_AT, now)
                    put(COL_SIZE, body.toByteArray(Charsets.UTF_8).size.toLong())
                    put(COL_IS_AUTH, if (isAuthenticated) 1 else 0)
                }
            db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } catch (e: Exception) {
            Log.w(TAG, "MAL cache write failed", e)
        }
    }

    private fun invalidateMatching(substrings: List<String>) {
        val snap = memoryCache.snapshot()
        for (k in snap.keys) {
            if (substrings.any { k.contains(it) }) {
                memoryCache.remove(k)
            }
        }
        try {
            val db = writableDb() ?: return
            for (sub in substrings) {
                db.delete(TABLE, "$COL_KEY LIKE ?", arrayOf("%$sub%"))
            }
        } catch (e: Exception) {
            Log.w(TAG, "MAL cache invalidation failed", e)
        }
    }

    private fun queryTotalBytes(db: SQLiteDatabase): Long =
        db.rawQuery("SELECT COALESCE(SUM($COL_SIZE), 0) FROM $TABLE", null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }

    private fun readableDb(): SQLiteDatabase? = runCatching { dbHelper?.readableDatabase }.getOrNull()

    private fun writableDb(): SQLiteDatabase? = runCatching { dbHelper?.writableDatabase }.getOrNull()

    private const val TABLE = "mal_responses"
    private const val COL_KEY = "cache_key"
    private const val COL_BODY = "body"
    private const val COL_SAVED_AT = "saved_at"
    private const val COL_SIZE = "size_bytes"
    private const val COL_IS_AUTH = "is_auth"

    private fun discardLegacyCache(app: Context) {
        val legacy = app.getDatabasePath(CACHE_DB_NAME)
        SQLITE_SUFFIXES.forEach { suffix ->
            runCatching { java.io.File(legacy.parentFile, legacy.name + suffix).delete() }
        }
    }

    private class MalCacheDbHelper(
        context: Context,
    ) : SQLiteOpenHelper(
            context.applicationContext,
            java.io.File(context.applicationContext.cacheDir, CACHE_DB_NAME).path,
            null,
            1,
        ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE (
                    $COL_KEY TEXT PRIMARY KEY,
                    $COL_BODY TEXT NOT NULL,
                    $COL_SAVED_AT INTEGER NOT NULL,
                    $COL_SIZE INTEGER NOT NULL,
                    $COL_IS_AUTH INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_mal_saved_at ON $TABLE($COL_SAVED_AT)")
        }

        override fun onUpgrade(
            db: SQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) {
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            onCreate(db)
        }
    }
}

/**
 * Collapses identical concurrent MAL GET requests into a single network call.
 * Keyed by auth scope + URL so authenticated and public requests never collide.
 */
private class MalRequestCoalescer {
    private val inflight = ConcurrentHashMap<String, CompletableDeferred<String>>()

    suspend fun coalesce(
        key: String,
        block: suspend () -> String,
    ): String {
        inflight[key]?.let { return it.await() }
        val created = CompletableDeferred<String>()
        val racer = inflight.putIfAbsent(key, created)
        if (racer != null) return racer.await()
        return try {
            val result = block()
            created.complete(result)
            result
        } catch (t: Throwable) {
            created.completeExceptionally(t)
            throw t
        } finally {
            inflight.remove(key, created)
        }
    }
}

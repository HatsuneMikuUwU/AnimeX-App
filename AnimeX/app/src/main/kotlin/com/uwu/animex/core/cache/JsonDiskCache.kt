package com.uwu.animex.core.cache

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.reflect.Type
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

class JsonDiskCache(
    private val dirName: String,
    private val maxFiles: Int = 1024,
    private val gson: Gson = Gson(),
) {
    @Volatile
    private var dir: File? = null
    private val tmpSeq = AtomicLong(0L)

    fun init(context: Context) {
        val target = File(context.applicationContext.cacheDir, dirName)
        if (!target.exists()) target.mkdirs()
        dir = target
    }

    private fun fileFor(key: String): File? {
        val base = dir ?: return null
        if (!base.exists()) base.mkdirs()
        return File(base, "${sha256Hex(key)}.json")
    }

    fun isFresh(
        key: String,
        ttlMs: Long,
    ): Boolean {
        val f = fileFor(key)?.takeIf { it.isFile } ?: return false
        return ttlMs == Long.MAX_VALUE || System.currentTimeMillis() - f.lastModified() < ttlMs
    }

    fun <T> peek(
        key: String,
        type: Type,
        ttlMs: Long,
    ): T? {
        val f = fileFor(key)?.takeIf { it.isFile } ?: return null
        if (ttlMs != Long.MAX_VALUE && System.currentTimeMillis() - f.lastModified() >= ttlMs) {
            val _ = runCatching { f.delete() }
            return null
        }
        return runCatching { gson.fromJson<T>(f.readText(), type) }.getOrNull()
    }

    fun <T> peekAny(
        key: String,
        type: Type,
        maxAgeMs: Long = Long.MAX_VALUE,
    ): T? {
        val f = fileFor(key)?.takeIf { it.isFile } ?: return null
        if (maxAgeMs != Long.MAX_VALUE && System.currentTimeMillis() - f.lastModified() >= maxAgeMs) {
            return null
        }
        return runCatching { gson.fromJson<T>(f.readText(), type) }.getOrNull()
    }

    suspend fun <T> read(
        key: String,
        type: Type,
        ttlMs: Long,
    ): T? =
        withContext(Dispatchers.IO) {
            val f = fileFor(key)?.takeIf { it.isFile } ?: return@withContext null
            if (ttlMs != Long.MAX_VALUE && System.currentTimeMillis() - f.lastModified() >= ttlMs) {
                f.delete()
                return@withContext null
            }
            runCatching { gson.fromJson<T>(f.readText(), type) }.getOrNull()
                ?: run {
                    f.delete()
                    null
                }
        }

    suspend fun <T> readAny(
        key: String,
        type: Type,
        maxAgeMs: Long = Long.MAX_VALUE,
    ): T? =
        withContext(Dispatchers.IO) {
            val f = fileFor(key)?.takeIf { it.isFile } ?: return@withContext null
            if (maxAgeMs != Long.MAX_VALUE && System.currentTimeMillis() - f.lastModified() >= maxAgeMs) {
                return@withContext null
            }
            runCatching { gson.fromJson<T>(f.readText(), type) }.getOrNull()
        }

    suspend fun write(
        key: String,
        value: Any,
    ) = withContext(Dispatchers.IO) {
        val f = fileFor(key) ?: return@withContext
        val _ = runCatching {
            val tmp = File(f.parentFile, "${f.name}.${tmpSeq.incrementAndGet()}.tmp")
            tmp.writeText(gson.toJson(value))
            if (!tmp.renameTo(f)) {
                f.delete()
                if (!tmp.renameTo(f)) tmp.delete()
            }
        }
    }

    fun remove(key: String) {
        val _ = runCatching { fileFor(key)?.delete() }
    }

    fun trim(maxAgeMs: Long) {
        val base = dir ?: return
        val files = base.listFiles()?.filter { it.isFile } ?: return
        val now = System.currentTimeMillis()
        val kept = ArrayList<File>(files.size)
        for (f in files) {
            if (f.name.endsWith(".tmp") || (maxAgeMs != Long.MAX_VALUE && now - f.lastModified() >= maxAgeMs)) {
                f.delete()
            } else {
                kept.add(f)
            }
        }
        if (kept.size > maxFiles) {
            kept.sortBy { it.lastModified() }
            for (i in 0 until kept.size - maxFiles) {
                kept[i].delete()
            }
        }
    }

    fun clear() {
        val base = dir ?: return
        val _ = runCatching { base.listFiles()?.forEach { it.delete() } }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(HEX[(b.toInt() ushr 4) and 0x0F])
            sb.append(HEX[b.toInt() and 0x0F])
        }
        return sb.toString()
    }

    private companion object {
        const val HEX = "0123456789abcdef"
    }
}

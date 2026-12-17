package com.uwu.animex.core.cache

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Persistent per-account freshness timestamps (inspired by AniSync's FreshnessStore).
 * Survives process death so revisits and restarts skip redundant network calls while
 * the actual payloads stay in JsonDiskCache / Room / memory caches.
 */
object FreshnessStore {
    private const val PREF_FILE = "animex_freshness"
    private const val DEFAULT_OWNER = "0"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
    }

    fun fetchedAt(
        key: String,
        owner: String = DEFAULT_OWNER,
    ): Long? {
        val p = prefs ?: return null
        val fullKey = storageKey(owner, key)
        if (!p.contains(fullKey)) return null
        val at = p.getLong(fullKey, -1L)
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
        prefs?.edit()?.putLong(storageKey(owner, key), System.currentTimeMillis())?.apply()
        _version.update { it + 1 }
    }

    fun forget(
        key: String,
        owner: String = DEFAULT_OWNER,
    ) {
        prefs?.edit()?.remove(storageKey(owner, key))?.apply()
        _version.update { it + 1 }
    }

    fun forgetPrefix(
        prefix: String,
        owner: String = DEFAULT_OWNER,
    ) {
        val p = prefs ?: return
        val fullPrefix = storageKey(owner, prefix)
        val editor = p.edit()
        var changed = false
        for (k in p.all.keys) {
            if (k.startsWith(fullPrefix)) {
                editor.remove(k)
                changed = true
            }
        }
        if (changed) {
            editor.apply()
            _version.update { it + 1 }
        }
    }

    fun forgetOwner(owner: String) {
        forgetPrefix("", owner)
    }

    fun forgetAll() {
        prefs?.edit()?.clear()?.apply()
        _version.update { it + 1 }
    }

    private fun storageKey(
        owner: String,
        key: String,
    ): String = "$owner/$key"
}

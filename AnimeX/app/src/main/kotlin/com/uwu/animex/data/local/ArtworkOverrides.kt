package com.uwu.animex.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ClearLogoMode(
    val code: String,
) {
    OFF("off"),
    JA("ja"),
    EN("en"),
    ;

    val isEnabled: Boolean get() = this != OFF

    companion object {
        fun fromCode(code: String?): ClearLogoMode =
            when (code?.trim()?.lowercase()) {
                JA.code -> JA
                EN.code -> EN
                else -> OFF
            }
    }
}

data class ArtworkOverride(
    val poster: String? = null,
    val cover: String? = null,
    val logoMode: String? = null,
) {
    val clearLogoMode: ClearLogoMode
        get() = ClearLogoMode.fromCode(logoMode)
}

object ArtworkOverrides {
    private var prefs: SharedPreferences? = null
    private val lock = Any()

    private val _overrides = MutableStateFlow<Map<String, ArtworkOverride>>(emptyMap())
    val overrides: StateFlow<Map<String, ArtworkOverride>> = _overrides.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PrefKeys.Artwork.FILE, Context.MODE_PRIVATE)
        prefs = sp
        _overrides.value = decode(sp.getString(PrefKeys.Artwork.ITEMS, null))
    }

    fun logoModeFor(movieId: String?): ClearLogoMode {
        val id = movieId?.trim()?.takeIf { it.isNotEmpty() } ?: return ClearLogoMode.OFF
        return _overrides.value[id]?.clearLogoMode ?: ClearLogoMode.OFF
    }

    fun setLogoMode(
        movieId: String,
        mode: ClearLogoMode,
    ) {
        val id = movieId.trim().takeIf { it.isNotEmpty() } ?: return
        val stored = mode.code.takeIf { mode != ClearLogoMode.OFF }
        update(id) { prev -> prev.copy(logoMode = stored) }
    }

    fun posterFor(movieId: String?): String? {
        val id = movieId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return _overrides.value[id]?.poster?.takeIf { it.isNotBlank() }
    }

    fun setPoster(
        movieId: String,
        url: String?,
    ) {
        val id = movieId.trim().takeIf { it.isNotEmpty() } ?: return
        val clean = url?.trim()?.takeIf { it.isNotEmpty() }
        update(id) { prev -> prev.copy(poster = clean) }
    }

    fun setCover(
        movieId: String,
        url: String?,
    ) {
        val id = movieId.trim().takeIf { it.isNotEmpty() } ?: return
        val clean = url?.trim()?.takeIf { it.isNotEmpty() }
        update(id) { prev -> prev.copy(cover = clean) }
    }

    fun clearPoster(movieId: String) = setPoster(movieId, null)

    fun clearCover(movieId: String) = setCover(movieId, null)

    private fun update(
        movieId: String,
        transform: (ArtworkOverride) -> ArtworkOverride,
    ) {
        synchronized(lock) {
            val next = LinkedHashMap(_overrides.value)
            val updated = transform(next[movieId] ?: ArtworkOverride())
            if (updated.poster.isNullOrBlank() && updated.cover.isNullOrBlank() && updated.logoMode.isNullOrBlank()) {
                next.remove(movieId)
            } else {
                next[movieId] = updated
            }
            _overrides.value = next
            persist(next)
        }
    }

    private fun persist(map: Map<String, ArtworkOverride>) {
        val sp = prefs ?: return
        val encoded = encode(map)
        sp.edit {
            if (encoded == null) {
                remove(PrefKeys.Artwork.ITEMS)
            } else {
                putString(PrefKeys.Artwork.ITEMS, encoded)
            }
        }
    }

    private fun encode(map: Map<String, ArtworkOverride>): String? {
        if (map.isEmpty()) return null
        val root = JsonObject()
        for ((id, entry) in map) {
            val obj = JsonObject()
            entry.poster?.takeIf { it.isNotBlank() }?.let { obj.addProperty("poster", it) }
            entry.cover?.takeIf { it.isNotBlank() }?.let { obj.addProperty("cover", it) }
            entry.logoMode?.takeIf { it.isNotBlank() }?.let { obj.addProperty("logo_mode", it) }
            if (obj.size() > 0) root.add(id, obj)
        }
        return if (root.size() == 0) null else root.toString()
    }

    private fun decode(raw: String?): Map<String, ArtworkOverride> {
        if (raw.isNullOrBlank()) return emptyMap()
        val root =
            runCatching { JsonParser.parseString(raw) }
                .getOrNull()
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: return emptyMap()
        val out = LinkedHashMap<String, ArtworkOverride>(root.size())
        for ((id, elem) in root.entrySet()) {
            val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val poster =
                obj
                    .get("poster")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            val cover =
                obj
                    .get("cover")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            val logoMode =
                obj
                    .get("logo_mode")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            if (poster != null || cover != null || logoMode != null) {
                out[id] = ArtworkOverride(poster = poster, cover = cover, logoMode = logoMode)
            }
        }
        return out
    }
}

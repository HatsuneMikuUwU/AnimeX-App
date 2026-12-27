package com.uwu.animex.data.local

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import androidx.annotation.StringRes
import com.uwu.animex.R
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class AppLanguage(
    val tag: String,
) {
    SYSTEM(""),
    ENGLISH("en"),
    INDONESIAN("id"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val normalized = tag?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (normalized.isEmpty()) return SYSTEM
            val primary = normalized.substringBefore('-').substringBefore('_')
            return when (primary) {
                "en" -> ENGLISH
                "id", "in" -> INDONESIAN
                else -> SYSTEM
            }
        }

        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

object AppLanguagePrefs {
    private val systemDefaultLocale: Locale = Locale.getDefault()

    @Volatile
    private var appContext: Context? = null

    private val _language = MutableStateFlow(AppLanguage.SYSTEM)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _autoTranslate = MutableStateFlow(false)
    val autoTranslate: StateFlow<Boolean> = _autoTranslate.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext ?: context
        _autoTranslate.value = readAutoTranslate(context)
        syncFromSystem(context)
    }

    fun syncFromSystem(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext ?: context
        }
        val resolved =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
                val first = if (locales == null || locales.isEmpty) null else locales.get(0)?.toLanguageTag()
                AppLanguage.fromTag(first).also { savePref(context, it, commit = false) }
            } else {
                readPref(context)
            }
        _language.value = resolved
    }

    fun localizedContext(): Context? {
        val base = appContext ?: return null
        val selected = _language.value
        if (selected == AppLanguage.SYSTEM) return base
        val locale = Locale.forLanguageTag(selected.tag)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val selected = readPref(base)
        _language.value = selected
        if (selected == AppLanguage.SYSTEM) {
            Locale.setDefault(systemDefaultLocale)
            return base
        }
        val locale = Locale.forLanguageTag(selected.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun set(
        context: Context,
        language: AppLanguage,
    ) {
        if (_language.value == language) return
        _language.value = language
        savePref(context, language, commit = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales =
                if (language == AppLanguage.SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.tag)
                }
            context.getSystemService(LocaleManager::class.java)?.applicationLocales = locales
        } else {
            val localized = wrapContext(context.applicationContext ?: context)
            AppNotifier.createChannels(localized)
            val activity = context.findActivity()
            if (activity != null) {
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    activity.recreate()
                } else {
                    Handler(Looper.getMainLooper()).post { activity.recreate() }
                }
            }
        }
    }

    fun setAutoTranslate(
        context: Context,
        enabled: Boolean,
    ) {
        if (_autoTranslate.value == enabled) return
        _autoTranslate.value = enabled
        (context.applicationContext ?: context)
            .getSharedPreferences(PrefKeys.Language.FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PrefKeys.Language.AUTO_TRANSLATE, enabled)
            .apply()
    }

    private fun readAutoTranslate(context: Context): Boolean {
        val prefs =
            (context.applicationContext ?: context)
                .getSharedPreferences(PrefKeys.Language.FILE, Context.MODE_PRIVATE)
        return prefs.getBoolean(PrefKeys.Language.AUTO_TRANSLATE, false)
    }

    private fun readPref(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PrefKeys.Language.FILE, Context.MODE_PRIVATE)
        val raw = prefs.getString(PrefKeys.Language.CODE, null)
        return AppLanguage.fromName(raw)
    }

    private fun savePref(
        context: Context,
        language: AppLanguage,
        commit: Boolean,
    ) {
        val editor =
            (context.applicationContext ?: context)
                .getSharedPreferences(PrefKeys.Language.FILE, Context.MODE_PRIVATE)
                .edit()
                .putString(PrefKeys.Language.CODE, language.name)
        if (commit) editor.commit() else editor.apply()
    }

    private tailrec fun Context.findActivity(): Activity? =
        when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }
}

object AppStrings {
    fun get(
        @StringRes resId: Int,
        vararg args: Any,
    ): String {
        val ctx = AppLanguagePrefs.localizedContext() ?: return ""
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    fun airingStatus(raw: String): String = airingStatus(raw, ::get)

    internal fun airingStatus(
        raw: String,
        resolve: (Int) -> String,
    ): String {
        val s = raw.lowercase(Locale.ROOT).trim()
        return when {
            s.contains("ongoing") || s.contains("airing") || s.contains("sedang tayang") ->
                resolve(R.string.str_status_ongoing).ifBlank { raw }
            s.contains("finish") ||
                s.contains("complete") ||
                s.contains("ended") ||
                s.contains("selesai") ||
                s.contains("tamat") ||
                s == "done" ->
                resolve(R.string.str_status_finished).ifBlank { raw }
            s.contains("upcoming") ||
                s.contains("waiting") ||
                s.contains("not yet") ||
                s.contains("belum") ||
                s.contains("akan datang") ||
                s == "tba" ||
                s.contains("soon") ->
                resolve(R.string.str_status_upcoming).ifBlank { raw }
            else -> raw
        }
    }

    fun dayName(raw: String): String = dayName(raw, ::get)

    internal fun dayName(
        raw: String,
        resolve: (Int) -> String,
    ): String {
        val res =
            when (raw.lowercase(Locale.ROOT).trim()) {
                "senin", "monday" -> R.string.str_monday
                "selasa", "tuesday" -> R.string.str_tuesday
                "rabu", "wednesday" -> R.string.str_wednesday
                "kamis", "thursday" -> R.string.str_thursday
                "jumat", "jum'at", "friday" -> R.string.str_friday
                "sabtu", "saturday" -> R.string.str_saturday
                "minggu", "sunday" -> R.string.str_sunday
                "random", "acak" -> R.string.str_random
                else -> return raw
            }
        return resolve(res).ifBlank { raw }.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
    }

    private val SCHEDULE_UNIT_RE = Regex("(\\d+)\\s*([hjmd])\\b", RegexOption.IGNORE_CASE)

    fun scheduleTime(raw: String): String = scheduleTime(raw, ::get)

    internal fun scheduleTime(
        raw: String,
        resolve: (Int) -> String,
    ): String {
        val trimmed = raw.trim()
        if (trimmed.contains("new", ignoreCase = true)) {
            return resolve(R.string.str_schedule_new_badge).ifBlank { trimmed }
        }
        return SCHEDULE_UNIT_RE.replace(trimmed) { m ->
            val num = m.groupValues[1]
            val unit =
                when (m.groupValues[2].lowercase(Locale.ROOT)) {
                    "h" -> resolve(R.string.str_unit_day_short).ifBlank { "h" }
                    "j" -> resolve(R.string.str_unit_hour_short).ifBlank { "j" }
                    "m" -> resolve(R.string.str_unit_min_short).ifBlank { "m" }
                    "d" -> resolve(R.string.str_unit_sec_short).ifBlank { "d" }
                    else -> m.groupValues[2]
                }
            "$num$unit"
        }
    }

    fun animeType(raw: String): String = animeType(raw, ::get)

    internal fun animeType(
        raw: String,
        resolve: (Int) -> String,
    ): String =
        when (raw.lowercase(Locale.ROOT).trim()) {
            "movie", "film" -> resolve(R.string.str_type_movie).ifBlank { raw }
            "series", "serial" -> resolve(R.string.str_type_series).ifBlank { raw }
            "special", "spesial" -> resolve(R.string.str_type_special).ifBlank { raw }
            "live action", "live-action", "live_action" -> "Live Action"
            else -> raw
        }

    fun animeSeason(raw: String): String = animeSeason(raw, ::get)

    internal fun animeSeason(
        raw: String,
        resolve: (Int) -> String,
    ): String {
        var out = raw
        val pairs =
            listOf(
                Regex("\\bspring\\b", RegexOption.IGNORE_CASE) to R.string.str_season_spring,
                Regex("\\bsummer\\b", RegexOption.IGNORE_CASE) to R.string.str_season_summer,
                Regex("\\b(?:fall|autumn)\\b", RegexOption.IGNORE_CASE) to R.string.str_season_fall,
                Regex("\\bwinter\\b", RegexOption.IGNORE_CASE) to R.string.str_season_winter,
                Regex("\\bseason\\b", RegexOption.IGNORE_CASE) to R.string.str_season,
            )
        for ((rx, resId) in pairs) {
            val replacement = resolve(resId)
            if (replacement.isNotBlank() && rx.containsMatchIn(out)) {
                out = rx.replace(out, replacement)
            }
        }
        return out
    }

    private val DUR_HR_RE = Regex("\\b(?:hrs?|hours?|jam)\\b", RegexOption.IGNORE_CASE)
    private val DUR_MIN_RE = Regex("\\b(?:mins?|minutes?|menit|mnt)\\b", RegexOption.IGNORE_CASE)

    fun animeDuration(raw: String): String = animeDuration(raw, ::get)

    internal fun animeDuration(
        raw: String,
        resolve: (Int) -> String,
    ): String {
        val hr = resolve(R.string.str_unit_hr_word).ifBlank { "hr" }
        val min = resolve(R.string.str_unit_min_word).ifBlank { "min" }
        return DUR_MIN_RE.replace(DUR_HR_RE.replace(raw, hr), min)
    }
}

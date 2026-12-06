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

    fun init(context: Context) {
        appContext = context.applicationContext ?: context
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
}

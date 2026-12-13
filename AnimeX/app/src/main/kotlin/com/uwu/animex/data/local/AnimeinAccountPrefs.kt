package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AnimeinAccountPrefs {
    private lateinit var appContext: Context

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val sp = appContext.getSharedPreferences(PrefKeys.AnimeinAccount.FILE, Context.MODE_PRIVATE)
        if (sp.contains(PrefKeys.AnimeinAccount.ENABLED)) {
            _enabled.value = sp.getBoolean(PrefKeys.AnimeinAccount.ENABLED, true)
        } else {
            val legacy = appContext.getSharedPreferences(PrefKeys.AnimeinAccount.LEGACY_FILE, Context.MODE_PRIVATE)
            val value = legacy.getBoolean(PrefKeys.AnimeinAccount.ENABLED, true)
            _enabled.value = value
            if (legacy.contains(PrefKeys.AnimeinAccount.ENABLED)) {
                sp.edit().putBoolean(PrefKeys.AnimeinAccount.ENABLED, value).apply()
            }
        }
    }

    fun setEnabled(value: Boolean) {
        _enabled.value = value
        if (!::appContext.isInitialized) return
        appContext
            .getSharedPreferences(PrefKeys.AnimeinAccount.FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PrefKeys.AnimeinAccount.ENABLED, value)
            .apply()
    }
}

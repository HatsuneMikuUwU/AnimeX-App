package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object QuotePrefs {
    private lateinit var appContext: Context

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val sp = appContext.getSharedPreferences(PrefKeys.Quotes.FILE, Context.MODE_PRIVATE)
        _enabled.value = sp.getBoolean(PrefKeys.Quotes.ENABLED, true)
    }

    fun setEnabled(value: Boolean) {
        _enabled.value = value
        if (!::appContext.isInitialized) return
        appContext
            .getSharedPreferences(PrefKeys.Quotes.FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PrefKeys.Quotes.ENABLED, value)
            .apply()
    }
}

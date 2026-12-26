package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NekopoiPrefs {
    private lateinit var appContext: Context

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val sp = appContext.getSharedPreferences(PrefKeys.Nekopoi.FILE, Context.MODE_PRIVATE)
        _enabled.value = sp.getBoolean(PrefKeys.Nekopoi.ENABLED, false)
    }

    fun setEnabled(value: Boolean) {
        _enabled.value = value
        if (!::appContext.isInitialized) return
        appContext
            .getSharedPreferences(PrefKeys.Nekopoi.FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PrefKeys.Nekopoi.ENABLED, value)
            .apply()
    }
}

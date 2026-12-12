package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.AnimeQuote
import com.uwu.animex.data.api.AnimechanApi
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.QuotePrefs
import com.uwu.animex.data.model.HomeData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel :
    LoadViewModel<HomeData>(
        loader = { force -> Api.home(force) },
        needsRevalidate = { !Api.fetchedThisSession(NativeCore.path(NativeCore.HOME_LIST)) },
        revalidateLoader = { Api.home(force = true) },
    ) {
    private val _quote = MutableStateFlow<AnimeQuote?>(null)
    val quote: StateFlow<AnimeQuote?> = _quote.asStateFlow()

    private val _quoteRefreshing = MutableStateFlow(false)
    val quoteRefreshing: StateFlow<Boolean> = _quoteRefreshing.asStateFlow()

    private var quoteJob: Job? = null

    init {
        if (QuotePrefs.enabled.value) {
            loadQuote(force = false)
        }
    }

    fun ensureQuoteLoaded() {
        if (!QuotePrefs.enabled.value || _quote.value != null) return
        loadQuote(force = false)
    }

    fun refreshQuote() {
        if (!QuotePrefs.enabled.value) return
        loadQuote(force = true)
    }

    private fun loadQuote(force: Boolean) {
        if (force && _quoteRefreshing.value) return
        quoteJob?.cancel()
        quoteJob =
            viewModelScope.launch {
                if (force) _quoteRefreshing.value = true
                try {
                    val result = AnimechanApi.randomQuote(forceRefresh = force)
                    if (result != null) {
                        _quote.value = result
                    }
                } finally {
                    if (force) _quoteRefreshing.value = false
                }
            }
    }
}

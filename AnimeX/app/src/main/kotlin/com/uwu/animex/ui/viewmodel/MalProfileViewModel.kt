package com.uwu.animex.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MalProfileViewModel : ViewModel() {
    val loggedIn = Mal.loggedIn
    val message = Mal.message
    val busy = Mal.busy
    val user = Mal.user
    val history = Mal.history
    val libraryItems = MalLibrary.items
    val libraryRefreshing = MalLibrary.refreshing
    val libraryError = MalLibrary.error

    private val _pullRefreshing = MutableStateFlow(false)
    val pullRefreshing: StateFlow<Boolean> = _pullRefreshing.asStateFlow()

    val libraryLoaded: Boolean
        get() = MalLibrary.loaded

    init {
        viewModelScope.launch {
            Mal.loggedIn.collect { isLoggedIn ->
                if (isLoggedIn) {
                    launch { val _ = runCatching { Mal.refreshUser() } }
                    launch { val _ = runCatching { MalLibrary.refresh(force = MalLibrary.lacksStatsData()) } }
                }
            }
        }
    }

    fun clearMessage() {
        Mal.clearMessage()
    }

    fun startLogin(context: Context) {
        Mal.startLogin(context)
    }

    fun logout() {
        Mal.logout()
    }

    fun refreshAll() {
        if (_pullRefreshing.value) return
        viewModelScope.launch {
            _pullRefreshing.value = true
            try {
                coroutineScope {
                    launch { val _ = runCatching { Mal.refreshUser() } }
                    launch { val _ = runCatching { MalLibrary.refresh(force = true) } }
                    launch { val _ = runCatching { Mal.refreshHistory() } }
                }
            } finally {
                _pullRefreshing.value = false
            }
        }
    }

    fun retryStats() {
        viewModelScope.launch {
            coroutineScope {
                launch { val _ = runCatching { Mal.refreshUser() } }
                launch { val _ = runCatching { MalLibrary.refresh(force = true) } }
            }
        }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            Mal.refreshHistory()
        }
    }

    fun movieIdFor(malId: Int): String? = Mal.movieIdFor(malId)

    fun link(
        movieId: String,
        malId: Int,
    ) {
        Mal.link(movieId, malId)
    }
}

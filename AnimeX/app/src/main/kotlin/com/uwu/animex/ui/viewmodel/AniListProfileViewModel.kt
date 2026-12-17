package com.uwu.animex.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.data.anilist.AniList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AniListProfileViewModel : ViewModel() {
    val loggedIn = AniList.loggedIn
    val user = AniList.user
    val busy = AniList.busy
    val statsLoading = AniList.statsLoading
    val message = AniList.message
    val history = AniList.history

    private val _pullRefreshing = MutableStateFlow(false)
    val pullRefreshing: StateFlow<Boolean> = _pullRefreshing.asStateFlow()

    init {
        viewModelScope.launch {
            AniList.loggedIn.collect { isLoggedIn ->
                if (isLoggedIn) {
                    launch { val _ = runCatching { AniList.refreshUser() } }
                }
            }
        }
    }

    fun clearMessage() {
        AniList.clearMessage()
    }

    fun startLogin(context: Context) {
        AniList.startLogin(context)
    }

    fun logout() {
        AniList.logout()
    }

    fun refreshAll() {
        if (_pullRefreshing.value) return
        viewModelScope.launch {
            _pullRefreshing.value = true
            try {
                coroutineScope {
                    launch { val _ = runCatching { AniList.refreshUser() } }
                    launch { val _ = runCatching { AniList.refreshHistory() } }
                }
            } finally {
                _pullRefreshing.value = false
            }
        }
    }

    fun refreshUser() {
        viewModelScope.launch {
            val _ = runCatching { AniList.refreshUser() }
        }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            AniList.refreshHistory()
        }
    }

    fun movieIdFor(aniId: Int): String? = AniList.movieIdFor(aniId)

    fun link(
        movieId: String,
        aniId: Int,
    ) {
        AniList.link(movieId, aniId)
    }
}

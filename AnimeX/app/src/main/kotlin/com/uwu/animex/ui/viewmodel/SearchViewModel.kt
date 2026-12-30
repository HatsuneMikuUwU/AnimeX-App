package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.model.AnimeinSearchUser
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.common.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SearchViewModel : ViewModel() {
    private val _suggestions = MutableStateFlow<UiState<List<Movie>>>(UiState.Ready(emptyList()))
    val suggestions: StateFlow<UiState<List<Movie>>> = _suggestions.asStateFlow()

    private val _userSuggestions = MutableStateFlow<List<AnimeinSearchUser>>(emptyList())
    val userSuggestions: StateFlow<List<AnimeinSearchUser>> = _userSuggestions.asStateFlow()

    private var suggestJob: Job? = null

    fun onQueryChanged(
        query: String,
        debounceMs: Long = 300L,
        minChars: Int = 2,
    ) {
        suggestJob?.cancel()
        val t = query.trim()
        if (t.length < minChars) {
            _suggestions.value = UiState.Ready(emptyList())
            _userSuggestions.value = emptyList()
            return
        }
        _suggestions.value = UiState.Loading
        suggestJob =
            viewModelScope.launch {
                delay(debounceMs)
                val animeDeferred =
                    async {
                        try {
                            Api.suggest(t)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                val usersDeferred =
                    async {
                        if (!AnimeinAccountPrefs.enabled.value) {
                            emptyList()
                        } else {
                            try {
                                UserApi.findUsers(t).take(5)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                emptyList()
                            }
                        }
                    }
                _suggestions.value = UiState.Ready(animeDeferred.await())
                _userSuggestions.value = usersDeferred.await()
            }
    }
}

package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
data class GoogleWebLoginUiState(
    val loading: Boolean = true,
)

class GoogleWebLoginViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GoogleWebLoginUiState())
    val uiState: StateFlow<GoogleWebLoginUiState> = _uiState.asStateFlow()

    private val _loggedIn = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val loggedIn: SharedFlow<Unit> = _loggedIn.asSharedFlow()

    private val completed = AtomicBoolean(false)

    fun setLoading(loading: Boolean) {
        _uiState.update { it.copy(loading = loading) }
    }

    fun prepareWebViewSession() {
        if (!UserSession.isLoggedIn()) {
            UserSession.clearWebViewSession()
        }
    }

    fun handleAuthPayload(rawJson: String) {
        if (!completed.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val profile = UserApi.sessionFromJson(rawJson)
                UserSession.save(profile)
                _loggedIn.tryEmit(Unit)
            } catch (e: CancellationException) {
                completed.set(false)
                throw e
            } catch (_: Exception) {
                completed.set(false)
            }
        }
    }
}

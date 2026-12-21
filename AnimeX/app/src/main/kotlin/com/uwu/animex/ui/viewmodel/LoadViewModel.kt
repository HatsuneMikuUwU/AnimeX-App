package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.cache.RevisitCooldown
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.ui.common.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val RECONNECT_DEBOUNCE_MS = 800L

open class LoadViewModel<T>(
    private val loader: suspend (force: Boolean) -> T,
    autoLoad: Boolean = true,
    initial: (() -> T?)? = null,
    private val needsRevalidate: (() -> Boolean)? = null,
    private val revalidateLoader: (suspend () -> T)? = null,
    revisitCooldown: Duration = 5.minutes,
    private val pullCooldown: Duration = 5.seconds,
) : ViewModel() {
    private val _state =
        MutableStateFlow<UiState<T>>(
            initial?.invoke()?.let { UiState.Ready(it) } ?: UiState.Loading,
        )
    val state: StateFlow<UiState<T>> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val refreshError: SharedFlow<String> = _refreshError.asSharedFlow()

    private var loadJob: Job? = null
    private var generation = 0
    private val cooldown = RevisitCooldown(revisitCooldown)

    protected fun updateReadyValue(value: T) {
        _state.value = UiState.Ready(value)
    }

    protected fun reloadWith(block: suspend () -> T) {
        generation++
        val gen = generation
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                try {
                    val result = block()
                    if (gen == generation) {
                        _state.value = UiState.Ready(result)
                        cooldown.fetched()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (gen == generation) _refreshError.tryEmit(e.toUserMessage())
                }
            }
    }

    init {
        if (autoLoad) refresh(force = false)
        viewModelScope.launch {
            ConnectivityMonitor.online.collectLatest { online ->
                if (online && _state.value is UiState.Error) {
                    delay(RECONNECT_DEBOUNCE_MS)
                    if (_state.value is UiState.Error) refresh(force = true)
                }
            }
        }
    }

    fun revalidate() {
        val check = needsRevalidate ?: return
        viewModelScope.launch {
            loadJob?.join()
            if (_state.value !is UiState.Ready || !check()) return@launch
            val gen = generation
            try {
                val result = revalidateLoader?.invoke() ?: loader(true)
                if (gen == generation) {
                    _state.value = UiState.Ready(result)
                    cooldown.fetched()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun refreshOnRevisit() {
        if (_state.value is UiState.Ready && cooldown.due()) {
            refresh(force = true, showIndicator = false)
        }
    }

    fun refresh(
        force: Boolean = true,
        showIndicator: Boolean = force,
    ) {
        if (force && showIndicator && _state.value is UiState.Ready && !cooldown.due(pullCooldown)) {
            return
        }
        generation++
        val gen = generation
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                val previous = _state.value
                _isRefreshing.value = showIndicator && force && previous is UiState.Ready
                if (previous !is UiState.Ready) {
                    _state.value = UiState.Loading
                }
                try {
                    val result = loader(force)
                    if (gen == generation) {
                        _state.value = UiState.Ready(result)
                        cooldown.fetched()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (gen == generation) {
                        if (force && previous is UiState.Ready) _refreshError.tryEmit(e.toUserMessage())
                        _state.value =
                            when {
                                previous is UiState.Ready -> previous
                                else -> UiState.Error(e.toUserMessage())
                            }
                    }
                } finally {
                    if (gen == generation) {
                        _isRefreshing.value = false
                    }
                }
            }
    }
}

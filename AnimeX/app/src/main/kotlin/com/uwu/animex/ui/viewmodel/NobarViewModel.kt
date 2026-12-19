package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.tv.TvClock
import com.uwu.animex.data.tv.TvComment
import com.uwu.animex.data.tv.TvConnectionState
import com.uwu.animex.data.tv.TvRealtimeClient
import com.uwu.animex.data.tv.TvRealtimeEvent
import com.uwu.animex.data.tv.TvSource
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.data.user.UserApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val COMMENT_ACK_TIMEOUT_MS = 8_000L
private const val MAX_FLOATING_COMMENTS = 40

@Immutable
data class NobarUiState(
    val tvState: TvState? = null,
    val initialLoading: Boolean = true,
    val loadError: String? = null,
    val viewerCount: Int = 0,
    val comments: List<TvComment> = emptyList(),
    val pendingCommentReqId: String? = null,
    val failedUrls: Set<String> = emptySet(),
)

sealed interface NobarUiEvent {
    data class LoveBurst(
        val count: Int,
    ) : NobarUiEvent

    data class TimeSynced(
        val serverNowMs: Long,
    ) : NobarUiEvent

    data class ShowSnackbar(
        val message: String,
    ) : NobarUiEvent

    data object ClearCommentInput : NobarUiEvent

    data object ResetLoadedUrl : NobarUiEvent

    data object StopPlayback : NobarUiEvent

    data object PlaybackRefreshExhausted : NobarUiEvent
}

class NobarViewModel : ViewModel() {
    val clock: TvClock = TvClock()

    private val realtimeClient = TvRealtimeClient(scope = viewModelScope, clock = clock)
    val connectionState: StateFlow<TvConnectionState> = realtimeClient.connectionState

    private val _uiState = MutableStateFlow(NobarUiState())
    val uiState: StateFlow<NobarUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<NobarUiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<NobarUiEvent> = _events.asSharedFlow()

    private val seenCommentIds = LinkedHashSet<String>()
    private var playbackRefreshAttempts = 0
    private var lastCommentSentAt = 0L
    private var pendingCommentTimeoutJob: Job? = null
    private var pendingLoveCount = 0
    private var loveBatchJob: Job? = null
    private var sessionConnected = false

    init {
        viewModelScope.launch {
            realtimeClient.events.collect { event ->
                when (event) {
                    is TvRealtimeEvent.Snapshot -> applyState(event.state)

                    is TvRealtimeEvent.Presence -> {
                        _uiState.update { it.copy(viewerCount = event.viewerCount) }
                    }

                    is TvRealtimeEvent.CommentCreated -> {
                        if (event.comment.clientRequestId != null &&
                            event.comment.clientRequestId == _uiState.value.pendingCommentReqId
                        ) {
                            clearPendingCommentReq()
                        }
                        if (seenCommentIds.add(event.comment.id)) {
                            _uiState.update { state ->
                                val next = ArrayList(state.comments)
                                next.add(event.comment)
                                if (next.size > MAX_FLOATING_COMMENTS) {
                                    val removed = next.removeAt(0)
                                    seenCommentIds.remove(removed.id)
                                }
                                state.copy(comments = next)
                            }
                        }
                    }

                    is TvRealtimeEvent.LoveBatch -> {
                        _events.tryEmit(NobarUiEvent.LoveBurst(event.count))
                    }

                    is TvRealtimeEvent.TimeSynced -> {
                        _events.tryEmit(NobarUiEvent.TimeSynced(event.serverNowMs))
                    }

                    is TvRealtimeEvent.StateVersionChanged -> fetchHttpState(silent = true)

                    is TvRealtimeEvent.Ack -> {
                        val currentReq = _uiState.value.pendingCommentReqId
                        if (event.operation == "tv.comment.send" &&
                            (event.requestId == null || event.requestId == currentReq)
                        ) {
                            clearPendingCommentReq()
                        }
                    }

                    is TvRealtimeEvent.Error -> {
                        clearPendingCommentReq()
                        if (event.message.isNotBlank()) {
                            _events.tryEmit(NobarUiEvent.ShowSnackbar(event.message))
                        }
                    }
                }
            }
        }
    }

    fun onSessionChanged(
        accountEnabled: Boolean,
        loggedIn: Boolean,
    ) {
        if (!accountEnabled || !loggedIn) {
            if (sessionConnected) {
                sessionConnected = false
                realtimeClient.disconnect()
            }
            if (accountEnabled) {
                _uiState.update {
                    it.copy(
                        tvState = null,
                        loadError = null,
                        initialLoading = false,
                    )
                }
                _events.tryEmit(NobarUiEvent.StopPlayback)
            }
            return
        }
        if (sessionConnected) return
        sessionConnected = true
        fetchHttpState(silent = false)
        realtimeClient.connect()
    }

    private fun applyState(newState: TvState) {
        if (newState.serverTimeMs > 0L) clock.seedFromServerTime(newState.serverTimeMs)
        val oldSlot = _uiState.value.tvState?.slotId()
        val slotChanged = oldSlot != null && oldSlot != newState.slotId()
        if (slotChanged) {
            playbackRefreshAttempts = 0
        }
        _uiState.update { state ->
            state.copy(
                tvState = newState,
                viewerCount = newState.viewerCount?.coerceAtLeast(0) ?: state.viewerCount,
                initialLoading = false,
                loadError = null,
                failedUrls = if (slotChanged) emptySet() else state.failedUrls,
            )
        }
    }

    fun fetchHttpState(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        initialLoading = it.tvState == null,
                        loadError = null,
                    )
                }
            }
            val res = runSuspendCatching { UserApi.tvState() }
            res
                .onSuccess { applyState(it) }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            initialLoading = false,
                            loadError =
                                if (state.tvState == null) {
                                    err.toUserMessage()
                                } else {
                                    state.loadError
                                },
                        )
                    }
                }
        }
    }

    fun requestRealtimeState() {
        realtimeClient.requestState()
    }

    fun onPlaybackReady() {
        playbackRefreshAttempts = 0
    }

    fun onPlaybackEnded() {
        fetchHttpState(silent = true)
        realtimeClient.requestState()
    }

    fun onPlayerError(
        badUrl: String?,
        preferredQuality: Int,
        errorMessage: String?,
    ): TvSource? {
        val updatedFailed =
            if (!badUrl.isNullOrBlank()) {
                _uiState.value.failedUrls + badUrl
            } else {
                _uiState.value.failedUrls
            }
        _uiState.update { it.copy(failedUrls = updatedFailed) }

        val st = _uiState.value.tvState
        val fallback = st?.pickSource(preferredQuality, updatedFailed)
        if (st != null && fallback != null && fallback.url != badUrl) {
            return fallback
        }

        viewModelScope.launch {
            val slot = st?.slotId()
            if (!slot.isNullOrBlank() && playbackRefreshAttempts < 3) {
                val attempt = ++playbackRefreshAttempts
                delay(1_500L * attempt)
                if (_uiState.value.tvState?.slotId() != slot) return@launch
                val refreshed = runSuspendCatching { UserApi.tvPlayback(slotId = slot) }.getOrNull()
                if (refreshed != null) {
                    _uiState.update { state ->
                        state.copy(
                            failedUrls = emptySet(),
                            tvState = st.copy(playback = refreshed),
                        )
                    }
                    _events.tryEmit(NobarUiEvent.ResetLoadedUrl)
                    return@launch
                }
            }
            if (playbackRefreshAttempts >= 3) {
                _events.tryEmit(NobarUiEvent.PlaybackRefreshExhausted)
                _uiState.update {
                    it.copy(loadError = errorMessage ?: AppStrings.get(R.string.nobar_load_failed))
                }
                return@launch
            }
            fetchHttpState(silent = true)
        }
        return null
    }

    fun sendComment(
        rawText: String,
        loggedIn: Boolean,
        onNeedLogin: () -> Unit,
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        val state = _uiState.value
        val st = state.tvState
        val slot = st?.slotId()
        if (state.pendingCommentReqId != null) {
            _events.tryEmit(NobarUiEvent.ShowSnackbar(AppStrings.get(R.string.nobar_comment_pending)))
            return
        }
        if (slot.isNullOrBlank() || connectionState.value != TvConnectionState.CONNECTED) {
            _events.tryEmit(NobarUiEvent.ShowSnackbar(AppStrings.get(R.string.nobar_comment_not_ready)))
            return
        }
        val maxLen = st.limits?.commentMaxUtf16Units ?: 200
        if (text.length > maxLen) {
            _events.tryEmit(NobarUiEvent.ShowSnackbar(AppStrings.get(R.string.nobar_comment_too_long, maxLen)))
            return
        }
        val intervalMs = st.limits?.commentIntervalMs ?: 3_000L
        val now = System.currentTimeMillis()
        if (now - lastCommentSentAt < intervalMs) {
            _events.tryEmit(NobarUiEvent.ShowSnackbar(AppStrings.get(R.string.nobar_comment_cooldown)))
            return
        }
        val sentId = realtimeClient.sendComment(slotId = slot, text = text)
        if (sentId != null) {
            lastCommentSentAt = now
            setPendingCommentReq(sentId)
            _events.tryEmit(NobarUiEvent.ClearCommentInput)
        } else {
            _events.tryEmit(NobarUiEvent.ShowSnackbar(AppStrings.get(R.string.nobar_comment_not_ready)))
        }
    }

    fun queueLoveTap(loggedIn: Boolean) {
        if (!loggedIn) return
        if (_uiState.value.tvState
                ?.permissions
                ?.canLove == false
        ) {
            return
        }
        pendingLoveCount = (pendingLoveCount + 1).coerceAtMost(50)
        scheduleLoveBatch()
    }

    private fun scheduleLoveBatch() {
        loveBatchJob?.cancel()
        loveBatchJob =
            viewModelScope.launch {
                while (pendingLoveCount > 0) {
                    delay(350L)
                    val st = _uiState.value.tvState
                    val slot = st?.slotId()
                    val maxBatch = st?.limits?.loveBatchMax ?: 20
                    val toSend = pendingLoveCount.coerceAtMost(maxBatch)
                    pendingLoveCount = (pendingLoveCount - toSend).coerceAtLeast(0)
                    if (!slot.isNullOrBlank() && toSend > 0) {
                        realtimeClient.sendLove(slotId = slot, count = toSend)
                    } else {
                        break
                    }
                }
            }
    }

    private fun setPendingCommentReq(reqId: String) {
        _uiState.update { it.copy(pendingCommentReqId = reqId) }
        pendingCommentTimeoutJob?.cancel()
        pendingCommentTimeoutJob =
            viewModelScope.launch {
                delay(COMMENT_ACK_TIMEOUT_MS)
                if (_uiState.value.pendingCommentReqId == reqId) {
                    _uiState.update { it.copy(pendingCommentReqId = null) }
                }
            }
    }

    private fun clearPendingCommentReq() {
        pendingCommentTimeoutJob?.cancel()
        pendingCommentTimeoutJob = null
        _uiState.update { it.copy(pendingCommentReqId = null) }
    }

    override fun onCleared() {
        super.onCleared()
        realtimeClient.disconnect()
    }
}

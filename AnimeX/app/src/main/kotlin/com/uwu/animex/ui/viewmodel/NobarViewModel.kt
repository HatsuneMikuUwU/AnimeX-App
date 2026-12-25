package com.uwu.animex.ui.viewmodel

import android.os.SystemClock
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
import com.uwu.animex.data.tv.TvVoteCatalogEpisode
import com.uwu.animex.data.tv.TvVoteCatalogMovie
import com.uwu.animex.data.tv.TvVoteSnapshot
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
private const val VOTE_CONFIRM_TIMEOUT_MS = 8_000L
private const val VOTE_HEARTBEAT_INTERVAL_MS = 10_000L
private const val VOTE_REFRESH_INTERVAL_MS = 15_000L
private const val VOTE_SEARCH_DEBOUNCE_MS = 350L
private const val VOTE_MAX_RETRY_AFTER_MS = 60_000L

enum class NobarVoteTab {
    VOTES,
    SEARCH,
    EPISODES,
}

@Immutable
data class NobarVoteUiState(
    val panelOpen: Boolean = false,
    val tab: NobarVoteTab = NobarVoteTab.VOTES,
    val ready: Boolean = false,
    val synced: Boolean = false,
    val requesting: Boolean = false,
    val pendingAction: Boolean = false,
    val unavailable: Boolean = false,
    val snapshot: TvVoteSnapshot? = null,
    val statusMessage: String = "",
    val retryAtMonoMs: Long = 0L,
    val searchQuery: String = "",
    val movies: List<TvVoteCatalogMovie> = emptyList(),
    val moviesCursor: String? = null,
    val selectedMovie: TvVoteCatalogMovie? = null,
    val episodes: List<TvVoteCatalogEpisode> = emptyList(),
    val episodesCursor: String? = null,
    val selectedEpisodeId: String? = null,
    val selectedEpisodeNumber: String? = null,
    val catalogLoading: Boolean = false,
    val catalogError: String? = null,
) {
    val isBusy: Boolean
        get() = pendingAction || requesting

    fun canVoteNow(nowMonoMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val snap = snapshot ?: return false
        return ready &&
            synced &&
            snap.enabled &&
            snap.canVote &&
            !isBusy &&
            nowMonoMs >= retryAtMonoMs
    }
}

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

    private val _voteState =
        MutableStateFlow(
            NobarVoteUiState(statusMessage = AppStrings.get(R.string.nobar_vote_open_prompt)),
        )
    val voteState: StateFlow<NobarVoteUiState> = _voteState.asStateFlow()

    private val _events = MutableSharedFlow<NobarUiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<NobarUiEvent> = _events.asSharedFlow()

    private val seenCommentIds = LinkedHashSet<String>()
    private var playbackRefreshAttempts = 0
    private var lastCommentSentAt = 0L
    private var pendingCommentTimeoutJob: Job? = null
    private var pendingLoveCount = 0
    private var loveBatchJob: Job? = null
    private var sessionConnected = false

    // TV Vote state machine fields (matching AnimeIN tv/n1.smali)
    private var voteSlotId: String? = null
    private var voteInstanceId: String? = null
    private var pendingVoteReqId: String? = null
    private var pendingVoteAtMono: Long = 0L
    private var voteStateReqId: String? = null
    private var voteStateReqAtMono: Long = 0L
    private var voteHeartbeatReqId: String? = null
    private var voteHeartbeatAtMono: Long = 0L
    private var voteRefreshAtMono: Long = 0L
    private var catalogJob: Job? = null
    private var catalogGeneration: Long = 0L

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

                    is TvRealtimeEvent.VoteSnapshot -> {
                        applyVoteSnapshot(event.snapshot)
                    }

                    is TvRealtimeEvent.Ack -> {
                        val currentCommentReq = _uiState.value.pendingCommentReqId
                        if (event.operation == "tv.comment.send" &&
                            (event.requestId == null || event.requestId == currentCommentReq)
                        ) {
                            clearPendingCommentReq()
                        }
                        if (pendingVoteReqId != null && event.requestId == pendingVoteReqId) {
                            pendingVoteReqId = null
                            _voteState.update { it.copy(pendingAction = false, synced = false) }
                            val applied =
                                if (event.status == "accepted" && event.voteSnapshot != null) {
                                    applyVoteSnapshot(event.voteSnapshot)
                                } else {
                                    false
                                }
                            if (!applied) {
                                requestVoteState()
                            }
                        }
                    }

                    is TvRealtimeEvent.VoteError -> {
                        handleVoteError(
                            code = event.code,
                            requestId = event.requestId,
                            retryAfterMs = event.retryAfterMs,
                        )
                    }

                    is TvRealtimeEvent.Error -> {
                        val matchedVote =
                            event.requestId != null &&
                                (
                                    event.requestId == pendingVoteReqId ||
                                        event.requestId == voteStateReqId ||
                                        event.requestId == voteHeartbeatReqId
                                )
                        if (matchedVote) {
                            handleVoteError(
                                code = event.code,
                                requestId = event.requestId,
                                retryAfterMs = event.retryAfterMs,
                            )
                        } else {
                            clearPendingCommentReq()
                            if (event.message.isNotBlank()) {
                                _events.tryEmit(NobarUiEvent.ShowSnackbar(event.message))
                            }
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
            resetVoteAll()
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

    fun disconnectSession() {
        if (sessionConnected) {
            sessionConnected = false
            realtimeClient.disconnect()
        }
        clearPendingCommentReq()
        loveBatchJob?.cancel()
        loveBatchJob = null
        pendingLoveCount = 0
        resetVoteAll()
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

    // -------------------------------------------------------------------------
    // TV Vote state machine & catalog search
    // -------------------------------------------------------------------------

    fun syncVoteContext(
        slotId: String?,
        instanceId: String?,
        isReady: Boolean,
    ) {
        val current = _voteState.value
        val changed = voteSlotId != slotId || voteInstanceId != instanceId
        val becameReady = !current.ready && isReady && !slotId.isNullOrBlank()
        voteSlotId = slotId
        voteInstanceId = instanceId
        val nextReady = isReady && !slotId.isNullOrBlank()

        if (changed || !nextReady) {
            pendingVoteReqId = null
            voteStateReqId = null
            voteHeartbeatReqId = null
            _voteState.update { st ->
                st.copy(
                    ready = nextReady,
                    synced = false,
                    requesting = false,
                    pendingAction = false,
                    unavailable = false,
                    snapshot = if (changed) null else st.snapshot,
                    retryAtMonoMs = 0L,
                    statusMessage =
                        if (nextReady) {
                            AppStrings.get(R.string.nobar_vote_loading)
                        } else {
                            AppStrings.get(R.string.nobar_vote_waiting_connect)
                        },
                )
            }
        } else if (current.ready != nextReady) {
            _voteState.update { it.copy(ready = nextReady) }
        }

        if (nextReady && (changed || becameReady)) {
            val st = _voteState.value
            if (st.panelOpen || st.snapshot != null) {
                requestVoteState()
            }
        }
    }

    fun openVotePanel() {
        _voteState.update {
            it.copy(
                panelOpen = true,
                tab = NobarVoteTab.VOTES,
                catalogError = null,
            )
        }
        requestVoteState()
    }

    fun closeVotePanel() {
        cancelCatalogRequest()
        _voteState.update {
            it.copy(
                panelOpen = false,
                tab = NobarVoteTab.VOTES,
                selectedEpisodeId = null,
                selectedEpisodeNumber = null,
                catalogLoading = false,
                catalogError = null,
            )
        }
    }

    fun navigateVoteBack() {
        val st = _voteState.value
        if (!st.panelOpen) return
        cancelCatalogRequest()
        when (st.tab) {
            NobarVoteTab.EPISODES -> {
                _voteState.update {
                    it.copy(
                        tab = NobarVoteTab.SEARCH,
                        selectedMovie = null,
                        episodes = emptyList(),
                        episodesCursor = null,
                        selectedEpisodeId = null,
                        selectedEpisodeNumber = null,
                        catalogError = null,
                    )
                }
                if (_voteState.value.movies.isEmpty()) {
                    loadVoteMovies(append = false)
                }
            }

            NobarVoteTab.SEARCH -> {
                _voteState.update {
                    it.copy(
                        tab = NobarVoteTab.VOTES,
                        selectedMovie = null,
                        selectedEpisodeId = null,
                        selectedEpisodeNumber = null,
                        catalogError = null,
                    )
                }
            }

            NobarVoteTab.VOTES -> closeVotePanel()
        }
    }

    fun reloadVotePanel() {
        when (_voteState.value.tab) {
            NobarVoteTab.VOTES -> requestVoteState()
            NobarVoteTab.SEARCH -> loadVoteMovies(append = false)
            NobarVoteTab.EPISODES -> loadVoteEpisodes(append = false)
        }
    }

    fun requestVoteState() {
        val st = _voteState.value
        val slot = voteSlotId ?: return
        if (!st.ready || st.requesting || pendingVoteReqId != null) return
        val now = SystemClock.elapsedRealtime()
        if (now < st.retryAtMonoMs) return

        val reqId = realtimeClient.sendVoteGetState(slotId = slot)
        if (reqId == null) {
            _voteState.update {
                it.copy(
                    requesting = false,
                    statusMessage = AppStrings.get(R.string.nobar_vote_not_ready),
                )
            }
            return
        }
        voteStateReqId = reqId
        voteStateReqAtMono = now
        voteRefreshAtMono = now
        _voteState.update {
            it.copy(
                requesting = true,
                statusMessage = AppStrings.get(R.string.nobar_vote_loading),
            )
        }
    }

    fun castOrCancelVote(episodeId: String): Boolean {
        val st = _voteState.value
        val snap = st.snapshot ?: return false
        val slot = voteSlotId ?: return false
        val now = SystemClock.elapsedRealtime()
        if (!st.canVoteNow(now) || episodeId.isBlank()) return false

        val isCancel = snap.myVoteEpisodeId == episodeId
        val reqId =
            if (isCancel) {
                realtimeClient.sendVoteCancel(
                    slotId = slot,
                    roundId = snap.roundId,
                    episodeId = episodeId,
                )
            } else {
                realtimeClient.sendVoteCast(
                    slotId = slot,
                    roundId = snap.roundId,
                    episodeId = episodeId,
                )
            }

        if (reqId == null) {
            _voteState.update {
                it.copy(
                    pendingAction = false,
                    statusMessage = AppStrings.get(R.string.nobar_vote_not_ready),
                )
            }
            return false
        }

        pendingVoteReqId = reqId
        pendingVoteAtMono = now
        _voteState.update {
            it.copy(
                pendingAction = true,
                statusMessage = AppStrings.get(R.string.nobar_vote_waiting_confirm),
            )
        }
        return true
    }

    fun openVoteSearch() {
        cancelCatalogRequest()
        _voteState.update {
            it.copy(
                tab = NobarVoteTab.SEARCH,
                searchQuery = "",
                selectedMovie = null,
                selectedEpisodeId = null,
                selectedEpisodeNumber = null,
                movies = emptyList(),
                moviesCursor = null,
                catalogError = null,
            )
        }
        loadVoteMovies(append = false)
    }

    fun updateVoteSearchQuery(query: String) {
        if (_voteState.value.tab != NobarVoteTab.SEARCH) return
        cancelCatalogRequest()
        _voteState.update {
            it.copy(
                searchQuery = query,
                movies = emptyList(),
                moviesCursor = null,
                catalogLoading = true,
                catalogError = null,
            )
        }
        val gen = ++catalogGeneration
        catalogJob =
            viewModelScope.launch {
                delay(VOTE_SEARCH_DEBOUNCE_MS)
                fetchVoteMoviesInternal(query = query, cursor = null, append = false, expectedGen = gen)
            }
    }

    fun loadMoreVoteMovies() {
        val st = _voteState.value
        if (st.tab != NobarVoteTab.SEARCH || st.catalogLoading || st.moviesCursor.isNullOrBlank()) return
        loadVoteMovies(append = true)
    }

    fun selectVoteMovie(movie: TvVoteCatalogMovie) {
        cancelCatalogRequest()
        _voteState.update {
            it.copy(
                tab = NobarVoteTab.EPISODES,
                selectedMovie = movie,
                episodes = emptyList(),
                episodesCursor = null,
                selectedEpisodeId = null,
                selectedEpisodeNumber = null,
                catalogError = null,
            )
        }
        loadVoteEpisodes(append = false)
    }

    fun loadMoreVoteEpisodes() {
        val st = _voteState.value
        if (st.tab != NobarVoteTab.EPISODES || st.catalogLoading || st.episodesCursor.isNullOrBlank()) return
        loadVoteEpisodes(append = true)
    }

    fun selectVoteEpisode(episode: TvVoteCatalogEpisode) {
        _voteState.update {
            it.copy(
                selectedEpisodeId = episode.episodeId,
                selectedEpisodeNumber = episode.episodeNumber,
            )
        }
    }

    fun confirmSelectedEpisodeVote() {
        val epId = _voteState.value.selectedEpisodeId ?: return
        if (castOrCancelVote(epId)) {
            cancelCatalogRequest()
            _voteState.update {
                it.copy(
                    tab = NobarVoteTab.VOTES,
                    selectedEpisodeId = null,
                    selectedEpisodeNumber = null,
                    catalogError = null,
                )
            }
        }
    }

    fun tickVote() {
        val now = SystemClock.elapsedRealtime()
        val st = _voteState.value

        if (pendingVoteReqId != null && now - pendingVoteAtMono >= VOTE_CONFIRM_TIMEOUT_MS) {
            pendingVoteReqId = null
            _voteState.update { it.copy(pendingAction = false, synced = false) }
            requestVoteState()
            if (_voteState.value.requesting) {
                _voteState.update {
                    it.copy(statusMessage = AppStrings.get(R.string.nobar_vote_confirm_timeout))
                }
            }
        }

        if (_voteState.value.requesting && now - voteStateReqAtMono >= VOTE_CONFIRM_TIMEOUT_MS) {
            voteStateReqId = null
            _voteState.update {
                it.copy(
                    requesting = false,
                    synced = false,
                    statusMessage = AppStrings.get(R.string.nobar_vote_unavailable_retry),
                )
            }
        }

        val current = _voteState.value
        val slot = voteSlotId
        if (current.ready &&
            !current.unavailable &&
            current.snapshot?.enabled == true &&
            !slot.isNullOrBlank() &&
            now - voteHeartbeatAtMono >= VOTE_HEARTBEAT_INTERVAL_MS
        ) {
            voteHeartbeatReqId = realtimeClient.sendVoteHeartbeat(slotId = slot)
            voteHeartbeatAtMono = now
        }

        if (current.ready &&
            !current.unavailable &&
            current.panelOpen &&
            !current.isBusy &&
            now - voteRefreshAtMono >= VOTE_REFRESH_INTERVAL_MS
        ) {
            requestVoteState()
        }

        if (current.retryAtMonoMs > 0L && now >= current.retryAtMonoMs) {
            _voteState.update { it.copy(retryAtMonoMs = 0L) }
        }
    }

    private fun applyVoteSnapshot(snap: TvVoteSnapshot): Boolean {
        val current = _voteState.value
        if (!current.ready) return false
        if (voteSlotId != snap.slotId) return false
        if (!voteInstanceId.isNullOrBlank() && voteInstanceId != snap.realtimeInstanceId) return false

        val existing = current.snapshot
        if (existing != null && existing.roundId == snap.roundId && snap.version < existing.version) {
            return false
        }

        voteStateReqId = null
        voteRefreshAtMono = SystemClock.elapsedRealtime()
        val unavailable = !snap.enabled || !snap.canVote
        val msg =
            when {
                !snap.enabled -> AppStrings.get(R.string.nobar_vote_unavailable)
                !snap.canVote -> AppStrings.get(R.string.nobar_vote_forbidden)
                else -> AppStrings.get(R.string.nobar_vote_active_rule)
            }
        _voteState.update {
            it.copy(
                snapshot = snap,
                synced = true,
                requesting = false,
                unavailable = unavailable,
                statusMessage = msg,
            )
        }
        return true
    }

    private fun handleVoteError(
        code: String,
        requestId: String?,
        retryAfterMs: Long,
    ) {
        val isPending = requestId != null && requestId == pendingVoteReqId
        val isStateReq = requestId != null && requestId == voteStateReqId
        val isHeartbeat = requestId != null && requestId == voteHeartbeatReqId

        if (isPending) pendingVoteReqId = null
        if (isStateReq) voteStateReqId = null
        if (isHeartbeat) voteHeartbeatReqId = null

        if (isHeartbeat && !isPending && !isStateReq && _voteState.value.isBusy) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        var retryAt = now + retryAfterMs.coerceIn(0L, VOTE_MAX_RETRY_AFTER_MS)
        val unavailable = code == "VOTING_DISABLED" || code == "UNKNOWN_EVENT" || code == "FORBIDDEN"

        val msg =
            when (code) {
                "EPISODE_NOT_ELIGIBLE" -> AppStrings.get(R.string.nobar_vote_not_eligible)
                "STALE_SLOT", "STALE_ROUND" -> {
                    fetchHttpState(silent = true)
                    realtimeClient.requestState()
                    AppStrings.get(R.string.nobar_vote_stale_round)
                }
                "NOT_JOINED" -> {
                    retryAt = maxOf(retryAt, now + 2_000L)
                    voteRefreshAtMono = now - 13_000L
                    AppStrings.get(R.string.nobar_vote_reconnecting)
                }
                "VOTE_CONFLICT" -> AppStrings.get(R.string.nobar_vote_conflict)
                "RATE_LIMITED" -> AppStrings.get(R.string.nobar_vote_rate_limited)
                "FORBIDDEN" -> AppStrings.get(R.string.nobar_vote_forbidden)
                "TEMPORARILY_UNAVAILABLE" -> AppStrings.get(R.string.nobar_vote_temp_unavailable)
                "VOTING_DISABLED", "UNKNOWN_EVENT" -> AppStrings.get(R.string.nobar_vote_unavailable)
                else -> AppStrings.get(R.string.nobar_vote_generic_error)
            }

        _voteState.update {
            it.copy(
                synced = false,
                pendingAction = if (isPending) false else it.pendingAction,
                requesting = if (isStateReq) false else it.requesting,
                unavailable = unavailable,
                retryAtMonoMs = retryAt,
                statusMessage = msg,
            )
        }

        if (code == "VOTE_CONFLICT") {
            requestVoteState()
        }
    }

    private fun loadVoteMovies(append: Boolean) {
        val st = _voteState.value
        val cursor = if (append) st.moviesCursor else null
        cancelCatalogRequest()
        if (!append) {
            _voteState.update {
                it.copy(
                    movies = emptyList(),
                    moviesCursor = null,
                    catalogLoading = true,
                    catalogError = null,
                )
            }
        } else {
            _voteState.update { it.copy(catalogLoading = true, catalogError = null) }
        }
        val gen = ++catalogGeneration
        catalogJob =
            viewModelScope.launch {
                fetchVoteMoviesInternal(
                    query = st.searchQuery,
                    cursor = cursor,
                    append = append,
                    expectedGen = gen,
                )
            }
    }

    private suspend fun fetchVoteMoviesInternal(
        query: String,
        cursor: String?,
        append: Boolean,
        expectedGen: Long,
    ) {
        val res = runSuspendCatching { UserApi.tvVoteMovies(query = query, cursor = cursor) }
        if (expectedGen != catalogGeneration || !_voteState.value.panelOpen) return
        res
            .onSuccess { page ->
                _voteState.update { state ->
                    val merged =
                        if (append) {
                            val seen = state.movies.mapTo(HashSet()) { it.movieId }
                            state.movies + page.items.filter { seen.add(it.movieId) }
                        } else {
                            page.items.distinctBy { it.movieId }
                        }
                    state.copy(
                        movies = merged,
                        moviesCursor = page.nextCursor,
                        catalogLoading = false,
                        catalogError = null,
                    )
                }
            }.onFailure { err ->
                _voteState.update {
                    it.copy(
                        catalogLoading = false,
                        catalogError = err.toUserMessage().ifBlank {
                            AppStrings.get(
                                R.string.nobar_vote_catalog_failed,
                            )
                        },
                    )
                }
            }
    }

    private fun loadVoteEpisodes(append: Boolean) {
        val st = _voteState.value
        val movieId = st.selectedMovie?.movieId ?: return
        val cursor = if (append) st.episodesCursor else null
        cancelCatalogRequest()
        if (!append) {
            _voteState.update {
                it.copy(
                    episodes = emptyList(),
                    episodesCursor = null,
                    selectedEpisodeId = null,
                    selectedEpisodeNumber = null,
                    catalogLoading = true,
                    catalogError = null,
                )
            }
        } else {
            _voteState.update { it.copy(catalogLoading = true, catalogError = null) }
        }
        val gen = ++catalogGeneration
        catalogJob =
            viewModelScope.launch {
                val res = runSuspendCatching { UserApi.tvVoteEpisodes(movieId = movieId, cursor = cursor) }
                if (expectedGenStillValid(gen)) {
                    res
                        .onSuccess { page ->
                            _voteState.update { state ->
                                val merged =
                                    if (append) {
                                        val seen = state.episodes.mapTo(HashSet()) { it.episodeId }
                                        state.episodes + page.items.filter { seen.add(it.episodeId) }
                                    } else {
                                        page.items.distinctBy { it.episodeId }
                                    }
                                state.copy(
                                    episodes = merged,
                                    episodesCursor = page.nextCursor,
                                    catalogLoading = false,
                                    catalogError = null,
                                )
                            }
                        }.onFailure { err ->
                            _voteState.update {
                                it.copy(
                                    catalogLoading = false,
                                    catalogError =
                                        err.toUserMessage().ifBlank {
                                            AppStrings.get(
                                                R.string.nobar_vote_catalog_failed,
                                            )
                                        },
                                )
                            }
                        }
                }
            }
    }

    private fun expectedGenStillValid(expectedGen: Long): Boolean =
        expectedGen == catalogGeneration && _voteState.value.panelOpen

    private fun cancelCatalogRequest() {
        catalogGeneration++
        catalogJob?.cancel()
        catalogJob = null
    }

    private fun resetVoteAll() {
        cancelCatalogRequest()
        voteSlotId = null
        voteInstanceId = null
        pendingVoteReqId = null
        voteStateReqId = null
        voteHeartbeatReqId = null
        _voteState.value = NobarVoteUiState(statusMessage = AppStrings.get(R.string.nobar_vote_open_prompt))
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
        cancelCatalogRequest()
        realtimeClient.disconnect()
    }
}

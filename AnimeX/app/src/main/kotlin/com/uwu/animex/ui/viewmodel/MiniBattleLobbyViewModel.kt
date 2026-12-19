package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.battle.BattleBannedPokemon
import com.uwu.animex.data.battle.BattleHistoryEntry
import com.uwu.animex.data.battle.BattleInfo
import com.uwu.animex.data.battle.BattleMode
import com.uwu.animex.data.battle.BattlePokemon
import com.uwu.animex.data.battle.BattleRankEntry
import com.uwu.animex.data.battle.BattleRealtimeEvent
import com.uwu.animex.data.battle.BattleSliderItem
import com.uwu.animex.data.battle.BattleSlot
import com.uwu.animex.data.battle.BattleSocketState
import com.uwu.animex.data.battle.MiniBattleApi
import com.uwu.animex.data.battle.MiniBattleRealtimeClient
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MatchmakingState(
    val active: Boolean = false,
    val mode: BattleMode = BattleMode.RANK,
    val roomId: String = "",
    val statusMessage: String = "",
)

data class MiniBattleLobbyUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val info: BattleInfo = BattleInfo(),
    val sliders: List<BattleSliderItem> = emptyList(),
    val draftSlots: List<BattleSlot> = listOf(BattleSlot(1), BattleSlot(2), BattleSlot(3)),
    val slotsDirty: Boolean = false,
    val savingSlots: Boolean = false,
    val pokemons: List<BattlePokemon> = emptyList(),
    val pokemonPage: Int = 1,
    val pokemonHasMore: Boolean = true,
    val loadingMorePokemon: Boolean = false,
    val updatingPokemon: Boolean = false,
    val rankList: List<BattleRankEntry> = emptyList(),
    val rankPage: Int = 1,
    val rankHasMore: Boolean = true,
    val loadingRank: Boolean = false,
    val historyList: List<BattleHistoryEntry> = emptyList(),
    val historyPage: Int = 1,
    val historyHasMore: Boolean = true,
    val loadingHistory: Boolean = false,
    val bannedNow: List<BattleBannedPokemon> = emptyList(),
    val bannedNext: List<BattleBannedPokemon> = emptyList(),
    val bannedCandidates: List<BattleBannedPokemon> = emptyList(),
    val bannedPage: Int = 1,
    val bannedHasMore: Boolean = true,
    val loadingBanned: Boolean = false,
    val votingBannedId: String? = null,
    val matchmaking: MatchmakingState = MatchmakingState(),
)

sealed interface MiniBattleLobbyEvent {
    data class Toast(
        val message: String,
    ) : MiniBattleLobbyEvent

    data class EnterArena(
        val roomId: String,
        val mode: BattleMode,
    ) : MiniBattleLobbyEvent
}

class MiniBattleLobbyViewModel : ViewModel() {
    private val _state = MutableStateFlow(MiniBattleLobbyUiState())
    val state: StateFlow<MiniBattleLobbyUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MiniBattleLobbyEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<MiniBattleLobbyEvent> = _events.asSharedFlow()

    private val socketClient = MiniBattleRealtimeClient.shared
    private var enteringArena = false
    private var pendingWaitRoomId: String? = null
    private var pendingStreamPair: Pair<String, String>? = null

    init {
        observeSocket()
        loadInitial()
    }

    private fun observeSocket() {
        viewModelScope.launch {
            socketClient.state.collect { st ->
                if (st == BattleSocketState.READY) {
                    val roomId = pendingWaitRoomId
                    if (!roomId.isNullOrBlank()) {
                        pendingWaitRoomId = null
                        socketClient.sendWait(roomId)
                    }
                    val streamPair = pendingStreamPair
                    if (streamPair != null) {
                        pendingStreamPair = null
                        socketClient.sendStreamSubscribe(streamPair.first, streamPair.second)
                    }
                } else if (st == BattleSocketState.AUTH_REQUIRED && _state.value.matchmaking.active) {
                    _state.update { it.copy(matchmaking = MatchmakingState()) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast("Silakan login ulang untuk bermain"))
                }
            }
        }
        viewModelScope.launch {
            socketClient.events.collect { ev ->
                when (ev) {
                    is BattleRealtimeEvent.WaitStatus -> handleWaitStatus(ev.status, ev.message)
                    is BattleRealtimeEvent.StreamWait -> handleWaitStatus("WAIT", ev.message)
                    BattleRealtimeEvent.StreamJoined -> handleWaitStatus("WAIT", "Joined stream...")
                    is BattleRealtimeEvent.StreamReady -> {
                        if (_state.value.matchmaking.active && ev.roomId.isNotBlank()) {
                            enteringArena = true
                            _state.update { it.copy(matchmaking = MatchmakingState()) }
                            _events.tryEmit(MiniBattleLobbyEvent.EnterArena(ev.roomId, BattleMode.STREAM))
                        }
                    }

                    is BattleRealtimeEvent.StreamFailed -> handleWaitStatus("FAILED", ev.message)
                    is BattleRealtimeEvent.Error -> {
                        if (_state.value.matchmaking.active) {
                            _state.update { it.copy(matchmaking = MatchmakingState()) }
                            socketClient.disconnect()
                            _events.tryEmit(MiniBattleLobbyEvent.Toast(ev.message))
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun handleWaitStatus(
        status: String,
        message: String,
    ) {
        val current = _state.value.matchmaking
        if (!current.active) return
        when (status) {
            "WAIT", "RECONNECT" -> {
                _state.update {
                    it.copy(
                        matchmaking = current.copy(statusMessage = message.ifBlank { current.statusMessage }),
                    )
                }
            }

            "DONE" -> {
                val roomId = current.roomId
                val mode = current.mode
                _state.update { it.copy(matchmaking = MatchmakingState()) }
                if (roomId.isNotBlank()) {
                    enteringArena = true
                    _events.tryEmit(MiniBattleLobbyEvent.EnterArena(roomId, mode))
                }
            }

            "CANCEL", "FAILED" -> {
                _state.update { it.copy(matchmaking = MatchmakingState()) }
                socketClient.disconnect()
                if (message.isNotBlank()) {
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(message))
                }
            }
        }
    }

    fun loadInitial(refresh: Boolean = false) {
        if (!UserSession.isLoggedIn()) {
            _state.update { it.copy(loading = false, refreshing = false, error = null) }
            return
        }
        viewModelScope.launch {
            _state.update {
                if (refresh) {
                    it.copy(refreshing = true, error = null)
                } else {
                    it.copy(loading = true, error = null)
                }
            }
            val infoRes = runSuspendCatching { MiniBattleApi.getInfo() }
            val pkRes = runSuspendCatching { MiniBattleApi.getPokemonList(page = 1) }
            val sliders = runSuspendCatching { MiniBattleApi.getSliders() }.getOrNull()
            val info = infoRes.getOrNull()
            val pks = pkRes.getOrNull()
            if (info == null && pks == null) {
                val err = infoRes.exceptionOrNull()?.message ?: pkRes.exceptionOrNull()?.message
                _state.update { it.copy(loading = false, refreshing = false, error = err ?: "Failed to load") }
                return@launch
            }
            _state.update { cur ->
                val resolvedInfo = info ?: cur.info
                cur.copy(
                    loading = false,
                    refreshing = false,
                    error = null,
                    info = resolvedInfo,
                    sliders = sliders ?: cur.sliders,
                    draftSlots = if (cur.slotsDirty) cur.draftSlots else resolvedInfo.slots,
                    pokemons = pks ?: cur.pokemons,
                    pokemonPage = 1,
                    pokemonHasMore = (pks?.size ?: 0) >= 10,
                )
            }
        }
    }

    fun loadMorePokemon() {
        val cur = _state.value
        if (cur.loadingMorePokemon || !cur.pokemonHasMore || !UserSession.isLoggedIn()) return
        val nextPage = cur.pokemonPage + 1
        viewModelScope.launch {
            _state.update { it.copy(loadingMorePokemon = true) }
            val res = runSuspendCatching { MiniBattleApi.getPokemonList(page = nextPage) }
            val list = res.getOrNull().orEmpty()
            _state.update { state ->
                val merged = (state.pokemons + list).distinctBy { it.id }
                state.copy(
                    pokemons = merged,
                    pokemonPage = if (list.isNotEmpty()) nextPage else state.pokemonPage,
                    pokemonHasMore = list.size >= 10,
                    loadingMorePokemon = false,
                )
            }
        }
    }

    fun assignSlot(
        slotIndex: Int,
        pokemon: BattlePokemon?,
    ) {
        _state.update { cur ->
            val updated =
                cur.draftSlots.map { slot ->
                    when {
                        slot.index == slotIndex -> {
                            if (pokemon == null) {
                                BattleSlot(index = slotIndex, mode = slot.mode)
                            } else {
                                BattleSlot(
                                    index = slotIndex,
                                    id = pokemon.id,
                                    no = pokemon.no,
                                    name = pokemon.name,
                                    lv = pokemon.lv,
                                    mode = slot.mode,
                                )
                            }
                        }

                        pokemon != null && slot.id == pokemon.id -> {
                            BattleSlot(index = slot.index, mode = slot.mode)
                        }

                        else -> slot
                    }
                }
            cur.copy(draftSlots = updated, slotsDirty = true)
        }
    }

    fun toggleSlotMode(slotIndex: Int) {
        _state.update { cur ->
            val updated =
                cur.draftSlots.map { slot ->
                    if (slot.index == slotIndex) {
                        slot.copy(mode = if (slot.mode == 1) 0 else 1)
                    } else {
                        slot
                    }
                }
            cur.copy(draftSlots = updated, slotsDirty = true)
        }
    }

    fun saveSlots() {
        val cur = _state.value
        if (cur.savingSlots || cur.draftSlots.size < 3) return
        viewModelScope.launch {
            _state.update { it.copy(savingSlots = true) }
            val s1 = cur.draftSlots[0]
            val s2 = cur.draftSlots[1]
            val s3 = cur.draftSlots[2]
            val res =
                runSuspendCatching {
                    MiniBattleApi.saveSlots(
                        slot1Id = s1.id,
                        mode1 = s1.mode,
                        slot2Id = s2.id,
                        mode2 = s2.mode,
                        slot3Id = s3.id,
                        mode3 = s3.mode,
                    )
                }
            res
                .onSuccess { msg ->
                    _state.update { it.copy(savingSlots = false, slotsDirty = false) }
                    if (msg.isNotBlank()) _events.tryEmit(MiniBattleLobbyEvent.Toast(msg))
                    loadInitial(refresh = true)
                }.onFailure { err ->
                    _state.update { it.copy(savingSlots = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Failed to save slots"))
                }
        }
    }

    fun applyStatusUp(
        pokemonId: String,
        upHp: Int,
        upAtk: Int,
        upDef: Int,
        upSpd: Int,
    ) {
        if (upHp + upAtk + upDef + upSpd <= 0 || _state.value.updatingPokemon) return
        viewModelScope.launch {
            _state.update { it.copy(updatingPokemon = true) }
            val res =
                runSuspendCatching {
                    MiniBattleApi.statusUp(pokemonId, upHp, upAtk, upDef, upSpd)
                }
            res
                .onSuccess { updated ->
                    updatePokemonInList(updated)
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast("Status updated"))
                }.onFailure { err ->
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Failed to update status"))
                }
        }
    }

    fun upgradePokemon(pokemonId: String) {
        if (_state.value.updatingPokemon) return
        viewModelScope.launch {
            _state.update { it.copy(updatingPokemon = true) }
            val res = runSuspendCatching { MiniBattleApi.statusUpgrade(pokemonId) }
            res
                .onSuccess { updated ->
                    updatePokemonInList(updated)
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast("Upgrade successful"))
                }.onFailure { err ->
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Upgrade failed"))
                }
        }
    }

    fun resetPokemonStatus(pokemonId: String) {
        if (_state.value.updatingPokemon) return
        viewModelScope.launch {
            _state.update { it.copy(updatingPokemon = true) }
            val res = runSuspendCatching { MiniBattleApi.statusReset(pokemonId) }
            res
                .onSuccess { updated ->
                    updatePokemonInList(updated)
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast("Status reset"))
                }.onFailure { err ->
                    _state.update { it.copy(updatingPokemon = false) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Reset failed"))
                }
        }
    }

    private fun updatePokemonInList(updated: BattlePokemon?) {
        if (updated == null) {
            loadInitial(refresh = true)
            return
        }
        _state.update { cur ->
            cur.copy(pokemons = cur.pokemons.map { if (it.id == updated.id) updated else it })
        }
    }

    fun loadLeaderboard(reset: Boolean = false) {
        val cur = _state.value
        if (cur.loadingRank || (!reset && !cur.rankHasMore)) return
        val targetPage = if (reset) 1 else cur.rankPage + 1
        viewModelScope.launch {
            _state.update { it.copy(loadingRank = true) }
            val res = runSuspendCatching { MiniBattleApi.getRankList(page = targetPage) }
            val items = res.getOrNull().orEmpty()
            _state.update { state ->
                val merged = if (reset) items else (state.rankList + items).distinctBy { it.userId + it.username }
                state.copy(
                    rankList = merged,
                    rankPage = targetPage,
                    rankHasMore = items.size >= 10,
                    loadingRank = false,
                )
            }
        }
    }

    fun loadHistory(reset: Boolean = false) {
        val cur = _state.value
        if (cur.loadingHistory || (!reset && !cur.historyHasMore)) return
        val targetPage = if (reset) 1 else cur.historyPage + 1
        viewModelScope.launch {
            _state.update { it.copy(loadingHistory = true) }
            val res = runSuspendCatching { MiniBattleApi.getHistory(page = targetPage) }
            val items = res.getOrNull().orEmpty()
            _state.update { state ->
                val merged = if (reset) items else state.historyList + items
                state.copy(
                    historyList = merged,
                    historyPage = targetPage,
                    historyHasMore = items.size >= 10,
                    loadingHistory = false,
                )
            }
        }
    }

    fun loadBannedData(resetCandidates: Boolean = true) {
        val cur = _state.value
        if (cur.loadingBanned) return
        val targetPage = if (resetCandidates) 1 else cur.bannedPage + 1
        viewModelScope.launch {
            _state.update { it.copy(loadingBanned = true) }
            val now = if (resetCandidates) runSuspendCatching { MiniBattleApi.getBannedNow() }.getOrNull() else null
            val next = if (resetCandidates) runSuspendCatching { MiniBattleApi.getBannedNext() }.getOrNull() else null
            val list = runSuspendCatching { MiniBattleApi.getBannedList(page = targetPage) }.getOrNull().orEmpty()
            _state.update { state ->
                val merged =
                    if (resetCandidates) {
                        list
                    } else {
                        (state.bannedCandidates + list).distinctBy { it.id }
                    }
                state.copy(
                    bannedNow = now ?: state.bannedNow,
                    bannedNext = next ?: state.bannedNext,
                    bannedCandidates = merged,
                    bannedPage = targetPage,
                    bannedHasMore = list.size >= 10,
                    loadingBanned = false,
                )
            }
        }
    }

    fun voteBanned(pokemonId: String) {
        if (_state.value.votingBannedId != null) return
        viewModelScope.launch {
            _state.update { it.copy(votingBannedId = pokemonId) }
            val res = runSuspendCatching { MiniBattleApi.voteBanned(pokemonId) }
            res
                .onSuccess { msg ->
                    _state.update { it.copy(votingBannedId = null) }
                    if (msg.isNotBlank()) _events.tryEmit(MiniBattleLobbyEvent.Toast(msg))
                    loadBannedData(resetCandidates = true)
                }.onFailure { err ->
                    _state.update { it.copy(votingBannedId = null) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Vote failed"))
                }
        }
    }

    fun startMatchmaking(
        mode: BattleMode,
        vsUsername: String = "",
    ) {
        if (_state.value.matchmaking.active) return
        if (mode == BattleMode.VS && vsUsername.isBlank()) return
        enteringArena = false
        viewModelScope.launch {
            _state.update {
                it.copy(
                    matchmaking =
                        MatchmakingState(
                            active = true,
                            mode = mode,
                            statusMessage = "Creating room...",
                        ),
                )
            }
            val roomRes =
                runSuspendCatching {
                    when (mode) {
                        BattleMode.RANK -> MiniBattleApi.startRankMatch()
                        BattleMode.TRAINING -> MiniBattleApi.startTrainingMatch()
                        BattleMode.VS -> MiniBattleApi.startVsMatch(vsUsername)
                        BattleMode.STREAM -> error("Use startStreamWatch")
                    }
                }
            roomRes
                .onSuccess { roomId ->
                    _state.update {
                        it.copy(
                            matchmaking =
                                MatchmakingState(
                                    active = true,
                                    mode = mode,
                                    roomId = roomId,
                                    statusMessage = "Waiting for opponent...",
                                ),
                        )
                    }
                    pendingWaitRoomId = roomId
                    if (socketClient.state.value == BattleSocketState.READY) {
                        pendingWaitRoomId = null
                        socketClient.sendWait(roomId)
                    } else {
                        socketClient.connect()
                    }
                }.onFailure { err ->
                    _state.update { it.copy(matchmaking = MatchmakingState()) }
                    _events.tryEmit(MiniBattleLobbyEvent.Toast(err.message ?: "Failed to start match"))
                }
        }
    }

    fun startStreamWatch(
        usernameA: String,
        usernameB: String,
    ) {
        val a = usernameA.trim()
        val b = usernameB.trim()
        if (_state.value.matchmaking.active || a.isBlank() || b.isBlank()) return
        enteringArena = false
        _state.update {
            it.copy(
                matchmaking =
                    MatchmakingState(
                        active = true,
                        mode = BattleMode.STREAM,
                        statusMessage = "Connecting to live match...",
                    ),
            )
        }
        pendingStreamPair = a to b
        if (socketClient.state.value == BattleSocketState.READY) {
            pendingStreamPair = null
            socketClient.sendStreamSubscribe(a, b)
        } else {
            socketClient.connect()
        }
    }

    fun cancelMatchmaking() {
        val cur = _state.value.matchmaking
        pendingWaitRoomId = null
        pendingStreamPair = null
        if (cur.mode == BattleMode.STREAM) {
            socketClient.sendStreamCancel()
        } else if (cur.roomId.isNotBlank()) {
            socketClient.sendCancel(cur.roomId)
        }
        socketClient.disconnect()
        _state.update { it.copy(matchmaking = MatchmakingState()) }
    }

    override fun onCleared() {
        if (!enteringArena && _state.value.matchmaking.active) {
            cancelMatchmaking()
        }
        super.onCleared()
    }
}

package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.battle.BattleAssetPlayer
import com.uwu.animex.data.battle.BattleAssetPokemon
import com.uwu.animex.data.battle.BattleDamageEvent
import com.uwu.animex.data.battle.BattleEmojiEvent
import com.uwu.animex.data.battle.BattleMode
import com.uwu.animex.data.battle.BattlePlayerTick
import com.uwu.animex.data.battle.BattlePokemonTick
import com.uwu.animex.data.battle.BattleRealtimeEvent
import com.uwu.animex.data.battle.BattleResult
import com.uwu.animex.data.battle.BattleRoomInfo
import com.uwu.animex.data.battle.BattleSkill
import com.uwu.animex.data.battle.BattleSkillEvent
import com.uwu.animex.data.battle.BattleSocketState
import com.uwu.animex.data.battle.MiniBattleApi
import com.uwu.animex.data.battle.MiniBattleRealtimeClient
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class MiniBattleArenaUiState(
    val roomId: String,
    val mode: BattleMode,
    val socketState: BattleSocketState = BattleSocketState.CONNECTING,
    val loadingPhase: Boolean = true,
    val myLoadProgress: Int = 0,
    val enemyLoadProgress: Int = 0,
    val roomInfo: BattleRoomInfo = BattleRoomInfo(roomId),
    val myPlayer: BattleAssetPlayer? = null,
    val enemyPlayer: BattleAssetPlayer? = null,
    val myTick: BattlePlayerTick? = null,
    val enemyTick: BattlePlayerTick? = null,
    val timer: Int = 180,
    val pingMs: Int = 0,
    val attackingPokemonId: String? = null,
    val damageEvents: List<BattleDamageEvent> = emptyList(),
    val activeSkillEvent: BattleSkillEvent? = null,
    val activeEmojiEvent: BattleEmojiEvent? = null,
    val result: BattleResult? = null,
    val error: String? = null,
) {
    val myPokemons: List<BattleAssetPokemon> get() = myPlayer?.pokemons.orEmpty()
    val enemyPokemons: List<BattleAssetPokemon> get() = enemyPlayer?.pokemons.orEmpty()

    fun tickForPokemon(
        pokemonId: String,
        enemy: Boolean,
    ): BattlePokemonTick? =
        (if (enemy) enemyTick else myTick)?.pokemons?.firstOrNull { it.id == pokemonId }
}

class MiniBattleArenaViewModel(
    private val roomId: String,
    private val mode: BattleMode,
) : ViewModel() {
    private val _state = MutableStateFlow(MiniBattleArenaUiState(roomId = roomId, mode = mode))
    val state: StateFlow<MiniBattleArenaUiState> = _state.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private val socketClient = MiniBattleRealtimeClient.shared
    private val eventSeq = AtomicLong(1L)
    private val myUserId: String get() = UserSession.userId().orEmpty()
    private var assetsRequested = false

    init {
        observeSocket()
        fetchRoomInfo()
        socketClient.connect()
    }

    private fun fetchRoomInfo() {
        viewModelScope.launch {
            val info = runSuspendCatching { MiniBattleApi.getRoomInfo(roomId) }.getOrNull()
            if (info != null) {
                _state.update { it.copy(roomInfo = info) }
            }
        }
    }

    private fun observeSocket() {
        viewModelScope.launch {
            socketClient.state.collect { st ->
                _state.update { it.copy(socketState = st) }
                if (st == BattleSocketState.READY) {
                    if (mode != BattleMode.STREAM) {
                        socketClient.sendWait(roomId)
                    }
                    if (!assetsRequested || _state.value.myPlayer == null) {
                        assetsRequested = true
                        socketClient.sendGetLoadingAssets(roomId)
                    }
                    if (mode != BattleMode.STREAM && _state.value.loadingPhase) {
                        socketClient.sendLoadingProgress(roomId, _state.value.myLoadProgress)
                    }
                    if (!_state.value.loadingPhase) {
                        socketClient.startPingLoop()
                    }
                }
            }
        }
        viewModelScope.launch {
            socketClient.events.collect { ev ->
                when (ev) {
                    is BattleRealtimeEvent.LoadingAssets -> handleLoadingAssets(ev.players)
                    is BattleRealtimeEvent.LoadingProgress -> handleLoadingProgress(ev.progressByUser)
                    BattleRealtimeEvent.LoadingDone -> {
                        _state.update { it.copy(loadingPhase = false, myLoadProgress = 100, enemyLoadProgress = 100) }
                        socketClient.startPingLoop()
                    }

                    is BattleRealtimeEvent.Tick -> handleTick(ev.timer, ev.players)
                    is BattleRealtimeEvent.Attack -> handleAttack(ev.pokemonId)
                    is BattleRealtimeEvent.AttackDamage ->
                        pushDamage(ev.pokemonId, ev.damage, ev.isCrit, ev.isGraze, isMiss = false)

                    is BattleRealtimeEvent.AttackMiss ->
                        pushDamage(ev.pokemonId, 0, isCrit = false, isGraze = false, isMiss = true)

                    is BattleRealtimeEvent.SkillUsed -> handleSkill(ev.userId, ev.skill)
                    is BattleRealtimeEvent.SkillFailed -> {
                        if (ev.message.isNotBlank()) _toasts.tryEmit(ev.message)
                    }

                    is BattleRealtimeEvent.Emoji -> handleEmoji(ev.userId, ev.emojiIndex)
                    is BattleRealtimeEvent.Pong -> _state.update { it.copy(pingMs = ev.timeMs) }
                    is BattleRealtimeEvent.BattleDone -> handleBattleDone(ev.winnerId)
                    BattleRealtimeEvent.BattleDraw -> {
                        _state.update { it.copy(loadingPhase = false, result = BattleResult.DRAW) }
                    }

                    is BattleRealtimeEvent.Error -> {
                        _toasts.tryEmit(ev.message)
                        if (ev.code == "AUTH_REQUIRED" || ev.code == "INVALID_ROOM") {
                            _state.update { it.copy(error = ev.message, loadingPhase = false) }
                        }
                    }

                    is BattleRealtimeEvent.WaitStatus,
                    is BattleRealtimeEvent.StreamWait,
                    BattleRealtimeEvent.StreamJoined,
                    is BattleRealtimeEvent.StreamReady,
                    is BattleRealtimeEvent.StreamFailed,
                    -> Unit
                }
            }
        }
    }

    private fun handleLoadingAssets(players: List<BattleAssetPlayer>) {
        val selfId = myUserId
        val mine = players.firstOrNull { it.userId == selfId } ?: players.firstOrNull()
        val enemy = players.firstOrNull { it.userId != mine?.userId }
        _state.update {
            it.copy(
                myPlayer = mine,
                enemyPlayer = enemy,
                myLoadProgress = 100,
            )
        }
        socketClient.sendLoadingProgress(roomId, 100)
    }

    private fun handleLoadingProgress(progressByUser: Map<String, Int>) {
        val selfId = _state.value.myPlayer?.userId ?: myUserId
        val myProg = progressByUser[selfId] ?: _state.value.myLoadProgress
        val enemyProg =
            progressByUser.entries.firstOrNull { it.key != selfId }?.value ?: _state.value.enemyLoadProgress
        _state.update { it.copy(myLoadProgress = myProg, enemyLoadProgress = enemyProg) }
    }

    private fun handleTick(
        timer: Int,
        players: List<BattlePlayerTick>,
    ) {
        val selfId = _state.value.myPlayer?.userId ?: myUserId
        val mine = players.firstOrNull { it.userId == selfId || !it.isEnemy }
        val enemy = players.firstOrNull { it.userId != mine?.userId }
        if (_state.value.loadingPhase) {
            socketClient.startPingLoop()
        }
        _state.update {
            it.copy(
                loadingPhase = false,
                timer = timer,
                myTick = mine ?: it.myTick,
                enemyTick = enemy ?: it.enemyTick,
            )
        }
    }

    private fun handleAttack(pokemonId: String) {
        _state.update { it.copy(attackingPokemonId = pokemonId) }
        viewModelScope.launch {
            delay(450L)
            _state.update {
                if (it.attackingPokemonId == pokemonId) it.copy(attackingPokemonId = null) else it
            }
        }
    }

    private fun pushDamage(
        pokemonId: String,
        damage: Int,
        isCrit: Boolean,
        isGraze: Boolean,
        isMiss: Boolean,
    ) {
        val ev =
            BattleDamageEvent(
                id = eventSeq.getAndIncrement(),
                pokemonId = pokemonId,
                damage = damage,
                isCrit = isCrit,
                isGraze = isGraze,
                isMiss = isMiss,
            )
        _state.update { cur -> cur.copy(damageEvents = (cur.damageEvents + ev).takeLast(6)) }
        viewModelScope.launch {
            delay(1_100L)
            _state.update { cur -> cur.copy(damageEvents = cur.damageEvents.filterNot { it.id == ev.id }) }
        }
    }

    private fun handleSkill(
        userId: String,
        skill: BattleSkill,
    ) {
        val ev = BattleSkillEvent(id = eventSeq.getAndIncrement(), userId = userId, skill = skill)
        _state.update { it.copy(activeSkillEvent = ev) }
        viewModelScope.launch {
            delay(2_200L)
            _state.update {
                if (it.activeSkillEvent?.id == ev.id) it.copy(activeSkillEvent = null) else it
            }
        }
    }

    private fun handleEmoji(
        userId: String,
        emojiIndex: Int,
    ) {
        val ev = BattleEmojiEvent(id = eventSeq.getAndIncrement(), userId = userId, emojiIndex = emojiIndex)
        _state.update { it.copy(activeEmojiEvent = ev) }
        viewModelScope.launch {
            delay(2_400L)
            _state.update {
                if (it.activeEmojiEvent?.id == ev.id) it.copy(activeEmojiEvent = null) else it
            }
        }
    }

    private fun handleBattleDone(winnerId: String) {
        val selfId = _state.value.myPlayer?.userId ?: myUserId
        val result =
            when {
                winnerId.isBlank() -> BattleResult.DRAW
                winnerId == selfId -> BattleResult.WIN
                else -> BattleResult.LOSE
            }
        _state.update { it.copy(loadingPhase = false, result = result) }
    }

    fun summon(pokemonId: String) {
        if (_state.value.result != null) return
        socketClient.sendSummon(roomId, pokemonId)
    }

    fun useSkill(skill: BattleSkill) {
        if (_state.value.result != null) return
        socketClient.sendSkill(roomId, skill)
    }

    fun sendEmoji(emojiIndex: Int) {
        if (_state.value.result != null) return
        socketClient.sendEmoji(roomId, emojiIndex)
    }

    fun disconnect() {
        socketClient.disconnect()
    }

    override fun onCleared() {
        socketClient.stopPingLoop()
        socketClient.disconnect()
        super.onCleared()
    }

    companion object {
        fun factory(
            roomId: String,
            mode: BattleMode,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { MiniBattleArenaViewModel(roomId = roomId, mode = mode) }
            }
    }
}

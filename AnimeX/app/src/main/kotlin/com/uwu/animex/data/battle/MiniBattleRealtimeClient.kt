package com.uwu.animex.data.battle

import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.network.DohDns
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.user.UserApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class BattleSocketState {
    IDLE,
    CONNECTING,
    AUTHENTICATING,
    READY,
    RECONNECTING,
    AUTH_REQUIRED,
    CLOSED,
}

sealed interface BattleRealtimeEvent {
    data class WaitStatus(
        val status: String,
        val message: String,
    ) : BattleRealtimeEvent

    data class StreamWait(
        val message: String,
    ) : BattleRealtimeEvent

    data object StreamJoined : BattleRealtimeEvent

    data class StreamReady(
        val roomId: String,
    ) : BattleRealtimeEvent

    data class StreamFailed(
        val message: String,
    ) : BattleRealtimeEvent

    data class LoadingAssets(
        val players: List<BattleAssetPlayer>,
    ) : BattleRealtimeEvent

    data class LoadingProgress(
        val progressByUser: Map<String, Int>,
    ) : BattleRealtimeEvent

    data object LoadingDone : BattleRealtimeEvent

    data class Tick(
        val timer: Int,
        val players: List<BattlePlayerTick>,
    ) : BattleRealtimeEvent

    data class Attack(
        val pokemonId: String,
    ) : BattleRealtimeEvent

    data class AttackDamage(
        val pokemonId: String,
        val damage: Int,
        val isCrit: Boolean,
        val isGraze: Boolean,
    ) : BattleRealtimeEvent

    data class AttackMiss(
        val pokemonId: String,
    ) : BattleRealtimeEvent

    data class SkillUsed(
        val userId: String,
        val skill: BattleSkill,
    ) : BattleRealtimeEvent

    data class SkillFailed(
        val message: String,
    ) : BattleRealtimeEvent

    data class Emoji(
        val userId: String,
        val emojiIndex: Int,
    ) : BattleRealtimeEvent

    data class Pong(
        val timeMs: Int,
    ) : BattleRealtimeEvent

    data class BattleDone(
        val winnerId: String,
    ) : BattleRealtimeEvent

    data object BattleDraw : BattleRealtimeEvent

    data class Error(
        val code: String,
        val message: String,
    ) : BattleRealtimeEvent
}

class MiniBattleRealtimeClient(
    private val scope: CoroutineScope,
) {
    private val wsClient by lazy {
        OkHttpClient
            .Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .dns(DohDns)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(10, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow(BattleSocketState.IDLE)
    val state: StateFlow<BattleSocketState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BattleRealtimeEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<BattleRealtimeEvent> = _events.asSharedFlow()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var closedByUser = false

    @Volatile
    private var authPending = false

    @Volatile
    private var authRecoveryUsed = false

    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var authJob: Job? = null
    private var pingJob: Job? = null

    fun connect() {
        closedByUser = false
        reconnectJob?.cancel()
        if (_state.value == BattleSocketState.READY && socket != null) return
        openSocket()
    }

    fun disconnect() {
        closedByUser = true
        reconnectJob?.cancel()
        pingJob?.cancel()
        authJob?.cancel()
        authJob = null
        authPending = false
        authRecoveryUsed = false
        try {
            socket?.close(1000, "bye")
        } catch (_: Exception) {
        }
        socket = null
        _state.value = BattleSocketState.CLOSED
    }

    fun sendWait(roomId: String): Boolean =
        sendEnvelope("do_wait", roomId)

    fun sendCancel(roomId: String): Boolean =
        sendEnvelope("do_cancel", roomId)

    fun sendStreamSubscribe(
        usernamePlayerA: String,
        usernamePlayerB: String,
    ): Boolean {
        val obj =
            JsonObject().apply {
                addProperty("event", "do_stream_subscribe")
                addProperty("usernamePlayerA", usernamePlayerA.trim())
                addProperty("usernamePlayerB", usernamePlayerB.trim())
            }
        return sendRaw(obj)
    }

    fun sendStreamCancel(): Boolean {
        val obj = JsonObject().apply { addProperty("event", "do_stream_cancel") }
        return sendRaw(obj)
    }

    fun sendGetLoadingAssets(roomId: String): Boolean =
        sendEnvelope("get_loading_assets", roomId)

    fun sendLoadingProgress(
        roomId: String,
        progress: Int,
    ): Boolean =
        sendEnvelope("do_loading", roomId) {
            addProperty("loadingProgress", progress.coerceIn(0, 100))
        }

    fun sendSummon(
        roomId: String,
        pokemonId: String,
    ): Boolean =
        sendEnvelope("do_battle_summon", roomId) {
            addProperty("pokemonId", pokemonId)
        }

    fun sendSkill(
        roomId: String,
        skill: BattleSkill,
    ): Boolean =
        sendEnvelope("do_battle_skill", roomId) {
            addProperty("skill", skill.wireKey)
        }

    fun sendEmoji(
        roomId: String,
        emojiIndex: Int,
    ): Boolean =
        sendEnvelope("do_battle_emoji", roomId) {
            addProperty("emojiIndex", emojiIndex)
        }

    fun sendPing(): Boolean {
        val obj = JsonObject().apply { addProperty("event", "do_battle_ping") }
        return sendRaw(obj)
    }

    fun startPingLoop() {
        if (pingJob?.isActive == true) return
        pingJob =
            scope.launch {
                while (isActive && !closedByUser) {
                    if (_state.value == BattleSocketState.READY) {
                        sendPing()
                    }
                    delay(5_000L)
                }
            }
    }

    fun stopPingLoop() {
        pingJob?.cancel()
        pingJob = null
    }

    private fun sendEnvelope(
        event: String,
        roomId: String,
        extra: JsonObject.() -> Unit = {},
    ): Boolean {
        val obj =
            JsonObject().apply {
                addProperty("event", event)
                if (roomId.isNotBlank()) addProperty("roomId", roomId)
                extra()
            }
        return sendRaw(obj)
    }

    private fun sendRaw(obj: JsonObject): Boolean {
        val active = socket ?: return false
        if (_state.value != BattleSocketState.READY) return false
        return try {
            active.send(obj.toString())
        } catch (_: Exception) {
            false
        }
    }

    private fun openSocket() {
        authJob?.cancel()
        authJob = null
        try {
            socket?.cancel()
        } catch (_: Exception) {
        }
        socket = null
        authPending = false
        authRecoveryUsed = false
        _state.value =
            if (reconnectAttempt == 0) BattleSocketState.CONNECTING else BattleSocketState.RECONNECTING

        val url = NativeCore.path(NativeCore.TV_REALTIME_URL)
        if (url.isBlank()) {
            _state.value = BattleSocketState.CLOSED
            _events.tryEmit(BattleRealtimeEvent.Error("CONFIG_MISSING", "Realtime server unavailable"))
            return
        }
        val request =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", BATTLE_WS_UA)
                .header("X-Animein-Client", "android")
                .build()

        socket =
            wsClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(
                        webSocket: WebSocket,
                        response: Response,
                    ) {
                        if (closedByUser || webSocket !== socket) {
                            webSocket.close(1000, "closed")
                            return
                        }
                        reconnectAttempt = 0
                        authPending = false
                        authRecoveryUsed = false
                        triggerAuthenticate(webSocket, forceRefresh = false)
                    }

                    override fun onMessage(
                        webSocket: WebSocket,
                        text: String,
                    ) {
                        if (webSocket !== socket) return
                        handleIncoming(webSocket, text)
                    }

                    override fun onClosing(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String,
                    ) {
                        webSocket.close(code, reason)
                    }

                    override fun onClosed(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String,
                    ) {
                        if (webSocket !== socket) return
                        pingJob?.cancel()
                        if (!closedByUser) scheduleReconnect()
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        if (webSocket !== socket) return
                        Log.w(TAG, "Battle WS failure: ${t.message}")
                        pingJob?.cancel()
                        if (!closedByUser) scheduleReconnect()
                    }
                },
            )
    }

    private fun triggerAuthenticate(
        webSocket: WebSocket,
        forceRefresh: Boolean,
    ) {
        if (closedByUser || socket !== webSocket || authPending) return
        authPending = true
        authJob?.cancel()
        authJob =
            scope.launch {
                try {
                    authenticate(webSocket, forceRefresh)
                } finally {
                    authPending = false
                }
            }
    }

    private suspend fun authenticate(
        webSocket: WebSocket,
        forceRefresh: Boolean,
    ) {
        if (closedByUser || socket !== webSocket) return
        _state.value = BattleSocketState.AUTHENTICATING
        val token = UserApi.ensureAccessToken(forceRefresh = forceRefresh)
        if (closedByUser || socket !== webSocket) return
        if (token.isNullOrBlank()) {
            _state.value = BattleSocketState.AUTH_REQUIRED
            _events.tryEmit(BattleRealtimeEvent.Error("AUTH_REQUIRED", "Login required"))
            return
        }
        val payload =
            JsonObject().apply {
                addProperty("event", "auth")
                addProperty("access_token", token)
            }
        webSocket.send(payload.toString())
    }

    private fun scheduleReconnect() {
        if (closedByUser) return
        reconnectJob?.cancel()
        val attempt = (++reconnectAttempt).coerceAtMost(6)
        val delayMs = (1_000L * (1 shl (attempt - 1))).coerceAtMost(15_000L)
        _state.value = BattleSocketState.RECONNECTING
        reconnectJob =
            scope.launch {
                delay(delayMs)
                if (!closedByUser) openSocket()
            }
    }

    private fun handleIncoming(
        webSocket: WebSocket,
        raw: String,
    ) {
        val json =
            try {
                JsonParser.parseString(raw).asJsonObject
            } catch (_: Exception) {
                return
            }
        val event = json.optString("event")
        when (event) {
            "auth_ok" -> {
                _state.value = BattleSocketState.READY
            }

            "auth_expiring" -> {
                triggerAuthenticate(webSocket, forceRefresh = true)
            }

            "auth_error", "auth_required" -> {
                if (!authRecoveryUsed) {
                    authRecoveryUsed = true
                    triggerAuthenticate(webSocket, forceRefresh = true)
                } else {
                    _state.value = BattleSocketState.AUTH_REQUIRED
                    _events.tryEmit(
                        BattleRealtimeEvent.Error(
                            event.uppercase(),
                            json.optString("message").ifBlank { "Authentication required" },
                        ),
                    )
                }
            }

            "error" -> {
                _events.tryEmit(
                    BattleRealtimeEvent.Error(
                        json.optString("code").ifBlank { "ERROR" },
                        json.optString("message").ifBlank { "Server error" },
                    ),
                )
            }

            "wait" -> _events.tryEmit(BattleRealtimeEvent.WaitStatus("WAIT", json.optString("message")))
            "wait_done" -> _events.tryEmit(BattleRealtimeEvent.WaitStatus("DONE", json.optString("message")))
            "wait_cancel" -> _events.tryEmit(BattleRealtimeEvent.WaitStatus("CANCEL", json.optString("message")))
            "wait_failed" -> _events.tryEmit(BattleRealtimeEvent.WaitStatus("FAILED", json.optString("message")))
            "wait_reconnect" ->
                _events.tryEmit(BattleRealtimeEvent.WaitStatus("RECONNECT", json.optString("status")))

            "stream_wait" -> _events.tryEmit(BattleRealtimeEvent.StreamWait(json.optString("message")))
            "stream_joined" -> _events.tryEmit(BattleRealtimeEvent.StreamJoined)
            "stream_ready" -> _events.tryEmit(BattleRealtimeEvent.StreamReady(json.optString("roomId")))
            "stream_failed" -> _events.tryEmit(BattleRealtimeEvent.StreamFailed(json.optString("message")))

            "loading_assets" -> {
                val data = json.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return
                _events.tryEmit(BattleRealtimeEvent.LoadingAssets(MiniBattleApi.parseLoadingAssets(data)))
            }

            "loading_progress" -> {
                val arr = json.get("data")?.takeIf { it.isJsonArray }?.asJsonArray ?: return
                val map =
                    buildMap {
                        for (el in arr) {
                            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                            val uid = obj.optString("userId")
                            if (uid.isNotBlank()) put(uid, obj.optInt("progress"))
                        }
                    }
                _events.tryEmit(BattleRealtimeEvent.LoadingProgress(map))
            }

            "loading_done" -> _events.tryEmit(BattleRealtimeEvent.LoadingDone)

            "battle_tick" -> {
                val timer = json.optInt("timer")
                val playersArr = json.get("players")?.takeIf { it.isJsonArray }?.asJsonArray
                _events.tryEmit(BattleRealtimeEvent.Tick(timer, parseTickPlayers(playersArr)))
            }

            "battle_attack" -> {
                _events.tryEmit(BattleRealtimeEvent.Attack(json.optString("pokemonId")))
            }

            "battle_attack_damage" -> {
                _events.tryEmit(
                    BattleRealtimeEvent.AttackDamage(
                        pokemonId = json.optString("pokemonId"),
                        damage = json.optInt("damage"),
                        isCrit = json.optBool("isCrit"),
                        isGraze = json.optBool("isGraze"),
                    ),
                )
            }

            "battle_attack_miss" -> {
                _events.tryEmit(BattleRealtimeEvent.AttackMiss(json.optString("pokemonId")))
            }

            "battle_skill" -> {
                val skill = BattleSkill.fromWire(json.optString("skill")) ?: return
                _events.tryEmit(BattleRealtimeEvent.SkillUsed(json.optString("userId"), skill))
            }

            "battle_skill_failed" -> {
                _events.tryEmit(BattleRealtimeEvent.SkillFailed(json.optString("message")))
            }

            "battle_emoji" -> {
                _events.tryEmit(
                    BattleRealtimeEvent.Emoji(
                        userId = json.optString("userId"),
                        emojiIndex = json.optInt("emojiIndex"),
                    ),
                )
            }

            "battle_pong" -> {
                _events.tryEmit(BattleRealtimeEvent.Pong(json.optInt("time")))
            }

            "battle_done" -> {
                _events.tryEmit(BattleRealtimeEvent.BattleDone(json.optString("winnerId")))
            }

            "battle_draw" -> {
                _events.tryEmit(BattleRealtimeEvent.BattleDraw)
            }
        }
    }

    private fun parseTickPlayers(arr: JsonArray?): List<BattlePlayerTick> {
        if (arr == null) return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val pArr = obj.get("pokemons")?.takeIf { it.isJsonArray }?.asJsonArray
                val pokemons =
                    buildList {
                        if (pArr != null) {
                            for (pEl in pArr) {
                                val pObj = pEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                                add(
                                    BattlePokemonTick(
                                        id = pObj.optString("id"),
                                        cp = pObj.optInt("cp"),
                                        hp = pObj.optInt("hp"),
                                        maxHp = pObj.optInt("maxHp", 1).coerceAtLeast(1),
                                        mp = pObj.optInt("mp"),
                                        maxMp = pObj.optInt("maxMp", 1).coerceAtLeast(1),
                                        position = pObj.optInt("position"),
                                        isPlay = pObj.optBool("isPlay"),
                                        isLose = pObj.optBool("isLose"),
                                    ),
                                )
                            }
                        }
                    }
                add(
                    BattlePlayerTick(
                        userId = obj.optString("userId"),
                        mp = obj.optInt("mp"),
                        maxMp = obj.optInt("maxMp", 100).coerceAtLeast(1),
                        isEnemy = obj.optBool("isEnemy"),
                        pokemons = pokemons,
                    ),
                )
            }
        }
    }

    private fun JsonObject.optString(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()

    private fun JsonObject.optInt(
        key: String,
        default: Int = 0,
    ): Int {
        val prim = get(key)?.takeIf { it.isJsonPrimitive } ?: return default
        return try {
            prim.asInt
        } catch (_: Exception) {
            prim.asString.trim().toIntOrNull() ?: default
        }
    }

    private fun JsonObject.optBool(
        key: String,
        default: Boolean = false,
    ): Boolean {
        val prim = get(key)?.takeIf { it.isJsonPrimitive } ?: return default
        return try {
            prim.asBoolean
        } catch (_: Exception) {
            prim.asString.trim().equals("true", ignoreCase = true)
        }
    }

    companion object {
        private const val TAG = "MiniBattleWS"
        private const val BATTLE_WS_UA = "okhttp/4.12.0"

        val shared: MiniBattleRealtimeClient by lazy {
            MiniBattleRealtimeClient(CoroutineScope(SupervisorJob() + Dispatchers.IO))
        }
    }
}

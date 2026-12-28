package com.uwu.animex.data.tv

import android.os.SystemClock
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.network.DohDns
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class TvConnectionState {
    IDLE,
    CONNECTING,
    AUTHENTICATING,
    CONNECTED,
    RECONNECTING,
    AUTH_REQUIRED,
    DISCONNECTED,
}

sealed interface TvRealtimeEvent {
    data class Snapshot(
        val state: TvState,
    ) : TvRealtimeEvent

    data class Presence(
        val viewerCount: Int,
    ) : TvRealtimeEvent

    data class CommentCreated(
        val comment: TvComment,
    ) : TvRealtimeEvent

    data class LoveBatch(
        val count: Int,
        val batchId: String? = null,
    ) : TvRealtimeEvent

    data class TimeSynced(
        val serverNowMs: Long,
    ) : TvRealtimeEvent

    data class VoteSnapshot(
        val snapshot: TvVoteSnapshot,
    ) : TvRealtimeEvent

    data class Ack(
        val operation: String,
        val status: String,
        val requestId: String?,
        val voteSnapshot: TvVoteSnapshot? = null,
    ) : TvRealtimeEvent

    data class VoteError(
        val code: String,
        val message: String,
        val requestId: String? = null,
        val retryAfterMs: Long = 0L,
    ) : TvRealtimeEvent

    data class Error(
        val code: String,
        val message: String,
        val retryAfterMs: Long = 0L,
        val requestId: String? = null,
    ) : TvRealtimeEvent

    data class StateVersionChanged(
        val newVersion: Long,
    ) : TvRealtimeEvent
}

class TvRealtimeClient(
    private val scope: CoroutineScope,
    private val clock: TvClock,
    private val channelId: String = TvState.DEFAULT_CHANNEL_ID,
) {
    private val gson = Gson()
    private val wsClient by lazy {
        NetworkModule.client
            .newBuilder()
            .apply {
                interceptors().clear()
                networkInterceptors().clear()
            }.connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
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

    private val _connectionState = MutableStateFlow(TvConnectionState.IDLE)
    val connectionState: StateFlow<TvConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<TvRealtimeEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<TvRealtimeEvent> = _events.asSharedFlow()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var closedByUser = false

    @Volatile
    private var joined = false

    @Volatile
    private var pendingTimeRequestId: String? = null

    @Volatile
    private var pendingTimeSentMono: Long = 0L

    @Volatile
    private var lastStateVersion: Long = -1L

    @Volatile
    private var sentAccessToken: String? = null

    @Volatile
    private var authPending = false

    @Volatile
    private var authRecoveryUsed = false

    private val reconnectAttempt = AtomicInteger(0)
    private var reconnectJob: Job? = null
    private var timeSyncJob: Job? = null
    private var authJob: Job? = null
    private var authTimeoutJob: Job? = null

    fun connect() {
        closedByUser = false
        reconnectJob?.cancel()
        openSocket()
    }

    fun disconnect() {
        closedByUser = true
        reconnectJob?.cancel()
        timeSyncJob?.cancel()
        authJob?.cancel()
        authJob = null
        authTimeoutJob?.cancel()
        authTimeoutJob = null
        if (joined) {
            sendJson(baseEnvelope("tv.leave"))
        }
        joined = false
        sentAccessToken = null
        authPending = false
        authRecoveryUsed = false
        val _ = runCatching { socket?.close(1000, "bye") }
        socket = null
        _connectionState.value = TvConnectionState.DISCONNECTED
    }

    fun requestState() {
        if (!joined) {
            sendJson(baseEnvelope("tv.join"))
        } else {
            sendJson(baseEnvelope("tv.get_state"))
        }
    }

    fun sendTimeSync() {
        val reqId = newRequestId()
        val mono = SystemClock.elapsedRealtime()
        pendingTimeRequestId = reqId
        pendingTimeSentMono = mono
        val obj =
            JsonObject().apply {
                addProperty("event", "tv.time")
                addProperty("request_id", reqId)
                addProperty("client_sent_monotonic_ms", mono)
            }
        sendJson(obj)
    }

    fun sendComment(
        slotId: String,
        text: String,
    ): String? {
        if (!joined || slotId.isBlank() || text.isBlank()) return null
        val reqId = newRequestId()
        val obj =
            baseEnvelope("tv.comment.send", reqId).apply {
                addProperty("slot_id", slotId)
                addProperty("text", text)
            }
        return if (sendJson(obj)) reqId else null
    }

    fun sendLove(
        slotId: String,
        count: Int,
    ): Boolean {
        if (!joined || slotId.isBlank() || count <= 0) return false
        val obj =
            baseEnvelope("tv.love.send").apply {
                addProperty("slot_id", slotId)
                addProperty("count", count)
            }
        return sendJson(obj)
    }

    fun sendVoteGetState(slotId: String): String? {
        if (!joined || slotId.isBlank()) return null
        val reqId = newRequestId()
        val obj =
            baseEnvelope("tv.vote.get_state", reqId).apply {
                addProperty("slot_id", slotId)
            }
        return if (sendJson(obj)) reqId else null
    }

    fun sendVoteCast(
        slotId: String,
        roundId: String,
        episodeId: String,
    ): String? {
        if (!joined || slotId.isBlank() || roundId.isBlank() || episodeId.isBlank()) return null
        val reqId = newRequestId()
        val obj =
            baseEnvelope("tv.vote.cast", reqId).apply {
                addProperty("slot_id", slotId)
                addProperty("round_id", roundId)
                addProperty("episode_id", episodeId)
            }
        return if (sendJson(obj)) reqId else null
    }

    fun sendVoteCancel(
        slotId: String,
        roundId: String,
        episodeId: String,
    ): String? {
        if (!joined || slotId.isBlank() || roundId.isBlank() || episodeId.isBlank()) return null
        val reqId = newRequestId()
        val obj =
            baseEnvelope("tv.vote.cancel", reqId).apply {
                addProperty("slot_id", slotId)
                addProperty("round_id", roundId)
                addProperty("episode_id", episodeId)
            }
        return if (sendJson(obj)) reqId else null
    }

    fun sendVoteHeartbeat(slotId: String): String? {
        if (!joined || slotId.isBlank()) return null
        val reqId = newRequestId()
        val obj =
            baseEnvelope("tv.vote.heartbeat", reqId).apply {
                addProperty("slot_id", slotId)
            }
        return if (sendJson(obj)) reqId else null
    }

    private fun openSocket() {
        authJob?.cancel()
        authJob = null
        authTimeoutJob?.cancel()
        authTimeoutJob = null
        val _ = runCatching { socket?.cancel() }
        socket = null
        joined = false
        sentAccessToken = null
        authPending = false
        authRecoveryUsed = false
        _connectionState.value =
            if (reconnectAttempt.get() == 0) TvConnectionState.CONNECTING else TvConnectionState.RECONNECTING

        val url = NativeCore.path(NativeCore.TV_REALTIME_URL).ifBlank { "wss://alpha-realtime.animein.net/" }
        val request =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", ANIMEIN_WS_UA)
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
                        reconnectAttempt.set(0)
                        sentAccessToken = null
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
                        joined = false
                        timeSyncJob?.cancel()
                        authTimeoutJob?.cancel()
                        authTimeoutJob = null
                        if (!closedByUser) scheduleReconnect()
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        if (webSocket !== socket) return
                        Log.w(TAG, "WS failure: ${t.message}")
                        joined = false
                        timeSyncJob?.cancel()
                        authTimeoutJob?.cancel()
                        authTimeoutJob = null
                        if (!closedByUser) scheduleReconnect()
                    }
                },
            )
    }

    private fun triggerAuthenticate(
        webSocket: WebSocket,
        forceRefresh: Boolean,
        silent: Boolean = false,
    ) {
        if (closedByUser || socket !== webSocket) return
        if (authPending) return
        authPending = true
        authJob?.cancel()
        authJob =
            scope.launch {
                try {
                    authenticate(webSocket, forceRefresh = forceRefresh, silent = silent)
                } finally {
                    authPending = false
                }
            }
    }

    private suspend fun authenticate(
        webSocket: WebSocket,
        forceRefresh: Boolean,
        silent: Boolean = false,
    ) {
        if (closedByUser || socket !== webSocket) return
        if (!silent) {
            _connectionState.value = TvConnectionState.AUTHENTICATING
        }
        val token = UserApi.ensureAccessToken(forceRefresh = forceRefresh)
        if (closedByUser || socket !== webSocket) return
        if (token.isNullOrBlank()) {
            sentAccessToken = null
            authTimeoutJob?.cancel()
            authTimeoutJob = null
            _connectionState.value = TvConnectionState.AUTH_REQUIRED
            return
        }
        sentAccessToken = token
        val authPayload =
            JsonObject().apply {
                addProperty("event", "auth")
                addProperty("access_token", token)
            }
        if (webSocket.send(authPayload.toString())) {
            scheduleAuthTimeout(webSocket, silent = silent)
        }
    }

    private fun scheduleAuthTimeout(
        webSocket: WebSocket,
        silent: Boolean,
    ) {
        authTimeoutJob?.cancel()
        authTimeoutJob =
            scope.launch {
                delay(AUTH_TIMEOUT_MS)
                if (closedByUser || socket !== webSocket) return@launch
                Log.w(TAG, "WS auth timeout after ${AUTH_TIMEOUT_MS}ms")
                if (!authRecoveryUsed && UserSession.isLoggedIn()) {
                    authRecoveryUsed = true
                    triggerAuthenticate(webSocket, forceRefresh = true, silent = silent)
                } else {
                    val _ = runCatching { webSocket.close(1008, "auth_timeout") }
                    scheduleReconnect()
                }
            }
    }

    private fun handleIncoming(
        webSocket: WebSocket,
        raw: String,
    ) {
        if (webSocket !== socket) return
        val root =
            runCatching { JsonParser.parseString(raw) }
                .getOrNull()
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject ?: return

        val event = root.str("event").orEmpty()
        val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()

        when (event) {
            "auth_ok" -> {
                authTimeoutJob?.cancel()
                authTimeoutJob = null
                val wasJoined = joined
                authPending = false
                authRecoveryUsed = false
                _connectionState.value = TvConnectionState.CONNECTED
                joined = true
                if (!wasJoined) {
                    sendJson(baseEnvelope("tv.join"))
                    sendTimeSync()
                    startPeriodicTimeSync()
                }
            }

            "auth_expiring" -> {
                if (!authPending && UserSession.isLoggedIn()) {
                    triggerAuthenticate(webSocket, forceRefresh = true, silent = joined)
                }
            }

            "auth_required" -> {
                // Server sends auth_required immediately on connect; only authenticate if not already sent
                if (sentAccessToken == null && !authPending) {
                    if (UserSession.isLoggedIn()) {
                        triggerAuthenticate(webSocket, forceRefresh = false)
                    } else {
                        _connectionState.value = TvConnectionState.AUTH_REQUIRED
                    }
                }
            }

            "auth_error" -> {
                authTimeoutJob?.cancel()
                authTimeoutJob = null
                joined = false
                authPending = false
                if (!authRecoveryUsed && UserSession.isLoggedIn()) {
                    authRecoveryUsed = true
                    triggerAuthenticate(webSocket, forceRefresh = true)
                } else {
                    _connectionState.value = TvConnectionState.AUTH_REQUIRED
                }
            }

            "tv.snapshot" -> {
                val state = runCatching { gson.fromJson(data, TvState::class.java) }.getOrNull() ?: return
                if (state.serverTimeMs > 0L) clock.seedFromServerTime(state.serverTimeMs)
                lastStateVersion = state.stateVersion
                _events.tryEmit(TvRealtimeEvent.Snapshot(state))
            }

            "tv.sync" -> {
                val eventChannel = data.str("channel_id")
                if (!eventChannel.isNullOrBlank() && eventChannel != channelId) return
                val serverTime = data.longVal("server_time_ms")
                if (serverTime > 0L) clock.seedFromServerTime(serverTime)
                val ver = data.longVal("state_version")
                if (ver > 0L && lastStateVersion >= 0L && ver != lastStateVersion) {
                    lastStateVersion = ver
                    sendJson(baseEnvelope("tv.get_state"))
                    _events.tryEmit(TvRealtimeEvent.StateVersionChanged(ver))
                } else if (serverTime > 0L) {
                    _events.tryEmit(TvRealtimeEvent.TimeSynced(clock.nowServerMs()))
                }
            }

            "tv.presence" -> {
                val eventChannel = data.str("channel_id")
                if (!eventChannel.isNullOrBlank() && eventChannel != channelId) return
                val count = data.intVal("viewer_count").coerceAtLeast(0)
                _events.tryEmit(TvRealtimeEvent.Presence(count))
            }

            "tv.comment.created" -> {
                val text = data.str("text").orEmpty()
                if (text.isBlank()) return
                val id = data.str("id") ?: UUID.randomUUID().toString()
                val userId = data.str("user_id")
                val userName = data.str("user_name").orEmpty().ifBlank { "Viewer" }
                val userPokemon = data.str("user_pokemon")
                val createdAt = data.longVal("created_at_ms").takeIf { it > 0L } ?: System.currentTimeMillis()
                val clientReqId = data.str("client_request_id")
                val isMine = !userId.isNullOrBlank() && userId == UserSession.userId()
                _events.tryEmit(
                    TvRealtimeEvent.CommentCreated(
                        TvComment(
                            id = id,
                            text = text,
                            userId = userId,
                            userName = userName,
                            userPokemon = userPokemon,
                            createdAtMs = createdAt,
                            clientRequestId = clientReqId,
                            isMine = isMine,
                        ),
                    ),
                )
            }

            "tv.love.batch" -> {
                val count = data.intVal("count").coerceAtLeast(1)
                val batchId = data.str("batch_id")
                _events.tryEmit(TvRealtimeEvent.LoveBatch(count = count, batchId = batchId))
            }

            "tv.time" -> {
                val reqId = root.str("request_id")
                val sentMono = root.longVal("client_sent_monotonic_ms")
                if (reqId != null && reqId == pendingTimeRequestId && sentMono == pendingTimeSentMono) {
                    val serverRecv = root.longVal("server_received_at_ms")
                    val serverSent = root.longVal("server_sent_at_ms")
                    pendingTimeRequestId = null
                    if (clock.applyTimeSample(sentMono, serverRecv, serverSent)) {
                        _events.tryEmit(TvRealtimeEvent.TimeSynced(clock.nowServerMs()))
                    }
                }
            }

            "tv.vote.snapshot" -> {
                val snap = TvVoteSnapshot.parse(data, expectedChannelId = channelId) ?: return
                _events.tryEmit(TvRealtimeEvent.VoteSnapshot(snap))
            }

            "tv.ack" -> {
                val op = data.str("operation").orEmpty()
                val status = data.str("status").orEmpty()
                val reqId = root.str("request_id") ?: data.str("request_id")
                val voteSnap =
                    data
                        .get("snapshot")
                        ?.takeIf { it.isJsonObject }
                        ?.asJsonObject
                        ?.let { TvVoteSnapshot.parse(it, expectedChannelId = channelId) }
                _events.tryEmit(TvRealtimeEvent.Ack(op, status, reqId, voteSnap))
            }

            "tv.vote.error" -> {
                val code = data.str("code") ?: root.str("code").orEmpty()
                val msg = data.str("message") ?: root.str("message").orEmpty()
                val reqId = root.str("request_id") ?: data.str("request_id")
                val retryAfter =
                    data.longVal("retry_after_ms").takeIf { it > 0L }
                        ?: root.longVal("retry_after_ms").coerceAtLeast(0L)
                _events.tryEmit(TvRealtimeEvent.VoteError(code, msg, reqId, retryAfter))
            }

            "tv.error" -> {
                val code = data.str("code") ?: root.str("code").orEmpty()
                val msg = data.str("message") ?: root.str("message").orEmpty()
                val reqId = root.str("request_id") ?: data.str("request_id")
                val retryAfter =
                    data.longVal("retry_after_ms").takeIf { it > 0L }
                        ?: root.longVal("retry_after_ms").coerceAtLeast(0L)
                if (code == "NOT_JOINED") {
                    sendJson(baseEnvelope("tv.join"))
                } else if (code == "STALE_SLOT" || code == "CHANNEL_OFF_AIR") {
                    sendJson(baseEnvelope("tv.get_state"))
                }
                _events.tryEmit(TvRealtimeEvent.Error(code, msg, retryAfter, reqId))
            }
        }
    }

    private fun startPeriodicTimeSync() {
        timeSyncJob?.cancel()
        timeSyncJob =
            scope.launch {
                while (isActive && !closedByUser) {
                    delay(30_000L)
                    if (joined) sendTimeSync()
                }
            }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob =
            scope.launch {
                val attempt = reconnectAttempt.incrementAndGet()
                val backoffMs = (1_500L shl (attempt - 1).coerceAtMost(3)).coerceAtMost(15_000L)
                _connectionState.value = TvConnectionState.RECONNECTING
                delay(backoffMs)
                if (!closedByUser) openSocket()
            }
    }

    private fun baseEnvelope(
        event: String,
        requestId: String = newRequestId(),
    ): JsonObject =
        JsonObject().apply {
            addProperty("event", event)
            addProperty("request_id", requestId)
            addProperty("channel_id", channelId)
        }

    private fun sendJson(obj: JsonObject): Boolean =
        runCatching { socket?.send(obj.toString()) == true }.getOrDefault(false)

    private fun newRequestId(): String = UUID.randomUUID().toString()

    private fun JsonObject.str(key: String): String? =
        get(key)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun JsonObject.longVal(key: String): Long =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asLong }.getOrNull() ?: prim.asString.trim().toLongOrNull()
        } ?: 0L

    private fun JsonObject.intVal(key: String): Int =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
        } ?: 0

    companion object {
        private const val TAG = "TvRealtimeClient"
        private const val AUTH_TIMEOUT_MS = 15_000L
        private const val ANIMEIN_WS_UA =
            "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36 ANIMEIN/${UserApi.APK_VER}"
    }
}

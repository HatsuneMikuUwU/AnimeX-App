package com.uwu.animex.data.discord

import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.random.Random

data class DiscordActivitySnapshot(
    val animeTitle: String,
    val episodeLabel: String? = null,
    val episodeTitle: String? = null,
    val posterUrl: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLive: Boolean = false,
)

object DiscordRpcManager {
    private const val API_URL = "https://discord.com/api/v10/"
    private const val GATEWAY_URL = "wss://gateway.discord.gg"
    private const val GATEWAY_QUERY = "/?v=10&encoding=json"
    private const val APPLICATION_ID = "1582750342343430370"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36"

    private const val OP_DISPATCH = 0
    private const val OP_HEARTBEAT = 1
    private const val OP_IDENTIFY = 2
    private const val OP_PRESENCE_UPDATE = 3
    private const val OP_RESUME = 6
    private const val OP_RECONNECT = 7
    private const val OP_INVALID_SESSION = 9
    private const val OP_HELLO = 10
    private const val OP_HEARTBEAT_ACK = 11

    private const val ACTIVITY_TYPE_WATCHING = 3
    private const val MAX_TEXT_LENGTH = 128

    private const val CLOSE_KEEP_SESSION = 4000
    private const val CLOSE_AUTH_FAILED = 4004
    private const val CLOSE_INVALID_SEQ = 4007
    private const val CLOSE_SESSION_TIMEOUT = 4009

    private const val RECONNECT_MIN_DELAY_MS = 1_500L
    private const val RECONNECT_MAX_DELAY_MS = 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val externalAssetCache = ConcurrentHashMap<String, String>()
    private val sequence = AtomicInteger(-1)

    // Standalone OkHttpClient for Discord Gateway WebSocket (no HTTP retry/rate-limit interceptors).
    private val gatewayClient by lazy {
        okhttp3.OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    private val _statusText = MutableStateFlow<String?>(null)
    val statusText: StateFlow<String?> = _statusText.asStateFlow()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var ready = false

    @Volatile
    private var activeToken: String? = null

    @Volatile
    private var sessionId: String? = null

    @Volatile
    private var resumeUrl: String? = null

    @Volatile
    private var userStatus: String = "online"

    @Volatile
    private var heartbeatAcked = true

    @Volatile
    private var authRefused = false

    @Volatile
    private var failedConnects = 0

    @Volatile
    private var latestSnapshot: DiscordActivitySnapshot? = null

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var idleDisconnectJob: Job? = null
    private var presencePushJob: Job? = null

    suspend fun validateToken(rawToken: String): Result<String> =
        withContext(Dispatchers.IO) {
            val token = rawToken.trim().removeSurrounding("\"")
            if (token.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Token kosong"))
            }
            runCatching {
                val req =
                    Request
                        .Builder()
                        .url("${API_URL}users/@me")
                        .header("Authorization", token)
                        .header("User-Agent", USER_AGENT)
                        .get()
                        .build()
                NetworkModule.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IOException("HTTP ${resp.code}")
                    }
                    val body = resp.body.string()
                    val obj = JSONObject(body)
                    val globalName = obj.optString("global_name").takeIf { !obj.isNull("global_name") && it.isNotBlank() }
                    globalName ?: obj.getString("username")
                }
            }
        }

    fun updateActivity(snapshot: DiscordActivitySnapshot) {
        if (!snapshot.isPlaying) {
            clearActivity()
            return
        }
        latestSnapshot = snapshot
        val cfg = DiscordRpcPrefs.settings.value
        if (!cfg.enabled || !cfg.isLoggedIn) return
        idleDisconnectJob?.cancel()
        idleDisconnectJob = null
        scope.launch {
            ensureConnected(cfg.token)
            if (ready) {
                pushPresence(cfg, snapshot)
            }
        }
    }

    fun repushLatest() {
        val snap = latestSnapshot ?: return
        val cfg = DiscordRpcPrefs.settings.value
        if (!cfg.enabled || !cfg.isLoggedIn || !snap.isPlaying) return
        idleDisconnectJob?.cancel()
        idleDisconnectJob = null
        scope.launch {
            ensureConnected(cfg.token)
            if (ready) {
                pushPresence(cfg, snap)
            }
        }
    }

    fun clearActivity() {
        latestSnapshot = null
        presencePushJob?.cancel()
        if (ready && socket != null) {
            sendPresenceJson(null)
            _statusText.value = null
        }
        idleDisconnectJob?.cancel()
        idleDisconnectJob =
            scope.launch {
                delay(15_000L)
                if (latestSnapshot == null) {
                    disconnect()
                }
            }
    }

    fun disconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        idleDisconnectJob?.cancel()
        idleDisconnectJob = null
        presencePushJob?.cancel()
        presencePushJob = null
        ready = false
        sessionId = null
        resumeUrl = null
        sequence.set(-1)
        failedConnects = 0
        authRefused = false
        _statusText.value = null
        val current = socket
        socket = null
        closeQuietly(current, 1000, "Client disconnect")
    }

    @Synchronized
    private fun ensureConnected(token: String) {
        if (token != activeToken) {
            disconnect()
            activeToken = token
        }
        if (authRefused || socket != null || reconnectJob?.isActive == true) return

        _statusText.value = "Gateway: Connecting…"
        val resume = !sessionId.isNullOrBlank() && !resumeUrl.isNullOrBlank()
        val url = (if (resume) resumeUrl else GATEWAY_URL) + GATEWAY_QUERY
        val req =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

        val ws =
            gatewayClient.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onMessage(
                        webSocket: WebSocket,
                        text: String,
                    ) {
                        if (webSocket !== socket) return
                        scope.launch { handleMessage(text) }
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
                        if (code != 1000) {
                            _statusText.value = "Gateway closed ($code)${if (reason.isNotBlank()) ": $reason" else ""}"
                        }
                        handleDisconnect(code)
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        if (webSocket !== socket) return
                        _statusText.value = "Gateway error: ${t.javaClass.simpleName}"
                        handleDisconnect(CLOSE_KEEP_SESSION)
                    }
                },
            )
        socket = ws
    }

    private fun handleMessage(text: String) {
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        if (!msg.isNull("s")) {
            val s = msg.optInt("s", -1)
            if (s >= 0) sequence.set(s)
        }
        when (msg.optInt("op", -1)) {
            OP_HELLO -> {
                val intervalMs = msg.optJSONObject("d")?.optLong("heartbeat_interval", 41_250L) ?: 41_250L
                startHeartbeat(intervalMs)
                if (!sessionId.isNullOrBlank() && sequence.get() >= 0) {
                    sendResume()
                } else {
                    sendIdentify()
                }
            }
            OP_HEARTBEAT -> sendHeartbeat()
            OP_HEARTBEAT_ACK -> heartbeatAcked = true
            OP_RECONNECT -> {
                val current = socket
                socket = null
                closeQuietly(current, CLOSE_KEEP_SESSION, "Reconnect requested")
                handleDisconnect(CLOSE_KEEP_SESSION)
            }
            OP_INVALID_SESSION -> {
                val resumable = msg.optBoolean("d", false)
                if (!resumable) {
                    sessionId = null
                    resumeUrl = null
                    sequence.set(-1)
                }
                val current = socket
                socket = null
                closeQuietly(current, CLOSE_KEEP_SESSION, "Invalid session")
                scheduleReconnect(2_000L)
            }
            OP_DISPATCH -> handleDispatch(msg.optString("t"), msg.optJSONObject("d"))
        }
    }

    private fun handleDispatch(
        event: String,
        data: JSONObject?,
    ) {
        when (event) {
            "READY" -> {
                failedConnects = 0
                ready = true
                sessionId = data?.optString("session_id")?.takeIf { it.isNotBlank() }
                resumeUrl = data?.optString("resume_gateway_url")?.takeIf { it.isNotBlank() }
                extractStatus(data?.optJSONArray("sessions"))
                _statusText.value = "Gateway: Connected"
                val snap = latestSnapshot
                val cfg = DiscordRpcPrefs.settings.value
                if (snap != null && cfg.enabled && cfg.isLoggedIn) {
                    pushPresence(cfg, snap)
                }
            }
            "RESUMED" -> {
                failedConnects = 0
                ready = true
                _statusText.value = "Gateway: Connected"
                val snap = latestSnapshot
                val cfg = DiscordRpcPrefs.settings.value
                if (snap != null && cfg.enabled && cfg.isLoggedIn) {
                    pushPresence(cfg, snap)
                }
            }
            "SESSIONS_REPLACE" -> {
                val sessions = data?.optJSONArray("sessions")
                extractStatus(sessions)
            }
        }
    }

    private fun extractStatus(sessions: JSONArray?) {
        if (sessions == null || sessions.length() == 0) return
        val status = sessions.optJSONObject(0)?.optString("status").orEmpty()
        if (status.isNotBlank()) {
            userStatus = status
        }
    }

    private fun startHeartbeat(intervalMs: Long) {
        heartbeatJob?.cancel()
        heartbeatAcked = true
        heartbeatJob =
            scope.launch {
                val jitter = (intervalMs * Random.nextDouble(0.1, 0.9)).toLong().coerceAtLeast(1_000L)
                delay(jitter)
                while (isActive && socket != null) {
                    if (!heartbeatAcked) {
                        val current = socket
                        socket = null
                        closeQuietly(current, CLOSE_KEEP_SESSION, "Heartbeat timeout")
                        handleDisconnect(CLOSE_KEEP_SESSION)
                        break
                    }
                    heartbeatAcked = false
                    sendHeartbeat()
                    delay(intervalMs)
                }
            }
    }

    private fun sendHeartbeat() {
        val seq = sequence.get()
        val payload =
            JSONObject()
                .put("op", OP_HEARTBEAT)
                .put("d", if (seq >= 0) seq else JSONObject.NULL)
                .toString()
        socket?.send(payload)
    }

    private fun sendIdentify() {
        val token = activeToken ?: return
        val props =
            JSONObject()
                .put("os", "Windows")
                .put("browser", "Discord Client")
                .put("device", "AnimeX")
        val data =
            JSONObject()
                .put("token", token)
                .put("capabilities", 65)
                .put("properties", props)
                .put("compress", false)
                .put("large_threshold", 250)
        val snap = latestSnapshot
        val cfg = DiscordRpcPrefs.settings.value
        if (snap != null && snap.isPlaying && cfg.enabled) {
            val initialActivity = buildActivityJson(cfg, snap, externalAssetCache[snap.posterUrl.orEmpty()])
            val presence =
                JSONObject()
                    .put("status", userStatus)
                    .put("since", JSONObject.NULL)
                    .put("activities", JSONArray().put(initialActivity))
                    .put("afk", false)
            data.put("presence", presence)
        }
        val payload =
            JSONObject()
                .put("op", OP_IDENTIFY)
                .put("d", data)
                .toString()
        socket?.send(payload)
    }

    private fun sendResume() {
        val token = activeToken ?: return
        val sid = sessionId ?: return
        val data =
            JSONObject()
                .put("token", token)
                .put("session_id", sid)
                .put("seq", sequence.get().coerceAtLeast(0))
        val payload =
            JSONObject()
                .put("op", OP_RESUME)
                .put("d", data)
                .toString()
        socket?.send(payload)
    }

    private fun handleDisconnect(code: Int) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        ready = false
        socket = null

        if (code == CLOSE_AUTH_FAILED) {
            authRefused = true
            sessionId = null
            resumeUrl = null
            _statusText.value = "Auth failed (4004) — re-login required"
            return
        }
        if (code == CLOSE_INVALID_SEQ || code == CLOSE_SESSION_TIMEOUT || code == 1000 || code == 1001) {
            sessionId = null
            resumeUrl = null
            sequence.set(-1)
        }
        if (latestSnapshot != null && DiscordRpcPrefs.settings.value.enabled) {
            failedConnects++
            val backoff = min(RECONNECT_MIN_DELAY_MS shl min(failedConnects, 5), RECONNECT_MAX_DELAY_MS)
            scheduleReconnect(backoff)
        }
    }

    private fun scheduleReconnect(delayMs: Long) {
        reconnectJob?.cancel()
        reconnectJob =
            scope.launch {
                delay(delayMs)
                val cfg = DiscordRpcPrefs.settings.value
                if (cfg.enabled && cfg.isLoggedIn && latestSnapshot != null) {
                    ensureConnected(cfg.token)
                }
            }
    }

    private fun pushPresence(
        cfg: DiscordRpcSettings,
        snapshot: DiscordActivitySnapshot,
    ) {
        presencePushJob?.cancel()
        presencePushJob =
            scope.launch {
                val imageAsset =
                    if (cfg.showArtwork && !snapshot.posterUrl.isNullOrBlank()) {
                        resolveExternalAsset(cfg.token, snapshot.posterUrl)
                    } else {
                        null
                    }
                val activity = buildActivityJson(cfg, snapshot, imageAsset)
                val sent = sendPresenceJson(activity)
                if (sent) {
                    _statusText.value = "Watching ${snapshot.animeTitle}"
                }
            }
    }

    private fun buildActivityJson(
        cfg: DiscordRpcSettings,
        snapshot: DiscordActivitySnapshot,
        imageAsset: String?,
    ): JSONObject {
        val activity =
            JSONObject()
                .put("name", "AnimeX")
                .put("type", ACTIVITY_TYPE_WATCHING)
                .put("application_id", APPLICATION_ID)

        val details = snapshot.animeTitle.trim()
        if (details.isNotBlank()) {
            activity.put("details", details.take(MAX_TEXT_LENGTH))
        }

        val stateLine =
            buildString {
                if (snapshot.isLive) {
                    append("Nobar Live")
                    if (!snapshot.episodeLabel.isNullOrBlank()) {
                        append(" · ")
                        append(snapshot.episodeLabel)
                    }
                } else {
                    if (!snapshot.episodeLabel.isNullOrBlank()) {
                        append(snapshot.episodeLabel)
                    }
                    if (cfg.showEpisodeTitle && !snapshot.episodeTitle.isNullOrBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(snapshot.episodeTitle)
                    }
                }
            }.trim()
        if (stateLine.isNotBlank()) {
            activity.put("state", stateLine.take(MAX_TEXT_LENGTH))
        }

        if (snapshot.isPlaying && cfg.showTimestamps) {
            val now = System.currentTimeMillis()
            val start = (now - snapshot.positionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
            val timestamps = JSONObject().put("start", start)
            if (snapshot.durationMs > 0L) {
                timestamps.put("end", start + snapshot.durationMs)
            }
            activity.put("timestamps", timestamps)
        }

        if (!imageAsset.isNullOrBlank()) {
            val assets =
                JSONObject()
                    .put("large_image", imageAsset)
                    .put("large_text", details.take(MAX_TEXT_LENGTH))
            activity.put("assets", assets)
        }

        return activity
    }

    private fun sendPresenceJson(activity: JSONObject?): Boolean {
        val activities = JSONArray()
        if (activity != null) {
            activities.put(activity)
        }
        val data =
            JSONObject()
                .put("since", JSONObject.NULL)
                .put("activities", activities)
                .put("status", userStatus)
                .put("afk", false)
        val payload =
            JSONObject()
                .put("op", OP_PRESENCE_UPDATE)
                .put("d", data)
                .toString()
        return socket?.send(payload) == true
    }

    private fun resolveExternalAsset(
        token: String,
        imageUrl: String,
    ): String? {
        externalAssetCache[imageUrl]?.let { return it }
        return runCatching {
            val body =
                JSONObject()
                    .put("urls", JSONArray().put(imageUrl))
                    .toString()
                    .toRequestBody(jsonMediaType)
            val req =
                Request
                    .Builder()
                    .url("${API_URL}applications/$APPLICATION_ID/external-assets")
                    .header("Authorization", token)
                    .header("User-Agent", USER_AGENT)
                    .post(body)
                    .build()
            NetworkModule.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONArray(resp.body.string())
                val path = if (arr.length() > 0) arr.optJSONObject(0)?.optString("external_asset_path").orEmpty() else ""
                if (path.isNotBlank()) {
                    val key = "mp:$path"
                    externalAssetCache[imageUrl] = key
                    key
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun closeQuietly(
        ws: WebSocket?,
        code: Int,
        reason: String,
    ) {
        try {
            ws?.close(code, reason)
        } catch (_: Throwable) {
            // Ignore close errors during teardown or reconnect.
        }
    }
}

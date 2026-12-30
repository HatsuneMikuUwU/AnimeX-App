package com.uwu.animex.data.discord

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.core.net.toUri
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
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
    val fallbackPosterUrls: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLive: Boolean = false,
    val isListening: Boolean = false,
)

object DiscordRpcManager {
    private const val APPLICATION_ID = "1582750342343430370"
    private const val REDIRECT_URI = "animex://discord-auth"
    private const val AUTHORIZE_URL = "https://discord.com/oauth2/authorize"
    private const val API_URL = "https://discord.com/api/v10/"
    private const val TOKEN_URL = "${API_URL}oauth2/token"
    private const val REVOKE_URL = "${API_URL}oauth2/token/revoke"
    private const val SCOPES = "openid sdk.social_layer_presence"

    private const val GATEWAY_URL = "wss://gateway.discord.gg"
    private const val GATEWAY_QUERY = "/?v=10&encoding=json"
    private const val USER_AGENT = "AnimeX"

    private const val OP_DISPATCH = 0
    private const val OP_HEARTBEAT = 1
    private const val OP_IDENTIFY = 2
    private const val OP_PRESENCE_UPDATE = 3
    private const val OP_RESUME = 6
    private const val OP_RECONNECT = 7
    private const val OP_INVALID_SESSION = 9
    private const val OP_HELLO = 10
    private const val OP_HEARTBEAT_ACK = 11

    private const val ACTIVITY_TYPE_LISTENING = 2
    private const val ACTIVITY_TYPE_WATCHING = 3
    private const val MAX_TEXT_LENGTH = 128

    private const val CLOSE_KEEP_SESSION = 4000
    private const val CLOSE_AUTH_FAILED = 4004
    private const val CLOSE_INVALID_SEQ = 4007
    private const val CLOSE_SESSION_TIMEOUT = 4009

    private const val REFRESH_BEFORE_EXPIRY_MS = 24L * 60L * 60L * 1000L
    private const val RECONNECT_MIN_DELAY_MS = 1_500L
    private const val RECONNECT_MAX_DELAY_MS = 60_000L
    private const val MAX_EXTERNAL_ASSET_CACHE = 128

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val idleLock = Any()
    private val incomingFrames = Channel<Pair<WebSocket, String>>(Channel.UNLIMITED)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    init {
        scope.launch {
            for ((ws, text) in incomingFrames) {
                if (ws !== socket) continue
                handleMessage(text)
            }
        }
    }

    private val externalAssetCache = ConcurrentHashMap<String, String>()
    private val sequence = AtomicInteger(-1)
    private val random = SecureRandom()

    private val gatewayClient by lazy {
        NetworkModule.client
            .newBuilder()
            .apply {
                interceptors().clear()
                networkInterceptors().clear()
            }.connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    private val _isLoggingIn = MutableStateFlow(false)
    val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

    private val _statusText = MutableStateFlow<String?>(null)
    val statusText: StateFlow<String?> = _statusText.asStateFlow()

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var ready = false

    @Volatile
    private var activeAuthToken: String? = null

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

    fun isRedirect(uri: Uri?): Boolean =
        uri != null &&
            uri.scheme.equals("animex", ignoreCase = true) &&
            uri.host.equals("discord-auth", ignoreCase = true)

    fun startOAuthLogin(context: Context) {
        val verifier = randomBase64(32)
        val state = randomBase64(16)
        DiscordRpcPrefs.saveLoginChallenge(state, verifier)
        val authUrl =
            AUTHORIZE_URL
                .toUri()
                .buildUpon()
                .appendQueryParameter("client_id", APPLICATION_ID)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("state", state)
                .appendQueryParameter("code_challenge", codeChallenge(verifier))
                .appendQueryParameter("code_challenge_method", "S256")
                .build()
        val intent =
            Intent(Intent.ACTION_VIEW, authUrl).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, context.getString(R.string.str_discord_rpc_no_browser), Toast.LENGTH_LONG).show()
        }
    }

    fun handleRedirect(
        context: Context,
        uri: Uri,
    ) {
        if (!isRedirect(uri)) return
        val app = context.applicationContext
        _isLoggingIn.value = true
        scope.launch {
            val result =
                runSuspendCatching {
                    val (expectedState, verifier) =
                        DiscordRpcPrefs.consumeLoginChallenge()
                            ?: throw IOException("Login state missing")
                    val state = uri.getQueryParameter("state").orEmpty()
                    if (state != expectedState) {
                        throw IOException("State mismatch")
                    }
                    val error = uri.getQueryParameter("error")
                    if (!error.isNullOrBlank()) {
                        throw IOException(uri.getQueryParameter("error_description") ?: error)
                    }
                    val code = uri.getQueryParameter("code")?.takeIf { it.isNotBlank() } ?: throw IOException("No code")

                    val form =
                        FormBody
                            .Builder()
                            .add("client_id", APPLICATION_ID)
                            .add("grant_type", "authorization_code")
                            .add("code", code)
                            .add("redirect_uri", REDIRECT_URI)
                            .add("code_verifier", verifier)
                            .build()
                    val tokens = executeTokenRequest(form)
                    val access = tokens.getString("access_token")
                    val refresh = tokens.getString("refresh_token")
                    val expiresIn = tokens.optLong("expires_in", 604_800L)
                    val username = runCatching { fetchUserName("Bearer $access") }.getOrNull().orEmpty()
                    authRefused = false
                    DiscordRpcPrefs.saveOAuthTokens(access, refresh, expiresIn, username)
                    username.ifBlank { "Discord" }
                }
            _isLoggingIn.value = false
            withContext(Dispatchers.Main) {
                result
                    .onSuccess { user ->
                        Toast
                            .makeText(
                                app,
                                app.getString(R.string.fmt_discord_rpc_connected, user),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }.onFailure {
                        Toast
                            .makeText(
                                app,
                                app.getString(R.string.str_discord_rpc_login_failed),
                                Toast.LENGTH_LONG,
                            ).show()
                    }
            }
        }
    }

    fun revokeRefreshToken(refreshToken: String) {
        if (refreshToken.isBlank()) return
        scope.launch {
            try {
                val form =
                    FormBody
                        .Builder()
                        .add("client_id", APPLICATION_ID)
                        .add("token", refreshToken)
                        .add("token_type_hint", "refresh_token")
                        .build()
                val req =
                    Request
                        .Builder()
                        .url(REVOKE_URL)
                        .header("User-Agent", USER_AGENT)
                        .post(form)
                        .build()
                NetworkModule.client
                    .newCall(req)
                    .execute()
                    .close()
            } catch (_: Throwable) {
                // Best-effort revocation on disconnect.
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
        cancelIdleDisconnect()
        scope.launch {
            val authToken = resolveValidAuthHeader() ?: return@launch
            ensureConnected(authToken)
            if (ready) {
                pushPresence(DiscordRpcPrefs.settings.value, authToken, snapshot)
            }
        }
    }

    fun repushLatest() {
        val snap = latestSnapshot ?: return
        val cfg = DiscordRpcPrefs.settings.value
        if (!cfg.enabled || !cfg.isLoggedIn || !snap.isPlaying) return
        cancelIdleDisconnect()
        scope.launch {
            val authToken = resolveValidAuthHeader() ?: return@launch
            ensureConnected(authToken)
            if (ready) {
                pushPresence(DiscordRpcPrefs.settings.value, authToken, snap)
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
        synchronized(idleLock) {
            idleDisconnectJob?.cancel()
            idleDisconnectJob =
                scope.launch {
                    delay(15_000L)
                    if (latestSnapshot == null) {
                        disconnect()
                    }
                }
        }
    }

    private fun cancelIdleDisconnect() {
        synchronized(idleLock) {
            idleDisconnectJob?.cancel()
            idleDisconnectJob = null
        }
    }

    fun disconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        cancelIdleDisconnect()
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
    private fun resolveValidAuthHeader(): String? {
        val cfg = DiscordRpcPrefs.settings.value
        if (!cfg.isLoggedIn) return null
        val now = System.currentTimeMillis()
        if (cfg.token.isNotBlank() && now < cfg.tokenExpiryMs - REFRESH_BEFORE_EXPIRY_MS) {
            return "Bearer ${cfg.token}"
        }
        return try {
            val form =
                FormBody
                    .Builder()
                    .add("client_id", APPLICATION_ID)
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", cfg.refreshToken)
                    .build()
            val tokens = executeTokenRequest(form)
            val access = tokens.getString("access_token")
            val refresh = tokens.optString("refresh_token", cfg.refreshToken)
            val expiresIn = tokens.optLong("expires_in", 604_800L)
            authRefused = false
            DiscordRpcPrefs.saveOAuthTokens(access, refresh, expiresIn)
            "Bearer $access"
        } catch (_: InvalidGrantException) {
            DiscordRpcPrefs.clearCredentials()
            null
        } catch (_: Throwable) {
            if (cfg.token.isNotBlank() && now < cfg.tokenExpiryMs) {
                "Bearer ${cfg.token}"
            } else {
                null
            }
        }
    }

    private fun executeTokenRequest(form: FormBody): JSONObject {
        val req =
            Request
                .Builder()
                .url(TOKEN_URL)
                .header("User-Agent", USER_AGENT)
                .post(form)
                .build()
        NetworkModule.client.newCall(req).execute().use { resp ->
            val body = resp.body.string()
            if (resp.isSuccessful) {
                return JSONObject(body)
            }
            if (resp.code == 400 && body.contains("invalid_grant")) {
                throw InvalidGrantException("HTTP 400: $body")
            }
            throw IOException("HTTP ${resp.code}: $body")
        }
    }

    private fun fetchUserName(authHeader: String): String {
        val req =
            Request
                .Builder()
                .url("${API_URL}users/@me")
                .header("Authorization", authHeader)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
        NetworkModule.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}")
            }
            val obj = JSONObject(resp.body.string())
            val globalName = obj.optString("global_name").takeIf { !obj.isNull("global_name") && it.isNotBlank() }
            return globalName ?: obj.getString("username")
        }
    }

    @Synchronized
    private fun ensureConnected(authToken: String) {
        if (authToken != activeAuthToken) {
            disconnect()
            activeAuthToken = authToken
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
                        val _ = incomingFrames.trySend(webSocket to text)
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
                extractStatus(data?.optJSONObject("user_settings"), data?.optJSONArray("sessions"))
                _statusText.value = "Gateway: Connected"
                val snap = latestSnapshot
                val cfg = DiscordRpcPrefs.settings.value
                val auth = activeAuthToken
                if (snap != null && cfg.enabled && cfg.isLoggedIn && auth != null) {
                    pushPresence(cfg, auth, snap)
                }
            }
            "RESUMED" -> {
                failedConnects = 0
                ready = true
                _statusText.value = "Gateway: Connected"
                val snap = latestSnapshot
                val cfg = DiscordRpcPrefs.settings.value
                val auth = activeAuthToken
                if (snap != null && cfg.enabled && cfg.isLoggedIn && auth != null) {
                    pushPresence(cfg, auth, snap)
                }
            }
            "USER_SETTINGS_UPDATE" -> {
                extractStatus(data, null)
            }
            "SESSIONS_REPLACE" -> {
                extractStatus(null, data?.optJSONArray("sessions"))
            }
        }
    }

    private fun extractStatus(
        userSettings: JSONObject?,
        sessions: JSONArray?,
    ) {
        val s1 = userSettings?.optString("status").orEmpty()
        if (s1 in setOf("online", "idle", "dnd", "invisible")) {
            userStatus = s1
            return
        }
        if (sessions == null || sessions.length() == 0) return
        val s2 = sessions.optJSONObject(0)?.optString("status").orEmpty()
        if (s2 in setOf("online", "idle", "dnd", "invisible")) {
            userStatus = s2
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
        val token = activeAuthToken ?: return
        val props =
            JSONObject()
                .put("os", "Android")
                .put("browser", USER_AGENT)
                .put("device", USER_AGENT)
        val data =
            JSONObject()
                .put("token", token)
                .put("intents", 0)
                .put("properties", props)
                .put("compress", false)
        val payload =
            JSONObject()
                .put("op", OP_IDENTIFY)
                .put("d", data)
                .toString()
        socket?.send(payload)
    }

    private fun sendResume() {
        val token = activeAuthToken ?: return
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
            DiscordRpcPrefs.invalidateAccessToken()
            sessionId = null
            resumeUrl = null
            val refreshed = resolveValidAuthHeader()
            if (refreshed != null && refreshed != activeAuthToken) {
                activeAuthToken = refreshed
                scheduleReconnect(1_000L)
                return
            }
            authRefused = true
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
                    val auth = resolveValidAuthHeader() ?: return@launch
                    ensureConnected(auth)
                }
            }
    }

    private fun pushPresence(
        cfg: DiscordRpcSettings,
        authToken: String,
        snapshot: DiscordActivitySnapshot,
    ) {
        presencePushJob?.cancel()
        presencePushJob =
            scope.launch {
                val imageAsset =
                    if (cfg.showArtwork) {
                        val candidates =
                            buildList {
                                snapshot.posterUrl
                                    ?.trim()
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let(::add)
                                snapshot.fallbackPosterUrls.forEach { u ->
                                    val clean = u.trim()
                                    if (clean.isNotBlank() && clean !in this) add(clean)
                                }
                            }
                        candidates.firstNotNullOfOrNull { resolveExternalAsset(authToken, it) }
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
                .put("type", if (snapshot.isListening) ACTIVITY_TYPE_LISTENING else ACTIVITY_TYPE_WATCHING)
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
        authToken: String,
        imageUrl: String,
    ): String? {
        val cleanUrl = imageUrl.trim()
        if (cleanUrl.startsWith("mp:")) return cleanUrl
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return null
        externalAssetCache[cleanUrl]?.let { return it }
        return runCatching {
            val body =
                JSONObject()
                    .put("urls", JSONArray().put(cleanUrl))
                    .toString()
                    .toRequestBody(jsonMediaType)
            val req =
                Request
                    .Builder()
                    .url("${API_URL}applications/$APPLICATION_ID/external-assets")
                    .header("Authorization", authToken)
                    .header("User-Agent", USER_AGENT)
                    .post(body)
                    .build()
            NetworkModule.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONArray(resp.body.string())
                val path = if (arr.length() >
                    0
                ) {
                    arr.optJSONObject(0)?.optString("external_asset_path").orEmpty()
                } else {
                    ""
                }
                if (path.isNotBlank()) {
                    val key = if (path.startsWith("mp:")) path else "mp:$path"
                    if (externalAssetCache.size >= MAX_EXTERNAL_ASSET_CACHE) {
                        externalAssetCache.clear()
                    }
                    externalAssetCache[cleanUrl] = key
                    key
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun randomBase64(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun codeChallenge(verifier: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(hash, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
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

    private class InvalidGrantException(
        message: String,
    ) : IOException(message)
}

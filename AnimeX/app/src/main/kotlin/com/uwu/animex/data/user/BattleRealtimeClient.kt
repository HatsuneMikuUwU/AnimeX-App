package com.uwu.animex.data.user

import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.ui.common.PokemonAvatar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

enum class BattlePhase {
    CONNECTING,
    WAITING,
    LOADING,
    BATTLING,
    DONE,
    CANCELLED,
    ERROR,
}

enum class BattleTrainerSkill(
    val code: String,
    val title: String,
) {
    HEAL_ALL("HEAL_ALL", "Full Restore"),
    RESET_ENEMY_MP("RESET_ENEMY_MP", "Mana Break"),
    BOOST_CRIT("BOOST_CRIT", "Instinct"),
    BOOST_ENEMY_GRAZE("BOOST_ENEMY_GRAZE", "Weak Point"),
    ;

    companion object {
        fun fromCode(code: String?): BattleTrainerSkill? = entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

data class RealtimePokemonMeta(
    val id: String,
    val no: String = "",
    val name: String = "",
    val lv: Int = 1,
    val exp: Int = 0,
    val expMax: Int = 100,
    val avaUrl: String? = null,
    val fntUrl: String? = null,
    val bckUrl: String? = null,
    val wlkUrl: String? = null,
    val atkUrl: String? = null,
)

data class RealtimePokemonState(
    val id: String,
    val summonCp: Int = 0,
    val hp: Int = 0,
    val maxHp: Int = 1,
    val mp: Int = 0,
    val maxMp: Int = 100,
    val position: Int = -1,
    val isPlay: Boolean = false,
    val isLose: Boolean = false,
    val meta: RealtimePokemonMeta? = null,
) {
    val hpFraction: Float get() = if (maxHp > 0) (hp.toFloat() / maxHp.toFloat()).coerceIn(0f, 1f) else 0f
    val mpFraction: Float get() = if (maxMp > 0) (mp.toFloat() / maxMp.toFloat()).coerceIn(0f, 1f) else 0f
    val displayName: String get() = meta?.name?.takeIf { it.isNotBlank() } ?: "#${meta?.no?.ifBlank { id } ?: id}"
    val spriteUrl: String?
        get() =
            meta?.avaUrl
                ?: meta?.fntUrl
                ?: meta?.wlkUrl
                ?: meta?.no?.takeIf { it.isNotBlank() }?.let { PokemonAvatar.resolveUrl(it) }
    val fieldSpriteUrl: String?
        get() =
            meta?.wlkUrl
                ?: meta?.fntUrl
                ?: meta?.avaUrl
                ?: meta?.no?.takeIf { it.isNotBlank() }?.let { PokemonAvatar.resolveUrl(it) }
    val backSpriteUrl: String?
        get() =
            meta?.bckUrl
                ?: meta?.fntUrl
                ?: meta?.avaUrl
                ?: meta?.no?.takeIf { it.isNotBlank() }?.let { PokemonAvatar.resolveUrl(it) }
    val frontSpriteUrl: String?
        get() =
            meta?.fntUrl
                ?: meta?.avaUrl
                ?: meta?.wlkUrl
                ?: meta?.no?.takeIf { it.isNotBlank() }?.let { PokemonAvatar.resolveUrl(it) }
    val attackSpriteUrl: String?
        get() = meta?.atkUrl ?: frontSpriteUrl
}

data class RealtimePlayerState(
    val userId: String = "",
    val name: String = "",
    val rank: String = "",
    val isPro: Boolean = false,
    val isBot: Boolean = false,
    val isEnemy: Boolean = false,
    val isLose: Boolean = false,
    val cp: Int = 0,
    val maxCp: Int = 100,
    val pokemons: List<RealtimePokemonState> = emptyList(),
) {
    val cpFraction: Float get() = if (maxCp > 0) (cp.toFloat() / maxCp.toFloat()).coerceIn(0f, 1f) else 0f
}

data class BattleCombatPopup(
    val id: Long,
    val text: String,
    val tileIndex: Int? = null,
    val targetPokemonId: String? = null,
    val isCrit: Boolean = false,
    val isGraze: Boolean = false,
    val isMiss: Boolean = false,
    val jitterDp: Float = 0f,
)

data class BattleRealtimeState(
    val roomId: String,
    val mode: String,
    val phase: BattlePhase = BattlePhase.CONNECTING,
    val statusText: String = "",
    val myLoadingProgress: Int = 0,
    val enemyLoadingProgress: Int = 0,
    val timerSec: Int = 180,
    val pingMs: Int? = null,
    val me: RealtimePlayerState = RealtimePlayerState(),
    val enemy: RealtimePlayerState = RealtimePlayerState(isEnemy = true),
    val combatPopups: List<BattleCombatPopup> = emptyList(),
    val attackingPokemonId: String? = null,
    val attackSeq: Long = 0L,
    val activeSkillBanner: String? = null,
    val activeSkillIsEnemy: Boolean = false,
    val skillSeq: Long = 0L,
    val myUsedSkills: Set<BattleTrainerSkill> = emptySet(),
    val enemyUsedSkills: Set<BattleTrainerSkill> = emptySet(),
    val enemyEmojiIndex: Int? = null,
    val enemyEmojiSeq: Long = 0L,
    val myEmojiIndex: Int? = null,
    val myEmojiSeq: Long = 0L,
    val winnerId: String? = null,
    val isDraw: Boolean = false,
    val noticeMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isVictory: Boolean
        get() = !isDraw && !winnerId.isNullOrBlank() && winnerId == me.userId
    val allMySkillsUsed: Boolean
        get() = myUsedSkills.size >= BattleTrainerSkill.entries.size
    val allEnemySkillsUsed: Boolean
        get() = enemyUsedSkills.size >= BattleTrainerSkill.entries.size
}

/**
 * OkHttp WebSocket client for ANIMEIN realtime 3v3 10-tile Pokemon Battle.
 * Mirrors the auth, matchmaking (`do_wait`), asset loading (`get_loading_assets`, `do_loading`),
 * and live battle events (`battle_tick`, `do_battle_summon`, `do_battle_skill`, `do_battle_emoji`).
 */
class BattleRealtimeClient(
    private val roomId: String,
    private val mode: String,
) {
    private val myUserId: String = UserSession.userId().orEmpty()
    private val isSpectator: Boolean = mode.equals("STREAM", ignoreCase = true)
    private val _state = MutableStateFlow(BattleRealtimeState(roomId = roomId, mode = mode))
    val state: StateFlow<BattleRealtimeState> = _state.asStateFlow()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var closedByUser = false
    @Volatile private var pingSentAtMs: Long = 0L
    @Volatile private var assetsRequested = false
    private var metaByPokemonId: Map<String, RealtimePokemonMeta> = emptyMap()
    private var activeRoomId: String = roomId
    private var popupSeq: Long = 0L
    private var attackSeqCounter: Long = 0L
    private var skillSeqCounter: Long = 0L
    private var lastAttemptedSkill: BattleTrainerSkill? = null
    private var myEmojiSeqCounter: Long = 0L
    private var enemyEmojiSeqCounter: Long = 0L

    fun connect() {
        val token = UserSession.accessToken()
        if (token.isNullOrBlank()) {
            _state.update {
                it.copy(
                    phase = BattlePhase.ERROR,
                    errorMessage = "Silakan login ulang untuk memainkan realtime battle.",
                )
            }
            return
        }
        closedByUser = false
        val wsUrl = NativeCore.path(NativeCore.REALTIME_WS_URL)
        val request = Request.Builder().url(wsUrl).build()
        _state.update { it.copy(phase = BattlePhase.CONNECTING, errorMessage = null) }

        webSocket =
            NetworkModule.client.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(
                        webSocket: WebSocket,
                        response: Response,
                    ) {
                        val authObj =
                            JSONObject().apply {
                                put("event", "auth")
                                put("access_token", token)
                            }
                        webSocket.send(authObj.toString())
                    }

                    override fun onMessage(
                        webSocket: WebSocket,
                        text: String,
                    ) {
                        handleMessage(text)
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        if (closedByUser) return
                        _state.update { cur ->
                            if (cur.phase == BattlePhase.DONE || cur.phase == BattlePhase.CANCELLED) {
                                cur
                            } else {
                                cur.copy(
                                    phase = BattlePhase.ERROR,
                                    errorMessage = t.message ?: "Koneksi battle terputus.",
                                )
                            }
                        }
                    }

                    override fun onClosed(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String,
                    ) {
                        if (closedByUser) return
                        _state.update { cur ->
                            if (cur.phase == BattlePhase.DONE || cur.phase == BattlePhase.CANCELLED || cur.phase == BattlePhase.ERROR) {
                                cur
                            } else {
                                cur.copy(
                                    phase = BattlePhase.ERROR,
                                    errorMessage = reason.ifBlank { "Sesi battle ditutup oleh server." },
                                )
                            }
                        }
                    }
                },
            )
    }

    fun summonPokemon(pokemonId: String) {
        sendEvent(
            "do_battle_summon",
            JSONObject().apply {
                put("roomId", activeRoomId)
                put("pokemonId", pokemonId)
            },
        )
    }

    fun useSkill(skill: BattleTrainerSkill) {
        lastAttemptedSkill = skill
        sendEvent(
            "do_battle_skill",
            JSONObject().apply {
                put("roomId", activeRoomId)
                put("skill", skill.code)
            },
        )
    }

    fun sendEmoji(emojiIndex: Int) {
        _state.update { it.copy(myEmojiIndex = emojiIndex, myEmojiSeq = ++myEmojiSeqCounter) }
        sendEvent(
            "do_battle_emoji",
            JSONObject().apply {
                put("roomId", activeRoomId)
                put("emojiIndex", emojiIndex)
            },
        )
    }

    fun sendPing() {
        pingSentAtMs = System.currentTimeMillis()
        sendEvent("do_battle_ping", JSONObject())
    }

    fun cancelMatch() {
        if (mode.equals("STREAM", ignoreCase = true)) {
            sendEvent("do_stream_cancel", JSONObject())
        } else {
            sendEvent(
                "do_cancel",
                JSONObject().apply {
                    put("roomId", activeRoomId)
                },
            )
        }
        _state.update { it.copy(phase = BattlePhase.CANCELLED) }
    }

    fun clearNotice() {
        _state.update { it.copy(noticeMessage = null) }
    }

    fun dismissPopup(popupId: Long) {
        _state.update { cur ->
            if (cur.combatPopups.none { it.id == popupId }) {
                cur
            } else {
                cur.copy(combatPopups = cur.combatPopups.filterNot { it.id == popupId })
            }
        }
    }

    fun disconnect() {
        closedByUser = true
        try {
            webSocket?.close(1000, "client_exit")
        } catch (_: Throwable) {
        }
        webSocket = null
    }

    private fun sendEvent(
        event: String,
        payload: JSONObject = JSONObject(),
    ) {
        payload.put("event", event)
        try {
            webSocket?.send(payload.toString())
        } catch (_: Throwable) {
        }
    }

    private fun handleMessage(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val event = obj.optString("event", "")
        val dataObj = obj.optJSONObject("data") ?: obj

        when (event) {
            "auth_ok" -> {
                _state.update { it.copy(phase = BattlePhase.WAITING, statusText = "WAIT") }
                if (mode.equals("STREAM", ignoreCase = true)) {
                    val parts = roomId.split("|", limit = 2)
                    val playerA = parts.getOrNull(0).orEmpty().trim()
                    val playerB = parts.getOrNull(1).orEmpty().trim()
                    sendEvent(
                        "do_stream_subscribe",
                        JSONObject().apply {
                            put("usernamePlayerA", playerA)
                            put("usernamePlayerB", playerB)
                        },
                    )
                } else {
                    sendEvent(
                        "do_wait",
                        JSONObject().apply {
                            put("roomId", activeRoomId)
                        },
                    )
                }
            }

            "auth_error", "auth_required" -> {
                _state.update {
                    it.copy(
                        phase = BattlePhase.ERROR,
                        errorMessage = dataObj.optString("message").ifBlank { "Autentikasi battle ditolak. Silakan login ulang." },
                    )
                }
            }

            "error" -> {
                val msg = dataObj.optString("message").ifBlank { obj.optString("message") }
                _state.update { cur ->
                    if (cur.phase == BattlePhase.BATTLING) {
                        cur.copy(noticeMessage = msg.ifBlank { "Aksi battle ditolak server." })
                    } else {
                        cur.copy(
                            phase = BattlePhase.ERROR,
                            errorMessage = msg.ifBlank { "Terjadi gangguan pada server battle." },
                        )
                    }
                }
            }

            "wait", "wait_reconnect" -> {
                val status = dataObj.optString("status", "WAIT")
                when (status.uppercase()) {
                    "DONE" -> startLoadingPhase()
                    "CANCEL" -> _state.update { it.copy(phase = BattlePhase.CANCELLED) }
                    "FAILED" ->
                        _state.update {
                            it.copy(
                                phase = BattlePhase.ERROR,
                                errorMessage = dataObj.optString("message").ifBlank { "Matchmaking gagal." },
                            )
                        }
                    else -> _state.update { it.copy(phase = BattlePhase.WAITING, statusText = status) }
                }
            }

            "wait_done" -> startLoadingPhase()

            "wait_cancel" -> _state.update { it.copy(phase = BattlePhase.CANCELLED) }

            "wait_failed" -> {
                _state.update {
                    it.copy(
                        phase = BattlePhase.ERROR,
                        errorMessage = dataObj.optString("message").ifBlank { "Lawan tidak ditemukan." },
                    )
                }
            }

            "stream_wait" -> {
                val msg = dataObj.optString("message").ifBlank { obj.optString("message") }.ifBlank { "WAIT" }
                _state.update { it.copy(phase = BattlePhase.WAITING, statusText = msg) }
            }

            "stream_joined" -> {
                _state.update { it.copy(phase = BattlePhase.WAITING, statusText = "STREAM_JOINED") }
            }

            "stream_ready" -> {
                val resolvedRoom =
                    dataObj.optString("roomId", "")
                        .ifBlank { obj.optString("roomId", "") }
                if (resolvedRoom.isNotBlank()) {
                    activeRoomId = resolvedRoom
                }
                startLoadingPhase()
            }

            "stream_failed" -> {
                val msg = dataObj.optString("message").ifBlank { obj.optString("message") }
                _state.update {
                    it.copy(
                        phase = BattlePhase.ERROR,
                        errorMessage = msg.ifBlank { "Siaran battle tidak tersedia." },
                    )
                }
            }

            "loading_assets" -> {
                val playersArr = dataObj.optJSONArray("players") ?: obj.optJSONArray("players")
                if (playersArr != null) {
                    applyLoadingAssetsArray(playersArr)
                } else {
                    val playersMap =
                        dataObj.optJSONObject("players")
                            ?: obj.optJSONObject("players")
                            ?: dataObj
                    applyLoadingAssetsMap(playersMap)
                }
                _state.update { it.copy(phase = BattlePhase.LOADING, myLoadingProgress = 100) }
                sendEvent(
                    "do_loading",
                    JSONObject().apply {
                        put("roomId", activeRoomId)
                        put("loadingProgress", 100)
                    },
                )
            }

            "loading_progress" -> {
                val uid = dataObj.optString("userId", "").ifBlank { obj.optString("userId", "") }
                val progress =
                    when {
                        dataObj.has("loadingProgress") -> dataObj.optInt("loadingProgress", 0)
                        dataObj.has("progress") -> dataObj.optInt("progress", 0)
                        else -> obj.optInt("loadingProgress", 0)
                    }.coerceIn(0, 100)
                _state.update { cur ->
                    val isMe = uid.isNotBlank() && (uid == cur.me.userId || uid == myUserId)
                    cur.copy(
                        phase = BattlePhase.LOADING,
                        myLoadingProgress = if (isMe) maxOf(cur.myLoadingProgress, progress) else cur.myLoadingProgress,
                        enemyLoadingProgress = if (!isMe && uid.isNotBlank()) maxOf(cur.enemyLoadingProgress, progress) else cur.enemyLoadingProgress,
                    )
                }
            }

            "loading_done" -> {
                _state.update { it.copy(phase = BattlePhase.BATTLING) }
                sendPing()
            }

            "battle_tick" -> {
                if (metaByPokemonId.isEmpty() && !assetsRequested) {
                    assetsRequested = true
                    sendEvent(
                        "get_loading_assets",
                        JSONObject().apply {
                            put("roomId", activeRoomId)
                        },
                    )
                }
                val playersArr = dataObj.optJSONArray("players") ?: obj.optJSONArray("players")
                val timer =
                    when {
                        dataObj.has("timer") -> dataObj.optInt("timer", _state.value.timerSec)
                        dataObj.has("time") -> dataObj.optInt("time", _state.value.timerSec)
                        obj.has("timer") -> obj.optInt("timer", _state.value.timerSec)
                        else -> _state.value.timerSec
                    }
                if (playersArr != null) {
                    applyBattleTick(playersArr, timer)
                } else {
                    _state.update { it.copy(phase = BattlePhase.BATTLING, timerSec = timer) }
                }
            }

            "battle_attack" -> {
                val pkId = dataObj.optString("pokemonId", "").ifBlank { obj.optString("pokemonId", "") }
                if (pkId.isNotBlank()) {
                    _state.update {
                        it.copy(
                            attackingPokemonId = pkId,
                            attackSeq = ++attackSeqCounter,
                        )
                    }
                }
            }

            "battle_attack_damage" -> {
                val dmg =
                    if (dataObj.has("damage")) {
                        dataObj.optInt("damage", 0)
                    } else {
                        obj.optInt("damage", 0)
                    }
                val isCrit = optFlag(dataObj, obj, "isCrit")
                val isGraze = optFlag(dataObj, obj, "isGraze")
                val targetId =
                    dataObj.optString("pokemonId", "")
                        .ifBlank { dataObj.optString("targetId", "") }
                        .ifBlank { obj.optString("pokemonId", "") }
                        .ifBlank { obj.optString("targetId", "") }
                val cleanDmg = dmg.toString().trim().trimStart('-', '+')
                val label = if (cleanDmg.isNotEmpty()) "-$cleanDmg" else "-0"
                _state.update { cur ->
                    val tile = resolvePokemonTile(cur, targetId)
                    val seq = ++popupSeq
                    val jitter = ((seq % 5L).toInt() - 2) * 3f
                    val nextPopup =
                        BattleCombatPopup(
                            id = seq,
                            text = label,
                            tileIndex = tile,
                            targetPokemonId = targetId.ifBlank { null },
                            isCrit = isCrit,
                            isGraze = isGraze,
                            jitterDp = jitter,
                        )
                    cur.copy(combatPopups = (cur.combatPopups + nextPopup).takeLast(12))
                }
            }

            "battle_attack_miss" -> {
                val targetId =
                    dataObj.optString("pokemonId", "")
                        .ifBlank { dataObj.optString("targetId", "") }
                        .ifBlank { obj.optString("pokemonId", "") }
                        .ifBlank { obj.optString("targetId", "") }
                _state.update { cur ->
                    val tile = resolvePokemonTile(cur, targetId)
                    val seq = ++popupSeq
                    val jitter = ((seq % 5L).toInt() - 2) * 3f
                    val nextPopup =
                        BattleCombatPopup(
                            id = seq,
                            text = "MISS!",
                            tileIndex = tile,
                            targetPokemonId = targetId.ifBlank { null },
                            isMiss = true,
                            jitterDp = jitter,
                        )
                    cur.copy(combatPopups = (cur.combatPopups + nextPopup).takeLast(12))
                }
            }

            "battle_skill" -> {
                val uid = dataObj.optString("userId", "").ifBlank { obj.optString("userId", "") }
                val skillCode = dataObj.optString("skill", "").ifBlank { obj.optString("skill", "") }
                val usedSkill = BattleTrainerSkill.fromCode(skillCode)
                val skillTitle = usedSkill?.title ?: skillCode
                if (skillTitle.isNotBlank()) {
                    _state.update { cur ->
                        val isEnemySkill =
                            if (isSpectator) {
                                uid.isNotBlank() && cur.me.userId.isNotBlank() && uid != cur.me.userId
                            } else {
                                when {
                                    uid.isNotBlank() && cur.me.userId.isNotBlank() -> uid != cur.me.userId
                                    uid.isNotBlank() && myUserId.isNotBlank() -> uid != myUserId
                                    else -> false
                                }
                            }
                        cur.copy(
                            activeSkillBanner = skillTitle,
                            activeSkillIsEnemy = isEnemySkill,
                            skillSeq = ++skillSeqCounter,
                            myUsedSkills =
                                if (!isEnemySkill && usedSkill != null) cur.myUsedSkills + usedSkill else cur.myUsedSkills,
                            enemyUsedSkills =
                                if (isEnemySkill && usedSkill != null) cur.enemyUsedSkills + usedSkill else cur.enemyUsedSkills,
                        )
                    }
                }
            }

            "battle_skill_failed" -> {
                val msg = dataObj.optString("message").ifBlank { "Skill belum bisa digunakan." }
                val alreadyUsed = msg.contains("1x", ignoreCase = true)
                val failedSkill = if (alreadyUsed) lastAttemptedSkill else null
                _state.update {
                    it.copy(
                        noticeMessage = msg,
                        myUsedSkills = if (failedSkill != null) it.myUsedSkills + failedSkill else it.myUsedSkills,
                    )
                }
            }

            "battle_emoji" -> {
                val uid = dataObj.optString("userId", "").ifBlank { obj.optString("userId", "") }
                val emojiIdx =
                    if (dataObj.has("emojiIndex")) {
                        dataObj.optInt("emojiIndex", -1)
                    } else {
                        obj.optInt("emojiIndex", -1)
                    }
                if (emojiIdx >= 0) {
                    _state.update { cur ->
                        val isMe =
                            if (isSpectator) {
                                uid.isNotBlank() && cur.me.userId.isNotBlank() && uid == cur.me.userId
                            } else {
                                uid.isNotBlank() &&
                                    (uid == cur.me.userId || (myUserId.isNotBlank() && uid == myUserId))
                            }
                        if (isMe) {
                            cur.copy(myEmojiIndex = emojiIdx, myEmojiSeq = ++myEmojiSeqCounter)
                        } else {
                            cur.copy(enemyEmojiIndex = emojiIdx, enemyEmojiSeq = ++enemyEmojiSeqCounter)
                        }
                    }
                }
            }

            "battle_pong" -> {
                if (pingSentAtMs > 0L) {
                    val rtt = (System.currentTimeMillis() - pingSentAtMs).toInt().coerceAtLeast(1)
                    _state.update { it.copy(pingMs = rtt) }
                }
            }

            "battle_done" -> {
                val winnerId = dataObj.optString("winnerId", "").ifBlank { obj.optString("winnerId", "") }
                UserDiskCache.clearBattleCaches()
                _state.update {
                    it.copy(
                        phase = BattlePhase.DONE,
                        winnerId = winnerId.ifBlank { null },
                        isDraw = false,
                        attackingPokemonId = null,
                    )
                }
            }

            "battle_draw" -> {
                UserDiskCache.clearBattleCaches()
                _state.update {
                    it.copy(
                        phase = BattlePhase.DONE,
                        winnerId = null,
                        isDraw = true,
                        attackingPokemonId = null,
                    )
                }
            }
        }
    }

    private fun startLoadingPhase() {
        assetsRequested = true
        _state.update { it.copy(phase = BattlePhase.LOADING) }
        sendEvent(
            "get_loading_assets",
            JSONObject().apply {
                put("roomId", activeRoomId)
            },
        )
    }

    private fun resolveAnimUrl(
        folder: String,
        raw: String?,
    ): String? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val normalized = clean.trimStart('/')
        return if (normalized.startsWith("battle/")) {
            UserApiBattle.battleAssetUrl(normalized)
        } else {
            UserApiBattle.battleAssetUrl("battle/$folder/$normalized")
        }
    }

    private fun parsePlayerAssetObject(
        uid: String,
        pObj: JSONObject,
        existingMe: RealtimePlayerState,
        existingEnemy: RealtimePlayerState,
        newMeta: MutableMap<String, RealtimePokemonMeta>,
    ): Pair<Boolean, RealtimePlayerState> {
        val resolvedUid = uid.ifBlank { pObj.optString("userId", "") }
        val isBot = pObj.optBoolean("is_bot", false) || pObj.optInt("is_bot", 0) == 1
        val isMe =
            if (isSpectator) {
                when {
                    existingMe.userId.isNotBlank() && resolvedUid.isNotBlank() -> resolvedUid == existingMe.userId
                    existingEnemy.userId.isNotBlank() && resolvedUid.isNotBlank() -> resolvedUid != existingEnemy.userId
                    else -> existingMe.userId.isBlank()
                }
            } else if (myUserId.isNotBlank()) {
                resolvedUid == myUserId
            } else {
                !isBot && existingMe.userId.isBlank()
            }
        val existing = if (isMe) existingMe else existingEnemy
        val rawName = pObj.optString("name", "").trim()
        val displayName =
            when {
                rawName.isBlank() -> existing.name.ifBlank { if (isMe) "You" else "Opponent" }
                isBot && !rawName.startsWith("[BOT]") -> "[BOT] $rawName"
                else -> rawName
            }
        val rank = pObj.optString("rank", "").ifBlank { existing.rank }
        val isPro = pObj.optString("pro", "") == "1" || pObj.optBoolean("pro", false)
        val pkArr = pObj.optJSONArray("pokemon") ?: pObj.optJSONArray("pokemons")
        val existingById = existing.pokemons.associateBy { it.id }
        val pkStates = mutableListOf<RealtimePokemonState>()

        if (pkArr != null) {
            for (j in 0 until pkArr.length()) {
                val pk = pkArr.optJSONObject(j) ?: continue
                val pkId = pk.optString("id", "$resolvedUid-$j")
                val anim = pk.optJSONObject("anim")
                val meta =
                    RealtimePokemonMeta(
                        id = pkId,
                        no = pk.optString("no", ""),
                        name = pk.optString("name", ""),
                        lv = pk.optInt("lv", 1),
                        exp = pk.optInt("exp", 0),
                        expMax = pk.optInt("exp_max", 100),
                        avaUrl = resolveAnimUrl("ava", anim?.optString("ava")),
                        fntUrl = resolveAnimUrl("fnt", anim?.optString("fnt")),
                        bckUrl = resolveAnimUrl("bck", anim?.optString("bck")),
                        wlkUrl = resolveAnimUrl("wlk", anim?.optString("wlk")),
                        atkUrl = resolveAnimUrl("atk", anim?.optString("atk")),
                    )
                newMeta[pkId] = meta
                val unsignedId = pkId.removePrefix("-")
                if (unsignedId.isNotBlank() && !newMeta.containsKey(unsignedId)) {
                    newMeta[unsignedId] = meta
                }
                val prev = existingById[pkId] ?: existingById["-$unsignedId"] ?: existingById[unsignedId]
                pkStates +=
                    prev?.copy(meta = meta)
                        ?: RealtimePokemonState(
                            id = pkId,
                            position = -1,
                            meta = meta,
                        )
            }
        }

        val parsed =
            existing.copy(
                userId = resolvedUid.ifBlank { existing.userId },
                name = displayName,
                rank = rank,
                isPro = isPro,
                isBot = isBot,
                isEnemy = !isMe,
                pokemons = if (pkStates.isNotEmpty()) pkStates else existing.pokemons,
            )
        return isMe to parsed
    }

    private fun applyLoadingAssetsMap(playersObj: JSONObject) {
        val newMeta = metaByPokemonId.toMutableMap()
        var myPlayer = _state.value.me
        var enemyPlayer = _state.value.enemy

        val keys = playersObj.keys()
        while (keys.hasNext()) {
            val uidKey = keys.next()
            val pObj = playersObj.optJSONObject(uidKey) ?: continue
            if (!pObj.has("pokemon") && !pObj.has("pokemons") && !pObj.has("name")) continue
            val (isMe, parsed) =
                parsePlayerAssetObject(
                    uid = uidKey,
                    pObj = pObj,
                    existingMe = myPlayer,
                    existingEnemy = enemyPlayer,
                    newMeta = newMeta,
                )
            if (isMe) {
                myPlayer = parsed
            } else {
                enemyPlayer = parsed
            }
        }

        metaByPokemonId = newMeta
        _state.update { it.copy(me = myPlayer, enemy = enemyPlayer) }
    }

    private fun applyLoadingAssetsArray(playersArr: JSONArray) {
        val newMeta = metaByPokemonId.toMutableMap()
        var myPlayer = _state.value.me
        var enemyPlayer = _state.value.enemy

        for (i in 0 until playersArr.length()) {
            val pObj = playersArr.optJSONObject(i) ?: continue
            val uid = pObj.optString("userId", "")
            val (isMe, parsed) =
                parsePlayerAssetObject(
                    uid = uid,
                    pObj = pObj,
                    existingMe = myPlayer,
                    existingEnemy = enemyPlayer,
                    newMeta = newMeta,
                )
            if (isMe) {
                myPlayer = parsed
            } else {
                enemyPlayer = parsed
            }
        }

        metaByPokemonId = newMeta
        _state.update { it.copy(me = myPlayer, enemy = enemyPlayer) }
    }

    private fun optFlag(
        primary: JSONObject,
        fallback: JSONObject,
        key: String,
    ): Boolean {
        val raw =
            when {
                primary.has(key) -> primary.opt(key)
                fallback.has(key) -> fallback.opt(key)
                else -> null
            } ?: return false
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> raw.equals("true", ignoreCase = true) || raw == "1"
            else -> false
        }
    }

    private fun resolvePokemonTile(
        cur: BattleRealtimeState,
        targetId: String,
    ): Int? {
        if (targetId.isBlank()) return null
        val unsigned = targetId.removePrefix("-")
        val match =
            (cur.me.pokemons + cur.enemy.pokemons).firstOrNull {
                it.id.equals(targetId, ignoreCase = true) ||
                    it.id.removePrefix("-").equals(unsigned, ignoreCase = true)
            }
        return match?.position?.takeIf { it in 0..9 }
    }

    private fun applyBattleTick(
        playersArr: JSONArray,
        timerSec: Int,
    ) {
        var myPlayer = _state.value.me
        var enemyPlayer = _state.value.enemy

        for (i in 0 until playersArr.length()) {
            val pObj = playersArr.optJSONObject(i) ?: continue
            val uid = pObj.optString("userId", "")
            val serverIsEnemy = pObj.optBoolean("isEnemy", false)
            val isLocalEnemy =
                if (isSpectator) {
                    when {
                        uid.isNotBlank() && myPlayer.userId.isNotBlank() -> uid != myPlayer.userId
                        uid.isNotBlank() && enemyPlayer.userId.isNotBlank() -> uid == enemyPlayer.userId
                        else -> serverIsEnemy
                    }
                } else {
                    when {
                        uid.isNotBlank() && myUserId.isNotBlank() -> uid != myUserId
                        uid.isNotBlank() && myPlayer.userId.isNotBlank() -> uid != myPlayer.userId
                        else -> serverIsEnemy
                    }
                }
            // Mirrors o.smali: player SP/energy arrives as "mp" / "maxMp" (fallback to "cp"/"sp")
            val cp =
                when {
                    pObj.has("mp") -> pObj.optInt("mp", 0)
                    pObj.has("cp") -> pObj.optInt("cp", 0)
                    else -> pObj.optInt("sp", 0)
                }
            val maxCp = pObj.optInt("maxMp", 100).coerceAtLeast(1)
            val isLose = pObj.optBoolean("isLose", false)
            val pkArr = pObj.optJSONArray("pokemons") ?: pObj.optJSONArray("pokemon")
            val existing = if (isLocalEnemy) enemyPlayer else myPlayer
            val pkStates = mutableListOf<RealtimePokemonState>()

            if (pkArr != null) {
                for (j in 0 until pkArr.length()) {
                    val pk = pkArr.optJSONObject(j) ?: continue
                    val pkId = pk.optString("id", "$uid-$j")
                    val unsignedId = pkId.removePrefix("-")
                    val meta =
                        metaByPokemonId[pkId]
                            ?: metaByPokemonId[unsignedId]
                            ?: existing.pokemons.firstOrNull { it.id == pkId || it.id.removePrefix("-") == unsignedId }?.meta
                    val rawPos =
                        if (pk.has("position") && !pk.isNull("position")) {
                            pk.optInt("position", -1)
                        } else {
                            -1
                        }
                    // Mirrors o.smali lines 384-402: flip 9 - pos when server side != local perspective
                    val mappedPos =
                        if (rawPos in 0..9) {
                            if (serverIsEnemy != isLocalEnemy) 9 - rawPos else rawPos
                        } else {
                            -1
                        }
                    pkStates +=
                        RealtimePokemonState(
                            id = pkId,
                            summonCp = pk.optInt("cp", 0),
                            hp = pk.optInt("hp", 0),
                            maxHp = pk.optInt("maxHp", 1).coerceAtLeast(1),
                            mp = pk.optInt("mp", 0),
                            maxMp = pk.optInt("maxMp", 100).coerceAtLeast(1),
                            position = mappedPos,
                            isPlay = pk.optBoolean("isPlay", false),
                            isLose = pk.optBoolean("isLose", false),
                            meta = meta,
                        )
                }
            }

            val updated =
                existing.copy(
                    userId = uid.ifBlank { existing.userId },
                    isEnemy = isLocalEnemy,
                    isLose = isLose,
                    cp = cp,
                    maxCp = maxCp,
                    pokemons = if (pkStates.isNotEmpty()) pkStates else existing.pokemons,
                )
            if (isLocalEnemy) {
                enemyPlayer = updated
            } else {
                myPlayer = updated
            }
        }

        _state.update {
            it.copy(
                phase = if (it.phase == BattlePhase.DONE) BattlePhase.DONE else BattlePhase.BATTLING,
                timerSec = timerSec,
                me = myPlayer,
                enemy = enemyPlayer,
            )
        }
    }
}

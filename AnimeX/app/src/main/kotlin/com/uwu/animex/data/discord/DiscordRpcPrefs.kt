package com.uwu.animex.data.discord

import android.content.Context
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscordRpcSettings(
    val enabled: Boolean = false,
    val token: String = "",
    val refreshToken: String = "",
    val tokenExpiryMs: Long = 0L,
    val username: String = "",
    val showTimestamps: Boolean = true,
    val showArtwork: Boolean = true,
    val showEpisodeTitle: Boolean = true,
) {
    val isLoggedIn: Boolean
        get() = refreshToken.isNotBlank()
}

object DiscordRpcPrefs {
    @Volatile
    private var appContext: Context? = null

    private val _settings = MutableStateFlow(DiscordRpcSettings())
    val settings: StateFlow<DiscordRpcSettings> = _settings.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val p = app.getSharedPreferences(PrefKeys.Discord.FILE, Context.MODE_PRIVATE)
        val d = DiscordRpcSettings()
        val refresh = p.getString(PrefKeys.Discord.REFRESH_TOKEN, d.refreshToken).orEmpty().trim()
        val access = if (refresh.isNotBlank()) p.getString(PrefKeys.Discord.TOKEN, d.token).orEmpty().trim() else ""
        val user = if (refresh.isNotBlank()) p.getString(PrefKeys.Discord.USERNAME, d.username).orEmpty().trim() else ""
        _settings.value =
            DiscordRpcSettings(
                enabled = p.getBoolean(PrefKeys.Discord.ENABLED, d.enabled) && refresh.isNotBlank(),
                token = access,
                refreshToken = refresh,
                tokenExpiryMs = p.getLong(PrefKeys.Discord.TOKEN_EXPIRY, d.tokenExpiryMs),
                username = user,
                showTimestamps = p.getBoolean(PrefKeys.Discord.SHOW_TIMESTAMPS, d.showTimestamps),
                showArtwork = p.getBoolean(PrefKeys.Discord.SHOW_ARTWORK, d.showArtwork),
                showEpisodeTitle = p.getBoolean(PrefKeys.Discord.SHOW_EPISODE_TITLE, d.showEpisodeTitle),
            )
    }

    fun setEnabled(enabled: Boolean) {
        update { it.copy(enabled = enabled && it.isLoggedIn) }
        if (!enabled) {
            DiscordRpcManager.disconnect()
        } else {
            DiscordRpcManager.repushLatest()
        }
    }

    fun saveOAuthTokens(
        accessToken: String,
        refreshToken: String,
        expiresInSec: Long,
        username: String? = null,
    ) {
        val cleanAccess = accessToken.trim()
        val cleanRefresh = refreshToken.trim()
        val expiryMs = System.currentTimeMillis() + (expiresInSec.coerceAtLeast(60L) * 1000L)
        update { prev ->
            prev.copy(
                token = cleanAccess,
                refreshToken = cleanRefresh.ifBlank { prev.refreshToken },
                tokenExpiryMs = expiryMs,
                username = username?.trim()?.ifBlank { prev.username } ?: prev.username,
                enabled = cleanAccess.isNotBlank(),
            )
        }
        DiscordRpcManager.repushLatest()
    }

    fun invalidateAccessToken() {
        update { it.copy(tokenExpiryMs = 0L) }
    }

    fun saveLoginChallenge(
        state: String,
        verifier: String,
    ) {
        appContext
            ?.getSharedPreferences(PrefKeys.Discord.FILE, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(PrefKeys.Discord.LOGIN_STATE, state)
            ?.putString(PrefKeys.Discord.LOGIN_VERIFIER, verifier)
            ?.apply()
    }

    @Synchronized
    fun consumeLoginChallenge(): Pair<String, String>? {
        val p = appContext?.getSharedPreferences(PrefKeys.Discord.FILE, Context.MODE_PRIVATE) ?: return null
        val state = p.getString(PrefKeys.Discord.LOGIN_STATE, null).orEmpty()
        val verifier = p.getString(PrefKeys.Discord.LOGIN_VERIFIER, null).orEmpty()
        p
            .edit()
            .remove(PrefKeys.Discord.LOGIN_STATE)
            .remove(PrefKeys.Discord.LOGIN_VERIFIER)
            .apply()
        if (state.isBlank() || verifier.isBlank()) return null
        return state to verifier
    }

    fun clearCredentials() {
        val oldRefresh = _settings.value.refreshToken
        update {
            it.copy(
                enabled = false,
                token = "",
                refreshToken = "",
                tokenExpiryMs = 0L,
                username = "",
            )
        }
        DiscordRpcManager.disconnect()
        if (oldRefresh.isNotBlank()) {
            DiscordRpcManager.revokeRefreshToken(oldRefresh)
        }
    }

    fun setShowTimestamps(value: Boolean) {
        update { it.copy(showTimestamps = value) }
        DiscordRpcManager.repushLatest()
    }

    fun setShowArtwork(value: Boolean) {
        update { it.copy(showArtwork = value) }
        DiscordRpcManager.repushLatest()
    }

    fun setShowEpisodeTitle(value: Boolean) {
        update { it.copy(showEpisodeTitle = value) }
        DiscordRpcManager.repushLatest()
    }

    private fun update(transform: (DiscordRpcSettings) -> DiscordRpcSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        appContext
            ?.getSharedPreferences(PrefKeys.Discord.FILE, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(PrefKeys.Discord.ENABLED, next.enabled)
            ?.putString(PrefKeys.Discord.TOKEN, next.token)
            ?.putString(PrefKeys.Discord.REFRESH_TOKEN, next.refreshToken)
            ?.putLong(PrefKeys.Discord.TOKEN_EXPIRY, next.tokenExpiryMs)
            ?.putString(PrefKeys.Discord.USERNAME, next.username)
            ?.putBoolean(PrefKeys.Discord.SHOW_TIMESTAMPS, next.showTimestamps)
            ?.putBoolean(PrefKeys.Discord.SHOW_ARTWORK, next.showArtwork)
            ?.putBoolean(PrefKeys.Discord.SHOW_EPISODE_TITLE, next.showEpisodeTitle)
            ?.apply()
    }
}

package com.uwu.animex.data.discord

import android.content.Context
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscordRpcSettings(
    val enabled: Boolean = false,
    val token: String = "",
    val username: String = "",
    val showTimestamps: Boolean = true,
    val showArtwork: Boolean = true,
    val showEpisodeTitle: Boolean = true,
) {
    val isLoggedIn: Boolean
        get() = token.isNotBlank()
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
        _settings.value =
            DiscordRpcSettings(
                enabled = p.getBoolean(PrefKeys.Discord.ENABLED, d.enabled),
                token = p.getString(PrefKeys.Discord.TOKEN, d.token).orEmpty().trim(),
                username = p.getString(PrefKeys.Discord.USERNAME, d.username).orEmpty().trim(),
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

    fun setCredentials(
        token: String,
        username: String,
    ) {
        val cleanToken = token.trim().removeSurrounding("\"")
        val cleanUser = username.trim()
        update {
            it.copy(
                token = cleanToken,
                username = cleanUser,
                enabled = cleanToken.isNotBlank(),
            )
        }
        DiscordRpcManager.repushLatest()
    }

    fun clearCredentials() {
        update {
            it.copy(
                enabled = false,
                token = "",
                username = "",
            )
        }
        DiscordRpcManager.disconnect()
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
            ?.putString(PrefKeys.Discord.USERNAME, next.username)
            ?.putBoolean(PrefKeys.Discord.SHOW_TIMESTAMPS, next.showTimestamps)
            ?.putBoolean(PrefKeys.Discord.SHOW_ARTWORK, next.showArtwork)
            ?.putBoolean(PrefKeys.Discord.SHOW_EPISODE_TITLE, next.showEpisodeTitle)
            ?.apply()
    }
}

package com.uwu.animex.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Server
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.tv.NobarMiniController

data class DirectMediaItem(
    val id: String,
    val title: String,
    val label: String,
    val badge: String,
    val servers: List<Server>,
    val initialServerIndex: Int = 0,
)

data class PlayerSessionRequest(
    val epId: String,
    val title: String,
    val movieId: String? = null,
    val epIndex: String? = null,
    val startAtMs: Long? = null,
    val directServers: List<Server> = emptyList(),
    val initialServerIndex: Int = 0,
    val directPlaylist: List<DirectMediaItem> = emptyList(),
    val directPlaylistIndex: Int = 0,
    val nonce: Long = System.nanoTime(),
)

object MiniPlayerController {
    var request: PlayerSessionRequest? by mutableStateOf(null)
        private set

    var expanded: Boolean by mutableStateOf(false)
        private set

    var currentEpId: String? by mutableStateOf(null)
        private set

    var currentEpisodeTitle: String by mutableStateOf("")
        private set

    var currentAnimeTitle: String by mutableStateOf("")
        private set

    var currentEpIndex: String? by mutableStateOf(null)
        private set

    var currentPoster: String? by mutableStateOf(null)
        private set

    val isActive: Boolean
        get() = request != null

    val isMinimized: Boolean
        get() = request != null && !expanded

    fun open(
        epId: String,
        title: String,
        movieId: String? = null,
        epIndex: String? = null,
        startAtMs: Long? = null,
    ) {
        val cleanEpId = epId.trim()
        if (cleanEpId.isEmpty()) return
        NobarMiniController.close()
        val normalizedIndex = epIndex.toEpisodeIndex()
        val cleanMovieId = movieId?.trim()?.takeIf { it.isNotEmpty() }

        val active = request
        val sameEpisodeRunning =
            active != null &&
                (currentEpId == cleanEpId || (currentEpId == null && active.epId == cleanEpId)) &&
                startAtMs == null

        if (sameEpisodeRunning) {
            expanded = true
            val _ = runCatching { PlaybackSessions.current?.player?.play() }
            return
        }

        val animeBase = title.substringBeforeLast(" - Ep ", title).trim()
        currentEpId = cleanEpId
        currentAnimeTitle = animeBase
        currentEpIndex = normalizedIndex
        currentEpisodeTitle =
            if (!normalizedIndex.isNullOrBlank()) {
                "Episode $normalizedIndex"
            } else {
                title
            }
        request =
            PlayerSessionRequest(
                epId = cleanEpId,
                title = title,
                movieId = cleanMovieId,
                epIndex = normalizedIndex,
                startAtMs = startAtMs?.takeIf { it >= 0L },
            )
        expanded = true
    }

    fun openDirect(
        mediaId: String,
        title: String,
        subtitle: String,
        animeTitle: String,
        servers: List<Server>,
        initialServerIndex: Int = 0,
        movieId: String? = null,
        poster: String? = null,
        startExpanded: Boolean = true,
        playlist: List<DirectMediaItem> = emptyList(),
        playlistIndex: Int = 0,
    ) {
        val cleanId = mediaId.trim()
        if (cleanId.isEmpty() || servers.isEmpty()) return
        NobarMiniController.close()
        val cleanMovieId = movieId?.trim()?.takeIf { it.isNotEmpty() }
        val safeIdx = initialServerIndex.coerceIn(0, servers.lastIndex)
        val safePlaylistIdx =
            if (playlist.isNotEmpty()) playlistIndex.coerceIn(0, playlist.lastIndex) else 0

        currentEpId = cleanId
        currentAnimeTitle = animeTitle.trim().ifBlank { title }
        currentEpisodeTitle = subtitle.trim().ifBlank { title }
        currentEpIndex = null
        currentPoster = poster?.trim()?.takeIf { it.isNotEmpty() }
        request =
            PlayerSessionRequest(
                epId = cleanId,
                title = title,
                movieId = cleanMovieId,
                epIndex = null,
                startAtMs = 0L,
                directServers = servers,
                initialServerIndex = safeIdx,
                directPlaylist = playlist,
                directPlaylistIndex = safePlaylistIdx,
            )
        expanded = startExpanded
    }

    fun selectDirectPlaylistIndex(
        index: Int,
        preferredServerId: String? = null,
    ) {
        val active = request ?: return
        val list = active.directPlaylist
        if (index !in list.indices) return
        val item = list[index]
        if (item.servers.isEmpty()) return
        val effectivePref =
            when {
                preferredServerId == "animethemes-audio" ||
                    preferredServerId == "animethemes-video" ->
                    if (PlayerPrefs.themeAudioOnly.value) "animethemes-audio" else "animethemes-video"
                preferredServerId != null -> preferredServerId
                PlayerPrefs.themeAudioOnly.value -> "animethemes-audio"
                else -> null
            }
        val resolvedIdx =
            effectivePref
                ?.let { pref -> item.servers.indexOfFirst { it.id == pref }.takeIf { it >= 0 } }
                ?: item.initialServerIndex.coerceIn(0, item.servers.lastIndex)

        currentEpId = item.id
        currentEpisodeTitle = item.badge
        currentEpIndex = null
        request =
            PlayerSessionRequest(
                epId = item.id,
                title = item.title,
                movieId = active.movieId,
                epIndex = null,
                startAtMs = 0L,
                directServers = item.servers,
                initialServerIndex = resolvedIdx,
                directPlaylist = list,
                directPlaylistIndex = index,
            )
    }

    fun syncMetadata(
        epId: String,
        episodeTitle: String,
        animeTitle: String,
        epIndex: String?,
        poster: String?,
    ) {
        currentEpId = epId
        if (episodeTitle.isNotBlank()) currentEpisodeTitle = episodeTitle
        if (animeTitle.isNotBlank()) currentAnimeTitle = animeTitle
        currentEpIndex = epIndex
        if (!poster.isNullOrBlank()) currentPoster = poster
    }

    fun minimize() {
        if (request != null) {
            expanded = false
        }
    }

    fun expand() {
        if (request != null) {
            expanded = true
        }
    }

    fun close() {
        request = null
        expanded = false
        currentEpId = null
        currentEpisodeTitle = ""
        currentAnimeTitle = ""
        currentEpIndex = null
        currentPoster = null
        PlaybackSessions.stop()
    }
}

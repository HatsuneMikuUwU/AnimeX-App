package com.uwu.animex.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.discord.DiscordActivitySnapshot
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.local.ArtworkOverride
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.util.DisplayRefreshRate
import kotlinx.coroutines.delay

@Immutable
internal data class MiniPlayerSnapshot(
    val playWhenReady: Boolean = true,
    val ended: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Composable
internal fun PlayerRefreshRateEffect(
    playerRef: Player?,
    expanded: Boolean,
    fullscreen: Boolean,
) {
    DisposableEffect(playerRef, expanded, fullscreen) {
        val p = playerRef

        fun syncRefreshRate(playing: Boolean) {
            DisplayRefreshRate.setVideoPlayerIsActive(
                portrait = playing && expanded && !fullscreen,
                fullscreen = playing && expanded && fullscreen,
            )
        }
        syncRefreshRate(p?.isPlaying == true)
        val listener =
            if (p != null) {
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        syncRefreshRate(isPlaying)
                    }
                }.also { p.addListener(it) }
            } else {
                null
            }
        onDispose {
            if (p != null && listener != null) p.removeListener(listener)
            DisplayRefreshRate.setVideoPlayerIsActive(portrait = false, fullscreen = false)
        }
    }
}

@Composable
internal fun PlayerDiscordRpcEffect(
    playerRef: Player?,
    activeTitle: String,
    curIndex: String?,
    aniZip: AniZipInfo?,
    artworkOverride: ArtworkOverride?,
    isDirectMode: Boolean = false,
    directItem: DirectMediaItem? = null,
    isAudioOnly: Boolean = false,
) {
    DisposableEffect(
        playerRef,
        activeTitle,
        curIndex,
        aniZip,
        artworkOverride,
        MiniPlayerController.currentPoster,
        isDirectMode,
        directItem,
        isAudioOnly,
    ) {
        val p = playerRef
        val animeName =
            if (isDirectMode) {
                activeTitle.substringBefore(" - ", activeTitle)
            } else {
                activeTitle.substringBeforeLast(" - Ep ", activeTitle)
            }
        val epNum = if (isDirectMode) null else curIndex?.trim()?.toIntOrNull()
        val epLabel =
            if (isDirectMode) {
                directItem?.badge?.trim()?.takeIf { it.isNotBlank() }
                    ?: curIndex?.trim()?.takeIf { it.isNotBlank() }
            } else {
                curIndex?.takeIf { it.isNotBlank() }?.let { "Episode $it" }
            }
        val epTitle =
            if (isDirectMode) {
                directItem
                    ?.label
                    ?.substringAfter(" · ", "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: activeTitle
                        .substringAfter(" · ", "")
                        .trim()
                        .takeIf { it.isNotBlank() }
            } else {
                epNum?.let {
                    aniZip
                        ?.episodes
                        ?.get(it)
                        ?.title
                        ?.trim()
                        ?.takeIf { t -> t.isNotBlank() }
                }
            }
        val posterCandidates =
            listOfNotNull(
                artworkOverride?.poster?.takeIf { it.isNotBlank() },
                aniZip
                    ?.posters
                    ?.firstOrNull()
                    ?.url
                    ?.takeIf { it.isNotBlank() },
                MiniPlayerController.currentPoster?.takeIf { it.isNotBlank() },
                epNum?.let {
                    aniZip
                        ?.episodes
                        ?.get(it)
                        ?.image
                        ?.takeIf { u -> u.isNotBlank() }
                },
                artworkOverride?.cover?.takeIf { it.isNotBlank() },
                aniZip
                    ?.covers
                    ?.firstOrNull()
                    ?.url
                    ?.takeIf { it.isNotBlank() },
            ).distinct()
        val poster = posterCandidates.firstOrNull()
        val fallbackPosters = posterCandidates.drop(1)

        fun syncDiscord(playing: Boolean) {
            DiscordRpcManager.updateActivity(
                DiscordActivitySnapshot(
                    animeTitle = animeName,
                    episodeLabel = epLabel,
                    episodeTitle = epTitle,
                    posterUrl = poster,
                    fallbackPosterUrls = fallbackPosters,
                    isPlaying = playing,
                    positionMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                    durationMs = p?.duration?.coerceAtLeast(0L) ?: 0L,
                    isLive = false,
                    isListening = isDirectMode && isAudioOnly,
                ),
            )
        }

        syncDiscord(p?.isPlaying == true)
        val listener =
            if (p != null) {
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        syncDiscord(isPlaying)
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int,
                    ) {
                        if (p.isPlaying) syncDiscord(true)
                    }
                }.also { p.addListener(it) }
            } else {
                null
            }
        onDispose {
            if (p != null && listener != null) p.removeListener(listener)
            DiscordRpcManager.clearActivity()
        }
    }
}

@Composable
internal fun rememberMiniPlayerSnapshot(
    playerRef: Player?,
    expanded: Boolean,
): MiniPlayerSnapshot {
    var playWhenReady by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }
    var pos by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }

    DisposableEffect(playerRef) {
        val p = playerRef ?: return@DisposableEffect onDispose {}
        playWhenReady = p.playWhenReady
        ended = p.playbackState == Player.STATE_ENDED
        buffering = p.playbackState == Player.STATE_BUFFERING
        pos = p.currentPosition.coerceAtLeast(0L)
        buffered = p.bufferedPosition.coerceAtLeast(0L)
        dur = p.duration.coerceAtLeast(0L)
        val listener =
            object : Player.Listener {
                override fun onPlayWhenReadyChanged(
                    newPlayWhenReady: Boolean,
                    reason: Int,
                ) {
                    playWhenReady = newPlayWhenReady
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    ended = playbackState == Player.STATE_ENDED
                    buffering = playbackState == Player.STATE_BUFFERING
                    dur = p.duration.coerceAtLeast(0L)
                }
            }
        p.addListener(listener)
        onDispose { p.removeListener(listener) }
    }

    LaunchedEffect(playerRef, expanded) {
        val p = playerRef ?: return@LaunchedEffect
        if (expanded) return@LaunchedEffect
        while (true) {
            pos = p.currentPosition.coerceAtLeast(0L)
            buffered = p.bufferedPosition.coerceAtLeast(0L)
            dur = p.duration.coerceAtLeast(0L)
            delay(400)
        }
    }

    return MiniPlayerSnapshot(
        playWhenReady = playWhenReady,
        ended = ended,
        buffering = buffering,
        positionMs = pos,
        bufferedMs = buffered,
        durationMs = dur,
    )
}

@Composable
internal fun PlayerServerUsageReportEffect(
    playerRef: Player?,
    activeEpId: String,
    activeServerId: String?,
) {
    LaunchedEffect(playerRef, activeEpId, activeServerId) {
        val p = playerRef ?: return@LaunchedEffect
        val serverId = activeServerId ?: return@LaunchedEffect
        var elapsedPlayingMs = 0L
        while (elapsedPlayingMs < 60_000L) {
            delay(1_000L)
            if (p.isPlaying) {
                elapsedPlayingMs += 1_000L
            }
        }
        runSuspendCatching { UserApi.reportUseServerUser(serverId) }
    }
}

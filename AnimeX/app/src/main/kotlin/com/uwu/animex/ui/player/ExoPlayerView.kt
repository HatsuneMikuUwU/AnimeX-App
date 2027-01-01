@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.uwu.animex.MainActivity
import com.uwu.animex.R
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.local.Progress
import com.uwu.animex.service.PlaybackService
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.player.PipHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.UnknownServiceException
import kotlin.coroutines.resume
import kotlin.math.abs

private const val BUFFER_MIN_MS = 30_000
private const val BUFFER_MAX_MS = 90_000
private const val BUFFER_FOR_PLAYBACK_MS = 1_500
private const val BUFFER_FOR_REBUFFER_MS = 3_000
private const val MAX_AUTO_RETRIES = 2
private const val RETRY_DELAY_MS = 1_500L
private const val RESEEK_TOLERANCE_MS = 2_000L

private const val TS_PACKET_SIZE = 188
private const val TS_SYNC_BYTE: Byte = 0x47

private fun String.isOfflineUri(): Boolean = startsWith("content://") || startsWith("file://")

private suspend fun sniffOfflineMime(
    ctx: Context,
    url: String,
): String =
    withContext(Dispatchers.IO) {
        runCatching {
            ctx.contentResolver.openInputStream(Uri.parse(url))?.use { input ->
                val head = ByteArray(TS_PACKET_SIZE + 1)
                var read = 0
                while (read < head.size) {
                    val n = input.read(head, read, head.size - read)
                    if (n < 0) break
                    read += n
                }
                if (read == head.size && head[0] == TS_SYNC_BYTE && head[TS_PACKET_SIZE] == TS_SYNC_BYTE) {
                    MimeTypes.VIDEO_MP2T
                } else {
                    MimeTypes.VIDEO_MP4
                }
            }
        }.getOrNull() ?: MimeTypes.VIDEO_MP4
    }

private fun PlaybackException.isTransientNetworkError(): Boolean =
    errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun ExoView(
    url: String,
    epId: String,
    title: String,
    subtitle: String,
    movieId: String?,
    epIndex: String?,
    initialPositionMs: Long?,
    resize: PlayerResize,
    saveHistory: Boolean = true,
    isFinished: () -> Boolean,
    onEnded: () -> Unit,
    onProgressSaved: (crossedDone: Boolean) -> Unit = {},
    onStreamError: (PlaybackException) -> Unit = {},
    ambientGlowActive: Boolean = false,
    onAmbientFrameChanged: (AmbientGlowFrame?) -> Unit = {},
    overlay: @Composable (ExoPlayer) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestIsFinished by rememberUpdatedState(isFinished)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnProgressSaved by rememberUpdatedState(onProgressSaved)
    val latestOnStreamError by rememberUpdatedState(onStreamError)
    val latestOnAmbientFrameChanged by rememberUpdatedState(onAmbientFrameChanged)

    val audioFocus by PlayerPrefs.audioFocus.collectAsStateWithLifecycle()
    val pauseOnNoisy by PlayerPrefs.pauseOnNoisy.collectAsStateWithLifecycle()

    val reusedSession =
        remember(epId, url) {
            val session = PlaybackSessions.current
            val existing = session?.player as? ExoPlayer
            val reusable =
                existing != null &&
                    PlaybackSessions.episodeId == epId &&
                    PlaybackSessions.streamUrl == url &&
                    runCatching {
                        existing.mediaItemCount > 0 &&
                            existing.playbackState != Player.STATE_IDLE &&
                            existing.playerError == null
                    }.getOrDefault(false)
            if (reusable) session else null
        }
    val reusing = reusedSession != null
    val player =
        remember(epId, url) {
            (reusedSession?.player as? ExoPlayer) ?: run {
                val _ = runCatching { PlaybackSessions.current?.player?.pause() }
                val client = NetworkModule.streamClient
                val browserUa =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                val dataSource =
                    OkHttpDataSource
                        .Factory(client)
                        .setUserAgent(browserUa)
                val defaultDataSource = DefaultDataSource.Factory(ctx, dataSource)
                val renderers = DefaultRenderersFactory(ctx).setEnableDecoderFallback(true)
                val extractors =
                    DefaultExtractorsFactory()
                        .setFragmentedMp4ExtractorFlags(FragmentedMp4Extractor.FLAG_MERGE_FRAGMENTED_SIDX)
                val bufferSize = PlayerPrefs.playbackBufferSize.value
                val loadControl =
                    DefaultLoadControl
                        .Builder()
                        .setBufferDurationsMs(
                            bufferSize.scaleDurationMs(BUFFER_MIN_MS),
                            bufferSize.scaleDurationMs(BUFFER_MAX_MS),
                            BUFFER_FOR_PLAYBACK_MS,
                            BUFFER_FOR_REBUFFER_MS,
                        ).apply {
                            bufferSize.targetBufferBytes()?.let { setTargetBufferBytes(it) }
                        }.setPrioritizeTimeOverSizeThresholds(true)
                        .build()
                ExoPlayer
                    .Builder(ctx, renderers)
                    .setMediaSourceFactory(
                        DefaultMediaSourceFactory(ctx, extractors).setDataSourceFactory(defaultDataSource),
                    ).setLoadControl(loadControl)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .build()
            }
        }
    LaunchedEffect(player, audioFocus) {
        player.setAudioAttributes(
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            audioFocus,
        )
    }
    LaunchedEffect(player, pauseOnNoisy) { player.setHandleAudioBecomingNoisy(pauseOnNoisy) }

    var appliedResume by remember(epId) { mutableStateOf(false) }
    LaunchedEffect(player, url) {
        if (reusing) {
            appliedResume = true
            player.setVideoDisabled(false)
            return@LaunchedEffect
        }
        val start =
            if (!appliedResume) {
                appliedResume = true
                initialPositionMs?.coerceAtLeast(0L)
                    ?: if (saveHistory) Progress.resumePosition(epId) else 0L
            } else {
                0L
            }
        val offline = url.isOfflineUri()
        val offlineMime = if (offline) sniffOfflineMime(ctx, url) else null
        val item =
            MediaItem
                .Builder()
                .setUri(url)
                .apply { offlineMime?.let { setMimeType(it) } }
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(title)
                        .setArtist(subtitle)
                        .build(),
                ).build()
        player.setMediaItem(item, start)
        player.prepare()
        player.playWhenReady = true
        if (offline && start > 0L) {
            suspendCancellableCoroutine<Unit> { cont ->
                val reseekListener =
                    object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState != Player.STATE_READY) return
                            player.removeListener(this)
                            if (abs(player.currentPosition - start) > RESEEK_TOLERANCE_MS) player.seekTo(start)
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }
                player.addListener(reseekListener)
                cont.invokeOnCancellation { player.removeListener(reseekListener) }
            }
        }
    }
    LaunchedEffect(player, saveHistory) {
        if (!saveHistory) return@LaunchedEffect
        while (true) {
            delay(5_000)
            if (player.isPlaying && !latestIsFinished()) {
                val crossed = Progress.save(epId, player.currentPosition, player.duration)
                latestOnProgressSaved(crossed)
            }
        }
    }

    var keepOn by remember(player) { mutableStateOf(player.shouldKeepScreenOn()) }
    DisposableEffect(player) {
        var retries = 0
        var retryJob: Job? = null
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (!saveHistory) return
                    if (isPlaying) {
                        History.commit(epId, movieId)
                    } else if (player.playbackState == Player.STATE_READY && !player.playWhenReady) {
                        val _ = runCatching {
                            if (!latestIsFinished()) {
                                val crossed = Progress.save(epId, player.currentPosition, player.duration)
                                latestOnProgressSaved(crossed)
                            }
                        }
                    }
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    keepOn = player.shouldKeepScreenOn()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    keepOn = player.shouldKeepScreenOn()
                    if (playbackState == Player.STATE_READY) retries = 0
                    if (playbackState == Player.STATE_ENDED && player.mediaItemCount > 0) latestOnEnded()
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (error.isTransientNetworkError() &&
                        retries < MAX_AUTO_RETRIES &&
                        ConnectivityMonitor.isOnline()
                    ) {
                        retries++
                        val attempt = retries
                        retryJob?.cancel()
                        retryJob =
                            scope.launch {
                                delay(RETRY_DELAY_MS * attempt)
                                val _ = runCatching { if (player.playerError != null) player.prepare() }
                            }
                    } else {
                        latestOnStreamError(error)
                    }
                }
            }
        player.addListener(listener)
        if (reusing && player.playbackState == Player.STATE_ENDED) latestOnEnded()
        onDispose {
            retryJob?.cancel()
            retryJob = null
            player.removeListener(listener)
            if (saveHistory && PlaybackSessions.current?.player === player && !latestIsFinished()) {
                val crossed = Progress.save(epId, player.currentPosition, player.duration)
                latestOnProgressSaved(crossed)
                Progress.flush()
            }
        }
    }
    val backgroundPlay by PlayerPrefs.backgroundPlay.collectAsStateWithLifecycle()

    val lifecycleOwner: LifecycleOwner = (ctx.findActivity() as? LifecycleOwner) ?: LocalLifecycleOwner.current
    val inPip by PipHelper.inPip.collectAsStateWithLifecycle()
    var inForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(player, lifecycleOwner, backgroundPlay) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        inForeground = false
                        if (!PipHelper.inPip.value) player.onAppBackgrounded(backgroundPlay)
                    }
                    Lifecycle.Event.ON_START -> {
                        inForeground = true
                        player.setVideoDisabled(false)
                    }
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(player, lifecycleOwner, backgroundPlay) {
        PipHelper.inPip.collect { inPip ->
            if (!inPip && !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                player.onAppBackgrounded(backgroundPlay)
            }
        }
    }
    DisposableEffect(player) {
        if (reusing) return@DisposableEffect onDispose { }
        val appCtx = ctx.applicationContext
        val session =
            MediaSession
                .Builder(appCtx, player)
                .setId("animex-${System.nanoTime()}")
                .setSessionActivity(
                    PendingIntent.getActivity(
                        appCtx,
                        0,
                        Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                ).build()
        PlaybackSessions.attachSession(
            session = session,
            episodeId = epId,
            title = title,
            subtitle = subtitle,
            movieId = movieId,
            episodeIndex = epIndex,
            streamUrl = url,
        )
        val controller =
            MediaController
                .Builder(appCtx, SessionToken(appCtx, ComponentName(appCtx, PlaybackService::class.java)))
                .buildAsync()
        PlaybackSessions.attachController(session, controller)
        onDispose { }
    }
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    val effectApplier = remember { VideoEffectApplier() }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(playerViewRef, videoEffect) {
        val pv = playerViewRef ?: return@DisposableEffect onDispose { }
        val target = pv.videoSurfaceView ?: pv
        effectApplier.apply(target, videoEffect, 0f)
        val listener =
            View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                effectApplier.apply(v, videoEffect, 0f)
            }
        target.addOnLayoutChangeListener(listener)
        onDispose {
            target.removeOnLayoutChangeListener(listener)
        }
    }

    val surfaceVisible = inForeground || inPip
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    LaunchedEffect(playerViewRef, ambientGlowActive, keepOn, surfaceVisible, reduceMotion) {
        if (!ambientGlowActive || !surfaceVisible) {
            latestOnAmbientFrameChanged(null)
            return@LaunchedEffect
        }
        val pv = playerViewRef ?: return@LaunchedEffect
        val powerManager = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val sampleIntervalMs = if (reduceMotion) 3_000L else 2_000L
        var seq = 0L
        while (true) {
            if (powerManager?.isPowerSaveMode == true) {
                latestOnAmbientFrameChanged(null)
            } else {
                val tv = pv.videoSurfaceView as? TextureView
                if (tv != null) {
                    seq += 1L
                    latestOnAmbientFrameChanged(captureAmbientGlowFrame(tv, seq))
                }
            }
            if (!keepOn) break
            delay(sampleIntervalMs)
        }
    }

    LaunchedEffect(playerViewRef, videoEffect, keepOn, surfaceVisible) {
        if (!VideoEffectsSupported || !videoEffect.animated || !keepOn || !surfaceVisible) return@LaunchedEffect
        val pv = playerViewRef ?: return@LaunchedEffect
        val target = pv.videoSurfaceView ?: pv
        var startNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) startNanos = frameNanos
                val elapsedSec = (frameNanos - startNanos) / 1_000_000_000f
                effectApplier.apply(target, videoEffect, elapsedSec)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { viewCtx ->
                (LayoutInflater.from(viewCtx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                    this.player = player
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    playerViewRef = this
                }
            },
            update = {
                it.player = player
                it.resizeMode = resize.exoMode
                it.keepScreenOn = keepOn
                if (playerViewRef !== it) playerViewRef = it
                effectApplier.apply(it.videoSurfaceView ?: it, videoEffect, 0f)
            },
            modifier = Modifier.fillMaxSize(),
        )
        overlay(player)
    }
}

private fun Player.shouldKeepScreenOn(): Boolean =
    playWhenReady && (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_READY)

private fun ExoPlayer.setVideoDisabled(disabled: Boolean) {
    trackSelectionParameters =
        trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled)
            .build()
}

private fun ExoPlayer.onAppBackgrounded(backgroundPlay: Boolean) {
    if (backgroundPlay) setVideoDisabled(true) else pause()
}

@androidx.annotation.OptIn(UnstableApi::class)
internal fun PlaybackException.toStreamMessage(): String {
    val chain = generateSequence<Throwable>(this) { it.cause }
    val networkFailure = isTransientNetworkError()
    val httpStatus = chain.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
    return when {
        chain.any {
            it.javaClass.simpleName == "CleartextNotPermittedException" || it is UnknownServiceException
        } ->
            AppStrings.get(R.string.str_this_server_only_supports_insecure_http)
        networkFailure && !ConnectivityMonitor.isOnline() ->
            AppStrings.get(R.string.str_you_re_offline_stream_cannot_be)
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            AppStrings.get(R.string.str_server_timeout)
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
            AppStrings.get(R.string.str_cannot_connect_to_streaming_server)
        httpStatus == 401 || httpStatus == 403 ->
            AppStrings.get(R.string.str_video_link_was_rejected_by_the)
        httpStatus == 404 || httpStatus == 410 ->
            AppStrings.get(R.string.str_this_video_is_no_longer_on)
        httpStatus == 429 ->
            AppStrings.get(R.string.str_server_is_receiving_too_many_requests)
        httpStatus != null && httpStatus >= 500 ->
            AppStrings.get(R.string.str_the_streaming_server_is_having_issues)
        errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            AppStrings.get(R.string.str_video_file_not_found)
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
            AppStrings.get(R.string.str_video_format_is_corrupted_or_unsupported)
        errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            AppStrings.get(R.string.str_your_device_cannot_decode_this_video)
        else -> message ?: AppStrings.get(R.string.str_failed_to_play_stream)
    }
}

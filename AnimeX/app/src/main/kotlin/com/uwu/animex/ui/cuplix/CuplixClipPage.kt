package com.uwu.animex.ui.cuplix

import android.content.Context
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.uwu.animex.R
import com.uwu.animex.core.cache.ClipMediaCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.discord.DiscordActivitySnapshot
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.CuplixSaved
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.CompactErrorState
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ShadowIcon
import com.uwu.animex.ui.common.cuplixCountText
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.detail.shareCuplix
import com.uwu.animex.ui.player.PlayerResize
import com.uwu.animex.ui.player.VideoEffectApplier
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Play
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val HOLD_MS = 250L
private const val BUFFER_MIN_MS = 5_000
private const val BUFFER_MAX_MS = 20_000
private const val BUFFER_FOR_PLAYBACK_MS = 500
private const val BUFFER_FOR_REBUFFER_MS = 1_500
internal const val HEART_DURATION_MS = 750
private const val SPINNER_DELAY_MS = 350L
private const val BROWSER_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

internal val posterCache = java.util.concurrent.ConcurrentHashMap<String, String>()

private val ClipAudioAttributes: AudioAttributes =
    AudioAttributes
        .Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

internal val OverlayShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 6f)

internal val OverlayChipColor = Color.White.copy(alpha = 0.22f)

@Composable
internal fun ClipViewsChip(
    clip: Cuplix,
    modifier: Modifier = Modifier,
) {
    if (rememberHideStats()) return
    val views = cuplixCountText(clip.count_views) ?: return
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(OverlayChipColor)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShadowIcon(SolarIcons.LineDuotone.Eye.imageVector, null, size = 16.dp)
        Text(
            AppStrings.get(R.string.fmt_views, views),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            style = TextStyle(shadow = OverlayShadow),
        )
    }
}

internal fun List<Server>.clipServer(): Server? {
    val direct = filter { it.isDirect && !it.link.isNullOrBlank() }
    val target = if (PlayerPrefs.quality == 360) 360 else 480
    return direct
        .filter { it.qualityValue > 0 }
        .minWithOrNull(compareBy<Server>({ abs(it.qualityValue - target) }, { it.qualityValue }))
        ?: direct.firstOrNull()
}

internal data class HeartBurst(
    val id: Long,
    val x: Float,
    val y: Float,
    val tilt: Float,
)

@androidx.annotation.OptIn(UnstableApi::class)
private fun buildClipPlayer(
    ctx: Context,
    url: String,
    startMs: Long,
    endMs: Long,
): ExoPlayer {
    val dataSource =
        CacheDataSource
            .Factory()
            .setCache(ClipMediaCache.get(ctx))
            .setUpstreamDataSourceFactory(
                OkHttpDataSource.Factory(NetworkModule.streamClient).setUserAgent(BROWSER_UA),
            ).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    val loadControl =
        DefaultLoadControl
            .Builder()
            .setBufferDurationsMs(BUFFER_MIN_MS, BUFFER_MAX_MS, BUFFER_FOR_PLAYBACK_MS, BUFFER_FOR_REBUFFER_MS)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    val clipping =
        MediaItem.ClippingConfiguration
            .Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
    val item =
        MediaItem
            .Builder()
            .setUri(url)
            .setClippingConfiguration(clipping)
            .build()
    return ExoPlayer
        .Builder(ctx, DefaultRenderersFactory(ctx).setEnableDecoderFallback(true))
        .setMediaSourceFactory(DefaultMediaSourceFactory(ctx).setDataSourceFactory(dataSource))
        .setLoadControl(loadControl)
        .setHandleAudioBecomingNoisy(true)
        .setAudioAttributes(ClipAudioAttributes, !CuplixPrefs.muted.value)
        .build()
        .apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(item)
            prepare()
            playWhenReady = false
        }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun CuplixClipPage(
    clip: Cuplix,
    active: Boolean,
    preload: Boolean,
    liked: Boolean,
    onLikedChange: (Boolean) -> Unit,
    onOpenAnime: () -> Unit,
    onPlayEpisode: () -> Unit,
    onNeedLogin: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val episodeId = clip.id_episode.orEmpty()
    val startMs = remember(clip.time_start) { clip.clipStartTimeMs() }
    val endMs = remember(clip.time_end, startMs) { clip.clipEndTimeMs(startMs) }

    var attempt by remember { mutableIntStateOf(0) }
    var streamUrl by remember(episodeId, attempt) { mutableStateOf<String?>(null) }
    var failed by remember(episodeId, attempt) { mutableStateOf(false) }
    val loadStream = active || preload
    LaunchedEffect(episodeId, attempt, loadStream) {
        if (!loadStream || streamUrl != null) return@LaunchedEffect
        val server =
            (if (attempt == 0) ClipStreamPrefetch.take(clip) else null)
                ?: resolveClipServer(clip, force = attempt > 0)
        val link = server?.link
        if (link.isNullOrBlank()) failed = true else streamUrl = link
    }

    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    DisposableEffect(streamUrl, startMs, endMs, loadStream) {
        val created = streamUrl?.takeIf { loadStream }?.let { buildClipPlayer(ctx, it, startMs, endMs) }
        player = created
        onDispose {
            player = null
            created?.release()
        }
    }

    var foreground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) foreground = false
                if (event == Lifecycle.Event.ON_START) foreground = true
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var userPaused by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var captionExpanded by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var firstFrame by remember(player) { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var aspect by remember(player) { mutableStateOf<Float?>(null) }
    val shouldPlay = active && foreground && !userPaused && !held && !scrubbing

    DisposableEffect(player) {
        val current = player
        if (current == null) {
            buffering = true
            return@DisposableEffect onDispose {}
        }
        buffering = current.playbackState != Player.STATE_READY
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    firstFrame = true
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    buffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    failed = true
                }
            }
        current.addListener(listener)
        onDispose { current.removeListener(listener) }
    }

    val muted by CuplixPrefs.muted.collectAsStateWithLifecycle()
    LaunchedEffect(player, muted) {
        val current = player ?: return@LaunchedEffect
        current.volume = if (muted) 0f else 1f
        current.setAudioAttributes(ClipAudioAttributes, !muted)
    }
    LaunchedEffect(player, shouldPlay) { player?.playWhenReady = shouldPlay }
    DisposableEffect(active, player, clip, startMs, endMs) {
        if (!active) return@DisposableEffect onDispose {}
        val current = player
        val animeName = clip.anime?.trim()?.takeIf { it.isNotBlank() } ?: "Cuplix"
        val epLabel =
            buildString {
                append("Cuplix")
                clip.episode?.trim()?.takeIf { it.isNotBlank() }?.let {
                    append(" · Ep ")
                    append(it)
                }
            }
        val captionTitle = clip.caption?.trim()?.takeIf { it.isNotBlank() }
        val posterCandidates =
            listOfNotNull(
                clip.poster?.trim()?.takeIf { it.isNotBlank() },
                clip.episode_poster?.trim()?.takeIf { it.isNotBlank() },
                clip.url_thumbnail?.trim()?.takeIf { it.isNotBlank() },
            ).distinct()
        val poster = posterCandidates.firstOrNull()
        val fallbackPosters = posterCandidates.drop(1)
        val clipDurationMs = (endMs - startMs).coerceAtLeast(0L)

        fun syncCuplixDiscord(playing: Boolean) {
            val pos =
                if (current != null) {
                    (current.currentPosition - startMs).coerceAtLeast(0L)
                } else {
                    0L
                }
            val dur =
                if (clipDurationMs > 0L) {
                    clipDurationMs
                } else {
                    current?.duration?.coerceAtLeast(0L) ?: 0L
                }
            DiscordRpcManager.updateActivity(
                DiscordActivitySnapshot(
                    animeTitle = animeName,
                    episodeLabel = epLabel,
                    episodeTitle = captionTitle,
                    posterUrl = poster,
                    fallbackPosterUrls = fallbackPosters,
                    isPlaying = playing,
                    positionMs = pos,
                    durationMs = dur,
                    isLive = false,
                ),
            )
        }

        syncCuplixDiscord(current?.isPlaying == true)
        val listener =
            if (current != null) {
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        syncCuplixDiscord(isPlaying)
                    }
                }.also { current.addListener(it) }
            } else {
                null
            }
        onDispose {
            if (current != null && listener != null) current.removeListener(listener)
        }
    }
    LaunchedEffect(player, active) {
        if (!active) {
            userPaused = false
            progress = 0f
            player?.seekTo(0L)
        }
    }
    LaunchedEffect(player, active, shouldPlay) {
        val current = player ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect

        fun sync() {
            val duration = current.duration
            if (!scrubbing && duration > 0 && duration != C.TIME_UNSET) {
                progress = (current.currentPosition.toFloat() / duration).coerceIn(0f, 1f)
            }
        }
        sync()
        if (!shouldPlay) return@LaunchedEffect
        while (true) {
            delay(100L)
            sync()
        }
    }

    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(buffering, active, failed) {
        if (buffering && active && !failed) {
            delay(SPINNER_DELAY_MS)
            showSpinner = true
        } else {
            showSpinner = false
        }
    }

    val flash = remember { Animatable(0f) }
    var flashTick by remember { mutableIntStateOf(0) }
    var flashShowsPause by remember { mutableStateOf(true) }
    LaunchedEffect(flashTick) {
        if (flashTick == 0) return@LaunchedEffect
        flash.snapTo(1f)
        flash.animateTo(0f, tween(durationMillis = 600, delayMillis = 200))
    }

    val hearts = remember { mutableStateListOf<HeartBurst>() }
    val currentLiked by rememberUpdatedState(liked)
    val currentOnLikedChange by rememberUpdatedState(onLikedChange)
    val hapticHold = rememberStableHapticAction(HapticFeedbackType.LongPress)
    val hapticTap = rememberStableHapticAction(HapticFeedbackType.ContextClick)
    val clipStateKey = remember(clip) { cuplixKey(clip) }
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val savedClips by CuplixSaved.clips.collectAsStateWithLifecycle()
    val isSaved = remember(savedClips, clipStateKey) { savedClips.any { cuplixKey(it) == clipStateKey } }
    val downloadId = remember(clipStateKey) { cuplixDownloadId(clip) }
    val download by remember(downloadId) { Downloads.itemFlow(downloadId) }
        .collectAsStateWithLifecycle(initialValue = Downloads.item(downloadId))
    val startDownload = rememberClipDownload(onMessage)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val ambientLandscape = aspect?.let { it >= 1f } ?: true
        if (active &&
            ambientLandscape &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !clip.url_thumbnail.isNullOrBlank()
        ) {
            Box(Modifier.fillMaxSize()) {
                Poster(clip.url_thumbnail, Modifier.fillMaxSize().blur(48.dp), radius = 0.dp)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
            }
        }
        if (!firstFrame) {
            val landscape = aspect?.let { it >= 1f } ?: true
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Poster(
                    clip.url_thumbnail,
                    if (landscape) Modifier.fillMaxWidth().aspectRatio(16f / 9f) else Modifier.fillMaxSize(),
                    radius = 0.dp,
                )
            }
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

        LaunchedEffect(playerViewRef, videoEffect, shouldPlay) {
            if (!VideoEffectsSupported || !videoEffect.animated || !shouldPlay) return@LaunchedEffect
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

        val activePlayer = player
        if (activePlayer != null) {
            val resizeMode =
                if (aspect?.let { it < 1f } == true) PlayerResize.Zoom.exoMode else PlayerResize.Fit.exoMode
            AndroidView(
                factory = { viewCtx ->
                    (LayoutInflater.from(viewCtx).inflate(R.layout.player_texture_view, null, false) as PlayerView)
                        .apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            this.player = activePlayer
                            playerViewRef = this
                        }
                },
                update = {
                    it.player = activePlayer
                    it.resizeMode = resizeMode
                    it.keepScreenOn = shouldPlay
                    if (playerViewRef !== it) playerViewRef = it
                    effectApplier.apply(it.videoSurfaceView ?: it, videoEffect, 0f)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var holdConsumed = false
                    detectTapGestures(
                        onPress = {
                            holdConsumed = false
                            val job =
                                scope.launch {
                                    delay(HOLD_MS)
                                    holdConsumed = true
                                    held = true
                                    hapticHold()
                                }
                            tryAwaitRelease()
                            job.cancel()
                            held = false
                        },
                        onTap = {
                            if (!holdConsumed) {
                                userPaused = !userPaused
                                flashShowsPause = userPaused
                                flashTick++
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!currentLiked) currentOnLikedChange(true)
                            hapticTap()
                            hearts.add(
                                HeartBurst(
                                    id = System.nanoTime(),
                                    x = offset.x,
                                    y = offset.y,
                                    tilt = listOf(-14f, -8f, 8f, 14f).random(),
                                ),
                            )
                        },
                    )
                },
        )

        val uiAlpha by animateFloatAsState(
            targetValue = if (held || scrubbing) 0f else 1f,
            animationSpec = tween(160),
            label = "cuplixUiAlpha",
        )
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = uiAlpha }) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))),
            )
            ClipInfo(
                clip = clip,
                expanded = captionExpanded,
                onToggleExpanded = { captionExpanded = !captionExpanded },
                onOpenAnime = onOpenAnime,
                onPlayEpisode = onPlayEpisode,
                onOpenProfile = onOpenProfile,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 76.dp, bottom = 44.dp),
            )
            ClipRail(
                clip = clip,
                liked = liked,
                onToggleLike = { onLikedChange(!liked) },
                onComment = { showComments = true },
                onShare = { shareCuplix(ctx, clip) },
                saved = isSaved,
                onToggleSave = {
                    val nowSaved = CuplixSaved.toggle(clip)
                    val message = if (nowSaved) {
                        AppStrings.get(
                            R.string.str_cuplix_saved,
                        )
                    } else {
                        AppStrings.get(R.string.str_removed_from_saved)
                    }
                    onMessage(message)
                },
                download = download,
                onDownload = { startDownload(clip) },
                onOpenAnime = onOpenAnime,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 8.dp, bottom = 44.dp),
            )
        }

        if (showComments && animeinAccountEnabled) {
            val clipId = clip.id.orEmpty()
            if (clipId.isNotBlank()) {
                CuplixCommentSheet(
                    clipId = clipId,
                    onDismiss = { showComments = false },
                    onNeedLogin = {
                        showComments = false
                        onNeedLogin()
                    },
                    onOpenProfile = { uid, uname, av ->
                        showComments = false
                        onOpenProfile(uid, uname, av)
                    },
                )
            } else {
                showComments = false
            }
        }

        Box(
            Modifier
                .align(Alignment.Center)
                .size(84.dp)
                .graphicsLayer {
                    alpha = flash.value
                    val scale = 1.35f - 0.35f * flash.value
                    scaleX = scale
                    scaleY = scale
                }.clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (flashShowsPause) SolarIcons.LineDuotone.Pause.imageVector else SolarIcons.LineDuotone.Play.imageVector,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(46.dp),
            )
        }

        hearts.toList().forEach { burst ->
            key(burst.id) { HeartBurstView(burst) { hearts.remove(burst) } }
        }

        if (showSpinner) {
            AppLoadingIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        if (failed && active) {
            CompactErrorState(
                title = AppStrings.get(R.string.str_failed_to_load_video),
                onRetry = { attempt++ },
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        if (scrubbing) {
            val duration = (player?.duration ?: 0L).takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
            Text(
                "${formatClock((duration * progress).toLong())} / ${formatClock(duration)}",
                Modifier.align(Alignment.Center),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = OverlayShadow),
            )
        }

        ClipProgressBar(
            progress = { progress },
            expanded = userPaused || scrubbing,
            scrubbing = scrubbing,
            onScrubStart = { scrubbing = true },
            onScrubEnd = { scrubbing = false },
            onSeek = { fraction ->
                val current = player
                val duration = current?.duration ?: C.TIME_UNSET
                if (current != null && duration > 0 && duration != C.TIME_UNSET) {
                    current.seekTo((duration * fraction).toLong())
                    progress = fraction
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }
}

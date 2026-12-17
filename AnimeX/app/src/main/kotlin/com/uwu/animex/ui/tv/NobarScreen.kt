@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.tv

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.discord.DiscordActivitySnapshot
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerButton
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.tv.TvClock
import com.uwu.animex.data.tv.TvComment
import com.uwu.animex.data.tv.TvConnectionState
import com.uwu.animex.data.tv.TvRealtimeClient
import com.uwu.animex.data.tv.TvRealtimeEvent
import com.uwu.animex.data.tv.TvSource
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.player.PlayerOptionPanel
import com.uwu.animex.ui.player.VideoEffectApplier
import com.uwu.animex.ui.player.VideoEffectPanel
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported
import com.uwu.animex.ui.util.DisplayRefreshRate
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.squircle.squircleClip
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LIVE_DRIFT_TOLERANCE_MS = 3_000L
private const val COMMENT_ACK_TIMEOUT_MS = 8_000L
private const val MAX_FLOATING_COMMENTS = 40
private const val MAX_VOLUME_BOOST_MB = 1_200
private const val BROWSER_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private val GlassFill = Color(0x78000000)
private val NobarTextShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 6f)
private val GlassBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
private val SleepTimerOptionsMin = listOf(0, 15, 30, 45, 60)

private enum class GestureHudKind { BRIGHTNESS, VOLUME }

private tailrec fun Context.findHostActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findHostActivity()
        else -> null
    }

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun NobarScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenProfile: (userId: String, username: String, avatar: String) -> Unit,
    onNeedLogin: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val activity = remember(ctx) { ctx.findHostActivity() }
    val audioManager = remember(ctx) { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val tvPrefs = remember(ctx) { ctx.applicationContext.getSharedPreferences(PrefKeys.Tv.FILE, Context.MODE_PRIVATE) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // User & PlayerPrefs state
    val accountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val hiddenButtons by PlayerPrefs.hiddenButtons.collectAsStateWithLifecycle()
    val gesturesEnabled by PlayerPrefs.gesturesEnabled.collectAsStateWithLifecycle()
    val swapVolumeBrightness by PlayerPrefs.swapVolumeBrightness.collectAsStateWithLifecycle()
    val volumeBoostEnabled by PlayerPrefs.volumeBoost.collectAsStateWithLifecycle()
    val displayVolPer by PlayerPrefs.displayVolPer.collectAsStateWithLifecycle()
    val controlsTimeoutMs by PlayerPrefs.controlsTimeoutMs.collectAsStateWithLifecycle()
    val showLoadingCircle by PlayerPrefs.showLoadingCircle.collectAsStateWithLifecycle()
    val audioFocus by PlayerPrefs.audioFocus.collectAsStateWithLifecycle()
    val pauseOnNoisy by PlayerPrefs.pauseOnNoisy.collectAsStateWithLifecycle()
    val playerFullscreen by PlayerPrefs.playerFullscreen.collectAsStateWithLifecycle()
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    val inPip by PipHelper.inPip.collectAsStateWithLifecycle()

    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    val clock = remember { TvClock() }
    val realtimeClient = remember { TvRealtimeClient(scope = scope, clock = clock) }
    val connectionState by realtimeClient.connectionState.collectAsStateWithLifecycle()
    val reactionState = rememberNobarReactionState()

    var tvState by remember { mutableStateOf<TvState?>(null) }
    var initialLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var viewerCount by remember { mutableIntStateOf(0) }

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTouchTick by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var lockIconVisible by remember { mutableStateOf(false) }
    var lockTapKey by remember { mutableIntStateOf(0) }
    var landscapeLocked by remember { mutableStateOf(true) }

    var commentsEnabled by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showEffectDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }

    var preferredQuality by remember { mutableIntStateOf(tvPrefs.getInt(PrefKeys.Tv.QUALITY_HEIGHT, 0)) }
    var resizeMode by remember {
        mutableIntStateOf(tvPrefs.getInt(PrefKeys.Tv.SCREEN_SCALE, AspectRatioFrameLayout.RESIZE_MODE_FIT))
    }

    var gestureHudKind by remember { mutableStateOf<GestureHudKind?>(null) }
    var gestureHudValue by remember { mutableFloatStateOf(0f) }
    var boostExtra by remember { mutableFloatStateOf(0f) }
    var loudness by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val effectApplier = remember { VideoEffectApplier() }

    var loadedSlotId by remember { mutableStateOf<String?>(null) }
    var loadedRevision by remember { mutableStateOf<String?>(null) }
    var loadedUrl by remember { mutableStateOf<String?>(null) }
    val failedUrls = remember { mutableStateListOf<String>() }
    var playbackRefreshAttempts by remember { mutableIntStateOf(0) }

    var liveElapsedMs by remember { mutableLongStateOf(0L) }
    var liveDurationMs by remember { mutableLongStateOf(0L) }
    var nextCountdownMs by remember { mutableLongStateOf(0L) }

    val comments = remember { mutableStateListOf<TvComment>() }
    val seenCommentIds = remember { LinkedHashSet<String>() }
    val commentState = rememberTextFieldState()
    var lastCommentSentAt by remember { mutableLongStateOf(0L) }
    var pendingCommentReqId by remember { mutableStateOf<String?>(null) }
    var pendingLoveCount by remember { mutableIntStateOf(0) }

    // Pause any active anime playback session so audio doesn't overlap
    DisposableEffect(Unit) {
        val _ = runCatching { PlaybackSessions.current?.player?.pause() }
        PipHelper.playerActive = true
        PipHelper.updateParams(activity)
        onDispose {
            PipHelper.playerActive = false
            PipHelper.isPlaying = false
            activity?.window?.let { w ->
                w.attributes =
                    w.attributes.apply {
                        screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
            }
        }
    }

    DisposableEffect(isPlaying) {
        DisplayRefreshRate.setVideoPlayerIsActive(
            portrait = false,
            fullscreen = isPlaying,
        )
        onDispose {
            DisplayRefreshRate.setVideoPlayerIsActive(portrait = false, fullscreen = false)
        }
    }

    DisposableEffect(tvState, isPlaying) {
        val current = tvState?.current
        val animeName =
            current?.movieTitle?.takeIf { it.isNotBlank() }
                ?: tvState?.channelTitle?.takeIf { it.isNotBlank() }
                ?: "Nobar"
        val epLabel = current?.episodeNumber?.takeIf { it.isNotBlank() }?.let { "Episode $it" }
        DiscordRpcManager.updateActivity(
            DiscordActivitySnapshot(
                animeTitle = animeName,
                episodeLabel = epLabel,
                posterUrl = current?.imagePoster?.takeIf { it.isNotBlank() },
                isPlaying = isPlaying,
                positionMs = liveElapsedMs.coerceAtLeast(0L),
                durationMs = liveDurationMs.coerceAtLeast(0L),
                isLive = true,
            ),
        )
        onDispose {
            DiscordRpcManager.clearActivity()
        }
    }

    // Orientation & immersive system bars
    DisposableEffect(activity, landscapeLocked, playerFullscreen) {
        val window = activity?.window
        if (activity != null && window != null) {
            activity.requestedOrientation =
                if (landscapeLocked) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (playerFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                activity.window?.let { w ->
                    WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    // Keep screen on while Nobar is open
    DisposableEffect(view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    BackHandler {
        when {
            showQualityDialog || showEffectDialog || showSleepDialog -> {
                showQualityDialog = false
                showEffectDialog = false
                showSleepDialog = false
            }
            locked -> {
                lockIconVisible = true
                lockTapKey++
            }
            else -> onBack()
        }
    }

    // Dedicated Media3 ExoPlayer for synchronized live playback
    val player =
        remember {
            val dataSource =
                OkHttpDataSource
                    .Factory(NetworkModule.streamClient)
                    .setUserAgent(BROWSER_UA)
            val defaultDs = DefaultDataSource.Factory(ctx, dataSource)
            val renderers = DefaultRenderersFactory(ctx).setEnableDecoderFallback(true)
            val loadControl =
                DefaultLoadControl
                    .Builder()
                    .setBufferDurationsMs(15_000, 45_000, 1_200, 2_500)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            ExoPlayer
                .Builder(ctx, renderers)
                .setMediaSourceFactory(DefaultMediaSourceFactory(ctx).setDataSourceFactory(defaultDs))
                .setLoadControl(loadControl)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
                .apply { playWhenReady = true }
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

    LaunchedEffect(player, pauseOnNoisy) {
        player.setHandleAudioBecomingNoisy(pauseOnNoisy)
    }

    LaunchedEffect(isPlaying) {
        PipHelper.isPlaying = isPlaying
    }

    fun applyBoost(extra: Float) {
        val clamped = extra.coerceIn(0f, 1f)
        boostExtra = clamped
        if (clamped > 0.01f) {
            val gain = (clamped * MAX_VOLUME_BOOST_MB).roundToInt()
            val existing = loudness
            if (existing != null) {
                val _ = runCatching { existing.setTargetGain(gain) }
            } else {
                val sessionId = player.audioSessionId
                if (sessionId != AudioManager.ERROR && sessionId != 0) {
                    val _ =
                        runCatching {
                            loudness =
                                LoudnessEnhancer(sessionId).apply {
                                    setTargetGain(gain)
                                    enabled = true
                                }
                        }
                }
            }
        } else {
            loudness?.release()
            loudness = null
        }
    }

    fun currentBrightness(): Float {
        val cur = activity?.window?.attributes?.screenBrightness ?: -1f
        if (cur in 0f..1f) return cur
        return runCatching {
            Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f).coerceIn(0.01f, 1f)
    }

    fun applyBrightness(value: Float) {
        val clamped = value.coerceIn(0.01f, 1f)
        activity?.window?.let { w ->
            w.attributes = w.attributes.apply { screenBrightness = clamped }
        }
        if (PlayerPrefs.rememberLevels.value) {
            PlayerPrefs.setBrightnessValue(clamped)
        }
    }

    fun applyVolume(value: Float) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val level = (value.coerceAtMost(1f) * maxVol).roundToInt().coerceIn(0, maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        applyBoost(if (volumeBoostEnabled) (value - 1f).coerceIn(0f, 1f) else 0f)
        if (PlayerPrefs.rememberLevels.value) {
            PlayerPrefs.setVolumeValue(level)
        }
    }

    // Restore remembered brightness / volume if enabled in PlayerPrefs
    LaunchedEffect(Unit) {
        if (PlayerPrefs.rememberLevels.value) {
            val savedB = PlayerPrefs.brightnessValue.value
            if (savedB >= 0f) applyBrightness(savedB)
            val savedV = PlayerPrefs.volumeValue.value
            if (savedV >= 0) {
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedV.coerceIn(0, maxVol), 0)
            }
        }
    }

    LaunchedEffect(volumeBoostEnabled) {
        if (!volumeBoostEnabled && boostExtra > 0f) {
            applyBoost(0f)
        }
    }

    DisposableEffect(player) {
        onDispose {
            loudness?.release()
            loudness = null
        }
    }

    // Apply VideoEffectPreset (static & animated shaders) to PlayerView
    LaunchedEffect(playerViewRef, videoEffect) {
        val target: View = playerViewRef ?: return@LaunchedEffect
        if (!VideoEffectsSupported || videoEffect == VideoEffectPreset.OFF) {
            effectApplier.apply(target, VideoEffectPreset.OFF, 0f)
            return@LaunchedEffect
        }
        if (videoEffect.animated) {
            val startNs = System.nanoTime()
            while (isActive) {
                withFrameNanos { now ->
                    val elapsedSec = (now - startNs) / 1_000_000_000f
                    effectApplier.apply(target, videoEffect, elapsedSec)
                }
            }
        } else {
            delay(60L)
            effectApplier.apply(target, videoEffect, 0f)
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec <= 0) return@LaunchedEffect
        delay(1_000L)
        val next = sleepRemainingSec - 1
        sleepRemainingSec = next
        if (next == 0) {
            player.pause()
            onBack()
        }
    }

    // Lock icon auto-hide
    LaunchedEffect(locked, lockTapKey) {
        if (!locked) {
            lockIconVisible = false
            return@LaunchedEffect
        }
        lockIconVisible = true
        delay(2_500L)
        lockIconVisible = false
    }

    fun applyState(newState: TvState) {
        if (newState.serverTimeMs > 0L) clock.seedFromServerTime(newState.serverTimeMs)
        val oldSlot = tvState?.slotId()
        if (oldSlot != null && oldSlot != newState.slotId()) {
            failedUrls.clear()
            playbackRefreshAttempts = 0
        }
        tvState = newState
        newState.viewerCount?.let { viewerCount = it.coerceAtLeast(0) }
        initialLoading = false
        loadError = null
    }

    fun fetchHttpState(silent: Boolean = false) {
        scope.launch {
            if (!silent) {
                initialLoading = tvState == null
                loadError = null
            }
            val res = runSuspendCatching { UserApi.tvState() }
            res
                .onSuccess { applyState(it) }
                .onFailure { err ->
                    initialLoading = false
                    if (tvState == null) {
                        loadError = err.message ?: AppStrings.get(R.string.nobar_load_failed)
                    }
                }
        }
    }

    fun tuneToSource(
        state: TvState,
        source: TvSource,
        forceReload: Boolean = false,
    ) {
        val url = source.url?.takeIf { TvState.isSafeHttpsUrl(it) } ?: return
        val slot = state.slotId()
        val rev = source.mediaRevision ?: state.mediaRevision()
        val targetPos = state.computePositionMs(clock.nowServerMs()).coerceAtLeast(0L)

        if (!forceReload && loadedUrl == url && loadedSlotId == slot && loadedRevision == rev) {
            if (abs(player.currentPosition - targetPos) > LIVE_DRIFT_TOLERANCE_MS) {
                player.seekTo(targetPos)
            }
            return
        }

        loadedUrl = url
        loadedSlotId = slot
        loadedRevision = rev
        isBuffering = true
        player.setMediaItem(MediaItem.fromUri(url), targetPos)
        player.prepare()
        player.playWhenReady = true
    }

    fun resyncLive(forceReload: Boolean = false) {
        val st = tvState ?: return
        val now = clock.nowServerMs()
        if (!st.isPlayable(now)) {
            fetchHttpState(silent = true)
            realtimeClient.requestState()
            return
        }
        val source = st.pickSource(preferredQuality, failedUrls.toSet()) ?: return
        tuneToSource(st, source, forceReload = forceReload)
    }

    // ExoPlayer listener + automatic quality fallback
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playbackRefreshAttempts = 0
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        fetchHttpState(silent = true)
                        realtimeClient.requestState()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val badUrl = loadedUrl
                    if (!badUrl.isNullOrBlank() && badUrl !in failedUrls) {
                        failedUrls.add(badUrl)
                    }
                    val st = tvState
                    val fallback = st?.pickSource(preferredQuality, failedUrls.toSet())
                    if (st != null && fallback != null && fallback.url != badUrl) {
                        tuneToSource(st, fallback, forceReload = true)
                    } else {
                        scope.launch {
                            val slot = st?.slotId()
                            if (!slot.isNullOrBlank() && playbackRefreshAttempts < 3) {
                                val attempt = ++playbackRefreshAttempts
                                delay(1_500L * attempt)
                                if (tvState?.slotId() != slot) return@launch
                                val refreshed = runSuspendCatching { UserApi.tvPlayback(slotId = slot) }.getOrNull()
                                if (refreshed != null) {
                                    failedUrls.clear()
                                    loadedUrl = null
                                    tvState = st.copy(playback = refreshed)
                                    return@launch
                                }
                            }
                            if (playbackRefreshAttempts >= 3) {
                                isBuffering = false
                                loadError = error.localizedMessage ?: AppStrings.get(R.string.nobar_load_failed)
                                return@launch
                            }
                            fetchHttpState(silent = true)
                        }
                    }
                }
            }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Lifecycle pause/resume handling (keep playing when in PiP!)
    DisposableEffect(lifecycleOwner, player) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        if (!PipHelper.inPip.value) player.playWhenReady = false
                    }
                    Lifecycle.Event.ON_START -> {
                        val st = tvState
                        if (st != null && st.isPlayable(clock.nowServerMs())) {
                            player.playWhenReady = true
                            resyncLive(forceReload = false)
                        }
                    }
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Initial HTTP load + WebSocket connect (data/tv/* requires authenticated session)
    LaunchedEffect(accountEnabled, loggedIn) {
        if (!accountEnabled) return@LaunchedEffect
        if (!loggedIn) {
            realtimeClient.disconnect()
            player.stop()
            loadedUrl = null
            loadedSlotId = null
            tvState = null
            loadError = null
            initialLoading = false
            return@LaunchedEffect
        }
        fetchHttpState(silent = false)
        realtimeClient.connect()
    }

    DisposableEffect(realtimeClient) {
        onDispose { realtimeClient.disconnect() }
    }

    // Timeout safety for pending comment ack
    LaunchedEffect(pendingCommentReqId) {
        val reqId = pendingCommentReqId ?: return@LaunchedEffect
        delay(COMMENT_ACK_TIMEOUT_MS)
        if (pendingCommentReqId == reqId) {
            pendingCommentReqId = null
        }
    }

    // Collect realtime WebSocket events
    LaunchedEffect(realtimeClient) {
        realtimeClient.events.collect { event ->
            when (event) {
                is TvRealtimeEvent.Snapshot -> applyState(event.state)

                is TvRealtimeEvent.Presence -> viewerCount = event.viewerCount

                is TvRealtimeEvent.CommentCreated -> {
                    if (event.comment.clientRequestId != null &&
                        event.comment.clientRequestId == pendingCommentReqId
                    ) {
                        pendingCommentReqId = null
                    }
                    if (seenCommentIds.add(event.comment.id)) {
                        comments.add(event.comment)
                        if (comments.size > MAX_FLOATING_COMMENTS) {
                            val removed = comments.removeAt(0)
                            seenCommentIds.remove(removed.id)
                        }
                    }
                }

                is TvRealtimeEvent.LoveBatch -> reactionState.burst(event.count)

                is TvRealtimeEvent.TimeSynced -> {
                    val st = tvState
                    if (st != null && st.isPlayable(event.serverNowMs) && isPlaying) {
                        val target = st.computePositionMs(event.serverNowMs)
                        if (target >= 0L && abs(player.currentPosition - target) > LIVE_DRIFT_TOLERANCE_MS) {
                            player.seekTo(target)
                        }
                    }
                }

                is TvRealtimeEvent.StateVersionChanged -> fetchHttpState(silent = true)

                is TvRealtimeEvent.Ack -> {
                    if (event.operation == "tv.comment.send" &&
                        (event.requestId == null || event.requestId == pendingCommentReqId)
                    ) {
                        pendingCommentReqId = null
                    }
                }

                is TvRealtimeEvent.Error -> {
                    pendingCommentReqId = null
                    if (event.message.isNotBlank()) {
                        snackbar.show(scope, event.message)
                    }
                }
            }
        }
    }

    // Tune player whenever tvState or preferredQuality updates
    LaunchedEffect(tvState, preferredQuality) {
        val st = tvState ?: return@LaunchedEffect
        val now = clock.nowServerMs()
        if (st.isPlayable(now)) {
            st.pickSource(preferredQuality, failedUrls.toSet())?.let { src ->
                tuneToSource(st, src, forceReload = false)
            }
        } else if (loadedUrl != null) {
            player.stop()
            loadedUrl = null
            loadedSlotId = null
        }
    }

    // 1-second live sync ticker
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1_000L)
            val st = tvState ?: continue
            val now = clock.nowServerMs()
            if (st.isPlayable(now)) {
                val targetPos = st.computePositionMs(now)
                val dur =
                    st.current?.durationMs()?.takeIf { it > 0L }
                        ?: st.playback?.durationMs?.takeIf { it > 0L }
                        ?: player.duration.takeIf { it > 0L }
                        ?: 0L
                val startOffset = st.current?.sourceStartMs ?: 0L
                liveElapsedMs = (targetPos - startOffset).coerceAtLeast(0L)
                liveDurationMs = dur
                nextCountdownMs = 0L

                if (isPlaying && targetPos >= 0L && abs(player.currentPosition - targetPos) > LIVE_DRIFT_TOLERANCE_MS) {
                    player.seekTo(targetPos)
                }
            } else {
                liveElapsedMs = 0L
                liveDurationMs = 0L
                val nextStart = st.next?.startsAtMs
                nextCountdownMs = if (nextStart != null && nextStart > now) nextStart - now else 0L
                if (st.isOnAir) {
                    fetchHttpState(silent = true)
                    realtimeClient.requestState()
                }
            }
        }
    }

    // Batch rapid love taps respecting server limits
    LaunchedEffect(pendingLoveCount) {
        if (pendingLoveCount <= 0) return@LaunchedEffect
        delay(350L)
        val slot = tvState?.slotId()
        val maxBatch = tvState?.limits?.loveBatchMax ?: 20
        val toSend = pendingLoveCount.coerceAtMost(maxBatch)
        pendingLoveCount = (pendingLoveCount - toSend).coerceAtLeast(0)
        if (!slot.isNullOrBlank() && toSend > 0) {
            realtimeClient.sendLove(slotId = slot, count = toSend)
        }
    }

    // Auto-hide controls following PlayerPrefs.controlsTimeoutMs
    LaunchedEffect(controlsVisible, controlsTouchTick, isPlaying, imeVisible, locked, controlsTimeoutMs) {
        if (controlsVisible && isPlaying && !imeVisible && !locked) {
            delay(controlsTimeoutMs.coerceAtLeast(1_500).toLong())
            controlsVisible = false
        }
    }

    fun handleSendComment() {
        controlsTouchTick++
        val st = tvState
        val slot = st?.slotId()
        val text = commentState.text.toString().trim()
        if (text.isEmpty()) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        if (pendingCommentReqId != null) {
            snackbar.show(scope, AppStrings.get(R.string.nobar_comment_pending))
            return
        }
        if (slot.isNullOrBlank() || connectionState != TvConnectionState.CONNECTED) {
            snackbar.show(scope, AppStrings.get(R.string.nobar_comment_not_ready))
            return
        }
        val maxLen = st.limits?.commentMaxUtf16Units ?: 200
        if (text.length > maxLen) {
            snackbar.show(scope, AppStrings.get(R.string.nobar_comment_too_long, maxLen))
            return
        }
        val intervalMs = st.limits?.commentIntervalMs ?: 3_000L
        val now = System.currentTimeMillis()
        if (now - lastCommentSentAt < intervalMs) {
            snackbar.show(scope, AppStrings.get(R.string.nobar_comment_cooldown))
            return
        }
        val sentId = realtimeClient.sendComment(slotId = slot, text = text)
        if (sentId != null) {
            pendingCommentReqId = sentId
            lastCommentSentAt = now
            commentState.clearText()
        } else {
            snackbar.show(scope, AppStrings.get(R.string.nobar_comment_not_ready))
        }
    }

    fun handleTapLove() {
        controlsTouchTick++
        reactionState.burst(1)
        if (!loggedIn) return
        if (tvState?.permissions?.canLove == false) return
        pendingLoveCount = (pendingLoveCount + 1).coerceAtMost(50)
    }

    fun cycleResizeMode() {
        val next =
            when (resizeMode) {
                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        resizeMode = next
        tvPrefs.edit().putInt(PrefKeys.Tv.SCREEN_SCALE, next).apply()
        controlsTouchTick++
    }

    val currentSources = remember(tvState) { tvState?.availableSources().orEmpty() }
    val activeSource =
        remember(tvState, preferredQuality, loadedUrl) {
            currentSources.firstOrNull { it.url == loadedUrl } ?: tvState?.pickSource(preferredQuality)
        }

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { FloatingBulletinHost(snackbar) },
    ) { _ ->
        if (!accountEnabled) {
            NobarDisabledView(onBack = onBack)
            return@Scaffold
        }

        val st = tvState
        val onAir = st != null && st.isPlayable(clock.nowServerMs())
        val isMaintenance = st?.status.equals("maintenance", ignoreCase = true)
        val anyPanelOpen =
            (showQualityDialog && currentSources.isNotEmpty()) ||
                (showEffectDialog && VideoEffectsSupported) ||
                showSleepDialog
        val showControls = !inPip && !locked && !anyPanelOpen && (controlsVisible || !onAir || imeVisible)
        val chatBottomInset by animateDpAsState(
            targetValue =
                when {
                    showControls && onAir && !imeVisible -> 182.dp
                    showControls -> 72.dp
                    else -> 18.dp
                },
            animationSpec = tween(durationMillis = 220),
            label = "nobarChatBottomInset",
        )

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .imePadding()
                    .pointerInput(locked) {
                        detectTapGestures(
                            onTap = {
                                if (locked) {
                                    lockIconVisible = !lockIconVisible
                                    lockTapKey++
                                } else {
                                    controlsVisible = !controlsVisible
                                    controlsTouchTick++
                                }
                            },
                        )
                    }.pointerInput(
                        activity,
                        audioManager,
                        locked,
                        gesturesEnabled,
                        swapVolumeBrightness,
                        volumeBoostEnabled,
                    ) {
                        var activeKind: GestureHudKind? = null
                        var startValue = 0f
                        var dragAccumPx = 0f
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                if (locked || !gesturesEnabled) return@detectVerticalDragGestures
                                dragAccumPx = 0f
                                val leftSide = offset.x < size.width / 2f
                                val isBrightness = if (swapVolumeBrightness) !leftSide else leftSide
                                if (isBrightness) {
                                    activeKind = GestureHudKind.BRIGHTNESS
                                    startValue = currentBrightness()
                                } else {
                                    activeKind = GestureHudKind.VOLUME
                                    val maxVol =
                                        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val base =
                                        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                                    startValue = base + (if (volumeBoostEnabled) boostExtra else 0f)
                                }
                                gestureHudKind = activeKind
                                gestureHudValue = startValue
                            },
                            onVerticalDrag = { change, dragAmount ->
                                val kind = activeKind ?: return@detectVerticalDragGestures
                                change.consume()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                dragAccumPx -= dragAmount
                                when (kind) {
                                    GestureHudKind.BRIGHTNESS -> {
                                        val updated = (startValue + dragAccumPx / (h * 0.65f)).coerceIn(0.01f, 1f)
                                        gestureHudValue = updated
                                        applyBrightness(updated)
                                    }
                                    GestureHudKind.VOLUME -> {
                                        val cap = if (volumeBoostEnabled) 2f else 1f
                                        val updated = (startValue + dragAccumPx / (h * 0.65f) * cap).coerceIn(0f, cap)
                                        gestureHudValue = updated
                                        applyVolume(updated)
                                    }
                                }
                            },
                            onDragEnd = {
                                activeKind = null
                                gestureHudKind = null
                            },
                            onDragCancel = {
                                activeKind = null
                                gestureHudKind = null
                            },
                        )
                    },
        ) {
            // Video Surface or Off-Air / Maintenance backdrop
            if (onAir) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        (
                            LayoutInflater
                                .from(
                                    context,
                                ).inflate(R.layout.player_texture_view, null, false) as PlayerView
                        ).apply {
                            layoutParams =
                                ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            useController = false
                            this.player = player
                            this.resizeMode = resizeMode
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            playerViewRef = this
                        }
                    },
                    update = { pv ->
                        if (playerViewRef !== pv) playerViewRef = pv
                        if (pv.player !== player) pv.player = player
                        if (pv.resizeMode != resizeMode) pv.resizeMode = resizeMode
                        pv.keepScreenOn = isPlaying || isBuffering
                        if (!videoEffect.animated) {
                            effectApplier.apply(pv.videoSurfaceView ?: pv, videoEffect, 0f)
                        }
                    },
                )
            } else {
                NobarOffAirBackdrop(
                    state = st,
                    loggedIn = loggedIn,
                    loading = initialLoading,
                    error = loadError,
                    isMaintenance = isMaintenance,
                    countdownMs = nextCountdownMs,
                    onNeedLogin = onNeedLogin,
                    onRetry = {
                        fetchHttpState(silent = false)
                        if (loggedIn) realtimeClient.requestState()
                    },
                )
            }

            // Floating Love Reactions directly over video (hidden in PiP)
            if (!inPip) {
                NobarReactionOverlay(
                    state = reactionState,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Floating Live Comments over bottom-left of video (hidden in PiP)
            val commentsListState = rememberLazyListState()
            val commentsScrollable by remember {
                derivedStateOf {
                    commentsListState.canScrollForward || commentsListState.canScrollBackward
                }
            }
            AnimatedVisibility(
                visible = !inPip && commentsEnabled && comments.isNotEmpty(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .displayCutoutPadding()
                        .padding(start = 16.dp, bottom = chatBottomInset)
                        .widthIn(max = 300.dp)
                        .heightIn(max = 176.dp),
            ) {
                LazyColumn(
                    state = commentsListState,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                    reverseLayout = true,
                    userScrollEnabled = commentsScrollable,
                ) {
                    items(comments.takeLast(14).reversed(), key = { it.id }) { msg ->
                        NobarFloatingCommentPill(
                            comment = msg,
                            onOpenProfile = onOpenProfile,
                        )
                    }
                }
            }

            // Buffering indicator (respects PlayerPrefs.showLoadingCircle)
            if (onAir && isBuffering && showLoadingCircle) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AppLoadingIndicator(modifier = Modifier.size(44.dp))
                }
            }

            // Unlock Screen floating pill when locked
            AnimatedVisibility(
                visible = !inPip && locked && lockIconVisible,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(160)),
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .displayCutoutPadding()
                        .padding(start = 20.dp),
            ) {
                Surface(
                    onClick =
                        hapticClick {
                            locked = false
                            controlsVisible = true
                            controlsTouchTick++
                        },
                    shape = CircleShape,
                    color = Color(0xB3000000),
                    border = GlassBorder,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = stringResource(R.string.str_unlock),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Gesture HUD (Brightness / Volume with Boost support)
            AnimatedVisibility(
                visible = !inPip && gestureHudKind != null,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                val kind = gestureHudKind ?: GestureHudKind.VOLUME
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val hudText =
                    when {
                        kind == GestureHudKind.BRIGHTNESS -> "${(gestureHudValue * 100f).roundToInt()}%"
                        displayVolPer -> "${(gestureHudValue * 100f).roundToInt()}%"
                        else -> "${(gestureHudValue * maxVol).roundToInt()}"
                    }
                val barFraction =
                    if (kind == GestureHudKind.VOLUME && volumeBoostEnabled) {
                        (gestureHudValue / 2f).coerceIn(0f, 1f)
                    } else {
                        gestureHudValue.coerceIn(0f, 1f)
                    }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xB8000000),
                    border = GlassBorder,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector =
                                if (kind == GestureHudKind.BRIGHTNESS) {
                                    Icons.Outlined.Brightness6
                                } else if (gestureHudValue <= 0.01f) {
                                    Icons.AutoMirrored.Outlined.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Outlined.VolumeUp
                                },
                            contentDescription = null,
                            tint = if (kind == GestureHudKind.VOLUME &&
                                gestureHudValue > 1f
                            ) {
                                Color(0xFFFFB74D)
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        LinearProgressIndicator(
                            progress = { barFraction },
                            modifier =
                                Modifier
                                    .width(108.dp)
                                    .height(5.dp)
                                    .clip(CircleShape),
                            color =
                                if (kind == GestureHudKind.VOLUME && gestureHudValue > 1f) {
                                    Color(0xFFFFB74D)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            trackColor = Color.White.copy(alpha = 0.24f),
                        )
                        Text(
                            text = hudText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Top & Bottom AnimeX Glass Player Controls
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Bar (hidden while IME keyboard is open to avoid overlapping in landscape)
                    if (!imeVisible) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                        ),
                                    ).displayCutoutPadding()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NobarGlassCircleButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.str_back),
                                onClick = onBack,
                            )

                            // LIVE / OFF AIR pill (tap to resync live)
                            Surface(
                                onClick =
                                    hapticClick {
                                        controlsTouchTick++
                                        resyncLive(forceReload = false)
                                    },
                                shape = CircleShape,
                                color = if (onAir) Color(0xFFE53935) else GlassFill,
                                border = if (onAir) null else GlassBorder,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                    )
                                    Text(
                                        text =
                                            if (onAir) {
                                                stringResource(R.string.nobar_live_badge)
                                            } else {
                                                stringResource(R.string.nobar_off_air_badge)
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }

                            // Viewer count glass pill
                            Surface(
                                shape = CircleShape,
                                color = GlassFill,
                                border = GlassBorder,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.RemoveRedEye,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = formatViewerCount(viewerCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            // Channel label in Top Bar (current anime info lives above bottom bar)
                            Text(
                                text =
                                    st?.channelTitle?.takeIf { it.isNotBlank() } ?: stringResource(
                                        R.string.nobar_title,
                                    ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )

                            // Open anime detail pill
                            val movieId = st?.current?.movieId?.takeIf { it.isNotBlank() }
                            if (movieId != null) {
                                NobarGlassCircleButton(
                                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = stringResource(R.string.nobar_open_anime),
                                    onClick = { onOpenDetail(movieId) },
                                )
                            }

                            // Toggle floating comments
                            NobarGlassCircleButton(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(R.string.nobar_comments_toggle),
                                tint = if (commentsEnabled) Color.White else Color.White.copy(alpha = 0.42f),
                                onClick = {
                                    commentsEnabled = !commentsEnabled
                                    controlsTouchTick++
                                },
                            )

                            // Lock screen button (respects PlayerPrefs.hiddenButtons)
                            if (PlayerButton.LOCK !in hiddenButtons) {
                                NobarGlassCircleButton(
                                    icon = Icons.Outlined.Lock,
                                    contentDescription = stringResource(R.string.str_lock),
                                    onClick = {
                                        locked = true
                                        controlsVisible = false
                                        lockTapKey++
                                    },
                                )
                            }

                            // Rotate button (respects PlayerPrefs.hiddenButtons)
                            if (PlayerButton.ROTATE !in hiddenButtons) {
                                NobarGlassCircleButton(
                                    icon = Icons.Outlined.ScreenRotation,
                                    contentDescription = null,
                                    onClick = {
                                        landscapeLocked = !landscapeLocked
                                        controlsTouchTick++
                                    },
                                )
                            }

                            // Sleep timer button (respects PlayerPrefs.hiddenButtons)
                            if (PlayerButton.SLEEP !in hiddenButtons) {
                                NobarGlassPillButton(
                                    icon = Icons.Outlined.Bedtime,
                                    label =
                                        if (sleepRemainingSec > 0) {
                                            "${(sleepRemainingSec + 59) / 60}m"
                                        } else {
                                            stringResource(R.string.str_sleep_timer)
                                        },
                                    active = sleepRemainingSec > 0,
                                    onClick = {
                                        controlsTouchTick++
                                        showQualityDialog = false
                                        showEffectDialog = false
                                        showSleepDialog = true
                                    },
                                )
                            }

                            // Video Effect button (respects PlayerPrefs.hiddenButtons)
                            if (VideoEffectsSupported && PlayerButton.VIDEO_EFFECT !in hiddenButtons) {
                                NobarGlassCircleButton(
                                    icon = Icons.Outlined.AutoAwesome,
                                    contentDescription = stringResource(R.string.str_video_effects),
                                    tint =
                                        if (videoEffect != VideoEffectPreset.OFF) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.White
                                        },
                                    onClick = {
                                        controlsTouchTick++
                                        showQualityDialog = false
                                        showSleepDialog = false
                                        showEffectDialog = true
                                    },
                                )
                            }

                            // PiP button (respects PlayerPrefs.enablePip)
                            if (PipHelper.isSupported(activity)) {
                                NobarGlassCircleButton(
                                    icon = Icons.Outlined.PictureInPictureAlt,
                                    contentDescription = null,
                                    onClick = {
                                        controlsVisible = false
                                        PipHelper.enter(activity)
                                    },
                                )
                            }

                            // Quality selector glass pill (respects PlayerPrefs.hiddenButtons)
                            if (PlayerButton.QUALITY !in hiddenButtons && currentSources.size > 1) {
                                NobarGlassPillButton(
                                    icon = Icons.Outlined.HighQuality,
                                    label = activeSource?.label() ?: "Auto",
                                    onClick = {
                                        controlsTouchTick++
                                        showEffectDialog = false
                                        showSleepDialog = false
                                        showQualityDialog = true
                                    },
                                )
                            }

                            // Screen scale glass pill (respects PlayerPrefs.hiddenButtons)
                            if (PlayerButton.RESIZE !in hiddenButtons) {
                                NobarGlassPillButton(
                                    icon = Icons.Outlined.AspectRatio,
                                    label = resizeModeLabel(resizeMode),
                                    onClick = ::cycleResizeMode,
                                )
                            }

                            // Refresh
                            NobarGlassCircleButton(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.nobar_refresh),
                                onClick = {
                                    controlsTouchTick++
                                    fetchHttpState(silent = true)
                                    realtimeClient.requestState()
                                },
                            )
                        }
                    }

                    // Bottom Glass Bar: live timeline + inline comment composer + love button
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f)),
                                    ),
                                ).displayCutoutPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (onAir && !imeVisible) {
                            val currentProg = st.current
                            val currentMovieId = currentProg?.movieId?.takeIf { it.isNotBlank() }
                            val currentEp = currentProg?.episodeNumber?.takeIf { it.isNotBlank() }
                            val currentTitle =
                                currentProg?.movieTitle?.takeIf { it.isNotBlank() }
                                    ?: st.channelTitle?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.nobar_title)
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (currentMovieId != null) {
                                                Modifier.clickable { onOpenDetail(currentMovieId) }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val posterUrl = currentProg?.imagePoster?.takeIf { it.isNotBlank() }
                                if (posterUrl != null) {
                                    AsyncImage(
                                        model = posterUrl,
                                        contentDescription = currentTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier =
                                            Modifier
                                                .size(width = 44.dp, height = 60.dp)
                                                .squircleClip(10.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.nobar_now_playing),
                                        style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                    if (currentEp != null) {
                                        Text(
                                            text = stringResource(R.string.nobar_episode_label, currentEp),
                                            style = MaterialTheme.typography.titleLarge.copy(shadow = NobarTextShadow),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = currentTitle,
                                            style = MaterialTheme.typography.bodyMedium.copy(shadow = NobarTextShadow),
                                            color = Color.White.copy(alpha = 0.9f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else {
                                        Text(
                                            text = currentTitle,
                                            style = MaterialTheme.typography.titleLarge.copy(shadow = NobarTextShadow),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            val nextProg = st.next
                            val remainingMs =
                                if (liveDurationMs > 0L) (liveDurationMs - liveElapsedMs).coerceAtLeast(0L) else 0L
                            if ((nextProg != null && !nextProg.movieTitle.isNullOrBlank()) || remainingMs > 0L) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (nextProg != null && !nextProg.movieTitle.isNullOrBlank()) {
                                        val nextLine =
                                            buildString {
                                                append(stringResource(R.string.nobar_next_up))
                                                nextProg.episodeNumber?.takeIf { it.isNotBlank() }?.let {
                                                    append(" · ")
                                                    append(stringResource(R.string.nobar_episode_label, it))
                                                }
                                                append(" · ")
                                                append(nextProg.movieTitle)
                                            }
                                        Text(
                                            text = nextLine,
                                            style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    if (remainingMs > 0L) {
                                        Text(
                                            text = stringResource(R.string.nobar_changes_in, formatTimeMs(remainingMs)),
                                            style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                            color = Color.White.copy(alpha = 0.82f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            if (liveDurationMs > 0L) {
                                val progress =
                                    (liveElapsedMs.toFloat() / liveDurationMs.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(CircleShape),
                                    color = Color(0xFFE53935),
                                    trackColor = Color.White.copy(alpha = 0.24f),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (onAir && !imeVisible) {
                                NobarGlassCircleButton(
                                    icon = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    onClick = {
                                        controlsTouchTick++
                                        if (player.isPlaying) {
                                            player.pause()
                                        } else {
                                            resyncLive(forceReload = false)
                                            player.play()
                                        }
                                    },
                                )
                                NobarGlassCircleButton(
                                    icon =
                                        if (muted) {
                                            Icons.AutoMirrored.Outlined.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Outlined.VolumeUp
                                        },
                                    contentDescription = null,
                                    onClick = {
                                        controlsTouchTick++
                                        muted = !muted
                                        player.volume = if (muted) 0f else 1f
                                    },
                                )
                            }

                            // Inline Glass Comment Input Pill
                            NobarOverlayInputBar(
                                loggedIn = loggedIn,
                                canComment = st?.permissions?.canComment != false,
                                textState = commentState,
                                onSend = ::handleSendComment,
                                onNeedLogin = onNeedLogin,
                                modifier = Modifier.weight(1f),
                            )

                            // Love reaction glass circle button
                            Surface(
                                onClick = hapticClick(block = ::handleTapLove),
                                enabled = st?.permissions?.canLove != false,
                                shape = CircleShape,
                                color = Color(0xFFFF4D6D).copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, Color(0xFFFF4D6D).copy(alpha = 0.55f)),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector =
                                            if (loggedIn) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = stringResource(R.string.nobar_love),
                                        tint = Color(0xFFFF4D6D),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quality Side Panel (matches main player)
            AnimatedVisibility(
                visible = showQualityDialog && currentSources.isNotEmpty(),
                enter = AppMotion.slideInEnd(),
                exit = AppMotion.slideOutEnd(),
            ) {
                val selectedIdx =
                    currentSources.indexOfFirst { src ->
                        val qNum = src.qualityNumber()
                        (preferredQuality > 0 && qNum == preferredQuality) ||
                            (preferredQuality == 0 && src.url == activeSource?.url)
                    }
                PlayerOptionPanel(
                    title = stringResource(R.string.nobar_quality_title),
                    options = currentSources.map { it.label() },
                    selected = selectedIdx,
                    onDismiss = { showQualityDialog = false },
                ) { index ->
                    val src = currentSources.getOrNull(index) ?: return@PlayerOptionPanel
                    val qNum = src.qualityNumber()
                    preferredQuality = qNum
                    tvPrefs.edit().putInt(PrefKeys.Tv.QUALITY_HEIGHT, qNum).apply()
                    showQualityDialog = false
                    controlsTouchTick++
                }
            }

            // Video Effect Side Panel (matches main player)
            if (VideoEffectsSupported) {
                VideoEffectPanel(
                    visible = showEffectDialog,
                    selected = videoEffect,
                    onDismiss = { showEffectDialog = false },
                    onSelect = { preset ->
                        PlayerPrefs.setVideoEffect(preset.id)
                        showEffectDialog = false
                        controlsTouchTick++
                    },
                )
            }

            // Sleep Timer Side Panel (matches main player)
            AnimatedVisibility(
                visible = showSleepDialog,
                enter = AppMotion.slideInEnd(),
                exit = AppMotion.slideOutEnd(),
            ) {
                val offLabel = stringResource(R.string.str_video_effect_off)
                val sleepLabels = SleepTimerOptionsMin.map { mins -> if (mins == 0) offLabel else "${mins}m" }
                val selectedIdx =
                    SleepTimerOptionsMin.indexOfFirst { mins ->
                        (mins == 0 && sleepRemainingSec <= 0) ||
                            (mins > 0 && sleepRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60))
                    }
                PlayerOptionPanel(
                    title = stringResource(R.string.str_sleep_timer),
                    options = sleepLabels,
                    selected = selectedIdx,
                    onDismiss = { showSleepDialog = false },
                ) { index ->
                    val mins = SleepTimerOptionsMin.getOrNull(index) ?: return@PlayerOptionPanel
                    sleepRemainingSec = mins * 60
                    showSleepDialog = false
                    controlsTouchTick++
                }
            }
        }
    }
}

@Composable
private fun NobarGlassCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        shape = CircleShape,
        color = GlassFill,
        border = GlassBorder,
        interactionSource = interactionSource,
        modifier = Modifier.size(38.dp).glassPress(interactionSource = interactionSource),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun NobarGlassPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f) else GlassFill,
        border = GlassBorder,
        interactionSource = interactionSource,
        modifier = Modifier.glassPress(interactionSource = interactionSource),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NobarFloatingCommentPill(
    comment: TvComment,
    onOpenProfile: (userId: String, username: String, avatar: String) -> Unit,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 },
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color =
                if (comment.isMine) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    Color(0x8A000000)
                },
            border = GlassBorder,
            modifier =
                if (!comment.userId.isNullOrBlank()) {
                    Modifier.clickable {
                        onOpenProfile(comment.userId, comment.userName, comment.userPokemon.orEmpty())
                    }
                } else {
                    Modifier
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                UserAvatar(
                    username = comment.userName,
                    size = 22.dp,
                    pokemon = comment.userPokemon,
                )
                Text(
                    text = "${comment.userName}: ${comment.text}",
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (comment.isMine) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            Color.White
                        },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NobarOverlayInputBar(
    loggedIn: Boolean,
    canComment: Boolean,
    textState: TextFieldState,
    onSend: () -> Unit,
    onNeedLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!loggedIn) {
        Surface(
            onClick = hapticClick(block = onNeedLogin),
            shape = RoundedCornerShape(50),
            color = GlassFill,
            border = GlassBorder,
            modifier = modifier.height(40.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Login,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.nobar_login_to_chat),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = GlassFill,
            border = GlassBorder,
            modifier = Modifier.weight(1f).height(40.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (textState.text.isEmpty()) {
                    Text(
                        text =
                            if (canComment) {
                                stringResource(R.string.nobar_comment_placeholder)
                            } else {
                                stringResource(R.string.nobar_comment_disabled)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textState,
                    enabled = canComment,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    onKeyboardAction = { onSend() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val canSubmit = canComment && textState.text.isNotBlank()
        Surface(
            onClick = hapticClick(block = onSend),
            enabled = canSubmit,
            shape = CircleShape,
            color =
                if (canSubmit) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                } else {
                    GlassFill
                },
            border = GlassBorder,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.AutoMirrored.Outlined.Send,
                    contentDescription = stringResource(R.string.str_send),
                    tint =
                        if (canSubmit) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            Color.White.copy(alpha = 0.45f)
                        },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NobarOffAirBackdrop(
    state: TvState?,
    loggedIn: Boolean,
    loading: Boolean,
    error: String?,
    isMaintenance: Boolean,
    countdownMs: Long,
    onNeedLogin: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1115)),
        contentAlignment = Alignment.Center,
    ) {
        val poster = state?.next?.imagePoster ?: state?.current?.imagePoster
        if (!poster.isNullOrBlank()) {
            AsyncImage(
                model = poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                !loggedIn -> {
                    Icon(
                        Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_login_required_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.nobar_login_required_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Button(
                        onClick = hapticClick(block = onNeedLogin),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.nobar_login_action))
                    }
                }

                loading -> {
                    AppLoadingIndicator(modifier = Modifier.size(42.dp))
                    Text(
                        text = stringResource(R.string.nobar_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Button(
                        onClick = hapticClick(block = onRetry),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.str_retry))
                    }
                }

                isMaintenance -> {
                    Icon(
                        Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_maintenance_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.nobar_maintenance_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }

                else -> {
                    Icon(
                        Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.nobar_off_air_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    val subtitle =
                        if (countdownMs > 0L && !state?.next?.movieTitle.isNullOrBlank()) {
                            stringResource(
                                R.string.nobar_starts_in,
                                state.next.movieTitle.orEmpty(),
                                formatTimeMs(countdownMs),
                            )
                        } else {
                            stringResource(R.string.nobar_off_air_desc)
                        }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NobarDisabledView(onBack: () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.LiveTv,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.global_chat_disabled),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
        )
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(
            onClick = hapticClick(block = onBack),
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(stringResource(R.string.str_back))
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun resizeModeLabel(mode: Int): String =
    when (mode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> stringResource(R.string.nobar_scale_zoom)
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> stringResource(R.string.nobar_scale_fill)
        else -> stringResource(R.string.nobar_scale_fit)
    }

private fun formatViewerCount(count: Int): String =
    when {
        count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format("%.1fK", count / 1_000f)
        else -> count.toString()
    }

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val h = totalSec / 3_600L
    val m = (totalSec % 3_600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%02d:%02d", m, s)
    }
}

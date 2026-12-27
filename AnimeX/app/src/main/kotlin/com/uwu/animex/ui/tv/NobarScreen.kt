@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.tv

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.discord.DiscordActivitySnapshot
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.tv.TvConnectionState
import com.uwu.animex.data.tv.TvSource
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.player.DockedMiniVideoHeight
import com.uwu.animex.ui.player.DockedMiniVideoWidth
import com.uwu.animex.ui.player.FloatingMiniTotalHeight
import com.uwu.animex.ui.player.FloatingMiniVideoHeight
import com.uwu.animex.ui.player.FloatingMiniVideoWidth
import com.uwu.animex.ui.player.FloatingMiniWidth
import com.uwu.animex.ui.player.MiniPlayerBarHeight
import com.uwu.animex.ui.player.MiniPlayerCardCorner
import com.uwu.animex.ui.player.MiniPlayerOverlay
import com.uwu.animex.ui.player.MiniPlayerVideoCorner
import com.uwu.animex.ui.player.MiniPlayerVideoInset
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.player.VideoEffectApplier
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.util.DisplayRefreshRate
import com.uwu.animex.ui.viewmodel.NobarUiEvent
import com.uwu.animex.ui.viewmodel.NobarViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Contrast
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.VolumeCross
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor

private const val LIVE_DRIFT_TOLERANCE_MS = 3_000L
private const val MAX_VOLUME_BOOST_MB = 1_200
private const val BROWSER_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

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
    expanded: Boolean = true,
    hidden: Boolean = false,
    miniBottomClearance: Dp = 0.dp,
    miniBackdrop: LayerBackdrop? = null,
    onMinimize: () -> Unit = onBack,
    onExpand: () -> Unit = {},
    viewModel: NobarViewModel = viewModel(),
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
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val miniFloating by PlayerPrefs.miniPlayerFloating.collectAsStateWithLifecycle()
    val playerFullscreen by PlayerPrefs.playerFullscreen.collectAsStateWithLifecycle()
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    val inPip by PipHelper.inPip.collectAsStateWithLifecycle()

    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    val clock = viewModel.clock
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voteState by viewModel.voteState.collectAsStateWithLifecycle()
    val reactionState = rememberNobarReactionState()

    val tvState = uiState.tvState
    val initialLoading = uiState.initialLoading
    val loadError = uiState.loadError
    val viewerCount = uiState.viewerCount
    val comments = uiState.comments
    val failedUrls = uiState.failedUrls

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTouchTick by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var lockIconVisible by remember { mutableStateOf(false) }
    var lockTapKey by remember { mutableIntStateOf(0) }
    var landscapeLocked by remember { mutableStateOf(true) }

    var commentsEnabled by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playWhenReady by remember { mutableStateOf(true) }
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

    var liveElapsedMs by remember { mutableLongStateOf(0L) }
    var liveDurationMs by remember { mutableLongStateOf(0L) }
    var nextCountdownMs by remember { mutableLongStateOf(0L) }

    val commentState = rememberTextFieldState()

    // Pause any active anime playback session so audio doesn't overlap; disconnect realtime on unmount
    DisposableEffect(Unit) {
        val _ = runCatching { PlaybackSessions.current?.player?.pause() }
        onDispose {
            viewModel.disconnectSession()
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

    LaunchedEffect(expanded) {
        PipHelper.playerActive = expanded
        PipHelper.updateParams(activity)
        if (!expanded) {
            showQualityDialog = false
            showEffectDialog = false
            showSleepDialog = false
            gestureHudKind = null
            viewModel.closeVotePanel()
            activity?.window?.let { w ->
                w.attributes =
                    w.attributes.apply {
                        screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
            }
        }
    }

    DisposableEffect(isPlaying, expanded) {
        DisplayRefreshRate.setVideoPlayerIsActive(
            portrait = false,
            fullscreen = isPlaying && expanded,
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

    // Orientation & immersive system bars (only while expanded & not in PiP)
    DisposableEffect(activity, landscapeLocked, playerFullscreen, expanded, inPip) {
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (expanded && !inPip) {
                activity.requestedOrientation =
                    if (landscapeLocked) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (playerFullscreen) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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

    // Keep screen on while Nobar is expanded or actively playing
    DisposableEffect(view, expanded, isPlaying) {
        val prev = view.keepScreenOn
        view.keepScreenOn = expanded || isPlaying
        onDispose { view.keepScreenOn = prev }
    }

    BackHandler(enabled = expanded) {
        when {
            voteState.panelOpen -> viewModel.navigateVoteBack()
            showQualityDialog || showEffectDialog || showSleepDialog -> {
                showQualityDialog = false
                showEffectDialog = false
                showSleepDialog = false
            }
            locked -> {
                lockIconVisible = true
                lockTapKey++
            }
            else -> onMinimize()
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
        val st = viewModel.uiState.value.tvState ?: return
        val now = clock.nowServerMs()
        if (!st.isPlayable(now)) {
            viewModel.fetchHttpState(silent = true)
            viewModel.requestRealtimeState()
            return
        }
        val source = st.pickSource(preferredQuality, viewModel.uiState.value.failedUrls) ?: return
        tuneToSource(st, source, forceReload = forceReload)
    }

    // ExoPlayer listener + automatic quality fallback
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayWhenReadyChanged(
                    pwr: Boolean,
                    reason: Int,
                ) {
                    playWhenReady = pwr
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        viewModel.onPlaybackReady()
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        viewModel.onPlaybackEnded()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val fallback =
                        viewModel.onPlayerError(
                            badUrl = loadedUrl,
                            preferredQuality = preferredQuality,
                            errorMessage = error.localizedMessage,
                        )
                    val st = viewModel.uiState.value.tvState
                    if (st != null && fallback != null) {
                        tuneToSource(st, fallback, forceReload = true)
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
                        val st = viewModel.uiState.value.tvState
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
        viewModel.onSessionChanged(accountEnabled = accountEnabled, loggedIn = loggedIn)
    }

    // Collect ViewModel one-shot UI events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NobarUiEvent.LoveBurst -> reactionState.burst(event.count)

                is NobarUiEvent.TimeSynced -> {
                    val st = viewModel.uiState.value.tvState
                    if (st != null && st.isPlayable(event.serverNowMs) && isPlaying) {
                        val target = st.computePositionMs(event.serverNowMs)
                        if (target >= 0L && abs(player.currentPosition - target) > LIVE_DRIFT_TOLERANCE_MS) {
                            player.seekTo(target)
                        }
                    }
                }

                is NobarUiEvent.ShowSnackbar -> snackbar.show(scope, event.message)

                NobarUiEvent.ClearCommentInput -> commentState.clearText()

                NobarUiEvent.ResetLoadedUrl -> loadedUrl = null

                NobarUiEvent.StopPlayback -> {
                    player.stop()
                    loadedUrl = null
                    loadedSlotId = null
                }

                NobarUiEvent.PlaybackRefreshExhausted -> isBuffering = false
            }
        }
    }

    // Sync TV vote context whenever broadcast slot or connection changes
    LaunchedEffect(tvState, connectionState) {
        val st = tvState
        val playable = st != null && st.isPlayable(clock.nowServerMs())
        viewModel.syncVoteContext(
            slotId = st?.slotId(),
            instanceId = st?.realtimeInstanceId,
            isReady = playable && connectionState == TvConnectionState.CONNECTED,
        )
    }

    // Tune player whenever tvState or preferredQuality updates
    LaunchedEffect(tvState, preferredQuality) {
        val st = tvState ?: return@LaunchedEffect
        val now = clock.nowServerMs()
        if (st.isPlayable(now)) {
            st.pickSource(preferredQuality, failedUrls)?.let { src ->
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
            val st = viewModel.uiState.value.tvState
            val now = clock.nowServerMs()
            val playable = st != null && st.isPlayable(now)
            viewModel.syncVoteContext(
                slotId = st?.slotId(),
                instanceId = st?.realtimeInstanceId,
                isReady = playable && viewModel.connectionState.value == TvConnectionState.CONNECTED,
            )
            viewModel.tickVote()
            if (st == null) continue
            if (playable) {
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
                    viewModel.fetchHttpState(silent = true)
                    viewModel.requestRealtimeState()
                }
            }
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
        viewModel.sendComment(
            rawText = commentState.text.toString(),
            loggedIn = loggedIn,
            onNeedLogin = onNeedLogin,
        )
    }

    fun handleTapLove() {
        controlsTouchTick++
        reactionState.burst(1)
        viewModel.queueLoveTap(loggedIn = loggedIn)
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

    if (!accountEnabled) {
        Scaffold(
            containerColor = Color.Black,
            snackbarHost = { FloatingBulletinHost(snackbar) },
        ) { _ ->
            NobarDisabledView(onBack = onBack)
        }
        return
    }

    val cs = MaterialTheme.colorScheme
    val statusBarTop = stableStatusBarTopPadding()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val expandAnim = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded, landscapeLocked) {
        if (expanded && landscapeLocked) {
            expandAnim.snapTo(1f)
        } else {
            expandAnim.animateTo(
                targetValue = if (expanded) 1f else 0f,
                animationSpec =
                    spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
            )
        }
    }
    val snapFullscreen = inPip || (expanded && isLandscape)
    val expandFrac = if (snapFullscreen) 1f else expandAnim.value.coerceIn(0f, 1f)
    val isMinimizedVisual = !snapFullscreen && expandFrac < 0.55f

    val st = tvState
    val onAir = st != null && st.isPlayable(clock.nowServerMs())
    val isMaintenance = st?.status.equals("maintenance", ignoreCase = true)
    val anyPanelOpen =
        voteState.panelOpen ||
            (showQualityDialog && currentSources.isNotEmpty()) ||
            (showEffectDialog && VideoEffectsSupported) ||
            showSleepDialog
    val showControls = expanded && !inPip && !locked && !anyPanelOpen && (controlsVisible || !onAir || imeVisible)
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

    fun togglePlayback() {
        controlsTouchTick++
        if (player.isPlaying) {
            player.pause()
        } else {
            resyncLive(forceReload = false)
            player.play()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val screenWPx = with(density) { screenW.toPx() }
        val screenHPx = with(density) { screenH.toPx() }
        val collapseDistPx = (screenHPx * 0.65f).coerceAtLeast(1f)

        var dismissDragX by remember { mutableFloatStateOf(0f) }
        var dismissDragY by remember { mutableFloatStateOf(0f) }

        val marginPx = with(density) { 12.dp.toPx() }
        val floatWPx = with(density) { FloatingMiniWidth.toPx() }
        val floatHPx = with(density) { FloatingMiniTotalHeight.toPx() }
        val minFloatY = with(density) { (statusBarTop + 8.dp).toPx() }
        val maxFloatY =
            (screenHPx - with(density) { miniBottomClearance.toPx() } - floatHPx)
                .coerceAtLeast(minFloatY)

        val initRightX = (screenWPx - floatWPx - marginPx).coerceAtLeast(marginPx)
        val initFloatX = if (PlayerPrefs.miniPlayerFloatSnapRight.value) initRightX else marginPx
        val initFloatY =
            minFloatY + (maxFloatY - minFloatY).coerceAtLeast(0f) *
                PlayerPrefs.miniPlayerFloatYFraction.value.coerceIn(0f, 1f)
        val floatXAnim = remember { Animatable(initFloatX) }
        val floatYAnim = remember { Animatable(initFloatY) }

        LaunchedEffect(screenWPx, minFloatY, maxFloatY, miniFloating) {
            if (screenWPx > 0f) {
                val rightX = (screenWPx - floatWPx - marginPx).coerceAtLeast(marginPx)
                val targetX = if (PlayerPrefs.miniPlayerFloatSnapRight.value) rightX else marginPx
                val yFrac = PlayerPrefs.miniPlayerFloatYFraction.value.coerceIn(0f, 1f)
                val targetY = minFloatY + (maxFloatY - minFloatY).coerceAtLeast(0f) * yFrac
                floatXAnim.snapTo(targetX)
                floatYAnim.snapTo(targetY)
            }
        }

        val miniTargetW = if (miniFloating) FloatingMiniWidth else (screenW - 24.dp).coerceAtLeast(160.dp)
        val miniTargetH = if (miniFloating) FloatingMiniTotalHeight else MiniPlayerBarHeight
        val miniTargetX =
            if (miniFloating) {
                with(density) { floatXAnim.value.toDp() }
            } else {
                12.dp + with(density) { dismissDragX.toDp() }
            }
        val miniTargetY =
            if (miniFloating) {
                with(density) { floatYAnim.value.toDp() }
            } else {
                (screenH - miniBottomClearance - MiniPlayerBarHeight).coerceAtLeast(0.dp) +
                    with(density) { dismissDragY.coerceAtLeast(0f).toDp() }
            }

        val containerX = if (snapFullscreen) 0.dp else lerp(miniTargetX, 0.dp, expandFrac)
        val containerY = if (snapFullscreen) 0.dp else lerp(miniTargetY, 0.dp, expandFrac)
        val containerW = if (snapFullscreen) screenW else lerp(miniTargetW, screenW, expandFrac)
        val containerH = if (snapFullscreen) screenH else lerp(miniTargetH, screenH, expandFrac)
        val containerCorner = if (snapFullscreen) 0.dp else lerp(MiniPlayerCardCorner, 0.dp, expandFrac)
        val containerElevation = if (snapFullscreen) 0.dp else lerp(12.dp, 0.dp, expandFrac)

        val videoMiniX = MiniPlayerVideoInset
        val videoMiniY = MiniPlayerVideoInset
        val videoMiniW = if (miniFloating) FloatingMiniVideoWidth else DockedMiniVideoWidth
        val videoMiniH = if (miniFloating) FloatingMiniVideoHeight else DockedMiniVideoHeight
        val videoMiniCorner = MiniPlayerVideoCorner

        val curVideoX = if (snapFullscreen) 0.dp else lerp(videoMiniX, 0.dp, expandFrac)
        val curVideoY = if (snapFullscreen) 0.dp else lerp(videoMiniY, 0.dp, expandFrac)
        val curVideoW = if (snapFullscreen) screenW else lerp(videoMiniW, screenW, expandFrac)
        val curVideoH = if (snapFullscreen) screenH else lerp(videoMiniH, screenH, expandFrac)
        val curVideoCorner = if (snapFullscreen) 0.dp else lerp(videoMiniCorner, 0.dp, expandFrac)

        val dismissFade =
            if (!miniFloating && expandFrac < 0.05f) {
                val dyNorm = (dismissDragY / with(density) { 120.dp.toPx() }).coerceIn(0f, 0.8f)
                val dxNorm = (abs(dismissDragX) / with(density) { 180.dp.toPx() }).coerceIn(0f, 0.8f)
                1f - maxOf(dyNorm, dxNorm)
            } else {
                1f
            }

        if (expandFrac > 0.02f && !inPip) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f * expandFrac))
                    .then(
                        if (expanded) {
                            Modifier.pointerInput(Unit) { detectTapGestures { } }
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        val shape = RoundedCornerShape(containerCorner)
        val miniGlassStyle = resolveGlassStyle(miniBackdrop, appearance.barEffect)
        val miniGlassActive =
            !inPip && expandFrac < 0.05f && miniGlassStyle != GlassStyle.Flat && miniBackdrop != null
        val miniTonalBtnContainer =
            if (miniGlassActive) cs.onSurface.copy(alpha = 0.12f) else cs.surfaceContainerHighest

        Surface(
            color =
                when {
                    inPip -> Color.Black
                    miniGlassActive -> Color.Transparent
                    else -> lerpColor(cs.surfaceContainerHigh, Color.Black, expandFrac)
                },
            shape = shape,
            shadowElevation = if (miniGlassActive) 0.dp else containerElevation,
            modifier =
                Modifier
                    .offset {
                        IntOffset(
                            with(density) { containerX.roundToPx() },
                            with(density) { containerY.roundToPx() },
                        )
                    }.size(containerW, containerH)
                    .then(
                        if (miniGlassActive) {
                            Modifier.barGlass(
                                style = miniGlassStyle,
                                backdrop = miniBackdrop,
                                shape = shape,
                                container = cs.surfaceContainerHigh,
                                drawFlatBackground = false,
                                strokeCornerRadius = containerCorner,
                            )
                        } else {
                            Modifier
                        },
                    ).graphicsLayer { alpha = dismissFade },
        ) {
            Box(Modifier.fillMaxSize()) {
                // Video Surface or Off-Air / Maintenance backdrop (morphs cleanly into mini video frame)
                Box(
                    modifier =
                        Modifier
                            .offset {
                                IntOffset(
                                    with(density) { curVideoX.roundToPx() },
                                    with(density) { curVideoY.roundToPx() },
                                )
                            }.size(curVideoW, curVideoH)
                            .clip(RoundedCornerShape(curVideoCorner))
                            .background(Color.Black),
                ) {
                    if (onAir) {
                        val effectiveResizeMode =
                            if (isMinimizedVisual) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else resizeMode
                        key(expanded, isLandscape) {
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
                                        this.resizeMode = effectiveResizeMode
                                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                                        playerViewRef = this
                                    }
                                },
                                update = { pv ->
                                    if (playerViewRef !== pv) playerViewRef = pv
                                    if (pv.player !== player) pv.player = player
                                    if (pv.resizeMode != effectiveResizeMode) pv.resizeMode = effectiveResizeMode
                                    pv.keepScreenOn = (expanded || isPlaying) && (isPlaying || isBuffering)
                                    if (!videoEffect.animated) {
                                        effectApplier.apply(pv.videoSurfaceView ?: pv, videoEffect, 0f)
                                    }
                                },
                                onRelease = { pv ->
                                    if (pv.player === player) pv.player = null
                                    if (playerViewRef === pv) playerViewRef = null
                                },
                            )
                        }
                    } else if (!isMinimizedVisual) {
                        NobarOffAirBackdrop(
                            state = st,
                            loggedIn = loggedIn,
                            loading = initialLoading,
                            error = loadError,
                            isMaintenance = isMaintenance,
                            countdownMs = nextCountdownMs,
                            onNeedLogin = onNeedLogin,
                            onRetry = {
                                viewModel.fetchHttpState(silent = false)
                                if (loggedIn) viewModel.requestRealtimeState()
                            },
                        )
                    }
                }

                // Expanded-only interactive layer (gestures, reactions, chat, controls, dialogs, vote)
                if (expanded || expandFrac > 0.45f) {
                    val expandedAlpha = if (inPip) 1f else ((expandFrac - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .imePadding()
                                .graphicsLayer { alpha = expandedAlpha }
                                .then(
                                    if (expanded) {
                                        Modifier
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
                                                        if (locked ||
                                                            !gesturesEnabled
                                                        ) {
                                                            return@detectVerticalDragGestures
                                                        }
                                                        dragAccumPx = 0f
                                                        val leftSide = offset.x < size.width / 2f
                                                        val isBrightness = if (swapVolumeBrightness) !leftSide else leftSide
                                                        if (isBrightness) {
                                                            activeKind = GestureHudKind.BRIGHTNESS
                                                            startValue = currentBrightness()
                                                        } else {
                                                            activeKind = GestureHudKind.VOLUME
                                                            val maxVol =
                                                                audioManager
                                                                    .getStreamMaxVolume(
                                                                        AudioManager.STREAM_MUSIC,
                                                                    ).coerceAtLeast(1)
                                                            val base =
                                                                audioManager
                                                                    .getStreamVolume(
                                                                        AudioManager.STREAM_MUSIC,
                                                                    ).toFloat() /
                                                                    maxVol
                                                            startValue =
                                                                base + (if (volumeBoostEnabled) boostExtra else 0f)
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
                                                                val updated = (startValue + dragAccumPx / (h * 0.65f))
                                                                    .coerceIn(
                                                                        0.01f,
                                                                        1f,
                                                                    )
                                                                gestureHudValue = updated
                                                                applyBrightness(updated)
                                                            }
                                                            GestureHudKind.VOLUME -> {
                                                                val cap = if (volumeBoostEnabled) 2f else 1f
                                                                val updated = (
                                                                    startValue +
                                                                        dragAccumPx / (h * 0.65f) * cap
                                                                ).coerceIn(0f, cap)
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
                                            }
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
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
                            val recentComments = remember(comments) { comments.takeLast(14).reversed() }
                            LazyColumn(
                                state = commentsListState,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                                reverseLayout = true,
                                userScrollEnabled = commentsScrollable,
                            ) {
                                items(recentComments, key = { it.id }, contentType = { "comment" }) { msg ->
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
                                        SolarIcons.LineDuotone.Lock.imageVector,
                                        contentDescription = null,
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
                                                SolarIcons.LineDuotone.Contrast.imageVector
                                            } else if (gestureHudValue <= 0.01f) {
                                                SolarIcons.LineDuotone.VolumeCross.imageVector
                                            } else {
                                                SolarIcons.LineDuotone.VolumeLoud.imageVector
                                            },
                                        contentDescription = null,
                                        tint =
                                            if (kind == GestureHudKind.VOLUME &&
                                                gestureHudValue > 1f
                                            ) {
                                                Color(0xFFFFB74D)
                                            } else {
                                                Color.White
                                            },
                                        modifier = Modifier.size(20.dp),
                                    )
                                    WavyLinearProgress(
                                        progress = { barFraction },
                                        modifier = Modifier.width(108.dp),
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

                        NobarControlsOverlay(
                            visible = showControls,
                            imeVisible = imeVisible,
                            onAir = onAir,
                            st = st,
                            viewerCount = viewerCount,
                            commentsEnabled = commentsEnabled,
                            hiddenButtons = hiddenButtons,
                            sleepRemainingSec = sleepRemainingSec,
                            videoEffect = videoEffect,
                            activity = activity,
                            currentSources = currentSources,
                            activeSource = activeSource,
                            resizeMode = resizeMode,
                            liveElapsedMs = liveElapsedMs,
                            liveDurationMs = liveDurationMs,
                            isPlaying = isPlaying,
                            muted = muted,
                            loggedIn = loggedIn,
                            hasActiveVote = !voteState.snapshot?.myVoteEpisodeId.isNullOrBlank(),
                            commentState = commentState,
                            onBack = onMinimize,
                            onResyncLive = {
                                controlsTouchTick++
                                resyncLive(forceReload = false)
                            },
                            onOpenDetail = onOpenDetail,
                            onToggleComments = {
                                commentsEnabled = !commentsEnabled
                                controlsTouchTick++
                            },
                            onLock = {
                                locked = true
                                controlsVisible = false
                                lockTapKey++
                            },
                            onToggleRotate = {
                                landscapeLocked = !landscapeLocked
                                controlsTouchTick++
                            },
                            onOpenSleep = {
                                controlsTouchTick++
                                viewModel.closeVotePanel()
                                showQualityDialog = false
                                showEffectDialog = false
                                showSleepDialog = true
                            },
                            onOpenEffects = {
                                controlsTouchTick++
                                viewModel.closeVotePanel()
                                showQualityDialog = false
                                showSleepDialog = false
                                showEffectDialog = true
                            },
                            onEnterPip = {
                                controlsVisible = false
                                viewModel.closeVotePanel()
                                PipHelper.enter(activity)
                            },
                            onOpenQuality = {
                                controlsTouchTick++
                                viewModel.closeVotePanel()
                                showEffectDialog = false
                                showSleepDialog = false
                                showQualityDialog = true
                            },
                            onCycleResizeMode = ::cycleResizeMode,
                            onRefresh = {
                                controlsTouchTick++
                                viewModel.fetchHttpState(silent = true)
                                viewModel.requestRealtimeState()
                            },
                            onTogglePlayPause = ::togglePlayback,
                            onToggleMute = {
                                controlsTouchTick++
                                muted = !muted
                                player.volume = if (muted) 0f else 1f
                            },
                            onSendComment = ::handleSendComment,
                            onNeedLogin = onNeedLogin,
                            onOpenVote = {
                                controlsTouchTick++
                                showQualityDialog = false
                                showEffectDialog = false
                                showSleepDialog = false
                                viewModel.openVotePanel()
                            },
                            onTapLove = ::handleTapLove,
                        )

                        NobarOptionPanels(
                            showQualityDialog = showQualityDialog,
                            showEffectDialog = showEffectDialog,
                            showSleepDialog = showSleepDialog,
                            currentSources = currentSources,
                            preferredQuality = preferredQuality,
                            activeSource = activeSource,
                            videoEffect = videoEffect,
                            sleepRemainingSec = sleepRemainingSec,
                            onDismissQuality = { showQualityDialog = false },
                            onSelectQuality = { qNum ->
                                preferredQuality = qNum
                                tvPrefs.edit().putInt(PrefKeys.Tv.QUALITY_HEIGHT, qNum).apply()
                                showQualityDialog = false
                                controlsTouchTick++
                            },
                            onDismissEffect = { showEffectDialog = false },
                            onSelectEffect = { preset ->
                                PlayerPrefs.setVideoEffect(preset.id)
                                showEffectDialog = false
                                controlsTouchTick++
                            },
                            onDismissSleep = { showSleepDialog = false },
                            onSelectSleep = { secs ->
                                sleepRemainingSec = secs
                                showSleepDialog = false
                                controlsTouchTick++
                            },
                        )

                        NobarVotePanel(
                            voteState = voteState,
                            onDismiss = {
                                viewModel.closeVotePanel()
                                controlsTouchTick++
                            },
                            onBack = { viewModel.navigateVoteBack() },
                            onReload = { viewModel.reloadVotePanel() },
                            onOpenSearch = { viewModel.openVoteSearch() },
                            onSearchQueryChange = { viewModel.updateVoteSearchQuery(it) },
                            onLoadMoreMovies = { viewModel.loadMoreVoteMovies() },
                            onSelectMovie = { viewModel.selectVoteMovie(it) },
                            onLoadMoreEpisodes = { viewModel.loadMoreVoteEpisodes() },
                            onSelectEpisode = { viewModel.selectVoteEpisode(it) },
                            onConfirmEpisodeVote = { viewModel.confirmSelectedEpisodeVote() },
                            onToggleCandidateVote = { viewModel.castOrCancelVote(it) },
                        )

                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .displayCutoutPadding()
                                    .padding(bottom = 12.dp),
                        ) {
                            FloatingBulletinHost(snackbar)
                        }
                    }
                }

                // Minimized Docked / Floating Mini Player Overlay (identical to main PlayerScreen)
                if (!inPip && !hidden && expandFrac < 0.45f) {
                    val miniAlpha = ((0.45f - expandFrac) / 0.45f).coerceIn(0f, 1f)
                    val animeSub =
                        st?.current?.movieTitle?.takeIf { it.isNotBlank() }
                            ?: st?.channelTitle?.takeIf { it.isNotBlank() }
                            ?: "AnimeX TV"
                    val epNum = st?.current?.episodeNumber?.takeIf { it.isNotBlank() }
                    val epBadge =
                        when {
                            onAir && epNum != null -> "LIVE · Ep $epNum"
                            onAir -> "LIVE"
                            isMaintenance -> "MAINTENANCE"
                            else -> "OFF AIR"
                        }

                    MiniPlayerOverlay(
                        miniFloating = miniFloating,
                        miniAlpha = miniAlpha,
                        miniGlassActive = miniGlassActive,
                        containerCorner = containerCorner,
                        animeSub = animeSub,
                        epBadge = epBadge,
                        miniPos = liveElapsedMs,
                        miniBuffered = if (onAir) player.bufferedPosition.coerceAtLeast(liveElapsedMs) else 0L,
                        miniDur = liveDurationMs,
                        miniBuffering = onAir && isBuffering,
                        miniEnded = false,
                        miniPlayWhenReady = playWhenReady,
                        showNext = false,
                        miniTonalBtnContainer = miniTonalBtnContainer,
                        collapseDistPx = collapseDistPx,
                        screenWPx = screenWPx,
                        floatWPx = floatWPx,
                        marginPx = marginPx,
                        minFloatY = minFloatY,
                        maxFloatY = maxFloatY,
                        expandAnim = expandAnim,
                        floatXAnim = floatXAnim,
                        floatYAnim = floatYAnim,
                        dismissDragX = { dismissDragX },
                        dismissDragY = { dismissDragY },
                        onDismissDragXChange = { dismissDragX = it },
                        onDismissDragYChange = { dismissDragY = it },
                        animScope = scope,
                        onExpand = onExpand,
                        onTogglePlayback = ::togglePlayback,
                        onNext = {},
                        onClose = onBack,
                    )
                }
            }
        }
    }
}

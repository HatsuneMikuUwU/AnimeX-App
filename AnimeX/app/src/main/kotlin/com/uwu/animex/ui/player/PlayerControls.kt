@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.uwu.animex.R
import com.uwu.animex.data.api.SkipStamp
import com.uwu.animex.data.api.SkipType
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerButton
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.player.PipHelper
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.glass.glassPress
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val PlayerTextShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 6f)

@androidx.annotation.OptIn(UnstableApi::class)
enum class PlayerResize(
    private val labelProvider: () -> String,
    val exoMode: Int,
) {
    Fit({ AppStrings.get(R.string.str_fit) }, AspectRatioFrameLayout.RESIZE_MODE_FIT),
    Fill({ AppStrings.get(R.string.str_stretch) }, AspectRatioFrameLayout.RESIZE_MODE_FILL),
    Zoom({ "Zoom" }, AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    ;

    val label: String
        get() = labelProvider()

    fun next(): PlayerResize = entries[(ordinal + 1) % entries.size]
}

private const val SEEK_STEP_MS = 10_000L

private const val HOLD_SPEED = 2f

private const val SWIPE_SEEK_FULL_WIDTH_MS = 90_000f

private const val SKIP_OP_UNTIL_PERCENT = 50

private const val STAMP_SHOW_MS = 6_000L

internal fun speedLabel(speed: Float): String = speed.toString().removeSuffix(".0") + "x"

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", m, s)
    }
}

@Composable
private fun YouTubeAutoplayButton(
    checked: Boolean,
    onToggle: () -> Unit,
) {
    OverlayButton(
        onClick = onToggle,
        size = 38.dp,
        containerColor =
            if (checked) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            } else {
                PlayerGlassFill
            },
    ) {
        Icon(
            if (checked) Icons.Outlined.PlayCircleOutline else Icons.Outlined.PauseCircleOutline,
            contentDescription = if (checked) {
                AppStrings.get(
                    R.string.str_autoplay_on,
                )
            } else {
                AppStrings.get(R.string.str_autoplay_off)
            },
            tint = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun PlayerChrome(
    player: Player,
    title: String,
    subtitle: String,
    locked: Boolean,
    onLockedChange: (Boolean) -> Unit,
    resize: PlayerResize,
    onResize: (PlayerResize) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    sleepDeadlineMs: Long,
    sleepAfterEpisode: Boolean,
    onSleepTimer: (deadlineMs: Long, afterEpisode: Boolean) -> Unit,
    onSleepExpired: () -> Unit,
    hasNext: Boolean,
    onNext: () -> Unit,
    hasPrev: Boolean = false,
    onPrev: () -> Unit = {},
    hasSources: Boolean,
    onSources: () -> Unit,
    hasEpisodes: Boolean,
    onEpisodes: () -> Unit,
    onBack: () -> Unit,
    epId: String,
    onOpenSpeed: () -> Unit = {},
    onOpenSleep: () -> Unit = {},
    onOpenVideoEffect: () -> Unit = {},
    compact: Boolean = false,
    minimized: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onPullDownDelta: ((Float) -> Unit)? = null,
    onPullDownEnd: ((Boolean) -> Unit)? = null,
    onComment: (() -> Unit)? = null,
    streamUrl: String = "",
    onMessage: (String) -> Unit = {},
    onProgressSaved: (crossedDone: Boolean) -> Unit = {},
    loadStamps: suspend (durationMs: Long) -> List<SkipStamp> = { emptyList() },
    onVoteStamp: ((SkipStamp, Boolean) -> Unit)? = null,
    posterUrl: String? = null,
    epIndex: String? = null,
    epTitle: String? = null,
    nextEpLabel: String? = null,
    qualityLabel: String? = null,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val activity = remember(ctx) { ctx.findActivity() }
    val audio = remember(ctx) { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val externalLauncher =
        rememberExternalLauncher { data ->
            ExternalPlayer.record(epId, data)?.let { r ->
                player.seekTo(if (r.completed) r.durationMs else r.positionMs)
                onProgressSaved(r.crossedDone)
            }
        }

    val latestPullDelta by rememberUpdatedState(onPullDownDelta)
    val latestPullEnd by rememberUpdatedState(onPullDownEnd)
    val latestToggleFullscreen by rememberUpdatedState(onToggleFullscreen)

    val hiddenButtons by PlayerPrefs.hiddenButtons.collectAsStateWithLifecycle()
    val gesturesEnabled by PlayerPrefs.gesturesEnabled.collectAsStateWithLifecycle()
    val autoplayEnabled by PlayerPrefs.autoplayEnabled.collectAsStateWithLifecycle()
    val inPip by PipHelper.inPip.collectAsStateWithLifecycle()
    val invertDuration by PlayerPrefs.invertDuration.collectAsStateWithLifecycle()
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val swapVolBright by PlayerPrefs.swapVolumeBrightness.collectAsStateWithLifecycle()
    val swapIndicator by PlayerPrefs.swapIndicator.collectAsStateWithLifecycle()
    val skipIntroMs by PlayerPrefs.skipIntroMs.collectAsStateWithLifecycle()
    val aniSkipEnabled by PlayerPrefs.aniSkipEnabled.collectAsStateWithLifecycle()
    val autoSkipOp by PlayerPrefs.autoSkipOp.collectAsStateWithLifecycle()
    val autoSkipEd by PlayerPrefs.autoSkipEd.collectAsStateWithLifecycle()
    val autoSkipRecap by PlayerPrefs.autoSkipRecap.collectAsStateWithLifecycle()
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    var visible by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    val pillScroll = rememberScrollState()
    var sleepNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    var playWhenReady by remember { mutableStateOf(player.playWhenReady) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
    var ended by remember { mutableStateOf(player.playbackState == Player.STATE_ENDED) }
    var pos by remember { mutableLongStateOf(player.currentPosition.coerceAtLeast(0)) }
    var buffered by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }

    var scrubPos by remember { mutableStateOf<Long?>(null) }
    var pendingSeekTarget by remember { mutableStateOf<Long?>(null) }
    var pendingSeekAtMs by remember { mutableLongStateOf(0L) }
    var swipeSeek by remember { mutableStateOf<Long?>(null) }
    var holding by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val doubleTapHaptic = rememberStableHapticAction(HapticFeedbackType.GestureThresholdActivate)
    val holdHaptic = rememberStableHapticAction(HapticFeedbackType.LongPress)
    val dragTickHaptic = rememberStableHapticAction(HapticFeedbackType.SegmentFrequentTick)
    val dragEndHaptic = rememberStableHapticAction(HapticFeedbackType.GestureEnd)

    var hint by remember { mutableStateOf<String?>(null) }
    var hintKey by remember { mutableIntStateOf(0) }

    var seekAcc by remember { mutableIntStateOf(0) }
    var seekAccKey by remember { mutableIntStateOf(0) }

    var side by remember { mutableIntStateOf(0) }
    var sideKey by remember { mutableIntStateOf(0) }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var volume by remember { mutableFloatStateOf(0.5f) }
    val volumeBoostEnabled by PlayerPrefs.volumeBoost.collectAsStateWithLifecycle()
    var loudness by remember(player) { mutableStateOf<LoudnessEnhancer?>(null) }
    var boostExtra by remember(player) { mutableFloatStateOf(0f) }
    var boostFailed by remember(player) { mutableStateOf(false) }
    var volumeLocked by remember { mutableStateOf(false) }

    var lockTapKey by remember { mutableIntStateOf(0) }
    var lockIconVisible by remember { mutableStateOf(true) }

    var stamps by remember(epId) { mutableStateOf<List<SkipStamp>>(emptyList()) }
    var stampsRequested by remember(epId) { mutableStateOf(false) }
    var stampsLoaded by remember(epId) { mutableStateOf(false) }
    var dismissedStamp by remember(epId) { mutableStateOf<SkipStamp?>(null) }
    var autoSkippedStamps by remember(epId) { mutableStateOf<Set<SkipStamp>>(emptySet()) }
    var votedStamps by remember(epId) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    fun showHint(text: String) {
        hint = text
        hintKey++
    }

    LaunchedEffect(minimized) {
        if (minimized) visible = false
    }

    LaunchedEffect(sleepDeadlineMs) {
        if (sleepDeadlineMs <= 0L) return@LaunchedEffect
        while (true) {
            sleepNow = SystemClock.elapsedRealtime()
            val left = sleepDeadlineMs - sleepNow
            if (left <= 0L) break
            delay(minOf(left, SLEEP_TICK_MS))
        }
        player.pause()
        onSleepTimer(0L, false)
        onSleepExpired()
        showHint(AppStrings.get(R.string.str_sleep_timer_ended))
    }

    fun seekToPosition(target: Long) {
        val d = player.duration.takeIf { it > 0L } ?: dur
        val clamped = if (d > 0L) target.coerceIn(0L, d) else target.coerceAtLeast(0L)
        pendingSeekTarget = clamped
        pendingSeekAtMs = SystemClock.elapsedRealtime()
        pos = clamped
        player.seekTo(clamped)
    }

    fun seekBy(delta: Long) {
        val d = player.duration
        val max = if (d > 0) d else Long.MAX_VALUE
        val base = pendingSeekTarget ?: player.currentPosition
        val target = (base + delta).coerceIn(0L, max)
        seekToPosition(target)
    }

    fun togglePlay() {
        when {
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0)
                player.play()
            }
            player.playWhenReady -> player.pause()
            else -> player.play()
        }
    }

    fun currentBrightness(): Float {
        val set = activity?.window?.attributes?.screenBrightness ?: -1f
        if (set >= 0f) return set
        return runCatching {
            Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f)
    }

    fun applyBrightness(value: Float) {
        val w = activity?.window ?: return
        val v = value.coerceIn(0.02f, 1f)
        w.attributes = w.attributes.apply { screenBrightness = v }
        if (PlayerPrefs.rememberLevels.value) {
            PlayerPrefs.setBrightnessValue(v)
        }
    }

    fun currentVolume(): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    fun applyBoost(extra: Float) {
        boostExtra = extra
        if (extra > 0f) {
            val gain = (extra * 1000f).toInt()
            val existing = loudness
            if (existing != null) {
                val _ = runCatching { existing.setTargetGain(gain) }
            } else {
                val sessionId = (player as? ExoPlayer)?.audioSessionId
                if (sessionId != null && sessionId != AudioManager.ERROR && sessionId != 0) {
                    runCatching {
                        loudness = LoudnessEnhancer(sessionId).apply {
                            setTargetGain(gain)
                            enabled = true
                        }
                    }.onFailure { boostFailed = true }
                }
            }
        } else {
            loudness?.release()
            loudness = null
        }
    }

    fun applyVolume(value: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val level = (value.coerceAtMost(1f) * max).roundToInt().coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        applyBoost(if (volumeBoostEnabled) (value - 1f).coerceIn(0f, 1f) else 0f)
        if (PlayerPrefs.rememberLevels.value) {
            PlayerPrefs.setVolumeValue(level)
        }
    }

    DisposableEffect(player) {
        onDispose {
            loudness?.release()
            loudness = null
        }
    }
    LaunchedEffect(volumeBoostEnabled) {
        if (!volumeBoostEnabled && boostExtra > 0f) {
            applyBoost(0f)
            volume = volume.coerceAtMost(1f)
        }
    }

    LaunchedEffect(Unit) {
        if (PlayerPrefs.rememberLevels.value && PlayerPrefs.brightnessValue.value >= 0f) {
            val v = PlayerPrefs.brightnessValue.value
            brightness = v
            applyBrightness(v)
        }
        if (PlayerPrefs.rememberLevels.value && PlayerPrefs.volumeValue.value >= 0) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val v = PlayerPrefs.volumeValue.value.toFloat() / max
            volume = v
            applyVolume(v)
        }
    }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying2: Boolean) {
                    isPlaying = isPlaying2
                }

                override fun onPlayWhenReadyChanged(
                    value: Boolean,
                    reason: Int,
                ) {
                    playWhenReady = value
                }

                override fun onPlaybackStateChanged(state: Int) {
                    buffering = state == Player.STATE_BUFFERING
                    ended = state == Player.STATE_ENDED
                    dur = player.duration.coerceAtLeast(0)
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, visible, minimized) {
        while (true) {
            val actualPos = player.currentPosition.coerceAtLeast(0)
            val pending = pendingSeekTarget
            if (pending != null) {
                val elapsed = SystemClock.elapsedRealtime() - pendingSeekAtMs
                val settled = abs(actualPos - pending) <= 1_500L && player.playbackState != Player.STATE_BUFFERING
                if (settled || elapsed >= 1_500L) {
                    pendingSeekTarget = null
                    pos = actualPos
                } else {
                    pos = pending
                }
            } else if (!(isPlaying && scrubPos == null && actualPos < pos && pos - actualPos <= 400L)) {
                pos = actualPos
            }
            buffered = player.bufferedPosition.coerceAtLeast(0)
            dur = player.duration.coerceAtLeast(0)
            delay(
                when {
                    visible && !minimized -> 250
                    minimized -> 500
                    compact -> 500
                    else -> 1_000
                },
            )
        }
    }

    LaunchedEffect(isPlaying) { PipHelper.isPlaying = isPlaying }

    LaunchedEffect(ended) { if (ended && !minimized) visible = true }
    LaunchedEffect(playWhenReady) { if (!playWhenReady && !minimized) visible = true }

    LaunchedEffect(epId, dur, aniSkipEnabled) {
        if (!aniSkipEnabled) {
            stampsRequested = false
            stamps = emptyList()
            stampsLoaded = true
            return@LaunchedEffect
        }
        if (dur > 0 && !stampsRequested) {
            stampsRequested = true
            stamps = runCatching { loadStamps(dur) }.getOrDefault(emptyList())
            stampsLoaded = true
        }
    }

    val activeStamp =
        if (aniSkipEnabled) {
            stamps.firstOrNull { pos >= it.startMs && pos < it.endMs - 1_000 && it != dismissedStamp }
        } else {
            null
        }

    val shouldAutoSkipActive =
        activeStamp != null &&
            !locked &&
            activeStamp !in autoSkippedStamps &&
            when (activeStamp.type) {
                SkipType.Opening, SkipType.MixedOpening -> autoSkipOp
                SkipType.Ending, SkipType.MixedEnding -> autoSkipEd
                SkipType.Recap -> autoSkipRecap
            }

    LaunchedEffect(activeStamp, shouldAutoSkipActive) {
        val stamp = activeStamp ?: return@LaunchedEffect
        if (shouldAutoSkipActive) {
            autoSkippedStamps = autoSkippedStamps + stamp
            dismissedStamp = stamp
            seekToPosition(stamp.endMs)
            showHint(AppStrings.get(R.string.fmt_auto, stamp.type.label))
            return@LaunchedEffect
        }
        delay(STAMP_SHOW_MS)
        dismissedStamp = stamp
    }

    LaunchedEffect(player, speed, holding) {
        player.setPlaybackSpeed(if (holding) HOLD_SPEED else speed)
    }

    LaunchedEffect(visible, poke, isPlaying, scrubPos != null, locked, minimized, PlayerPrefs.controlsTimeoutMs.value) {
        if (visible && !minimized && isPlaying && scrubPos == null && !locked) {
            val timeout = PlayerPrefs.controlsTimeoutMs.value
                .toLong()
                .coerceAtLeast(500L)
            delay(timeout)
            visible = false
        }
    }

    LaunchedEffect(hintKey) {
        if (hint != null) {
            delay(1_000)
            hint = null
        }
    }

    LaunchedEffect(seekAccKey) {
        if (seekAcc != 0) {
            delay(700)
            seekAcc = 0
        }
    }

    LaunchedEffect(sideKey, dragging) {
        if (side != 0 && !dragging) {
            delay(800)
            side = 0
        }
    }

    LaunchedEffect(locked, lockTapKey) {
        if (!locked) return@LaunchedEffect
        lockIconVisible = true
        delay(5_000)
        lockIconVisible = false
    }

    LaunchedEffect(locked) {
        if (locked) visible = false
    }

    if (minimized) {
        if (buffering) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator(color = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        return
    }

    val openingStamp = stamps.firstOrNull { it.type == SkipType.Opening || it.type == SkipType.MixedOpening }
    val opVisible = stampsLoaded && dur > 0 && pos * 100L / dur < SKIP_OP_UNTIL_PERCENT
    val skipOp: () -> Unit = {
        val end = openingStamp?.endMs
        if (end != null && pos < end - 1_000) {
            seekToPosition(end)
        } else {
            seekBy(skipIntroMs.toLong())
        }
        poke++
    }

    val pullUpFullscreenThresholdPx = with(density) { 64.dp.toPx() }
    val pullDownMinimizeThresholdPx = with(density) { 88.dp.toPx() }

    val gestures: Modifier =
        if (locked) {
            Modifier.pointerInput(Unit) { detectTapGestures { lockTapKey++ } }
        } else {
            Modifier
                .pointerInput(player, gesturesEnabled, swapVolBright) {
                    detectTapGestures(
                        onTap = {
                            visible = !visible
                            poke++
                        },
                        onDoubleTap =
                            if (!gesturesEnabled) {
                                null
                            } else {
                                { o ->
                                    doubleTapHaptic()
                                    val w = size.width
                                    when {
                                        o.x < w * 0.4f -> {
                                            seekBy(-SEEK_STEP_MS)
                                            seekAcc = if (seekAcc <= 0) seekAcc - 10 else -10
                                            seekAccKey++
                                        }
                                        o.x > w * 0.6f -> {
                                            seekBy(SEEK_STEP_MS)
                                            seekAcc = if (seekAcc >= 0) seekAcc + 10 else 10
                                            seekAccKey++
                                        }
                                        else -> togglePlay()
                                    }
                                }
                            },
                        onLongPress =
                            if (gesturesEnabled) {
                                {
                                    holdHaptic()
                                    holding = true
                                }
                            } else {
                                null
                            },
                        onPress = {
                            tryAwaitRelease()
                            if (holding) holding = false
                        },
                    )
                }.pointerInput(player, gesturesEnabled, swapVolBright, compact) {
                    var mode = 0
                    var startX = 0f
                    var accX = 0f
                    var accY = 0f
                    var startPos = 0L

                    fun finish() {
                        if (mode == 1) {
                            dragEndHaptic()
                            swipeSeek?.let { seekToPosition(it) }
                            swipeSeek = null
                        } else if (mode == 4) {
                            val shouldMin = accY > pullDownMinimizeThresholdPx
                            if (shouldMin) dragEndHaptic()
                            latestPullEnd?.invoke(shouldMin)
                        } else if (mode == 5) {
                            if (accY < -pullUpFullscreenThresholdPx) {
                                dragEndHaptic()
                                latestToggleFullscreen()
                            }
                        } else if (mode != 0) {
                            dragEndHaptic()
                        }
                        mode = 0
                        dragging = false
                        sideKey++
                    }
                    detectDragGestures(
                        onDragStart = { o ->
                            mode = 0
                            startX = o.x
                            accX = 0f
                            accY = 0f
                            startPos = player.currentPosition.coerceAtLeast(0)
                            dragging = true
                        },
                        onDragEnd = { finish() },
                        onDragCancel = {
                            if (mode == 4) {
                                val _ = latestPullEnd?.invoke(false)
                            }
                            mode = 0
                            swipeSeek = null
                            dragging = false
                            sideKey++
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            accX += amount.x
                            accY += amount.y
                            if (mode == 0) {
                                if (abs(accX) > 22f || abs(accY) > 22f) {
                                    if (abs(accX) > abs(accY)) {
                                        if (gesturesEnabled) {
                                            mode = 1
                                            doubleTapHaptic()
                                        }
                                    } else if (compact) {
                                        mode = if (accY > 0f) 4 else 5
                                        if (mode == 4) latestPullDelta?.invoke(accY)
                                    } else if (gesturesEnabled) {
                                        mode = if (startX < size.width / 2f) {
                                            if (swapVolBright) 3 else 2
                                        } else {
                                            if (swapVolBright) 2 else 3
                                        }
                                        doubleTapHaptic()
                                        if (mode == 2) brightness = currentBrightness()
                                        if (mode == 3) {
                                            val sys = currentVolume()
                                            volume = if (sys >= 1f && boostExtra > 0f) 1f + boostExtra else sys
                                            volumeLocked = volume < 1f
                                        }
                                    }
                                }
                            } else {
                                when (mode) {
                                    1 -> {
                                        val d = player.duration.coerceAtLeast(0)
                                        if (d > 0) {
                                            val delta = (accX / size.width * SWIPE_SEEK_FULL_WIDTH_MS).toLong()
                                            val next = (startPos + delta).coerceIn(0L, d)
                                            if (swipeSeek?.let { it / 5000L } != next / 5000L) dragTickHaptic()
                                            swipeSeek = next
                                        }
                                    }
                                    2 -> {
                                        val prevB = brightness
                                        brightness = (brightness - amount.y / size.height * 1.2f).coerceIn(0f, 1f)
                                        if (brightness != prevB &&
                                            (brightness == 0f || brightness == 1f)
                                        ) {
                                            dragTickHaptic()
                                        }
                                        applyBrightness(brightness)
                                        side = if (swapVolBright) 2 else 1
                                        sideKey++
                                    }
                                    3 -> {
                                        val cap = if (volumeBoostEnabled && !volumeLocked) 2f else 1f
                                        val prevV = volume
                                        volume = (volume - amount.y / size.height * 1.2f).coerceIn(0f, cap)
                                        if (volume != prevV &&
                                            (volume == 0f || volume == cap || volume == 1f)
                                        ) {
                                            dragTickHaptic()
                                        }
                                        applyVolume(volume)
                                        side = if (swapVolBright) 1 else 2
                                        sideKey++
                                    }
                                    4 -> {
                                        latestPullDelta?.invoke(accY.coerceAtLeast(0f))
                                    }
                                    5 -> {
                                        if (accY < -pullUpFullscreenThresholdPx && hint == null) {
                                            showHint(AppStrings.get(R.string.str_release_for_fullscreen))
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
        }

    val controlsShown = visible && !locked && !inPip

    Box(Modifier.fillMaxSize().then(gestures)) {
        if (buffering && !controlsShown) {
            LoadingIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).size(if (compact || inPip) 36.dp else 48.dp),
            )
        }

        if (compact && !controlsShown && !inPip && dur > 0) {
            val playedFrac = ((scrubPos ?: pos).toFloat() / dur).coerceIn(0f, 1f)
            val bufferedFrac = (buffered.toFloat() / dur).coerceIn(0f, 1f)
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0x40FFFFFF)),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(bufferedFrac).background(Color(0x66FFFFFF)))
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(playedFrac)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }

        AnimatedVisibility(
            visible = controlsShown,
            enter = if (reduceMotion) {
                fadeIn(
                    animationSpec = androidx.compose.animation.core
                        .snap(),
                )
            } else {
                AppMotion.fadeEnter()
            },
            exit = if (reduceMotion) {
                fadeOut(
                    animationSpec = androidx.compose.animation.core
                        .snap(),
                )
            } else {
                AppMotion.fadeExit()
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (compact) {
                            Modifier.background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x88000000),
                                        Color(0x33000000),
                                        Color(0x88000000),
                                    ),
                                ),
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .then(
                            if (compact) {
                                Modifier
                            } else {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                        ),
                                    ).safeDrawingPadding()
                            },
                        ).padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (compact) {
                        OverlayButton(onBack, size = 38.dp) {
                            Icon(
                                Icons.Outlined.KeyboardArrowDown,
                                contentDescription = AppStrings.get(R.string.str_minimize_to_mini_player),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (opVisible) {
                            PillButton(Icons.Outlined.FastForward, AppStrings.get(R.string.str_skip_op)) { skipOp() }
                            Spacer(Modifier.width(8.dp))
                        }
                        YouTubeAutoplayButton(
                            checked = autoplayEnabled,
                            onToggle = {
                                val next = !autoplayEnabled
                                PlayerPrefs.setAutoplayEnabled(next)
                                showHint(
                                    if (next) {
                                        AppStrings.get(
                                            R.string.str_autoplay_on,
                                        )
                                    } else {
                                        AppStrings.get(R.string.str_autoplay_disabled)
                                    },
                                )
                                poke++
                            },
                        )
                    } else {
                        OverlayButton(onBack, size = 38.dp) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = AppStrings.get(R.string.str_back),
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .weight(1f)
                                .horizontalScroll(pillScroll),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onComment != null) {
                                OverlayButton(onComment, size = 38.dp) {
                                    Icon(
                                        Icons.Outlined.Forum,
                                        contentDescription = AppStrings.get(R.string.str_episode_comments),
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (PlayerButton.LOCK !in hiddenButtons) {
                                OverlayButton({ onLockedChange(true) }, size = 38.dp) {
                                    Icon(
                                        Icons.Outlined.Lock,
                                        contentDescription = AppStrings.get(R.string.str_lock),
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (streamUrl.isNotBlank() && PlayerButton.EXTERNAL !in hiddenButtons) {
                                OverlayButton(
                                    onClick = {
                                        player.pause()
                                        ExternalPlayer.open(ctx, externalLauncher, epId, streamUrl, title, onMessage)
                                        poke++
                                    },
                                    size = 38.dp,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = AppStrings.get(R.string.str_external),
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (PlayerButton.ROTATE !in hiddenButtons) {
                                OverlayButton({ onToggleFullscreen() }, size = 38.dp) {
                                    Icon(
                                        Icons.Outlined.FullscreenExit,
                                        contentDescription = AppStrings.get(R.string.str_minimize),
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (PlayerButton.SLEEP !in hiddenButtons) {
                                PillButton(
                                    icon = Icons.Outlined.Bedtime,
                                    label = sleepButtonLabel(sleepDeadlineMs, sleepNow, sleepAfterEpisode),
                                    active = sleepDeadlineMs > 0L || sleepAfterEpisode,
                                ) {
                                    visible = false
                                    onOpenSleep()
                                }
                            }
                            if (VideoEffectsSupported && PlayerButton.VIDEO_EFFECT !in hiddenButtons) {
                                val effectActive = videoEffect != VideoEffectPreset.OFF
                                OverlayButton(
                                    onClick = {
                                        visible = false
                                        onOpenVideoEffect()
                                    },
                                    size = 38.dp,
                                    containerColor =
                                        if (effectActive) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                        } else {
                                            PlayerGlassFill
                                        },
                                ) {
                                    Icon(
                                        if (effectActive) videoEffect.icon() else Icons.Outlined.AutoFixHigh,
                                        contentDescription = AppStrings.get(R.string.str_video_effects),
                                        tint = if (effectActive) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (hasSources && PlayerButton.QUALITY !in hiddenButtons) {
                                PillButton(
                                    icon = Icons.Outlined.HighQuality,
                                    label =
                                        qualityLabel?.takeIf { it.isNotBlank() } ?: AppStrings.get(
                                            R.string.str_quality,
                                        ),
                                ) {
                                    visible = false
                                    onSources()
                                }
                            }
                            if (PlayerButton.RESIZE !in hiddenButtons) {
                                PillButton(Icons.Outlined.AspectRatio, resize.label) {
                                    val n = resize.next()
                                    onResize(n)
                                    showHint(n.label)
                                    poke++
                                }
                            }
                            if (PlayerButton.SPEED !in hiddenButtons) {
                                PillButton(
                                    icon = Icons.Outlined.Speed,
                                    label = speedLabel(speed),
                                    active = speed != 1f,
                                ) {
                                    visible = false
                                    onOpenSpeed()
                                }
                            }
                            if (hasEpisodes && PlayerButton.EPISODES !in hiddenButtons) {
                                PillButton(Icons.Outlined.VideoLibrary, AppStrings.get(R.string.str_episode)) {
                                    visible = false
                                    onEpisodes()
                                }
                            }
                        }
                    }
                }

                if (compact) {
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OverlayButton(
                            onClick = {
                                seekBy(-SEEK_STEP_MS)
                                poke++
                            },
                            size = 42.dp,
                        ) {
                            Icon(
                                Icons.Outlined.Replay10,
                                contentDescription = AppStrings.get(R.string.str_rewind_10_seconds),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        OverlayButton(
                            onClick = {
                                togglePlay()
                                poke++
                            },
                            size = 54.dp,
                        ) {
                            if (buffering) {
                                LoadingIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            } else {
                                Icon(
                                    imageVector =
                                        when {
                                            ended -> Icons.Outlined.Replay
                                            playWhenReady -> Icons.Outlined.Pause
                                            else -> Icons.Outlined.PlayArrow
                                        },
                                    contentDescription = AppStrings.get(R.string.str_play_or_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        OverlayButton(
                            onClick = {
                                seekBy(SEEK_STEP_MS)
                                poke++
                            },
                            size = 42.dp,
                        ) {
                            Icon(
                                Icons.Outlined.Forward10,
                                contentDescription = AppStrings.get(R.string.str_forward_10_seconds),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                } else if (buffering) {
                    LoadingIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(44.dp),
                    )
                }

                if (compact) {
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val currentStr =
                                if (invertDuration) {
                                    "-" + formatTime((dur - (scrubPos ?: pos)).coerceAtLeast(0))
                                } else {
                                    formatTime(scrubPos ?: pos)
                                }
                            val totalStr = formatTime(dur)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = PlayerGlassFill,
                                border = PlayerGlassBorder,
                            ) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                            append(currentStr)
                                        }
                                        if (dur > 0) {
                                            withStyle(SpanStyle(color = Color(0xB3FFFFFF))) {
                                                append(" / $totalStr")
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            OverlayButton(
                                onClick = {
                                    onToggleFullscreen()
                                    poke++
                                },
                                size = 38.dp,
                            ) {
                                Icon(
                                    Icons.Outlined.Fullscreen,
                                    contentDescription = AppStrings.get(R.string.str_fullscreen),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        SeekBar(
                            position = pos,
                            buffered = buffered,
                            duration = dur,
                            onScrub = { scrubPos = it },
                            onSeek = { t ->
                                seekToPosition(t)
                                poke++
                            },
                            edgeToEdge = true,
                            stamps = stamps,
                            isPlaying = isPlaying && !reduceMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f)),
                                ),
                            ).displayCutoutPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        val animeName = title.substringBeforeLast(" - Ep ", title)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!posterUrl.isNullOrBlank()) {
                                Poster(
                                    url = posterUrl,
                                    modifier = Modifier.size(width = 44.dp, height = 60.dp),
                                    radius = 10.dp,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = AppStrings.get(R.string.str_now_playing),
                                    style = MaterialTheme.typography.labelSmall.copy(shadow = PlayerTextShadow),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                                if (!epIndex.isNullOrBlank()) {
                                    val epHeading =
                                        if (!epTitle.isNullOrBlank()) {
                                            AppStrings.get(R.string.nobar_episode_label, epIndex) + " · " + epTitle
                                        } else {
                                            AppStrings.get(R.string.nobar_episode_label, epIndex)
                                        }
                                    Text(
                                        text = epHeading,
                                        style = MaterialTheme.typography.titleLarge.copy(shadow = PlayerTextShadow),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = animeName,
                                        style = MaterialTheme.typography.bodyMedium.copy(shadow = PlayerTextShadow),
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    Text(
                                        text = animeName,
                                        style = MaterialTheme.typography.titleLarge.copy(shadow = PlayerTextShadow),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (!nextEpLabel.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = nextEpLabel,
                                style = MaterialTheme.typography.labelSmall.copy(shadow = PlayerTextShadow),
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (invertDuration) {
                                    "-" + formatTime((dur - (scrubPos ?: pos)).coerceAtLeast(0))
                                } else {
                                    formatTime(scrubPos ?: pos)
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(shadow = PlayerTextShadow),
                            )
                            SeekBar(
                                position = pos,
                                buffered = buffered,
                                duration = dur,
                                onScrub = { scrubPos = it },
                                onSeek = { t ->
                                    seekToPosition(t)
                                    poke++
                                },
                                stamps = stamps,
                                isPlaying = isPlaying && !reduceMotion,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            )
                            Text(
                                if (invertDuration) {
                                    formatTime(scrubPos ?: pos)
                                } else {
                                    "-" + formatTime((dur - (scrubPos ?: pos)).coerceAtLeast(0))
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(shadow = PlayerTextShadow),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OverlayButton(
                                onClick = {
                                    onPrev()
                                    poke++
                                },
                                size = 38.dp,
                                enabled = hasPrev,
                            ) {
                                Icon(
                                    Icons.Outlined.SkipPrevious,
                                    contentDescription = AppStrings.get(R.string.str_previous_episode),
                                    tint = Color.White.copy(alpha = if (hasPrev) 1f else 0.35f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            OverlayButton(
                                onClick = {
                                    seekBy(-SEEK_STEP_MS)
                                    poke++
                                },
                                size = 38.dp,
                            ) {
                                Icon(
                                    Icons.Outlined.Replay10,
                                    contentDescription = AppStrings.get(R.string.str_rewind_10_seconds),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            OverlayButton(
                                onClick = {
                                    togglePlay()
                                    poke++
                                },
                                size = 38.dp,
                            ) {
                                Icon(
                                    imageVector =
                                        when {
                                            ended -> Icons.Outlined.Replay
                                            playWhenReady -> Icons.Outlined.Pause
                                            else -> Icons.Outlined.PlayArrow
                                        },
                                    contentDescription = AppStrings.get(R.string.str_play_or_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            OverlayButton(
                                onClick = {
                                    seekBy(SEEK_STEP_MS)
                                    poke++
                                },
                                size = 38.dp,
                            ) {
                                Icon(
                                    Icons.Outlined.Forward10,
                                    contentDescription = AppStrings.get(R.string.str_forward_10_seconds),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            OverlayButton(
                                onClick = {
                                    onNext()
                                    poke++
                                },
                                size = 38.dp,
                                enabled = hasNext,
                            ) {
                                Icon(
                                    Icons.Outlined.SkipNext,
                                    contentDescription = AppStrings.get(R.string.str_next_episode),
                                    tint = Color.White.copy(alpha = if (hasNext) 1f else 0.35f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            if (opVisible) {
                                PillButton(
                                    Icons.Outlined.FastForward,
                                    AppStrings.get(R.string.str_skip_op),
                                ) { skipOp() }
                            }
                        }
                    }
                }
            }
        }

        val skipTargetBottom = if (visible) (if (compact) 52.dp else 96.dp) else 20.dp
        val skipBottomPad by animateDpAsState(
            targetValue = skipTargetBottom,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
            label = "skipPillBottom",
        )
        val stamp = activeStamp
        if (stamp != null && !locked && !shouldAutoSkipActive) {
            val skipId = stamp.skipId
            val stampVote = skipId?.let { votedStamps[it] }
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .then(if (compact) Modifier else Modifier.safeDrawingPadding())
                    .padding(end = 16.dp, bottom = skipBottomPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (skipId != null && onVoteStamp != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PlayerGlassHudFill,
                        border = PlayerGlassBorder,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.ThumbUp,
                                contentDescription = AppStrings.get(R.string.str_upvote_skip),
                                tint = if (stampVote == true) MaterialTheme.colorScheme.primary else Color.White,
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable(
                                            onClick = hapticClick {
                                                if (stampVote != true) {
                                                    votedStamps = votedStamps + (skipId to true)
                                                    onVoteStamp(stamp, true)
                                                }
                                            },
                                        ).padding(6.dp)
                                        .size(16.dp),
                            )
                            Icon(
                                Icons.Outlined.ThumbDown,
                                contentDescription = AppStrings.get(R.string.str_downvote_skip),
                                tint = if (stampVote == false) MaterialTheme.colorScheme.error else Color.White,
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable(
                                            onClick = hapticClick {
                                                if (stampVote != false) {
                                                    votedStamps = votedStamps + (skipId to false)
                                                    onVoteStamp(stamp, false)
                                                    dismissedStamp = stamp
                                                }
                                            },
                                        ).padding(6.dp)
                                        .size(16.dp),
                            )
                        }
                    }
                }
                val skipInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick =
                        hapticClick {
                            seekToPosition(stamp.endMs)
                            dismissedStamp = stamp
                        },
                    shape = RoundedCornerShape(50),
                    color = PlayerGlassHudFill,
                    border = PlayerGlassBorder,
                    interactionSource = skipInteraction,
                    modifier = Modifier.glassPress(interactionSource = skipInteraction),
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.FastForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stamp.type.label, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (seekAcc != 0) {
            val forward = seekAcc > 0
            Surface(
                modifier =
                    Modifier
                        .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = if (compact) 36.dp else 56.dp),
                shape = CircleShape,
                color = PlayerGlassFill,
                border = PlayerGlassBorder,
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (forward) Icons.Outlined.Forward10 else Icons.Outlined.Replay10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 28.dp else 32.dp),
                    )
                    Text(
                        AppStrings.get(R.string.fmt_sec, abs(seekAcc)),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        swipeSeek?.let { target ->
            val delta = (target - pos) / 1000
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(16.dp),
                color = PlayerGlassHudFill,
                border = PlayerGlassBorder,
            ) {
                Text(
                    text =
                        formatTime(target) + "  (" + (if (delta >= 0) "+" else "") + delta +
                            AppStrings.get(R.string.str_sec_paren_suffix),
                    color = Color.White,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }

        if (side != 0) {
            val controllingBrightness = if (swapVolBright) side == 2 else side == 1
            val level = if (controllingBrightness) brightness else volume
            val shownSide = if (swapIndicator) 3 - side else side
            Surface(
                modifier =
                    Modifier
                        .align(if (shownSide == 1) Alignment.CenterStart else Alignment.CenterEnd)
                        .safeDrawingPadding()
                        .padding(horizontal = 32.dp),
                shape = RoundedCornerShape(20.dp),
                color = PlayerGlassHudFill,
                border = PlayerGlassBorder,
            ) {
                Column(
                    Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        if (controllingBrightness) Icons.Outlined.BrightnessMedium else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Box(
                        Modifier
                            .width(6.dp)
                            .height(if (compact) 70.dp else 140.dp)
                            .clip(CircleShape)
                            .background(Color(0x40FFFFFF)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(Modifier.fillMaxHeight(level.coerceAtMost(1f)).width(6.dp).background(Color.White))
                        if (!controllingBrightness && level > 1f) {
                            Box(
                                Modifier
                                    .fillMaxHeight((level - 1f).coerceIn(0f, 1f))
                                    .width(6.dp)
                                    .background(if (boostFailed) Color(0xFFE53935) else Color(0xFFFF9800)),
                            )
                        }
                    }
                    Text(
                        when {
                            PlayerPrefs.displayVolPer.value || (!controllingBrightness && level > 1f) ->
                                "${(level * 100).roundToInt()}%"
                            controllingBrightness -> "${(level * 255).roundToInt()}"
                            else -> "${(
                                level * (
                                    runCatching {
                                        audio.getStreamMaxVolume(
                                            android.media.AudioManager.STREAM_MUSIC,
                                        )
                                    }.getOrDefault(15)
                                )
                            ).roundToInt()}"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        val topHint =
            when {
                holding -> AppStrings.get(R.string.fmt_speeding_up, speedLabel(HOLD_SPEED))
                else -> hint
            }
        if (topHint != null) {
            val hintTopPad =
                if (controlsShown) {
                    if (compact) 54.dp else 64.dp
                } else {
                    if (compact) 10.dp else 16.dp
                }
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .then(if (compact) Modifier else Modifier.safeDrawingPadding())
                        .padding(top = hintTopPad),
                shape = RoundedCornerShape(24.dp),
                color = PlayerGlassHudFill,
                border = PlayerGlassBorder,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (holding) {
                        Icon(
                            Icons.Outlined.FastForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(topHint, color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        AnimatedVisibility(
            visible = locked && lockIconVisible,
            modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp),
        ) {
            OverlayButton({ onLockedChange(false) }) {
                Icon(Icons.Outlined.Lock, contentDescription = AppStrings.get(R.string.str_unlock), tint = Color.White)
            }
        }
    }
}

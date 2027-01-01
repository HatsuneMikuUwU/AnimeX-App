@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.AniSkip
import com.uwu.animex.data.api.AniSkipActionResult
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.SimilarMovie
import com.uwu.animex.data.api.SimilarRepo
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.PlayerOrientation
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.local.ThemeMode
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Server
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberAutoTranslatedText
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberAppDarkTheme
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.viewmodel.DiscussionScope
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import com.uwu.animex.ui.viewmodel.PlayerViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.HeadphonesRound
import io.github.wolfeleo2.solaricons.lineduotone.HighQuality
import io.github.wolfeleo2.solaricons.lineduotone.MagicWand3
import io.github.wolfeleo2.solaricons.lineduotone.MoonSleep
import io.github.wolfeleo2.solaricons.lineduotone.MusicNote
import io.github.wolfeleo2.solaricons.lineduotone.SpeedometerMiddle
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor

@Composable
fun PlayerScreen(
    epId: String,
    title: String,
    movieId: String? = null,
    epIndex: String? = null,
    startAtMs: Long? = null,
    directServers: List<Server> = emptyList(),
    initialServerIndex: Int = 0,
    directPlaylist: List<DirectMediaItem> = emptyList(),
    directPlaylistIndex: Int = 0,
    onBack: () -> Unit,
    onOpenAnime: (String) -> Unit = {},
    onNeedLogin: () -> Unit = {},
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    requestNonce: Long = 0L,
    expanded: Boolean = true,
    miniBottomClearance: Dp = 16.dp,
    miniBackdrop: LayerBackdrop? = null,
    onMinimize: (() -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.factory(epId), key = "player"),
) {
    val supportsMiniPlayer = onMinimize != null && onExpand != null

    var curEpId by rememberSaveable(requestNonce, epId) { mutableStateOf(epId) }
    var curTitle by rememberSaveable(requestNonce, epId) { mutableStateOf(title) }
    var curMovieId by rememberSaveable(requestNonce, movieId) { mutableStateOf(movieId) }
    var curIndex by rememberSaveable(requestNonce, epId) { mutableStateOf(epIndex.toEpisodeIndex()) }
    var initialPositionMs by rememberSaveable(requestNonce, epId) { mutableStateOf(startAtMs) }
    var curUploadDate by remember(requestNonce) { mutableStateOf<String?>(null) }

    var nextEp by remember { mutableStateOf<Episode?>(null) }
    var prevEp by remember { mutableStateOf<Episode?>(null) }
    var showNext by remember { mutableStateOf(false) }
    var showPrev by remember { mutableStateOf(false) }

    val skipFiller by PlayerPrefs.skipFiller.collectAsStateWithLifecycle()
    val episodeFlags by viewModel.episodeFlags.collectAsStateWithLifecycle()
    var nextCanonEp by remember(curEpId) { mutableStateOf<Episode?>(null) }
    var skipFillerDismissed by remember(curEpId) { mutableStateOf(false) }
    val aniZip by viewModel.aniZip.collectAsStateWithLifecycle()
    val rawCurEpTitle =
        curIndex?.trim()?.toIntOrNull()?.let { epNum ->
            aniZip
                ?.episodes
                ?.get(epNum)
                ?.title
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }
    val translatedCurEpTitle = rememberAutoTranslatedText(rawCurEpTitle, debounceMs = 0L)
    val rawNextEpTitle =
        nextEp?.let { nxt ->
            nxt.index?.trim()?.toIntOrNull()?.let { epNum ->
                aniZip
                    ?.episodes
                    ?.get(epNum)
                    ?.title
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            } ?: nxt.title?.trim()?.takeIf { it.isNotBlank() }
        }
    val translatedNextEpTitle = rememberAutoTranslatedText(rawNextEpTitle, debounceMs = 150L)
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val artworkOverride = curMovieId?.trim()?.takeIf { it.isNotEmpty() }?.let { artworkOverrides[it] }
    LaunchedEffect(curMovieId) {
        viewModel.loadAniZip(curMovieId)
        viewModel.loadEpisodeFlags(curMovieId)
    }

    var nextLookup by remember { mutableStateOf<Api.NextEpisodeLookup>(Api.NextEpisodeLookup.Unknown) }
    LaunchedEffect(curEpId, curMovieId, curIndex, skipFiller, episodeFlags) {
        nextEp = null
        nextCanonEp = null
        nextLookup = Api.NextEpisodeLookup.Unknown
        val mId = curMovieId
        if (mId != null && curIndex != null) {
            nextLookup =
                runSuspendCatching {
                    Api.lookupNextEpisode(mId, curIndex, requireServers = false)
                }.getOrDefault(Api.NextEpisodeLookup.Unknown)

            var candidate =
                when (val lookup = nextLookup) {
                    is Api.NextEpisodeLookup.Exists -> lookup.episode
                    is Api.NextEpisodeLookup.NoNext -> null
                    is Api.NextEpisodeLookup.Unknown -> runSuspendCatching {
                        Api.nextEpisode(
                            mId,
                            curIndex,
                        )
                    }.getOrNull()
                }

            val curIsFiller = episodeFlags.isFiller(curIndex?.trim()?.toIntOrNull())
            if ((skipFiller || curIsFiller) && candidate != null && episodeFlags.filler.isNotEmpty()) {
                var canon = candidate
                var hops = 0
                while (canon != null && episodeFlags.isFiller(canon.index?.trim()?.toIntOrNull()) && hops < 100) {
                    val nextAfter = runSuspendCatching { Api.nextEpisode(mId, canon.index) }.getOrNull()
                    if (nextAfter == null || nextAfter.id == canon.id) {
                        canon = null
                        break
                    }
                    canon = nextAfter
                    hops++
                }
                if (curIsFiller) {
                    nextCanonEp = canon
                }
                if (skipFiller) {
                    candidate = canon
                    nextLookup =
                        if (canon != null) Api.NextEpisodeLookup.Exists(canon) else Api.NextEpisodeLookup.NoNext
                }
            }
            nextEp = candidate
        }
        showNext = nextEp != null

        if (mId != null && curUploadDate.isNullOrBlank()) {
            curUploadDate =
                runSuspendCatching {
                    Api
                        .episodes(mId)
                        .firstOrNull { it.id == curEpId }
                        ?.key_time
                        ?.takeIf { it.isNotBlank() }
                }.getOrNull()
        }
    }
    LaunchedEffect(curEpId, curMovieId, curIndex) {
        prevEp = null
        val mId = curMovieId
        if (mId != null && curIndex != null) {
            prevEp = runSuspendCatching { Api.previousEpisode(mId, curIndex) }.getOrNull()
        }
        showPrev = prevEp != null
    }

    val finishedEps = remember { mutableStateOf<Set<String>>(emptySet()) }
    val applyResume: (Boolean) -> Unit = { done ->
        History.applyContinueWatching(
            movieId = curMovieId,
            isDone = done,
            nextLookup = nextLookup,
        )
    }
    val switchTo: (Episode, Boolean) -> Unit = sw@{ ep, markDone ->
        val id = ep.id ?: return@sw
        if (id == curEpId) return@sw
        if (markDone) {
            finishedEps.value = finishedEps.value + curEpId
            Progress.markDone(curEpId)

            if (nextLookup is Api.NextEpisodeLookup.NoNext) {
                curMovieId?.let(History::remove)
            }
        }
        History.stage(Movie(id = curMovieId), ep.index, id)
        nextEp = null
        prevEp = null
        showNext = false
        showPrev = false
        val baseTitle = curTitle.substringBeforeLast(" - Ep ", curTitle)
        curTitle = "$baseTitle - Ep ${ep.index.orEmpty()}"
        curIndex = ep.index
        curEpId = id
        initialPositionMs = null
        curUploadDate = ep.key_time?.takeIf { it.isNotBlank() }
        MiniPlayerController.syncMetadata(
            epId = id,
            episodeTitle =
                ep.title?.takeIf { it.isNotBlank() }?.let { "Ep ${ep.index.orEmpty()} • $it" }
                    ?: "Episode ${ep.index.orEmpty()}",
            animeTitle = baseTitle,
            epIndex = ep.index,
            poster = MiniPlayerController.currentPoster,
        )
    }
    val goPrev: () -> Unit = prev@{
        val ep = prevEp ?: return@prev
        switchTo(ep, false)
    }
    val goNext: () -> Unit = next@{
        val ep = nextEp ?: return@next
        switchTo(ep, true)
    }

    LaunchedEffect(curEpId, nextLookup) {
        if (nextLookup !is Api.NextEpisodeLookup.Unknown && Progress.isDone(curEpId)) {
            applyResume(true)
        }
    }
    var showEndSuggestions by remember(curEpId) { mutableStateOf(false) }
    var similar by remember(curMovieId) { mutableStateOf<List<SimilarMovie>>(emptyList()) }
    var similarLoading by remember(curMovieId) { mutableStateOf(false) }
    LaunchedEffect(showEndSuggestions, curMovieId) {
        val mId = curMovieId
        if (!showEndSuggestions || mId == null || similar.isNotEmpty()) return@LaunchedEffect
        similarLoading = true
        similar = runCatching { SimilarRepo.loadById(mId) }.getOrDefault(emptyList())
        similarLoading = false
    }

    val activeEpId = curEpId
    val activeTitle = curTitle
    val isDirectMode = directServers.isNotEmpty() && activeEpId == epId
    val hasDirectPrev = isDirectMode && directPlaylistIndex > 0
    val hasDirectNext = isDirectMode && directPlaylistIndex in 0 until directPlaylist.lastIndex
    val nextDirectItem = if (hasDirectNext) directPlaylist[directPlaylistIndex + 1] else null

    var autoNext by remember(curEpId) { mutableStateOf<Int?>(null) }
    val counting = autoNext != null
    LaunchedEffect(counting, curEpId) {
        if (!counting) return@LaunchedEffect
        repeat(AUTO_NEXT_SECONDS) {
            delay(1_000)
            autoNext = AUTO_NEXT_SECONDS - it - 1
        }
        autoNext = null
        if (isDirectMode) {
            if (hasDirectNext) {
                MiniPlayerController.selectDirectPlaylistIndex(
                    directPlaylistIndex + 1,
                    if (PlayerPrefs.themeAudioOnly.value) "animethemes-audio" else "animethemes-video",
                )
            }
        } else {
            goNext()
        }
    }
    LaunchedEffect(activeEpId, isDirectMode) {
        if (!isDirectMode) {
            viewModel.loadServers(activeEpId, force = false)
        }
    }
    val rawState by viewModel.servers.collectAsStateWithLifecycle()
    val serversEpId by viewModel.serversEpId.collectAsStateWithLifecycle()
    val state: UiState<List<Server>> =
        when {
            isDirectMode -> UiState.Ready(directServers)
            serversEpId == activeEpId -> rawState
            else -> UiState.Loading
        }
    val servers: List<Server> =
        when (val s = state) {
            is UiState.Ready -> s.value
            else -> emptyList()
        }
    val commentsViewModel: DiscussionViewModel =
        viewModel(
            factory = DiscussionViewModel.factory(activeEpId, DiscussionScope.Episode),
            key = "ep-comments:$activeEpId",
        )
    val ctx = LocalContext.current
    val activity = ctx.findActivity()
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val animScope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message -> snackbar.show(snackScope, message) }

    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val appDarkTheme = rememberAppDarkTheme(appearance.mode)

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val inPip by PipHelper.inPip.collectAsStateWithLifecycle()
    val fullscreen = expanded && (isLandscape || inPip)
    val awaitingDirectLandscape = isDirectMode && expanded && !isLandscape && !inPip
    val orientationPref by PlayerPrefs.defaultOrientation.collectAsStateWithLifecycle()
    val miniFloating by PlayerPrefs.miniPlayerFloating.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    var manualLock by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(inPip) {
        if (inPip && !expanded) {
            onExpand?.invoke()
        }
    }

    DisposableEffect(activity, expanded, isDirectMode, orientationPref, inPip) {
        if (isDirectMode) {
            if (expanded && !inPip) {
                val target =
                    if (orientationPref == PlayerOrientation.ReverseLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                manualLock = target
                activity?.requestedOrientation = target
                setFullscreen(activity, PlayerPrefs.playerFullscreen.value)
            } else {
                manualLock = null
                applyPlayerOrientation(activity, false)
                setFullscreen(activity, false)
            }
        }
        onDispose {}
    }

    LaunchedEffect(orientationPref, manualLock, expanded, isDirectMode) {
        if (isDirectMode) return@LaunchedEffect
        if (!expanded) {
            manualLock = null
            applyPlayerOrientation(activity, false)
        } else if (manualLock == null) {
            applyPlayerOrientation(activity, true)
        }
    }

    fun enterFullscreen() {
        val target =
            if (orientationPref == PlayerOrientation.ReverseLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        manualLock = target
        activity?.requestedOrientation = target
    }

    fun exitFullscreen() {
        manualLock = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

    fun toggleFullscreen() {
        if (fullscreen) exitFullscreen() else enterFullscreen()
    }

    DisposableEffect(manualLock, expanded, isDirectMode) {
        val lock = if (expanded) manualLock else null
        val autoRotate =
            runCatching {
                Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            }.getOrDefault(false)
        if (isDirectMode || lock == null || !autoRotate) {
            onDispose {}
        } else {
            val wantLandscape = lock != ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            val listener =
                object : OrientationEventListener(ctx) {
                    override fun onOrientationChanged(orientation: Int) {
                        if (orientation == OrientationEventListener.ORIENTATION_UNKNOWN) return
                        val landscape = orientation in 60..120 || orientation in 240..300
                        val portrait = orientation <= 30 || orientation >= 330 || orientation in 150..210
                        if ((wantLandscape && landscape) || (!wantLandscape && portrait)) {
                            manualLock = null
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                }
            if (listener.canDetectOrientation()) listener.enable()
            onDispose { listener.disable() }
        }
    }

    LaunchedEffect(expanded, appDarkTheme) {
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        val lightBars = if (expanded) false else !appDarkTheme
        controller?.isAppearanceLightStatusBars = lightBars
        controller?.isAppearanceLightNavigationBars = lightBars
        if (!expanded) {
            setFullscreen(activity, false)
            activity?.window?.let { w ->
                w.attributes =
                    w.attributes.apply {
                        screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
            }
        }
    }

    DisposableEffect(Unit) {
        PipHelper.playerActive = true
        PipHelper.isPlaying = false
        PipHelper.updateParams(activity)
        onDispose {
            val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
            val sysNight =
                (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            val isDark = when (Appearance.settings.value.mode) {
                ThemeMode.SYSTEM -> sysNight
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            controller?.isAppearanceLightStatusBars = !isDark
            controller?.isAppearanceLightNavigationBars = !isDark
            activity?.window?.let { w ->
                w.attributes =
                    w.attributes.apply {
                        screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
            }
            PipHelper.onPlayerDisposed(activity)
            setFullscreen(activity, false)
            applyPlayerOrientation(activity, false)
        }
    }

    LaunchedEffect(fullscreen) {
        setFullscreen(activity, fullscreen && PlayerPrefs.playerFullscreen.value)
    }

    var sel by rememberSaveable(requestNonce, activeEpId) {
        mutableIntStateOf(
            if (isDirectMode) initialServerIndex.coerceIn(0, (directServers.size - 1).coerceAtLeast(0)) else -1,
        )
    }
    var failedSel by remember(requestNonce, activeEpId) { mutableStateOf(setOf<Int>()) }
    var streamError by remember(requestNonce, activeEpId) { mutableStateOf<String?>(null) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var showEpisodes by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }
    var showVideoEffect by rememberSaveable { mutableStateOf(false) }
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val ambientGlowEnabled by PlayerPrefs.ambientGlow.collectAsStateWithLifecycle()
    val ambientGlowIntensity by PlayerPrefs.ambientGlowIntensity.collectAsStateWithLifecycle()
    var ambientFrame by remember(activeEpId) { mutableStateOf<AmbientGlowFrame?>(null) }
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    var showComments by rememberSaveable { mutableStateOf(false) }
    var showDescription by rememberSaveable { mutableStateOf(false) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var resize by rememberSaveable { mutableStateOf(PlayerResize.Fit) }

    var speed by rememberSaveable {
        mutableStateOf(
            if (PlaybackSessions.episodeId == activeEpId) {
                runCatching {
                    PlaybackSessions.current
                        ?.player
                        ?.playbackParameters
                        ?.speed
                }.getOrNull() ?: 1f
            } else {
                1f
            },
        )
    }
    var sleepDeadlineMs by rememberSaveable { mutableStateOf(0L) }
    var sleepAfterEpisode by rememberSaveable { mutableStateOf(false) }
    var sleepNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(showSleep, sleepDeadlineMs) {
        while (showSleep || sleepDeadlineMs > 0L) {
            sleepNow = SystemClock.elapsedRealtime()
            delay(SLEEP_TICK_MS)
        }
    }
    LaunchedEffect(curEpId) {
        showComments = false
        showDescription = false
    }
    LaunchedEffect(fullscreen, expanded) {
        if (!fullscreen) showEpisodes = false
        if (!expanded) {
            showComments = false
            showDescription = false
            showDialog = false
            showSpeed = false
            showSleep = false
            showVideoEffect = false
            locked = false
        }
    }
    LaunchedEffect(fullscreen) { if (!fullscreen) locked = false }
    LaunchedEffect(fullscreen) { if (fullscreen) PipHelper.updateSourceRect(activity, null) }

    var playerRef by remember { mutableStateOf<Player?>(null) }

    PlayerRefreshRateEffect(
        playerRef = playerRef,
        expanded = expanded,
        fullscreen = fullscreen,
    )

    PlayerDiscordRpcEffect(
        playerRef = playerRef,
        activeTitle = activeTitle,
        curIndex = curIndex,
        aniZip = aniZip,
        artworkOverride = artworkOverride,
        isDirectMode = isDirectMode,
        directItem = if (isDirectMode) directPlaylist.getOrNull(directPlaylistIndex) else null,
        isAudioOnly = isDirectMode && servers.getOrNull(sel)?.id == "animethemes-audio",
    )

    val miniSnapshot = rememberMiniPlayerSnapshot(playerRef = playerRef, expanded = expanded)

    val activeServerId =
        servers
            .getOrNull(sel)
            ?.id
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    PlayerServerUsageReportEffect(
        playerRef = playerRef,
        activeEpId = activeEpId,
        activeServerId = if (isDirectMode) null else activeServerId,
    )

    fun toggleMiniPlayback() {
        val p = playerRef ?: PlaybackSessions.current?.player ?: return
        when {
            p.playbackState == Player.STATE_ENDED -> {
                p.seekTo(0)
                p.play()
            }
            p.playWhenReady -> p.pause()
            else -> p.play()
        }
    }

    val chipExternalLauncher =
        rememberExternalLauncher { data ->
            ExternalPlayer.record(activeEpId, data)?.let { r ->
                playerRef?.seekTo(if (r.completed) r.durationMs else r.positionMs)
                if (r.crossedDone) applyResume(true)
            }
        }

    fun preferredIndex(servers: List<Server>): Int {
        val preferred = PlayerPrefs.quality
        if (preferred <= 0) return 0
        return servers
            .withIndex()
            .filter { it.value.isDirect && it.value.qualityValue > 0 && !it.value.link.isNullOrBlank() }
            .minWithOrNull(
                compareBy<IndexedValue<Server>>({ abs(it.value.qualityValue - preferred) }, { it.value.qualityValue }),
            )?.index ?: 0
    }

    fun resolveSel(servers: List<Server>): Int {
        if (sel >= 0) return sel.coerceIn(0, servers.lastIndex)
        if (isDirectMode) return initialServerIndex.coerceIn(0, servers.lastIndex)

        val activeUrl = if (PlaybackSessions.episodeId == activeEpId) PlaybackSessions.streamUrl else null
        val activeIdx = activeUrl?.let { u -> servers.indexOfFirst { it.link == u } }?.takeIf { it >= 0 }
        return activeIdx ?: preferredIndex(servers)
    }

    val openComment: () -> Unit = { showComments = true }

    fun retryServers() {
        failedSel = emptySet()
        streamError = null
        sel = -1
        viewModel.refreshServers()
    }

    fun tryNextServer(
        servers: List<Server>,
        fromIdx: Int,
        reason: String?,
    ) {
        failedSel = failedSel + fromIdx
        val next =
            servers.indices.firstOrNull { i ->
                i !in failedSel && !servers[i].link.isNullOrBlank()
            }
        if (next != null) {
            streamError = null
            sel = next
        } else {
            streamError = reason ?: AppStrings.get(R.string.str_all_servers_failed_to_play)
        }
    }

    val currentServer: Server? = if (servers.isEmpty()) null else servers[resolveSel(servers)]
    val cs = MaterialTheme.colorScheme

    val closeCompletely: () -> Unit = {
        val _ = runCatching { playerRef?.pause() }
        onBack()
    }
    val minimizeOrClose: () -> Unit = {
        if (supportsMiniPlayer) {
            onMinimize()
        } else {
            closeCompletely()
        }
    }
    val topBarBackOrMinimize: () -> Unit = {
        when {
            isDirectMode -> minimizeOrClose()
            fullscreen -> exitFullscreen()
            else -> minimizeOrClose()
        }
    }

    BackHandler(enabled = expanded) {
        when {
            showSpeed -> showSpeed = false
            showSleep -> showSleep = false
            showVideoEffect -> showVideoEffect = false
            showDialog -> showDialog = false
            showEpisodes -> showEpisodes = false
            showComments -> showComments = false
            showDescription -> showDescription = false
            isDirectMode -> minimizeOrClose()
            fullscreen -> exitFullscreen()
            else -> minimizeOrClose()
        }
    }

    val pickServer: (Int) -> Unit = { index ->
        streamError = null
        failedSel = failedSel - index
        sel = index
        if (isDirectMode) {
            when (servers.getOrNull(index)?.id) {
                "animethemes-audio" -> PlayerPrefs.setThemeAudioOnly(true)
                "animethemes-video" -> PlayerPrefs.setThemeAudioOnly(false)
            }
        } else {
            servers.getOrNull(index)?.let { picked ->
                if (picked.isDirect && picked.qualityValue > 0) {
                    PlayerPrefs.setQuality(picked.qualityValue)
                }
            }
        }
        showDialog = false
    }

    val openExternalCurrent: () -> Unit = {
        val link = currentServer?.takeIf { it.isDirect }?.link.orEmpty()
        if (link.isBlank()) {
            showMessage(AppStrings.get(R.string.str_source_not_ready_yet))
        } else {
            playerRef?.pause()
            ExternalPlayer.open(ctx, chipExternalLauncher, activeEpId, link, activeTitle, showMessage)
        }
    }

    val qualityChipLabel = currentServer?.quality?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_quality)
    val sleepChipLabel = sleepButtonLabel(sleepDeadlineMs, sleepNow, sleepAfterEpisode)
    val sleepActive = sleepDeadlineMs > 0L || sleepAfterEpisode

    val chips =
        buildList {
            add(
                WatchChip(
                    icon = SolarIcons.LineDuotone.HighQuality.imageVector,
                    label = qualityChipLabel,
                    menu = {
                        QualityGlassMenu(
                            expanded = showDialog && servers.isNotEmpty() && !fullscreen && expanded,
                            servers = servers,
                            selected = resolveSel(servers),
                            onDismiss = { showDialog = false },
                            onSelect = pickServer,
                        )
                    },
                ) {
                    if (servers.size > 1) {
                        showDialog = true
                    } else {
                        showMessage(AppStrings.get(R.string.str_no_other_qualities_available_yet))
                    }
                },
            )
            add(
                WatchChip(
                    icon = SolarIcons.LineDuotone.SpeedometerMiddle.imageVector,
                    label = speedLabel(speed),
                    highlighted = speed != 1f,
                    menu = {
                        SpeedGlassMenu(
                            expanded = showSpeed && !fullscreen && expanded,
                            speed = speed,
                            onDismiss = { showSpeed = false },
                        ) { s ->
                            showSpeed = false
                            speed = s
                        }
                    },
                ) { showSpeed = true },
            )
            add(
                WatchChip(
                    icon = SolarIcons.LineDuotone.MoonSleep.imageVector,
                    label = sleepChipLabel,
                    highlighted = sleepActive,
                    menu = {
                        SleepTimerGlassMenu(
                            expanded = showSleep && !fullscreen && expanded,
                            deadlineMs = sleepDeadlineMs,
                            nowMs = sleepNow,
                            afterEpisode = sleepAfterEpisode,
                            onDismiss = { showSleep = false },
                        ) { choice ->
                            showSleep = false
                            sleepDeadlineMs = choice.deadlineMs
                            sleepAfterEpisode = choice.afterEpisode
                            showMessage(choice.message)
                        }
                    },
                ) { showSleep = true },
            )
            if (VideoEffectsSupported) {
                val effectChipLabel =
                    if (videoEffect == VideoEffectPreset.OFF) {
                        AppStrings.get(R.string.str_video_effects)
                    } else {
                        videoEffect.label
                    }
                add(
                    WatchChip(
                        icon =
                            if (videoEffect == VideoEffectPreset.OFF) {
                                SolarIcons.LineDuotone.MagicWand3.imageVector
                            } else {
                                videoEffect.icon()
                            },
                        label = effectChipLabel,
                        highlighted = videoEffect != VideoEffectPreset.OFF,
                        menu = {
                            VideoEffectGlassMenu(
                                expanded = showVideoEffect && !fullscreen && expanded,
                                selected = videoEffect,
                                onDismiss = { showVideoEffect = false },
                            ) { preset ->
                                PlayerPrefs.setVideoEffect(preset.id)
                                showVideoEffect = false
                            }
                        },
                    ) { showVideoEffect = true },
                )
            }
            add(
                WatchChip(SolarIcons.LineDuotone.SquareShareLine.imageVector, AppStrings.get(R.string.str_external)) {
                    openExternalCurrent()
                },
            )
        }

    val liveUrl: String? =
        if (sel < 0 &&
            streamError == null &&
            !PlayerPrefs.alwaysUseExternal.value &&
            PlaybackSessions.episodeId == activeEpId
        ) {
            val livePlayer = PlaybackSessions.current?.player
            val healthy =
                livePlayer != null &&
                    runCatching {
                        livePlayer.playerError == null && livePlayer.playbackState != Player.STATE_IDLE
                    }.getOrDefault(false)
            if (healthy) PlaybackSessions.streamUrl else null
        } else {
            null
        }

    val expandAnim = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded, isDirectMode) {
        if (expanded && isDirectMode) {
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
    val expandFrac = if (fullscreen) 1f else expandAnim.value.coerceIn(0f, 1f)
    val isMinimizedVisual = expandFrac < 0.55f
    val ambientGlowActive = ambientGlowEnabled && !fullscreen && !isDirectMode && expandFrac > 0.1f

    @Composable
    fun renderExo(
        url: String,
        subtitle: String,
        fromIdx: Int,
        collapseDistPx: Float,
    ) {
        ExoView(
            url = url,
            epId = activeEpId,
            title = activeTitle,
            subtitle = subtitle,
            movieId = curMovieId,
            epIndex = curIndex,
            initialPositionMs = initialPositionMs,
            resize = if (isMinimizedVisual) PlayerResize.Zoom else resize,
            saveHistory = !isDirectMode,
            isFinished = { isDirectMode || activeEpId in finishedEps.value },
            onEnded = {
                if (isDirectMode) {
                    if (sleepAfterEpisode) {
                        sleepAfterEpisode = false
                    } else if (hasDirectNext &&
                        autoNext == null &&
                        PlayerPrefs.autoplayEnabled.value
                    ) {
                        autoNext = AUTO_NEXT_SECONDS
                    }
                    return@ExoView
                }
                Progress.markDone(activeEpId)
                applyResume(true)

                if (sleepAfterEpisode) {
                    sleepAfterEpisode = false
                } else if (nextEp != null &&
                    autoNext == null &&
                    PlayerPrefs.autoplayEnabled.value
                ) {
                    autoNext = AUTO_NEXT_SECONDS
                } else if (nextEp == null &&
                    (nextLookup is Api.NextEpisodeLookup.NoNext || curIndex == null) &&
                    curMovieId != null
                ) {
                    showEndSuggestions = true
                }
            },
            onProgressSaved = { crossedDone ->
                if (crossedDone) applyResume(true)
            },
            ambientGlowActive = ambientGlowActive,
            onAmbientFrameChanged = { ambientFrame = it },
            onStreamError = { err ->
                if (PlayerPrefs.switchOnFailure.value) {
                    tryNextServer(servers, fromIdx, err.toStreamMessage())
                } else {
                    streamError = err.toStreamMessage()
                }
            },
        ) { player ->
            SideEffect { playerRef = player }
            DisposableEffect(player) {
                onDispose { if (playerRef === player) playerRef = null }
            }
            val resolvedPoster =
                artworkOverride?.poster?.takeIf { it.isNotBlank() }
                    ?: MiniPlayerController.currentPoster?.takeIf { it.isNotBlank() }
                    ?: artworkOverride?.cover?.takeIf { it.isNotBlank() }
            if (isDirectMode && servers.getOrNull(fromIdx)?.id == "animethemes-audio") {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!resolvedPoster.isNullOrBlank()) {
                        Poster(
                            url = resolvedPoster,
                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.28f },
                            radius = 0.dp,
                        )
                    }
                    if (!isMinimizedVisual) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement
                                    .spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = SolarIcons.LineDuotone.HeadphonesRound.imageVector,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = AppStrings.get(R.string.str_theme_audio_only),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.MusicNote.imageVector,
                                contentDescription = AppStrings.get(R.string.str_theme_audio_only),
                                tint = Color.White,
                                modifier = Modifier.padding(7.dp).size(18.dp),
                            )
                        }
                    }
                }
            }
            PlayerChrome(
                player = player,
                title = activeTitle,
                subtitle = subtitle,
                locked = locked,
                onLockedChange = { locked = it },
                resize = resize,
                onResize = { resize = it },
                speed = speed,
                onSpeed = { speed = it },
                sleepDeadlineMs = sleepDeadlineMs,
                sleepAfterEpisode = sleepAfterEpisode,
                onSleepTimer = { deadline, afterEp ->
                    sleepDeadlineMs = deadline
                    sleepAfterEpisode = afterEp
                },
                onSleepExpired = { autoNext = null },
                hasNext = if (isDirectMode) hasDirectNext else nextEp != null,
                onNext = {
                    if (isDirectMode) {
                        if (hasDirectNext) {
                            MiniPlayerController.selectDirectPlaylistIndex(
                                directPlaylistIndex + 1,
                                currentServer?.id,
                            )
                        }
                    } else {
                        goNext()
                    }
                },
                hasPrev = if (isDirectMode) hasDirectPrev else prevEp != null,
                onPrev = {
                    if (isDirectMode) {
                        if (hasDirectPrev) {
                            MiniPlayerController.selectDirectPlaylistIndex(
                                directPlaylistIndex - 1,
                                currentServer?.id,
                            )
                        }
                    } else {
                        goPrev()
                    }
                },
                hasSources = servers.size > 1,
                onSources = { showDialog = true },
                hasEpisodes = if (isDirectMode) directPlaylist.isNotEmpty() else curMovieId != null,
                onEpisodes = { showEpisodes = true },
                onBack = topBarBackOrMinimize,
                epId = activeEpId,
                onComment = if (!isDirectMode && animeinAccountEnabled) openComment else null,
                onOpenSpeed = { showSpeed = true },
                onOpenSleep = { showSleep = true },
                onOpenVideoEffect = { showVideoEffect = true },
                compact = !fullscreen,
                minimized = isMinimizedVisual,
                onToggleFullscreen = { toggleFullscreen() },
                onPullDownDelta =
                    if (supportsMiniPlayer && !fullscreen) {
                        { dyPx ->
                            val f = (1f - dyPx / collapseDistPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            animScope.launch { expandAnim.snapTo(f) }
                        }
                    } else {
                        null
                    },
                onPullDownEnd =
                    if (supportsMiniPlayer && !fullscreen) {
                        { shouldMin ->
                            if (shouldMin || expandAnim.value < 0.72f) {
                                onMinimize()
                                animScope.launch {
                                    expandAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            } else {
                                animScope.launch {
                                    expandAnim.animateTo(
                                        1f,
                                        spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                streamUrl = url,
                onMessage = showMessage,
                onProgressSaved = { crossedDone ->
                    if (crossedDone) applyResume(true)
                },
                loadStamps = { durMs ->
                    if (isDirectMode || !PlayerPrefs.aniSkipEnabled.value) {
                        emptyList()
                    } else {
                        val malId = Mal.malIdFor(curMovieId) ?: MalIdLookup.find(curMovieId)
                        val ep = curIndex?.toIntOrNull()
                        if (malId != null && ep != null) {
                            AniSkip.stamps(malId, ep, durMs)
                        } else {
                            emptyList()
                        }
                    }
                },
                onVoteStamp = { stamp, upvote ->
                    val skipId = stamp.skipId ?: return@PlayerChrome
                    snackScope.launch {
                        when (val res = AniSkip.vote(skipId, upvote)) {
                            is AniSkipActionResult.Ok -> showMessage(res.message)
                            is AniSkipActionResult.Error -> showMessage(res.message)
                        }
                    }
                },
                posterUrl =
                    artworkOverride?.poster?.takeIf { it.isNotBlank() }
                        ?: MiniPlayerController.currentPoster?.takeIf { it.isNotBlank() }
                        ?: artworkOverride?.cover?.takeIf { it.isNotBlank() },
                epIndex = curIndex,
                epTitle = translatedCurEpTitle,
                nextEpLabel =
                    if (isDirectMode) {
                        nextDirectItem?.let { AppStrings.get(R.string.nobar_next_up) + " · " + it.label }
                    } else {
                        nextEp?.let { nxt ->
                            val epLbl = nxt.index?.takeIf { it.isNotBlank() }?.let {
                                AppStrings.get(R.string.nobar_episode_label, it)
                            }
                            val nxtTitle = translatedNextEpTitle
                            buildString {
                                append(AppStrings.get(R.string.nobar_next_up))
                                epLbl?.let {
                                    append(" · ")
                                    append(it)
                                }
                                nxtTitle?.takeIf { !it.equals(epLbl, ignoreCase = true) }?.let {
                                    append(" · ")
                                    append(it)
                                }
                            }
                        }
                    },
                qualityLabel = qualityChipLabel,
                directMediaMode = isDirectMode,
            )
        }
    }

    val exoTarget: ExoTarget? =
        when {
            liveUrl != null ->
                ExoTarget(liveUrl, PlaybackSessions.subtitle, servers.indexOfFirst { it.link == liveUrl })
            state is UiState.Ready &&
                servers.isNotEmpty() &&
                streamError == null &&
                !PlayerPrefs.alwaysUseExternal.value -> {
                val i = resolveSel(servers)
                val sv = servers[i]
                if (sv.isDirect) ExoTarget(sv.link.orEmpty(), sv.label(), i) else null
            }
            else -> null
        }

    val density = LocalDensity.current
    val statusBarTop = stableStatusBarTopPadding()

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

        val containerX = if (fullscreen) 0.dp else lerp(miniTargetX, 0.dp, expandFrac)
        val containerY = if (fullscreen) 0.dp else lerp(miniTargetY, 0.dp, expandFrac)
        val containerW = if (fullscreen) screenW else lerp(miniTargetW, screenW, expandFrac)
        val containerH = if (fullscreen) screenH else lerp(miniTargetH, screenH, expandFrac)
        val containerCorner = if (fullscreen) 0.dp else lerp(MiniPlayerCardCorner, 0.dp, expandFrac)
        val containerElevation = if (fullscreen) 0.dp else lerp(12.dp, 0.dp, expandFrac)

        val videoExpandedH = if (fullscreen) screenH else screenW * 9f / 16f
        val videoExpandedY = if (fullscreen) 0.dp else statusBarTop
        val videoMiniX = MiniPlayerVideoInset
        val videoMiniY = MiniPlayerVideoInset
        val videoMiniW = if (miniFloating) FloatingMiniVideoWidth else DockedMiniVideoWidth
        val videoMiniH = if (miniFloating) FloatingMiniVideoHeight else DockedMiniVideoHeight
        val videoMiniCorner = MiniPlayerVideoCorner

        val curVideoX = if (fullscreen) 0.dp else lerp(videoMiniX, 0.dp, expandFrac)
        val curVideoY = if (fullscreen) 0.dp else lerp(videoMiniY, videoExpandedY, expandFrac)
        val curVideoW = if (fullscreen) screenW else lerp(videoMiniW, screenW, expandFrac)
        val curVideoH = if (fullscreen) screenH else lerp(videoMiniH, videoExpandedH, expandFrac)
        val curVideoCorner = if (fullscreen) 0.dp else lerp(videoMiniCorner, 0.dp, expandFrac)

        val dismissFade =
            if (!miniFloating && expandFrac < 0.05f) {
                val dyNorm = (dismissDragY / with(density) { 120.dp.toPx() }).coerceIn(0f, 0.8f)
                val dxNorm = (abs(dismissDragX) / with(density) { 180.dp.toPx() }).coerceIn(0f, 0.8f)
                1f - maxOf(dyNorm, dxNorm)
            } else {
                1f
            }

        if (expandFrac > 0.02f && !fullscreen && !awaitingDirectLandscape) {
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
            !fullscreen && expandFrac < 0.05f && miniGlassStyle != GlassStyle.Flat && miniBackdrop != null
        val miniTonalBtnContainer =
            if (miniGlassActive) cs.onSurface.copy(alpha = 0.12f) else cs.surfaceContainerHighest
        Surface(
            color =
                when {
                    fullscreen -> Color.Black
                    miniGlassActive -> Color.Transparent
                    else -> lerpColor(cs.surfaceContainerHigh, cs.background, expandFrac)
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
                    ).graphicsLayer { alpha = if (awaitingDirectLandscape) 0f else dismissFade },
        ) {
            Box(Modifier.fillMaxSize()) {
                if (!fullscreen && expandFrac > 0.01f) {
                    PlayerAmbientStatusBarBleed(
                        frame = if (ambientGlowActive) ambientFrame else null,
                        intensity = ambientGlowIntensity,
                        expandFrac = expandFrac,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(statusBarTop * expandFrac),
                    )
                }

                if (!isDirectMode && !fullscreen && expandFrac > 0.1f) {
                    val watchTop = videoExpandedY + videoExpandedH
                    val watchHeight = (screenH - watchTop).coerceAtLeast(0.dp)
                    val watchAlpha = ((expandFrac - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    Box(
                        Modifier
                            .offset(y = watchTop)
                            .size(screenW, watchHeight)
                            .graphicsLayer { alpha = watchAlpha },
                    ) {
                        PlayerWatchPage(
                            animeTitle = activeTitle.substringBeforeLast(" - Ep ", activeTitle),
                            movieId = curMovieId,
                            currentEpId = activeEpId,
                            currentIndex = curIndex,
                            uploadDate = curUploadDate,
                            playerViewModel = viewModel,
                            commentsViewModel = commentsViewModel,
                            commentsOpen = showComments && animeinAccountEnabled,
                            onOpenComments = { if (animeinAccountEnabled) showComments = true },
                            onCloseComments = { showComments = false },
                            descriptionOpen = showDescription,
                            onOpenDescription = { showDescription = true },
                            onCloseDescription = { showDescription = false },
                            chips = chips,
                            onPrev = if (showPrev) goPrev else null,
                            onNext = if (showNext) goNext else null,
                            onPickEpisode = { switchTo(it, false) },
                            onOpenAnime = onOpenAnime,
                            onNeedLogin = onNeedLogin,
                            onOpenProfile = onOpenProfile,
                            currentPositionMs = { playerRef?.currentPosition?.coerceAtLeast(0L) ?: 0L },
                            durationMs = { playerRef?.duration?.coerceAtLeast(0L) ?: 0L },
                            onMetadataResolved = { epLbl, animeLbl, poster ->
                                MiniPlayerController.syncMetadata(
                                    epId = activeEpId,
                                    episodeTitle = epLbl,
                                    animeTitle = animeLbl,
                                    epIndex = curIndex,
                                    poster = poster,
                                )
                            },
                            ambientFrame = if (ambientGlowActive) ambientFrame else null,
                            ambientIntensity = ambientGlowIntensity,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Box(
                    Modifier
                        .offset(curVideoX, curVideoY)
                        .size(curVideoW, curVideoH)
                        .clip(RoundedCornerShape(curVideoCorner))
                        .background(Color.Black)
                        .onGloballyPositioned {
                            if (!fullscreen) {
                                val b = it.boundsInWindow()
                                PipHelper.updateSourceRect(
                                    activity,
                                    android.graphics.Rect(
                                        b.left.roundToInt(),
                                        b.top.roundToInt(),
                                        b.right.roundToInt(),
                                        b.bottom.roundToInt(),
                                    ),
                                )
                            }
                        },
                ) {
                    if (exoTarget != null) {
                        key(activeEpId, exoTarget.url) {
                            renderExo(exoTarget.url, exoTarget.subtitle, exoTarget.idx, collapseDistPx)
                        }
                    } else {
                        when (val s = state) {
                            UiState.Loading ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (isMinimizedVisual && !MiniPlayerController.currentPoster.isNullOrBlank()) {
                                        Poster(
                                            MiniPlayerController.currentPoster,
                                            Modifier.fillMaxSize(),
                                            radius = 0.dp,
                                        )
                                    }
                                    if (PlayerPrefs.showLoadingCircle.value) {
                                        AppLoadingIndicator(
                                            modifier = if (isMinimizedVisual) Modifier.size(22.dp) else Modifier,
                                            color = Color.White,
                                        )
                                    }

                                    if (!isMinimizedVisual) {
                                        Box(
                                            Modifier
                                                .align(Alignment.TopStart)
                                                .then(if (fullscreen) Modifier.safeDrawingPadding() else Modifier)
                                                .padding(horizontal = 4.dp, vertical = if (fullscreen) 8.dp else 4.dp),
                                        ) {
                                            OverlayButton(topBarBackOrMinimize) {
                                                Icon(
                                                    if (fullscreen) {
                                                        SolarIcons.LineDuotone.ArrowLeft.imageVector
                                                    } else {
                                                        SolarIcons.LineDuotone.AltArrowDown.imageVector
                                                    },
                                                    contentDescription =
                                                        if (fullscreen) {
                                                            AppStrings.get(
                                                                R.string.str_back,
                                                            )
                                                        } else {
                                                            AppStrings.get(R.string.str_minimize_to_mini_player)
                                                        },
                                                    tint = Color.White,
                                                )
                                            }
                                        }
                                    }
                                }
                            is UiState.Error -> {
                                PlayerLoadError(
                                    title = activeTitle,
                                    message = AppStrings.get(R.string.fmt_failed_to_load, s.msg),
                                    onRetry = { retryServers() },
                                    onBack = topBarBackOrMinimize,
                                    compact = !fullscreen,
                                    minimized = isMinimizedVisual,
                                )
                            }
                            is UiState.Ready -> {
                                if (servers.isEmpty()) {
                                    PlayerLoadError(
                                        title = activeTitle,
                                        message = AppStrings.get(R.string.str_no_available_servers),
                                        onRetry = { retryServers() },
                                        onBack = topBarBackOrMinimize,
                                        compact = !fullscreen,
                                        minimized = isMinimizedVisual,
                                    )
                                } else {
                                    val idx = resolveSel(servers)
                                    val server = servers[idx]
                                    val loadError = streamError
                                    if (loadError != null) {
                                        PlayerLoadError(
                                            title = activeTitle,
                                            message = loadError,
                                            onRetry = { retryServers() },
                                            onBack = topBarBackOrMinimize,
                                            compact = !fullscreen,
                                            minimized = isMinimizedVisual,
                                            extra = {
                                                if (servers.size > 1) {
                                                    TextButton(
                                                        onClick = hapticClick {
                                                            streamError = null
                                                            failedSel = emptySet()
                                                            showDialog = true
                                                        },
                                                        shapes = ButtonDefaults.shapes(),
                                                    ) { Text(AppStrings.get(R.string.str_choose_another_server)) }
                                                }
                                            },
                                        )
                                    } else if (server.isDirect) {
                                        val alwaysExt = PlayerPrefs.alwaysUseExternal.value
                                        if (alwaysExt) {
                                            val externalLauncher =
                                                rememberExternalLauncher { data ->
                                                    if (ExternalPlayer.record(activeEpId, data)?.crossedDone ==
                                                        true
                                                    ) {
                                                        applyResume(true)
                                                    }
                                                    closeCompletely()
                                                }
                                            var opened by rememberSaveable(
                                                activeEpId,
                                                idx,
                                                server.link,
                                            ) { mutableStateOf(false) }
                                            LaunchedEffect(activeEpId, idx, server.link) {
                                                if (opened) return@LaunchedEffect
                                                opened = true
                                                if (!ExternalPlayer.open(
                                                        ctx,
                                                        externalLauncher,
                                                        activeEpId,
                                                        server.link.orEmpty(),
                                                        activeTitle,
                                                    )
                                                ) {
                                                    closeCompletely()
                                                }
                                            }
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text(
                                                    AppStrings.get(R.string.str_opening_external_player),
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                    } else {
                                        LaunchedEffect(activeEpId, curMovieId) {
                                            History.commit(activeEpId, curMovieId)
                                        }
                                        WebEmbed(server.link.orEmpty())
                                        if (locked && !isMinimizedVisual) {
                                            Box(
                                                Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(Unit) { detectTapGestures { } },
                                            )
                                        }
                                        if (!isMinimizedVisual) {
                                            EmbedTopBar(
                                                title = if (fullscreen) activeTitle else "",
                                                showSources = servers.size > 1,
                                                locked = locked,
                                                onBack = topBarBackOrMinimize,
                                                onSources = { showDialog = true },
                                                onLock = { locked = it },
                                                showLock = fullscreen,
                                                onComment = if (fullscreen &&
                                                    animeinAccountEnabled
                                                ) {
                                                    openComment
                                                } else {
                                                    null
                                                },
                                                compact = !fullscreen,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!isMinimizedVisual) {
                        val fillerTarget = nextCanonEp
                        PlayerQuickActionPills(
                            fullscreen = fullscreen,
                            autoNextSeconds = autoNext,
                            showSkipFiller =
                                !skipFillerDismissed &&
                                    fillerTarget != null &&
                                    episodeFlags.isFiller(curIndex?.trim()?.toIntOrNull()),
                            fillerTargetIndex = fillerTarget?.index.orEmpty(),
                            onPlayFillerTarget = {
                                if (fillerTarget != null) {
                                    nextEp = fillerTarget
                                    goNext()
                                }
                            },
                            onDismissSkipFiller = { skipFillerDismissed = true },
                            onPlayAutoNext = {
                                autoNext = null
                                if (isDirectMode) {
                                    if (hasDirectNext) {
                                        MiniPlayerController.selectDirectPlaylistIndex(
                                            directPlaylistIndex + 1,
                                            currentServer?.id,
                                        )
                                    }
                                } else {
                                    goNext()
                                }
                            },
                            onCancelAutoNext = { autoNext = null },
                        )
                    }
                }

                if (!fullscreen && expandFrac < 0.45f) {
                    val miniAlpha = ((0.45f - expandFrac) / 0.45f).coerceIn(0f, 1f)
                    val epHeading =
                        MiniPlayerController.currentEpisodeTitle.ifBlank {
                            if (!curIndex.isNullOrBlank()) "Episode $curIndex" else activeTitle
                        }
                    val animeSub =
                        MiniPlayerController.currentAnimeTitle.ifBlank {
                            activeTitle.substringBeforeLast(" - Ep ", activeTitle)
                        }
                    val epBadge = if (!curIndex.isNullOrBlank()) "Ep $curIndex" else epHeading

                    MiniPlayerOverlay(
                        miniFloating = miniFloating,
                        miniAlpha = miniAlpha,
                        miniGlassActive = miniGlassActive,
                        containerCorner = containerCorner,
                        animeSub = animeSub,
                        epBadge = epBadge,
                        miniPos = miniSnapshot.positionMs,
                        miniBuffered = miniSnapshot.bufferedMs,
                        miniDur = miniSnapshot.durationMs,
                        miniBuffering = miniSnapshot.buffering,
                        miniEnded = miniSnapshot.ended,
                        miniPlayWhenReady = miniSnapshot.playWhenReady,
                        showNext = if (isDirectMode) hasDirectNext else showNext,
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
                        animScope = animScope,
                        onExpand = onExpand,
                        onTogglePlayback = { toggleMiniPlayback() },
                        onNext = {
                            if (isDirectMode) {
                                if (hasDirectNext) {
                                    MiniPlayerController.selectDirectPlaylistIndex(
                                        directPlaylistIndex + 1,
                                        currentServer?.id,
                                    )
                                }
                            } else {
                                goNext()
                            }
                        },
                        onClose = { closeCompletely() },
                    )
                }
            }
        }

        PlayerFullscreenOverlays(
            expanded = expanded,
            fullscreen = fullscreen,
            animeinAccountEnabled = animeinAccountEnabled,
            curMovieId = curMovieId,
            curEpId = curEpId,
            curIndex = curIndex,
            activeTitle = activeTitle,
            viewModel = viewModel,
            commentsViewModel = commentsViewModel,
            showEpisodes = showEpisodes,
            onDismissEpisodes = { showEpisodes = false },
            onPickEpisode = {
                showEpisodes = false
                switchTo(it, false)
            },
            directPlaylist = if (isDirectMode) directPlaylist else emptyList(),
            directPlaylistIndex = directPlaylistIndex,
            onPickDirectIndex = { idx ->
                showEpisodes = false
                MiniPlayerController.selectDirectPlaylistIndex(idx, currentServer?.id)
            },
            showComments = showComments,
            onDismissComments = { showComments = false },
            onOpenProfile = onOpenProfile,
            showEndSuggestions = showEndSuggestions,
            similar = similar,
            similarLoading = similarLoading,
            onOpenAnime = onOpenAnime,
            onDismissEndSuggestions = { showEndSuggestions = false },
            showSpeed = showSpeed,
            speed = speed,
            onDismissSpeed = { showSpeed = false },
            onSelectSpeed = { s ->
                showSpeed = false
                speed = s
            },
            showSleep = showSleep,
            sleepDeadlineMs = sleepDeadlineMs,
            sleepNow = sleepNow,
            sleepAfterEpisode = sleepAfterEpisode,
            onDismissSleep = { showSleep = false },
            onApplySleep = { deadlineMs, afterEpisode, message ->
                showSleep = false
                sleepDeadlineMs = deadlineMs
                sleepAfterEpisode = afterEpisode
                showMessage(message)
            },
            showVideoEffect = showVideoEffect,
            videoEffect = videoEffect,
            onDismissVideoEffect = { showVideoEffect = false },
            showQualityDialog = showDialog,
            servers = servers,
            selectedServerIndex = if (servers.isNotEmpty()) resolveSel(servers) else 0,
            onDismissQualityDialog = { showDialog = false },
            onSelectServer = pickServer,
            snackbar = snackbar,
        )
    }
}

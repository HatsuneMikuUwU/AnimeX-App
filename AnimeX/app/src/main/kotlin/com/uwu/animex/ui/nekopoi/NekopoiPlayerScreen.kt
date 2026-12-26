@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.nekopoi

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn as AndroidOptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.ui.PlayerView
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.nekopoi.ExtractedStream
import com.uwu.animex.data.nekopoi.NekopoiStreamExtractor
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.player.PlayerChrome
import com.uwu.animex.ui.player.PlayerOptionPanel
import com.uwu.animex.ui.player.PlayerResize
import com.uwu.animex.ui.player.SleepTimerPanel
import com.uwu.animex.ui.player.SpeedPanel
import com.uwu.animex.ui.player.VideoEffectApplier
import com.uwu.animex.ui.player.VideoEffectPanel
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Refresh
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import kotlinx.coroutines.launch

private const val NEKOPOI_BUFFER_MIN_MS = 30_000
private const val NEKOPOI_BUFFER_MAX_MS = 90_000
private const val NEKOPOI_BUFFER_PLAYBACK_MS = 1_500
private const val NEKOPOI_BUFFER_REBUFFER_MS = 3_000

private sealed interface NekopoiPlaybackStage {
    data object Extracting : NekopoiPlaybackStage

    data class ExoReady(
        val stream: ExtractedStream,
    ) : NekopoiPlaybackStage

    data class WebViewFallback(
        val reasonFallback: Boolean,
    ) : NekopoiPlaybackStage
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NekopoiPlayerScreen(
    initialUrl: String,
    title: String,
    mirrors: List<String>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val serverList =
        remember(initialUrl, mirrors) {
            (listOf(initialUrl) + mirrors).filter { it.isNotBlank() }.distinct()
        }
    var activeIndex by rememberSaveable(serverList) {
        mutableIntStateOf(serverList.indexOf(initialUrl).coerceAtLeast(0))
    }
    val currentUrl = serverList.getOrElse(activeIndex) { initialUrl }

    var extractionAttempt by remember { mutableIntStateOf(0) }
    var stage by remember(currentUrl) { mutableStateOf<NekopoiPlaybackStage>(NekopoiPlaybackStage.Extracting) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }

    // WebView fallback state
    var webProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun exitCustomFullscreen() {
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    // Manage fullscreen orientation + immersive system bars (matches PlayerScreen)
    DisposableEffect(fullscreen, activity) {
        val act = activity
        if (act != null) {
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (act != null && fullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Run hybrid extractor whenever server or retry changes
    LaunchedEffect(currentUrl, extractionAttempt) {
        stage = NekopoiPlaybackStage.Extracting
        val extracted = NekopoiStreamExtractor.extract(context, currentUrl)
        stage =
            if (extracted != null) {
                NekopoiPlaybackStage.ExoReady(extracted)
            } else {
                NekopoiPlaybackStage.WebViewFallback(reasonFallback = true)
            }
    }

    BackHandler(enabled = customView != null || fullscreen) {
        when {
            customView != null -> exitCustomFullscreen()
            fullscreen -> fullscreen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitCustomFullscreen()
            webViewRef?.let { wv ->
                val _ =
                    runCatching {
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.destroy()
                    }
            }
            webViewRef = null
        }
    }

    val serverLabel = stringResource(R.string.fmt_nekopoi_server, activeIndex + 1)

    Box(Modifier.fillMaxSize().background(if (fullscreen) Color.Black else screenContainerColor())) {
        if (fullscreen && stage is NekopoiPlaybackStage.ExoReady) {
            val ready = stage as NekopoiPlaybackStage.ExoReady
            NekopoiMainChromePlayer(
                stream = ready.stream,
                title = title.ifBlank { stringResource(R.string.str_nekopoi) },
                subtitle = serverLabel,
                serverCount = serverList.size,
                activeServerIndex = activeIndex,
                onSelectServer = { activeIndex = it },
                fullscreen = true,
                onToggleFullscreen = { fullscreen = false },
                onBack = { fullscreen = false },
                onMessage = ::showMessage,
                onStreamError = {
                    fullscreen = false
                    stage = NekopoiPlaybackStage.WebViewFallback(reasonFallback = true)
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Scaffold(
                containerColor = screenContainerColor(),
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    if (customView == null) {
                        FloatingTopBar(
                            backdrop = backdrop,
                            onBack = onBack,
                            title = {
                                Text(
                                    text = title.ifBlank { stringResource(R.string.str_nekopoi) },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            when (stage) {
                                                is NekopoiPlaybackStage.WebViewFallback -> webViewRef?.reload()
                                                else -> extractionAttempt++
                                            }
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Refresh.imageVector,
                                        contentDescription = stringResource(R.string.str_nekopoi_reload),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            val _ =
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)),
                                                    )
                                                }
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.SquareShareLine.imageVector,
                                        contentDescription = stringResource(R.string.str_nekopoi_open_browser),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                        )
                    }
                },
            ) { _ ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(top = contentTopPadding()),
                ) {
                    // Server selector + manual ExoPlayer / WebView switcher row
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (serverList.size > 1) {
                            itemsIndexed(serverList, key = { idx, _ -> idx }) { idx, _ ->
                                FilterChip(
                                    selected = activeIndex == idx,
                                    onClick = hapticClick { activeIndex = idx },
                                    label = { Text(stringResource(R.string.fmt_nekopoi_server, idx + 1)) },
                                )
                            }
                        }
                        item(key = "mode_toggle") {
                            val isWebMode = stage is NekopoiPlaybackStage.WebViewFallback
                            FilterChip(
                                selected = !isWebMode,
                                onClick =
                                    hapticClick {
                                        if (isWebMode) {
                                            extractionAttempt++
                                        } else {
                                            stage = NekopoiPlaybackStage.WebViewFallback(reasonFallback = false)
                                        }
                                    },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isWebMode) {
                                                R.string.str_nekopoi_retry_exoplayer
                                            } else {
                                                R.string.str_nekopoi_use_webview
                                            },
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    when (val cur = stage) {
                        NekopoiPlaybackStage.Extracting -> {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ContainedLoadingIndicator()
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_extracting_stream),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                    OutlinedButton(
                                        onClick =
                                            hapticClick {
                                                stage = NekopoiPlaybackStage.WebViewFallback(reasonFallback = false)
                                            },
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Text(stringResource(R.string.str_nekopoi_use_webview))
                                    }
                                }
                            }
                        }

                        is NekopoiPlaybackStage.ExoReady -> {
                            NekopoiMainChromePlayer(
                                stream = cur.stream,
                                title = title.ifBlank { stringResource(R.string.str_nekopoi) },
                                subtitle = serverLabel,
                                serverCount = serverList.size,
                                activeServerIndex = activeIndex,
                                onSelectServer = { activeIndex = it },
                                fullscreen = false,
                                onToggleFullscreen = { fullscreen = true },
                                onBack = onBack,
                                onMessage = ::showMessage,
                                onStreamError = {
                                    stage = NekopoiPlaybackStage.WebViewFallback(reasonFallback = true)
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f),
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_mode_exoplayer),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = serverLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 12.dp),
                                    )
                                }
                            }
                        }

                        is NekopoiPlaybackStage.WebViewFallback -> {
                            if (cur.reasonFallback) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_fallback_webview),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            if (webProgress in 1..99) {
                                LinearProgressIndicator(
                                    progress = { webProgress / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            AndroidView(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        setBackgroundColor(AndroidColor.BLACK)
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.mediaPlaybackRequiresUserGesture = false
                                        settings.loadsImagesAutomatically = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.javaScriptCanOpenWindowsAutomatically = false
                                        settings.setSupportMultipleWindows(false)
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        settings.userAgentString = NekopoiStreamExtractor.BROWSER_UA
                                        webViewClient =
                                            object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                ): Boolean {
                                                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                                    return scheme != "http" && scheme != "https"
                                                }
                                            }
                                        webChromeClient =
                                            object : WebChromeClient() {
                                                override fun onProgressChanged(
                                                    view: WebView?,
                                                    newProgress: Int,
                                                ) {
                                                    webProgress = newProgress
                                                }

                                                override fun onShowCustomView(
                                                    view: View?,
                                                    callback: CustomViewCallback?,
                                                ) {
                                                    if (view == null) return
                                                    customView = view
                                                    customViewCallback = callback
                                                }

                                                override fun onHideCustomView() {
                                                    customView = null
                                                    customViewCallback = null
                                                }
                                            }
                                        tag = currentUrl
                                        loadUrl(currentUrl)
                                        webViewRef = this
                                    }
                                },
                                update = { wv ->
                                    if (wv.tag != currentUrl) {
                                        wv.tag = currentUrl
                                        wv.loadUrl(currentUrl)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        val fsView = customView
        if (fsView != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
            )
        }
    }
}

/**
 * Reuses AnimeX's main [PlayerChrome] (all gestures, double-tap seek, hold 2x,
 * brightness/volume swipe HUD, lock, sleep timer, speed, resize, video effects,
 * external player, and fullscreen controls) directly over a Media3 ExoPlayer
 * configured with the extracted stream's custom headers.
 */
@AndroidOptIn(UnstableApi::class)
@Composable
private fun NekopoiMainChromePlayer(
    stream: ExtractedStream,
    title: String,
    subtitle: String,
    serverCount: Int,
    activeServerIndex: Int,
    onSelectServer: (Int) -> Unit,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onStreamError: (PlaybackException) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioFocus by PlayerPrefs.audioFocus.collectAsStateWithLifecycle()
    val pauseOnNoisy by PlayerPrefs.pauseOnNoisy.collectAsStateWithLifecycle()
    val videoEffectId by PlayerPrefs.videoEffect.collectAsStateWithLifecycle()
    val videoEffect = remember(videoEffectId) { VideoEffectPreset.fromId(videoEffectId) }
    val effectApplier = remember { VideoEffectApplier() }

    val player =
        remember(stream.url, stream.headers) {
            val _ = runCatching { PlaybackSessions.current?.player?.pause() }
            val ua = stream.headers["User-Agent"] ?: NekopoiStreamExtractor.BROWSER_UA
            val httpFactory =
                OkHttpDataSource
                    .Factory(NetworkModule.streamClient)
                    .setUserAgent(ua)
                    .setDefaultRequestProperties(stream.headers)
            val dataSource = DefaultDataSource.Factory(ctx, httpFactory)
            val renderers = DefaultRenderersFactory(ctx).setEnableDecoderFallback(true)
            val extractors =
                DefaultExtractorsFactory()
                    .setFragmentedMp4ExtractorFlags(FragmentedMp4Extractor.FLAG_MERGE_FRAGMENTED_SIDX)
            val bufferSize = PlayerPrefs.playbackBufferSize.value
            val loadControl =
                DefaultLoadControl
                    .Builder()
                    .setBufferDurationsMs(
                        bufferSize.scaleDurationMs(NEKOPOI_BUFFER_MIN_MS),
                        bufferSize.scaleDurationMs(NEKOPOI_BUFFER_MAX_MS),
                        NEKOPOI_BUFFER_PLAYBACK_MS,
                        NEKOPOI_BUFFER_REBUFFER_MS,
                    ).apply {
                        bufferSize.targetBufferBytes()?.let { setTargetBufferBytes(it) }
                    }.setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            ExoPlayer
                .Builder(ctx, renderers)
                .setMediaSourceFactory(
                    DefaultMediaSourceFactory(ctx, extractors).setDataSourceFactory(dataSource),
                ).setLoadControl(loadControl)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
        }

    var locked by rememberSaveable { mutableStateOf(false) }
    var resize by remember { mutableStateOf(PlayerResize.Fit) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var sleepDeadlineMs by remember { mutableLongStateOf(0L) }
    var sleepAfterEpisode by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showVideoEffect by remember { mutableStateOf(false) }
    var showSources by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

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
    LaunchedEffect(player, speed) {
        player.setPlaybackSpeed(speed)
    }

    LaunchedEffect(player, stream) {
        val item =
            MediaItem
                .Builder()
                .setUri(stream.url)
                .apply { stream.mimeType?.let { setMimeType(it) } }
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                .build()
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayerError(error: PlaybackException) {
                    onStreamError(error)
                }
            }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE) {
                    player.pause()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(playerViewRef, videoEffect) {
        val pv = playerViewRef ?: return@DisposableEffect onDispose { }
        val target = pv.videoSurfaceView ?: pv
        effectApplier.apply(target, videoEffect, 0f)
        val listener =
            View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                effectApplier.apply(v, videoEffect, 0f)
            }
        target.addOnLayoutChangeListener(listener)
        onDispose { target.removeOnLayoutChangeListener(listener) }
    }

    LaunchedEffect(playerViewRef, videoEffect, isPlaying) {
        if (!VideoEffectsSupported || !videoEffect.animated || !isPlaying) return@LaunchedEffect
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

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewCtx ->
                (LayoutInflater.from(viewCtx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                    this.player = player
                    useController = false
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    playerViewRef = this
                }
            },
            update = { pv ->
                pv.player = player
                pv.resizeMode = resize.exoMode
                pv.keepScreenOn = isPlaying
            },
        )

        PlayerChrome(
            player = player,
            title = title,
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
            onSleepExpired = { player.pause() },
            hasNext = false,
            onNext = {},
            hasPrev = false,
            onPrev = {},
            hasSources = serverCount > 1,
            onSources = { showSources = true },
            hasEpisodes = false,
            onEpisodes = {},
            onBack = onBack,
            epId = "nekopoi_${stream.url.hashCode()}",
            onOpenSpeed = { showSpeed = true },
            onOpenSleep = { showSleep = true },
            onOpenVideoEffect = { showVideoEffect = true },
            compact = !fullscreen,
            minimized = false,
            onToggleFullscreen = onToggleFullscreen,
            streamUrl = stream.url,
            onMessage = onMessage,
            qualityLabel = subtitle,
        )

        SpeedPanel(
            visible = showSpeed,
            speed = speed,
            onDismiss = { showSpeed = false },
            onSelect = { selected ->
                speed = selected
                showSpeed = false
            },
        )

        SleepTimerPanel(
            visible = showSleep,
            deadlineMs = sleepDeadlineMs,
            nowMs = SystemClock.elapsedRealtime(),
            afterEpisode = sleepAfterEpisode,
            onDismiss = { showSleep = false },
            onSelect = { deadline, afterEp, msg ->
                sleepDeadlineMs = deadline
                sleepAfterEpisode = afterEp
                showSleep = false
                if (msg.isNotBlank()) onMessage(msg)
            },
        )

        VideoEffectPanel(
            visible = showVideoEffect,
            selected = videoEffect,
            onDismiss = { showVideoEffect = false },
            onSelect = { preset ->
                PlayerPrefs.setVideoEffect(preset.id)
                showVideoEffect = false
            },
        )

        if (showSources && serverCount > 1) {
            val serverLabels =
                (0 until serverCount).map { idx ->
                    stringResource(R.string.fmt_nekopoi_server, idx + 1)
                }
            PlayerOptionPanel(
                title = stringResource(R.string.str_nekopoi_stream_servers),
                options = serverLabels,
                selected = activeServerIndex,
                onDismiss = { showSources = false },
            ) { idx ->
                showSources = false
                onSelectServer(idx)
            }
        }
    }
}

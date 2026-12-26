@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.manra.ManraChoice
import com.uwu.animex.data.manra.ManraLineType
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.LocalBlurBackdrop
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.viewmodel.ManraPlayViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundLine
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.SkipNext
import io.github.wolfeleo2.solaricons.lineduotone.SkipPrevious
import io.github.wolfeleo2.solaricons.lineduotone.VolumeCross
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold

private const val MANRA_TYPEWRITER_MS = 20L
private const val MANRA_BGM_VOLUME = 0.45f
private const val MANRA_PREFETCH_COUNT = 5

@Composable
fun ManraPlayScreen(
    manraId: String,
    initialChapterId: String,
    manraTitle: String = "",
    initialChapterTitle: String = "",
    chapterIds: List<String> = emptyList(),
    initialChapterIndex: Int = 0,
    startFromBeginning: Boolean = false,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit = { _, _ -> },
) {
    val viewModel: ManraPlayViewModel =
        viewModel(
            factory =
                ManraPlayViewModel.factory(
                    manraId = manraId,
                    initialChapterId = initialChapterId,
                    initialChapterTitle = initialChapterTitle,
                    initialChapterIndex = initialChapterIndex,
                ),
            key = "manra-play-$manraId-$initialChapterId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)

    val activeChapterIdx = ui.activeChapterIdx
    val activeChapterId = ui.activeChapterId
    val activeChapterTitle = ui.activeChapterTitle
    val lines = ui.lines
    val lineIndex = ui.lineIndex
    val loading = ui.loading
    val choosing = ui.choosing
    val error = ui.error
    val finished = ui.finished
    val chapterLiked = ui.chapterLiked
    val chapterLikes = ui.chapterLikes
    val commentCount = ui.commentCount
    val likeBusy = ui.likeBusy
    val lastBg = ui.lastBg
    val lastSprite = ui.lastSprite
    val currentBgmUrl = ui.currentBgmUrl

    var soundEnabled by remember { mutableStateOf(true) }
    var autoPlay by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var inForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> inForeground = true
                    Lifecycle.Event.ON_STOP -> inForeground = false
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bgmPlayer = remember { MediaPlayer() }
    var bgmPreparedUrl by remember { mutableStateOf<String?>(null) }
    var bgmReady by remember { mutableStateOf(false) }

    val currentLine = lines.getOrNull(lineIndex)
    val isVideoLine = currentLine?.type == ManraLineType.VIDEO_SHORT && !currentLine.videoUrl.isNullOrBlank()
    val videoMutesBgm = isVideoLine && currentLine.videoUseSound
    val bgmShouldPlay by rememberUpdatedState(inForeground && soundEnabled && !videoMutesBgm)

    DisposableEffect(Unit) {
        onDispose {
            try {
                if (bgmPlayer.isPlaying) bgmPlayer.stop()
                bgmPlayer.release()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(currentBgmUrl, soundEnabled, videoMutesBgm, inForeground) {
        val targetUrl = currentBgmUrl?.takeIf { it.isNotBlank() }
        if (targetUrl == null) {
            try {
                if (bgmPlayer.isPlaying) bgmPlayer.pause()
            } catch (_: Throwable) {
            }
            return@LaunchedEffect
        }
        val effectiveVolume = if (inForeground && soundEnabled && !videoMutesBgm) MANRA_BGM_VOLUME else 0f
        if (targetUrl == bgmPreparedUrl && bgmReady) {
            try {
                bgmPlayer.setVolume(effectiveVolume, effectiveVolume)
                if (effectiveVolume > 0f && !bgmPlayer.isPlaying) bgmPlayer.start()
                if (effectiveVolume == 0f && bgmPlayer.isPlaying) bgmPlayer.pause()
            } catch (_: Throwable) {
            }
            return@LaunchedEffect
        }
        if (!inForeground) return@LaunchedEffect
        bgmPreparedUrl = targetUrl
        bgmReady = false
        try {
            bgmPlayer.reset()
            bgmPlayer.setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            bgmPlayer.setDataSource(targetUrl)
            bgmPlayer.isLooping = true
            bgmPlayer.setOnPreparedListener { mp ->
                bgmReady = true
                val vol = if (bgmShouldPlay) MANRA_BGM_VOLUME else 0f
                mp.setVolume(vol, vol)
                if (vol > 0f) mp.start()
            }
            bgmPlayer.setOnErrorListener { _, _, _ ->
                bgmReady = false
                true
            }
            bgmPlayer.prepareAsync()
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(initialChapterId) {
        if (ui.lines.isEmpty()) {
            viewModel.loadChapter(
                chId = activeChapterId,
                resetStart = startFromBeginning,
                loggedIn = loggedIn,
            )
        }
    }

    // Update persistent background, sprite, BGM, progress, and prefetch upcoming 5 lines
    LaunchedEffect(lines, lineIndex) {
        if (lines.getOrNull(lineIndex) == null) return@LaunchedEffect
        viewModel.onLineChanged(loggedIn)
        val loader = context.imageLoader
        for (offset in 1..MANRA_PREFETCH_COUNT) {
            val next = lines.getOrNull(lineIndex + offset) ?: break
            next.imageBgUrl?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
            next.imageNpcUrl?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
        }
    }

    val fullText = currentLine?.text.orEmpty()
    var revealedCount by remember(lineIndex, fullText) { mutableIntStateOf(0) }
    val typingDone = revealedCount >= fullText.length

    fun advanceLine() {
        viewModel.advanceLine(loggedIn)
    }

    val isChoiceStep =
        currentLine != null &&
            (currentLine.type == ManraLineType.CHOOSE || currentLine.choices.isNotEmpty())

    LaunchedEffect(autoPlay, lineIndex, typingDone, finished, isChoiceStep, isVideoLine, showComments, choosing) {
        if (autoPlay && !finished && !isChoiceStep && !isVideoLine && !showComments && !choosing && typingDone) {
            delay(1600L)
            advanceLine()
        }
    }

    LaunchedEffect(lineIndex, fullText, isVideoLine) {
        if (isVideoLine || fullText.isEmpty()) {
            revealedCount = fullText.length
            return@LaunchedEffect
        }
        revealedCount = 0
        for (i in 1..fullText.length) {
            delay(MANRA_TYPEWRITER_MS)
            revealedCount = i
        }
    }

    fun submitChoice(choice: ManraChoice) {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        viewModel.submitChoice(choice, loggedIn)
    }

    fun toggleChapterLike() {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        viewModel.toggleChapterLike()
    }

    val statusTop = stableStatusBarTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasNextChapter = chapterIds.isNotEmpty() && activeChapterIdx + 1 in chapterIds.indices

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            when {
                loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }
                error != null && lines.isEmpty() -> {
                    ErrorState(
                        message = error,
                        onRetry = { viewModel.loadChapter(activeChapterId, resetStart = false, loggedIn = loggedIn) },
                    )
                }
                lines.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedEmptyState(
                            icon = SolarIcons.LineDuotone.Restart.imageVector,
                            title = stringResource(R.string.str_manra_lines_empty),
                        )
                    }
                }
                else -> {
                    Crossfade(targetState = lastBg, label = "manra-bg") { bgUrl ->
                        if (!bgUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = bgUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(cs.surfaceContainerLowest))
                        }
                    }

                    if (isVideoLine) {
                        ManraShortVideoLayer(
                            url = currentLine.videoUrl.orEmpty(),
                            useSound = currentLine.videoUseSound && soundEnabled,
                            onEnded = ::advanceLine,
                            onError = {
                                snackbar.show(scope, AppStrings.get(R.string.str_manra_video_unavailable))
                            },
                        )
                    }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (choosing || isChoiceStep || finished) return@clickable
                                    if (!typingDone) {
                                        revealedCount = fullText.length
                                    } else {
                                        advanceLine()
                                    }
                                },
                            ),
                    )

                    val showSprite =
                        !isVideoLine &&
                            !finished &&
                            !lastSprite.isNullOrBlank() &&
                            currentLine?.type in
                            setOf(
                                ManraLineType.NPC_DIALOG,
                                ManraLineType.NPC_ACTION,
                                ManraLineType.NPC_ONLY,
                            )

                    if (showSprite) {
                        Crossfade(
                            targetState = lastSprite,
                            label = "manra-sprite",
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.64f),
                        ) { spriteUrl ->
                            AsyncImage(
                                model = spriteUrl,
                                contentDescription = currentLine?.npcName,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    if (!finished && !isVideoLine) {
                        val shownText = fullText.take(revealedCount)
                        when {
                            isChoiceStep -> {
                                Column(
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (fullText.isNotBlank()) {
                                        ManraNarrationCard(
                                            text = fullText,
                                            fullText = fullText,
                                            isAtmospheric = false,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    currentLine.choices.forEach { choice ->
                                        Surface(
                                            color = cs.surfaceContainerHigh.copy(alpha = 0.90f),
                                            shape = RoundedCornerShape(22.dp),
                                            border = BorderStroke(1.2.dp, cs.primary.copy(alpha = 0.45f)),
                                            shadowElevation = 6.dp,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .clickable(
                                                        enabled = !choosing,
                                                        onClick = hapticClick { submitChoice(choice) },
                                                    ),
                                        ) {
                                            Text(
                                                text = choice.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                                fontWeight = FontWeight.Medium,
                                                color = cs.onSurface,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            currentLine?.type == ManraLineType.NARRATION ||
                                currentLine?.type == ManraLineType.ATMOSPHERIC -> {
                                if (fullText.isNotBlank()) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .align(Alignment.Center)
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp),
                                    ) {
                                        ManraNarrationCard(
                                            text = shownText,
                                            fullText = fullText,
                                            isAtmospheric = currentLine.type == ManraLineType.ATMOSPHERIC,
                                        )
                                    }
                                }
                            }
                            currentLine?.type == ManraLineType.NPC_DIALOG ||
                                currentLine?.type == ManraLineType.NPC_ACTION -> {
                                if (fullText.isNotBlank()) {
                                    val isAction = currentLine.type == ManraLineType.NPC_ACTION
                                    val showTail = !isAction
                                    val tailHeight = 14.dp
                                    val bubbleShape =
                                        remember(showTail) {
                                            ManraSpeechBubbleShape(showPointer = showTail)
                                        }
                                    val textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp)
                                    val fontStyle = if (isAction) FontStyle.Italic else FontStyle.Normal
                                    Box(
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopCenter)
                                                .fillMaxWidth()
                                                .padding(top = statusTop + 115.dp, start = 20.dp, end = 20.dp),
                                    ) {
                                        Surface(
                                            color = cs.surfaceContainerHigh.copy(alpha = 0.94f),
                                            shape = bubbleShape,
                                            border = BorderStroke(1.4.dp, cs.primary.copy(alpha = 0.50f)),
                                            shadowElevation = 10.dp,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier =
                                                    Modifier.padding(
                                                        start = 20.dp,
                                                        end = 20.dp,
                                                        top = 16.dp,
                                                        bottom = if (showTail) 16.dp + tailHeight else 16.dp,
                                                    ),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box {
                                                    Text(
                                                        text = fullText,
                                                        style = textStyle,
                                                        fontStyle = fontStyle,
                                                        color = cs.onSurface,
                                                        modifier = Modifier.alpha(0f),
                                                    )
                                                    Text(
                                                        text = shownText,
                                                        style = textStyle,
                                                        fontStyle = fontStyle,
                                                        color = cs.onSurface,
                                                    )
                                                }
                                                if (currentLine.npcName.isNotBlank() && showTail) {
                                                    Surface(
                                                        modifier = Modifier.align(Alignment.End),
                                                        shape = CircleShape,
                                                        color = cs.primaryContainer,
                                                    ) {
                                                        Text(
                                                            text = currentLine.npcName,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = cs.onPrimaryContainer,
                                                            modifier =
                                                                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }

                    if (choosing) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }

                    // End-of-chapter overlay
                    AnimatedVisibility(
                        visible = finished,
                        enter = fadeIn() + scaleIn(initialScale = 0.92f),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.85f)),
                                        ),
                                    ).padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(28.dp),
                                color = cs.surfaceContainer,
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_manra_chapter_finished),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (activeChapterTitle.isNotBlank() || manraTitle.isNotBlank()) {
                                        Text(
                                            text = activeChapterTitle.ifBlank { manraTitle },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        FilledTonalButton(
                                            onClick = hapticClick { toggleChapterLike() },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(16.dp),
                                        ) {
                                            Icon(
                                                if (chapterLiked) {
                                                    SolarIcons.BoldDuotone.HeartBold.imageVector
                                                } else {
                                                    SolarIcons.LineDuotone.Heart.imageVector
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(chapterLikes.toString())
                                        }
                                        FilledTonalButton(
                                            onClick = hapticClick { showComments = true },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(16.dp),
                                        ) {
                                            Icon(
                                                SolarIcons.LineDuotone.ChatRoundLine.imageVector,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(commentCount.toString())
                                        }
                                    }
                                    if (hasNextChapter) {
                                        Button(
                                            onClick =
                                                hapticClick {
                                                    val nextIdx = activeChapterIdx + 1
                                                    viewModel.switchChapter(
                                                        index = nextIdx,
                                                        chapterId = chapterIds[nextIdx],
                                                        title = "",
                                                        loggedIn = loggedIn,
                                                    )
                                                },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                        ) {
                                            Icon(
                                                SolarIcons.LineDuotone.SkipNext.imageVector,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.str_manra_next_chapter))
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick =
                                            hapticClick {
                                                viewModel.replayChapter()
                                            },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Icon(
                                            SolarIcons.LineDuotone.Restart.imageVector,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.str_manra_read_again))
                                    }
                                    TextButton(onClick = hapticClick(block = onBack)) {
                                        Text(stringResource(R.string.str_back))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top floating glass controls (single horizontal row, matching FloatingTopBar 56.dp back button & actions pill)
        val barSize = 56.dp
        val atStartMsg = stringResource(R.string.str_manra_at_start)
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_back),
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(SolarIcons.LineDuotone.ArrowLeft.imageVector, contentDescription = null, tint = cs.onSurface)
            }
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty() && !finished) {
                Row(
                    modifier =
                        Modifier
                            .height(barSize)
                            .animateContentSize(
                                animationSpec =
                                    tween(
                                        durationMillis = AppMotion.AOIGRAM_TOOLBAR_MS,
                                        easing = AppMotion.EaseOutQuint,
                                    ),
                            ).barGlass(glassStyle, backdrop, CircleShape, cs.surfaceContainer)
                            .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides cs.onSurface,
                        LocalBlurBackdrop provides backdrop,
                    ) {
                        DetailActionButton(
                            enabled = true,
                            onClick =
                                hapticClick {
                                    if (lineIndex > 0) {
                                        viewModel.previousLine()
                                    } else {
                                        snackbar.show(scope, atStartMsg)
                                    }
                                },
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.SkipPrevious.imageVector,
                                contentDescription = null,
                                tint = cs.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DetailActionButton(
                            enabled = true,
                            onClick = hapticClick { autoPlay = !autoPlay },
                        ) {
                            Icon(
                                imageVector = if (autoPlay) SolarIcons.LineDuotone.Pause.imageVector else SolarIcons.LineDuotone.Play.imageVector,
                                contentDescription =
                                    stringResource(
                                        if (autoPlay) R.string.str_autoplay_on else R.string.str_autoplay_off,
                                    ),
                                tint = if (autoPlay) cs.primary else cs.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DetailActionButton(
                            enabled = true,
                            onClick =
                                hapticClick {
                                    autoPlay = false
                                    viewModel.replayChapter()
                                },
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.Restart.imageVector,
                                contentDescription = stringResource(R.string.str_manra_read_again),
                                tint = cs.onSurface,
                            )
                        }
                        DetailActionButton(
                            enabled = true,
                            onClick = hapticClick { soundEnabled = !soundEnabled },
                        ) {
                            Icon(
                                if (soundEnabled) {
                                    SolarIcons.LineDuotone.VolumeLoud.imageVector
                                } else {
                                    SolarIcons.LineDuotone.VolumeCross.imageVector
                                },
                                contentDescription = null,
                                tint = cs.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Bottom-left comments button matching 56.dp floating glass size
        if (!finished && !isChoiceStep) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_comments),
                onClick = hapticClick { showComments = true },
                backdrop = backdrop,
                size = barSize,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = bottomInset + 16.dp),
            ) {
                Icon(SolarIcons.LineDuotone.ChatRoundLine.imageVector, contentDescription = null, tint = cs.onSurface)
            }
        }

        // Bottom-right chapter like button matching 56.dp floating glass size
        if (!finished && lines.isNotEmpty() && !isChoiceStep) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_like),
                onClick = hapticClick { toggleChapterLike() },
                backdrop = backdrop,
                size = barSize,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottomInset + 16.dp),
            ) {
                Icon(
                    imageVector = if (chapterLiked) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                    contentDescription = null,
                    tint = if (chapterLiked) cs.error else cs.onSurface,
                )
            }
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = statusTop + 66.dp),
        )
    }

    if (showComments) {
        ManraChapterCommentsSheet(
            chapterId = activeChapterId,
            ui = ui,
            viewModel = viewModel,
            loggedIn = loggedIn,
            onDismiss = { showComments = false },
            onNeedLogin = onNeedLogin,
            onOpenUserProfile = { uid, uname -> onOpenUserProfile(uid, uname.orEmpty()) },
        )
    }
}

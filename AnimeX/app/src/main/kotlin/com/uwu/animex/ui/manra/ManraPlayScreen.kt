@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraChapterComment
import com.uwu.animex.data.manra.ManraChoice
import com.uwu.animex.data.manra.ManraLine
import com.uwu.animex.data.manra.ManraLineType
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.discussion.CommentInputBar
import com.uwu.animex.ui.discussion.DiscussionRow
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.blur.layerBackdrop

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
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()

    var activeChapterIdx by remember(initialChapterId) { mutableIntStateOf(initialChapterIndex) }
    var activeChapterId by remember(initialChapterId) { mutableStateOf(initialChapterId) }
    var activeChapterTitle by remember(initialChapterId) { mutableStateOf(initialChapterTitle) }
    var lines by remember(activeChapterId) { mutableStateOf<List<ManraLine>>(emptyList()) }
    var lineIndex by remember(activeChapterId) { mutableIntStateOf(0) }
    var loading by remember(activeChapterId) { mutableStateOf(true) }
    var choosing by remember(activeChapterId) { mutableStateOf(false) }
    var error by remember(activeChapterId) { mutableStateOf<String?>(null) }
    var finished by remember(activeChapterId) { mutableStateOf(false) }

    var chapterLiked by remember(activeChapterId) { mutableStateOf(false) }
    var chapterLikes by remember(activeChapterId) { mutableIntStateOf(0) }
    var commentCount by remember(activeChapterId) { mutableIntStateOf(0) }
    var likeBusy by remember(activeChapterId) { mutableStateOf(false) }

    var soundEnabled by remember { mutableStateOf(true) }
    var autoPlay by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }

    var lastBg by remember(activeChapterId) { mutableStateOf<String?>(null) }
    var lastSprite by remember(activeChapterId) { mutableStateOf<String?>(null) }
    var currentBgmUrl by remember(activeChapterId) { mutableStateOf<String?>(null) }

    val bgmPlayer = remember { MediaPlayer() }
    var bgmPreparedUrl by remember { mutableStateOf<String?>(null) }
    var bgmReady by remember { mutableStateOf(false) }

    val currentLine = lines.getOrNull(lineIndex)
    val isVideoLine = currentLine?.type == ManraLineType.VIDEO_SHORT && !currentLine.videoUrl.isNullOrBlank()
    val videoMutesBgm = isVideoLine && currentLine.videoUseSound

    DisposableEffect(Unit) {
        onDispose {
            try {
                if (bgmPlayer.isPlaying) bgmPlayer.stop()
                bgmPlayer.release()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(currentBgmUrl, soundEnabled, videoMutesBgm) {
        val targetUrl = currentBgmUrl?.takeIf { it.isNotBlank() }
        if (targetUrl == null) {
            try {
                if (bgmPlayer.isPlaying) bgmPlayer.pause()
            } catch (_: Throwable) {
            }
            return@LaunchedEffect
        }
        val effectiveVolume = if (soundEnabled && !videoMutesBgm) MANRA_BGM_VOLUME else 0f
        if (targetUrl == bgmPreparedUrl && bgmReady) {
            try {
                bgmPlayer.setVolume(effectiveVolume, effectiveVolume)
                if (effectiveVolume > 0f && !bgmPlayer.isPlaying) bgmPlayer.start()
                if (effectiveVolume == 0f && bgmPlayer.isPlaying) bgmPlayer.pause()
            } catch (_: Throwable) {
            }
            return@LaunchedEffect
        }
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
                val vol = if (soundEnabled && !videoMutesBgm) MANRA_BGM_VOLUME else 0f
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

    fun loadChapter(
        chId: String,
        resetStart: Boolean,
    ) {
        scope.launch {
            loading = true
            error = null
            finished = false
            lastBg = null
            lastSprite = null
            currentBgmUrl = null
            val (playResult, progress) =
                coroutineScope {
                    val progJob =
                        if (!resetStart && loggedIn) {
                            async {
                                withTimeoutOrNull(1_500L) {
                                    runSuspendCatching { ManraApi.getProgress(manraId) }.getOrNull()
                                }
                            }
                        } else {
                            null
                        }
                    val playRes = runSuspendCatching { ManraApi.playChapter(chId) }
                    val prog =
                        if (playRes.isSuccess) {
                            progJob?.await()
                        } else {
                            progJob?.cancel()
                            null
                        }
                    playRes to prog
                }
            playResult
                .onSuccess { playData ->
                    lines = playData.lines
                    chapterLiked = playData.chapterLiked
                    chapterLikes = playData.chapterLikes
                    commentCount = playData.commentCount
                    var startIdx = 0
                    if (progress != null &&
                        playData.lines.isNotEmpty() &&
                        (progress.chapterId.isBlank() || progress.chapterId == chId)
                    ) {
                        val byId =
                            progress.lastLineId.takeIf { it.isNotBlank() }?.let { lid ->
                                playData.lines.indexOfFirst { it.id == lid }
                            } ?: -1
                        val bySeq =
                            if (byId < 0 && progress.lastLineSequence > 0) {
                                playData.lines.indexOfFirst { it.sequence >= progress.lastLineSequence }
                            } else {
                                -1
                            }
                        val resolved = if (byId >= 0) byId else bySeq
                        if (resolved in playData.lines.indices) startIdx = resolved
                    }
                    lineIndex = startIdx
                    loading = false
                    launch { runSuspendCatching { ManraApi.recordChapterView(chId) } }
                }.onFailure { err ->
                    error = err.message ?: AppStrings.get(R.string.str_manra_chapter_load_failed)
                    loading = false
                }
        }
    }

    LaunchedEffect(activeChapterId) {
        loadChapter(activeChapterId, resetStart = startFromBeginning)
    }

    // Update persistent background, sprite, BGM, and prefetch upcoming 5 lines
    LaunchedEffect(lines, lineIndex) {
        val line = lines.getOrNull(lineIndex) ?: return@LaunchedEffect
        if (!line.imageBgUrl.isNullOrBlank()) lastBg = line.imageBgUrl
        if (!line.soundBgUrl.isNullOrBlank()) currentBgmUrl = line.soundBgUrl
        lastSprite =
            when (line.type) {
                ManraLineType.NPC_DIALOG, ManraLineType.NPC_ACTION, ManraLineType.NPC_ONLY ->
                    line.imageNpcUrl?.takeIf { it.isNotBlank() } ?: lastSprite
                ManraLineType.BG_ONLY, ManraLineType.VIDEO_SHORT -> null
                else -> if (!line.imageNpcUrl.isNullOrBlank()) line.imageNpcUrl else null
            }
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
        val shouldSave = lineIndex == 0 || lineIndex % 5 == 0 || lineIndex == lines.lastIndex
        if (loggedIn && line.id.isNotBlank() && shouldSave) {
            launch {
                runSuspendCatching {
                    ManraApi.saveProgress(
                        manraId = manraId,
                        chapterId = activeChapterId,
                        lineId = line.id,
                        sequence = line.sequence,
                    )
                }
            }
        }
    }

    val fullText = currentLine?.text.orEmpty()
    var revealedCount by remember(lineIndex, fullText) { mutableIntStateOf(0) }
    val typingDone = revealedCount >= fullText.length

    fun finishCurrentChapter() {
        finished = true
        val last = lines.lastOrNull()
        if (loggedIn && last != null && last.id.isNotBlank()) {
            scope.launch {
                runSuspendCatching {
                    ManraApi.finishChapter(
                        manraId = manraId,
                        chapterId = activeChapterId,
                        lineId = last.id,
                        sequence = last.sequence,
                    )
                }
            }
        }
    }

    fun advanceLine() {
        if (lines.isEmpty() || choosing || finished) return
        if (lineIndex < lines.lastIndex) {
            lineIndex += 1
        } else {
            finishCurrentChapter()
        }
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
        val line = currentLine ?: return
        if (choosing) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        scope.launch {
            choosing = true
            runSuspendCatching {
                ManraApi.chooseLine(
                    manraId = manraId,
                    chapterId = activeChapterId,
                    lineId = line.id,
                    choiceId = choice.id,
                )
            }.onSuccess { appended ->
                if (appended.isNotEmpty()) {
                    val before = lines.take(lineIndex + 1)
                    val existingIds = before.mapTo(HashSet()) { it.id }
                    val fresh = appended.filter { it.id.isBlank() || existingIds.add(it.id) }
                    if (fresh.isNotEmpty()) {
                        lines = before + fresh
                        lineIndex += 1
                    } else {
                        advanceLine()
                    }
                } else {
                    advanceLine()
                }
            }.onFailure { err ->
                snackbar.show(scope, err.message ?: AppStrings.get(R.string.str_manra_choice_send_failed))
            }
            choosing = false
        }
    }

    fun toggleChapterLike() {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        if (likeBusy) return
        scope.launch {
            likeBusy = true
            runSuspendCatching { ManraApi.toggleChapterLike(activeChapterId) }
                .onSuccess { (liked, count) ->
                    chapterLiked = liked
                    if (count != null) {
                        chapterLikes = count
                    } else {
                        chapterLikes = (chapterLikes + if (liked) 1 else -1).coerceAtLeast(0)
                    }
                }.onFailure { err ->
                    snackbar.show(scope, err.message ?: AppStrings.get(R.string.str_manra_chapter_like_failed))
                }
            likeBusy = false
        }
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
                        message = error ?: stringResource(R.string.str_manra_chapter_load_failed),
                        onRetry = { loadChapter(activeChapterId, resetStart = false) },
                    )
                }
                lines.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedEmptyState(
                            icon = Icons.Outlined.Replay,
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
                                                    Icons.Filled.Favorite
                                                } else {
                                                    Icons.Outlined.FavoriteBorder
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
                                                Icons.AutoMirrored.Outlined.Comment,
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
                                                    activeChapterIdx = nextIdx
                                                    activeChapterTitle = ""
                                                    activeChapterId = chapterIds[nextIdx]
                                                },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                        ) {
                                            Icon(Icons.Outlined.SkipNext, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.str_manra_next_chapter))
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick =
                                            hapticClick {
                                                finished = false
                                                lineIndex = 0
                                            },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Icon(Icons.Outlined.Replay, contentDescription = null)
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

        // Top floating glass controls (single horizontal row, matching FloatingTopBar 56.dp back button)
        val barSize = 56.dp
        val atStartMsg = stringResource(R.string.str_manra_at_start)
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_back),
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = cs.onSurface)
            }
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty() && !finished) {
                FloatingGlassButton(
                    contentDescription = null,
                    onClick =
                        hapticClick {
                            if (lineIndex > 0) {
                                lineIndex = (lineIndex - 1).coerceAtLeast(0)
                            } else {
                                snackbar.show(scope, atStartMsg)
                            }
                        },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = null, tint = cs.onSurface)
                }
                FloatingGlassButton(
                    contentDescription =
                        stringResource(
                            if (autoPlay) R.string.str_autoplay_on else R.string.str_autoplay_off,
                        ),
                    onClick = hapticClick { autoPlay = !autoPlay },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(
                        imageVector = if (autoPlay) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = if (autoPlay) cs.primary else cs.onSurface,
                    )
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_manra_read_again),
                    onClick =
                        hapticClick {
                            autoPlay = false
                            finished = false
                            lineIndex = 0
                        },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, tint = cs.onSurface)
                }
                FloatingGlassButton(
                    contentDescription = null,
                    onClick = hapticClick { soundEnabled = !soundEnabled },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(
                        if (soundEnabled) {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        },
                        contentDescription = null,
                        tint = cs.onSurface,
                    )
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
                Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, tint = cs.onSurface)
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
                    imageVector = if (chapterLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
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
            loggedIn = loggedIn,
            onDismiss = { showComments = false },
            onNeedLogin = onNeedLogin,
            onOpenUserProfile = { uid, uname -> onOpenUserProfile(uid, uname.orEmpty()) },
            onCountChanged = { commentCount = it },
        )
    }
}

@Composable
private fun ManraNarrationCard(
    text: String,
    fullText: String,
    isAtmospheric: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val containerColor =
        if (isAtmospheric) {
            Color.Black.copy(alpha = 0.64f)
        } else {
            cs.surfaceContainerHigh.copy(alpha = 0.92f)
        }
    val borderColor =
        if (isAtmospheric) {
            Color.White.copy(alpha = 0.16f)
        } else {
            cs.primary.copy(alpha = 0.42f)
        }
    val textColor = if (isAtmospheric) Color.White else cs.onSurface
    val textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp)
    val fontStyle = if (isAtmospheric) FontStyle.Italic else FontStyle.Normal

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = if (isAtmospheric) 4.dp else 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
            Text(
                text = fullText,
                style = textStyle,
                fontStyle = fontStyle,
                color = textColor,
                modifier = Modifier.alpha(0f),
            )
            Text(
                text = text,
                style = textStyle,
                fontStyle = fontStyle,
                color = textColor,
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ManraShortVideoLayer(
    url: String,
    useSound: Boolean,
    onEnded: () -> Unit,
    onError: () -> Unit,
) {
    val context = LocalContext.current
    val player =
        remember(url) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = Player.REPEAT_MODE_OFF
                volume = if (useSound) 1f else 0f
                prepare()
                playWhenReady = true
            }
        }

    LaunchedEffect(player, useSound) {
        player.volume = if (useSound) 1f else 0f
    }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) onEnded()
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    onError()
                }
            }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun ManraChapterCommentsSheet(
    chapterId: String,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String?) -> Unit,
    onCountChanged: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val session by UserSession.user.collectAsStateWithLifecycle()
    val draftState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    var items by remember(chapterId) { mutableStateOf<List<ManraChapterComment>>(emptyList()) }
    var loading by remember(chapterId) { mutableStateOf(true) }
    var loadingMore by remember(chapterId) { mutableStateOf(false) }
    var sending by remember(chapterId) { mutableStateOf(false) }
    var reactingId by remember(chapterId) { mutableStateOf<String?>(null) }
    var page by remember(chapterId) { mutableIntStateOf(1) }
    var hasMore by remember(chapterId) { mutableStateOf(false) }
    var error by remember(chapterId) { mutableStateOf<String?>(null) }

    fun load(reset: Boolean) {
        if (!reset && (loading || loadingMore || !hasMore)) return
        scope.launch {
            if (reset) {
                loading = true
                error = null
            } else {
                loadingMore = true
            }
            val targetPage = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.chapterComments(chapterId, page = targetPage) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                        hasMore = res.hasMore
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        val added = res.items.filter { seen.add(it.id) }
                        items = items + added
                        page = targetPage
                        hasMore = res.hasMore && added.isNotEmpty()
                    }
                    onCountChanged(items.size)
                }.onFailure { err ->
                    if (items.isEmpty()) {
                        error = err.message ?: AppStrings.get(R.string.str_manra_comments_load_failed)
                    } else {
                        snackbar.show(scope, err.message ?: AppStrings.get(R.string.str_manra_comments_load_failed))
                    }
                }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(chapterId) { load(reset = true) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3 && hasMore && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) load(reset = false)
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 560.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    AppStrings.get(R.string.str_comments),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = hapticClick(block = onDismiss)) {
                    Icon(Icons.Outlined.Close, contentDescription = null)
                }
            }
            HorizontalDivider(color = cs.outlineVariant)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        DiscussionListPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(message = error!!, onRetry = { load(reset = true) })
                    }
                    items.isEmpty() -> {
                        AnimatedEmptyState(
                            icon = Icons.Outlined.Forum,
                            title = AppStrings.get(R.string.str_no_comments_yet),
                            message = AppStrings.get(R.string.str_be_the_first),
                        )
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items, key = { index, c -> c.id.ifBlank { "item-$index" } }) { _, item ->
                                val discussion =
                                    remember(item) {
                                        UserApi.Discussion(
                                            id = item.id,
                                            userId = item.userId,
                                            username = item.username,
                                            pokemon = item.pokemon,
                                            text = item.text,
                                            time = item.time,
                                            likeCount = item.likeCount.toString(),
                                            dislikeCount = item.dislikeCount.toString(),
                                            reaction =
                                                when {
                                                    item.liked -> "Y"
                                                    item.disliked -> "N"
                                                    else -> "-"
                                                },
                                        )
                                    }
                                DiscussionRow(
                                    discussion = discussion,
                                    currentUserId = session?.id,
                                    loggedIn = loggedIn,
                                    isEpisode = true,
                                    socialActions = true,
                                    readOnly = true,
                                    allowReactions = true,
                                    actionBusy = sending || reactingId == item.id,
                                    thread = null,
                                    onToggleReplies = {},
                                    onStartReply = {},
                                    onEdit = { _, _, _ -> },
                                    onDelete = { _, _ -> },
                                    onReport = { _, _ -> },
                                    onReact = { _, reaction ->
                                        if (!loggedIn) {
                                            onNeedLogin()
                                            return@DiscussionRow
                                        }
                                        if (reactingId != null) return@DiscussionRow
                                        val isLike =
                                            when (reaction) {
                                                "Y" -> true
                                                "N" -> false
                                                else -> item.liked
                                            }
                                        scope.launch {
                                            reactingId = item.id
                                            runSuspendCatching {
                                                ManraApi.reactChapterComment(
                                                    commentId = item.id,
                                                    like = isLike,
                                                    current = item,
                                                )
                                            }.onSuccess { updated ->
                                                items =
                                                    items.map { existing ->
                                                        if (existing.id == updated.id) updated else existing
                                                    }
                                            }.onFailure { err ->
                                                snackbar.show(
                                                    scope,
                                                    err.message
                                                        ?: AppStrings.get(R.string.str_manra_comment_react_failed),
                                                )
                                            }
                                            reactingId = null
                                        }
                                    },
                                    onOpenProfile = { uid, uname, _ -> onOpenUserProfile(uid, uname) },
                                    modifier = animateItemExpressive(),
                                )
                            }
                            if (loadingMore) {
                                item(key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(Modifier.size(36.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                FloatingBulletinHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
            }
            CommentInputBar(
                draftState = draftState,
                loggedIn = loggedIn,
                sending = sending,
                username = session?.username,
                placeholder = AppStrings.get(R.string.str_write_a_comment),
                replyTo = null,
                onCancelReply = {},
                focusRequester = focusRequester,
                onNeedLogin = onNeedLogin,
                onSend = { text ->
                    if (sending) return@CommentInputBar
                    scope.launch {
                        sending = true
                        runSuspendCatching { ManraApi.sendChapterComment(chapterId, text) }
                            .onSuccess {
                                draftState.clearText()
                                load(reset = true)
                                try {
                                    listState.requestScrollToItem(0)
                                } catch (_: Throwable) {
                                }
                            }.onFailure { err ->
                                snackbar.show(
                                    scope,
                                    err.message ?: AppStrings.get(R.string.str_manra_comment_send_failed),
                                )
                            }
                        sending = false
                    }
                },
            )
        }
    }
}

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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraChapterComment
import com.uwu.animex.data.manra.ManraChoice
import com.uwu.animex.data.manra.ManraLine
import com.uwu.animex.data.manra.ManraLineType
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MANRA_TYPEWRITER_MS = 20L
private const val MANRA_AUTOPLAY_PAUSE_MS = 1800L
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
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)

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
            runSuspendCatching { ManraApi.playChapter(chId) }
                .onSuccess { playData ->
                    lines = playData.lines
                    chapterLiked = playData.chapterLiked
                    chapterLikes = playData.chapterLikes
                    commentCount = playData.commentCount
                    var startIdx = 0
                    if (!resetStart && loggedIn && playData.lines.isNotEmpty()) {
                        val prog = runSuspendCatching { ManraApi.getProgress(manraId) }.getOrNull()
                        if (prog != null && (prog.chapterId.isBlank() || prog.chapterId == chId)) {
                            val byId =
                                prog.lastLineId.takeIf { it.isNotBlank() }?.let { lid ->
                                    playData.lines.indexOfFirst { it.id == lid }
                                } ?: -1
                            val bySeq =
                                if (byId < 0 && prog.lastLineSequence > 0) {
                                    playData.lines.indexOfFirst { it.sequence >= prog.lastLineSequence }
                                } else {
                                    -1
                                }
                            val resolved = if (byId >= 0) byId else bySeq
                            if (resolved in playData.lines.indices) startIdx = resolved
                        }
                    }
                    lineIndex = startIdx
                    runSuspendCatching { ManraApi.recordChapterView(chId) }
                }.onFailure { err ->
                    error = err.message ?: "Gagal memuat chapter"
                }
            loading = false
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

    fun finishCurrentChapter() {
        finished = true
        autoPlay = false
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

    LaunchedEffect(autoPlay, typingDone, lineIndex, isChoiceStep, isVideoLine, finished, showComments) {
        if (!autoPlay || !typingDone || isChoiceStep || isVideoLine || finished || showComments || loading) {
            return@LaunchedEffect
        }
        delay(MANRA_AUTOPLAY_PAUSE_MS)
        if (autoPlay && !finished && !isChoiceStep) {
            advanceLine()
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
                snackbar.show(scope, err.message ?: "Gagal mengirim pilihan")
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
                    snackbar.show(scope, err.message ?: "Gagal menyukai chapter")
                }
            likeBusy = false
        }
    }

    val statusTop = stableStatusBarTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasNextChapter = chapterIds.isNotEmpty() && activeChapterIdx + 1 in chapterIds.indices

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }
            error != null && lines.isEmpty() -> {
                ErrorState(
                    message = error ?: "Gagal memuat chapter",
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
                            snackbar.show(scope, "Video belum tersedia. Tekan layar untuk lanjut.")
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
                                .fillMaxHeight(0.68f),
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
                                    ManraNarrationCard(text = fullText, isAtmospheric = false)
                                    Spacer(Modifier.height(4.dp))
                                }
                                currentLine.choices.forEach { choice ->
                                    Surface(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable(
                                                    enabled = !choosing,
                                                    onClick = hapticClick { submitChoice(choice) },
                                                ),
                                        shape = RoundedCornerShape(20.dp),
                                        color = cs.surfaceContainerHigh.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                                    ) {
                                        Text(
                                            text = choice.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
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
                                        isAtmospheric = currentLine.type == ManraLineType.ATMOSPHERIC,
                                    )
                                }
                            }
                        }
                        currentLine?.type == ManraLineType.NPC_DIALOG ||
                            currentLine?.type == ManraLineType.NPC_ACTION -> {
                            if (fullText.isNotBlank()) {
                                val isAction = currentLine.type == ManraLineType.NPC_ACTION
                                val bubbleShape =
                                    remember(isAction) {
                                        ManraSpeechBubbleShape(showPointer = !isAction)
                                    }
                                Box(
                                    modifier =
                                        Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .padding(top = statusTop + 108.dp, start = 20.dp, end = 20.dp),
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = bubbleShape,
                                        color = cs.surfaceContainer.copy(alpha = 0.92f),
                                        border = BorderStroke(1.2.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                    ) {
                                        Column(
                                            modifier =
                                                Modifier.padding(
                                                    start = 18.dp,
                                                    end = 18.dp,
                                                    top = 14.dp,
                                                    bottom = if (isAction) 16.dp else 26.dp,
                                                ),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = shownText,
                                                style =
                                                    MaterialTheme.typography.bodyLarge.copy(
                                                        lineHeight = 24.sp,
                                                        fontStyle =
                                                            if (isAction) FontStyle.Italic else FontStyle.Normal,
                                                    ),
                                                color = cs.onSurface,
                                            )
                                            if (currentLine.npcName.isNotBlank() && !isAction) {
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
                                            if (chapterLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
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

        // Top floating glass controls
        val barSize = 48.dp
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_back),
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = cs.onSurface)
            }
            if (lines.isNotEmpty()) {
                Surface(
                    modifier =
                        Modifier
                            .height(barSize)
                            .barGlass(
                                glassStyle,
                                backdrop,
                                CircleShape,
                                cs.surfaceContainer,
                                strokeCornerRadius = barSize / 2,
                            ).clip(CircleShape),
                    color = Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${(lineIndex + 1).coerceAtMost(lines.size)}/${lines.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty() && !finished) {
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_manra_prev_line),
                    onClick =
                        hapticClick {
                            if (lineIndex > 0) {
                                lineIndex -= 1
                            } else {
                                snackbar.show(scope, "Sudah di awal line.")
                            }
                        },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = null, tint = cs.onSurface)
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_manra_autoplay),
                    onClick = hapticClick { autoPlay = !autoPlay },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(
                        if (autoPlay) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = if (autoPlay) cs.primary else cs.onSurface,
                    )
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_manra_sound),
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
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_manra_comments),
                onClick = hapticClick { showComments = true },
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, tint = cs.onSurface)
            }
        }

        // Bottom-right subtle chapter like pill during reading
        if (!finished && lines.isNotEmpty() && !isChoiceStep) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_like),
                onClick = hapticClick { toggleChapterLike() },
                backdrop = backdrop,
                size = 44.dp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottomInset + 16.dp),
            ) {
                Icon(
                    imageVector = if (chapterLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (chapterLiked) cs.error else cs.onSurface,
                    modifier = Modifier.size(20.dp),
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
            onCommentCountChange = { commentCount = it },
            onOpenUserProfile = onOpenUserProfile,
        )
    }
}

@Composable
private fun ManraNarrationCard(
    text: String,
    isAtmospheric: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color =
            if (isAtmospheric) {
                Color.Black.copy(alpha = 0.65f)
            } else {
                cs.surfaceContainer.copy(alpha = 0.92f)
            },
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Text(
            text = text,
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 25.sp,
                    fontStyle = if (isAtmospheric) FontStyle.Italic else FontStyle.Normal,
                ),
            color = if (isAtmospheric) Color.White else cs.onSurface,
            textAlign = if (isAtmospheric) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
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
    onCommentCountChange: (Int) -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val draftState = rememberTextFieldState()

    var items by remember(chapterId) { mutableStateOf<List<ManraChapterComment>>(emptyList()) }
    var page by remember(chapterId) { mutableIntStateOf(1) }
    var hasMore by remember(chapterId) { mutableStateOf(false) }
    var loading by remember(chapterId) { mutableStateOf(true) }
    var sending by remember(chapterId) { mutableStateOf(false) }
    var error by remember(chapterId) { mutableStateOf<String?>(null) }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) loading = true
            val target = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.chapterComments(chapterId, page = target) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        items = items + res.items.filter { seen.add(it.id) }
                        page = target
                    }
                    hasMore = res.hasMore
                    onCommentCountChange(res.total.coerceAtLeast(items.size))
                    error = null
                }.onFailure { err ->
                    if (items.isEmpty()) error = err.message ?: "Gagal memuat komentar"
                }
            loading = false
        }
    }

    LaunchedEffect(chapterId) { load(reset = true) }

    fun send() {
        val text = draftState.text.toString().trim()
        if (text.isEmpty() || sending) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        scope.launch {
            sending = true
            runSuspendCatching { ManraApi.sendChapterComment(chapterId, text) }
                .onSuccess {
                    draftState.clearText()
                    load(reset = true)
                }
            sending = false
        }
    }

    fun toggleReaction(
        comment: ManraChapterComment,
        isLike: Boolean,
    ) {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        val updated =
            items.map { item ->
                if (item.id != comment.id) {
                    item
                } else if (isLike) {
                    val nextLiked = !item.liked
                    item.copy(
                        liked = nextLiked,
                        likeCount = (item.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0),
                        disliked = if (nextLiked) false else item.disliked,
                        dislikeCount =
                            if (nextLiked && item.disliked) {
                                (item.dislikeCount - 1).coerceAtLeast(0)
                            } else {
                                item.dislikeCount
                            },
                    )
                } else {
                    val nextDisliked = !item.disliked
                    item.copy(
                        disliked = nextDisliked,
                        dislikeCount = (item.dislikeCount + if (nextDisliked) 1 else -1).coerceAtLeast(0),
                        liked = if (nextDisliked) false else item.liked,
                        likeCount =
                            if (nextDisliked && item.liked) {
                                (item.likeCount - 1).coerceAtLeast(0)
                            } else {
                                item.likeCount
                            },
                    )
                }
            }
        items = updated
        scope.launch {
            runSuspendCatching {
                if (isLike) {
                    ManraApi.likeChapterComment(comment.id)
                } else {
                    ManraApi.dislikeChapterComment(comment.id)
                }
            }
        }
    }

    val imeBottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 360.dp, max = 580.dp)
                    .padding(bottom = imeBottom),
        ) {
            Text(
                text = "${stringResource(R.string.str_manra_comments)} (${items.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(message = error!!, onRetry = { load(reset = true) })
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.AutoMirrored.Outlined.Comment,
                                title = stringResource(R.string.str_manra_comments_empty),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(items, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = cs.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        UserAvatar(
                                            username = item.username,
                                            size = 36.dp,
                                            pokemon = item.pokemon,
                                            modifier =
                                                if (item.userId.isNotBlank() && item.userId != "0") {
                                                    Modifier.clickable {
                                                        onOpenUserProfile(item.userId, item.username)
                                                    }
                                                } else {
                                                    Modifier
                                                },
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = item.username,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (item.time.isNotBlank()) {
                                                    Text(
                                                        text = item.time,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = item.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = cs.onSurface,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Row(
                                                    modifier =
                                                        Modifier
                                                            .clip(CircleShape)
                                                            .clickable(
                                                                onClick =
                                                                    hapticClick {
                                                                        toggleReaction(item, isLike = true)
                                                                    },
                                                            ).padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector =
                                                            if (item.liked) {
                                                                Icons.Filled.ThumbUp
                                                            } else {
                                                                Icons.Outlined.ThumbUp
                                                            },
                                                        contentDescription = null,
                                                        tint = if (item.liked) cs.primary else cs.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Text(
                                                        text = item.likeCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
                                                    )
                                                }
                                                Row(
                                                    modifier =
                                                        Modifier
                                                            .clip(CircleShape)
                                                            .clickable(
                                                                onClick =
                                                                    hapticClick {
                                                                        toggleReaction(item, isLike = false)
                                                                    },
                                                            ).padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector =
                                                            if (item.disliked) {
                                                                Icons.Filled.ThumbDown
                                                            } else {
                                                                Icons.Outlined.ThumbDown
                                                            },
                                                        contentDescription = null,
                                                        tint = if (item.disliked) cs.error else cs.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Text(
                                                        text = item.dislikeCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (hasMore) {
                                item(key = "load-more") {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        TextButton(onClick = { load(reset = false) }) {
                                            Text(stringResource(R.string.str_load_more))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerHigh,
                ) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        BasicTextField(
                            state = draftState,
                            enabled = !sending,
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(cs.primary),
                            modifier = Modifier.fillMaxWidth(),
                            decorator = { inner ->
                                if (draftState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.str_manra_write_comment),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                }
                IconButton(
                    enabled = !sending && draftState.text.isNotBlank(),
                    onClick = hapticClick { send() },
                ) {
                    if (sending) {
                        AppLoadingIndicator(Modifier.size(22.dp))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Outlined.Send,
                            contentDescription = stringResource(R.string.str_send),
                            tint =
                                if (draftState.text.isNotBlank()) {
                                    cs.primary
                                } else {
                                    cs.onSurface.copy(alpha = 0.38f)
                                },
                        )
                    }
                }
            }
        }
    }
}

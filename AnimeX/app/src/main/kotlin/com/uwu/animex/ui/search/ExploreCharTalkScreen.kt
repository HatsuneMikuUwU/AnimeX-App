@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.user.NpcTalkChoice
import com.uwu.animex.data.user.NpcTalkLine
import com.uwu.animex.data.user.NpcTalkSession
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.profile.LoginPrompt
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TYPEWRITER_CHAR_DELAY_MS = 22L

private data class TalkLogEntry(
    val speaker: String,
    val text: String,
    val isUser: Boolean = false,
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun ExploreCharTalkScreen(
    npcId: String,
    npcName: String = "",
    npcImage: String = "",
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit = { _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()

    var loading by remember(npcId) { mutableStateOf(true) }
    var sending by remember(npcId) { mutableStateOf(false) }
    var error by remember(npcId) { mutableStateOf<String?>(null) }
    var session by remember(npcId) { mutableStateOf<NpcTalkSession?>(null) }
    var lineIndex by remember(npcId) { mutableIntStateOf(0) }
    var lastBg by remember(npcId) { mutableStateOf<String?>(null) }
    var lastSprite by remember(npcId) { mutableStateOf<String?>(null) }
    var pendingPlayerText by remember(npcId) { mutableStateOf<String?>(null) }
    var log by remember(npcId) { mutableStateOf<List<TalkLogEntry>>(emptyList()) }
    var showLogSheet by remember(npcId) { mutableStateOf(false) }
    var showChatInput by remember(npcId) { mutableStateOf(false) }

    val draftState = rememberTextFieldState()
    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(showChatInput) {
        if (showChatInput) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun appendLinesToLog(lines: List<NpcTalkLine>) {
        val added =
            lines
                .filter { it.text.isNotBlank() }
                .map { line ->
                    TalkLogEntry(
                        speaker = line.speakerName.ifBlank { npcName.ifBlank { "Narasi" } },
                        text = line.text,
                    )
                }
        if (added.isNotEmpty()) {
            log = (log + added).takeLast(60)
        }
    }

    fun initTalk() {
        if (!animeinAccountEnabled || !loggedIn) {
            loading = false
            return
        }
        scope.launch {
            loading = true
            error = null
            runSuspendCatching { UserApi.npcTalkInit(npcId) }
                .onSuccess { next ->
                    session = next
                    lineIndex = 0
                    next.lines.firstOrNull()?.let { first ->
                        if (!first.imageBg.isNullOrBlank()) lastBg = first.imageBg
                        lastSprite =
                            if (first.type in setOf("NPC_DIALOG", "NPC_ACTION", "NPC_ONLY")) {
                                first.npcImage?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            }
                    }
                    appendLinesToLog(next.lines)
                }.onFailure { err ->
                    error = err.message ?: "Gagal memulai obrolan karakter"
                }
            loading = false
        }
    }

    fun submitChoice(choice: NpcTalkChoice) {
        val current = session ?: return
        if (sending) return
        scope.launch {
            sending = true
            val spoken = choice.text.ifBlank { choice.flag }
            pendingPlayerText = spoken
            if (spoken.isNotBlank()) {
                log = (log + TalkLogEntry(speaker = "Kamu", text = spoken, isUser = true)).takeLast(60)
            }
            runSuspendCatching {
                UserApi.npcTalkChoose(
                    npcId = npcId,
                    eventId = current.eventId,
                    flag = choice.flag,
                    current = current,
                )
            }.onSuccess { next ->
                session = next
                lineIndex = 0
                pendingPlayerText = null
                appendLinesToLog(next.lines)
            }.onFailure { err ->
                pendingPlayerText = null
                snackbar.show(scope, err.message ?: "Gagal mengirim pilihan")
            }
            sending = false
        }
    }

    fun submitMessage() {
        val current = session ?: return
        val text = draftState.text.toString().trim()
        if (text.isEmpty() || sending) return
        draftState.clearText()
        showChatInput = false
        scope.launch {
            sending = true
            pendingPlayerText = text
            log = (log + TalkLogEntry(speaker = "Kamu", text = text, isUser = true)).takeLast(60)
            runSuspendCatching {
                UserApi.npcTalkSend(
                    npcId = npcId,
                    eventId = current.eventId,
                    text = text,
                    current = current,
                )
            }.onSuccess { next ->
                session = next
                lineIndex = 0
                pendingPlayerText = null
                appendLinesToLog(next.lines)
            }.onFailure { err ->
                pendingPlayerText = null
                snackbar.show(scope, err.message ?: "Gagal mengirim pesan")
            }
            sending = false
        }
    }

    LaunchedEffect(npcId, loggedIn, animeinAccountEnabled) {
        initTalk()
    }

    val currentLines = session?.lines.orEmpty()
    val currentLine = currentLines.getOrNull(lineIndex)

    LaunchedEffect(session, lineIndex) {
        val allLines = session?.lines.orEmpty()
        val line = allLines.getOrNull(lineIndex) ?: return@LaunchedEffect
        line.imageBg?.takeIf { it.isNotBlank() }?.let { lastBg = it }
        when (line.type) {
            "NPC_DIALOG", "NPC_ACTION", "NPC_ONLY" -> {
                line.npcImage?.takeIf { it.isNotBlank() }?.let { lastSprite = it }
            }
            else -> {
                lastSprite = null
            }
        }
        val endIdx = (lineIndex + 5).coerceAtMost(allLines.size)
        val loader = context.imageLoader
        for (i in lineIndex until endIdx) {
            val nextLine = allLines[i]
            nextLine.imageBg?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
            nextLine.npcImage?.takeIf { it.isNotBlank() }?.let { url ->
                loader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
        }
    }

    val fullText = currentLine?.text.orEmpty()
    var revealedCount by remember(currentLine?.id, lineIndex, fullText) { mutableIntStateOf(0) }
    LaunchedEffect(currentLine?.id, lineIndex, fullText) {
        revealedCount = 0
        if (fullText.isEmpty()) return@LaunchedEffect
        for (i in 1..fullText.length) {
            delay(TYPEWRITER_CHAR_DELAY_MS)
            revealedCount = i
        }
    }
    val typingDone = revealedCount >= fullText.length
    val shownText = if (typingDone) fullText else fullText.take(revealedCount)

    val resolvedSpeaker =
        currentLine?.npcName?.takeIf { it.isNotBlank() }
            ?: currentLine?.speakerName?.takeIf { it.isNotBlank() }
            ?: npcName

    val statusTop = stableStatusBarTopPadding()
    val bottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(cs.surfaceContainerLowest)) {
        when {
            !animeinAccountEnabled -> {
                Box(Modifier.fillMaxSize().padding(top = statusTop + 56.dp)) {
                    AnimatedEmptyState(
                        icon = Icons.Outlined.Face,
                        title = npcName.ifBlank { "Karakter" },
                        message = AppStrings.get(R.string.str_animein_account_disabled_reason),
                    )
                }
            }
            !loggedIn -> {
                Box(Modifier.fillMaxSize().padding(top = statusTop + 56.dp)) {
                    LoginPrompt(
                        title = "Login Animein untuk Talk",
                        description =
                            "Masuk dengan akun Animein untuk mengobrol " +
                                "dan menaikkan Heart Level karakter.",
                        buttonText = "Masuk Animein",
                        busy = false,
                        onLogin = onNeedLogin,
                    )
                }
            }
            loading && session == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }
            error != null && session == null -> {
                ErrorState(
                    message = error ?: "Gagal memuat obrolan karakter",
                    onRetry = ::initTalk,
                )
            }
            else -> {
                val activeSession = session
                val hasNextLine = lineIndex < currentLines.lastIndex
                val activeChoices = currentLine?.choices.orEmpty()
                val isChoiceStep =
                    pendingPlayerText == null &&
                        (currentLine?.type == "CHOOSE" || activeChoices.isNotEmpty())
                val isNarrationStep =
                    currentLine?.type == "NARRATION" ||
                        currentLine?.type == "ATMOSPHERIC"
                val isNpcSpeechStep =
                    currentLine != null &&
                        !isChoiceStep &&
                        !isNarrationStep &&
                        currentLine.type != "BG_ONLY" &&
                        currentLine.type != "NPC_ONLY" &&
                        currentLine.text.isNotBlank()
                val isNpcVisibleType =
                    currentLine?.type == "NPC_DIALOG" ||
                        currentLine?.type == "NPC_ACTION" ||
                        currentLine?.type == "NPC_ONLY"
                val showSprite =
                    pendingPlayerText == null &&
                        isNpcVisibleType &&
                        !lastSprite.isNullOrBlank()

                fun handleScreenTap() {
                    if (sending || isChoiceStep || showChatInput) return
                    if (!typingDone) {
                        revealedCount = fullText.length
                    } else if (hasNextLine) {
                        lineIndex = (lineIndex + 1).coerceAtMost(currentLines.lastIndex)
                    }
                }

                Crossfade(targetState = lastBg, label = "npc-bg") { bgUrl ->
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

                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = ::handleScreenTap,
                        ),
                )

                if (showSprite) {
                    Crossfade(
                        targetState = lastSprite,
                        label = "npc-sprite",
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(0.64f),
                    ) { spriteUrl ->
                        AsyncImage(
                            model = spriteUrl,
                            contentDescription = resolvedSpeaker,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                if (isChoiceStep && !sending) {
                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        activeChoices.forEach { choice ->
                            ChoiceCard(
                                choice = choice,
                                enabled = !sending,
                                onClick = { submitChoice(choice) },
                            )
                        }
                    }
                } else if (isNarrationStep && currentLine?.text?.isNotBlank() == true) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                    ) {
                        NarrationBox(
                            text = shownText,
                            fullText = currentLine.text,
                            isAtmospheric = currentLine.type == "ATMOSPHERIC",
                        )
                    }
                } else if (isNpcSpeechStep) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(
                                    top = statusTop + 115.dp,
                                    start = 20.dp,
                                    end = 20.dp,
                                ),
                    ) {
                        NpcSpeechBubble(
                            speaker = resolvedSpeaker,
                            text = shownText,
                            fullText = currentLine?.text.orEmpty(),
                            isAction = currentLine?.type == "NPC_ACTION",
                            heartLevel = activeSession?.heartLevel ?: 0,
                        )
                    }
                }

                val canOpenChat =
                    activeSession?.canTalk == true &&
                        !hasNextLine &&
                        typingDone &&
                        !isChoiceStep &&
                        !sending &&
                        !showChatInput

                AnimatedVisibility(
                    visible = canOpenChat,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f),
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = bottomInset + 20.dp),
                ) {
                    FloatingActionButton(
                        onClick = hapticClick { showChatInput = true },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Ngobrol",
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showChatInput,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = bottomInset + 8.dp),
                ) {
                    val inputHeight = 56.dp
                    val inputShape = RoundedCornerShape(inputHeight / 2)
                    val canSend = !sending && draftState.text.isNotBlank()
                    val placeholder = "Ingin ngobrol apa.."
                    Row(
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        FloatingGlassButton(
                            contentDescription = "Tutup",
                            onClick = hapticClick { showChatInput = false },
                            backdrop = backdrop,
                            size = inputHeight,
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                            )
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = inputHeight)
                                .barGlass(
                                    glassStyle,
                                    backdrop,
                                    inputShape,
                                    cs.surfaceContainer,
                                    strokeCornerRadius = inputHeight / 2,
                                ).clip(inputShape)
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                state = draftState,
                                enabled = !sending,
                                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                                cursorBrush = SolidColor(cs.primary),
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                                decorator = { inner ->
                                    if (draftState.text.isEmpty()) {
                                        Text(
                                            text = placeholder,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                        FloatingGlassButton(
                            contentDescription = "Kirim",
                            onClick = hapticClick { if (canSend) submitMessage() },
                            backdrop = backdrop,
                            size = inputHeight,
                        ) {
                            if (sending) {
                                AppLoadingIndicator(Modifier.size(24.dp))
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    tint = if (canSend) cs.primary else cs.onSurface.copy(alpha = 0.38f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // AnimeX FloatingTopBar-style glass chrome
        val barHeight = 56.dp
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
                contentDescription = "Kembali",
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barHeight,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    tint = cs.onSurface,
                )
            }
            Spacer(Modifier.weight(1f))
            session?.takeIf { animeinAccountEnabled && it.maxHeartUsername.isNotBlank() }?.let { active ->
                val topUserId = active.maxHeartUserId.trim()
                val canOpenTopProfile = topUserId.isNotEmpty()
                Row(
                    modifier =
                        Modifier
                            .height(barHeight)
                            .barGlass(
                                glassStyle,
                                backdrop,
                                CircleShape,
                                cs.surfaceContainer,
                                strokeCornerRadius = barHeight / 2,
                            ).clip(CircleShape)
                            .then(
                                if (canOpenTopProfile) {
                                    Modifier.hapticClick {
                                        onOpenUserProfile(topUserId, active.maxHeartUsername)
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = active.maxHeartUsername,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (animeinAccountEnabled && log.isNotEmpty()) {
                FloatingGlassButton(
                    contentDescription = "Riwayat dialog",
                    onClick = hapticClick { showLogSheet = true },
                    backdrop = backdrop,
                    size = barHeight,
                ) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = null,
                        tint = cs.onSurface,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = sending,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            ContainedLoadingIndicator()
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusTop + 60.dp),
        )
    }

    if (showLogSheet) {
        AppModalBottomSheet(onDismissRequest = { showLogSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Text(
                    text = "Riwayat Dialog",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(log) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (entry.isUser) cs.primaryContainer else cs.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = if (entry.isUser) cs.onPrimaryContainer else cs.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = entry.speaker,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.isUser) cs.primary else cs.secondary,
                                )
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NarrationBox(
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

@Composable
private fun ChoiceCard(
    choice: NpcTalkChoice,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainerHigh.copy(alpha = 0.90f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, cs.primary.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .hapticClick(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = choice.text.ifBlank { choice.flag },
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (choice.affectionPoint > 0) {
                Spacer(Modifier.width(10.dp))
                Surface(
                    color = cs.primaryContainer,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "+${choice.affectionPoint}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NpcSpeechBubble(
    speaker: String,
    text: String,
    fullText: String,
    isAction: Boolean,
    heartLevel: Int,
) {
    val cs = MaterialTheme.colorScheme
    val bubbleFill = cs.surfaceContainerHigh.copy(alpha = 0.94f)
    val bubbleBorder = cs.primary.copy(alpha = 0.50f)
    val showTail = !isAction
    val tailHeight = 14.dp
    val bubbleShape =
        remember(showTail) {
            SpeechBubbleShape(
                cornerRadius = 24.dp,
                tailWidth = 24.dp,
                tailHeight = tailHeight,
                showTail = showTail,
            )
        }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp)
    val fontStyle = if (isAction) FontStyle.Italic else FontStyle.Normal

    Surface(
        color = bubbleFill,
        shape = bubbleShape,
        border = BorderStroke(1.4.dp, bubbleBorder),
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
                    text = text,
                    style = textStyle,
                    fontStyle = fontStyle,
                    color = cs.onSurface,
                )
            }
            if (!isAction && speaker.isNotBlank()) {
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (heartLevel > 0) {
                        val pulseTransition = rememberInfiniteTransition(label = "heart-beat")
                        val heartScale by pulseTransition.animateFloat(
                            initialValue = 0.92f,
                            targetValue = 1.14f,
                            animationSpec =
                                infiniteRepeatable(
                                    animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                            label = "heart-scale",
                        )
                        Surface(
                            color = cs.tertiaryContainer,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = cs.onTertiaryContainer,
                                    modifier =
                                        Modifier
                                            .size(12.dp)
                                            .graphicsLayer {
                                                scaleX = heartScale
                                                scaleY = heartScale
                                            },
                                )
                                Text(
                                    text = heartLevel.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onTertiaryContainer,
                                )
                            }
                        }
                    }
                    Surface(
                        color = cs.primaryContainer,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = speaker,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

private class SpeechBubbleShape(
    private val cornerRadius: Dp = 24.dp,
    private val tailWidth: Dp = 24.dp,
    private val tailHeight: Dp = 14.dp,
    private val showTail: Boolean = true,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val tailH = if (showTail) with(density) { tailHeight.toPx() }.coerceAtMost(size.height / 2f) else 0f
        val maxTailW = (size.width - r * 2f).coerceAtLeast(0f)
        val tailW = if (showTail) with(density) { tailWidth.toPx() }.coerceAtMost(maxTailW) else 0f
        val bodyBottom = (size.height - tailH).coerceAtLeast(r * 2f)
        val w = size.width
        val cx = w / 2f
        val halfTailW = (tailW / 2f).coerceAtLeast(0f)

        val path =
            Path().apply {
                moveTo(0f, r)
                arcTo(Rect(0f, 0f, r * 2f, r * 2f), 180f, 90f, false)
                lineTo(w - r, 0f)
                arcTo(Rect(w - r * 2f, 0f, w, r * 2f), 270f, 90f, false)
                lineTo(w, bodyBottom - r)
                arcTo(Rect(w - r * 2f, bodyBottom - r * 2f, w, bodyBottom), 0f, 90f, false)
                if (showTail && halfTailW > 0f && tailH > 0f) {
                    lineTo(cx + halfTailW, bodyBottom)
                    lineTo(cx, size.height)
                    lineTo(cx - halfTailW, bodyBottom)
                }
                lineTo(r, bodyBottom)
                arcTo(Rect(0f, bodyBottom - r * 2f, r * 2f, bodyBottom), 90f, 90f, false)
                close()
            }
        return Outline.Generic(path)
    }
}

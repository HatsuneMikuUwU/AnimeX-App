@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.user.NpcTalkChoice
import com.uwu.animex.data.user.NpcTalkLine
import com.uwu.animex.data.user.NpcTalkSession
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.profile.LoginPrompt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TYPEWRITER_CHAR_DELAY_MS = 22L

private val NarrationBorderColor = Color(0xFFD95B2B)
private val ChoiceCardBg = Color(0xD924272B)
private val HeartRed = Color(0xFFE53935)

private data class TalkLogEntry(
    val speaker: String,
    val text: String,
    val isUser: Boolean = false,
)

@Composable
fun ExploreCharTalkScreen(
    npcId: String,
    npcName: String = "",
    npcImage: String = "",
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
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
        if (!loggedIn) {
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
                        lastSprite = first.npcImage?.takeIf { it.isNotBlank() }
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

    LaunchedEffect(npcId, loggedIn) {
        initTalk()
    }

    val currentLines = session?.lines.orEmpty()
    val currentLine = currentLines.getOrNull(lineIndex)

    LaunchedEffect(currentLine) {
        if (currentLine == null) return@LaunchedEffect
        currentLine.imageBg?.takeIf { it.isNotBlank() }?.let { lastBg = it }
        when (currentLine.type) {
            "NARRATION", "ATMOSPHERIC", "BG_ONLY", "CHOOSE" -> {
                lastSprite = currentLine.npcImage?.takeIf { it.isNotBlank() }
            }
            else -> {
                currentLine.npcImage?.takeIf { it.isNotBlank() }?.let { lastSprite = it }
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
            ?: npcName.ifBlank { npcImage.takeIf { false }.orEmpty() }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(cs.surfaceContainerLowest)) {
        when {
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
                    LoadingIndicator()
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
                val showSprite =
                    pendingPlayerText == null &&
                        currentLine?.type != "BG_ONLY" &&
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
                                .fillMaxHeight(0.76f),
                    ) { spriteUrl ->
                        AsyncImage(
                            model = spriteUrl,
                            contentDescription = resolvedSpeaker,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                if (pendingPlayerText != null) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                    ) {
                        NarrationBox(
                            text = pendingPlayerText.orEmpty(),
                            isItalic = false,
                        )
                    }
                } else if (isChoiceStep) {
                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            isItalic = currentLine.type == "ATMOSPHERIC",
                        )
                    }
                } else if (isNpcSpeechStep) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(
                                    top = statusTop + 136.dp,
                                    start = 20.dp,
                                    end = 20.dp,
                                ),
                    ) {
                        NpcSpeechBubble(
                            speaker = resolvedSpeaker,
                            text = shownText,
                            isAction = currentLine?.type == "NPC_ACTION",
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
                        shape = CircleShape,
                        containerColor = Color(0xE61A2026),
                        contentColor = Color.White,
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
                            .padding(start = 14.dp, end = 14.dp, bottom = bottomInset + 12.dp),
                ) {
                    Surface(
                        color = cs.surfaceContainerHigh.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconButton(
                                onClick = hapticClick { showChatInput = false },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                            }
                            OutlinedTextField(
                                state = draftState,
                                placeholder = { Text("Ngobrol dengan ${resolvedSpeaker.ifBlank { "karakter" }}...") },
                                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                onKeyboardAction = { submitMessage() },
                                enabled = !sending,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.weight(1f),
                            )
                            FilledIconButton(
                                onClick = hapticClick { submitMessage() },
                                enabled = !sending && draftState.text.isNotBlank(),
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = "Kirim",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Minimal top overlay matching Animein visual novel chrome
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = hapticClick(block = onBack),
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f)),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Kembali",
                    tint = Color.White,
                )
            }
            Spacer(Modifier.weight(1f))
            if (sending) {
                Surface(
                    color = Color.White.copy(alpha = 0.92f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LoadingIndicator(Modifier.size(20.dp), color = NarrationBorderColor)
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            if (log.isNotEmpty()) {
                IconButton(
                    onClick = hapticClick { showLogSheet = true },
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f)),
                ) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = "Riwayat dialog",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            session?.let { active ->
                Surface(
                    color = Color(0xCC181B1F),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = HeartRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text =
                                if (active.maxHeartUsername.isNotBlank()) {
                                    active.maxHeartUsername
                                } else {
                                    "Lv. ${active.heartLevel}"
                                },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (active.maxHeartUsername.isNotBlank() && active.heartLevel > 0) {
                            Text(
                                text = "Lv.${active.heartLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                    }
                }
            }
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusTop + 56.dp),
        )
    }

    if (showLogSheet) {
        ModalBottomSheet(onDismissRequest = { showLogSheet = false }) {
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
    isItalic: Boolean,
) {
    Surface(
        color = Color(0xF5FFFFFF),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, NarrationBorderColor),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            color = Color(0xFF1A1C1E),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        )
    }
}

@Composable
private fun ChoiceCard(
    choice: NpcTalkChoice,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = ChoiceCardBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, NarrationBorderColor.copy(alpha = 0.85f)),
        shadowElevation = 4.dp,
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
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (choice.affectionPoint > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "+${choice.affectionPoint}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFB74D),
                )
            }
        }
    }
}

@Composable
private fun NpcSpeechBubble(
    speaker: String,
    text: String,
    isAction: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = Color(0xFAFFFFFF),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, Color(0xFF1A1C1E)),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                    fontStyle = if (isAction) FontStyle.Italic else FontStyle.Normal,
                    color = Color(0xFF1A1C1E),
                )
                if (speaker.isNotBlank()) {
                    Text(
                        text = speaker,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0097A7),
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
        Canvas(modifier = Modifier.size(width = 24.dp, height = 14.dp)) {
            val fillPath =
                Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                }
            val borderPath =
                Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width / 2f, size.height)
                    lineTo(size.width, 0f)
                }
            drawPath(fillPath, color = Color(0xFAFFFFFF))
            drawPath(borderPath, color = Color(0xFF1A1C1E), style = Stroke(width = 2.dp.toPx()))
        }
    }
}

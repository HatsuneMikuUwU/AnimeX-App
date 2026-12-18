@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.user.NpcTalkChoice
import com.uwu.animex.data.user.NpcTalkLine
import com.uwu.animex.data.user.NpcTalkSession
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.profile.LoginPrompt
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.launch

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
    val backdrop = rememberBlurBackdrop()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()

    var loading by remember(npcId) { mutableStateOf(true) }
    var sending by remember(npcId) { mutableStateOf(false) }
    var error by remember(npcId) { mutableStateOf<String?>(null) }
    var session by remember(npcId) { mutableStateOf<NpcTalkSession?>(null) }
    var lineIndex by remember(npcId) { mutableIntStateOf(0) }
    var lastBg by remember(npcId) { mutableStateOf<String?>(null) }
    var lastSprite by remember(npcId) { mutableStateOf(npcImage.ifBlank { null }) }
    var log by remember(npcId) { mutableStateOf<List<TalkLogEntry>>(emptyList()) }
    var showLogSheet by remember(npcId) { mutableStateOf(false) }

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
                        if (!first.npcImage.isNullOrBlank()) lastSprite = first.npcImage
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
            if (choice.text.isNotBlank()) {
                log = (log + TalkLogEntry(speaker = "Kamu", text = choice.text, isUser = true)).takeLast(60)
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
                appendLinesToLog(next.lines)
            }.onFailure { err ->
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
        scope.launch {
            sending = true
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
                appendLinesToLog(next.lines)
            }.onFailure { err ->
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
        currentLine?.imageBg?.takeIf { it.isNotBlank() }?.let { lastBg = it }
        currentLine?.npcImage?.takeIf { it.isNotBlank() }?.let { lastSprite = it }
    }

    val resolvedTitle =
        currentLine?.speakerName?.takeIf { it.isNotBlank() }
            ?: npcName.ifBlank { "Character Talk" }

    val bottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        resolvedTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions =
                    if (log.isNotEmpty()) {
                        {
                            DetailActionButton(
                                enabled = true,
                                onClick = hapticClick { showLogSheet = true },
                            ) {
                                Icon(
                                    Icons.Outlined.History,
                                    contentDescription = "Riwayat dialog",
                                    tint = cs.onSurface,
                                )
                            }
                        }
                    } else {
                        null
                    },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            when {
                !loggedIn -> {
                    Box(Modifier.fillMaxSize().padding(pad)) {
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
                        message = "Gagal memuat obrolan karakter",
                        detail = error,
                        onRetry = ::initTalk,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    val activeSession = session
                    val showSprite = currentLine?.type != "BG_ONLY"
                    val hasNextLine = lineIndex < currentLines.lastIndex
                    val activeChoices = currentLine?.choices.orEmpty()
                    val canAdvance = hasNextLine && activeChoices.isEmpty() && !sending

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
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.42f),
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.72f),
                                    ),
                                ),
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = canAdvance,
                            ) {
                                lineIndex = (lineIndex + 1).coerceAtMost(currentLines.lastIndex)
                            },
                    )

                    if (showSprite && !lastSprite.isNullOrBlank()) {
                        Crossfade(
                            targetState = lastSprite,
                            label = "npc-sprite",
                            modifier =
                                Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth(0.86f)
                                    .padding(top = 56.dp, bottom = 140.dp),
                        ) { spriteUrl ->
                            AsyncImage(
                                model = spriteUrl,
                                contentDescription = resolvedTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    if (activeSession != null) {
                        Row(
                            modifier =
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = pad.calculateTopPadding() + 4.dp, start = 16.dp, end = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = cs.primaryContainer.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Lv. ${activeSession.heartLevel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onPrimaryContainer,
                                    )
                                }
                            }
                            if (activeSession.maxHeartUsername.isNotBlank()) {
                                Surface(
                                    color = cs.surfaceContainerHigh.copy(alpha = 0.90f),
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.EmojiEvents,
                                            contentDescription = null,
                                            tint = cs.tertiary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = activeSession.maxHeartUsername,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = bottomInset + 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (activeChoices.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeChoices.forEach { choice ->
                                    FilledTonalButton(
                                        onClick = hapticClick { submitChoice(choice) },
                                        enabled = !sending,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = choice.text.ifBlank { choice.flag },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (choice.affectionPoint > 0) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "+${choice.affectionPoint}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (currentLine != null && currentLine.type != "BG_ONLY" && currentLine.type != "NPC_ONLY") {
                            Surface(
                                color = cs.surfaceContainerHigh.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(24.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (canAdvance) {
                                                Modifier.hapticClick {
                                                    lineIndex = (lineIndex + 1).coerceAtMost(currentLines.lastIndex)
                                                }
                                            } else {
                                                Modifier
                                            },
                                        ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val isNarration =
                                        currentLine.type == "NARRATION" ||
                                            currentLine.type == "ATMOSPHERIC" ||
                                            currentLine.type == "NPC_ACTION"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        if (!isNarration && resolvedTitle.isNotBlank()) {
                                            Text(
                                                text = resolvedTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.primary,
                                            )
                                        } else {
                                            Spacer(Modifier.width(1.dp))
                                        }
                                        if (currentLines.size > 1) {
                                            Text(
                                                text = "${lineIndex + 1}/${currentLines.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    AnimatedContent(targetState = currentLine.text, label = "npc-text") { text ->
                                        Text(
                                            text = text.ifBlank { "..." },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontStyle = if (isNarration) FontStyle.Italic else FontStyle.Normal,
                                            color = cs.onSurface,
                                        )
                                    }
                                    if (canAdvance) {
                                        Text(
                                            text = "Ketuk untuk lanjut",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.primary,
                                            modifier = Modifier.align(Alignment.End),
                                        )
                                    }
                                }
                            }
                        }

                        if (activeSession?.canTalk == true && !hasNextLine && activeChoices.isEmpty()) {
                            Surface(
                                color = cs.surfaceContainerHigh.copy(alpha = 0.96f),
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        state = draftState,
                                        placeholder = { Text("Ngobrol dengan $resolvedTitle...") },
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
                                        if (sending) {
                                            LoadingIndicator(
                                                Modifier.size(20.dp),
                                                color = cs.onPrimary,
                                            )
                                        } else {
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
                }
            }

            FloatingBulletinHost(
                hostState = snackbar,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = LocalTopInset.current + 56.dp),
            )
        }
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

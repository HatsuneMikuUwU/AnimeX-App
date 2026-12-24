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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.user.NpcTalkChoice
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppLoadingIndicator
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
import com.uwu.animex.ui.viewmodel.NpcTalkViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundDots
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Forward
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.layerBackdrop

private const val TYPEWRITER_CHAR_DELAY_MS = 22L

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
    val viewModel: NpcTalkViewModel =
        viewModel(
            factory = NpcTalkViewModel.factory(npcId),
            key = "npc-talk-$npcId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()

    val loading = ui.loading
    val sending = ui.sending
    val error = ui.error
    val session = ui.session
    val lineIndex = ui.lineIndex
    val lastBg = ui.lastBg
    val lastSprite = ui.lastSprite
    val pendingPlayerText = ui.pendingPlayerText
    var showChatInput by remember(npcId) { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    val draftState = rememberTextFieldState()
    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(showChatInput) {
        if (showChatInput) {
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }

    fun submitMessage() {
        val text = draftState.text.toString().trim()
        if (text.isEmpty() || sending) return
        draftState.clearText()
        showChatInput = false
        viewModel.submitMessage(text)
    }

    LaunchedEffect(npcId, loggedIn) {
        viewModel.initTalk(loggedIn)
    }

    val currentLines = session?.lines.orEmpty()
    val currentLine = currentLines.getOrNull(lineIndex)

    LaunchedEffect(session, lineIndex) {
        val allLines = session?.lines.orEmpty()
        if (allLines.isEmpty()) return@LaunchedEffect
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

    Box(Modifier.fillMaxSize().background(cs.surfaceContainerLowest)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(cs.surfaceContainerLowest)
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            when {
                !loggedIn -> {
                    Box(Modifier.fillMaxSize().padding(top = statusTop + 56.dp)) {
                        LoginPrompt(
                            title = stringResource(R.string.str_char_talk_login_title),
                            description = stringResource(R.string.str_char_talk_login_desc),
                            buttonText = stringResource(R.string.str_char_talk_login_action),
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
                        message = error,
                        onRetry = { viewModel.initTalk(loggedIn) },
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
                            viewModel.advanceLine()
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
                                    onClick = { viewModel.submitChoice(choice) },
                                )
                            }
                        }
                    } else if (isNarrationStep && currentLine.text.isNotBlank()) {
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
                                fullText = currentLine.text,
                                isAction = currentLine.type == "NPC_ACTION",
                                heartLevel = activeSession?.heartLevel ?: 0,
                            )
                        }
                    }
                }
            }
        }

        val hasNextLine = lineIndex < currentLines.lastIndex
        val isChoiceStep =
            pendingPlayerText == null &&
                (currentLine?.type == "CHOOSE" || currentLine?.choices.orEmpty().isNotEmpty())
        val canOpenChat =
            loggedIn &&
                session?.canTalk == true &&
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
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(end = 20.dp, bottom = 20.dp),
        ) {
            FloatingGlassButton(
                contentDescription = null,
                onClick = hapticClick { showChatInput = true },
                backdrop = backdrop,
                size = 56.dp,
            ) {
                Icon(
                    SolarIcons.LineDuotone.ChatRoundDots.imageVector,
                    contentDescription = null,
                    tint = cs.onSurface,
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
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            val inputHeight = 56.dp
            val inputShape = RoundedCornerShape(inputHeight / 2)
            val canSend = !sending && draftState.text.isNotBlank()
            val placeholder = stringResource(R.string.str_char_talk_input_hint)
            Row(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_close),
                    onClick = hapticClick { showChatInput = false },
                    backdrop = backdrop,
                    size = inputHeight,
                ) {
                    Icon(
                        SolarIcons.LineDuotone.CloseCircle.imageVector,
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
                    contentDescription = stringResource(R.string.str_send),
                    onClick = hapticClick { if (canSend) submitMessage() },
                    backdrop = backdrop,
                    size = inputHeight,
                ) {
                    if (sending) {
                        AppLoadingIndicator(Modifier.size(24.dp))
                    } else {
                        Icon(
                            SolarIcons.LineDuotone.Forward.imageVector,
                            contentDescription = null,
                            tint = if (canSend) cs.primary else cs.onSurface.copy(alpha = 0.38f),
                        )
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
                contentDescription = null,
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barHeight,
            ) {
                Icon(
                    SolarIcons.LineDuotone.ArrowLeft.imageVector,
                    contentDescription = null,
                    tint = cs.onSurface,
                )
            }
            Spacer(Modifier.weight(1f))
            session?.takeIf { it.maxHeartUsername.isNotBlank() }?.let { active ->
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
                            ).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        SolarIcons.BoldDuotone.Heart.imageVector,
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
                                    SolarIcons.BoldDuotone.Heart.imageVector,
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

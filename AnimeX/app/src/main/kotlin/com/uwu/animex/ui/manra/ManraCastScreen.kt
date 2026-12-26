@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.SteadyAsyncImage
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.viewmodel.ManraCastViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundLine
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Forward
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded
import kotlinx.coroutines.delay
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold

private enum class CastSheetTab {
    NONE,
    GALLERY,
    COMMENTS,
}

@Composable
fun ManraCastScreen(
    castId: String,
    initialNpcId: String = "",
    initialName: String = "",
    initialImage: String = "",
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit = { _, _ -> },
) {
    val viewModel: ManraCastViewModel =
        viewModel(
            factory = ManraCastViewModel.factory(castId, initialNpcId),
            key = "manra-cast-$castId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val commentDraftState = rememberTextFieldState()
    val commentFocusRequester = remember { FocusRequester() }

    val panel = ui.panel
    val loading = ui.loading
    val error = ui.error
    val isShy = ui.isShy
    val speechText = ui.speechText
    val commentSending = ui.commentSending
    var showCommentInput by remember(castId) { mutableStateOf(false) }
    var activeSheet by remember(castId) { mutableStateOf(CastSheetTab.NONE) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    LaunchedEffect(castId, loggedIn) { viewModel.loadPanel() }

    fun toggleLike() {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        viewModel.toggleLike()
    }

    val statusTop = stableStatusBarTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
    val displayName = panel
        ?.name
        ?.ifBlank { initialName }
        .orEmpty()
        .ifBlank { initialName }
    val activePoseUrl =
        when {
            isShy && !panel?.shyPoseUrl.isNullOrBlank() -> panel.shyPoseUrl
            !panel?.idlePoseUrl.isNullOrBlank() -> panel.idlePoseUrl
            initialImage.isNotBlank() -> initialImage
            else -> null
        }

    val sidePanelOpen = activeSheet != CastSheetTab.NONE
    val spriteShiftFraction by animateFloatAsState(
        targetValue = if (sidePanelOpen) -0.25f else 0f,
        label = "cast-sprite-shift",
    )
    val spriteHeightFraction by animateFloatAsState(
        targetValue = if (sidePanelOpen) 0.78f else 0.70f,
        label = "cast-sprite-height",
    )
    val barSize = 56.dp

    LaunchedEffect(showCommentInput) {
        if (showCommentInput) {
            delay(100L)
            try {
                commentFocusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }

    fun closeSidePanel() {
        val prev = activeSheet
        showCommentInput = false
        activeSheet = CastSheetTab.NONE
        val reaction =
            when (prev) {
                CastSheetTab.GALLERY -> panel?.lineGalleryClose
                CastSheetTab.COMMENTS -> panel?.lineCommentClose
                CastSheetTab.NONE -> null
            }
        reaction?.takeIf { it.isNotBlank() }?.let { viewModel.setSpeechText(it) }
    }

    fun sendCastComment() {
        val text = commentDraftState.text.toString().trim()
        if (text.isEmpty() || commentSending) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        commentDraftState.clearText()
        showCommentInput = false
        viewModel.sendComment(
            text = text,
            onFailure = {
                if (commentDraftState.text.isEmpty()) {
                    commentDraftState.setTextAndPlaceCursorAtEnd(text)
                }
                showCommentInput = true
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(screenContainerColor())) {
        BlurContentBox(PaddingValues(0.dp), backdrop) {
            when {
                loading && panel == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }
                error != null && panel == null -> {
                    ErrorState(message = error, onRetry = viewModel::loadPanel)
                }
                else -> {
                    // Right-side Animein-style Gallery / Comments panel (sits behind character edge for depth)
                    AnimatedVisibility(
                        visible = sidePanelOpen,
                        enter = slideInHorizontally { it } + fadeIn(),
                        exit = slideOutHorizontally { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.58f).fillMaxHeight(),
                    ) {
                        when (activeSheet) {
                            CastSheetTab.GALLERY -> {
                                ManraCastGalleryPanel(
                                    castId = castId,
                                    castName = displayName,
                                    ui = ui,
                                    loggedIn = loggedIn,
                                    statusTop = statusTop,
                                    bottomInset = bottomInset,
                                    onNeedLogin = onNeedLogin,
                                    onNotify = { snackbar.show(scope, it) },
                                    onLoad = { reset -> viewModel.loadGallery(reset) },
                                    onSortChange = viewModel::setGallerySort,
                                    onUpload = viewModel::uploadGalleryImage,
                                    onToggleUp = viewModel::toggleGalleryUp,
                                )
                            }
                            CastSheetTab.COMMENTS -> {
                                ManraCastCommentsPanel(
                                    castId = castId,
                                    characterImageUrl = activePoseUrl,
                                    ui = ui,
                                    viewModel = viewModel,
                                    loggedIn = loggedIn,
                                    statusTop = statusTop,
                                    bottomInset = if (showCommentInput) imeBottomInset else bottomInset,
                                    onNeedLogin = onNeedLogin,
                                    onWriteComment = { showCommentInput = true },
                                    onLoad = viewModel::loadComments,
                                    onOpenUserProfile = onOpenUserProfile,
                                )
                            }
                            CastSheetTab.NONE -> Unit
                        }
                    }

                    // Character sprite (shifts left smoothly when Gallery opens, overlapping left edge of panel)
                    if (!activePoseUrl.isNullOrBlank()) {
                        Crossfade(
                            targetState = activePoseUrl,
                            label = "cast-pose",
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(spriteHeightFraction)
                                    .graphicsLayer {
                                        translationX = size.width * spriteShiftFraction
                                    }.then(
                                        if (!sidePanelOpen) {
                                            Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = hapticClick { viewModel.triggerShy() },
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                        ) { poseUrl ->
                            SteadyAsyncImage(
                                url = poseUrl,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (!sidePanelOpen) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                SolarIcons.LineDuotone.UserRounded.imageVector,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.size(96.dp),
                            )
                        }
                    }

                    // Speech bubble (hidden while Gallery side panel is open)
                    AnimatedVisibility(
                        visible = !sidePanelOpen && speechText.isNotBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = statusTop + 115.dp, start = 20.dp, end = 20.dp),
                    ) {
                        val tailHeight = 14.dp
                        val bubbleShape = remember { ManraSpeechBubbleShape(showPointer = true) }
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
                                        bottom = 16.dp + tailHeight,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = speechText,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                                    color = cs.onSurface,
                                )
                                if (displayName.isNotBlank()) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.End),
                                        shape = CircleShape,
                                        color = cs.primaryContainer,
                                    ) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (panel != null || (!loading && error == null)) {
            // Bottom floating glass action buttons (hidden while Gallery is open)
            AnimatedVisibility(
                visible = !sidePanelOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomInset + 16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.gallery_section_label),
                        onClick = hapticClick { activeSheet = CastSheetTab.GALLERY },
                        backdrop = backdrop,
                        size = barSize,
                    ) {
                        Icon(SolarIcons.LineDuotone.Gallery.imageVector, contentDescription = null, tint = cs.onSurface)
                    }
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.str_comments),
                        onClick = hapticClick { activeSheet = CastSheetTab.COMMENTS },
                        backdrop = backdrop,
                        size = barSize,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.ChatRoundLine.imageVector,
                            contentDescription = null,
                            tint = cs.onSurface,
                        )
                    }
                }
            }

            // Bottom-right floating close button when Gallery or Comments side panel is open
            AnimatedVisibility(
                visible = sidePanelOpen && !showCommentInput,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = bottomInset + 16.dp),
            ) {
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_back),
                    onClick = hapticClick { closeSidePanel() },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null, tint = cs.onSurface)
                }
            }

            // Tap-outside scrim while floating comment input is active
            AnimatedVisibility(
                visible = activeSheet == CastSheetTab.COMMENTS && showCommentInput,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showCommentInput = false },
                            ),
                )
            }

            // Bottom floating full-width liquid glass comment input bar (opened from Comments menu)
            AnimatedVisibility(
                visible = activeSheet == CastSheetTab.COMMENTS && showCommentInput,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = imeBottomInset + 8.dp),
            ) {
                val inputShape = RoundedCornerShape(barSize / 2)
                val canSend = loggedIn && !commentSending && commentDraftState.text.isNotBlank()
                val placeholder = stringResource(R.string.str_write_a_comment)
                Row(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.str_close),
                        onClick = hapticClick { showCommentInput = false },
                        backdrop = backdrop,
                        size = barSize,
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
                            .heightIn(min = barSize)
                            .barGlass(
                                glassStyle,
                                backdrop,
                                inputShape,
                                cs.surfaceContainer,
                                strokeCornerRadius = barSize / 2,
                            ).clip(inputShape)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicTextField(
                            state = commentDraftState,
                            enabled = !commentSending,
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(cs.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(commentFocusRequester),
                            decorator = { inner ->
                                if (commentDraftState.text.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.str_send),
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                } else if (canSend) {
                                    sendCastComment()
                                }
                            },
                        backdrop = backdrop,
                        size = barSize,
                    ) {
                        if (commentSending) {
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
        }

        // Top floating glass bar (56.dp matching FloatingTopBar back button)
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_back),
                onClick =
                    hapticClick {
                        when {
                            showCommentInput -> showCommentInput = false
                            sidePanelOpen -> closeSidePanel()
                            else -> onBack()
                        }
                    },
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(SolarIcons.LineDuotone.ArrowLeft.imageVector, contentDescription = null, tint = cs.onSurface)
            }
            Spacer(Modifier.weight(1f))
            if (!sidePanelOpen) {
                panel?.let { p ->
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.str_like),
                        onClick = hapticClick { toggleLike() },
                        backdrop = backdrop,
                        size = barSize,
                    ) {
                        Icon(
                            imageVector = if (p.liked) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                            contentDescription = null,
                            tint = if (p.liked) cs.error else cs.onSurface,
                        )
                    }
                }
            }
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = statusTop + 72.dp),
        )
    }
}

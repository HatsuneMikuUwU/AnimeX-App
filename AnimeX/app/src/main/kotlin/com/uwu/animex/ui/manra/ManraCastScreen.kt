@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraCastComment
import com.uwu.animex.data.manra.ManraCastGalleryItem
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenu
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.discussion.formatDiscussionTime
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.layerBackdrop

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
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val commentDraftState = rememberTextFieldState()
    val commentFocusRequester = remember { FocusRequester() }

    var panel by remember(castId) { mutableStateOf(ManraApi.peekCastPanel(castId)) }
    var commentSending by remember(castId) { mutableStateOf(false) }
    var commentReloadTick by remember(castId) { mutableIntStateOf(0) }
    var showCommentInput by remember(castId) { mutableStateOf(false) }
    var loading by remember(castId) { mutableStateOf(panel == null) }
    var error by remember(castId) { mutableStateOf<String?>(null) }
    var likeBusy by remember(castId) { mutableStateOf(false) }
    var isShy by remember(castId) { mutableStateOf(false) }
    var speechText by remember(castId) { mutableStateOf("") }
    var activeSheet by remember(castId) { mutableStateOf(CastSheetTab.NONE) }

    fun loadPanel() {
        scope.launch {
            loading = true
            error = null
            runSuspendCatching { ManraApi.castPanel(castId) }
                .onSuccess { fetched ->
                    panel = fetched
                    if (speechText.isBlank()) speechText = fetched.greeting
                }.onFailure { err ->
                    error = err.message ?: AppStrings.get(R.string.str_manra_cast_load_failed)
                }
            loading = false
        }
    }

    LaunchedEffect(castId, loggedIn) { loadPanel() }

    LaunchedEffect(isShy) {
        if (isShy) {
            delay(2200L)
            isShy = false
        }
    }

    fun toggleLike() {
        val current = panel ?: return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        val npcId = current.npcId.ifBlank { initialNpcId }
        if (npcId.isBlank() || likeBusy) return
        scope.launch {
            likeBusy = true
            runSuspendCatching { ManraApi.toggleCastLike(npcId) }
                .onSuccess { (liked, likes) ->
                    val nextLikes = likes ?: (current.likes + if (liked) 1 else -1).coerceAtLeast(0)
                    panel = current.copy(liked = liked, likes = nextLikes)
                    val reaction = if (liked) current.lineLike else current.lineUnlike
                    if (reaction.isNotBlank()) speechText = reaction
                    if (liked) isShy = true
                }.onFailure { err ->
                    snackbar.show(scope, err.message ?: AppStrings.get(R.string.str_manra_cast_like_failed))
                }
            likeBusy = false
        }
    }

    val statusTop = stableStatusBarTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottomInset =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
    val displayName = panel?.name?.ifBlank { initialName }.orEmpty().ifBlank { initialName }
    val activePoseUrl =
        when {
            isShy && !panel?.shyPoseUrl.isNullOrBlank() -> panel?.shyPoseUrl
            !panel?.idlePoseUrl.isNullOrBlank() -> panel?.idlePoseUrl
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
            runCatching { commentFocusRequester.requestFocus() }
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
        reaction?.takeIf { it.isNotBlank() }?.let { speechText = it }
    }

    fun sendCastComment() {
        val text = commentDraftState.text.toString().trim()
        if (text.isEmpty() || commentSending) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        scope.launch {
            commentSending = true
            runSuspendCatching { ManraApi.sendCastComment(castId, text) }
                .onSuccess {
                    commentDraftState.clearText()
                    showCommentInput = false
                    commentReloadTick++
                }.onFailure { err ->
                    snackbar.show(scope, err.message ?: AppStrings.get(R.string.str_manra_comment_send_failed))
                }
            commentSending = false
        }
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
                    ErrorState(message = error!!, onRetry = ::loadPanel)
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
                                    loggedIn = loggedIn,
                                    statusTop = statusTop,
                                    bottomInset = bottomInset,
                                    onNeedLogin = onNeedLogin,
                                    onNotify = { snackbar.show(scope, it) },
                                )
                            }
                            CastSheetTab.COMMENTS -> {
                                ManraCastCommentsPanel(
                                    castId = castId,
                                    characterImageUrl = activePoseUrl,
                                    loggedIn = loggedIn,
                                    reloadTick = commentReloadTick,
                                    statusTop = statusTop,
                                    bottomInset = if (showCommentInput) imeBottomInset else bottomInset,
                                    onNeedLogin = onNeedLogin,
                                    onWriteComment = { showCommentInput = true },
                                    onNotify = { snackbar.show(scope, it) },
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
                                                onClick = hapticClick { isShy = true },
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                        ) { poseUrl ->
                            AsyncImage(
                                model = poseUrl,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (!sidePanelOpen) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Person,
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
                        Icon(Icons.Outlined.Collections, contentDescription = null, tint = cs.onSurface)
                    }
                    FloatingGlassButton(
                        contentDescription = stringResource(R.string.str_comments),
                        onClick = hapticClick { activeSheet = CastSheetTab.COMMENTS },
                        backdrop = backdrop,
                        size = barSize,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, tint = cs.onSurface)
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
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = cs.onSurface)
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
                            Icons.Outlined.Close,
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
                                Icons.AutoMirrored.Outlined.Send,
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = cs.onSurface)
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
                            imageVector = if (p.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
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

@Composable
private fun ManraCastGalleryPanel(
    castId: String,
    castName: String,
    loggedIn: Boolean,
    statusTop: Dp,
    bottomInset: Dp,
    onNeedLogin: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()

    var sort by remember(castId) { mutableStateOf("newest") }
    val listState = rememberLazyListState()
    var items by remember(castId) { mutableStateOf<List<ManraCastGalleryItem>>(emptyList()) }
    var page by remember(castId) { mutableIntStateOf(1) }
    var hasMore by remember(castId) { mutableStateOf(false) }
    var loading by remember(castId) { mutableStateOf(true) }
    var loadingMore by remember(castId) { mutableStateOf(false) }
    var uploading by remember(castId) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf<String?>(null) }

    fun load(
        reset: Boolean,
        targetSort: String = sort,
    ) {
        if (!reset && (loading || loadingMore || !hasMore)) return
        scope.launch {
            if (reset) loading = true else loadingMore = true
            val nextPage = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.castGallery(castId, page = nextPage, sort = targetSort) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                        hasMore = res.hasMore
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        val added = res.items.filter { seen.add(it.id) }
                        items = items + added
                        page = nextPage
                        hasMore = res.hasMore && added.isNotEmpty()
                    }
                }.onFailure { err ->
                    onNotify(err.message ?: AppStrings.get(R.string.str_manra_gallery_load_failed))
                }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(castId, sort) { load(reset = true, targetSort = sort) }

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

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                uploading = true
                val bytes =
                    withContext(Dispatchers.IO) {
                        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                    }
                if (bytes == null || bytes.isEmpty()) {
                    onNotify(AppStrings.get(R.string.str_failed_to_read_image))
                    uploading = false
                    return@launch
                }
                runSuspendCatching {
                    ManraApi.uploadCastGallery(
                        castId = castId,
                        fileName = "fanart_${System.currentTimeMillis()}.jpg",
                        bytes = bytes,
                    )
                }.onSuccess {
                    onNotify(AppStrings.get(R.string.str_manra_gallery_upload_success))
                    load(reset = true)
                }.onFailure { err ->
                    onNotify(err.message ?: AppStrings.get(R.string.str_manra_gallery_upload_failed))
                }
                uploading = false
            }
        }

    val panelBackdrop = rememberBlurBackdrop()
    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .then(if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier),
        shape = RoundedCornerShape(topStart = 28.dp),
        color = cs.surfaceContainer,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 14.dp, start = 18.dp, end = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.gallery_section_label),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(
                        enabled = !uploading,
                        onClick = hapticClick { menuExpanded = true },
                    ) {
                        if (uploading) {
                            AppLoadingIndicator(Modifier.size(20.dp))
                        } else {
                            Icon(
                                Icons.Outlined.MoreHoriz,
                                contentDescription = stringResource(R.string.str_more),
                                tint = cs.onSurface,
                            )
                        }
                    }
                    FloatingGlassMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        backdrop = panelBackdrop,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.str_manra_upload)) },
                            leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                if (!loggedIn) {
                                    onNeedLogin()
                                } else {
                                    picker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_sort_new)) },
                            trailingIcon =
                                if (sort == "newest") {
                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                } else {
                                    null
                                },
                            onClick = {
                                menuExpanded = false
                                sort = "newest"
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_sort_top)) },
                            trailingIcon =
                                if (sort == "top") {
                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                } else {
                                    null
                                },
                            onClick = {
                                menuExpanded = false
                                sort = "top"
                            },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        LazyColumn(
                            contentPadding =
                                PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomInset + 84.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            userScrollEnabled = false,
                        ) {
                            items(3) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.66f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .defaultPlaceholder(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(0.5f)
                                                .height(14.dp)
                                                .clip(CircleShape)
                                                .defaultPlaceholder(),
                                        )
                                        Box(
                                            Modifier
                                                .size(width = 48.dp, height = 24.dp)
                                                .clip(CircleShape)
                                                .defaultPlaceholder(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.Collections,
                                title = stringResource(R.string.str_manra_gallery_empty),
                                message =
                                    stringResource(
                                        R.string.fmt_manra_gallery_upload_hint,
                                        castName.ifBlank { stringResource(R.string.str_manra_this_character) },
                                    ),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding =
                                PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomInset + 84.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(items, key = { it.id }) { item ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        model = item.thumbUrl,
                                        contentDescription = item.uploaderName,
                                        contentScale = ContentScale.FillWidth,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(cs.surfaceContainerHigh)
                                                .clickable { previewUrl = item.imageUrl },
                                    )
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp, start = 4.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = item.uploaderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (item.upped) cs.primaryContainer else cs.surfaceContainerHighest,
                                            contentColor =
                                                if (item.upped) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                            modifier =
                                                Modifier
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        onClick =
                                                            hapticClick {
                                                                if (!loggedIn) {
                                                                    onNeedLogin()
                                                                    return@hapticClick
                                                                }
                                                                scope.launch {
                                                                    runSuspendCatching {
                                                                        ManraApi.toggleCastGalleryUp(item.id)
                                                                    }.onSuccess { (upped, pts) ->
                                                                        items =
                                                                            items.map { cur ->
                                                                                if (cur.id != item.id) {
                                                                                    cur
                                                                                } else {
                                                                                    cur.copy(
                                                                                        upped = upped,
                                                                                        pointCount =
                                                                                            pts ?: (
                                                                                                cur.pointCount +
                                                                                                    if (upped) 1 else -1
                                                                                            ).coerceAtLeast(0),
                                                                                    )
                                                                                }
                                                                            }
                                                                    }
                                                                }
                                                            },
                                                    ),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector =
                                                        if (item.upped) {
                                                            Icons.Filled.ThumbUp
                                                        } else {
                                                            Icons.Outlined.ThumbUp
                                                        },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = fmtNum(item.pointCount.toString()),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (loadingMore) {
                                item(key = "gallery-loading-more") {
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
            }
        }
    }

    previewUrl?.let { url ->
        Dialog(
            onDismissRequest = { previewUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.92f))
                            .then(
                                if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
                            )
                            .clickable { previewUrl = null },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                    )
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_back),
                    onClick = hapticClick { previewUrl = null },
                    backdrop = backdrop,
                    size = 56.dp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = statusTop + 8.dp, end = 12.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = cs.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ManraCastCommentsPanel(
    castId: String,
    characterImageUrl: String?,
    loggedIn: Boolean,
    reloadTick: Int,
    statusTop: Dp,
    bottomInset: Dp,
    onNeedLogin: () -> Unit,
    onWriteComment: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val panelBackdrop = rememberBlurBackdrop()

    var items by remember(castId) { mutableStateOf<List<ManraCastComment>>(emptyList()) }
    var page by remember(castId) { mutableIntStateOf(1) }
    var hasMore by remember(castId) { mutableStateOf(false) }
    var loading by remember(castId) { mutableStateOf(true) }
    var loadingMore by remember(castId) { mutableStateOf(false) }
    var error by remember(castId) { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    fun load(reset: Boolean) {
        if (!reset && (loading || loadingMore || !hasMore)) return
        scope.launch {
            if (reset) {
                loading = true
                error = null
            } else {
                loadingMore = true
            }
            val target = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.castComments(castId, page = target) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                        hasMore = res.hasMore
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        val added = res.items.filter { seen.add(it.id) }
                        items = items + added
                        page = target
                        hasMore = res.hasMore && added.isNotEmpty()
                    }
                }.onFailure { err ->
                    if (reset && items.isEmpty()) {
                        error = err.message ?: AppStrings.get(R.string.str_manra_comments_load_failed)
                    } else {
                        onNotify(err.message ?: AppStrings.get(R.string.str_manra_comments_load_failed))
                    }
                }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(castId, reloadTick) {
        load(reset = true)
        if (reloadTick > 0) runCatching { listState.requestScrollToItem(0) }
    }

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

    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .then(if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier),
        shape = RoundedCornerShape(topStart = 28.dp),
        color = cs.surfaceContainer,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 14.dp, start = 18.dp, end = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.str_comments),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = hapticClick { menuExpanded = true }) {
                        Icon(
                            Icons.Outlined.MoreHoriz,
                            contentDescription = stringResource(R.string.str_more),
                            tint = cs.onSurface,
                        )
                    }
                    FloatingGlassMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        backdrop = panelBackdrop,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.str_write_comment)) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                if (!loggedIn) {
                                    onNeedLogin()
                                } else {
                                    onWriteComment()
                                }
                            },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        ManraCastCommentsPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = error ?: stringResource(R.string.str_manra_comments_load_failed),
                            onRetry = { load(reset = true) },
                        )
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.Forum,
                                title = stringResource(R.string.str_no_comments_yet),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding =
                                PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 4.dp,
                                    bottom = bottomInset + 84.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items, key = { index, c -> c.id.ifBlank { "cast-$index" } }) { _, item ->
                                val isMine =
                                    !session?.id.isNullOrBlank() &&
                                        !item.isCharacter &&
                                        item.senderUserId == session?.id
                                val canOpenProfile = !item.isCharacter && item.senderUserId.isNotBlank()
                                val displayTime = formatDiscussionTime(item.time) ?: item.time
                                val bubbleShape = RoundedCornerShape(18.dp)
                                Surface(
                                    shape = bubbleShape,
                                    color =
                                        when {
                                            item.isCharacter -> cs.secondaryContainer
                                            isMine -> cs.primaryContainer
                                            else -> cs.surfaceContainerHigh
                                        },
                                    modifier =
                                        animateItemExpressive()
                                            .fillMaxWidth()
                                            .clip(bubbleShape)
                                            .then(
                                                if (canOpenProfile) {
                                                    Modifier.hapticClick {
                                                        onOpenUserProfile(item.senderUserId, item.senderName)
                                                    }
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            if (item.isCharacter && !characterImageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = characterImageUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    alignment = Alignment.TopCenter,
                                                    modifier = Modifier.size(22.dp).clip(CircleShape),
                                                )
                                            }
                                            Text(
                                                text = item.senderName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color =
                                                    when {
                                                        item.isCharacter -> cs.onSecondaryContainer
                                                        isMine -> cs.onPrimaryContainer
                                                        else -> cs.primary
                                                    },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (displayTime.isNotBlank()) {
                                                Text(
                                                    text = displayTime,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (item.text.isNotBlank()) {
                                            Text(
                                                text = item.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color =
                                                    when {
                                                        item.isCharacter -> cs.onSecondaryContainer
                                                        isMine -> cs.onPrimaryContainer
                                                        else -> cs.onSurface
                                                    },
                                            )
                                        }
                                    }
                                }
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
            }
        }
    }
}

@Composable
private fun ManraCastCommentsPlaceholder() {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(5) { idx ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.fillMaxWidth(0.45f).height(12.dp).defaultPlaceholder())
                        Box(Modifier.size(width = 32.dp, height = 10.dp).defaultPlaceholder())
                    }
                    Box(Modifier.fillMaxWidth(if (idx % 2 == 0) 0.92f else 0.78f).height(13.dp).defaultPlaceholder())
                    if (idx % 2 == 0) {
                        Box(Modifier.fillMaxWidth(0.55f).height(13.dp).defaultPlaceholder())
                    }
                }
            }
        }
    }
}

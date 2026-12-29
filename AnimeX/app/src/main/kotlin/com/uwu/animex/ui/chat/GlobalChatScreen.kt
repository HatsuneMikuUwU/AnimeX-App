@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.uwu.animex.ui.chat

import com.uwu.animex.ui.common.ScrollEdgeButtons
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.DiscussionRowPlaceholder
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.GlobalChatEvent
import com.uwu.animex.ui.viewmodel.GlobalChatViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.Megaphone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val InputBarHeight = 56.dp

internal val InputBarFade = 24.dp

internal val AvatarSize = 36.dp


internal val BubbleShape = RoundedCornerShape(20.dp)

@Composable
fun GlobalChatScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
    onNeedLogin: () -> Unit,
    viewModel: GlobalChatViewModel = viewModel(),
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current

    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val myUserId = session?.id?.takeIf { it.isNotBlank() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = uiState.messages
    val newsBanner = uiState.newsBanner
    val loading = uiState.loading
    val refreshing = uiState.refreshing
    val loadingOlder = uiState.loadingOlder
    val loadOlderError = uiState.loadOlderError
    val hasMoreOlder = uiState.hasMoreOlder
    val initialScrollDone = uiState.initialScrollDone
    val errorMsg = uiState.errorMsg
    val sending = uiState.sending
    val actionBusy = uiState.actionBusy
    val replyTarget = uiState.replyTarget
    val attachedImageName = uiState.attachedImageName
    val hasAttachedImage = uiState.hasAttachedImage

    val draftState = rememberTextFieldState()
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var logoutDialog by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val barHeight = with(density) { barHeightPx.toDp() }
    val shouldLoadOlder by remember { derivedStateOf { listState.firstVisibleItemIndex <= 2 } }

    val isTopEntry = LocalIsTopNavEntry.current
    BackHandler(enabled = isTopEntry && replyTarget != null) { viewModel.setReplyTarget(null) }

    LaunchedEffect(replyTarget) {
        if (replyTarget != null) {
            val _ = runCatching { focusRequester.requestFocus() }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        viewModel.onForegroundChanged(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> viewModel.onForegroundChanged(true)
                    Lifecycle.Event.ON_STOP -> viewModel.onForegroundChanged(false)
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onForegroundChanged(false)
        }
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1400L)
            highlightedMessageId = null
        }
    }

    LaunchedEffect(animeinAccountEnabled) {
        viewModel.onAccountEnabledChanged(animeinAccountEnabled)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GlobalChatEvent.ShowSnackbar -> snackbar.show(scope, event.message)
                is GlobalChatEvent.ScrollToIndex -> {
                    scope.launch {
                        val _ =
                            runCatching {
                                if (event.animate) {
                                    listState.animateScrollToItem(event.index)
                                } else {
                                    listState.scrollToItem(event.index)
                                }
                            }
                    }
                }
                is GlobalChatEvent.NewMessagesArrived -> {
                    val wasNearBottom =
                        event.prevLastIndex < 0 ||
                            (
                                listState.layoutInfo.visibleItemsInfo
                                    .lastOrNull()
                                    ?.index ?: 0
                            ) >= event.prevLastIndex - 2
                    if (wasNearBottom) {
                        scope.launch {
                            val _ = runCatching { listState.animateScrollToItem(event.targetIndex) }
                        }
                    }
                }
                GlobalChatEvent.ClearDraft -> draftState.clearText()
                is GlobalChatEvent.RestoreDraft -> {
                    if (draftState.text.isEmpty()) {
                        draftState.setTextAndPlaceCursorAtEnd(event.text)
                    }
                }
                is GlobalChatEvent.JumpToMessage -> {
                    val latest = viewModel.uiState.value
                    val msgIndex = latest.messages.indexOfFirst { it.id == event.messageId }
                    if (msgIndex >= 0) {
                        val headerCount =
                            (if (latest.newsBanner != null) 1 else 0) +
                                when {
                                    latest.loadOlderError -> 1
                                    latest.loadingOlder -> 3
                                    else -> 0
                                }
                        highlightedMessageId = event.messageId
                        scope.launch {
                            val _ = runCatching { listState.animateScrollToItem(headerCount + msgIndex) }
                        }
                    }
                }
            }
        }
    }

    val imagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val read =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            val name = resolveDisplayName(ctx, uri) ?: "chat.jpg"
                            if (bytes != null && bytes.isNotEmpty()) name to bytes else null
                        }.getOrNull()
                    }
                if (read != null) {
                    viewModel.setAttachedImage(read.first, read.second)
                }
            }
        }

    LaunchedEffect(shouldLoadOlder, hasMoreOlder, loadingOlder, loadOlderError, initialScrollDone) {
        if (initialScrollDone &&
            shouldLoadOlder &&
            hasMoreOlder &&
            !loadingOlder &&
            !loadOlderError &&
            messages.isNotEmpty()
        ) {
            viewModel.loadOlder()
        }
    }

    val topBarSpace = floatingTopBarSpace()
    Box(
        Modifier
            .fillMaxSize()
            .background(screenContainerColor()),
    ) {
        BlurContentBox(
            pad = PaddingValues(top = topBarSpace),
            backdrop = backdrop,
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!animeinAccountEnabled) {
                AnimatedEmptyState(
                    icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                    title = AppStrings.get(R.string.global_chat_title),
                    message = AppStrings.get(R.string.global_chat_disabled),
                )
            } else {
                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { viewModel.loadInitial(showRefresh = true) },
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding(),
                ) {
                    when {
                        loading && messages.isEmpty() -> DiscussionListPlaceholder()
                        errorMsg != null && messages.isEmpty() -> {
                            ErrorState(
                                message = errorMsg.orEmpty(),
                                onRetry = { viewModel.loadInitial(showRefresh = false) },
                            )
                        }
                        messages.isEmpty() -> {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                                title = AppStrings.get(R.string.global_chat_empty),
                                message = AppStrings.get(R.string.global_chat_empty_desc),
                            )
                        }
                        else -> {
                            LazyColumn(
                                state = listState,
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 16.dp + LocalTopInset.current,
                                        bottom = barHeight + 8.dp,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                            ) {
                                newsBanner?.let { notice ->
                                    item(key = "chat-news") {
                                        Surface(
                                            shape = BubbleShape,
                                            color = cs.tertiaryContainer,
                                            contentColor = cs.onTertiaryContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Icon(
                                                    SolarIcons.LineDuotone.Megaphone.imageVector,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Text(
                                                    notice,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (loadOlderError) {
                                    item(key = "chat-load-older-retry") {
                                        TextButton(
                                            onClick = hapticClick { viewModel.loadOlder() },
                                            modifier = Modifier.fillMaxWidth(),
                                            shapes = ButtonDefaults.shapes(),
                                        ) { Text(AppStrings.get(R.string.str_failed_to_load_more_try_again)) }
                                    }
                                } else if (loadingOlder) {
                                    items(
                                        count = 3,
                                        key = { "chat-older-placeholder-$it" },
                                        contentType = { "discussionPlaceholder" },
                                    ) { index ->
                                        DiscussionRowPlaceholder(
                                            fraction = listOf(0.7f, 0.5f, 0.8f)[index % 3],
                                        )
                                    }
                                }
                                itemsIndexed(
                                    items = messages,
                                    key = { index, m -> m.id ?: "chat-$index-${m.id_user}-${m.time}" },
                                    contentType = { _, _ -> "chatMessage" },
                                ) { _, msg ->
                                    GlobalChatRow(
                                        message = msg,
                                        currentUserId = myUserId,
                                        loggedIn = loggedIn,
                                        actionBusy = actionBusy || sending,
                                        highlighted = !msg.id.isNullOrBlank() && msg.id == highlightedMessageId,
                                        onStartReply = { viewModel.setReplyTarget(msg) },
                                        onJumpToReply = { replyId -> viewModel.jumpToMessage(replyId) },
                                        onCopy = { text ->
                                            val cm = ctx.getSystemService(
                                                Context.CLIPBOARD_SERVICE,
                                            ) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("chat", text))
                                            snackbar.show(scope, AppStrings.get(R.string.global_chat_copied))
                                        },
                                        onEdit = { item, newText, onComplete ->
                                            viewModel.editMessage(item, newText, onComplete)
                                        },
                                        onDelete = { item, onComplete ->
                                            viewModel.deleteMessage(item, onComplete)
                                        },
                                        onReport = { item, onComplete ->
                                            viewModel.reportMessage(item, onComplete)
                                        },
                                        onOpenProfile = onOpenProfile,
                                        onOpenMovie = onOpenDetail,
                                        onOpenImage = { previewImageUrl = it },
                                        modifier = animateItemExpressive(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        ScrollEdgeButtons(
            listState = listState,
            backdrop = backdrop,
            bottomPadding = barHeight + 16.dp,
        )
        FloatingTopBar(
            backdrop = backdrop,
            onBack = onBack,
            trailingIcon = if (animeinAccountEnabled && loggedIn) SolarIcons.LineDuotone.Logout2.imageVector else null,
            trailingDescription = AppStrings.get(R.string.str_log_out),
            trailingTint = cs.error,
            onTrailingClick = { logoutDialog = true },
            modifier = Modifier.align(Alignment.TopCenter),
            title = {
                Column {
                    Text(
                        AppStrings.get(R.string.global_chat_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        AppStrings.get(R.string.global_chat_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
        FloatingBulletinHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).imePadding().padding(bottom = barHeight),
            backdrop = backdrop,
        )
        if (animeinAccountEnabled) {
            GlobalChatInputBar(
                draftState = draftState,
                loggedIn = loggedIn,
                sending = sending,
                backdrop = backdrop,
                replyTarget = replyTarget,
                attachedImageName = attachedImageName,
                hasAttachedImage = hasAttachedImage,
                onCancelReply = { viewModel.setReplyTarget(null) },
                onClearImage = { viewModel.clearAttachedImage() },
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                focusRequester = focusRequester,
                onSend = { text ->
                    draftState.clearText()
                    viewModel.submitMessage(text)
                },
                onNeedLogin = onNeedLogin,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { barHeightPx = it.height },
            )
        }
    }

    if (logoutDialog) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Logout2.imageVector,
            title = AppStrings.get(R.string.str_log_out_of_account),
            onDismiss = { logoutDialog = false },
            text = { Text(AppStrings.get(R.string.str_you_need_to_log_in_again)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_log_out)) {
                    logoutDialog = false
                    viewModel.logout()
                }
            },
            dismissButton = { DialogCancelButton { logoutDialog = false } },
        )
    }

    previewImageUrl?.let { url ->
        Dialog(
            onDismissRequest = { previewImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .hapticClick(pressFeedback = false) { previewImageUrl = null },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
                IconButton(
                    onClick = hapticClick { previewImageUrl = null },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.CloseCircle.imageVector,
                        contentDescription = stringResource(R.string.str_close),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

private fun resolveDisplayName(
    context: Context,
    uri: Uri,
): String? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
        } else {
            null
        }
    }

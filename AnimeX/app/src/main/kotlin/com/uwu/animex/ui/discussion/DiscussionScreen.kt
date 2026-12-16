@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.discussion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.DiscussionRowPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.bottomScrim
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.viewmodel.DiscussionScope
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import kotlin.math.roundToInt

private val InputBarHeight = 56.dp

private val InputBarFade = 24.dp

private val AvatarSize = 36.dp

private val ReplyAvatarSize = 28.dp

private val ThreadIndent = AvatarSize + 8.dp

private val SwipeTrigger = 64.dp

private val BubbleShape = RoundedCornerShape(20.dp)

@Composable
fun DiscussionScreen(
    movieId: String,
    movieTitle: String?,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    scope: DiscussionScope = DiscussionScope.Movie,
    targetCommentId: String? = null,
    targetParentId: String? = null,
    viewModel: DiscussionViewModel =
        viewModel(
            factory = DiscussionViewModel.factory(movieId, scope, movieTitle),
            key = "${scope.name}:$movieId",
        ),
) {
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    var draft by rememberSaveable { mutableStateOf("") }
    var logoutDialog by remember { mutableStateOf(false) }
    var scrollOnUpdate by remember { mutableStateOf(false) }
    var initialScrollDone by remember { mutableStateOf(false) }
    var deepLinkHandled by remember(targetCommentId, targetParentId) { mutableStateOf(false) }
    var deepLinkLoadAttempts by remember(targetCommentId, targetParentId) { mutableIntStateOf(0) }
    var highlightedCommentId by remember(targetCommentId) { mutableStateOf<String?>(null) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val threadCtrl = remember(viewModel) { DiscussionThreadController(viewModel, { draft }, { draft = it }) }
    val replyTarget = threadCtrl.replyTarget
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val barHeight = with(density) { barHeightPx.toDp() }
    val listState = rememberLazyListState()
    val shouldLoadOlder by remember { derivedStateOf { listState.firstVisibleItemIndex <= 2 } }
    val backdrop = rememberBlurBackdrop()
    val isEpisode = scope == DiscussionScope.Episode
    val headerTitle = if (isEpisode) AppStrings.get(R.string.str_comments) else AppStrings.get(R.string.str_discussions)
    val emptyTitle = if (isEpisode) {
        AppStrings.get(
            R.string.str_no_comments_yet,
        )
    } else {
        AppStrings.get(R.string.str_no_discussions_yet)
    }
    val inputHint = if (isEpisode) {
        AppStrings.get(
            R.string.str_write_a_comment,
        )
    } else {
        AppStrings.get(R.string.str_write_a_discussion)
    }
    val items =
        when (val s = state) {
            is UiState.Ready -> s.value
            else -> emptyList()
        }
    val chronologicalItems = remember(items) { items.asReversed() }

    BackHandler(enabled = replyTarget != null) { threadCtrl.cancelReply() }

    LaunchedEffect(viewModel) {
        viewModel.sendError.collect { snackbar.show(snackScope, it) }
    }

    LaunchedEffect(replyTarget) {
        if (replyTarget != null) {
            val _ = runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(items) {
        if (items.isNotEmpty()) {
            viewModel.markViewed(items)
        }
    }

    LaunchedEffect(highlightedCommentId) {
        if (highlightedCommentId != null) {
            delay(3_000L)
            highlightedCommentId = null
        }
    }

    val deepLinkAnchorId = targetParentId?.takeIf(String::isNotBlank) ?: targetCommentId?.takeIf(String::isNotBlank)
    val deepLinkPending = deepLinkAnchorId != null && !deepLinkHandled

    LaunchedEffect(chronologicalItems, deepLinkAnchorId, deepLinkHandled) {
        if (chronologicalItems.isEmpty()) return@LaunchedEffect
        if (deepLinkAnchorId != null && !deepLinkHandled) {
            val matchIndex = chronologicalItems.indexOfFirst { it.id == deepLinkAnchorId }
            if (matchIndex >= 0) {
                val targetItem = chronologicalItems[matchIndex]
                val headerOffset = if (loadMoreError) {
                    1
                } else if (loadingMore) {
                    3
                } else {
                    0
                }
                val scrollIndex = (matchIndex + headerOffset).coerceAtLeast(0)
                listState.scrollToItem(scrollIndex)
                if (!targetParentId.isNullOrBlank() && isEpisode) {
                    val thread = threadCtrl.threadOf(deepLinkAnchorId)
                    threadCtrl.loadThread(targetItem, thread) {
                        highlightedCommentId = targetCommentId?.takeIf(String::isNotBlank) ?: deepLinkAnchorId
                        snackScope.launch {
                            val updatedIndex = chronologicalItems.indexOfFirst { it.id == deepLinkAnchorId }
                            if (updatedIndex >= 0) {
                                listState.animateScrollToItem(updatedIndex)
                            }
                        }
                    }
                } else {
                    highlightedCommentId = targetCommentId?.takeIf(String::isNotBlank) ?: deepLinkAnchorId
                }
                deepLinkHandled = true
                initialScrollDone = true
                scrollOnUpdate = false
            } else if (hasMore && !loadingMore && !loadMoreError && deepLinkLoadAttempts < 5) {
                deepLinkLoadAttempts += 1
                viewModel.loadMore()
            } else if (!loadingMore) {
                deepLinkHandled = true
                if (!initialScrollDone) {
                    listState.scrollToItem(chronologicalItems.lastIndex)
                    initialScrollDone = true
                }
            }
            return@LaunchedEffect
        }
        if (!initialScrollDone || scrollOnUpdate) {
            listState.animateScrollToItem(chronologicalItems.lastIndex)
            initialScrollDone = true
            scrollOnUpdate = false
        }
    }

    LaunchedEffect(shouldLoadOlder, hasMore, loadingMore, loadMoreError, initialScrollDone, deepLinkPending) {
        if (initialScrollDone && !deepLinkPending && shouldLoadOlder && hasMore && !loadingMore && !loadMoreError) {
            viewModel.loadMore()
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
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { viewModel.refresh() },
                errors = viewModel.refreshError,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding(),
            ) {
                UiStateContent(
                    state = state,
                    onRetry = { viewModel.refresh() },
                    loading = { DiscussionListPlaceholder() },
                ) { _ ->
                    if (chronologicalItems.isEmpty()) {
                        AnimatedEmptyState(
                            icon = Icons.Outlined.Forum,
                            title = emptyTitle,
                            message = AppStrings.get(R.string.str_be_the_first),
                        )
                    } else {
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
                            if (loadMoreError) {
                                item(key = "load-more-retry") {
                                    TextButton(
                                        onClick = hapticClick { viewModel.retryLoadMore() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text(AppStrings.get(R.string.str_failed_to_load_more_try_again)) }
                                }
                            } else if (loadingMore) {
                                items(
                                    count = 3,
                                    key = { "load-more-placeholder-$it" },
                                    contentType = { "discussionPlaceholder" },
                                ) { index ->
                                    DiscussionRowPlaceholder(
                                        fraction = listOf(0.7f, 0.5f, 0.8f)[index % 3],
                                    )
                                }
                            }
                            itemsIndexed(chronologicalItems, key = { index, d -> d.id ?: "item-$index" }) { _, d ->
                                val thread =
                                    if (isEpisode) {
                                        d.id
                                            ?.takeIf(
                                                String::isNotBlank,
                                            )?.let(threadCtrl::threadOf)
                                    } else {
                                        null
                                    }
                                DiscussionRow(
                                    discussion = d,
                                    currentUserId = session?.id,
                                    loggedIn = loggedIn,
                                    isEpisode = isEpisode,
                                    actionBusy = actionBusy || sending,
                                    thread = thread,
                                    onToggleReplies = { threadCtrl.toggleThread(d) },
                                    onStartReply = threadCtrl::startReply,
                                    onEdit = { item, text, onComplete ->
                                        viewModel.edit(item, text) {
                                            onComplete()
                                            snackbar.show(
                                                snackScope,
                                                if (isEpisode) {
                                                    AppStrings.get(
                                                        R.string.str_comment_updated,
                                                    )
                                                } else {
                                                    AppStrings.get(R.string.str_discussion_updated)
                                                },
                                            )
                                        }
                                    },
                                    onDelete = { item, onComplete ->
                                        viewModel.delete(item) {
                                            onComplete()
                                            snackbar.show(
                                                snackScope,
                                                if (isEpisode) {
                                                    AppStrings.get(
                                                        R.string.str_comment_deleted,
                                                    )
                                                } else {
                                                    AppStrings.get(R.string.str_discussion_deleted)
                                                },
                                            )
                                        }
                                    },
                                    onReport = { item, onComplete ->
                                        viewModel.report(item) {
                                            onComplete()
                                            snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                                        }
                                    },
                                    onReact = { item, type -> viewModel.react(item, type) },
                                    onReplyEdit = { reply, text, onComplete ->
                                        viewModel.editReply(reply, text) {
                                            thread?.let { t ->
                                                t.replies =
                                                    t.replies.map {
                                                        if (it.id == reply.id) {
                                                            it.copy(
                                                                text = text,
                                                                message = text,
                                                                content = text,
                                                                timeUpdated = "1",
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                            }
                                            onComplete()
                                            snackbar.show(snackScope, AppStrings.get(R.string.str_comment_updated))
                                        }
                                    },
                                    onReplyDelete = { reply, onComplete ->
                                        viewModel.deleteReply(reply) {
                                            thread?.let { t ->
                                                t.replies = t.replies.filterNot { it.id == reply.id }
                                            }
                                            onComplete()
                                            snackbar.show(snackScope, AppStrings.get(R.string.str_comment_deleted))
                                        }
                                    },
                                    onReplyReport = { reply, onComplete ->
                                        viewModel.reportReply(reply) {
                                            onComplete()
                                            snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                                        }
                                    },
                                    onReplyReact = { reply, type ->
                                        viewModel.reactReply(reply, type) { updated ->
                                            thread?.let { t ->
                                                t.replies =
                                                    t.replies.map { if (it.id == updated.id) updated else it }
                                            }
                                        }
                                    },
                                    onOpenProfile = onOpenProfile,
                                    highlightedId = highlightedCommentId,
                                    modifier = animateItemExpressive(),
                                )
                            }
                        }
                    }
                }
            }
        }
        FloatingTopBar(
            backdrop = backdrop,
            onBack = onBack,
            trailingIcon = if (loggedIn) Icons.AutoMirrored.Outlined.Logout else null,
            trailingDescription = AppStrings.get(R.string.str_log_out),
            trailingTint = MaterialTheme.colorScheme.error,
            onTrailingClick = { logoutDialog = true },
            modifier = Modifier.align(Alignment.TopCenter),
            title = {
                Column {
                    Text(
                        headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!movieTitle.isNullOrBlank()) {
                        Text(
                            movieTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
        )
        FloatingBulletinHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).imePadding().padding(bottom = barHeight),
            backdrop = backdrop,
        )
        if (animeinAccountEnabled) {
            DiscussionInputBar(
                draft = draft,
                onDraftChange = { draft = it },
                loggedIn = loggedIn,
                sending = sending,
                backdrop = backdrop,
                placeholder = if (replyTarget != null) AppStrings.get(R.string.str_write_a_reply) else inputHint,
                replyTo = replyTarget,
                onCancelReply = threadCtrl::cancelReply,
                focusRequester = focusRequester,
                onSend = { text ->
                    val target = replyTarget
                    if (target == null) {
                        viewModel.send(text) {
                            draft = ""
                            scrollOnUpdate = true
                        }
                    } else {
                        viewModel.reply(target.parent, text) {
                            draft = ""
                            threadCtrl.replyTarget = null
                            snackbar.show(snackScope, AppStrings.get(R.string.str_reply_sent))
                            target.parent.id?.takeIf(String::isNotBlank)?.let { id ->
                                threadCtrl.loadThread(target.parent, threadCtrl.threadOf(id))
                            }
                        }
                    }
                },
                onNeedLogin = onNeedLogin,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .onSizeChanged { barHeightPx = it.height },
            )
        }
    }

    if (logoutDialog) {
        AppDialog(
            icon = Icons.AutoMirrored.Outlined.Logout,
            title = AppStrings.get(R.string.str_log_out_of_account),
            onDismiss = { logoutDialog = false },
            text = { Text(AppStrings.get(R.string.str_you_need_to_log_in_again)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_log_out)) {
                    logoutDialog = false
                    snackScope.launch { UserApi.logout() }
                }
            },
            dismissButton = { DialogCancelButton { logoutDialog = false } },
        )
    }
}

@Composable
private fun DiscussionInputBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    loggedIn: Boolean,
    sending: Boolean,
    backdrop: LayerBackdrop?,
    onSend: (String) -> Unit,
    onNeedLogin: () -> Unit,
    replyTo: ReplyTarget?,
    onCancelReply: () -> Unit,
    focusRequester: FocusRequester,
    placeholder: String = AppStrings.get(R.string.str_write_a_discussion),
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val brush = remember(cs.background) { bottomScrim(cs.background) }
    val useProgressiveBlur = isProgressiveBlurActive(backdrop)
    val shape = RoundedCornerShape(InputBarHeight / 2)
    val previewShape = CircleShape
    val canSend = loggedIn && !sending && draft.isNotBlank()

    Box(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .then(
                    if (useProgressiveBlur) {
                        Modifier.progressiveBlurEffect(backdrop, ProgressiveBlur.Bottom)
                    } else {
                        Modifier.drawBehind {
                            val extra = InputBarFade.toPx()
                            drawRect(brush, topLeft = Offset(0f, -extra), size = Size(size.width, size.height + extra))
                        }
                    },
                ),
        )
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 8.dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
        ) {
            AnimatedContent(
                targetState = replyTo,
                transitionSpec = {
                    (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically())
                },
                label = "reply-preview",
            ) { target ->
                if (target != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .barGlass(glassStyle, backdrop, previewShape, cs.surfaceContainer)
                            .clip(previewShape)
                            .padding(start = 20.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(3.dp)
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(cs.primary),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                AppStrings.get(R.string.fmt_replying_to, target.username),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                target.snippet.replace('\n', ' '),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = hapticClick(block = onCancelReply)) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = AppStrings.get(R.string.str_cancel_reply),
                                tint = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = InputBarHeight)
                        .then(if (loggedIn) Modifier else Modifier.hapticClick(onClick = onNeedLogin))
                        .barGlass(
                            glassStyle,
                            backdrop,
                            shape,
                            cs.surfaceContainer,
                            strokeCornerRadius =
                                InputBarHeight / 2,
                        ).clip(shape)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (loggedIn) {
                        val draftState = rememberTextFieldState(initialText = draft)
                        val latestDraft by rememberUpdatedState(draft)
                        val latestOnDraftChange by rememberUpdatedState(onDraftChange)
                        LaunchedEffect(draft) {
                            if (draftState.text.toString() != draft) {
                                draftState.setTextAndPlaceCursorAtEnd(draft)
                            }
                        }
                        LaunchedEffect(draftState) {
                            snapshotFlow { draftState.text.toString() }.collect { current ->
                                if (current != latestDraft) latestOnDraftChange(current)
                            }
                        }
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
                                        placeholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                inner()
                            },
                        )
                    } else {
                        Text(
                            AppStrings.get(R.string.str_log_in_to_join_discussions),
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                FloatingGlassButton(
                    contentDescription = if (loggedIn) {
                        AppStrings.get(
                            R.string.str_send,
                        )
                    } else {
                        AppStrings.get(R.string.str_log_in)
                    },
                    onClick =
                        hapticClick {
                            if (!loggedIn) {
                                onNeedLogin()
                            } else if (canSend) {
                                onSend(draft.trim())
                            }
                        },
                    backdrop = backdrop,
                    size = InputBarHeight,
                ) {
                    when {
                        sending -> AppLoadingIndicator(Modifier.size(24.dp))
                        !loggedIn -> Icon(
                            Icons.AutoMirrored.Outlined.Login,
                            contentDescription = null,
                            tint = cs.onSurface,
                        )
                        else ->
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

@Composable
private fun SwipeToReply(
    enabled: Boolean,
    onReply: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val triggerPx = with(LocalDensity.current) { SwipeTrigger.toPx() }
    val maxPx = triggerPx * 1.35f
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    val passed by remember(triggerPx) { derivedStateOf { offset <= -triggerPx } }
    val tick = rememberStableHapticAction(HapticFeedbackType.SegmentTick)
    val latestReply by rememberUpdatedState(onReply)

    Box(
        modifier
            .fillMaxWidth()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var crossed = false
                val settle: () -> Unit = {
                    scope.launch {
                        animate(
                            initialValue = offset,
                            targetValue = 0f,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                        ) { value, _ -> offset = value }
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { crossed = false },
                    onDragEnd = {
                        val triggered = offset <= -triggerPx
                        settle()
                        if (triggered) latestReply()
                    },
                    onDragCancel = { settle() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val step = if (offset <= -triggerPx) dragAmount * 0.4f else dragAmount
                        offset = (offset + step).coerceIn(-maxPx, 0f)
                        val nowCrossed = offset <= -triggerPx
                        if (nowCrossed && !crossed) tick()
                        crossed = nowCrossed
                    },
                )
            },
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .size(36.dp)
                .graphicsLayer {
                    val progress = (-offset / triggerPx).coerceIn(0f, 1f)
                    alpha = progress
                    scaleX = 0.6f + 0.4f * progress
                    scaleY = scaleX
                }.background(if (passed) cs.primary else cs.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.Reply,
                contentDescription = null,
                tint = if (passed) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}

@Composable
private fun ActionLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val color = if (active) cs.primary else cs.onSurfaceVariant
    Row(
        modifier
            .then(if (enabled && !readOnly) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .alpha(if (enabled || readOnly) 1f else 0.38f)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        if (text.isNotEmpty()) {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = color,
            )
        }
    }
}

@Composable
private fun ThreadToggle(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .then(if (enabled) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.primary,
        )
    }
}

@Composable
private fun ReplyItem(
    reply: UserApi.Discussion,
    canReply: Boolean,
    onReply: () -> Unit,
    currentUserId: String? = null,
    loggedIn: Boolean = false,
    actionBusy: Boolean = false,
    socialActions: Boolean = true,
    onEdit: (UserApi.Discussion, String, () -> Unit) -> Unit = { _, _, _ -> },
    onDelete: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReport: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReact: (UserApi.Discussion, String) -> Unit = { _, _ -> },
    highlighted: Boolean = false,
    readOnly: Boolean = false,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && reply.userId == currentUserId
    val hasId = !reply.id.isNullOrBlank()
    var actionsExpanded by remember(reply.id) { mutableStateOf(false) }
    var editDialog by remember(reply.id) { mutableStateOf(false) }
    var deleteDialog by remember(reply.id) { mutableStateOf(false) }
    var reportDialog by remember(reply.id) { mutableStateOf(false) }
    var editText by remember(reply.id, reply.body()) { mutableStateOf(reply.body()) }
    val canOpenActions = !readOnly && loggedIn && hasId && !actionBusy
    val reactEnabled = loggedIn && hasId
    val liked = reply.reaction.equals("Y", true)
    val disliked = reply.reaction.equals("N", true)
    val time = reply.time ?: reply.createdAt
    val meta =
        listOfNotNull(
            time?.takeIf { it.isNotBlank() },
            "diedit".takeIf { !reply.timeUpdated.isNullOrBlank() },
        ).joinToString(" · ")
    val replyUserId = reply.userId?.takeIf { it.isNotBlank() }
    val openReplyProfile = {
        replyUserId?.let { onOpenProfile(it, reply.username, reply.pokemon ?: reply.image) }
        Unit
    }
    val bubbleColor by animateColorAsState(
        targetValue =
            when {
                highlighted -> cs.tertiaryContainer
                isMine -> cs.primaryContainer
                else -> cs.surfaceContainer
            },
        animationSpec = tween(durationMillis = 450),
        label = "reply-highlight",
    )
    SwipeToReply(enabled = canReply, onReply = onReply) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            UserAvatar(
                reply.username,
                size = ReplyAvatarSize,
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .then(if (replyUserId != null) Modifier.hapticClick(onClick = openReplyProfile) else Modifier),
                pokemon = reply.pokemon ?: reply.image,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Box {
                    Surface(
                        color = bubbleColor,
                        shape = RoundedCornerShape(18.dp),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .then(
                                    if (replyUserId != null || canOpenActions) {
                                        Modifier.hapticClick(
                                            onLongClick = { if (canOpenActions) actionsExpanded = true },
                                            onClick = openReplyProfile,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                reply.username ?: AppStrings.get(R.string.str_user),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (reply.body().isNotBlank()) {
                                Text(reply.body(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                        if (isMine) {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_edit)) },
                                enabled = !actionBusy,
                                onClick = {
                                    actionsExpanded = false
                                    editText = reply.body()
                                    editDialog = true
                                },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.action_delete)) },
                                enabled = !actionBusy,
                                isDestructive = true,
                                onClick = {
                                    actionsExpanded = false
                                    deleteDialog = true
                                },
                            )
                        } else {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_report)) },
                                enabled = !actionBusy,
                                isDestructive = true,
                                onClick = {
                                    actionsExpanded = false
                                    reportDialog = true
                                },
                            )
                        }
                    }
                }
                Row(Modifier.padding(start = 6.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp),
                        )
                    }
                    if (!readOnly) {
                        ActionLabel(
                            AppStrings.get(R.string.str_reply),
                            enabled = canReply,
                            onClick = onReply,
                        )
                    }
                    if (socialActions) {
                        ActionLabel(
                            text = reply.likeCount ?: "0",
                            icon = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            active = liked,
                            enabled = reactEnabled,
                            readOnly = readOnly,
                            onClick = { onReact(reply, if (liked) "-" else "Y") },
                        )
                        ActionLabel(
                            text = reply.dislikeCount ?: "0",
                            icon = if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                            active = disliked,
                            enabled = reactEnabled,
                            readOnly = readOnly,
                            onClick = { onReact(reply, if (disliked) "-" else "N") },
                        )
                    }
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = Icons.Outlined.Edit,
            title = AppStrings.get(R.string.str_edit_comment),
            onDismiss = { if (!actionBusy) editDialog = false },
            text = {
                val editState = rememberTextFieldState(initialText = editText)
                LaunchedEffect(editState) {
                    snapshotFlow { editState.text.toString() }.collect { editText = it }
                }
                OutlinedTextField(
                    state = editState,
                    label = { Text(AppStrings.get(R.string.str_text)) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != reply.body().trim()) {
                        onEdit(reply, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = Icons.Outlined.Delete,
            title = AppStrings.get(R.string.str_delete_comment),
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.str_this_action_cannot_be_undone)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(reply) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = Icons.Outlined.Flag,
            title = AppStrings.get(R.string.str_report_comment),
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.str_your_report_will_be_sent_to)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(reply) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

@Composable
internal fun DiscussionRow(
    discussion: UserApi.Discussion,
    currentUserId: String?,
    loggedIn: Boolean,
    isEpisode: Boolean,
    actionBusy: Boolean,
    thread: ThreadState?,
    onToggleReplies: () -> Unit,
    onStartReply: (ReplyTarget) -> Unit,
    onEdit: (UserApi.Discussion, String, () -> Unit) -> Unit,
    onDelete: (UserApi.Discussion, () -> Unit) -> Unit,
    onReport: (UserApi.Discussion, () -> Unit) -> Unit,
    onReact: (UserApi.Discussion, String) -> Unit,
    onReplyEdit: (UserApi.Discussion, String, () -> Unit) -> Unit = { _, _, _ -> },
    onReplyDelete: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReplyReport: (UserApi.Discussion, () -> Unit) -> Unit = { _, _ -> },
    onReplyReact: (UserApi.Discussion, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    highlightedId: String? = null,
    readOnly: Boolean = false,
    socialActions: Boolean = isEpisode,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && discussion.userId == currentUserId
    val hasId = !discussion.id.isNullOrBlank()
    var actionsExpanded by remember(discussion.id) { mutableStateOf(false) }
    var editDialog by remember(discussion.id) { mutableStateOf(false) }
    var deleteDialog by remember(discussion.id) { mutableStateOf(false) }
    var reportDialog by remember(discussion.id) { mutableStateOf(false) }
    var editText by remember(discussion.id, discussion.body()) { mutableStateOf(discussion.body()) }
    val canOpenActions = !readOnly && loggedIn && hasId && !actionBusy
    val canReply = !readOnly && socialActions && loggedIn && hasId && !actionBusy
    val replyCount = discussion.replyCount?.toIntOrNull() ?: 0
    val expanded = thread?.expanded == true
    val showThreadLine =
        thread != null && thread.expanded && !thread.loading && thread.replies.isNotEmpty()
    val lineColor = cs.outlineVariant
    val liked = discussion.reaction.equals("Y", true)
    val disliked = discussion.reaction.equals("N", true)
    val reactEnabled = loggedIn && hasId
    val time = discussion.time ?: discussion.createdAt
    val meta =
        listOfNotNull(
            time?.takeIf { it.isNotBlank() },
            "diedit".takeIf { !discussion.timeUpdated.isNullOrBlank() },
        ).joinToString(" · ")
    val replyToComment = {
        onStartReply(
            ReplyTarget(discussion, discussion.username ?: AppStrings.get(R.string.str_user), discussion.body(), false),
        )
    }

    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (showThreadLine) {
                    val x = AvatarSize.toPx() / 2
                    drawLine(
                        color = lineColor,
                        start = Offset(x, AvatarSize.toPx() + 6.dp.toPx()),
                        end = Offset(x, size.height - 12.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SwipeToReply(enabled = canReply, onReply = replyToComment) {
            val authorId = discussion.userId?.takeIf { it.isNotBlank() }
            val openAuthorProfile = {
                authorId?.let { onOpenProfile(it, discussion.username, discussion.pokemon ?: discussion.image) }
                Unit
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                UserAvatar(
                    discussion.username,
                    size = AvatarSize,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .then(
                                if (authorId !=
                                    null
                                ) {
                                    Modifier.hapticClick(onClick = openAuthorProfile)
                                } else {
                                    Modifier
                                },
                            ),
                    pokemon = discussion.pokemon ?: discussion.image,
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    val isHighlighted = !highlightedId.isNullOrBlank() && discussion.id == highlightedId
                    val bubbleColor by animateColorAsState(
                        targetValue =
                            when {
                                isHighlighted -> cs.tertiaryContainer
                                isMine -> cs.primaryContainer
                                else -> cs.surfaceContainer
                            },
                        animationSpec = tween(durationMillis = 450),
                        label = "discussion-highlight",
                    )
                    Box {
                        Surface(
                            color = bubbleColor,
                            shape = BubbleShape,
                            modifier =
                                Modifier
                                    .clip(BubbleShape)
                                    .hapticClick(
                                        onLongClick = { if (canOpenActions) actionsExpanded = true },
                                        onClick = openAuthorProfile,
                                    ),
                        ) {
                            Column(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        discussion.username ?: AppStrings.get(R.string.str_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (discussion.type.equals("A", true)) {
                                        Text("Admin", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                                    }
                                    discussion.rank?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { rank ->
                                        if (rank in 1..10) {
                                            val (rankIcon, rankBg, rankFg) =
                                                when (rank) {
                                                    1 -> Triple(
                                                        Icons.Filled.EmojiEvents,
                                                        cs.primaryContainer,
                                                        cs.onPrimaryContainer,
                                                    )
                                                    2 -> Triple(
                                                        Icons.Filled.WorkspacePremium,
                                                        cs.secondaryContainer,
                                                        cs.onSecondaryContainer,
                                                    )
                                                    else -> Triple(
                                                        Icons.Filled.MilitaryTech,
                                                        cs.tertiaryContainer,
                                                        cs.onTertiaryContainer,
                                                    )
                                                }
                                            Surface(shape = CircleShape, color = rankBg) {
                                                Icon(
                                                    imageVector = rankIcon,
                                                    contentDescription = "#$rank",
                                                    tint = rankFg,
                                                    modifier = Modifier
                                                        .padding(
                                                            horizontal = 6.dp,
                                                            vertical = 3.dp,
                                                        ).size(14.dp),
                                                )
                                            }
                                        } else {
                                            Surface(shape = CircleShape, color = cs.surfaceContainerHighest) {
                                                Text(
                                                    "#$rank",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = cs.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (discussion.body().isNotBlank()) {
                                    Text(discussion.body(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            if (isMine) {
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.str_edit)) },
                                    enabled = !actionBusy,
                                    onClick = {
                                        actionsExpanded = false
                                        editText = discussion.body()
                                        editDialog = true
                                    },
                                )
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.action_delete)) },
                                    enabled = !actionBusy,
                                    isDestructive = true,
                                    onClick = {
                                        actionsExpanded = false
                                        deleteDialog = true
                                    },
                                )
                            } else {
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.str_report)) },
                                    enabled = !actionBusy,
                                    isDestructive = true,
                                    onClick = {
                                        actionsExpanded = false
                                        reportDialog = true
                                    },
                                )
                            }
                        }
                    }
                    Row(Modifier.padding(start = 6.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp),
                            )
                        }
                        if (socialActions) {
                            if (!readOnly) {
                                ActionLabel(
                                    AppStrings.get(R.string.str_reply),
                                    enabled = canReply,
                                    onClick = replyToComment,
                                )
                            }
                            ActionLabel(
                                text = discussion.likeCount ?: "0",
                                icon = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                active = liked,
                                enabled = reactEnabled,
                                readOnly = readOnly,
                                onClick = { onReact(discussion, if (liked) "-" else "Y") },
                            )
                            ActionLabel(
                                text = discussion.dislikeCount ?: "0",
                                icon = if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                active = disliked,
                                enabled = reactEnabled,
                                readOnly = readOnly,
                                onClick = { onReact(discussion, if (disliked) "-" else "N") },
                            )
                        }
                    }
                }
            }
        }
        if (socialActions && (replyCount > 0 || expanded)) {
            Column(
                Modifier.fillMaxWidth().padding(start = ThreadIndent),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!expanded) {
                    ThreadToggle(
                        AppStrings.get(R.string.fmt_view_replies, replyCount),
                        enabled = hasId,
                        onClick = onToggleReplies,
                    )
                } else {
                    when {
                        thread.loading ->
                            Text(
                                AppStrings.get(R.string.str_loading_replies),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        thread.replies.isEmpty() ->
                            Text(
                                AppStrings.get(R.string.str_no_replies_yet),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        else -> {
                            thread.replies.forEach { reply ->
                                ReplyItem(
                                    reply = reply,
                                    currentUserId = currentUserId,
                                    loggedIn = loggedIn,
                                    actionBusy = actionBusy,
                                    socialActions = socialActions,
                                    onEdit = onReplyEdit,
                                    onDelete = onReplyDelete,
                                    onReport = onReplyReport,
                                    onReact = onReplyReact,
                                    highlighted = !highlightedId.isNullOrBlank() && reply.id == highlightedId,
                                    readOnly = readOnly,
                                    canReply = canReply,
                                    onReply = {
                                        onStartReply(
                                            ReplyTarget(
                                                parent = discussion,
                                                username = reply.username ?: AppStrings.get(R.string.str_user),
                                                snippet = reply.body(),
                                                mention = true,
                                            ),
                                        )
                                    },
                                    onOpenProfile = onOpenProfile,
                                )
                            }
                        }
                    }
                    ThreadToggle(AppStrings.get(R.string.str_hide_replies), enabled = true, onClick = onToggleReplies)
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = Icons.Outlined.Edit,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_edit_comment,
                )
            } else {
                AppStrings.get(R.string.str_edit_discussion)
            },
            onDismiss = { if (!actionBusy) editDialog = false },
            text = {
                val editState = rememberTextFieldState(initialText = editText)
                LaunchedEffect(editState) {
                    snapshotFlow { editState.text.toString() }.collect { editText = it }
                }
                OutlinedTextField(
                    state = editState,
                    label = { Text(AppStrings.get(R.string.str_text)) },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_save)) {
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != discussion.body().trim()) {
                        onEdit(discussion, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = Icons.Outlined.Delete,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_delete_comment,
                )
            } else {
                AppStrings.get(R.string.str_delete_discussion)
            },
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.str_this_action_cannot_be_undone)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(discussion) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = Icons.Outlined.Flag,
            title = if (isEpisode) {
                AppStrings.get(
                    R.string.str_report_comment,
                )
            } else {
                AppStrings.get(R.string.str_report_discussion)
            },
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.str_your_report_will_be_sent_to)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(discussion) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.discussion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.DiscussionRowPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.bottomScrim
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.viewmodel.DiscussionScope
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Forward
import io.github.wolfeleo2.solaricons.lineduotone.Login2
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur

private val InputBarHeight = 56.dp

private val InputBarFade = 24.dp

internal val AvatarSize = 36.dp

internal val ReplyAvatarSize = 28.dp

internal val ThreadIndent = AvatarSize + 8.dp


internal val BubbleShape = RoundedCornerShape(20.dp)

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
    val draftState = rememberTextFieldState()
    var logoutDialog by remember { mutableStateOf(false) }
    var scrollOnUpdate by remember { mutableStateOf(false) }
    var initialScrollDone by remember { mutableStateOf(false) }
    var deepLinkHandled by remember(targetCommentId, targetParentId) { mutableStateOf(false) }
    var deepLinkLoadAttempts by remember(targetCommentId, targetParentId) { mutableIntStateOf(0) }
    var highlightedCommentId by remember(targetCommentId) { mutableStateOf<String?>(null) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val threadCtrl =
        remember(viewModel, draftState) {
            DiscussionThreadController(
                viewModel = viewModel,
                getDraft = { draftState.text.toString() },
                setDraft = { draftState.setTextAndPlaceCursorAtEnd(it) },
            )
        }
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

    val isTopEntry = LocalIsTopNavEntry.current
    BackHandler(enabled = isTopEntry && replyTarget != null) { threadCtrl.cancelReply() }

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
                            icon = SolarIcons.LineDuotone.Dialog2.imageVector,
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
                            itemsIndexed(chronologicalItems, key = {
                                index,
                                d,
                                ->
                                d.id ?: "item-$index"
                            }, contentType = { _, _ -> "discussion" }) { _, d ->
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
        ScrollEdgeButtons(
            listState = listState,
            backdrop = backdrop,
            bottomPadding = barHeight + 16.dp,
        )
        FloatingTopBar(
            backdrop = backdrop,
            onBack = onBack,
            trailingIcon = if (loggedIn) SolarIcons.LineDuotone.Logout2.imageVector else null,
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
                draftState = draftState,
                loggedIn = loggedIn,
                sending = sending,
                backdrop = backdrop,
                placeholder = if (replyTarget != null) AppStrings.get(R.string.str_write_a_reply) else inputHint,
                replyTo = replyTarget,
                onCancelReply = threadCtrl::cancelReply,
                focusRequester = focusRequester,
                onSend = { text ->
                    val target = replyTarget
                    draftState.clearText()
                    if (target == null) {
                        viewModel.send(
                            text = text,
                            onFailure = {
                                if (draftState.text.isEmpty()) {
                                    draftState.setTextAndPlaceCursorAtEnd(text)
                                }
                            },
                        ) {
                            scrollOnUpdate = true
                        }
                    } else {
                        threadCtrl.replyTarget = null
                        viewModel.reply(
                            discussion = target.parent,
                            text = text,
                            onFailure = {
                                if (draftState.text.isEmpty()) {
                                    draftState.setTextAndPlaceCursorAtEnd(text)
                                }
                                if (threadCtrl.replyTarget == null) {
                                    threadCtrl.replyTarget = target
                                }
                            },
                        ) {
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
                    snackScope.launch { UserApi.logout() }
                }
            },
            dismissButton = { DialogCancelButton { logoutDialog = false } },
        )
    }
}

@Composable
private fun DiscussionInputBar(
    draftState: TextFieldState,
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
    val canSend = loggedIn && !sending && draftState.text.isNotBlank()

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
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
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
                                SolarIcons.LineDuotone.CloseCircle.imageVector,
                                contentDescription = AppStrings.get(R.string.str_close),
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
                                onSend(draftState.text.toString().trim())
                            }
                        },
                    backdrop = backdrop,
                    size = InputBarHeight,
                ) {
                    when {
                        sending -> AppLoadingIndicator(Modifier.size(24.dp))
                        !loggedIn -> Icon(
                            SolarIcons.LineDuotone.Login2.imageVector,
                            contentDescription = null,
                            tint = cs.onSurface,
                        )
                        else ->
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
}

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.discussion.CommentInputBar
import com.uwu.animex.ui.discussion.DiscussionRow
import com.uwu.animex.ui.viewmodel.ManraPlayUi
import com.uwu.animex.ui.viewmodel.ManraPlayViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2

@Composable
internal fun ManraNarrationCard(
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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun ManraShortVideoLayer(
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
internal fun ManraChapterCommentsSheet(
    chapterId: String,
    ui: ManraPlayUi,
    viewModel: ManraPlayViewModel,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String?) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val session by UserSession.user.collectAsStateWithLifecycle()
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val draftState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val items = ui.commentItems
    val loading = ui.commentLoading
    val loadingMore = ui.commentLoadingMore
    val sending = ui.commentSending
    val reactingId = ui.reactingCommentId
    val hasMore = ui.commentHasMore
    val error = ui.commentError

    LaunchedEffect(chapterId) {
        viewModel.loadComments(reset = true)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    LaunchedEffect(viewModel) {
        viewModel.commentSent.collect {
            try {
                listState.requestScrollToItem(0)
            } catch (_: Throwable) {
            }
        }
    }

    val shouldLoadMore by remember(hasMore, loading, loadingMore) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3 && hasMore && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadComments(reset = false)
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().imePadding().heightIn(min = 360.dp, max = 560.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    AppStrings.get(R.string.str_comments),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = hapticClick(block = onDismiss)) {
                    Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null)
                }
            }
            HorizontalDivider(color = cs.outlineVariant)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        DiscussionListPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(message = error, onRetry = { viewModel.loadComments(reset = true) })
                    }
                    items.isEmpty() -> {
                        AnimatedEmptyState(
                            icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                            title = AppStrings.get(R.string.str_no_comments_yet),
                            message = AppStrings.get(R.string.str_be_the_first),
                        )
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items, key = {
                                index,
                                c,
                                ->
                                c.id.ifBlank { "item-$index" }
                            }, contentType = {
                                _,
                                _,
                                ->
                                "comment"
                            }) { _, item ->
                                val discussion =
                                    remember(item) {
                                        UserApi.Discussion(
                                            id = item.id,
                                            userId = item.userId,
                                            username = item.username,
                                            pokemon = item.pokemon,
                                            text = item.text,
                                            time = item.time,
                                            likeCount = item.likeCount.toString(),
                                            dislikeCount = item.dislikeCount.toString(),
                                            reaction =
                                                when {
                                                    item.liked -> "Y"
                                                    item.disliked -> "N"
                                                    else -> "-"
                                                },
                                        )
                                    }
                                DiscussionRow(
                                    discussion = discussion,
                                    currentUserId = session?.id,
                                    loggedIn = loggedIn,
                                    isEpisode = true,
                                    socialActions = true,
                                    readOnly = true,
                                    allowReactions = true,
                                    actionBusy = sending || reactingId == item.id,
                                    thread = null,
                                    onToggleReplies = {},
                                    onStartReply = {},
                                    onEdit = { _, _, _ -> },
                                    onDelete = { _, _ -> },
                                    onReport = { _, _ -> },
                                    onReact = { _, reaction ->
                                        if (!loggedIn) {
                                            onNeedLogin()
                                            return@DiscussionRow
                                        }
                                        viewModel.reactComment(item, reaction)
                                    },
                                    onOpenProfile = { uid, uname, _ -> onOpenUserProfile(uid, uname) },
                                    modifier = animateItemExpressive(),
                                )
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
                FloatingBulletinHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
            }
            CommentInputBar(
                draftState = draftState,
                loggedIn = loggedIn,
                sending = sending,
                username = session?.username,
                placeholder = AppStrings.get(R.string.str_write_a_comment),
                replyTo = null,
                onCancelReply = {},
                focusRequester = focusRequester,
                onNeedLogin = onNeedLogin,
                onSend = { text ->
                    draftState.clearText()
                    viewModel.sendComment(
                        text = text,
                        onFailure = {
                            if (draftState.text.isEmpty()) {
                                draftState.setTextAndPlaceCursorAtEnd(text)
                            }
                        },
                    )
                },
            )
        }
    }
}

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.uwu.animex.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.discussion.DiscussionNotificationService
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
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberStableHapticAction
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.bottomScrim
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import kotlin.math.roundToInt

private val InputBarHeight = 56.dp

private val InputBarFade = 24.dp

private val AvatarSize = 36.dp

private val SwipeTrigger = 64.dp

private val BubbleShape = RoundedCornerShape(20.dp)

@Composable
fun GlobalChatScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
    onNeedLogin: () -> Unit,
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

    var messages by remember { mutableStateOf<List<GlobalChatMessage>>(emptyList()) }
    var newsBanner by remember { mutableStateOf<String?>(null) }
    var refreshMs by remember { mutableLongStateOf(5_000L) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var loadOlderError by remember { mutableStateOf(false) }
    var hasMoreOlder by remember { mutableStateOf(true) }
    var initialScrollDone by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var attachedImageName by remember { mutableStateOf<String?>(null) }
    var attachedImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var logoutDialog by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val barHeight = with(density) { barHeightPx.toDp() }
    val shouldLoadOlder by remember { derivedStateOf { listState.firstVisibleItemIndex <= 2 } }

    BackHandler(enabled = replyTarget != null) { replyTarget = null }

    LaunchedEffect(replyTarget) {
        if (replyTarget != null) {
            val _ = runCatching { focusRequester.requestFocus() }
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
                    attachedImageName = read.first
                    attachedImageBytes = read.second
                }
            }
        }

    fun mergeMessages(
        existing: List<GlobalChatMessage>,
        incoming: List<GlobalChatMessage>,
        updates: List<GlobalChatMessage> = emptyList(),
    ): List<GlobalChatMessage> {
        val byId = LinkedHashMap<String, GlobalChatMessage>(existing.size + incoming.size)
        var fallbackKey = 0
        for (m in existing) {
            val k = m.id?.takeIf { it.isNotBlank() } ?: "local_${fallbackKey++}"
            byId[k] = m
        }
        for (m in incoming) {
            val k = m.id?.takeIf { it.isNotBlank() } ?: "local_${fallbackKey++}"
            byId[k] = m
        }
        for (u in updates) {
            val k = u.id?.takeIf { it.isNotBlank() } ?: continue
            if (byId.containsKey(k)) {
                byId[k] = u
            }
        }
        return byId.values.sortedBy { it.id?.toLongOrNull() ?: Long.MAX_VALUE }
    }

    fun highestIdOf(list: List<GlobalChatMessage>): String? =
        list.mapNotNull { it.id?.toLongOrNull() }.maxOrNull()?.toString()
            ?: list.lastOrNull()?.id?.takeIf { it.isNotBlank() }

    fun lowestIdOf(list: List<GlobalChatMessage>): String? =
        list.mapNotNull { it.id?.toLongOrNull() }.minOrNull()?.toString()
            ?: list.firstOrNull()?.id?.takeIf { it.isNotBlank() }

    suspend fun loadInitial(showRefresh: Boolean = false) {
        if (!animeinAccountEnabled) {
            loading = false
            return
        }
        if (showRefresh) {
            refreshing = true
        } else if (messages.isEmpty()) {
            loading = true
        }
        errorMsg = null
        loadOlderError = false
        val res = runSuspendCatching { UserApi.chatData() }
        res
            .onSuccess { feed ->
                val merged =
                    withContext(Dispatchers.Default) { mergeMessages(emptyList(), feed.messages, feed.updates) }
                messages = merged
                newsBanner = feed.news
                refreshMs = feed.refreshMs
                hasMoreOlder = feed.messages.isNotEmpty()
                if (merged.isNotEmpty()) {
                    val targetIndex = (if (feed.news != null) 1 else 0) + merged.lastIndex
                    listState.scrollToItem(targetIndex)
                    initialScrollDone = true
                }
                if (loggedIn) {
                    DiscussionNotificationService.markGlobalChatRead(
                        highestId = highestIdOf(merged),
                        ownMessageIds = merged
                            .filter {
                                myUserId != null && it.id_user == myUserId
                            }.mapNotNull { it.id },
                    )
                }
            }.onFailure { err ->
                errorMsg = err.message ?: AppStrings.get(R.string.global_chat_load_failed)
            }
        loading = false
        refreshing = false
    }

    suspend fun pollNew() {
        if (!animeinAccountEnabled || loading) return
        val high = highestIdOf(messages)
        val res = runSuspendCatching { UserApi.chatData(highestId = high) }
        res.onSuccess { feed ->
            refreshMs = feed.refreshMs
            if (feed.news != null) newsBanner = feed.news
            if (feed.messages.isNotEmpty() || feed.updates.isNotEmpty()) {
                val prevLastIndex = messages.lastIndex
                val wasNearBottom =
                    prevLastIndex < 0 ||
                        (
                            listState.layoutInfo.visibleItemsInfo
                                .lastOrNull()
                                ?.index ?: 0
                        ) >= prevLastIndex - 2
                val prevCount = messages.size
                val merged = withContext(Dispatchers.Default) { mergeMessages(messages, feed.messages, feed.updates) }
                if (merged != messages) {
                    messages = merged
                }
                if (wasNearBottom && merged.size > prevCount && merged.isNotEmpty()) {
                    val targetIndex = (if (newsBanner != null) 1 else 0) + merged.lastIndex
                    listState.animateScrollToItem(targetIndex)
                }
                if (loggedIn) {
                    DiscussionNotificationService.markGlobalChatRead(
                        highestId = highestIdOf(merged),
                        ownMessageIds = merged
                            .filter {
                                myUserId != null && it.id_user == myUserId
                            }.mapNotNull { it.id },
                    )
                }
            }
        }
    }

    fun loadOlder() {
        if (loadingOlder || !hasMoreOlder || messages.isEmpty()) return
        val low = lowestIdOf(messages) ?: return
        scope.launch {
            loadingOlder = true
            loadOlderError = false
            val res = runSuspendCatching { UserApi.chatData(lowestId = low) }
            res
                .onSuccess { feed ->
                    if (feed.messages.isEmpty()) {
                        hasMoreOlder = false
                    } else {
                        val prevCount = messages.size
                        val merged =
                            withContext(Dispatchers.Default) { mergeMessages(feed.messages, messages, feed.updates) }
                        if (merged.size == prevCount) {
                            hasMoreOlder = false
                        } else {
                            messages = merged
                        }
                    }
                }.onFailure {
                    loadOlderError = true
                }
            loadingOlder = false
        }
    }

    LaunchedEffect(animeinAccountEnabled) {
        if (animeinAccountEnabled) {
            loadInitial(showRefresh = false)
        } else {
            loading = false
        }
    }

    LaunchedEffect(animeinAccountEnabled, refreshMs) {
        if (!animeinAccountEnabled) return@LaunchedEffect
        while (isActive) {
            delay(refreshMs)
            pollNew()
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
            loadOlder()
        }
    }

    fun submitMessage(text: String) {
        val imgBytes = attachedImageBytes
        val imgName = attachedImageName
        if (sending || (text.isBlank() && imgBytes == null)) return
        val replyId = replyTarget?.id?.takeIf { it.isNotBlank() }
        scope.launch {
            sending = true
            val res =
                runSuspendCatching {
                    UserApi.chatSend(
                        text = text,
                        replyToId = replyId,
                        imageFileName = imgName,
                        imageBytes = imgBytes,
                    )
                }
            res
                .onSuccess {
                    draft = ""
                    replyTarget = null
                    attachedImageName = null
                    attachedImageBytes = null
                    pollNew()
                    DiscussionNotificationService.markGlobalChatRead(
                        highestId = highestIdOf(messages),
                        ownMessageIds = messages
                            .filter {
                                myUserId != null && it.id_user == myUserId
                            }.mapNotNull { it.id },
                        hasSentMessage = true,
                    )
                    if (messages.isNotEmpty()) {
                        val targetIndex = (if (newsBanner != null) 1 else 0) + messages.lastIndex
                        listState.animateScrollToItem(targetIndex)
                    }
                }.onFailure { err ->
                    snackbar.show(scope, err.message ?: AppStrings.get(R.string.global_chat_send_failed))
                }
            sending = false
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
                    icon = Icons.Outlined.Forum,
                    title = AppStrings.get(R.string.global_chat_title),
                    message = AppStrings.get(R.string.global_chat_disabled),
                )
            } else {
                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { loadInitial(showRefresh = true) } },
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding(),
                ) {
                    when {
                        loading && messages.isEmpty() -> DiscussionListPlaceholder()
                        errorMsg != null && messages.isEmpty() -> {
                            Box(
                                Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        errorMsg.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                    TextButton(
                                        onClick = hapticClick { scope.launch { loadInitial(showRefresh = false) } },
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Text(stringResource(R.string.str_retry))
                                    }
                                }
                            }
                        }
                        messages.isEmpty() -> {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.Forum,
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
                                                    Icons.Outlined.Campaign,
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
                                            onClick = hapticClick { loadOlder() },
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
                                        onStartReply = { replyTarget = msg },
                                        onCopy = { text ->
                                            val cm = ctx.getSystemService(
                                                Context.CLIPBOARD_SERVICE,
                                            ) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("chat", text))
                                            snackbar.show(scope, AppStrings.get(R.string.global_chat_copied))
                                        },
                                        onEdit = { item, newText, onComplete ->
                                            val chatId = item.id?.takeIf { it.isNotBlank() } ?: return@GlobalChatRow
                                            scope.launch {
                                                actionBusy = true
                                                val res =
                                                    runSuspendCatching {
                                                        UserApi.chatEdit(
                                                            chatId = chatId,
                                                            text = newText,
                                                        )
                                                    }
                                                res
                                                    .onSuccess {
                                                        messages =
                                                            messages.map {
                                                                if (it.id ==
                                                                    chatId
                                                                ) {
                                                                    it.copy(text = newText, time_updated = "1")
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        onComplete()
                                                        snackbar.show(
                                                            scope,
                                                            AppStrings.get(R.string.global_chat_updated),
                                                        )
                                                    }.onFailure { err ->
                                                        snackbar.show(
                                                            scope,
                                                            err.message
                                                                ?: AppStrings.get(R.string.global_chat_send_failed),
                                                        )
                                                    }
                                                actionBusy = false
                                            }
                                        },
                                        onDelete = { item, onComplete ->
                                            val chatId = item.id?.takeIf { it.isNotBlank() } ?: return@GlobalChatRow
                                            scope.launch {
                                                actionBusy = true
                                                val res = runSuspendCatching { UserApi.chatDelete(chatId) }
                                                res
                                                    .onSuccess {
                                                        messages = messages.filterNot { it.id == chatId }
                                                        onComplete()
                                                        snackbar.show(
                                                            scope,
                                                            AppStrings.get(R.string.global_chat_deleted),
                                                        )
                                                    }.onFailure { err ->
                                                        snackbar.show(
                                                            scope,
                                                            err.message
                                                                ?: AppStrings.get(R.string.global_chat_send_failed),
                                                        )
                                                    }
                                                actionBusy = false
                                            }
                                        },
                                        onReport = { item, onComplete ->
                                            val chatId = item.id?.takeIf { it.isNotBlank() } ?: return@GlobalChatRow
                                            scope.launch {
                                                actionBusy = true
                                                val res = runSuspendCatching { UserApi.chatReport(chatId) }
                                                res
                                                    .onSuccess {
                                                        onComplete()
                                                        snackbar.show(
                                                            scope,
                                                            AppStrings.get(R.string.global_chat_reported),
                                                        )
                                                    }.onFailure { err ->
                                                        snackbar.show(
                                                            scope,
                                                            err.message
                                                                ?: AppStrings.get(R.string.global_chat_send_failed),
                                                        )
                                                    }
                                                actionBusy = false
                                            }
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
        FloatingTopBar(
            backdrop = backdrop,
            onBack = onBack,
            trailingIcon = if (animeinAccountEnabled && loggedIn) Icons.AutoMirrored.Outlined.Logout else null,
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
                draft = draft,
                onDraftChange = { draft = it },
                loggedIn = loggedIn,
                sending = sending,
                backdrop = backdrop,
                replyTarget = replyTarget,
                attachedImageName = attachedImageName,
                hasAttachedImage = attachedImageBytes != null,
                onCancelReply = { replyTarget = null },
                onClearImage = {
                    attachedImageName = null
                    attachedImageBytes = null
                },
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                focusRequester = focusRequester,
                onSend = { text -> submitMessage(text) },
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
                    scope.launch { UserApi.logout() }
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
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.str_close),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalChatInputBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    loggedIn: Boolean,
    sending: Boolean,
    backdrop: LayerBackdrop?,
    replyTarget: GlobalChatMessage?,
    attachedImageName: String?,
    hasAttachedImage: Boolean,
    onCancelReply: () -> Unit,
    onClearImage: () -> Unit,
    onPickImage: () -> Unit,
    focusRequester: FocusRequester,
    onSend: (String) -> Unit,
    onNeedLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val brush = remember(cs.background) { bottomScrim(cs.background) }
    val useProgressiveBlur = isProgressiveBlurActive(backdrop)
    val shape = RoundedCornerShape(InputBarHeight / 2)
    val previewShape = CircleShape
    val canSend = loggedIn && !sending && (draft.isNotBlank() || hasAttachedImage)
    val placeholder =
        if (replyTarget != null) {
            AppStrings.get(R.string.str_write_a_reply)
        } else {
            AppStrings.get(R.string.global_chat_placeholder)
        }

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
                targetState = replyTarget,
                transitionSpec = {
                    (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically())
                },
                label = "chat-reply-preview",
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
                                AppStrings.get(
                                    R.string.fmt_replying_to,
                                    target.username?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_user),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (
                                    target.text?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.global_chat_image_attached)
                                ).replace('\n', ' '),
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
            AnimatedContent(
                targetState = attachedImageName,
                transitionSpec = {
                    (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically())
                },
                label = "chat-image-preview",
            ) { imgName ->
                if (imgName != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .barGlass(glassStyle, backdrop, previewShape, cs.surfaceContainer)
                            .clip(previewShape)
                            .padding(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            imgName,
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = hapticClick(block = onClearImage)) {
                            Icon(
                                Icons.Outlined.Close,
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
                if (loggedIn) {
                    FloatingGlassButton(
                        contentDescription = AppStrings.get(R.string.global_chat_attach_image),
                        onClick =
                            hapticClick {
                                if (!sending) onPickImage()
                            },
                        backdrop = backdrop,
                        size = InputBarHeight,
                    ) {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = null,
                            tint = if (hasAttachedImage) cs.primary else cs.onSurfaceVariant,
                        )
                    }
                }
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
                            strokeCornerRadius = InputBarHeight / 2,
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
                            AppStrings.get(R.string.global_chat_login_prompt),
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                FloatingGlassButton(
                    contentDescription =
                        if (loggedIn) {
                            AppStrings.get(R.string.str_send)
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
                        !loggedIn ->
                            Icon(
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
private fun ChatSwipeToReply(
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
private fun ChatActionLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val color = if (active) cs.primary else cs.onSurfaceVariant
    Row(
        modifier
            .then(if (enabled) Modifier.hapticClick(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .alpha(if (enabled) 1f else 0.38f)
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
private fun GlobalChatRow(
    message: GlobalChatMessage,
    currentUserId: String?,
    loggedIn: Boolean,
    actionBusy: Boolean,
    onStartReply: () -> Unit,
    onCopy: (String) -> Unit,
    onEdit: (GlobalChatMessage, String, () -> Unit) -> Unit,
    onDelete: (GlobalChatMessage, () -> Unit) -> Unit,
    onReport: (GlobalChatMessage, () -> Unit) -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isMine = !currentUserId.isNullOrBlank() && message.id_user == currentUserId
    val hasId = !message.id.isNullOrBlank()
    val bodyText = message.text?.takeIf { it.isNotBlank() && !it.equals("null", true) }.orEmpty()
    val imgUrl = message.image_url?.takeIf { it.isNotBlank() && !it.equals("null", true) }
    var actionsExpanded by remember(message.id) { mutableStateOf(false) }
    var editDialog by remember(message.id) { mutableStateOf(false) }
    var deleteDialog by remember(message.id) { mutableStateOf(false) }
    var reportDialog by remember(message.id) { mutableStateOf(false) }
    var editText by remember(message.id, bodyText) { mutableStateOf(bodyText) }
    val canOpenActions = (loggedIn && hasId && !actionBusy) || bodyText.isNotBlank()
    val canReply = loggedIn && hasId && !actionBusy
    val timeLabel =
        message.time_hour?.takeIf { it.isNotBlank() }
            ?: message.time?.takeIf { it.isNotBlank() }
    val isEdited = !message.time_updated.isNullOrBlank() && !message.time_updated.equals("null", true)
    val meta =
        listOfNotNull(
            timeLabel,
            AppStrings.get(R.string.global_chat_edited).takeIf { isEdited },
        ).joinToString(" · ")
    val bubbleColor = if (isMine) cs.primaryContainer else cs.surfaceContainer
    val bubbleFg = if (isMine) cs.onPrimaryContainer else cs.onSurface
    val subFg = if (isMine) cs.onPrimaryContainer.copy(alpha = 0.72f) else cs.onSurfaceVariant

    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ChatSwipeToReply(enabled = canReply, onReply = onStartReply) {
            val authorId = message.id_user?.takeIf { it.isNotBlank() }
            val openAuthorProfile = {
                authorId?.let { onOpenProfile(it, message.username, message.pokemon) }
                Unit
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                UserAvatar(
                    message.username,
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
                    pokemon = message.pokemon,
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Box {
                        Surface(
                            color = bubbleColor,
                            contentColor = bubbleFg,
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
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        message.username?.takeIf { it.isNotBlank() }
                                            ?: AppStrings.get(R.string.str_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (message.type.equals("A", true)) {
                                        Text("Admin", style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                                    }
                                    message.rank?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { rank ->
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

                                if (!message.id_chat_replay.isNullOrBlank() &&
                                    (!message.text_replay.isNullOrBlank() || !message.user_name_replay.isNullOrBlank())
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bubbleFg.copy(alpha = 0.08f))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .width(3.dp)
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(if (isMine) cs.onPrimaryContainer else cs.primary),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            message.user_name_replay?.takeIf { it.isNotBlank() }?.let { ru ->
                                                Text(
                                                    text = ru,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text =
                                                    message.text_replay?.takeIf { it.isNotBlank() }
                                                        ?: AppStrings.get(R.string.global_chat_image_attached),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = subFg,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                if (imgUrl != null) {
                                    val platformCtx = LocalPlatformContext.current
                                    val imgRequest =
                                        remember(imgUrl, platformCtx) {
                                            ImageRequest
                                                .Builder(platformCtx)
                                                .data(imgUrl)
                                                .size(720)
                                                .build()
                                        }
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .hapticClick { onOpenImage(imgUrl) },
                                    ) {
                                        AsyncImage(
                                            model = imgRequest,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }

                                if (bodyText.isNotBlank()) {
                                    Text(bodyText, style = MaterialTheme.typography.bodyMedium)
                                }

                                message.movie?.let { m ->
                                    val mid = m.id?.takeIf { it.isNotBlank() }
                                    if (mid != null && !m.title.isNullOrBlank()) {
                                        AttachedMovieCard(
                                            movie = m,
                                            onClick = { onOpenMovie(mid) },
                                        )
                                    }
                                }
                            }
                        }
                        AppDropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            if (bodyText.isNotBlank()) {
                                FloatingGlassMenuItem(
                                    text = { Text(AppStrings.get(R.string.crash_log_copy)) },
                                    onClick = {
                                        actionsExpanded = false
                                        onCopy(bodyText)
                                    },
                                )
                            }
                            if (loggedIn && hasId) {
                                if (isMine) {
                                    FloatingGlassMenuItem(
                                        text = { Text(AppStrings.get(R.string.str_edit)) },
                                        enabled = !actionBusy,
                                        onClick = {
                                            actionsExpanded = false
                                            editText = bodyText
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
                        ChatActionLabel(
                            AppStrings.get(R.string.str_reply),
                            enabled = canReply,
                            onClick = onStartReply,
                        )
                    }
                }
            }
        }
    }

    if (editDialog) {
        AppDialog(
            icon = Icons.Outlined.Edit,
            title = AppStrings.get(R.string.global_chat_editing),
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
                    if (!actionBusy && editText.isNotBlank() && editText.trim() != bodyText.trim()) {
                        onEdit(message, editText.trim()) { editDialog = false }
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) editDialog = false } },
        )
    }

    if (deleteDialog) {
        AppDialog(
            icon = Icons.Outlined.Delete,
            title = AppStrings.get(R.string.action_delete),
            onDismiss = { if (!actionBusy) deleteDialog = false },
            text = { Text(AppStrings.get(R.string.global_chat_delete_confirm)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    if (!actionBusy) onDelete(message) { deleteDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) deleteDialog = false } },
        )
    }

    if (reportDialog) {
        AppDialog(
            icon = Icons.Outlined.Flag,
            title = AppStrings.get(R.string.str_report),
            onDismiss = { if (!actionBusy) reportDialog = false },
            text = { Text(AppStrings.get(R.string.global_chat_report_confirm)) },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_report)) {
                    if (!actionBusy) onReport(message) { reportDialog = false }
                }
            },
            dismissButton = { DialogCancelButton { if (!actionBusy) reportDialog = false } },
        )
    }
}

@Composable
private fun AttachedMovieCard(
    movie: Movie,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().hapticClick(role = Role.Button, onClick = onClick),
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Poster(
                url = movie.resolvedPoster(),
                modifier = Modifier.size(40.dp, 56.dp),
                radius = 8.dp,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = movie.title.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta =
                    listOfNotNull(
                        movie.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType),
                        movie.year?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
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

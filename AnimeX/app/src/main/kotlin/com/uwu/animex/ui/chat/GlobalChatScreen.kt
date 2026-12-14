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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.UploaderAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.util.WindowBlurEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val currentUser by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = currentUser != null
    val myUserId = currentUser?.id?.takeIf { it.isNotBlank() }

    var messages by remember { mutableStateOf<List<GlobalChatMessage>>(emptyList()) }
    var newsBanner by remember { mutableStateOf<String?>(null) }
    var refreshMs by remember { mutableLongStateOf(5_000L) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var hasMoreOlder by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var editTarget by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var attachedImageName by remember { mutableStateOf<String?>(null) }
    var attachedImageBytes by remember { mutableStateOf<ByteArray?>(null) }

    var menuMessage by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var deleteMessage by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var reportMessage by remember { mutableStateOf<GlobalChatMessage?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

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
        if (showRefresh) refreshing = true else if (messages.isEmpty()) loading = true
        errorMsg = null
        val res = runSuspendCatching { UserApi.chatData() }
        res.onSuccess { feed ->
            val merged = mergeMessages(emptyList(), feed.messages, feed.updates)
            messages = merged
            newsBanner = feed.news
            refreshMs = feed.refreshMs
            hasMoreOlder = feed.messages.isNotEmpty()
            if (merged.isNotEmpty()) {
                listState.scrollToItem(merged.lastIndex)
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
                        (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= prevLastIndex - 2
                val prevCount = messages.size
                val merged = mergeMessages(messages, feed.messages, feed.updates)
                messages = merged
                if (wasNearBottom && merged.size > prevCount && merged.isNotEmpty()) {
                    listState.animateScrollToItem(merged.lastIndex)
                }
            }
        }
    }

    fun loadOlder() {
        if (loadingOlder || !hasMoreOlder || messages.isEmpty()) return
        val low = lowestIdOf(messages) ?: return
        scope.launch {
            loadingOlder = true
            val res = runSuspendCatching { UserApi.chatData(lowestId = low) }
            res.onSuccess { feed ->
                if (feed.messages.isEmpty()) {
                    hasMoreOlder = false
                } else {
                    val prevCount = messages.size
                    val merged = mergeMessages(feed.messages, messages, feed.updates)
                    if (merged.size == prevCount) {
                        hasMoreOlder = false
                    } else {
                        messages = merged
                    }
                }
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

    fun submitMessage() {
        val text = draft.trim()
        val imgBytes = attachedImageBytes
        val imgName = attachedImageName
        val editing = editTarget
        if (sending) return
        if (editing != null) {
            val chatId = editing.id?.takeIf { it.isNotBlank() } ?: return
            if (text.isBlank()) return
            scope.launch {
                sending = true
                val res = runSuspendCatching { UserApi.chatEdit(chatId = chatId, text = text) }
                res.onSuccess {
                    messages = messages.map { if (it.id == chatId) it.copy(text = text, time_updated = "1") else it }
                    draft = ""
                    editTarget = null
                    snackbar.showSnackbar(AppStrings.get(R.string.global_chat_updated))
                }.onFailure { err ->
                    snackbar.showSnackbar(err.message ?: AppStrings.get(R.string.global_chat_send_failed))
                }
                sending = false
            }
            return
        }
        if (text.isBlank() && imgBytes == null) return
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
            res.onSuccess {
                draft = ""
                replyTarget = null
                attachedImageName = null
                attachedImageBytes = null
                pollNew()
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.lastIndex)
                }
            }.onFailure { err ->
                snackbar.showSnackbar(err.message ?: AppStrings.get(R.string.global_chat_send_failed))
            }
            sending = false
        }
    }

    Scaffold(
        containerColor = screenContainerColor(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        bottomBar = {
            if (animeinAccountEnabled) {
                GlobalChatInputBar(
                    draft = draft,
                    onDraftChange = { draft = it },
                    loggedIn = loggedIn,
                    sending = sending,
                    replyTarget = replyTarget,
                    editTarget = editTarget,
                    attachedImageName = attachedImageName,
                    onCancelReplyOrEdit = {
                        replyTarget = null
                        if (editTarget != null) {
                            editTarget = null
                            draft = ""
                        }
                    },
                    onClearImage = {
                        attachedImageName = null
                        attachedImageBytes = null
                    },
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    focusRequester = focusRequester,
                    onNeedLogin = onNeedLogin,
                    onSend = { submitMessage() },
                )
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad = pad, backdrop = backdrop) {
                if (!animeinAccountEnabled) {
                    Box(
                        Modifier.fillMaxSize().padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                stringResource(R.string.global_chat_disabled),
                                style = MaterialTheme.typography.bodyLarge,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    ExpressivePullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = { scope.launch { loadInitial(showRefresh = true) } },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        when {
                            loading && messages.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    AppLoadingIndicator()
                                }
                            }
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
                                            Text(stringResource(R.string.str_edit_info_retry))
                                        }
                                    }
                                }
                            }
                            messages.isEmpty() -> {
                                Box(
                                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Forum,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            stringResource(R.string.global_chat_empty),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            stringResource(R.string.global_chat_empty_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            else -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 16.dp + LocalTopInset.current,
                                            bottom = 16.dp,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    newsBanner?.let { notice ->
                                        item(key = "chat-news") {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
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
                                    if (hasMoreOlder) {
                                        item(key = "chat-load-older") {
                                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = cs.surfaceContainer,
                                                    modifier =
                                                        Modifier.hapticClick(enabled = !loadingOlder) {
                                                            loadOlder()
                                                        },
                                                ) {
                                                    Row(
                                                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        if (loadingOlder) {
                                                            AppLoadingIndicator(Modifier.size(16.dp))
                                                        }
                                                        Text(
                                                            stringResource(R.string.global_chat_load_older),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = cs.primary,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    items(
                                        items = messages,
                                        key = { it.id ?: "${it.id_user}_${it.time}_${it.text.hashCode()}" },
                                    ) { msg ->
                                        val isMine = myUserId != null && msg.id_user == myUserId
                                        GlobalChatBubble(
                                            message = msg,
                                            isMine = isMine,
                                            onOpenProfile = {
                                                val uid = msg.id_user?.takeIf { it.isNotBlank() } ?: return@GlobalChatBubble
                                                onOpenProfile(uid, msg.username, msg.pokemon)
                                            },
                                            onOpenMovie = { movieId -> onOpenDetail(movieId) },
                                            onOpenImage = { url -> previewImageUrl = url },
                                            onOpenMenu = { menuMessage = msg },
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
                title = {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            stringResource(R.string.global_chat_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(R.string.global_chat_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingIcon = if (animeinAccountEnabled) Icons.Outlined.Refresh else null,
                trailingDescription = stringResource(R.string.global_chat_refresh),
                onTrailingClick = { scope.launch { loadInitial(showRefresh = true) } },
            )

        }
    }

    // Action sheet for a selected chat message
    menuMessage?.let { target ->
        val isMine = myUserId != null && target.id_user == myUserId
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        val actions =
            buildList {
                if (loggedIn) {
                    add(Triple(Icons.AutoMirrored.Outlined.Reply, AppStrings.get(R.string.str_reply), "reply"))
                }
                if (!target.text.isNullOrBlank()) {
                    add(Triple(Icons.Outlined.ContentCopy, AppStrings.get(R.string.global_chat_copy), "copy"))
                }
                if (isMine && !target.id.isNullOrBlank()) {
                    add(Triple(Icons.Outlined.Edit, AppStrings.get(R.string.str_edit), "edit"))
                    add(Triple(Icons.Outlined.DeleteOutline, AppStrings.get(R.string.action_delete), "delete"))
                } else if (loggedIn && !target.id.isNullOrBlank()) {
                    add(Triple(Icons.Outlined.Flag, AppStrings.get(R.string.str_report), "report"))
                }
            }
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { menuMessage = null },
            sheetState = sheetState,
        ) {
            WindowBlurEffect()
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                actions.forEachIndexed { index, (icon, label, actionKey) ->
                    val isDestructive = actionKey == "delete" || actionKey == "report"
                    SheetItemSurface(
                        shape = groupedItemShape(index, actions.size),
                        onClick = {
                            menuMessage = null
                            when (actionKey) {
                                "reply" -> {
                                    editTarget = null
                                    replyTarget = target
                                    runCatching { focusRequester.requestFocus() }
                                }
                                "copy" -> {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("chat", target.text.orEmpty()))
                                    scope.launch { snackbar.showSnackbar(AppStrings.get(R.string.global_chat_copied)) }
                                }
                                "edit" -> {
                                    replyTarget = null
                                    attachedImageBytes = null
                                    attachedImageName = null
                                    editTarget = target
                                    draft = target.text.orEmpty()
                                    runCatching { focusRequester.requestFocus() }
                                }
                                "delete" -> deleteMessage = target
                                "report" -> reportMessage = target
                            }
                        },
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShapedIconBadge(
                                icon = icon,
                                style = if (isDestructive) BadgeStyle.Error else BadgeStyle.Default,
                            )
                            Text(
                                label,
                                modifier = Modifier.weight(1f).padding(start = 16.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isDestructive) cs.error else cs.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation dialog
    deleteMessage?.let { target ->
        AppDialog(
            icon = Icons.Outlined.DeleteOutline,
            title = stringResource(R.string.action_delete),
            onDismiss = { deleteMessage = null },
            confirmButton = {
                DialogDestructiveButton(label = stringResource(R.string.action_delete)) {
                    val chatId = target.id?.takeIf { it.isNotBlank() } ?: return@DialogDestructiveButton
                    deleteMessage = null
                    scope.launch {
                        val res = runSuspendCatching { UserApi.chatDelete(chatId) }
                        res.onSuccess {
                            messages = messages.filterNot { it.id == chatId }
                            snackbar.showSnackbar(AppStrings.get(R.string.global_chat_deleted))
                        }.onFailure { err ->
                            snackbar.showSnackbar(err.message ?: AppStrings.get(R.string.global_chat_send_failed))
                        }
                    }
                }
            },
            dismissButton = { DialogCancelButton { deleteMessage = null } },
        ) {
            Text(stringResource(R.string.global_chat_delete_confirm))
        }
    }

    // Report confirmation dialog
    reportMessage?.let { target ->
        AppDialog(
            icon = Icons.Outlined.Flag,
            title = stringResource(R.string.str_report),
            onDismiss = { reportMessage = null },
            confirmButton = {
                DialogDestructiveButton(label = stringResource(R.string.str_report)) {
                    val chatId = target.id?.takeIf { it.isNotBlank() } ?: return@DialogDestructiveButton
                    reportMessage = null
                    scope.launch {
                        val res = runSuspendCatching { UserApi.chatReport(chatId) }
                        res.onSuccess {
                            snackbar.showSnackbar(AppStrings.get(R.string.global_chat_reported))
                        }.onFailure { err ->
                            snackbar.showSnackbar(err.message ?: AppStrings.get(R.string.global_chat_send_failed))
                        }
                    }
                }
            },
            dismissButton = { DialogCancelButton { reportMessage = null } },
        ) {
            Text(stringResource(R.string.global_chat_report_confirm))
        }
    }

    // Fullscreen image preview dialog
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
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.str_close), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun GlobalChatBubble(
    message: GlobalChatMessage,
    isMine: Boolean,
    onOpenProfile: () -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenMenu: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bubbleBg = if (isMine) cs.primaryContainer else cs.surfaceContainer
    val bubbleFg = if (isMine) cs.onPrimaryContainer else cs.onSurface
    val subFg = if (isMine) cs.onPrimaryContainer.copy(alpha = 0.72f) else cs.onSurfaceVariant
    val bubbleShape =
        RoundedCornerShape(
            topStart = if (isMine) 20.dp else 6.dp,
            topEnd = if (isMine) 6.dp else 20.dp,
            bottomStart = 20.dp,
            bottomEnd = 20.dp,
        )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isMine) {
            Box(
                Modifier
                    .padding(top = 2.dp, end = 8.dp)
                    .hapticClick(role = Role.Button, onClick = onOpenProfile),
            ) {
                UploaderAvatar(
                    url = message.pokemon,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Surface(
            shape = bubbleShape,
            color = bubbleBg,
            contentColor = bubbleFg,
            modifier =
                Modifier
                    .widthIn(max = 310.dp)
                    .hapticClick(
                        onLongClick = onOpenMenu,
                        onClick = onOpenMenu,
                    ),
        ) {
            Column(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header: username + time + menu icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isMine) {
                        Text(
                            text =
                                message.username?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.gallery_unknown_user),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    val timeLabel =
                        message.time_hour?.takeIf { it.isNotBlank() }
                            ?: message.time?.takeIf { it.isNotBlank() }
                    if (timeLabel != null) {
                        Text(
                            text =
                                if (!message.time_updated.isNullOrBlank() && message.time_updated != "null") {
                                    "$timeLabel · ${stringResource(R.string.global_chat_edited)}"
                                } else {
                                    timeLabel
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = subFg,
                            maxLines = 1,
                        )
                    }
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = null,
                        tint = subFg,
                        modifier = Modifier.size(16.dp),
                    )
                }

                // Reply preview strip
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
                                .background(cs.primary),
                        )
                        Column(Modifier.weight(1f)) {
                            message.user_name_replay?.takeIf { it.isNotBlank() }?.let { ru ->
                                Text(
                                    text = ru,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text =
                                    message.text_replay?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.global_chat_image_attached),
                                style = MaterialTheme.typography.bodySmall,
                                color = subFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Attached image
                val imgUrl = message.image_url?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                if (imgUrl != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                            .hapticClick { onOpenImage(imgUrl) }
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Message text
                val bodyText = message.text?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                if (bodyText != null) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = bubbleFg,
                    )
                }

                // Attached anime card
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
                        movie.type?.takeIf { it.isNotBlank() },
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

@Composable
private fun GlobalChatInputBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    loggedIn: Boolean,
    sending: Boolean,
    replyTarget: GlobalChatMessage?,
    editTarget: GlobalChatMessage?,
    attachedImageName: String?,
    onCancelReplyOrEdit: () -> Unit,
    onClearImage: () -> Unit,
    onPickImage: () -> Unit,
    focusRequester: FocusRequester,
    onNeedLogin: () -> Unit,
    onSend: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    if (!loggedIn) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainer)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.global_chat_login_prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = hapticClick(block = onNeedLogin), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.str_log_in))
            }
        }
        return
    }

    val textFieldState = rememberTextFieldState(initialText = draft)
    LaunchedEffect(draft) {
        if (textFieldState.text.toString() != draft) {
            textFieldState.setTextAndPlaceCursorAtEnd(draft)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != draft) onDraftChange(current)
        }
    }

    val canSend = !sending && (draft.isNotBlank() || (editTarget == null && attachedImageName != null))

    Column(
        Modifier
            .fillMaxWidth()
            .background(cs.surfaceContainer)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
    ) {
        if (replyTarget != null || editTarget != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(cs.primary),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text =
                            if (editTarget != null) {
                                stringResource(R.string.global_chat_editing)
                            } else {
                                stringResource(
                                    R.string.global_chat_replying_to,
                                    replyTarget?.username?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.gallery_unknown_user),
                                )
                            },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = (editTarget?.text ?: replyTarget?.text).orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = hapticClick(block = onCancelReplyOrEdit),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (attachedImageName != null && editTarget == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp),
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
                    attachedImageName,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = hapticClick(block = onClearImage),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (editTarget == null) {
                IconButton(
                    onClick = hapticClick(block = onPickImage),
                    enabled = !sending,
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        Icons.Outlined.Image,
                        contentDescription = stringResource(R.string.global_chat_attach_image),
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp, max = 120.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(cs.surfaceContainerHighest)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    state = textFieldState,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                    cursorBrush = SolidColor(cs.primary),
                    decorator = { inner ->
                        if (textFieldState.text.isEmpty()) {
                            Text(
                                stringResource(R.string.global_chat_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        inner()
                    },
                )
            }
            IconButton(
                onClick = hapticClick(block = onSend),
                enabled = canSend,
                shapes = IconButtonDefaults.shapes(),
            ) {
                if (sending) {
                    AppLoadingIndicator(Modifier.size(20.dp))
                } else {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = stringResource(R.string.str_send),
                        tint = if (canSend) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.4f),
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

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.AnimeinExtraApi
import com.uwu.animex.data.user.BattleRankItem
import com.uwu.animex.data.user.ChatMessageItem
import com.uwu.animex.data.user.DailyTaskItem
import com.uwu.animex.data.user.ManraChapterItem
import com.uwu.animex.data.user.ManraItem
import com.uwu.animex.data.user.ManraPlayState
import com.uwu.animex.data.user.ServerNotificationItem
import com.uwu.animex.data.user.UserSearchResult
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class CommunityTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

@Composable
fun AnimeinCommunityScreen(
    initialTab: Int = 0,
    onBack: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
    onNeedLogin: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val myId = session?.id

    var tab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    // Chat state
    var chats by remember { mutableStateOf<List<ChatMessageItem>>(emptyList()) }
    var chatLoading by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    var chatBusy by remember { mutableStateOf(false) }

    // User Search state
    var userQuery by remember { mutableStateOf("") }
    var userResults by remember { mutableStateOf<List<UserSearchResult>>(emptyList()) }
    var userSearching by remember { mutableStateOf(false) }

    // Notifications & Tasks state
    var notifs by remember { mutableStateOf<List<ServerNotificationItem>>(emptyList()) }
    var tasks by remember { mutableStateOf<List<DailyTaskItem>>(emptyList()) }
    var notifLoading by remember { mutableStateOf(false) }

    // Manra & Arena state
    var manraItems by remember { mutableStateOf<List<ManraItem>>(emptyList()) }
    var battleRanks by remember { mutableStateOf<List<BattleRankItem>>(emptyList()) }
    var lopers by remember { mutableStateOf<List<UserSearchResult>>(emptyList()) }
    var arenaLoading by remember { mutableStateOf(false) }
    var activeManra by remember { mutableStateOf<ManraItem?>(null) }
    var activeChapters by remember { mutableStateOf<List<ManraChapterItem>>(emptyList()) }
    var playState by remember { mutableStateOf<ManraPlayState?>(null) }

    fun loadChat() {
        scope.launch {
            chatLoading = true
            try {
                chats = AnimeinExtraApi.chatList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.show(scope, e.toUserMessage())
            } finally {
                chatLoading = false
            }
        }
    }

    fun loadNotifsAndTasks() {
        if (!loggedIn) return
        scope.launch {
            notifLoading = true
            try {
                notifs = runCatching { AnimeinExtraApi.serverNotifications() }.getOrDefault(emptyList())
                tasks = runCatching { AnimeinExtraApi.dailyTasks() }.getOrDefault(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.show(scope, e.toUserMessage())
            } finally {
                notifLoading = false
            }
        }
    }

    fun loadArena() {
        scope.launch {
            arenaLoading = true
            try {
                manraItems = runCatching { AnimeinExtraApi.manraList(popular = true) }.getOrDefault(emptyList())
                battleRanks = runCatching { AnimeinExtraApi.battleRanks() }.getOrDefault(emptyList())
                lopers = if (loggedIn) runCatching { AnimeinExtraApi.loveLopers() }.getOrDefault(emptyList()) else emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.show(scope, e.toUserMessage())
            } finally {
                arenaLoading = false
            }
        }
    }

    LaunchedEffect(tab, loggedIn) {
        when (tab) {
            0 -> if (chats.isEmpty()) loadChat()
            2 -> loadNotifsAndTasks()
            3 -> if (manraItems.isEmpty() && battleRanks.isEmpty()) loadArena()
        }
    }

    val tabs = remember {
        listOf(
            CommunityTab(AppStrings.get(R.string.str_global_chat), Icons.Outlined.Forum, Icons.Filled.Forum),
            CommunityTab(AppStrings.get(R.string.str_find_users), Icons.Outlined.PersonSearch, Icons.Filled.PersonSearch),
            CommunityTab(AppStrings.get(R.string.str_notifications), Icons.Outlined.Notifications, Icons.Filled.Notifications),
            CommunityTab("Manra", Icons.Outlined.AutoStories, Icons.Filled.AutoStories),
        )
    }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        tabs[tab].label,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        containerColor = screenContainerColor(),
    ) { pad ->
        val contentPad = PaddingValues(top = pad.calculateTopPadding(), bottom = floatingTabBarSpace() + 8.dp)
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(contentPad, backdrop) {
                when (tab) {
                    0 -> {
                        Column(Modifier.fillMaxSize()) {
                            if (chatLoading && chats.isEmpty()) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    AppLoadingIndicator()
                                }
                            } else {
                                LazyColumn(
                                    Modifier.weight(1f).fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(chats, key = { it.id.ifBlank { "${it.userId}-${it.date}-${it.text.hashCode()}" } }) { msg ->
                                        val isMine = !myId.isNullOrBlank() && msg.userId == myId
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            UserAvatar(
                                                msg.username,
                                                size = 36.dp,
                                                pokemon = msg.avatar,
                                                modifier = Modifier.clip(CircleShape).hapticClick {
                                                    if (msg.userId.isNotBlank()) {
                                                        onOpenProfile(msg.userId, msg.username, msg.avatar)
                                                    }
                                                },
                                            )
                                            Surface(
                                                color = if (isMine) cs.primaryContainer else cs.surfaceContainer,
                                                shape = RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp))
                                                    .clickable(enabled = msg.userId.isNotBlank()) {
                                                        onOpenProfile(msg.userId, msg.username, msg.avatar)
                                                    },
                                            ) {
                                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            msg.username,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isMine) cs.onPrimaryContainer else cs.primary,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        if (isMine && msg.id.isNotBlank()) {
                                                            IconButton(
                                                                modifier = Modifier.size(24.dp),
                                                                onClick = hapticClick {
                                                                    scope.launch {
                                                                        runCatching { AnimeinExtraApi.chatDelete(msg.id) }
                                                                        loadChat()
                                                                    }
                                                                },
                                                            ) {
                                                                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            }
                                                        } else if (loggedIn && msg.id.isNotBlank()) {
                                                            IconButton(
                                                                modifier = Modifier.size(24.dp),
                                                                onClick = hapticClick {
                                                                    scope.launch {
                                                                        runCatching { AnimeinExtraApi.chatReport(msg.id) }
                                                                        snackbar.show(scope, AppStrings.get(R.string.str_report_sent))
                                                                    }
                                                                },
                                                            ) {
                                                                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        msg.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (isMine) cs.onPrimaryContainer else cs.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = chatInput,
                                    onValueChange = { chatInput = it },
                                    placeholder = { Text(AppStrings.get(R.string.str_send_message_hint)) },
                                    singleLine = true,
                                    enabled = !chatBusy,
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalIconButton(
                                    enabled = !chatBusy && chatInput.isNotBlank(),
                                    onClick = hapticClick {
                                        if (!loggedIn) {
                                            onNeedLogin()
                                            return@hapticClick
                                        }
                                        val msg = chatInput.trim()
                                        chatBusy = true
                                        scope.launch {
                                            try {
                                                AnimeinExtraApi.chatSend(msg)
                                                chatInput = ""
                                                loadChat()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbar.show(scope, e.toUserMessage())
                                            } finally {
                                                chatBusy = false
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = userQuery,
                                    onValueChange = { userQuery = it },
                                    placeholder = { Text(AppStrings.get(R.string.str_search_username_hint)) },
                                    singleLine = true,
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalIconButton(
                                    enabled = !userSearching && userQuery.isNotBlank(),
                                    onClick = hapticClick {
                                        userSearching = true
                                        scope.launch {
                                            try {
                                                userResults = AnimeinExtraApi.findUsers(userQuery)
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbar.show(scope, e.toUserMessage())
                                            } finally {
                                                userSearching = false
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.Search, contentDescription = null)
                                }
                            }
                            if (userSearching) {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    AppLoadingIndicator()
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(userResults, key = { it.id }) { u ->
                                        Surface(
                                            color = cs.surfaceContainerLow,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenProfile(u.id, u.username, u.avatar) },
                                        ) {
                                            Row(
                                                Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                UserAvatar(u.username, size = 40.dp, pokemon = u.avatar)
                                                Column(Modifier.weight(1f)) {
                                                    Text(u.username, fontWeight = FontWeight.Bold)
                                                    if (!u.subtitle.isNullOrBlank()) {
                                                        Text(u.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (!loggedIn) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Button(onClick = hapticClick(block = onNeedLogin), shapes = ButtonDefaults.shapes()) {
                                    Text(AppStrings.get(R.string.str_login))
                                }
                            }
                        } else if (notifLoading && notifs.isEmpty() && tasks.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AppLoadingIndicator() }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(AppStrings.get(R.string.str_notifications), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (notifs.any { !it.claimed }) {
                                            FilledTonalButton(
                                                onClick = hapticClick {
                                                    scope.launch {
                                                        runCatching { AnimeinExtraApi.claimAllServerNotifications() }
                                                        loadNotifsAndTasks()
                                                    }
                                                },
                                                shapes = ButtonDefaults.shapes(),
                                            ) { Text(AppStrings.get(R.string.str_claim_all)) }
                                        }
                                    }
                                }
                                items(notifs, key = { it.id.ifBlank { it.title + it.date } }) { n ->
                                    Surface(color = cs.surfaceContainerLow, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Column(Modifier.weight(1f)) {
                                                Text(n.title, fontWeight = FontWeight.SemiBold)
                                                if (n.message.isNotBlank()) {
                                                    Text(n.message, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                                }
                                            }
                                            FilledTonalButton(
                                                enabled = !n.claimed && n.id.isNotBlank(),
                                                onClick = hapticClick {
                                                    scope.launch {
                                                        runCatching { AnimeinExtraApi.claimServerNotification(n.id) }
                                                        loadNotifsAndTasks()
                                                    }
                                                },
                                                shapes = ButtonDefaults.shapes(),
                                            ) {
                                                Text(if (n.claimed) AppStrings.get(R.string.str_claimed) else AppStrings.get(R.string.str_claim))
                                            }
                                        }
                                    }
                                }
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text(AppStrings.get(R.string.str_daily_tasks), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                items(tasks, key = { it.id.ifBlank { it.title } }) { t ->
                                    Surface(color = cs.surfaceContainerLow, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(t.title, fontWeight = FontWeight.SemiBold)
                                                    if (t.description.isNotBlank()) {
                                                        Text(t.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                                    }
                                                }
                                                FilledTonalButton(
                                                    enabled = !t.completed && t.id.isNotBlank(),
                                                    onClick = hapticClick {
                                                        scope.launch {
                                                            runCatching { AnimeinExtraApi.completeDailyTask(t.id) }
                                                            loadNotifsAndTasks()
                                                        }
                                                    },
                                                    shapes = ButtonDefaults.shapes(),
                                                ) {
                                                    Text(if (t.completed) AppStrings.get(R.string.str_completed) else AppStrings.get(R.string.str_complete))
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { (t.progress.toFloat() / t.target.toFloat()).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        if (arenaLoading && manraItems.isEmpty() && battleRanks.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AppLoadingIndicator() }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item {
                                    Text(AppStrings.get(R.string.str_manra_stories), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                items(manraItems, key = { it.id }) { m ->
                                    Surface(
                                        color = cs.surfaceContainerLow,
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable {
                                                activeManra = m
                                                scope.launch {
                                                    activeChapters = runCatching { AnimeinExtraApi.manraChapters(m.id) }.getOrDefault(emptyList())
                                                    playState = null
                                                }
                                            },
                                    ) {
                                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Box(
                                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = cs.onPrimaryContainer)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(m.title, fontWeight = FontWeight.Bold)
                                                if (m.synopsis.isNotBlank()) {
                                                    Text(m.synopsis, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            IconButton(
                                                onClick = hapticClick {
                                                    if (!loggedIn) {
                                                        onNeedLogin()
                                                        return@hapticClick
                                                    }
                                                    scope.launch {
                                                        runCatching { AnimeinExtraApi.manraLike(m.id) }
                                                        snackbar.show(scope, AppStrings.get(R.string.str_like))
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null)
                                            }
                                        }
                                    }
                                }
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text(AppStrings.get(R.string.str_battle_leaderboard), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                items(battleRanks.take(20), key = { "${it.rank}-${it.userId}" }) { r ->
                                    Surface(
                                        color = cs.surfaceContainerLow,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(enabled = r.userId.isNotBlank()) {
                                                onOpenProfile(r.userId, r.username, r.avatar)
                                            },
                                    ) {
                                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("#${r.rank}", fontWeight = FontWeight.ExtraBold, color = cs.primary, modifier = Modifier.width(34.dp))
                                            UserAvatar(r.username, size = 34.dp, pokemon = r.avatar)
                                            Text(r.username, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(18.dp))
                                            Text("${r.points}", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (lopers.isNotEmpty()) {
                                    item {
                                        Spacer(Modifier.height(6.dp))
                                        Text(AppStrings.get(R.string.str_lovers_list), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    items(lopers, key = { "loper-${it.id}" }) { u ->
                                        Surface(
                                            color = cs.surfaceContainerLow,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenProfile(u.id, u.username, u.avatar) },
                                        ) {
                                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                UserAvatar(u.username, size = 34.dp, pokemon = u.avatar)
                                                Text(u.username, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FloatingTabBarOverlay(
                items = tabs,
                selectedIndex = { tab },
                onSelected = { tab = it },
                backdrop = backdrop,
                label = { it.label },
                icon = { item, i -> AnimatedNavIcon(tab == i, item.icon, item.label, selectedIcon = item.selectedIcon) },
            )
        }
    }

    activeManra?.let { manra ->
        AppDialog(
            icon = Icons.Outlined.AutoStories,
            title = manra.title,
            onDismiss = {
                activeManra = null
                playState = null
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val currentPlay = playState
                    if (currentPlay == null) {
                        if (activeChapters.isEmpty()) {
                            AppLoadingIndicator()
                        } else {
                            activeChapters.take(8).forEach { ch ->
                                FilledTonalButton(
                                    onClick = hapticClick {
                                        scope.launch {
                                            playState = runCatching { AnimeinExtraApi.manraPlayChapter(ch.id) }.getOrNull()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else {
                        currentPlay.lines.take(4).forEach { line ->
                            if (line.speaker.isNotBlank()) {
                                Text(line.speaker, fontWeight = FontWeight.Bold, color = cs.primary)
                            }
                            Text(line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                DialogCancelButton(AppStrings.get(R.string.str_close)) {
                    activeManra = null
                    playState = null
                }
            },
        )
    }
}

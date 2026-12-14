@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.notifications

import android.text.format.DateUtils
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.subscription.NotificationHistory
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isListScrollingUp
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.util.WindowBlurEffect
import kotlinx.coroutines.launch

private enum class CenterTab(
    private val labelProvider: () -> String,
    val icon: ImageVector,
) {
    History({ AppStrings.get(R.string.str_history) }, Icons.Outlined.History),
    Watching({ AppStrings.get(R.string.str_watched) }, Icons.Outlined.Notifications),
    Inbox({ AppStrings.get(R.string.str_animein_inbox) }, Icons.Outlined.Inbox),

    ;

    val label: String
        get() = labelProvider()
}

@Composable
fun NotificationCenterScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenGlobalChat: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val history by NotificationHistory.items.collectAsStateWithLifecycle()
    val alerts by EpisodeAlerts.alerts.collectAsStateWithLifecycle()
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = animeinAccountEnabled && session?.isAuthenticated == true

    var tab by rememberSaveable { mutableStateOf(CenterTab.History.name) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val current = CenterTab.valueOf(tab)
    val watching = remember(alerts) { alerts.values.sortedByDescending { it.createdAt } }

    var inboxItems by remember { mutableStateOf<List<AnimeinNotification>>(emptyList()) }
    var inboxLoading by remember { mutableStateOf(false) }
    var inboxRefreshing by remember { mutableStateOf(false) }
    var inboxLoadingMore by remember { mutableStateOf(false) }
    var inboxPage by remember { mutableIntStateOf(1) }
    var inboxHasMore by remember { mutableStateOf(true) }
    var inboxError by remember { mutableStateOf<String?>(null) }

    suspend fun loadInbox(reset: Boolean) {
        if (!loggedIn) {
            inboxItems = emptyList()
            inboxLoading = false
            inboxRefreshing = false
            return
        }
        val targetPage = if (reset) 1 else inboxPage
        if (reset) {
            if (inboxItems.isEmpty()) inboxLoading = true else inboxRefreshing = true
        } else {
            if (inboxLoadingMore || !inboxHasMore) return
            inboxLoadingMore = true
        }
        inboxError = null
        val res = runSuspendCatching { UserApi.userNotifications(page = targetPage) }
        res.onSuccess { list ->
            if (reset) {
                inboxItems = list
                inboxPage = 2
            } else {
                val existingIds = inboxItems.mapNotNull { it.id }.toSet()
                val appended = list.filter { it.id == null || it.id !in existingIds }
                inboxItems = inboxItems + appended
                inboxPage = targetPage + 1
            }
            inboxHasMore = list.isNotEmpty()
        }.onFailure { err ->
            if (reset && inboxItems.isEmpty()) {
                inboxError = err.message ?: AppStrings.get(R.string.str_animein_inbox)
            }
        }
        inboxLoading = false
        inboxRefreshing = false
        inboxLoadingMore = false
    }

    LaunchedEffect(current, loggedIn) {
        if (current == CenterTab.Inbox && loggedIn && inboxItems.isEmpty() && !inboxLoading) {
            loadInbox(reset = true)
        }
    }

    val historyState = rememberLazyListState()
    val watchingState = rememberLazyListState()
    val inboxState = rememberLazyListState()
    val activeListState =
        when (current) {
            CenterTab.History -> historyState
            CenterTab.Watching -> watchingState
            CenterTab.Inbox -> inboxState
        }
    val fabExpanded = isListScrollingUp(activeListState)
    val availableTabs =
        remember(animeinAccountEnabled) {
            if (animeinAccountEnabled) CenterTab.entries else listOf(CenterTab.History, CenterTab.Watching)
        }
    val counts =
        mapOf(
            CenterTab.History to history.size,
            CenterTab.Watching to watching.size,
            CenterTab.Inbox to inboxItems.size,
        )

    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.notifications_center_cd),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon =
                    if (current == CenterTab.History && history.isNotEmpty()) {
                        Icons.Outlined.DeleteSweep
                    } else {
                        null
                    },
                trailingDescription = AppStrings.get(R.string.str_clear_all_history),
                onTrailingClick = { NotificationHistory.clear() },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = hapticClick { showSheet = true },
                expanded = fabExpanded,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(current.icon, contentDescription = AppStrings.get(R.string.str_select_list)) },
                text = { Text("${current.label} (${counts.getValue(current)})") },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
            ) {
                val contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp + LocalTopInset.current,
                        bottom = 88.dp + LocalBottomInset.current,
                    )
                when (current) {
                    CenterTab.History ->
                        if (history.isEmpty()) {
                            AnimatedEmptyState(
                                icon = CenterTab.History.icon,
                                title = AppStrings.get(R.string.str_no_new_episode_alerts_yet),
                                message = AppStrings.get(R.string.str_mark_an_anime_as_watching_or),
                            )
                        } else {
                            LazyColumn(
                                state = historyState,
                                contentPadding = contentPadding,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(history, key = { "${it.mediaId}-${it.time}" }) { item ->
                                    NotificationCard(
                                        imageUrl =
                                            artworkOverrides[item.mediaId.trim()]
                                                ?.poster
                                                ?.takeIf { it.isNotBlank() }
                                                ?: item.image,
                                        label =
                                            DateUtils
                                                .getRelativeTimeSpanString(
                                                    item.time,
                                                    System.currentTimeMillis(),
                                                    DateUtils.MINUTE_IN_MILLIS,
                                                ).toString(),
                                        title = item.title,
                                        body = item.content,
                                        actionIcon = Icons.Outlined.Close,
                                        actionDescription = AppStrings.get(R.string.str_remove_from_history),
                                        onClick = { onOpen(item.mediaId) },
                                        onAction = { NotificationHistory.remove(item) },
                                    )
                                }
                            }
                        }

                    CenterTab.Watching ->
                        if (watching.isEmpty()) {
                            AnimatedEmptyState(
                                icon = CenterTab.Watching.icon,
                                title = AppStrings.get(R.string.str_no_watched_anime_yet),
                                message = AppStrings.get(R.string.str_tap_the_bell_icon_on_an),
                            )
                        } else {
                            LazyColumn(
                                state = watchingState,
                                contentPadding = contentPadding,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(watching, key = { it.movieId }) { item ->
                                    NotificationCard(
                                        imageUrl =
                                            artworkOverrides[item.movieId.trim()]
                                                ?.poster
                                                ?.takeIf { it.isNotBlank() }
                                                ?: item.imagePoster,
                                        label = AppStrings.get(R.string.str_watched),
                                        title = item.title ?: "Anime",
                                        body =
                                            if (item.lastEpisode > 0) {
                                                AppStrings.get(R.string.fmt_last_known_episode, item.lastEpisode)
                                            } else {
                                                AppStrings.get(R.string.str_no_episode_data_yet)
                                            },
                                        actionIcon = Icons.Outlined.NotificationsOff,
                                        actionDescription = AppStrings.get(R.string.str_stop_watching),
                                        onClick = { onOpen(item.movieId) },
                                        onAction = { EpisodeAlerts.disable(item.movieId) },
                                    )
                                }
                            }
                        }

                    CenterTab.Inbox ->
                        if (!loggedIn) {
                            AnimatedEmptyState(
                                icon = CenterTab.Inbox.icon,
                                title = AppStrings.get(R.string.str_animein_inbox),
                                message = AppStrings.get(R.string.str_animein_inbox_login),
                            )
                        } else {
                            ExpressivePullToRefreshBox(
                                isRefreshing = inboxRefreshing,
                                onRefresh = { scope.launch { loadInbox(reset = true) } },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                when {
                                    inboxLoading && inboxItems.isEmpty() -> {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            AppLoadingIndicator()
                                        }
                                    }
                                    inboxError != null && inboxItems.isEmpty() -> {
                                        Box(
                                            Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Text(
                                                    inboxError.orEmpty(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                TextButton(
                                                    onClick = hapticClick { scope.launch { loadInbox(reset = true) } },
                                                    shapes = ButtonDefaults.shapes(),
                                                ) {
                                                    Text(AppStrings.get(R.string.str_edit_info_retry))
                                                }
                                            }
                                        }
                                    }
                                    inboxItems.isEmpty() -> {
                                        AnimatedEmptyState(
                                            icon = CenterTab.Inbox.icon,
                                            title = AppStrings.get(R.string.str_animein_inbox_empty),
                                            message = AppStrings.get(R.string.str_animein_inbox_empty_desc),
                                        )
                                    }
                                    else -> {
                                        LazyColumn(
                                            state = inboxState,
                                            contentPadding = contentPadding,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(
                                                inboxItems,
                                                key = { it.id ?: "${it.code}-${it.date}-${it.message.hashCode()}" },
                                            ) { item ->
                                                AnimeinInboxCard(
                                                    item = item,
                                                    onClick = {
                                                        if (item.code.equals("chat", true)) {
                                                            onOpenGlobalChat()
                                                        }
                                                    },
                                                )
                                            }
                                            if (inboxHasMore) {
                                                item(key = "inbox-load-more") {
                                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                                        TextButton(
                                                            onClick = hapticClick { scope.launch { loadInbox(reset = false) } },
                                                            enabled = !inboxLoadingMore,
                                                            shapes = ButtonDefaults.shapes(),
                                                        ) {
                                                            if (inboxLoadingMore) {
                                                                AppLoadingIndicator(Modifier.size(18.dp))
                                                            } else {
                                                                Text(AppStrings.get(R.string.str_animein_inbox_load_more))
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
                }
            }
        }
    }

    if (showSheet) {
        CenterTabSheet(
            tabs = availableTabs,
            current = current,
            counts = counts,
            onDismiss = { showSheet = false },
            onSelect = {
                tab = it.name
                showSheet = false
            },
        )
    }
}

@Composable
private fun CenterTabSheet(
    tabs: List<CenterTab>,
    current: CenterTab,
    counts: Map<CenterTab, Int>,
    onDismiss: () -> Unit,
    onSelect: (CenterTab) -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        WindowBlurEffect()
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            tabs.forEachIndexed { index, t ->
                SheetOptionItem(
                    index = index,
                    count = tabs.size,
                    icon = t.icon,
                    label = "${t.label} (${counts.getValue(t)})",
                    selected = t == current,
                    onClick = { onSelect(t) },
                )
            }
        }
    }
}

@Composable
private fun AnimeinInboxCard(
    item: AnimeinNotification,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val unread = item.flag_read != "1"
    val (typeIcon, typeLabel) =
        when (item.code?.lowercase()) {
            "chat" -> Icons.Outlined.Forum to AppStrings.get(R.string.str_notif_type_chat)
            "comment" -> Icons.Outlined.Forum to AppStrings.get(R.string.str_notif_type_comment)
            "episode" -> Icons.Outlined.Movie to AppStrings.get(R.string.str_notif_type_episode)
            "poster" -> Icons.Outlined.Image to AppStrings.get(R.string.str_notif_type_poster)
            "cover" -> Icons.Outlined.Image to AppStrings.get(R.string.str_notif_type_cover)
            else -> Icons.Outlined.Campaign to AppStrings.get(R.string.str_notif_type_info)
        }
    val meta = listOfNotNull(typeLabel, item.date?.takeIf { it.isNotBlank() }).joinToString(" · ")

    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(enabled = item.code.equals("chat", true), onClick = onClick)
            .clip(RoundedCornerShape(24.dp))
            .cardBackground()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (unread) cs.primaryContainer else cs.surfaceContainerHighest,
            contentColor = if (unread) cs.onPrimaryContainer else cs.onSurfaceVariant,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(typeIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (unread) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(cs.primary))
                }
            }
            Text(
                text = item.message.orEmpty().ifBlank { typeLabel },
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
                fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun NotificationCard(
    imageUrl: String?,
    label: String,
    title: String,
    body: String,
    actionIcon: ImageVector,
    actionDescription: String,
    onClick: () -> Unit,
    onAction: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(onClick = onClick)
            .clip(RoundedCornerShape(24.dp))
            .cardBackground()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Poster(imageUrl, Modifier.size(70.dp, 99.dp), 16.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                label,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = hapticClick(block = onAction), shapes = IconButtonDefaults.shapes()) {
            Icon(
                actionIcon,
                contentDescription = actionDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
